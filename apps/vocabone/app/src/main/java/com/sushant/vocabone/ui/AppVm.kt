package com.sushant.vocabone.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.vocabone.App
import com.sushant.vocabone.data.Diagnostics
import com.sushant.vocabone.data.ExamPrefs
import com.sushant.vocabone.data.QuizPrefs
import com.sushant.vocabone.data.QuizResult
import com.sushant.vocabone.data.Reminders
import com.sushant.vocabone.data.Settings
import com.sushant.vocabone.data.Streak
import com.sushant.vocabone.data.ThemeMode
import com.sushant.vocabone.data.WordFull
import com.sushant.vocabone.data.today
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProgressState(
    val words: Int = 0, val mastered: Int = 0, val due: Int = 0, val mistakes: Int = 0,
    val streak: Int = 0, val revisedToday: Int = 0, val goal: Int = 20,
    /** Last 7 days (oldest first): true = at least one word revised. */
    val week: List<Boolean> = List(7) { false },
    val results: List<QuizResult> = emptyList(),
)

/** App-wide state. Saves run in viewModelScope (never a dialog's scope, which dies on dismiss). */
@OptIn(ExperimentalCoroutinesApi::class)
class AppVm(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val repo = app.repo

    val settings: StateFlow<Settings> = app.settings.flow
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())

    val words: StateFlow<List<WordFull>?> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    /** Re-read "today" when the app comes back (date-bound screens refresh after midnight). */
    private val day = MutableStateFlow(today())
    fun refreshDay() { day.value = today() }

    val dueCount: StateFlow<Int> = day.flatMapLatest { repo.observeDue(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), 0)
    val mistakeCount: StateFlow<Int> = repo.observeMistakeCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), 0)
    val mistakes = repo.observeMistakes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val progress: StateFlow<ProgressState> = day.flatMapLatest { d ->
        combine(
            combine(repo.observeCount(), repo.observeMastered(), repo.observeDue(d), repo.observeMistakeCount()) { a, b, c, e -> listOf(a, b, c, e) },
            repo.observeLogs(d - 400), repo.observeResults(), settings.map { it.dailyGoal },
        ) { n, logs, results, goal ->
            val revisedDays = logs.filter { it.revised > 0 }.map { it.day }.toSet()
            ProgressState(
                words = n[0], mastered = n[1], due = n[2], mistakes = n[3],
                streak = Streak.days(revisedDays, d), revisedToday = logs.firstOrNull { it.day == d }?.revised ?: 0, goal = goal,
                week = (6 downTo 0).map { (d - it) in revisedDays }, results = results,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), ProgressState())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { app.settings.setTheme(mode) }
    fun setPureBlack(on: Boolean) = viewModelScope.launch { app.settings.setPureBlack(on) }
    fun setDynamic(on: Boolean) = viewModelScope.launch { app.settings.setDynamic(on) }
    fun setGoal(n: Int) = viewModelScope.launch { app.settings.setGoal(n) }
    fun setAutofill(on: Boolean) = viewModelScope.launch { app.settings.setAutofill(on) }
    fun setBackupParts(mistakes: Boolean, history: Boolean) = viewModelScope.launch { app.settings.setBackupParts(mistakes, history) }
    fun setQuiz(q: QuizPrefs) = viewModelScope.launch { app.settings.setQuiz(q) }
    fun setExam(e: ExamPrefs) = viewModelScope.launch { app.settings.setExam(e) }
    fun finishSetup() = viewModelScope.launch { app.settings.setSetupDone(true) }

    fun setReminder(on: Boolean, minutes: Int? = null) = viewModelScope.launch {
        app.settings.setReminder(on, minutes)
        val s = app.settings.flow.first()
        Reminders.schedule(app, on, minutes ?: s.reminderMinutes)
    }

    /** Delete with Undo: returns the removed word so the snackbar can restore it. */
    fun delete(w: WordFull, after: (WordFull) -> Unit) = viewModelScope.launch {
        repo.delete(w.word.id)
        Diagnostics.count(app, "word_deleted")
        after(w)
    }
    fun restore(w: WordFull) = viewModelScope.launch { repo.restore(w) }
    fun clearMistakes() = viewModelScope.launch { repo.clearMistakes() }

    fun export(uri: Uri, done: (Int) -> Unit) = viewModelScope.launch {
        val s = settings.value
        val (text, n) = repo.exportJson(withMistakes = s.backupMistakes, withHistory = s.backupHistory)
        val ok = withContext(Dispatchers.IO) {
            runCatching { app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null }.getOrDefault(false)
        }
        done(if (ok) n else -1)
    }

    fun import(uri: Uri, replace: Boolean, done: (Int) -> Unit) = viewModelScope.launch {
        val text = withContext(Dispatchers.IO) {
            runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
        }
        done(if (text == null) -1 else repo.importJson(text, replace))
    }

    private companion object { const val STOP_MS = 5_000L }
}
