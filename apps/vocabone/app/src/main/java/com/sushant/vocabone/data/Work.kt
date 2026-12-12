package com.sushant.vocabone.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sushant.vocabone.App
import com.sushant.vocabone.MainActivity
import com.sushant.vocabone.R
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

object Reminders {
    const val CHANNEL = "daily_revision" // channel id never changes (users' notification choices hang on it)
    private const val WORK = "daily_reminder"
    private const val NOTIF_ID = 1001

    fun createChannel(c: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, c.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT))
    }

    /** Minutes until the next [minutesOfDay] (today if still ahead, else tomorrow). Pure; unit-tested. */
    fun delayMinutes(now: LocalDateTime, minutesOfDay: Int): Long {
        val target = now.toLocalDate().atStartOfDay().plusMinutes(minutesOfDay.toLong())
        val next = if (target.isAfter(now)) target else target.plusDays(1)
        return Duration.between(now, next).toMinutes().coerceAtLeast(1)
    }

    fun schedule(c: Context, on: Boolean, minutesOfDay: Int) {
        val wm = WorkManager.getInstance(c)
        if (!on) { wm.cancelUniqueWork(WORK)
            return }
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMinutes(LocalDateTime.now(), minutesOfDay), TimeUnit.MINUTES).build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
    }

    /** Permission granted (Android 13+) and notifications not switched off for the app in system settings. */
    fun canNotify(c: Context) = (
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) && NotificationManagerCompat.from(c).areNotificationsEnabled()

    fun post(c: Context, due: Int) {
        if (!canNotify(c)) return
        val open = Intent(c, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, "practice").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(c.resources.getQuantityString(R.plurals.reminder_title, due, due))
            .setContentText(c.getString(R.string.reminder_body))
            .setContentIntent(pi).setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(c).notify(NOTIF_ID, n)
        } catch (_: SecurityException) {
            // permission withdrawn between the check and the post: skip this reminder
        }
    }
}

/** Fires once a day at the chosen time: reminds only when words are due and today's goal isn't met yet. */
class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val s = app.settings.flow.first()
        if (s.reminderOn) {
            val due = app.db.words().dueCount(today())
            if (due > 0 && app.repo.revisedToday() < s.dailyGoal) Reminders.post(app, due)
            Reminders.schedule(app, true, s.reminderMinutes)
        }
        return Result.success()
    }
}

object PendingFill {
    private const val WORK = "pending_autofill"

    fun enqueue(c: Context) {
        val req = OneTimeWorkRequestBuilder<AutoFillWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork(WORK, ExistingWorkPolicy.KEEP, req)
    }
}

/** Words saved offline: fetch suggestions once online and keep them for review (nothing is added on its own). */
class AutoFillWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as App).repo
        var retry = false
        for (w in repo.pendingWords()) {
            if (repo.pendingFor(w.id) != null) continue
            when (val r = AutoFill.fetch(w.text)) {
                is FillResult.Found -> repo.storeSuggestions(w.id, r.s)
                FillResult.NotFound -> repo.clearPending(w.id)
                FillResult.Offline, FillResult.Error -> retry = true
            }
        }
        return if (retry && runAttemptCount < 5) Result.retry() else Result.success()
    }
}
