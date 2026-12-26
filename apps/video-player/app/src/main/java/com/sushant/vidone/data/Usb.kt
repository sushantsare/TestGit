package com.sushant.vidone.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.sushant.vidone.BuildConfig
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** A plugged-in pen drive, card reader or USB hard drive. [id] is the volume's own ID: the same after replugging. */
data class UsbDrive(val id: String, val name: String, val dir: File?, val free: Long, val total: Long, val volume: StorageVolume)

/** One folder or video on a drive. [path] is relative to the drive's root. */
data class UsbEntry(val name: String, val path: String, val isDir: Boolean, val size: Long, val modified: Long, val uri: String)

/** A video's place on a drive, as saved in the history: "usb:<drive id>/<path>". Pure, unit-tested. */
object UsbKey {
    private const val PREFIX = "usb:"
    fun isUsb(key: String) = key.startsWith(PREFIX)
    fun of(drive: String, path: String) = if (path.isEmpty()) PREFIX + drive else "$PREFIX$drive/$path"
    fun drive(key: String) = key.removePrefix(PREFIX).substringBefore('/')
    fun path(key: String) = key.removePrefix(PREFIX).substringAfter('/', "")
    fun parent(path: String) = path.substringBeforeLast('/', "")

    /** Where a video is, in words: "/Movies" on the phone as it is, "USB drive/Movies" on a drive. */
    fun label(folder: String, usbName: String) = if (isUsb(folder)) listOf(usbName, path(folder)).filter { it.isNotEmpty() }.joinToString("/") else folder

    /** Android's own document ID for a path on a drive ("ABCD-1234:Movies/a.mkv"). */
    fun docId(drive: String, path: String) = "$drive:$path"
}

/**
 * USB storage (item 16): finds plugged-in drives, reads them folder by folder and plays straight from them. Reads
 * the drive's folder directly where the phone allows it, else through Android's folder access (asked once per drive).
 * Read only: nothing on a drive is ever renamed, moved or deleted.
 */
class UsbStore(private val context: Context, private val scope: CoroutineScope) {
    sealed interface Listing {
        data class Ok(val items: List<UsbEntry>) : Listing
        data object NeedsAccess : Listing
        data object Removed : Listing
    }

    private val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
    private val _drives = MutableStateFlow<List<UsbDrive>>(emptyList())
    val drives: StateFlow<List<UsbDrive>> = _drives
    private val _removed = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** IDs of drives that were just pulled out. */
    val removed: SharedFlow<String> = _removed
    private var started = false

    /** Tests only: behave like a phone that hides the drive's folder, so Android's folder access is used. */
    @androidx.annotation.VisibleForTesting var hideDirs = false

    /** Begins watching for drives (once; for as long as the app runs). */
    fun start() {
        if (started) return
        started = true
        if (Build.VERSION.SDK_INT >= 30) {
            sm.registerStorageVolumeCallback(context.mainExecutor, object : StorageManager.StorageVolumeCallback() {
                override fun onStateChanged(volume: StorageVolume) = refresh()
            })
        } else {
            val f = IntentFilter().apply {
                listOf(Intent.ACTION_MEDIA_MOUNTED, Intent.ACTION_MEDIA_UNMOUNTED, Intent.ACTION_MEDIA_EJECT, Intent.ACTION_MEDIA_BAD_REMOVAL, Intent.ACTION_MEDIA_REMOVED).forEach { addAction(it) }
                addDataScheme("file")
            }
            ContextCompat.registerReceiver(context, object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) = refresh() }, f, ContextCompat.RECEIVER_EXPORTED)
        }
        refresh()
    }

    fun refresh() {
        scope.launch {
            val now = withContext(Dispatchers.IO) { find() }
            val gone = _drives.value.map { it.id } - now.map { it.id }.toSet()
            _drives.value = now
            gone.forEach { _removed.emit(it) }
        }
    }

    private fun find(): List<UsbDrive> {
        val indexed = if (Build.VERSION.SDK_INT >= 29) runCatching { MediaStore.getExternalVolumeNames(context) }.getOrDefault(emptySet()) else emptySet()
        return sm.storageVolumes.filter { v ->
            v.isRemovable && !v.uuid.isNullOrEmpty() && (v.state == Environment.MEDIA_MOUNTED || v.state == Environment.MEDIA_MOUNTED_READ_ONLY)
        }.mapNotNull { v ->
            val id = v.uuid ?: return@mapNotNull null
            val name = v.getDescription(context).orEmpty()
            // an SD card the phone already lists is part of the normal library; everything else gets its own card.
            // Debug builds treat every removable drive as USB, so the emulator's virtual disk can stand in for one.
            val inLibrary = indexed.any { it.equals(id, ignoreCase = true) } && !name.contains("usb", ignoreCase = true) && !BuildConfig.DEBUG
            if (inLibrary) return@mapNotNull null
            val dir = if (hideDirs) null else directory(v)
            val stat = dir?.let { runCatching { StatFs(it.path) }.getOrNull() }
            UsbDrive(id, name, dir?.takeIf { it.canRead() && it.listFiles() != null }, stat?.availableBytes ?: 0, stat?.totalBytes ?: 0, v)
        }
    }

    private fun directory(v: StorageVolume): File? = if (Build.VERSION.SDK_INT >= 30) v.directory else File("/storage/${v.uuid}").takeIf { it.exists() }

    fun drive(id: String): UsbDrive? = _drives.value.firstOrNull { it.id == id }
    fun isConnected(key: String) = drive(UsbKey.drive(key)) != null

    /** Android's "allow this folder" page, opened at the drive itself. */
    fun accessIntent(d: UsbDrive): Intent = if (Build.VERSION.SDK_INT >= 29) {
        d.volume.createOpenDocumentTreeIntent()
    } else {
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
    }.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)

    /** Keeps the access the user just gave. False when another place than this drive was picked. */
    fun keepAccess(d: UsbDrive, tree: Uri): Boolean {
        if (DocumentsContract.getTreeDocumentId(tree).substringBefore(':') != d.id) return false
        return runCatching { context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
    }

    /** The saved access to the whole drive (or, failing that, to a folder on it). */
    private fun tree(id: String): Uri? = context.contentResolver.persistedUriPermissions
        .filter { it.isReadPermission && runCatching { DocumentsContract.getTreeDocumentId(it.uri).substringBefore(':') == id }.getOrDefault(false) }
        .minByOrNull { DocumentsContract.getTreeDocumentId(it.uri).length }?.uri

    suspend fun list(id: String, path: String): Listing = withContext(Dispatchers.IO) {
        val d = drive(id) ?: return@withContext Listing.Removed
        if (d.dir != null) {
            val f = if (path.isEmpty()) d.dir else File(d.dir, path)
            val files = f.listFiles() ?: return@withContext if (drive(id) == null) Listing.Removed else Listing.NeedsAccess
            return@withContext Listing.Ok(files.map { UsbEntry(it.name, join(path, it.name), it.isDirectory, it.length(), it.lastModified(), Uri.fromFile(it).toString()) }.filter(::shown))
        }
        val tree = tree(id) ?: return@withContext Listing.NeedsAccess
        val root = DocumentsContract.getTreeDocumentId(tree).substringAfter(':', "")
        val here = if (path.isEmpty()) root else path
        val kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, UsbKey.docId(id, here))
        val cols = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED)
        runCatching {
            context.contentResolver.query(kids, cols, null, null, null)?.use { c ->
                val out = ArrayList<UsbEntry>()
                while (c.moveToNext()) {
                    val doc = c.getString(0) ?: continue
                    out += UsbEntry(c.getString(1) ?: doc.substringAfterLast('/'), doc.substringAfter(':'), c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR,
                        c.getLong(3), c.getLong(4), DocumentsContract.buildDocumentUriUsingTree(tree, doc).toString())
                }
                Listing.Ok(out.filter(::shown))
            }
        }.getOrNull() ?: if (drive(id) == null) Listing.Removed else Listing.NeedsAccess
    }

    private fun join(path: String, name: String) = if (path.isEmpty()) name else "$path/$name"
    private fun shown(e: UsbEntry) = !e.name.startsWith(".") && e.name !in SYSTEM && (e.isDir || Scanner.isVideo(e.name) || Scanner.isSubtitle(e.name))

    /** Subtitle files next to a video on a drive: name and how to read it. */
    suspend fun subtitles(key: String): List<UsbEntry> {
        val path = UsbKey.path(key)
        val base = path.substringAfterLast('/').substringBeforeLast('.')
        val all = (list(UsbKey.drive(key), UsbKey.parent(path)) as? Listing.Ok)?.items.orEmpty()
        return all.filter { !it.isDir && Scanner.isSubtitle(it.name) && it.name.startsWith(base) }.sortedBy { it.name }
    }

    fun readText(uri: String): String? = runCatching { context.contentResolver.openInputStream(uri.toUri())?.use { String(it.readBytes(), Charsets.UTF_8) } }.getOrNull()

    // ------------------------------------------------------------------ length and picture size, read once per file
    data class Meta(val durationMs: Long, val width: Int, val height: Int)
    private val metas = ConcurrentHashMap<String, Meta>()
    private val gate = Semaphore(2)

    fun knownMeta(e: UsbEntry): Meta? = metas["${e.uri}|${e.size}"]

    suspend fun meta(e: UsbEntry): Meta = knownMeta(e) ?: gate.withPermit {
        withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            val m = try {
                r.setDataSource(context, e.uri.toUri())
                fun n(k: Int) = r.extractMetadata(k)?.toLongOrNull() ?: 0L
                Meta(n(MediaMetadataRetriever.METADATA_KEY_DURATION), n(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt(), n(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt())
            } catch (_: Exception) {
                // a type Android can't read: ask the backup engine
                com.sushant.vidone.playback.VlcLib.probe(context, e.uri)?.let { Meta(it.durationMs, it.width, it.height) } ?: Meta(0, 0, 0)
            } finally { runCatching { r.release() } }
            m.also { metas["${e.uri}|${e.size}"] = it }
        }
    }

    private companion object { val SYSTEM = setOf("LOST.DIR", "System Volume Information", "\$RECYCLE.BIN", "Android") }
}

/** A drive's video as the app's normal video object, so rows, menus and the player treat it like any other. */
fun UsbEntry.toVideo(drive: UsbDrive, meta: UsbStore.Meta?, state: PlayStateEntity?): Video = Video(
    VideoEntity(
        path = UsbKey.of(drive.id, path), uri = uri, folder = UsbKey.of(drive.id, UsbKey.parent(path)), title = Fmt.titleOf(name), fileName = name,
        durationMs = meta?.durationMs ?: 0, size = size, width = meta?.width ?: 0, height = meta?.height ?: 0, dateAdded = modified, mediaId = 0,
    ),
    state, 0,
)
