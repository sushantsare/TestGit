package com.sushant.omr.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.omr.App
import com.sushant.omr.data.Diagnostics
import com.sushant.omr.data.Draft
import com.sushant.omr.data.Finished
import com.sushant.omr.data.NewTest
import com.sushant.omr.data.Settings
import com.sushant.omr.data.Sheet
import com.sushant.omr.data.SheetPdf
import com.sushant.omr.data.TestRow
import com.sushant.omr.data.ThemeMode
import com.sushant.omr.ui.theme.AppMotion
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** App-wide state. The running test itself lives in the engine, which outlives every screen. */
class AppVm(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val dao = app.db.tests()
    private val engine = app.engine

    val settings: StateFlow<Settings> = app.settings.flow
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())
    val live: StateFlow<Sheet?> = engine.live
    val ready: StateFlow<Boolean> = engine.ready
    val finished: SharedFlow<Finished> = engine.finished

    /** null until the list is read, so an empty message never flashes. */
    val past: StateFlow<List<TestRow>?> = dao.observePast().map<List<TestRow>, List<TestRow>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    /** A submitted sheet; null when it does not exist (yet). */
    fun sheet(id: Long): Flow<Sheet?> = dao.observe(id).map { t ->
        t?.takeIf { it.submittedAt != null }?.let { Sheet(it, dao.answers(id).associate { a -> a.q to a.choice }, dao.marks(id).map { m -> m.q }.toSet()) }
    }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { app.settings.setTheme(mode) }
    fun setPureBlack(on: Boolean) = viewModelScope.launch { app.settings.setPureBlack(on) }
    fun finishSetup() = viewModelScope.launch { app.settings.setSetupDone(true) }
    fun setOneView(on: Boolean) = viewModelScope.launch { app.settings.setOneView(on) }
    fun setName(v: String) = viewModelScope.launch { app.settings.setName(v) }
    fun setSubject(v: String) = viewModelScope.launch { app.settings.setSubject(v) }
    fun setPaperSet(v: String) = viewModelScope.launch { app.settings.setPaperSet(v) }
    fun setQuestions(v: Int) = viewModelScope.launch { app.settings.setQuestions(v) }
    fun setOptions(v: Int) = viewModelScope.launch { app.settings.setOptions(v) }
    fun setMinutes(v: Int) = viewModelScope.launch { app.settings.setMinutes(v) }

    suspend fun askedNotifications(): Boolean = app.settings.askedNotifications()
    fun setAskedNotifications() = viewModelScope.launch { app.settings.setAskedNotifications(true) }

    fun remaining(): Long = engine.remaining()

    fun start(d: Draft, name: String, subject: String): Boolean {
        val ok = engine.start(NewTest(name.trim(), d.paperSet, subject.trim(), d.questions, d.options, d.minutes))
        if (ok) {
            Diagnostics.count(app, "test_started")
            viewModelScope.launch {
                app.settings.setName(name.trim())
                app.settings.setSubject(subject.trim())
            }
        }
        return ok
    }

    /** One question at a time: shows the filled answer for a moment, then moves on, unless he went elsewhere meanwhile. */
    fun fillAndAdvance(k: Int) {
        val q = live.value?.test?.cursor ?: return
        if (!engine.fill(q, k, toggle = true)) return
        viewModelScope.launch {
            delay(AppMotion.NEXT_QUESTION_MS)
            val now = live.value
            if (now != null && now.test.cursor == q && now.answers[q] == k) engine.moveTo(q + 1)
        }
    }

    fun fill(q: Int, k: Int, toggle: Boolean): Boolean = engine.fill(q, k, toggle)
    fun mark(q: Int) = engine.mark(q)
    fun moveTo(q: Int) = engine.moveTo(q)
    fun pause() { engine.pause() }
    fun resume() = engine.resume()
    fun submit() = engine.submit()
    fun discard() = engine.discard()

    suspend fun pdf(sheet: Sheet): File = withContext(Dispatchers.IO) { SheetPdf(app).create(sheet) }

    suspend fun pdf(id: Long): File? = withContext(Dispatchers.IO) {
        val t = dao.byId(id) ?: return@withContext null
        SheetPdf(app).create(Sheet(t, dao.answers(id).associate { it.q to it.choice }, dao.marks(id).map { it.q }.toSet()))
    }

    private companion object { const val STOP_MS = 5_000L }
}
