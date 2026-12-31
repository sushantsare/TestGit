@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.ui.theme.AppMotion
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.LocalSpacing
import com.sushant.cueone.ui.theme.scriptStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** The colours, size, width and spacing he chose, on sample or real text. No scrolling: used by Settings and the guide. */
@Composable
fun LookPreview(look: ScriptLook, text: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Surface(color = Color(look.back), contentColor = Color(look.text), shape = MaterialTheme.shapes.large, border = BorderStroke(Dimens.hairline, MaterialTheme.colorScheme.outlineVariant), modifier = modifier) {
        Box(Modifier.padding(horizontal = sp.l, vertical = sp.m).clipToBounds(), contentAlignment = Alignment.TopCenter) {
            Text(text, style = scriptStyle(look.size, look.spacing), modifier = Modifier.fillMaxWidth(look.widthPercent / PERCENT).wrapContentHeight(Alignment.Top, unbounded = true))
        }
    }
}

/**
 * The script while filming. Auto moves it at a constant pace; his finger always wins, and Auto carries on from where
 * he left it. The empty room below lets the last line reach the reading place at the top.
 */
@Composable
fun ScriptPane(text: String, look: ScriptLook, moving: Boolean, takes: Int, backLine: Flow<Unit>, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val measurer = rememberTextMeasurer()
    val style = scriptStyle(look.size, look.spacing)
    val lines = remember(text) { text.split('\n') }
    BoxWithConstraints(modifier.testTag("script"), contentAlignment = Alignment.TopCenter) {
        val density = LocalDensity.current
        val paneWidth = constraints.maxWidth * look.widthPercent / PERCENT
        val linePx = with(density) { style.lineHeight.toPx() }
        val room = with(density) { (constraints.maxHeight - linePx).coerceAtLeast(0f).toDp() }
        val charWidth = remember(text, look.size, density) {
            val sample = text.replace('\n', ' ').take(SAMPLE)
            if (sample.isBlank()) 0f else measurer.measure(sample, style, softWrap = false, maxLines = 1).size.width.toFloat() / sample.length
        }
        val speed by rememberUpdatedState(Logic.scrollSpeed(look.wpm, text, charWidth, paneWidth, linePx))
        LaunchedEffect(moving) { if (moving) list.moveSteadily { speed } }
        LaunchedEffect(takes) { if (takes > 0) list.scrollToItem(0) }
        LaunchedEffect(backLine, linePx) { backLine.collect { list.animateScrollBy(-linePx, AppMotion.line()) } }
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = room), modifier = Modifier.fillMaxSize()) {
            items(lines) { line ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Text(line, style = style, color = Color(look.text), modifier = Modifier.fillMaxWidth(look.widthPercent / PERCENT))
                }
            }
        }
    }
}

/** Constant speed in pixels a second, frame by frame. A finger takes over at once; afterwards this continues. */
private suspend fun LazyListState.moveSteadily(speed: () -> Float) {
    while (true) {
        try {
            scroll(MutatePriority.Default) {
                var last = withFrameNanos { it }
                var part = 0f
                while (true) {
                    val now = withFrameNanos { it }
                    part += speed() * (now - last) / NANOS
                    last = now
                    val whole = part.toInt()
                    if (whole > 0) {
                        scrollBy(whole.toFloat())
                        part -= whole
                    }
                }
            }
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive() // he left the screen or stopped: end here
        }
        snapshotFlow { isScrollInProgress }.first { !it }
        delay(AppMotion.RESUME_MS)
    }
}

private const val PERCENT = 100f
private const val SAMPLE = 400
private const val NANOS = 1_000_000_000f
