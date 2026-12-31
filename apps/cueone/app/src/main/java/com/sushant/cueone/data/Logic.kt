package com.sushant.cueone.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** What a volume key or a remote button can do. The names are stored, so never rename them. */
enum class KeyAction { RECORD, PAUSE, FASTER, SLOWER, BACK_LINE }

/** Pure rules, all unit-tested. */
object Logic {
    private const val SECONDS = 60
    private const val HOUR = 3600

    fun words(text: String): Int = text.splitToSequence(' ', '\n', '\t', '\r', '\u00A0').count { it.isNotBlank() }

    /** A title for scripts saved without one. */
    fun titleOf(title: String, start: String): String {
        if (title.isNotBlank()) return title.trim()
        return start.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
    }

    fun clock(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        return if (s >= HOUR) {
            String.format(Locale.ROOT, "%d:%02d:%02d", s / HOUR, s % HOUR / SECONDS, s % SECONDS)
        } else {
            String.format(Locale.ROOT, "%d:%02d", s / SECONDS, s % SECONDS)
        }
    }

    enum class Day { TODAY, YESTERDAY, OTHER }

    fun day(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Day {
        val d = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (d) {
            today -> Day.TODAY
            today.minusDays(1) -> Day.YESTERDAY
            else -> Day.OTHER
        }
    }

    /** "28 Dec", or "28 Dec 2025" for another year. */
    fun shortDate(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val d: LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        val same = d.year == Instant.ofEpochMilli(now).atZone(zone).year
        return d.format(DateTimeFormatter.ofPattern(if (same) "d MMM" else "d MMM yyyy", Locale.ENGLISH))
    }

    /**
     * Steady scroll speed in pixels a second. [wpm] is the reading pace, so the pace stays the same when the text
     * size, width or spacing changes. [charWidth] is this script's own average letter width.
     */
    fun scrollSpeed(wpm: Int, text: String, charWidth: Float, paneWidth: Float, linePx: Float): Float {
        val words = words(text)
        if (words == 0 || charWidth <= 0f || paneWidth <= 0f) return 0f
        val chars = text.count { it != '\n' } + 1
        val charsPerWord = chars.toFloat() / words
        // wrapped lines never fill completely: about half a word is lost at each line end
        val wordsPerLine = max(1f, paneWidth / (charWidth * charsPerWord) - HALF_WORD)
        return wpm / SECONDS.toFloat() / wordsPerLine * linePx
    }

    /** WCAG contrast of two 0xAARRGGBB colours. */
    fun contrast(a: Int, b: Int): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + FLARE) / (min(x, y) + FLARE)
    }

    @Suppress("MagicNumber") // the numbers of the WCAG formula
    fun luminance(c: Int): Double {
        fun ch(shift: Int): Double {
            val v = (c shr shift and 0xFF) / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * ch(16) + 0.7152 * ch(8) + 0.0722 * ch(0)
    }

    const val EASY_TO_READ = 4.5
    private const val NORMAL_FPS = 30
    private const val SILENCE = 0.0005f

    /** Minutes of video that fit into [freeBytes]; a reserve is kept so the phone never runs completely full. */
    fun minutesLeft(freeBytes: Long, height: Int, fps: Int): Long {
        val usable = freeBytes - RESERVE_BYTES
        if (usable <= 0) return 0
        val base = when {
            height >= 2160 -> 50_000_000L
            height >= 1080 -> 20_000_000L
            else -> 12_000_000L
        }
        val bits = if (fps > NORMAL_FPS) base * 3 / 2 else base
        return usable * Byte.SIZE_BITS / bits / SECONDS
    }

    /** 0..1 loudness to 0..[bars] lit bars, on a decibel scale like a real meter. */
    fun bars(amplitude: Float, bars: Int): Int {
        if (amplitude <= SILENCE) return 0
        val db = 20 * log10(amplitude.toDouble())
        return (((db + QUIET_DB) / QUIET_DB) * bars).toInt().coerceIn(0, bars)
    }

    /** "24:FASTER;25:SLOWER" and back. Unknown or broken parts are skipped. */
    fun readKeys(s: String): Map<Int, KeyAction> = s.split(';').mapNotNull { part ->
        val code = part.substringBefore(':', "").toIntOrNull() ?: return@mapNotNull null
        val action = runCatching { KeyAction.valueOf(part.substringAfter(':')) }.getOrNull() ?: return@mapNotNull null
        code to action
    }.toMap()

    fun writeKeys(m: Map<Int, KeyAction>): String = m.entries.joinToString(";") { "${it.key}:${it.value.name}" }

    /** Next zoom step of the button: 1×, 2×, 3× and the wide lens when the camera has one. */
    fun nextZoom(now: Float, min: Float, max: Float): Float {
        val steps = buildList {
            if (min < WIDE) add(min)
            add(1f.coerceIn(min, max))
            if (max >= 2f) add(2f)
            if (max >= 4f) add(3f)
        }
        return steps.firstOrNull { it > now + ZOOM_STEP } ?: steps.first()
    }

    fun zoomLabel(z: Float): String {
        val r = Math.round(z * 10) / 10f
        return (if (r % 1f == 0f) r.toInt().toString() else r.toString()) + "×"
    }

    private const val WIDE = 0.95f
    private const val ZOOM_STEP = 0.05f
    private const val HALF_WORD = 0.5f
    private const val FLARE = 0.05
    private const val QUIET_DB = 48.0
    const val RESERVE_BYTES = 200_000_000L
}
