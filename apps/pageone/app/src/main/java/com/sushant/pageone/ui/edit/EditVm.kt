package com.sushant.pageone.ui.edit

import android.app.Application
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.pageone.PageOneApp
import com.sushant.pageone.data.Backups
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Library
import com.sushant.pageone.data.Outputs
import com.sushant.pageone.pdf.PdfDoc
import com.sushant.pageone.pdf.PdfTools
import com.sushant.pageone.pdf.edit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

enum class EditTool { TEXT, IMAGE, ADD, REDACT, MORE }
enum class EditSheet { NONE, ADD, STAMPS, LINK, REDACT, REPEATED, CLEAN, MORE, WATERMARK, SIGN, NUMBERS, PASSWORD, SHAPE }

/** What's selected on a page. */
sealed class Sel {
    abstract val page: Int
    data class Block(override val page: Int, val id: Int) : Sel()
    data class Image(override val page: Int, val op: Int) : Sel()
    data class Item(override val page: Int, val index: Int) : Sel()        // index into edits.overlays
}

/** Result of fitting edited text into its paragraph (the automatic ladder). */
data class Fit(val style: TextStyle, val height: Float, val push: Float, val overLines: Int, val note: String?)

/** Something that repeats on most pages (a watermark, a junk link, a header…). */
data class Repeated(
    val key: String, val label: String, val kind: Int, val pages: List<Int>, val box: RectF, val keep: Boolean,
    /** page → (op → glyphs; empty = whole op) */
    val removal: Map<Int, Map<Int, Set<Int>>>, val annots: Map<Int, Set<Int>>,
) { companion object { const val TEXT = 0; const val IMAGE = 1; const val LINK = 2 } }

/** A found word or phrase for find & remove / redact. */
data class Found(val page: Int, val glyphs: Map<Int, Set<Int>>, val rects: List<RectF>)

class EditVm(app: Application, val ref: DocRef, private val password: String?, val startPage: Int) : AndroidViewModel(app) {
    private val a = app as PageOneApp
    private val lock = Mutex()
    var doc by mutableStateOf<PdfDoc?>(null)
    private var pd: com.tom_roush.pdfbox.pdmodel.PDDocument? = null
    var failed by mutableStateOf<String?>(null)
    val models = mutableStateMapOf<Int, PageModel>()

    var edits by mutableStateOf(EditSet())
        private set
    private val undoStack = ArrayList<EditSet>()
    private val redoStack = ArrayList<EditSet>()
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set

    var tool by mutableStateOf(EditTool.TEXT)
    var toolOptions by mutableStateOf(false)
    var sheet by mutableStateOf(EditSheet.NONE)
    var sel by mutableStateOf<Sel?>(null)
    var page by mutableStateOf(0)
    var message by mutableStateOf<String?>(null)
    var flash by mutableStateOf<Map<Int, List<RectF>>>(emptyMap())     // moved things outlined for a moment
    var saving by mutableStateOf(false)
    var askSave by mutableStateOf(false)
    var repeatedShown by mutableStateOf(false)

    // paragraph editing
    var editing by mutableStateOf<Sel.Block?>(null)
    var draftText by mutableStateOf("")
    var draftStyle by mutableStateOf(TextStyle())
    var fit by mutableStateOf<Fit?>(null)
    var keepOverflow by mutableStateOf(false)
    var extraShrink by mutableStateOf(1f)

    // redact / link / cover drawing
    var redactMode by mutableStateOf(0)          // 0 draw box, 1 select text, 2 find & remove
    var drawing by mutableStateOf(false)         // dragging on a page makes a box (redact box, link area)
    var linkArea by mutableStateOf<Pair<Int, RectF>?>(null)
    var textPick by mutableStateOf<Found?>(null)

    val isProtected get() = password != null
    var dragBox by mutableStateOf<Pair<Int, RectF>?>(null)
    var textBoxEditing by mutableStateOf<Int?>(null)
    var pickRepeated by mutableStateOf(false)
    var repeatedFocus by mutableStateOf<Repeated?>(null)

    init { open() }

    /** A drag on a page finished: redact box, words to redact, or a link area. */
    fun finishDraw() {
        val (p, r) = dragBox ?: return
        dragBox = null
        if (r.width() < 4f || r.height() < 3f) return
        when {
            tool == EditTool.REDACT && redactMode == 0 -> redactBox(p, r)
            tool == EditTool.REDACT && redactMode == 1 -> textPick = pickGlyphs(p, r)
            else -> { linkArea = p to r; drawing = false; sheet = EditSheet.LINK }
        }
    }

    private fun pickGlyphs(p: Int, r: RectF): Found? {
        val m = models[p] ?: return null
        val gs = m.ops.flatMap { it.glyphs }.filter { it.op >= 0 && RectF.intersects(it.box, r) && it.ch.isNotBlank() }
        if (gs.isEmpty()) return null
        val lines = PageReader.groupLines(gs)
        return Found(p, gs.groupBy { it.op }.mapValues { e -> e.value.map { it.index }.toSet() }, lines.map { RectF(it.box) })
    }

    /** A tap on a page, depending on the tool. */
    fun tapAt(p: Int, x: Float, y: Float) {
        val m = models[p] ?: return
        page = p
        if (pickRepeated) {
            pickRepeated = false
            val r = repeatedAt(p, x, y)
            if (r == null) message = "That isn’t repeated on most pages" else { repeatedFocus = r; sheet = EditSheet.REPEATED }
            return
        }
        // added items can be picked with any tool
        val hitItem = edits.overlays.indices.reversed().firstOrNull { i -> edits.overlays[i].page == p && RectF(edits.overlays[i].box).apply { inset(-6f, -6f) }.contains(x, y) && edits.overlays[i] !is Overlay.BlackBox }
        when (tool) {
            EditTool.TEXT -> {
                if (hitItem != null) { sel = Sel.Item(p, hitItem); return }
                val b = m.blocks.firstOrNull { RectF(shownBox(p, it)).apply { inset(-3f, -3f) }.contains(x, y) }
                if (b != null) startEditing(p, b.id) else sel = null
            }
            EditTool.IMAGE -> {
                if (hitItem != null && edits.overlays[hitItem] is Overlay.Picture) { sel = Sel.Item(p, hitItem); return }
                val img = m.images.filter { !it.inForm }.lastOrNull { imageBox(p, it)?.contains(x, y) == true }
                sel = img?.let { Sel.Image(p, it.op) }
                if (img == null && m.images.any { it.inForm && it.box.contains(x, y) }) message = "This picture is part of a drawing and can’t be changed on its own"
            }
            else -> sel = hitItem?.let { Sel.Item(p, it) }
        }
    }

    private val logos = HashMap<String, Bitmap?>()
    fun logoBitmap(path: String?): Bitmap? = path?.let { logos.getOrPut(it) { runCatching { android.graphics.BitmapFactory.decodeFile(it) }.getOrNull() } }

    fun discardAll() { edits = EditSet(); undoStack.clear(); redoStack.clear(); refreshUndo(); sel = null; editing = null }

    private fun open() {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching {
                val d = PdfDoc.open(a, ref, password)
                val p = PdfTools.load(d.sourceFile, password)
                d to p
            } }
            r.onSuccess { (d, p) -> doc = d; pd = p; page = startPage.coerceIn(0, d.pageCount - 1); model(page) }
                .onFailure { failed = if (it is com.sushant.pageone.pdf.PasswordNeeded) "This PDF has a password. Open it in PageOne first." else "Can’t edit this PDF." }
        }
    }

    override fun onCleared() { doc?.close(); runCatching { pd?.close() } }

    /** Reads a page's paragraphs and pictures (once). */
    fun model(p: Int) {
        if (models.containsKey(p) || pd == null) return
        viewModelScope.launch {
            val m = withContext(Dispatchers.IO) { lock.withLock { runCatching { PageReader.read(pd!!, p) }.getOrNull() } }
            if (m != null) models[p] = m
        }
    }
    suspend fun modelNow(p: Int): PageModel? = models[p] ?: withContext(Dispatchers.IO) { lock.withLock { runCatching { PageReader.read(pd!!, p) }.getOrNull() } }?.also { models[p] = it }

    // ---------- undo / redo
    fun change(next: EditSet) { if (next == edits) return; undoStack += edits; if (undoStack.size > 60) undoStack.removeAt(0); redoStack.clear(); edits = next; refreshUndo() }
    fun undo() { val prev = undoStack.removeLastOrNull() ?: return; redoStack += edits; edits = prev; sel = null; editing = null; refreshUndo() }
    fun redo() { val next = redoStack.removeLastOrNull() ?: return; undoStack += edits; edits = next; sel = null; refreshUndo() }
    private fun refreshUndo() { canUndo = undoStack.isNotEmpty(); canRedo = redoStack.isNotEmpty() }
    val hasChanges get() = !edits.isEmpty

    // ---------- paragraphs
    fun styleOf(b: Block) = TextStyle(family = if (b.mono) TextStyle.MONO else if (b.serif) TextStyle.SERIF else TextStyle.SANS, size = b.size,
        bold = b.bold, italic = b.italic, color = b.color, align = b.align,
        spacing = if (b.lines.size > 1) ((b.box.height() - b.lines.last().box.height()) / (b.lines.size - 1) / b.size).coerceIn(0.9f, 2.4f) else 1.18f)

    fun startEditing(p: Int, id: Int) {
        val m = models[p] ?: return; val b = m.blocks.getOrNull(id) ?: return
        val existing = edits.textEdits[p]?.get(id)
        editing = Sel.Block(p, id); sel = Sel.Block(p, id)
        draftText = existing?.text ?: joinLines(b)
        draftStyle = existing?.style ?: styleOf(b)
        keepOverflow = false; extraShrink = 1f
        refit()
    }

    /** Paragraph text without the line breaks the PDF put in (so it re-wraps), keeping real breaks after short lines. */
    private fun joinLines(b: Block): String {
        if (b.lines.size < 2) return b.text
        val sb = StringBuilder()
        b.lines.forEachIndexed { i, l ->
            sb.append(l.text.trimEnd())
            if (i < b.lines.size - 1) {
                val short = l.box.right < b.box.right - b.size * 4
                sb.append(if (short) "\n" else if (l.text.endsWith("-")) "" else " ")
            }
        }
        return sb.toString()
    }

    /** The automatic ladder: tighten spacing (≤10%) → smaller text (≥90%) → push what's below down → warn. Shorter text closes the gap. */
    fun refit() {
        val e = editing ?: return; val m = models[e.page] ?: return; val b = m.blocks.getOrNull(e.id) ?: return
        val w = b.box.width().coerceAtLeast(20f)
        val base = draftStyle.copy(size = draftStyle.size * extraShrink)
        val target = b.box.height() + b.size * 0.25f
        var st = base; var h = Painter.height(draftText, st, w)
        var note: String? = null
        if (h > target && !keepOverflow) {
            val tight = st.copy(spacing = st.spacing * 0.9f); val ht = Painter.height(draftText, tight, w)
            if (ht <= target) { st = tight; h = ht; note = "spacing −${pct(1 - ht / Painter.height(draftText, base, w))}%" }
            else {
                val small = tight.copy(size = st.size * 0.9f); val hs = Painter.height(draftText, small, w)
                st = small; h = hs; note = "spacing −10% · text 90%"
            }
        }
        var push = 0f; var over = 0
        if (h > target) {
            val extra = h - b.box.height()
            val room = roomBelow(m, b)
            if (keepOverflow || extra <= room) { push = extra; note = (note?.let { "$it · " } ?: "") + "content below moved down" }
            else {
                val lineH = st.size * st.spacing
                over = kotlin.math.ceil((extra - room) / lineH).toInt().coerceAtLeast(1)
                push = room
            }
        } else if (h < b.box.height() - 1f) { push = h - b.box.height(); if (push < -1f) note = "gap below closed" }
        fit = Fit(st, h, push, over, note)
    }
    private fun pct(f: Float) = (f * 100).toInt().coerceAtLeast(1)

    /** Free space under [b]'s column before the bottom margin. */
    private fun roomBelow(m: PageModel, b: Block): Float {
        val below = itemsBelow(m, b)
        val lowest = below.maxOfOrNull { it.second.bottom } ?: b.box.bottom
        return (m.h * 0.92f - 8f - lowest).coerceAtLeast(0f)
    }

    /** Paragraphs and pictures under [b] in the same column: (op indexes, box). */
    private fun itemsBelow(m: PageModel, b: Block): List<Pair<Set<Int>, RectF>> {
        fun overlapsX(r: RectF) = minOf(r.right, b.box.right) - maxOf(r.left, b.box.left) > minOf(r.width(), b.box.width()) * 0.2f
        val footer = m.h * 0.92f          // page numbers and footers stay where they are
        val blocks = m.blocks.filter { it.id != b.id && it.box.top >= b.box.bottom - 1f && it.box.top < footer && overlapsX(it.box) && it.editable }.map { it.ops to it.box }
        val imgs = m.images.filter { !it.inForm && it.box.top >= b.box.bottom - 1f && it.box.top < footer && overlapsX(it.box) }.map { setOf(it.op) to it.box }
        return blocks + imgs
    }

    fun commitEditing() {
        val e = editing ?: return; val m = models[e.page] ?: return; val b = m.blocks.getOrNull(e.id) ?: return
        val f = fit ?: return
        val unchanged = draftText == joinLines(b) && draftStyle == styleOf(b) && extraShrink == 1f
        editing = null
        if (unchanged) { sel = null; return }
        val h = if (f.overLines > 0 && !keepOverflow) f.height else f.height
        val box = RectF(b.box.left, b.box.top, b.box.right, b.box.top + maxOf(h, 4f))
        val te = edits.textEdits.toMutableMap(); val pm = te[e.page].orEmpty().toMutableMap()
        pm[e.id] = Overlay.Text(e.page, box, draftText, f.style); te[e.page] = pm
        val next = edits.copy(textEdits = te)
        change(next.copy(moves = recomputeMoves(next, e.page)))
        sel = null
        flashMoved(e.page)
        if (f.note != null) message = "Fitted · ${f.note}"
    }

    /** Everything below edited paragraphs moves by the sum of the size changes above it. */
    private fun recomputeMoves(set: EditSet, p: Int): Map<Int, Map<Int, Float>> {
        val m = models[p] ?: return set.moves
        val deltas = set.textEdits[p].orEmpty().mapNotNull { (id, t) -> m.blocks.getOrNull(id)?.let { it to (t.box.height() - it.box.height()) } }.filter { kotlin.math.abs(it.second) > 0.5f }
        val moves = HashMap<Int, Float>()
        for ((b, d) in deltas) for ((ops, _) in itemsBelow(m, b)) for (op in ops) moves[op] = (moves[op] ?: 0f) + d
        // an edited paragraph that is itself below another edited one moves too: shift its new box
        val all = set.moves.toMutableMap(); if (moves.isEmpty()) all.remove(p) else all[p] = moves
        return all
    }

    private fun flashMoved(p: Int) {
        val m = models[p] ?: return; val mv = edits.moves[p].orEmpty()
        val rects = m.blocks.filter { b -> b.ops.any { it in mv } }.map { b -> RectF(b.box).apply { offset(0f, mv[b.ops.first { it in mv }] ?: 0f) } } +
            m.images.filter { it.op in mv }.map { RectF(it.box).apply { offset(0f, mv[it.op] ?: 0f) } }
        if (rects.isEmpty()) return
        flash = mapOf(p to rects)
        viewModelScope.launch { kotlinx.coroutines.delay(1100); flash = emptyMap() }
    }

    /** Offset a paragraph's new box by moves caused by edits above it. */
    fun shownBox(p: Int, b: Block): RectF {
        val t = edits.textEdits[p]?.get(b.id)
        val dy = edits.moves[p]?.let { mv -> b.ops.firstNotNullOfOrNull { mv[it] } } ?: 0f
        return RectF(t?.box ?: b.box).apply { offset(0f, dy) }
    }

    fun cancelEditing() { editing = null; sel = null }
    fun moveBoxInstead() {
        // the paragraph becomes a free text box you can drag; the original paragraph is removed
        val e = editing ?: return; val m = models[e.page] ?: return; val b = m.blocks.getOrNull(e.id) ?: return
        val f = fit ?: return
        editing = null
        val rm = edits.removals.toMutableMap(); val pm = rm[e.page].orEmpty().toMutableMap()
        b.lines.flatMap { it.glyphs }.groupBy { it.op }.forEach { (op, gs) -> pm[op] = (pm[op].orEmpty() + gs.map { it.index }).toSet() }
        rm[e.page] = pm
        val item = Overlay.Text(e.page, RectF(b.box.left, b.box.top, b.box.right, b.box.top + f.height), draftText, f.style)
        change(edits.copy(removals = rm, overlays = edits.overlays + item))
        sel = Sel.Item(e.page, edits.overlays.size - 1); tool = EditTool.ADD
        message = "Drag the box to where it fits"
    }

    // ---------- images
    fun moveImage(p: Int, op: Int, to: RectF) {
        val ib = edits.imageBoxes.toMutableMap(); ib[p] = ib[p].orEmpty() + (op to RectF(to)); change(edits.copy(imageBoxes = ib))
    }
    fun deleteImage(p: Int, op: Int) {
        val ib = edits.imageBoxes.toMutableMap(); ib[p] = ib[p].orEmpty() + (op to null); change(edits.copy(imageBoxes = ib)); sel = null
        message = "Picture deleted"
    }
    fun imageBox(p: Int, img: PlacedImage): RectF? {
        val ib = edits.imageBoxes[p]
        if (ib != null && ib.containsKey(img.op)) return ib[img.op]
        val dy = edits.moves[p]?.get(img.op) ?: 0f
        return RectF(img.box).apply { offset(0f, dy) }
    }
    /** The original picture's pixels (for cropping), saved to a file. */
    suspend fun imageFile(p: Int, op: Int): File? = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                val m = models[p] ?: return@runCatching null
                val im = m.ops[op].image ?: return@runCatching null
                val x = pd!!.getPage(p).resources.getXObject(im.name) as? com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject ?: return@runCatching null
                val bmp = x.image ?: return@runCatching null
                File(assets(), "img_${System.nanoTime()}.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            }.getOrNull()
        }
    }
    /** Replace or crop: the original goes, a picture overlay (cropped to the same shape) takes its place. */
    fun replaceImage(p: Int, op: Int, file: String, crop: RectF) {
        val m = models[p] ?: return; val img = m.images.firstOrNull { it.op == op } ?: return
        val box = imageBox(p, img) ?: img.box
        val ib = edits.imageBoxes.toMutableMap(); ib[p] = ib[p].orEmpty() + (op to null)
        change(edits.copy(imageBoxes = ib, overlays = edits.overlays + Overlay.Picture(p, RectF(box), file, crop)))
        sel = Sel.Item(p, edits.overlays.size - 1)
    }

    fun assets(): File = File(a.filesDir, "edit_assets").apply { mkdirs() }
    fun copyIn(uri: Uri): File? = runCatching {
        File(assets(), "pic_${System.nanoTime()}.jpg").also { f -> a.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } } }
    }.getOrNull()

    // ---------- overlays (text boxes, pictures, shapes, stamps, signatures)
    fun add(o: Overlay) { change(edits.copy(overlays = edits.overlays + o)); sel = Sel.Item(o.page, edits.overlays.size - 1); tool = EditTool.ADD }
    fun updateItem(i: Int, o: Overlay, record: Boolean = true) {
        val list = edits.overlays.toMutableList(); if (i !in list.indices) return; list[i] = o
        if (record) change(edits.copy(overlays = list)) else edits = edits.copy(overlays = list)
    }
    /** Start of a drag: remember the state once so the whole drag is one undo step. */
    fun beginDrag() { undoStack += edits; redoStack.clear(); refreshUndo() }
    fun removeItem(i: Int) { val list = edits.overlays.toMutableList(); if (i !in list.indices) return; list.removeAt(i); change(edits.copy(overlays = list)); sel = null }
    fun center(p: Int, w: Float, h: Float): RectF { val m = models[p]; val pw = m?.w ?: 595f; val ph = m?.h ?: 842f; return RectF((pw - w) / 2, (ph - h) / 2.4f, (pw + w) / 2, (ph - h) / 2.4f + h) }

    // ---------- redaction & removal
    fun redactBox(p: Int, r: RectF) {
        val m = models[p] ?: return
        val rm = edits.removals.toMutableMap(); val pm = rm[p].orEmpty().toMutableMap()
        for (o in m.ops) {
            val hit = o.glyphs.filter { g -> r.contains(g.box.centerX(), g.box.centerY()) }.map { it.index }
            if (hit.isNotEmpty() && o.index >= 0) pm[o.index] = (pm[o.index].orEmpty() + hit).toSet()
        }
        rm[p] = pm
        val ir = edits.imageRedactions.toMutableMap(); val ipm = ir[p].orEmpty().toMutableMap()
        for (img in m.images) if (!img.isForm && !img.inForm && RectF.intersects(img.box, r)) {
            val part = RectF(r).apply { intersect(img.box) }
            if (part.width() * part.height() >= img.box.width() * img.box.height() * 0.95f) pm[img.op] = emptySet() else ipm[img.op] = ipm[img.op].orEmpty() + part
        }
        ir[p] = ipm
        change(edits.copy(removals = rm, imageRedactions = ir, overlays = edits.overlays + Overlay.BlackBox(p, RectF(r))))
        message = "Removed for good when you save"
    }
    fun redactFound(f: Found, black: Boolean) {
        val rm = edits.removals.toMutableMap(); val pm = rm[f.page].orEmpty().toMutableMap()
        f.glyphs.forEach { (op, g) -> pm[op] = (pm[op].orEmpty() + g).toSet() }
        rm[f.page] = pm
        change(edits.copy(removals = rm, overlays = if (black) edits.overlays + f.rects.map { Overlay.BlackBox(f.page, RectF(it).apply { inset(-1f, -1f) }) } else edits.overlays))
    }

    /** Every place [term] appears (case-insensitive), with the glyphs to take out. */
    suspend fun findAll(term: String, progress: (Int, Int) -> Unit = { _, _ -> }): List<Found> {
        val d = doc ?: return emptyList(); val q = term.trim().lowercase(); if (q.isEmpty()) return emptyList()
        val out = ArrayList<Found>()
        for (p in 0 until d.pageCount) {
            progress(p, d.pageCount)
            val m = modelNow(p) ?: continue
            for (l in PageReader.groupLines(m.ops.flatMap { it.glyphs })) {
                val sb = StringBuilder(); val map = ArrayList<Glyph?>()
                l.glyphs.forEachIndexed { i, g ->
                    if (i > 0) { val pr = l.glyphs[i - 1]; if (g.box.left - pr.box.right > g.size * 0.18f && !pr.ch.endsWith(" ")) { sb.append(' '); map += null } }
                    for (ch in g.ch) { sb.append(ch); map += g }
                }
                val low = sb.toString().lowercase()
                var k = low.indexOf(q)
                while (k >= 0) {
                    val gs = map.subList(k, k + q.length).filterNotNull().distinct()
                    if (gs.isNotEmpty() && gs.all { it.op >= 0 }) out += Found(p, gs.groupBy { it.op }.mapValues { e -> e.value.map { it.index }.toSet() },
                        listOf(RectF(gs.minOf { it.box.left }, gs.minOf { it.box.top }, gs.maxOf { it.box.right }, gs.maxOf { it.box.bottom })))
                    k = low.indexOf(q, k + q.length)
                }
            }
        }
        return out
    }

    /** Links whose web address contains [term]: page → annotation indexes. */
    suspend fun linksWith(term: String): Map<Int, Set<Int>> = withContext(Dispatchers.IO) {
        lock.withLock {
            val q = term.trim().lowercase().removePrefix("@"); val out = HashMap<Int, Set<Int>>()
            val d = pd ?: return@withLock out
            for (p in 0 until d.numberOfPages) runCatching {
                val idx = d.getPage(p).annotations.mapIndexedNotNull { i, an ->
                    val uri = ((an as? com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink)?.action as? com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI)?.uri
                    if (uri != null && uri.lowercase().contains(q)) i else null
                }.toSet()
                if (idx.isNotEmpty()) out[p] = idx
            }
            out
        }
    }

    fun removeEverywhere(found: List<Found>, links: Map<Int, Set<Int>>) {
        val rm = edits.removals.toMutableMap()
        for (f in found) { val pm = rm[f.page].orEmpty().toMutableMap(); f.glyphs.forEach { (op, g) -> pm[op] = (pm[op].orEmpty() + g).toSet() }; rm[f.page] = pm }
        val da = edits.dropAnnots.toMutableMap(); links.forEach { (p, s) -> da[p] = da[p].orEmpty() + s }
        change(edits.copy(removals = rm, dropAnnots = da))
    }

    // ---------- repeated items (watermarks, junk links, headers)
    var repeated by mutableStateOf<List<Repeated>?>(null)
    var repeatedProgress by mutableStateOf(0 to 0)
    fun findRepeated() {
        val d = doc ?: return
        if (repeated != null) return
        viewModelScope.launch {
            val n = d.pageCount
            val text = HashMap<String, MutableMap<Int, Pair<RectF, Map<Int, Set<Int>>>>>()
            val labels = HashMap<String, String>()
            val imgs = HashMap<String, MutableMap<Int, Pair<RectF, Int>>>()
            val numbersLike = HashMap<String, MutableSet<Int>>()
            for (p in 0 until n) {
                repeatedProgress = p to n
                val m = modelNow(p) ?: continue
                for (l in PageReader.groupLines(m.ops.flatMap { it.glyphs })) {
                    if (l.glyphs.any { it.op < 0 }) continue
                    val norm = l.text.trim().lowercase().replace(Regex("\\s+"), " ")
                    if (norm.length < 2) continue
                    val pos = "${(l.box.left / 14).toInt()}:${(l.box.top / 14).toInt()}"
                    if (Regex("^(page\\s*)?\\d+(\\s*(of|/)\\s*\\d+)?$").matches(norm)) { numbersLike.getOrPut(pos) { HashSet() } += p; continue }
                    val key = "t:$norm@$pos"
                    labels[key] = l.text.trim()
                    text.getOrPut(key) { HashMap() }[p] = l.box to l.glyphs.groupBy { it.op }.mapValues { e -> e.value.map { it.index }.toSet() }
                }
                for (im in m.images) if (!im.inForm) {
                    val key = "i:${im.pxW}x${im.pxH}:${if (im.isForm) "f" else "i"}@${(im.box.left / 14).toInt()}:${(im.box.top / 14).toInt()}:${(im.box.width() / 14).toInt()}"
                    imgs.getOrPut(key) { HashMap() }[p] = im.box to im.op
                }
            }
            val min = maxOf(3, (n * 0.6f).toInt()).coerceAtMost(n)
            val out = ArrayList<Repeated>()
            if (n >= 2) {
                for ((k, v) in imgs) if (v.size >= min && v.size >= 2) {
                    val big = v.values.first().first.let { it.width() * it.height() } > (models[0]?.let { it.w * it.h } ?: 500000f) * 0.85f
                    if (big) continue      // a scanned page image is not a watermark
                    out += Repeated(k, "Picture or watermark", Repeated.IMAGE, v.keys.sorted(), v.values.first().first, false,
                        v.mapValues { mapOf(it.value.second to emptySet()) }, emptyMap())
                }
                for ((k, v) in text) if (v.size >= min && v.size >= 2) out += Repeated(k, "“${labels[k]}”", Repeated.TEXT, v.keys.sorted(), v.values.first().first, false,
                    v.mapValues { it.value.second }, emptyMap())
                // web links repeated on most pages (e.g. a channel link stamped everywhere)
                val links = withContext(Dispatchers.IO) { lock.withLock { runCatching {
                    val byUri = HashMap<String, MutableMap<Int, Pair<Set<Int>, RectF>>>()
                    for (p in 0 until n) pd!!.getPage(p).let { pg -> pg.annotations.forEachIndexed { i, an ->
                        val uri = ((an as? com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink)?.action as? com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI)?.uri
                        val wm = an.subtype == "Watermark"
                        val key = uri ?: if (wm) "watermark" else return@forEachIndexed
                        val r = an.rectangle; val crop = pg.cropBox
                        val box = RectF(r.lowerLeftX - crop.lowerLeftX, crop.upperRightY - r.upperRightY, r.upperRightX - crop.lowerLeftX, crop.upperRightY - r.lowerLeftY)
                        val e = byUri.getOrPut(key) { HashMap() }; e[p] = ((e[p]?.first ?: emptySet()) + i) to box
                    } }
                    byUri
                }.getOrDefault(HashMap()) } }
                for ((uri, v) in links) if (v.size >= min) out += Repeated("l:$uri", if (uri == "watermark") "Watermark layer" else "Link to $uri", Repeated.LINK, v.keys.sorted(),
                    v.values.first().second, false, emptyMap(), v.mapValues { it.value.first })
                for ((_, pages) in numbersLike) if (pages.size >= min) { out += Repeated("n", "Page numbers", Repeated.TEXT, pages.sorted(), RectF(), true, emptyMap(), emptyMap()); break }
            }
            repeated = out.sortedWith(compareBy({ it.keep }, { -it.pages.size }))
        }
    }
    fun removeRepeated(r: Repeated) {
        val rm = edits.removals.toMutableMap()
        r.removal.forEach { (p, ops) -> val pm = rm[p].orEmpty().toMutableMap(); ops.forEach { (op, g) -> pm[op] = if (g.isEmpty()) emptySet() else (pm[op].orEmpty() + g).toSet() }; rm[p] = pm }
        val da = edits.dropAnnots.toMutableMap(); r.annots.forEach { (p, s) -> da[p] = da[p].orEmpty() + s }
        change(edits.copy(removals = rm, dropAnnots = da))
        repeated = repeated?.filter { it.key != r.key }
        message = "Removed from ${r.pages.size} page${if (r.pages.size == 1) "" else "s"}"
    }
    /** Tap anything on the page → how often it repeats. */
    fun repeatedAt(p: Int, x: Float, y: Float): Repeated? = repeated?.firstOrNull { r -> !r.keep && p in r.pages && run {
        val m = models[p] ?: return@run false
        if (r.kind == Repeated.IMAGE) r.removal[p]?.keys?.any { op -> m.images.firstOrNull { it.op == op }?.box?.contains(x, y) == true } == true
        else if (r.kind == Repeated.TEXT) r.removal[p]?.any { (op, gs) -> m.ops.getOrNull(op)?.glyphs?.any { it.index in gs && RectF(it.box).apply { inset(-3f, -3f) }.contains(x, y) } == true } == true
        else RectF(r.box).contains(x, y)
    } }

    // ---------- clean scan
    var cleanStrength by mutableStateOf(0.6f)
    fun scanPages(): List<Int> = models.filter { (_, m) -> m.blocks.isEmpty() && m.images.any { it.box.width() * it.box.height() > m.w * m.h * 0.6f } }.keys.sorted()
    fun applyClean(pages: List<Int>) { val cs = edits.cleanScan.toMutableMap(); pages.forEach { cs[it] = cleanStrength }; change(edits.copy(cleanScan = cs)); message = "Cleaned ${pages.size} page${if (pages.size == 1) "" else "s"}" }

    // ---------- watermark, numbers, password, links
    fun setWatermark(s: WatermarkSpec?) = change(edits.copy(watermark = s))
    fun setNumbers(s: NumberSpec?) = change(edits.copy(numbers = s))
    fun setPassword(s: PasswordSpec?) = change(edits.copy(password = s))
    fun removeOurWatermark() = change(edits.copy(removeOurWatermark = true))
    fun addLink(l: LinkSpec) { change(edits.copy(links = edits.links + l)); message = "Link added" }
    var hasOurWatermark by mutableStateOf(false)
    fun checkOurWatermark() {
        viewModelScope.launch {
            hasOurWatermark = withContext(Dispatchers.IO) { lock.withLock { runCatching {
                pd!!.getPage(0).resources.xObjectNames.any { it.name.startsWith(EditWriter.WM_PREFIX) }
            }.getOrDefault(false) } }
        }
    }

    // ---------- save
    fun save(asCopy: Boolean, done: (String, DocRef?) -> Unit) {
        val d = doc ?: return
        saving = true
        val e = edits
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching {
                val path = ref.path
                val write: (java.io.OutputStream) -> Unit = { out ->
                    val fresh = PdfTools.load(d.sourceFile, password)
                    try { EditWriter.apply(fresh, e); fresh.save(out) } finally { fresh.close(); EditWriter.closeLater() }
                }
                if (!asCopy && path != null && File(path).canWrite()) {
                    val tmp = File(a.cacheDir, "edit_out.pdf")
                    tmp.outputStream().use(write)
                    Backups.keep(a, File(path))
                    tmp.copyTo(File(path), overwrite = true); tmp.delete()
                    a.library.afterFileChanged(path)
                    "Saved · the old version is kept for 30 days" to DocRef.ofFile(path)
                } else {
                    val out = Outputs.create(a, ref.name.removeSuffix(".pdf") + " (edited)", write = write)
                    out.path?.let { a.library.afterFileChanged(it) }
                    "Saved as ${out.name}" to (if (out.path != null) DocRef.ofFile(out.path) else DocRef(out.uri.toString(), null, out.name))
                }
            } }
            saving = false
            r.onSuccess { (msg, nref) -> a.local.count("edit_save"); undoStack.clear(); redoStack.clear(); edits = EditSet(); refreshUndo(); done(msg, nref) }
                .onFailure { done("Couldn’t save: ${it.message ?: "unknown error"}", null) }
        }
    }
}

/** Saved signatures, watermark presets and the cleanup list (simple text storage). */
object EditStore {
    private fun sp(c: android.content.Context) = c.getSharedPreferences("pageone_edit", android.content.Context.MODE_PRIVATE)
    fun cleanup(c: android.content.Context): List<String> = sp(c).getString("cleanup", "")!!.split('\u0001').filter { it.isNotBlank() }
    fun setCleanup(c: android.content.Context, l: List<String>) = sp(c).edit().putString("cleanup", l.distinct().joinToString("\u0001")).apply()

    fun signatures(c: android.content.Context): List<List<List<PointF>>> = sp(c).getString("sigs", "")!!.split('\u0002').filter { it.isNotBlank() }.map { sig ->
        sig.split(';').filter { it.isNotBlank() }.map { st -> st.split(' ').mapNotNull { p -> p.split(',').takeIf { it.size == 2 }?.let { (x, y) -> PointF(x.toFloat(), y.toFloat()) } } }
    }
    fun addSignature(c: android.content.Context, s: List<List<PointF>>) {
        val enc = s.joinToString(";") { st -> st.joinToString(" ") { "${"%.4f".format(java.util.Locale.ROOT, it.x)},${"%.4f".format(java.util.Locale.ROOT, it.y)}" } }
        val all = listOf(enc) + sp(c).getString("sigs", "")!!.split('\u0002').filter { it.isNotBlank() }
        sp(c).edit().putString("sigs", all.take(6).joinToString("\u0002")).apply()
    }

    fun presets(c: android.content.Context): List<Pair<String, WatermarkSpec>> = sp(c).getString("wm", "")!!.split('\u0002').filter { it.isNotBlank() }.mapNotNull { row ->
        val f = row.split('\u0001'); if (f.size < 9) return@mapNotNull null
        f[0] to WatermarkSpec(text = f[1], logo = f[2].ifBlank { null }, kind = f[3].toInt(), position = f[4].toInt(), opacity = f[5].toFloat(), size = f[6].toFloat(), rotation = f[7].toFloat(), color = f[8].toInt())
    }
    fun addPreset(c: android.content.Context, name: String, s: WatermarkSpec) {
        val row = listOf(name, s.text, s.logo.orEmpty(), s.kind, s.position, s.opacity, s.size, s.rotation, s.color).joinToString("\u0001")
        val keep = presets(c).filter { it.first != name }.map { (n, w) -> listOf(n, w.text, w.logo.orEmpty(), w.kind, w.position, w.opacity, w.size, w.rotation, w.color).joinToString("\u0001") }
        sp(c).edit().putString("wm", (listOf(row) + keep).take(8).joinToString("\u0002")).apply()
    }
}
