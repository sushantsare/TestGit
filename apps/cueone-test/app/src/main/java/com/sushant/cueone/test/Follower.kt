package com.sushant.cueone.test

/** Turns a word in Latin or Devanagari letters into the same rough sound key, so "photo" and "फोटो" match. */
object Sound {
    private val deva = mapOf(
        'क' to "k", 'ख' to "k", 'ग' to "g", 'घ' to "g", 'ङ' to "n", 'च' to "c", 'छ' to "c", 'ज' to "j", 'झ' to "j",
        'ञ' to "n", 'ट' to "t", 'ठ' to "t", 'ड' to "d", 'ढ' to "d", 'ण' to "n", 'त' to "t", 'थ' to "t", 'द' to "d",
        'ध' to "d", 'न' to "n", 'प' to "p", 'फ' to "f", 'ब' to "b", 'भ' to "b", 'म' to "n", 'य' to "y", 'र' to "r",
        'ल' to "l", 'व' to "v", 'श' to "s", 'ष' to "s", 'स' to "s", 'ह' to "h", 'ं' to "n", 'ँ' to "n",
        '\u0958' to "k", '\u0959' to "k", '\u095A' to "g", '\u095B' to "j", '\u095C' to "d", '\u095D' to "d", '\u095E' to "f",
    )
    private const val DEVA_VOWELS = "अआइईउऊएऐओऔऑऍऋ"

    fun key(word: String): String {
        val w = word.lowercase()
        val sb = StringBuilder()
        if (w.any { it in '\u0900'..'\u097F' }) {
            w.forEachIndexed { i, ch ->
                if (ch in DEVA_VOWELS) { if (i == 0) sb.append('a') } else deva[ch]?.let { sb.append(it) }
            }
        } else {
            var s = w.filter { it in 'a'..'z' || it in '0'..'9' }
            if (s.isEmpty()) return ""
            if (s.endsWith("tion")) s = s.dropLast(4) + "sn"
            s = s.replace("chh", "c").replace("ch", "c").replace("sh", "s").replace("ph", "f").replace("th", "t")
                .replace("dh", "d").replace("kh", "k").replace("gh", "g").replace("bh", "b").replace("jh", "j")
                .replace("ck", "k").replace("x", "ks").replace("q", "k").replace("w", "v").replace("z", "j").replace("m", "n")
            s = s.replace(Regex("ge(?=[a-z]?$)"), "j")
            // hard c only where English spells it that way ("copy", "camera", "comment"); "c" from "ch" is followed by a vowel in Hindi
            if (Regex("^c[ao]").containsMatchIn(w) || Regex("^c[lr]").containsMatchIn(w)) s = "k" + s.drop(1)
            s.forEachIndexed { i, ch -> if (ch in "aeiou") { if (i == 0) sb.append('a') } else sb.append(ch) }
        }
        // silent or weak "h" inside a word, and doubled sounds
        val r = StringBuilder()
        sb.forEachIndexed { i, ch -> if (!(ch == 'h' && i > 0) && (r.isEmpty() || r.last() != ch)) r.append(ch) }
        return r.toString()
    }

    /** 0..1 similarity of two keys. */
    fun same(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val longest = maxOf(a.length, b.length)
        if (longest < 3) return 0.0
        val d = edits(a, b)
        return if (d == 1) 0.75 else if (d == 2 && longest >= 6) 0.55 else 0.0
    }

    private fun edits(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }
}

/**
 * Finds where in the script the speaker is. Only ever moves forward by voice: repeated lines stay put,
 * words that are not in the script are ignored until something later matches again.
 */
class Follower(script: String) {
    data class Word(val start: Int, val end: Int, val key: String)

    val words: List<Word> = Regex("\\S+").findAll(script)
        .map { Word(it.range.first, it.range.last + 1, Sound.key(it.value)) }.filter { it.key.isNotEmpty() }.toList()

    /** Index of the next word to say. */
    var pos = 0
        private set

    fun moveTo(i: Int) { pos = i.coerceIn(0, words.size) }

    /** Feed the words heard so far in this sentence. Returns true if the position moved. */
    fun heard(text: String): Boolean {
        val h = text.split(Regex("\\s+")).map { Sound.key(it) }.filter { it.isNotEmpty() }.takeLast(TAIL)
        if (h.isEmpty()) return false
        var best = 0.0
        var bestEnd = -1
        for (end in (pos - BACK).coerceAtLeast(0)..(pos + AHEAD).coerceAtMost(words.size - 1)) {
            val s = score(h, end)
            val jump = (end - pos).coerceAtLeast(0)
            val need = if (jump <= 1) 0.7 else if (jump <= 3) 1.3 else 1.7 + jump * 0.02
            if (s < need) continue
            val ranked = s - jump * 0.04
            if (ranked > best + 1e-9) { best = ranked; bestEnd = end }
        }
        if (bestEnd < pos) return false
        pos = bestEnd + 1
        return true
    }

    /** How well the end of [h] lines up with the script ending at [end]. The last heard word must match. */
    private fun score(h: List<String>, end: Int): Double {
        var total = 0.0
        var top = 0.0   // badly heard words further back must not cancel a good match at the end
        var i = h.size - 1
        var j = end
        var first = true
        while (i >= 0 && j >= 0 && end - j < TAIL + 3) {
            val m = Sound.same(h[i], words[j].key)
            if (m > 0) { total += m * weight(words[j].key); top = maxOf(top, total); i--; j--; first = false; continue }
            if (first) return 0.0
            // skip one word on whichever side lines up again
            when {
                j > 0 && Sound.same(h[i], words[j - 1].key) > 0 -> { total -= 0.15; j-- }
                i > 0 && Sound.same(h[i - 1], words[j].key) > 0 -> { total -= 0.15; i-- }
                else -> { total -= 0.3; i--; j-- }
            }
        }
        return top
    }

    // tiny words ("ka", "hai", "to") appear everywhere, so they count less
    private fun weight(k: String) = when (k.length) { 1 -> 0.45; 2 -> 0.75; else -> 1.0 }

    private companion object { const val TAIL = 6; const val BACK = 8; const val AHEAD = 30 }
}
