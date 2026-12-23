package com.sushant.newsone.ui.theme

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
    val groupGap: Dp = 2.dp,
    val chipHeight: Dp = 24.dp,
    val inputChipHeight: Dp = 32.dp,
    val optionMinHeight: Dp = 60.dp,
    val listRowMin: Dp = 64.dp,
    val azBarWidth: Dp = 18.dp,
    val fabHeight: Dp = 64.dp,
    val searchHeight: Dp = 56.dp,
    val wordFieldHeight: Dp = 64.dp,
    val listPaneWidth: Dp = 440.dp,
    val flashcardHeight: Dp = 430.dp,
    val ringSize: Dp = 76.dp,
    val ringStroke: Dp = 8.dp,
    val progressHeight: Dp = 8.dp,
    val nextShape: Dp = 72.dp,
    val azBubble: Dp = 56.dp,
    val dot: Dp = 10.dp,
    val pillActive: Dp = 22.dp,
    val pageDot: Dp = 8.dp,
    val chipIcon: Dp = 14.dp,
    val emptyBadge: Dp = 120.dp,
    val emptyGlyph: Dp = 52.dp,
    val readerMargin: Dp = 20.dp,
    val topicDot: Dp = 10.dp,
    val progressBar: Dp = 52.dp,
    val buttonHeight: Dp = 56.dp,
    val oneLinerRowMin: Dp = 48.dp,
    val trendHeight: Dp = 96.dp,
    val barHeight: Dp = 12.dp,
    val timelineLine: Dp = 3.dp,
    val timelineDot: Dp = 14.dp,
    val imageHeight: Dp = 180.dp,
    val scoreRing: Dp = 150.dp,
    val scoreStroke: Dp = 14.dp,
    val calendarCell: Dp = 44.dp,
)
val LocalSpacing = staticCompositionLocalOf { Spacing() }

/** Fixed sizes used by screens and components. */
object Dimens {
    val zero: Dp = 0.dp
    val border: Dp = 1.dp
    val bottomBarLift: Dp = 80.dp // short bottom bar + gap (no FAB in NewsOne)
    val railFabLift: Dp = 16.dp // tablet (rail) layout: no FAB, small gap
    val morphButton: Dp = 48.dp
    val morphButtonHeight: Dp = 60.dp
    val introShape: Dp = 88.dp
    val introShapeSmall: Dp = 70.dp
    val introStage: Dp = 150.dp
    val iconSmall: Dp = 20.dp
    val icon: Dp = 24.dp
    val iconLarge: Dp = 48.dp
    val avatar: Dp = 40.dp
    val touchTarget: Dp = 48.dp
    val appIcon: Dp = 96.dp
    val heroIcon: Dp = 120.dp
    val illustrationFirst: Dp = 180.dp
    val illustrationCleared: Dp = 96.dp
    val bodyMaxWidth: Dp = 280.dp
    val contentMaxWidth: Dp = 720.dp // DESIGN_SPEC: reader and quiz centred at max 720 dp on wide windows
    val formMaxWidth: Dp = 640.dp
    val railMinWidth: Int = 600
    val railMinHeight: Int = 480
    val expandedWidth: Int = 840
}
