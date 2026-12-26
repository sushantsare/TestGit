package com.sushant.vidone.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ImageReader
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.view.TextureView
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.sushant.vidone.data.SmbPool
import com.sushant.vidone.data.Vault
import com.sushant.vidone.data.splitShare
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia

/**
 * The backup engine: VLC's own library (libVLC, LGPL 2.1). Loaded only when a video needs it, so the app's start and
 * normal playback don't pay for it.
 */
object VlcLib {
    @Volatile private var lib: LibVLC? = null

    /** VLC's sound goes through this audio session, so the equalizer and the volume boost work with it too. */
    @Volatile var sessionId = 0
        private set
    val ready get() = lib != null

    /** Creates the library on first use (reads a large native file: call it off the main thread). */
    @Synchronized
    fun get(context: Context): LibVLC = lib ?: run {
        val app = context.applicationContext
        sessionId = (app.getSystemService(Context.AUDIO_SERVICE) as AudioManager).generateAudioSessionId()
        val options = arrayListOf(
            "--no-sub-autodetect-file", // subtitle files next to a video are read by the app itself
            "--audio-time-stretch", // speed changes keep the pitch
            "--network-caching=1500",
            "--no-stats",
        )
        if (sessionId > 0) options += "--audiotrack-session-id=$sessionId"
        LibVLC(app, options).also { l ->
            l.setUserAgent("VidOne", "VidOne/${com.sushant.vidone.BuildConfig.VERSION_NAME} (Android)")
            lib = l
        }
    }

    /** What VLC finds inside a file: length, picture size and formats. Blocking; call it on IO. */
    data class Info(val durationMs: Long, val width: Int, val height: Int, val video: String?, val audio: String?)

    fun probe(context: Context, uri: String): Info? = runCatching {
        open(context, uri).use { src ->
            val m = src.media
            m.parse(if (uri.startsWith("http")) IMedia.Parse.ParseNetwork else IMedia.Parse.ParseLocal)
            var w = 0; var h = 0; var v: String? = null; var a: String? = null
            for (i in 0 until m.trackCount) {
                when (val t = m.getTrack(i)) {
                    is IMedia.VideoTrack -> if (v == null) { v = t.codec; w = t.width; h = t.height }
                    is IMedia.AudioTrack -> if (a == null) a = t.codec
                }
            }
            if (v == null && a == null) null else Info(m.duration.coerceAtLeast(0), w, h, v, a)
        }
    }.getOrNull()

    /** A media object plus the open file behind it (content:// links), closed together. */
    class Source(val media: Media, private val fd: AssetFileDescriptor?) : AutoCloseable {
        override fun close() {
            runCatching { media.release() }
            runCatching { fd?.close() }
        }
    }

    fun open(context: Context, uri: String): Source {
        val vlc = get(context)
        val u = uri.toUri()
        return when (u.scheme?.lowercase()) {
            null, "file" -> Source(Media(vlc, if (u.scheme == null) uri else u.path.orEmpty()), null)

            "content" -> {
                val fd = context.contentResolver.openAssetFileDescriptor(u, "r") ?: throw java.io.FileNotFoundException(uri)
                Source(Media(vlc, fd), fd)
            }

            "smb" -> smb(vlc, u)

            else -> Source(Media(vlc, u), null)
        }
    }

    /** The app's smb://<server id>/<path> links, with the saved computer's address and login. */
    private fun smb(vlc: LibVLC, u: Uri): Source {
        val server = u.host?.toLongOrNull()?.let { SmbPool.known[it] } ?: throw java.io.IOException(SmbPool.textRemoved)
        val (share, base) = splitShare(server.share)
        val path = Uri.decode(u.path.orEmpty().trim('/'))
        val full = if (base.isEmpty() || path.startsWith(base)) path else "$base/$path"
        val m = Media(vlc, "smb://${server.host}/${Uri.encode(share)}/${Uri.encode(full, "/")}".toUri())
        if (server.username.isNotEmpty()) {
            m.addOption(":smb-user=${server.username}")
            m.addOption(":smb-pwd=${Vault.decrypt(server.passwordEnc)}")
        }
        return Source(m, null)
    }

    /**
     * One frame of a file that Android itself can't read, for its thumbnail: plays it muted into an off-screen
     * picture and takes the first frame. Blocking (at most [timeoutMs]); call it on IO.
     */
    fun frame(context: Context, path: String, durationMs: Long, w: Int = 384, h: Int = 216, timeoutMs: Long = 5_000): Bitmap? {
        // VLC draws with or without an alpha channel, depending on the phone: the off-screen picture must match exactly
        for (format in intArrayOf(frameFormat, PixelFormat.RGBA_8888 + PixelFormat.RGBX_8888 - frameFormat)) {
            val mismatch = AtomicBoolean(false)
            val b = frame(context, path, durationMs, w, h, timeoutMs, format, mismatch)
            if (b != null) { frameFormat = format; return b }
            if (!mismatch.get()) return null
        }
        return null
    }

    @Volatile private var frameFormat = PixelFormat.RGBA_8888

    private fun frame(context: Context, path: String, durationMs: Long, w: Int, h: Int, timeoutMs: Long, format: Int, mismatch: AtomicBoolean): Bitmap? {
        val reader = ImageReader.newInstance(w, h, format, 3)
        val got = CountDownLatch(1)
        val out = AtomicReference<Bitmap?>()
        val thread = HandlerThread("frame").apply { start() }
        reader.setOnImageAvailableListener({ r ->
            if (out.get() != null || mismatch.get()) return@setOnImageAvailableListener
            try {
                r.acquireLatestImage()?.use { img ->
                    val p = img.planes[0]
                    val full = Bitmap.createBitmap(p.rowStride / p.pixelStride, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(p.buffer) }
                    out.set(Bitmap.createBitmap(full, 0, 0, w, h))
                    got.countDown()
                }
            } catch (_: UnsupportedOperationException) {
                mismatch.set(true); got.countDown()
            } catch (_: IllegalStateException) {
                got.countDown() // the reader was closed meanwhile
            }
        }, Handler(thread.looper))
        val src = runCatching { open(context, path) }.getOrNull() ?: run { reader.close(); thread.quitSafely(); return null }
        val mp = MediaPlayer(get(context))
        return try {
            src.media.addOption(":no-audio")
            src.media.addOption(":no-spu")
            if (durationMs > 20_000) src.media.addOption(":start-time=${durationMs / 10_000}")
            mp.media = src.media
            mp.vlcVout.setWindowSize(w, h)
            mp.vlcVout.setVideoSurface(reader.surface, null)
            mp.vlcVout.attachViews()
            mp.play()
            got.await(timeoutMs, TimeUnit.MILLISECONDS)
            out.get()
        } catch (_: Exception) {
            null
        } finally {
            runCatching { mp.stop() }
            runCatching { mp.vlcVout.detachViews() }
            runCatching { mp.release() }
            src.close()
            thread.quitSafely()
            reader.close()
        }
    }
}

/**
 * libVLC behind Media3's Player interface, so the player screen, the notification, picture-in-picture and the pop-up
 * window treat it exactly like the main engine.
 */
@UnstableApi
class VlcPlayer(
    private val context: Context,
    private val hardware: Boolean,
    private val pauseOnUnplug: Boolean,
    private val skipMs: Long,
) : SimpleBasePlayer(Looper.getMainLooper()) {
    data class Track(val id: Int, val label: String, val selected: Boolean)

    /** Sound and subtitle tracks, reported whenever they change. */
    var onTracks: ((audio: List<Track>, text: List<Track>) -> Unit)? = null

    private val mp = MediaPlayer(VlcLib.get(context))
    private var source: VlcLib.Source? = null
    private var item: MediaItem? = null
    private var state = Player.STATE_IDLE
    private var wantPlay = false
    private var error: PlaybackException? = null
    private var speed = 1f
    private var gain = 1f
    private var repeat = Player.REPEAT_MODE_OFF
    private var lengthMs = 0L
    private var pendingSeek = C.TIME_UNSET
    private var started = false
    private var size = VideoSize.UNKNOWN
    private var view: TextureView? = null
    private var released = false

    // ------------------------------------------------------------------ phone manners: focus, headphones, wake lock
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var resumeOnFocus = false
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE).build())
        .setOnAudioFocusChangeListener({ change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> { resumeOnFocus = false; pause() }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { resumeOnFocus = wantPlay; pause() }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> mp.volume = volumeOf(gain * DUCK)
                AudioManager.AUDIOFOCUS_GAIN -> { mp.volume = volumeOf(gain); if (resumeOnFocus) { resumeOnFocus = false; play() } }
            }
        }, Handler(Looper.getMainLooper())).build()
    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { if (pauseOnUnplug) pause() }
    }
    private var listening = false
    private val wake = (context.getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "vidone:backup").apply { setReferenceCounted(false) }

    private val layout = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> fit(v) }

    init {
        mp.setEventListener { e -> if (!released) onEvent(e) }
    }

    private fun volumeOf(v: Float) = (v * 100).toInt().coerceIn(0, 100)

    private fun onEvent(e: MediaPlayer.Event) {
        when (e.type) {
            MediaPlayer.Event.Buffering -> if (state != Player.STATE_ENDED) state = if (e.buffering < 100f) Player.STATE_BUFFERING else Player.STATE_READY

            MediaPlayer.Event.Playing -> {
                if (!started) {
                    started = true
                    mp.rate = speed
                    mp.volume = volumeOf(gain)
                    mp.setAudioDelay(AvSync.audioDelayUs)
                    if (pendingSeek != C.TIME_UNSET) mp.time = pendingSeek
                    // paused before the file was open
                    if (!wantPlay) mp.pause()
                }
                pendingSeek = C.TIME_UNSET
                state = Player.STATE_READY
                readSize(); reportTracks()
            }

            MediaPlayer.Event.LengthChanged -> lengthMs = e.lengthChanged

            MediaPlayer.Event.Vout, MediaPlayer.Event.ESSelected -> readSize()

            MediaPlayer.Event.ESAdded, MediaPlayer.Event.ESDeleted -> reportTracks()

            MediaPlayer.Event.EndReached -> if (repeat == Player.REPEAT_MODE_ONE) { restart(0); return } else { state = Player.STATE_ENDED; idle() }

            MediaPlayer.Event.EncounteredError -> fail()

            // the position moves on its own; only a late start or picture size (DVD files, OGV) needs announcing
            MediaPlayer.Event.TimeChanged, MediaPlayer.Event.PositionChanged -> {
                // time moves, so it plays: some files never report "buffered 100 %" and would keep the spinner forever
                val stuck = state == Player.STATE_BUFFERING && started
                if (stuck) state = Player.STATE_READY
                if (size == VideoSize.UNKNOWN) {
                    readSize()
                } else if (!stuck) {
                    return
                }
            }
        }
        invalidateState()
    }

    private fun fail() {
        error = PlaybackException("The backup engine can't open this", null, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED)
        state = Player.STATE_IDLE
        idle()
    }

    private fun readSize() {
        val t = mp.currentVideoTrack ?: return
        if (t.width <= 0 || t.height <= 0) return
        val turned = t.orientation in IMedia.VideoTrack.Orientation.LeftTop..IMedia.VideoTrack.Orientation.RightBottom
        val sar = if (t.sarNum > 0 && t.sarDen > 0) t.sarNum.toFloat() / t.sarDen else 1f
        size = if (turned) VideoSize(t.height, t.width, 1f / sar) else VideoSize(t.width, t.height, sar)
    }

    private fun reportTracks() {
        val a = mp.audioTrack; val s = mp.spuTrack
        onTracks?.invoke(
            mp.audioTracks.orEmpty().filter { it.id >= 0 }.map { Track(it.id, it.name, it.id == a) },
            mp.spuTracks.orEmpty().filter { it.id >= 0 }.map { Track(it.id, it.name, it.id == s) },
        )
    }

    fun selectAudio(id: Int) { mp.setAudioTrack(id); reportTracks() }

    /** -1 = off. VLC draws these subtitles into the picture itself. */
    fun selectText(id: Int) { mp.setSpuTrack(id); reportTracks() }
    fun setAudioDelayUs(us: Long) { mp.setAudioDelay(us) }

    /** The picture always fills the view: the view itself already has the video's (or the chosen) shape. */
    private fun fit(v: View) {
        if (v.width <= 0 || v.height <= 0) return
        mp.vlcVout.setWindowSize(v.width, v.height)
        mp.aspectRatio = "${v.width}:${v.height}"
        mp.scale = 0f
    }

    private fun attach(tv: TextureView) {
        detach()
        view = tv
        tv.addOnLayoutChangeListener(layout)
        mp.vlcVout.setVideoView(tv)
        mp.vlcVout.attachViews()
        fit(tv)
        if (started) mp.setVideoTrackEnabled(true)
    }

    private fun detach() {
        view?.removeOnLayoutChangeListener(layout)
        view = null
        if (mp.vlcVout.areViewsAttached()) {
            if (started && !released) mp.setVideoTrackEnabled(false) // sound goes on without a picture (background play)
            mp.vlcVout.detachViews()
        }
    }

    private fun startMedia(atMs: Long) {
        val it = item ?: return
        source?.close(); source = null
        error = null; started = false; size = VideoSize.UNKNOWN
        val src = runCatching { VlcLib.open(context, it.localConfiguration?.uri.toString()) }.getOrElse { fail(); return }
        source = src
        src.media.setHWDecoderEnabled(hardware, false)
        if (atMs > 0) src.media.addOption(":start-time=${atMs / 1000f}")
        mp.media = src.media
        state = Player.STATE_BUFFERING
        mp.play()
    }

    private fun restart(atMs: Long) {
        mp.stop()
        startMedia(atMs)
        busy()
        invalidateState()
    }

    private fun busy() {
        audio.requestAudioFocus(focus)
        if (!listening) {
            listening = true
            ContextCompat.registerReceiver(context, unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        if (!wake.isHeld) wake.acquire(WAKE_LIMIT_MS)
    }

    private fun idle() {
        if (listening) { listening = false; runCatching { context.unregisterReceiver(unplugged) } }
        if (wake.isHeld) wake.release()
        if (!resumeOnFocus) audio.abandonAudioFocusRequest(focus)
    }

    // ------------------------------------------------------------------ Media3 side
    override fun getState(): State {
        val b = State.Builder()
            .setAvailableCommands(COMMANDS)
            .setPlayWhenReady(wantPlay, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(if (item == null) Player.STATE_IDLE else state)
            .setPlayerError(if (state == Player.STATE_IDLE) error else null)
            .setPlaybackParameters(PlaybackParameters(speed))
            .setRepeatMode(repeat)
            .setVolume(gain)
            .setVideoSize(size)
            .setSeekBackIncrementMs(skipMs)
            .setSeekForwardIncrementMs(skipMs)
        item?.let {
            b.setPlaylist(listOf(MediaItemData.Builder(it.mediaId).setMediaItem(it).setIsSeekable(true)
                .setDurationUs(if (lengthMs > 0) lengthMs * 1000 else C.TIME_UNSET).build()))
            b.setContentPositionMs(PositionSupplier { position() })
        }
        return b.build()
    }

    private fun position(): Long = when {
        released -> 0L
        pendingSeek != C.TIME_UNSET -> pendingSeek
        state == Player.STATE_ENDED -> lengthMs
        else -> mp.time.coerceAtLeast(0)
    }

    override fun handleSetMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long): ListenableFuture<*> {
        if (state != Player.STATE_IDLE) mp.stop()
        item = mediaItems.firstOrNull()
        state = Player.STATE_IDLE; error = null; lengthMs = 0
        pendingSeek = if (startPositionMs > 0) startPositionMs else C.TIME_UNSET
        return done()
    }

    override fun handlePrepare(): ListenableFuture<*> {
        if (state == Player.STATE_IDLE && item != null) startMedia(if (pendingSeek != C.TIME_UNSET) pendingSeek else 0)
        return done()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        wantPlay = playWhenReady
        if (playWhenReady) {
            if (state == Player.STATE_ENDED) {
                restart(0)
            } else if (started) {
                mp.play()
            }
            busy()
        } else {
            if (started) mp.pause()
            idle()
        }
        return done()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        val to = if (positionMs == C.TIME_UNSET) 0 else positionMs.coerceAtLeast(0)
        if (state == Player.STATE_ENDED) {
            restart(to)
        } else if (started) {
            mp.time = to
        } else {
            pendingSeek = to
        }
        return done()
    }

    override fun handleSetPlaybackParameters(playbackParameters: PlaybackParameters): ListenableFuture<*> {
        speed = playbackParameters.speed
        if (started) mp.rate = speed
        return done()
    }

    override fun handleSetRepeatMode(repeatMode: Int): ListenableFuture<*> { repeat = repeatMode; return done() }

    override fun handleSetVolume(volume: Float, volumeOperationType: Int): ListenableFuture<*> {
        gain = volume
        if (started) mp.volume = volumeOf(volume)
        return done()
    }

    override fun handleSetVideoOutput(videoOutput: Any): ListenableFuture<*> {
        if (videoOutput is TextureView) attach(videoOutput)
        return done()
    }

    override fun handleClearVideoOutput(videoOutput: Any?): ListenableFuture<*> {
        if (videoOutput == null || videoOutput === view) detach()
        return done()
    }

    override fun handleStop(): ListenableFuture<*> {
        mp.stop(); state = Player.STATE_IDLE; started = false; idle()
        return done()
    }

    override fun handleRelease(): ListenableFuture<*> {
        released = true
        resumeOnFocus = false
        idle()
        onTracks = null
        mp.setEventListener(null)
        detach()
        val src = source; source = null
        // stopping VLC can take a moment: never on the main thread
        CLOSER.execute {
            runCatching { mp.stop() }
            runCatching { mp.release() }
            src?.close()
        }
        return done()
    }

    private fun done(): ListenableFuture<*> = Futures.immediateVoidFuture()

    private companion object {
        const val DUCK = 0.3f
        const val WAKE_LIMIT_MS = 6L * 60 * 60 * 1000
        val CLOSER = Executors.newSingleThreadExecutor()
        val COMMANDS: Player.Commands = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE, Player.COMMAND_PREPARE, Player.COMMAND_STOP, Player.COMMAND_RELEASE, Player.COMMAND_SET_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_DEFAULT_POSITION, Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM, Player.COMMAND_SEEK_BACK, Player.COMMAND_SEEK_FORWARD,
            Player.COMMAND_SET_SPEED_AND_PITCH, Player.COMMAND_SET_REPEAT_MODE, Player.COMMAND_GET_CURRENT_MEDIA_ITEM, Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA, Player.COMMAND_GET_VOLUME, Player.COMMAND_SET_VOLUME, Player.COMMAND_SET_VIDEO_SURFACE,
        ).build()
    }
}
