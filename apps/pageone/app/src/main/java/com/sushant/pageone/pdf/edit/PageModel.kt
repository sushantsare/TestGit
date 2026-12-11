package com.sushant.pageone.pdf.edit

import android.graphics.RectF
import com.tom_roush.pdfbox.contentstream.operator.Operator
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdfparser.PDFStreamParser
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix

/** One glyph on the page, in page points with the top-left corner as origin (same as the viewer). */
data class Glyph(val op: Int, val index: Int, val ch: String, val box: RectF, val size: Float)

/** Everything needed to draw one text-showing operator again somewhere else (moved down/up). */
class TextOpState(
    val font: PDFont?, val fontSize: Float, val tc: Float, val tw: Float, val tz: Float, val tl: Float, val rise: Float, val tr: Int,
    val fill: Int, val ctm: Matrix, val tm: Matrix,
)

/** A content-stream operator at the top level of the page (or inside a form, [inForm] = true, which can't be rewritten). */
class OpInfo(
    val index: Int, val name: String, val inForm: Boolean,
    val glyphs: MutableList<Glyph> = ArrayList(),
    var state: TextOpState? = null,
    var image: ImageInfo? = null,
)

class ImageInfo(val name: COSName, val box: RectF, val ctm: Matrix, val isForm: Boolean, val pixelsW: Int, val pixelsH: Int)

data class Line(val glyphs: List<Glyph>, val box: RectF, val text: String, val size: Float)

/** A paragraph: what you tap to edit. */
data class Block(
    val id: Int, val lines: List<Line>, val box: RectF, val text: String, val size: Float,
    val bold: Boolean, val italic: Boolean, val serif: Boolean, val mono: Boolean, val color: Int, val align: Int, val ops: Set<Int>, val editable: Boolean,
)

/** One image placed on the page. */
data class PlacedImage(val op: Int, val box: RectF, val name: String, val isForm: Boolean, val inForm: Boolean, val pxW: Int, val pxH: Int)

class PageModel(val page: Int, val w: Float, val h: Float, val ops: List<OpInfo>, val blocks: List<Block>, val images: List<PlacedImage>, val rotation: Int) {
    val editable get() = rotation % 360 == 0
}

/**
 * Reads a page's structure with PDFBox: every top-level operator with its glyphs (text) or placement (images),
 * then groups glyphs into lines and lines into paragraphs. Operator numbers match [tokens] so edits can
 * remove or rewrite exactly those operators.
 */
object PageReader {
    const val ALIGN_LEFT = 0; const val ALIGN_CENTER = 1; const val ALIGN_RIGHT = 2; const val ALIGN_JUSTIFY = 3

    fun tokens(page: PDPage): MutableList<Any> = PDFStreamParser(page).let { it.parse(); it.tokens.toMutableList() }

    fun read(doc: PDDocument, pageIndex: Int): PageModel {
        val page = doc.getPage(pageIndex)
        val crop = page.cropBox
        val ops = ArrayList<OpInfo>()
        val reader = object : PDFTextStripper() {
            var depth = 0
            var current: OpInfo? = null
            var calls = 0
            override fun processOperator(operator: Operator, operands: MutableList<COSBase>) {
                // operators like ' T* TD " run other operators inside themselves: those are not ops of the page's own content
                if (depth == 0 && calls > 0) { calls++; try { super.processOperator(operator, operands) } finally { calls-- }; return }
                val name = operator.name
                val info = OpInfo(if (depth == 0) ops.size else -1, name, depth > 0)
                if (depth == 0) ops += info
                if (name == "Tj" || name == "TJ" || name == "'" || name == "\"") {
                    val gs = graphicsState; val ts = gs.textState
                    val tm = if (name == "'" || name == "\"") Matrix.getTranslateInstance(0f, -ts.leading).multiply(textLineMatrix ?: Matrix()) else (textMatrix?.clone() ?: Matrix())
                    info.state = TextOpState(ts.font, ts.fontSize, ts.characterSpacing, ts.wordSpacing, ts.horizontalScaling, ts.leading, ts.rise,
                        runCatching { ts.renderingMode.intValue() }.getOrDefault(0), colorOf(gs.nonStrokingColor), gs.currentTransformationMatrix.clone(), tm)
                }
                if (name == "Do" && operands.isNotEmpty() && operands[0] is COSName) {
                    val xName = operands[0] as COSName
                    val x = runCatching { resources.getXObject(xName) }.getOrNull()
                    if (x is PDImageXObject || x is PDFormXObject) {
                        val ctm = graphicsState.currentTransformationMatrix
                        val unit = if (x is PDFormXObject) x.bBox?.let { b -> floatArrayOf(b.lowerLeftX, b.lowerLeftY, b.upperRightX, b.upperRightY) } ?: floatArrayOf(0f, 0f, 1f, 1f) else floatArrayOf(0f, 0f, 1f, 1f)
                        val m = if (x is PDFormXObject) x.matrix.multiply(ctm) else ctm
                        val pts = listOf(unit[0] to unit[1], unit[2] to unit[1], unit[0] to unit[3], unit[2] to unit[3]).map { (px, py) -> m.transformPoint(px, py) }
                        val l = pts.minOf { it.x } - crop.lowerLeftX; val r = pts.maxOf { it.x } - crop.lowerLeftX
                        val t = crop.upperRightY - pts.maxOf { it.y }; val b = crop.upperRightY - pts.minOf { it.y }
                        info.image = ImageInfo(xName, RectF(l, t, r, b), ctm.clone(), x is PDFormXObject,
                            (x as? PDImageXObject)?.width ?: 0, (x as? PDImageXObject)?.height ?: 0)
                    }
                }
                val prev = current
                current = info
                if (depth == 0) calls++
                try { super.processOperator(operator, operands) } finally { if (depth == 0) calls--; current = prev }
            }
            // a form's own content runs inside its Do: count its operators as "in a form", not as nested calls
            override fun showForm(form: PDFormXObject) { depth++; val c = calls; calls = 0; try { super.showForm(form) } finally { depth--; calls = c } }
            override fun processTextPosition(text: TextPosition) {
                val op = current ?: return
                val h = text.heightDir.coerceAtLeast(text.fontSizeInPt * 0.6f)
                val box = RectF(text.xDirAdj, text.yDirAdj - h, text.xDirAdj + text.widthDirAdj, text.yDirAdj + h * 0.22f)
                op.glyphs += Glyph(op.index, op.glyphs.size, text.unicode ?: "", box, text.fontSizeInPt)
            }
        }
        reader.sortByPosition = false
        reader.startPage = pageIndex + 1; reader.endPage = pageIndex + 1
        runCatching { reader.getText(doc) }
        val (blocks, images) = group(ops)
        return PageModel(pageIndex, crop.width, crop.height, ops, blocks, images, page.rotation)
    }

    private fun colorOf(c: com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor?): Int =
        runCatching { (c?.toRGB() ?: 0) or 0xFF000000.toInt() }.getOrDefault(0xFF000000.toInt())

    /** Glyphs → lines → paragraphs. Unit-tested through [groupLines]/[groupBlocks]. */
    fun group(ops: List<OpInfo>): Pair<List<Block>, List<PlacedImage>> {
        val glyphs = ops.flatMap { it.glyphs }.filter { it.ch.isNotEmpty() && it.box.width() >= 0f }
        val lines = groupLines(glyphs)
        val opById = ops.associateBy { it.index }
        val blocks = groupBlocks(lines).mapIndexed { i, ls ->
            val g = ls.flatMap { it.glyphs }
            val box = RectF(ls.minOf { it.box.left }, ls.minOf { it.box.top }, ls.maxOf { it.box.right }, ls.maxOf { it.box.bottom })
            val opIds = g.map { it.op }.toSet()
            val st = opIds.firstNotNullOfOrNull { opById[it]?.state }
            val fname = st?.font?.name.orEmpty()
            Block(i, ls, box, ls.joinToString("\n") { it.text }, ls.map { it.size }.sortedBy { it }[ls.size / 2],
                bold = fname.contains("Bold", true) || fname.contains("Black", true) || fname.contains("Heavy", true),
                italic = fname.contains("Italic", true) || fname.contains("Oblique", true),
                serif = Regex("Times|Serif|Georgia|Cambria|Garamond|Book|Minion|Palatino|Century", RegexOption.IGNORE_CASE).containsMatchIn(fname) && !fname.contains("Sans", true),
                mono = Regex("Courier|Mono|Consolas", RegexOption.IGNORE_CASE).containsMatchIn(fname),
                color = st?.fill ?: 0xFF000000.toInt(), align = alignOf(ls, box), ops = opIds,
                editable = opIds.all { it >= 0 })
        }
        val images = ops.mapNotNull { o -> o.image?.let { PlacedImage(o.index, it.box, it.name.name, it.isForm, o.inForm, it.pixelsW, it.pixelsH) } }
            .filter { it.box.width() > 4 && it.box.height() > 4 }
        return blocks to images
    }

    fun groupLines(glyphs: List<Glyph>): List<Line> {
        val sorted = glyphs.sortedWith(compareBy<Glyph>({ (it.box.bottom / (it.size.coerceAtLeast(1f) * 0.5f)).toInt() }, { it.box.left }))
        val lines = ArrayList<MutableList<Glyph>>()
        for (g in sorted) {
            val last = lines.lastOrNull()
            val prev = last?.lastOrNull()
            val sameLine = prev != null && kotlin.math.abs(prev.box.bottom - g.box.bottom) < maxOf(prev.size, g.size) * 0.45f &&
                g.box.left - prev.box.right < maxOf(prev.size, g.size) * 2.2f && g.box.left > prev.box.left - prev.size
            if (sameLine) last!!.add(g) else lines += arrayListOf(g)
        }
        return lines.map { gs ->
            val sb = StringBuilder()
            gs.forEachIndexed { i, g ->
                if (i > 0) { val p = gs[i - 1]; if (g.box.left - p.box.right > g.size * 0.18f && !p.ch.endsWith(" ") && !g.ch.startsWith(" ")) sb.append(' ') }
                sb.append(g.ch)
            }
            Line(gs, RectF(gs.minOf { it.box.left }, gs.minOf { it.box.top }, gs.maxOf { it.box.right }, gs.maxOf { it.box.bottom }), sb.toString().trimEnd(), gs.map { it.size }.sortedBy { it }[gs.size / 2])
        }.filter { it.text.isNotBlank() }.sortedWith(compareBy({ it.box.top }, { it.box.left }))
    }

    fun groupBlocks(lines: List<Line>): List<List<Line>> {
        val blocks = ArrayList<MutableList<Line>>()
        for (l in lines) {
            val target = blocks.lastOrNull { b ->
                val p = b.last()
                val gap = l.box.top - p.box.bottom
                val sameSize = kotlin.math.abs(l.size - p.size) <= p.size * 0.15f
                val overlap = minOf(l.box.right, p.box.right) - maxOf(l.box.left, p.box.left)
                gap > -p.size * 0.6f && gap < p.size * 0.95f && sameSize && (overlap > minOf(l.box.width(), p.box.width()) * 0.3f || kotlin.math.abs(l.box.left - p.box.left) < p.size)
            }
            if (target != null) target += l else blocks += arrayListOf(l)
        }
        return blocks
    }

    private fun alignOf(ls: List<Line>, box: RectF): Int {
        if (ls.size < 2) return ALIGN_LEFT
        val body = ls.dropLast(1)
        val lefts = body.map { it.box.left - box.left }; val rights = body.map { box.right - it.box.right }
        val tol = ls[0].size * 0.6f
        return when {
            lefts.all { it < tol } && rights.all { it < tol } -> ALIGN_JUSTIFY
            lefts.all { it < tol } -> ALIGN_LEFT
            rights.all { it < tol } -> ALIGN_RIGHT
            body.all { kotlin.math.abs((it.box.left - box.left) - (box.right - it.box.right)) < tol } -> ALIGN_CENTER
            else -> ALIGN_LEFT
        }
    }
}
