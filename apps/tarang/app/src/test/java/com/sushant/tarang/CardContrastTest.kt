package com.sushant.tarang

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.sushant.tarang.ui.theme.TarangDark
import com.sushant.tarang.ui.theme.TarangLight
import com.sushant.tarang.ui.theme.pureBlack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Card contrast norm (Dec 2026): cards stand out from the page in every mode, and buttons from the cards. */
class CardContrastTest {
    private fun lin(c: Float) = if (c <= 0.04045f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    private fun lstar(c: Color): Float {
        val y = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
        val f = if (y > 0.008856f) Math.cbrt(y.toDouble()).toFloat() else 7.787f * y + 16f / 116f
        return 116f * f - 16f
    }
    private fun dl(a: Color, b: Color) = kotlin.math.abs(lstar(a) - lstar(b))

    private fun check(name: String, cs: ColorScheme, minCard: Float, minRaised: Float) {
        val card = dl(cs.surfaceContainer, cs.background)
        val raised = dl(cs.surfaceContainerHigh, cs.surfaceContainer)
        assertTrue("$name: cards ΔL* $card < $minCard", card >= minCard)
        assertTrue("$name: buttons over cards ΔL* $raised < $minRaised", raised >= minRaised)
    }

    @Test fun light() = check("light", TarangLight, 3.5f, 2f)
    @Test fun dark() = check("dark", TarangDark, 3.5f, 2f)
    @Test fun pureBlackLadder() {
        val pb = TarangDark.pureBlack()
        assertEquals(Color.Black, pb.background)
        assertEquals(Color(0xFF1A1A1A), pb.surfaceContainer)
        assertEquals(Color(0xFF262626), pb.surfaceContainerHigh)
        check("pure black", pb, 8f, 5f)
    }
}
