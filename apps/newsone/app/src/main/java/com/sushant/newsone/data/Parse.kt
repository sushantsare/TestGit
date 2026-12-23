package com.sushant.newsone.data

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** Epoch day of "now" in the phone's zone. */
fun today(): Long = LocalDate.now(ZoneId.systemDefault()).toEpochDay()

/** The 15 topics he picked (topic filter chips; no exam filter). Order = chip order. */
object Topics {
    const val NATIONAL = "National"
    const val INTERNATIONAL = "International"
    const val ECONOMY = "Economy"
    const val BANKING = "Banking"
    const val POLITY = "Polity"
    const val SCHEMES = "Schemes"
    const val BIHAR = "Bihar"
    const val AWARDS = "Awards"
    const val APPOINTMENTS = "Appointments"
    const val SPORTS = "Sports"
    const val DAYS = "Important Days"
    const val REPORTS = "Reports"
    const val SCITECH = "Science & Tech"
    const val DEFENCE = "Defence"
    const val ENVIRONMENT = "Environment"

    val all = listOf(ECONOMY, BANKING, BIHAR, POLITY, NATIONAL, INTERNATIONAL, SCHEMES, APPOINTMENTS, AWARDS, SPORTS, REPORTS, SCITECH, DEFENCE, ENVIRONMENT, DAYS)

    /** Keyword rules (lowercase, whole-word-ish). First match order does not matter: an item can carry several topics. */
    private val rules: Map<String, List<String>> = mapOf(
        BANKING to listOf("rbi", "reserve bank", "bank", "banking", "nbfc", "repo rate", "upi", "npci", "sebi", "nabard", "sidbi", "loan", "deposit", "payments bank", "basel", "mpc"),
        ECONOMY to listOf("gdp", "inflation", "cpi", "wpi", "fiscal", "budget", "gst", "economy", "economic", "export", "import", "trade", "investment", "fdi", "growth rate", "rupee", "tax", "msme", "industry", "crore"),
        BIHAR to listOf("bihar", "patna", "gaya", "nalanda", "bhagalpur", "muzaffarpur", "darbhanga", "purnia", "siwan", "banka", "rajgir", "vaishali", "bodh gaya", "bpsc"),
        POLITY to listOf("constitution", "parliament", "lok sabha", "rajya sabha", "supreme court", "high court", "bill", "act,", " act ", "amendment", "election commission", "governor", "ordinance", "article "),
        SCHEMES to listOf("scheme", "yojana", "mission", "abhiyan", "programme", "pm-", "pradhan mantri", "initiative", "portal launched"),
        APPOINTMENTS to listOf("appointed", "takes charge", "took charge", "named as", "sworn in", "assumes charge", "elected as", "new chief", "new chairman", "new ceo", "re-appointed", "reappointed"),
        AWARDS to listOf("award", "awarded", "prize", "honoured", "honored", "conferred", "padma", "bharat ratna", "nobel", "felicitated"),
        SPORTS to listOf("cup", "championship", "olympic", "tournament", "medal", "cricket", "hockey", "football", "chess", "badminton", "tennis", "athlete", "league", "wins title", "grand prix"),
        DAYS to listOf("day is observed", "day observed", "celebrated on", "observed on", "international day", "national day", "world day", " diwas", "observed every year"),
        REPORTS to listOf("index", "report", "ranking", "ranked", "survey", "rank ", "ranks "),
        SCITECH to listOf("isro", "satellite", "launch vehicle", "space", "technology", "ai ", "artificial intelligence", "quantum", "semiconductor", "drdo", "research", "scientist", "vaccine", "gene"),
        DEFENCE to listOf("army", "navy", "air force", "iaf", "defence", "missile", "exercise", "military", "warship", "submarine", "drdo", "border security"),
        ENVIRONMENT to listOf("climate", "environment", "wildlife", "tiger", "forest", "biodiversity", "ramsar", "pollution", "emission", "carbon", "unesco", "national park", "sanctuary", "wetland"),
        INTERNATIONAL to listOf("united nations", " un ", "g20", "brics", "sco", "imf", "world bank", "bilateral", "summit", "foreign", "visit to", "embassy", "treaty", "usa", "china", "russia", "japan", "nepal", "bangladesh", "sri lanka", "pakistan"),
        NATIONAL to listOf("india", "union cabinet", "ministry", "government of india", "centre", "minister", "pm modi", "president murmu"),
    )

    /** Section headings the exam sites use ("NATIONAL AFFAIRS", "APPOINTMENTS & RESIGNATIONS"…). */
    fun fromSection(heading: String): String? {
        val h = heading.lowercase(Locale.ROOT)
        return when {
            "bihar" in h -> BIHAR
            "international" in h -> INTERNATIONAL
            "national" in h -> NATIONAL
            "banking" in h || "finance" in h -> BANKING
            "econom" in h || "business" in h -> ECONOMY
            "appoint" in h || "resign" in h -> APPOINTMENTS
            "award" in h || "recognition" in h -> AWARDS
            "sport" in h -> SPORTS
            "important day" in h || "days" in h -> DAYS
            "rank" in h || "report" in h -> REPORTS
            "science" in h || "technology" in h -> SCITECH
            "defence" in h || "defense" in h -> DEFENCE
            "environment" in h -> ENVIRONMENT
            "scheme" in h -> SCHEMES
            "polity" in h || "government" in h -> POLITY
            else -> null
        }
    }

    /** All topics whose keywords appear in [text]; [hint] (a section heading or "Bihar" page) goes first. National when nothing matches. */
    fun tag(text: String, hint: String? = null): List<String> {
        val t = " " + text.lowercase(Locale.ROOT) + " "
        val found = LinkedHashSet<String>()
        if (hint != null) found += hint
        for ((topic, words) in rules) if (words.any { it in t }) found += topic
        if (found.isEmpty()) found += NATIONAL
        // "National" is only a fallback when something more specific matched
        if (found.size > 2 && hint != NATIONAL) found.remove(NATIONAL)
        return found.take(3)
    }
}

/** Text helpers used by every reader. */
object Text {
    private val ws = Regex("\\s+")
    fun clean(s: String): String = s.replace('\u00a0', ' ').replace(ws, " ").trim()

    /** Lowercase word tokens without short stop words (duplicate matching, threads, search). */
    private val stop = setOf("the", "and", "for", "with", "from", "into", "its", "has", "have", "was", "are", "will", "this", "that", "of", "in", "on", "to", "a", "an", "at", "by", "as", "is", "be", "new", "india", "indian")
    fun tokens(s: String): Set<String> = s.lowercase(Locale.ROOT).split(Regex("[^a-z0-9]+")).filter { it.length > 2 && it !in stop }.toSet()

    /** Jaccard similarity of two titles' tokens. */
    fun similarity(a: String, b: String): Double {
        val x = tokens(a)
        val y = tokens(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        return (x intersect y).size.toDouble() / (x union y).size
    }

    /** A one-liner: the headline if it reads as a fact, else the first sentence of the body (max ~220 chars). */
    fun oneLiner(title: String, body: String): String {
        val t = clean(title).trimEnd('.', ' ')
        if (t.split(' ').size >= 6) return t
        val first = clean(body).split(Regex("(?<=[.!?])\\s+")).firstOrNull { it.length > 40 } ?: return t
        return if (first.length > 220) first.take(217).trimEnd() + "…" else first.trimEnd('.')
    }

    /** "Label: value" lines and bullet points that read as facts → key facts (max 6). */
    fun keyFacts(lines: List<String>): List<String> {
        val facts = lines.map { clean(it) }.filter { it.length in 8..180 }
            .filter { it.contains(':') || it.any(Char::isDigit) }
        return facts.distinct().take(6)
    }
}

/** Dedupe: an item is a copy of an earlier one when titles are ≥ 60% similar within two days. */
object Dedupe {
    const val THRESHOLD = 0.6
    fun isSame(aTitle: String, aDay: Long, bTitle: String, bDay: Long): Boolean =
        kotlin.math.abs(aDay - bDay) <= 2 && Text.similarity(aTitle, bTitle) >= THRESHOLD
}

/** Rule-based extraction for the Explore tables and generated MCQs (no AI). */
object Extract {
    data class Found(val kind: String, val key: String, val value: String)

    const val WHO = "whoswho"
    const val NUMBER = "number"
    const val AWARD = "award"
    const val SPORT = "sport"
    const val DAY = "day"
    const val THREAD = "thread"

    private val appointed = Regex("^(.{3,60}?)\\s+(?:has been |is |was )?(?:appointed|named|re-?appointed|elected)\\s+(?:as\\s+)?(?:the\\s+)?(?:new\\s+)?(.{3,80}?)(?:\\s+(?:of|for)\\s+(.{2,60}?))?(?:[.;,]|$)", RegexOption.IGNORE_CASE)
    private val takesCharge = Regex("^(.{3,60}?)\\s+(?:takes|took|assumes|assumed)\\s+charge\\s+as\\s+(?:the\\s+)?(?:new\\s+)?(.{3,80}?)(?:[.;,]|$)", RegexOption.IGNORE_CASE)
    private val rank = Regex("(India|Bihar|[A-Z][a-z]+)\\s+(?:ranks?|ranked|placed|secures?|secured)\\s+(?:at\\s+)?(\\d{1,3}(?:st|nd|rd|th))\\s+(?:position\\s+)?(?:in|on|among)\\s+(?:the\\s+)?(.{4,90}?)(?:[.;,]|$)")
    private val wins = Regex("^(.{3,60}?)\\s+(?:wins?|won|bags?|bagged|clinch(?:es|ed)?)\\s+(?:the\\s+)?(.{4,90}?)(?:[.;,]|$)", RegexOption.IGNORE_CASE)
    private val awarded = Regex("^(.{3,60}?)\\s+(?:conferred|honoured|honored|awarded)\\s+(?:with\\s+)?(?:the\\s+)?(.{4,90}?)(?:[.;,]|$)", RegexOption.IGNORE_CASE)
    private val dayObs = Regex("((?:World|International|National)\\s+[A-Z][A-Za-z ]{2,50}?Day)\\s+(?:is\\s+)?(?:observed|celebrated)\\s+(?:on|every year on)\\s+(\\d{1,2}\\s+[A-Z][a-z]+)")

    /** Curated story-thread keys: items sharing a key form a timeline. */
    val threadKeys = listOf(
        "repo rate", "gdp", "inflation", "gst", "union budget", "bihar budget", "monetary policy", "upi", "isro", "chandrayaan", "gaganyaan",
        "g20", "brics", "quad", "census", "bihar election", "lok sabha", "supreme court", "padma", "olympic", "world cup", "asian games",
        "global innovation index", "human development index", "happiness report", "forex reserves", "fdi", "sebi", "nabard", "niti aayog",
    )

    fun all(text: String, topics: List<String>): List<Found> {
        val t = Text.clean(text)
        val out = mutableListOf<Found>()
        (appointed.find(t) ?: takesCharge.find(t))?.let { m ->
            val person = m.groupValues[1].trim()
            var post = m.groupValues[2].trim()
            val org = m.groupValues.getOrNull(3)?.trim().orEmpty()
            if (org.isNotEmpty()) post = "$post of $org"
            if (person.split(' ').size <= 7 && post.length >= 3) out += Found(WHO, post.take(80), person)
        }
        rank.find(t)?.let { out += Found(NUMBER, it.groupValues[3].trim().take(90), "${it.groupValues[1]} · ${it.groupValues[2]}") }
        if (Topics.SPORTS in topics) wins.find(t)?.let { out += Found(SPORT, it.groupValues[2].trim().take(90), it.groupValues[1].trim()) }
        if (Topics.AWARDS in topics) (awarded.find(t) ?: wins.find(t))?.let { out += Found(AWARD, it.groupValues[2].trim().take(90), it.groupValues[1].trim()) }
        dayObs.find(t)?.let { out += Found(DAY, it.groupValues[1].trim(), it.groupValues[2].trim()) }
        val low = t.lowercase(Locale.ROOT)
        threadKeys.filter { it in low }.take(2).forEach { out += Found(THREAD, it, "") }
        return out
    }
}

/** A generated multiple-choice question. [answer] is the index of the right option. */
data class GenMcq(val question: String, val options: List<String>, val answer: Int, val explanation: String, val topic: String)

/**
 * MCQs without AI: the exam sites don't publish options in a readable form, so questions are built from facts
 * the rules found (who was appointed, who won, ranks, days), with wrong options drawn from other facts of the same
 * kind. A question is made only when 3 real distractors exist.
 */
object McqGen {
    fun fromExtract(f: Extract.Found, pool: List<String>, topic: String, explanation: String, seed: Long): GenMcq? {
        val (q, right) = when (f.kind) {
            Extract.WHO -> "Who has been appointed as ${f.key}?" to f.value

            Extract.SPORT -> "Who won the ${f.key}?" to f.value

            Extract.AWARD -> "Who received the ${f.key}?" to f.value

            Extract.DAY -> "When is ${f.key} observed?" to f.value

            Extract.NUMBER -> {
                val (who, pos) = f.value.split(" · ").let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
                if (pos.isEmpty()) return null
                return numberQuestion(who, pos, f.key, topic, explanation, seed)
            }

            else -> return null
        }
        val wrong = pool.map { it.trim() }.filter { it.isNotEmpty() && !it.equals(right, ignoreCase = true) }.distinct()
        if (wrong.size < 3) return null
        val rnd = java.util.Random(seed)
        val picks = wrong.shuffled(rnd).take(3)
        val opts = (picks + right).shuffled(rnd)
        return GenMcq(q, opts, opts.indexOf(right), explanation, topic)
    }

    private val numTok = Regex("(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d+)?)(st|nd|rd|th)?")

    /**
     * A key-fact line "Outlay: Rs 2,000 crore" under a headline → "…: what is the outlay?" with three nearby
     * numbers in the same format as wrong options. Facts without a number give no question.
     */
    fun fromFact(headline: String, fact: String, topic: String, seed: Long): GenMcq? {
        val label = fact.substringBefore(':', "").trim()
        val value = fact.substringAfter(':', "").trim()
        if (label.length !in 3..40 || value.isEmpty() || value.length > 70) {
            return fillIn(headline, if (label.length in 3..40 && value.isNotEmpty()) value else fact, topic, seed)
        }
        val m = numTok.find(value) ?: return null
        val raw = m.groupValues[1]
        val suffix = m.groupValues[2]
        val n = raw.replace(",", "").toDoubleOrNull() ?: return null
        if (n == 0.0) return null
        val rnd = java.util.Random(seed)
        val decimals = raw.substringAfter('.', "").length
        val isYear = suffix.isEmpty() && decimals == 0 && n in 1900.0..2100.0 && raw.length == 4
        val candidates: List<Double> = when {
            isYear || suffix.isNotEmpty() || (decimals == 0 && n < 20) -> listOf(-3, -2, -1, 1, 2, 3).map { n + it }.filter { it > 0 }
            else -> listOf(0.5, 0.75, 1.25, 1.5, 2.0).map { n * it }
        }
        fun fmt(x: Double): String {
            val body = when {
                isYear -> x.toLong().toString()
                decimals > 0 -> String.format(java.util.Locale.ROOT, "%.${decimals}f", x)
                raw.contains(',') -> indian(x.toLong())
                else -> x.toLong().toString()
            }
            val ord = if (suffix.isNotEmpty()) ordinal(x.toInt()).takeLast(2) else ""
            return value.replaceRange(m.range, body + ord)
        }
        val wrong = candidates.map(::fmt).filter { it != value }.distinct().shuffled(rnd).take(3)
        if (wrong.size < 3) return null
        val opts = (wrong + value).shuffled(rnd)
        val head = headline.trimEnd('.', ' ').let { if (it.length > 110) it.take(107).trimEnd() + "…" else it }
        return GenMcq("$head — what is the ${label.lowercase(java.util.Locale.ROOT)}?", opts, opts.indexOf(value), "$head. $fact", topic)
    }

    /** A fact sentence with a number → fill in the blank, wrong options are nearby numbers in the same format. */
    fun fillIn(headline: String, sentence: String, topic: String, seed: Long): GenMcq? {
        val t = sentence.trim()
        if (t.length !in 25..220) return null
        val m = numTok.findAll(t).firstOrNull { tok -> tok.value.length >= 2 || tok.groupValues[2].isNotEmpty() } ?: return null
        val asFact = "Answer: " + m.value
        val g = fromFact(headline, asFact, topic, seed) ?: return null
        val blanked = t.replaceRange(m.range, "____")
        return g.copy(question = "Fill in the blank: $blanked", explanation = "${headline.trimEnd('.')}. $t")
    }

    /** 1234567 → "12,34,567" (Indian grouping). */
    fun indian(v: Long): String {
        val s = v.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return "$rest,$last3"
    }

    /** "India ranked 39th in the Global Innovation Index" → options 37th…41th style nearby ranks. */
    fun numberQuestion(who: String, pos: String, what: String, topic: String, explanation: String, seed: Long): GenMcq? {
        val n = pos.takeWhile { it.isDigit() }.toIntOrNull() ?: return null
        val rnd = java.util.Random(seed)
        val near = (listOf(-3, -2, -1, 1, 2, 3, 5).map { n + it }.filter { it > 0 }).shuffled(rnd).take(3)
        val opts = (near + n).shuffled(rnd).map { ordinal(it) }
        return GenMcq("What was $who's rank in the $what?", opts, opts.indexOf(ordinal(n)), explanation, topic)
    }

    /** "General awareness" Q&A lists (question + bold answer) → MCQ with other answers of the same list as options. */
    fun fromQa(question: String, answer: String, otherAnswers: List<String>, topic: String, seed: Long): GenMcq? {
        val wrong = otherAnswers.filter { !it.equals(answer, ignoreCase = true) && it.isNotBlank() }.distinct()
        if (wrong.size < 3 || question.length < 10) return null
        val rnd = java.util.Random(seed)
        val opts = (wrong.shuffled(rnd).take(3) + answer).shuffled(rnd)
        return GenMcq(question, opts, opts.indexOf(answer), "", topic)
    }

    fun ordinal(n: Int): String {
        val suffix = if (n % 100 in 11..13) {
            "th"
        } else {
            when (n % 10) { 1 -> "st";
                2 -> "nd";
                3 -> "rd";
                else -> "th" }
        }
        return "$n$suffix"
    }
}

/** He reads in English only: drop items written mostly in Devanagari (PIB's feed sometimes mixes in Hindi). */
object Lang {
    fun isMostlyHindi(s: String): Boolean {
        val letters = s.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        return letters.count { it in '\u0900'..'\u097F' } * 10 > letters.length * 3
    }
}

/** Flashcards from one-liners: a fact with a number, name or place becomes a question; else headline → full line. */
object CardGen {
    private val number = Regex("(₹\\s?[\\d,.]+\\s?(?:crore|lakh|billion|million)?|\\d[\\d,.]*\\s?(?:%|per cent|crore|lakh|km|mw|gw)?)", RegexOption.IGNORE_CASE)

    private val year = Regex("(19|20)\\d{2}")
    private val acronym = Regex("\\b[A-Z]{2,6}\\b")

    data class Card(val front: String, val back: String)

    fun make(oneLiner: String, extracts: List<Extract.Found>): Card {
        val who = extracts.firstOrNull { it.kind == Extract.WHO }
        if (who != null) return Card("Who has been appointed as ${who.key}?", oneLiner)
        val win = extracts.firstOrNull { it.kind == Extract.SPORT || it.kind == Extract.AWARD }
        if (win != null) return Card("Who won the ${win.key}?", oneLiner)
        // years (2026) make poor blanks; prefer amounts, ranks and counts
        val m = number.findAll(oneLiner).firstOrNull { it.value.any(Char::isDigit) && !year.matches(it.value.trim()) }
        if (m != null) {
            val blanked = oneLiner.replaceRange(m.range, "____")
            return Card(blanked, oneLiner)
        }
        val org = acronym.find(oneLiner)
        if (org != null) return Card(oneLiner.replaceRange(org.range, "____"), oneLiner)
        return Card(oneLiner.substringBefore(';').substringBefore(',').take(90) + "…?", oneLiner)
    }
}

/** Smart repeat for flashcards: Leitner boxes 1, 2, 4, 8, 16 days. */
object Leitner {
    private val days = intArrayOf(1, 2, 4, 8, 16)
    fun next(box: Int, knew: Boolean): Int = if (knew) (box + 1).coerceAtMost(days.size - 1) else 0
    fun dueIn(box: Int): Int = days[box.coerceIn(0, days.lastIndex)]
}

/** Streak: consecutive study days ending today (or yesterday, so the streak isn't shown broken before today's study). */
object Streak {
    fun days(studied: Set<Long>, today: Long): Int {
        var d = if (today in studied) today else today - 1
        var n = 0
        while (d in studied) { n++
            d-- }
        return n
    }
}

/** Mistakes: a question leaves the pool after 2 right answers in a row (his rule). */
object Mistakes {
    const val CLEAR_AFTER = 2
    fun afterAnswer(rightStreak: Int, correct: Boolean): Int = if (correct) rightStreak + 1 else 0
    fun cleared(rightStreak: Int) = rightStreak >= CLEAR_AFTER
}

/** Retention: days to keep, or null = forever. Bookmarked or noted items are always kept. */
object Retention {
    fun cutoffDay(today: Long, keepDays: Int?): Long? = keepDays?.let { today - it }
}
