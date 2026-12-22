package com.sushant.tarang.data

import java.util.concurrent.ConcurrentHashMap

/**
 * How titles, artists and albums look in Tarang. Files often carry odd spacing ("Jagjit Singh，  Chitra Singh" with a wide
 * comma) or no capitals ("tum hi ho"). Only what Tarang shows is tidied; the file changes only when the user edits it.
 */
object Names {
    /** Names the user typed in Edit details that the tidy-up would have changed: shown exactly as typed. */
    @Volatile var typed: Set<String> = emptySet()
        private set
    private val seen = ConcurrentHashMap<String, String>()
    private val seenArtists = ConcurrentHashMap<String, String>()
    fun use(names: Set<String>) { typed = names; seen.clear(); seenArtists.clear() }

    fun show(raw: String): String = seen.getOrPut(raw) {
        val t = raw.trim()
        if (t in typed) t else proper(tidy(t))
    }

    /** The same for an artist field: each artist is judged alone, so "ARIJIT SINGH, Shreya Ghoshal" comes out right. */
    fun showArtist(raw: String): String = seenArtists.getOrPut(raw) { artist(raw) }
    private fun artist(raw: String): String {
        val t = raw.trim()
        if (t in typed || t == UNKNOWN_ARTIST) return t
        val s = tidy(t)
        val out = StringBuilder()
        var at = 0
        ARTIST_SPLIT.findAll(s).forEach { m ->
            out.append(show(s.substring(at, m.range.first))).append(m.value)
            at = m.range.last + 1
        }
        return out.append(show(s.substring(at))).toString().trim()
    }

    /** Wide commas and spaces become normal ones, and spaces never double up. */
    fun tidy(s: String): String = s
        .replace('，', ',').replace('、', ',').replace('､', ',').replace('；', ';').replace('：', ':').replace('＆', '&')
        .replace('（', '(').replace('）', ')')
        .replace(INVISIBLE, "").replace(SPACES, " ")
        .replace(SPACE_BEFORE, "$1")
        .replace(COMMA_TIGHT, "$1 ")
        .trim()

    /** Every word starts with a capital. Short forms (KK, DJ, OST), special spellings (iPhone) and words with digits stay. */
    fun proper(s: String): String {
        if (s == UNKNOWN_ARTIST || s == UNKNOWN_ALBUM || s == UNKNOWN_GENRE) return s
        val words = s.split(' ')
        val shouting = s.any { it.isUpperCase() } && s.none { it.isLowerCase() } && (words.size > 1 || s.count { it.isLetter() } > 3)
        return words.joinToString(" ") { word(it, shouting) }
    }

    private fun word(w: String, shouting: Boolean): String {
        if (w.isEmpty() || w.any { it.isDigit() }) return w
        val core = w.trim { !it.isLetter() && it != '.' }
        if (core.none { it.isLetter() }) return w
        if (!shouting && core.trim('.') in SMALL) return w                              // feat. stays feat.
        if (INITIALS.matches(core)) return w.replace(core, core.uppercase())            // a.r. → A.R.
        // parts of one word: "hip-hop" → "Hip-Hop", "(from" → "(From"
        val out = StringBuilder(w.length)
        var start = 0
        w.forEachIndexed { i, c ->
            if (!c.isLetter() && !isMark(c) && c != '\'' && c != '’') {
                out.append(part(w.substring(start, i), shouting)).append(c)
                start = i + 1
            }
        }
        return out.append(part(w.substring(start), shouting)).toString()
    }

    private fun part(p: String, shouting: Boolean): String {
        val i = p.indexOfFirst { it.isLetter() }
        if (i < 0) return p
        val rest = p.substring(i + 1)
        if (shouting) return if (rest.isEmpty() || isShortForm(p.substring(i))) p else p.substring(0, i + 1) + rest.lowercase()
        if (rest.any { it.isUpperCase() }) return p                                     // iPhone, eMinem
        return p.substring(0, i) + p[i].titlecase() + rest
    }

    private fun isShortForm(p: String): Boolean = when {
        p in NOT_SHORT -> false
        p in SHORT -> true
        else -> p.length in 2..5 && p.all { it in 'A'..'Z' && it !in "AEIOUY" }
    }

    /** Vowel signs of Hindi and other Indian scripts belong to their letter. */
    private fun isMark(c: Char): Boolean {
        val t = Character.getType(c)
        return t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() || c == '\u200D' || c == '\u200C'
    }

    private val ARTIST_SPLIT = Regex("\\s*[,&;/]\\s*|\\s(?:feat\\.?|ft\\.?|x)\\s", RegexOption.IGNORE_CASE)
    private val INVISIBLE = Regex("[\\u200B\\u2060\\uFEFF]")               // never the joiners Hindi letters need
    private val SPACES = Regex("[\\s\\u00A0\\u2000-\\u200A\\u202F\\u3000]+")
    private val SPACE_BEFORE = Regex(" ([,;])")
    private val COMMA_TIGHT = Regex("([,;])(?=\\p{L})")
    private val INITIALS = Regex("(?:\\p{L}\\.)+\\p{L}?")
    private val SMALL = setOf("feat", "ft", "vs", "x")
    private val NOT_SHORT = setOf("MR", "MRS", "DR", "ST", "VS", "FT", "JR", "SR", "HMM")
    private val SHORT = setOf("AR", "OST", "II", "III", "IV", "VI", "VII", "VIII", "IX", "XI", "XII", "USA", "UK", "UAE", "VIP", "EP",
        "EDM", "AP", "AC", "ABBA", "ABCD", "AKA", "MTV", "NCS", "INXS", "OMG", "OK", "OG", "IPL")
}
