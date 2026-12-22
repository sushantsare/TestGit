@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.tarang.ui.player

import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.semantics.selected
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.graphics.shapes.rectangle
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.media3.common.Player
import com.sushant.tarang.data.Lyrics
import com.sushant.tarang.data.Song
import com.sushant.tarang.data.formatDuration
import com.sushant.tarang.playback.PlayerUi
import com.sushant.tarang.ui.LocalPlayerActions
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.components.Cover
import com.sushant.tarang.ui.components.LocalCovers
import com.sushant.tarang.ui.components.PlayPauseGlyph
import com.sushant.tarang.ui.components.rememberHaptic
import com.sushant.tarang.ui.components.rememberPlayMorph
import com.sushant.tarang.ui.theme.CoverColors
import com.sushant.tarang.ui.theme.LocalIsDark
import com.sushant.tarang.ui.theme.RoundTitle
import com.sushant.tarang.ui.theme.SystemBarIcons
import com.sushant.tarang.ui.theme.coverColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 0 = mini player, 1 = full player. Driven by the finger while dragging, then settles with a spring. */
class SheetState {
    val progress = Animatable(0f)
    /** Up next / Lyrics page over the full player: 0 = closed, 1 = open (the player shrinks into a bar at the top). */
    val panel = Animatable(0f)
    /** 0 = Up next, 1 = Lyrics. */
    var tab by mutableIntStateOf(0)
    val isFull get() = progress.value > 0.5f
}

@Composable fun rememberSheetState() = remember { SheetState() }

internal fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerpR(a: Rect, b: Rect, t: Float) = Rect(lerpF(a.left, b.left, t), lerpF(a.top, b.top, t), lerpF(a.right, b.right, t), lerpF(a.bottom, b.bottom, t))
internal fun clamp01(v: Float) = v.coerceIn(0f, 1f)

/** Quick settle with no bounce (bouncy springs feel laggy on swipes). */
internal fun <T> snapSpec() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/** Where every moving piece sits: mini player, full player, and the bar at the top while Up next / Lyrics is open. */
private class Geometry(
    val mini: Rect, val full: Rect,
    val coverMini: Rect, val coverFull: Rect, val coverBar: Rect,
    val titleMini: Rect, val titleFull: Rect, val titleBar: Rect,
    val prevMini: Rect, val prevFull: Rect, val prevBar: Rect,
    val playMini: Rect, val playFull: Rect, val playBar: Rect,
    val nextMini: Rect, val nextFull: Rect, val nextBar: Rect,
    val bar: Rect,
    val topY: Float, val seekY: Float, val controlsY: Float, val toolbarY: Float, val lyricY: Float,
    val shuffle: Rect, val repeat: Rect, val heart: Rect,
    val paneW: Float, val twoPane: Boolean, val peekH: Float,
    val fullK: Float = 1f, val bottomInset: Float = 0f,   // landscape: the full player's scale; space kept clear at the bottom
) : PanelGeo {
    override val fullH get() = full.height
    override val fullW get() = full.width
    override val panelTopY get() = topY
    override val panelPeek get() = peekH
    override val panelTwoPane get() = twoPane
    override val panelPaneW get() = paneW
    override val panelOpenTop get() = bar.bottom + 12f
    override val panelBottomInset get() = bottomInset
}

@Composable
fun PlayerLayer(
    state: SheetState,
    ui: PlayerUi,
    song: Song?,
    liked: Boolean,
    navShown: Float,      // how far the bottom bar is shown: 1 on the tabs, 0 elsewhere; glides between them
    wide: Boolean,
    sleepActive: Boolean,
    sleepEndsAt: Long = 0L, sleepSongs: Int = 0,
    onOpenMenu: () -> Unit,
    onSleep: () -> Unit, onPlaylist: () -> Unit,
    navBar: @Composable (Modifier, Color?, Float) -> Unit,
) {
    val act = LocalPlayerActions.current
    val vm = LocalVm.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dark = LocalIsDark.current
    val fallback = MaterialTheme.colorScheme
    val covers = LocalCovers.current
    val haptic = rememberHaptic()
    val settings by vm.settings.collectAsState()
    val edited by covers.changes.collectAsState()
    val seed by produceState<Int?>(null, song?.id, song?.id?.let { edited[it] }) { value = song?.let { covers.seed(it) } }
    val target = remember(seed, dark, fallback) { coverColors(seed, dark, fallback) }
    val colors = animateCoverColors(target)

    SystemBarIcons(light = if (state.progress.value > 0.5f && song != null) colors.full.luminance() > 0.5f else !dark)

    BackHandler(enabled = state.progress.value > 0.5f) {
        scope.launch { if (state.panel.value > 0.5f) state.panel.animateTo(0f, snapSpec()) else state.progress.animateTo(0f, snapSpec()) }
    }
    // the Up next / Lyrics page is always fully open or closed, and closed whenever the player is not full
    LaunchedEffect(state.progress.isRunning, state.progress.targetValue) {
        if (!state.progress.isRunning && state.progress.value < 0.5f && state.panel.value != 0f) state.panel.snapTo(0f)
    }

    // ---------- ONE owner for the vertical drag between mini and full player
    var range by remember { mutableFloatStateOf(1f) }
    val drag = remember { DragTrack() }
    // swiping the mini player down (setting "Swipe down to stop") slides it away and stops playback
    val stopDrag = remember { Animatable(0f) }
    // how far the finger has pulled the mini player down, added up right away (the animated value above lags
    // behind fast moves, and reading it lost distance, so a quick swipe sometimes did not count)
    val stopAcc = remember { floatArrayOf(0f) }
    // past this pull the swipe counts as "stop" (a tick tells the finger); the mini player is fully tucked behind the
    // bottom bar at stopExit
    val stopArm = with(density) { 64.dp.toPx() }
    val stopExit = with(density) { 100.dp.toPx() }
    var stopArmed by remember { mutableStateOf(false) }
    val songNow = rememberUpdatedState(song)
    val swipeToStop = settings.swipeToStop
    fun dragStart() {
        drag.start = state.progress.value; drag.pos = drag.start; drag.active = true; stopAcc[0] = 0f
    }
    fun dragBy(d: Float) {
        if (swipeToStop && drag.start < 0.05f && (stopAcc[0] > 0f || (drag.pos <= 0f && d > 0f))) {
            stopAcc[0] = (stopAcc[0] + d).coerceAtLeast(0f)
            val v = stopAcc[0]
            val armed = v > stopArm
            if (armed != stopArmed) { stopArmed = armed; if (armed) haptic(HapticFeedbackType.GestureThresholdActivate) }
            drag.job = scope.launch { stopDrag.snapTo(v.coerceAtMost(stopExit)) }
            return
        }
        drag.pos = clamp01(drag.pos - d / range)
        val v = drag.pos
        drag.job = scope.launch { state.progress.snapTo(v) }   // applied in order; settle waits for the last one
    }
    val dragState = rememberDraggableState { d -> dragBy(d) }
    val settle: suspend (Float) -> Unit = settle@{ v ->
        drag.job?.join()                                      // no late finger update can stop the move midway
        drag.active = false
        if (stopAcc[0] > 0f) {
            val pulled = stopAcc[0]; stopAcc[0] = 0f
            stopArmed = false
            if (pulled > stopArm || v > 1200f) {
                // carries on with the finger's own speed until it is tucked behind the bottom bar (no fixed timer)
                stopDrag.updateBounds(upperBound = stopExit)
                stopDrag.animateTo(stopExit, spring(dampingRatio = 1f, stiffness = 420f), initialVelocity = v.coerceAtLeast(600f))
                stopDrag.updateBounds(upperBound = null)
                haptic(HapticFeedbackType.Confirm)
                act.stop()
                // it stays tucked away until the song comes back (Undo); if stopping did not work, it comes straight back
                if (kotlinx.coroutines.withTimeoutOrNull(1500) { snapshotFlow { songNow.value }.first { it == null } } == null)
                    stopDrag.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 380f))
            } else stopDrag.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 500f))   // let go early: springs back
            return@settle
        }
        val moved = drag.pos - drag.start                     // + = towards full, - = towards mini
        // decided by finger speed first, then by which way it moved; it always finishes in that direction
        val goFull = when {
            v < -150f -> true
            v > 150f -> false
            moved > 0.02f -> true
            moved < -0.02f -> false
            else -> drag.start > 0.5f
        }
        state.progress.animateTo(if (goFull) 1f else 0f, snapSpec(), initialVelocity = -v / range)
    }
    // the mini player came back (Undo) while tucked behind the bar: it rises back up with a spring
    LaunchedEffect(song != null) {
        if (song != null && stopDrag.value > 0f && !drag.active && stopAcc[0] == 0f) stopDrag.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 380f))
    }
    // the bottom bar's shape and colour follow the mini player: 0 = mini player sits on it, 1 = no mini player
    val noSong = song == null
    val barGone = remember { Animatable(if (noSong) 1f else 0f) }
    LaunchedEffect(noSong) {
        if (stopDrag.value > 0f) barGone.snapTo(if (noSong) 1f else 0f)
        else barGone.animateTo(if (noSong) 1f else 0f, spring(dampingRatio = 0.85f, stiffness = 320f))
    }
    var lastMini by remember { mutableStateOf<Color?>(null) }
    val collapse = PlayerDrag(onStart = { dragStart() }, onDelta = { d -> dragBy(d) }, onStop = { v -> scope.launch { settle(v) } })
    val currentId = rememberUpdatedState(ui.currentId)
    val currentIndex = rememberUpdatedState(ui.index)

    // ---------- mini player: sideways swipe changes the song inside the capsule
    val swipeX = remember { Animatable(0f) }
    // ---------- record-style spin of the round cover (mini player and the bar at the top)
    val spin = remember { Animatable(0f) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // "Remove animations" and Battery Saver are followed live (switching either while the app is open applies at once)
    fun animScale() = android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    val pm = remember { ctx.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager }
    var animOn by remember { mutableStateOf(animScale() > 0f) }
    var powerSave by remember { mutableStateOf(pm.isPowerSaveMode) }
    DisposableEffect(Unit) {
        val obs = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { animOn = animScale() > 0f }
        }
        ctx.contentResolver.registerContentObserver(android.provider.Settings.Global.getUriFor(android.provider.Settings.Global.ANIMATOR_DURATION_SCALE), false, obs)
        val rcv = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context?, i: android.content.Intent?) { powerSave = pm.isPowerSaveMode }
        }
        androidx.core.content.ContextCompat.registerReceiver(ctx, rcv, android.content.IntentFilter(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { ctx.contentResolver.unregisterContentObserver(obs); runCatching { ctx.unregisterReceiver(rcv) } }
    }
    val canSpin = animOn && !powerSave
    LaunchedEffect(ui.isPlaying, canSpin) {
        if (!canSpin) { spin.snapTo(0f); return@LaunchedEffect }
        if (ui.isPlaying) {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                spin.snapTo((spin.value + (now - last) / 1e9f * 36f) % 360f)   // one turn every 10 s
                last = now
            }
        } else spin.animateTo(spin.value + 8f, tween(600, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
    }

    // ---------- song change in the mini player: the old song (cover + title) is pushed out to one side while the new one
    // comes in from the other, and the round cover rolls like a disc (it turns exactly as far as it travels).
    // Next song (ended, ⏭ or a swipe left): out to the left, in from the right; previous: the other way round.
    // A finger swipe hands over to the same push from where the finger let go. "Remove animations": a plain change.
    val push = remember { Animatable(1f) }
    var pushDir by remember { mutableIntStateOf(-1) }
    var ghost by remember { mutableStateOf<Song?>(null) }
    val swipeHandoff = remember { floatArrayOf(-1f, -1f) }   // [start 0..1, direction] set by a finger swipe
    var lastShown by remember { mutableStateOf<Song?>(null) }
    val queueIdsNow = rememberUpdatedState(ui.queueIds)
    LaunchedEffect(song?.id) {
        val prev = lastShown
        lastShown = song
        val from = swipeHandoff[0]; val fromDir = swipeHandoff[1]; swipeHandoff[0] = -1f
        if (song == null || prev == null || prev.id == song.id) return@LaunchedEffect
        // (the bar over Up next / Lyrics is a mini player too, so it pushes songs the same way)
        if (!animOn || (state.progress.value > 0.05f && state.panel.value < 0.99f)) { push.snapTo(1f); ghost = null; return@LaunchedEffect }
        val q = queueIdsNow.value
        val a = q.indexOf(prev.id); val b = q.indexOf(song.id)
        pushDir = when {
            from >= 0f -> fromDir.toInt()
            a >= 0 && b == a - 1 -> 1
            a == 0 && b == q.lastIndex && q.size > 1 -> 1
            else -> -1
        }
        ghost = prev
        push.snapTo(if (from >= 0f) from.coerceIn(0f, 0.95f) else 0f)
        push.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f))     // Expressive fast spatial spring
        ghost = null
    }
    // the mini player's progress fill drains back smoothly when a new song starts (no jump to empty)
    val fill = remember { Animatable(ui.progress) }
    // tied to the song change itself (⏭ ⏮, a swipe or a song ending): the fill sweeps quickly back to the left, then
    // grows again from there with the new song
    var fillSong by remember { mutableStateOf(song?.id) }
    var sweeping by remember { mutableStateOf(false) }
    LaunchedEffect(song?.id) {
        val before = fillSong; fillSong = song?.id
        if (before != null && song != null && before != song.id && fill.value > 0.01f) {
            sweeping = true
            fill.animateTo(0f, tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            sweeping = false
        }
    }
    LaunchedEffect(ui.progress, sweeping) { if (!sweeping) fill.snapTo(ui.progress) }

    // ---------- the full player's moving background: soft blobs of the album's colours drift slowly behind everything
    // while a song plays (frozen when paused, carries on from there). Settings → Moving background sets the speed;
    // Off, "Remove animations" or Battery Saver keep it still.
    val bgPhase = remember { mutableFloatStateOf(0f) }
    val bgSpeed = listOf(0f, 0.85f, 1.5f, 2.6f, 4f)[settings.bgMotion.coerceIn(0, 4)]
    val playerOpen = state.progress.value > 0.5f
    LaunchedEffect(ui.isPlaying, canSpin, bgSpeed, playerOpen) {
        if (!ui.isPlaying || !canSpin || bgSpeed <= 0f || !playerOpen) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            bgPhase.floatValue += (now - last) / 1e9f * 0.13f * bgSpeed      // Calm ≈ one loop every 32 s, Lively ≈ 12 s
            last = now
        }
    }

    // ---------- the cover breathes in the full player: 88% with a softer shadow when paused, full size when playing
    val breath by androidx.compose.animation.core.animateFloatAsState(if (ui.isPlaying) 1f else 0f,
        spring(dampingRatio = 0.55f, stiffness = 220f), label = "breath")

    // ---------- the full player's cover carousel (one page per song in the queue)
    var pagerShown by remember { mutableStateOf(false) }
    // The playing song is the only thing that decides which cover shows. The row of covers follows it:
    //  - it is synced whenever the song or queue changes, the player opens, or any movement ends;
    //  - "in place" means the right page AND exactly centred (a stopped half-move is finished, never left);
    //  - only a real finger swipe can change the song; the row's own movements never do;
    //  - while the row isn't exactly in place (and nobody is moving it) the plain cover of the playing song is shown,
    //    so a wrong or old cover is never drawn, not even for one frame.
    val queue = ui.queueIds
    val pager = rememberPagerState(initialPage = ui.index.coerceIn(0, (queue.size - 1).coerceAtLeast(0))) { queue.size }
    val queueNow = rememberUpdatedState(queue)
    var fingerSwipe by remember { mutableStateOf(false) }      // set by a real drag, cleared when the row settles
    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect { if (it is androidx.compose.foundation.interaction.DragInteraction.Start) fingerSwipe = true }
    }
    fun inPlace(i: Int) = pager.currentPage == i && abs(pager.currentPageOffsetFraction) < 0.001f
    LaunchedEffect(pager) {
        withContext(Dispatchers.Main) {
            snapshotFlow { Triple(currentIndex.value, queueNow.value, pager.isScrollInProgress) }.collectLatest { (i, q, moving) ->
                if (moving) return@collectLatest                       // re-checked as soon as the movement ends
                if (fingerSwipe) {
                    // a real swipe ended: play the song it landed on (by id, in case the queue changed meanwhile)
                    fingerSwipe = false
                    val pg = pager.currentPage
                    val id = q.getOrNull(pg)
                    // only a swipe that really finished on a cover counts (a swipe cut short, e.g. by pulling the player
                    // down, changes nothing and the row goes back to the playing song)
                    if (pg != i && id != null && abs(pager.currentPageOffsetFraction) < 0.001f && state.progress.value > 0.99f) {
                        haptic(HapticFeedbackType.SegmentTick)
                        val at = if (queueNow.value.getOrNull(pg) == id) pg else queueNow.value.indexOf(id)
                        if (at >= 0) { act.playAt(at); return@collectLatest }
                    }
                }
                if (i !in q.indices || inPlace(i)) return@collectLatest
                // next/previous while the row is on screen slides one cover; anything else jumps straight there
                if (abs(pager.currentPage - i) == 1 && pagerShown && abs(pager.currentPageOffsetFraction) < 0.001f)
                    pager.animateScrollToPage(i, animationSpec = snapSpec())
                else pager.scrollToPage(i)
            }
        }
    }

    // ---------- lyrics of this song (for the live line)
    val stored by remember(song?.id) { song?.let { vm.repo.dao.lyricsFlow(it.id) } ?: kotlinx.coroutines.flow.flowOf(null) }.collectAsState(null)
    val lyrics by produceState<Lyrics?>(null, song?.id, stored) { value = song?.let { s -> withContext(Dispatchers.IO) { runCatching { vm.repo.lyrics.find(s) }.getOrNull() } } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val W = constraints.maxWidth.toFloat(); val H = constraints.maxHeight.toFloat()
        val insets = WindowInsets.systemBars.asPaddingValues()
        val statusTop = with(density) { insets.calculateTopPadding().toPx() }
        val navBottom = with(density) { insets.calculateBottomPadding().toPx() }
        fun dp(v: Float) = with(density) { v.dp.toPx() }
        // the mini player sits on the bottom bar on the tabs and lower down elsewhere; going to a page without the bar,
        // it glides down while the bar slides away (and back), instead of jumping in one frame
        val gOn = remember(W, H, statusTop, navBottom, wide) { geometry(W, H, statusTop, navBottom, true, wide, ::dp) }
        val gOff = remember(W, H, statusTop, navBottom, wide) { geometry(W, H, statusTop, navBottom, false, wide, ::dp) }
        val g = if (navShown >= 0.999f) gOn else if (navShown <= 0.001f) gOff else gOff.withMini(gOn, navShown)
        val navVisible = navShown > 0.001f
        val p = state.progress.value
        val q = state.panel.value
        val t = clamp01(p / 0.85f)                    // pieces land on their spots before the end
        val fullAlpha = clamp01((p - 0.55f) / 0.45f) * (1f - clamp01(q * 2f))
        range = (g.mini.top - g.full.top).coerceAtLeast(1f)

        // ---------- the dock (compact screens): slides away as the player opens; same colour as the mini player
        val down = stopDrag.value
        if (song != null) SideEffect { lastMini = colors.mini }
        if (navVisible) {
            val navShift = (dp(68f) + dp(8f) + navBottom) * p
            // while the mini player is pulled down it slides behind the bar (the bar is drawn on top)
            val gone = if (down > 0f) clamp01(down / stopExit) else barGone.value
            val navAway = (dp(68f) + dp(8f) + navBottom) * (1f - navShown)
            navBar(Modifier.align(Alignment.BottomCenter).zIndex(if (down > 0f) 1f else 0f).graphicsLayer { translationY = navShift + navAway; alpha = (1f - p) * clamp01(navShown * 1.5f) },
                if (song != null) colors.mini else lastMini, gone)
        }
        if (song == null) return@BoxWithConstraints
        // (the swipe-down-to-stop move is only drawn lower: moving the sheet itself would move the finger's reference
        // point with it, so the drag would measure almost nothing and a normal swipe would not count)
        val box = lerpR(g.mini, g.full, t)
        // pulling down to stop: a little resistance up to the stop point, then it follows the finger fully; it shrinks
        // to 92%, fades, its corners round out, and it dims more once the stop point is passed
        val sPull = clamp01(down / stopArm)
        val beyond = clamp01((down - stopArm) / (stopExit - stopArm))
        val shownDown = if (down <= stopArm) down * 0.8f else stopArm * 0.8f + (down - stopArm) * 1.6f
        val pullScale = 1f - 0.08f * sPull
        val pullAlpha = (1f - 0.3f * sPull) * (if (stopArmed || beyond > 0f) 0.75f else 1f) * (1f - beyond)
        val bottomR0 = lerpF(34f, 10f, navShown)          // alone: fully round; on the bar: small corners
        val bottomR = lerpF(bottomR0, 34f, sPull)
        val r1 = lerpF(34f, 0f, t); val r2 = lerpF(bottomR, 0f, t)
        val sheetShape = RoundedCornerShape(r1.dp, r1.dp, r2.dp, r2.dp)
        val bg = lerp(colors.mini, colors.full, t)
        val swipeW = g.mini.width
        // the bar over Up next / Lyrics: a downward pull closes that page
        val barTrack = remember { DragTrack() }
        val barRange = (H - g.peekH - g.panelOpenTop).coerceAtLeast(1f)
        val barDrag = rememberDraggableState { d ->
            barTrack.pos = (barTrack.pos - d / barRange).coerceIn(0.02f, 1f)      // (never fully closed under the finger: the bar holds the gesture)
            val v = barTrack.pos
            barTrack.job = scope.launch { state.panel.snapTo(v) }
        }
        val swipeMod = Modifier.songSwipe(swipeX, swipeW, scope, { dir, frac ->
            val before = currentId.value
            swipeHandoff[0] = frac; swipeHandoff[1] = dir.toFloat()
            val changed = if (dir < 0) act.swipeNext() else act.swipePrevious()
            if (!changed) { swipeHandoff[0] = -1f; act.toast(if (dir < 0) "Last song in the queue" else "First song in the queue"); false }
            else {
                haptic(HapticFeedbackType.SegmentTick)
                kotlinx.coroutines.withTimeoutOrNull(2500) { snapshotFlow { currentId.value }.first { it != before } }
                true
            }
        })

        // ---------- the sheet: mini player capsule that grows into the full player. Everything moving lives inside it,
        // so it is clipped only by the sheet's own rounded outline, and this one drag handles every vertical swipe.
        Box(
            Modifier
                .offset { IntOffset(box.left.roundToInt(), box.top.roundToInt()) }
                .size(with(density) { box.width.toDp() }, with(density) { box.height.toDp() })
                .then(if (down > 0f) Modifier.drawWithContent { translate(top = shownDown) { this@drawWithContent.drawContent() } }
                    .graphicsLayer { scaleX = pullScale; scaleY = pullScale; alpha = pullAlpha } else Modifier)
                .shadow(lerpF(3f, 0f, clamp01(t / 0.3f)).dp, sheetShape, clip = false)
                .clip(sheetShape)
                .drawBehind {
                    drawRect(bg)
                    if (t > 0.01f) drawMovingBackground(bgPhase.floatValue, colors, t)
                }
                .draggable(dragState, Orientation.Vertical, enabled = q < 0.05f,
                    onDragStarted = { dragStart() }, onDragStopped = { v -> settle(v) })
                .then(if (p < 0.05f) Modifier.clickable(onClickLabel = "Open player") { scope.launch { state.progress.animateTo(1f, snapSpec()) } }.then(swipeMod) else Modifier)
                .testTag(if (p < 0.5f) "mini_player" else "full_player")
        ) {
            // mini player's own progress fill (the whole mini player is the progress bar)
            val fillAlpha = clamp01(1f - t * 2.5f)
            if (fillAlpha > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(fill.value).alpha(fillAlpha).background(colors.miniFill).testTag("mini_fill"))

            // full-size canvas placed so the pieces can use whole-screen positions
            val kNow = lerpF(1f, g.fullK, t)
            val scaledDensity = remember(density, kNow) { androidx.compose.ui.unit.Density(density.density * kNow, density.fontScale) }
            Box(Modifier.layout { m, c ->
                val pl = m.measure(Constraints.fixed(W.roundToInt(), H.roundToInt()))
                layout(c.maxWidth, c.maxHeight) { pl.place(-box.left.roundToInt(), -box.top.roundToInt()) }
            }) { androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides scaledDensity) {
                val density = scaledDensity   // px from the geometry convert back to the same px at this scale
                // ---------- full-player-only content (fades in late, fades out when Up next / Lyrics opens)
                if (fullAlpha > 0f) FullChrome(g, colors, ui, song, liked, sleepActive, lyrics, fullAlpha, state, scope, onOpenMenu, onSleep, onPlaylist, haptic, sleepEndsAt, sleepSongs)

                // ---------- the bar at the top while Up next / Lyrics is open
                if (q > 0f && !g.twoPane) Box(Modifier.offset { IntOffset(g.bar.left.roundToInt(), g.bar.top.roundToInt()) }
                    .size(with(density) { g.bar.width.toDp() }, with(density) { g.bar.height.toDp() })
                    .alpha(clamp01(q * 1.5f)).shadow(3.dp, RoundedCornerShape(34.dp), clip = false).clip(RoundedCornerShape(34.dp)).background(colors.mini)
                    // pulling it down brings the full player back; it follows the finger and always finishes the move
                    .draggable(barDrag, Orientation.Vertical, onDragStarted = { barTrack.start = state.panel.value; barTrack.pos = barTrack.start }, onDragStopped = { v ->
                        barTrack.job?.join()
                        val moved = barTrack.start - barTrack.pos
                        state.panel.animateTo(if (v > 150f || (v > -150f && moved > 0.02f)) 0f else 1f, snapSpec())
                    })
                    .clickable(onClickLabel = "Back to the player") { scope.launch { state.panel.animateTo(0f, snapSpec()) } }.then(swipeMod).testTag("panel_header")) {
                    // the same progress fill as the mini player
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fill.value).background(colors.miniFill).testTag("bar_fill"))
                }

                // ---------- moving pieces
                val inBar = if (g.twoPane) 0f else q
                fun at(mini: Rect, full: Rect, bar: Rect) = lerpR(lerpR(mini, full, t), bar, inBar)
                // the mini player's own behaviour (song push, rolling cover, connected buttons) in both of its places:
                // at the bottom, and as the bar over Up next / Lyrics
                val asBar = inBar > 0.99f
                val compact = t < 0.01f || asBar
                val cap = if (asBar) g.bar else box
                val capPrev = if (asBar) g.prevBar else g.prevMini
                val sx = swipeX.value
                val swipeAlpha = 1f - (abs(sx) / swipeW.coerceAtLeast(1f)).coerceIn(0f, 1f) * 0.9f
                val cover = at(g.coverMini, g.coverFull, g.coverBar)
                // round first, then square: the cover turns upright while still a circle, never a tilted square
                val circle = if (inBar > 0f) clamp01(inBar / 0.8f) else 1f - clamp01((t - 0.2f) / 0.8f)
                val rot = if (inBar > 0f) clamp01((inBar - 0.8f) / 0.2f) else 1f - clamp01(t / 0.2f)
                val angle = ((spin.value % 360f) + 540f) % 360f - 180f
                val coverR = lerpF(min(dp(32f), g.coverFull.width * 0.1f), cover.width / 2f, circle)   // same corner look as portrait at any cover size
                // song change push (see above): the old song moves out by pushW while the new one comes in
                val pushW = (capPrev.left - dp(4f)) - cap.left
                val pushing = ghost != null && compact
                val pk = push.value
                val newTx = if (pushing) -pushDir * (1f - pk) * pushW else sx
                val ghostTx = pushDir * pk * pushW
                val newA = if (pushing) 0.35f + 0.65f * pk else swipeAlpha
                // the round cover rolls: it turns exactly as far as it travels (clockwise when moving right)
                fun roll(tx: Float) = if (compact) tx / (cover.width / 2f).coerceAtLeast(1f) * 57.29578f else 0f
                // in the mini player only, pieces swiped or pushed sideways stay left of the buttons
                val miniClip = if (compact && (sx != 0f || pushing)) Rect(cap.left, cap.top, capPrev.left - dp(4f), cap.bottom) else null
                fun Modifier.inMini(pieceLeft: Float, pieceTop: Float): Modifier = if (miniClip == null) this else this.drawWithContent {
                    val path = Path().apply {
                        addRoundRect(RoundRect(miniClip.left - pieceLeft, miniClip.top - pieceTop, miniClip.right - pieceLeft, miniClip.bottom - pieceTop,
                            topLeftCornerRadius = CornerRadius(dp(34f)), bottomLeftCornerRadius = CornerRadius(dp(if (asBar) 34f else bottomR))))
                    }
                    clipPath(path) { this@drawWithContent.drawContent() }
                }
                // the row is laid out whenever the player is fully open (so it can be moved into place), but it is only
                // drawn when it is exactly on the playing song or someone is moving it; otherwise the playing song's cover shows
                val pagerOn = p >= 0.999f && inBar <= 0.001f && !drag.active && queue.isNotEmpty() && ui.index in queue.indices
                val showPager = pagerOn && (pager.isScrollInProgress || inPlace(ui.index))
                SideEffect { pagerShown = showPager }
                val breathe = t * (1f - inBar)
                if (pagerOn) CoverCarousel(pager, queue, g, settings.carouselPeek, ::dp, breath, visible = showPager)
                if (pushing) ghost?.let { gs -> Box(
                    Modifier.offset { IntOffset(cover.left.roundToInt(), cover.top.roundToInt()) }
                        .size(with(density) { cover.width.toDp() })
                        .inMini(cover.left, cover.top)
                        .graphicsLayer { translationX = ghostTx; alpha = 1f - pk; rotationZ = angle * rot + roll(ghostTx) }
                ) { Cover(gs, with(density) { cover.width.toDp() }, CircleShape) } }
                if (!showPager) Box(
                    Modifier.offset { IntOffset(cover.left.roundToInt(), cover.top.roundToInt()) }
                        .size(with(density) { cover.width.toDp() })
                        .inMini(cover.left, cover.top)
                        .graphicsLayer {
                            translationX = newTx; alpha = newA
                            rotationZ = angle * rot + roll(newTx)
                            val k = 1f - (abs(sx) / swipeW.coerceAtLeast(1f)).coerceIn(0f, 1f) * 0.12f
                            val b = 1f - 0.12f * (1f - breath) * breathe
                            scaleX = k * b; scaleY = k * b
                        }
                        .semantics { contentDescription = "Album cover of ${song.title}" }
                        .testTag("player_cover")
                ) { Cover(song, with(density) { cover.width.toDp() }, RoundedCornerShape(with(density) { coverR.toDp() })) }

                // title + artist
                val title = at(g.titleMini, g.titleFull, g.titleBar)
                val big = t * (1f - inBar)
                val fs = density.fontScale       // mini player and top bar: fixed size; full player: phone's font size
                // the full player's title block has a fixed height, so title and artist grow at most to 120% (no overlap
                // with the seek bar at any font size); both lines have a set line height
                fun fit(mini: Float, full: Float) = lerpF(mini / fs, full * min(fs, 1.2f) / fs, big).sp
                val artistColor = lerp(colors.onMiniVariant, colors.onFull.copy(alpha = 0.8f), big)
                val albumA = clamp01((big - 0.3f) / 0.7f)
                val songText: @Composable (Song, Boolean) -> Unit = { s, tagged ->
                    Column {
                        Text(s.title, color = lerp(colors.onMini, colors.onFull, big), style = RoundTitle, fontSize = fit(15f, 28f), lineHeight = fit(20f, 34f),
                            fontWeight = if (big > 0.5f) FontWeight.ExtraBold else FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = if (tagged) Modifier.testTag("player_title") else Modifier)
                        Text(artistLine(s, artistColor, colors.onFull.copy(alpha = 0.8f * albumA), showAlbum = albumA > 0f), fontSize = fit(13f, 16f), lineHeight = fit(17f, 21f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = if (tagged) Modifier.testTag("player_artist") else Modifier)
                    }
                }
                // the old title is pushed out with its cover (mini player only)
                if (pushing) ghost?.let { gs -> Box(Modifier.offset { IntOffset(title.left.roundToInt(), title.top.roundToInt()) }.width(with(density) { title.width.toDp() })
                    .inMini(title.left, title.top).graphicsLayer { translationX = ghostTx; alpha = 1f - pk }) { songText(gs, false) } }
                Column(Modifier.offset { IntOffset(title.left.roundToInt(), title.top.roundToInt()) }.width(with(density) { title.width.toDp() })
                    .inMini(title.left, title.top).graphicsLayer { translationX = newTx; alpha = newA }) {
                    // the mini player shows the new title straight away (the push moves it); the full player crossfades
                    if (compact) songText(song, true)
                    else Crossfade(song, animationSpec = tween(160), label = "songText") { s -> songText(s, true) }
                }

                // ⏮ ⏯ ⏭: separate circles in the mini player, a joined group in the bar at the top, and in the full player
                // M3 Expressive cookies: Play/Pause is a big 9-sided cookie that turns very slowly while playing and
                // becomes a circle when paused; Previous/Next are smaller 4-sided cookies in the tonal colour.
                val prevInt = remember { MutableInteractionSource() }
                val playInt = remember { MutableInteractionSource() }
                val nextInt = remember { MutableInteractionSource() }
                val prevPressed by prevInt.collectIsPressedAsState()
                val playPressed by playInt.collectIsPressedAsState()
                val nextPressed by nextInt.collectIsPressedAsState()
                val full = t * (1f - inBar)
                // the shapes follow the finger (no timer): while the player opens, Play/Pause (playing) steps up from the
                // mini player's rounded square through 4-, 6- and 7-sided cookies to the 9-sided one; Previous/Next go
                // from circles to 4-sided cookies. Closing runs the same steps backwards. Paused, Play stays a circle.
                val circlePoly = remember { MaterialShapes.Circle.normalized() }
                val playStages = remember {
                    listOf(androidx.graphics.shapes.RoundedPolygon.rectangle(width = 2f, height = 2f, rounding = androidx.graphics.shapes.CornerRounding(2f / 3f)),
                        MaterialShapes.Cookie4Sided, MaterialShapes.Cookie6Sided, MaterialShapes.Cookie7Sided, MaterialShapes.Cookie9Sided).map { it.normalized() }
                }
                val playSteps = remember { playStages.zipWithNext { a, b -> androidx.graphics.shapes.Morph(a, b) } }
                val playToCircle = remember { playStages.map { androidx.graphics.shapes.Morph(circlePoly, it) } }
                val sideMorph = remember { androidx.graphics.shapes.Morph(circlePoly, MaterialShapes.Cookie4Sided.normalized()) }
                val squishSpec = spring<Float>(dampingRatio = 0.45f, stiffness = 600f)
                val prevSq by androidx.compose.animation.core.animateFloatAsState(if (prevPressed) 0.86f else 1f, squishSpec, label = "sqPrev")
                val playSq by androidx.compose.animation.core.animateFloatAsState(if (playPressed) 0.86f else 1f, squishSpec, label = "sqPlay")
                val nextSq by androidx.compose.animation.core.animateFloatAsState(if (nextPressed) 0.86f else 1f, squishSpec, label = "sqNext")
                val prev0 = at(g.prevMini, g.prevFull, g.prevBar)
                val play0 = at(g.playMini, g.playFull, g.playBar)
                val next0 = at(g.nextMini, g.nextFull, g.nextBar)
                // mini player and top bar: ⏮ ⏯ ⏭ are one connected group; the pressed button stretches a little wider while
                // its neighbours give way (the group keeps its width), then springs back. The full player squishes instead.
                val joined = full < 0.01f
                val stretch = spring<Float>(dampingRatio = 0.6f, stiffness = 700f)
                val pp by androidx.compose.animation.core.animateFloatAsState(if (joined && prevPressed) 1f else 0f, stretch, label = "stPrev")
                val pl by androidx.compose.animation.core.animateFloatAsState(if (joined && playPressed) 1f else 0f, stretch, label = "stPlay")
                val pn by androidx.compose.animation.core.animateFloatAsState(if (joined && nextPressed) 1f else 0f, stretch, label = "stNext")
                val dW = dp(6f)
                val wPrev = prev0.width + dW * pp - dW * pl / 2f
                val wPlay = play0.width + dW * pl - dW * pp - dW * pn
                val gapA = play0.left - prev0.right; val gapB = next0.left - play0.right
                val prev = Rect(prev0.left, prev0.top, prev0.left + wPrev, prev0.bottom)
                val play = Rect(prev.right + gapA, play0.top, prev.right + gapA + wPlay, play0.bottom)
                val next = Rect(play.right + gapB, next0.top, next0.right, next0.bottom)
                val outerR = { r: Rect -> min(r.width, r.height) / 2f }
                // ⏮ ⏭ are solid (worked out over what's behind them), so the mini player's progress fill passes behind them
                // invisibly, like it does behind Play
                val sideBase = lerp(colors.mini, colors.full, full)
                val sideBg = colors.chip.compositeOver(sideBase.copy(alpha = 1f))
                val innerR = dp(10f)
                val (morph, round) = rememberPlayMorph(ui.isPlaying)
                // the play cookie turns slowly while playing (one turn every 24 s) and stops when paused
                val cookieTurn = remember { Animatable(0f) }
                LaunchedEffect(ui.isPlaying, canSpin, full > 0.001f) {
                    if (!ui.isPlaying || !canSpin || full <= 0.001f) return@LaunchedEffect
                    var last = withFrameNanos { it }
                    while (true) {
                        val now = withFrameNanos { it }
                        cookieTurn.snapTo((cookieTurn.value + (now - last) / 1e9f * 15f) % 360f)
                        last = now
                    }
                }
                // ⏮ ⏭: the joined corners round out first (to circles), then they become 4-sided cookies
                val sideRound = clamp01(full / 0.25f)
                val sideShape: Shape? = if (full <= 0.25f) null else com.sushant.tarang.ui.components.PolygonMorphShape(sideMorph, (full - 0.25f) / 0.75f)
                val playShape: Shape? = when {
                    full <= 0.001f || round >= 0.999f -> null
                    round <= 0.001f -> {
                        val x = full * 4f; val i = min(x.toInt(), 3)
                        com.sushant.tarang.ui.components.PolygonMorphShape(playSteps[i], x - i)
                    }
                    else -> com.sushant.tarang.ui.components.PolygonMorphShape(playToCircle[(full * 4f).roundToInt().coerceIn(0, 4)], 1f - round)
                }
                // the slow turn eases back to upright as the cookie loses sides (the 9-sided cookie repeats every 40°)
                val turnA = ((cookieTurn.value % 40f) + 40f) % 40f
                val playTurn = (if (turnA > 20f) turnA - 40f else turnA) * clamp01((full - 0.5f) / 0.5f)
                CookieBtn(prev, sideBg, lerp(colors.onMini, colors.onChip, full), Icons.Rounded.SkipPrevious, "Previous", lerpF(20f, 30f, big), "btn_prev",
                    outerR(prev), lerpF(innerR, outerR(prev), sideRound), sideShape, 0f, if (joined) 1f else prevSq, prevInt) {
                    haptic(HapticFeedbackType.ContextClick); act.previous()
                }
                CookieBtn(play, colors.accent, colors.onAccent, null, if (ui.isPlaying) "Pause" else "Play", lerpF(24f, 38f, big), "btn_play",
                    // paused: round; playing: rounded square in the mini player and the bar, cookies on the way to the full player
                    lerpF(dp(16f), outerR(play), round), lerpF(dp(16f), outerR(play), round),
                    playShape, playTurn, if (joined) 1f else playSq, playInt,
                    glyph = { size -> PlayPauseGlyph(morph, colors.onAccent, size) }) {
                    haptic(HapticFeedbackType.ContextClick); act.togglePlay()
                }
                CookieBtn(next, sideBg, lerp(colors.onMini, colors.onChip, full), Icons.Rounded.SkipNext, "Next", lerpF(20f, 30f, big), "btn_next",
                    lerpF(innerR, outerR(next), sideRound), outerR(next), sideShape, 0f, if (joined) 1f else nextSq, nextInt) {
                    haptic(HapticFeedbackType.ContextClick); act.next()
                }

                // ---------- Up next / Lyrics page
                }
                if (p > 0.55f) Panel(g, colors, ui, song, state, clamp01((p - 0.55f) / 0.45f), scope, collapse, lyrics, ::dp)
            }
        }
    }
}

/**
 * The full player's moving background: four soft blobs of the album's colours over the base colour, drifting in slow
 * loops ([phase] advances only while playing). Radial gradients are soft by nature, so no blur is needed and it works
 * on every Android version. [fade] brings it in as the player opens.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMovingBackground(phase: Float, c: CoverColors, fade: Float) {
    val w = size.width; val h = size.height
    // clearly visible but soft: the song's strong colour, a lighter and a deeper shade of the background; text on top
    // keeps its contrast because each blob stays partly see-through
    val blobs = listOf(
        Triple(c.accent, floatArrayOf(0.28f, 0.22f, 1.0f), 0.42f),
        Triple(lerp(c.full, Color.White, 0.55f), floatArrayOf(0.80f, 0.42f, 1.3f), 0.7f),
        Triple(lerp(c.accent, c.full, 0.4f), floatArrayOf(0.30f, 0.74f, 0.8f), 0.5f),
        Triple(lerp(c.full, c.onFull, 0.22f), floatArrayOf(0.74f, 0.88f, 1.1f), 0.45f),
    )
    blobs.forEachIndexed { i, (col, p, a) ->
        val cx = w * (p[0] + 0.42f * kotlin.math.sin(phase * p[2] + i * 2f))
        val cy = h * (p[1] + 0.28f * kotlin.math.cos(phase * p[2] * 0.8f + i))
        val r = w * (0.62f + 0.12f * kotlin.math.sin(phase * 0.7f + i))
        drawRect(androidx.compose.ui.graphics.Brush.radialGradient(listOf(col.copy(alpha = a * fade), col.copy(alpha = 0f)),
            center = androidx.compose.ui.geometry.Offset(cx, cy), radius = r))
    }
}

/** Lets the panel's bottom strip pass a downward swipe on to "close the player". */
class PlayerDrag(val onStart: () -> Unit, val onDelta: (Float) -> Unit, val onStop: (Float) -> Unit)

/** Where a vertical drag started and where the finger has taken it (updated at once, not after a frame). */
internal class DragTrack { var start = 0f; var pos = 0f; var job: kotlinx.coroutines.Job? = null; var active by mutableStateOf(false) }

/** "Artist · Album" with the artist first; missing parts are left out (no stray separators). */
fun artistLine(song: Song, artistColor: Color, albumColor: Color, showAlbum: Boolean): androidx.compose.ui.text.AnnotatedString {
    val artist = song.artist.takeIf { it.isNotBlank() && it != com.sushant.tarang.data.UNKNOWN_ARTIST }
    val album = song.album.takeIf { it.isNotBlank() && it != com.sushant.tarang.data.UNKNOWN_ALBUM }
    return androidx.compose.ui.text.buildAnnotatedString {
        when {
            artist != null -> {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = artistColor)); append(artist); pop()
                if (showAlbum && album != null) { pushStyle(androidx.compose.ui.text.SpanStyle(color = albumColor)); append(" · $album"); pop() }
            }
            album != null -> { pushStyle(androidx.compose.ui.text.SpanStyle(color = artistColor)); append(album); pop() }
            else -> { pushStyle(androidx.compose.ui.text.SpanStyle(color = artistColor)); append(com.sushant.tarang.data.UNKNOWN_ARTIST); pop() }
        }
    }
}

/**
 * Mini player only: sideways swipe changes the song. The cover follows the finger; past a quarter of the width (or a flick)
 * it slides out, the song changes and the new cover slides in. [change] gets -1 for next, +1 for previous.
 */
private fun Modifier.songSwipe(x: Animatable<Float, AnimationVector1D>, width: Float, scope: kotlinx.coroutines.CoroutineScope,
                               onChange: suspend (Int, Float) -> Boolean): Modifier = this.pointerInput(width) {
    val tracker = VelocityTracker()
    detectHorizontalDragGestures(
        onDragStart = { tracker.resetTracking() },
        onDragEnd = {
            val v = tracker.calculateVelocity().x
            val dx = x.value
            val goNext = dx < -width * 0.25f || v < -1000f
            val goPrev = dx > width * 0.25f || v > 1000f
            scope.launch {
                if (goNext || goPrev) {
                    val dir = if (goNext) -1 else 1
                    // the song changes and the same push as an automatic change carries on from where the finger let go
                    if (onChange(dir, (abs(dx) / width).coerceIn(0f, 1f))) x.snapTo(0f)
                    else x.animateTo(0f, snapSpec())
                } else x.animateTo(0f, snapSpec())
            }
        },
        onDragCancel = { scope.launch { x.animateTo(0f, snapSpec()) } },
    ) { change, d ->
        change.consume()
        tracker.addPosition(change.uptimeMillis, change.position)
        scope.launch { x.snapTo(x.value + d) }
    }
}

/** The cover window used by the carousel: a rounded rectangle from [l] to [r] across the page. */
private class WindowShape(private val l: Float, private val r: Float, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val right = max(l, r)
        val rad = min(radius, (right - l) / 2f).coerceAtLeast(0f)
        return Outline.Rounded(RoundRect(l, 0f, right, size.height, CornerRadius(rad)))
    }
}

/**
 * Full-player cover carousel. Swiping squeezes the old cover out (its rounded window closes towards the edge while the
 * picture moves only a little) and opens the next one from the other side. Settles with a quick, no-bounce snap.
 * One Peek (setting): the next cover shows as a narrow strip at the edge instead.
 */
@Composable
private fun CoverCarousel(pager: PagerState, queue: List<Long>, g: Geometry, peek: Boolean, dp: (Float) -> Float, breath: Float = 1f, visible: Boolean = true) {
    val vm = LocalVm.current
    val lib by vm.library.collectAsState()
    val d = LocalDensity.current
    val cs = g.coverFull.width
    val coverX = g.coverFull.left
    val radius = min(dp(32f), cs * 0.1f)   // same corner look as portrait at any cover size (landscape covers are small)
    val gap = dp(6f)
    val spacing = if (peek) dp(12f) else coverX * 2f
    HorizontalPager(
        state = pager,
        modifier = Modifier.offset { IntOffset(0, g.coverFull.top.roundToInt()) }.width(with(d) { g.paneW.toDp() }).height(with(d) { cs.toDp() })
            .graphicsLayer { alpha = if (visible) 1f else 0f }.then(if (visible) Modifier.testTag("cover_carousel") else Modifier),
        userScrollEnabled = visible,
        contentPadding = PaddingValues(horizontal = with(d) { coverX.toDp() }),
        pageSpacing = with(d) { spacing.toDp() },
        beyondViewportPageCount = 1,
        flingBehavior = PagerDefaults.flingBehavior(state = pager, snapAnimationSpec = snapSpec()),
        key = { i -> "$i-${queue.getOrNull(i)}" },
    ) { page ->
        val s = queue.getOrNull(page)?.let { lib.byId[it] }
        Box(
            Modifier.size(with(d) { cs.toDp() }).graphicsLayer {
                if (!peek) {
                    val o = ((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                    // the picture moves only 30% as far as the page: it gets squeezed instead of sliding away
                    translationX = o * (cs + spacing) - 0.3f * o * cs
                    val l: Float; val r: Float
                    if (o >= 0f) { l = 0.3f * o * cs; r = cs - 0.7f * o * cs - (if (o > 0f) gap / 2 else 0f) }
                    else { val u = -o; l = 0.7f * u * cs + gap / 2; r = cs - 0.3f * u * cs }
                    clip = true; shape = WindowShape(l, r, radius)
                } else {
                    // One peek: the playing cover stays a full square in the centre; the next cover shows as a thin slice
                    // at the right edge. The previous one stays hidden (it fades in only while you swipe back to it).
                    val pos = (page - pager.currentPage) - pager.currentPageOffsetFraction
                    alpha = (1f + pos).coerceIn(0f, 1f)
                    clip = true; shape = RoundedCornerShape(radius)
                }
                // breathing: shrinks to 88% with a softer shadow when paused (springs back with a slight bounce)
                val b = 0.88f + 0.12f * breath
                scaleX = b; scaleY = b
                shadowElevation = dp(1f + 2f * breath.coerceIn(0f, 1f))     // a thin lift: 3 dp playing, 1 dp paused
            }.semantics { contentDescription = "Album cover of ${s?.title ?: "song"}" }.then(if (visible) Modifier.testTag(if (page == pager.currentPage) "player_cover" else "cover_$page") else Modifier)
        ) { Cover(s, with(d) { cs.toDp() }, RectangleShape) }
    }
}

/**
 * One transport button. With no [shape]: a rounded rectangle with [leftR]/[rightR] corners (mini player, bar);
 * otherwise that cookie [shape], which can [turn] while the icon stays upright. Pressing squishes it
 * ([squish] < 1) and it springs back.
 */
@Composable
private fun CookieBtn(r: Rect, bg: Color, fg: Color, icon: androidx.compose.ui.graphics.vector.ImageVector?, desc: String, iconSize: Float, tag: String,
                      leftR: Float, rightR: Float, shape: Shape?, turn: Float, squish: Float,
                      interaction: MutableInteractionSource, glyph: (@Composable (Dp) -> Unit)? = null, onClick: () -> Unit) {
    val d = LocalDensity.current
    val roundShape = with(d) { RoundedCornerShape(leftR.toDp(), rightR.toDp(), rightR.toDp(), leftR.toDp()) }
    val useCookie = shape != null
    Box(
        Modifier.offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
            .size(with(d) { r.width.toDp() }, with(d) { r.height.toDp() })
            .graphicsLayer { scaleX = squish; scaleY = squish }
            // no press shade at all (it would show around the cookie): the squish / stretch is the feedback
            .clip(if (shape != null) CircleShape else roundShape)      // a turning cookie stays inside its circle
            .clickable(interactionSource = interaction, indication = null, onClickLabel = desc, onClick = onClick)
            .semantics { contentDescription = desc }.testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { if (useCookie) rotationZ = turn }
            .clip(shape ?: roundShape).background(bg)
            .then(if (useCookie) Modifier.testTag("${tag}_cookie") else Modifier))
        if (glyph != null) glyph(iconSize.dp) else if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(iconSize.dp))
    }
}

/** This geometry with the mini player's pieces moved [f] of the way to [o]'s (everything else stays). */
private fun Geometry.withMini(o: Geometry, f: Float) = Geometry(
    lerpR(mini, o.mini, f), full, lerpR(coverMini, o.coverMini, f), coverFull, coverBar,
    lerpR(titleMini, o.titleMini, f), titleFull, titleBar,
    lerpR(prevMini, o.prevMini, f), prevFull, prevBar, lerpR(playMini, o.playMini, f), playFull, playBar,
    lerpR(nextMini, o.nextMini, f), nextFull, nextBar,
    bar, topY, seekY, controlsY, toolbarY, lyricY, shuffle, repeat, heart, paneW, twoPane, peekH, fullK, bottomInset,
)

private fun geometry(W: Float, H: Float, statusTop: Float, navBottom: Float, navVisible: Boolean, wide: Boolean, dp: (Float) -> Float): Geometry {
    val miniW = min(W - dp(32f), dp(580f))
    val miniX = (W - miniW) / 2f
    val miniBottomGap = if (navVisible) navBottom + dp(4f) + dp(68f) + dp(4f) else navBottom + dp(14f)
    val miniY = H - miniBottomGap - dp(68f)
    val mini = Rect(miniX, miniY, miniX + miniW, miniY + dp(68f))
    val full = Rect(0f, 0f, W, H)
    val twoPane = W > H || W >= dp(840f)
    val paneW = if (twoPane) W * 0.5f else W
    val peekH = if (twoPane) 0f else dp(64f) + navBottom
    // full layout, top to bottom: top bar · cover · title · seek · controls · toolbar · lyric line · (strip)
    val fixed0 = dp(56f) + dp(8f) + dp(20f) + dp(60f) + dp(12f) + dp(52f) + dp(88f) + dp(22f) + dp(64f) + dp(8f) + dp(32f) + dp(8f)
    // landscape on a phone (short screen): the same pieces as portrait (no live lyric line, Lyrics is a tab beside it),
    // all shrunk together so everything fits above the gesture bar with a cover of at least 88 dp at that scale
    val usable = H - statusTop - navBottom - dp(8f)
    val k = if (twoPane) min(1f, usable / (fixed0 - dp(40f) + dp(88f))) else 1f
    fun s(v: Float) = dp(v) * k
    val fixed = if (twoPane) (fixed0 - dp(40f)) * k else fixed0
    val avail = if (twoPane) usable - fixed else H - statusTop - fixed - peekH
    val coverSize = if (twoPane) min(paneW - s(72f), avail).coerceIn(s(88f), s(440f)) else min(paneW - dp(72f), avail).coerceIn(dp(120f), dp(440f))
    val coverX = (paneW - coverSize) / 2f
    val contentH = fixed + coverSize
    val topY = if (twoPane) statusTop + max(0f, (H - statusTop - navBottom - contentH) / 2f) else statusTop
    val coverY = topY + s(56f) + s(8f)
    val titleY = coverY + coverSize + s(20f)
    val seekY = titleY + s(60f) + s(12f)
    val controlsY = seekY + s(52f)
    val toolbarY = controlsY + s(88f) + s(22f)
    val lyricY = toolbarY + s(64f) + s(8f)
    // controls row: shuffle · [prev | PLAY | next] · repeat
    // ⏮ ⏯ ⏭ in the middle (M3 Expressive cookies)
    val margin = s(18f); val toggle = s(48f); val tgap = s(10f)
    val avail2 = min(paneW - 2 * margin - 2 * toggle - 2 * tgap, s(420f))
    // cookies: big square play in the middle, smaller squares either side
    val playS = min(s(88f), avail2 * 0.42f)
    val sideS = min(s(64f), (avail2 - playS - 2 * s(12f)) / 2f)
    val cy = controlsY + s(44f)
    val playFull = Rect(paneW / 2f - playS / 2f, cy - playS / 2f, paneW / 2f + playS / 2f, cy + playS / 2f)
    val prevFull = Rect(playFull.left - s(12f) - sideS, cy - sideS / 2f, playFull.left - s(12f), cy + sideS / 2f)
    val nextFull = Rect(playFull.right + s(12f), cy - sideS / 2f, playFull.right + s(12f) + sideS, cy + sideS / 2f)
    val toggleY = controlsY + s(20f)
    val shuffle = Rect(margin, toggleY, margin + toggle, toggleY + toggle)
    val repeat = Rect(paneW - margin - toggle, toggleY, paneW - margin, toggleY + toggle)
    val heart = Rect(paneW - s(24f) - s(48f), titleY + s(6f), paneW - s(24f), titleY + s(54f))
    // mini layout (68 dp, the same height as the bottom bar): round cover 52, title, then ⏮ 40 | ⏯ 56 | ⏭ 40 as one
    // connected group, 48 dp tall with 4 dp gaps (the same design as the bar at the top)
    val right = mini.right - dp(12f)
    val nextMini = Rect(right - dp(40f), mini.top + dp(10f), right, mini.top + dp(58f))
    val playMini = Rect(nextMini.left - dp(4f) - dp(56f), mini.top + dp(10f), nextMini.left - dp(4f), mini.top + dp(58f))
    val prevMini = Rect(playMini.left - dp(4f) - dp(40f), mini.top + dp(10f), playMini.left - dp(4f), mini.top + dp(58f))
    val coverMini = Rect(mini.left + dp(8f), mini.top + dp(8f), mini.left + dp(60f), mini.top + dp(60f))
    val titleMini = Rect(mini.left + dp(74f), mini.top + dp(11f), prevMini.left - dp(8f), mini.top + dp(57f))
    // the bar at the top while Up next / Lyrics is open IS the mini player, moved up: every piece keeps its size and place
    val barUp = topY + dp(8f) - mini.top
    fun up(r: Rect) = r.translate(0f, barUp)
    return Geometry(
        mini, full,
        coverMini,
        Rect(coverX, coverY, coverX + coverSize, coverY + coverSize),
        up(coverMini),
        titleMini,
        Rect(s(24f), titleY, paneW - s(24f) - s(60f), titleY + s(60f)),
        up(titleMini),
        prevMini, prevFull, up(prevMini), playMini, playFull, up(playMini), nextMini, nextFull, up(nextMini),
        up(mini), topY, seekY, controlsY, toolbarY, lyricY, shuffle, repeat, heart, paneW, twoPane, peekH, k, navBottom,
    )
}

@Composable
private fun animateCoverColors(t: CoverColors): CoverColors {
    val spec = tween<Color>(450)
    @Composable fun a(c: Color) = animateColorAsState(c, spec, label = "cc").value
    return CoverColors(a(t.full), a(t.onFull), a(t.accent), a(t.onAccent), a(t.chip), a(t.onChip), a(t.mini), a(t.miniFill), a(t.onMini),
        a(t.onMiniVariant), a(t.panel), a(t.onPanel), a(t.onPanelVariant), a(t.outline))
}

/** Top bar, heart, wavy seek bar, shuffle/repeat, the Sleep · Lyrics · Playlist toolbar and the live lyric line. */
@Composable
private fun FullChrome(
    g: Geometry, c: CoverColors, ui: PlayerUi, song: Song, liked: Boolean, sleepActive: Boolean, lyrics: Lyrics?,
    alpha: Float, state: SheetState, scope: kotlinx.coroutines.CoroutineScope, onOpenMenu: () -> Unit, onSleep: () -> Unit, onPlaylist: () -> Unit,
    haptic: (HapticFeedbackType) -> Unit,
    sleepEndsAt: Long = 0L, sleepSongs: Int = 0,
) {
    val act = LocalPlayerActions.current
    val d = LocalDensity.current
    val paneW = with(d) { g.paneW.toDp() }
    fun Rect.pos() = Modifier.offset { IntOffset(left.roundToInt(), top.roundToInt()) }.size(with(d) { width.toDp() }, with(d) { height.toDp() })
    Box(Modifier.fillMaxSize().alpha(alpha)) {
        // top bar: round ⌄ · "Now playing" · round ⋮
        Row(Modifier.offset { IntOffset(0, g.topY.roundToInt()) }.width(paneW).height(56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.Rounded.KeyboardArrowDown, "Minimise player", c.chip, c.onFull, 44.dp, "collapse") {
                scope.launch { state.progress.animateTo(0f, snapSpec()) }
            }
            Text("Now playing", style = RoundTitle, fontSize = 17.sp, color = c.onFull, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).testTag("now_playing"))
            RoundIcon(Icons.Rounded.MoreVert, "More options", c.chip, c.onFull, 44.dp, "player_menu", onClick = onOpenMenu)
        }
        // heart: round, just fills in
        Box(g.heart.pos(), contentAlignment = Alignment.Center) {
            RoundIcon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Unlike" else "Like", c.chip, c.accent, 48.dp, "like") {
                haptic(if (liked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn); act.like(song.id)
            }
        }
        // thick wavy seek bar + times
        Column(Modifier.offset { IntOffset(0, g.seekY.roundToInt()) }.width(paneW).padding(horizontal = 20.dp)) {
            WavySeekBar(ui.positionMs, ui.durationMs, ui.isPlaying, c.accent, c.onFull.copy(alpha = 0.22f), onSeek = { act.seekTo(it) },
                modifier = Modifier.fillMaxWidth().height(30.dp).testTag("seek"))
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                Text(formatDuration(ui.positionMs), color = c.onFull, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(formatDuration(ui.durationMs), color = c.onFull, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        // shuffle & repeat: round; filled when on, outline when off; repeat-one shows a "1"
        Box(g.shuffle.pos()) {
            ToggleCircle(Icons.Rounded.Shuffle, ui.shuffle, if (ui.shuffle) "Shuffle on" else "Shuffle off", c, "shuffle") {
                haptic(if (ui.shuffle) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                act.toggleShuffle()
            }
        }
        Box(g.repeat.pos()) {
            val one = ui.repeat == Player.REPEAT_MODE_ONE
            ToggleCircle(if (one) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, ui.repeat != Player.REPEAT_MODE_OFF,
                when (ui.repeat) { Player.REPEAT_MODE_ONE -> "Repeat this song"; Player.REPEAT_MODE_ALL -> "Repeat all"; else -> "Repeat off" }, c, "repeat") {
                haptic(HapticFeedbackType.ToggleOn)
                act.cycleRepeat()
            }
        }
        // Sleep · Lyrics · Playlist as a connected pill group; while a sleep timer runs, Sleep is filled and counts down
        val minutesLeft by produceState(0, sleepEndsAt) {
            while (true) {
                value = ((sleepEndsAt - System.currentTimeMillis() + 59_999L) / 60_000L).toInt().coerceAtLeast(0)
                kotlinx.coroutines.delay(1_000L)
            }
        }
        val sleepLabel = when {
            sleepSongs == 1 -> "Last song"
            sleepSongs > 1 -> "$sleepSongs songs"
            sleepActive && minutesLeft > 0 -> "$minutesLeft min"
            else -> "Sleep"
        }
        Box(Modifier.offset { IntOffset(0, g.toolbarY.roundToInt()) }.width(paneW).height(64.dp), contentAlignment = Alignment.Center) {
            com.sushant.tarang.ui.components.FixedFontScale {
                Row(Modifier.padding(horizontal = 16.dp).height(52.dp).testTag("player_toolbar"), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    ToolItem(Icons.Rounded.Bedtime, sleepLabel, sleepActive, c, "extra_sleep", 0,
                        if (sleepSongs == 1) "Sleep timer on, last song" else if (sleepActive) "Sleep timer on, $sleepLabel left" else "Sleep timer", onSleep)
                    // landscape / tablet: Lyrics is already a tab in the panel beside the controls, so no second Lyrics here
                    // (and the portrait slide-up would fade the controls out)
                    if (!g.twoPane) ToolItem(Icons.Rounded.Lyrics, "Lyrics", false, c, "extra_lyrics", 1, "Lyrics") {
                        state.tab = 1; scope.launch { state.panel.animateTo(1f, snapSpec()) }
                    }
                    ToolItem(Icons.AutoMirrored.Rounded.PlaylistAdd, "Playlist", false, c, "extra_playlist", 2, "Add to playlist", onPlaylist)
                }
            }
        }
        // live lyric line: one line, synced, not tappable (the Lyrics button opens the lyrics)
        if (!g.twoPane) LiveLyricLine(lyrics, ui.positionMs, c, Modifier.offset { IntOffset(0, g.lyricY.roundToInt()) }.width(paneW).height(32.dp).padding(horizontal = 24.dp))
    }
}

/** The current lyric line: always one row (text shrinks a little to fit), very long lines scroll sideways, ♪ in gaps. */
@Composable
private fun LiveLyricLine(lyrics: Lyrics?, posMs: Long, c: CoverColors, modifier: Modifier) {
    if (lyrics == null || !lyrics.synced) return
    val i = lyrics.indexAt(posMs)
    val text = (if (i >= 0) lyrics.lines[i].text.trim() else "").ifEmpty { "♪" }
    AnimatedContent(text, modifier.testTag("live_lyric"), transitionSpec = {
        (slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(220)) { -it / 2 } + fadeOut(tween(160)))
    }, label = "lyricLine") { line ->
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val measurer = rememberTextMeasurer()
            val maxPx = constraints.maxWidth
            val base = RoundTitle.copy(color = c.onFull, fontWeight = FontWeight.ExtraBold)
            // the biggest size from 20 sp down to 14 sp that keeps the line in one row
            val size = remember(line, maxPx) {
                var s = 20f
                while (s > 14f && measurer.measure(line, base.copy(fontSize = s.sp), maxLines = 1, softWrap = false).size.width > maxPx) s -= 0.5f
                s
            }
            val fits = remember(line, maxPx, size) { measurer.measure(line, base.copy(fontSize = size.sp), maxLines = 1, softWrap = false).size.width <= maxPx }
            Text(line, style = base.copy(fontSize = size.sp), maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                modifier = if (fits) Modifier else Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 600))
        }
    }
}

/** One part of the connected Sleep · Lyrics · Playlist group: outer ends fully round, inner corners small; a filled part rounds out fully. */
@Composable
private fun ToolItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, c: CoverColors, tag: String, pos: Int,
                     desc: String, onClick: () -> Unit) {
    val roundness by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "tool")
    val inner = 8.dp + (26.dp - 8.dp) * roundness
    val l = if (pos == 0) 26.dp else inner; val r = if (pos == 2) 26.dp else inner
    Row(Modifier.fillMaxHeight().clip(RoundedCornerShape(l, r, r, l)).background(if (on) c.accent else lerp(c.full, c.chip, 0.85f))
        .clickable(onClickLabel = desc, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = desc; selected = on }
        .padding(horizontal = 16.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (on) c.onAccent else c.onFull, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (on) c.onAccent else c.onFull, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            maxLines = 1, modifier = Modifier.testTag("${tag}_label"))
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, bg: Color, fg: Color, size: Dp, tag: String, onClick: () -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).background(bg).clickable(onClickLabel = desc, onClick = onClick).semantics { contentDescription = desc }.testTag(tag),
        contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg, modifier = Modifier.size(size * 0.52f)) }
}

@Composable
private fun ToggleCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, desc: String, c: CoverColors, tag: String, onClick: () -> Unit) {
    val bgc by animateColorAsState(if (on) c.accent else Color.Transparent, tween(180), label = "tg")
    val fg by animateColorAsState(if (on) c.onAccent else c.onFull, tween(180), label = "tf")
    val border by animateDpAsState(if (on) 0.dp else 1.5.dp, tween(180), label = "tb")
    Box(Modifier.fillMaxSize().clip(CircleShape).background(bgc).border(border, c.onFull.copy(alpha = 0.35f), CircleShape)
        .clickable(onClickLabel = desc, onClick = onClick).semantics { contentDescription = desc }.testTag(tag), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(24.dp))
    }
}
