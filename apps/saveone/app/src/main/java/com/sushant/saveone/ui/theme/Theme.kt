@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.saveone.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushant.saveone.R

// SaveOne 3.0 — Material 3 Expressive on the orange/cream identity (approved mockups, Dec 2026).
// Every text/background pair is checked in design/DESIGN_SPEC.md (text >= 4.5:1, icons >= 3:1).
// CardContrast: 1 (the norm): cards = surfaceContainer, raised controls = surfaceContainerHigh.

enum class ThemeMode { SYSTEM, LIGHT, DARK }

val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFFAD3600), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCD), onPrimaryContainer = Color(0xFF3A0C00),
    inversePrimary = Color(0xFFFFB597),
    secondary = Color(0xFF77574B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDBCF), onSecondaryContainer = Color(0xFF2C160C),
    tertiary = Color(0xFF695E2F), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3E3A6), onTertiaryContainer = Color(0xFF221B00),
    background = Color(0xFFFFF8F5), onBackground = Color(0xFF231A16),
    surface = Color(0xFFFFF8F5), onSurface = Color(0xFF231A16),
    surfaceVariant = Color(0xFFF5DED5), onSurfaceVariant = Color(0xFF53433E),
    inverseSurface = Color(0xFF392E2A), inverseOnSurface = Color(0xFFFFEDE7),
    error = Color(0xFFBA1A1A), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF85736D), outlineVariant = Color(0xFFD8C2BA),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFF1EC),
    surfaceContainer = Color(0xFFFCEAE4), surfaceContainerHigh = Color(0xFFF6E4DD),
    surfaceContainerHighest = Color(0xFFF0DED7),
    surfaceBright = Color(0xFFFFF8F5), surfaceDim = Color(0xFFE8D6CF),
    surfaceTint = Color.Transparent, scrim = Color.Black,
)

val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFB597), onPrimary = Color(0xFF5A1B00),
    primaryContainer = Color(0xFF7F2A00), onPrimaryContainer = Color(0xFFFFDBCD),
    inversePrimary = Color(0xFFAD3600),
    secondary = Color(0xFFE7BDAE), onSecondary = Color(0xFF442A20),
    secondaryContainer = Color(0xFF5D4035), onSecondaryContainer = Color(0xFFFFDBCF),
    tertiary = Color(0xFFD6C78C), onTertiary = Color(0xFF393005),
    tertiaryContainer = Color(0xFF50461A), onTertiaryContainer = Color(0xFFF3E3A6),
    background = Color(0xFF1A120F), onBackground = Color(0xFFF1DFD9),
    surface = Color(0xFF1A120F), onSurface = Color(0xFFF1DFD9),
    surfaceVariant = Color(0xFF53433E), onSurfaceVariant = Color(0xFFD8C2BA),
    inverseSurface = Color(0xFFF1DFD9), inverseOnSurface = Color(0xFF392E2A),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFFA08D86), outlineVariant = Color(0xFF53433E),
    surfaceContainerLowest = Color(0xFF140C0A), surfaceContainerLow = Color(0xFF231A16),
    surfaceContainer = Color(0xFF271E1A), surfaceContainerHigh = Color(0xFF322824),
    surfaceContainerHighest = Color(0xFF3D332F),
    surfaceBright = Color(0xFF423733), surfaceDim = Color(0xFF1A120F),
    surfaceTint = Color.Transparent, scrim = Color.Black,
)

/** Pure black (AMOLED), Dec 2026 ladder: page #000000, cards #1A1A1A, raised controls/bars #262626. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF1A1A1A),
    surfaceContainerHigh = Color(0xFF262626),
    surfaceVariant = Color(0xFF262626),
    surfaceContainerHighest = Color(0xFF303030),
    surfaceBright = Color(0xFF333333),
    outlineVariant = Color(0xFF333333),
)

/** Fixed colours that stay the same with wallpaper colours on. */
@Immutable
data class SaveOneExtras(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val isDark: Boolean,
    val isAmoled: Boolean = false,
) {
    /** Controls drawn ON photos/videos look the same in every theme (photo colours don't change with the theme). */
    val imageScrim: Color get() = Color(0x8C000000)
    val onImage: Color get() = Color.White
    val chipOnImage: Color get() = Color.White
    val chipOnImageSoft: Color get() = Color(0xEBFFFFFF)
    val iconOnChip: Color get() = Color(0xFF5B4A44)
    val brandOnImage: Color get() = Color(0xFFAD3600)
    val savedOnImage: Color get() = Color(0xFF1B6D35)
    val activeOnImage: Color get() = Color(0xFFAD3600)
    val glassOnImage: Color get() = Color(0x2EFFFFFF)
    val toolbarOnImage: Color get() = Color(0xC7302420)
    val selectRing: Color get() = Color(0x40000000)
    val durationBg: Color get() = Color(0x8C000000)
    val businessBadge: Color get() = Color(0xFFAD3600)
    val videoControl: Color get() = Color(0xFF1E5D73)
    val waveTrack: Color get() = Color(0x66FFFFFF)
    val cardBorder: Color get() = if (isAmoled) Color(0xFF2E2E2E) else Color.Transparent
}

private val LightExtras = SaveOneExtras(Color(0xFF1B6D35), Color.White, Color(0xFFA5F3B0), Color(0xFF002109), false)
private val DarkExtras = SaveOneExtras(Color(0xFF89D896), Color(0xFF00391A), Color(0xFF005321), Color(0xFFA5F3B0), true)

val LocalSaveOne = staticCompositionLocalOf { LightExtras }

// ---------------------------------------------------------------- spacing & sizes
@Immutable
data class Spacing(
    val xxs: Dp = 2.dp, val xs: Dp = 4.dp, val s: Dp = 8.dp, val m: Dp = 12.dp,
    val l: Dp = 16.dp, val xl: Dp = 24.dp, val xxl: Dp = 32.dp, val xxxl: Dp = 48.dp,
    val screen: Dp = 16.dp,
)
val LocalSpacing = staticCompositionLocalOf { Spacing() }

// ---------------------------------------------------------------- shapes (Expressive: larger corners)
val SaveOneShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
val PillShape = RoundedCornerShape(50)
/** Media tiles and the viewer card. */
val TileShape = RoundedCornerShape(28.dp)
val ViewerCardShape = RoundedCornerShape(36.dp)
/** Segmented list groups (Android 16 style): big outer corners, small inner ones. */
val GroupOuter = 24.dp
val GroupInner = 6.dp

// ---------------------------------------------------------------- type (Roboto Flex, bundled static cuts)
val Flex = FontFamily(
    Font(R.font.robotoflex_regular, FontWeight.Normal),
    Font(R.font.robotoflex_medium, FontWeight.Medium),
    Font(R.font.robotoflex_semibold, FontWeight.SemiBold),
    Font(R.font.robotoflex_bold, FontWeight.Bold),
    Font(R.font.robotoflex_emph, FontWeight.ExtraBold),
)

private fun s(size: Int, line: Int, weight: FontWeight, tracking: Double) =
    TextStyle(fontFamily = Flex, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = tracking.sp)

/** Expressive type: emphasized (wide, extra bold) display and headline styles. */
val SaveOneType = Typography(
    displayLarge = s(57, 64, FontWeight.ExtraBold, -0.5),
    displayMedium = s(45, 52, FontWeight.ExtraBold, -0.5),
    displaySmall = s(36, 44, FontWeight.ExtraBold, -0.4),
    headlineLarge = s(34, 40, FontWeight.ExtraBold, -0.4),
    headlineMedium = s(28, 36, FontWeight.ExtraBold, -0.2),
    headlineSmall = s(24, 32, FontWeight.Bold, 0.0),
    titleLarge = s(22, 28, FontWeight.SemiBold, 0.0),
    titleMedium = s(16, 22, FontWeight.SemiBold, 0.1),
    titleSmall = s(14, 20, FontWeight.SemiBold, 0.1),
    bodyLarge = s(16, 24, FontWeight.Normal, 0.2),
    bodyMedium = s(14, 20, FontWeight.Normal, 0.2),
    bodySmall = s(12, 16, FontWeight.Normal, 0.3),
    labelLarge = s(14, 20, FontWeight.SemiBold, 0.1),
    labelMedium = s(12, 16, FontWeight.SemiBold, 0.3),
    labelSmall = s(11, 16, FontWeight.SemiBold, 0.4),
)

/** Big numbers on Diagnostics cards. */
val StatNumber = s(40, 44, FontWeight.ExtraBold, -0.5).copy(fontFeatureSettings = "tnum")
val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun SaveOneTheme(mode: ThemeMode = ThemeMode.SYSTEM, dynamicColor: Boolean = false, pureBlack: Boolean = false, content: @Composable () -> Unit) {
    val dark = isDarkTheme(mode)
    val black = dark && pureBlack
    val ctx = LocalContext.current
    val base: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> DarkColors
        else -> LightColors
    }
    val scheme = if (black) base.toAmoled() else base
    CompositionLocalProvider(
        LocalSaveOne provides (if (dark) DarkExtras else LightExtras).copy(isAmoled = black),
        LocalSpacing provides Spacing(),
    ) {
        MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), shapes = SaveOneShapes, typography = SaveOneType) {
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
