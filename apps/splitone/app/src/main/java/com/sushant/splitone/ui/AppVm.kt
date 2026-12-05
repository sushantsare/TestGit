package com.sushant.splitone.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.sushant.splitone.App
import com.sushant.splitone.R
import com.sushant.splitone.data.Diagnostics
import com.sushant.splitone.data.Part
import com.sushant.splitone.data.PostTarget
import com.sushant.splitone.data.Reminder
import com.sushant.splitone.data.Settings
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.data.ThemeMode
import com.sushant.splitone.media.Posting
import com.sushant.splitone.media.Reminders
import com.sushant.splitone.media.SplitPlan
import com.sushant.splitone.media.SplitWorker
import com.sushant.splitone.media.Store
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Parts handed to WhatsApp; on return SplitOne asks whether they posted (it can't tell by itself). */
data class AskPost(val splitId: Long, val partIds: List<Long>, val first: Int, val last: Int, val batch: Int? = null)

/** The "Post to" sheet. [splitId] null = the default in Settings; -1 = the split being set up. */
data class TargetSheet(val splitId: Long?, val notInstalled: PostTarget? = null)

/** App-wide state. Saves run in viewModelScope (never a dialog's scope, which dies on dismiss). */
class AppVm(application: Application, private val handle: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as App
    private val dao = app.db.splits()

    val settings: StateFlow<Settings> = app.settings.flow
        .stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())

    val splits: StateFlow<List<SplitWithParts>?> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    /** The split being posted: most recently used, finished splitting, with parts left to post. */
    val upNext: StateFlow<SplitWithParts?> = splits.map { l -> l?.let { upNextOf(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    /** Source video picked or shared in, waiting on the Split setup screen (survives process death). */
    val pendingSource: StateFlow<String?> = handle.getStateFlow(KEY_SOURCE, null)
    fun setSource(uri: Uri) {
        // keep access after a restart where the provider allows it (photo picker / documents)
        runCatching { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        handle[KEY_SOURCE] = uri.toString()
    }

    private val _ask = MutableStateFlow<AskPost?>(null)
    val ask: StateFlow<AskPost?> = _ask.asStateFlow()
    private var awaiting: AskPost? = null

    private val _target = MutableStateFlow<TargetSheet?>(null)
    val targetSheet: StateFlow<TargetSheet?> = _target.asStateFlow()

    private val _allPosted = MutableStateFlow<Long?>(null)
    val allPosted: StateFlow<Long?> = _allPosted.asStateFlow()

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { app.settings.setTheme(mode) }
    fun setPureBlack(on: Boolean) = viewModelScope.launch { app.settings.setPureBlack(on) }
    fun finishSetup() = viewModelScope.launch { app.settings.setSetupDone(true) }
    fun setLengthMode(mode: Int) = viewModelScope.launch { app.settings.setLengthMode(mode) }
    fun setDefaultTarget(t: PostTarget) = viewModelScope.launch { app.settings.setTarget(t) }
    fun setAppLock(on: Boolean) = viewModelScope.launch { app.settings.setAppLock(on) }
    fun setReminder(r: Reminder) = viewModelScope.launch {
        app.settings.setReminder(r)
        Reminders.schedule(app)
    }

    // ---------- posting

    /** Intent for the next part / a batch, or null when the target app isn't installed (the Post-to sheet opens). */
    fun postIntent(s: SplitWithParts, parts: List<Part>, batch: Int? = null): Intent? {
        if (parts.isEmpty()) return null
        val target = runCatching { PostTarget.valueOf(s.split.target) }.getOrDefault(PostTarget.WHATSAPP)
        if (!Posting.installed(app, target)) {
            _target.value = TargetSheet(s.split.id, notInstalled = target)
            return null
        }
        awaiting = AskPost(s.split.id, parts.map { it.id }, parts.first().idx, parts.last().idx, batch)
        viewModelScope.launch { dao.touch(s.split.id) }
        Diagnostics.count(app, if (parts.size > 1) "share_batch" else "post_part")
        return Posting.intent(app, parts.map { File(it.path) }, target, app.getString(R.string.post_chooser))
    }

    fun launchFailed() { awaiting = null }

    /** Called when SplitOne comes back to the front after a share. */
    fun returnedFromShare() {
        val a = awaiting ?: return
        awaiting = null
        _ask.value = a
    }

    fun answerPosted(yes: Boolean) {
        val a = _ask.value ?: return
        _ask.value = null
        if (!yes) return
        viewModelScope.launch {
            dao.setPosted(a.partIds, true, System.currentTimeMillis())
            if (a.batch != null) dao.setShareBatch(a.splitId, a.batch)
            afterPosting(a.splitId)
        }
    }

    fun setPosted(part: Part, posted: Boolean) = viewModelScope.launch {
        dao.setPosted(listOf(part.id), posted, if (posted) System.currentTimeMillis() else 0)
        if (posted) afterPosting(part.splitId) else Reminders.schedule(app)
    }

    private suspend fun afterPosting(splitId: Long) {
        val s = dao.get(splitId) ?: return
        if (s.allPosted) _allPosted.value = splitId
        Reminders.schedule(app)
    }

    fun dismissAllPosted() { _allPosted.value = null }

    // ---------- target sheet
    fun openTargetSheet(splitId: Long?) { _target.value = TargetSheet(splitId) }
    fun closeTargetSheet() { _target.value = null }
    fun chooseTarget(t: PostTarget, forNewSplit: (PostTarget) -> Unit) {
        val sheet = _target.value ?: return
        _target.value = null
        when (val id = sheet.splitId) {
            null -> setDefaultTarget(t)
            NEW_SPLIT -> forNewSplit(t)
            else -> viewModelScope.launch { dao.setTarget(id, t.name) }
        }
    }

    // ---------- managing splits
    fun deleteSplit(id: Long) = viewModelScope.launch {
        SplitWorker.cancel(app, id)
        dao.delete(id)
        withContext(Dispatchers.IO) { Store.delete(app, id) }
        Reminders.schedule(app)
    }

    fun deleteAll() = viewModelScope.launch {
        dao.all().forEach { SplitWorker.cancel(app, it.split.id) }
        dao.deleteAll()
        withContext(Dispatchers.IO) { Store.deleteAll(app) }
        Reminders.schedule(app)
    }

    fun retry(id: Long) = viewModelScope.launch {
        dao.setState(id, SplitState.SPLITTING.name, null)
        SplitWorker.start(app, id)
    }

    fun storageUsed(all: List<SplitWithParts>): Long = all.sumOf { it.bytes }

    fun split(id: Long): kotlinx.coroutines.flow.Flow<SplitWithParts?> = dao.observe(id)

    private companion object {
        const val STOP_MS = 5_000L
        const val KEY_SOURCE = "source"
    }
}

const val NEW_SPLIT = -1L

fun upNextOf(all: List<SplitWithParts>): SplitWithParts? =
    all.firstOrNull { it.split.state == SplitState.READY.name && it.total > 0 && !it.allPosted }

/** Plain-words part lengths used in copy. */
fun partSecLabel(sec: Int) = sec.coerceIn(SplitPlan.MIN_SEC, SplitPlan.MAX_SEC)
