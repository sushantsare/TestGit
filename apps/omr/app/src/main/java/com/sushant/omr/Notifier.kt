package com.sushant.omr

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.sushant.omr.data.Format
import com.sushant.omr.data.TestRow

/** Two quiet jobs: "Paused, 1:12:40 left" after leaving a test, and "Time up" when it ends with the screen off. */
class Notifier(private val app: Context) {
    private val nm = app.getSystemService(NotificationManager::class.java)

    val allowed: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun channels() {
        nm.createNotificationChannel(NotificationChannel(PAUSED, app.getString(R.string.channel_paused), NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(
            NotificationChannel(TIME_UP, app.getString(R.string.channel_time_up), NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                setSound(null, null) // vibration only (his choice)
            },
        )
    }

    private fun open(route: String, code: Int): PendingIntent = PendingIntent.getActivity(
        app, code,
        Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun post(id: Int, channel: String, title: String, text: String, route: String) {
        if (!allowed) return
        channels()
        val n = NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(app, R.color.brand))
            .setContentTitle(title).setContentText(text)
            .setContentIntent(open(route, id))
            .setAutoCancel(true).setOnlyAlertOnce(true)
            .build()
        nm.notify(id, n)
    }

    fun paused(t: TestRow) = post(
        ID_PAUSED, PAUSED, app.getString(R.string.notif_paused, Format.clock(t.remainingMs)), app.getString(R.string.notif_paused_text, t.name), "sheet",
    )

    fun timeUp(id: Long, name: String) = post(ID_TIME_UP, TIME_UP, app.getString(R.string.finished_time_up), name, "finished/$id")

    fun clearPaused() = nm.cancel(ID_PAUSED)

    private companion object {
        const val PAUSED = "paused"
        const val TIME_UP = "time_up"
        const val ID_PAUSED = 1
        const val ID_TIME_UP = 2
    }
}
