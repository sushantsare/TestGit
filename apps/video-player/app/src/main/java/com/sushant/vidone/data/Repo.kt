package com.sushant.vidone.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import androidx.core.net.toUri
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** A video with where it stopped. */
data class Video(val e: VideoEntity, val state: PlayStateEntity?, val newDays: Int = 7) {
    val key get() = e.path
    val progress: Float get() = state?.let {
        if (it.watched) {
            1f
        } else if (e.durationMs > 0) {
            (it.positionMs.toFloat() / e.durationMs).coerceIn(0f, 1f)
        } else {
            0f
        }
    } ?: 0f
    val watched get() = state?.watched == true
    val inProgress get() = !watched && (state?.positionMs ?: 0) > 0
    val isNew get() = NewTag.isNew(e.dateAdded, state != null, newDays)
}

data class Folder(
    val path: String, val name: String, val videos: List<Video>,
) {
    val count get() = videos.size

    // worked out once per folder, not on every frame of a scroll
    val size by lazy { videos.sumOf { it.e.size } }
    val newCount by lazy { videos.count { it.isNew } }
    val latest by lazy { videos.maxOfOrNull { it.e.dateAdded } ?: 0 }
}

data class Library(
    val loaded: Boolean = false,
    val videos: List<Video> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val hiddenFolders: Set<String> = emptySet(),
) {
    // indexed once per library snapshot: lookups are called per row, so a list scan doesn't scale to 10,000 videos
    private val byFolder by lazy { folders.associateBy { it.path } }
    private val byKey by lazy { videos.associateBy { it.key } }
    fun folder(path: String) = byFolder[path]
    fun video(path: String) = byKey[path]
}

/** Natural sort: "Lecture 2" before "Lecture 10". */
object NaturalOrder {
    private val chunk = Regex("(\\d+)|(\\D+)")
    fun compare(a: String, b: String): Int {
        val ca = chunk.findAll(a.lowercase()).map { it.value }.toList()
        val cb = chunk.findAll(b.lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(ca.size, cb.size)) {
            val x = ca[i]; val y = cb[i]
            val nx = x.toBigIntegerOrNull(); val ny = y.toBigIntegerOrNull()
            val c = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y)
            if (c != 0) return c
        }
        return ca.size - cb.size
    }

    /** Each name is split into chunks once per sort (not once per comparison). */
    fun <T> by(sel: (T) -> String): Comparator<T> {
        val memo = HashMap<String, List<Any>>()
        fun key(s: String): List<Any> = memo.getOrPut(s) {
            chunk.findAll(s.lowercase()).map { m -> m.value.toBigIntegerOrNull() ?: m.value }.toList()
        }
        return Comparator { a, b -> compareKeys(key(sel(a)), key(sel(b))) }
    }

    private fun compareKeys(ca: List<Any>, cb: List<Any>): Int {
        for (i in 0 until minOf(ca.size, cb.size)) {
            val x = ca[i]; val y = cb[i]
            val c = if (x is java.math.BigInteger && y is java.math.BigInteger) x.compareTo(y) else x.toString().compareTo(y.toString())
            if (c != 0) return c
        }
        return ca.size - cb.size
    }
}

class Repo(private val context: Context, val db: VpDb, private val scope: CoroutineScope, private val settings: StateFlow<Settings>) {
    val dao = db.dao()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    /** Folders (and their sub-folders) that hold a ".nomedia" file, found during each scan. */
    private val nomedia = MutableStateFlow<Set<String>>(emptySet())

    val library: StateFlow<Library> = combine(dao.videosFlow(), dao.statesFlow(), dao.foldersFlow(), settings, nomedia) { vids, states, folders, s, nm ->
        val st = states.associateBy { it.key }
        val hidden = folders.filter { it.hidden }.map { it.path }.toSet()
        val all = vids.filter { File(it.path).exists() || !it.path.startsWith("/") || (keepSeeded && it.path.startsWith(SEED_ROOT)) }
            .filter { !s.respectNomedia || !Nomedia.inside(it.folder, nm) }
            .map { Video(it, st[it.path], s.newTagDays) }
        val groups = all.groupBy { it.e.folder }.map { (p, v) ->
            Folder(p, Fmt.folderName(p), v)
        }
        Library(true, all, groups, hidden)
    }.flowOn(Dispatchers.IO).stateIn(scope, SharingStarted.Eagerly, Library())

    val states = dao.statesFlow().stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Debug builds only: seeded test videos (MainActivity --ei seed) survive rescans. */
    @Volatile var keepSeeded = false

    /** Folders of the plugged-in USB drives ("/storage/ABCD-1234/"). */
    @Volatile var usbRoots: () -> List<String> = { emptyList() }

    fun rescan() {
        // set at once (not inside the coroutine), so pull-to-refresh sees "refreshing" the moment it is released
        if (!_scanning.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try {
                val before = dao.allVideos(); val old = before.associateBy { it.path }
                // a USB drive has its own card: phones that index drives would show its videos twice
                val drives = usbRoots()
                val listed = Scanner.scan(context).filter { v -> drives.none { v.path.startsWith(it) } }
                    .map { v -> if (v.durationMs > 0) v else old[v.path]?.takeIf { it.size == v.size && it.durationMs > 0 }?.let { v.copy(durationMs = it.durationMs, width = it.width, height = it.height) } ?: v }
                publish(listed, before.map { it.path }.toSet(), partial = true)
                // then the types Android doesn't list (this can take a moment: the usual videos are on screen already)
                val found = Scanner.fillLengths(context, listed, old) + Scanner.scanRare(context, listed.map { it.path }.toSet(), old, settings.value.respectNomedia, drives)
                publish(found, before.map { it.path }.toSet(), partial = false)
            } finally { _scanning.value = false }
        }
    }

    private suspend fun publish(found: List<VideoEntity>, known: Set<String>, partial: Boolean) {
        nomedia.value = Nomedia.find(found.map { it.folder }.toSet())
        dao.putVideos(found)
        if (partial) return
        val gone = (known - found.map { it.path }.toSet()).filterNot { keepSeeded && it.startsWith(SEED_ROOT) }
        if (gone.isNotEmpty()) dao.deleteVideos(gone)
    }

    suspend fun setFolderHidden(path: String, hidden: Boolean) = withContext(Dispatchers.IO) {
        val f = dao.folder(path) ?: FolderEntity(path)
        dao.putFolder(f.copy(hidden = hidden))
    }

    suspend fun setWatched(v: Video, watched: Boolean) = withContext(Dispatchers.IO) {
        val s = v.state ?: PlayStateEntity(v.key, v.e.title, v.e.uri, 0, v.e.durationMs, System.currentTimeMillis(), watched)
        dao.putState(s.copy(watched = watched, positionMs = if (watched) s.positionMs else 0))
    }

    // ------------------------------------------------------------------ file actions (All files access)
    suspend fun rename(v: Video, newTitle: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(v.e.path)
            val ext = f.extension.let { if (it.isEmpty()) "" else ".$it" }
            val target = File(f.parentFile, Fmt.safeFileName(newTitle) + ext)
            require(!target.exists()) { "A file with that name already exists" }
            require(f.renameTo(target)) { "Couldn't rename this file" }
            moveRecords(v, target)
            target.path
        }
    }

    suspend fun moveTo(v: Video, folder: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(v.e.path)
            val target = File(folder, f.name)
            require(!target.exists()) { "That folder already has a file with this name" }
            if (!f.renameTo(target)) { f.copyTo(target); f.delete() }
            Scanner.sidecarSubtitles(f.path).forEach { s -> runCatching { s.renameTo(File(folder, s.name)) } }
            moveRecords(v, target)
            target.path
        }
    }

    private suspend fun moveRecords(v: Video, target: File) {
        val newTitle = Fmt.titleOf(target.name)
        dao.deleteVideos(listOf(v.e.path))
        dao.putVideos(listOf(v.e.copy(path = target.path, folder = target.parent ?: v.e.folder, title = newTitle, fileName = target.name, uri = Uri.fromFile(target).toString())))
        dao.moveState(v.key, target.path, Uri.fromFile(target).toString(), newTitle)
        dao.moveBookmarks(v.key, target.path, newTitle, target.parent ?: "")
        scan(listOf(v.e.path, target.path))
    }

    /** Deletes the files and confirms they are really gone before reporting success. */
    suspend fun delete(videos: List<Video>): Int = withContext(Dispatchers.IO) {
        var n = 0
        for (v in videos) {
            val f = File(v.e.path)
            runCatching { context.contentResolver.delete(v.e.uri.toUri(), null, null) }
            if (f.exists()) runCatching { f.delete() }
            if (!f.exists()) {
                n++
                Scanner.sidecarSubtitles(v.e.path).forEach { runCatching { it.delete() } }
                dao.deleteVideos(listOf(v.e.path))
            }
        }
        n
    }

    private suspend fun scan(paths: List<String>) = suspendCancellableCoroutine { c ->
        MediaScannerConnection.scanFile(context, paths.toTypedArray(), null) { _, _ -> }
        c.resume(Unit)
    }

    fun folderCandidates(): List<File> {
        val roots = library.value.folders.map { File(it.path) }

        @Suppress("DEPRECATION")
        val std = listOf(android.os.Environment.DIRECTORY_MOVIES, android.os.Environment.DIRECTORY_DOWNLOADS, android.os.Environment.DIRECTORY_DCIM)
            .map { android.os.Environment.getExternalStoragePublicDirectory(it) }
        return (roots + std).distinctBy { it.path }.sortedBy { it.name.lowercase() }
    }

    // ------------------------------------------------------------------ private folder
    val privateDir: File get() = File(context.filesDir, "private").apply { mkdirs(); File(this, ".nomedia").createNewFile() }

    suspend fun hide(v: Video): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(v.e.path)
            val dst = File(privateDir, "${System.currentTimeMillis()}_${src.name}")
            src.copyTo(dst)
            dao.putPrivate(PrivateItemEntity(dst.path, src.path, v.e.title, v.e.durationMs, v.e.size, System.currentTimeMillis()))
            runCatching { context.contentResolver.delete(v.e.uri.toUri(), null, null) }
            if (src.exists()) src.delete()
            if (src.exists()) { dst.delete(); dao.deletePrivate(dst.path); error("Couldn't move this video") }
            dao.deleteVideos(listOf(src.path))
            dao.moveState(v.key, dst.path, Uri.fromFile(dst).toString(), v.e.title)
        }
    }

    suspend fun hideUri(uri: Uri, title: String, path: String?): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching<Unit> {
            val v = path?.let { p -> library.value.video(p) }
            if (v != null) { hide(v).getOrThrow(); return@runCatching }
            val dst = File(privateDir, "${System.currentTimeMillis()}_${Fmt.safeFileName(title)}")
            context.contentResolver.openInputStream(uri)?.use { inp -> dst.outputStream().use { inp.copyTo(it) } } ?: error("Couldn't read this video")
            dao.putPrivate(PrivateItemEntity(dst.path, path ?: "", Fmt.titleOf(title), 0, dst.length(), System.currentTimeMillis()))
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
    }

    suspend fun unhide(p: PrivateItemEntity): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(p.privatePath)

            @Suppress("DEPRECATION")
            val fallback = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MOVIES), "VidOne")
            var dst = if (p.originalPath.isNotEmpty()) File(p.originalPath) else File(fallback, src.name.substringAfter('_'))
            dst.parentFile?.mkdirs()
            if (dst.exists()) dst = File(dst.parentFile, "${dst.nameWithoutExtension} (restored).${dst.extension}")
            src.copyTo(dst); src.delete()
            dao.deletePrivate(p.privatePath)
            dao.moveState(p.privatePath, dst.path, Uri.fromFile(dst).toString(), p.title)
            scan(listOf(dst.path))
            rescan()
            dst.path
        }
    }

    suspend fun deletePrivate(p: PrivateItemEntity) = withContext(Dispatchers.IO) { File(p.privatePath).delete(); dao.deletePrivate(p.privatePath) }

    // ------------------------------------------------------------------ screenshots
    fun savePicture(bitmap: android.graphics.Bitmap, name: String): Uri? {
        val cv = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (android.os.Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/VidOne")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        return uri
    }
}

/** ".nomedia" rule: a folder is skipped when it, or any folder above it, contains a ".nomedia" file. */
object Nomedia {
    /** Pure check (unit-tested): is [folder] equal to or inside one of [marked]? */
    fun inside(folder: String, marked: Set<String>): Boolean {
        if (marked.isEmpty()) return false
        var f: String? = folder
        while (!f.isNullOrEmpty()) {
            if (f in marked) return true
            f = f.substringBeforeLast('/', "").ifEmpty { null }
        }
        return false
    }

    /** Looks for .nomedia in each video folder and its parents (stops at the storage root). Runs on IO. */
    fun find(folders: Set<String>): Set<String> {
        val checked = HashMap<String, Boolean>()
        val out = HashSet<String>()
        for (start in folders) {
            var f: File? = File(start)
            while (f != null && f.path.count { it == '/' } > 3) {
                val has = checked.getOrPut(f.path) { File(f, ".nomedia").exists() }
                if (has) out += f.path
                f = f.parentFile
            }
        }
        return out
    }
}

const val SEED_ROOT = "/storage/emulated/0/Seed/"
