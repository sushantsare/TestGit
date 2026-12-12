package com.sushant.vocabone.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Density 5 (balanced): 16dp margins, rows ≥ 64dp, 48dp minimum targets. */
@Immutable
data class Spacing(
    val xxs: Dp = 2.dp, val xs: Dp = 4.dp, val s: Dp = 8.dp, val m: Dp = 12.dp,
    val l: Dp = 16.dp, val xl: Dp = 24.dp, val xxl: Dp = 32.dp, val xxxl: Dp = 48.dp,
    val screen: Dp = 16.dp,
    val groupGap: Dp = 2.dp,
    val chipHeight: Dp = 24.dp,          // display chips in list rows (row itself is the 48dp target)
    val inputChipHeight: Dp = 32.dp,
    val optionMinHeight: Dp = 60.dp,
    val listRowMin: Dp = 64.dp,
    val azBarWidth: Dp = 18.dp,
    val fabHeight: Dp = 64.dp,
    val searchHeight: Dp = 56.dp,
    val contentMaxWidth: Dp = 600.dp,    // practice/quiz/settings on expanded windows
    val listPaneWidth: Dp = 440.dp,
)
val LocalSpacing = staticCompositionLocalOf { Spacing() }
