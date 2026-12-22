package com.sushant.chatone.ui.theme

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
    val border: Dp = 1.dp
    val bottomBarLift: Dp = 152.dp // bottom bar + FAB
    val morphButton: Dp = 48.dp
    val morphButtonHeight: Dp = 60.dp
    val introShape: Dp = 88.dp
    val introShapeSmall: Dp = 70.dp
    val introStage: Dp = 150.dp
    val iconSmall: Dp = 20.dp
    val icon: Dp = 24.dp
    val iconLarge: Dp = 48.dp
    val avatar: Dp = 40.dp
    val avatarList: Dp = 52.dp
    val avatarSmall: Dp = 32.dp
    val avatarLarge: Dp = 96.dp
    val bubbleMaxWidth: Dp = 520.dp
    val bubbleRadius: Dp = 20.dp
    val bubbleTail: Dp = 6.dp
    val badge: Dp = 22.dp
    val qr: Dp = 240.dp
    val replyBar: Dp = 3.dp
    val tick: Dp = 16.dp
    val inputMaxHeight: Dp = 160.dp
    val progressSmall: Dp = 20.dp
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
}
