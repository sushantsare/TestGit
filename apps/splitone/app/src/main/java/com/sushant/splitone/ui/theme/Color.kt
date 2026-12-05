package com.sushant.splitone.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/* Warm ledger (Sushant's house style 1): cream paper, deep indigo ink, saffron accent.
 * android-ui-designer replaces this file with the app's own tokens; keep the names. */

val WarmLightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF2C3E8C), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3FA), onPrimaryContainer = Color(0xFF14215A),
    secondary = Color(0xFF8A5A1E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE3C2), onSecondaryContainer = Color(0xFF5A3300),
    tertiary = Color(0xFF1F7A45), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDF3E5), onTertiaryContainer = Color(0xFF14532D),
    error = Color(0xFFB3261E), onError = Color.White, errorContainer = Color(0xFFFFE0D6), onErrorContainer = Color(0xFF7A1A12),
    background = Color(0xFFFBF6EE), onBackground = Color(0xFF1E1B16),
    surface = Color(0xFFFBF6EE), onSurface = Color(0xFF1E1B16),
    surfaceVariant = Color(0xFFF3EADB), onSurfaceVariant = Color(0xFF6A6155),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFDF8), surfaceContainer = Color(0xFFFFFDF8),
    surfaceContainerHigh = Color(0xFFF3EADB), surfaceContainerHighest = Color(0xFFEDE2D0),
    surfaceBright = Color(0xFFFFFDF8), surfaceDim = Color(0xFFEDE4D6),
    outline = Color(0xFF8C8273), outlineVariant = Color(0xFFE6DACA),
    inverseSurface = Color(0xFF322F2A), inverseOnSurface = Color(0xFFF5EFE4), inversePrimary = Color(0xFFB9C4FF),
    scrim = Color.Black, surfaceTint = Color.Transparent,
)

val WarmDarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFB9C4FF), onPrimary = Color(0xFF0F1E5C),
    primaryContainer = Color(0xFF26304F), onPrimaryContainer = Color(0xFFDDE3FA),
    secondary = Color(0xFFFFB869), onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF5A3A12), onSecondaryContainer = Color(0xFFFFDDB5),
    tertiary = Color(0xFF7DD9A0), onTertiary = Color(0xFF00391C),
    tertiaryContainer = Color(0xFF1E3A2A), onTertiaryContainer = Color(0xFF9EE6B8),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF4A2A20), onErrorContainer = Color(0xFFFFDAD4),
    background = Color(0xFF16130F), onBackground = Color(0xFFEDE6DA),
    surface = Color(0xFF16130F), onSurface = Color(0xFFEDE6DA),
    surfaceVariant = Color(0xFF2C2720), onSurfaceVariant = Color(0xFFB5AA9A),
    surfaceContainerLowest = Color(0xFF110E0B), surfaceContainerLow = Color(0xFF211D18), surfaceContainer = Color(0xFF211D18),
    surfaceContainerHigh = Color(0xFF2C2720), surfaceContainerHighest = Color(0xFF37312A),
    surfaceBright = Color(0xFF3A342C), surfaceDim = Color(0xFF16130F),
    outline = Color(0xFF8F8576), outlineVariant = Color(0xFF3A342C),
    inverseSurface = Color(0xFFEDE6DA), inverseOnSurface = Color(0xFF322F2A), inversePrimary = Color(0xFF2C3E8C),
    scrim = Color.Black, surfaceTint = Color.Transparent,
)

/** Pure black (AMOLED): every surface role, because cards, bars, sheets and dialogs read surfaceContainer*. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E0E0E),
    surfaceContainer = Color(0xFF0E0E0E),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF242424),
    surfaceBright = Color(0xFF2A2A2A),
    outlineVariant = Color(0xFF2A2A2A),
)

/** Colours Material has no role for (house style): cards, saffron accent, status. Always read through LocalAppColors. */
@Immutable
data class AppColors(
    val card: Color, val cardBorder: Color,
    val accent: Color, val onAccent: Color,
    val success: Color, val successContainer: Color,
    val warn: Color, val info: Color, val onInfo: Color,
    /** text and icons on video thumbnails and the player (duration badge, play glyph, controls) */
    val scrim: Color = Color(0x99000000), val onScrim: Color = Color(0xFFFFFFFF),
    val player: Color = Color(0xFF000000),
)

val LightAppColors = AppColors(
    card = Color(0xFFFFFDF8), cardBorder = Color(0xFFE6DACA), accent = Color(0xFFE68A1E), onAccent = Color(0xFF1E1B16),
    success = Color(0xFF1F7A45), successContainer = Color(0xFFDDF3E5), warn = Color(0xFF92400E),
    info = Color(0xFFE3E7F7), onInfo = Color(0xFF2C3E8C),
)
val DarkAppColors = AppColors(
    card = Color(0xFF211D18), cardBorder = Color(0xFF3A342C), accent = Color(0xFFE68A1E), onAccent = Color(0xFF1E1B16),
    success = Color(0xFF7DD9A0), successContainer = Color(0xFF1E3A2A), warn = Color(0xFFFBBF24),
    info = Color(0xFF26304F), onInfo = Color(0xFFC7D0FF),
)
val BlackAppColors = DarkAppColors.copy(card = Color(0xFF0E0E0E), cardBorder = Color(0xFF262626))

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
