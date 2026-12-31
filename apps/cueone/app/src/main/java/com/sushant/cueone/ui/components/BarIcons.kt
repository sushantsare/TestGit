package com.sushant.cueone.ui.components

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Dark or white clock, battery and navigation icons, asked for by a screen that is not in the theme's colours. */
class BarIcons(val statusDark: Boolean, val navDark: Boolean)

private val LocalBarIcons = staticCompositionLocalOf { mutableStateListOf<BarIcons>() }
private const val HALF = 0.5f

/** While this screen shows, these icons are used. During a page change the newer screen wins. */
@Composable
fun UseBarIcons(statusDark: Boolean, navDark: Boolean) {
    val asked = LocalBarIcons.current
    DisposableEffect(statusDark, navDark) {
        val mine = BarIcons(statusDark, navDark)
        asked.add(mine)
        onDispose { asked.remove(mine) }
    }
}

/** The one place that sets them. Turning the phone puts the theme's own colours back, so they are set again then. */
@Composable
fun ApplyBarIcons() {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val theme = MaterialTheme.colorScheme.background.luminance() > HALF
    val want = LocalBarIcons.current.lastOrNull()
    DisposableEffect(want, theme, LocalConfiguration.current.orientation) {
        val c = WindowCompat.getInsetsController(window, view)
        c.isAppearanceLightStatusBars = want?.statusDark ?: theme
        c.isAppearanceLightNavigationBars = want?.navDark ?: theme
        onDispose { }
    }
}
