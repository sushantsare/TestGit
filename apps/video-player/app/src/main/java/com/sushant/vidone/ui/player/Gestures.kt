package com.sushant.vidone.ui.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/** What the player's touch layer reports. Each callback gets fractions of the screen size so it works on any device. */
interface PlayerGestures {
    fun onTap(at: Offset, width: Int)
    fun onHoldStart()
    fun onHoldEnd()
    fun onPinch(zoom: Float, pan: Offset)
    fun onPinchEnd()
    fun onVerticalStart(leftSide: Boolean)
    fun onVertical(deltaFraction: Float)
    fun onVerticalEnd()
    fun onSeekStart()
    fun onSeek(totalFraction: Float)
    fun onSeekEnd()

    /** A second finger landed: it was the start of a pinch, not a swipe. */
    fun onSeekCancel()
    fun onScroll(delta: Float)
}

/**
 * One touch layer for everything: tap (controls / double-tap seek, handled by the caller), hold (2× speed),
 * vertical swipes (left = brightness, right = volume), horizontal swipe (seek) and two-finger pinch (zoom).
 */
fun Modifier.playerGestures(key: Any, g: PlayerGestures): Modifier = this
    .pointerInput(key) {
        awaitPointerEventScope {
            while (true) {
                val ev = awaitPointerEvent()
                if (ev.type == PointerEventType.Scroll) {
                    val d = ev.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (d != 0f) { g.onScroll(-d); ev.changes.forEach { it.consume() } }
                }
            }
        }
    }
    .pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = down.position
            val slop = viewConfiguration.touchSlop
            var moved = false; var up = false; var multi = false
            val first = withTimeoutOrNull(450) {
                while (true) {
                    val ev = awaitPointerEvent()
                    if (ev.changes.count { it.pressed } > 1) { multi = true; return@withTimeoutOrNull true }
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.first()
                    if (!c.pressed) { up = true; return@withTimeoutOrNull true }
                    if ((c.position - start).getDistance() > slop) { moved = true; return@withTimeoutOrNull true }
                }
                @Suppress("UNREACHABLE_CODE")
                true
            }
            when {
                first == null -> { // held still: 2× while held
                    g.onHoldStart()
                    var second = false
                    while (true) {
                        val ev = awaitPointerEvent(); ev.changes.forEach { it.consume() }
                        if (ev.changes.count { it.pressed } > 1) { second = true; break }
                        if (ev.changes.none { it.pressed }) break
                    }
                    g.onHoldEnd()
                    if (second) pinch(g)
                }

                up -> g.onTap(start, size.width)

                multi -> pinch(g)

                moved -> {
                    var last = start
                    var horizontal: Boolean? = null
                    var second = false
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (ev.changes.count { it.pressed } > 1) { second = true; break }
                        if (horizontal == null) {
                            val d = c.position - start
                            horizontal = abs(d.x) > abs(d.y)
                            if (horizontal) g.onSeekStart() else g.onVerticalStart(start.x < size.width / 2f)
                        }
                        if (horizontal == true) {
                            g.onSeek((c.position.x - start.x) / size.width)
                        } else {
                            g.onVertical(-(c.position.y - last.y) / size.height)
                        }
                        last = c.position
                        c.consume()
                        if (!c.pressed) break
                    }
                    when (horizontal) { true -> if (second) g.onSeekCancel() else g.onSeekEnd(); false -> g.onVerticalEnd(); null -> {} }
                    if (second) pinch(g) // two fingers rarely land at the same moment
                }
            }
        }
    }

/** Two fingers down: zoom and pan until both are up. */
private suspend fun AwaitPointerEventScope.pinch(g: PlayerGestures) {
    try {
        while (true) {
            val ev = awaitPointerEvent()
            if (ev.changes.count { it.pressed } < 2) { if (ev.changes.none { it.pressed }) break else continue }
            g.onPinch(ev.calculateZoom(), ev.calculatePan())
            ev.changes.forEach { it.consume() }
        }
    } finally { g.onPinchEnd() } // also when the system takes the touch away
}
