package com.sushant.cueone.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/**
 * Labels in tight controls only (segmented buttons, tabs, chips, bar labels, button pairs): one line, shrinks in
 * 0.5 sp steps, never below a real on-screen 12 sp (12 / fontScale), and only then wraps to two lines.
 * Body, title and list text never use this — they keep the user's chosen size (android-ui-designer §8.7).
 */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign = TextAlign.Center,
    minPhysicalSp: Float = 12f,
    stepSp: Float = 0.5f,
) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val floorSp = minPhysicalSp / fontScale
    val startSp = style.fontSize.takeIf { it.isSp }?.value ?: 14f
    var size by remember(text, startSp, fontScale) { mutableFloatStateOf(startSp) }
    var wrap by remember(text, startSp, fontScale) { mutableStateOf(false) }
    var ready by remember(text, startSp, fontScale) { mutableStateOf(false) }
    Text(
        text = text,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        color = color,
        textAlign = textAlign,
        style = style.copy(fontSize = size.sp),
        maxLines = if (wrap) 2 else 1,
        softWrap = wrap,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { r ->
            if (!wrap && (r.hasVisualOverflow || r.didOverflowWidth)) {
                val next = size - stepSp
                if (next >= floorSp) {
                    size = next
                } else {
                    size = floorSp
                    wrap = true
                }
            } else {
                ready = true
            }
        },
    )
}
