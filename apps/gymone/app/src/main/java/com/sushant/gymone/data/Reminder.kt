package com.sushant.gymone.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sushant.gymone.App
import com.sushant.gymone.MainActivity
import com.sushant.gymone.R
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The morning reminder: an exact alarm, because a delayed 5 AM reminder is no use. */
object Reminder {
    const val CHANNEL = "workout_reminder"
    private const val ID = 501

    fun createChannel(c: Context) {
        c.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, c.getString(R.string.channel_reminder), NotificationManager.IMPORTANCE_HIGH))
    }

    /** Today at [minutes] if that is still ahead, otherwise tomorrow. Pure; unit-tested. */
    fun next(now: LocalDateTime, minutes: Int): LocalDateTime {
        val t = now.toLocalDate().atStartOfDay().plusMinutes(minutes.toLong())
        return if (Duration.between(now, t).toMillis() > 0) t else t.plusDays(1)
    }

    private fun intent(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    suspend fun schedule(app: App) {
        val s = app.settings.now()
        val am = app.getSystemService(AlarmManager::class.java)
        am.cancel(intent(app))
        if (!s.reminderOn) return
        val at = next(LocalDateTime.now(), s.reminderAt).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(app))
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(app))
        }
    }

    fun canNotify(c: Context) = (
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) && NotificationManagerCompat.from(c).areNotificationsEnabled()

    /** Only on training days, and not when today's workout is already done or running. */
    suspend fun fire(app: App) {
        val today = AppClock.today()
        val (dp, list) = app.repo.plannedFor(today)
        val done = app.repo.dao.workoutsNow().any { it.date == today }
        if (list.isEmpty() || done || !canNotify(app)) return
        val open = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, "today").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(app, 1, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(app, CHANNEL).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(app.getString(R.string.reminder_title, Library.title(dp.planDay, true)))
            .setContentText(app.getString(R.string.reminder_body, list.size, Logic.minutes(list.sumOf { it.sets })))
            .setContentIntent(pi).setAutoCancel(true).setCategory(NotificationCompat.CATEGORY_REMINDER).build()
        try {
            NotificationManagerCompat.from(app).notify(ID, n)
        } catch (_: SecurityException) {
            // permission withdrawn between the check and the post: skip this one
        }
    }
}

/** The alarm itself, and a reschedule after a restart, an update or a clock change. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        val done = goAsync()
        app.appScope.launch {
            try {
                if (intent.action == null && app.settings.flow.first().reminderOn) Reminder.fire(app)
                Reminder.schedule(app)
            } finally {
                done.finish()
            }
        }
    }
}
