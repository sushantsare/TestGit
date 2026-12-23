package com.sushant.omr

import com.sushant.omr.data.BugReport
import com.sushant.omr.data.Format
import com.sushant.omr.data.PdfPlan
import com.sushant.omr.ui.SAFE_ROUTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun clockCountsStartedSeconds() {
        assertEquals("2:30:00", Format.clock(9_000_000))
        assertEquals("2:30:00", Format.clock(8_999_500))
        assertEquals("0:00:01", Format.clock(1))
        assertEquals("0:00:00", Format.clock(0))
        assertEquals("5:00:00", Format.clock(300 * 60_000L))
    }

    @Test fun spans() {
        assertEquals("2 h 14 min", Format.span(8_040_000))
        assertEquals("2 h", Format.span(7_200_000))
        assertEquals("14 min", Format.span(840_000))
        assertEquals("45 sec", Format.span(45_000))
    }

    @Test fun nextTestNames() {
        assertEquals("TRE 4.0 Mock 8", Format.nextName("TRE 4.0 Mock 7"))
        assertEquals("Mock 10", Format.nextName("Mock 9"))
        assertEquals("English full paper", Format.nextName("English full paper"))
        assertEquals("", Format.nextName(""))
        assertEquals("id 1000000", Format.nextName("id 999999"))
        assertEquals("12345679", Format.nextName("12345678"))
    }

    @Test fun fileNamesAreSafe() {
        assertEquals("TRE 4.0 Mock 7.pdf", Format.fileName("TRE 4.0 Mock 7"))
        assertEquals("ab c.pdf", Format.fileName("a/b: c?*"))
        assertEquals("मॉक 3.pdf", Format.fileName("मॉक 3"))
        assertEquals("OMR sheet.pdf", Format.fileName("///"))
        assertEquals("OMR sheet.pdf", Format.fileName(".."))
    }

    @Test fun lettersAndRanges() {
        assertEquals("ABCDEF", (0..5).joinToString("") { Format.letter(it) })
        assertEquals("A–E", Format.range(5))
        assertEquals("A–D", Format.range(4))
        assertEquals("English · 19 Dec", Format.details("English", "", "19 Dec"))
    }

    /** Every question has its own place, for every size he can pick. The old app lost about 40 of 200. */
    @Test fun everyQuestionIsOnThePdf() {
        listOf(4, 5, 6).forEach { options ->
            listOf(1, 30, 31, 120, 150, 151, 200, 300).forEach { n ->
                val cells = (1..n).map { PdfPlan.cell(it, options) }
                assertEquals("$n/$options", n, cells.toSet().size)
                assertTrue(cells.all { it.row in 0 until PdfPlan.ROWS && it.col in 0 until PdfPlan.columns(options) })
                assertEquals(PdfPlan.gridPages(n, options) - 1, cells.last().page)
            }
        }
        assertEquals(1, PdfPlan.gridPages(150, 5))
        assertEquals(2, PdfPlan.gridPages(200, 5))
    }

    @Test fun answerListIsComplete() {
        val lines = PdfPlan.answerLines(12, mapOf(1 to 1, 2 to 3, 12 to 4))
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("1-B, 2-D, 3-blank"))
        assertEquals("11-blank, 12-E", lines[1])
        assertEquals(300, PdfPlan.answerLines(300, emptyMap()).joinToString(", ").split(", ").size)
    }

    @Test fun onlyKnownRoutesOpen() {
        listOf("home", "sheet", "settings", "finished/1766400000000").forEach { assertTrue(it, SAFE_ROUTE.matches(it)) }
        listOf("setup", "finished/", "finished/1/x", "finished/abc", "http://x", "").forEach { assertFalse(it, SAFE_ROUTE.matches(it)) }
    }

    @Test fun bugReportHasEverythingClaudeNeeds() {
        val text = BugReport.build(
            BugReport.Facts(
                app = "OMR", versionName = "1.2.0", versionCode = 5, android = "17", api = 37, device = "Google Pixel 8",
                fontScale = 1.4f, widthDp = 411, heightDp = 914, theme = "DARK", pureBlack = true,
                counters = mapOf("test_started" to 3L), crashLog = "=== old\nA\n=== 01 Dec 2026 · v1.2.0\njava.lang.IllegalStateException: boom",
                recentLog = "I/OMR: hello", time = "03 Dec 2026 10:00:00",
            ),
        )
        listOf(
            "version: 1.2.0 (5)", "API 37", "Google Pixel 8", "fontScale: 1.4", "411x914 dp", "theme: DARK · pureBlack: true",
            "test_started = 3", "IllegalStateException: boom", "I/OMR: hello",
        ).forEach { assertTrue(it, text.contains(it)) }
        assertTrue("only the last crash", !text.contains("=== old"))
    }
}
