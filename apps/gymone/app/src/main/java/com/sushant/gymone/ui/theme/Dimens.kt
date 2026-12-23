package com.sushant.gymone.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing scale (4 dp base). Screens use LocalSpacing.current, never raw dp. */
@Immutable
data class Spacing(
    val xxs: Dp = 3.dp, val xs: Dp = 4.dp, val s: Dp = 8.dp, val m: Dp = 12.dp,
    val l: Dp = 16.dp, val gutter: Dp = 20.dp, val xl: Dp = 24.dp, val xxl: Dp = 32.dp, val xxxl: Dp = 48.dp, val huge: Dp = 64.dp,
    val screen: Dp = 16.dp,
)
val LocalSpacing = staticCompositionLocalOf { Spacing() }

/** Fixed sizes used by screens and components. */
object Dimens {
    val zero: Dp = 0.dp
    val line: Dp = 1.dp
    val bottomBarLift: Dp = 80.dp
    val iconSmall: Dp = 20.dp
    val icon: Dp = 24.dp
    val iconLarge: Dp = 32.dp
    val touchTarget: Dp = 48.dp
    val rowMin: Dp = 64.dp
    val roundButton: Dp = 48.dp
    val dot: Dp = 14.dp
    val pageDot: Dp = 8.dp
    val pageDotWide: Dp = 24.dp
    val buttonBig: Dp = 68.dp
    val button: Dp = 56.dp
    val buttonSmall: Dp = 44.dp
    val startButton: Dp = 80.dp
    val startWidth: Dp = 176.dp
    val stepper: Dp = 72.dp
    val stepperSmall: Dp = 56.dp
    val stepperLabel: Dp = 72.dp
    val dayChip: Dp = 56.dp
    val dayChipRound: Dp = 24.dp
    val dayChipSquare: Dp = 14.dp
    val chip: Dp = 40.dp
    val searchBar: Dp = 56.dp
    val thumb: Dp = 72.dp
    val thumbSmall: Dp = 64.dp
    val setBar: Dp = 8.dp
    val barChart: Dp = 14.dp
    val barLabel: Dp = 84.dp
    val barValue: Dp = 32.dp
    val chart: Dp = 200.dp
    val chartSmall: Dp = 88.dp
    val chartLine: Dp = 4.dp
    val chartDot: Dp = 7.dp
    val sliderTrack: Dp = 16.dp
    val sliderHandle: Dp = 4.dp
    val sliderHeight: Dp = 44.dp
    val sliderGap: Dp = 6.dp
    val speedWidth: Dp = 72.dp
    val waveStroke: Dp = 5.dp
    val todayHero: Dp = 416.dp
    val todayTextWidth: Dp = 176.dp
    val todayFigure: Dp = 380.dp
    val finishHero: Dp = 330.dp
    val exerciseHero: Dp = 468.dp
    val workoutHeroMax: Dp = 420.dp
    val workoutHeroMin: Dp = 220.dp
    val guideHero: Dp = 340.dp
    val edgeFade: Dp = 36.dp
    val nextShape: Dp = 88.dp
    val introIcon: Dp = 224.dp
    val introIconInner: Dp = 144.dp
    val introMid: Dp = 420.dp
    val introBig: Dp = 640.dp
    val aboutIcon: Dp = 112.dp
    val dayCell: Dp = 44.dp
    val setField: Dp = 88.dp
    val emptyIcon: Dp = 72.dp
    val bodyMaxWidth: Dp = 300.dp
    val contentMaxWidth: Dp = 840.dp
    val formMaxWidth: Dp = 640.dp
    val twoPane: Dp = 700.dp
    const val railMinWidth: Int = 600
    const val railMinHeight: Int = 480
    const val expandedWidth: Int = 840
}
