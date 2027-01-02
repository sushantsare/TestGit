package com.sushant.pageone.ui.reader

import android.app.Application
import android.graphics.PointF
import android.graphics.RectF
import android.util.Log
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.pageone.PageOneApp
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Library
import com.sushant.pageone.data.Outputs
import com.sushant.pageone.pdf.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File

sealed class Status {
    data object Loading : Status()
    data class NeedPassword(val wrong: Boolean) : Status()
    data class Failed(val message: String) : Status()
    data object Ready : Status()
}

enum class Mode { READ, FIND, ANNOTATE }
enum class Sheet { NONE, PAGES, CONTENTS, BOOKMARKS, OPTIONS, RESULTS, MARKS, TRANSLATE, SIDE }
enum class SaveMode { REPLACE, TO_PHONE, TO_URI }
enum class StampKind { WATERMARK, NUMBERS, PASSWORD }
data class StampJob(val watermark: WatermarkSpec? = null, val numbers: NumberSpec? = null, val lock: PasswordSpec? = null, val removeWatermark: Boolean = false) {
    val suffix get() = when { watermark != null || removeWatermark -> "watermarked"; numbers != null -> "numbered"; lock?.remove == true -> "unlocked"; lock != null -> "locked"; else -> "edited" }
}

data class Hit(val page: Int, val rects: List<RectF>, val snippet: String)

data class Selection(val page: Int, val text: String, val rects: List<RectF>, val start: PointF, val end: PointF)

const val MIN_ZOOM = 0.25f
const val MAX_ZOOM = 8f

class ReaderVm(app: Application, initial: DocRef, private val startPage: Int = -1, private val startFind: String = "") : AndroidViewModel(app) {
    private val a = app as PageOneApp
    val lib: Library = a.library
    var ref by mutableStateOf(initial)
        private set
    var status by mutableStateOf<Status>(Status.Loading)
        private set
    var doc by mutableStateOf<PdfDoc?>(null)
        private set
    var page by mutableIntStateOf(0)
    var restore by mutableStateOf<Pair<Int, Float>?>(null)          // page + zoom to jump to once after opening
    var chrome by mutableStateOf(true)
    var mode by mutableStateOf(Mode.READ)
    /** Bumps when OCR adds text to this PDF. */
    var textVersion by mutableStateOf(0)
    var sheet by mutableStateOf(Sheet.NONE)
    var rotation by mutableIntStateOf(0)
    var reflow by mutableStateOf(false)
    var lockRotation by mutableStateOf(false)
    var zoom by mutableFloatStateOf(1f)
    /** The zoom the page images were last drawn sharp at; follows [zoom] once a gesture settles. */
    var renderZoom by mutableFloatStateOf(1f)
    /** Uptime of the last touch with two or more fingers, so a pinch is never read as a tap. */
    var lastMultiTouch = 0L
    fun touchIsTap() = android.os.SystemClock.uptimeMillis() - lastMultiTouch > 350
    /** Set by the screen: double-tap zoom around a point on a page. */
    /** Set by the screen: scroll to a page (0-based). */
    var goTo: ((Int) -> Unit)? = null
    /** Set by the screen: double-tap zoom around a point given in root coordinates. */
    var doubleTap: ((androidx.compose.ui.geometry.Offset) -> Unit)? = null
    private var password: String? = null

    // find
    var query by mutableStateOf("")
    var matchCase by mutableStateOf(false)
    var wholeWord by mutableStateOf(false)
    val hits = mutableStateListOf<Hit>()
    var hitIndex by mutableIntStateOf(-1)
    var searching by mutableStateOf(false)
    var searchDone by mutableStateOf(false)
    private var searchJob: Job? = null

    // selection
    var selection by mutableStateOf<Selection?>(null)

    // annotate
    val history = AnnotHistory()
    var annotVersion by mutableIntStateOf(0)
    var tool by mutableStateOf(Tool.HIGHLIGHT)
    /** Options panel (colours, size, highlight/underline) for the selected tool; opens on a second tap. */
    var toolOptions by mutableStateOf(false)
    /** Highlighter style: false = highlight behind the words, true = underline them. */
    var underlineStyle by mutableStateOf(false)
    var penWidth by mutableFloatStateOf(2.2f)
    var hlWidth by mutableFloatStateOf(14f)
    var color by mutableIntStateOf(0xFFF6D23C.toInt())
    var penColor by mutableIntStateOf(0xFF1F4FBF.toInt())
    var draft by mutableStateOf<Annot.Ink?>(null)
    var showSave by mutableStateOf(false)
    var saving by mutableStateOf(false)
    var noteAt by mutableStateOf<Pair<Int, PointF>?>(null)

    // forms
    var fields by mutableStateOf<List<FormField>>(emptyList())
    val formValues = mutableStateMapOf<String, String>()
    val formChecks = mutableStateMapOf<String, Boolean>()
    val hasUnsaved get() = history.all.isNotEmpty() || formValues.isNotEmpty() || formChecks.isNotEmpty()

    // contents
    var outline by mutableStateOf<List<OutlineItem>?>(null)
    val fingerprint get() = doc?.fingerprint ?: ""
    val bookmarks: StateFlow<List<Int>> get() = _bookmarks
    private val _bookmarks = MutableStateFlow<List<Int>>(emptyList())
    private var bmJob: Job? = null

    // read aloud
    val speech = Speech(app)

    // scanned PDFs: OCR offer card and progress
    private val ix = (app as com.sushant.pageone.PageOneApp).indexer
    var indexState by mutableStateOf<com.sushant.pageone.data.IndexStateEntity?>(null)
    var scanCard by mutableStateOf(false)
    private var scanCardDismissed = false
    val ocrRun get() = ix.ocr

    /** A scan worth offering to read: most pages have no text, or the page you're on doesn't. */
    private fun scanWorthOffering(): Boolean {
        val s = indexState ?: return false
        if (!ix.needsOcr(s) || scanCardDismissed) return false
        if (ix.ocr.value?.fingerprint == s.fingerprint) return false
        val scans = ix.scanPagesOf(s)
        return scans.size * 10 >= s.pages * 3 || page in scans
    }
    fun maybeOfferScan() { if (scanWorthOffering()) scanCard = true }
    fun readText() { val d = doc ?: return; scanCard = false; ix.readNow(d.sourceFile, d.fingerprint, password) }
    fun notNowScan() { scanCard = false; scanCardDismissed = true; val fp = fingerprint; viewModelScope.launch { ix.notNow(fp) } }
    fun stopReadingText() = ix.stopReading()

    private var startUsed = false

    // ---------- named bookmarks
    var bookmarkLabels by mutableStateOf<Map<Int, String>>(emptyMap())
    fun bookmarkName(p: Int): String? = bookmarkLabels[p]?.takeIf { it != "Page ${p + 1}" && it.isNotBlank() }
    var naming by mutableStateOf<Int?>(null)          // page whose bookmark is being named
    fun nameBookmark(p: Int, label: String) { val fp = fingerprint.ifEmpty { return }; viewModelScope.launch { lib.nameBookmark(fp, p, label) } }

    // ---------- My marks
    private var studyJob: Job? = null
    private var prevFp = ""
    private var moveStudyOnOpen = false
    var savedMarks by mutableStateOf<List<com.sushant.pageone.data.MarkEntity>>(emptyList())
    private var pendingMarks: List<com.sushant.pageone.data.MarkEntity> = emptyList()
    /** Saved marks plus the ones not saved yet (shown with "Not saved"). */
    fun allMarks(): List<Pair<com.sushant.pageone.data.MarkEntity, Boolean>> =
        savedMarks.map { it to true } + marksFrom(history.all).map { it to false }
    private fun marksFrom(list: List<Annot>): List<com.sushant.pageone.data.MarkEntity> = list.mapNotNull { an ->
        val now = System.currentTimeMillis()
        when (an) {
            is Annot.Mark -> com.sushant.pageone.data.MarkEntity(fingerprint = fingerprint, page = an.page, kind = if (an.underline) 1 else 0, color = an.color, text = an.text, createdAt = now)
            is Annot.Note -> com.sushant.pageone.data.MarkEntity(fingerprint = fingerprint, page = an.page, kind = 2, color = 0xFFF7D952.toInt(), text = an.text, createdAt = now)
            is Annot.Ink -> com.sushant.pageone.data.MarkEntity(fingerprint = fingerprint, page = an.page, kind = if (an.marker) 0 else 3, color = an.color, text = "", createdAt = now)
        }
    }
    /** Called right before edits are written: keep a list of them for "My marks" (texts for highlighter strokes looked up now). */
    private suspend fun stashMarks() {
        val d = doc ?: return
        pendingMarks = history.all.mapNotNull { an ->
            val m = marksFrom(listOf(an)).firstOrNull() ?: return@mapNotNull null
            if (an is Annot.Ink && an.marker && m.text.isEmpty()) {
                val b = an.bounds()
                m.copy(text = runCatching { d.select(an.page, PointF(b.left, b.centerY()), PointF(b.right, b.centerY()))?.text }.getOrNull().orEmpty())
            } else m
        }
    }
    /** "Save as PDF" in My marks: a simple, readable list in Download › PageOne. */
    fun exportMarksPdf(done: () -> Unit) {
        val name = ref.name.removeSuffix(".pdf")
        val text = marksText(name)
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching {
                Outputs.create(a, "$name - my marks", downloads = true) { out -> MarksPdf.write(text, out) }
            } }
            speechMessage = if (r.isSuccess) "Saved to Download › PageOne" else "Couldn’t save the list"
            done()
        }
    }
    fun removeMark(id: Long) { viewModelScope.launch { lib.removeMark(id) } }
    fun marksText(name: String): String = buildString {
        append("My marks · ").append(name).append("\n")
        for ((m, _) in allMarks().sortedBy { it.first.page }) {
            append("\nPage ").append(m.page + 1).append(" · ").append(listOf("Highlight", "Underline", "Note", "Drawing")[m.kind]).append("\n")
            if (m.text.isNotBlank()) append(if (m.kind == 2) m.text else "“${m.text.trim()}”").append("\n")
        }
    }

    // ---------- practice mode (hide answers in previous-year papers; tap to show)
    var practice by mutableStateOf(false)
    val autoCovers = androidx.compose.runtime.mutableStateMapOf<Int, List<com.sushant.pageone.pdf.Cover>>()
    var manualCovers by mutableStateOf<List<com.sushant.pageone.data.CoverEntity>>(emptyList())
    val revealed = androidx.compose.runtime.mutableStateListOf<String>()
    var coverMode by mutableStateOf(false)
    fun coversOn(page: Int): List<com.sushant.pageone.pdf.Cover> = (autoCovers[page] ?: emptyList()) +
        manualCovers.filter { it.page == page }.map { com.sushant.pageone.pdf.Cover("m${it.id}", page, listOf(RectF(it.l, it.t, it.r, it.b)), it.id) }
    fun hiddenCount() = autoCovers.values.sumOf { it.size } + manualCovers.size - revealed.size
    fun ensureCovers(page: Int) {
        val d = doc ?: return
        if (autoCovers.containsKey(page)) return
        autoCovers[page] = emptyList()
        viewModelScope.launch(Dispatchers.IO) {
            val lines = d.ocrLines(page).ifEmpty { d.glyphs(page).lines() }
            val c = com.sushant.pageone.pdf.Practice.covers(page, lines)
            withContext(Dispatchers.Main) { autoCovers[page] = c }
        }
    }
    fun toggleReveal(key: String) { if (key in revealed) revealed.remove(key) else revealed.add(key) }
    fun showAllAnswers() { revealed.clear(); revealed.addAll(autoCovers.values.flatten().map { it.key } + manualCovers.map { "m${it.id}" }) }
    fun hideAllAnswers() = revealed.clear()
    fun startPractice() { practice = true; revealed.clear(); chrome = true; mode = Mode.READ; selection = null }
    fun endPractice() { practice = false; coverMode = false; revealed.clear() }
    fun addCover(page: Int, r: RectF) { val fp = fingerprint.ifEmpty { return }
        viewModelScope.launch { lib.addCover(com.sushant.pageone.data.CoverEntity(fingerprint = fp, page = page, l = r.left, t = r.top, r = r.right, b = r.bottom)) } }
    fun removeCover(id: Long) { viewModelScope.launch { lib.removeCover(id) } }

    // ---------- reading ruler and auto-scroll
    var ruler by mutableStateOf(false)
    var rulerY by mutableStateOf(0.42f)
    var rulerHeight by mutableStateOf(72)
    var autoScroll by mutableStateOf(false)
    var autoPlaying by mutableStateOf(false)
    var autoSpeed by mutableStateOf(4)
    fun startAutoScroll() { autoScroll = true; autoPlaying = true; chrome = true; practice = false }

    // ---------- earlier versions (kept 30 days after saving over a PDF)
    var versions by mutableStateOf<List<com.sushant.pageone.data.Backups.Version>?>(null)
    fun restoreVersion(v: com.sushant.pageone.data.Backups.Version, done: (String) -> Unit) {
        if (ref.path != v.original) return
        // the version shown now is kept too, so putting an old one back can itself be undone
        writeOut(SaveMode.REPLACE, null, "", password, { msg, _ -> done(if (msg.startsWith("Couldn")) "Couldn’t put it back" else "Earlier version put back") }) { tmp -> v.file.copyTo(tmp, overwrite = true) }
    }

    // ---------- watermark, page numbers, password (kept from Edit PDF; they only add to pages)
    var stampSheet by mutableStateOf<StampKind?>(null)
    /** Settings picked in a stamp sheet, waiting for Save / Save as copy. */
    var pendingStamp by mutableStateOf<StampJob?>(null)
    var hasOurWatermark by mutableStateOf(false)
        private set
    val isProtected get() = password != null
    val isFileRef get() = ref.path != null
    /** The password this PDF was opened with, for tools that open it again (Organise). */
    fun toolPassword() = password
    fun openStamp(k: StampKind) {
        if (hasUnsaved) { showSave = true; return }
        stampSheet = k
        if (k == StampKind.WATERMARK) { val d = doc ?: return; viewModelScope.launch(Dispatchers.IO) { hasOurWatermark = Stamps.hasOurWatermark(d.sourceFile, password) } }
    }
    fun applyStamp(job: StampJob, mode: SaveMode, target: android.net.Uri? = null, done: (String, String?) -> Unit) {
        val d = doc ?: return
        pendingStamp = null; stampSheet = null
        val pw = password
        // a PDF locked now opens with the new password; one unlocked opens with none
        val reopenWith = when { job.lock == null -> pw; job.lock.remove -> null; job.lock.needToOpen -> job.lock.password; else -> null }
        writeOut(mode, target, ref.name.removeSuffix(".pdf") + " (${job.suffix})", reopenWith, done) { tmp ->
            Stamps.apply(d.sourceFile, pw, tmp, watermark = job.watermark, numbers = job.numbers, lock = job.lock, removeOurWatermark = job.removeWatermark)
        }
    }

    // ---------- translate / look up
    var translateText by mutableStateOf("")
    fun translateSelection() { translateText = selection?.text?.trim().orEmpty(); selection = null; if (translateText.isNotEmpty()) sheet = Sheet.TRANSLATE }
    init { open(null); watchDraft() }
    /** Collectors tied to the open document; cancelled when it is reopened (2.0.2: they used to pile up after each save). */
    private var docJobs: Job? = null

    fun open(pw: String?) {
        status = Status.Loading
        password = pw
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { PdfDoc.open(a, ref, pw) } }
            r.onSuccess { d ->
                doc?.close()
                doc = d
                status = Status.Ready
                a.local.count("open")
                val pos = lib.position(d.fingerprint)
                if (startPage in 0 until d.pageCount && !startUsed) { restore = startPage to 1f; page = startPage }
                else if (pos != null && pos.page in 0 until d.pageCount) { restore = pos.page to pos.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM); page = pos.page }
                else restore = 0 to 1f
                if (startFind.isNotBlank() && !startUsed) { mode = Mode.FIND; query = startFind; runSearch(save = false) }
                startUsed = true
                lib.recordOpen(ref, d.fingerprint, d.pageCount)
                if (ref.path == null) loadTitle()
                bmJob?.cancel()
                bmJob = launch { lib.bookmarks(d.fingerprint).collect { l -> _bookmarks.value = l.map { it.page }; bookmarkLabels = l.associate { it.page to it.label } } }
                if (pendingMarks.isNotEmpty()) { val pm = pendingMarks.map { it.copy(fingerprint = d.fingerprint) }; pendingMarks = emptyList(); lib.addMarks(pm) }
                if (moveStudyOnOpen && prevFp.isNotEmpty() && prevFp != d.fingerprint) lib.moveStudy(prevFp, d.fingerprint)
                moveStudyOnOpen = false
                prevFp = d.fingerprint
                studyJob?.cancel()
                studyJob = launch {
                    launch { lib.marks(d.fingerprint).collect { savedMarks = it } }
                    launch { lib.covers(d.fingerprint).collect { manualCovers = it } }
                }
                d.ocrSource = { p -> ix.ocrLines(d.fingerprint, p) }
                ix.indexOne(d.sourceFile, d.fingerprint, pw)
                restoreDraft(d.fingerprint)
                docJobs?.cancel()
                docJobs = launch {
                launch { ix.stateFlow(d.fingerprint).collect { indexState = it } }
                launch {
                    var first = true
                    ix.changed.collect {
                        if (first) { first = false; return@collect }
                        d.ocrChanged(); textVersion++
                        if (mode == Mode.FIND) { lastRun = ""; searchIfChanged() }
                    }
                }
                }
                launch(Dispatchers.IO) {
                    val f = PdfTools.formFields(d.sourceFile, pw); val o = PdfTools.outline(d.sourceFile, pw)
                    withContext(Dispatchers.Main) { fields = f; outline = o }
                }
            }.onFailure { e ->
                Log.w("PageOneReader", "open failed", e)
                status = when (e) {
                    is PasswordNeeded -> Status.NeedPassword(e.wrong)
                    else -> Status.Failed(e.message ?: "")
                }
            }
        }
    }

    fun savePosition(p: Int) {
        page = p
        val fp = fingerprint.ifEmpty { return }
        viewModelScope.launch { lib.savePosition(fp, p, zoom, 0) }
    }

    fun removeBookmark(p: Int) { val fp = fingerprint.ifEmpty { return }; viewModelScope.launch { lib.toggleBookmark(fp, p, true) } }
    /** Set by the screen: shows "Bookmark removed · Undo" for removals made in the Bookmarks sheet. */
    var onBookmarkRemoved: ((Int) -> Unit)? = null
    fun addBookmark(p: Int, label: String? = null) { val fp = fingerprint.ifEmpty { return }; viewModelScope.launch { lib.toggleBookmark(fp, p, false, label) } }

    /** Start reading [page] aloud, from [fromText] when given (selection → "Read aloud from here"). */
    fun speakFrom(page: Int, fromText: String? = null) {
        val d = doc ?: return
        viewModelScope.launch {
            val text = d.pageText(page)
            if (text.isBlank()) { speechMessage = "No text to read on this page"; return@launch }
            val at = fromText?.let { text.indexOf(it.take(20)).coerceAtLeast(0) } ?: 0
            speech.title = ref.name.removeSuffix(".pdf")
            speech.start(page, text, at)
        }
    }
    var speechMessage by mutableStateOf<String?>(null)

    fun toggleBookmark() {
        val fp = fingerprint.ifEmpty { return }
        val has = page in _bookmarks.value
        viewModelScope.launch { lib.toggleBookmark(fp, page, has) }
    }

    // ---------- find

    /** Live search runs as you type ([save] = false); pressing search or opening a result saves it to this PDF's history. */
    fun runSearch(save: Boolean = true) {
        val d = doc ?: return
        searchJob?.cancel()
        hits.clear(); hitIndex = -1; searchDone = false
        val q = query.trim()
        if (q.isEmpty()) { searching = false; return }
        if (save) saveFind()
        maybeOfferScan()
        lastRun = "$q|$matchCase|$wholeWord"
        searching = true; searchDone = false
        searchJob = viewModelScope.launch {
            // search from the current page onwards, then wrap around
            val order = (page until d.pageCount) + (0 until page)
            for (p in order) {
                if (hits.size >= 5000) break             // enough to page through; keeps huge books responsive
                val ms = d.search(p, q, matchCase, wholeWord)
                if (ms.isEmpty()) continue
                val text = d.pageText(p)
                val pageHits = ms.map { m -> Hit(p, m.rects, snippet(text, m.start, q.length)) }.sortedBy { it.rects.firstOrNull()?.top ?: 0f }
                // 2.0.2: insert this page's hits in page order (no re-sorting and redrawing the whole list for every page)
                val at = hits.indexOfFirst { it.page > p }.let { if (it < 0) hits.size else it }
                hits.addAll(at, pageHits)
                if (hitIndex < 0) hitIndex = hits.indexOfFirst { it.page >= page }.coerceAtLeast(0)
                else if (at <= hitIndex) hitIndex += pageHits.size
            }
            searching = false; searchDone = true
        }
    }

    private fun snippet(text: String, start: Int, len: Int): String {
        if (start < 0 || start >= text.length) return ""
        val a = (start - 30).coerceAtLeast(0); val b = (start + len + 40).coerceAtMost(text.length)
        return (if (a > 0) "…" else "") + text.substring(a, b).replace('\n', ' ') + (if (b < text.length) "…" else "")
    }

    private var lastRun = ""
    /** Called a moment after typing stops: searches only if the words or options changed. */
    fun searchIfChanged() { val q = query.trim(); if (q.isEmpty()) { searchJob?.cancel(); hits.clear(); hitIndex = -1; searching = false; searchDone = false; lastRun = ""; return }
        if ("$q|$matchCase|$wholeWord" != lastRun) runSearch(save = false) }

    fun saveFind() { val q = query.trim(); val fp = fingerprint; if (q.isNotEmpty()) viewModelScope.launch { lib.addFind(fp, q) } }
    fun removeFind(q: String) { val fp = fingerprint; viewModelScope.launch { lib.removeFind(fp, q) } }

    fun nextHit(dir: Int) { if (hits.isNotEmpty()) hitIndex = (hitIndex + dir + hits.size) % hits.size }

    fun closeFind() { searchJob?.cancel(); hits.clear(); hitIndex = -1; mode = Mode.READ; searching = false; lastRun = "" }

    // ---------- selection & annotations

    fun select(page: Int, at: PointF) {
        val d = doc ?: return
        viewModelScope.launch {
            val w = d.wordAt(page, at)
            android.util.Log.i("PageOneText", "long-press p$page at ${at.x.toInt()},${at.y.toInt()}: ${d.glyphs(page).text.length} letters -> ${w?.text}")
            if (w == null) maybeOfferScan()
            selection = w?.let { Selection(page, it.text, it.rects, PointF(it.rects.first().left + 1, it.rects.first().centerY()), PointF(it.rects.last().right - 1, it.rects.last().centerY())) }
        }
    }

    fun moveSelection(start: PointF, end: PointF) {
        val d = doc ?: return; val s = selection ?: return
        viewModelScope.launch {
            d.select(s.page, start, end)?.let { r -> selection = s.copy(text = r.text, rects = r.rects, start = start, end = end) }
        }
    }

    fun markSelection(underline: Boolean) {
        val s = selection ?: return
        history.add(Annot.Mark(s.page, s.rects.map { RectF(it) }, if (underline) 0xFFB3261E.toInt() else color, underline, s.text))
        annotVersion++
        selection = null
        showSave = true
    }

    fun addAnnot(an: Annot) { history.add(an); annotVersion++ }
    fun removeAnnot(an: Annot) { history.remove(an); annotVersion++ }
    fun canUndo() = history.canUndo
    fun canRedo() = history.canRedo
    fun undo() { if (history.undo()) annotVersion++ }
    fun redo() { if (history.redo()) annotVersion++ }

    fun eraseAt(page: Int, at: PointF) {
        val hit = history.all.lastOrNull { it.page == page && RectF(it.bounds()).apply { inset(-6f, -6f) }.contains(at.x, at.y) } ?: return
        removeAnnot(hit)
    }

    /**
     * Save highlights, pen, notes and form entries (2.0.2: one rule, no surprises).
     * - [SaveMode.REPLACE]: a PDF on the phone is replaced; the old version is kept 30 days (Earlier versions).
     * - [SaveMode.TO_PHONE]: a PDF from another app is saved into Download › PageOne (never written back into that app).
     * - [SaveMode.TO_URI]: "Save as copy" into the folder and name picked in Android's picker.
     */
    fun save(mode: SaveMode, target: android.net.Uri? = null, name: String? = null, done: (String, String?) -> Unit) {
        val d = doc ?: return
        val annots = history.all.toList(); val forms = formValues.toMap(); val checks = formChecks.toMap()
        viewModelScope.launch {
            stashMarks()
            writeOut(mode, target, name ?: suggestedName(), password, done) { tmp ->
                tmp.outputStream().use { PdfTools.saveEdits(d.sourceFile, password, annots, forms, checks, it) }
            }
        }
    }

    // ---------- unsaved marks survive Android closing the app (2.0.2)
    private fun draftFile(fp: String) = File(a.filesDir, "drafts/$fp.txt")
    private fun clearDraft(fp: String) { if (fp.isNotEmpty()) draftFile(fp).delete() }
    private var draftJob: Job? = null
    /** Written a moment after each change; read back when the same PDF opens with nothing unsaved. */
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun watchDraft() {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            snapshotFlow { Triple(annotVersion, formValues.toMap(), formChecks.toMap()) }.drop(1).debounce(600).collect { (_, forms, checks) ->
                val fp = fingerprint.ifEmpty { return@collect }
                val text = Drafts.encode(history.all.toList(), forms, checks)
                withContext(Dispatchers.IO) { runCatching { val f = draftFile(fp); if (text.isEmpty()) f.delete() else { f.parentFile?.mkdirs(); f.writeText(text) } } }
            }
        }
    }
    private suspend fun restoreDraft(fp: String) {
        if (hasUnsaved) return
        val text = withContext(Dispatchers.IO) { runCatching { draftFile(fp).takeIf { it.exists() }?.readText() }.getOrNull() } ?: return
        val (annots, forms, checks) = Drafts.decode(text)
        if (annots.isEmpty() && forms.isEmpty() && checks.isEmpty()) return
        annots.forEach { history.add(it) }; formValues.putAll(forms); formChecks.putAll(checks); annotVersion++
        speechMessage = "Your unsaved marks are back"
    }

    /**
     * Writes a new version of this PDF and switches the reader to it. [produce] fills a temporary file; where it goes
     * depends on [mode]. After replacing a file on the phone, bookmarks, star, position and Recent move to its new
     * fingerprint. [done] gets the message and the folder it went to (for "Show").
     */
    private fun writeOut(mode: SaveMode, target: android.net.Uri?, name: String, reopenWith: String?, done: (String, String?) -> Unit, produce: (File) -> Unit) {
        val d = doc ?: return
        saving = true
        val oldFp = fingerprint
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    when (mode) {
                        SaveMode.REPLACE -> {
                            val path = ref.path ?: error("Not a file on this phone")
                            val f = File(path)
                            if (!f.canWrite() && f.parentFile?.canWrite() != true) error("PageOne can’t write in this folder — use Save as copy")
                            com.sushant.pageone.data.SafeSave.replace(a, f) { tmp -> produce(tmp) }
                            lib.fileReplaced(path, oldFp)
                            a.local.count("save")
                            Triple(ref, "Saved · the old version is kept for 30 days", f.parent)
                        }
                        SaveMode.TO_PHONE, SaveMode.TO_URI -> {
                            val tmp = File(a.cacheDir, "out_${System.nanoTime()}.pdf")
                            try {
                                produce(tmp)
                                com.sushant.pageone.data.SafeSave.checkPdf(tmp)
                                if (mode == SaveMode.TO_URI) {
                                    val u = target ?: error("No place picked")
                                    a.contentResolver.openOutputStream(u, "wt")!!.use { out -> tmp.inputStream().use { it.copyTo(out) } }
                                    val path = Library.pathFromUri(a.contentResolver, u)
                                    path?.let { lib.afterFileChanged(it) }
                                    val nm = Library.displayName(a.contentResolver, u) ?: "$name.pdf"
                                    Triple(if (path != null) DocRef.ofFile(path) else DocRef(u.toString(), null, nm), "Saved as $nm", path?.let { File(it).parent })
                                } else {
                                    val out = Outputs.create(a, name, downloads = true) { o -> tmp.inputStream().use { it.copyTo(o) } }
                                    out.path?.let { lib.afterFileChanged(it) }
                                    val path = out.path ?: Library.pathFromUri(a.contentResolver, out.uri)
                                    val folder = path?.let { File(it).parent } ?: (android.os.Environment.getExternalStorageDirectory().path + "/" + android.os.Environment.DIRECTORY_DOWNLOADS + "/PageOne")
                                    // a PDF from another app now lives on the phone: its reading state follows the saved copy
                                    if (ref.path == null && path != null) lib.moveFingerprint(oldFp, Library.fingerprintFile(File(path)))
                                    Triple(if (path != null) DocRef.ofFile(path) else DocRef(out.uri.toString(), null, out.name), "Saved ${out.name} to Download › PageOne", folder)
                                }
                            } finally { tmp.delete() }
                        }
                    }
                }
            }
            saving = false
            r.onSuccess { (newRef, msg, folder) ->
                history.clear(); formValues.clear(); formChecks.clear(); annotVersion++; clearDraft(oldFp)
                showSave = false; this@ReaderVm.mode = Mode.READ
                val keepPage = page; val keepZoom = zoom
                moveStudyOnOpen = newRef == ref
                ref = newRef
                d.close(); doc = null
                open(reopenWith)
                restore = keepPage to keepZoom
                done(msg, folder)
            }.onFailure {
                Log.w("PageOneReader", "save failed", it)
                done(when (it) { is com.sushant.pageone.data.SafeSave.BackupFailed -> it.message!!; else -> "Couldn’t save: ${it.message ?: "unknown error"}" }, null)
            }
        }
    }

    /** Set once the "Opened from …" hint has shown for this PDF. */
    var sourceHintShown = false

    /** The same PDF already on the phone (same fingerprint), if any. */
    fun alreadyOnPhone(): com.sushant.pageone.data.PdfEntity? {
        val fp = fingerprint.ifEmpty { return null }
        return lib.pdfs.value.firstOrNull { it.fingerprint == fp }
    }

    /** File name for Save to phone: the shared name, unless it's a messenger code; then the PDF's own title. */
    fun suggestedName(): String {
        val shared = ref.name.removeSuffix(".pdf").removeSuffix(".PDF").trim()
        val letters = shared.count { it.isLetter() }
        val looksCoded = shared.isEmpty() || letters < 3 || Regex("^(DOC|IMG|FILE|PDF)[-_ ]?\\d", RegexOption.IGNORE_CASE).containsMatchIn(shared) ||
            Regex("^[0-9a-f\\-]{16,}$", RegexOption.IGNORE_CASE).matches(shared)
        // ignore placeholder titles PDF makers leave behind ("untitled", "Microsoft Word - x.docx" → "x")
        val title = docTitle?.trim()?.removePrefix("Microsoft Word - ")?.removeSuffix(".docx")?.removeSuffix(".doc")?.trim()
            ?.takeIf { it.length in 3..80 && it.lowercase() !in setOf("untitled", "document", "untitled document", "pdf", "title", "new document") }
        return if (looksCoded && title != null) title else shared.ifEmpty { title ?: "Document" }
    }

    /** The PDF's own title from its info dictionary (read once, off the main thread). */
    var docTitle: String? = null
        private set
    fun loadTitle() {
        val d = doc ?: return
        viewModelScope.launch(Dispatchers.IO) {
            docTitle = runCatching { PdfTools.title(d.sourceFile, password) }.getOrNull()
        }
    }

    /**
     * Save a PDF opened from another app onto the phone: Download › PageOne (or the folder picked with Save to…).
     * Keeps the reading position, and Recent switches to the saved copy. Password PDFs stay locked (bytes copied as they are).
     */
    fun saveToPhone(name: String, withEdits: Boolean, target: android.net.Uri?, done: (String, String?) -> Unit) {
        val d = doc ?: return
        val mode = if (target != null) SaveMode.TO_URI else SaveMode.TO_PHONE
        if (withEdits && hasUnsaved) { save(mode, target, name, done); return }
        // unedited: the same bytes, so the same fingerprint — position, bookmarks and star carry over
        writeOut(mode, target, name, password, done) { tmp -> d.sourceFile.copyTo(tmp, overwrite = true) }
    }

    fun discard() { history.clear(); formValues.clear(); formChecks.clear(); annotVersion++; showSave = false; mode = Mode.READ; clearDraft(fingerprint) }

    fun renamed(newPath: String) { ref = DocRef.ofFile(newPath); viewModelScope.launch { lib.recordOpen(ref, fingerprint, doc?.pageCount ?: 0) } }

    override fun onCleared() {
        speech.shutdown()
        doc?.close()
        super.onCleared()
    }
}
