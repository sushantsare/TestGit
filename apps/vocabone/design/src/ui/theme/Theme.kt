package com.sushant.vocabone.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode { SYSTEM, LIGHT, DARK }

val LocalIsAmoled = staticCompositionLocalOf { false }

/** Pure black (AMOLED): every surface role, not just background/surface. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000), surface = Color(0xFF000000), surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000), surfaceContainerLow = Color(0xFF0E0E0E),
    surfaceContainer = Color(0xFF0E0E0E), surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFF1A1A1A), surfaceContainerHighest = Color(0xFF242424),
    surfaceBright = Color(0xFF2A2A2A), outlineVariant = Color(0xFF2A2A2A),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VocabOneTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    var scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    val pureBlack = dark && amoled
    if (pureBlack) scheme = scheme.toAmoled()
    CompositionLocalProvider(
        LocalSpacing provides Spacing(),
        LocalIsAmoled provides pureBlack,
        LocalSemanticColors provides when { pureBlack -> AmoledSemantic; dark -> DarkSemantic; else -> LightSemantic },
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = AppShapes,
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}
