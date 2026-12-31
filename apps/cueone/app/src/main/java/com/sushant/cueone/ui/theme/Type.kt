package com.sushant.cueone.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sushant.cueone.R

/** Google Sans: everything that can be Hindi. Google Sans Flex (rounded): guide titles and the countdown. */
@OptIn(ExperimentalTextApi::class)
private fun sans(w: Int) = Font(R.font.google_sans, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

@OptIn(ExperimentalTextApi::class)
private fun flex(w: Int) =
    Font(R.font.google_sans_flex, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.Setting("ROND", 100f)))

val Sans = FontFamily(sans(400), sans(500), sans(600), sans(700))
val Flex = FontFamily(flex(600), flex(700))

private fun t(size: Double, line: Double, w: Int, f: FontFamily = Sans) = TextStyle(fontFamily = f, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(w))
private fun TextStyle.digits() = copy(fontFeatureSettings = "tnum")

val AppTypography = Typography(
    displayLarge = t(112.0, 120.0, 600, Flex), // 3-2-1
    displayMedium = t(45.0, 52.0, 700, Flex), // app name in the opening animation
    displaySmall = t(34.0, 41.0, 700, Flex), // guide titles
    headlineLarge = t(32.0, 40.0, 500),
    headlineMedium = t(28.0, 36.0, 500),
    headlineSmall = t(24.0, 32.0, 500), // script title while editing, dialogs
    titleLarge = t(22.0, 28.0, 500), // top bars
    titleMedium = t(16.0, 22.0, 500), // script names
    titleSmall = t(14.0, 20.0, 500), // section labels
    bodyLarge = t(16.0, 26.0, 400),
    bodyMedium = t(14.0, 20.0, 400),
    bodySmall = t(12.0, 16.0, 400),
    labelLarge = t(16.0, 20.0, 500),
    labelMedium = t(14.0, 20.0, 500).digits(),
    labelSmall = t(12.0, 16.0, 500),
)

/** The script itself: his size and spacing, medium weight so it reads well at arm's length. */
fun scriptStyle(size: Int, spacing: Float): TextStyle = TextStyle(fontFamily = Sans, fontWeight = FontWeight(500), fontSize = size.sp, lineHeight = (size * spacing).sp)
