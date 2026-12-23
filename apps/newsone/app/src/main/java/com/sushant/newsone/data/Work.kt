package com.sushant.newsone.data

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
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sushant.newsone.App
import com.sushant.newsone.MainActivity
import com.sushant.newsone.R
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/** Minutes until the next [minutesOfDay] (today if still ahead, else tomorrow). Pure; unit-tested. */
fun delayMinutes(now: LocalDateTime, minutesOfDay: Int): Long {
    val target = now.toLocalDate().atStartOfDay().plusMinutes(minutesOfDay.toLong())
    val next = if (target.isAfter(now)) target else target.plusDays(1)
    return Duration.between(now, next).toMinutes().coerceAtLeast(1)
}

object Notify {
    // channel ids never change (users' notification choices hang on them)
    const val SUMMARY = "daily_summary"
    const val REMINDER = "revision_reminder"
    const val DOWNLOADS = "downloads"
    const val ID_SUMMARY = 1001
    const val ID_REMINDER = 1002
    const val ID_DOWNLOAD = 1003

    fun createChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(SUMMARY, c.getString(R.string.channel_summary), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(REMINDER, c.getString(R.string.channel_reminder), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(DOWNLOADS, c.getString(R.string.channel_downloads), NotificationManager.IMPORTANCE_LOW))
    }

    /** Permission granted (Android 13+) and notifications not switched off for the app in system settings. */
    fun canNotify(c: Context) = (
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) && NotificationManagerCompat.from(c).areNotificationsEnabled()

    private fun open(c: Context, route: String, code: Int): PendingIntent {
        val i = Intent(c, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun post(c: Context, id: Int, channel: String, title: String, text: String?, route: String) {
        if (!canNotify(c)) return
        val b = NotificationCompat.Builder(c, channel).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentIntent(open(c, route, id)).setAutoCancel(true)
        if (text != null) b.setContentText(text)
        try {
            NotificationManagerCompat.from(c).notify(id, b.build())
        } catch (_: SecurityException) {
            // permission withdrawn between the check and the post: skip it
        }
    }

    fun summary(c: Context, s: RunSummary) {
        if (s.newItems == 0 && s.failed.isEmpty()) return // silent when nothing new came in
        val title = c.getString(R.string.notif_summary, s.newItems, s.newMcqs)
        val text = if (s.failed.isEmpty()) null else c.getString(R.string.notif_failed, s.failed.joinToString(", "))
        post(c, ID_SUMMARY, SUMMARY, title, text, "home")
    }
}

/** Morning (~7 AM) and night (~9 PM) automatic fetches, each a one-time job that schedules the next one. */
object FetchSchedule {
    const val MORNING = 7 * 60 + 30 // AffairsCloud posts its daily page at 7:00 IST
    const val NIGHT = 21 * 60
    private const val WORK = "auto_fetch"

    /** The next slot after [now]: the nearer of 7:00 and 21:00. Pure; unit-tested. */
    fun nextSlot(now: LocalDateTime): Pair<Int, Long> {
        val m = delayMinutes(now, MORNING)
        val n = delayMinutes(now, NIGHT)
        return if (m <= n) MORNING to m else NIGHT to n
    }

    fun schedule(c: Context, on: Boolean) {
        val wm = WorkManager.getInstance(c)
        if (!on) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val (slot, delay) = nextSlot(LocalDateTime.now())
        val req = OneTimeWorkRequestBuilder<FetchWorker>()
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(FetchWorker.KEY_SLOT to slot, FetchWorker.KEY_AUTO to true))
            .build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
    }

    /** Pull to refresh / Retry / first launch: right now (a plain one-time job; the app is open, so it starts at once). [only] = one source id. */
    fun now(c: Context, sinceDays: Int = 2, only: String? = null) {
        val req = OneTimeWorkRequestBuilder<FetchWorker>()
            .setInputData(workDataOf(FetchWorker.KEY_SINCE to sinceDays, FetchWorker.KEY_ONLY to only))
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, req)
    }

    const val NOW = "fetch_now"
}

class FetchWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val s = app.settings.flow.first()
        val auto = inputData.getBoolean(KEY_AUTO, false)
        val since = today() - inputData.getInt(KEY_SINCE, 2)
        val only = inputData.getString(KEY_ONLY)
        setProgress(workDataOf(KEY_STEP to ""))
        val summary = app.repo.fetchAll(since, only) { name, _ -> setProgressAsync(workDataOf(KEY_STEP to name)) }
        app.repo.cleanup(s.keepDays)
        if (!s.firstFetchDone && summary.newItems > 0) app.settings.setFirstFetchDone()
        if (auto) {
            if (s.summaryOn && inputData.getInt(KEY_SLOT, 0) == FetchSchedule.NIGHT) Notify.summary(app, summary)
            FetchSchedule.schedule(app, s.autoFetch)
        }
        return Result.success(workDataOf(KEY_NEW to summary.newItems, KEY_FAILED to summary.failed.joinToString(",")))
    }

    companion object {
        const val KEY_SLOT = "slot"
        const val KEY_AUTO = "auto"
        const val KEY_SINCE = "since"
        const val KEY_ONLY = "only"
        const val KEY_STEP = "step"
        const val KEY_NEW = "new"
        const val KEY_FAILED = "failed"
    }
}

/** Download a month (archive): background, with a silent progress notification. */
class MonthWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val y = inputData.getInt(KEY_YEAR, 0)
        val m = inputData.getInt(KEY_MONTH, 0)
        if (y == 0 || m == 0) return Result.failure()
        val label = LocalDate.of(y, m, 1).format(DateTimeFormatter.ofPattern("MMMM yyyy"))
        val total = Sources.readers.size
        val r = app.repo.fetchMonth(y, m) { name, i ->
            setProgressAsync(workDataOf(KEY_STEP to name, KEY_DONE to i, KEY_TOTAL to total))
            progressNote(app, label, name, i, total)
        }
        NotificationManagerCompat.from(app).cancel(Notify.ID_DOWNLOAD)
        Notify.post(app, Notify.ID_DOWNLOAD, Notify.DOWNLOADS, app.getString(R.string.download_done, label, r.newItems), null, "home")
        return Result.success(workDataOf(KEY_NEW to r.newItems))
    }

    private fun progressNote(c: Context, label: String, step: String, done: Int, total: Int) {
        if (!Notify.canNotify(c)) return
        val n = NotificationCompat.Builder(c, Notify.DOWNLOADS).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(c.getString(R.string.downloading_month, label))
            .setContentText(c.getString(R.string.download_step, step, done + 1, total))
            .setProgress(total, done, false).setOngoing(true).setSilent(true).build()
        try {
            NotificationManagerCompat.from(c).notify(Notify.ID_DOWNLOAD, n)
        } catch (_: SecurityException) {
            // no permission: the sheet still shows progress
        }
    }

    companion object {
        const val WORK = "download_month"
        const val KEY_YEAR = "year"
        const val KEY_MONTH = "month"
        const val KEY_STEP = "step"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_NEW = "new"

        fun start(c: Context, year: Int, month: Int) {
            val req = OneTimeWorkRequestBuilder<MonthWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInputData(workDataOf(KEY_YEAR to year, KEY_MONTH to month)).build()
            WorkManager.getInstance(c).enqueueUniqueWork(WORK, ExistingWorkPolicy.KEEP, req)
        }
    }
}

/** Daily revision reminder at his chosen time: only when flashcards are due. */
object Reminders {
    private const val WORK = "revision_reminder"

    fun schedule(c: Context, on: Boolean, minutesOfDay: Int) {
        val wm = WorkManager.getInstance(c)
        if (!on) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val req = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(delayMinutes(LocalDateTime.now(), minutesOfDay), TimeUnit.MINUTES).build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val s = app.settings.flow.first()
        if (s.reminderOn) {
            val due = app.repo.dueCardCount()
            if (due > 0) Notify.post(app, Notify.ID_REMINDER, Notify.REMINDER, app.getString(R.string.notif_reminder, due), null, "flash")
            Reminders.schedule(app, true, s.reminderMinutes)
        }
        return Result.success()
    }
}

/** Weekly automatic backup file into the folder he picked (Sundays, ~10 PM). */
object WeeklyBackup {
    private const val WORK = "weekly_backup"

    /** Minutes until next Sunday 22:00. Pure; unit-tested. */
    fun delayToSunday(now: LocalDateTime): Long {
        var target = now.toLocalDate().atTime(22, 0)
        while (target.dayOfWeek != DayOfWeek.SUNDAY || !target.isAfter(now)) target = target.plusDays(1)
        return Duration.between(now, target).toMinutes().coerceAtLeast(1)
    }

    fun schedule(c: Context, on: Boolean) {
        val wm = WorkManager.getInstance(c)
        if (!on) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val req = OneTimeWorkRequestBuilder<BackupWorker>().setInitialDelay(delayToSunday(LocalDateTime.now()), TimeUnit.MINUTES).build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
    }
}

class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val s = app.settings.flow.first()
        if (!s.weeklyBackup || s.backupFolder.isBlank()) return Result.success()
        runCatching {
            val dir = DocumentFile.fromTreeUri(app, s.backupFolder.toUri()) ?: return@runCatching
            val name = "NewsOne-backup-" + LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) + ".json"
            dir.findFile(name)?.delete()
            val f = dir.createFile("application/json", name) ?: return@runCatching
            val (text, _) = app.repo.exportJson()
            app.contentResolver.openOutputStream(f.uri, "wt")?.use { it.write(text.toByteArray()) }
            Diagnostics.log(app, "weekly backup written")
        }
        WeeklyBackup.schedule(app, true)
        return Result.success()
    }
}
