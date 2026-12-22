package com.sushant.tarang.playback

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Pause fades out ([OUT_MS]) and then really pauses; resume fades in ([IN_MS]). Every pause and play a person asks for
 * goes through here (app, notification, lock screen, earphone button, widget). What Android does by itself (earphones
 * unplugged, a phone call) goes straight to [exo] and stays instant.
 * The buttons switch at once: while the sound fades out the player already says "paused".
 * Only one fade runs at a time, and it multiplies [base] (sleep timer / crossfade), so it never fights with those.
 */
@UnstableApi
open class FadePlayer(private val exo: ExoPlayer, private val scope: CoroutineScope, private val enabled: () -> Boolean,
                      private val onVolume: (Float) -> Unit = {}) : ForwardingPlayer(exo) {
    private val listeners = CopyOnWriteArraySet<Player.Listener>()
    private var job: Job? = null
    private var fade = 1f
    private var pausing = false
    /** Volume wanted by the sleep timer and crossfade. */
    var base = 1f
        set(v) { field = v; setVol() }

    private fun setVol() { val v = (base * fade).coerceIn(0f, 1f); if (exo.volume != v) exo.volume = v; onVolume(v) }

    override fun addListener(listener: Player.Listener) { listeners += listener; super.addListener(listener) }
    override fun removeListener(listener: Player.Listener) { listeners -= listener; super.removeListener(listener) }

    override fun getPlayWhenReady(): Boolean = !pausing && super.getPlayWhenReady()
    override fun isPlaying(): Boolean = !pausing && super.isPlaying()

    private fun tell(playing: Boolean) = listeners.forEach {
        it.onPlayWhenReadyChanged(playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST); it.onIsPlayingChanged(playing)
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) { if (playWhenReady) play() else pause() }

    override fun play() {
        when {
            pausing -> { job?.cancel(); pausing = false; tell(true); job = scope.launch { fadeTo(1f, IN_MS) } }      // changed their mind mid-fade
            exo.playWhenReady -> exo.play()
            // a song starting from its beginning is not a "resume": it starts at full volume
            !enabled() || exo.currentPosition < 500 || exo.playbackState == Player.STATE_ENDED -> { reset(); exo.play() }
            else -> {
                job?.cancel(); fade = 0f; setVol(); exo.play()
                job = scope.launch {
                    var waited = 0L
                    while (!exo.isPlaying && waited < 3000) { delay(STEP); waited += STEP }                          // still loading: wait silently
                    fadeTo(1f, IN_MS)
                }
            }
        }
    }

    override fun pause() {
        if (pausing) return
        if (!enabled() || !exo.isPlaying) { reset(); exo.pause(); return }
        job?.cancel(); pausing = true; tell(false)
        job = scope.launch {
            fadeTo(0f, OUT_MS)
            exo.pause(); pausing = false; fade = 1f; setVol()
        }
    }

    override fun stop() { reset(); super.stop() }

    /** Ends any fade at once: full volume, and a pause that was under way happens now. */
    fun reset() {
        job?.cancel(); job = null
        if (pausing) { exo.pause(); pausing = false }
        fade = 1f; setVol()
    }

    private suspend fun fadeTo(to: Float, fullMs: Long) {
        val from = fade
        val ms = fullMs * kotlin.math.abs(to - from)                  // from halfway it takes half the time
        val t0 = android.os.SystemClock.elapsedRealtime()
        while (true) {
            val k = if (ms <= 0f) 1f else ((android.os.SystemClock.elapsedRealtime() - t0) / ms).coerceIn(0f, 1f)
            fade = from + (to - from) * k; setVol()
            if (k >= 1f) return
            delay(STEP)
        }
    }

    companion object { const val IN_MS = 500L; const val OUT_MS = 250L; private const val STEP = 15L }
}
