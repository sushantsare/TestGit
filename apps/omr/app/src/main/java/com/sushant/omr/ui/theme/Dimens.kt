package com.sushant.omr.ui.theme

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
    val border: Dp = 1.5.dp
    val focusBorder: Dp = 2.dp
    val iconSmall: Dp = 20.dp
    val icon: Dp = 24.dp
    val iconLarge: Dp = 32.dp
    val iconHero: Dp = 72.dp
    val touchTarget: Dp = 48.dp
    val button: Dp = 56.dp
    val buttonBig: Dp = 64.dp
    val appIcon: Dp = 112.dp
    val heroShape: Dp = 176.dp
    val nextShape: Dp = 80.dp
    val introGap: Dp = 10.dp
    val listRow: Dp = 72.dp

    // answer sheet
    val sheetRow: Dp = 52.dp
    val bubble: Dp = 36.dp
    val bubbleOn: Dp = 40.dp
    val bubbleCorner: Dp = 14.dp
    val bubbleCell: Dp = 48.dp
    val bubbleCellMin: Dp = 38.dp
    val rowNumber: Dp = 36.dp
    val key: Dp = 68.dp
    val keyWide: Dp = 72.dp
    val option: Dp = 72.dp
    val optionMin: Dp = 44.dp
    val sheetColumn: Dp = 348.dp
    val sidePanel: Dp = 300.dp
    val sidePanelPhone: Dp = 340.dp
    val panelShadow: Dp = 6.dp

    val contentMaxWidth: Dp = 840.dp
    val formMaxWidth: Dp = 520.dp
    val twoPane: Dp = 840.dp
    val twoPaneMinHeight: Dp = 560.dp
    val shortHeight: Dp = 480.dp
}
