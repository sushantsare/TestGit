package com.sushant.startersample.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sushant.startersample.App
import com.sushant.startersample.data.Diagnostics
import com.sushant.startersample.data.Item
import com.sushant.startersample.data.Settings
import com.sushant.startersample.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** App-wide state. Saves run in viewModelScope (never a dialog's scope, which dies on dismiss). */
class AppVm(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val dao = app.db.items()

    val settings: StateFlow<Settings> = app.settings.flow
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())

    val items: StateFlow<List<Item>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { app.settings.setTheme(mode) }
    fun setPureBlack(on: Boolean) = viewModelScope.launch { app.settings.setPureBlack(on) }
    fun finishSetup() = viewModelScope.launch { app.settings.setSetupDone(true) }

    fun save(title: String, note: String) = viewModelScope.launch {
        dao.upsert(Item(title = title.trim(), note = note.trim()))
        Diagnostics.count(app, "item_saved")
    }

    fun delete(item: Item) = viewModelScope.launch { dao.delete(item) }
    fun restore(item: Item) = viewModelScope.launch { dao.upsert(item) }

    private companion object { const val STOP_MS = 5_000L }
}

/** Form rules as pure functions (unit-tested). */
enum class TitleError { EMPTY, TOO_LONG }

object ItemRules {
    const val MAX_TITLE = 60
    fun titleError(title: String): TitleError? = when {
        title.isBlank() -> TitleError.EMPTY
        title.trim().length > MAX_TITLE -> TitleError.TOO_LONG
        else -> null
    }
}
