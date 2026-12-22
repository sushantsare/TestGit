package com.sushant.saveone

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sushant.saveone.data.Formats
import com.sushant.saveone.data.Settings
import com.sushant.saveone.ui.theme.DarkColors
import com.sushant.saveone.ui.theme.LightColors
import com.sushant.saveone.ui.theme.toAmoled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.pow

class ThemeAndFormatsTest {
    private fun lstar(c: Color): Double {
        val a = c.toArgb()
        fun lin(v: Int): Double { val s = v / 255.0; return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4) }
        val y = 0.2126 * lin((a shr 16) and 255) + 0.7152 * lin((a shr 8) and 255) + 0.0722 * lin(a and 255)
        return if (y > 216.0 / 24389) 116 * cbrt(y) - 16 else y * 24389 / 27
    }
    private fun d(a: Color, b: Color) = abs(lstar(a) - lstar(b))

    /** Card contrast norm (CardContrast 1): cards stand out from the page in light, dark and pure black. */
    @Test fun cardsStandOutInEveryTheme() {
        assertTrue("light cards", d(LightColors.surfaceContainer, LightColors.background) >= 3.5)
        assertTrue("dark cards", d(DarkColors.surfaceContainer, DarkColors.background) >= 3.5)
        val black = DarkColors.toAmoled()
        assertEquals(Color.Black.toArgb(), black.background.toArgb())
        assertEquals(Color.Black.toArgb(), black.surface.toArgb())
        assertTrue("pure black cards", d(black.surfaceContainer, black.background) >= 8)
        assertTrue("pure black raised controls", d(black.surfaceContainerHigh, black.surfaceContainer) >= 5)
        assertEquals(0xFF1A1A1A.toInt(), black.surfaceContainer.toArgb())
        assertEquals(0xFF262626.toInt(), black.surfaceContainerHigh.toArgb())
    }

    @Test fun keepChoices() {
        assertEquals(listOf(0, 3, 7, 14), Settings.KEEP_CHOICES)
        assertEquals(7, Settings().keepDays)
    }

    @Test fun sizesAndTimes() {
        assertEquals("0 B", Formats.size(0))
        assertEquals("640 KB", Formats.size(640 * 1024))
        assertEquals("2.5 MB", Formats.size((2.5 * 1024 * 1024).toLong()))
        val now = 1_000_000_000_000L
        assertEquals("just now", Formats.timeAgo(now - 10_000, now))
        assertEquals("5 min ago", Formats.timeAgo(now - 5 * 60_000, now))
        assertEquals("3 h ago", Formats.timeAgo(now - 3 * 3_600_000, now))
        assertEquals("2 d ago", Formats.timeAgo(now - 2 * Formats.DAY, now))
    }
}
