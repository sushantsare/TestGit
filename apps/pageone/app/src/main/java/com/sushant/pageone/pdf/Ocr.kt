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

/** One OCR line in page points. [words]: a box per word of [text] (2.0.2; empty for text read before). */
data class OcrLine(val box: RectF, val text: String, val words: List<RectF> = emptyList())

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
                val els = l.elements.mapNotNull { e -> e.boundingBox?.let { eb -> e.text to RectF(eb.left / sc, eb.top / sc, eb.right / sc, eb.bottom / sc) } }
                // the line's text is rebuilt from its words, so each word lines up with its box
                if (els.isNotEmpty()) OcrLine(RectF(lb.left / sc, lb.top / sc, lb.right / sc, lb.bottom / sc), els.joinToString(" ") { it.first }, els.map { it.second })
                else OcrLine(RectF(lb.left / sc, lb.top / sc, lb.right / sc, lb.bottom / sc), l.text)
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

    private fun box(r: RectF) = "${r.left.toInt()},${r.top.toInt()},${r.right.toInt()},${r.bottom.toInt()}"

    fun encode(lines: List<OcrLine>): String = lines.joinToString("\n") {
        box(it.box) + "\t" + it.text.replace('\n', ' ').replace('\t', ' ') + (if (it.words.isNotEmpty()) "\t" + it.words.joinToString(";") { w -> box(w) } else "")
    }

    fun decode(s: String): List<OcrLine> = s.lineSequence().mapNotNull { row ->
        val parts = row.split('\t'); if (parts.size < 2) return@mapNotNull null
        fun rect(t: String): RectF? = t.split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 4 }?.let { n -> RectF(n[0], n[1], n[2], n[3]) }
        val b = rect(parts[0]) ?: return@mapNotNull null
        val words = parts.getOrNull(2)?.split(';')?.mapNotNull { rect(it) } ?: emptyList()
        OcrLine(b, parts[1], words)
    }.toList()
}
