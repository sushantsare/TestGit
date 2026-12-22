@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.sushant.gymone.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sushant.gymone.R

/** One bundled variable font, Google Sans Flex. Titles and big numbers use its rounded axis at heavy weights. */
private fun flex(weight: Int, round: Float = 0f) = Font(
    R.font.google_sans_flex, weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("ROND", round)),
)

val TextFont = FontFamily(flex(400), flex(500), flex(600), flex(700))
val RoundFont = FontFamily(flex(700, 100f), flex(800, 100f), flex(900, 100f))

private fun t(size: Double, line: Int, w: Int, ls: Double = 0.0) =
    TextStyle(fontFamily = TextFont, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(w), letterSpacing = ls.sp)

private fun r(size: Int, line: Int, w: Int = 800, ls: Double = -0.3) =
    TextStyle(fontFamily = RoundFont, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(w), letterSpacing = ls.sp, fontFeatureSettings = "tnum")

val AppTypography = Typography(
    displayLarge = r(76, 74, 900, -2.0), displayMedium = r(56, 58, 900, -1.0), displaySmall = r(44, 48, 900, -0.5),
    headlineLarge = r(36, 40), headlineMedium = r(28, 34), headlineSmall = r(24, 30),
    titleLarge = t(22.0, 28, 600), titleMedium = t(16.0, 22, 600), titleSmall = t(16.0, 22, 700),
    bodyLarge = t(16.0, 23, 400), bodyMedium = t(14.5, 20, 400), bodySmall = t(13.0, 18, 400),
    labelLarge = t(16.0, 22, 700), labelMedium = t(14.0, 20, 600), labelSmall = t(12.5, 16, 600),
)

/** Big numbers and hero titles grow only a little with the system font size, so they never cover what is around them. */
@Composable
@ReadOnlyComposable
fun TextStyle.capped(max: Float = 1.15f): TextStyle {
    val s = LocalDensity.current.fontScale
    return if (s <= max) this else copy(fontSize = fontSize * (max / s), lineHeight = lineHeight * (max / s))
}
