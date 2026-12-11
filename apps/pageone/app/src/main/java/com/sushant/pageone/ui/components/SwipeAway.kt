@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.pageone.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.setValue

private const val THRESHOLD = 0.35f

/**
 * Gmail-style swipe to remove from a list (nothing is deleted).
 * - The item follows the finger 1:1; a quick flick removes it even if short.
 * - Behind it: a calm grey with a small icon on the side you swipe from. Crossing the point of no return gives a
 *   haptic tick, fills the background with the accent colour and pops the icon; pulling back undoes both (tick again).
 * - Released past the point it slides fully off and [onSwiped] runs; a short swipe springs back.
 *
 * Callers must give the item a NEW identity when it comes back (e.g. after Undo), so it never restores a "swiped off" state.
 */
@Composable
fun SwipeAway(onSwiped: () -> Unit, shape: Shape, icon: ImageVector, label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { it * THRESHOLD })
    var width by androidx.compose.runtime.mutableFloatStateOf(0f)
    // "armed" = past the point of no return, measured from the real finger position (not the settle target)
    val armedNow = { width > 0f && kotlin.math.abs(runCatching { state.requireOffset() }.getOrDefault(0f)) > width * THRESHOLD }
    LaunchedEffect(state) {
        var armed = false
        snapshotFlow { armedNow() }.collect { now ->
            if (now != armed) haptic.performHapticFeedback(if (now) HapticFeedbackType.GestureThresholdActivate else HapticFeedbackType.SegmentTick)
            armed = now
        }
    }
    LaunchedEffect(state.currentValue) { if (state.currentValue != SwipeToDismissBoxValue.Settled) onSwiped() }
    SwipeToDismissBox(state, modifier = modifier.onSizeChanged { width = it.width.toFloat() }, backgroundContent = {
        val dir = state.dismissDirection
        if (dir != SwipeToDismissBoxValue.Settled) {
            val armed = armedNow()
            val bg by animateColorAsState(if (armed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest, label = "bg")
            val fg by animateColorAsState(if (armed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, label = "fg")
            val pop by animateFloatAsState(if (armed) 1.25f else 0.9f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "pop")
            Box(Modifier.fillMaxSize().clip(shape).background(bg).padding(horizontal = 24.dp),
                contentAlignment = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd) {
                Icon(icon, label, tint = fg, modifier = Modifier.scale(pop))
            }
        }
    }) { content() }
}
