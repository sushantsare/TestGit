package com.sushant.newsone.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sushant.newsone.R

/** One family: Roboto Flex (variable, bundled, Latin). Emphasized display/headline use wght 800 + wdth 115. */
@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int, width: Float = 100f) = Font(
    R.font.roboto_flex,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

val FlexText = FontFamily(flex(400), flex(500), flex(600), flex(700))
val FlexEmphasis = FontFamily(flex(800, 115f), flex(700, 108f))

private val base = Typography()

val AppTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = FlexEmphasis, fontWeight = FontWeight.ExtraBold), // quiz/exam score 56sp
    displayMedium = base.displayMedium.copy(fontFamily = FlexEmphasis, fontWeight = FontWeight.ExtraBold),
    displaySmall = TextStyle(fontFamily = FlexEmphasis, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 40.sp), // question word, word page title
    headlineLarge = TextStyle(fontFamily = FlexEmphasis, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp), // tab titles
    headlineMedium = TextStyle(fontFamily = FlexEmphasis, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 32.sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = FlexText, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontFamily = FlexText, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = FlexEmphasis, fontWeight = FontWeight.Bold, fontSize = 16.5.sp, lineHeight = 22.sp), // list row word
    titleSmall = base.titleSmall.copy(fontFamily = FlexText, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = FlexText, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = FlexText, fontSize = 13.5.sp, lineHeight = 19.sp), // row meaning
    bodySmall = base.bodySmall.copy(fontFamily = FlexText),
    labelLarge = TextStyle(fontFamily = FlexText, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FlexText, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp), // chips, nav labels
    labelSmall = TextStyle(fontFamily = FlexText, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp), // SYNONYMS / ANTONYMS captions
)

/** Reader text settings (size, line spacing, font) applied to a theme style; screens never set font sizes. */
fun androidx.compose.ui.text.TextStyle.readerStyle(scale: Float, lineSpacingEm: Float, family: androidx.compose.ui.text.font.FontFamily?) =
    copy(fontSize = fontSize * scale, lineHeight = androidx.compose.ui.unit.TextUnit(lineSpacingEm, androidx.compose.ui.unit.TextUnitType.Em), fontFamily = family)
