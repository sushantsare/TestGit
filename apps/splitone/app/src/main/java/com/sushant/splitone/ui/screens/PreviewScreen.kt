@file:OptIn(androidx.media3.common.util.UnstableApi::class)
@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.splitone.ui.screens

import android.content.res.Configuration
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.sushant.splitone.R
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.media.SplitPlan
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.LocalNav
import com.sushant.splitone.ui.LocalPoster
import com.sushant.splitone.ui.NEW_SPLIT
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalAppColors
import com.sushant.splitone.ui.theme.LocalSpacing
import java.io.File
import kotlinx.coroutines.delay

/** Plays the parts of a split (swipe or skip between them), or the source video before splitting ([NEW_SPLIT]). */
@Composable
fun PreviewScreen(vm: AppVm, id: Long, startPart: Int) {
    val nav = LocalNav.current
    val source = id == NEW_SPLIT
    val src by vm.pendingSource.collectAsStateWithLifecycle()
    val flow = remember(id) { vm.split(if (source) Long.MIN_VALUE else id) }
    val loaded by flow.collectAsStateWithLifecycle(initialValue = null)
    val s = loaded
    val items: List<MediaItem>? = when {
        source -> src?.let { listOf(MediaItem.fromUri(it.toUri())) }
        s != null -> s.ordered.filter { it.done }.map { MediaItem.fromUri(Uri.fromFile(File(it.path))) }
        else -> null
    }
    if (items == null) {
        Box(Modifier.fillMaxSize().background(LocalAppColors.current.player))
        return
    }
    PlayerUi(items, if (source) 0 else (startPart - 1).coerceAtLeast(0), s, onClose = { nav.popBackStack() })
}

@Composable
private fun PlayerUi(items: List<MediaItem>, startIndex: Int, s: SplitWithParts?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    val post = LocalPoster.current
    var index by rememberSaveable { mutableIntStateOf(startIndex) }
    var positionSaved by rememberSaveable { mutableLongStateOf(0L) }
    val player = remember {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItems(items, index.coerceIn(0, (items.size - 1).coerceAtLeast(0)), positionSaved)
            prepare()
            playWhenReady = true
        }
    }
    var playing by remember { mutableStateOf(true) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var scrub by remember { mutableFloatStateOf(-1f) }
    var error by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(true) }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { index = player.currentMediaItemIndex }
            override fun onPlayerError(e: androidx.media3.common.PlaybackException) { error = true }
        }
        player.addListener(l)
        onDispose {
            positionSaved = player.currentPosition
            player.removeListener(l)
            player.release()
        }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) player.pause() }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    LaunchedEffect(player) {
        while (true) {
            pos = player.currentPosition
            dur = player.duration.coerceAtLeast(0)
            delay(TICK_MS)
        }
    }
    LaunchedEffect(controls, playing, landscape) {
        if (controls && playing && landscape) { delay(HIDE_MS); controls = false }
    }
    val title = if (s != null) stringResource(R.string.part_of, index + 1, items.size) else stringResource(R.string.source_video)

    Box(
        Modifier.fillMaxSize().background(c.player)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { controls = !controls }
            .pointerInput(items.size) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        val threshold = SWIPE_DP * density
                        if (total < -threshold && player.hasNextMediaItem()) player.seekToNextMediaItem()
                        if (total > threshold && player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
                    },
                ) { _, d -> total += d }
            }
            .focusRequester(focus).focusable()
            .onPreviewKeyEvent { e ->
                // keyboard (tablets, Chromebooks): Space plays/pauses, ← → move between parts
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val handled = e.key == Key.Spacebar || e.key == Key.DirectionRight || e.key == Key.DirectionLeft
                when (e.key) {
                    Key.Spacebar -> if (player.isPlaying) player.pause() else player.play()
                    Key.DirectionRight -> player.seekToNextMediaItem()
                    Key.DirectionLeft -> player.seekToPreviousMediaItem()
                }
                handled
            }
            .testTag("player"),
    ) {
        AndroidView(
            factory = { context ->
                val exo = player
                PlayerView(context).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    this.player = exo
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (error) {
            Text(
                stringResource(R.string.play_error), style = MaterialTheme.typography.bodyLarge, color = c.onScrim,
                modifier = Modifier.align(Alignment.Center).padding(sp.xl),
            )
        }
        if (controls || !landscape) {
            Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.scrim, Color.Transparent))).statusBarsPadding().padding(sp.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_player")) { Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = c.onScrim) }
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.onScrim, modifier = Modifier.testTag("player_title"))
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, c.scrim)))
                    .navigationBarsPadding().padding(horizontal = sp.l, vertical = sp.m),
            ) {
                Row(Modifier.fillMaxWidth()) {
                    Text(SplitPlan.clock(pos), style = MaterialTheme.typography.labelMedium, color = c.onScrim, modifier = Modifier.weight(1f))
                    Text(SplitPlan.clock(dur), style = MaterialTheme.typography.labelMedium, color = c.onScrim)
                }
                Slider(
                    value = when {
                        scrub >= 0 -> scrub
                        dur > 0 -> pos.toFloat() / dur
                        else -> 0f
                    },
                    onValueChange = { scrub = it },
                    onValueChangeFinished = { if (dur > 0) player.seekTo((scrub * dur).toLong()); scrub = -1f },
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.scrim),
                    modifier = Modifier.fillMaxWidth().testTag("scrubber"),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { player.seekToPreviousMediaItem() }, enabled = index > 0, modifier = Modifier.testTag("prev_part")) {
                        Icon(Icons.Outlined.SkipPrevious, stringResource(R.string.previous_part), tint = c.onScrim)
                    }
                    IconButton(
                        onClick = { if (player.isPlaying) player.pause() else { if (player.playbackState == Player.STATE_ENDED) player.seekTo(0); player.play() } },
                        modifier = Modifier.size(Dimens.playButton).clip(CircleShape).background(c.scrim).testTag("play_pause"),
                    ) {
                        Icon(
                            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            stringResource(if (playing) R.string.pause else R.string.play), tint = c.onScrim, modifier = Modifier.size(Dimens.playIcon),
                        )
                    }
                    IconButton(onClick = { player.seekToNextMediaItem() }, enabled = index < items.size - 1, modifier = Modifier.testTag("next_part")) {
                        Icon(Icons.Outlined.SkipNext, stringResource(R.string.next_part), tint = c.onScrim)
                    }
                }
                if (s != null) {
                    Spacer(Modifier.height(sp.s))
                    val part = s.ordered.filter { it.done }.getOrNull(index)
                    com.sushant.splitone.ui.components.AccentButton(
                        stringResource(R.string.post_this_part), Icons.AutoMirrored.Outlined.Send, Modifier.fillMaxWidth().testTag("post_this"),
                        enabled = part != null,
                    ) { if (part != null) { player.pause(); post(s, listOf(part), null) } }
                }
            }
        }
    }
}

private const val TICK_MS = 250L
private const val HIDE_MS = 3000L
private const val SWIPE_DP = 64
