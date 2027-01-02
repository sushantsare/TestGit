package com.sushant.pageone.ui.reader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.sushant.pageone.MainActivity
import com.sushant.pageone.R

/**
 * Keeps read aloud going with the screen off or in another app (2.0.2), with Pause/Play and Stop in a notification.
 * The voice itself lives in [Speech]; this service only keeps the app alive and shows the controls.
 */
class ReadAloudService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val s = current
        when (intent?.action) {
            ACTION_TOGGLE -> s?.toggle()
            ACTION_STOP -> { s?.stop(); stopSelf(); return START_NOT_STICKY }
        }
        if (s == null || !s.active) { stopSelf(); return START_NOT_STICKY }
        runCatching {
            ServiceCompat.startForeground(this, ID, build(s), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    private fun build(s: Speech): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Read aloud", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        fun pi(action: String, code: Int) = PendingIntent.getService(this, code, Intent(this, ReadAloudService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(s.title.ifEmpty { "Reading aloud" })
            .setContentText("Page ${s.page + 1}" + if (!s.playing) " · paused" else "")
            .setContentIntent(open)
            .setOngoing(s.playing).setSilent(true).setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(if (s.playing) R.drawable.ic_pause else R.drawable.ic_play_arrow, if (s.playing) "Pause" else "Play", pi(ACTION_TOGGLE, 1))
            .addAction(R.drawable.ic_close, "Stop", pi(ACTION_STOP, 2))
            .build()
    }

    companion object {
        private const val CHANNEL = "read_aloud"
        private const val ID = 42
        const val ACTION_TOGGLE = "toggle"
        const val ACTION_STOP = "stop"
        /** The voice that is reading now (one at a time). */
        @Volatile var current: Speech? = null

        fun update(c: Context) {
            runCatching { c.startService(Intent(c, ReadAloudService::class.java)) }
        }
        fun start(c: Context) {
            runCatching { androidx.core.content.ContextCompat.startForegroundService(c, Intent(c, ReadAloudService::class.java)) }
        }
        fun stop(c: Context) { runCatching { c.stopService(Intent(c, ReadAloudService::class.java)) } }
    }
}
