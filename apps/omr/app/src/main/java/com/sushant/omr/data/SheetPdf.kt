@file:Suppress("MagicNumber") // positions on the A4 page

package com.sushant.omr.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.sushant.omr.R
import java.io.File
import java.io.OutputStream

/** Where everything goes on paper. Pure, so a 300-question sheet is checked without a phone. */
object PdfPlan {
    const val ROWS = 30
    private const val WIDE_OPTIONS = 6
    private const val PER_LINE = 10

    data class Cell(val page: Int, val col: Int, val row: Int)

    fun columns(options: Int): Int = if (options >= WIDE_OPTIONS) 4 else 5
    fun perPage(options: Int): Int = ROWS * columns(options)
    fun gridPages(questions: Int, options: Int): Int = (questions + perPage(options) - 1) / perPage(options)

    fun cell(q: Int, options: Int): Cell {
        val i = q - 1
        val onPage = i % perPage(options)
        return Cell(i / perPage(options), onPage / ROWS, onPage % ROWS)
    }

    /** "1-B, 2-D, 3-blank", ten to a line: real text, so the answers can be read exactly. */
    fun answerLines(questions: Int, answers: Map<Int, Int>): List<String> =
        (1..questions).chunked(PER_LINE).map { line -> line.joinToString(", ") { q -> "$q-" + (answers[q]?.let(Format::letter) ?: "blank") } }
}

/** The response PDF: the bubble sheet with every option, then the plain answer list. */
class SheetPdf(private val context: Context) {
    /** The app's variable font, copied out once because a chosen weight can only be built from a file. */
    private val fontFile: File by lazy {
        File(context.cacheDir, "sheet_font.ttf").also { f ->
            if (f.length() == 0L) {
                val part = File(context.cacheDir, "sheet_font.part") // never leave a half-copied font behind
                //noinspection ResourceType a font resource is readable as a plain file
                context.resources.openRawResource(R.font.google_sans_flex).use { i -> part.outputStream().use { i.copyTo(it) } }
                part.renameTo(f)
            }
        }
    }

    private fun face(weight: Int): Typeface =
        Typeface.Builder(fontFile).setFontVariationSettings("'wght' $weight").build() ?: Typeface.DEFAULT

    private val regular = face(400)
    private val bold = face(700)

    private fun text(size: Float, color: Int = INK, face: Typeface = regular, align: Paint.Align = Paint.Align.LEFT) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = face
            textAlign = align
            // joined or swapped shapes ("tt", the raised ":") reach a PDF without their letters, so text could not be read back
            fontFeatureSettings = "'liga' 0, 'clig' 0, 'dlig' 0, 'calt' 0, 'rlig' 0"
        }

    private val title = text(18f, face = bold)
    private val small = text(8f, SOFT)
    private val body = text(9f, SOFT)
    private val value = text(10f, face = bold)
    private val number = text(8.5f, face = bold)
    private val letter = text(6.5f, SOFT, align = Paint.Align.CENTER)
    private val letterOn = text(6.5f, WHITE, bold, Paint.Align.CENTER)
    private val heading = text(13f, face = bold)
    private val list = text(11f)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = RING
        style = Paint.Style.STROKE
        strokeWidth = 0.6f
    }
    private val rule = Paint().apply {
        color = RULE
        strokeWidth = 0.4f
    }
    private val flag = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FLAG }

    /** Writes the PDF into the share folder (older ones are cleared) and returns it. */
    fun create(sheet: Sheet): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles { f -> f.name.endsWith(".pdf") }?.forEach { it.delete() }
        return File(dir, Format.fileName(sheet.test.name)).also { f -> f.outputStream().use { write(sheet, it) } }
    }

    fun write(sheet: Sheet, out: OutputStream) {
        val t = sheet.test
        val lines = PdfPlan.answerLines(t.questions, sheet.answers)
        val marks = sheet.marks.sorted()
        val markLines = if (marks.isEmpty()) listOf(context.getString(R.string.pdf_none)) else wrap(marks.joinToString(", "))
        val grid = PdfPlan.gridPages(t.questions, t.options)
        val listPages = paginate(lines, markLines)
        val total = grid + listPages.size
        val doc = PdfDocument()
        try {
            for (p in 0 until grid) page(doc, p + 1, total, t) { drawGrid(it, sheet, p) }
            listPages.forEachIndexed { i, rows -> page(doc, grid + i + 1, total, t) { drawList(it, rows) } }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    private fun page(doc: PdfDocument, n: Int, total: Int, t: TestRow, draw: (Canvas) -> Unit) {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, n).create())
        val c = page.canvas
        // the answers come first in the file: some readers stop at the first Hindi letter, and names can be in Hindi
        draw(c)
        val pages = context.getString(R.string.pdf_page, n, total)
        c.drawText(pages, RIGHT - body.measureText(pages), 46f, body)
        val room = RIGHT - LEFT - body.measureText(pages) - 16f
        c.drawText(TextUtils.ellipsize(t.name, title, room, TextUtils.TruncateAt.END).toString(), LEFT, 50f, title)
        val at = Format.dateTime(t.submittedAt ?: t.startedAt)
        c.drawText(context.getString(if (t.timeUp) R.string.pdf_time_up else R.string.pdf_submitted, at), LEFT, 65f, body)
        c.drawRect(LEFT, 74f, RIGHT, 75.5f, fill)
        doc.finishPage(page)
    }

    private fun drawGrid(c: Canvas, s: Sheet, page: Int) {
        val t = s.test
        val colW = (RIGHT - LEFT + COL_GAP) / PdfPlan.columns(t.options)
        val dy = (letter.descent() + letter.ascent()) / 2
        val ny = (number.descent() + number.ascent()) / 2
        for (q in 1..t.questions) {
            val at = PdfPlan.cell(q, t.options)
            if (at.page != page) continue
            val left = LEFT + at.col * colW
            val cy = GRID_TOP + at.row * ROW_H + ROW_H / 2
            c.drawText(q.toString(), left, cy - ny, number)
            repeat(t.options) { k ->
                val cx = left + 20f + BUBBLE_STEP * k + BUBBLE_R
                val on = s.answers[q] == k
                c.drawCircle(cx, cy, BUBBLE_R, if (on) fill else ring)
                c.drawText(Format.letter(k), cx, cy - dy, if (on) letterOn else letter)
            }
            if (q in s.marks) drawFlag(c, left + 20f + BUBBLE_STEP * t.options + 1f, cy)
            if ((at.row + 1) % GROUP == 0) c.drawLine(left, cy + ROW_H / 2, left + colW - COL_GAP, cy + ROW_H / 2, rule)
        }
        val y = GRID_TOP + PdfPlan.ROWS * ROW_H + 18f
        drawFlag(c, LEFT, y)
        c.drawText(context.getString(R.string.pdf_marked), LEFT + 10f, y - (body.descent() + body.ascent()) / 2, body)
        val facts = listOf(
            R.string.pdf_set to t.paperSet.ifEmpty { "–" },
            R.string.pdf_subject to t.subject.ifEmpty { "–" },
            R.string.pdf_questions to t.questions.toString(),
            R.string.pdf_time_used to context.getString(R.string.pdf_time_of, Format.span(t.usedMs), Format.span(t.durationMs)),
            R.string.pdf_pauses to t.pauses.toString(),
        )
        var x = LEFT
        facts.forEach { (label, v) ->
            val shown = TextUtils.ellipsize(v, value, FACT_MAX, TextUtils.TruncateAt.END).toString()
            val name = context.getString(label)
            c.drawText(name, x, 90f, small)
            c.drawText(shown, x, 103f, value)
            x += maxOf(value.measureText(shown), small.measureText(name)) + 24f
        }
    }

    private fun drawFlag(c: Canvas, x: Float, cy: Float) {
        c.drawPath(
            Path().apply {
                moveTo(x, cy - 3.6f)
                lineTo(x + 5.4f, cy)
                lineTo(x, cy + 3.6f)
                close()
            },
            flag,
        )
    }

    private data class Line(val text: String, val heading: Boolean)

    private fun paginate(answers: List<String>, marks: List<String>): List<List<Line>> {
        val all = buildList {
            add(Line(context.getString(R.string.pdf_answers), true))
            answers.forEach { add(Line(it, false)) }
            add(Line(context.getString(R.string.pdf_marked), true))
            marks.forEach { add(Line(it, false)) }
        }
        val pages = mutableListOf(mutableListOf<Line>())
        all.forEachIndexed { i, line ->
            // a heading never stands alone at the foot of a page
            val needs = if (line.heading && i < all.lastIndex) 2 else 1
            if (pages.last().size + needs > LINES_PER_PAGE) pages += mutableListOf<Line>()
            pages.last() += line
        }
        return pages
    }

    private fun drawList(c: Canvas, rows: List<Line>) {
        var y = 104f
        rows.forEach { r ->
            if (r.heading) y += 6f
            c.drawText(r.text, LEFT, y, if (r.heading) heading else list)
            y += LINE_H
        }
    }

    private fun wrap(s: String): List<String> {
        val out = mutableListOf<String>()
        var line = ""
        s.split(", ").forEach { w ->
            val next = if (line.isEmpty()) w else "$line, $w"
            if (list.measureText(next) > RIGHT - LEFT) {
                out += line
                line = w
            } else {
                line = next
            }
        }
        return out + line
    }

    private companion object {
        const val PAGE_W = 595
        const val PAGE_H = 842
        const val LEFT = 34f
        const val RIGHT = 561f
        const val GRID_TOP = 114f
        const val ROW_H = 21.4f
        const val COL_GAP = 6f
        const val BUBBLE_R = 6.6f
        const val BUBBLE_STEP = 14.6f
        const val GROUP = 5
        const val FACT_MAX = 170f
        const val LINE_H = 21.5f
        const val LINES_PER_PAGE = 32
        const val INK = 0xFF181D1C.toInt()
        const val SOFT = 0xFF424E4C.toInt()
        const val TEAL = 0xFF00655D.toInt()
        const val RING = 0xFF737F7C.toInt()
        const val RULE = 0xFFC2CFCC.toInt()
        const val FLAG = 0xFF945300.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
    }
}
