@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sushant.pageone.ui.theme.Ic
import kotlin.math.roundToInt

/**
 * Reading ruler: a clear band across the page with the rest dimmed, so your eyes stay on one or two lines.
 * Drag the handle to move it; drag the small grip under it to make it taller or shorter.
 */
@Composable
fun BoxScope.ReadingRuler(vm: ReaderVm) {
    val density = LocalDensity.current
    var h by remember { mutableIntStateOf(1) }
    val bandPx = with(density) { vm.rulerHeight.dp.toPx() }
    val top = (vm.rulerY * h - bandPx / 2).coerceIn(0f, (h - bandPx).coerceAtLeast(0f))
    val dim = if (com.sushant.pageone.ui.theme.LocalIsDark.current) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.42f)
    val edge = MaterialTheme.colorScheme.primary
    Canvas(Modifier.matchParentSize().onSizeChanged { h = it.height }.testTag("ruler")) {
        drawRect(dim, Offset.Zero, Size(size.width, top))
        drawRect(dim, Offset(0f, top + bandPx), Size(size.width, size.height - top - bandPx))
        drawRect(edge, Offset(0f, top - 1.5f), Size(size.width, 3f))
        drawRect(edge, Offset(0f, top + bandPx - 1.5f), Size(size.width, 3f))
    }
    // move handle (right edge) and close
    Row(Modifier.align(Alignment.TopEnd).offset { IntOffset(0, (top + bandPx / 2).roundToInt() - with(density) { 22.dp.roundToPx() }) }.padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, shadowElevation = 3.dp,
            modifier = Modifier.size(44.dp).testTag("ruler_handle").pointerInput(Unit) {
                detectDragGestures { ch, d -> ch.consume(); vm.rulerY = (vm.rulerY + d.y / h).coerceIn(0.05f, 0.95f) }
            }) { Box(contentAlignment = Alignment.Center) { Icon(Ic.DragPan, "Move the ruler", tint = MaterialTheme.colorScheme.onPrimary) } }
    }
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp,
        modifier = Modifier.align(Alignment.TopStart).offset { IntOffset(with(density) { 12.dp.roundToPx() }, (top + bandPx).roundToInt() + with(density) { 6.dp.roundToPx() }) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.rulerHeight = (vm.rulerHeight - 16).coerceAtLeast(24) }, modifier = Modifier.size(40.dp).testTag("ruler_thinner"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.Remove, "Thinner") }
            Box(Modifier.width(1.dp).height(20.dp).background(MaterialTheme.colorScheme.outlineVariant))
            IconButton(onClick = { vm.rulerHeight = (vm.rulerHeight + 16).coerceAtMost(280) }, modifier = Modifier.size(40.dp).testTag("ruler_taller"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.Add, "Taller") }
            Box(Modifier.width(1.dp).height(20.dp).background(MaterialTheme.colorScheme.outlineVariant))
            IconButton(onClick = { vm.ruler = false }, modifier = Modifier.size(40.dp).testTag("ruler_close"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.Close, "Turn off the ruler") }
        }
    }
}

/** Scrolls on its own while playing: smooth in scroll view, a page at a time in page-by-page. */
@Composable
fun AutoScrollEffect(vm: ReaderVm, list: LazyListState, pager: PagerState, paged: Boolean) {
    val density = LocalDensity.current
    LaunchedEffect(vm.autoScroll, vm.autoPlaying, vm.autoSpeed, paged) {
        if (!vm.autoScroll || !vm.autoPlaying) return@LaunchedEffect
        if (paged) {
            while (true) {
                kotlinx.coroutines.delay(((11 - vm.autoSpeed) * 2_500L).coerceAtLeast(2_000L))
                if (pager.currentPage >= pager.pageCount - 1) { vm.autoPlaying = false; break }
                pager.animateScrollToPage(pager.currentPage + 1)
            }
        } else {
            val dpPerSec = 6f + vm.autoSpeed * 9f            // 15 … 96 dp a second
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                if (last != 0L) {
                    val px = with(density) { dpPerSec.dp.toPx() } * (now - last) / 1e9f
                    // your finger on the page takes over: auto-scroll pauses
                    val used = try { list.scrollBy(px) } catch (e: kotlinx.coroutines.CancellationException) {
                        if (!kotlinx.coroutines.currentCoroutineContext().let { c -> c[kotlinx.coroutines.Job]?.isActive == true }) throw e
                        vm.autoPlaying = false; break
                    }
                    if (used == 0f && !list.canScrollForward) { vm.autoPlaying = false; break }
                }
                last = now
            }
        }
    }
}

@Composable
fun AutoScrollBar(vm: ReaderVm, modifier: Modifier) {
    Surface(modifier.widthIn(max = 480.dp).fillMaxWidth().testTag("auto_bar"), shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 6.dp) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledIconButton(shapes = IconButtonDefaults.shapes(), onClick = { vm.autoPlaying = !vm.autoPlaying }, modifier = Modifier.size(52.dp).testTag("auto_play")) {
                Icon(if (vm.autoPlaying) Ic.Pause else Ic.PlayArrow, if (vm.autoPlaying) "Pause" else "Play")
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("Auto-scroll · speed ${vm.autoSpeed}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("auto_speed"))
                com.sushant.pageone.ui.components.ValueSlider(vm.autoSpeed.toFloat(), { vm.autoSpeed = it.roundToInt().coerceIn(1, 10) }, 1f..10f, "${vm.autoSpeed}",
                    Modifier.height(32.dp).testTag("auto_slider"), steps = 8)
            }
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { vm.autoScroll = false; vm.autoPlaying = false }, modifier = Modifier.testTag("auto_close")) { Icon(Ic.Close, "Stop auto-scroll") }
        }
    }
}
