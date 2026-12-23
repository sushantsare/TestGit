package com.sushant.omr.data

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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val setupDone: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    /** The answer sheet reopens in the view used last. */
    val oneView: Boolean = false,
    val draft: Draft = Draft(),
)

/** What the next test starts with: always the last test's settings. [rev] changes when the app itself renames it. */
data class Draft(
    val name: String = "", val paperSet: String = "", val subject: String = "",
    val questions: Int = 150, val options: Int = 5, val minutes: Int = 150, val rev: Int = 0,
) {
    companion object {
        val QUESTIONS = 1..300
        val MINUTES = 1..300
        val OPTIONS = listOf(4, 5, 6)
        val SETS = listOf("A", "B", "C", "D")
        const val MAX_TEXT = 60
    }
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
        val oneView = booleanPreferencesKey("oneView")
        val name = stringPreferencesKey("draftName")
        val paperSet = stringPreferencesKey("draftSet")
        val subject = stringPreferencesKey("draftSubject")
        val questions = intPreferencesKey("draftQuestions")
        val options = intPreferencesKey("draftOptions")
        val minutes = intPreferencesKey("draftMinutes")
        val rev = intPreferencesKey("draftRev")
        val askedNotifications = booleanPreferencesKey("askedNotifications")
    }

    val flow: Flow<Settings> = context.settingsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            Settings(
                setupDone = p[Keys.setupDone] ?: false,
                theme = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                pureBlack = p[Keys.pureBlack] ?: false,
                oneView = p[Keys.oneView] ?: false,
                draft = Draft().let { d ->
                    Draft(
                        p[Keys.name] ?: d.name, p[Keys.paperSet] ?: d.paperSet, p[Keys.subject] ?: d.subject,
                        p[Keys.questions] ?: d.questions, p[Keys.options] ?: d.options, p[Keys.minutes] ?: d.minutes, p[Keys.rev] ?: d.rev,
                    )
                },
            )
        }

    val state: StateFlow<Settings?> = flow.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun setSetupDone(done: Boolean) { context.settingsStore.edit { it[Keys.setupDone] = done } }
    suspend fun setTheme(mode: ThemeMode) { context.settingsStore.edit { it[Keys.theme] = mode.name } }
    suspend fun setPureBlack(on: Boolean) { context.settingsStore.edit { it[Keys.pureBlack] = on } }
    suspend fun setOneView(on: Boolean) { context.settingsStore.edit { it[Keys.oneView] = on } }
    suspend fun setName(v: String) { context.settingsStore.edit { it[Keys.name] = v } }
    suspend fun setSubject(v: String) { context.settingsStore.edit { it[Keys.subject] = v } }
    suspend fun setPaperSet(v: String) { context.settingsStore.edit { it[Keys.paperSet] = v } }
    suspend fun setQuestions(v: Int) { context.settingsStore.edit { it[Keys.questions] = v } }
    suspend fun setOptions(v: Int) { context.settingsStore.edit { it[Keys.options] = v } }
    suspend fun setMinutes(v: Int) { context.settingsStore.edit { it[Keys.minutes] = v } }

    /** After a test is submitted: "Mock 7" becomes "Mock 8" for the next one. */
    suspend fun advanceName() {
        context.settingsStore.edit {
            it[Keys.name] = Format.nextName(it[Keys.name].orEmpty())
            it[Keys.rev] = (it[Keys.rev] ?: 0) + 1
        }
    }

    suspend fun askedNotifications(): Boolean = context.deviceStateStore.data.first()[Keys.askedNotifications] ?: false
    suspend fun setAskedNotifications(v: Boolean) { context.deviceStateStore.edit { it[Keys.askedNotifications] = v } }
}
