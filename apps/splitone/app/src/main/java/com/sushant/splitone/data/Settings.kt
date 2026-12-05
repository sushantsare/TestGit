package com.sushant.splitone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Where "Post part" sends a part. ASK = the system share sheet (dual WhatsApp, any app). */
enum class PostTarget(val pkg: String?) { WHATSAPP("com.whatsapp"), BUSINESS("com.whatsapp.w4b"), ASK(null) }

/** "Post next part" reminder delay. */
enum class Reminder(val minutes: Long) { OFF(0), MIN30(30), HOURS2(120), NEXT_DAY(24 * 60) }

data class Settings(
    val setupDone: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    /** 0 = last used, else a fixed preset in seconds (90 / 60 / 30). */
    val lengthMode: Int = 0,
    val lastPartSec: Int = 90,
    val target: PostTarget = PostTarget.WHATSAPP,
    val reminder: Reminder = Reminder.MIN30,
    val appLock: Boolean = false,
) {
    val defaultPartSec: Int get() = if (lengthMode == 0) lastPartSec else lengthMode
}

/** One DataStore per file, created once (two instances for the same file throw). */
val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Flags that must not travel with backups (e.g. "already asked for notifications"); excluded in the backup rules. */
val Context.deviceStateStore: DataStore<Preferences> by preferencesDataStore(name = "device_state")

/**
 * Settings live in Preferences DataStore (never SharedPreferences). Read as a Flow; written with edit {} from a
 * coroutine. [state] is null until the first read finishes; the splash screen stays up until then, so the
 * theme is known before the first frame without any blocking read on the main thread.
 */
class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private object Keys {
        val setupDone = booleanPreferencesKey("setupDone")
        val theme = stringPreferencesKey("theme")
        val pureBlack = booleanPreferencesKey("pureBlack")
        val lengthMode = intPreferencesKey("lengthMode")
        val lastPartSec = intPreferencesKey("lastPartSec")
        val target = stringPreferencesKey("target")
        val reminder = stringPreferencesKey("reminder")
        val appLock = booleanPreferencesKey("appLock")
    }

    val flow: Flow<Settings> = context.settingsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            Settings(
                setupDone = p[Keys.setupDone] ?: false,
                theme = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                pureBlack = p[Keys.pureBlack] ?: false,
                lengthMode = p[Keys.lengthMode] ?: 0,
                lastPartSec = (p[Keys.lastPartSec] ?: 90).coerceIn(5, 90),
                target = p[Keys.target]?.let { runCatching { PostTarget.valueOf(it) }.getOrNull() } ?: PostTarget.WHATSAPP,
                reminder = p[Keys.reminder]?.let { runCatching { Reminder.valueOf(it) }.getOrNull() } ?: Reminder.MIN30,
                appLock = p[Keys.appLock] ?: false,
            )
        }

    val state: StateFlow<Settings?> = flow.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun setSetupDone(done: Boolean) { context.settingsStore.edit { it[Keys.setupDone] = done } }
    suspend fun setTheme(mode: ThemeMode) { context.settingsStore.edit { it[Keys.theme] = mode.name } }
    suspend fun setPureBlack(on: Boolean) { context.settingsStore.edit { it[Keys.pureBlack] = on } }
    suspend fun setLengthMode(mode: Int) { context.settingsStore.edit { it[Keys.lengthMode] = mode } }
    suspend fun setLastPartSec(sec: Int) { context.settingsStore.edit { it[Keys.lastPartSec] = sec.coerceIn(5, 90) } }
    suspend fun setTarget(t: PostTarget) { context.settingsStore.edit { it[Keys.target] = t.name } }
    suspend fun setReminder(r: Reminder) { context.settingsStore.edit { it[Keys.reminder] = r.name } }
    suspend fun setAppLock(on: Boolean) { context.settingsStore.edit { it[Keys.appLock] = on } }
}
