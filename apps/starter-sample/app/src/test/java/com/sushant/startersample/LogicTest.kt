package com.sushant.startersample

import com.sushant.startersample.data.BugReport
import com.sushant.startersample.ui.ItemRules
import com.sushant.startersample.ui.TitleError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun titleRules() {
        assertEquals(TitleError.EMPTY, ItemRules.titleError(""))
        assertEquals(TitleError.EMPTY, ItemRules.titleError("   "))
        assertEquals(TitleError.TOO_LONG, ItemRules.titleError("x".repeat(ItemRules.MAX_TITLE + 1)))
        assertNull(ItemRules.titleError("Milk"))
        assertNull(ItemRules.titleError("  " + "x".repeat(ItemRules.MAX_TITLE) + "  "))
    }

    @Test fun bugReportHasEverythingClaudeNeeds() {
        val text = BugReport.build(
            BugReport.Facts(
                app = "Starter", versionName = "1.2.0", versionCode = 5, android = "17", api = 37, device = "Google Pixel 8",
                fontScale = 1.4f, widthDp = 411, heightDp = 914, theme = "DARK", pureBlack = true,
                counters = mapOf("item_saved" to 3L), crashLog = "=== old\nA\n=== 01 Dec 2026 · v1.2.0\njava.lang.IllegalStateException: boom",
                recentLog = "I/Starter: hello", time = "03 Dec 2026 10:00:00",
            ),
        )
        listOf("version: 1.2.0 (5)", "API 37", "Google Pixel 8", "fontScale: 1.4", "411x914 dp", "theme: DARK · pureBlack: true",
            "item_saved = 3", "IllegalStateException: boom", "I/Starter: hello").forEach { assertTrue(it, text.contains(it)) }
        assertTrue("only the last crash", !text.contains("=== old"))
    }
}
