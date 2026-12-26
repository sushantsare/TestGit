package com.sushant.vidone.playback

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.view.isVisible
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.PlayerActivity
import com.sushant.vidone.R
import com.sushant.vidone.VpApp
import kotlin.math.abs
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** The pop-up window: the video keeps playing in a small window over other apps. Drag to move, pinch-free resize by double tap. */
@UnstableApi
class FloatingService : Service() {
    private val app get() = application as VpApp
    private var root: FrameLayout? = null
    private var texture: TextureView? = null
    private var big = false
    private lateinit var wm: WindowManager
    private lateinit var lp: WindowManager.LayoutParams
    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            // the last video ended: the pop-up closes by itself (a next one is already loading otherwise)
            if (playbackState == Player.STATE_ENDED && app.engine.ui.value.ended) stopSelf()
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) { playBtn?.setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play) }
    }
    private var playBtn: ImageButton? = null
    private val scope = kotlinx.coroutines.MainScope()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CLOSE) { app.engine.pause(); stopSelf(); return START_NOT_STICKY }
        startFg()
        if (root == null) show()
        return START_NOT_STICKY
    }

    private fun startFg() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.channel_popup), NotificationManager.IMPORTANCE_LOW))
        val close = PendingIntent.getService(this, 1, Intent(this, FloatingService::class.java).setAction(ACTION_CLOSE), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(app.engine.current?.title ?: getString(R.string.app_name))
            .setContentText(getString(R.string.popup_playing))
            .setOngoing(true)
            .addAction(0, getString(R.string.close), close)
            .build()
        ServiceCompat.startForeground(this, 7, n, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun show() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val d = resources.displayMetrics.density
        val w = (resources.displayMetrics.widthPixels * 0.62f).toInt()
        lp = WindowManager.LayoutParams(w, w * 9 / 16,
            if (Build.VERSION.SDK_INT >= 26) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams
                    .TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START; x = (16 * d).toInt(); y = (120 * d).toInt()
        }
        val frame = FrameLayout(this).apply {
            background = GradientDrawable().apply { setColor(0xFF000000.toInt()); cornerRadius = 14 * d }
            clipToOutline = true
            elevation = 12 * d
        }
        val tv = TextureView(this)
        frame.addView(tv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable().apply { setColor(0x66000000) }
            visibility = View.GONE
        }
        fun btn(icon: Int, desc: Int, onClick: () -> Unit) = ImageButton(this).apply {
            setImageResource(icon); setBackgroundColor(0); contentDescription = getString(desc)
            val p = (10 * d).toInt(); setPadding(p, p, p, p); setOnClickListener { onClick() }
        }.also { bar.addView(it, LinearLayout.LayoutParams((48 * d).toInt(), (48 * d).toInt())) }
        btn(R.drawable.ic_close, R.string.close) { app.engine.pause(); stopSelf() }
        playBtn = btn(if (app.engine.player.isPlaying) R.drawable.ic_pause else R.drawable.ic_play, R.string.play_pause) { app.engine.playPause() }
        btn(R.drawable.ic_fullscreen, R.string.open_full) {
            startActivity(Intent(this, PlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(PlayerActivity.EXTRA_RESUME, true))
            stopSelf()
        }
        frame.addView(bar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false; var lastTap = 0L
        frame.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; moved = false }

                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (abs(dx) > 8 * d || abs(dy) > 8 * d) moved = true
                    if (moved) { lp.x = startX + dx.toInt(); lp.y = startY + dy.toInt(); wm.updateViewLayout(frame, lp) }
                }

                MotionEvent.ACTION_UP -> if (!moved) {
                    val now = System.currentTimeMillis()
                    if (now - lastTap < 300) { // double tap: bigger / smaller
                        big = !big
                        val nw = (resources.displayMetrics.widthPixels * (if (big) 0.9f else 0.62f)).toInt()
                        lp.width = nw; lp.height = nw * 9 / 16; wm.updateViewLayout(frame, lp)
                    } else {
                        bar.isVisible = !bar.isVisible
                    }
                    lastTap = now
                }
            }
            true
        }
        wm.addView(frame, lp)
        root = frame; texture = tv
        // the engine can change under the window (backup engine for the next video): follow it
        scope.launch {
            var shown: Player? = null
            app.engine.playerFlow.collect { p ->
                if (p === shown) return@collect
                shown?.removeListener(listener)
                shown = p
                p?.setVideoTextureView(tv); p?.addListener(listener)
            }
        }
        app.engine.popupActive.value = true
    }

    override fun onDestroy() {
        scope.cancel()
        app.engine.playerFlow.value?.let { p ->
            runCatching { p.removeListener(listener) }
            texture?.let { runCatching { p.clearVideoTextureView(it) } }
        }
        root?.let { runCatching { wm.removeView(it) } }
        root = null
        app.engine.popupActive.value = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "popup"
        const val ACTION_CLOSE = "close"
        fun canDraw(context: Context) = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context)
        fun start(context: Context) { androidx.core.content.ContextCompat.startForegroundService(context, Intent(context, FloatingService::class.java)) }
    }
}
