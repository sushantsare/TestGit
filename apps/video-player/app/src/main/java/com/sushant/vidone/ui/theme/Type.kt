@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.sushant.vidone.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sushant.vidone.R
import com.sushant.vidone.data.SubSize

/* VidOne type: Google's own fonts, as in the approved 1.2.0 mockups (android-ui-designer §43.2).
 * Google Sans (Latin + Devanagari) for titles, body and labels; Google Sans Flex for display and headline;
 * Flex with full roundness (ROND 100) for the one hero element per screen (the *Emphasized display/headline styles). */

private fun sans(w: Int) = Font(R.font.google_sans, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val GoogleSans = FontFamily(sans(400), sans(500), sans(600), sans(700))

private fun flex(w: Int, rond: Float) = Font(
    R.font.google_sans_flex,
    weight = FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.Setting("ROND", rond)),
)

val GoogleSansFlex = FontFamily(flex(400, 0f), flex(500, 0f), flex(600, 0f), flex(700, 0f))
val GoogleSansFlexRound = FontFamily(flex(400, 100f), flex(500, 100f), flex(600, 100f), flex(700, 100f))

val AppTypography: Typography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = GoogleSansFlex),
        displayMedium = t.displayMedium.copy(fontFamily = GoogleSansFlex),
        displaySmall = t.displaySmall.copy(fontFamily = GoogleSansFlex),
        headlineLarge = t.headlineLarge.copy(fontFamily = GoogleSansFlex),
        headlineMedium = t.headlineMedium.copy(fontFamily = GoogleSansFlex),
        headlineSmall = t.headlineSmall.copy(fontFamily = GoogleSansFlex),
        titleLarge = t.titleLarge.copy(fontFamily = GoogleSans),
        titleMedium = t.titleMedium.copy(fontFamily = GoogleSans),
        titleSmall = t.titleSmall.copy(fontFamily = GoogleSans),
        bodyLarge = t.bodyLarge.copy(fontFamily = GoogleSans),
        bodyMedium = t.bodyMedium.copy(fontFamily = GoogleSans),
        bodySmall = t.bodySmall.copy(fontFamily = GoogleSans),
        labelLarge = t.labelLarge.copy(fontFamily = GoogleSans),
        labelMedium = t.labelMedium.copy(fontFamily = GoogleSans),
        labelSmall = t.labelSmall.copy(fontFamily = GoogleSans),
        displayLargeEmphasized = t.displayLargeEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.Bold),
        displayMediumEmphasized = t.displayMediumEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.Bold),
        displaySmallEmphasized = t.displaySmallEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.Bold),
        headlineLargeEmphasized = t.headlineLargeEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.SemiBold),
        headlineMediumEmphasized = t.headlineMediumEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.SemiBold),
        headlineSmallEmphasized = t.headlineSmallEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.SemiBold),
        titleLargeEmphasized = t.titleLargeEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        titleMediumEmphasized = t.titleMediumEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        titleSmallEmphasized = t.titleSmallEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        bodyLargeEmphasized = t.bodyLargeEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.Medium),
        bodyMediumEmphasized = t.bodyMediumEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.Medium),
        bodySmallEmphasized = t.bodySmallEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.Medium),
        labelLargeEmphasized = t.labelLargeEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        labelMediumEmphasized = t.labelMediumEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        labelSmallEmphasized = t.labelSmallEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
    )
}

/** Big numbers in the player (seek preview, volume %, speed): the round Flex hero face, tabular digits. */
val PlayerNumber = TextStyle(fontFamily = GoogleSansFlexRound, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
val PlayerNumberSmall = TextStyle(fontFamily = GoogleSansFlexRound, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")

/** Subtitle text sizes (Settings → Subtitle style). */
object SubtitleType {
    fun style(size: SubSize, scale: Float = 1f): TextStyle {
        val base = when (size) { SubSize.SMALL -> 15f; SubSize.MEDIUM -> 18f; SubSize.LARGE -> 22f; SubSize.XLARGE -> 27f } * scale
        return TextStyle(fontFamily = GoogleSans, fontSize = base.sp, lineHeight = (base * 1.3f).sp, fontWeight = FontWeight.Medium,
            shadow = Shadow(Color.Black, blurRadius = 6f))
    }
}
