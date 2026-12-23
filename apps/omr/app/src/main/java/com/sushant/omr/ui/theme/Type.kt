package com.sushant.omr.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sushant.omr.R

/** Google Sans Flex, one bundled variable font, as in the approved mockups. Hindi falls back to the system font. */
@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int) =
    Font(R.font.google_sans_flex, weight = FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

private val Flex = FontFamily(flex(400), flex(500), flex(600), flex(700), flex(800))

private fun t(size: Double, line: Double, w: Int) = TextStyle(fontFamily = Flex, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(w))

/** "tnum": every digit is equally wide, so the clock does not wobble. */
private fun TextStyle.digits() = copy(fontFeatureSettings = "tnum")

val AppTypography = Typography(
    displayLarge = t(57.0, 64.0, 700).digits(), // paused clock, wordmark
    displayMedium = t(45.0, 52.0, 700).digits(), // paused clock on Home, question number
    displaySmall = t(36.0, 42.0, 700), // guide titles
    headlineLarge = t(32.0, 40.0, 700),
    headlineMedium = t(28.0, 36.0, 700).digits(), // running clock, app title, number field
    headlineSmall = t(24.0, 32.0, 600), // dialogs, setup values
    titleLarge = t(22.0, 28.0, 600), // top bars, sheets
    titleMedium = t(18.0, 24.0, 600), // big buttons, "Question 43"
    titleSmall = t(14.0, 20.0, 600), // section labels
    bodyLarge = t(16.0, 24.0, 400),
    bodyMedium = t(14.0, 20.0, 400),
    bodySmall = t(13.0, 18.0, 400),
    labelLarge = t(16.0, 20.0, 600).digits(), // buttons, row numbers
    labelMedium = t(14.0, 20.0, 600),
    labelSmall = t(12.0, 16.0, 600),
)

/** Letters inside bubbles and on the A–E keys. */
object SheetType {
    val bubble = t(15.0, 18.0, 500)
    val bubbleFilled = t(15.0, 18.0, 700)
    val key = t(24.0, 28.0, 700)
    val option = t(26.0, 32.0, 700)
}
