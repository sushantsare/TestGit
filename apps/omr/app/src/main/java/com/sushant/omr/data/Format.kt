package com.sushant.omr.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pure text helpers (unit-tested). */
object Format {
    private const val SEC = 1_000L
    private const val MIN = 60L
    private const val HOUR = 3_600L
    private const val FILE_NAME_MAX = 60
    const val LETTERS = "ABCDEF"

    fun letter(choice: Int): String = LETTERS[choice].toString()
    fun range(options: Int): String = "A–${LETTERS[options - 1]}"

    /** 1:12:40. A started second still counts, so a fresh 150-minute test reads 2:30:00. */
    fun clock(ms: Long): String {
        val s = (ms + SEC - 1) / SEC
        return "%d:%02d:%02d".format(Locale.ENGLISH, s / HOUR, s / MIN % MIN, s % MIN)
    }

    /** 2 h 14 min · 14 min · 45 sec */
    fun span(ms: Long): String {
        val s = ms / SEC
        val h = s / HOUR
        val m = s / MIN % MIN
        return when {
            h > 0 && m > 0 -> "$h h $m min"
            h > 0 -> "$h h"
            m > 0 -> "$m min"
            else -> "$s sec"
        }
    }

    fun dateTime(t: Long): String = SimpleDateFormat("d MMM yyyy, h:mm", Locale.ENGLISH).format(Date(t)) +
        SimpleDateFormat(" a", Locale.ENGLISH).format(Date(t)).lowercase(Locale.ENGLISH)

    /** 19 Dec this year, 19 Dec 2025 otherwise. */
    fun day(t: Long, now: Long): String {
        val year = SimpleDateFormat("yyyy", Locale.ENGLISH)
        val sameYear = year.format(Date(t)) == year.format(Date(now))
        return SimpleDateFormat(if (sameYear) "d MMM" else "d MMM yyyy", Locale.ENGLISH).format(Date(t))
    }

    /** "TRE 4.0 Mock 7" → "TRE 4.0 Mock 8"; a name without a number at the end stays as it is. */
    fun nextName(name: String): String {
        val m = Regex("^(.*?)(\\d{1,6})$").find(name.trim()) ?: return name
        return m.groupValues[1] + (m.groupValues[2].toInt() + 1)
    }

    /** A file name that every phone and app accepts. */
    fun fileName(name: String): String =
        name.replace(Regex("[^\\p{L}\\p{M}\\p{N}._ -]"), "").replace(Regex("\\s+"), " ").trim(' ', '.').take(FILE_NAME_MAX).trim()
            .ifEmpty { "OMR sheet" } + ".pdf"

    /** Subject · Set B · 19 Dec, leaving out what is empty. */
    fun details(vararg parts: String): String = parts.filter { it.isNotBlank() }.joinToString(" · ")
}
