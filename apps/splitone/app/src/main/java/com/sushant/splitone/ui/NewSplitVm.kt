package com.sushant.splitone.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.sushant.splitone.App
import com.sushant.splitone.data.Diagnostics
import com.sushant.splitone.data.PostTarget
import com.sushant.splitone.data.Split
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.media.Cut
import com.sushant.splitone.media.Probe
import com.sushant.splitone.media.SplitPlan
import com.sushant.splitone.media.SplitWorker
import com.sushant.splitone.media.Store
import com.sushant.splitone.media.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Probing {
    data object Loading : Probing
    data class Ready(val info: VideoInfo) : Probing
    data object Failed : Probing
}

/** The plan shown on Split setup for the current choices. */
data class PlanUi(val cuts: List<Cut>, val reencode: Boolean, val summary: SplitPlan.Summary, val bytesNeeded: Long)

/** Split setup: probes the source once, then re-plans as the part length / badge change (all choices survive process death). */
class NewSplitVm(application: Application, private val handle: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as App
    private var loadedUri: String? = null

    private val _probe = MutableStateFlow<Probing>(Probing.Loading)
    val probe: StateFlow<Probing> = _probe.asStateFlow()

    private val _thumb = MutableStateFlow<Bitmap?>(null)
    val thumb: StateFlow<Bitmap?> = _thumb.asStateFlow()

    val partSec: StateFlow<Int> = handle.getStateFlow(KEY_SEC, 0)
    val badge: StateFlow<Boolean> = handle.getStateFlow(KEY_BADGE, false)
    val target: StateFlow<String?> = handle.getStateFlow(KEY_TARGET, null)

    val plan: StateFlow<PlanUi?> = combine(_probe, partSec, badge) { p, sec, b ->
        if (p !is Probing.Ready || sec <= 0) return@combine null
        val partUs = sec * 1_000_000L
        val atKeys = if (p.info.copyable && !b) SplitPlan.atKeyframes(p.info.keyframesUs, p.info.durationUs, partUs) else null
        val reencode = atKeys == null
        val cuts = atKeys ?: SplitPlan.exact(p.info.durationUs, partUs)
        PlanUi(cuts, reencode, SplitPlan.summary(cuts, sec), SplitPlan.bytesNeeded(p.info.bytes, reencode))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun load(uri: String) {
        if (uri == loadedUri) return
        loadedUri = uri
        _probe.value = Probing.Loading
        viewModelScope.launch {
            val s = app.settings.flow.first()
            if (partSec.value <= 0) handle[KEY_SEC] = s.defaultPartSec
            if (target.value == null) handle[KEY_TARGET] = s.target.name
            val u = uri.toUri()
            val result = withContext(Dispatchers.IO) { runCatching { Probe.probe(app, u) } }
            _probe.value = result.fold({ Probing.Ready(it) }, {
                android.util.Log.w("SplitOne", "probe failed", it)
                Diagnostics.count(app, "probe_failed")
                Probing.Failed
            })
            _thumb.value = withContext(Dispatchers.IO) { runCatching { Probe.frame(app, u, maxPx = PREVIEW_PX) }.getOrNull() }
        }
    }

    fun setPartSec(sec: Int) { handle[KEY_SEC] = sec.coerceIn(SplitPlan.MIN_SEC, SplitPlan.MAX_SEC) }
    fun setBadge(on: Boolean) { handle[KEY_BADGE] = on }
    fun setTarget(t: PostTarget) { handle[KEY_TARGET] = t.name }

    fun freeBytes(): Long = Store.freeBytes(app)

    /** Splits that can be deleted to make space: fully posted first, then the oldest. */
    suspend fun deletable(): List<SplitWithParts> = app.db.splits().all()
        .sortedWith(compareByDescending<SplitWithParts> { it.allPosted }.thenBy { it.split.usedAt })

    /** Creates the split and its planned parts, starts the background work, returns the new id. */
    suspend fun start(): Long? {
        val p = (_probe.value as? Probing.Ready)?.info ?: return null
        val plan = plan.value ?: return null
        val uri = loadedUri ?: return null
        val sec = partSec.value
        val dao = app.db.splits()
        val id = dao.insert(
            Split(
                name = p.name, sourceUri = uri, durationMs = p.durationUs / 1000, sourceBytes = p.bytes,
                partSec = sec, badge = badge.value, target = target.value ?: PostTarget.WHATSAPP.name, reencode = plan.reencode,
            ),
        )
        dao.insertParts(SplitWorker.parts(app, id, plan.cuts))
        app.settings.setLastPartSec(sec)
        Diagnostics.count(app, if (plan.reencode) "split_reencode" else "split_copy")
        SplitWorker.start(app, id)
        return id
    }

    private companion object {
        const val KEY_SEC = "sec"
        const val KEY_BADGE = "badge"
        const val KEY_TARGET = "target"
        const val PREVIEW_PX = 720
    }
}
