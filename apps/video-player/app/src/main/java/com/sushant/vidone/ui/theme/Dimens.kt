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
    val groupGap: Dp = 3.dp
    val bottomBarLift: Dp = 152.dp
    val morphButton: Dp = 48.dp
    val morphButtonHeight: Dp = 60.dp
    val introShape: Dp = 88.dp
    val introShapeSmall: Dp = 70.dp
    val introStage: Dp = 150.dp
    val iconTiny: Dp = 16.dp
    val iconSmall: Dp = 20.dp
    val icon: Dp = 24.dp
    val iconMedium: Dp = 28.dp
    val iconLarge: Dp = 48.dp
    val avatar: Dp = 40.dp
    val touchTarget: Dp = 48.dp
    val appIcon: Dp = 96.dp
    val heroIcon: Dp = 120.dp
    val illustrationFirst: Dp = 180.dp
    val illustrationCleared: Dp = 96.dp
    val bodyMaxWidth: Dp = 280.dp
    val contentMaxWidth: Dp = 840.dp
    val formMaxWidth: Dp = 640.dp
    val railMinWidth: Int = 600
    val railMinHeight: Int = 480
    val expandedWidth: Int = 840

    // library
    val searchBarHeight: Dp = 56.dp
    val buttonGroupHeight: Dp = 44.dp
    val folderShape: Dp = 48.dp

    /** Folder rows show the newest frame at this size (mockup 1). */
    val folderThumb: Dp = 56.dp

    /** Rail labels are capped so large fonts shrink them instead of running past the rail. */
    val railLabelMax: Dp = 80.dp

    /** Playlists grid (mockup 2): column width and the gap between the four frames of a mosaic. */
    val playlistCell: Dp = 160.dp
    val mosaicGap: Dp = 2.dp

    /** Courses hero: the progress ring and the up-next frame (mockup 2). */
    val heroRing: Dp = 84.dp
    val upNextThumbW: Dp = 96.dp
    val listRowMin: Dp = 76.dp
    val thumbW: Dp = 136.dp
    val thumbH: Dp = 76.dp
    val thumbCardW: Dp = 120.dp
    val thumbCardH: Dp = 68.dp
    val gridThumbH: Dp = 104.dp
    val heroThumbW: Dp = 120.dp
    val heroThumbH: Dp = 68.dp
    val heroPlay: Dp = 64.dp
    val resumeFab: Dp = 76.dp
    val progressH: Dp = 12.dp
    val progressSmallH: Dp = 8.dp
    val ring: Dp = 72.dp
    val ringStroke: Dp = 5.dp
    val chipHeight: Dp = 36.dp
    val badgeTiny: Dp = 6.dp
    val tabIconPick: Dp = 52.dp
    val colorDot: Dp = 40.dp
    val pinDot: Dp = 14.dp
    val pinKey: Dp = 72.dp
    val qaTile: Dp = 76.dp
    val sheetHandleW: Dp = 32.dp
    val sheetHandleH: Dp = 4.dp
    val widgetThumb: Dp = 56.dp

    // player
    val playerBigPlay: Dp = 84.dp

    /** Player tips and short messages sit just under the top bar (item 7). */
    val playerTipTop: Dp = 76.dp

    /** Timeline preview frame width, and the Up next card's width and distance from the bottom. */
    val previewW: Dp = 160.dp
    val upNextW: Dp = 300.dp
    val upNextBottom: Dp = 132.dp
    val playerBigPlayPortrait: Dp = 96.dp
    val playerMxPlay: Dp = 72.dp
    val playerControl: Dp = 56.dp
    val playerControlSmall: Dp = 52.dp
    val quickChip: Dp = 40.dp
    val toolbarItem: Dp = 48.dp
    val panelWidth: Dp = 340.dp
    val seekTouch: Dp = 32.dp
    val seekLine: Dp = 16.dp
    val bookmarkDot: Dp = 12.dp
    val bookmarkDotActive: Dp = 16.dp
    val abMark: Dp = 24.dp
    val knobW: Dp = 6.dp
    val knobH: Dp = 32.dp
    val gestureBarW: Dp = 64.dp
    val gestureBarH: Dp = 220.dp
    val gestureTrackW: Dp = 12.dp
    val tileH: Dp = 60.dp
    val speedCell: Dp = 48.dp
    val bookmarkTipW: Dp = 260.dp
    val kidsCorner: Dp = 120.dp
    val popupW: Dp = 300.dp
    val popupH: Dp = 169.dp
}
