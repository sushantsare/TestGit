package com.sushant.chatone

import com.sushant.chatone.data.BugReport
import com.sushant.chatone.data.ChatRepository
import com.sushant.chatone.ui.UsernameRules
import com.sushant.chatone.ui.components.initials
import com.sushant.chatone.ui.components.isOnline
import com.sushant.chatone.ui.screens.inviteRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun usernameRules() {
        assertTrue(UsernameRules.valid("sushant"))
        assertTrue(UsernameRules.valid("@Sushant.K_1"))   // @ and capitals are normalised away
        assertTrue(!UsernameRules.valid("ab"))
        assertTrue(!UsernameRules.valid("x".repeat(25)))
        assertTrue(!UsernameRules.valid("has space"))
        assertTrue(!UsernameRules.valid("hindi_नाम"))
        assertEquals("sushant", UsernameRules.normalise("  @Sushant "))
    }

    @Test fun inviteLinks() {
        assertEquals("user/sushant", inviteRoute("chatone://u/sushant"))
        assertEquals("join/a1b2c3d4e5f6a7b8c9", inviteRoute("chatone://g/a1b2c3d4e5f6a7b8c9"))
        assertNull(inviteRoute("https://evil.example/u/sushant"))
        assertNull(inviteRoute("chatone://u/../settings"))
        assertNull(inviteRoute("chatone://g/NOTHEX"))
    }

    @Test fun serverTimes() {
        assertEquals(1_766_400_000_123L, ChatRepository.ts("2025-12-22T10:40:00.123+00:00"))
        assertEquals(1_766_400_000_123L, ChatRepository.ts("2025-12-22T10:40:00.123456+00:00"))
        assertEquals(0L, ChatRepository.ts(null))
        assertEquals(0L, ChatRepository.ts("not a time"))
    }

    @Test fun presenceAndInitials() {
        val now = 10_000_000L
        assertTrue(isOnline(now - 30_000, now))
        assertTrue(!isOnline(now - 120_000, now))
        assertTrue(!isOnline(0, now))
        assertEquals("SK", initials("Sushant  Kumar"))
        assertEquals("A", initials("aarav"))
        assertEquals("?", initials("   "))
    }

    @Test fun bugReportHasEverythingClaudeNeeds() {
        val text = BugReport.build(
            BugReport.Facts(
                app = "Starter", versionName = "1.2.0", versionCode = 5, android = "17", api = 37, device = "Google Pixel 8",
                fontScale = 1.4f, widthDp = 411, heightDp = 914, theme = "DARK", pureBlack = true,
                counters = mapOf("message_sent" to 3L), crashLog = "=== old\nA\n=== 01 Dec 2026 · v1.2.0\njava.lang.IllegalStateException: boom",
                recentLog = "I/Starter: hello", time = "03 Dec 2026 10:00:00",
            ),
        )
        listOf("version: 1.2.0 (5)", "API 37", "Google Pixel 8", "fontScale: 1.4", "411x914 dp", "theme: DARK · pureBlack: true",
            "message_sent = 3", "IllegalStateException: boom", "I/Starter: hello").forEach { assertTrue(it, text.contains(it)) }
        assertTrue("only the last crash", !text.contains("=== old"))
    }
}
