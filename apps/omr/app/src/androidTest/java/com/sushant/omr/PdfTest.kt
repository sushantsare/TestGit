package com.sushant.omr

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sushant.omr.data.Format
import com.sushant.omr.data.Sheet
import com.sushant.omr.data.SheetPdf
import com.sushant.omr.data.TestRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The PDF is what gets scored, so every answer is read back out of a real one. */
@RunWith(AndroidJUnit4::class)
class PdfTest {
    private val app get() = ApplicationProvider.getApplicationContext<App>()

    private fun sheet(n: Int, options: Int) = Sheet(
        TestRow(1_766_400_000_000, if (n == 1) "शिक्षक भर्ती मॉक 7" else "TRE 4.0 Mock 7 – a rather long name that has to be cut", "B", if (n == 1) "हिन्दी" else "English", n, options, 9_000_000, 1_766_400_000_000, remainingMs = 960_000, pauses = 2, submittedAt = 1_766_408_040_000),
        (1..n).filter { it % 7 != 0 }.associateWith { it % options }, (1..n step 13).toSet(),
    )

    @Test fun everyAnswerCanBeReadBack() {
        listOf(150 to 5, 200 to 5, 300 to 6, 1 to 4).forEach { (n, options) ->
            val s = sheet(n, options)
            val file = SheetPdf(app).create(s)
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { r ->
                assertTrue("$n: ${r.pageCount} pages", r.pageCount >= 2)
                val text = StringBuilder()
                repeat(r.pageCount) { i ->
                    r.openPage(i).use { p ->
                        val bmp = Bitmap.createBitmap(p.width * 2, p.height * 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        // the first page carries the real PDF behind the picture, so it can be opened with other tools
                        Shots.save("pdf_${n}q_page${i + 1}", bmp, if (i == 0) file.readBytes() else null)
                        if (Build.VERSION.SDK_INT >= 35) p.textContents.forEach { text.append(it.text).append('\n') }
                    }
                }
                if (Build.VERSION.SDK_INT >= 35) {
                    // Hindi letters make this reader put every letter on its own line, so spaces are ignored
                    val solid = text.replace(Regex("[\\s\\uFFFE\\u0002]+"), "")
                    val found = Regex("(\\d+)-(blank|[A-F])").findAll(solid).associate { it.groupValues[1].toInt() to it.groupValues[2] }
                    assertTrue("header text in <${solid.take(200)}>", n == 1 || (solid.contains("Submitted") && solid.contains(Regex("\\d:\\d\\d[ap]m"))))
                    (1..n).forEach { q -> assertEquals("$n questions, Q$q in <${text.take(400)}>", s.answers[q]?.let(Format::letter) ?: "blank", found[q]) }
                }
            }
        }
    }
}
