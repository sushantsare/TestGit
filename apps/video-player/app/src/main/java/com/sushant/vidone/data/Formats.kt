package com.sushant.vidone.data

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The picture and sound formats inside a file, in short names ("H.265", "AC3"). */
data class Formats(val video: String?, val audio: String?) {
    companion object {
        suspend fun read(context: Context, uri: String): Formats? = withContext(Dispatchers.IO) {
            phone(context, uri) ?: com.sushant.vidone.playback.VlcLib.probe(context, uri)?.let { Formats(it.video, it.audio) }
        }

        private fun phone(context: Context, uri: String): Formats? {
            val ex = MediaExtractor()
            return try {
                ex.setDataSource(context, uri.toUri(), null)
                val mimes = (0 until ex.trackCount).mapNotNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME) }
                val v = mimes.firstOrNull { it.startsWith("video/") }; val a = mimes.firstOrNull { it.startsWith("audio/") }
                if (v == null || a == null) null else Formats(name(v), name(a))
            } catch (_: Exception) {
                null
            } finally { ex.release() }
        }

        /** "video/hevc" → "H.265". Pure, unit-tested. */
        fun name(mime: String): String = NAMES[mime.lowercase()] ?: mime.substringAfter('/').removePrefix("x-").uppercase()

        private val NAMES = mapOf(
            "video/avc" to "H.264", "video/hevc" to "H.265", "video/x-vnd.on2.vp8" to "VP8", "video/x-vnd.on2.vp9" to "VP9", "video/av01" to "AV1",
            "video/mp4v-es" to "MPEG-4", "video/mpeg2" to "MPEG-2", "video/3gpp" to "H.263", "video/dolby-vision" to "Dolby Vision",
            "audio/mp4a-latm" to "AAC", "audio/mpeg" to "MP3", "audio/ac3" to "AC3", "audio/eac3" to "E-AC3", "audio/vnd.dts" to "DTS", "audio/true-hd" to "TrueHD",
            "audio/opus" to "Opus", "audio/vorbis" to "Vorbis", "audio/flac" to "FLAC", "audio/raw" to "PCM", "audio/3gpp" to "AMR", "audio/amr-wb" to "AMR-WB",
        )
    }
}
