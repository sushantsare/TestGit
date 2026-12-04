package com.sushant.videoplayer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import com.sushant.videoplayer.data.SubSize
import com.sushant.videoplayer.R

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
    headlineMedium = t(28, 36, FontWeight.ExtraBold, -0.3), headlineSmall = t(24, 32, FontWeight.ExtraBold, -0.3),
    titleLarge = t(20, 28, FontWeight.ExtraBold, -0.2), titleMedium = t(15, 22, FontWeight.Bold, 0.0),
    titleSmall = t(14, 20, FontWeight.Bold, 0.0), bodyLarge = t(16, 24, FontWeight.Medium, 0.2),
    bodyMedium = t(14, 20, FontWeight.Medium, 0.1), bodySmall = t(12.5.toInt(), 17, FontWeight.Medium, 0.2),
    labelLarge = t(14, 20, FontWeight.Bold, 0.1), labelMedium = t(12, 16, FontWeight.Bold, 0.3),
    labelSmall = t(11, 16, FontWeight.Bold, 0.5),
)


/** Big numbers in the player (seek preview, volume %, speed). */
val PlayerNumber = TextStyle(fontFamily = Manrope, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold)
val PlayerNumberSmall = TextStyle(fontFamily = Manrope, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold)

/** Subtitle text sizes (Settings → Subtitle style). */
object SubtitleType {
    fun style(size: SubSize, scale: Float = 1f): TextStyle {
        val base = when (size) { SubSize.SMALL -> 15f; SubSize.MEDIUM -> 18f; SubSize.LARGE -> 22f; SubSize.XLARGE -> 27f } * scale
        return TextStyle(fontFamily = Manrope, fontSize = base.sp, lineHeight = (base * 1.3f).sp, fontWeight = FontWeight.SemiBold,
            shadow = Shadow(Color.Black, blurRadius = 6f))
    }
}
