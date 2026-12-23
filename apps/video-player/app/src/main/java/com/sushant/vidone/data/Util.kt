package com.sushant.vidone.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Pure helpers (unit-tested): time, sizes, badges, names. */
object Fmt {
    fun duration(ms: Long): String {
        if (ms <= 0) return "0:00"
        val s = ms / 1000
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%d:%02d", m, sec)
    }

    /** "+0:45" / "−1:10" for seek previews. */
    fun signed(ms: Long): String = (if (ms < 0) "−" else "+") + duration(kotlin.math.abs(ms))

    fun size(bytes: Long): String = when {
        bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / (1L shl 30).toDouble())
        bytes >= 1L shl 20 -> "${(bytes / (1L shl 20).toDouble()).roundToInt()} MB"
        bytes >= 1L shl 10 -> "${(bytes / 1024.0).roundToInt()} KB"
        else -> "$bytes B"
    }

    fun badge(width: Int, height: Int): String {
        val p = minOf(width, height).takeIf { it > 0 } ?: return ""
        return when {
            p >= 2000 -> "4K"
            p >= 1400 -> "2K"
            p >= 1000 -> "FHD"
            p >= 700 -> "HD"
            else -> "SD"
        }
    }

    fun speed(s: Float): String {
        val r = (s * 100).roundToInt() / 100f
        return if (r == r.toInt().toFloat()) "${r.toInt()}.0×" else "${"%.2f".format(Locale.US, r).trimEnd('0')}×"
    }

    fun relativeDay(epochMs: Long, today: LocalDate = LocalDate.now()): String {
        val d = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        return when {
            d == today -> "Today"
            d == today.minusDays(1) -> "Yesterday"
            d.isAfter(today.minusDays(7)) -> "This week"
            else -> "Earlier"
        }
    }

    fun shortDate(epochMs: Long): String = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        .format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))

    fun dateTime(epochMs: Long): String = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH))

    fun folderName(path: String): String = path.trimEnd('/').substringAfterLast('/').ifEmpty { path }

    fun titleOf(fileName: String): String = fileName.substringBeforeLast('.', fileName)

    fun percent(done: Int, total: Int): Int = if (total <= 0) 0 else (done * 100 / total)

    /** A video counts as watched once 90% has been played (or within the last 20 s of a short clip). */
    fun isWatched(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0 && (positionMs >= durationMs * 0.9 || (durationMs - positionMs < 20_000 && positionMs > durationMs / 2))

    /** Resume only if meaningful: past 5 s and before the end. */
    fun resumeFrom(positionMs: Long, durationMs: Long): Long =
        if (positionMs > 5_000 && (durationMs <= 0 || positionMs < durationMs - 10_000)) positionMs else 0L

    fun audioCodec(mime: String?): String = when (mime) {
        "audio/ac3" -> "AC3"; "audio/eac3" -> "E-AC3"; "audio/eac3-joc" -> "E-AC3 Atmos"; "audio/ac4" -> "Dolby AC-4"
        "audio/vnd.dts" -> "DTS"; "audio/vnd.dts.hd" -> "DTS-HD"; "audio/true-hd" -> "TrueHD"
        "audio/mp4a-latm" -> "AAC"; "audio/mpeg" -> "MP3"; "audio/opus" -> "Opus"; "audio/vorbis" -> "Vorbis"
        "audio/flac" -> "FLAC"; "audio/alac" -> "ALAC"; "audio/raw" -> "PCM"; "audio/3gpp" -> "AMR"; "audio/amr-wb" -> "AMR-WB"
        null -> "Audio"
        else -> mime.substringAfter('/').uppercase(Locale.US)
    }

    fun channels(n: Int): String = when (n) { 1 -> "mono"; 2 -> "stereo"; 6 -> "5.1"; 8 -> "7.1"; else -> if (n > 0) "$n ch" else "" }

    /** Tab names fit the 5-item bottom bar on a 360dp phone: at most 10 characters. */
    const val TAB_NAME_MAX = 10
    fun cleanTabName(s: String): String = s.replace('\n', ' ').trimStart().take(TAB_NAME_MAX)

    fun safeFileName(s: String): String = s.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "video" }
}

/** A-B repeat: once B is set, playback past B jumps back to A. */
data class AbLoop(val a: Long = -1, val b: Long = -1) {
    val active get() = a >= 0 && b > a
    fun next(): AbLoop = when {
        a < 0 -> this
        b < 0 -> this
        else -> AbLoop()
    }
    fun withPoint(pos: Long): AbLoop = when {
        a < 0 -> AbLoop(pos, -1)
        b < 0 -> if (pos > a + 500) AbLoop(a, pos) else this
        else -> AbLoop(pos, -1)
    }

    /** Where to seek, or null to keep playing. */
    fun check(pos: Long): Long? = if (active && pos >= b) a else null
}

/** One subtitle line. */
data class Cue(val startMs: Long, val endMs: Long, val text: String)

/** Reads .srt, .vtt and .ass/.ssa files into cues (tags removed). Our own parser so subtitle delay works. */
object SubtitleParser {
    private val time = Regex("(?:(\\d+):)?(\\d{1,2}):(\\d{2})[,.](\\d{1,3})")

    fun parse(fileName: String, text: String): List<Cue> {
        val clean = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        return when (fileName.substringAfterLast('.').lowercase(Locale.US)) {
            "ass", "ssa" -> parseAss(clean)
            else -> parseSrtVtt(clean)
        }.sortedBy { it.startMs }
    }

    private fun ms(m: MatchResult): Long {
        val (h, mi, s, f) = m.destructured
        val frac = f.padEnd(3, '0').take(3).toLong()
        return ((h.ifEmpty { "0" }.toLong() * 60 + mi.toLong()) * 60 + s.toLong()) * 1000 + frac
    }

    private fun parseSrtVtt(t: String): List<Cue> {
        val out = mutableListOf<Cue>()
        for (block in t.split(Regex("\n\\s*\n"))) {
            val lines = block.trim('\n').lines()
            val i = lines.indexOfFirst { it.contains("-->") }
            if (i < 0) continue
            val parts = lines[i].split("-->")
            val a = time.find(parts[0]) ?: continue
            val b = time.find(parts.getOrElse(1) { "" }) ?: continue
            val body = lines.drop(i + 1).joinToString("\n") { stripTags(it) }.trim()
            if (body.isNotEmpty()) out += Cue(ms(a), ms(b), body)
        }
        return out
    }

    private fun parseAss(t: String): List<Cue> {
        var fmt = listOf("Layer", "Start", "End", "Style", "Name", "MarginL", "MarginR", "MarginV", "Effect", "Text")
        val out = mutableListOf<Cue>()
        var inEvents = false
        for (line in t.lines()) {
            val l = line.trim()
            if (l.startsWith("[")) { inEvents = l.equals("[Events]", true); continue }
            if (!inEvents) continue
            if (l.startsWith("Format:", true)) { fmt = l.substringAfter(':').split(',').map { it.trim() }; continue }
            if (!l.startsWith("Dialogue:", true)) continue
            val vals = l.substringAfter(':').split(',', limit = fmt.size).map { it.trim() }
            val st = time.find(vals.getOrElse(fmt.indexOf("Start")) { "" }) ?: continue
            val en = time.find(vals.getOrElse(fmt.indexOf("End")) { "" }) ?: continue
            val txt = vals.getOrElse(fmt.indexOf("Text")) { "" }
                .replace(Regex("\\{[^}]*\\}"), "").replace("\\N", "\n").replace("\\n", "\n").replace("\\h", " ").trim()
            if (txt.isNotEmpty()) out += Cue(ms(st), ms(en), txt)
        }
        return out
    }

    private fun stripTags(s: String) = s.replace(Regex("<[^>]+>"), "").replace(Regex("\\{\\\\[^}]*\\}"), "")

    /** Lines visible at a position, after applying a delay (positive = subtitles later). */
    fun at(cues: List<Cue>, positionMs: Long, delayMs: Long): String {
        val p = positionMs - delayMs
        return cues.filter { p >= it.startMs && p < it.endMs }.joinToString("\n") { it.text }
    }
}

/** Volume ramp used on start and after a seek (pure, unit-tested): starts at 15 %, eases up to full in ~400 ms. */
object Fade {
    const val STEPS = 10
    const val STEP_MS = 40L
    private const val FLOOR = 0.15f
    fun volumeAt(step: Int, steps: Int = STEPS): Float {
        val t = (step.toFloat() / steps).coerceIn(0f, 1f)
        val eased = 1f - (1f - t) * (1f - t)
        return FLOOR + (1f - FLOOR) * eased
    }
}

/** "NEW" badge rule (pure, unit-tested): never played and added within [days] days. 0 days = badge off. */
object NewTag {
    private const val DAY_MS = 86_400_000L
    fun isNew(addedAtMs: Long, playedEver: Boolean, days: Int, now: Long = System.currentTimeMillis()): Boolean =
        days > 0 && !playedEver && addedAtMs > 0 && now - addedAtMs <= days * DAY_MS
}

/** Kids lock: tap the four corners clockwise (top-left, top-right, bottom-right, bottom-left) to unlock. Pure. */
class KidsUnlock {
    enum class Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_RIGHT, BOTTOM_LEFT }
    private var next = 0

    /** Returns true when the sequence is complete. A wrong corner restarts (or counts as the first tap). */
    fun tap(c: Corner): Boolean {
        val want = Corner.entries[next]
        next = when {
            c == want -> next + 1
            c == Corner.TOP_LEFT -> 1
            else -> 0
        }
        if (next == Corner.entries.size) { next = 0; return true }
        return false
    }
    val progress get() = next
    fun reset() { next = 0 }
}

/** Which corner a tap at (x, y) hits, or null for the middle. Corners are [frac] of each side. */
fun cornerOf(x: Float, y: Float, w: Float, h: Float, frac: Float = 0.25f): KidsUnlock.Corner? {
    val left = x < w * frac; val right = x > w * (1 - frac); val top = y < h * frac; val bottom = y > h * (1 - frac)
    return when {
        top && left -> KidsUnlock.Corner.TOP_LEFT
        top && right -> KidsUnlock.Corner.TOP_RIGHT
        bottom && right -> KidsUnlock.Corner.BOTTOM_RIGHT
        bottom && left -> KidsUnlock.Corner.BOTTOM_LEFT
        else -> null
    }
}

/**
 * Share intents carry every URI in ClipData as well as EXTRA_STREAM: the read grant travels with ClipData,
 * which newer Android requires (implicit EXTRA_STREAM grants are going away). Audit CQ12.
 */
object ShareIntents {
    fun send(mime: String, uris: List<android.net.Uri>, resolver: android.content.ContentResolver): android.content.Intent {
        require(uris.isNotEmpty())
        val i = if (uris.size == 1) {
            android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime).putExtra(android.content.Intent.EXTRA_STREAM, uris[0])
        } else {
            android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).setType(mime)
                .putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, ArrayList(uris))
        }
        val clip = android.content.ClipData.newUri(resolver, "shared", uris[0])
        uris.drop(1).forEach { clip.addItem(android.content.ClipData.Item(it)) }
        i.clipData = clip
        return i.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
