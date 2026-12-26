package com.sushant.vidone.playback

import android.content.Context
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.media3.common.*
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import com.sushant.vidone.data.*
import com.sushant.vidone.data.trackMemoryStore
import java.io.File
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*

/** Something to play: a phone file, a link or a file on a shared folder. */
data class PlayItem(
    val key: String,
    val uri: String,
    val title: String,
    val folder: String = "",
    val durationMs: Long = 0,
    val isStream: Boolean = false,
)

data class TrackOption(val group: Int, val track: Int, val label: String, val selected: Boolean, val supported: Boolean)

data class PlayerUi(
    val item: PlayItem? = null,
    val index: Int = 0,
    val count: Int = 0,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val speed: Float = 1f,
    val videoW: Int = 0,
    val videoH: Int = 0,
    val error: String? = null,
    val canTrySoftware: Boolean = false,
    val ended: Boolean = false,
    val audioTracks: List<TrackOption> = emptyList(),
    val textTracks: List<TrackOption> = emptyList(),
    val externalSubs: List<String> = emptyList(), // file names
    val externalSel: Int = -1,
    val embeddedTextOn: Boolean = false,
    val subtitle: String = "",
    val subDelayMs: Long = 0,
    val audioDelayMs: Long = 0,
    val ab: AbLoop = AbLoop(),
    val sleepEndsAt: Long = 0,
    val sleepEndOfVideo: Boolean = false,
    val skipSilence: Boolean = false,
    val repeatOne: Boolean = false,
    /** The user tapped Cancel on the "Up next" card: this video won't move on by itself. */
    val autoNextCancelled: Boolean = false,
    val audioNotice: String? = null,
    val boostPct: Int = 100,
    /** This video plays with the backup engine (VLC): the few things it can't do are hidden. */
    val backupEngine: Boolean = false,
)

/**
 * The one player of the app, shared by the full-screen player, picture-in-picture, the pop-up window
 * and background play. Keeps a simple queue (the folder or list), remembers where each video stopped,
 * and runs the A-B loop, subtitles (with delay), sleep timer, sound effects and audio sync.
 *
 * Two engines behind one interface: ExoPlayer plays everything it can; the moment it can't open a file, or can't play
 * its picture or its sound, [VlcPlayer] takes over at the same position without asking. The choice is remembered per
 * video, so the next time it opens with the right engine at once.
 */
@UnstableApi
class Engine(private val context: Context, private val repo: Repo, private val prefs: Prefs, private val usb: UsbStore, private val scope: CoroutineScope) {
    private val _player = MutableStateFlow<Player?>(null)
    val playerFlow: StateFlow<Player?> = _player
    private val exo: ExoPlayer? get() = _player.value as? ExoPlayer
    private val vlc: VlcPlayer? get() = _player.value as? VlcPlayer
    val player: Player get() = _player.value ?: build().also { _player.value = it }

    /** True while the pop-up window shows the video. */
    val popupActive = MutableStateFlow(false)

    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui
    private fun set(f: (PlayerUi) -> PlayerUi) { _ui.value = f(_ui.value) }

    private var queue: List<PlayItem> = emptyList()
    private var index = 0
    private var cues: List<Cue> = emptyList()
    private var embeddedCue = ""
    private var tickJob: Job? = null
    private var lastSave = 0L
    private var lastTick = 0L
    private var watchMs = 0L
    private var counted = false
    private var useVlc = false
    private var openJob: Job? = null
    private var eq: Equalizer? = null
    private var loud: LoudnessEnhancer? = null

    private var needsRebuild = false

    /** Decoder or skip-step settings changed: build a fresh player the next time something is opened. */
    fun rebuildIfIdle() { needsRebuild = true }
    fun rebuildSeekIncrements() { needsRebuild = true }

    /** Called by the UI when the user picks something to play. */
    fun open(items: List<PlayItem>, start: Int, startPositionMs: Long? = null) {
        if (items.isEmpty()) return
        releaseJob?.cancel() // the last video was closed a moment ago: its clean-up must not close this one
        saveNow()
        if (needsRebuild) { needsRebuild = false; if (_player.value != null) { useVlc = _player.value is VlcPlayer; rebuild() } }
        queue = items; index = start.coerceIn(0, items.lastIndex)
        set { PlayerUi(boostPct = it.boostPct, skipSilence = it.skipSilence, sleepEndsAt = it.sleepEndsAt, sleepEndOfVideo = it.sleepEndOfVideo, audioDelayMs = it.audioDelayMs) }
        load(startPositionMs)
    }

    // ------------------------------------------------------------------ track memory (per video)

    /** The audio and subtitle track the user picked for each video, restored when that video plays again. */
    // Preferences DataStore (no SharedPreferences in app code); kept in memory so the player reads it at once
    private val trackMemory = java.util.concurrent.ConcurrentHashMap<String, String>()
    init {
        scope.launch {
            context.trackMemoryStore.data.collect { p -> p.asMap().forEach { (k, v) -> if (v is String) trackMemory[k.name] = v } }
        }
    }

    /** True when this video plays with the backup engine (Details). */
    fun usesBackup(key: String) = trackMemory["engine|$key"] == "vlc"
    private var restoredFor: String? = null
    private fun remember(kind: String, value: String) {
        val key = current?.key ?: return
        val k = "$kind|$key"
        trackMemory[k] = value
        scope.launch { context.trackMemoryStore.edit { it[androidx.datastore.preferences.core.stringPreferencesKey(k)] = value } }
    }
    private fun forget(kind: String) {
        val k = "$kind|${current?.key ?: return}"
        trackMemory.remove(k)
        scope.launch { context.trackMemoryStore.edit { it.remove(androidx.datastore.preferences.core.stringPreferencesKey(k)) } }
    }
    private fun recalled(kind: String): String? = current?.key?.let { trackMemory["$kind|$it"] }

    val hasItem get() = queue.isNotEmpty()
    val current: PlayItem? get() = queue.getOrNull(index)

    /** Which engine opens this video: what worked last time, else ExoPlayer ("Software" in Settings starts with VLC). */
    private fun wantsVlc(): Boolean = when (recalled("engine")) {
        "vlc" -> true
        "exo" -> false
        else -> prefs.now.decoder == Decoder.SW
    }

    private fun load(startPositionMs: Long? = null, vlcNow: Boolean = wantsVlc()) {
        val item = queue.getOrNull(index) ?: return
        openJob?.cancel()
        counted = false
        restoredFor = null
        cues = emptyList(); embeddedCue = ""
        set {
            it.copy(item = item, index = index, count = queue.size, error = null, canTrySoftware = false, ended = false, ab = AbLoop(), autoNextCancelled = false,
                externalSubs = emptyList(), externalSel = -1, embeddedTextOn = false, subtitle = "", subDelayMs = 0, audioNotice = null, positionMs = 0, durationMs = item.durationMs,
                audioTracks = emptyList(), textTracks = emptyList(), backupEngine = vlcNow)
        }
        if (vlcNow && !VlcLib.ready) {
            // first use of the backup engine: read its library off the main thread, then open
            set { it.copy(buffering = true) }
            _player.value?.pause()
            openJob = scope.launch {
                val ok = withContext(Dispatchers.IO) { runCatching { VlcLib.get(context) }.isSuccess }
                openNow(item, startPositionMs, vlcNow = ok)
            }
        } else {
            openNow(item, startPositionMs, vlcNow)
        }
    }

    private fun openNow(item: PlayItem, startPositionMs: Long?, vlcNow: Boolean) {
        if (vlcNow != (_player.value is VlcPlayer) || _player.value == null) {
            useVlc = vlcNow
            rebuild()
        }
        set { it.copy(backupEngine = vlcNow) }
        val p = player
        val mi = MediaItem.Builder().setUri(item.uri.toUri()).setMediaId(item.key)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(item.title).setArtist(Fmtx.folderLabel(item)).build())
        val lower = item.uri.lowercase()
        when {
            ".m3u8" in lower -> mi.setMimeType(MimeTypes.APPLICATION_M3U8)
            ".mpd" in lower -> mi.setMimeType(MimeTypes.APPLICATION_MPD)
        }
        p.setMediaItem(mi.build())
        p.prepare()
        p.playWhenReady = true
        fadeIn()
        openJob = scope.launch {
            val st = withContext(Dispatchers.IO) { repo.dao.state(item.key) }
            setSpeed(if ((st?.speed ?: 0f) > 0f && st?.speed != 1f) st!!.speed else prefs.now.defaultSpeed)
            val pos = startPositionMs ?: if (prefs.now.resume && st != null) Fmt.resumeFrom(st.positionMs, st.durationMs) else 0L
            if (pos > 0) p.seekTo(pos)
            loadSidecars(item)
        }
        startTicker()
    }

    /**
     * ExoPlayer can't play this video (or its picture, or its sound): carry on with the backup engine from the same
     * spot. "Phone only" in Settings is the user's own choice, so there it stays an error with a button.
     */
    private fun switchToBackup(): Boolean {
        if (_player.value is VlcPlayer || prefs.now.decoder == Decoder.HW) return false
        val at = _ui.value.positionMs.takeIf { it > 0 }
        Diagnostics.count(context, "backup_engine")
        remember("engine", "vlc")
        load(at, vlcNow = true)
        return true
    }

    /**
     * ExoPlayer leaves out tracks it doesn't know at all (WMA sound in an MKV, an old picture format in an AVI), which
     * would look like a silent or black video. When one side is missing, ask VLC what is really inside, once per file.
     */
    private var missingChecked: String? = null
    private fun checkMissing(item: PlayItem) {
        if (recalled("engine") != null || missingChecked == item.key || item.uri.startsWith("http") || item.uri.startsWith("rtsp")) return
        missingChecked = item.key
        scope.launch {
            val info = withContext(Dispatchers.IO) { VlcLib.probe(context, item.uri) }
            if (current?.key != item.key || _player.value is VlcPlayer) return@launch
            val hasV = exo?.currentTracks?.containsType(C.TRACK_TYPE_VIDEO) == true; val hasA = exo?.currentTracks?.containsType(C.TRACK_TYPE_AUDIO) == true
            // MPEG-1 and DVD files don't say what is inside until they play: sound without a picture goes to the backup engine
            if (info == null) { if (!hasV) switchToBackup(); return@launch }
            if ((info.video != null && !hasV) || (info.audio != null && !hasA)) switchToBackup() else remember("engine", "exo")
        }
    }

    /**
     * The phone's decoder accepted the video but never draws a frame (MPEG-1 on many phones): after 2.5 s of playing
     * with a visible screen and no picture, the backup engine takes over.
     */
    private var blindMs = 0L
    private fun checkPicture(dt: Long) {
        val p = exo ?: return
        val onScreen = screens > 0 && p.surfaceSize.width > 0 && p.surfaceSize.height > 0
        val drawn = (p.videoDecoderCounters?.renderedOutputBufferCount ?: 0) > 0
        if (!onScreen || drawn || !p.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) { blindMs = 0; return }
        blindMs += dt.coerceAtMost(1000)
        if (blindMs >= NO_PICTURE_MS) { blindMs = 0; set { it.copy(positionMs = (it.positionMs - NO_PICTURE_MS).coerceAtLeast(0)) }; switchToBackup() }
    }

    private fun loadSidecars(item: PlayItem) {
        if (!item.key.startsWith("/") && !UsbKey.isUsb(item.key)) return
        scope.launch {
            val files = sidecars(item).map { it.first }
            if (current?.key != item.key) return@launch
            set { it.copy(externalSubs = files) }
            val saved = recalled("text")
            when {
                saved == "off" || saved?.startsWith("emb:") == true -> Unit // the user chose no file subtitles for this video
                saved?.startsWith("ext:") == true -> selectExternal(saved.removePrefix("ext:").toIntOrNull()?.takeIf { it in files.indices } ?: 0, save = false)
                files.isNotEmpty() -> selectExternal(0, save = false)
            }
        }
    }

    /** Subtitle files next to the video (on the phone or on its USB drive): name and how to read it. */
    private suspend fun sidecars(item: PlayItem): List<Pair<String, () -> String>> = if (UsbKey.isUsb(item.key)) {
        usb.subtitles(item.key).map { e -> e.name to { usb.readText(e.uri).orEmpty() } }
    } else {
        withContext(Dispatchers.IO) { Scanner.sidecarSubtitles(item.key) }.map { f -> f.name to { f.readText() } }
    }

    init {
        // the drive was pulled out while its video plays: keep the place, then leave the player
        scope.launch {
            usb.removed.collect { id ->
                val key = current?.key ?: return@collect
                if (!UsbKey.isUsb(key) || UsbKey.drive(key) != id) return@collect
                saveNow()
                _player.value?.pause()
                set { it.copy(error = null, buffering = false, ended = true) }
                if (screens == 0 && !popupActive.value) release()
            }
        }
    }

    fun selectExternal(i: Int, save: Boolean = true) {
        val item = current ?: return
        if (save) remember("text", if (i < 0) "off" else "ext:$i")
        if (i < 0) { cues = emptyList(); set { it.copy(externalSel = -1) }; return }
        scope.launch {
            val (name, read) = sidecars(item).getOrNull(i) ?: return@launch
            cues = withContext(Dispatchers.IO) { runCatching { SubtitleParser.parse(name, read()) }.getOrDefault(emptyList()) }
            set { it.copy(externalSel = i, embeddedTextOn = false) }
            setTextTrackDisabled(true)
        }
    }

    /** Subtitles the user picked with the file picker. */
    fun loadSubtitleText(name: String, text: String) {
        cues = SubtitleParser.parse(name, text)
        set { it.copy(externalSubs = it.externalSubs + name, externalSel = it.externalSubs.size, embeddedTextOn = false) }
        setTextTrackDisabled(true)
    }

    fun selectEmbeddedText(opt: TrackOption?, save: Boolean = true) {
        val p = player
        if (save) remember("text", if (opt == null) "off" else "emb:${opt.group}:${opt.track}")
        if (opt == null) { setTextTrackDisabled(true); set { it.copy(embeddedTextOn = false) }; return }
        vlc?.let { v -> cues = emptyList(); v.selectText(opt.group); set { it.copy(externalSel = -1, embeddedTextOn = true) }; return }
        val g = p.currentTracks.groups.getOrNull(opt.group) ?: return
        cues = emptyList()
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, opt.track)).build()
        set { it.copy(externalSel = -1, embeddedTextOn = true) }
    }

    private fun setTextTrackDisabled(disabled: Boolean) {
        vlc?.let { if (disabled) it.selectText(-1); return }
        val p = player
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, disabled).build()
    }

    fun selectAudio(opt: TrackOption, save: Boolean = true) {
        val p = player
        if (save) remember("audio", "${opt.group}:${opt.track}")
        vlc?.let { it.selectAudio(opt.group); return }
        val g = p.currentTracks.groups.getOrNull(opt.group) ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, opt.track)).build()
    }

    // ------------------------------------------------------------------ controls
    fun playPause() { val p = player; if (p.isPlaying) p.pause() else { if (p.playbackState == Player.STATE_IDLE) p.prepare(); p.play(); fadeIn() } }
    fun pause() { _player.value?.pause() }
    fun seekTo(ms: Long) { val p = player; p.seekTo(ms.coerceIn(0, if (p.duration > 0) p.duration else Long.MAX_VALUE)); set { it.copy(ended = false, positionMs = ms.coerceAtLeast(0)) }; fadeIn() }

    /** Short volume rise on start and after a seek, so sound never starts with a jolt (Settings → Audio). */
    private var fadeJob: Job? = null
    fun fadeIn() {
        val p = _player.value ?: return
        if (!prefs.now.fadeIn) { p.volume = 1f; return }
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val steps = Fade.STEPS
            for (i in 0..steps) { p.volume = Fade.volumeAt(i, steps); delay(Fade.STEP_MS) }
        }
    }
    fun seekBy(ms: Long) = seekTo(player.currentPosition + ms)

    /** The video that plays after this one, if auto-next will move on (for the "Up next" card). */
    fun upNext(): PlayItem? = if (prefs.now.autoNext && !_ui.value.repeatOne && !_ui.value.autoNextCancelled) queue.getOrNull(index + 1) else null
    fun cancelAutoNext() = set { it.copy(autoNextCancelled = true) }

    fun next(): Boolean { if (index < queue.lastIndex) { saveNow(); index++; load(); return true }; return false }
    fun previous() { if (player.currentPosition > 5000 || index == 0) seekTo(0) else { saveNow(); index--; load() } }
    fun hasNext() = index < queue.lastIndex

    fun setSpeed(s: Float) {
        val v = (s * 100).roundToInt() / 100f
        player.playbackParameters = PlaybackParameters(v.coerceIn(0.25f, 4f))
        set { it.copy(speed = v) }
    }

    /** Temporary 2× while the screen is held; returns the speed to go back to. */
    fun holdFast(on: Boolean, back: Float) { player.playbackParameters = PlaybackParameters(if (on) 2f else back) }

    fun setSubDelay(ms: Long) = set { it.copy(subDelayMs = ms) }
    fun setAudioDelay(ms: Long) { AvSync.audioDelayUs = ms * 1000; vlc?.setAudioDelayUs(ms * 1000); set { it.copy(audioDelayMs = ms) } }
    fun setSkipSilence(on: Boolean) { exo?.skipSilenceEnabled = on; set { it.copy(skipSilence = on) } }
    fun setRepeatOne(on: Boolean) { player.repeatMode = if (on) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF; set { it.copy(repeatOne = on) } }
    fun abPoint() = set { it.copy(ab = it.ab.withPoint(player.currentPosition)) }
    fun abClear() = set { it.copy(ab = AbLoop()) }
    fun sleep(minutes: Int) = set { it.copy(sleepEndsAt = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0, sleepEndOfVideo = false) }
    fun sleepEndOfVideo() = set { it.copy(sleepEndsAt = 0, sleepEndOfVideo = true) }

    /** Try again from the error page: a fresh start with the usual engine order. */
    fun retry() { if (recalled("engine") != null) forget("engine"); missingChecked = null; load(_ui.value.positionMs.takeIf { it > 0 }) }
    fun clearError() = set { it.copy(error = null) }

    /** From the error page (only offered with "Phone only"): play this video with the backup engine. */
    fun trySoftwareDecoder() {
        remember("engine", "vlc")
        load(_ui.value.positionMs.takeIf { it > 0 }, vlcNow = true)
    }

    // ------------------------------------------------------------------ sound: equalizer + volume boost
    fun setBoost(pct: Int) {
        val v = pct.coerceIn(100, prefs.now.boostMax.coerceAtLeast(100))
        set { it.copy(boostPct = v) }
        applyFx()
    }

    fun eqInfo(): Equalizer? = eq

    fun applyFx() {
        val s = prefs.now
        runCatching {
            eq?.let { e ->
                e.enabled = s.eqEnabled
                if (s.eqEnabled) {
                    if (s.eqPreset >= 0 && s.eqPreset < e.numberOfPresets) {
                        e.usePreset(s.eqPreset.toShort())
                    } else {
                        s.eqBands.forEachIndexed { i, mb -> if (i < e.numberOfBands) e.setBandLevel(i.toShort(), mb.toShort()) }
                    }
                }
            }
        }
        runCatching {
            val pct = _ui.value.boostPct
            loud?.let { l ->
                val mb = if (pct > 100) (2000 * log10(pct / 100.0)).roundToInt() else 0
                l.setTargetGain(mb + (s.bassBoost / 10))
                l.enabled = mb > 0 || s.bassBoost > 0
            }
        }
    }

    private fun attachFx(sessionId: Int) {
        runCatching { eq?.release() }; runCatching { loud?.release() }
        eq = null; loud = null
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return
        eq = runCatching { Equalizer(0, sessionId) }.getOrNull()
        loud = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        applyFx()
    }

    // ------------------------------------------------------------------ player

    /** A new player keeps "Repeat one": the engine can change in the middle of a video. */
    private fun build(): Player = (if (useVlc) buildVlc() else buildExo()).also { if (_ui.value.repeatOne) it.repeatMode = Player.REPEAT_MODE_ONE }

    private fun buildVlc(): Player {
        val s = prefs.now
        val p = VlcPlayer(context, hardware = s.decoder != Decoder.SW, pauseOnUnplug = s.pauseOnUnplug, skipMs = s.doubleTapSec * 1000L)
        p.addListener(Listener())
        p.onTracks = { audio, text ->
            set {
                it.copy(audioTracks = audio.map { t -> TrackOption(t.id, 0, t.label, t.selected, true) }, textTracks = text.map { t -> TrackOption(t.id, 0, t.label, t.selected, true) },
                    embeddedTextOn = text.any { t -> t.selected })
            }
            restoreTracks()
        }
        scope.launch { attachFx(VlcLib.sessionId) }
        return p
    }

    private fun buildExo(): Player {
        val s = prefs.now
        val http = DefaultHttpDataSource.Factory().setUserAgent("VidOne/${com.sushant.vidone.BuildConfig.VERSION_NAME} (Android)").setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000).setReadTimeoutMs(30_000)
        val ds = SchemeDataSourceFactory(DefaultDataSource.Factory(context, http))
        val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
        val p = ExoPlayer.Builder(context, VpRenderersFactory(context, s.decoder))
            .setMediaSourceFactory(DefaultMediaSourceFactory(ds, extractors))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(s.pauseOnUnplug) // pause when headphones disconnect (setting)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(s.doubleTapSec * 1000L)
            .setSeekForwardIncrementMs(s.doubleTapSec * 1000L)
            .build()
        p.addListener(Listener())
        p.skipSilenceEnabled = _ui.value.skipSilence
        scope.launch { attachFx(p.audioSessionId) }
        return p
    }

    fun rebuild() {
        val old = _player.value
        val new = build()
        _player.value = new // screens and the notification move over first, then the old one goes
        old?.release()
    }

    private var releaseJob: Job? = null

    /** Player screens currently open; the player is only freed when none is. */
    var screens = 0

    /**
     * Leaving the player: pause and save NOW (instant), free the decoder a moment later on the next frame, so the
     * slow ExoPlayer/FFmpeg shutdown never blocks Back or the exit animation (that blocking showed up as a freeze).
     * Skipped if another player screen opened meanwhile or background play took over.
     */
    fun releaseLater(keepPlaying: () -> Boolean) {
        _player.value?.let { it.playWhenReady = false }
        saveNow()
        releaseJob?.cancel()
        releaseJob = scope.launch {
            delay(com.sushant.vidone.ui.theme.PlayerMotion.RELEASE_DELAY_MS)
            if (screens == 0 && !popupActive.value && !keepPlaying()) release()
        }
    }

    /** Free the player when nothing shows or plays it. */
    fun release() {
        saveNow()
        openJob?.cancel()
        tickJob?.cancel()
        runCatching { eq?.release() }; runCatching { loud?.release() }
        eq = null; loud = null
        _player.value?.release()
        _player.value = null
        queue = emptyList()
        set { PlayerUi() }
    }

    private inner class Listener : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            set { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                saveNow()
            } else if (!counted) { counted = true; Diagnostics.count(context, "videos_played") }
        }

        override fun onPlaybackStateChanged(state: Int) {
            set { it.copy(buffering = state == Player.STATE_BUFFERING) }
            if (state == Player.STATE_READY) set { it.copy(durationMs = player.duration.coerceAtLeast(0)) }
            if (state == Player.STATE_ENDED) {
                saveNow(ended = true)
                // the next video, or (nothing to play next) the end: the player screen then closes by itself
                val stopHere = _ui.value.sleepEndOfVideo || !prefs.now.autoNext || _ui.value.autoNextCancelled
                if (stopHere || !next()) {
                    set { it.copy(sleepEndOfVideo = false, ended = true) }
                    if (screens == 0 && !popupActive.value) release() // sound only, in the background: stop and clear the notification
                }
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            val w = (videoSize.width * videoSize.pixelWidthHeightRatio).roundToInt()
            set { it.copy(videoW = w, videoH = videoSize.height) }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) = attachFx(audioSessionId)

        override fun onCues(cueGroup: CueGroup) {
            embeddedCue = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n")
        }

        override fun onTracksChanged(tracks: Tracks) {
            val audio = mutableListOf<TrackOption>(); val text = mutableListOf<TrackOption>()
            var audioGroups = 0; var playableAudio = 0; var firstAudioMime: String? = null
            var videoGroups = 0; var playableVideo = 0
            tracks.groups.forEachIndexed { gi, g ->
                for (ti in 0 until g.length) {
                    val f = g.getTrackFormat(ti)
                    when (g.type) {
                        C.TRACK_TYPE_VIDEO -> { videoGroups++; if (g.isTrackSupported(ti, true)) playableVideo++ }

                        C.TRACK_TYPE_AUDIO -> {
                            audioGroups++; if (g.isTrackSupported(ti)) playableAudio++
                            if (firstAudioMime == null) firstAudioMime = f.sampleMimeType
                            audio += TrackOption(gi, ti, Fmtx.audioLabel(f, audio.size), g.isTrackSelected(ti), g.isTrackSupported(ti))
                        }

                        C.TRACK_TYPE_TEXT -> text += TrackOption(gi, ti, Fmtx.textLabel(f, text.size), g.isTrackSelected(ti), g.isTrackSupported(ti))
                    }
                }
            }
            if (_player.value is VlcPlayer || tracks.isEmpty) return // VLC reports its own tracks (onTracks)
            // sound without picture, or picture without sound, is not "playing": the backup engine takes the whole video
            if ((videoGroups > 0 && playableVideo == 0) || (audioGroups > 0 && playableAudio == 0)) { if (switchToBackup()) return }
            if (videoGroups == 0 || audioGroups == 0) current?.let { checkMissing(it) }
            val notice = if (audioGroups > 0 && playableAudio == 0) {
                "This audio (${Fmt.audioCodec(firstAudioMime)}) can't be played on this phone. The video keeps playing without sound."
            } else {
                null
            }
            set { it.copy(audioTracks = audio, textTracks = text, audioNotice = notice) }
            restoreTracks()
        }

        override fun onPlayerError(error: PlaybackException) {
            if (_player.value is VlcPlayer) {
                // both engines failed (or only VLC was asked): say so in plain words
                set { it.copy(error = Fmtx.bothFailed(current), canTrySoftware = false, isPlaying = false, buffering = false) }
                return
            }
            val formatProblem = error.errorCode in FORMAT_ERRORS
            if (formatProblem && switchToBackup()) return
            set { it.copy(error = Fmtx.errorMessage(error, current), canTrySoftware = formatProblem, isPlaying = false) }
        }
    }

    /** The audio and subtitle track picked for this video last time. */
    private fun restoreTracks() {
        val key = current?.key ?: return
        val audio = _ui.value.audioTracks; val text = _ui.value.textTracks
        if (restoredFor == key || (audio.isEmpty() && text.isEmpty())) return
        restoredFor = key
        fun pair(s: String?) = s?.split(':')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }
        pair(recalled("audio"))?.let { (g, t) -> audio.firstOrNull { it.group == g && it.track == t && it.supported && !it.selected }?.let { selectAudio(it, save = false) } }
        pair(recalled("text")?.takeIf { it.startsWith("emb:") }?.removePrefix("emb:"))
            ?.let { (g, t) -> text.firstOrNull { it.group == g && it.track == t }?.let { selectEmbeddedText(it, save = false) } }
    }

    // ------------------------------------------------------------------ ticking
    private fun startTicker() {
        if (tickJob?.isActive == true) return
        lastTick = SystemClock.elapsedRealtime()
        tickJob = scope.launch {
            while (isActive) {
                delay(200)
                val p = _player.value ?: continue
                val now = SystemClock.elapsedRealtime(); val dt = now - lastTick; lastTick = now
                val pos = p.currentPosition
                val u = _ui.value
                u.ab.check(pos)?.let { p.seekTo(it) }
                val sub = if (cues.isNotEmpty()) {
                    SubtitleParser.at(cues, pos, u.subDelayMs)
                } else if (u.embeddedTextOn) {
                    embeddedCue
                } else {
                    ""
                }
                set { it.copy(positionMs = pos, bufferedMs = p.bufferedPosition, durationMs = if (p.duration > 0) p.duration else it.durationMs, subtitle = sub) }
                if (p.isPlaying) {
                    watchMs += dt.coerceAtMost(1000); if (watchMs >= 60_000) { Diagnostics.count(context, "watch_minutes"); watchMs -= 60_000 }
                    if (now - lastSave > 5000) saveNow()
                    checkPicture(dt)
                }
                if (u.sleepEndsAt in 1..System.currentTimeMillis()) { p.pause(); set { it.copy(sleepEndsAt = 0) } }
            }
        }
    }

    fun saveNow(ended: Boolean = false) {
        val p = _player.value ?: return
        val item = current ?: return
        lastSave = SystemClock.elapsedRealtime()
        val dur = if (p.duration > 0) p.duration else item.durationMs
        val pos = if (ended) dur else p.currentPosition
        if (pos <= 0 && !ended) return
        val speed = _ui.value.speed
        scope.launch(Dispatchers.IO) {
            val old = repo.dao.state(item.key)
            val watched = ended || Fmt.isWatched(pos, dur) || (old != null && old.watched && pos >= old.positionMs)
            repo.dao.putState(PlayStateEntity(item.key, item.title, item.uri, pos, dur, System.currentTimeMillis(), watched, speed))
            if (item.isStream && item.uri.startsWith("http")) repo.dao.putUrl(UrlHistoryEntity(item.uri, item.title, System.currentTimeMillis()))
            com.sushant.vidone.widget.ContinueWidget.refresh(context)
        }
    }

    /** The current video's frame size, for automatic rotation. */
    val isLandscapeVideo get() = _ui.value.videoW >= _ui.value.videoH
}

/** Playing on screen this long without a single picture means the phone's decoder can't do it. */
private const val NO_PICTURE_MS = 2_500L

/** ExoPlayer errors that mean "this format is not for me" (never network, missing files, permission or DRM). */
private val FORMAT_ERRORS = setOf(
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED, PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED, PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK, PlaybackException.ERROR_CODE_UNSPECIFIED,
)

/** Labels and plain-word error messages. */
object Fmtx {
    fun folderLabel(item: PlayItem) = if (UsbKey.isUsb(item.folder)) {
        UsbKey.path(item.folder).substringAfterLast('/').ifEmpty { "USB drive" }
    } else if (item.folder.isNotEmpty()) {
        Fmt.folderName(item.folder)
    } else if (item.isStream) {
        "Link"
    } else {
        ""
    }

    private fun lang(f: Format): String {
        val l = f.language
        val name = if (l.isNullOrEmpty() || l == "und") "" else java.util.Locale.forLanguageTag(l).getDisplayLanguage(java.util.Locale.ENGLISH).ifEmpty { l }
        return listOfNotNull(f.label?.takeIf { it.isNotBlank() }, name.takeIf { it.isNotBlank() && f.label?.contains(it, true) != true }).joinToString(" · ")
    }

    fun audioLabel(f: Format, n: Int): String {
        val head = lang(f).ifEmpty { "Track ${n + 1}" }
        return listOf(head, Fmt.audioCodec(f.sampleMimeType), Fmt.channels(f.channelCount)).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    fun textLabel(f: Format, n: Int): String = lang(f).ifEmpty { "Subtitle ${n + 1}" }

    /** After the backup engine failed too: missing, no connection, or really broken. */
    fun bothFailed(item: PlayItem?): String = when {
        item != null && item.key.startsWith("/") && !File(item.key).exists() -> "This video file is missing. It may have been moved or deleted."
        item?.uri?.startsWith("smb") == true -> "Can't reach the computer, or this file can't be played."
        item?.isStream == true -> "This link can't be played. Check your internet and the link."
        else -> "This file can't be played. It is damaged, not finished downloading, or copy-protected."
    }

    fun errorMessage(e: PlaybackException, item: PlayItem?): String = when (e.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            if (item?.uri?.startsWith("smb") == true) "Can't reach the computer. Check it's on and on the same Wi-Fi." else "No connection. Check your internet and try again."

        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "The link isn't working (the website refused it)."

        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "This video file is missing. It may have been moved or deleted."

        PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "The app isn't allowed to open this file."

        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "This video file is damaged and can't be played."

        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> "This file type isn't supported."

        PlaybackException.ERROR_CODE_DRM_UNSPECIFIED, PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED, PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR ->
            "This video is copy-protected (DRM) and can only play in its own app."

        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
            "This phone can't decode this video's picture format."

        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODING_FAILED -> "The video decoder stopped."

        else -> "Couldn't play this video (${e.errorCodeName.removePrefix("ERROR_CODE_").lowercase().replace('_', ' ')})."
    }
}
