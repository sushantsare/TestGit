package com.sushant.cueone.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.cueone.App
import com.sushant.cueone.data.Diagnostics
import com.sushant.cueone.data.KeyAction
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.Script
import com.sushant.cueone.data.ScriptFile
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.data.ScriptRow
import com.sushant.cueone.data.Settings
import com.sushant.cueone.data.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Scripts and settings. Saves run in the app's scope, so leaving a screen never loses the last words. */
class AppVm(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val dao get() = app.db.scripts()
    private val saving = Mutex()

    val settings: StateFlow<Settings> = app.settings.flow
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())

    /** null until the list is read, so an empty message never flashes. */
    val scripts: StateFlow<List<ScriptRow>?> = app.db.scripts().observeRows().map<List<ScriptRow>, List<ScriptRow>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    fun script(id: Long): Flow<Script?> = dao.observe(id)
    suspend fun byId(id: Long): Script? = dao.byId(id)

    /** Saves the editor's text. A new script gets its id here; an emptied one is removed. Returns the id, or 0. */
    suspend fun save(id: Long, title: String, body: String): Long = withContext(app.appScope.coroutineContext) {
        saving.withLock {
            val old = if (id > 0) dao.byId(id) else null
            if (title.isBlank() && body.isBlank()) {
                if (old != null) dao.delete(id)
                return@withLock 0L
            }
            if (old != null && old.title == title && old.body == body) return@withLock id
            dao.put(Script(id = id.coerceAtLeast(0), title = title, body = body, words = Logic.words(body), updatedAt = System.currentTimeMillis()))
        }
    }

    fun saveLater(id: Long, title: String, body: String) { app.appScope.launch { save(id, title, body) } }

    /** Deletes at once and hands back what Undo needs. */
    fun delete(id: Long, onDeleted: (undo: () -> Unit) -> Unit) = viewModelScope.launch {
        val s = dao.byId(id) ?: return@launch
        dao.delete(id)
        onDeleted { app.appScope.launch { dao.put(s) } }
    }

    fun open(uri: Uri, onResult: (id: Long, problem: ScriptFile.Problem?) -> Unit) = viewModelScope.launch {
        when (val r = withContext(Dispatchers.IO) { ScriptFile.read(app, uri) }) {
            is ScriptFile.Result.Ok -> {
                Diagnostics.count(app, "file_opened")
                onResult(save(0, r.title, r.body), null)
            }

            is ScriptFile.Result.Failed -> onResult(0, r.why)
        }
    }

    fun setLook(change: (ScriptLook) -> ScriptLook) = viewModelScope.launch { app.settings.setLook(change(settings.value.look)) }
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { app.settings.setTheme(mode) }
    fun setPureBlack(on: Boolean) = viewModelScope.launch { app.settings.setPureBlack(on) }
    fun finishSetup() = viewModelScope.launch { app.settings.setSetupDone(true) }

    /** [action] null removes the button (the phone's volume keys go back to changing the volume). */
    fun setKey(code: Int, action: KeyAction?) = viewModelScope.launch {
        val k = settings.value.keys
        app.settings.setKeys(if (action == null) k - code else k + (code to action))
    }

    private companion object { const val STOP_MS = 5_000L }
}
