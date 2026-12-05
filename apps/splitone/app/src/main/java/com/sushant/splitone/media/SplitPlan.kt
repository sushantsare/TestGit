package com.sushant.splitone.media

import java.util.Locale

/** One part of the plan, in microseconds of the source. */
data class Cut(val startUs: Long, val endUs: Long) {
    val durationUs: Long get() = endUs - startUs
}

/**
 * Pure cutting rules (unit-tested). A part never runs longer than the chosen length; nothing is lost or repeated
 * between parts (each part ends exactly where the next one starts); a short last part is kept as it is.
 */
object SplitPlan {
    const val MIN_SEC = 5
    const val MAX_SEC = 90
    val PRESETS = listOf(90, 60, 30)

    /**
     * Cuts at key frames, so parts are copied as they are (full quality, seconds per part).
     * Returns null when some stretch between key frames is longer than a part: those files must be re-made
     * ([exact]) to stay within the limit.
     */
    fun atKeyframes(keyframesUs: List<Long>, durationUs: Long, partUs: Long): List<Cut>? {
        if (durationUs <= 0 || partUs <= 0) return null
        val keys = keyframesUs.filter { it in 0 until durationUs }.distinct().sorted()
        if (keys.isEmpty()) return null
        val first = keys.first()
        if (first > 0 && first > partUs) return null
        val cuts = mutableListOf<Cut>()
        var start = 0L
        var i = 0
        while (durationUs - start > partUs) {
            // the last key frame that still keeps this part within the limit
            var best = -1L
            while (i < keys.size && keys[i] <= start + partUs) {
                if (keys[i] > start) best = keys[i]
                i++
            }
            if (best < 0) return null
            cuts += Cut(start, best)
            start = best
            // step back so the scan continues from the key frame after `best`
            i = keys.indexOf(best) + 1
        }
        cuts += Cut(start, durationUs)
        return cuts
    }

    /** Exact equal cuts (used when parts are re-made): N × part, then the remainder. */
    fun exact(durationUs: Long, partUs: Long): List<Cut> {
        if (durationUs <= 0 || partUs <= 0) return emptyList()
        val cuts = mutableListOf<Cut>()
        var s = 0L
        while (s < durationUs) {
            val e = minOf(s + partUs, durationUs)
            // a remainder under a quarter of a second is joined to nothing and dropped as noise
            if (e - s < MIN_TAIL_US && cuts.isNotEmpty()) {
                cuts[cuts.lastIndex] = cuts.last().copy(endUs = durationUs).takeIf { it.durationUs <= partUs } ?: cuts.last()
                break
            }
            cuts += Cut(s, e)
            s = e
        }
        return cuts
    }

    private const val MIN_TAIL_US = 250_000L

    /** Seconds shown for a part: rounded to the nearest second, never above the limit when it fits. */
    fun secs(durationUs: Long): Int = ((durationUs + 500_000) / 1_000_000).toInt()

    /**
     * "5 × 90 sec + 1 × 72 sec" when all but the last part share one length, else "up to 90 sec each".
     * Returns the pieces so the UI can put them in its own string resources.
     */
    sealed interface Summary {
        data class Even(val count: Int, val sec: Int) : Summary
        data class EvenPlusLast(val count: Int, val sec: Int, val lastSec: Int) : Summary
        data class UpTo(val sec: Int) : Summary
    }

    fun summary(cuts: List<Cut>, partSec: Int): Summary {
        if (cuts.isEmpty()) return Summary.UpTo(partSec)
        val s = cuts.map { secs(it.durationUs) }
        val body = s.dropLast(1)
        return when {
            s.size == 1 -> Summary.Even(1, s[0])
            s.all { it == s[0] } -> Summary.Even(s.size, s[0])
            body.all { it == body[0] } -> Summary.EvenPlusLast(body.size, body[0], s.last())
            else -> Summary.UpTo(partSec)
        }
    }

    /** Space the parts need: about the source size (copying), plus a margin for re-made files and thumbnails. */
    fun bytesNeeded(sourceBytes: Long, reencode: Boolean): Long =
        if (reencode) sourceBytes + sourceBytes / 4 + MARGIN else sourceBytes + MARGIN

    private const val MARGIN = 8L * 1024 * 1024

    fun clock(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, s) else String.format(Locale.ENGLISH, "%d:%02d", m, s)
    }

    fun size(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024) String.format(Locale.ENGLISH, "%.1f GB", mb / 1024) else String.format(Locale.ENGLISH, "%d MB", mb.toLong().coerceAtLeast(1))
    }

    /** Batches for "Share all": 1–10, 11–20… (WhatsApp takes a limited number of files per share). */
    fun batches(count: Int, size: Int): List<IntRange> =
        (0 until count step size).map { s -> (s + 1)..minOf(s + size, count) }
}
