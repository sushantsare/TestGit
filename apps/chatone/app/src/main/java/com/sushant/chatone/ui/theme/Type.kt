@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.sushant.chatone.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sushant.chatone.R

/** Roboto Flex (variable, bundled). Expressive style: heavier display/headline weights, calm body. */
private fun flex(w: Int) = Font(R.font.roboto_flex, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val RobotoFlex = FontFamily(flex(400), flex(500), flex(600), flex(650), flex(700), flex(760))

private fun t(size: Int, line: Int, w: Int, ls: Double = 0.0) =
    TextStyle(fontFamily = RobotoFlex, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(w), letterSpacing = ls.sp)

val AppTypography = Typography(
    displayLarge = t(57, 64, 760, -0.5), displayMedium = t(45, 52, 760, -0.5),
    displaySmall = t(36, 44, 760, -0.5), headlineLarge = t(34, 40, 760, -0.8),
    headlineMedium = t(28, 36, 700, -0.4), headlineSmall = t(24, 32, 700, -0.2),
    titleLarge = t(22, 28, 650, -0.1), titleMedium = t(16, 24, 650, 0.1),
    titleSmall = t(14, 20, 650, 0.1), bodyLarge = t(16, 24, 400, 0.2),
    bodyMedium = t(14, 20, 400, 0.2), bodySmall = t(12, 16, 400, 0.3),
    labelLarge = t(14, 20, 650, 0.1), labelMedium = t(12, 16, 650, 0.4),
    labelSmall = t(11, 16, 650, 0.5),
)
