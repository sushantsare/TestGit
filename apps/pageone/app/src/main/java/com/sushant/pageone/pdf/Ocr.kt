package com.sushant.pageone.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions

/** One OCR line in page points. */
data class OcrLine(val box: RectF, val text: String)

/**
 * Reads printed text from a scanned page on the phone (ML Kit, bundled model: Hindi and English).
 * Blocks are put in reading order column by column, so two-column pages read correctly.
 */
object Ocr {
    private val recognizer by lazy { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) }

    /** Must be called off the main thread. [page] is already open. */
    fun read(page: PdfRenderer.Page): List<OcrLine> {
        val w = page.width.toFloat(); val h = page.height.toFloat()
        // about 2000 px on the long side: sharp enough for small print, fast enough on budget phones
        val sc = (2000f / maxOf(w, h)).coerceIn(1f, 4f)
        val bmp = Bitmap.createBitmap((w * sc).toInt().coerceAtLeast(1), (h * sc).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        page.render(bmp, null, Matrix().apply { postScale(sc, sc) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        val result: Text = try { Tasks.await(recognizer.process(InputImage.fromBitmap(bmp, 0))) } finally { bmp.recycle() }
        val blocks = result.textBlocks.mapNotNull { b ->
            val r = b.boundingBox ?: return@mapNotNull null
            Blk(RectF(r.left / sc, r.top / sc, r.right / sc, r.bottom / sc), b.lines.mapNotNull { l ->
                val lb = l.boundingBox ?: return@mapNotNull null
                OcrLine(RectF(lb.left / sc, lb.top / sc, lb.right / sc, lb.bottom / sc), l.text)
            })
        }
        return order(blocks, w).flatMap { it.lines }
    }

    class Blk(val box: RectF, val lines: List<OcrLine>)

    /** Reading order: full-width blocks split the page into bands; inside a band, left column then right. */
    fun order(blocks: List<Blk>, pageW: Float): List<Blk> {
        val mid = pageW / 2f
        val sorted = blocks.sortedBy { it.box.top }
        val out = ArrayList<Blk>()
        val left = ArrayList<Blk>(); val right = ArrayList<Blk>()
        fun flush() { out += left.sortedBy { it.box.top }; out += right.sortedBy { it.box.top }; left.clear(); right.clear() }
        for (b in sorted) {
            when {
                b.box.right <= mid * 1.06f -> left += b
                b.box.left >= mid * 0.94f -> right += b
                else -> { flush(); out += b }
            }
        }
        flush()
        return out
    }

    fun encode(lines: List<OcrLine>): String = lines.joinToString("\n") {
        "${it.box.left.toInt()},${it.box.top.toInt()},${it.box.right.toInt()},${it.box.bottom.toInt()}\t${it.text.replace('\n', ' ')}"
    }

    fun decode(s: String): List<OcrLine> = s.lineSequence().mapNotNull { row ->
        val tab = row.indexOf('\t'); if (tab < 0) return@mapNotNull null
        val n = row.substring(0, tab).split(',').mapNotNull { it.toFloatOrNull() }
        if (n.size != 4) null else OcrLine(RectF(n[0], n[1], n[2], n[3]), row.substring(tab + 1))
    }.toList()
}
