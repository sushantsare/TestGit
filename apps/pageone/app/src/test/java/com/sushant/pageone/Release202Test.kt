package com.sushant.pageone

import android.graphics.PointF
import android.graphics.RectF
import com.sushant.pageone.data.Format
import com.sushant.pageone.pdf.Annot
import com.sushant.pageone.pdf.Drafts
import com.sushant.pageone.pdf.OcrGeom
import com.sushant.pageone.pdf.OcrLine
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 2.0.2: natural sorting, safe file names, unsaved-mark drafts and OCR word boxes. */
@RunWith(RobolectricTestRunner::class)
class Release202Test {
    @Test fun naturalSortPutsNumbersInOrder() {
        val sorted = listOf("Chapter 10.pdf", "chapter 2.pdf", "Chapter 1.pdf", "Appendix.pdf").sortedWith(Format.natural)
        assertEquals(listOf("Appendix.pdf", "Chapter 1.pdf", "chapter 2.pdf", "Chapter 10.pdf"), sorted)
    }

    @Test fun fileNamesAreSafe() {
        assertEquals("notes.pdf", Format.fileName("notes"))
        assertEquals("notes.pdf", Format.fileName("notes.PDF"))
        assertEquals("hidden.pdf", Format.fileName("..hidden"))
        assertEquals("a_b_c.pdf", Format.fileName("a/b:c"))
        assertEquals("PageOne.pdf", Format.fileName("   "))
        val long = Format.fileName("क".repeat(200))
        assertTrue(long.toByteArray().size <= 240)
        assertTrue(long.endsWith(".pdf"))
    }

    @Test fun draftsComeBackTheSame() {
        val annots = listOf(
            Annot.Mark(2, listOf(RectF(1f, 2f, 30f, 12f)), 0xFFFFEB3B.toInt(), false, "selected | text"),
            Annot.Ink(0, listOf(PointF(1f, 1f), PointF(5f, 9f)), 0xFF1565C0.toInt(), 2.5f, false),
            Annot.Note(1, PointF(40f, 50f), "a note\nwith two lines"),
        )
        val text = Drafts.encode(annots, mapOf("name" to "Sushant|Kumar"), mapOf("agree" to true))
        val (back, forms, checks) = Drafts.decode(text)
        assertEquals(3, back.size)
        assertEquals("selected | text", (back[0] as Annot.Mark).text)
        assertEquals(2, (back[1] as Annot.Ink).points.size)
        assertEquals("a note\nwith two lines", (back[2] as Annot.Note).text)
        assertEquals("Sushant|Kumar", forms["name"])
        assertEquals(true, checks["agree"])
    }

    @Test fun ocrWordBoxesPickTheRightWord() {
        // two words with a wide gap: an even split of the line would land in the wrong word
        val line = OcrLine(RectF(0f, 0f, 200f, 10f), "hi everybody", listOf(RectF(0f, 0f, 20f, 10f), RectF(100f, 0f, 200f, 10f)))
        assertEquals("everybody", OcrGeom.wordAt(listOf(line), PointF(150f, 5f))?.text)
        assertEquals("hi", OcrGeom.wordAt(listOf(line), PointF(10f, 5f))?.text)
        val r = OcrGeom.rects(listOf(line), 3, 9).single()
        assertEquals(100f, r.left, 0.5f)
        assertEquals(200f, r.right, 0.5f)
    }
}
