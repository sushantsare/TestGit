package com.sushant.gymone.data

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.net.toUri
import androidx.room.withTransaction
import com.sushant.gymone.App
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupData(
    val app: String = "gymone", val version: Int = 1, val createdAt: Long = 0,
    val plan: List<PlanItem> = emptyList(), val workouts: List<Workout> = emptyList(), val items: List<WorkoutItem> = emptyList(),
    val sets: List<SetLog> = emptyList(), val weights: List<BodyWeight> = emptyList(), val sizes: List<BodySize> = emptyList(),
    val favourites: List<Favourite> = emptyList(), val overrides: List<DayOverride> = emptyList(), val settings: Settings = Settings(),
)

/**
 * One backup file in up to two places: a file he creates once in Google Drive through Android's own file screen
 * (the app keeps write access to just that file, so there is no Google sign-in inside the app), and a copy in Downloads.
 */
class Backup(private val app: App) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Mutex()

    suspend fun build(): ByteArray {
        val d = app.repo.dao
        val data = BackupData(
            createdAt = AppClock.now(), plan = d.planNow(), workouts = d.workoutsNow().filter { it.status != WorkoutStatus.ACTIVE },
            items = d.allItems(), sets = d.allSets(), weights = d.weightsNow(), sizes = d.sizesNow(),
            favourites = d.favouritesNow(), overrides = d.overridesNow(), settings = app.settings.now(),
        )
        return json.encodeToString(BackupData.serializer(), data).toByteArray()
    }

    fun auto() { app.appScope.launch { run() } }

    /** Writes every place that is switched on. True when at least one succeeded and none failed. */
    suspend fun run(): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val s = app.settings.device.first()
            if (!s.driveOn && !s.phoneCopy) return@withLock false
            val bytes = build()
            val now = AppClock.now()
            var ok = true
            if (s.driveOn && s.driveUri.isNotBlank()) {
                val good = write(s.driveUri.toUri(), bytes)
                ok = ok && good
                app.settings.updateDevice { it.copy(driveFailed = !good, lastDrive = if (good) now else it.lastDrive) }
            }
            if (s.phoneCopy && Build.VERSION.SDK_INT >= 29) ok = ok && writePhone(bytes, s.phoneUri)
            if (ok) app.settings.updateDevice { it.copy(lastBackup = now) }
            ok
        }
    }

    /** Drive and Downloads accept different write modes, so try each before giving up. */
    private fun write(uri: Uri, bytes: ByteArray): Boolean = listOf("wt", "rwt", "w").any { mode ->
        try {
            val out = app.contentResolver.openOutputStream(uri, mode) ?: throw IOException("no stream")
            out.use { it.write(bytes) }
            true
        } catch (e: IOException) {
            false
        } catch (e: SecurityException) {
            false
        } catch (e: IllegalArgumentException) {
            false
        } catch (e: UnsupportedOperationException) {
            false
        }
    }

    private suspend fun writePhone(bytes: ByteArray, known: String): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        if (known.isNotBlank() && write(known.toUri(), bytes)) return true
        val v = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, FILE)
            put(MediaStore.Downloads.MIME_TYPE, MIME)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GymOne")
        }
        val uri = runCatching { app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) }.getOrNull() ?: return false
        if (!write(uri, bytes)) return false
        app.settings.updateDevice { it.copy(phoneUri = uri.toString()) }
        return true
    }

    /** He picked where the Drive file lives; keep access to it and write the first backup. */
    suspend fun connect(uri: Uri): Boolean {
        runCatching { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        app.settings.updateDevice { it.copy(driveUri = uri.toString(), driveOn = true, driveFailed = false) }
        return run()
    }

    suspend fun disconnect() {
        val s = app.settings.device.first()
        runCatching { app.contentResolver.releasePersistableUriPermission(s.driveUri.toUri(), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        app.settings.updateDevice { it.copy(driveUri = "", driveOn = false, driveFailed = false) }
    }

    suspend fun read(uri: Uri): BackupData? = withContext(Dispatchers.IO) {
        runCatching {
            val text = app.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: return@runCatching null
            json.decodeFromString(BackupData.serializer(), text).takeIf { it.app == "gymone" && it.plan.all { p -> Library.has(p.exerciseId) } }
        }.getOrNull()
    }

    /** Replaces everything in one transaction, so a failed restore leaves the old data as it was. */
    suspend fun restore(b: BackupData) = withContext(Dispatchers.IO) {
        val d = app.repo.dao
        app.settings.setActive(null)
        app.db.withTransaction {
            val s = app.db.openHelper.writableDatabase
            TABLES.forEach { s.execSQL("DELETE FROM $it") }
            d.putPlan(b.plan)
            b.workouts.forEach { d.putWorkout(it) }
            val ids = b.workouts.map { it.id }.toSet()
            d.putItems(b.items.filter { it.workoutId in ids })
            d.putSets(b.sets.filter { it.workoutId in ids })
            d.putWeights(b.weights)
            d.putSizes(b.sizes)
            d.putFavourites(b.favourites)
            d.putOverrides(b.overrides)
        }
        app.settings.update { b.settings.copy(setupDone = it.setupDone) }
        Reminder.schedule(app)
    }

    companion object {
        const val FILE = "gymone-backup.json"
        const val MIME = "application/json"
        private val TABLES = listOf("plan_items", "workouts", "workout_items", "set_logs", "body_weights", "body_sizes", "favourites", "day_overrides")
    }
}
