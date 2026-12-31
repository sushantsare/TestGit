package com.sushant.cueone.camera

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.sushant.cueone.App
import com.sushant.cueone.data.CamSettings
import com.sushant.cueone.data.Diagnostics
import com.sushant.cueone.data.KeyAction
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Phase {
    data object Idle : Phase
    data class Counting(val n: Int) : Phase
    data object Recording : Phase
}

/** A question the camera screen has to ask before it records. */
sealed interface Ask {
    data object Silence : Ask
    data class LowSpace(val minutes: Long) : Ask
}

enum class Note { SAVED, SAVED_EARLY, NOT_SAVED, NO_WIDE, VIDEO_GONE }

data class LastVideo(val uri: Uri, val thumb: Bitmap?, val seconds: Long, val takenAt: Long)

class CamVm(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    val cam = Cam(app)
    private val mics = Mics(app)
    private val quiet = app.quiet

    val settings: StateFlow<Settings> = app.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, app.settings.state.value ?: Settings())
    val micList: StateFlow<List<Mic>> = mics.changes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), mics.list())

    private val _phase = MutableStateFlow<Phase>(Phase.Idle)
    val phase: StateFlow<Phase> = _phase.asStateFlow()
    private val _seconds = MutableStateFlow(0L)
    val seconds: StateFlow<Long> = _seconds.asStateFlow()
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()
    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    private val _ask = MutableStateFlow<Ask?>(null)
    val ask: StateFlow<Ask?> = _ask.asStateFlow()
    private val _last = MutableStateFlow<LastVideo?>(null)
    val last: StateFlow<LastVideo?> = _last.asStateFlow()
    private val _notes = MutableSharedFlow<Note>(extraBufferCapacity = 4)
    val notes: SharedFlow<Note> = _notes.asSharedFlow()
    private val _backLine = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val backLine: SharedFlow<Unit> = _backLine.asSharedFlow()

    /** Counts takes: the script goes back to its top after each one. */
    private val _takes = MutableStateFlow(0)
    val takes: StateFlow<Int> = _takes.asStateFlow()

    /** The next key press is caught for "Add a button". */
    private val _learning = MutableStateFlow(false)
    val learning: StateFlow<Boolean> = _learning.asStateFlow()
    private val _learned = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val learned: Flow<Int> = _learned.asSharedFlow()

    private var onScreen = false
    private var opening: Job? = null
    private var metering: Job? = null
    private var counting: Job? = null
    private var stopWanted = false
    private var startedAt = 0L

    init { viewModelScope.launch { loadLast() } }

    fun granted(p: String) = ContextCompat.checkSelfPermission(app, p) == PackageManager.PERMISSION_GRANTED

    /** The camera screen is showing, or something it depends on changed. */
    fun show(owner: LifecycleOwner, s: CamSettings, list: List<Mic>) {
        onScreen = true
        if (_phase.value != Phase.Idle || !granted(Manifest.permission.CAMERA)) return
        val mic = Mics.choose(list, s.mic)
        opening?.cancel()
        opening = viewModelScope.launch {
            _locked.value = false
            stopMeter()
            mics.route(mic)
            cam.open(owner, s, mic)
            if (s.wide && !cam.info.value.wideWorks) {
                _notes.tryEmit(Note.NO_WIDE)
                app.settings.setCam(settings.value.cam.copy(wide = false))
            }
            startMeter(mic)
        }
    }

    fun hide() {
        onScreen = false
        stopOrCancel()
        opening?.cancel()
        metering?.cancel()
        cam.close()
        mics.unroute()
    }

    /** The app went to the background: Android takes the camera away, so finish the video properly. */
    fun background() {
        stopOrCancel()
        metering?.cancel()
    }

    fun foreground() {
        if (onScreen && _phase.value == Phase.Idle) startMeter(currentMic())
        viewModelScope.launch { loadLast() }
    }

    private fun currentMic() = Mics.choose(mics.list(), settings.value.cam.mic)

    @SuppressLint("MissingPermission")
    private fun startMeter(mic: Mic) {
        metering?.cancel()
        if (!onScreen || !granted(Manifest.permission.RECORD_AUDIO)) return
        metering = viewModelScope.launch { mics.meter(mic) { _level.value = it } }
    }

    private suspend fun stopMeter() {
        metering?.cancelAndJoin()
        metering = null
    }

    // ---------- recording

    fun recordPressed() {
        when (_phase.value) {
            Phase.Idle -> viewModelScope.launch {
                if (!cam.info.value.ready) return@launch
                val c = settings.value.cam
                val left = Logic.minutesLeft(withContext(Dispatchers.IO) { Cam.freeBytes() }, c.height, c.fps)
                if (left < LOW_MINUTES) _ask.value = Ask.LowSpace(left) else askSilence()
            }

            else -> stopOrCancel()
        }
    }

    fun recordAnyway() = viewModelScope.launch {
        _ask.value = null
        askSilence()
    }

    private suspend fun askSilence() {
        if (!quiet.allowed() && !app.settings.dndAsked()) _ask.value = Ask.Silence else countDown()
    }

    /** "Not now" records at once; "Allow" goes to Android's own page first, and he presses record again when back. */
    fun silenceAnswered(allow: Boolean) = viewModelScope.launch {
        app.settings.setDndAsked(true)
        _ask.value = null
        if (!allow) countDown()
    }

    fun dismissAsk() { _ask.value = null }

    private fun countDown() {
        if (_phase.value != Phase.Idle) return
        stopWanted = false
        _paused.value = false
        _seconds.value = 0
        _phase.value = Phase.Counting(COUNT)
        counting = viewModelScope.launch {
            quiet.on()
            for (n in COUNT downTo 1) {
                _phase.value = Phase.Counting(n)
                delay(COUNT_MS)
            }
            stopMeter() // one user of the microphone at a time
            val ok = cam.start(
                onStart = {
                    startedAt = SystemClock.elapsedRealtime()
                    _phase.value = Phase.Recording
                    Diagnostics.count(app, "recording_started")
                    Log.i(Mics.TAG, "recording started")
                    if (stopWanted) cam.stop()
                    viewModelScope.launch {
                        delay(ROUTE_CHECK_MS)
                        Log.i(Mics.TAG, "recording from ${mics.recordingFrom()?.key}")
                    }
                },
                onStatus = { s, l ->
                    _seconds.value = s
                    _level.value = l
                },
                onDone = ::finished,
            )
            if (!ok) {
                _notes.tryEmit(Note.NOT_SAVED)
                idle()
            }
        }
    }

    private fun stopOrCancel() {
        when (_phase.value) {
            is Phase.Counting -> {
                stopWanted = true // the recorder may already be starting
                counting?.cancel()
                cam.stop()
                idle()
            }

            Phase.Recording -> {
                // Stop is where Cancel was: a press in the first moment was meant for Cancel
                if (SystemClock.elapsedRealtime() - startedAt < CANCEL_MS) stopWanted = true
                cam.stop()
            }

            Phase.Idle -> Unit
        }
    }

    private fun finished(f: Finished) {
        when (f) {
            is Finished.Saved -> if (stopWanted) {
                // cancelled in the last moment of the countdown: he never wanted this one
                viewModelScope.launch(Dispatchers.IO) { runCatching { app.contentResolver.delete(f.uri, null, null) } }
            } else {
                Diagnostics.count(app, "video_saved")
                _notes.tryEmit(if (f.interrupted) Note.SAVED_EARLY else Note.SAVED)
                app.appScope.launch {
                    app.settings.setLastVideo(f.uri.toString())
                    loadLast()
                }
            }

            Finished.Nothing -> if (!stopWanted) _notes.tryEmit(Note.NOT_SAVED)
        }
        _takes.update { it + 1 }
        idle()
    }

    private fun idle() {
        _phase.value = Phase.Idle
        _level.value = 0f
        app.appScope.launch { quiet.off() }
        startMeter(currentMic())
    }

    // ---------- controls

    fun setCam(change: (CamSettings) -> CamSettings) = viewModelScope.launch { app.settings.setCam(change(settings.value.cam)) }

    fun nextZoom() {
        val i = cam.info.value
        cam.setZoom(Logic.nextZoom(cam.zoom.value, i.zoomMin, i.zoomMax))
    }

    fun toggleLock() {
        _locked.update { !it }
        cam.lock(_locked.value)
    }

    // ---------- volume keys and remote

    /** Buttons of a remote are kept apart from the phone's own volume keys, which send the same codes. */
    fun codeOf(e: KeyEvent): Int = if (e.device?.isExternal == true) e.keyCode + REMOTE else e.keyCode

    fun onKey(e: KeyEvent): Boolean {
        if (_learning.value) return learnKey(e)
        val a = settings.value.keys[codeOf(e)]
        if (a == null || !onScreen || _ask.value != null) return false
        val first = e.repeatCount == 0
        if (e.action == KeyEvent.ACTION_DOWN && (first || a in HELD)) act(a)
        return true
    }

    private fun learnKey(e: KeyEvent): Boolean {
        if (e.keyCode in NEVER) return false
        if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
            _learning.value = false
            _learned.tryEmit(codeOf(e))
        }
        return true
    }

    fun act(a: KeyAction) {
        when (a) {
            KeyAction.RECORD -> recordPressed()
            KeyAction.PAUSE -> _paused.update { !it }
            KeyAction.FASTER -> pace(ScriptLook.WPM_STEP)
            KeyAction.SLOWER -> pace(-ScriptLook.WPM_STEP)
            KeyAction.BACK_LINE -> _backLine.tryEmit(Unit)
        }
    }

    private fun pace(by: Int) = viewModelScope.launch {
        val l = settings.value.look
        app.settings.setLook(l.copy(wpm = (l.wpm + by).coerceIn(ScriptLook.WPM)))
    }

    fun canSilence(): Boolean = quiet.allowed()

    /** Settings needs to know what the camera can do, also before the camera was ever opened. */
    suspend fun look() = cam.look(settings.value.cam.front)

    fun learn(on: Boolean) { _learning.value = on }

    // ---------- the last video

    private suspend fun loadLast() {
        val s = app.settings.lastVideo()
        _last.value = if (s.isEmpty()) null else withContext(Dispatchers.IO) { read(s.toUri()) }
    }

    private fun read(uri: Uri): LastVideo? = runCatching {
        val cols = arrayOf(android.provider.MediaStore.Video.Media.DURATION, android.provider.MediaStore.Video.Media.DATE_ADDED)
        app.contentResolver.query(uri, cols, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return null
            val thumb = runCatching { app.contentResolver.loadThumbnail(uri, Size(THUMB, THUMB), null) }.getOrNull()
            LastVideo(uri, thumb, c.getLong(0) / SECOND_MS, c.getLong(1) * SECOND_MS)
        }
    }.getOrNull()

    fun deleteLast(onDone: () -> Unit) = viewModelScope.launch {
        val v = _last.value ?: return@launch
        withContext(Dispatchers.IO) { runCatching { app.contentResolver.delete(v.uri, null, null) } }
        app.settings.setLastVideo("")
        _last.value = null
        onDone()
    }

    fun shareIntent(v: LastVideo): Intent = Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM, v.uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).also { it.clipData = android.content.ClipData.newRawUri("", v.uri) }

    override fun onCleared() = hide()

    companion object {
        const val REMOTE = 10_000
        private const val CANCEL_MS = 600L
        private const val STOP_MS = 5_000L
        private const val COUNT = 3
        private const val COUNT_MS = 1_000L
        private const val ROUTE_CHECK_MS = 1_200L
        private const val LOW_MINUTES = 5L
        private const val THUMB = 256
        private const val SECOND_MS = 1_000L

        /** Goes on while the button is held. */
        private val HELD = setOf(KeyAction.FASTER, KeyAction.SLOWER)
        private val NEVER = setOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_APP_SWITCH)
    }
}
