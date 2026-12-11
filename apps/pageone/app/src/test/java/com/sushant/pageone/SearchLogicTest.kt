package com.sushant.pageone

import android.graphics.PointF
import android.graphics.RectF
import com.sushant.pageone.data.FtsQuery
import com.sushant.pageone.pdf.Ocr
import com.sushant.pageone.pdf.OcrGeom
import com.sushant.pageone.pdf.OcrLine
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SearchLogicTest {
    @Test fun ftsQueryQuotesAndPrefixesEveryWord() {
        assertEquals("\"trophic\"* \"lev\"*", FtsQuery.of("  trophic lev "))
        assertEquals("\"Iago's\"*", FtsQuery.of("Iago's"))
        assertNull(FtsQuery.of("  ,  "))
        assertEquals("\"परीक्षा\"*", FtsQuery.of("परीक्षा"))
        assertEquals("\"a\"* \"b\"*", FtsQuery.of("a \"b\""))
    }

    @Test fun snippetPartsMarkTheWords() {
        val p = FtsQuery.parts("…one [[trophic]] [[level]] to…")
        assertEquals(listOf("…one " to false, "trophic" to true, " " to false, "level" to true, " to…" to false), p)
    }

    private val lines = listOf(
        OcrLine(RectF(0f, 0f, 100f, 10f), "abcdefghij"),
        OcrLine(RectF(0f, 20f, 50f, 30f), "klmno"),
    )

    @Test fun matchAcrossOcrLinesGetsOneRectPerLine() {
        val r = OcrGeom.rects(lines, 8, 5)     // "ij\nkl"
        assertEquals(2, r.size)
        assertEquals(80f, r[0].left, 0.01f); assertEquals(100f, r[0].right, 0.01f)
        assertEquals(0f, r[1].left, 0.01f); assertEquals(20f, r[1].right, 0.01f)
    }

    @Test fun ocrSelectionAndWord() {
        val sel = OcrGeom.select(lines, PointF(25f, 5f), PointF(25f, 25f))!!
        assertEquals("cdefghij\nkl", sel.text)
        val w = OcrGeom.wordAt(listOf(OcrLine(RectF(0f, 0f, 110f, 10f), "drama of guilt")), PointF(65f, 5f))!!
        assertEquals("of", w.text)
    }

    @Test fun twoColumnPagesReadLeftColumnFirst() {
        fun b(l: Float, t: Float, r: Float, txt: String) = Ocr.Blk(RectF(l, t, r, t + 10), listOf(OcrLine(RectF(l, t, r, t + 10), txt)))
        val order = Ocr.order(listOf(b(320f, 100f, 580f, "R1"), b(20f, 100f, 280f, "L1"), b(20f, 40f, 580f, "Title"), b(20f, 200f, 280f, "L2"), b(320f, 150f, 580f, "R2")), 600f)
        assertEquals(listOf("Title", "L1", "L2", "R1", "R2"), order.flatMap { it.lines }.map { it.text })
    }

    @Test fun ocrLinesSurviveStorage() {
        val back = Ocr.decode(Ocr.encode(lines))
        assertEquals(lines.map { it.text }, back.map { it.text })
        assertEquals(lines[1].box, back[1].box)
    }
}
