package com.sushant.cueone.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/* Seed #0B86A8 (the icon's teal-blue), tonal_spot, spec 2025, from Google's Material Color Utilities, at card
 * contrast level 2 of 10 (his pick). Generated: change design/DESIGN_SPEC.md first, then regenerate. */

val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF26667D),
    onPrimary = Color(0xFFF2FAFF),
    primaryContainer = Color(0xFFA7E3FD),
    onPrimaryContainer = Color(0xFF085369),
    inversePrimary = Color(0xFFA7E3FD),
    secondary = Color(0xFF4D626C),
    onSecondary = Color(0xFFF2FAFF),
    secondaryContainer = Color(0xFFCFE6F2),
    onSecondaryContainer = Color(0xFF40555E),
    tertiary = Color(0xFF4E5F84),
    onTertiary = Color(0xFFF9F8FF),
    tertiaryContainer = Color(0xFFC0D1FD),
    onTertiaryContainer = Color(0xFF36476B),
    error = Color(0xFFA83836),
    onError = Color(0xFFFFF7F6),
    errorContainer = Color(0xFFFA746F),
    onErrorContainer = Color(0xFF6E0A12),
    background = Color(0xFFF7FAFC),
    onBackground = Color(0xFF2B3438),
    surface = Color(0xFFF7FAFC),
    onSurface = Color(0xFF2B3438),
    surfaceVariant = Color(0xFFDBE4E9),
    onSurfaceVariant = Color(0xFF586065),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF2F6),
    surfaceContainer = Color(0xFFE8EDF1),
    surfaceContainerHigh = Color(0xFFE1E7EC),
    surfaceContainerHighest = Color(0xFFDAE2E7),
    surfaceBright = Color(0xFFF7FAFC),
    surfaceDim = Color(0xFFD2DBE1),
    outline = Color(0xFF737C81),
    outlineVariant = Color(0xFFAAB3B8),
    inverseSurface = Color(0xFF2B3438),
    inverseOnSurface = Color(0xFFEFF3F5),
    scrim = Color.Black, surfaceTint = Color.Transparent,
)

val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFA1CDE1),
    onPrimary = Color(0xFF164556),
    primaryContainer = Color(0xFF2C5869),
    onPrimaryContainer = Color(0xFFBDEAFF),
    inversePrimary = Color(0xFF396576),
    secondary = Color(0xFFB4CAD5),
    onSecondary = Color(0xFF2E434C),
    secondaryContainer = Color(0xFF293E47),
    onSecondaryContainer = Color(0xFFACC3CE),
    tertiary = Color(0xFFD4DFFF),
    onTertiary = Color(0xFF3E5074),
    tertiaryContainer = Color(0xFFC0D1FD),
    onTertiaryContainer = Color(0xFF36476B),
    error = Color(0xFFFA746F),
    onError = Color(0xFF490006),
    errorContainer = Color(0xFF871F21),
    onErrorContainer = Color(0xFFFF9993),
    background = Color(0xFF0B0F11),
    onBackground = Color(0xFFDEE7EC),
    surface = Color(0xFF0B0F11),
    onSurface = Color(0xFFDEE7EC),
    surfaceVariant = Color(0xFF1F272B),
    onSurfaceVariant = Color(0xFFA4ACB1),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF11171A),
    surfaceContainer = Color(0xFF161D20),
    surfaceContainerHigh = Color(0xFF1C2327),
    surfaceContainerHighest = Color(0xFF212A2E),
    surfaceBright = Color(0xFF252D31),
    surfaceDim = Color(0xFF0B0F11),
    outline = Color(0xFF6E777B),
    outlineVariant = Color(0xFF41494E),
    inverseSurface = Color(0xFFF7FAFC),
    inverseOnSurface = Color(0xFF525658),
    scrim = Color.Black, surfaceTint = Color.Transparent,
)

/** Pure black (AMOLED): every surface role, because cards, bars, sheets and dialogs read surfaceContainer*. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF151515),
    surfaceContainer = Color(0xFF1D1D1D),
    surfaceContainerHigh = Color(0xFF292929),
    surfaceContainerHighest = Color(0xFF333333),
    surfaceVariant = Color(0xFF262626),
    surfaceBright = Color(0xFF333333),
    outlineVariant = Color(0xFF333333),
)

/** Camera screen colours that never change with the theme: they sit on the picture. */
@Immutable
data class CamColors(
    val onVideo: Color = Color.White,
    val shade: Color = Color(0x99000000),
    val dim: Color = Color(0x77000000),
    val record: Color = Color(0xFFE5383B),
    val level: Color = Color(0xFF7FD6A4),
    val levelOff: Color = Color(0x66FFFFFF),
    val cancel: Color = Color.White,
    val onCancel: Color = Color(0xFF111111),
    val gridLine: Color = Color(0x99FFFFFF),
    val black: Color = Color.Black,
)

val LocalCamColors = staticCompositionLocalOf { CamColors() }

/** Ready-made script colours: background, text. */
val ScriptPairs: List<Pair<Color, Color>> = listOf(
    Color(0xFF000000) to Color(0xFFFFFFFF), Color(0xFFFFFFFF) to Color(0xFF000000), Color(0xFF000000) to Color(0xFFFFE45C),
    Color(0xFF10233A) to Color(0xFFEAF3FF), Color(0xFFFFF4DC) to Color(0xFF2B1D00),
)
val TextSwatches = listOf(0xFFFFFFFF, 0xFFFFE9A8, 0xFFFFE45C, 0xFFB8F5C8, 0xFFBFE4FF, 0xFF000000).map { Color(it) }
val BackSwatches = listOf(0xFF000000, 0xFF12281F, 0xFF10233A, 0xFF3A1420, 0xFFFFF4DC, 0xFFFFFFFF).map { Color(it) }
val HueStops = listOf(0xFFFF4444, 0xFFFFDD44, 0xFF44DD66, 0xFF44DDEE, 0xFF4466FF, 0xFFDD44FF, 0xFFFF4444).map { Color(it) }

/** Black to the colour to white: the track of the light-or-dark slider. */
fun lightStops(middle: Color) = listOf(Color.Black, middle, Color.White)
