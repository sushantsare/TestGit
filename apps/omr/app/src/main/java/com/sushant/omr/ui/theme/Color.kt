package com.sushant.omr.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/* Deep teal, Material 3 Expressive, at the card contrast Sushant picked (level 5 of 10; design/DESIGN_SPEC.md).
 * Generated from HCT tonal palettes (hue 188). Light mode keeps white cards and darkens the page instead. */

val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF00655D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFABECE3),
    onPrimaryContainer = Color(0xFF002521),
    secondary = Color(0xFF466260),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC8E9E4),
    onSecondaryContainer = Color(0xFF082825),
    tertiary = Color(0xFF945300),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC0),
    onTertiaryContainer = Color(0xFF3F2000),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFEAEFED),
    onBackground = Color(0xFF181D1C),
    surface = Color(0xFFEAEFED),
    onSurface = Color(0xFF181D1C),
    surfaceVariant = Color(0xFFD9DEDC),
    onSurfaceVariant = Color(0xFF424E4C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F8F7),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFD9DEDC),
    surfaceContainerHighest = Color(0xFFCED4D2),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD0D6D4),
    outline = Color(0xFF737F7C),
    outlineVariant = Color(0xFFC2CFCC),
    inverseSurface = Color(0xFF2C3130),
    inverseOnSurface = Color(0xFFEEF2F0),
    inversePrimary = Color(0xFF35DDCE),
    scrim = Color.Black, surfaceTint = Color.Transparent,
)

val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF35DDCE),
    onPrimary = Color(0xFF00322E),
    primaryContainer = Color(0xFF004B45),
    onPrimaryContainer = Color(0xFFB3F5EC),
    secondary = Color(0xFFADCCC7),
    onSecondary = Color(0xFF183532),
    secondaryContainer = Color(0xFF2A4744),
    onSecondaryContainer = Color(0xFFCEEFE9),
    tertiary = Color(0xFFFFB875),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF643700),
    onTertiaryContainer = Color(0xFFFFE3CD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1414),
    onBackground = Color(0xFFE5E9E7),
    surface = Color(0xFF0F1414),
    onSurface = Color(0xFFE5E9E7),
    surfaceVariant = Color(0xFF353A39),
    onSurfaceVariant = Color(0xFFBDC9C6),
    surfaceContainerLowest = Color(0xFF0A0F0E),
    surfaceContainerLow = Color(0xFF1A1F1E),
    surfaceContainer = Color(0xFF262B2A),
    surfaceContainerHigh = Color(0xFF353A39),
    surfaceContainerHighest = Color(0xFF444948),
    surfaceBright = Color(0xFF444948),
    surfaceDim = Color(0xFF0F1414),
    outline = Color(0xFF879391),
    outlineVariant = Color(0xFF3E4947),
    inverseSurface = Color(0xFFE5E9E7),
    inverseOnSurface = Color(0xFF2C3130),
    inversePrimary = Color(0xFF00655D),
    scrim = Color.Black, surfaceTint = Color.Transparent,
)

/** Pure black (AMOLED): every surface role, because cards, bars, sheets and dialogs read surfaceContainer*. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF161616),
    surfaceContainer = Color(0xFF222222),
    surfaceContainerHigh = Color(0xFF2F2F2F),
    surfaceVariant = Color(0xFF2F2F2F),
    surfaceContainerHighest = Color(0xFF3D3D3D),
    surfaceBright = Color(0xFF3D3D3D),
    outlineVariant = Color(0xFF3D3D3D),
)

/** Colours Material has no role for: the A–E keys and number keys on a raised panel. */
@Immutable
data class AppColors(val key: Color)

val LightAppColors = AppColors(key = Color(0xFFFFFFFF))
val DarkAppColors = AppColors(key = Color(0xFF4B5150))
val BlackAppColors = AppColors(key = Color(0xFF454545))

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
