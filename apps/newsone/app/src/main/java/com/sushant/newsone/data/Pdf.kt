package com.sushant.newsone.data

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** One-liners as an A4 PDF, grouped by date (date range or bookmarks). Plain, printable, black on white. */
object PdfExport {
    private const val W = 595
    private const val H = 842
    private const val M = 48
    private val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy")

    fun write(context: Context, uri: Uri, title: String, items: List<Item>): Boolean = runCatching {
        val doc = PdfDocument()
        val titlePaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headPaint = TextPaint().apply {
            color = Color.rgb(36, 87, 184)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 11f
            isAntiAlias = true
        }
        val metaPaint = TextPaint().apply {
            color = Color.DKGRAY
            textSize = 9f
            isAntiAlias = true
        }
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            y = M.toFloat()
            page!!.canvas.drawText("NewsOne · $title · page $pageNo", M.toFloat(), (H - 24).toFloat(), metaPaint)
        }
        fun block(text: String, paint: TextPaint, gapAfter: Float) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, W - 2 * M).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1f).build()
            if (y + layout.height > H - M - 20) newPage()
            val c = page!!.canvas
            c.save()
            c.translate(M.toFloat(), y)
            layout.draw(c)
            c.restore()
            y += layout.height + gapAfter
        }
        newPage()
        block(title, titlePaint, 14f)
        items.groupBy { it.day }.toSortedMap(compareByDescending { it }).forEach { (day, list) ->
            block(LocalDate.ofEpochDay(day).format(dateFmt), headPaint, 6f)
            list.forEach { block("•  " + it.oneLiner + "  (" + it.firstTopic + ")", bodyPaint, 5f) }
            y += 8f
        }
        page?.let { doc.finishPage(it) }
        context.contentResolver.openOutputStream(uri, "wt")?.use { doc.writeTo(it) } ?: return false
        doc.close()
        true
    }.getOrDefault(false)
}
