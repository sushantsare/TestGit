package com.sushant.tarang

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.sushant.tarang.ui.theme.TarangDark
import com.sushant.tarang.ui.theme.TarangLight
import com.sushant.tarang.ui.theme.pureBlack
import com.sushant.tarang.ui.theme.withCardContrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Card contrast norm (Dec 2026): cards stand out from the page in every mode, and each slider step is stronger. */
class CardContrastTest {
    private fun lin(c: Float) = if (c <= 0.04045f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    private fun lstar(c: Color): Float {
        val y = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
        val f = if (y > 0.008856f) Math.cbrt(y.toDouble()).toFloat() else 7.787f * y + 16f / 116f
        return 116f * f - 16f
    }
    private fun dl(a: Color, b: Color) = kotlin.math.abs(lstar(a) - lstar(b))

    private fun check(name: String, base: ColorScheme, minCard: Float, minStrong: Float, minRaised: Float) {
        var last = -1f
        for (lv in 0..2) {
            val cs = base.withCardContrast(lv)
            assertEquals("$name: background never changes", base.background, cs.background)
            val card = dl(cs.surfaceContainer, cs.background)
            val raised = dl(cs.surfaceContainerHigh, cs.surfaceContainer)
            if (lv == 0) assertTrue("$name Normal: cards ΔL* $card < $minCard", card >= minCard)
            if (lv == 1) assertTrue("$name Strong: cards ΔL* $card < $minStrong", card >= minStrong)
            // the norm's button-over-card step at Normal; stronger levels keep the scheme's own spacing (at least 80% of it)
            val needRaised = if (lv == 0) minRaised else minRaised * 0.8f
            assertTrue("$name level $lv: buttons over cards ΔL* $raised < $needRaised", raised >= needRaised)
            assertTrue("$name level $lv is not stronger ($last → $card)", card > last + 0.8f)
            last = card
        }
    }

    @Test fun light() = check("light", TarangLight, 3.5f, 5.5f, 2f)
    @Test fun dark() = check("dark", TarangDark, 3.5f, 5.5f, 2f)
    @Test fun pureBlackLadder() {
        val pb = TarangDark.pureBlack()
        assertEquals(Color.Black, pb.background)
        assertEquals(Color(0xFF1A1A1A), pb.surfaceContainer)
        assertEquals(Color(0xFF262626), pb.surfaceContainerHigh)
        check("pure black", pb, 8f, 12f, 5f)
    }
}
