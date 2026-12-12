package com.sushant.vocabone.data

import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Lower-case, trimmed, single spaces: used for duplicate checks and search. */
fun normalize(s: String): String = s.trim().lowercase().replace(Regex("\\s+"), " ")

/**
 * Spaced revision (his pick: automatic smart schedule).
 * Wrong → back tomorrow (interval 1). Right → next step of 3, 7, 15, 30, 60 days.
 * Mastered = interval ≥ 30 days.
 */
object Srs {
    val STEPS = listOf(3, 7, 15, 30, 60)
    const val MASTERED_DAYS = 30

    fun next(interval: Int, correct: Boolean): Int =
        if (!correct) 1 else STEPS.firstOrNull { it > interval } ?: STEPS.last()

    fun apply(w: Word, correct: Boolean, today: Long): Word {
        val iv = next(w.intervalDays, correct)
        return w.copy(
            intervalDays = iv, dueDay = today + iv,
            correctTotal = w.correctTotal + if (correct) 1 else 0,
            lapses = w.lapses + if (correct) 0 else 1,
            updatedAt = System.currentTimeMillis(),
        )
    }
}

/** Mistakes list: a word leaves after 3 right answers in a row (his pick). */
object MistakeRules {
    const val TO_CLEAR = 3

    /** Returns the new streak, or null when the word should leave the list. */
    fun afterCorrect(streak: Int): Int? = (streak + 1).takeIf { it < TO_CLEAR }
}

/** Streak = consecutive days (ending today or yesterday) with at least one revised word. */
object Streak {
    fun days(revisedDays: Set<Long>, today: Long): Int {
        var d = if (today in revisedDays) today else today - 1
        var n = 0
        while (d in revisedDays) { n++
            d-- }
        return n
    }
}

enum class QType { SYNONYM, ANTONYM, REVERSE, ODD }

/** Options are shown in one form (first letter capital) so a saved headword never stands out from synonyms. */
fun displayForm(s: String): String = s.trim().replaceFirstChar { it.titlecase(java.util.Locale.US) }

@Serializable
data class Question(
    val type: QType,
    val wordId: Long,
    /** The word being asked (or, for REVERSE, the synonym shown). */
    val prompt: String,
    val hint: String,
    val options: List<String>,
    val answer: Int,
)

/**
 * Builds MCQ questions from the saved words, offline.
 * - SYNONYM / ANTONYM: word → pick its synonym / antonym; wrong options = other words and their synonyms,
 *   plus (when [antonymTraps]) the word's own antonym as a trap in a synonym question and vice versa.
 * - REVERSE: a synonym is shown → pick the main word.
 * - ODD: three synonyms + one antonym of the same word → pick the antonym.
 * - [synonymsAsQuestions]: a saved synonym can also be the question word (its synonyms = the word + siblings).
 */
class QuizBuilder(
    private val words: List<WordFull>,
    private val random: Random = Random.Default,
    private val synonymsAsQuestions: Boolean = true,
    private val antonymTraps: Boolean = true,
) {
    private val pool: List<String> = words.flatMap { listOf(it.word.text) + it.synonyms + it.antonyms }.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { normalize(it) }

    // every saved relation, across all words, so a "wrong" option can never also be a right answer
    // (two saved words can share a synonym, e.g. Fair and Just both list "impartial")
    private val relSyn: Map<String, Set<String>> = buildMap<String, MutableSet<String>> {
        words.forEach { w ->
            val group = (w.synonyms + w.word.text).map { normalize(it) }.filter { it.isNotEmpty() }.toSet()
            group.forEach { getOrPut(it) { mutableSetOf() } += group }
        }
    }
    private val relAnt: Map<String, Set<String>> = buildMap<String, MutableSet<String>> {
        words.forEach { w ->
            val group = (w.synonyms + w.word.text).map { normalize(it) }.filter { it.isNotEmpty() }.toSet()
            val ants = w.antonyms.map { normalize(it) }.filter { it.isNotEmpty() }.toSet()
            group.forEach { getOrPut(it) { mutableSetOf() } += ants }
            ants.forEach { getOrPut(it) { mutableSetOf() } += group }
        }
    }

    private fun alsoRight(type: QType, prompt: String): Set<String> = when (type) {
        QType.ANTONYM -> relAnt[normalize(prompt)].orEmpty()
        QType.SYNONYM, QType.REVERSE -> relSyn[normalize(prompt)].orEmpty()
        QType.ODD -> emptySet()
    }

    private fun distractors(exclude: Set<String>, n: Int, prefer: List<String> = emptyList()): List<String> {
        val out = mutableListOf<String>()
        prefer.filter { normalize(it) !in exclude }.shuffled(random).forEach { if (out.size < n && out.none { o -> normalize(o) == normalize(it) }) out += it }
        pool.shuffled(random).forEach { if (out.size < n && normalize(it) !in exclude && out.none { o -> normalize(o) == normalize(it) }) out += it }
        return out
    }

    private fun mcq(type: QType, w: WordFull, prompt: String, hint: String, right: String, exclude: Set<String>, traps: List<String>): Question? {
        val wrong = distractors(exclude + normalize(right) + alsoRight(type, prompt), 3, traps)
        if (wrong.size < 3) return null
        val opts = (wrong + right).shuffled(random)
        return Question(type, w.word.id, prompt, hint, opts.map(::displayForm), opts.indexOf(right))
    }

    fun build(w: WordFull, type: QType): Question? {
        val syn = w.synonyms
        val ant = w.antonyms
        val hint = listOf(w.firstPos, w.firstDefinition).filter { it.isNotBlank() }.joinToString(" · ")
        val own = (syn + ant + w.word.text).map { normalize(it) }.toSet()
        // traps (the opposite list) may appear as wrong options; everything else of the word stays out
        val synSide = (syn + w.word.text).map { normalize(it) }.toSet()
        val antSide = (ant + w.word.text).map { normalize(it) }.toSet()
        return when (type) {
            QType.SYNONYM -> if (syn.isEmpty()) null else mcq(type, w, w.word.text, hint, syn.random(random), if (antonymTraps) synSide else own, if (antonymTraps) ant else emptyList())

            QType.ANTONYM -> if (ant.isEmpty()) null else mcq(type, w, w.word.text, hint, ant.random(random), if (antonymTraps) antSide else own, if (antonymTraps) syn else emptyList())

            QType.REVERSE -> if (syn.isEmpty()) null else mcq(type, w, syn.random(random), "", w.word.text, if (antonymTraps) synSide else own, if (antonymTraps) ant else emptyList())

            QType.ODD -> {
                if (syn.size < 3 || ant.isEmpty()) return null
                val odd = ant.random(random)
                val opts = (syn.shuffled(random).take(3) + odd).shuffled(random)
                Question(type, w.word.id, w.word.text, "", opts.map(::displayForm), opts.indexOf(odd))
            }
        }
    }

    /** A synonym used as the question word: its "synonyms" are the main word and the other synonyms. */
    private fun fromSynonym(w: WordFull, type: QType): Question? {
        val syn = w.synonyms
        if (syn.size < 2 || type != QType.SYNONYM) return null
        val asked = syn.random(random)
        val right = (syn - asked + w.word.text).random(random)
        val own = (syn + w.word.text + if (antonymTraps) emptyList() else w.antonyms).map { normalize(it) }.toSet()
        return mcq(type, w, asked, "", right, own, if (antonymTraps) w.antonyms else emptyList())
    }

    /** [noRepeat]: each word is asked at most once (mistakes / due practice), so the set can be shorter than [count]. */
    fun questions(count: Int, types: Set<QType>, from: List<WordFull> = words, noRepeat: Boolean = false): List<Question> {
        if (types.isEmpty() || from.isEmpty()) return emptyList()
        val out = mutableListOf<Question>()
        var guard = 0
        val order = from.shuffled(random).toMutableList()
        while (out.size < count && guard < count * 20) {
            guard++
            if (order.isEmpty()) {
                if (noRepeat) break
                order += from.shuffled(random)
            }
            val w = order.removeAt(0)
            val t = types.random(random)
            val q = if (synonymsAsQuestions && t == QType.SYNONYM && random.nextInt(4) == 0) fromSynonym(w, t) ?: build(w, t) else build(w, t)
            if (q != null) out += q
        }
        return out
    }
}

/** Negative marking choices for exam mode; CUSTOM uses the fraction stored in ExamPrefs. */
enum class Negative(val num: Int, val den: Int) {
    OFF(0, 1),
    QUARTER(1, 4),
    THIRD(1, 3),
    CUSTOM(1, 2);

    fun netX100(correct: Int, wrong: Int): Int = NegMark(num, den).netX100(correct, wrong)
}

/** The marks cut per wrong answer, −num/den. Stored in results as "num/den". */
data class NegMark(val num: Int, val den: Int) {
    val off: Boolean get() = num == 0
    val label: String get() = "−$num/$den"

    /** Net score ×100 so it stays exact (38.5 → 3850), rounded to the nearest 0.01. */
    fun netX100(correct: Int, wrong: Int): Int = correct * 100 - (wrong * 100 * num + den / 2) / den
    fun encode(): String = "$num/$den"

    companion object {
        val OFF = NegMark(0, 1)

        /** Reads "1/4", or the enum names saved by the first build (QUARTER, THIRD, OFF). */
        fun decode(s: String): NegMark = runCatching { Negative.valueOf(s).let { NegMark(it.num, it.den) } }.getOrNull()
            ?: parse(s) ?: OFF

        /** "1/2" → NegMark(1, 2); null unless 0 < num ≤ den ≤ 99. */
        fun parse(s: String): NegMark? {
            val m = Regex("""^\s*(\d{1,2})\s*/\s*(\d{1,2})\s*$""").find(s) ?: return null
            val n = m.groupValues[1].toInt()
            val d = m.groupValues[2].toInt()
            return if (n in 1..d && d >= 1) NegMark(n, d) else null
        }
    }
}

fun formatScoreX100(x: Int): String = if (x % 100 == 0) (x / 100).toString() else String.format(java.util.Locale.US, "%.2f", x / 100.0).trimEnd('0').trimEnd('.')
