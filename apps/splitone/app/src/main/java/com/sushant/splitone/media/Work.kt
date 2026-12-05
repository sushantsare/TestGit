package com.sushant.splitone.media

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sushant.splitone.App
import com.sushant.splitone.MainActivity
import com.sushant.splitone.R
import com.sushant.splitone.data.Diagnostics
import com.sushant.splitone.data.Part
import com.sushant.splitone.data.PostTarget
import com.sushant.splitone.data.Reminder
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.data.SplitWithParts
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Notes {
    const val CH_PROGRESS = "splitting"
    const val CH_DONE = "done"
    const val CH_REMINDER = "reminder"
    private const val ID_DONE_BASE = 2_000
    const val ID_REMINDER = 3_000
    fun progressId(splitId: Long) = 1_000 + (splitId % 900).toInt()
    fun doneId(splitId: Long) = ID_DONE_BASE + (splitId % 900).toInt()

    fun channels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_PROGRESS, context.getString(R.string.ch_progress), NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_DONE, context.getString(R.string.ch_done), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_REMINDER, context.getString(R.string.ch_reminder), NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun open(context: Context, route: String, code: Int): PendingIntent = PendingIntent.getActivity(
        context, code,
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun allowed(context: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @android.annotation.SuppressLint("MissingPermission")
    fun post(context: Context, id: Int, n: android.app.Notification) {
        if (allowed(context)) runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }
}

/** Cuts a split's parts in the background (foreground service with a progress notification); resumes after a kill. */
class SplitWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val app get() = applicationContext as App
    private val splitId get() = inputData.getLong(KEY_ID, -1)

    override suspend fun getForegroundInfo(): ForegroundInfo = info(app.getString(R.string.app_name), 0)

    private fun info(name: String, percent: Int): ForegroundInfo {
        val n = NotificationCompat.Builder(app, Notes.CH_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(app.getString(R.string.note_splitting, name))
            .setContentText(app.getString(R.string.note_percent, percent))
            .setProgress(PERCENT, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(Notes.open(app, "splitting/$splitId", Notes.progressId(splitId)))
            .build()
        return when {
            Build.VERSION.SDK_INT >= 35 -> ForegroundInfo(Notes.progressId(splitId), n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
            Build.VERSION.SDK_INT >= 29 -> ForegroundInfo(Notes.progressId(splitId), n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else -> ForegroundInfo(Notes.progressId(splitId), n)
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val dao = app.db.splits()
        val first = dao.get(splitId) ?: return@withContext Result.success()
        if (first.ready) return@withContext Result.success()
        runCatching { setForeground(info(first.split.name, (first.split.progress * PERCENT).toInt())) }
        try {
            run(first)
            val done = dao.get(splitId) ?: return@withContext Result.success()
            dao.setState(splitId, SplitState.READY.name, null)
            dao.setProgress(splitId, 1f)
            Diagnostics.count(app, "split_done")
            notifyDone(done)
            Reminders.schedule(app)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Diagnostics.count(app, "split_failed")
            android.util.Log.w(TAG, "split failed", e)
            dao.setState(splitId, SplitState.FAILED.name, e.javaClass.simpleName + ": " + e.message.orEmpty().take(ERR_MAX))
            Result.failure()
        }
    }

    private suspend fun run(start: SplitWithParts) {
        val dao = app.db.splits()
        var s = start
        val uri = Uri.parse(s.split.sourceUri)
        val rotation = runCatching { Probe.rotationOf(app, uri) }.getOrDefault(0)
        val began = SystemClock.elapsedRealtime()
        while (true) {
            try {
                val total = s.total
                for (part in s.ordered.filter { !it.done }) {
                    val doneBefore = s.ordered.count { it.done || it.idx < part.idx }
                    val out = File(part.path)
                    out.parentFile?.mkdirs()
                    var lastShown = -1
                    val progress: (Float) -> Unit = { p ->
                        val overall = (doneBefore + p) / total
                        val pc = (overall * PERCENT).toInt()
                        if (pc != lastShown) {
                            lastShown = pc
                            app.appScope.launch { dao.setProgress(splitId, overall) }
                            runCatching { Notes.post(app, Notes.progressId(splitId), info(s.split.name, pc).notification) }
                        }
                    }
                    val cut = Cut(part.startUs, part.endUs)
                    if (s.split.reencode || s.split.badge) {
                        Reencoder.cut(app, uri, cut, if (s.split.badge) "${part.idx}/$total" else null, out, progress)
                    } else {
                        Remuxer.cut(app, uri, cut, rotation, out, progress)
                    }
                    Probe.saveThumb(Probe.frame(out), File(part.thumb))
                    dao.updatePart(part.copy(done = true, bytes = out.length()))
                    android.util.Log.i(TAG, "part ${part.idx}/$total done in ${SystemClock.elapsedRealtime() - began} ms")
                }
                return
            } catch (e: NotCopyable) {
                // this file can't be copied as-is: re-make every part with exact cuts instead
                android.util.Log.w(TAG, "not copyable, re-making parts", e)
                s = switchToReencode(s)
            }
        }
    }

    private suspend fun switchToReencode(s: SplitWithParts): SplitWithParts {
        val dao = app.db.splits()
        Store.delete(app, splitId)
        dao.deleteParts(splitId)
        val cuts = SplitPlan.exact(s.split.durationMs * 1000, s.split.partSec * 1_000_000L)
        dao.insertParts(parts(app, splitId, cuts))
        dao.update(s.split.copy(reencode = true, progress = 0f))
        return dao.get(splitId) ?: error("split gone")
    }

    private fun notifyDone(s: SplitWithParts) {
        val n = NotificationCompat.Builder(app, Notes.CH_DONE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(app.getString(R.string.note_ready, s.split.name))
            .setContentText(app.resources.getQuantityString(R.plurals.parts, s.total, s.total))
            .setAutoCancel(true)
            .setContentIntent(Notes.open(app, "split/$splitId", Notes.doneId(splitId)))
            .build()
        NotificationManagerCompat.from(app).cancel(Notes.progressId(splitId))
        Notes.post(app, Notes.doneId(splitId), n)
    }

    companion object {
        const val KEY_ID = "id"
        private const val TAG = "SplitOne"
        private const val PERCENT = 100
        private const val ERR_MAX = 200
        fun name(id: Long) = "split_$id"

        fun parts(context: Context, splitId: Long, cuts: List<Cut>): List<Part> = cuts.mapIndexed { i, c ->
            Part(
                splitId = splitId, idx = i + 1, startUs = c.startUs, endUs = c.endUs,
                path = Store.part(context, splitId, i + 1).path, thumb = Store.thumb(context, splitId, i + 1).path,
            )
        }

        fun start(context: Context, splitId: Long) {
            val req = OneTimeWorkRequestBuilder<SplitWorker>()
                .setInputData(workDataOf(KEY_ID to splitId))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(name(splitId), ExistingWorkPolicy.KEEP, req)
        }

        fun cancel(context: Context, splitId: Long) {
            WorkManager.getInstance(context).cancelUniqueWork(name(splitId))
            NotificationManagerCompat.from(context).cancel(Notes.progressId(splitId))
        }
    }
}

/** "Post next part" reminder: one at a time, for the split you're posting. */
object Reminders {
    private const val NAME = "reminder"

    suspend fun schedule(app: App) {
        val r = app.settings.flow.first().reminder
        val wm = WorkManager.getInstance(app)
        if (r == Reminder.OFF || app.db.splits().all().none { it.ready && !it.allPosted }) { wm.cancelUniqueWork(NAME); return }
        wm.enqueueUniqueWork(
            NAME, ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(r.minutes, TimeUnit.MINUTES).build(),
        )
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        val next = app.db.splits().all().firstOrNull { it.ready && !it.allPosted } ?: return Result.success()
        val left = next.total - next.posted
        val n = NotificationCompat.Builder(app, Notes.CH_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(app.resources.getQuantityString(R.plurals.note_waiting, left, left, next.split.name))
            .setContentText(app.getString(R.string.note_waiting_body, (next.nextPart?.idx ?: 1)))
            .setAutoCancel(true)
            .setContentIntent(Notes.open(app, "split/${next.split.id}", Notes.ID_REMINDER))
            .build()
        Notes.post(app, Notes.ID_REMINDER, n)
        return Result.success()
    }
}

/** Builds the share intents that hand parts to WhatsApp (or any app). */
object Posting {
    const val BATCH = 10
    private const val MIME = "video/mp4"

    fun installed(context: Context, target: PostTarget): Boolean {
        val pkg = target.pkg ?: return true
        return runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)
    }

    fun uri(context: Context, file: File): Uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)

    fun intent(context: Context, files: List<File>, target: PostTarget, chooserTitle: String): Intent {
        // FileProvider resolves canonical paths (a tiny disk read) on the tap that posts
        val old = android.os.StrictMode.allowThreadDiskReads()
        val uris = try { files.map { uri(context, it) } } finally { android.os.StrictMode.setThreadPolicy(old) }
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        send.type = MIME
        send.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return if (target.pkg != null) {
            send.setPackage(target.pkg)
        } else {
            Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
