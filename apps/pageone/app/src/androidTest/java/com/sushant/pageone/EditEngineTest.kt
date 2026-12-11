package com.sushant.pageone

import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.pageone.pdf.edit.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/** Edit PDF engine on a real device: paragraphs are found, edits really change the text, removals really remove it. */
@RunWith(AndroidJUnit4::class)
class EditEngineTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Before fun init() { PDFBoxResourceLoader.init(ctx) }

    /** 3 pages: a heading, a 3-line paragraph, a footer link line on every page. */
    private fun sample(): ByteArray {
        val d = PDDocument()
        repeat(3) { i ->
            val p = PDPage(PDRectangle.A4); d.addPage(p)
            PDPageContentStream(d, p).use { cs ->
                fun line(t: String, x: Float, y: Float, size: Float, bold: Boolean = false) {
                    cs.beginText(); cs.setFont(if (bold) PDType1Font.HELVETICA_BOLD else PDType1Font.HELVETICA, size); cs.newLineAtOffset(x, y); cs.showText(t); cs.endText()
                }
                line("Elizabethan Tragedy", 72f, 760f, 20f, bold = true)
                line("Shakespeare's tragedies explore the conflict between", 72f, 720f, 12f)
                line("ambition and conscience. In Macbeth the drama of", 72f, 705f, 12f)
                line("guilt unfolds as the hero moves to tyranny.", 72f, 690f, 12f)
                line("Key features of the drama", 72f, 650f, 14f, bold = true)
                line("Click here -@freepdfhall", 200f, 40f, 10f)
                line("${i + 1}", 290f, 25f, 9f)
                // lines written with T* and ' (operators that run other operators inside them)
                cs.beginText(); cs.setFont(PDType1Font.TIMES_ROMAN, 11f); cs.setLeading(14f); cs.newLineAtOffset(72f, 600f)
                cs.showText("Marlowe wrote Faustus."); cs.newLine(); cs.showText("Kyd wrote the Spanish Tragedy."); cs.newLine(); cs.showText("Webster wrote the Duchess.")
                cs.endText()
            }
        }
        return ByteArrayOutputStream().also { d.save(it); d.close() }.toByteArray()
    }

    private fun text(bytes: ByteArray, pw: String? = null): String = (if (pw != null) PDDocument.load(bytes, pw) else PDDocument.load(bytes)).use { PDFTextStripper().getText(it) }

    @Test fun operatorsLineUpWithTheContentStream() {
        PDDocument.load(sample()).use { d ->
            val m = PageReader.read(d, 0)
            val ranges = EditWriter.opRanges(PageReader.tokens(d.getPage(0)))
            assertEquals(ranges.size, m.ops.size)
            // every text op's glyphs are the text of that op
            val kyd = m.ops.first { o -> o.glyphs.joinToString("") { it.ch }.startsWith("Kyd") }
            assertEquals("Tj", kyd.name)
        }
    }

    @Test fun paragraphsAreFound() {
        PDDocument.load(sample()).use { d ->
            val m = PageReader.read(d, 0)
            val texts = m.blocks.map { it.text }
            assertTrue(texts.toString(), texts.any { it.startsWith("Elizabethan Tragedy") })
            val para = m.blocks.first { it.text.startsWith("Shakespeare") }
            assertEquals(3, para.lines.size)
            assertTrue(para.editable)
        }
    }

    @Test fun editingAParagraphReplacesItsText() {
        val out = PDDocument.load(sample()).use { d ->
            val m = PageReader.read(d, 0)
            val b = m.blocks.first { it.text.startsWith("Shakespeare") }
            val e = EditSet(textEdits = mapOf(0 to mapOf(b.id to Overlay.Text(0, RectF(b.box), "Marlowe wrote Doctor Faustus.", TextStyle(size = 12f)))))
            EditWriter.apply(d, e)
            ByteArrayOutputStream().also { d.save(it); EditWriter.closeLater() }.toByteArray()
        }
        val t = PDDocument.load(out).use { PDFTextStripper().apply { startPage = 1; endPage = 1 }.getText(it) }
        assertFalse(t, t.contains("Shakespeare's tragedies"))
        assertTrue(t, t.contains("Marlowe wrote Doctor Faustus"))
        assertTrue(t, t.contains("Elizabethan Tragedy"))        // the rest is untouched
    }

    @Test fun findAndRemoveTakesTheWordsOutForGood() {
        val out = PDDocument.load(sample()).use { d ->
            val rm = HashMap<Int, Map<Int, Set<Int>>>()
            for (p in 0 until d.numberOfPages) {
                val m = PageReader.read(d, p)
                val op = m.ops.first { o -> o.glyphs.joinToString("") { it.ch }.contains("@freepdfhall") }
                val s = op.glyphs.joinToString("") { it.ch }.indexOf("@freepdfhall")
                rm[p] = mapOf(op.index to (s until s + "@freepdfhall".length).toSet())
            }
            EditWriter.apply(d, EditSet(removals = rm))
            ByteArrayOutputStream().also { d.save(it); EditWriter.closeLater() }.toByteArray()
        }
        val t = text(out)
        assertFalse(t, t.contains("freepdfhall"))
        assertTrue(t, t.contains("Click here -"))
    }

    @Test fun pushedParagraphMovesDown() {
        PDDocument.load(sample()).use { d ->
            val m = PageReader.read(d, 0)
            val key = m.blocks.first { it.text.startsWith("Key features") }
            EditWriter.apply(d, EditSet(moves = mapOf(0 to key.ops.associateWith { 30f })))
            val bytes = ByteArrayOutputStream().also { d.save(it); EditWriter.closeLater() }.toByteArray()
            PDDocument.load(bytes).use { d2 ->
                val k2 = PageReader.read(d2, 0).blocks.first { it.text.startsWith("Key features") }
                assertEquals(key.box.top + 30f, k2.box.top, 2f)
            }
        }
    }

    @Test fun watermarkIsTaggedAndCanBeRemoved() {
        val wm = PDDocument.load(sample()).use { d ->
            EditWriter.apply(d, EditSet(watermark = WatermarkSpec(text = "BPSC TRE STET", kind = WatermarkSpec.TEXT)))
            ByteArrayOutputStream().also { d.save(it); EditWriter.closeLater() }.toByteArray()
        }
        PDDocument.load(wm).use { d -> assertTrue(d.getPage(1).resources.xObjectNames.any { it.name.startsWith(EditWriter.WM_PREFIX) }) }
        assertTrue(text(wm).contains("BPSC TRE STET"))
        val clean = PDDocument.load(wm).use { d ->
            EditWriter.apply(d, EditSet(removeOurWatermark = true))
            ByteArrayOutputStream().also { d.save(it); EditWriter.closeLater() }.toByteArray()
        }
        assertFalse(text(clean).contains("BPSC TRE STET"))
    }

    @Test fun pageNumbersAndPassword() {
        val out = PDDocument.load(sample()).use { d ->
            EditWriter.apply(d, EditSet(numbers = NumberSpec(format = 2, header = "BPSC TRE English"), password = PasswordSpec(false, "1234abcd", true, true, false, false)))
            ByteArrayOutputStream().also { d.save(it); EditWriter.closeLater() }.toByteArray()
        }
        assertTrue(runCatching { PDDocument.load(out).close() }.isFailure)          // needs the password now
        val t = text(out, "1234abcd")
        assertTrue(t, t.contains("Page 2 of 3")); assertTrue(t, t.contains("BPSC TRE English"))
        PDDocument.load(out, "1234abcd").use { d -> assertFalse(d.currentAccessPermission.canExtractContent() && !d.currentAccessPermission.isOwnerPermission) }
    }

    @Test fun overlaysLinksAndRedactBox() {
        val out = PDDocument.load(sample()).use { d ->
            val m = PageReader.read(d, 0)
            val head = m.blocks.first { it.text.startsWith("Elizabethan") }
            EditWriter.apply(d, EditSet(
                removals = mapOf(0 to head.ops.associateWith { emptySet() }),
                overlays = listOf(Overlay.Text(0, RectF(72f, 300f, 400f, 330f), "A new text box", TextStyle(size = 14f)),
                    Overlay.Stamp(0, RectF(72f, 350f, 200f, 380f), "IMPORTANT", 0xFFC62828.toInt(), false),
                    Overlay.Shape(0, RectF(72f, 400f, 200f, 460f), Overlay.Shape.ARROW, 0xFFD33A2C.toInt(), 2f, false),
                    Overlay.BlackBox(0, RectF(head.box))),
                links = listOf(LinkSpec(0, RectF(72f, 500f, 300f, 520f), "https://bpsc.bihar.gov.in", null), LinkSpec(1, RectF(72f, 500f, 300f, 520f), null, 2)),
            ))
            ByteArrayOutputStream().also { d.save(it); EditWriter.closeLater() }.toByteArray()
        }
        val t = PDDocument.load(out).use { PDFTextStripper().apply { startPage = 1; endPage = 1 }.getText(it) }
        assertFalse(t, t.contains("Elizabethan"))
        assertTrue(t, t.contains("A new text box")); assertTrue(t, t.contains("IMPORTANT"))
        PDDocument.load(out).use { d -> assertEquals(1, d.getPage(0).annotations.size); assertEquals(1, d.getPage(1).annotations.size) }
    }
}
