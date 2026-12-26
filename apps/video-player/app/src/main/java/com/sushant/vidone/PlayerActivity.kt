package com.sushant.vidone

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.sushant.vidone.data.Fmt
import com.sushant.vidone.playback.FloatingService
import com.sushant.vidone.playback.PlayItem
import com.sushant.vidone.playback.PlaybackService
import com.sushant.vidone.ui.player.PlayerHost
import com.sushant.vidone.ui.player.RotationMode
import com.sushant.vidone.ui.theme.VpTheme
import com.sushant.vidone.ui.toItem
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The full-screen player. Also the target for "Open with" (videos and links from other apps):
 * back then returns to that app. Supports picture-in-picture, background play and the pop-up window.
 */
@UnstableApi
class PlayerActivity : AppCompatActivity() {
    private val app get() = application as VpApp
    private val engine get() = app.engine
    private var controller: ListenableFuture<MediaController>? = null
    var inPip by mutableStateOf(false)
        private set

    /** Background play for this video only (Tools → Background), on top of the Settings switch. */
    var sessionBackground by mutableStateOf(false)

    /** Where the video sits on screen; PiP grows out of this rectangle instead of jumping (sourceRectHint). */
    var videoRect: android.graphics.Rect? = null
    var rotation by mutableStateOf(RotationMode.AUTO)
    private var leavingToPopup = false
    private val audio by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.getStringExtra("cmd")) {
                "play" -> engine.playPause()
                "back" -> engine.seekBy(-app.prefs.now.doubleTapSec * 1000L)
                "fwd" -> engine.seekBy(app.prefs.now.doubleTapSec * 1000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) // the player is always dark
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        if (savedInstanceState == null && !openFromIntent(intent)) { finish(); return }
        if (!engine.hasItem) { finish(); return }
        engine.screens++
        fadeTransition()
        applyBars()
        ContextCompat.registerReceiver(this, pipReceiver, IntentFilter(ACTION_PIP), ContextCompat.RECEIVER_NOT_EXPORTED)
        setContent {
            // the player is always dark, whatever the app theme (its toolbar, sheets and dialogs too)
            VpTheme(com.sushant.vidone.data.ThemeMode.DARK, app.prefs.now.pureBlack) {
                PlayerHost(this, app, onBack = { finishPlayer() })
            }
        }
        lifecycleScope.launch {
            engine.ui.map { Triple(it.isPlaying, it.videoW, it.videoH) }.distinctUntilChanged().collectLatest { (playing, w, h) ->
                if (playing) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                applyRotation(w, h)
                updatePip(playing, w, h)
            }
        }
        // nothing plays next: leave the player by itself, back to where it was opened from (PiP closes too)
        lifecycleScope.launch { engine.ui.map { it.ended }.distinctUntilChanged().collectLatest { if (it) finishPlayer() } }
        lifecycleScope.launch { engine.ui.map { it.item?.key }.distinctUntilChanged().collectLatest { rotation = RotationMode.AUTO; applyRotation(engine.ui.value.videoW, engine.ui.value.videoH) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openFromIntent(intent)
    }

    /** Opens what another app or the widget sent. Returns false when there is nothing to play. */
    private fun openFromIntent(i: Intent?): Boolean {
        i ?: return engine.hasItem
        if (i.getBooleanExtra(EXTRA_RESUME, false)) return engine.hasItem
        i.getStringExtra(EXTRA_KEY)?.let { key -> openKey(key); return true }
        if (i.action == ACTION_CONTINUE) {
            lifecycleScope.launch {
                val last = app.repo.dao.lastPlayed()
                if (last == null) { finish(); return@launch }
                openKey(last.key)
            }
            return true
        }
        val data = i.data ?: return engine.hasItem
        val scheme = data.scheme?.lowercase()
        if (i.action == Intent.ACTION_VIEW && scheme in listOf("http", "https", "rtsp", "rtmp")) {
            val u = data.toString()
            engine.open(listOf(PlayItem(u, u, Fmt.titleOf(data.lastPathSegment ?: u), isStream = true)), 0)
            return true
        }
        // A file from a file manager, WhatsApp, Telegram...: use the real file when we can (resume + subtitles work then)
        var name = data.lastPathSegment ?: "Video"
        var path: String? = if (scheme == "file") data.path else null
        runCatching {
            @Suppress("DEPRECATION")
            contentResolver.query(data, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                if (c.moveToFirst()) { c.getString(0)?.let { name = it }; if (c.columnCount > 1) path = c.getString(1) ?: path }
            }
        }
        val lib = app.repo.library.value
        val v = path?.let { lib.video(it) }
        if (v != null) {
            val f = lib.folder(v.e.folder)
            val q = f?.videos?.sortedWith(com.sushant.vidone.data.NaturalOrder.by { it.e.fileName }) ?: listOf(v)
            engine.open(q.map { it.toItem() }, q.indexOf(v).coerceAtLeast(0))
        } else {
            val key = path?.takeIf { java.io.File(it).canRead() } ?: data.toString()
            val playUri = if (key.startsWith("/")) Uri.fromFile(java.io.File(key)).toString() else data.toString()
            engine.open(listOf(PlayItem(key, playUri, Fmt.titleOf(name), path?.let { java.io.File(it).parent } ?: "")), 0)
        }
        return true
    }

    private fun openKey(key: String) {
        val lib = app.repo.library.value
        val v = lib.video(key)
        if (v != null) {
            val f = lib.folder(v.e.folder)
            val q = f?.videos?.sortedWith(com.sushant.vidone.data.NaturalOrder.by { it.e.fileName }) ?: listOf(v)
            engine.open(q.map { it.toItem() }, q.indexOf(v).coerceAtLeast(0))
        } else {
            lifecycleScope.launch {
                val st = app.repo.dao.state(key) ?: return@launch
                if (com.sushant.vidone.data.UsbKey.isUsb(st.key) && !app.usb.isConnected(st.key)) { finish(); return@launch }
                engine.open(listOf(st.toItem()), 0)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Connecting a controller starts the playback service, which shows the media notification while playing.
        controller = MediaController.Builder(this, SessionToken(this, ComponentName(this, PlaybackService::class.java))).buildAsync()
    }

    override fun onResume() {
        super.onResume()
        if (FloatingService.canDraw(this) && engine.popupActive.value) stopService(Intent(this, FloatingService::class.java))
        applyBars()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Android 12+ enters by itself (auto-enter); older versions are entered here
        if (Build.VERSION.SDK_INT in 26..30 && shouldPip()) enterPip()
    }

    private fun shouldPip(): Boolean = app.prefs.now.pipOnLeave && engine.ui.value.isPlaying && !backgroundAllowed() && !leavingToPopup &&
        packageManager.hasSystemFeature("android.software.picture_in_picture")

    fun backgroundAllowed() = app.prefs.now.backgroundPlay || sessionBackground

    fun enterPip() {
        if (Build.VERSION.SDK_INT < 26) return
        runCatching { enterPictureInPictureMode(pipParams(engine.ui.value.isPlaying, engine.ui.value.videoW, engine.ui.value.videoH)) }
    }

    private var closing = false

    /** Re-send PiP settings (call after anything that changes shouldPip(), e.g. the Background button). */
    fun refreshPip() = updatePip(engine.ui.value.isPlaying, engine.ui.value.videoW, engine.ui.value.videoH)

    private fun pipParams(playing: Boolean, w: Int, h: Int): PictureInPictureParams {
        val b = PictureInPictureParams.Builder()
        if (w > 0 && h > 0) {
            val r = (w.toFloat() / h).coerceIn(0.42f, 2.38f)
            b.setAspectRatio(Rational((r * 1000).toInt(), 1000))
        }
        fun act(cmd: String, icon: Int, title: String, code: Int) = RemoteAction(Icon.createWithResource(this, icon), title, title,
            PendingIntent.getBroadcast(this, code, Intent(ACTION_PIP).setPackage(packageName).putExtra("cmd", cmd), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        b.setActions(listOf(
            act("back", R.drawable.ic_replay, getString(R.string.back_10), 1),
            act("play", if (playing) R.drawable.ic_pause else R.drawable.ic_play, getString(R.string.play_pause), 2),
            act("fwd", R.drawable.ic_forward, getString(R.string.forward_10), 3),
        ))
        videoRect?.takeIf { it.width() > 0 && it.height() > 0 }?.let { b.setSourceRectHint(it) }
        // Android 12+: glide into PiP on the Home gesture, but only while a video plays and PiP is wanted. The 1.1.0
        // freeze was the cookie button's concave shadow (fixed in 1.1.1), not auto-enter. Leaving the player ourselves
        // (Back, close) switches auto-enter off first, so returning to Library never starts PiP.
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(!closing && playing && shouldPip()).setSeamlessResizeEnabled(true)
        return b.build()
    }

    private fun updatePip(playing: Boolean, w: Int, h: Int) {
        if (Build.VERSION.SDK_INT >= 26 && packageManager.hasSystemFeature("android.software.picture_in_picture")) {
            runCatching { setPictureInPictureParams(pipParams(playing, w, h)) }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        // Closing the PiP window (swipe away) stops the activity: pause then
        if (!isInPictureInPictureMode && lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED) engine.pause()
    }

    override fun onStop() {
        super.onStop()
        engine.saveNow()
        // Not on screen any more (Home, another app, screen off, PiP window closed or locked): pause unless background
        // play is on. A visible PiP window only pauses the activity, so it never reaches here while it shows.
        if (!isChangingConfigurations && !backgroundAllowed() && !engine.popupActive.value && !leavingToPopup) engine.pause()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipReceiver) }
        controller?.let { MediaController.releaseFuture(it) }
        engine.screens = (engine.screens - 1).coerceAtLeast(0)
        if (isFinishing && !engine.popupActive.value && !leavingToPopup) {
            val keep = backgroundAllowed() && engine.ui.value.isPlaying
            if (!keep) engine.releaseLater { backgroundAllowed() && engine.ui.value.isPlaying }
        }
        super.onDestroy()
    }

    fun finishPlayer() {
        closing = true
        refreshPip() // auto-enter off before the window goes away
        if (!backgroundAllowed()) engine.pause() // stop the sound at once, before any animation
        engine.saveNow()
        finish()
        fadeTransition(closing = true)
    }

    /** Same overlapping fade as every other screen change in the app (PageOne style), never the system's window animation. */
    @Suppress("DEPRECATION")
    private fun fadeTransition(closing: Boolean = false) {
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.vp_fade_in, R.anim.vp_fade_out)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, R.anim.vp_fade_in, R.anim.vp_fade_out)
        } else {
            overridePendingTransition(R.anim.vp_fade_in, R.anim.vp_fade_out)
        }
    }

    /** Pop-up window: the video continues in a small window over other apps. */
    fun goPopup() {
        if (!FloatingService.canDraw(this)) {
            runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, ("package:$packageName").toUri())) }
            return
        }
        leavingToPopup = true
        FloatingService.start(this)
        moveTaskToBack(true)
        lifecycleScope.launch { kotlinx.coroutines.delay(1500); leavingToPopup = false }
    }

    // ------------------------------------------------------------------ orientation
    fun toggleRotation() {
        rotation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) RotationMode.PORTRAIT else RotationMode.LANDSCAPE
        applyRotation(engine.ui.value.videoW, engine.ui.value.videoH)
    }

    private fun applyRotation(w: Int, h: Int) {
        if (inPip) return
        // Tablets and large windows keep the user's orientation
        if (resources.configuration.smallestScreenWidthDp >= 600 && rotation == RotationMode.AUTO) { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED; return }
        requestedOrientation = when (rotation) {
            RotationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

            RotationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

            RotationMode.AUTO -> if (w <= 0 || h <= 0) {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            } else if (w >= h) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    private var barsShown = false

    /** The status and navigation bars show and hide together with the player's controls (item 1, Dec 2026). */
    fun showBars(on: Boolean) { barsShown = on; applyBars() }

    private fun applyBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (barsShown) show(WindowInsetsCompat.Type.systemBars()) else hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ------------------------------------------------------------------ brightness / volume (gestures and keys)
    fun setBrightness(v: Float) { window.attributes = window.attributes.apply { screenBrightness = v.coerceIn(0.01f, 1f) } }
    fun brightness(): Float = window.attributes.screenBrightness.takeIf { it >= 0 } ?: runCatching {
        android.provider.Settings.System.getInt(contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(0.5f)

    /** 0..1 = phone volume, above 1 = boost (up to the boost limit). */
    fun volumeLevel(): Float {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        return if (cur < max) cur.toFloat() / max else engine.ui.value.boostPct / 100f
    }
    fun setVolumeLevel(level: Float): Float {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val limit = app.prefs.now.boostMax / 100f
        val l = level.coerceIn(0f, limit)
        if (l <= 1f) { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (l * max).toInt(), 0); engine.setBoost(100) } else { audio.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0); engine.setBoost((l * 100).toInt()) }
        return l
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val step = app.prefs.now.doubleTapSec * 1000L
        when (keyCode) {
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { engine.playPause(); return true }
            KeyEvent.KEYCODE_DPAD_LEFT -> { engine.seekBy(-step); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { engine.seekBy(step); return true }
            KeyEvent.KEYCODE_LEFT_BRACKET -> { engine.setSpeed(engine.ui.value.speed - 0.25f); return true }
            KeyEvent.KEYCODE_RIGHT_BRACKET -> { engine.setSpeed(engine.ui.value.speed + 0.25f); return true }
            KeyEvent.KEYCODE_N -> { engine.next(); return true }
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        const val EXTRA_RESUME = "resume"
        const val EXTRA_KEY = "key"
        const val ACTION_CONTINUE = "com.sushant.vidone.CONTINUE"
        const val ACTION_PIP = "com.sushant.vidone.PIP"
    }
}
