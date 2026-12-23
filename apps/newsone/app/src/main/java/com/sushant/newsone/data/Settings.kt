package com.sushant.newsone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Keep old news: preset days, Forever (null) or Custom (his choice, any number of days). */
enum class Keep(val days: Int?) { M3(90), M6(180), Y1(365), FOREVER(null), CUSTOM(null) }

enum class ReaderFont { SANS, SERIF }

data class Settings(
    val setupDone: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val dynamicColor: Boolean = false,
    val autoFetch: Boolean = true,
    val keep: Keep = Keep.FOREVER,
    val customKeepDays: Int = 730,
    val summaryOn: Boolean = false,
    val reminderOn: Boolean = false,
    val reminderMinutes: Int = 20 * 60,
    val readerScale: Float = 1f,
    val readerSpacing: Float = 1.6f,
    val readerFont: ReaderFont = ReaderFont.SANS,
    val keepScreenOn: Boolean = false,
    val weeklyBackup: Boolean = false,
    val backupFolder: String = "",
    val firstFetchDone: Boolean = false,
) {
    /** Days to keep, or null = forever. */
    val keepDays: Int? get() = when (keep) { Keep.CUSTOM -> customKeepDays;
        else -> keep.days }
}

/** One DataStore per file, created once (two instances for the same file throw). */
val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Flags that must not travel with backups; excluded in the backup rules. */
val Context.deviceStateStore: DataStore<Preferences> by preferencesDataStore(name = "device_state")

/**
 * Settings live in Preferences DataStore. Read as a Flow; written with edit {} from a coroutine. [state] is null
 * until the first read finishes; the splash screen stays up until then.
 */
class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private object K {
        val setupDone = booleanPreferencesKey("setupDone")
        val theme = stringPreferencesKey("theme")
        val pureBlack = booleanPreferencesKey("pureBlack")
        val dynamic = booleanPreferencesKey("dynamicColor")
        val autoFetch = booleanPreferencesKey("autoFetch")
        val keep = stringPreferencesKey("keep")
        val customKeep = intPreferencesKey("customKeepDays")
        val summaryOn = booleanPreferencesKey("summaryOn")
        val reminderOn = booleanPreferencesKey("reminderOn")
        val reminderMin = intPreferencesKey("reminderMinutes")
        val readerScale = floatPreferencesKey("readerScale")
        val readerSpacing = floatPreferencesKey("readerSpacing")
        val readerFont = stringPreferencesKey("readerFont")
        val keepScreenOn = booleanPreferencesKey("keepScreenOn")
        val weeklyBackup = booleanPreferencesKey("weeklyBackup")
        val backupFolder = stringPreferencesKey("backupFolder")
        val firstFetchDone = booleanPreferencesKey("firstFetchDone")
    }

    // setupDone, notification switches and the backup folder live in device_state, which is left out of Google
    // backups: a restored phone shows the guide again and keeps notifications off until they are allowed there
    val flow: Flow<Settings> = combine(
        context.settingsStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e },
        context.deviceStateStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e },
    ) { p, d ->
        Settings(
            setupDone = d[K.setupDone] ?: false,
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            pureBlack = p[K.pureBlack] ?: false,
            dynamicColor = p[K.dynamic] ?: false,
            autoFetch = p[K.autoFetch] ?: true,
            keep = p[K.keep]?.let { runCatching { Keep.valueOf(it) }.getOrNull() } ?: Keep.FOREVER,
            customKeepDays = p[K.customKeep] ?: 730,
            summaryOn = d[K.summaryOn] ?: false,
            reminderOn = d[K.reminderOn] ?: false,
            reminderMinutes = p[K.reminderMin] ?: (20 * 60),
            readerScale = p[K.readerScale] ?: 1f,
            readerSpacing = p[K.readerSpacing] ?: 1.6f,
            readerFont = p[K.readerFont]?.let { runCatching { ReaderFont.valueOf(it) }.getOrNull() } ?: ReaderFont.SANS,
            keepScreenOn = p[K.keepScreenOn] ?: false,
            weeklyBackup = d[K.weeklyBackup] ?: false,
            backupFolder = d[K.backupFolder] ?: "",
            firstFetchDone = d[K.firstFetchDone] ?: false,
        )
    }

    val state: StateFlow<Settings?> = flow.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun setSetupDone(done: Boolean) { context.deviceStateStore.edit { it[K.setupDone] = done } }
    suspend fun setTheme(mode: ThemeMode) { context.settingsStore.edit { it[K.theme] = mode.name } }
    suspend fun setPureBlack(on: Boolean) { context.settingsStore.edit { it[K.pureBlack] = on } }
    suspend fun setDynamic(on: Boolean) { context.settingsStore.edit { it[K.dynamic] = on } }
    suspend fun setAutoFetch(on: Boolean) { context.settingsStore.edit { it[K.autoFetch] = on } }
    suspend fun setKeep(k: Keep, customDays: Int? = null) {
        context.settingsStore.edit { p ->
            p[K.keep] = k.name
            if (customDays != null) p[K.customKeep] = customDays.coerceIn(7, 3650)
        }
    }
    suspend fun setSummary(on: Boolean) { context.deviceStateStore.edit { it[K.summaryOn] = on } }
    suspend fun setReminder(on: Boolean, minutes: Int? = null) {
        context.deviceStateStore.edit { it[K.reminderOn] = on }
        if (minutes != null) context.settingsStore.edit { it[K.reminderMin] = minutes.coerceIn(0, 24 * 60 - 1) }
    }
    suspend fun setReader(scale: Float, spacing: Float, font: ReaderFont, screenOn: Boolean) {
        context.settingsStore.edit { p ->
            p[K.readerScale] = scale.coerceIn(0.85f, 1.6f)
            p[K.readerSpacing] = spacing.coerceIn(1.3f, 2.0f)
            p[K.readerFont] = font.name
            p[K.keepScreenOn] = screenOn
        }
    }
    suspend fun setWeeklyBackup(on: Boolean, folder: String?) {
        context.deviceStateStore.edit { p ->
            p[K.weeklyBackup] = on
            if (folder != null) p[K.backupFolder] = folder
        }
    }
    suspend fun setFirstFetchDone() { context.deviceStateStore.edit { it[K.firstFetchDone] = true } }
}
