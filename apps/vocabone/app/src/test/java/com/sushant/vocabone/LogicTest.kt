package com.sushant.vocabone

import com.sushant.vocabone.data.ANT
import com.sushant.vocabone.data.AutoFill
import com.sushant.vocabone.data.Backup
import com.sushant.vocabone.data.BugReport
import com.sushant.vocabone.data.ExamPrefs
import com.sushant.vocabone.data.Meaning
import com.sushant.vocabone.data.MeaningDraft
import com.sushant.vocabone.data.MeaningWithTerms
import com.sushant.vocabone.data.MistakeRules
import com.sushant.vocabone.data.NegMark
import com.sushant.vocabone.data.Negative
import com.sushant.vocabone.data.QType
import com.sushant.vocabone.data.QuizBuilder
import com.sushant.vocabone.data.RelationTerm
import com.sushant.vocabone.data.Reminders
import com.sushant.vocabone.data.SYN
import com.sushant.vocabone.data.Srs
import com.sushant.vocabone.data.Streak
import com.sushant.vocabone.data.SuggestedMeaning
import com.sushant.vocabone.data.Word
import com.sushant.vocabone.data.WordDraft
import com.sushant.vocabone.data.WordFull
import com.sushant.vocabone.data.displayForm
import com.sushant.vocabone.data.formatScoreX100
import com.sushant.vocabone.data.mergeMeaning
import com.sushant.vocabone.data.mergeSuggestions
import com.sushant.vocabone.data.normalize
import com.sushant.vocabone.ui.screens.letterOf
import com.sushant.vocabone.ui.screens.sections
import java.time.LocalDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private var nextId = 1L
    private fun word(text: String, syn: List<String>, ant: List<String>, pos: String = "adjective"): WordFull {
        val id = nextId++
        val m = Meaning(id = id, wordId = id, pos = pos, definition = "meaning of $text")
        val terms = syn.mapIndexed { i, t -> RelationTerm(meaningId = id, type = SYN, term = t, termNorm = normalize(t), position = i) } +
            ant.mapIndexed { i, t -> RelationTerm(meaningId = id, type = ANT, term = t, termNorm = normalize(t), position = i) }
        return WordFull(Word(id = id, text = text, norm = normalize(text)), listOf(MeaningWithTerms(m, terms)))
    }

    private val words = listOf(
        word("Abundant", listOf("plentiful", "ample", "copious"), listOf("scarce", "sparse")),
        word("Benevolent", listOf("kind", "generous", "charitable"), listOf("malevolent")),
        word("Candid", listOf("frank", "honest", "open"), listOf("guarded")),
        word("Cordial", listOf("amiable", "friendly", "genial"), listOf("hostile")),
        word("Brevity", listOf("conciseness"), listOf("verbosity"), "noun"),
    )

    @Test
    fun sharedSynonymNeverGivesTwoRightAnswers() {
        val words = listOf(
            word("Fair", listOf("impartial", "just"), listOf("biased")),
            word("Neutral", listOf("impartial", "unbiased"), listOf("partisan")),
            word("Happy", listOf("glad"), listOf("sad")),
            word("Brave", listOf("bold"), listOf("timid")),
            word("Calm", listOf("serene"), listOf("agitated")),
            word("Quick", listOf("rapid"), listOf("slow")),
        )
        repeat(200) { seed ->
            val b = QuizBuilder(words, Random(seed), synonymsAsQuestions = true)
            b.questions(10, setOf(QType.REVERSE, QType.SYNONYM)).forEach { q ->
                val n = q.options.map { normalize(it) }
                if (q.type == QType.REVERSE && normalize(q.prompt) == "impartial") {
                    assertEquals(1, n.count { it == "fair" || it == "neutral" })
                }
                if (q.type == QType.SYNONYM && normalize(q.prompt) == "impartial") {
                    assertEquals(1, n.count { it in setOf("fair", "neutral", "just", "unbiased") })
                }
            }
        }
    }

    @Test
    fun negativeThirdRoundsToNearest() {
        assertEquals(-67, Negative.THIRD.netX100(0, 2))
        assertEquals(-33, Negative.THIRD.netX100(0, 1))
    }

    @Test
    fun hiddenDiagnosticsIsNotALaunchRoute() {
        assertFalse(com.sushant.vocabone.ui.SAFE_ROUTE.matches("diagnostics"))
        assertTrue(com.sushant.vocabone.ui.SAFE_ROUTE.matches("practice"))
    }

    @Test
    fun mistakesPracticeAsksEachWordOnce() {
        val words = (1..8).map { word("W$it", listOf("s${it}a", "s${it}b"), listOf("a$it")) }
        val q = QuizBuilder(words, Random(3)).questions(20, setOf(QType.SYNONYM), from = words.take(3), noRepeat = true)
        assertTrue(q.size <= 3)
        assertEquals(q.size, q.map { it.wordId }.distinct().size)
    }

    @Test
    fun customNegativeMarking() {
        assertEquals(NegMark(1, 2), NegMark.parse("1/2"))
        assertNull(NegMark.parse("3/2"))
        assertNull(NegMark.parse("0/4"))
        assertNull(NegMark.parse("abc"))
        assertEquals(NegMark(1, 4), NegMark.decode("QUARTER")) // results saved by the first build
        assertEquals(NegMark(2, 5), NegMark.decode("2/5"))
        assertEquals(800, NegMark(1, 2).netX100(correct = 10, wrong = 4))
        val e = ExamPrefs(negative = Negative.CUSTOM, customNum = 1, customDen = 5)
        assertEquals(NegMark(1, 5), e.mark)
        assertEquals(NegMark(1, 3), ExamPrefs(negative = Negative.THIRD).mark)
    }

    @Test
    fun backupVersion1StillReadsAndMergeUnitesTerms() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val v1 = """{"app":"VocabOne","version":1,"exportedAt":1,"words":[{"text":"Fair","createdAt":1,"intervalDays":0,"dueDay":0,"correctTotal":0,"lapses":0,"meanings":[]}]}"""
        val b = json.decodeFromString(Backup.serializer(), v1)
        assertEquals(1, b.words.size)
        assertTrue(b.mistakes.isEmpty() && b.results.isEmpty())
        val cur = listOf(MeaningDraft("adjective", "Just", "", listOf("impartial"), listOf("biased")))
        val merged = cur.mergeMeaning(MeaningDraft("", "just", "", listOf("equitable", "Impartial"), emptyList()))
        assertEquals(1, merged.size)
        assertEquals(listOf("impartial", "equitable"), merged[0].synonyms)
        assertEquals(2, cur.mergeMeaning(MeaningDraft("adjective", "Light in colour")).size)
    }

    @Test
    fun optionsShareOneLetterCase() {
        assertEquals("Plentiful", displayForm(" plentiful"))
        assertEquals("Ambiguous", displayForm("Ambiguous"))
    }

    @Test fun normalizeTrimsAndLowers() { assertEquals("look up", normalize("  Look   Up ")) }

    @Test fun srsSchedule() {
        assertEquals(1, Srs.next(15, correct = false))
        assertEquals(3, Srs.next(0, true))
        assertEquals(7, Srs.next(3, true))
        assertEquals(15, Srs.next(7, true))
        assertEquals(30, Srs.next(15, true))
        assertEquals(60, Srs.next(30, true))
        assertEquals(60, Srs.next(60, true))
        val w = Srs.apply(Word(text = "a", norm = "a"), correct = true, today = 100)
        assertEquals(103, w.dueDay)
        assertEquals(1, w.correctTotal)
    }

    @Test fun mistakeLeavesAfterThreeInARow() {
        assertEquals(1, MistakeRules.afterCorrect(0))
        assertEquals(2, MistakeRules.afterCorrect(1))
        assertNull(MistakeRules.afterCorrect(2))
    }

    @Test fun streakCountsBackFromTodayOrYesterday() {
        assertEquals(3, Streak.days(setOf(10, 9, 8, 5), 10))
        assertEquals(3, Streak.days(setOf(9, 8, 7), 10)) // today not done yet: streak still alive
        assertEquals(0, Streak.days(setOf(5), 10))
    }

    @Test fun negativeMarkingIsExact() {
        assertEquals(3850, Negative.QUARTER.netX100(correct = 40, wrong = 6))
        assertEquals("38.5", formatScoreX100(3850))
        assertEquals("40", formatScoreX100(Negative.OFF.netX100(40, 6)))
        assertEquals("38", formatScoreX100(Negative.THIRD.netX100(40, 6)))
    }

    @Test fun quizQuestionsHaveFourDistinctOptionsAndTheRightAnswer() {
        val b = QuizBuilder(words, Random(7))
        val qs = b.questions(40, QType.entries.toSet())
        assertEquals(40, qs.size)
        qs.forEach { q ->
            assertEquals(4, q.options.size)
            assertEquals(4, q.options.map(::normalize).toSet().size)
            assertTrue(q.answer in 0..3)
            val w = words.first { it.word.id == q.wordId }
            val right = q.options[q.answer]
            fun List<String>.has(x: String) = any { normalize(it) == normalize(x) }
            when (q.type) {
                QType.SYNONYM -> assertTrue(w.synonyms.has(right) || normalize(right) == normalize(w.word.text))
                QType.ANTONYM -> assertTrue(w.antonyms.has(right))
                QType.REVERSE -> assertEquals(normalize(w.word.text), normalize(right))
                QType.ODD -> assertTrue(w.antonyms.has(right))
            }
            // only one option can be right: in a synonym question no other option is a synonym of the word
            if (q.type == QType.SYNONYM && q.prompt == w.word.text) assertEquals(1, q.options.count { normalize(it) in w.synonyms.map(::normalize) })
        }
    }

    @Test fun oddOneOutNeedsThreeSynonymsAndAnAntonym() {
        val b = QuizBuilder(words, Random(1))
        assertNull(b.build(words[4], QType.ODD)) // Brevity: 1 synonym
        val q = b.build(words[0], QType.ODD)!!
        assertEquals(1, q.options.count { o -> words[0].antonyms.any { normalize(it) == normalize(o) } })
    }

    @Test fun dictionaryParsingAndMerge() {
        val dict = """[{"word":"fair","meanings":[
            {"partOfSpeech":"adjective","definitions":[{"definition":"Treating people equally","example":"a fair trial","synonyms":["just"]}],"synonyms":["impartial"],"antonyms":["unjust"]},
            {"partOfSpeech":"adjective","definitions":[{"definition":"Light in colour"}],"synonyms":["pale"],"antonyms":[]},
            {"partOfSpeech":"noun","definitions":[{"definition":"A fete"}],"synonyms":[],"antonyms":[]}]}]"""
        val parsed = AutoFill.parseDictionary(dict)
        assertEquals(2, parsed.size) // adjective merged, noun kept
        val dm = AutoFill.parseDatamuse("""[{"word":"just","score":100},{"word":"equitable","score":90},{"word":"Fair","score":80}]""")
        val s = AutoFill.merge("Fair", parsed, dm, listOf("biased"))
        val first = s.meanings.first()
        assertEquals("adjective", first.pos)
        assertEquals("a fair trial", first.example)
        assertTrue("no duplicates", first.synonyms.size == first.synonyms.map(::normalize).toSet().size)
        assertFalse("never the word itself", first.synonyms.any { normalize(it) == "fair" })
        assertTrue(first.antonyms.containsAll(listOf("unjust", "biased")))
        assertTrue(AutoFill.parseDictionary("{\"title\":\"No Definitions Found\"}").isEmpty())
        assertTrue(AutoFill.merge("x", emptyList(), emptyList(), emptyList()).isEmpty)
    }

    @Test fun suggestionsFillTheBlankMeaningWithoutDuplicates() {
        val d = WordDraft(text = "Abundant", meanings = listOf(MeaningDraft(synonyms = listOf("ample"))))
        val m = d.mergeSuggestions(listOf(SuggestedMeaning("adjective", "plenty", "", listOf("Ample", "copious"), listOf("scarce"))))
        assertEquals(1, m.meanings.size)
        assertEquals(listOf("ample", "copious"), m.meanings[0].synonyms)
        val blank = WordDraft(text = "x").mergeSuggestions(listOf(SuggestedMeaning("noun", "a"), SuggestedMeaning("verb", "b")))
        assertEquals(2, blank.meanings.size)
        assertEquals("noun", blank.meanings[0].pos)
    }

    @Test fun reminderDelay() {
        val now = LocalDateTime.of(2026, 12, 12, 19, 30)
        assertEquals(30, Reminders.delayMinutes(now, 20 * 60))
        assertEquals(24 * 60 - 30, Reminders.delayMinutes(now, 19 * 60))
    }

    @Test fun letterSections() {
        assertEquals('A', letterOf("abundant"))
        assertEquals('#', letterOf("4th"))
        assertEquals('#', letterOf("  "))
        val s = sections(words + word("7-up", emptyList(), emptyList()))
        assertEquals(listOf('A', 'B', 'C', '#'), s.map { it.letter })
        assertEquals(listOf("Candid", "Cordial"), s.first { it.letter == 'C' }.words.map { it.word.text })
    }

    @Test fun bugReportHasEverythingClaudeNeeds() {
        val text = BugReport.build(
            BugReport.Facts(
                app = "VocabOne", versionName = "1.0.0", versionCode = 1, android = "17", api = 37, device = "Google Pixel 8",
                fontScale = 1.4f, widthDp = 411, heightDp = 914, theme = "DARK", pureBlack = true,
                counters = mapOf("word_saved" to 3L), crashLog = "=== old\nA\n=== 01 Dec 2026 · v1.0.0\njava.lang.IllegalStateException: boom",
                recentLog = "I/VocabOne: hello", time = "12 Dec 2026 10:00:00",
            ),
        )
        listOf("version: 1.0.0 (1)", "API 37", "Google Pixel 8", "fontScale: 1.4", "411x914 dp", "theme: DARK · pureBlack: true",
            "word_saved = 3", "IllegalStateException: boom", "I/VocabOne: hello").forEach { assertTrue(it, text.contains(it)) }
        assertTrue("only the last crash", !text.contains("=== old"))
    }
}
