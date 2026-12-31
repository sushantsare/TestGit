@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.sushant.cueone.R
import com.sushant.cueone.camera.CamVm
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.ThemeMode
import com.sushant.cueone.ui.LocalNav
import com.sushant.cueone.ui.LocalSnack
import com.sushant.cueone.ui.components.ConfirmDialog
import com.sushant.cueone.ui.components.PlainIcon
import com.sushant.cueone.ui.components.UseBarIcons
import com.sushant.cueone.ui.theme.AppTheme
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.LocalCamColors
import com.sushant.cueone.ui.theme.LocalSpacing

/** The last video: watch, share or delete it. */
@Composable
fun VideoScreen(cam: CamVm) {
    val last by cam.last.collectAsStateWithLifecycle()
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val res = LocalResources.current
    val v = last
    var ask by rememberSaveable { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    val player = remember(v?.uri) {
        v?.let {
            ExoPlayer.Builder(ctx).build().apply {
                setMediaItem(MediaItem.fromUri(it.uri))
                prepare()
            }
        }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) { player?.pause()
                player?.seekTo(0) } }
        }
        player?.addListener(l)
        onDispose { player?.release() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player?.pause() }
    AppTheme(ThemeMode.DARK, pureBlack = true) {
        VideoContent(
            title = v?.let { stringResource(R.string.words_and_day, dayText(it.takenAt, System.currentTimeMillis()), Logic.clock(it.seconds)) }.orEmpty(), exists = v != null, playing = playing,
            onBack = { nav.popBackStack() }, onPlay = { player?.let { if (it.isPlaying) it.pause() else it.play() } },
            onShare = { v?.let { runCatching { ctx.startActivity(Intent.createChooser(cam.shareIntent(it), null)) } } }, onDelete = { ask = true },
        ) { m -> if (player != null) AndroidView({ PlayerView(it).apply { useController = false } }, m, update = { it.player = player }, onRelease = { it.player = null }) }
        if (ask) {
            ConfirmDialog(stringResource(R.string.delete_video_title), stringResource(R.string.delete_video_body), stringResource(R.string.delete), stringResource(R.string.cancel), danger = true, onDismiss = { ask = false }) {
                ask = false
                cam.deleteLast {
                    nav.popBackStack()
                    snack.show(res.getString(R.string.video_deleted))
                }
            }
        }
    }
}

@Composable
fun VideoContent(title: String, exists: Boolean, playing: Boolean, onBack: () -> Unit, onPlay: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit, video: @Composable (Modifier) -> Unit) {
    val sp = LocalSpacing.current
    val cc = LocalCamColors.current
    UseBarIcons(statusDark = false, navDark = false)
    Column(Modifier.fillMaxSize().background(cc.black).windowInsetsPadding(WindowInsets.safeDrawing).testTag("video_screen")) {
        Row(Modifier.fillMaxWidth().padding(sp.xs), verticalAlignment = Alignment.CenterVertically) {
            PlainIcon(R.drawable.ic_arrow_back, stringResource(R.string.cd_back), "back", content = cc.onVideo, onClick = onBack)
            Text(title, style = MaterialTheme.typography.titleMedium, color = cc.onVideo, modifier = Modifier.padding(start = sp.xs))
        }
        Box(Modifier.weight(1f).fillMaxWidth().clickable(enabled = exists, onClickLabel = stringResource(if (playing) R.string.pause else R.string.play), onClick = onPlay), contentAlignment = Alignment.Center) {
            if (exists) video(Modifier.fillMaxSize()) else Text(stringResource(R.string.note_video_gone), style = MaterialTheme.typography.bodyLarge, color = cc.onVideo, textAlign = TextAlign.Center, modifier = Modifier.padding(sp.xl))
            if (exists && !playing) PlainIcon(R.drawable.ic_play_arrow_filled, stringResource(R.string.play), "play", Modifier.size(Dimens.option), container = cc.shade, content = cc.onVideo, onClick = onPlay)
        }
        if (exists) {
            Row(Modifier.fillMaxWidth().padding(vertical = sp.s), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconText(R.drawable.ic_share, stringResource(R.string.share), "share", onShare)
                IconText(R.drawable.ic_delete, stringResource(R.string.delete), "delete_video", onDelete)
            }
        }
    }
}

@Composable
private fun IconText(icon: Int, text: String, tag: String, onClick: () -> Unit) {
    val on = LocalCamColors.current.onVideo
    TextButton(onClick, shapes = ButtonDefaults.shapes(), colors = ButtonDefaults.textButtonColors(contentColor = on), modifier = Modifier.heightIn(min = Dimens.touchTarget).testTag(tag)) {
        Icon(painterResource(icon), null)
        Spacer(Modifier.width(LocalSpacing.current.s))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
