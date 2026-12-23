@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vidone.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.sushant.vidone.data.ThemeMode

/** Sushant picks one house style per app. VidOne (1.2.0): Material 3 Expressive with engine colours (Calm) and Google Sans. */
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
fun VpTheme(mode: ThemeMode = ThemeMode.SYSTEM, pureBlack: Boolean = false, content: @Composable () -> Unit) {
    val dark = isDark(mode)
    val black = dark && pureBlack
    val scheme = when { black -> BlackColors; dark -> DarkColors; else -> LightColors }
    CompositionLocalProvider(
        LocalVp provides when { black -> blackVp; dark -> darkVp; else -> lightVp },
        LocalSpacing provides Spacing(),
        LocalIsAmoled provides black,
    ) {
        // motion tier 3: component and state motion comes from the expressive motion scheme (springs)
        MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), shapes = AppShapes, typography = AppTypography) {
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}
