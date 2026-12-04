package com.sushant.videoplayer.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/* Video Player colours: Warm ledger palette (cream paper, deep indigo ink, saffron accent) drawn in Material 3
 * Expressive. The player is always dark. The ONLY file with colour values; screens read roles and LocalVp. */

val LightColors = lightColorScheme(
    primary = Color(0xFF2C3E8C), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3FA), onPrimaryContainer = Color(0xFF14215A),
    secondary = Color(0xFF8A5A1E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE3C2), onSecondaryContainer = Color(0xFF5A3300),
    tertiary = Color(0xFF1F7A45), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDF3E5), onTertiaryContainer = Color(0xFF14532D),
    error = Color(0xFFB3261E), onError = Color.White, errorContainer = Color(0xFFFFE0D6), onErrorContainer = Color(0xFF7A1A12),
    background = Color(0xFFFBF6EE), onBackground = Color(0xFF1E1B16),
    surface = Color(0xFFFBF6EE), onSurface = Color(0xFF1E1B16),
    surfaceVariant = Color(0xFFF3EADB), onSurfaceVariant = Color(0xFF5E564B),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFDF8), surfaceContainer = Color(0xFFFFFDF8),
    surfaceContainerHigh = Color(0xFFF4ECDF), surfaceContainerHighest = Color(0xFFEDE2D0),
    surfaceBright = Color(0xFFFFFDF8), surfaceDim = Color(0xFFEDE4D6),
    outline = Color(0xFF8C8273), outlineVariant = Color(0xFFE6DACA),
    inverseSurface = Color(0xFF322F2A), inverseOnSurface = Color(0xFFF5EFE4), inversePrimary = Color(0xFFB9C4FF),
    scrim = Color.Black, surfaceTint = Color.Transparent,
)

val DarkColors = darkColorScheme(
    primary = Color(0xFFB9C4FF), onPrimary = Color(0xFF16213F),
    primaryContainer = Color(0xFF26304F), onPrimaryContainer = Color(0xFFDDE3FA),
    secondary = Color(0xFFFFB869), onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF5A3A12), onSecondaryContainer = Color(0xFFFFDDB5),
    tertiary = Color(0xFF7DD9A0), onTertiary = Color(0xFF00391C),
    tertiaryContainer = Color(0xFF1E3A2A), onTertiaryContainer = Color(0xFF9EE6B8),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF4A2A20), onErrorContainer = Color(0xFFFFDAD4),
    background = Color(0xFF16130F), onBackground = Color(0xFFEDE4D8),
    surface = Color(0xFF16130F), onSurface = Color(0xFFEDE4D8),
    surfaceVariant = Color(0xFF2C2720), onSurfaceVariant = Color(0xFFB7AC9D),
    surfaceContainerLowest = Color(0xFF110E0B), surfaceContainerLow = Color(0xFF1C1914), surfaceContainer = Color(0xFF211D18),
    surfaceContainerHigh = Color(0xFF2C2720), surfaceContainerHighest = Color(0xFF37312A),
    surfaceBright = Color(0xFF3A342C), surfaceDim = Color(0xFF16130F),
    outline = Color(0xFF8F8576), outlineVariant = Color(0xFF3A342C),
    inverseSurface = Color(0xFFEDE4D8), inverseOnSurface = Color(0xFF322F2A), inversePrimary = Color(0xFF2C3E8C),
    scrim = Color.Black, surfaceTint = Color.Transparent,
)

val BlackColors = DarkColors.copy(
    background = Color.Black, surface = Color.Black, surfaceDim = Color.Black, surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0E0E0E), surfaceContainer = Color(0xFF0E0E0E), surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFF1A1A1A), surfaceContainerHighest = Color(0xFF242424), surfaceBright = Color(0xFF2A2A2A), outlineVariant = Color(0xFF2A2A2A),
)

@Immutable
data class VpColors(
    val saffron: Color, val onSaffron: Color, val card: Color, val cardBorder: Color, val nav: Color,
    val info: Color, val onInfo: Color, val success: Color, val successContainer: Color, val track: Color, val markBg: Color, val markFg: Color,
    val searchBar: Color,
    val cat: List<Pair<Color, Color>>,   // tab colours: container, content
)

private val catLight = listOf(
    Color(0xFFE3E7F7) to Color(0xFF2C3E8C), Color(0xFFFCE3C2) to Color(0xFF5A3300), Color(0xFFD6F5E3) to Color(0xFF14532D),
    Color(0xFFFFE0D6) to Color(0xFF8A1C1C), Color(0xFFE6DEFF) to Color(0xFF3B2A87), Color(0xFFD5F2F0) to Color(0xFF0E5A55),
    Color(0xFFFFDDE8) to Color(0xFF8A1C46), Color(0xFFEFE2D6) to Color(0xFF5D4037), Color(0xFFE1E7EB) to Color(0xFF37474F),
    Color(0xFFFFEFC2) to Color(0xFF6B4E00),
)
private val catDark = listOf(
    Color(0xFF26304F) to Color(0xFFC7D0FF), Color(0xFF5A3A12) to Color(0xFFFFDDB5), Color(0xFF1E3A2A) to Color(0xFF9EE6B8),
    Color(0xFF4A2A20) to Color(0xFFFFB59A), Color(0xFF2F2852) to Color(0xFFCBBEFF), Color(0xFF143B39) to Color(0xFF8FE3DC),
    Color(0xFF4A1F30) to Color(0xFFFFB1CB), Color(0xFF3B2E28) to Color(0xFFE6C9B8), Color(0xFF2A3338) to Color(0xFFCFD8DC),
    Color(0xFF463A16) to Color(0xFFF5CF7A),
)

val lightVp = VpColors(Color(0xFFE68A1E), Color(0xFF1E1B16), Color(0xFFFFFDF8), Color(0xFFE6DACA), Color(0xFFF4ECDF),
    Color(0xFFE3E7F7), Color(0xFF2C3E8C), Color(0xFF1F7A45), Color(0xFFDDF3E5), Color(0xFFE9DFD0), Color(0xFFFCE3C2), Color(0xFF5A3300), Color(0xFFF1E7D7), catLight)
val darkVp = VpColors(Color(0xFFE68A1E), Color(0xFF1E1B16), Color(0xFF211D18), Color(0xFF3A342C), Color(0xFF1C1914),
    Color(0xFF26304F), Color(0xFFC7D0FF), Color(0xFF7DD9A0), Color(0xFF1E3A2A), Color(0xFF3A342C), Color(0xFF5A3A12), Color(0xFFFFDDB5), Color(0xFF2C2720), catDark)
val blackVp = darkVp.copy(card = Color(0xFF0E0E0E), cardBorder = Color(0xFF262626), nav = Color(0xFF0E0E0E), track = Color(0xFF2A2A2A), searchBar = Color(0xFF1A1A1A))

val LocalVp = staticCompositionLocalOf { lightVp }

/** Player chrome colours (always dark, whatever the app theme). */
object PlayerColors {
    val panel = Color(0xF516130F)
    val panelBorder = Color(0xFF3A342C)
    val tile = Color(0xFF2A251F)
    val text = Color(0xFFEDE4D8)
    val sub = Color(0xFFB7AC9D)
    val accent = Color(0xFFE68A1E)
    val onAccent = Color(0xFF1E1B16)
    val peach = Color(0xFFFFDDB5)
    val lilac = Color(0xFFB9C4FF)
    val chip = Color(0x24FFFFFF)
    val scrimTop = Color(0xB8000000)
    val scrimBottom = Color(0xCC000000)
    val green = Color(0xFF7DD9A0)
    val greenContainer = Color(0xFF1E3A2A)
    val greenText = Color(0xFF9EE6B8)
    val preview = Color(0xFF2A2622)
    val onLight = Color(0xFF000000)
    val white = Color(0xFFFFFFFF)
    val black = Color(0xFF000000)
    val subtitleBg = Color(0xB3000000)
    val toolbar = Color(0xD11C1914)
    val toolbarOn = Color(0xFF5A3A12)
    val chipBg = Color(0xB81C1914)
    val control = Color(0xB81C1914)
    val sheet = Color(0xFF1C1914)
    val track = Color(0x40FFFFFF)
    val trackDark = Color(0xFF3A342C)
    val dotRing = Color(0xFF1C1914)
    val dim = Color(0xD9FFFFFF)
    val dim2 = Color(0xB0FFFFFF)
    val scrim = Color(0x88000000)
    val slide1 = Color(0xFFF3EFE6)
    val slide2 = Color(0xFFE6DFD2)
    val errorScrim = Color(0xD9000000)
    val endScrim = Color(0xB3000000)
}

/** Subtitle colour choices (Settings → Subtitle style). */
val SubtitlePalette = listOf(Color(0xFFFFFFFF), Color(0xFFFFE066), Color(0xFF9EE6B8), Color(0xFFB9C4FF), Color(0xFFFFB59A))


/** Placeholder gradients for thumbnails while the frame loads (stable per video). */
val ThumbPalette: List<Pair<Color, Color>> = listOf(
    Color(0xFF2C3E8C) to Color(0xFF5A6FCF), Color(0xFF7A4A2A) to Color(0xFFD39A5C), Color(0xFF1F5F4A) to Color(0xFF5FB08E),
    Color(0xFF5B2A6E) to Color(0xFFB06AC0), Color(0xFF7A1F2B) to Color(0xFFD8586A), Color(0xFF22313F) to Color(0xFF5D7A92),
)

/** Labels drawn on top of video frames (always light text on a dark chip). */
object ThumbScrim {
    val bg = Color(0xB3000000)
    val text = Color(0xFFFFFFFF)
    val track = Color(0x66FFFFFF)
}
