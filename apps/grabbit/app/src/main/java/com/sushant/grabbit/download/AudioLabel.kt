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

    /** Label from the source stream's [formatId], [acodec] and [abr], saved as [outFormat] ("best" = untouched). */
    fun label(formatId: String, acodec: String, abr: Double, outFormat: String): String {
        val codec = codecName(acodec)
        if (codec.isBlank()) return ""
        val kbps = if (abr > 0) " ${Math.round(abr)} kbps" else ""
        val premium = formatId.substringBefore('-').let { it == "774" || it == "141" }
        val src = "$codec${if (kbps.isNotEmpty()) " ·$kbps" else ""}${if (premium) " · Premium" else ""}"
        val target = when (outFormat) { "mp3" -> "MP3"; "m4a" -> "AAC"; "opus" -> "Opus"; else -> codec }
        return if (target == codec) src else "${if (outFormat == "m4a") "M4A" else target} (from $codec$kbps${if (premium) " Premium" else ""})"
    }

    fun from(dir: File, outFormat: String): String = runCatching {
        val f = dir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".info.json") } ?: return ""
        val j = JSONObject(f.readText())
        val abr = j.optDouble("abr", 0.0).takeIf { !it.isNaN() && it > 0 } ?: j.optDouble("tbr", 0.0).takeIf { !it.isNaN() } ?: 0.0
        label(j.optString("format_id"), j.optString("acodec"), abr, outFormat)
    }.getOrDefault("")
}
