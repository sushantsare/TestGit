package com.sushant.saveone.data

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.util.Log
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File

enum class LoadState { LOADING, READY }

data class StatusState(
    val load: LoadState = LoadState.LOADING,
    val items: List<StatusItem> = emptyList(),
    val connected: Set<Source> = emptySet(),
    val lost: Set<Source> = emptySet(),
    val lastScan: Long = 0,
)

sealed interface SaveResult {
    data class Saved(val item: SavedItem) : SaveResult
    data class AlreadySaved(val item: SavedItem) : SaveResult
    data class Failed(val reason: String) : SaveResult
}

sealed interface DeleteResult {
    data class Done(val ids: List<Long>) : DeleteResult
    /** Android wants the user to confirm (files created before a reinstall). */
    data class NeedsConfirm(val sender: IntentSender, val ids: List<Long>) : DeleteResult
}

/** Progress of the one-time "bring over your Saveo saves" copy. */
data class ImportProgress(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val added: Int = 0, val finished: Boolean = false)

class Repository(
    private val ctx: Context,
    val db: SaveOneDb,
    val prefs: Prefs,
    val diagnostics: Diagnostics,
    private val scope: kotlinx.coroutines.CoroutineScope,
) {
    val scanner = StatusScanner(ctx, prefs)
    val saver = MediaStoreSaver(ctx)
    private val dao get() = db.dao()
    private val saveLock = Mutex()

    private val _status = MutableStateFlow(StatusState())
    val status: StateFlow<StatusState> = _status.asStateFlow()

    val saved: Flow<List<SavedItem>> = dao.observeSaved()
    val bin: Flow<List<SavedItem>> = dao.observeBin()
    val savedKeys: Flow<Set<String>> = saved.map { list -> list.mapTo(HashSet()) { it.matchKey } }

    /** Keys of statuses being saved right now (to show a spinner in the save button). */
    private val _saving = MutableStateFlow<Set<String>>(emptySet())
    val saving: StateFlow<Set<String>> = _saving.asStateFlow()

    private val durationCache = LruCache<String, Long>(800)

    private val scanLock = Mutex()
    private val keepLock = Mutex()
    private val keptDir get() = File(ctx.filesDir, "kept").apply { mkdirs() }

    /**
     * Reads every status folder, adds SaveOne's kept copies of statuses WhatsApp already deleted, publishes the
     * list, then (in the background) keeps a private copy of anything new.
     */
    suspend fun refresh(): ScanResult = withContext(Dispatchers.IO) {
        prefs.awaitReady()
        scanLock.withLock {
            val r = scanner.scan()
            val keepDays = prefs.current.keepDays
            val live = r.items
            val liveKeys = live.mapTo(HashSet()) { it.matchKey }
            val kept = if (keepDays > 0) keptItems(keepDays).filter { it.matchKey !in liveKeys } else emptyList()
            val all = (live + kept).sortedByDescending { it.modified }
            val prev = _status.value
            // Live watching scans every few seconds: only publish when something actually changed (no needless redraws).
            if (prev.load != LoadState.READY || prev.items != all || prev.connected != r.connected || prev.lost != r.lost)
                _status.value = StatusState(LoadState.READY, all, r.connected, r.lost, System.currentTimeMillis())
            if (keepDays > 0) scope.launch(Dispatchers.IO) { runCatching { keepNew(live) } }
            r.copy(items = all)
        }
    }

    private suspend fun keptItems(days: Int): List<StatusItem> {
        val cutoff = System.currentTimeMillis() - days * Formats.DAY
        return dao.allKept().filter { it.modified >= cutoff && File(it.path).exists() }.map {
            StatusItem(Uri.fromFile(File(it.path)), it.name, it.mediaKind, it.sourceEnum, it.modified, it.size, kept = true)
        }
    }

    /** Copies every finished status that isn't kept yet, and removes copies older than the chosen days. */
    suspend fun keepNew(items: List<StatusItem>) = withContext(Dispatchers.IO) {
        val days = prefs.current.keepDays
        keepLock.withLock {
            if (days <= 0) return@withLock
            val have = dao.allKept().associateBy { it.matchKey }
            for (it in items) {
                if (it.pending || it.kept || it.matchKey in have) continue
                val ext = MediaTypes.extension(it.name).ifBlank { if (it.kind == MediaKind.VIDEO) "mp4" else "jpg" }
                val f = File(keptDir, "${it.matchKey.hashCode().toUInt()}_${it.size}.$ext")
                runCatching {
                    saver.open(it.uri).use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                    if (f.length() != it.size) error("incomplete copy")
                    dao.insertKept(KeptStatus(it.matchKey, it.name, it.kind.name, it.source.name, it.modified, it.size, f.absolutePath, System.currentTimeMillis()))
                }.onFailure { f.delete() }
            }
            purgeKept(days)
        }
    }

    /** Removes kept copies older than [days] (all of them when Keep statuses is off). */
    suspend fun purgeKept(days: Int = prefs.current.keepDays) = withContext(Dispatchers.IO) {
        val before = if (days <= 0) Long.MAX_VALUE else System.currentTimeMillis() - days * Formats.DAY
        dao.keptOlderThan(before).forEach { File(it.path).delete(); dao.deleteKept(it.matchKey) }
    }

    /** Number of kept copies and the space they use (Settings / Diagnostics). */
    suspend fun keptUsage(): Pair<Int, Long> = withContext(Dispatchers.IO) {
        val files = keptDir.listFiles().orEmpty()
        dao.keptCount() to files.sumOf { it.length() }
    }

    /** Folder check. */
    suspend fun inspectFolders(): List<FolderReport> = withContext(Dispatchers.IO) { prefs.awaitReady(); scanner.inspect() }

    // ---- bring over saves from the older Saveo app ---------------------------------
    private val _import = MutableStateFlow(ImportProgress())
    val import: StateFlow<ImportProgress> = _import.asStateFlow()

    /** Copies every photo/video under the picked folder (Pictures › Saveo or Movies › Saveo) into SaveOne, private. */
    suspend fun importFrom(tree: Uri): Int = withContext(Dispatchers.IO) {
        val files = ArrayList<Pair<Uri, Triple<String, String?, Long>>>()
        val rootId = android.provider.DocumentsContract.getTreeDocumentId(tree)
        fun walk(parent: String, depth: Int) {
            val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
            val proj = arrayOf(
                android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            )
            ctx.contentResolver.query(children, proj, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2)
                    if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) { if (depth < 2) walk(id, depth + 1); continue }
                    if (!MediaTypes.isStatusFile(name, mime)) continue
                    files += android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id) to Triple(name, mime, if (c.isNull(3)) 0L else c.getLong(3))
                }
            }
        }
        walk(rootId, 0)
        importItems(files.map { (uri, meta) -> ImportSource(uri, meta.first, meta.second, savedAt = meta.third) })
    }

    /** One file to copy into the vault as a hidden save (from a picked folder, or sent by Saveo). */
    data class ImportSource(
        val uri: Uri, val name: String, val mime: String?, val savedAt: Long = 0L, val statusTime: Long = savedAt,
        val source: Source = Source.WHATSAPP, val durationMs: Long = -1L,
    )

    /** Copies each file into the private vault (same content is never saved twice) and reports progress. */
    suspend fun importItems(items: List<ImportSource>): Int = withContext(Dispatchers.IO) {
        _import.value = ImportProgress(running = true, total = items.size)
        var added = 0
        items.forEachIndexed { i, src ->
            val kind = MediaTypes.kindOf(src.name, src.mime) ?: MediaKind.IMAGE
            runCatching {
                saveLock.withLock {
                    val hash = saver.sha256(src.uri)
                    if (dao.byHash(hash) == null) {
                        val f = vaultFile(hash, src.name)
                        saver.open(src.uri).use { inp -> f.outputStream().use { o -> inp.copyTo(o) } }
                        val type = MediaTypes.mimeFor(src.name, kind)
                        val duration = if (kind != MediaKind.VIDEO) 0L else src.durationMs.takeIf { it > 0 } ?: saver.durationMs(Uri.fromFile(f))
                        val when_ = src.savedAt.takeIf { it > 0 } ?: System.currentTimeMillis()
                        dao.insert(SavedItem(
                            hash = hash, matchKey = matchKeyOf(src.name, f.length()), mediaUri = Uri.fromFile(f).toString(), kind = kind.name,
                            mime = type, source = src.source.name, originalName = src.name, sizeBytes = f.length(), durationMs = duration,
                            statusTime = src.statusTime.takeIf { it > 0 } ?: when_, savedAt = when_, visible = false,
                        ))
                        added++
                    }
                }
            }.onFailure { Log.w("SaveOne", "import failed for ${src.name}", it) }
            _import.value = ImportProgress(running = true, done = i + 1, total = items.size, added = added)
        }
        _import.value = ImportProgress(running = false, done = items.size, total = items.size, added = added, finished = true)
        added
    }

    /** Returns the statuses that were never seen before and remembers them as seen. */
    suspend fun markSeenAndGetNew(items: List<StatusItem>): List<StatusItem> = withContext(Dispatchers.IO) {
        val firstRun = dao.seenCount() == 0
        val seen = dao.seenKeys().toHashSet()
        val fresh = items.filter { it.matchKey !in seen }
        if (fresh.isNotEmpty()) dao.markSeen(fresh.map { Seen(it.matchKey, System.currentTimeMillis()) })
        if (firstRun) emptyList() else fresh
    }

    suspend fun durationOf(uri: Uri): Long {
        val k = uri.toString()
        durationCache.get(k)?.let { return it }
        val d = withContext(Dispatchers.IO) { saver.durationMs(uri) }
        durationCache.put(k, d)
        return d
    }

    fun cachedDuration(uri: Uri): Long? = durationCache.get(uri.toString())

    suspend fun save(item: StatusItem): SaveResult = withContext(Dispatchers.IO) {
        _saving.value = _saving.value + item.key
        try {
            saveLock.withLock { saveLocked(item) }
        } catch (e: Exception) {
            SaveResult.Failed(e.message ?: "Could not save")
        } finally {
            _saving.value = _saving.value - item.key
        }
    }

    private suspend fun saveLocked(item: StatusItem): SaveResult {
        if (item.pending) return SaveResult.Failed("still downloading in WhatsApp")
        val hash = saver.sha256(item.uri)
        dao.byHash(hash)?.let { existing ->
            if (existing.deletedAt == null && saver.exists(Uri.parse(existing.mediaUri))) return SaveResult.AlreadySaved(existing)
            if (existing.deletedAt != null && existing.binPath != null && File(existing.binPath).exists()) {
                return SaveResult.Saved(restoreInternal(existing))
            }
            dao.delete(existing.id) // stale row (file removed from the gallery) — save fresh
        }
        val mime = MediaTypes.mimeFor(item.name, item.kind)
        val toGallery = prefs.current.newSavesVisible
        val uri = if (toGallery) saver.insert({ saver.open(item.uri) }, item.name, item.kind, mime, item.modified, hash)
        else Uri.fromFile(vaultFile(hash, item.name).also { f -> saver.open(item.uri).use { i -> f.outputStream().use { o -> i.copyTo(o) } } })
        val duration = if (item.kind == MediaKind.VIDEO) (cachedDuration(item.uri) ?: saver.durationMs(item.uri)) else 0L
        val row = SavedItem(
            hash = hash, matchKey = item.matchKey, mediaUri = uri.toString(), kind = item.kind.name, mime = mime,
            source = item.source.name, originalName = item.name, sizeBytes = item.size, durationMs = duration,
            statusTime = item.modified, savedAt = System.currentTimeMillis(), visible = toGallery,
        )
        val id = dao.insert(row)
        diagnostics.count(Diagnostics.SAVED)
        return SaveResult.Saved(row.copy(id = id))
    }

    /** Saves many; returns (newly saved, already saved, failed). */
    suspend fun saveAll(items: List<StatusItem>): Triple<Int, Int, Int> {
        var ok = 0; var dup = 0; var fail = 0
        for (it in items) when (save(it)) {
            is SaveResult.Saved -> ok++
            is SaveResult.AlreadySaved -> dup++
            is SaveResult.Failed -> fail++
        }
        return Triple(ok, dup, fail)
    }

    /** Moves saved items to the recycle bin: a private copy is kept, the gallery copy is removed. */
    suspend fun moveToBin(ids: List<Long>): DeleteResult = withContext(Dispatchers.IO) {
        val binDir = File(ctx.filesDir, "bin").apply { mkdirs() }
        val needOk = ArrayList<Uri>()
        val needIds = ArrayList<Long>()
        val done = ArrayList<Long>()
        var recoverable: IntentSender? = null
        for (id in ids) {
            val it = dao.byId(id) ?: continue
            if (it.deletedAt != null) continue
            val uri = Uri.parse(it.mediaUri)
            val ext = MediaTypes.extension(it.originalName).ifBlank { "bin" }
            val copy = File(binDir, "${it.id}.$ext")
            if (!copy.exists()) runCatching { saver.open(uri).use { input -> copy.outputStream().use { o -> input.copyTo(o) } } }
            if (!copy.exists()) { // file already gone from the gallery: just drop the row
                dao.delete(it.id); done += it.id; continue
            }
            try {
                saver.delete(uri)
                dao.update(it.copy(deletedAt = System.currentTimeMillis(), binPath = copy.absolutePath))
                done += it.id
            } catch (e: SecurityException) {
                needOk += uri; needIds += it.id
                if (Build.VERSION.SDK_INT == 29 && e is RecoverableSecurityException) recoverable = e.userAction.actionIntent.intentSender
            }
        }
        if (needOk.isNotEmpty()) {
            val sender = if (Build.VERSION.SDK_INT >= 30) MediaStore.createDeleteRequest(ctx.contentResolver, needOk).intentSender else recoverable
            if (sender != null) return@withContext DeleteResult.NeedsConfirm(sender, needIds)
        }
        DeleteResult.Done(done)
    }

    /** Called after the user allowed Android's delete prompt. */
    suspend fun confirmDeleted(ids: List<Long>) = withContext(Dispatchers.IO) {
        for (id in ids) {
            val it = dao.byId(id) ?: continue
            val uri = Uri.parse(it.mediaUri)
            if (saver.exists(uri)) runCatching { saver.delete(uri) }
            if (!saver.exists(uri)) {
                val ext = MediaTypes.extension(it.originalName).ifBlank { "bin" }
                dao.update(it.copy(deletedAt = System.currentTimeMillis(), binPath = File(File(ctx.filesDir, "bin"), "${it.id}.$ext").absolutePath))
            }
        }
    }

    suspend fun restore(ids: List<Long>) = withContext(Dispatchers.IO) {
        for (id in ids) dao.byId(id)?.let { runCatching { restoreInternal(it) } }
    }

    private val vaultDir get() = File(ctx.filesDir, "vault").apply { mkdirs() }

    private fun vaultFile(hash: String, name: String): File =
        File(vaultDir, "${hash.take(16)}.${MediaTypes.extension(name).ifBlank { "bin" }}")

    /**
     * Moves saved items into the Gallery (visible) or back into SaveOne's private vault (hidden).
     * A move, never a copy. Returns NeedsConfirm if Android wants the user's OK to remove a Gallery file.
     */
    suspend fun setVisible(ids: List<Long>, visible: Boolean): DeleteResult = withContext(Dispatchers.IO) {
        val done = ArrayList<Long>()
        val needOk = ArrayList<Uri>(); val needIds = ArrayList<Long>()
        var recoverable: IntentSender? = null
        for (id in ids) {
            val it = dao.byId(id) ?: continue
            if (it.deletedAt != null || it.visible == visible) continue
            val cur = Uri.parse(it.mediaUri)
            try {
                if (visible) {
                    val uri = saver.insert({ saver.open(cur) }, it.originalName, it.mediaKind, it.mime, it.statusTime, it.hash)
                    dao.update(it.copy(mediaUri = uri.toString(), visible = true))
                    if (cur.scheme == "file") File(cur.path!!).delete()
                    done += id
                } else {
                    val f = vaultFile(it.hash, it.originalName)
                    if (!f.exists() || f.length() == 0L) saver.open(cur).use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                    try {
                        saver.delete(cur)
                        dao.update(it.copy(mediaUri = Uri.fromFile(f).toString(), visible = false))
                        done += id
                    } catch (e: SecurityException) {
                        needOk += cur; needIds += id
                        if (Build.VERSION.SDK_INT == 29 && e is RecoverableSecurityException) recoverable = e.userAction.actionIntent.intentSender
                    }
                }
            } catch (_: Exception) { /* skip this one; others continue */ }
        }
        if (needOk.isNotEmpty()) {
            val sender = if (Build.VERSION.SDK_INT >= 30) MediaStore.createDeleteRequest(ctx.contentResolver, needOk).intentSender else recoverable
            if (sender != null) return@withContext DeleteResult.NeedsConfirm(sender, needIds)
        }
        DeleteResult.Done(done)
    }

    /** After the user allowed Android's prompt while hiding: finish the move into the vault. */
    suspend fun confirmHidden(ids: List<Long>) = withContext(Dispatchers.IO) {
        for (id in ids) {
            val it = dao.byId(id) ?: continue
            val cur = Uri.parse(it.mediaUri)
            if (!saver.exists(cur)) dao.update(it.copy(mediaUri = Uri.fromFile(vaultFile(it.hash, it.originalName)).toString(), visible = false))
        }
    }

    suspend fun hiddenIds(): List<Long> = withContext(Dispatchers.IO) { dao.hiddenIds() }

    private suspend fun restoreInternal(item: SavedItem): SavedItem {
        val path = item.binPath ?: error("Missing bin file")
        val f = File(path)
        if (!item.visible) {
            val dest = vaultFile(item.hash, item.originalName)
            if (!f.renameTo(dest)) { f.inputStream().use { i -> dest.outputStream().use { o -> i.copyTo(o) } }; f.delete() }
            val restored = item.copy(mediaUri = Uri.fromFile(dest).toString(), deletedAt = null, binPath = null, savedAt = System.currentTimeMillis())
            dao.update(restored)
            return restored
        }
        val uri = saver.insert({ f.inputStream() }, item.originalName, item.mediaKind, item.mime, item.statusTime, item.hash)
        val restored = item.copy(mediaUri = uri.toString(), deletedAt = null, binPath = null, savedAt = System.currentTimeMillis())
        dao.update(restored)
        f.delete()
        return restored
    }

    suspend fun deleteForever(ids: List<Long>) = withContext(Dispatchers.IO) {
        for (id in ids) dao.byId(id)?.let { it.binPath?.let { p -> File(p).delete() }; dao.delete(it.id) }
    }

    suspend fun purgeBin(now: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        dao.binOlderThan(now - Formats.BIN_DAYS * Formats.DAY).forEach { it.binPath?.let { p -> File(p).delete() }; dao.delete(it.id) }
    }

    /** Removes saved rows whose gallery file was deleted outside SaveOne (e.g. in the Gallery app). */
    suspend fun reconcileSaved() = withContext(Dispatchers.IO) {
        dao.allSaved().forEach { if (!saver.exists(Uri.parse(it.mediaUri))) dao.delete(it.id) }
    }

    /** Copies a status into the share cache so other apps can read it. Gallery items are shared directly, hidden ones via FileProvider. */
    suspend fun shareableCopy(item: StatusItem): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > Formats.DAY }?.forEach { it.delete() }
        val f = File(dir, item.name)
        if (!f.exists() || f.length() != item.size) saver.open(item.uri).use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        f
    }

    // ---- test helpers -----------------------------------------------------
    suspend fun testInsertSaved(item: SavedItem): Long = dao.insert(item)
}
