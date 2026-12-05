package com.sushant.splitone.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

/** What SplitOne needs to know about a source video before cutting it. */
data class VideoInfo(
    val name: String,
    val durationUs: Long,
    val bytes: Long,
    val keyframesUs: List<Long>,
    val rotation: Int,
    /** false when the file can't be copied as-is into MP4 parts (then parts are re-made). */
    val copyable: Boolean,
)

object Probe {
    private val COPYABLE_VIDEO = setOf(
        MediaFormat.MIMETYPE_VIDEO_AVC, MediaFormat.MIMETYPE_VIDEO_HEVC, MediaFormat.MIMETYPE_VIDEO_MPEG4, MediaFormat.MIMETYPE_VIDEO_H263,
    )
    private val COPYABLE_AUDIO = setOf(MediaFormat.MIMETYPE_AUDIO_AAC, MediaFormat.MIMETYPE_AUDIO_AMR_NB, MediaFormat.MIMETYPE_AUDIO_AMR_WB)

    fun displayName(context: Context, uri: Uri): String {
        val raw = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment ?: "Video"
        return raw.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { "Video" }
    }

    private fun size(context: Context, uri: Uri): Long = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }.getOrNull() ?: runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: 0L

    /** Reads duration, rotation and every key frame time. Throws if the file is not a playable video. */
    fun probe(context: Context, uri: Uri): VideoInfo {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(context, uri, null)
            var video = -1
            var videoCopyable = false
            var audioCopyable = true
            var durationUs = 0L
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (f.containsKey(MediaFormat.KEY_DURATION)) durationUs = maxOf(durationUs, f.getLong(MediaFormat.KEY_DURATION))
                if (mime.startsWith("video/") && video < 0) { video = i; videoCopyable = mime in COPYABLE_VIDEO }
                if (mime.startsWith("audio/") && mime !in COPYABLE_AUDIO) audioCopyable = false
            }
            require(video >= 0) { "no video track" }
            val rotation = rotationOf(context, uri)
            if (durationUs <= 0) durationUs = retrieverDurationUs(context, uri)
            require(durationUs > 0) { "no duration" }
            ex.selectTrack(video)
            val keys = ArrayList<Long>()
            ex.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var guard = 0
            while (guard++ < MAX_KEYS) {
                val t = ex.sampleTime
                if (t < 0) break
                if (keys.isEmpty() || t > keys.last()) keys += t else break
                // jump straight to the next key frame instead of walking every frame
                ex.seekTo(t + 1, MediaExtractor.SEEK_TO_NEXT_SYNC)
                if (ex.sampleTime <= t) {
                    // some containers can't seek forward to a sync sample: walk frames instead
                    if (!walkToNextSync(ex, t)) break
                }
            }
            return VideoInfo(displayName(context, uri), durationUs, size(context, uri), keys, rotation, videoCopyable && audioCopyable)
        } finally {
            ex.release()
        }
    }

    private fun walkToNextSync(ex: MediaExtractor, after: Long): Boolean {
        ex.seekTo(after, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        while (ex.advance()) {
            if (ex.sampleTime > after && (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) return true
        }
        return false
    }

    private const val MAX_KEYS = 200_000

    fun rotationOf(context: Context, uri: Uri): Int = retriever(context, uri) {
        it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
    } ?: 0

    private fun retrieverDurationUs(context: Context, uri: Uri): Long = retriever(context, uri) {
        (it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) * 1000
    } ?: 0L

    private fun <T> retriever(context: Context, uri: Uri, block: (MediaMetadataRetriever) -> T): T? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, uri)
            block(r)
        } catch (e: RuntimeException) {
            null
        } finally {
            runCatching { r.release() }
        }
    }

    /** A small frame of a video (source or part) for thumbnails. */
    fun frame(context: Context, uri: Uri, atUs: Long = 0, maxPx: Int = THUMB_PX): Bitmap? = retriever(context, uri) { r ->
        val b = r.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return@retriever null
        scale(b, maxPx)
    }

    fun frame(file: File, maxPx: Int = THUMB_PX): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(file.path)
            r.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { scale(it, maxPx) }
        } catch (e: RuntimeException) {
            null
        } finally {
            runCatching { r.release() }
        }
    }

    fun saveThumb(bitmap: Bitmap?, to: File) {
        if (bitmap == null) return
        runCatching { FileOutputStream(to).use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_Q, it) } }
    }

    private fun scale(b: Bitmap, maxPx: Int): Bitmap {
        val big = maxOf(b.width, b.height)
        if (big <= maxPx) return b
        val k = maxPx.toFloat() / big
        return Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true)
    }

    const val THUMB_PX = 320
    private const val JPEG_Q = 80
}
