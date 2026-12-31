package com.sushant.cueone.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing scale (4 dp base). Screens use LocalSpacing.current, never raw dp. */
@Immutable
data class Spacing(
    val xxs: Dp = 2.dp, val xs: Dp = 4.dp, val s: Dp = 8.dp, val m: Dp = 12.dp,
    val l: Dp = 16.dp, val xl: Dp = 24.dp, val xxl: Dp = 32.dp, val xxxl: Dp = 48.dp, val huge: Dp = 64.dp,
    val screen: Dp = 16.dp,
)
val LocalSpacing = staticCompositionLocalOf { Spacing() }

/** Fixed sizes used by screens and components. */
object Dimens {
    val zero: Dp = 0.dp
    val ring: Dp = 3.dp
    val hairline: Dp = 1.dp
    val iconSmall: Dp = 16.dp
    val iconMedium: Dp = 20.dp
    val icon: Dp = 24.dp
    val iconLarge: Dp = 32.dp
    val iconHero: Dp = 56.dp
    val touchTarget: Dp = 48.dp
    val button: Dp = 48.dp
    val appIcon: Dp = 112.dp
    val heroShape: Dp = 120.dp
    val nextShape: Dp = 72.dp
    val listRow: Dp = 64.dp
    val option: Dp = 64.dp
    val menuWidth: Dp = 168.dp

    // camera screen
    val record: Dp = 68.dp
    val recordDot: Dp = 52.dp
    val stopSquare: Dp = 26.dp
    val videoCorner: Dp = 12.dp
    val thumb: Dp = 40.dp
    val thumbCorner: Dp = 10.dp
    val handleLong: Dp = 44.dp
    val handleShort: Dp = 5.dp
    val handleTouch: Dp = 28.dp
    val handleTouchLong: Dp = 100.dp
    val sideRoom: Dp = 60.dp
    val meterHeight: Dp = 28.dp
    val meterBar: Dp = 3.dp
    val timerDot: Dp = 8.dp
    val barsH: Dp = 96.dp
    val videoMinHeight: Dp = 120.dp
    val optionTile: Dp = 76.dp
    val optionChip: Dp = 56.dp
    val optionChipHeight: Dp = 40.dp
    val sheetMax: Dp = 520.dp
    val scriptSide: Dp = 24.dp

    // settings
    val look: Dp = 142.dp
    val pair: Dp = 46.dp
    val swatch: Dp = 40.dp
    val hueBar: Dp = 24.dp

    // guide
    val miniWidth: Dp = 184.dp
    val miniScript: Dp = 170.dp
    val miniVideoWidth: Dp = 112.dp
    val miniVideoHeight: Dp = 190.dp
    val introWidth: Dp = 108.dp
    val introHeight: Dp = 190.dp
    val introCorner: Dp = 26.dp
    val introDot: Dp = 28.dp

    val contentMaxWidth: Dp = 840.dp
    val formMaxWidth: Dp = 520.dp
}
