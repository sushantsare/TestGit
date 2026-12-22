@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.gymone.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.sushant.gymone.data.ThemeMode

val LocalIsAmoled = staticCompositionLocalOf { false }

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun AppTheme(mode: ThemeMode = ThemeMode.SYSTEM, pureBlack: Boolean = false, content: @Composable () -> Unit) {
    val dark = isDark(mode)
    val black = dark && pureBlack
    // CardContrast 3 is already inside the three schemes (Color.kt)
    val scheme = if (black) BlackColors else if (dark) DarkColors else LightColors
    val appColors = if (dark) DarkAppColors else LightAppColors
    CompositionLocalProvider(
        LocalSpacing provides Spacing(),
        LocalAppColors provides appColors,
        LocalIsAmoled provides black,
    ) {
        // Motion tier 3: component and state motion comes from the scheme (expressive springs).
        val inner: @Composable () -> Unit = {
            // text drawn outside a Surface/Scaffold must follow the theme too
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
        MaterialExpressiveTheme(
            colorScheme = scheme, motionScheme = MotionScheme.expressive(),
            shapes = AppShapes, typography = AppTypography, content = inner,
        )
    }
}
