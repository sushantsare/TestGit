package com.sushant.vocabone.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

/** Tight controls only (segmented buttons, button pairs, nav labels). Never body/list text. */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelLarge,
    color: Color = Color.Unspecified,
    textAlign: TextAlign = TextAlign.Center,
    minPhysicalSp: Float = 12f,
    stepSp: Float = 0.5f,
) {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val floorSp = (minPhysicalSp / fontScale).sp
    val startSp = style.fontSize.takeIf { it.isSp } ?: 14.sp
    var size by remember(text, startSp, fontScale) { mutableStateOf(startSp) }
    var wrap by remember(text, startSp, fontScale) { mutableStateOf(false) }
    var ready by remember(text, startSp, fontScale) { mutableStateOf(false) }
    Text(
        text = text,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        color = color, textAlign = textAlign,
        style = style.copy(fontSize = size),
        maxLines = if (wrap) 2 else 1, softWrap = wrap, overflow = TextOverflow.Ellipsis,
        onTextLayout = { r ->
            if (!wrap && (r.hasVisualOverflow || r.didOverflowWidth)) {
                val next = size.value - stepSp
                if (next >= floorSp.value) size = next.sp else { size = floorSp; wrap = true }
            } else ready = true
        },
    )
}
