package com.sushant.pageone.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Point
import android.graphics.RectF
import android.graphics.pdf.LoadParams
import android.graphics.pdf.PdfRenderer
import android.graphics.pdf.models.selection.SelectionBoundary
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import android.util.LruCache
import android.util.SizeF
import androidx.annotation.RequiresApi
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Library
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.Executors

/** A line or run of text on a page, with its rectangles in page points (top-left origin). */
data class TextRun(val text: String, val rects: List<RectF>)

data class PageSelectionResult(val text: String, val rects: List<RectF>)

/** A search match: where it starts in [text] (the page text it was found in, for the snippet) and its boxes. */
data class Match(val start: Int, val rects: List<RectF>, val text: String? = null)

class PasswordNeeded(val wrong: Boolean) : Exception(if (wrong) "Wrong password" else "Password needed")

/**
 * One open PDF. Android's PdfRenderer can only work on one page at a time, so every call runs on this
 * document's own single thread. Page sizes are in PDF points (1/72 inch).
 */
class PdfDoc private constructor(
    val ref: DocRef,
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    val pageCount: Int,
    val sizes: androidx.compose.runtime.snapshots.SnapshotStateList<SizeF>,
    val fingerprint: String,
    val sourceFile: File,          // readable file with the same bytes (original path, or a private copy)
    val password: String?,
) {
    private val exec = Executors.newSingleThreadExecutor()
    private val thread = exec.asCoroutineDispatcher()
    // 2.0.2: these are touched from several threads (reader, search, OCR updates), so they are concurrent maps
    private val textCache = java.util.concurrent.ConcurrentHashMap<Int, List<TextRun>>()
    private val plainText = java.util.concurrent.ConcurrentHashMap<Int, String>()
    private val boundsCache = java.util.concurrent.ConcurrentHashMap<Int, java.util.Optional<RectF>>()
    private val id = nextId.getAndIncrement()

    /**
     * Letters with their boxes, read once per page with PDFBox on its own thread, from one document kept open
     * (2.0.2: every page used to load the whole PDF again, which made find very slow on Android 12–14).
     * Used for long-press word selection, dragging the handles, and find on every Android version.
     */
    private val textExec = Executors.newSingleThreadExecutor()
    private val textThread = textExec.asCoroutineDispatcher()
    private var textDoc: com.tom_roush.pdfbox.pdmodel.PDDocument? = null
    private var textDocFailed = false
    private val glyphCache = java.util.concurrent.ConcurrentHashMap<Int, PageGlyphs>()
    suspend fun glyphs(page: Int): PageGlyphs {
        glyphCache[page]?.let { return it }
        return withContext(textThread) {
            glyphCache[page] ?: run {
                if (closed || textDocFailed) return@run PageGlyphs.EMPTY
                val d = textDoc ?: runCatching { PdfTools.load(sourceFile, password) }
                    .onFailure { textDocFailed = true; android.util.Log.w("PageOneText", "couldn't open for letters: ${it.message}") }.getOrNull()?.also { textDoc = it }
                    ?: return@run PageGlyphs.EMPTY
                runCatching { PdfTools.glyphs(d, page) }
                    .onFailure { android.util.Log.w("PageOneText", "letters of page $page failed", it) }
                    .getOrDefault(PageGlyphs.EMPTY).also { glyphCache[page] = it }
            }
        }
    }
    @Volatile var closed = false
        private set

    /** Rendered bitmaps: one cache shared by every open PDF (2.0.2: each used to reserve its own fifth of memory). */
    private val cache get() = sharedCache

    val hasRichText get() = Build.VERSION.SDK_INT >= 35

    /** Text read by OCR for scanned pages (from the search index); empty when the page hasn't been read. */
    var ocrSource: (suspend (Int) -> List<OcrLine>)? = null
    private val ocrCache = java.util.concurrent.ConcurrentHashMap<Int, List<OcrLine>>()
    suspend fun ocrLines(page: Int): List<OcrLine> {
        ocrCache[page]?.let { return it }
        val l = runCatching { ocrSource?.invoke(page) }.getOrNull() ?: emptyList()
        if (l.isNotEmpty()) ocrCache[page] = l
        return l
    }
    /** OCR text arrived: forget cached blanks so find and selection see it. */
    fun ocrChanged() { ocrCache.clear(); plainText.clear() }
    /** True when this page's text comes from OCR (it has no text of its own). */
    suspend fun isScanPage(page: Int): Boolean = ocrLines(page).isNotEmpty()

    private fun measureRest(from: Int) {
        exec.execute {
            for (i in from until pageCount) {
                if (closed) return@execute
                val sz = runCatching { renderer.openPage(i).use { SizeF(it.width.toFloat(), it.height.toFloat()) } }.getOrNull() ?: continue
                if (sz != sizes[i]) android.os.Handler(android.os.Looper.getMainLooper()).post { if (i < sizes.size) sizes[i] = sz }
            }
        }
    }

    /** Render [page] [widthPx] wide (after optional crop/rotation). White paper behind transparent PDFs. */
    suspend fun render(page: Int, widthPx: Int, crop: RectF? = null, rotation: Int = 0): Bitmap? = withContext(thread) {
        if (closed || page !in 0 until pageCount || widthPx <= 0) return@withContext null
        val key = "$id:$page:$widthPx:${crop?.toShortString()}:$rotation"
        cache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }
        runCatching {
            renderer.openPage(page).use { p ->
                val area = crop ?: RectF(0f, 0f, p.width.toFloat(), p.height.toFloat())
                val rotated = rotation % 180 != 0
                val contentW = if (rotated) area.height() else area.width()
                val contentH = if (rotated) area.width() else area.height()
                val scale = widthPx / contentW
                val h = (contentH * scale).toInt().coerceAtLeast(1)
                // keep any single page under ~12 megapixels
                val maxPx = 12_000_000f
                val f = if (widthPx.toFloat() * h > maxPx) kotlin.math.sqrt(maxPx / (widthPx.toFloat() * h)) else 1f
                val bw = (widthPx * f).toInt().coerceAtLeast(1); val bh = (h * f).toInt().coerceAtLeast(1)
                val s = scale * f
                val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                val m = Matrix()
                m.postTranslate(-area.left, -area.top)
                m.postScale(s, s)
                when (rotation % 360) {
                    90 -> { m.postRotate(90f); m.postTranslate(area.height() * s, 0f) }
                    180 -> { m.postRotate(180f); m.postTranslate(area.width() * s, area.height() * s) }
                    270 -> { m.postRotate(270f); m.postTranslate(0f, area.width() * s) }
                }
                p.render(bmp, null, m, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(key, bmp)
                bmp
            }
        }.onFailure { Log.w("PageOneDoc", "render $page failed: ${it.message}") }.getOrNull()
    }

    /** Tight box around the ink on a page (for "crop white margins"), in points. Null = no margins worth cropping. */
    suspend fun contentBounds(page: Int): RectF? = withContext(thread) {
        boundsCache[page]?.let { return@withContext it.orElse(null) }
        val r = runCatching {
            renderer.openPage(page).use { p ->
                val w = 240; val sc = w / p.width.toFloat(); val h = (p.height * sc).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); bmp.eraseColor(Color.WHITE)
                p.render(bmp, null, Matrix().apply { postScale(sc, sc) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h); bmp.recycle()
                var l = w; var t = h; var rr = -1; var b = -1
                for (y in 0 until h) for (x in 0 until w) {
                    val c = px[y * w + x]
                    if (Color.red(c) < 235 || Color.green(c) < 235 || Color.blue(c) < 235) {
                        if (x < l) l = x; if (x > rr) rr = x; if (y < t) t = y; if (y > b) b = y
                    }
                }
                if (rr < 0) null else {
                    val pad = 6f
                    val box = RectF((l / sc - pad).coerceAtLeast(0f), (t / sc - pad).coerceAtLeast(0f),
                        (rr / sc + pad).coerceAtMost(p.width.toFloat()), (b / sc + pad).coerceAtMost(p.height.toFloat()))
                    // only worth it if it trims at least 8% of the width
                    if (box.width() > p.width * 0.92f) null else box
                }
            }
        }.getOrNull()
        boundsCache[page] = java.util.Optional.ofNullable(r)
        r
    }

    /** Text on a page with positions (Android 15+). Empty list on older Android or scanned pages. */
    suspend fun textRuns(page: Int): List<TextRun> = withContext(thread) {
        textCache[page]?.let { return@withContext it }
        val runs = if (Build.VERSION.SDK_INT >= 35) runCatching { textRuns35(page) }.getOrDefault(emptyList()) else emptyList()
        textCache[page] = runs
        runs
    }

    @RequiresApi(35)
    private fun textRuns35(page: Int): List<TextRun> = renderer.openPage(page).use { p ->
        p.textContents.map { TextRun(it.text, it.bounds) }
    }

    /** The page's own text: Android's text on 15+, otherwise the letters PDFBox read. */
    private suspend fun realText(page: Int): String {
        val runs = textRuns(page)
        return if (runs.isNotEmpty()) runs.joinToString("\n") { it.text } else glyphs(page).text
    }

    /** Plain text of a page: its own words, then words OCR read from its picture (scanned or mostly-picture pages). */
    suspend fun pageText(page: Int): String {
        plainText[page]?.let { return it }
        val real = realText(page)
        val ocr = ocrLines(page).joinToString("\n") { it.text }
        val t = listOf(real, ocr).filter { it.isNotBlank() }.joinToString("\n")
        if (t.isNotBlank()) plainText[page] = t
        return t
    }

    /**
     * Matches of [query] on one page, with boxes to highlight. The page's own text first (Android's search on 15+,
     * PDFBox letters otherwise), then the words OCR read (2.0.2: scanned pages carrying a page number or a
     * "Scanned with…" line used to be searched by those few words only, so OCR words were never highlighted).
     */
    suspend fun search(page: Int, query: String, matchCase: Boolean, wholeWord: Boolean): List<Match> {
        if (query.isBlank()) return emptyList()
        val out = ArrayList<Match>()
        if (Build.VERSION.SDK_INT >= 35) {
            val native = textRuns(page).joinToString("\n") { it.text }
            val raw = withContext(thread) { runCatching { renderer.openPage(page).use { p -> p.searchText(query).map { Match(it.textStartIndex, it.bounds, native) } } }.getOrDefault(emptyList()) }
            out += raw.filter { TextMatch.ok(native, it.start, query, matchCase, wholeWord) }
        }
        if (out.isEmpty()) {
            val g = glyphs(page)
            for (i in TextMatch.indices(g.text, query, matchCase, wholeWord)) out += Match(i, g.rects(i, query.length), g.text)
        }
        val lines = ocrLines(page)
        if (lines.isNotEmpty()) {
            val ot = lines.joinToString("\n") { it.text }
            for (i in TextMatch.indices(ot, query, matchCase, wholeWord)) {
                val rs = OcrGeom.rects(lines, i, query.length)
                // the same words found in the page's own text and by OCR: keep one
                if (rs.isNotEmpty() && out.none { m -> m.rects.any { a -> rs.any { b -> overlap(a, b) > 0.5f } } }) out += Match(i, rs, ot)
            }
        }
        return out
    }

    private fun overlap(a: RectF, b: RectF): Float {
        val r = RectF(); if (!r.setIntersect(a, b)) return 0f
        val small = minOf(a.width() * a.height(), b.width() * b.height()).coerceAtLeast(0.01f)
        return r.width() * r.height() / small
    }

    /** Select text between two points (page points): the page's letters, then Android's selection, then OCR words. */
    suspend fun select(page: Int, start: android.graphics.PointF, end: android.graphics.PointF): PageSelectionResult? {
        glyphs(page).select(start, end)?.let { return it }
        val native = if (Build.VERSION.SDK_INT >= 35) withContext(thread) { runCatching { select35(page, start, end) }.getOrNull() } else null
        if (native != null) return native
        val lines = ocrLines(page)
        return if (lines.isEmpty()) null else OcrGeom.select(lines, start, end)
    }

    @RequiresApi(35)
    private fun select35(page: Int, start: android.graphics.PointF, end: android.graphics.PointF): PageSelectionResult? =
        renderer.openPage(page).use { p ->
            val sel = p.selectContent(
                SelectionBoundary(Point(start.x.toInt(), start.y.toInt())),
                SelectionBoundary(Point(end.x.toInt(), end.y.toInt())),
            ) ?: return null
            val contents = sel.selectedTextContents
            val text = contents.joinToString("") { it.text }
            val rects = contents.flatMap { it.bounds }
            if (text.isBlank() || rects.isEmpty()) null else PageSelectionResult(text, rects)
        }

    /**
     * The word under a long-press (2.0.2: it asked Android for the text between two points a hair apart, which
     * usually gave nothing or one letter, then fell back to a whole block). Now: the page's letters, then OCR words.
     */
    suspend fun wordAt(page: Int, at: android.graphics.PointF): PageSelectionResult? {
        glyphs(page).wordAt(at)?.let { return it }
        return OcrGeom.wordAt(ocrLines(page), at)
    }

    fun close() {
        if (closed) return
        closed = true
        exec.execute {
            runCatching { renderer.close() }; runCatching { pfd.close() }
        }
        exec.shutdown()
        textExec.execute { runCatching { textDoc?.close() }; textDoc = null }
        textExec.shutdown()
        sharedCache.snapshot().keys.filter { it.startsWith("$id:") }.forEach { sharedCache.remove(it) }
    }

    companion object {
        private val nextId = java.util.concurrent.atomic.AtomicInteger(1)
        /** About a quarter of the app's memory for page images, across all open PDFs. */
        private val sharedCache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 4).toInt()) {
            override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
        }

        /**
         * Open a PDF. A PDF from another app is read from its own file on the phone when possible, otherwise from a
         * private copy (see [copyToCache]). Throws [PasswordNeeded].
         */
        fun open(context: Context, ref: DocRef, password: String?): PdfDoc {
            val src: File = ref.path?.let { File(it) }?.takeIf { it.canRead() } ?: copyToCache(context, ref)
            var openFile = src
            if (password != null && Build.VERSION.SDK_INT < 35) {
                // older Android can't pass a password to PdfRenderer: decrypt to a private copy first
                openFile = PdfTools.decryptCopy(context, src, password)
            }
            var pfd = ParcelFileDescriptor.open(openFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = try {
                if (password != null && Build.VERSION.SDK_INT >= 35) open35(pfd, password) else PdfRenderer(pfd)
            } catch (e: SecurityException) {
                pfd.close()
                if (password == null) throw PasswordNeeded(false)
                // some Android versions can't decrypt every kind of protection: decrypt a private copy instead
                val dec = PdfTools.decryptCopy(context, src, password)          // throws PasswordNeeded(true) when wrong
                pfd = ParcelFileDescriptor.open(dec, ParcelFileDescriptor.MODE_READ_ONLY)
                try { PdfRenderer(pfd) } catch (e2: Exception) { pfd.close(); throw e2 }
            } catch (e: Exception) {
                pfd.close()
                if (password == null && PdfTools.isEncrypted(src)) throw PasswordNeeded(false)
                throw e
            }
            val count = renderer.pageCount
            // first pages now (so the first screen is right), the rest in the background: big books open instantly
            val first = minOf(count, 25)
            val sizes = androidx.compose.runtime.mutableStateListOf<SizeF>()
            for (i in 0 until first) renderer.openPage(i).use { sizes += SizeF(it.width.toFloat(), it.height.toFloat()) }
            val guess = sizes.lastOrNull() ?: SizeF(595f, 842f)
            for (i in first until count) sizes += guess
            val fp = FileInputStream(src).use { Library.fingerprintStream(it, src.length()) }
            return PdfDoc(ref, pfd, renderer, count, sizes, fp, src, password).also { if (count > first) it.measureRest(first) }
        }

        @RequiresApi(35)
        private fun open35(pfd: ParcelFileDescriptor, password: String) =
            PdfRenderer(pfd, LoadParams.Builder().setPassword(password).build())

        /**
         * A readable file for a PDF handed over by another app. 2.0.2: when the app's file is on the phone's storage
         * (WhatsApp, Telegram, file managers), it is used directly — no copy. Otherwise it is copied once; the copy is
         * reused while it matches, and copies older than a day are removed.
         */
        private fun copyToCache(context: Context, ref: DocRef): File {
            val uri = Uri.parse(ref.uri)
            val direct = runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
                    val real = File("/proc/self/fd/${fd.fd}").canonicalFile
                    real.takeIf { it.path.startsWith("/storage/") && it.canRead() && it.length() == fd.statSize }
                }
            }.getOrNull()
            if (direct != null) return direct
            val dir = File(context.cacheDir, "open").apply { mkdirs() }
            dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }?.forEach { it.delete() }
            val size = runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } }.getOrNull() ?: -1L
            val out = File(dir, "${Library.sha1(ref.uri).take(24)}.pdf")
            if (out.exists() && size > 0 && out.length() == size) { out.setLastModified(System.currentTimeMillis()); return out }
            val tmp = File(dir, out.name + ".part")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { input.copyTo(it, 1 shl 16) }
            } ?: throw IllegalStateException("Can't read this file")
            if (!tmp.renameTo(out)) { tmp.copyTo(out, true); tmp.delete() }
            return out
        }
    }
}

/** Case / whole-word matching helpers (unit-tested). */
object TextMatch {
    fun ok(text: String, start: Int, q: String, matchCase: Boolean, wholeWord: Boolean): Boolean {
        if (start < 0 || start + q.length > text.length) return true    // can't check: keep it
        val hit = text.substring(start, start + q.length)
        if (matchCase && hit != q) return false
        if (wholeWord) {
            val before = if (start > 0) text[start - 1] else ' '
            val after = if (start + q.length < text.length) text[start + q.length] else ' '
            if (before.isLetterOrDigit() || after.isLetterOrDigit()) return false
        }
        return true
    }

    fun indices(text: String, q: String, matchCase: Boolean, wholeWord: Boolean): List<Int> {
        if (q.isEmpty()) return emptyList()
        val out = ArrayList<Int>()
        var i = text.indexOf(q, 0, ignoreCase = !matchCase)
        while (i >= 0) {
            if (ok(text, i, q, matchCase, wholeWord)) out += i
            i = text.indexOf(q, i + 1, ignoreCase = !matchCase)
        }
        return out
    }
}

/** Positions inside OCR lines (characters are spread evenly across a line's box). Unit-tested. */
object OcrGeom {
    /** Character ranges of each word of a line and its box, when OCR kept word boxes (2.0.2). */
    private fun spans(l: OcrLine): List<Triple<Int, Int, RectF>>? {
        if (l.words.isEmpty()) return null
        val out = ArrayList<Triple<Int, Int, RectF>>()
        var i = 0; var w = 0
        while (i < l.text.length) {
            if (l.text[i].isWhitespace()) { i++; continue }
            val st = i; while (i < l.text.length && !l.text[i].isWhitespace()) i++
            val box = l.words.getOrNull(w++) ?: return null
            out += Triple(st, i, box)
        }
        return if (out.size == l.words.size) out else null
    }

    /** Where character [c] of line [l] starts, in page points. */
    private fun xOf(l: OcrLine, c: Int, sp: List<Triple<Int, Int, RectF>>?): Float {
        if (sp == null || sp.isEmpty()) return l.box.left + c * (l.box.width() / l.text.length.coerceAtLeast(1))
        for ((k, t) in sp.withIndex()) {
            val (a, b, r) = t
            if (c < a) return if (k == 0) r.left else (sp[k - 1].third.right + r.left) / 2f
            if (c <= b) return r.left + (c - a) * (r.width() / (b - a).coerceAtLeast(1))
        }
        return sp.last().third.right
    }

    private fun charAt(l: OcrLine, x: Float): Int {
        if (l.text.isEmpty()) return 0
        val sp = spans(l) ?: return ((x - l.box.left) / (l.box.width() / l.text.length)).toInt().coerceIn(0, l.text.length)
        val t = sp.firstOrNull { x <= it.third.right } ?: return l.text.length
        val (a, b, r) = t
        if (x < r.left) return a
        return (a + ((x - r.left) / r.width().coerceAtLeast(0.1f) * (b - a)).toInt()).coerceIn(a, b)
    }

    fun rects(lines: List<OcrLine>, start: Int, len: Int): List<RectF> {
        val out = ArrayList<RectF>()
        var off = 0
        for (l in lines) {
            val a = off; val b = off + l.text.length
            val s = maxOf(start, a); val e = minOf(start + len, b)
            if (e > s && l.text.isNotEmpty()) {
                val sp = spans(l)
                val top = sp?.filter { it.second > s - a && it.first < e - a }?.minOfOrNull { it.third.top } ?: l.box.top
                val bottom = sp?.filter { it.second > s - a && it.first < e - a }?.maxOfOrNull { it.third.bottom } ?: l.box.bottom
                out += RectF(xOf(l, s - a, sp), top, xOf(l, e - a, sp), bottom)
            }
            off = b + 1
        }
        return out
    }

    private fun nearest(lines: List<OcrLine>, p: android.graphics.PointF): Int =
        lines.indices.minByOrNull { i -> val b = lines[i].box
            val dy = if (p.y < b.top) b.top - p.y else if (p.y > b.bottom) p.y - b.bottom else 0f
            val dx = if (p.x < b.left) b.left - p.x else if (p.x > b.right) p.x - b.right else 0f
            dy * 4 + dx } ?: 0

    fun select(lines: List<OcrLine>, start: android.graphics.PointF, end: android.graphics.PointF): PageSelectionResult? {
        if (lines.isEmpty()) return null
        var i = nearest(lines, start); var j = nearest(lines, end)
        var ci = charAt(lines[i], start.x); var cj = charAt(lines[j], end.x)
        if (i > j || (i == j && ci > cj)) { val t = i; i = j; j = t; val c = ci; ci = cj; cj = c }
        val sb = StringBuilder(); val rects = ArrayList<RectF>()
        for (k in i..j) {
            val l = lines[k]; val a = if (k == i) ci else 0; val b = if (k == j) cj else l.text.length
            if (b <= a) continue
            sb.append(l.text, a, b); if (k < j) sb.append('\n')
            val sp = spans(l)
            rects += RectF(xOf(l, a, sp), l.box.top, xOf(l, b, sp), l.box.bottom)
        }
        return if (sb.isBlank() || rects.isEmpty()) null else PageSelectionResult(sb.toString(), rects)
    }

    fun wordAt(lines: List<OcrLine>, at: android.graphics.PointF): PageSelectionResult? {
        val l = lines.firstOrNull { it.box.contains(at.x, at.y) } ?: lines.getOrNull(nearest(lines, at))?.takeIf { val b = it.box; at.y in (b.top - 6)..(b.bottom + 6) } ?: return null
        spans(l)?.let { sp ->
            val t = sp.minByOrNull { val r = it.third; if (at.x < r.left) r.left - at.x else if (at.x > r.right) at.x - r.right else 0f } ?: return null
            return PageSelectionResult(l.text.substring(t.first, t.second), listOf(RectF(t.third)))
        }
        if (l.text.isEmpty()) return null
        val c = charAt(l, at.x).coerceAtMost(l.text.length - 1).coerceAtLeast(0)
        var a = c; var b = c
        while (a > 0 && !l.text[a - 1].isWhitespace()) a--
        while (b < l.text.length && !l.text[b].isWhitespace()) b++
        if (b <= a) return null
        val cw = l.box.width() / l.text.length
        return PageSelectionResult(l.text.substring(a, b), listOf(RectF(l.box.left + a * cw, l.box.top, l.box.left + b * cw, l.box.bottom)))
    }
}
