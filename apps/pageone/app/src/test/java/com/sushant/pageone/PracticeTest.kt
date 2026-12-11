package com.sushant.pageone

import android.graphics.RectF
import com.sushant.pageone.pdf.OcrLine
import com.sushant.pageone.pdf.Practice
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PracticeTest {
    @Test fun answerLinesAreRecognised() {
        listOf("Ans: (B)", "Answer – C", "Ans. B", "(Ans) 3", "Correct answer: goes", "Explanation: The subject is singular",
            "उत्तर: (ख)", "सही उत्तर – B", "व्याख्या – कर्ता एकवचन है", "Sol. 45", "Answer key").forEach { assertTrue(it, Practice.isAnswer(it) || it == "Answer key") }
        listOf("Answer the following questions", "उत्तर प्रदेश की राजधानी क्या है?", "Q1. Choose the correct option", "(A) go", "Answering machines were…")
            .forEach { assertFalse(it, Practice.isAnswer(it)) }
    }

    private fun lines(vararg t: String): List<OcrLine> = t.mapIndexed { i, s -> OcrLine(RectF(40f, 100f + i * 20f, 400f, 114f + i * 20f), s) }

    @Test fun anAnswerAndItsExplanationAreOneCoverUntilTheNextQuestion() {
        val c = Practice.covers(0, lines("Q1. She ____ to school.", "(A) go (B) goes", "Ans: (B)", "Explanation: singular subject takes", "goes.", "Q2. Pick the noun."))
        assertEquals(1, c.size)
        assertEquals(3, c[0].rects.size)   // Ans line, explanation, its continuation — not Q2
    }

    @Test fun answerKeyHidesTheRestOfThePage() {
        val c = Practice.covers(3, lines("Q30. Last question", "Answer key", "1. B  2. C  3. A", "4. D  5. B"))
        assertEquals(1, c.size); assertEquals(3, c[0].rects.size)
    }

    @Test fun aBigGapEndsTheAnswer() {
        val l = lines("Ans: (C)").toMutableList(); l += OcrLine(RectF(40f, 200f, 400f, 214f), "Unrelated footer text")
        assertEquals(1, Practice.covers(0, l)[0].rects.size)
    }
}
