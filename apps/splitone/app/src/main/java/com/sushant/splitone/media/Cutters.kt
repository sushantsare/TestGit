@file:OptIn(UnstableApi::class)
@file:androidx.annotation.OptIn(markerClass = [UnstableApi::class])

package com.sushant.splitone.media

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.text.Spannable
import android.text.SpannableString
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Thrown when a file can't be copied as-is; the split then switches to re-made parts. */
class NotCopyable(cause: Throwable) : Exception(cause)

/**
 * Copies one part straight from the source (no re-encoding): full quality and fast. The part starts on a key
 * frame and ends right before the next part's key frame, so parts play back to back with nothing lost or repeated.
 */
object Remuxer {
    @SuppressLint("WrongConstant")
    fun cut(context: Context, uri: Uri, cut: Cut, rotation: Int, out: File, onProgress: (Float) -> Unit) {
        val ex = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            ex.setDataSource(context, uri, null)
            muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val map = HashMap<Int, Int>()
            var videoTrack = -1
            var maxSize = DEFAULT_BUFFER
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (!mime.startsWith("video/") && !mime.startsWith("audio/")) continue
                if (mime.startsWith("video/")) { if (videoTrack >= 0) continue; videoTrack = i }
                ex.selectTrack(i)
                if (f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) maxSize = maxOf(maxSize, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                map[i] = try { muxer.addTrack(f) } catch (e: RuntimeException) { throw NotCopyable(e) }
            }
            if (videoTrack < 0) throw NotCopyable(IllegalStateException("no video"))
            muxer.setOrientationHint(rotation)
            muxer.start()
            started = true
            val buf = ByteBuffer.allocate(maxSize)
            val info = MediaCodec.BufferInfo()
            ex.seekTo(cut.startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var videoDone = false
            val audioDone = HashSet<Int>()
            val audioTracks = map.keys - videoTrack
            var last = 0f
            while (true) {
                val size = ex.readSampleData(buf, 0)
                if (size < 0) break
                val t = ex.sampleTime
                val track = ex.sampleTrackIndex
                val sync = (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                if (track == videoTrack) {
                    if (t >= cut.endUs && sync) {
                        videoDone = true
                    }
                    if (!videoDone && t >= cut.startUs && t < cut.endUs) {
                        write(muxer, map[track]!!, buf, size, t - cut.startUs, sync, info)
                    }
                } else if (track in map) {
                    if (t >= cut.endUs) {
                        audioDone += track
                    } else if (t >= cut.startUs) {
                        write(muxer, map[track]!!, buf, size, t - cut.startUs, sync, info)
                    }
                }
                if (videoDone && audioDone.containsAll(audioTracks)) break
                val p = ((t - cut.startUs).toFloat() / cut.durationUs).coerceIn(0f, 1f)
                if (p - last > PROGRESS_STEP) { last = p; onProgress(p) }
                if (!ex.advance()) break
            }
            onProgress(1f)
        } catch (e: NotCopyable) {
            throw e
        } catch (e: IllegalArgumentException) {
            throw NotCopyable(e)
        } finally {
            runCatching { if (started) muxer?.stop() }
            runCatching { muxer?.release() }
            ex.release()
        }
    }

    private fun write(m: MediaMuxer, track: Int, buf: ByteBuffer, size: Int, timeUs: Long, sync: Boolean, info: MediaCodec.BufferInfo) {
        info.set(0, size, timeUs, if (sync) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
        m.writeSampleData(track, buf, info)
    }

    private const val DEFAULT_BUFFER = 2 * 1024 * 1024
    private const val PROGRESS_STEP = 0.02f
}

/**
 * Re-makes one part with Media3 Transformer (H.264 + AAC MP4): used when the part number badge is on, or when the
 * source can't be copied as-is (an unusual format, or key frames too far apart for the chosen length).
 */
object Reencoder {
    suspend fun cut(context: Context, uri: Uri, cut: Cut, badge: String?, out: File, onProgress: (Float) -> Unit) = withContext(Dispatchers.Main) {
        val clip = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(cut.startUs / 1000)
            .setEndPositionMs(cut.endUs / 1000)
            .build()
        val item = MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build()
        val effects = if (badge != null) Effects(emptyList(), listOf(OverlayEffect(ImmutableList.of<TextureOverlay>(badgeOverlay(badge))))) else Effects.EMPTY
        val edited = EditedMediaItem.Builder(item).setEffects(effects).build()
        val holder = ProgressHolder()
        var transformer: Transformer? = null
        val poll = launch {
            while (isActive) {
                val t = transformer
                if (t != null && t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress / PERCENT)
                delay(POLL_MS)
            }
        }
        try {
            suspendCancellableCoroutine { cont ->
                val tr = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (cont.isActive) cont.resume(Unit)
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            if (cont.isActive) cont.resumeWithException(exportException)
                        }
                    })
                    .build()
                transformer = tr
                cont.invokeOnCancellation { android.os.Handler(android.os.Looper.getMainLooper()).post { runCatching { tr.cancel() } } }
                tr.start(edited, out.path)
            }
        } finally {
            poll.cancel()
        }
        onProgress(1f)
    }

    /** "2/6" in white on a soft dark pill, bottom-right corner. */
    private fun badgeOverlay(text: String): TextOverlay {
        val s = SpannableString(" $text ")
        val all = Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        s.setSpan(ForegroundColorSpan(Color.WHITE), 0, s.length, all)
        s.setSpan(BackgroundColorSpan(BADGE_BG), 0, s.length, all)
        s.setSpan(AbsoluteSizeSpan(BADGE_TEXT_PX), 0, s.length, all)
        s.setSpan(StyleSpan(android.graphics.Typeface.BOLD), 0, s.length, all)
        val settings = StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(BADGE_ANCHOR, -BADGE_ANCHOR)
            .setOverlayFrameAnchor(1f, -1f)
            .build()
        return TextOverlay.createStaticTextOverlay(s, settings)
    }

    private const val PERCENT = 100f
    private const val POLL_MS = 300L
    private const val BADGE_BG = 0x8C000000.toInt()
    private const val BADGE_TEXT_PX = 44
    private const val BADGE_ANCHOR = 0.94f
}
