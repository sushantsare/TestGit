@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.palette.graphics.Palette
import com.sushant.tarang.data.formatDuration
import com.sushant.tarang.ui.components.CoverPlaceholder
import com.sushant.tarang.ui.components.PlayPauseGlyph
import com.sushant.tarang.ui.components.rememberPlayMorph
import com.sushant.tarang.ui.player.WavySeekBar
import com.sushant.tarang.ui.theme.LocalIsDark
import com.sushant.tarang.ui.theme.TarangTheme
import com.sushant.tarang.ui.theme.coverColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.foundation.interaction.collectIsPressedAsState
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The quick player: a song opened from a file manager or another app plays in a small floating card over that app,
 * like YouTube Music's. It has its own little player, so Tarang's queue, current song and stats stay untouched
 * (Tarang's own music pauses because this one takes the audio). Tapping outside does nothing; Back closes the card
 * and stops the music. The Tarang button opens the full app.
 */
class QuickPlayerActivity : AppCompatActivity() {
    private val uri = mutableStateOf<Uri?>(null)
    /** Whether the phone can blur what's behind this window right now (Android 12+, not in Battery Saver etc.). */
    private val blurOn = mutableStateOf(false)
    private val blurListener = java.util.function.Consumer<Boolean> { blurOn.value = it }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = 0 }
            blurOn.value = windowManager.isCrossWindowBlurEnabled
        }
        uri.value = intent?.data
        val app = application as TarangApp
        setContent {
            val s by app.prefs.settings.collectAsState()
            TarangTheme(s.themeMode, s.pureBlack, s.wallpaperColors, transparent = true) {
                val u = uri.value
                if (u != null) key(u) { QuickPlayer(u, s.pureBlack, blurOn.value, ::setBlur, onClose = { finish() }) { openApp() } }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (android.os.Build.VERSION.SDK_INT >= 31) windowManager.addCrossWindowBlurEnabledListener(blurListener)
    }

    override fun onDetachedFromWindow() {
        if (android.os.Build.VERSION.SDK_INT >= 31) windowManager.removeCrossWindowBlurEnabledListener(blurListener)
        super.onDetachedFromWindow()
    }

    /** Blur of the app behind, in px (follows the card's zoom in and out). */
    private fun setBlur(px: Int) {
        if (android.os.Build.VERSION.SDK_INT < 31) return
        if (window.attributes.blurBehindRadius != px) window.attributes = window.attributes.apply { blurBehindRadius = px }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        uri.value = intent.data
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}

private class QuickInfo(val title: String, val artist: String, val durationMs: Long, val art: Bitmap?, val seed: Int?)

private suspend fun readInfo(ctx: android.content.Context, uri: Uri): QuickInfo = withContext(Dispatchers.IO) {
    val name = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.substringBeforeLast('.')
    val r = MediaMetadataRetriever()
    try {
        r.setDataSource(ctx, uri)
        val title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let(com.sushant.tarang.data.Names::show) ?: name ?: "Song"
        val artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let(com.sushant.tarang.data.Names::showArtist) ?: ""
        val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val art = r.embeddedPicture?.let { b -> runCatching { BitmapFactory.decodeByteArray(b, 0, b.size) }.getOrNull() }
        val seed = art?.let { bmp -> runCatching { val p = Palette.from(bmp).maximumColorCount(16).generate(); (p.vibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch)?.rgb }.getOrNull() }
        QuickInfo(title, artist, dur, art, seed)
    } catch (_: Exception) {
        QuickInfo(name ?: "Song", "", 0L, null, null)
    } finally { runCatching { r.release() } }
}

@Composable
private fun QuickPlayer(uri: Uri, pureBlack: Boolean, blurOn: Boolean, setBlur: (Int) -> Unit, onClose: () -> Unit, onOpenApp: () -> Unit) {
    val ctx = LocalContext.current
    val dark = LocalIsDark.current
    val info by produceState<QuickInfo?>(null, uri) { value = readInfo(ctx, uri) }
    // its own player: takes the audio (Tarang's music pauses and stays paused), released when the card closes
    val player = remember {
        ExoPlayer.Builder(ctx)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build().apply { setMediaItem(MediaItem.fromUri(uri)); prepare(); playWhenReady = true }
    }
    // its Play/Pause fades like the main player's (same setting)
    val fadeScope = rememberCoroutineScope()
    val fader = remember { com.sushant.tarang.playback.FadePlayer(player, fadeScope, { (ctx.applicationContext as TarangApp).prefs.now.fadePause }) }
    var playing by remember { mutableStateOf(true) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying || (fader.playWhenReady && player.playbackState == Player.STATE_BUFFERING) }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) { player.pause(); player.seekTo(0) } }
        }
        fader.addListener(l)
        onDispose { fader.removeListener(l); player.release() }
    }
    LaunchedEffect(player) { while (true) { pos = player.currentPosition; dur = player.duration.takeIf { it > 0 } ?: (info?.durationMs ?: 0L); delay(200) } }

    val fallback = MaterialTheme.colorScheme
    val c = remember(info?.seed, dark, fallback) { coverColors(info?.seed, dark, fallback) }
    val cardBg = if (dark && pureBlack) Color(0xFF121212) else c.full
    // the round cover spins slowly while playing, like the mini player's
    val spin = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) { val now = withFrameNanos { it }; spin.snapTo((spin.value + (now - last) / 1e9f * 36f) % 360f); last = now }
    }
    val (morph, _) = rememberPlayMorph(playing)

    // the card zooms in from the centre of the screen (88% → 100% while fading in) and Back plays it in reverse before
    // closing; the app behind gets a slight blur and a very light shade (20% shade alone where blur isn't available)
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    val blurPx = with(androidx.compose.ui.platform.LocalDensity.current) { 18.dp.toPx() }
    LaunchedEffect(blurOn) { snapshotFlow { appear.value }.collect { a -> setBlur(if (blurOn) (blurPx * a).toInt() else 0) } }
    androidx.activity.compose.BackHandler(enabled = !closing) {
        closing = true
        scope.launch { appear.animateTo(0f, androidx.compose.animation.core.tween(200, easing = androidx.compose.animation.core.FastOutLinearInEasing)); onClose() }
    }
    val shade = if (blurOn) 0.10f else 0.20f
    // a tap outside the card does nothing (only Back closes it)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = shade * appear.value)).pointerInput(Unit) { detectTapGestures { } }
        .semantics { testTagsAsResourceId = true }.testTag("quick_backdrop"), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)
            .graphicsLayer { val k = 0.88f + 0.12f * appear.value; scaleX = k; scaleY = k; alpha = appear.value }
            .clip(RoundedCornerShape(28.dp)).background(cardBg)
            .pointerInput(Unit) { detectTapGestures { } }.padding(16.dp).testTag("quick_player")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).graphicsLayer { rotationZ = spin.value }.clip(CircleShape)) {
                    val art = info?.art
                    if (art != null) Image(art.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else CoverPlaceholder(info?.title ?: "", Modifier.fillMaxSize())
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(info?.title ?: "", color = c.onFull, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("quick_title"))
                    val sub = listOfNotNull(info?.artist?.takeIf { it.isNotBlank() }, dur.takeIf { it > 0 }?.let { formatDuration(it) }).joinToString(" · ")
                    if (sub.isNotEmpty()) Text(sub, color = c.onFull.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(12.dp))
                // pressing squishes the button itself; no press shade around or over it
                val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val pressed by press.collectIsPressedAsState()
                val squish by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.86f else 1f,
                    androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 600f), label = "quickSquish")
                Box(Modifier.size(56.dp).graphicsLayer { scaleX = squish; scaleY = squish }.clip(RoundedCornerShape(18.dp)).background(c.accent)
                    .clickable(press, indication = null, onClickLabel = if (playing) "Pause" else "Play") { if (fader.isPlaying) fader.pause() else fader.play() }
                    .semantics { contentDescription = if (playing) "Pause" else "Play" }.testTag("quick_play"), contentAlignment = Alignment.Center) {
                    PlayPauseGlyph(morph, c.onAccent, 26.dp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    WavySeekBar(pos, dur, playing, c.accent, c.onFull.copy(alpha = 0.25f), onSeek = { player.seekTo(it); pos = it },
                        modifier = Modifier.fillMaxWidth().height(30.dp).testTag("quick_seek"))
                    Row(Modifier.fillMaxWidth()) {
                        Text(formatDuration(pos), color = c.onFull, style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.weight(1f))
                        Text(formatDuration(dur), color = c.onFull, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Row(Modifier.clip(RoundedCornerShape(18.dp)).background(c.onFull.copy(alpha = 0.12f)).clickable(onClickLabel = "Open Tarang", onClick = onOpenApp)
                    .padding(horizontal = 12.dp, vertical = 8.dp).testTag("quick_open_app"), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MusicNote, null, tint = c.onFull, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tarang", color = c.onFull, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
