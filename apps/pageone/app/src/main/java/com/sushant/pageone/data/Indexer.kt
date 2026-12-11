package com.sushant.pageone.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sushant.pageone.PageOneApp
import com.sushant.pageone.pdf.Ocr
import com.sushant.pageone.pdf.PdfTools
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

data class IndexProgress(val running: Boolean = false, val done: Int = 0, val total: Int = 0)

/** OCR running for one PDF right now (shown as the "Reading text · page X of N" pill). */
data class OcrRun(val fingerprint: String, val done: Int, val total: Int, val page: Int)

/** One PDF with the pages where the words were found. */
data class DocHits(val fingerprint: String, val ref: DocRef, val folderLabel: String, val pages: List<PageHit>, val inTitle: Boolean)

/**
 * Keeps the text of every PDF on the phone searchable. Pages with real text are read right away (cheap);
 * scanned pages are read by OCR — automatically while charging, or straight away from "Read text".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Indexer(private val context: Context, private val db: PageOneDb, private val prefs: Prefs, private val scope: CoroutineScope) {
    private val dao get() = db.index()
    private val one = Dispatchers.IO.limitedParallelism(1)
    private val lock = Mutex()

    private val _progress = MutableStateFlow(IndexProgress())
    val progress: StateFlow<IndexProgress> = _progress.asStateFlow()
    private val _ocr = MutableStateFlow<OcrRun?>(null)
    val ocr: StateFlow<OcrRun?> = _ocr.asStateFlow()
    private var ocrJob: Job? = null
    val states = dao.statesFlow()
    fun stateFlow(fp: String) = dao.stateFlow(fp)

    /** Text of every PDF in the library that isn't indexed yet. Safe to call often. */
    fun indexAll(pdfs: List<PdfEntity>) {
        scope.launch(one) {
            lock.withLock {
                val known = dao.states().associateBy { it.fingerprint }
                val todo = pdfs.filter { it.fingerprint.isNotEmpty() && it.pages > 0 && it.fingerprint !in known }.distinctBy { it.fingerprint }
                if (todo.isEmpty()) { scheduleOcr(); return@withLock }
                _progress.value = IndexProgress(true, 0, todo.size)
                todo.forEachIndexed { i, p ->
                    if (!coroutineContext.isActive) return@withLock
                    indexFile(File(p.path), p.fingerprint, null)
                    _progress.value = IndexProgress(true, i + 1, todo.size)
                }
                _progress.value = IndexProgress(false, todo.size, todo.size)
                scheduleOcr()
            }
        }
    }

    /** Index one open PDF (opened from another app, or a fresh copy). */
    fun indexOne(file: File, fingerprint: String, password: String?) {
        scope.launch(one) { lock.withLock { if (dao.state(fingerprint) == null) indexFile(file, fingerprint, password) } }
    }

    private suspend fun indexFile(file: File, fp: String, password: String?) {
        runCatching {
            PdfTools.load(file, password).use { d ->
                val n = d.numberOfPages
                val strip = PDFTextStripper().apply { sortByPosition = false }
                val rows = ArrayList<PageTextEntity>()
                val scans = ArrayList<Int>()
                val info = d.documentInformation
                val meta = listOfNotNull(info?.title, info?.author, info?.subject).filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) rows += PageTextEntity(fingerprint = fp, page = -1, text = meta)
                for (i in 0 until n) {
                    strip.startPage = i + 1; strip.endPage = i + 1
                    val t = runCatching { strip.getText(d) }.getOrDefault("").trim()
                    if (t.count { !it.isWhitespace() } < 8) scans += i
                    else rows += PageTextEntity(fingerprint = fp, page = i, text = t)
                    if (rows.size >= 40) { dao.putPages(rows.toList()); rows.clear() }
                }
                if (rows.isNotEmpty()) dao.putPages(rows)
                dao.putState(IndexStateEntity(fp, file.path, n, scans.joinToString(","), 0, false, System.currentTimeMillis()))
            }
        }.onFailure {
            Log.w(TAG, "index ${file.name}: ${it.message}")
            // protected or damaged: remember it so it isn't retried every time
            dao.putState(IndexStateEntity(fp, file.path, -1, "", 0, true, System.currentTimeMillis()))
        }
    }

    // ---------- search ----------

    suspend fun search(query: String, lib: Library): List<DocHits> = withContext(Dispatchers.IO) {
        val q = FtsQuery.of(query) ?: return@withContext emptyList()
        var hits = runCatching { dao.search(q) }.getOrElse { Log.w(TAG, "fts: ${it.message}"); emptyList() }
        if (hits.isEmpty() && query.any { it.code > 127 }) {
            val words = FtsQuery.words(query)
            hits = runCatching { dao.searchLike(words.maxByOrNull { it.length } ?: return@withContext emptyList()) }.getOrDefault(emptyList())
                .filter { r -> words.all { r.text.contains(it, ignoreCase = true) } }
                .map { PageHit(it.fingerprint, it.page, FtsQuery.snippet(it.text, words)) }
        }
        val byFp = hits.groupBy { it.fingerprint }
        val pdfs = lib.pdfs.value.filter { it.fingerprint.isNotEmpty() }.groupBy { it.fingerprint }
        val recents = lib.recents.value.associateBy { it.fingerprint }
        byFp.mapNotNull { (fp, pages) ->
            val p = pdfs[fp]?.firstOrNull()
            val ref = when {
                p != null -> DocRef.ofFile(p.path)
                recents[fp] != null -> recents[fp]!!.let { DocRef(it.uri, it.path, it.name) }
                else -> return@mapNotNull null
            }
            val label = p?.let { File(it.folder).name } ?: "Opened from another app"
            DocHits(fp, ref, label, pages.filter { it.page >= 0 }, pages.any { it.page < 0 })
        }.sortedByDescending { it.pages.size + if (it.inTitle) 100 else 0 }
    }

    // ---------- OCR ----------

    fun scanPagesOf(s: IndexStateEntity?): List<Int> = s?.scanPages?.split(',')?.mapNotNull { it.toIntOrNull() } ?: emptyList()

    /** True when this PDF still has scanned pages nobody has read. */
    fun needsOcr(s: IndexStateEntity?): Boolean = s != null && s.pages > 0 && s.ocrDone < scanPagesOf(s).size

    /** "Read text" in the reader: read this PDF's scanned pages now, with a progress pill. */
    fun readNow(file: File, fp: String, password: String?) {
        if (ocrJob?.isActive == true && _ocr.value?.fingerprint == fp) return
        ocrJob = scope.launch(Dispatchers.IO) {
            lock.withLock {
                if (dao.state(fp) == null) indexFile(file, fp, password)
                val s = dao.state(fp)?.copy(skipOcr = false) ?: return@withLock
                dao.putState(s)
                ocrFile(file, s, password, foreground = true)
            }
            _ocr.value = null
        }
    }

    fun stopReading() { ocrJob?.cancel(); _ocr.value = null }

    suspend fun notNow(fp: String) { dao.state(fp)?.let { dao.putState(it.copy(skipOcr = true)) } }

    /** Called by the background worker: read every pending scan until done or stopped. */
    suspend fun ocrPending(stopped: () -> Boolean) {
        if (!prefs.state.value.autoOcr) return
        for (s in dao.states()) {
            if (stopped()) return
            if (!needsOcr(s) || s.skipOcr) continue
            val f = File(s.path); if (!f.canRead()) continue
            lock.withLock { ocrFile(f, dao.state(s.fingerprint) ?: s, null, foreground = false, stopped) }
        }
    }

    /** Settings → "Read now": every pending scan, now, in the app. */
    fun readAllNow() {
        if (ocrJob?.isActive == true) return
        ocrJob = scope.launch(Dispatchers.IO) {
            for (s in dao.states()) {
                if (!isActive) break
                if (!needsOcr(s)) continue
                val f = File(s.path); if (!f.canRead()) continue
                lock.withLock { ocrFile(f, dao.state(s.fingerprint) ?: s, null, foreground = true) }
            }
            _ocr.value = null
        }
    }

    private suspend fun ocrFile(file: File, s: IndexStateEntity, password: String?, foreground: Boolean, stopped: () -> Boolean = { false }) {
        val pages = scanPagesOf(s)
        if (s.ocrDone >= pages.size) return
        val src = if (password != null) runCatching { PdfTools.decryptCopy(context, file, password) }.getOrNull() ?: return else file
        runCatching {
            ParcelFileDescriptor.open(src, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { r ->
                    var done = s.ocrDone
                    for (k in s.ocrDone until pages.size) {
                        if (stopped() || !coroutineContext.isActive) break
                        val pg = pages[k]
                        if (foreground) _ocr.value = OcrRun(s.fingerprint, k, pages.size, pg)
                        val lines = runCatching { r.openPage(pg).use { Ocr.read(it) } }.getOrDefault(emptyList())
                        val text = lines.joinToString("\n") { it.text }
                        val row = dao.rowOf(s.fingerprint, pg) ?: 0
                        dao.putPages(listOf(PageTextEntity(id = row, fingerprint = s.fingerprint, page = pg, text = text, ocr = true, lines = Ocr.encode(lines))))
                        done = k + 1
                        dao.putState(s.copy(ocrDone = done, skipOcr = false))
                    }
                    if (foreground) _ocr.value = OcrRun(s.fingerprint, done, pages.size, pages.getOrElse(done - 1) { 0 })
                }
            }
        }.onFailure { Log.w(TAG, "ocr ${file.name}: ${it.message}") }
        changed.value++
    }

    /** Bumps when OCR adds text, so open readers refresh find and selection. */
    val changed = MutableStateFlow(0)

    suspend fun ocrLines(fp: String, page: Int) = dao.page(fp, page)?.takeIf { it.ocr }?.let { Ocr.decode(it.lines) } ?: emptyList()

    fun scheduleOcr() {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!prefs.state.value.autoOcr) { wm.cancelUniqueWork(WORK); return }
        scope.launch(Dispatchers.IO) {
            if (dao.states().none { needsOcr(it) && !it.skipOcr }) return@launch
            val req = OneTimeWorkRequestBuilder<OcrWorker>()
                .setConstraints(Constraints.Builder().setRequiresCharging(true).setRequiresBatteryNotLow(true).build())
                .build()
            wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.KEEP, req)
        }
    }

    suspend fun clear() { dao.clearPages(); dao.clearStates() }

    companion object {
        private const val TAG = "PageOneIndex"
        const val WORK = "pageone_ocr"
    }
}

/** Reads scanned PDFs while the phone charges. Stops cleanly when unplugged; resumes next time. */
class OcrWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as PageOneApp
        app.indexer.ocrPending { isStopped }
        return Result.success()
    }
}
