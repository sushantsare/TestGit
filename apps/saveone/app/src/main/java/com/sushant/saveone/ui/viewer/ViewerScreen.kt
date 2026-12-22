@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.saveone.ui.viewer

import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.sushant.saveone.R
import com.sushant.saveone.data.Diagnostics
import com.sushant.saveone.data.Formats
import com.sushant.saveone.data.MediaKind
import com.sushant.saveone.ui.MainViewModel
import com.sushant.saveone.ui.Media
import com.sushant.saveone.ui.ViewerSession
import com.sushant.saveone.ui.components.MediaImage
import com.sushant.saveone.ui.components.RepostIcon
import com.sushant.saveone.ui.components.dpToPx
import com.sushant.saveone.ui.components.rememberHaptics
import com.sushant.saveone.ui.components.rememberMorphingShape
import com.sushant.saveone.ui.theme.AppNavTransitions
import com.sushant.saveone.ui.theme.Dimens
import com.sushant.saveone.ui.theme.LocalSaveOne
import com.sushant.saveone.ui.theme.LocalSpacing
import com.sushant.saveone.ui.theme.ViewerCardShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full-screen viewer (Material 3 Expressive): the status sits in a 36dp card over a blurred copy of its colours,
 * with a floating toolbar and a big Save button at the bottom; videos get a wavy progress line and a morphing
 * play/pause button under the card.
 * Smooth swiping: HorizontalPager keeps one page on each side composed (with the grid thumbnail as instant
 * placeholder), one shared TextureView player is attached only to the settled page, and the background only
 * changes once a swipe has settled.
 */
@Composable
fun ViewerScreen(vm: MainViewModel, session: ViewerSession, inPane: Boolean, modifier: Modifier = Modifier) {
    // Saved items can move between Gallery and SaveOne while open: always use their live location
    val savedLive by vm.savedAll.collectAsStateWithLifecycle()
    val byId = remember(savedLive) { savedLive.associateBy { it.id } }
    val items = remember(session.items, byId) { session.items.map { m -> m.saved?.let { s -> byId[s.id]?.let { live -> m.copy(uri = Uri.parse(live.mediaUri), saved = live) } } ?: m } }
    val itemsNow by rememberUpdatedState(items)
    val pager = rememberPagerState(initialPage = session.startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { itemsNow.size }
    val savedKeys by vm.savedKeys.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ex = LocalSaveOne.current
    val sp = LocalSpacing.current
    var zoomed by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<Media?>(null) }
    val focus = remember { FocusRequester() }
    val thumbPx = dpToPx(Dimens.tileRequest)
    val fullPx = (LocalConfiguration.current.screenWidthDp * LocalDensity.current.density * 1.4f).toInt().coerceIn(600, 1800)

    // one player for the whole viewer
    val player = remember { ExoPlayer.Builder(ctx).build().apply { repeatMode = Player.REPEAT_MODE_ONE } }
    var playing by remember { mutableStateOf(true) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var loop by rememberSaveable { mutableStateOf(true) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var firstFrame by remember { mutableStateOf(false) }
    var videoError by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying || player.playWhenReady }
            override fun onRenderedFirstFrame() { firstFrame = true }
            override fun onPlayerError(error: PlaybackException) { videoError = true }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_READY) duration = player.duration.coerceAtLeast(0) }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_PAUSE) player.pause() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(loop) { player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF }
    LaunchedEffect(speed) { player.playbackParameters = PlaybackParameters(speed) }

    // Prepare video only for the page the swipe settled on
    LaunchedEffect(pager.settledPage, items) {
        val m = items.getOrNull(pager.settledPage) ?: return@LaunchedEffect
        firstFrame = false; videoError = false; position = 0; duration = 0
        if (m.kind == MediaKind.VIDEO && m.status?.pending != true) {
            player.setMediaItem(MediaItem.fromUri(m.uri))
            player.prepare()
            player.playWhenReady = true
            playing = true
        } else {
            player.stop(); player.clearMediaItems(); playing = false
        }
    }
    LaunchedEffect(playing, pager.settledPage) {
        while (playing) { position = player.currentPosition; if (player.duration > 0) duration = player.duration; delay(200) }
    }
    // The grid (tablet two-pane) outlines whatever is showing here
    LaunchedEffect(pager.currentPage, items) { items.getOrNull(pager.currentPage)?.let { vm.onViewerPage(it.key) } }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    // Labels and buttons follow the page that is mostly on screen; playback and background follow the settled page
    val current = items.getOrNull(pager.currentPage)
    val settled = items.getOrNull(pager.settledPage)
    val showVideoControls = settled?.kind == MediaKind.VIDEO && settled.status?.pending != true && !videoError

    Box(
        modifier.fillMaxSize().clipToBounds().background(MaterialTheme.colorScheme.scrim)
            .focusRequester(focus).focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionRight -> { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(items.size - 1)) }; true }
                    Key.DirectionLeft -> { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) }; true }
                    Key.Spacebar -> {
                        if (settled?.kind == MediaKind.VIDEO) { if (player.isPlaying) player.pause() else player.play() }
                        true
                    }
                    Key.Escape -> { vm.closeViewer(); true }
                    else -> false
                }
            }
            .testTag("viewer"),
    ) {
        // Blurred background of the settled item (changes only after a swipe settles)
        Crossfade(settled?.key, animationSpec = AppNavTransitions.screenFade(), label = "bg") { key ->
            val m = items.firstOrNull { it.key == key }
            if (m != null && m.status?.pending != true) {
                // Pre-blurred once into a tiny bitmap: no per-frame blur cost while swiping
                MediaImage(m.uri, m.kind, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.2f; scaleY = 1.2f }, sizePx = 40, blurred = true)
            }
        }
        Box(Modifier.fillMaxSize().background(ex.imageScrim.copy(alpha = 0.35f)))

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Top bar: back · date and "1 of 6" · details
            Row(Modifier.fillMaxWidth().heightIn(min = Dimens.viewerTopBar).padding(horizontal = sp.m), verticalAlignment = Alignment.CenterVertically) {
                if (!inPane) GlassButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), Modifier.testTag("viewer_back")) { vm.closeViewer() }
                else Spacer(Modifier.size(Dimens.touchTarget))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(current?.let { whenText(it.time) } ?: "", color = ex.onImage, style = MaterialTheme.typography.titleMedium)
                    val type = stringResource(when {
                        current?.kind != MediaKind.VIDEO -> R.string.photo
                        else -> R.string.video
                    })
                    Text("$type · ${current?.source?.label ?: ""} · ${stringResource(R.string.n_of_m, pager.currentPage + 1, items.size)}",
                        color = ex.onImage.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 1)
                }
                GlassButton(Icons.Rounded.Info, stringResource(R.string.details), Modifier.testTag("viewer_info")) { details = current }
            }

            HorizontalPager(
                pager, Modifier.weight(1f).fillMaxWidth(),
                key = { itemsNow.getOrNull(it)?.key ?: it }, beyondViewportPageCount = 1,
                pageSpacing = sp.m, userScrollEnabled = !zoomed,
            ) { page ->
                val m = itemsNow.getOrNull(page) ?: return@HorizontalPager
                Box(Modifier.fillMaxSize().padding(horizontal = Dimens.viewerSideGap, vertical = sp.s), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.fillMaxSize().widthIn(max = Dimens.maxSheet + sp.xxxl + sp.xxl)
                            .shadow(sp.l + sp.xxs, ViewerCardShape).clip(ViewerCardShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        when {
                            m.status?.pending == true -> Column(Modifier.align(Alignment.Center).padding(sp.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                                LoadingIndicator(Modifier.size(Dimens.thumb))
                                Spacer(Modifier.height(sp.m))
                                Text(stringResource(R.string.viewer_still_saving), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
                            }
                            m.kind == MediaKind.IMAGE -> ZoomableImage(m, fullPx, thumbPx, active = page == pager.settledPage, onZoom = { zoomed = it })
                            else -> {
                                MediaImage(m.uri, m.kind, Modifier.fillMaxSize(), sizePx = fullPx, contentScale = ContentScale.Fit, placeholderSizePx = thumbPx)
                                if (page == pager.settledPage && !videoError) {
                                    AndroidView(
                                        factory = { c -> (LayoutInflater.from(c).inflate(R.layout.player_texture, android.widget.FrameLayout(c), false) as PlayerView).also { it.player = player } },
                                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (firstFrame) 1f else 0f },
                                        onRelease = { it.player = null },
                                    )
                                    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { if (player.isPlaying) player.pause() else player.play() }) })
                                    if (!firstFrame) LoadingIndicator(Modifier.align(Alignment.Center).size(Dimens.thumb), color = ex.onImage)
                                }
                                if (page == pager.settledPage && videoError) {
                                    Text(stringResource(R.string.video_error), color = ex.onImage, textAlign = TextAlign.Center,
                                        modifier = Modifier.align(Alignment.Center).padding(sp.xl).background(ex.imageScrim, MaterialTheme.shapes.large).padding(sp.l))
                                }
                            }
                        }
                    }
                }
            }

            // Video: wavy progress, mute · morphing play/pause · loop · speed
            if (showVideoControls) VideoControls(
                position, duration, playing, muted, loop, speed,
                onSeek = { player.seekTo(it); position = it },
                onPlayPause = { if (player.isPlaying) { player.pause(); playing = false } else { player.play(); playing = true } },
                onMute = { muted = !muted }, onLoop = { loop = !loop },
                onSpeed = { speed = when (speed) { 1f -> 1.5f; 1.5f -> 2f; 2f -> 0.5f; else -> 1f } },
            )

            // Page dots (the current one stretches into a pill)
            Box(Modifier.fillMaxWidth().height(sp.xl), contentAlignment = Alignment.Center) {
                if (items.size in 2..15) Row(horizontalArrangement = Arrangement.spacedBy(sp.xs + sp.xxs), verticalAlignment = Alignment.CenterVertically) {
                    items.indices.forEach { i ->
                        val w by animateDpAsState(if (i == pager.currentPage) Dimens.dotActive else Dimens.dot, label = "dot")
                        Box(Modifier.size(width = w, height = Dimens.dot).clip(CircleShape).background(ex.onImage.copy(alpha = if (i == pager.currentPage) 1f else 0.5f)))
                    }
                }
            }

            // Floating toolbar + big action
            if (current != null) Row(
                Modifier.fillMaxWidth().padding(start = sp.l, end = sp.l, top = sp.s, bottom = sp.l),
                horizontalArrangement = Arrangement.spacedBy(sp.m, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (session.fromSaved) {
                    GlassToolbar {
                        ToolIcon(Icons.Rounded.Share, stringResource(R.string.share)) { vm.share(listOf(current)) }
                        ToolIcon(RepostIcon, stringResource(R.string.repost), Modifier.testTag("viewer_repost")) { vm.share(listOf(current), repostTo = current.source.pkg ?: "com.whatsapp") }
                        ToolIcon(Icons.Rounded.Delete, stringResource(R.string.delete), Modifier.testTag("viewer_delete")) {
                            current.saved?.let { s -> vm.viewerRemoved(current.key); vm.delete(listOf(s.id)) }
                        }
                    }
                    val vis = current.saved?.visible == true
                    BigAction(
                        text = stringResource(if (vis) R.string.viewer_in_gallery else R.string.viewer_only_here),
                        icon = if (vis) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        filled = vis, modifier = Modifier.testTag("viewer_eye"),
                        stateText = stringResource(if (vis) R.string.cd_eye_hide else R.string.cd_eye_show),
                    ) { current.saved?.let { s -> vm.setVisible(listOf(s.id), !s.visible) } }
                } else {
                    GlassToolbar {
                        ToolIcon(Icons.Rounded.Share, stringResource(R.string.share)) { vm.share(listOf(current)) }
                        ToolIcon(RepostIcon, stringResource(R.string.repost), Modifier.testTag("viewer_repost")) { vm.share(listOf(current), repostTo = current.source.pkg ?: "com.whatsapp") }
                        ToolIcon(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.open_whatsapp)) { vm.openWhatsApp() }
                    }
                    val isSaved = current.status?.matchKey?.let { it in savedKeys } == true
                    val isSaving = current.key in saving
                    val pending = current.status?.pending == true
                    BigAction(
                        text = stringResource(if (isSaved) R.string.saved_check else R.string.save_to_gallery),
                        icon = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Download,
                        filled = false, done = isSaved, busy = isSaving, enabled = !pending,
                        modifier = Modifier.testTag("viewer_save"),
                    ) { if (!isSaved) vm.save(current) }
                }
            }
            if (session.fromSaved && current?.saved != null) Text(
                stringResource(if (current.saved.visible) R.string.viewer_visible_hint else R.string.viewer_hidden_hint),
                color = ex.onImage.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = sp.m),
            )
        }
    }

    details?.let { m ->
        AlertDialog(
            onDismissRequest = { details = null },
            confirmButton = { TextButton(onClick = { details = null }) { Text(stringResource(R.string.done)) } },
            title = { Text(stringResource(R.string.details)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(sp.xs + sp.xxs)) {
                    Text(stringResource(if (m.kind == MediaKind.VIDEO) R.string.video else R.string.photo) + (if (m.kind == MediaKind.VIDEO && duration > 0 && m.key == current?.key) " · " + Formats.duration(duration) else ""))
                    Text(stringResource(R.string.from_source, m.source.label))
                    Text(Diagnostics.fmt(m.time))
                    Text(sizeText(m.sizeBytes))
                    if (m.status?.kept == true) Text(stringResource(R.string.details_kept))
                    m.saved?.let { Text(stringResource(R.string.saved_on, Diagnostics.fmt(it.savedAt))) }
                }
            },
        )
    }
}

private fun sizeText(b: Long): String = when {
    b >= 1024 * 1024 -> "%.1f MB".format(b / 1024f / 1024f)
    b >= 1024 -> "%d KB".format(b / 1024)
    else -> "$b B"
}

@Composable
private fun whenText(t: Long): String {
    val time = java.text.SimpleDateFormat("h:mm a", java.util.Locale.ENGLISH).format(java.util.Date(t))
    return when (Formats.dayGroup(t)) {
        Formats.DayGroup.TODAY -> "${stringResource(R.string.today)}, $time"
        Formats.DayGroup.YESTERDAY -> "${stringResource(R.string.yesterday)}, $time"
        Formats.DayGroup.EARLIER -> java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.ENGLISH).format(java.util.Date(t))
    }
}

/** Pinch / double-tap zoom that lets single-finger swipes pass through to the pager while not zoomed. */
@Composable
private fun ZoomableImage(m: Media, fullPx: Int, thumbPx: Int, active: Boolean, onZoom: (Boolean) -> Unit) {
    val photoDesc = stringResource(R.string.cd_photo)
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(active) { if (!active) { scale = 1f; offset = Offset.Zero } }
    LaunchedEffect(scale > 1.01f, active) { if (active) onZoom(scale > 1.01f) }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { p ->
                    if (scale > 1.01f) { scale = 1f; offset = Offset.Zero }
                    else { scale = 2.5f; offset = Offset((size.width / 2f - p.x) * 1.5f, (size.height / 2f - p.y) * 1.5f) }
                })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val multi = event.changes.count { it.pressed } > 1
                        if (multi || scale > 1.01f) {
                            val z = event.calculateZoom(); val pan = event.calculatePan()
                            val ns = (scale * z).coerceIn(1f, 5f)
                            val maxX = size.width * (ns - 1) / 2f; val maxY = size.height * (ns - 1) / 2f
                            offset = if (ns <= 1.01f) Offset.Zero else Offset((offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY))
                            scale = ns
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .semantics { contentDescription = photoDesc },
    ) {
        MediaImage(
            m.uri, m.kind,
            Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
            sizePx = fullPx, contentScale = ContentScale.Fit, placeholderSizePx = thumbPx,
        )
    }
}

@Composable
private fun VideoControls(
    position: Long, duration: Long, playing: Boolean, muted: Boolean, loop: Boolean, speed: Float,
    onSeek: (Long) -> Unit, onPlayPause: () -> Unit, onMute: () -> Unit, onLoop: () -> Unit, onSpeed: () -> Unit,
) {
    val ex = LocalSaveOne.current
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxWidth().padding(horizontal = sp.xl, vertical = sp.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WavySeekBar(
                fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                playing = playing, onSeek = { f -> if (duration > 0) onSeek((f * duration).toLong()) },
                modifier = Modifier.weight(1f).testTag("seek"),
            )
            Spacer(Modifier.width(sp.s))
            Text("${Formats.duration(position)} / ${Formats.duration(duration)}", color = ex.onImage, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
        }
        Row(Modifier.fillMaxWidth().padding(top = sp.xs), horizontalArrangement = Arrangement.spacedBy(sp.l + sp.xs, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            GlassButton(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, stringResource(if (muted) R.string.unmute else R.string.mute)) { onMute() }
            val shape = rememberMorphingShape(if (playing) MaterialShapes.Cookie12Sided else MaterialShapes.Circle)
            Box(
                Modifier.size(Dimens.viewerControls).clip(shape).background(ex.onImage)
                    .clickable(role = Role.Button) { haptics.tick(); onPlayPause() }.testTag("play_pause"),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(playing, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "pp") { p ->
                    Icon(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (p) R.string.pause else R.string.play),
                        tint = ex.videoControl, modifier = Modifier.size(Dimens.iconLarge))
                }
            }
            GlassButton(
                if (loop) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, stringResource(if (loop) R.string.loop_on else R.string.loop_off),
                active = loop, modifier = Modifier.testTag("loop"),
            ) { onLoop() }
            val label = if (speed % 1f == 0f) "${speed.toInt()}×" else "$speed×"
            val speedDesc = stringResource(R.string.cd_speed, label)
            Box(
                Modifier.heightIn(min = Dimens.touchTarget).widthIn(min = Dimens.touchTarget).clip(CircleShape).background(ex.glassOnImage)
                    .clickable(role = Role.Button, onClick = onSpeed).semantics { contentDescription = speedDesc },
                contentAlignment = Alignment.Center,
            ) { Text(label, color = ex.onImage, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = sp.m)) }
        }
    }
}

/** Expressive wavy progress line you can tap or drag to seek. The wave moves while the video plays. */
@Composable
private fun WavySeekBar(fraction: Float, playing: Boolean, onSeek: (Float) -> Unit, modifier: Modifier = Modifier) {
    val ex = LocalSaveOne.current
    val density = LocalDensity.current
    val stroke = with(density) { Dimens.waveStroke.toPx() }
    val amp = with(density) { Dimens.waveAmplitude.toPx() }
    val wl = with(density) { Dimens.waveLength.toPx() }
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) { while (playing) { phase += 0.35f; delay(32) } }
    val desc = stringResource(R.string.cd_seek)
    Canvas(
        modifier.height(Dimens.touchTarget)
            .semantics {
                contentDescription = desc
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                stateDescription = "${(fraction * 100).toInt()}%"
                setProgress { v -> onSeek(v.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) { detectTapGestures { p -> onSeek((p.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> onSeek((change.position.x / size.width).coerceIn(0f, 1f)) } },
    ) {
        val cy = size.height / 2f
        val end = size.width * fraction
        val path = Path().apply {
            moveTo(0f, cy)
            var x = 0f
            while (x <= end) { lineTo(x, cy + amp * sin((x / wl) * 2f * PI.toFloat() + phase)); x += 2f }
        }
        drawPath(path, ex.onImage, style = Stroke(width = stroke, cap = StrokeCap.Round))
        val gap = stroke * 2.5f
        if (end + gap < size.width) drawLine(ex.waveTrack, Offset(end + gap, cy), Offset(size.width, cy), strokeWidth = stroke, cap = StrokeCap.Round)
        drawCircle(ex.onImage, radius = stroke * 0.6f, center = Offset(size.width - stroke / 2f, cy))
    }
}

/** Round glass button for the viewer (back, info, mute, loop). */
@Composable
private fun GlassButton(icon: ImageVector, desc: String, modifier: Modifier = Modifier, active: Boolean = false, onClick: () -> Unit) {
    val ex = LocalSaveOne.current
    Box(
        modifier.size(Dimens.touchTarget).clip(CircleShape)
            .background(if (active) ex.activeOnImage else ex.glassOnImage)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (active) stateDescription = "on" },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = ex.onImage) }
}

/** Dark glass floating toolbar holding icon actions. */
@Composable
private fun GlassToolbar(content: @Composable () -> Unit) {
    val ex = LocalSaveOne.current
    val sp = LocalSpacing.current
    Row(
        Modifier.heightIn(min = Dimens.toolbarHeight).clip(CircleShape).background(ex.toolbarOnImage).padding(horizontal = sp.s),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xs),
    ) { content() }
}

@Composable
private fun ToolIcon(icon: ImageVector, desc: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ex = LocalSaveOne.current
    Box(modifier.size(Dimens.toolbarIcon).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = ex.onImage)
    }
}

/** The big action next to the toolbar: Save (white → green Saved), or the Gallery eye on saved items. */
@Composable
private fun BigAction(
    text: String, icon: ImageVector, filled: Boolean, modifier: Modifier = Modifier, done: Boolean = false, busy: Boolean = false,
    enabled: Boolean = true, stateText: String? = null, onClick: () -> Unit,
) {
    val ex = LocalSaveOne.current
    val sp = LocalSpacing.current
    val bg = when { done -> ex.savedOnImage; filled -> ex.activeOnImage; else -> ex.chipOnImage }
    val fg = if (done || filled) ex.onImage else ex.brandOnImage
    Row(
        modifier.heightIn(min = Dimens.toolbarHeight).shadow(sp.s, MaterialTheme.shapes.extraLarge).clip(MaterialTheme.shapes.extraLarge)
            .background(if (enabled) bg else bg.copy(alpha = 0.6f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { if (stateText != null) contentDescription = stateText }
            .padding(start = sp.l + sp.xs, end = sp.xl),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) LoadingIndicator(Modifier.size(Dimens.icon + sp.s), color = fg) else Icon(icon, null, tint = fg)
        Spacer(Modifier.width(sp.s + sp.xxs))
        Text(text, color = fg, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}
