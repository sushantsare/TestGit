package com.sushant.saveone.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import java.io.File

/** Result of one scan of every connected WhatsApp status folder. */
data class ScanResult(
    val items: List<StatusItem>,
    /** Sources that are set up and readable. */
    val connected: Set<Source>,
    /** Sources that were set up but can no longer be read (permission lost / folder gone). */
    val lost: Set<Source>,
)

/** Why a file in a status folder is or isn't shown (Folder check). */
enum class Verdict { SHOWN, SAVING, HELPER, NOT_MEDIA, EMPTY }

/** One file exactly as WhatsApp left it in a status folder. */
data class FolderEntry(val name: String, val size: Long, val modified: Long, val mime: String?, val verdict: Verdict)

/** Folder check: what one WhatsApp status folder holds right now. */
data class FolderReport(val source: Source, val state: State, val where: String, val entries: List<FolderEntry>) {
    enum class State { CONNECTED, NOT_CONNECTED, LOST, NOT_FOUND }
    val shown: Int get() = entries.count { it.verdict == Verdict.SHOWN || it.verdict == Verdict.SAVING }
}

/** A raw directory entry before it is judged. */
private data class Raw(val uri: Uri, val name: String, val mime: String?, val size: Long, val modified: Long)

/**
 * Reads WhatsApp's status folders.
 * - Android 11+: through the folder the user allowed once with the system folder picker (SAF tree).
 * - Android 8–10: directly from storage with READ_EXTERNAL_STORAGE (new and old WhatsApp folder locations).
 * Nothing that WhatsApp put there as a photo or video is ever skipped: files still being written show with a
 * "Saving…" badge (StatusItem.pending) instead of being left out.
 */
class StatusScanner(private val ctx: Context, private val prefs: Prefs) {

    fun usesFolderPicker(): Boolean = Build.VERSION.SDK_INT >= 30

    fun hasLegacyPermission(): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** Size of every file at the previous scan, to notice files WhatsApp is still writing. */
    private val lastSizes = HashMap<String, Long>()

    fun scan(now: Long = System.currentTimeMillis()): ScanResult {
        val items = ArrayList<StatusItem>()
        val connected = HashSet<Source>()
        val lost = HashSet<Source>()
        for ((source, raws) in listAll(connected, lost)) {
            for (r in raws) {
                val v = verdictOf(r, now)
                if (v != Verdict.SHOWN && v != Verdict.SAVING) continue
                val kind = MediaTypes.kindOf(r.name, r.mime) ?: continue
                items += StatusItem(r.uri, r.name, kind, source, r.modified, r.size, pending = v == Verdict.SAVING)
            }
        }
        synchronized(lastSizes) {
            lastSizes.clear()
            items.forEach { lastSizes[it.key] = it.size }
        }
        return ScanResult(items.distinctBy { it.key }.sortedByDescending { it.modified }, connected, lost)
    }

    /** Folder check: every file in every status folder, with the reason it is shown or not. */
    fun inspect(now: Long = System.currentTimeMillis()): List<FolderReport> {
        val out = ArrayList<FolderReport>()
        val folders = prefs.folders.value
        val test = prefs.testDir
        for (source in Source.entries) {
            val connected = HashSet<Source>(); val lost = HashSet<Source>()
            val raws = listSource(source, folders[source], test, connected, lost)
            val state = when {
                source in lost -> FolderReport.State.LOST
                source in connected -> FolderReport.State.CONNECTED
                usesFolderPicker() && folders[source] == null && test == null -> FolderReport.State.NOT_CONNECTED
                else -> FolderReport.State.NOT_FOUND
            }
            val where = folders[source]?.let { describe(it) } ?: source.relativePaths.firstOrNull().orEmpty()
            out += FolderReport(source, state, where, raws.map { FolderEntry(it.name, it.size, it.modified, it.mime, verdictOf(it, now)) }.sortedByDescending { it.modified })
        }
        return out
    }

    private fun verdictOf(r: Raw, now: Long): Verdict = when {
        r.name.isBlank() || r.name.startsWith(".") || r.name.endsWith(".tmp") -> Verdict.HELPER
        MediaTypes.kindOf(r.name, r.mime) == null -> Verdict.NOT_MEDIA
        r.size <= 0L -> if (now - r.modified < STILL_WRITING_MS) Verdict.SAVING else Verdict.EMPTY
        isGrowing(r, now) -> Verdict.SAVING
        else -> Verdict.SHOWN
    }

    /** Still being written: the size changed since the last scan and the file was touched a moment ago. */
    private fun isGrowing(r: Raw, now: Long): Boolean {
        val before = synchronized(lastSizes) { lastSizes[r.uri.toString()] }
        val age = now - r.modified
        // never seen before and touched this very moment: wait one scan before calling it ready
        if (before == null) return age in 0 until JUST_WRITTEN_MS
        return before != r.size && age < STILL_WRITING_MS
    }

    private fun listAll(connected: MutableSet<Source>, lost: MutableSet<Source>): List<Pair<Source, List<Raw>>> {
        val folders = prefs.folders.value
        val test = prefs.testDir
        return Source.entries.map { s -> s to listSource(s, folders[s], test, connected, lost) }
    }

    private fun listSource(source: Source, ref: String?, test: String?, connected: MutableSet<Source>, lost: MutableSet<Source>): List<Raw> {
        if (test != null) {
            val d = File(test, source.name)
            if (File(test, "LOST_${source.name}").exists()) { lost += source; return emptyList() }
            if (!d.isDirectory) return emptyList()
            connected += source
            return listFileDir(d)
        }
        if (ref != null && (usesFolderPicker() || source == Source.DUAL)) {
            val r = runCatching { listTree(ref) }.getOrNull()
            if (r == null) { lost += source; return emptyList() }
            connected += source
            return r
        }
        if (usesFolderPicker()) return emptyList()
        if (!hasLegacyPermission()) { if (ref != null) lost += source; return emptyList() }
        val root = Environment.getExternalStorageDirectory()
        val dirs = source.relativePaths.map { File(root, it) }.filter { it.isDirectory }
        if (dirs.isEmpty()) return emptyList()
        connected += source
        return dirs.flatMap { listFileDir(it) }
    }

    /** Which sources have a status folder on this phone (Android 8–10 only). */
    fun legacyAvailable(source: Source): Boolean {
        val root = Environment.getExternalStorageDirectory()
        return source.relativePaths.any { File(root, it).isDirectory }
    }

    private fun listFileDir(dir: File): List<Raw> =
        (dir.listFiles() ?: emptyArray()).filter { it.isFile }.map { Raw(Uri.fromFile(it), it.name, null, it.length(), it.lastModified()) }

    /** Returns null if the folder can no longer be read. */
    private fun listTree(ref: String): List<Raw>? {
        val (tree, docId) = parseRef(ref)
        val granted = ctx.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }
        if (!granted) return null
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val proj = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE,
        )
        val out = ArrayList<Raw>()
        val c = ctx.contentResolver.query(children, proj, null, null, null) ?: return null
        c.use {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val name = it.getString(1) ?: continue
                val mime = it.getString(2)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                val size = if (it.isNull(4)) 0L else it.getLong(4)
                val modified = if (it.isNull(3)) 0L else it.getLong(3)
                out += Raw(DocumentsContract.buildDocumentUriUsingTree(tree, id), name, mime, size, modified)
            }
        }
        return out
    }

    /** "Android/media/com.whatsapp/WhatsApp/Media/.Statuses" from a stored folder reference. */
    private fun describe(ref: String): String = runCatching {
        val (_, docId) = parseRef(ref)
        docId.substringAfter(':')
    }.getOrDefault("")

    /**
     * Checks a folder the user picked. Accepts the .Statuses folder itself, or a parent
     * (Media / WhatsApp / com.whatsapp) that contains it. Returns the stored reference or null.
     */
    fun resolvePicked(tree: Uri): String? {
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        if (rootId.trimEnd('/').endsWith(".Statuses")) return tree.toString()
        // Walk down at most 4 levels looking for ".Statuses"
        var frontier = listOf(rootId)
        repeat(4) {
            val next = ArrayList<String>()
            for (parent in frontier) {
                val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
                val c = runCatching {
                    ctx.contentResolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)
                }.getOrNull() ?: continue
                c.use {
                    while (it.moveToNext()) {
                        val id = it.getString(0) ?: continue
                        val name = it.getString(1) ?: ""
                        if (it.getString(2) != DocumentsContract.Document.MIME_TYPE_DIR) continue
                        if (name == ".Statuses") return "$tree\n$id"
                        if (name in WALK_NAMES) next += id
                    }
                }
            }
            frontier = next
            if (frontier.isEmpty()) return null
        }
        return null
    }

    companion object {
        /** A file touched within this time may still be being written by WhatsApp. */
        const val STILL_WRITING_MS = 15_000L
        const val JUST_WRITTEN_MS = 2_000L
        private val WALK_NAMES = setOf("Media", "WhatsApp", "WhatsApp Business", "com.whatsapp", "com.whatsapp.w4b", "media", "Android")

        fun parseRef(ref: String): Pair<Uri, String> {
            val parts = ref.split('\n')
            val tree = Uri.parse(parts[0])
            val docId = parts.getOrNull(1) ?: DocumentsContract.getTreeDocumentId(tree)
            return tree to docId
        }

        /** Where the folder picker should open, so the user only has to tap "Use this folder". */
        fun initialUri(source: Source): Uri? {
            val path = source.relativePaths.firstOrNull() ?: return null
            return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$path")
        }
    }
}
