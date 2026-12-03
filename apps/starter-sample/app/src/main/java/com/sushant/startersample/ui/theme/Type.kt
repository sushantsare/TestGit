package com.sushant.startersample.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sushant.startersample.R

/** Manrope, bundled (no downloadable fonts). Devanagari falls back to the system Noto font at matching weight. */
val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal), Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold), Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
)

private fun t(size: Int, line: Int, w: FontWeight, ls: Double = 0.0) =
    TextStyle(fontFamily = Manrope, fontSize = size.sp, lineHeight = line.sp, fontWeight = w, letterSpacing = ls.sp)

val AppTypography = Typography(
    displayLarge = t(57, 64, FontWeight.ExtraBold, -0.5), displayMedium = t(45, 52, FontWeight.ExtraBold, -0.5),
    displaySmall = t(36, 44, FontWeight.ExtraBold, -0.5), headlineLarge = t(32, 40, FontWeight.ExtraBold, -0.5),
    headlineMedium = t(28, 36, FontWeight.ExtraBold, -0.3), headlineSmall = t(24, 32, FontWeight.ExtraBold, -0.2),
    titleLarge = t(21, 28, FontWeight.ExtraBold, -0.2), titleMedium = t(16, 24, FontWeight.Bold, 0.1),
    titleSmall = t(14, 20, FontWeight.Bold, 0.1), bodyLarge = t(16, 24, FontWeight.Medium, 0.2),
    bodyMedium = t(14, 20, FontWeight.Medium, 0.2), bodySmall = t(12, 16, FontWeight.Medium, 0.3),
    labelLarge = t(14, 20, FontWeight.Bold, 0.1), labelMedium = t(12, 16, FontWeight.Bold, 0.4),
    labelSmall = t(11, 16, FontWeight.Bold, 0.5),
)
