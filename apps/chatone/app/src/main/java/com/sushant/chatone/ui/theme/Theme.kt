@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.chatone.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.sushant.chatone.data.ThemeMode

/** Sushant picks one house style per app (asked for every new app). scaffold_app.py sets this line. */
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
fun AppTheme(mode: ThemeMode = ThemeMode.SYSTEM, pureBlack: Boolean = false, content: @Composable () -> Unit) {
    val dark = isDark(mode)
    val black = dark && pureBlack
    val base = if (dark) DarkColors else LightColors
    val scheme = (if (black) base.toAmoled() else base).withCardContrast((CARD_CONTRAST_LEVEL - 1) / 4f)
    val appColors = when {
        black -> BlackAppColors
        dark -> DarkAppColors
        else -> LightAppColors
    }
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
        when (APP_STYLE) {
            AppStyle.WARM_LEDGER -> MaterialTheme(
                colorScheme = scheme, motionScheme = MotionScheme.expressive(),
                shapes = AppShapes, typography = AppTypography, content = inner,
            )

            AppStyle.EXPRESSIVE -> MaterialExpressiveTheme(
                colorScheme = scheme, motionScheme = MotionScheme.expressive(),
                shapes = AppShapes, typography = AppTypography, content = inner,
            )
        }
    }
}
