package com.sushant.splitone

import com.sushant.splitone.data.BugReport
import com.sushant.splitone.media.Cut
import com.sushant.splitone.media.SplitPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private val s = 1_000_000L

    private fun assertContiguous(cuts: List<Cut>, durationUs: Long, partUs: Long) {
        assertEquals(0L, cuts.first().startUs)
        assertEquals(durationUs, cuts.last().endUs)
        cuts.zipWithNext().forEach { (a, b) -> assertEquals("no gap, no overlap", a.endUs, b.startUs) }
        cuts.forEach { assertTrue("part ${it.durationUs} over the limit", it.durationUs <= partUs) }
    }

    @Test fun keyframeCutsStayWithinTheLimit() {
        val keys = (0L until 600L).map { it * s } // a key frame every second, 10 minutes
        val cuts = SplitPlan.atKeyframes(keys, 600 * s, 90 * s)!!
        assertContiguous(cuts, 600 * s, 90 * s)
        assertEquals(7, cuts.size) // 6 × 90 + 60
        assertEquals(60 * s, cuts.last().durationUs)
    }

    @Test fun keyframeCutsUseTheLastKeyframeBeforeTheLimit() {
        val keys = listOf(0L, 40 * s, 85 * s, 95 * s, 170 * s)
        val cuts = SplitPlan.atKeyframes(keys, 200 * s, 90 * s)!!
        assertEquals(listOf(Cut(0, 85 * s), Cut(85 * s, 170 * s), Cut(170 * s, 200 * s)), cuts)
    }

    @Test fun keyframesTooFarApartNeedRemaking() {
        assertNull(SplitPlan.atKeyframes(listOf(0L, 100 * s), 200 * s, 90 * s))
        assertNull(SplitPlan.atKeyframes(emptyList(), 200 * s, 90 * s))
    }

    @Test fun shortVideoIsOnePart() {
        val cuts = SplitPlan.atKeyframes(listOf(0L, 2 * s), 40 * s, 90 * s)!!
        assertEquals(listOf(Cut(0, 40 * s)), cuts)
    }

    @Test fun shortLastPartIsKept() {
        val cuts = SplitPlan.exact(184 * s, 90 * s)
        assertEquals(listOf(90 * s, 90 * s, 4 * s), cuts.map { it.durationUs })
        assertContiguous(cuts, 184 * s, 90 * s)
    }

    @Test fun exactCutsDropAHairThinTail() {
        val cuts = SplitPlan.exact(180 * s + 100_000, 90 * s)
        assertEquals(2, cuts.size)
    }

    @Test fun summaries() {
        assertEquals(SplitPlan.Summary.EvenPlusLast(5, 90, 72), SplitPlan.summary(SplitPlan.exact((5 * 90 + 72) * s, 90 * s), 90))
        assertEquals(SplitPlan.Summary.Even(3, 60), SplitPlan.summary(SplitPlan.exact(180 * s, 60 * s), 60))
        assertEquals(SplitPlan.Summary.Even(1, 40), SplitPlan.summary(listOf(Cut(0, 40 * s)), 90))
        assertEquals(SplitPlan.Summary.UpTo(90), SplitPlan.summary(listOf(Cut(0, 85 * s), Cut(85 * s, 170 * s), Cut(170 * s, 260 * s), Cut(260 * s, 280 * s)), 90))
    }

    @Test fun shareBatchesOfTen() {
        assertEquals(listOf(1..10, 11..20, 21..23), SplitPlan.batches(23, 10))
        assertEquals(listOf(1..6), SplitPlan.batches(6, 10))
    }

    @Test fun formats() {
        assertEquals("1:30", SplitPlan.clock(90_000))
        assertEquals("51:06", SplitPlan.clock(3_066_000))
        assertEquals("1:02:03", SplitPlan.clock(3_723_000))
        assertEquals("182 MB", SplitPlan.size(182L * 1024 * 1024))
        assertEquals("1.2 GB", SplitPlan.size(1229L * 1024 * 1024))
    }

    @Test fun bugReportHasEverythingClaudeNeeds() {
        val text = BugReport.build(
            BugReport.Facts(
                app = "SplitOne", versionName = "1.2.0", versionCode = 5, android = "17", api = 37, device = "Google Pixel 8",
                fontScale = 1.4f, widthDp = 411, heightDp = 914, theme = "DARK", pureBlack = true,
                counters = mapOf("split_done" to 3L), crashLog = "=== old\nA\n=== 01 Dec 2026 · v1.2.0\njava.lang.IllegalStateException: boom",
                recentLog = "I/SplitOne: hello", time = "03 Dec 2026 10:00:00",
            ),
        )
        listOf("version: 1.2.0 (5)", "API 37", "Google Pixel 8", "fontScale: 1.4", "411x914 dp", "theme: DARK · pureBlack: true",
            "split_done = 3", "IllegalStateException: boom", "I/SplitOne: hello").forEach { assertTrue(it, text.contains(it)) }
        assertTrue("only the last crash", !text.contains("=== old"))
    }
}
