package com.sushant.vocabone.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** VocabOne · Material 3 Expressive · seed #0B7A75 (HCT tonal spot), tuned to the approved mockups. */
val LightColors = lightColorScheme(
    primary = Color(0xFF1C6A65),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA8F0EA),
    onPrimaryContainer = Color(0xFF00403D),
    inversePrimary = Color(0xFFB0F8F2),
    secondary = Color(0xFF4A6462),
    onSecondary = Color(0xFFE2FFFB),
    secondaryContainer = Color(0xFFCCE8E5),
    onSecondaryContainer = Color(0xFF1F3B39),
    tertiary = Color(0xFF37647B),
    onTertiary = Color(0xFFF3FAFF),
    tertiaryContainer = Color(0xFFB5E3FD),
    onTertiaryContainer = Color(0xFF0E3D52),
    background = Color(0xFFF6FAF9),
    onBackground = Color(0xFF172120),
    surface = Color(0xFFF6FAF9),
    onSurface = Color(0xFF172120),
    surfaceVariant = Color(0xFFD9E5E3),
    onSurfaceVariant = Color(0xFF4F5B5A),
    surfaceTint = Color(0xFF1C6A65),
    inverseSurface = Color(0xFF0A0F0F),
    inverseOnSurface = Color(0xFF999E9D),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF8C1D18),
    outline = Color(0xFF727D7B),
    outlineVariant = Color(0xFFBFCAC8),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF6FAF9),
    surfaceContainer = Color(0xFFE7F0EE),
    surfaceContainerHigh = Color(0xFFE1EAE8),
    surfaceContainerHighest = Color(0xFFD9E5E3),
    surfaceContainerLow = Color(0xFFEEF5F3),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD1DCDA)
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF9BD0CC),
    onPrimary = Color(0xFF003734),
    primaryContainer = Color(0xFF265B57),
    onPrimaryContainer = Color(0xFFB8EDE9),
    inversePrimary = Color(0xFF336764),
    secondary = Color(0xFFB0CCC9),
    onSecondary = Color(0xFF2C4543),
    secondaryContainer = Color(0xFF27403E),
    onSecondaryContainer = Color(0xFFCCE8E5),
    tertiary = Color(0xFFD5EFFF),
    onTertiary = Color(0xFF2E5C72),
    tertiaryContainer = Color(0xFF1E4A60),
    onTertiaryContainer = Color(0xFFC4E9FF),
    background = Color(0xFF0A0F0F),
    onBackground = Color(0xFFDCE8E6),
    surface = Color(0xFF0A0F0F),
    onSurface = Color(0xFFDCE8E6),
    surfaceVariant = Color(0xFF1D2827),
    onSurfaceVariant = Color(0xFFA2ADAC),
    surfaceTint = Color(0xFF9BD0CC),
    inverseSurface = Color(0xFFF6FAF9),
    inverseOnSurface = Color(0xFF515655),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF4A1F1E),
    onErrorContainer = Color(0xFFFFB4AB),
    outline = Color(0xFF6D7876),
    outlineVariant = Color(0xFF3F4A49),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF242E2D),
    surfaceContainer = Color(0xFF162120),
    surfaceContainerHigh = Color(0xFF192120),
    surfaceContainerHighest = Color(0xFF1D2827),
    surfaceContainerLow = Color(0xFF0E1514),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceDim = Color(0xFF0A0F0F)
)

/** Synonym / antonym chips and streak flame. Synonym = green family, antonym = red family; chips also carry an icon (= / ⇄) so colour is never the only cue. */
@Immutable
data class SemanticColors(
    val synContainer: Color, val onSynContainer: Color,
    val antContainer: Color, val onAntContainer: Color,
    val streak: Color,
)
val LightSemantic = SemanticColors(
    synContainer = Color(0xFFCDEFD8),
    onSynContainer = Color(0xFF0F5530),
    antContainer = Color(0xFFFFDAD6),
    onAntContainer = Color(0xFF8C1D18),
    streak = Color(0xFFC2410C)
)
val DarkSemantic = SemanticColors(
    synContainer = Color(0xFF173A26),
    onSynContainer = Color(0xFFA6E4BC),
    antContainer = Color(0xFF4A1F1E),
    onAntContainer = Color(0xFFFFB4AB),
    streak = Color(0xFFFB923C)
)
val AmoledSemantic = SemanticColors(
    synContainer = Color(0xFF12301F),
    onSynContainer = Color(0xFFA6E4BC),
    antContainer = Color(0xFF3D1918),
    onAntContainer = Color(0xFFFFB4AB),
    streak = Color(0xFFFB923C)
)
val LocalSemanticColors = staticCompositionLocalOf { LightSemantic }

/** Pure black (AMOLED): every surface role, because cards, bars, sheets and dialogs read surfaceContainer*. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000), surface = Color(0xFF000000), surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000), surfaceContainerLow = Color(0xFF0E0E0E),
    surfaceContainer = Color(0xFF0E0E0E), surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFF1A1A1A), surfaceContainerHighest = Color(0xFF242424),
    surfaceBright = Color(0xFF2A2A2A), outlineVariant = Color(0xFF2A2A2A),
)

/** Template roles kept for shared components (M3E: no card borders; card = surfaceContainer). */
@Immutable
data class AppColors(
    val card: Color, val cardBorder: Color,
    val accent: Color, val onAccent: Color,
    val success: Color, val successContainer: Color,
)

val LightAppColors = AppColors(Color(0xFFE7F0EE), Color(0x00000000), Color(0xFF1C6A65), Color(0xFFFFFFFF), Color(0xFF0F5530), Color(0xFFCDEFD8))
val DarkAppColors = AppColors(Color(0xFF162120), Color(0x00000000), Color(0xFF9BD0CC), Color(0xFF003734), Color(0xFFA6E4BC), Color(0xFF173A26))
val BlackAppColors = DarkAppColors.copy(card = Color(0xFF0E0E0E), cardBorder = Color(0x00000000), successContainer = Color(0xFF12301F))

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
