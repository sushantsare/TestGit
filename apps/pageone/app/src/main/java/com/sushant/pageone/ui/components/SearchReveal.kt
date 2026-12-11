@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.pageone.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Where a search control sits on screen (in root coordinates), so the search can grow out of it.
 * Give it to the control with [Modifier.searchAnchor] and to the search with [SearchReveal].
 */
class SearchAnchor { var bounds by mutableStateOf(Rect.Zero) }

fun Modifier.searchAnchor(a: SearchAnchor) = onGloballyPositioned { a.bounds = it.boundsInRoot() }

/**
 * Every search in PageOne opens the same way (G1.8 container transform): it starts at the exact size, shape and place
 * of its search button and grows until it fills its space — corners straightening, no shadow, no dimming, never a
 * pop-up. It closes the same way in reverse. A back swipe follows the finger (a slight shrink with rounded corners);
 * releasing closes it, a short swipe springs it open again.
 *
 * The content stays composed while it closes, so it can shrink back into the button.
 */
@Composable
fun SearchReveal(
    open: Boolean,
    anchor: SearchAnchor,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.surface,
    /** Colour of the search button it grows from; the container starts in this colour, so there is never a dark spot. */
    from: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    fullScreen: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val progress = remember { Animatable(if (open) 1f else 0f) }
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val reduced = com.sushant.pageone.ui.theme.rememberReducedMotion()
    var shown by remember { mutableStateOf(open) }
    var back by remember { mutableFloatStateOf(0f) }
    var edge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var self by remember { mutableStateOf(Rect.Zero) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(open) {
        if (open) { shown = true; back = 0f; if (reduced) progress.snapTo(1f) else progress.animateTo(1f, spatial) }
        else {
            // close without a lingering tail: a quick, non-bouncy return into the button
            if (reduced) progress.snapTo(0f) else progress.animateTo(0f, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            shown = false; back = 0f
        }
    }
    // Android keeps sending back-swipe progress for a moment after the finger lifts; the handler must stay
    // switched on until then, or Android crashes ("input not added to any dispatcher") — 2.0.0 crash on a back swipe
    var linger by remember { mutableStateOf(false) }
    PredictiveBackHandler(enabled = open || linger) { events ->
        try {
            events.collect { e -> if (open) { back = e.progress; edge = e.swipeEdge } }
            if (open) { linger = true; onClose(); scope.launch { kotlinx.coroutines.delay(600); linger = false } }
        } catch (c: CancellationException) {
            scope.launch { Animatable(back).animateTo(0f, spatial) { back = value } }
        }
    }
    if (!shown) return

    val corner = with(androidx.compose.ui.platform.LocalDensity.current) { 32.dp.toPx() }
    Box(modifier
        .onGloballyPositioned { self = it.boundsInRoot() }
        .graphicsLayer {
            // predictive back: shrink a little toward the swipe, round the corners (no shadow)
            val s = 1f - 0.1f * back
            scaleX = s; scaleY = s
            translationX = (if (edge == BackEventCompat.EDGE_LEFT) 1f else -1f) * 16.dp.toPx() * back
            val a = anchor.bounds.translate(-self.left, -self.top)
            shape = RevealShape(if (a == Rect.Zero) null else a, progress.value.coerceIn(0f, 1f), if (fullScreen) corner * back else 0f)
            clip = true
        }
        // a real container transform: the container starts as the button (its colour) and becomes the page
        // a real container transform: the container starts as the button (its colour, see-through at the very start
        // and end so the button's own icon never disappears under a blank blob) and becomes the page
        .drawBehind {
            val p = progress.value
            val c = androidx.compose.ui.graphics.lerp(from, background, ((p - 0.15f) / 0.6f).coerceIn(0f, 1f))
            drawRect(c.copy(alpha = c.alpha * (p / 0.12f).coerceIn(0f, 1f)))
        }
        .testTag("search_reveal")) {
        Box(Modifier.graphicsLayer { alpha = ((progress.value - 0.25f) / 0.75f).coerceIn(0f, 1f) }) { content() }
    }
}

/** Rounded rect that grows from the search button (fully rounded, like the button) to the whole area. */
private class RevealShape(private val from: Rect?, private val p: Float, private val endCorner: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val full = Rect(0f, 0f, size.width, size.height)
        val start = from ?: Rect(full.right - full.height.coerceAtMost(48f * density.density), full.top, full.right, full.top + 48f * density.density)
        // stretch across first (the button becomes a search bar), then drop down into the full view
        val fx = 1f - (1f - p) * (1f - p) * (1f - p)
        val fy = p * p
        val r = Rect(lerp(start.left, full.left, fx), lerp(start.top, full.top, fy), lerp(start.right, full.right, fx), lerp(start.bottom, full.bottom, fy))
        val startCorner = start.height / 2f
        val c = lerp(startCorner, endCorner, fy)
        return Outline.Rounded(RoundRect(r, CornerRadius(c)))
    }
}
