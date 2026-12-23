package com.sushant.newsone.data

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** What one fetch run did, for the Home banner and the daily summary. */
data class RunSummary(val newItems: Int, val newMcqs: Int, val failed: List<String>, val ran: Int)

/** Quiz kinds (Quiz tab cards). */
enum class QuizType(val key: String) { TODAY("today"), TOPIC("topic"), MISTAKES("mistakes"), RANGE("range"), WEEKLY("weekly") }

data class AnswerIn(val mcq: Mcq, val chosen: Int) { val correct get() = chosen == mcq.answer }

/** One flashcard to show. */
data class FlashCard(val item: Item, val front: String, val back: String, val box: Int)

@Serializable
data class BackupItem(val url: String, val title: String, val oneLiner: String, val day: Long, val sourceId: String, val topics: String, val bookmarked: Boolean, val note: String, val highlights: String)

@Serializable
data class BackupResult(val type: String, val label: String, val day: Long, val takenAt: Long, val durationMs: Long, val score: Int, val total: Int)

@Serializable
data class BackupFile(val app: String = "NewsOne", val version: Int = 1, val items: List<BackupItem>, val results: List<BackupResult>, val studyDays: List<Long>)

class Repo(private val context: Context, private val db: AppDb) {
    private val items = db.items()
    private val mcqs = db.mcqs()
    private val study = db.study()
    private val explore = db.explore()
    private val sources = db.sources()
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    // ---------- sources ----------

    suspend fun ensureSources() {
        Sources.readers.forEachIndexed { i, r -> sources.insertIfMissing(SourceState(r.id, enabled = true, priority = i)) }
    }

    fun observeSources(): Flow<List<SourceState>> = sources.observeAll()
    fun observeLog(id: String) = sources.observeLog(id)
    suspend fun setSourceEnabled(s: SourceState, on: Boolean) = sources.update(s.copy(enabled = on))

    /** New priority order (top wins duplicates). */
    suspend fun reorder(ids: List<String>) {
        val all = sources.all().associateBy { it.id }
        ids.forEachIndexed { i, id -> all[id]?.let { sources.update(it.copy(priority = i)) } }
    }

    // ---------- fetching ----------

    /** Runs every enabled source in priority order; one failing never stops the others. */
    suspend fun fetchAll(sinceDay: Long, only: String? = null, progress: (String, Int) -> Unit = { _, _ -> }): RunSummary = withContext(Dispatchers.IO) {
        ensureSources()
        val states = sources.all().filter { it.enabled && (only == null || it.id == only) }
        var newItems = 0
        var newMcqs = 0
        val failed = mutableListOf<String>()
        states.forEachIndexed { i, st ->
            val reader = Sources.byId(st.id) ?: return@forEachIndexed
            progress(reader.name, i)
            try {
                val r = reader.fetch(sinceDay)
                val (ni, nm) = ingest(reader, r)
                newItems += ni
                newMcqs += nm
                sources.update(st.copy(lastRun = System.currentTimeMillis(), lastStatus = "ok", lastCount = ni, lastMcqs = nm, lastError = ""))
                sources.log(FetchLog(sourceId = st.id, ok = true, count = ni))
                Diagnostics.log(context, "fetch ${st.id} ok +$ni items +$nm mcqs")
            } catch (e: Exception) {
                val msg = plainError(e)
                failed += reader.name
                sources.update(st.copy(lastRun = System.currentTimeMillis(), lastStatus = "failed", lastError = msg))
                sources.log(FetchLog(sourceId = st.id, ok = false, count = 0, error = msg))
                Diagnostics.log(context, "fetch ${st.id} failed: ${e.javaClass.simpleName} ${e.message}")
            }
        }
        sources.trimLog(System.currentTimeMillis() - 30L * 24 * 3600 * 1000)
        RunSummary(newItems, newMcqs, failed, states.size)
    }

    suspend fun fetchMonth(year: Int, month: Int, progress: (String, Int) -> Unit = { _, _ -> }): RunSummary = withContext(Dispatchers.IO) {
        ensureSources()
        val states = sources.all().filter { it.enabled }
        var n = 0
        var m = 0
        val failed = mutableListOf<String>()
        states.forEachIndexed { i, st ->
            val reader = Sources.byId(st.id) ?: return@forEachIndexed
            progress(reader.name, i)
            try {
                val r = reader.fetchMonth(year, month)
                val start = LocalDate.of(year, month, 1).toEpochDay()
                val end = LocalDate.of(year, month, 1).plusMonths(1).toEpochDay() - 1
                val (a, b) = ingest(reader, SourceResult(r.items.filter { it.day in start..end }, r.qas.filter { it.day in start..end }))
                n += a
                m += b
            } catch (e: Exception) {
                failed += reader.name
                Diagnostics.log(context, "month ${st.id} failed: ${e.javaClass.simpleName}")
            }
        }
        RunSummary(n, m, failed, states.size)
    }

    private fun plainError(e: Exception): String = when {
        e is java.net.UnknownHostException || e is java.net.ConnectException -> "No connection"
        e is java.net.SocketTimeoutException -> "Site took too long"
        e.message?.startsWith("HTTP 4") == true || e.message?.startsWith("HTTP 5") == true -> "Site error (${e.message})"
        e is kotlinx.serialization.SerializationException || e is IllegalArgumentException -> "Page layout changed"
        else -> "Page layout changed"
    }

    /** Saves new items (skipping known URLs), merges duplicates into the earlier copy, extracts facts, makes MCQs. */
    private suspend fun ingest(reader: SourceReader, r: SourceResult): Pair<Int, Int> {
        var added = 0
        var madeMcqs = 0
        for (raw in r.items) {
            if (items.byUrl(raw.url) != null) continue
            if (Lang.isMostlyHindi(raw.title)) continue
            val text = raw.title + " " + raw.body.take(600)
            val topics = Topics.tag(text, raw.hint)
            val one = if (raw.oneLinerOnly) raw.title else Text.oneLiner(raw.title, raw.body)
            val near = items.primariesBetween(raw.day - 2, raw.day + 2)
            val primary = near.firstOrNull { Dedupe.isSame(it.title, it.day, raw.title, raw.day) || Dedupe.isSame(it.oneLiner, it.day, one, raw.day) }
            val base = Item(
                sourceId = reader.id, url = raw.url, title = raw.title, oneLiner = one, body = raw.body,
                facts = raw.facts.joinToString("\n"), topics = topics.joinToString(","), day = raw.day,
                publishedAt = raw.publishedAt, oneLinerOnly = raw.oneLinerOnly,
            )
            if (primary != null) {
                items.insert(base.copy(dupOf = primary.id))
                val also = (primary.alsoOn.split(',').filter { it.isNotBlank() } + reader.name).distinct().filter { it != Sources.name(primary.sourceId) }
                // the earlier copy keeps its text; a longer note from the second site fills an empty one
                items.update(primary.copy(alsoOn = also.joinToString(","), body = primary.body.ifBlank { raw.body }, facts = primary.facts.ifBlank { base.facts }))
                continue
            }
            val id = items.insert(base)
            if (id <= 0) continue
            added++
            val imgs = saveImages(id, raw.imageUrls)
            if (imgs.isNotEmpty()) items.get(id)?.let { items.update(it.copy(images = imgs.joinToString("\n"))) }
            val found = Extract.all(raw.title + ". " + raw.body.take(400), topics)
            for (f in found) explore.insert(ExtractRow(kind = f.kind, key = f.key, value = f.value, itemId = id, day = raw.day))
            for (f in found.filter { it.kind != Extract.THREAD }) {
                val pool = explore.recentValues(f.kind, f.value)
                val g = McqGen.fromExtract(f, pool, topics.first(), one, id * 31 + f.kind.hashCode()) ?: continue
                if (saveMcq(g, id, raw.day, reader.id)) madeMcqs++
            }
            // key facts with numbers → up to two MCQs per item
            raw.facts.mapIndexedNotNull { k, fact -> McqGen.fromFact(raw.title, fact, topics.first(), id * 17 + k) }.take(2).forEach { g ->
                if (saveMcq(g, id, raw.day, reader.id)) madeMcqs++
            }
        }
        // GA question lists → MCQs (options from the other answers of the same list)
        r.qas.groupBy { it.group }.forEach { (_, list) ->
            val answers = list.map { it.answer }
            list.forEachIndexed { i, qa ->
                val g = McqGen.fromQa(qa.question, qa.answer, answers, Topics.tag(qa.question + " " + qa.answer).first(), qa.question.hashCode().toLong() + i) ?: return@forEachIndexed
                if (saveMcq(g, 0, qa.day, reader.id)) madeMcqs++
            }
        }
        return added to madeMcqs
    }

    private suspend fun saveMcq(g: GenMcq, itemId: Long, day: Long, sourceId: String): Boolean {
        val hash = sha1(g.question.lowercase() + "|" + g.options[g.answer].lowercase())
        return mcqs.insert(Mcq(itemId = itemId, question = g.question, options = g.options.joinToString(Mcq.SEP), answer = g.answer, explanation = g.explanation, topic = g.topic, day = day, sourceId = sourceId, hash = hash)) > 0
    }

    /** Up to 3 images per item, saved for offline (≤ 700 KB each). */
    private fun saveImages(id: Long, urls: List<String>): List<String> {
        if (urls.isEmpty()) return emptyList()
        val dir = File(context.filesDir, "img").apply { mkdirs() }
        return urls.take(3).mapIndexedNotNull { i, u ->
            val bytes = Http.bytes(u, 700 * 1024) ?: return@mapIndexedNotNull null
            val f = File(dir, "${id}_$i.img")
            runCatching {
                f.writeBytes(bytes)
                f.absolutePath
            }.getOrNull()
        }
    }

    /** Retention: deletes old items (never bookmarked or noted ones) and their pictures. */
    suspend fun cleanup(keepDays: Int?) = withContext(Dispatchers.IO) {
        val cutoff = Retention.cutoffDay(today(), keepDays) ?: return@withContext
        items.oldImages(cutoff).flatMap { it.split('\n') }.filter { it.isNotBlank() }.forEach { runCatching { File(it).delete() } }
        items.deleteOlderThan(cutoff)
        explore.deleteOrphans()
        mcqs.deleteOrphansBefore(cutoff)
    }

    private fun sha1(s: String): String = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    // ---------- reading ----------

    fun observeFeed(topic: String, limit: Int) = items.observeFeed(topic, limit)
    fun observeItem(id: Long) = items.observe(id)
    fun observeDay(day: Long) = items.observeDay(day)
    fun observeCount(day: Long) = items.observeCount(day)
    fun observeReadCount(day: Long) = items.observeReadCount(day)
    fun observeBookmarks() = items.observeBookmarks()
    fun observeDaysWithItems(from: Long, to: Long) = items.observeDaysWithItems(from, to)
    fun observeDayCounts(from: Long, to: Long) = items.observeDayCounts(from, to)
    suspend fun dayIds(day: Long) = items.dayIds(day)
    suspend fun item(id: Long) = items.get(id)
    suspend fun totalItems() = items.total()

    suspend fun markRead(item: Item) {
        if (item.read) return
        items.markRead(item.id)
        val day = item.day
        val unread = items.dayItems(day).count { !it.read && it.id != item.id }
        if (unread == 0) {
            val d = study.studyDay(day) ?: StudyDay(day)
            study.upsertStudyDay(d.copy(readAll = true))
        }
    }

    suspend fun setBookmark(id: Long, on: Boolean) = items.setBookmark(id, on)
    suspend fun setNote(id: Long, note: String) = items.setNote(id, note.trim())
    suspend fun addHighlight(item: Item, phrase: String) {
        val list = (item.highlights.split('\n').filter { it.isNotBlank() } + phrase.trim()).distinct()
        items.setHighlights(item.id, list.joinToString("\n"))
    }
    suspend fun removeHighlight(item: Item, phrase: String) {
        items.setHighlights(item.id, item.highlights.split('\n').filter { it.isNotBlank() && it != phrase }.joinToString("\n"))
    }

    suspend fun linkedMcqs(itemId: Long) = mcqs.forItem(itemId)
    suspend fun extractsFor(itemId: Long) = explore.forItem(itemId)

    data class SearchHits(val items: List<Item>, val mcqs: List<Mcq>)

    suspend fun search(q: String, topic: String, from: Long, to: Long): SearchHits {
        val like = "%" + q.trim().replace("%", "").replace("_", "") + "%"
        if (q.isBlank()) return SearchHits(emptyList(), emptyList())
        val m = mcqs.search(like).filter { (topic.isEmpty() || it.topic == topic) && it.day in from..to }
        return SearchHits(items.search(like, topic, from, to), m)
    }

    // ---------- quiz ----------

    fun observeMcqCount(day: Long) = mcqs.observeDayCount(day)
    fun observeMcqTotal() = mcqs.observeTotal()
    fun observeMcqTopics() = mcqs.observeTopicCounts()
    fun observeMistakeCount() = study.observeMistakeCount()
    fun observeResults(limit: Int) = study.observeResults(limit)
    fun observeResultsSince(since: Long) = study.observeResultsSince(since)
    fun observeTopicStats(sinceDay: Long) = study.observeTopicStats(sinceDay)
    fun observeStudyDays(from: Long) = study.observeStudyDays(from)

    suspend fun buildQuiz(type: QuizType, topic: String?, from: Long, to: Long, count: Int?): List<Mcq> {
        val pool = when (type) {
            QuizType.TODAY -> mcqs.forDay(today()).ifEmpty { mcqs.between(today() - 1, today()) }
            QuizType.TOPIC -> mcqs.forTopic(topic.orEmpty())
            QuizType.MISTAKES -> mcqs.byIds(study.mistakes().map { it.mcqId })
            QuizType.RANGE, QuizType.WEEKLY -> mcqs.between(from, to)
        }
        val shuffled = if (type == QuizType.TODAY) pool else pool.shuffled()
        return if (count == null) shuffled else shuffled.take(count)
    }

    /** Saves the result + answers, updates mistakes (leave after 2 right in a row) and the study day. */
    suspend fun saveResult(type: QuizType, label: String, answers: List<AnswerIn>, durationMs: Long): Long {
        val day = today()
        val id = study.insertResult(QuizResult(type = type.key, label = label, day = day, durationMs = durationMs, score = answers.count { it.correct }, total = answers.size))
        study.insertAnswers(answers.map { Answer(resultId = id, mcqId = it.mcq.id, topic = it.mcq.topic, chosen = it.chosen, correct = it.correct, day = day) })
        for (a in answers) {
            val m = study.mistake(a.mcq.id)
            when {
                !a.correct -> study.upsertMistake(MistakeEntry(a.mcq.id, 0, m?.addedAt ?: System.currentTimeMillis()))

                m != null -> {
                    val streak = Mistakes.afterAnswer(m.rightStreak, true)
                    if (Mistakes.cleared(streak)) study.deleteMistake(a.mcq.id) else study.upsertMistake(m.copy(rightStreak = streak))
                }
            }
        }
        if (type == QuizType.TODAY && answers.isNotEmpty()) {
            val d = study.studyDay(day) ?: StudyDay(day)
            study.upsertStudyDay(d.copy(quizDone = true))
        }
        return id
    }

    suspend fun result(id: Long) = study.result(id)
    suspend fun resultTopics(id: Long) = study.resultTopicStats(id)
    suspend fun reviewFor(resultId: Long): List<Pair<Mcq, Answer>> {
        val ans = study.answersFor(resultId)
        val byId = mcqs.byIds(ans.map { it.mcqId }).associateBy { it.id }
        return ans.mapNotNull { a -> byId[a.mcqId]?.let { it to a } }
    }

    // ---------- flashcards ----------

    suspend fun cards(from: Long, to: Long, topic: String?, dueOnly: Boolean): List<FlashCard> {
        val list = items.between(from, to).filter { topic.isNullOrEmpty() || topic in it.topicList }
        val states = study.allCards().associateBy { it.itemId }
        val t = today()
        return list.mapNotNull { itm ->
            val st = states[itm.id]
            if (dueOnly && st != null && st.dueDay > t) return@mapNotNull null
            val c = CardGen.make(itm.oneLiner, explore.forItem(itm.id).map { e -> Extract.Found(e.kind, e.key, e.value) })
            FlashCard(itm, c.front, c.back, st?.box ?: 0)
        }.sortedBy { it.box }
    }

    suspend fun dueCardCount(): Int {
        val t = today()
        val states = study.allCards().associateBy { it.itemId }
        return items.between(t - 30, t).count { (states[it.id]?.dueDay ?: 0) <= t }
    }

    suspend fun answerCard(c: FlashCard, knew: Boolean) {
        val box = Leitner.next(c.box, knew)
        study.upsertCard(CardState(c.item.id, box, today() + Leitner.dueIn(box), knew))
    }

    // ---------- explore ----------

    fun observeKind(kind: String) = explore.observeKind(kind)
    fun observeKindCounts() = explore.observeKindCounts()
    fun observeThreads() = explore.observeThreads()
    fun observeThread(key: String) = explore.observeThread(key)

    // ---------- backup & export ----------

    suspend fun exportJson(): Pair<String, Int> {
        val kept = items.keptItems()
        val file = BackupFile(
            items = kept.map { BackupItem(it.url, it.title, it.oneLiner, it.day, it.sourceId, it.topics, it.bookmarked, it.note, it.highlights) },
            results = study.allResults().map { BackupResult(it.type, it.label, it.day, it.takenAt, it.durationMs, it.score, it.total) },
            studyDays = study.allStudyDays().map { it.day },
        )
        return json.encodeToString(file) to kept.size
    }

    /** Merges a backup: bookmarks/notes/highlights restored on matching items (or the item re-created), history added. */
    suspend fun importJson(text: String): Int {
        val f = runCatching { json.decodeFromString<BackupFile>(text) }.getOrNull() ?: return -1
        if (f.app != "NewsOne") return -1
        var n = 0
        for (b in f.items) {
            val existing = items.byUrl(b.url)
            if (existing != null) {
                items.update(existing.copy(bookmarked = existing.bookmarked || b.bookmarked, note = existing.note.ifBlank { b.note }, highlights = existing.highlights.ifBlank { b.highlights }))
            } else {
                items.insert(Item(sourceId = b.sourceId, url = b.url, title = b.title, oneLiner = b.oneLiner, topics = b.topics, day = b.day, bookmarked = b.bookmarked, note = b.note, highlights = b.highlights, read = true))
            }
            n++
        }
        val known = study.allResults().map { it.takenAt }.toSet()
        f.results.filter { it.takenAt !in known }.forEach { r ->
            study.insertResult(QuizResult(type = r.type, label = r.label, day = r.day, takenAt = r.takenAt, durationMs = r.durationMs, score = r.score, total = r.total))
        }
        f.studyDays.forEach { d -> if (study.studyDay(d) == null) study.upsertStudyDay(StudyDay(d, readAll = true)) }
        return n
    }

    suspend fun itemsForPdf(from: Long, to: Long, bookmarksOnly: Boolean): List<Item> =
        if (bookmarksOnly) items.keptItems().filter { it.bookmarked }.sortedByDescending { it.day } else items.between(from, to)
}
