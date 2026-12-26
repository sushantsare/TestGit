package com.sushant.vidone.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing scale (4 dp base). Composables use LocalSpacing.current; plain code can use [Space]. Never raw dp in screens. */
@Immutable
data class Spacing(
    val xxs: Dp = 2.dp, val xs: Dp = 4.dp, val s: Dp = 8.dp, val m: Dp = 12.dp,
    val l: Dp = 16.dp, val xl: Dp = 24.dp, val xxl: Dp = 32.dp, val xxxl: Dp = 48.dp, val huge: Dp = 64.dp,
    val screen: Dp = 16.dp,
)
val LocalSpacing = staticCompositionLocalOf { Spacing() }
val Space = Spacing()

/** Fixed sizes used by screens and components (the only place for size numbers). */
object Dimens {
    val zero: Dp = 0.dp
    val hairline: Dp = 1.dp
    val border: Dp = 1.dp
    val morphButtonHeight: Dp = 60.dp
    val iconTiny: Dp = 16.dp
    val iconSmall: Dp = 20.dp
    val icon: Dp = 24.dp
    val iconMedium: Dp = 28.dp
    val iconLarge: Dp = 48.dp
    val avatar: Dp = 40.dp
    val touchTarget: Dp = 48.dp
    val heroIcon: Dp = 120.dp
    val illustrationFirst: Dp = 180.dp
    val illustrationCleared: Dp = 96.dp
    val bodyMaxWidth: Dp = 280.dp
    val contentMaxWidth: Dp = 840.dp
    val formMaxWidth: Dp = 640.dp
    val expandedWidth: Int = 840

    // library
    val searchBarHeight: Dp = 56.dp
    val buttonGroupHeight: Dp = 40.dp

    /** The home count line; its two 48 dp icon buttons reach into the space around it. */
    val countRow: Dp = 40.dp
    val folderShape: Dp = 48.dp

    /** Folder rows show the newest frame at this size (mockup 1). */
    val folderThumb: Dp = 56.dp

    val listRowMin: Dp = 76.dp

    /** Material 3 list spec: large leading video 114 × 64, leading image 56 × 56. */
    val thumbCardW: Dp = 114.dp
    val thumbCardH: Dp = 64.dp
    val resumeFab: Dp = 64.dp
    val resumeIcon: Dp = 32.dp
    val watchedLine: Dp = 4.dp
    val ring: Dp = 72.dp
    val chipHeight: Dp = 36.dp
    val colorDot: Dp = 40.dp

    // player
    val playerBigPlay: Dp = 84.dp

    /** Player tips and short messages sit just under the top bar (item 7). */
    val playerTipTop: Dp = 76.dp

    /** Timeline preview frame width, and the Up next card's width and distance from the bottom. */
    val previewW: Dp = 160.dp
    val upNextW: Dp = 300.dp
    val upNextBottom: Dp = 120.dp
    val playerControl: Dp = 56.dp

    /** Player windows narrower than this put the transport buttons and the edge buttons on two rows. */
    val controlsOneRow: Dp = 480.dp
    val none: Dp = 0.dp
    val panelWidth: Dp = 340.dp

    /** Slim straight seek line with a round dot; the line and dot never change size, only the touch area is tall. */
    val seekTouch: Dp = 48.dp
    val seekLine: Dp = 4.dp
    val seekDot: Dp = 12.dp
    val bookmarkDot: Dp = 8.dp
    val abMark: Dp = 16.dp
    val abMarkW: Dp = 4.dp
    val playGlyph: Dp = 40.dp
    val iconShadow: Dp = 2.dp
    val gestureBarH: Dp = 220.dp
    val tileH: Dp = 60.dp
    val bookmarkTipW: Dp = 260.dp
}
