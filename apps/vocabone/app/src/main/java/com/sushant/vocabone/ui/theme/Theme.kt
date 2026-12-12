@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vocabone.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.sushant.vocabone.data.ThemeMode

/** VocabOne uses Material 3 Expressive (his pick, Dec 2026). */
enum class AppStyle { WARM_LEDGER, EXPRESSIVE }
val APP_STYLE = AppStyle.EXPRESSIVE

val LocalIsAmoled = staticCompositionLocalOf { false }

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun AppTheme(mode: ThemeMode = ThemeMode.SYSTEM, pureBlack: Boolean = false, dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val dark = isDark(mode)
    val black = dark && pureBlack
    val ctx = LocalContext.current
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> DarkColors
        else -> LightColors
    }
    val scheme = if (black) base.toAmoled() else base
    CompositionLocalProvider(
        LocalSpacing provides Spacing(),
        LocalAppColors provides when { black -> BlackAppColors;
            dark -> DarkAppColors;
            else -> LightAppColors },
        LocalSemanticColors provides when { black -> AmoledSemantic;
            dark -> DarkSemantic;
            else -> LightSemantic },
        LocalIsAmoled provides black,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme, motionScheme = MotionScheme.expressive(),
            shapes = AppShapes, typography = AppTypography,
        ) {
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
