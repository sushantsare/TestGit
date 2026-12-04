package com.sushant.vidone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.sushant.vidone.data.Settings
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.PlayerColors
import com.sushant.vidone.ui.theme.SubtitleType
import com.sushant.vidone.ui.theme.VpShapes

/** Subtitle line drawn in the user's style. Shared by the player and the Subtitle style preview. */
@Composable
fun SubtitleText(text: String, s: Settings, modifier: Modifier = Modifier, scale: Float = 1f) {
    val sp = LocalSpacing.current
    Text(
        text, color = Color(s.subColor), style = SubtitleType.style(s.subSize, scale), textAlign = TextAlign.Center,
        modifier = modifier.then(if (s.subBackground) Modifier.background(PlayerColors.subtitleBg, VpShapes.badge).padding(horizontal = sp.m - sp.xxs, vertical = sp.xxs) else Modifier),
    )
}
