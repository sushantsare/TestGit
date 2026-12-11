package com.sushant.pageone.pdf.edit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.multipdf.LayerUtility
import com.tom_roush.pdfbox.pdfwriter.ContentStreamWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionURI
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.ceil

/**
 * Writes an [EditSet] into a PDF. Text and images are really removed or moved in the page's own content
 * (not just covered), so removed words can't be copied back out. New things are drawn with Android's
 * text engine on a transparent layer and added to the page as a tagged layer.
 */
object EditWriter {
    private const val TAG = "PageOneEdit"
    const val WM_PREFIX = "PageOneWM"

    fun opRanges(tokens: List<Any>): List<IntRange> {
        val out = ArrayList<IntRange>(); var start = 0
        tokens.forEachIndexed { i, t -> if (t is Operator) { out += start..i; start = i + 1 } }
        return out
    }

    private fun op(name: String) = Operator.getOperator(name)
    private fun f(v: Float) = COSFloat(v)
    private fun cm(m: Matrix) = listOf(f(m.scaleX), f(m.shearY), f(m.shearX), f(m.scaleY), f(m.translateX), f(m.translateY), op("cm"))

    /** Display box (top-left origin, points) → PDF user space rectangle. */
    private fun user(crop: PDRectangle, r: RectF) = PDRectangle(crop.lowerLeftX + r.left, crop.upperRightY - r.bottom, r.width(), r.height())

    /** Operands for a text op with some glyphs left out (spacing kept so the rest stays in place). Null = can't do it exactly. */
    fun partialText(operands: List<Any>, info: OpInfo, remove: Set<Int>): List<Any>? {
        val st = info.state ?: return null; val font = st.font ?: return null
        if (st.fontSize == 0f) return null
        val elems: List<COSBase> = when (info.name) {
            "TJ" -> (operands.lastOrNull() as? COSArray)?.toList() ?: return null
            "Tj", "'" -> listOf(operands.lastOrNull() as? COSString ?: return null)
            "\"" -> listOf(operands.getOrNull(2) as? COSString ?: return null)
            else -> return null
        }
        val out = COSArray(); var gi = 0
        for (e in elems) {
            if (e is COSNumber) { out.add(e); continue }
            val bytes = (e as? COSString)?.bytes ?: continue
            val input = ByteArrayInputStream(bytes)
            val cur = ByteArrayOutputStream(); var adj = 0f
            fun flush() { if (cur.size() > 0) { out.add(COSString(cur.toByteArray())); cur.reset() } }
            while (input.available() > 0) {
                val before = bytes.size - input.available()
                val code = runCatching { font.readCode(input) }.getOrElse { return null }
                val len = bytes.size - input.available() - before
                if (gi in remove) {
                    val w = runCatching { font.getWidth(code) }.getOrDefault(0f)
                    adj += w / 1000f * st.fontSize + st.tc + (if (len == 1 && code == 32) st.tw else 0f)
                } else {
                    if (adj != 0f) { flush(); out.add(f(-adj * 1000f / st.fontSize)); adj = 0f }
                    cur.write(bytes, before, len)
                }
                gi++
            }
            flush(); if (adj != 0f) out.add(f(-adj * 1000f / st.fontSize))
        }
        if (gi != info.glyphs.size) return null
        val prefix: List<Any> = when (info.name) {
            "'" -> listOf(op("T*"))
            "\"" -> listOf(operands[0], op("Tw"), operands[1], op("Tc"), op("T*"))
            else -> emptyList()
        }
        return prefix + listOf(out, op("TJ"))
    }

    /** A text op drawn again on its own, [dy] lower (display points), with only the glyphs not in [remove]. */
    private fun reemitText(tokens: List<Any>, range: IntRange, info: OpInfo, dy: Float, remove: Set<Int>, res: com.tom_roush.pdfbox.pdmodel.PDResources): List<Any>? {
        val st = info.state ?: return null; val font = st.font ?: return null
        val operands = tokens.subList(range.first, range.last)
        val show: List<Any> = if (remove.isEmpty() && info.name != "'" && info.name != "\"") operands + tokens[range.last]
            else (partialText(operands, info, remove) ?: return null).let { l -> if (l.firstOrNull() is Operator && (l[0] as Operator).name == "T*") l.drop(1) else if (info.name == "\"") l.drop(5) else l }
        val fname = res.add(font)
        val rgb = st.fill
        return listOf(op("q")) + cm(st.ctm.multiply(Matrix.getTranslateInstance(0f, -dy))) + listOf(
            op("BT"), fname, f(st.fontSize), op("Tf"), f(st.tc), op("Tc"), f(st.tw), op("Tw"), f(st.tz), op("Tz"), f(st.tl), op("TL"), f(st.rise), op("Ts"),
            com.tom_roush.pdfbox.cos.COSInteger.get(st.tr.toLong()), op("Tr"),
            f(Color.red(rgb) / 255f), f(Color.green(rgb) / 255f), f(Color.blue(rgb) / 255f), op("rg"),
            f(st.tm.scaleX), f(st.tm.shearY), f(st.tm.shearX), f(st.tm.scaleY), f(st.tm.translateX), f(st.tm.translateY), op("Tm"),
        ) + show + listOf(op("ET"), op("Q"))
    }

    /** Image/form op drawn again so its box becomes [to] (display points). */
    private fun reemitImage(info: OpInfo, crop: PDRectangle, to: RectF): List<Any>? {
        val im = info.image ?: return null
        val a = user(crop, im.box); val b = user(crop, to)
        if (a.width <= 0f || a.height <= 0f) return null
        val m = Matrix.getTranslateInstance(-a.lowerLeftX, -a.lowerLeftY)
            .multiply(Matrix.getScaleInstance(b.width / a.width, b.height / a.height))
            .multiply(Matrix.getTranslateInstance(b.lowerLeftX, b.lowerLeftY))
        return listOf(op("q")) + cm(im.ctm.multiply(m)) + listOf(im.name, op("Do"), op("Q"))
    }

    /** Draws on a transparent layer the size of the page and turns it into a form the page can show. */
    private fun layer(doc: PDDocument, w: Float, h: Float, keep: MutableList<PDDocument>, draw: (Canvas) -> Unit): Pair<PDFormXObject, Float> {
        val W = ceil(w).toInt().coerceAtLeast(1); val H = ceil(h).toInt().coerceAtLeast(1)
        val pd = android.graphics.pdf.PdfDocument()
        val pg = pd.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(W, H, 1).create())
        draw(pg.canvas); pd.finishPage(pg)
        val bytes = ByteArrayOutputStream().also { pd.writeTo(it) }.toByteArray(); pd.close()
        val od = PDDocument.load(bytes); keep += od
        return LayerUtility(doc).importPageAsForm(od, 0) to H.toFloat()
    }

    private fun placeLayer(page: PDPage, form: PDFormXObject, H: Float, prefix: String): List<Any> {
        val crop = page.cropBox
        val name = page.resources.add(form, prefix)
        return listOf(op("q")) + cm(Matrix.getTranslateInstance(crop.lowerLeftX, crop.upperRightY - H)) + listOf(name, op("Do"), op("Q"))
    }

    fun apply(doc: PDDocument, e: EditSet, onPage: (Int, Int) -> Unit = { _, _ -> }) {
        val keep = ArrayList<PDDocument>()
        try {
            val count = doc.numberOfPages
            val touched = (e.textEdits.keys + e.moves.keys + e.removals.keys + e.imageBoxes.keys + e.imageRedactions.keys + e.cleanScan.keys +
                e.dropAnnots.keys + e.overlays.map { it.page } + e.links.map { it.page }).toSortedSet()
            val wmLogo = e.watermark?.logo?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
            for (p in 0 until count) {
                val wmHere = e.watermark != null && p in e.watermark.fromPage..e.watermark.toPage
                if (p !in touched && !wmHere && e.numbers == null && !e.removeOurWatermark) continue
                onPage(p, count)
                runCatching { applyPage(doc, p, count, e, wmHere, wmLogo, keep) }.onFailure { Log.w(TAG, "page $p: ${it.message}", it) }
            }
            e.password?.let { pw ->
                if (pw.remove) doc.isAllSecurityToBeRemoved = true
                else {
                    val ap = AccessPermission().apply {
                        setCanPrint(pw.print); setCanPrintFaithful(pw.print); setCanExtractContent(pw.copy); setCanExtractForAccessibility(true)
                        setCanModify(pw.edit); setCanFillInForm(pw.edit); setCanModifyAnnotations(pw.edit); setCanAssembleDocument(pw.edit)
                    }
                    doc.protect(StandardProtectionPolicy(pw.password, if (pw.needToOpen) pw.password else "", ap).apply { encryptionKeyLength = 256 })
                }
            }
        } finally { /* layers must stay open until the caller saves; closed via [closeLater] */ pending += keep }
    }

    private val pending = ArrayList<PDDocument>()
    /** Close helper documents once the edited PDF has been saved. */
    fun closeLater() { pending.forEach { runCatching { it.close() } }; pending.clear() }

    private fun applyPage(doc: PDDocument, p: Int, count: Int, e: EditSet, wmHere: Boolean, wmLogo: Bitmap?, keep: MutableList<PDDocument>) {
        val page = doc.getPage(p)
        val crop = page.cropBox
        val model = PageReader.read(doc, p)
        val tokens = PageReader.tokens(page)
        val ranges = opRanges(tokens)
        val ops = model.ops
        if (ranges.size != ops.size) Log.w(TAG, "page $p: ${ranges.size} ranges vs ${ops.size} ops")

        // what happens to each top-level op
        val remove = HashMap<Int, MutableSet<Int>>()          // op → glyphs (empty = whole op)
        fun removeGlyphs(op: Int, glyphs: Set<Int>) {
            val info = ops.getOrNull(op) ?: return
            val all = glyphs.isEmpty() || glyphs.size >= info.glyphs.size
            val cur = remove.getOrPut(op) { HashSet() }
            if (all) { cur.clear(); cur.add(-1) } else if (-1 !in cur) cur.addAll(glyphs)
        }
        e.removals[p]?.forEach { (op, g) -> removeGlyphs(op, g) }
        val covers = ArrayList<Overlay>()
        e.textEdits[p]?.forEach { (blockId, _) ->
            val b = model.blocks.getOrNull(blockId) ?: return@forEach
            if (!b.editable) { covers += Overlay.Cover(p, RectF(b.box).apply { inset(-1f, -1f) }, Color.WHITE); return@forEach }
            val byOp = b.lines.flatMap { it.glyphs }.groupBy { it.op }
            byOp.forEach { (op, gs) -> removeGlyphs(op, gs.map { it.index }.toSet()) }
        }
        val moves = e.moves[p].orEmpty()
        val boxes = e.imageBoxes[p].orEmpty()

        // image pixel changes (redaction boxes, clean scan) → new image objects
        val newImageName = HashMap<Int, COSName>()
        fun editImage(op: Int, change: (Bitmap, RectF) -> Bitmap, jpeg: Boolean) {
            val info = ops.getOrNull(op) ?: return; val im = info.image ?: return
            if (im.isForm || info.inForm) return
            val x = page.resources.getXObject(im.name) as? PDImageXObject ?: return
            val src = x.image ?: return
            val bmp = change(src.copy(Bitmap.Config.ARGB_8888, true), im.box)
            val repl = if (jpeg) JPEGFactory.createFromImage(doc, bmp, 0.86f) else LosslessFactory.createFromImage(doc, bmp)
            newImageName[op] = page.resources.add(repl, "PageOneIm")
        }
        e.imageRedactions[p]?.forEach { (op, rects) ->
            editImage(op, { b, box ->
                val c = Canvas(b); val paint = Paint().apply { color = Color.BLACK }
                for (r in rects) c.drawRect((r.left - box.left) / box.width() * b.width, (r.top - box.top) / box.height() * b.height,
                    (r.right - box.left) / box.width() * b.width, (r.bottom - box.top) / box.height() * b.height, paint)
                b
            }, jpeg = false)
        }
        e.cleanScan[p]?.let { strength ->
            model.images.filter { !it.isForm && !it.inForm }.maxByOrNull { it.box.width() * it.box.height() }?.let { big ->
                editImage(big.op, { b, _ -> Clean.apply(b, strength) }, jpeg = true)
            }
        }

        // rebuild the page's content
        val out = ArrayList<Any>(tokens.size + 64)
        val reemit = ArrayList<Any>()
        out.add(op("q"))
        ranges.forEachIndexed { i, r ->
            val info = ops.getOrNull(i)
            val rm = remove[i]
            val whole = rm != null && -1 in rm
            val isOurWm = info?.name == "Do" && e.removeOurWatermark && (info.image?.name?.name?.startsWith(WM_PREFIX) == true)
            if (whole || isOurWm) return@forEachIndexed
            val dy = moves[i]
            if (info != null && info.image != null && boxes.containsKey(i)) {
                boxes[i]?.let { to -> reemitImage(info, crop, to)?.let { reemit.addAll(it) } }
                return@forEachIndexed
            }
            if (info != null && dy != null && dy != 0f) {
                val re = if (info.image != null) reemitImage(info, crop, RectF(info.image!!.box).apply { offset(0f, dy) })
                    else reemitText(tokens, r, info, dy, rm.orEmpty(), page.resources)
                if (re != null) { reemit.addAll(re); return@forEachIndexed }
            }
            if (info != null && rm != null && rm.isNotEmpty()) {
                val part = partialText(tokens.subList(r.first, r.last), info, rm)
                if (part != null) { out.addAll(part); return@forEachIndexed }
                // can't take those letters out exactly: cover them instead
                info.glyphs.filter { it.index in rm }.forEach { g -> covers += Overlay.Cover(p, RectF(g.box).apply { inset(-0.6f, -0.6f) }, Color.WHITE) }
            }
            val nn = newImageName[i]
            for (k in r) out.add(if (nn != null && k == r.last - 1 && tokens[k] is COSName) nn else tokens[k])
        }
        out.add(op("Q"))
        out.addAll(reemit)

        // layer with new things (edited paragraphs, text boxes, pictures, shapes, stamps, signatures, black boxes)
        val texts = e.textEdits[p].orEmpty().values.toList()
        val layerItems = covers + e.overlays.filter { it.page == p && it !is Overlay.BlackBox } + texts + e.overlays.filter { it.page == p && it is Overlay.BlackBox }
        if (layerItems.isNotEmpty()) {
            val (form, H) = layer(doc, crop.width, crop.height, keep) { c -> Painter.draw(c, layerItems) }
            out.addAll(placeLayer(page, form, H, "PageOneEdit"))
        }
        if (e.numbers != null) {
            val (form, H) = layer(doc, crop.width, crop.height, keep) { c -> Painter.numbers(c, crop.width, crop.height, e.numbers, p, count) }
            out.addAll(placeLayer(page, form, H, "PageOnePN"))
        }
        if (wmHere) {
            val (form, H) = layer(doc, crop.width, crop.height, keep) { c -> Painter.watermark(c, crop.width, crop.height, e.watermark!!, wmLogo) }
            out.addAll(placeLayer(page, form, H, WM_PREFIX))
        }

        val stream = PDStream(doc)
        stream.createOutputStream(COSName.FLATE_DECODE).use { ContentStreamWriter(it).writeTokens(out) }
        page.setContents(stream)

        // annotations: drop junk ones, add links
        e.dropAnnots[p]?.takeIf { it.isNotEmpty() }?.let { drop ->
            val list = page.annotations
            page.annotations = list.filterIndexed { i, _ -> i !in drop }
        }
        e.links.filter { it.page == p }.forEach { l ->
            val a = PDAnnotationLink().apply {
                rectangle = user(crop, l.box)
                borderStyle = PDBorderStyleDictionary().apply { width = 0f }
                if (l.url != null) action = PDActionURI().apply { uri = l.url }
                else l.toPage?.takeIf { it in 0 until count }?.let { tp -> destination = PDPageFitWidthDestination().apply { setPage(doc.getPage(tp)); top = doc.getPage(tp).cropBox.upperRightY.toInt() } }
            }
            page.annotations = page.annotations + a
        }
    }
}

/** Clean scan: fades grey or coloured watermarks and paper tint; dark text stays. Strength 0..1. */
object Clean {
    fun apply(b: Bitmap, strength: Float): Bitmap {
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val cut = 255f * (0.80f - 0.42f * strength.coerceIn(0f, 1f))     // lighter than this becomes white
        val dark = cut * 0.55f
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 255; val g = (c shr 8) and 255; val bl = c and 255
            val l = 0.299f * r + 0.587f * g + 0.114f * bl
            val sat = maxOf(r, g, bl) - minOf(r, g, bl)
            px[i] = when {
                l >= cut || (sat > 38 && l > dark) -> -1
                l <= dark -> c
                else -> { val v = (((l - dark) / (cut - dark)) * 255f).toInt().coerceIn(0, 255); (0xFF shl 24) or (v shl 16) or (v shl 8) or v }
            }
        }
        b.setPixels(px, 0, w, 0, 0, w, h)
        return b
    }
}
