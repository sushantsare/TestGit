@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushant.tarang.ui.components.*
import kotlin.math.roundToInt

/** Height of the row with Back and ⋮, below the clock. */
val PILL_BAR = 64.dp

/** How far the list must move for the card to have become the pill: the pill then keeps the same 16dp gap to the songs. */
internal fun pillTravel(cardH: Int, density: Float) = cardH + 10f * density

private fun LazyListState.moved(): Float = if (firstVisibleItemIndex > 0) 1_000_000f else firstVisibleItemScrollOffset.toFloat()
private fun part(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/**
 * The card at the top of a folder, album, artist, playlist, genre, Liked songs or mix. As the list scrolls, the whole card
 * shrinks into a pill between Back and ⋮: cover, name and Play travel there together, exactly with the finger, and open
 * up again on the way back. [morph] false (selecting, reordering) = the card just scrolls away under the top bar.
 * It is drawn over the list, which keeps an empty space of [cardH] for it.
 */
@Composable
fun PillHeader(
    list: LazyListState, cardH: MutableIntState, morph: Boolean, title: String, lines: List<String>, menu: Boolean, buttons: Boolean, playing: Boolean,
    onPlay: () -> Unit, onShuffle: () -> Unit, onTop: () -> Unit, art: @Composable (gather: () -> Float) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val status = WindowInsets.statusBars.getTop(density)
    val morphs by rememberUpdatedState(morph)
    val p: () -> Float = { if (!morphs) 0f else (list.moved() / pillTravel(cardH.intValue, density.density)).coerceIn(0f, 1f) }
    val isPill by remember { derivedStateOf { p() > 0.95f } }
    val nearPill by remember { derivedStateOf { p() > 0.6f } }
    val on by animateFloatAsState(if (playing) 1f else 0f, tween(380), label = "pillPlaying")
    val bars: () -> Float = { on * part(p(), 0.6f, 1f) }          // the big button always says Play all
    val moving = LocalNowPlaying.current.isPlaying
    val bigStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
    val shrink = with(density) { 16.dp.toPx() / bigStyle.fontSize.toPx() }

    Layout(
        modifier = Modifier.fillMaxWidth().scrollable(list, Orientation.Vertical, reverseDirection = true).testTag("list_header"),
        content = {
            Box(Modifier.layoutId("card").graphicsLayer { clip = true; shape = RoundedCornerShape(mix(28f, 22f, p()).dp) }
                .drawBehind { drawRect(lerp(cs.surfaceContainer, cs.surfaceContainerHigh, p())) }
                .clickable(enabled = isPill, onClickLabel = "Back to top", onClick = onTop).testTag(if (isPill) "list_pill" else "list_card"))
            Box(Modifier.layoutId("art")) { art(p) }
            Text(title, Modifier.layoutId("title"), style = bigStyle, maxLines = 2, overflow = TextOverflow.Ellipsis, color = cs.onSurface)
            Column(Modifier.layoutId("lines")) {
                lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            Box(Modifier.layoutId("name")) { FixedFontScale {
                Text(title, style = bigStyle.copy(fontSize = 16.sp, lineHeight = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, color = cs.onSurface, modifier = Modifier.testTag("pill_name"))
            } }
            if (buttons) {
                val dead = playing && nearPill
                Box(Modifier.layoutId("play").clip(RoundedCornerShape(50)).background(cs.primary)
                    .then(if (dead) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier.clickable(onClickLabel = "Play all", onClick = onPlay))
                    .semantics { contentDescription = if (dead) "Playing now" else "Play all" }.testTag(if (dead) "pill_bars" else "play_all"), contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayBars(bars, moving, cs.onPrimary, cs.onPrimary)
                        // the words fold away so the triangle ends up in the middle
                        Text("Play all", color = cs.onPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
                            modifier = Modifier.layout { m, _ ->
                                val r = m.measure(Constraints()); val k = 1f - part(p(), 0f, 0.4f); val gap = (8.dp.toPx() * k).roundToInt()
                                layout(((r.width * k).roundToInt() + gap), r.height) { r.placeWithLayer(gap, 0) { alpha = part(k, 0.35f, 1f) } }
                            })
                    }
                }
                FilledTonalIconButton(onClick = onShuffle, modifier = Modifier.layoutId("shuffle").testTag("shuffle_all")) { Icon(Icons.Rounded.Shuffle, "Shuffle all") }
            }
        },
    ) { kids, c ->
        fun kid(id: String) = kids.firstOrNull { it.layoutId == id }
        fun Float.px() = this * density.density
        val w = c.maxWidth.toFloat(); val fullW = w - 24f.px()
        val artP = kid("art")!!.measure(Constraints.fixed(112f.px().roundToInt(), 112f.px().roundToInt()))
        val col = Constraints(maxWidth = (fullW - 170f.px()).roundToInt().coerceAtLeast(1))
        val titleP = kid("title")!!.measure(col); val linesP = kid("lines")!!.measure(col)
        val textH = titleP.height + linesP.height
        val body = maxOf(112f.px(), textH.toFloat())
        val full = 40f.px() + body + if (buttons) 68f.px() else 0f
        if (cardH.intValue != full.roundToInt()) cardH.intValue = full.roundToInt()
        val q = p()
        val pillW = w - 64f.px() - (if (menu) 64f else 12f).px()
        // first narrower, then up: the wide card never slides behind Back and ⋮. Its lower edge follows the finger all the way.
        val side = part(q, 0f, 0.5f); val rise = part(q, 0.5f, 1f)
        val x = mix(12f.px(), 64f.px(), side); val cw = mix(fullW, pillW, side)
        val inBar = mix(PILL_BAR.toPx(), 10f.px(), rise)
        val ch = mix(PILL_BAR.toPx() + full, 54f.px(), q) - inBar
        val y = status + inBar - if (morphs) 0f else minOf(list.moved(), full + PILL_BAR.toPx() + status)
        val cardP = kid("card")!!.measure(Constraints.fixed(cw.roundToInt(), ch.roundToInt()))
        val nameP = kid("name")!!.measure(Constraints(maxWidth = (pillW - (if (buttons) 95f else 61f).px()).roundToInt().coerceAtLeast(1)))
        val playP = kid("play")?.measure(Constraints.fixed(mix(fullW - 102f.px(), 34f.px(), side).roundToInt(), mix(52f.px(), 34f.px(), q).roundToInt()))
        val shuffleP = kid("shuffle")?.measure(Constraints.fixed(52f.px().roundToInt(), 52f.px().roundToInt()))
        layout(c.maxWidth, (y + ch).roundToInt().coerceAtLeast(0)) {
            cardP.place(x.roundToInt(), y.roundToInt())
            val o = TransformOrigin(0f, 0f)
            artP.placeWithLayer((x + mix(20f, 5f, q).px()).roundToInt(), (y + mix(20f.px() + (body - artP.height) / 2, 5f.px(), q)).roundToInt()) {
                val k = mix(1f, 34f / 112f, q); scaleX = k; scaleY = k; transformOrigin = o
                // the corners get rounder on the way: a full circle in the round end of the pill
                clip = q > 0.01f; shape = RoundedCornerShape((56f * q).dp) }
            val tx = (x + mix(150f, 49f, q).px()).roundToInt()
            val ty = y + mix(20f.px() + (body - textH) / 2, (44f.px() - nameP.height) / 2, q)
            val k = mix(1f, shrink, q); val swap = part(q, 0.45f, 0.7f)
            if (swap < 1f) titleP.placeWithLayer(tx, ty.roundToInt()) { scaleX = k; scaleY = k; transformOrigin = o; alpha = 1f - swap }
            if (swap > 0f) nameP.placeWithLayer(tx, ty.roundToInt()) { scaleX = k / shrink; scaleY = k / shrink; transformOrigin = o; alpha = swap }
            val fade = 1f - part(q, 0f, 0.4f)
            if (fade > 0f) linesP.placeWithLayer(tx, (ty + titleP.height * k).roundToInt()) { alpha = fade; scaleX = k; scaleY = k; transformOrigin = o }
            val by = (y + ch - mix(20f, 5f, q).px() - (playP?.height ?: 0)).roundToInt()          // Play stays above the card's lower edge
            playP?.place((x + cw - mix(82f, 5f, side).px() - playP.width).roundToInt(), by)
            if (fade > 0f) shuffleP?.placeWithLayer((x + cw - 72f.px()).roundToInt(), by) { alpha = fade }
        }
    }
}
