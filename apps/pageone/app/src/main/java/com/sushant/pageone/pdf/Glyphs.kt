package com.sushant.pageone.pdf

import android.graphics.PointF
import android.graphics.RectF
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition

/**
 * A page's text as letters with boxes (page points as shown, y down). [boxes] lines up with [text]; spaces and line
 * breaks PDFBox adds between words have no box. Used for long-press word selection, dragging the selection handles,
 * and find with highlights on every Android version (2.0.2).
 */
class PageGlyphs(val text: String, private val boxes: List<RectF?>) {
    val isEmpty get() = text.isBlank()

    /** Boxes for characters [start, start+len), merged per line. */
    fun rects(start: Int, len: Int): List<RectF> {
        val out = ArrayList<RectF>()
        var cur: RectF? = null
        for (i in start until minOf(start + len, boxes.size)) {
            val b = boxes[i] ?: continue
            val c = cur
            if (c != null && sameLine(c, b) && b.left >= c.left - 2f) c.union(b) else { cur = RectF(b); out += cur!! }
        }
        return out
    }

    private fun sameLine(a: RectF, b: RectF): Boolean {
        val overlap = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
        return overlap > 0.5f * minOf(a.height(), b.height())
    }

    /** Index of the letter under [p], or the closest letter on the same line. -1 if none is near. */
    private fun indexAt(p: PointF, slack: Float = 3f): Int {
        var best = -1; var bestD = Float.MAX_VALUE
        for (i in boxes.indices) {
            val b = boxes[i] ?: continue
            if (p.y < b.top - slack || p.y > b.bottom + slack) continue
            val dx = if (p.x < b.left) b.left - p.x else if (p.x > b.right) p.x - b.right else 0f
            if (dx < bestD) { bestD = dx; best = i }
        }
        return if (bestD <= 24f) best else -1
    }

    /** Index of the letter nearest to [p] anywhere on the page (for dragging a handle between lines). */
    private fun nearestIndex(p: PointF): Int {
        var best = -1; var bestD = Float.MAX_VALUE
        for (i in boxes.indices) {
            val b = boxes[i] ?: continue
            val dy = if (p.y < b.top) b.top - p.y else if (p.y > b.bottom) p.y - b.bottom else 0f
            val dx = if (p.x < b.left) b.left - p.x else if (p.x > b.right) p.x - b.right else 0f
            val d = dy * 3 + dx
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }

    private fun isWordChar(c: Char) = !c.isWhitespace() && c !in ",.;:!?\"“”‘’()[]{}<>|/\\—–।"

    /** The whole word under [p]. */
    fun wordAt(p: PointF): PageSelectionResult? {
        val i = indexAt(p); if (i < 0 || !isWordChar(text[i])) return null
        var a = i; var b = i + 1
        while (a > 0 && isWordChar(text[a - 1]) && boxes[a - 1] != null) a--
        while (b < text.length && isWordChar(text[b]) && boxes[b] != null) b++
        val rs = rects(a, b - a)
        return if (rs.isEmpty()) null else PageSelectionResult(text.substring(a, b), rs)
    }

    /** Text from the letter at [start] to the letter at [end] (either order). */
    fun select(start: PointF, end: PointF): PageSelectionResult? {
        if (isEmpty) return null
        var i = nearestIndex(start); var j = nearestIndex(end)
        if (i < 0 || j < 0) return null
        if (i > j) { val t = i; i = j; j = t }
        val t = text.substring(i, j + 1).trim()
        val rs = rects(i, j - i + 1)
        return if (t.isEmpty() || rs.isEmpty()) null else PageSelectionResult(t, rs)
    }

    /** Lines with their boxes (practice mode finds answer lines in them). */
    fun lines(): List<OcrLine> {
        val out = ArrayList<OcrLine>()
        var st = 0
        fun flush(e: Int) {
            val t = text.substring(st, e).trim()
            val rs = rects(st, e - st)
            if (t.isNotEmpty() && rs.isNotEmpty()) out += OcrLine(RectF(rs[0]).apply { rs.drop(1).forEach { union(it) } }, t)
        }
        for (i in text.indices) if (text[i] == '\n') { flush(i); st = i + 1 }
        flush(text.length)
        return out
    }

    companion object { val EMPTY = PageGlyphs("", emptyList()) }
}

/** Read one page's letters and their boxes from an open document. */
fun PdfTools.glyphs(d: PDDocument, page: Int): PageGlyphs {
    val sb = StringBuilder(); val boxes = ArrayList<RectF?>()
    val st = object : PDFTextStripper() {
        override fun writeString(text: String, positions: MutableList<TextPosition>) {
            for (tp in positions) {
                val u = tp.unicode ?: continue
                val h = tp.heightDir.coerceAtLeast(tp.fontSizeInPt * 0.7f)
                val r = RectF(tp.xDirAdj, tp.yDirAdj - h * 1.05f, tp.xDirAdj + tp.widthDirAdj.coerceAtLeast(0.5f), tp.yDirAdj + h * 0.25f)
                // a ligature ("ﬁ") is one glyph for several letters: they share its box, split evenly
                if (u.length == 1) { sb.append(u); boxes += r }
                else u.forEachIndexed { k, c -> val w = r.width() / u.length; sb.append(c); boxes += RectF(r.left + k * w, r.top, r.left + (k + 1) * w, r.bottom) }
            }
        }
        override fun writeWordSeparator() { sb.append(' '); boxes += null }
        override fun writeLineSeparator() { sb.append('\n'); boxes += null }
    }
    st.sortByPosition = true; st.startPage = page + 1; st.endPage = page + 1
    st.getText(d)
    return PageGlyphs(sb.toString(), boxes)
}
