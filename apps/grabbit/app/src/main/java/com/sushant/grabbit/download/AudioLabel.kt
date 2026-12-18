package com.sushant.grabbit.download

import org.json.JSONObject
import java.io.File

/** What an audio download really is, from the engine's info file: "Opus · 256 kbps · Premium", "MP3 (from Opus 160 kbps)". */
object AudioLabel {
    fun codecName(acodec: String): String = acodec.lowercase().let {
        when {
            it.startsWith("opus") -> "Opus"
            it.startsWith("mp4a") || it == "aac" -> "AAC"
            it.startsWith("vorbis") -> "Vorbis"
            it.startsWith("mp3") -> "MP3"
            it.startsWith("flac") -> "FLAC"
            it.isBlank() || it == "none" -> ""
            else -> it.uppercase()
        }
    }

    /**
     * Label from the source stream's [formatId], [acodec] and [abr], saved as [outFormat] ("best" = untouched).
     * YouTube's "Stable volume" copy (ids ending in -drc) and sound taken out of a video ([fromVideo]) say so.
     */
    fun label(formatId: String, acodec: String, abr: Double, outFormat: String, fromVideo: Boolean = false): String {
        val codec = codecName(acodec)
        if (codec.isBlank()) return ""
        val kbps = if (abr > 0) " ${Math.round(abr)} kbps" else ""
        val premium = formatId.substringBefore('-').let { it == "774" || it == "141" }
        val note = when {
            fromVideo -> " · from video"
            formatId.endsWith("-drc") -> " · Stable volume"
            else -> ""
        }
        val src = "$codec${if (kbps.isNotEmpty()) " ·$kbps" else ""}${if (premium) " · Premium" else ""}$note"
        val target = when (outFormat) { "mp3" -> "MP3"; "m4a" -> "AAC"; "opus" -> "Opus"; else -> codec }
        return if (target == codec) src else "${if (outFormat == "m4a") "M4A" else target} (from $codec$kbps${if (premium) " Premium" else ""})$note"
    }

    /** The source stream's format id ("774", "251-drc"…) from the engine's notes, or "". */
    fun formatId(dir: File): String = runCatching {
        val f = dir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".info.json") } ?: return ""
        JSONObject(f.readText()).optString("format_id")
    }.getOrDefault("")

    /** True when the saved audio was taken out of a video file (YouTube gave no separate audio stream). */
    fun fromVideo(dir: File): Boolean = runCatching {
        val f = dir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".info.json") } ?: return false
        val j = JSONObject(f.readText())
        j.optString("vcodec").let { it.isNotBlank() && it != "none" } && j.optString("extractor_key").startsWith("Youtube")
    }.getOrDefault(false)

    fun from(dir: File, outFormat: String): String = runCatching {
        val f = dir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".info.json") } ?: return ""
        val j = JSONObject(f.readText())
        // Only YouTube has separate audio streams to miss; other sites' sound always comes from the video
        val video = j.optString("vcodec").let { it.isNotBlank() && it != "none" } && j.optString("extractor_key").startsWith("Youtube")
        // A video's total bitrate isn't its sound's: only a real audio bitrate counts there
        val abr = j.optDouble("abr", 0.0).takeIf { !it.isNaN() && it > 0 } ?: (if (video) 0.0 else j.optDouble("tbr", 0.0).takeIf { !it.isNaN() }) ?: 0.0
        label(j.optString("format_id"), j.optString("acodec"), abr, outFormat, video)
    }.getOrDefault("")
}
