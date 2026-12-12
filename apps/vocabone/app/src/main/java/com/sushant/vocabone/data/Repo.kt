package com.sushant.vocabone.data

import androidx.room.withTransaction
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class MeaningDraft(
    val pos: String = "",
    val definition: String = "",
    val example: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
) {
    val isBlank get() = pos.isBlank() && definition.isBlank() && example.isBlank() && synonyms.isEmpty() && antonyms.isEmpty()
}

@Serializable
data class WordDraft(val id: Long = 0, val text: String = "", val meanings: List<MeaningDraft> = listOf(MeaningDraft()))

fun WordFull.toDraft() = WordDraft(
    word.id, word.text,
    sorted.map { MeaningDraft(it.meaning.pos, it.meaning.definition, it.meaning.example, it.synonyms, it.antonyms) }.ifEmpty { listOf(MeaningDraft()) },
)

/** Merge auto-fill picks into a draft: suggestions fill blank meanings first, then add new ones; no duplicate terms. */
fun WordDraft.mergeSuggestions(picked: List<SuggestedMeaning>): WordDraft {
    if (picked.isEmpty()) return this
    val list = meanings.toMutableList()
    picked.forEachIndexed { i, s ->
        // fill a meaning that has no definition yet and no conflicting part of speech, else add a new one
        val target = list.indexOfFirst { it.isBlank }.takeIf { it >= 0 }
            ?: list.indexOfFirst { it.definition.isBlank() && (it.pos.isBlank() || normalize(it.pos) == normalize(s.pos)) }
        val m = if (target != null && target >= 0) list[target] else null
        val merged = (m ?: MeaningDraft()).let { d ->
            d.copy(
                pos = d.pos.ifBlank { s.pos }, definition = d.definition.ifBlank { s.definition }, example = d.example.ifBlank { s.example },
                synonyms = (d.synonyms + s.synonyms).distinctBy(::normalize), antonyms = (d.antonyms + s.antonyms).distinctBy(::normalize),
            )
        }
        if (m != null && target != null && target >= 0) list[target] = merged else list += merged
        if (i > AutoFill.MAX_MEANINGS) return@forEachIndexed
    }
    return copy(meanings = list)
}

@Serializable
data class BackupWord(
    val text: String, val createdAt: Long, val intervalDays: Int, val dueDay: Long, val correctTotal: Int, val lapses: Int,
    val meanings: List<MeaningDraft>,
)

@Serializable
data class BackupMistake(val word: String, val wrongAnswer: String, val correctStreak: Int, val addedAt: Long)

@Serializable
data class BackupResult(
    val exam: Boolean, val total: Int, val correct: Int, val wrong: Int, val skipped: Int,
    val netScoreX100: Int, val negative: String, val durationMs: Long, val takenAt: Long,
)

/**
 * Backup file. Version 2 adds the optional mistakes list and test history (his Settings → Backup switches);
 * version 1 files (words + daily log only) still import, because the new lists default to empty.
 */
@Serializable
data class Backup(
    val app: String = "VocabOne",
    val version: Int = 2,
    val exportedAt: Long,
    val words: List<BackupWord>,
    val log: List<Pair<Long, Int>> = emptyList(),
    val mistakes: List<BackupMistake> = emptyList(),
    val results: List<BackupResult> = emptyList(),
)

/** Merges a backup meaning into a word's meanings: same definition (or both blank) → union of terms, else added. */
fun List<MeaningDraft>.mergeMeaning(m: MeaningDraft): List<MeaningDraft> {
    val i = indexOfFirst { normalize(it.definition) == normalize(m.definition) && (it.pos.isBlank() || m.pos.isBlank() || normalize(it.pos) == normalize(m.pos)) }
    if (i < 0) return filterNot { it.isBlank } + m
    val cur = this[i]
    return toMutableList().also {
        it[i] = cur.copy(
            pos = cur.pos.ifBlank { m.pos },
            example = cur.example.ifBlank { m.example },
            synonyms = (cur.synonyms + m.synonyms).distinctBy(::normalize),
            antonyms = (cur.antonyms + m.antonyms).distinctBy(::normalize),
        )
    }
}

fun today(): Long = LocalDate.now().toEpochDay()

class Repo(private val db: AppDb) {
    private val words = db.words()
    private val study = db.study()
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    fun observeAll(): Flow<List<WordFull>> = words.observeAll()
    fun observe(id: Long): Flow<WordFull?> = words.observe(id)
    fun observeCount() = words.observeCount()
    fun observeDue(day: Long) = words.observeDueCount(day)
    fun observeMastered() = words.observeMasteredCount(Srs.MASTERED_DAYS)
    fun observeMistakes() = study.observeMistakes()
    fun observeMistakeCount() = study.observeMistakeCount()
    fun observeResults() = study.observeResults(20)
    fun observeLogs(from: Long) = study.observeLogs(from)
    fun observePending(id: Long) = study.observePendingFor(id)

    suspend fun get(id: Long) = words.get(id)
    suspend fun findByText(text: String): Word? = words.byNorm(normalize(text))
    suspend fun count() = words.count()

    /** Saves (insert or replace content). Returns the word id, or -1 when the text belongs to another word. */
    suspend fun save(d: WordDraft, pending: Boolean = false): Long = db.withTransaction {
        val norm = normalize(d.text)
        val clash = words.byNorm(norm)
        if (clash != null && clash.id != d.id) return@withTransaction -1L
        val id = if (d.id == 0L) {
            words.insertWord(Word(text = d.text.trim(), norm = norm, pendingAutofill = pending))
        } else {
            val old = words.get(d.id)?.word ?: return@withTransaction -1L
            words.updateWord(old.copy(text = d.text.trim(), norm = norm, updatedAt = System.currentTimeMillis(), pendingAutofill = pending || old.pendingAutofill)) // stays pending until suggestions arrive or are applied
            words.deleteMeanings(d.id)
            d.id
        }
        d.meanings.filterNot { it.isBlank }.forEachIndexed { i, m ->
            val mid = words.insertMeaning(Meaning(wordId = id, pos = m.pos.trim(), definition = m.definition.trim(), example = m.example.trim(), position = i))
            val terms = m.synonyms.mapIndexed { p, t -> RelationTerm(meaningId = mid, type = SYN, term = t.trim(), termNorm = normalize(t), position = p) } +
                m.antonyms.mapIndexed { p, t -> RelationTerm(meaningId = mid, type = ANT, term = t.trim(), termNorm = normalize(t), position = p) }
            if (terms.isNotEmpty()) words.insertTerms(terms.filter { it.term.isNotEmpty() })
        }
        id
    }

    suspend fun delete(id: Long) = words.deleteWord(id)

    /** Undo for a delete: re-insert with its schedule. */
    suspend fun restore(full: WordFull) {
        val id = save(full.toDraft().copy(id = 0))
        if (id > 0) words.get(id)?.word?.let { words.updateWord(it.copy(intervalDays = full.word.intervalDays, dueDay = full.word.dueDay, correctTotal = full.word.correctTotal, lapses = full.word.lapses, createdAt = full.word.createdAt)) }
    }

    enum class Scope { ALL, SYN, ANT }

    suspend fun search(q: String, scope: Scope): List<WordFull> {
        val n = normalize(q)
        if (n.isEmpty()) return emptyList()
        val ids = words.searchIds("%$n%", scope.name)
        if (ids.isEmpty()) return emptyList()
        val list = words.byIds(ids)
        // the word itself first, then prefix matches, then the rest A–Z
        return list.sortedWith(compareBy({
            if (it.word.norm == n) {
                0
            } else if (it.word.norm.startsWith(n)) {
                1
            } else {
                2
            }
        }, { it.word.norm }))
    }

    suspend fun all() = words.allFull()
    suspend fun due(limit: Int) = words.due(today(), limit)
    suspend fun mistakeWords(): List<WordFull> = words.byIds(study.mistakeIds())

    /** One answer in a quiz, exam or flashcard session. */
    suspend fun recordAnswer(wordId: Long, correct: Boolean, wrongAnswer: String?, schedule: Boolean) = db.withTransaction {
        val w = words.get(wordId)?.word ?: return@withTransaction
        if (schedule) words.updateWord(Srs.apply(w, correct, today()))
        val m = study.mistake(wordId)
        if (!correct) {
            study.upsertMistake(Mistake(wordId, wrongAnswer.orEmpty(), 0, m?.addedAt ?: System.currentTimeMillis()))
        } else if (m != null) {
            val s = MistakeRules.afterCorrect(m.correctStreak)
            if (s == null) study.deleteMistake(wordId) else study.upsertMistake(m.copy(correctStreak = s))
        }
        val d = today()
        study.upsertLog(DailyLog(d, (study.log(d)?.revised ?: 0) + 1))
    }

    suspend fun saveResult(r: QuizResult) = study.insertResult(r)
    suspend fun clearMistakes() = study.clearMistakes()
    suspend fun revisedToday(): Int = study.log(today())?.revised ?: 0
    suspend fun streak(): Int = Streak.days(study.recentLogs().filter { it.revised > 0 }.map { it.day }.toSet(), today())

    // ---- background auto-fill for words saved offline
    suspend fun pendingWords() = words.pending()
    suspend fun storeSuggestions(wordId: Long, s: Suggestions) = study.upsertPending(PendingSuggestion(wordId, AutoFill.encode(s)))
    suspend fun pendingFor(id: Long): Suggestions? = study.pendingFor(id)?.let { AutoFill.decode(it.json) }
    suspend fun clearPending(id: Long) = db.withTransaction {
        study.deletePending(id)
        words.get(id)?.word?.let { if (it.pendingAutofill) words.updateWord(it.copy(pendingAutofill = false)) }
    }

    // ---- backup

    /** Words always; the mistakes list and test history only when their switches are on. */
    suspend fun exportJson(withMistakes: Boolean = true, withHistory: Boolean = true): Pair<String, Int> {
        val list = words.allFull()
        val b = Backup(
            exportedAt = System.currentTimeMillis(),
            words = list.map { BackupWord(it.word.text, it.word.createdAt, it.word.intervalDays, it.word.dueDay, it.word.correctTotal, it.word.lapses, it.toDraft().meanings.filterNot { m -> m.isBlank }) },
            log = study.recentLogs().map { it.day to it.revised },
            mistakes = if (withMistakes) study.allMistakeRows().map { BackupMistake(it.text, it.mistake.wrongAnswer, it.mistake.correctStreak, it.mistake.addedAt) } else emptyList(),
            results = if (withHistory) {
                study.allResults().map { BackupResult(it.exam, it.total, it.correct, it.wrong, it.skipped, it.netScoreX100, it.negative, it.durationMs, it.takenAt) }
            } else {
                emptyList()
            },
        )
        return json.encodeToString(Backup.serializer(), b) to list.size
    }

    /** Returns the number of words added/updated, or -1 for an invalid file. */
    suspend fun importJson(text: String, replace: Boolean): Int {
        val b = runCatching { json.decodeFromString(Backup.serializer(), text) }.getOrNull() ?: return -1
        if (b.app != "VocabOne") return -1
        return db.withTransaction {
            if (replace) { words.deleteAll()
                study.clearMistakes() }
            var n = 0
            b.words.forEach { bw ->
                val existing = words.byNorm(normalize(bw.text))
                if (existing != null && !replace) {
                    // merge: keep the saved word and add the backup's meanings, synonyms and antonyms to it
                    val cur = words.get(existing.id) ?: return@forEach
                    val merged = bw.meanings.fold(cur.toDraft().meanings) { acc, m -> acc.mergeMeaning(m) }
                    if (merged != cur.toDraft().meanings) {
                        save(cur.toDraft().copy(meanings = merged))
                        n++
                    }
                    return@forEach
                }
                val id = save(WordDraft(text = bw.text, meanings = bw.meanings.ifEmpty { listOf(MeaningDraft()) }))
                if (id > 0) {
                    words.get(id)?.word?.let { words.updateWord(it.copy(createdAt = bw.createdAt, intervalDays = bw.intervalDays, dueDay = bw.dueDay, correctTotal = bw.correctTotal, lapses = bw.lapses)) }
                    n++
                }
            }
            b.mistakes.forEach { bm ->
                val w = words.byNorm(normalize(bm.word)) ?: return@forEach
                if (study.mistake(w.id) == null) study.upsertMistake(Mistake(w.id, bm.wrongAnswer, bm.correctStreak, bm.addedAt))
            }
            b.results.forEach { r ->
                if (study.resultsAt(r.takenAt) == 0) {
                    study.insertResult(QuizResult(exam = r.exam, total = r.total, correct = r.correct, wrong = r.wrong, skipped = r.skipped, netScoreX100 = r.netScoreX100, negative = r.negative, durationMs = r.durationMs, takenAt = r.takenAt))
                }
            }
            b.log.forEach { (d, r) -> if (study.log(d) == null) study.upsertLog(DailyLog(d, r)) }
            n
        }
    }
}
