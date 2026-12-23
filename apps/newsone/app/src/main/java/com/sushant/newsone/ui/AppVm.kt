package com.sushant.newsone.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.sushant.newsone.App
import com.sushant.newsone.data.AnswerIn
import com.sushant.newsone.data.Diagnostics
import com.sushant.newsone.data.FetchSchedule
import com.sushant.newsone.data.FetchWorker
import com.sushant.newsone.data.Item
import com.sushant.newsone.data.Keep
import com.sushant.newsone.data.MonthWorker
import com.sushant.newsone.data.PdfExport
import com.sushant.newsone.data.QuizType
import com.sushant.newsone.data.ReaderFont
import com.sushant.newsone.data.Reminders
import com.sushant.newsone.data.Settings
import com.sushant.newsone.data.SourceState
import com.sushant.newsone.data.Streak
import com.sushant.newsone.data.ThemeMode
import com.sushant.newsone.data.WeeklyBackup
import com.sushant.newsone.data.today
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

/** Home's slim progress bar. */
data class DayProgress(val read: Int = 0, val total: Int = 0, val quiz: String? = null, val streak: Int = 0)

/** State of the running fetch, for pull-to-refresh and the first-launch screen. */
data class FetchState(val running: Boolean = false, val step: String = "", val lastNew: Int? = null)

/** App-wide state. Saves run in viewModelScope (never a dialog's scope, which dies on dismiss). */
@OptIn(ExperimentalCoroutinesApi::class)
class AppVm(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    val repo = app.repo

    val settings: StateFlow<Settings> = app.settings.flow
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())

    /** Re-read "today" when the app comes back (date-bound screens refresh after midnight). */
    private val day = MutableStateFlow(today())
    val todayFlow: StateFlow<Long> = day
    fun refreshDay() { day.value = today() }

    // ---------- home ----------
    val topic = MutableStateFlow("")
    private val limit = MutableStateFlow(PAGE)
    fun loadMore() { limit.value += PAGE }

    val feed: StateFlow<List<Item>?> = combine(topic, limit) { t, l -> t to l }
        .flatMapLatest { (t, l) -> repo.observeFeed(t, l) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    val progress: StateFlow<DayProgress> = day.flatMapLatest { d ->
        combine(repo.observeCount(d), repo.observeReadCount(d), repo.observeResults(20), repo.observeStudyDays(d - 400)) { total, read, results, days ->
            val q = results.firstOrNull { it.day == d && it.type == QuizType.TODAY.key }
            val studied = days.filter { it.readAll || it.quizDone }.map { it.day }.toSet()
            DayProgress(read, total, q?.let { "${it.score}/${it.total}" }, Streak.days(studied, d))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), DayProgress())

    val sources: StateFlow<List<SourceState>> = repo.observeSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    /** Sources that failed in their latest run (Home banner). */
    val failed: StateFlow<List<SourceState>> = sources.map { l -> l.filter { it.enabled && it.lastStatus == "failed" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    val fetch: StateFlow<FetchState> = WorkManager.getInstance(app).getWorkInfosForUniqueWorkFlow(FetchSchedule.NOW)
        .map { list ->
            val w = list.firstOrNull()
            when (w?.state) {
                WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> FetchState(true, w.progress.getString(FetchWorker.KEY_STEP).orEmpty())
                WorkInfo.State.SUCCEEDED -> FetchState(false, "", w.outputData.getInt(FetchWorker.KEY_NEW, 0))
                else -> FetchState(false)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), FetchState())

    val month: StateFlow<FetchState> = WorkManager.getInstance(app).getWorkInfosForUniqueWorkFlow(MonthWorker.WORK)
        .map { list ->
            val w = list.firstOrNull()
            when (w?.state) {
                WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> FetchState(true, w.progress.getString(MonthWorker.KEY_STEP).orEmpty())
                WorkInfo.State.SUCCEEDED -> FetchState(false, "", w.outputData.getInt(MonthWorker.KEY_NEW, 0))
                else -> FetchState(false)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), FetchState())

    fun refresh(only: String? = null) = FetchSchedule.now(app, if (settings.value.firstFetchDone) 2 else 7, only)
    fun downloadMonth(year: Int, month: Int) = MonthWorker.start(app, year, month)

    // ---------- items ----------
    fun markRead(i: Item) = viewModelScope.launch { repo.markRead(i) }
    fun setBookmark(id: Long, on: Boolean) = viewModelScope.launch { repo.setBookmark(id, on) }
    fun setNote(id: Long, note: String) = viewModelScope.launch { repo.setNote(id, note) }
    fun addHighlight(i: Item, phrase: String) = viewModelScope.launch { repo.addHighlight(i, phrase) }
    fun removeHighlight(i: Item, phrase: String) = viewModelScope.launch { repo.removeHighlight(i, phrase) }

    fun answerCard(c: com.sushant.newsone.data.FlashCard, knew: Boolean) = viewModelScope.launch { repo.answerCard(c, knew) }

    // ---------- sources ----------
    fun setSourceEnabled(s: SourceState, on: Boolean) = viewModelScope.launch { repo.setSourceEnabled(s, on) }
    fun reorder(ids: List<String>) = viewModelScope.launch { repo.reorder(ids) }

    // ---------- quiz ----------
    fun saveResult(type: QuizType, label: String, answers: List<AnswerIn>, ms: Long, done: (Long) -> Unit) = viewModelScope.launch {
        val id = repo.saveResult(type, label, answers, ms)
        Diagnostics.count(app, "quiz_finished")
        done(id)
    }

    // ---------- settings ----------
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { app.settings.setTheme(mode) }
    fun setPureBlack(on: Boolean) = viewModelScope.launch { app.settings.setPureBlack(on) }
    fun setDynamic(on: Boolean) = viewModelScope.launch { app.settings.setDynamic(on) }
    fun setAutoFetch(on: Boolean) = viewModelScope.launch {
        app.settings.setAutoFetch(on)
        FetchSchedule.schedule(app, on)
    }
    fun setKeep(k: Keep, custom: Int? = null) = viewModelScope.launch {
        app.settings.setKeep(k, custom)
        val s = app.settings.flow.first()
        repo.cleanup(s.keepDays)
    }
    fun setSummary(on: Boolean) = viewModelScope.launch { app.settings.setSummary(on) }
    fun setReminder(on: Boolean, minutes: Int? = null) = viewModelScope.launch {
        app.settings.setReminder(on, minutes)
        val s = app.settings.flow.first()
        Reminders.schedule(app, on, minutes ?: s.reminderMinutes)
    }
    fun setReader(scale: Float, spacing: Float, font: ReaderFont, screenOn: Boolean) = viewModelScope.launch { app.settings.setReader(scale, spacing, font, screenOn) }
    fun setWeeklyBackup(on: Boolean, folder: String?) = viewModelScope.launch {
        app.settings.setWeeklyBackup(on, folder)
        WeeklyBackup.schedule(app, on)
    }

    /** Last setup page: save the choices, start the first 7-day fetch and the automatic schedule. */
    fun finishSetup() = viewModelScope.launch {
        app.settings.setSetupDone(true)
        val s = app.settings.flow.first()
        FetchSchedule.schedule(app, s.autoFetch)
        FetchSchedule.now(app, 7)
    }

    fun export(uri: Uri, done: (Int) -> Unit) = viewModelScope.launch {
        val (text, n) = repo.exportJson()
        val ok = withContext(Dispatchers.IO) {
            runCatching { app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null }.getOrDefault(false)
        }
        done(if (ok) n else -1)
    }

    fun import(uri: Uri, done: (Int) -> Unit) = viewModelScope.launch {
        val text = withContext(Dispatchers.IO) {
            runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
        }
        done(if (text == null) -1 else repo.importJson(text))
    }

    fun exportPdf(uri: Uri, title: String, from: Long, to: Long, bookmarks: Boolean, done: (Boolean) -> Unit) = viewModelScope.launch {
        val list = repo.itemsForPdf(from, to, bookmarks)
        val ok = withContext(Dispatchers.IO) { PdfExport.write(app, uri, title, list) }
        done(ok)
    }

    private companion object {
        const val STOP_MS = 5_000L
        const val PAGE = 150
    }
}
