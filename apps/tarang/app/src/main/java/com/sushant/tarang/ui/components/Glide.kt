package com.sushant.tarang.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal fun mix(a: Float, b: Float, p: Float) = a + (b - a) * p

/**
 * ▶ that turns into the three dancing bars. [amount] 0 = the triangle, 1 = the bars; in between, the triangle is cut into three
 * upright slices that slide apart and become the bars. At 1 the bars dance while [moving] and stand still when paused.
 */
@Composable
fun PlayBars(amount: () -> Float, moving: Boolean, play: Color, bars: Color, modifier: Modifier = Modifier) {
    val now by rememberUpdatedState(amount)
    val stage by remember { derivedStateOf { val a = now(); if (a <= 0.001f) 0 else if (a >= 0.999f) 2 else 1 } }
    Box(modifier.size(24.dp), contentAlignment = Alignment.Center) {
        when (stage) {
            0 -> Icon(Icons.Rounded.PlayArrow, null, tint = play)
            2 -> DancingBars(bars, moving, height = 16.dp)
            else -> Canvas(Modifier.fillMaxSize()) {
                val p = now(); val u = size.width / 24f; val path = Path()
                val heights = floatArrayOf(0.45f, 0.8f, 0.35f); val w = 3.52f
                for (i in 0..2) {
                    val x0 = 8f + 11f / 3f * i; val x1 = x0 + 11f / 3f                 // this slice of the triangle
                    val h0 = 7f * (1f - i / 3f); val h1 = 7f * (1f - (i + 1) / 3f)
                    val l = mix(x0, 3.2f + 2 * w * i, p); val r = mix(x1, 3.2f + 2 * w * i + w, p)
                    val top = 20f - 16f * heights[i]
                    path.moveTo(l * u, mix(12f - h0, top, p) * u); path.lineTo(r * u, mix(12f - h1, top, p) * u)
                    path.lineTo(r * u, mix(12f + h1, 20f, p) * u); path.lineTo(l * u, mix(12f + h0, 20f, p) * u); path.close()
                }
                drawPath(path, lerp(play, bars, p))
            }
        }
    }
}

/**
 * Equal parts side by side. When one is added the others make room while it grows in; a removed one shrinks away; parts that
 * change places slide there.
 */
@Composable
fun <T> GlideRow(items: List<T>, key: (T) -> Any, gap: Dp, height: Dp, modifier: Modifier = Modifier, content: @Composable (T, Int) -> Unit) {
    val shown = remember { mutableStateListOf<T>().apply { addAll(items) } }
    var first by remember { mutableStateOf(true) }
    val keys = items.map(key)
    val all = items + shown.filter { key(it) !in keys }
    SideEffect { first = false; if (shown.map(key) != all.map(key)) { shown.clear(); shown.addAll(all) } }
    BoxWithConstraints(modifier.fillMaxWidth().height(height)) {
        val w = if (items.isEmpty()) maxWidth else (maxWidth - gap * (items.size - 1)) / items.size
        all.forEach { item ->
            key(key(item)) {
                val at = keys.indexOf(key(item)); val here = at >= 0
                // the space it should have: a leaving part closes up where it stood
                val place = remember { floatArrayOf(0f) }
                if (here) place[0] = (w + gap).value * at
                val x = remember { Animatable(if (first) place[0] else place[0] + w.value / 2) }
                val width = remember { Animatable(if (first) w.value else 0f) }
                val toX = if (here) place[0] else place[0] + w.value / 2; val toW = if (here) w.value else 0f
                LaunchedEffect(toX) { x.animateTo(toX, spring(0.85f, 420f)) }
                LaunchedEffect(toW) { width.animateTo(toW, spring(1f, 420f)); if (!here) shown.removeAll { key(it) == key(item) } }
                Box(Modifier.layout { m, _ ->
                    val pw = width.value.dp.roundToPx().coerceAtLeast(0)
                    val r = m.measure(Constraints.fixed(pw, height.roundToPx()))
                    layout(pw, r.height) { r.place(x.value.dp.roundToPx(), 0) }
                }.graphicsLayer { alpha = (width.value / w.value.coerceAtLeast(1f)).coerceIn(0f, 1f) }) { content(item, at) }
            }
        }
    }
}

/** Places a fixed-size child in an animated spot without recomposing it on every frame. */
internal fun Modifier.glideY(y: () -> Float) = layout { m, c ->
    val r = m.measure(c); layout(r.width, r.height) { r.place(0, y().roundToInt()) }
}
