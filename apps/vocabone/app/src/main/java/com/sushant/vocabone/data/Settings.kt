package com.sushant.vocabone.data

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
enum class WordsFrom { ALL, DUE, MISTAKES }
enum class TimeMode { PER_QUESTION, TOTAL, NONE }

data class QuizPrefs(
    val count: Int = 20,
    val types: Set<QType> = QType.entries.toSet(),
    val from: WordsFrom = WordsFrom.ALL,
    val synonymsAsQuestions: Boolean = true,
    val antonymTraps: Boolean = true,
)

data class ExamPrefs(
    val count: Int = 50,
    val timeMode: TimeMode = TimeMode.PER_QUESTION,
    val perQuestionSec: Int = 36,
    val totalMin: Int = 30,
    val negative: Negative = Negative.QUARTER,
    val types: Set<QType> = QType.entries.toSet(),
)

data class Settings(
    val setupDone: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val dynamicColor: Boolean = false,
    val dailyGoal: Int = 20,
    val reminderOn: Boolean = false,
    val reminderMinutes: Int = 20 * 60,
    val autofill: Boolean = true,
    val quiz: QuizPrefs = QuizPrefs(),
    val exam: ExamPrefs = ExamPrefs(),
)

/** One DataStore per file, created once (two instances for the same file throw). */
val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Flags that must not travel with backups; excluded in the backup rules. */
val Context.deviceStateStore: DataStore<Preferences> by preferencesDataStore(name = "device_state")

private fun Set<QType>.encode() = joinToString(",") { it.name }
private fun String?.types(): Set<QType> =
    this?.split(',')?.mapNotNull { runCatching { QType.valueOf(it) }.getOrNull() }?.toSet()?.ifEmpty { null } ?: QType.entries.toSet()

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
        val goal = intPreferencesKey("dailyGoal")
        val reminderOn = booleanPreferencesKey("reminderOn")
        val reminderMin = intPreferencesKey("reminderMinutes")
        val autofill = booleanPreferencesKey("autofill")
        val qCount = intPreferencesKey("quizCount")
        val qTypes = stringPreferencesKey("quizTypes")
        val qFrom = stringPreferencesKey("quizFrom")
        val qSyn = booleanPreferencesKey("quizSynonymsAsQuestions")
        val qTraps = booleanPreferencesKey("quizAntonymTraps")
        val eCount = intPreferencesKey("examCount")
        val eTime = stringPreferencesKey("examTimeMode")
        val ePerQ = intPreferencesKey("examPerQuestionSec")
        val eTotal = intPreferencesKey("examTotalMin")
        val eNeg = stringPreferencesKey("examNegative")
        val eTypes = stringPreferencesKey("examTypes")
    }

    val flow: Flow<Settings> = context.settingsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            Settings(
                setupDone = p[K.setupDone] ?: false,
                theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                pureBlack = p[K.pureBlack] ?: false,
                dynamicColor = p[K.dynamic] ?: false,
                dailyGoal = p[K.goal] ?: 20,
                reminderOn = p[K.reminderOn] ?: false,
                reminderMinutes = p[K.reminderMin] ?: (20 * 60),
                autofill = p[K.autofill] ?: true,
                quiz = QuizPrefs(
                    count = p[K.qCount] ?: 20, types = p[K.qTypes].types(),
                    from = p[K.qFrom]?.let { runCatching { WordsFrom.valueOf(it) }.getOrNull() } ?: WordsFrom.ALL,
                    synonymsAsQuestions = p[K.qSyn] ?: true, antonymTraps = p[K.qTraps] ?: true,
                ),
                exam = ExamPrefs(
                    count = p[K.eCount] ?: 50,
                    timeMode = p[K.eTime]?.let { runCatching { TimeMode.valueOf(it) }.getOrNull() } ?: TimeMode.PER_QUESTION,
                    perQuestionSec = p[K.ePerQ] ?: 36, totalMin = p[K.eTotal] ?: 30,
                    negative = p[K.eNeg]?.let { runCatching { Negative.valueOf(it) }.getOrNull() } ?: Negative.QUARTER,
                    types = p[K.eTypes].types(),
                ),
            )
        }

    val state: StateFlow<Settings?> = flow.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun setSetupDone(done: Boolean) { context.settingsStore.edit { it[K.setupDone] = done } }
    suspend fun setTheme(mode: ThemeMode) { context.settingsStore.edit { it[K.theme] = mode.name } }
    suspend fun setPureBlack(on: Boolean) { context.settingsStore.edit { it[K.pureBlack] = on } }
    suspend fun setDynamic(on: Boolean) { context.settingsStore.edit { it[K.dynamic] = on } }
    suspend fun setGoal(n: Int) { context.settingsStore.edit { it[K.goal] = n.coerceIn(1, 500) } }
    suspend fun setReminder(on: Boolean, minutes: Int? = null) {
        context.settingsStore.edit { p ->
            p[K.reminderOn] = on
            if (minutes != null) p[K.reminderMin] = minutes.coerceIn(0, 24 * 60 - 1)
        }
    }
    suspend fun setAutofill(on: Boolean) { context.settingsStore.edit { it[K.autofill] = on } }
    suspend fun setQuiz(q: QuizPrefs) {
        context.settingsStore.edit { p ->
            p[K.qCount] = q.count
            p[K.qTypes] = q.types.encode()
            p[K.qFrom] = q.from.name
            p[K.qSyn] = q.synonymsAsQuestions
            p[K.qTraps] = q.antonymTraps
        }
    }
    suspend fun setExam(e: ExamPrefs) {
        context.settingsStore.edit { p ->
            p[K.eCount] = e.count
            p[K.eTime] = e.timeMode.name
            p[K.ePerQ] = e.perQuestionSec
            p[K.eTotal] = e.totalMin
            p[K.eNeg] = e.negative.name
            p[K.eTypes] = e.types.encode()
        }
    }
}
