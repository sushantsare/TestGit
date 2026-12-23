package com.sushant.newsone.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One source's saved state (the readers themselves are code; see [Sources]). */
@Entity(tableName = "sources")
data class SourceState(
    @PrimaryKey val id: String,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val lastRun: Long = 0,
    /** "ok" | "failed" | "" (never run) */
    val lastStatus: String = "",
    val lastCount: Int = 0,
    val lastMcqs: Int = 0,
    val lastError: String = "",
)

/**
 * A news item = one one-liner. [dupOf] > 0 means this is a copy of item [dupOf] from a lower-priority source
 * (hidden from lists; its source name shows under "also on"). Topics are a comma list.
 */
@Entity(
    tableName = "items",
    indices = [Index(value = ["url"], unique = true), Index("day"), Index("dupOf"), Index("bookmarked")],
)
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val url: String,
    val title: String,
    val oneLiner: String,
    val body: String = "",
    /** Key facts, one per line. */
    val facts: String = "",
    val topics: String = "",
    val day: Long,
    val publishedAt: Long = 0,
    val fetchedAt: Long = System.currentTimeMillis(),
    val read: Boolean = false,
    val bookmarked: Boolean = false,
    val note: String = "",
    /** Highlighted phrases, one per line (kept simple and backup-friendly). */
    val highlights: String = "",
    val dupOf: Long = 0,
    val alsoOn: String = "",
    /** Local image files, one per line. */
    val images: String = "",
    /** Only from a site's one-liner list (no full note). */
    val oneLinerOnly: Boolean = false,
) {
    val topicList: List<String> get() = topics.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val firstTopic: String get() = topicList.firstOrNull() ?: Topics.NATIONAL
}

@Entity(tableName = "mcqs", indices = [Index(value = ["hash"], unique = true), Index("day"), Index("itemId")])
data class Mcq(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long = 0,
    val question: String,
    /** Options joined with \u001F. */
    val options: String,
    val answer: Int,
    val explanation: String = "",
    val topic: String,
    val day: Long,
    val sourceId: String,
    val hash: String,
) {
    val optionList: List<String> get() = options.split(SEP)
    companion object { const val SEP = "\u001F" }
}

@Entity(tableName = "mistakes")
data class MistakeEntry(@PrimaryKey val mcqId: Long, val rightStreak: Int = 0, val addedAt: Long = System.currentTimeMillis())

@Entity(tableName = "results")
data class QuizResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** today | topic | mistakes | range | weekly */
    val type: String,
    val label: String,
    val day: Long,
    val takenAt: Long = System.currentTimeMillis(),
    val durationMs: Long,
    val score: Int,
    val total: Int,
)

@Entity(tableName = "answers", indices = [Index("resultId"), Index("topic")])
data class Answer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val resultId: Long,
    val mcqId: Long,
    val topic: String,
    val chosen: Int,
    val correct: Boolean,
    val day: Long,
)

@Entity(tableName = "cards")
data class CardState(@PrimaryKey val itemId: Long, val box: Int = 0, val dueDay: Long = 0, val lastKnew: Boolean = false)

@Entity(tableName = "extracts", indices = [Index("kind"), Index("itemId"), Index(value = ["kind", "key", "itemId"], unique = true)])
data class ExtractRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val key: String,
    val value: String,
    val itemId: Long,
    val day: Long,
)

@Entity(tableName = "fetch_log", indices = [Index("sourceId")])
data class FetchLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val at: Long = System.currentTimeMillis(),
    val ok: Boolean,
    val count: Int,
    val error: String = "",
)

/** Studied days for the streak (read all one-liners of the day OR finished the day's quiz). */
@Entity(tableName = "study_days")
data class StudyDay(@PrimaryKey val day: Long, val readAll: Boolean = false, val quizDone: Boolean = false)

data class DayCount(val day: Long, val total: Int, val unread: Int)
data class TopicStat(val topic: String, val total: Int, val hits: Int)

@Dao
interface ItemDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(i: Item): Long

    @Update
    suspend fun update(i: Item)

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun get(id: Long): Item?

    @Query("SELECT * FROM items WHERE id = :id")
    fun observe(id: Long): Flow<Item?>

    @Query("SELECT * FROM items WHERE url = :url")
    suspend fun byUrl(url: String): Item?

    @Query("SELECT * FROM items WHERE dupOf = 0 AND day BETWEEN :from AND :to")
    suspend fun primariesBetween(from: Long, to: Long): List<Item>

    /** Home list: newest first; [topic] '' = all. Copies (dupOf > 0) never show. */
    @Query(
        """SELECT * FROM items WHERE dupOf = 0 AND (:topic = '' OR (',' || topics || ',') LIKE '%,' || :topic || ',%')
           ORDER BY day DESC, publishedAt DESC, id DESC LIMIT :limit""",
    )
    fun observeFeed(topic: String, limit: Int): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE dupOf = 0 AND day = :day ORDER BY publishedAt DESC, id DESC")
    fun observeDay(day: Long): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE dupOf = 0 AND day = :day ORDER BY publishedAt DESC, id DESC")
    suspend fun dayItems(day: Long): List<Item>

    @Query("SELECT id FROM items WHERE dupOf = 0 AND day = :day ORDER BY publishedAt DESC, id DESC")
    suspend fun dayIds(day: Long): List<Long>

    @Query("SELECT day, COUNT(*) AS total, SUM(CASE WHEN read THEN 0 ELSE 1 END) AS unread FROM items WHERE dupOf = 0 AND day BETWEEN :from AND :to GROUP BY day")
    fun observeDayCounts(from: Long, to: Long): Flow<List<DayCount>>

    @Query("SELECT COUNT(*) FROM items WHERE dupOf = 0 AND day = :day")
    fun observeCount(day: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM items WHERE dupOf = 0 AND day = :day AND read")
    fun observeReadCount(day: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM items")
    suspend fun total(): Int

    @Query("SELECT * FROM items WHERE bookmarked ORDER BY day DESC, id DESC")
    fun observeBookmarks(): Flow<List<Item>>

    @Query("SELECT * FROM items WHERE bookmarked OR note != '' OR highlights != ''")
    suspend fun keptItems(): List<Item>

    @Query("SELECT * FROM items WHERE dupOf = 0 AND day BETWEEN :from AND :to ORDER BY day DESC, id DESC")
    suspend fun between(from: Long, to: Long): List<Item>

    @Query(
        """SELECT * FROM items WHERE dupOf = 0 AND (title LIKE :like OR oneLiner LIKE :like OR body LIKE :like OR note LIKE :like)
           AND (:topic = '' OR (',' || topics || ',') LIKE '%,' || :topic || ',%') AND day BETWEEN :from AND :to
           ORDER BY day DESC LIMIT 200""",
    )
    suspend fun search(like: String, topic: String, from: Long, to: Long): List<Item>

    @Query("UPDATE items SET read = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    @Query("UPDATE items SET bookmarked = :on WHERE id = :id")
    suspend fun setBookmark(id: Long, on: Boolean)

    @Query("UPDATE items SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String)

    @Query("UPDATE items SET highlights = :h WHERE id = :id")
    suspend fun setHighlights(id: Long, h: String)

    @Query("SELECT images FROM items WHERE day < :before AND NOT bookmarked AND note = '' AND highlights = ''")
    suspend fun oldImages(before: Long): List<String>

    @Query("DELETE FROM items WHERE day < :before AND NOT bookmarked AND note = '' AND highlights = ''")
    suspend fun deleteOlderThan(before: Long): Int

    @Query("SELECT DISTINCT day FROM items WHERE dupOf = 0 AND day BETWEEN :from AND :to")
    fun observeDaysWithItems(from: Long, to: Long): Flow<List<Long>>

    @Query("SELECT * FROM items WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<Item>
}

@Dao
interface McqDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(m: Mcq): Long

    @Query("SELECT * FROM mcqs WHERE day = :day ORDER BY id")
    suspend fun forDay(day: Long): List<Mcq>

    @Query("SELECT COUNT(*) FROM mcqs WHERE day = :day")
    fun observeDayCount(day: Long): Flow<Int>

    @Query("SELECT * FROM mcqs WHERE topic = :topic ORDER BY day DESC LIMIT 400")
    suspend fun forTopic(topic: String): List<Mcq>

    @Query("SELECT * FROM mcqs WHERE day BETWEEN :from AND :to ORDER BY day DESC")
    suspend fun between(from: Long, to: Long): List<Mcq>

    @Query("SELECT * FROM mcqs WHERE itemId = :itemId")
    suspend fun forItem(itemId: Long): List<Mcq>

    @Query("SELECT * FROM mcqs WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<Mcq>

    @Query("SELECT topic, COUNT(*) AS total, 0 AS hits FROM mcqs GROUP BY topic")
    fun observeTopicCounts(): Flow<List<TopicStat>>

    @Query("SELECT COUNT(*) FROM mcqs")
    fun observeTotal(): Flow<Int>

    @Query("SELECT * FROM mcqs WHERE question LIKE :like ORDER BY day DESC LIMIT 100")
    suspend fun search(like: String): List<Mcq>

    @Query("DELETE FROM mcqs WHERE day < :before AND itemId NOT IN (SELECT id FROM items)")
    suspend fun deleteOrphansBefore(before: Long)
}

@Dao
interface StudyDao {
    @Query("SELECT * FROM mistakes")
    suspend fun mistakes(): List<MistakeEntry>

    @Query("SELECT COUNT(*) FROM mistakes")
    fun observeMistakeCount(): Flow<Int>

    @Query("SELECT * FROM mistakes WHERE mcqId = :id")
    suspend fun mistake(id: Long): MistakeEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMistake(m: MistakeEntry)

    @Query("DELETE FROM mistakes WHERE mcqId = :id")
    suspend fun deleteMistake(id: Long)

    @Insert
    suspend fun insertResult(r: QuizResult): Long

    @Insert
    suspend fun insertAnswers(a: List<Answer>)

    @Query("SELECT * FROM results ORDER BY takenAt DESC LIMIT :limit")
    fun observeResults(limit: Int): Flow<List<QuizResult>>

    @Query("SELECT * FROM results ORDER BY takenAt")
    suspend fun allResults(): List<QuizResult>

    @Query("SELECT * FROM answers")
    suspend fun allAnswers(): List<Answer>

    @Query("SELECT * FROM results WHERE takenAt >= :since ORDER BY takenAt")
    fun observeResultsSince(since: Long): Flow<List<QuizResult>>

    @Query("SELECT topic, COUNT(*) AS total, SUM(CASE WHEN correct THEN 1 ELSE 0 END) AS hits FROM answers WHERE day >= :since GROUP BY topic")
    fun observeTopicStats(since: Long): Flow<List<TopicStat>>

    @Query("SELECT topic, COUNT(*) AS total, SUM(CASE WHEN correct THEN 1 ELSE 0 END) AS hits FROM answers WHERE resultId = :resultId GROUP BY topic")
    suspend fun resultTopicStats(resultId: Long): List<TopicStat>

    @Query("SELECT * FROM results WHERE id = :id")
    suspend fun result(id: Long): QuizResult?

    @Query("SELECT * FROM answers WHERE resultId = :id")
    suspend fun answersFor(id: Long): List<Answer>

    @Query("SELECT * FROM cards WHERE itemId = :id")
    suspend fun card(id: Long): CardState?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCard(c: CardState)

    @Query("SELECT * FROM cards")
    suspend fun allCards(): List<CardState>

    @Query("SELECT * FROM study_days WHERE day = :day")
    suspend fun studyDay(day: Long): StudyDay?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyDay(d: StudyDay)

    @Query("SELECT * FROM study_days WHERE day >= :from")
    fun observeStudyDays(from: Long): Flow<List<StudyDay>>

    @Query("SELECT * FROM study_days")
    suspend fun allStudyDays(): List<StudyDay>
}

@Dao
interface ExploreDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(e: ExtractRow): Long

    @Query("SELECT * FROM extracts WHERE kind = :kind ORDER BY day DESC, id DESC LIMIT 500")
    fun observeKind(kind: String): Flow<List<ExtractRow>>

    @Query("SELECT value FROM extracts WHERE kind = :kind AND value != :except ORDER BY day DESC LIMIT 60")
    suspend fun recentValues(kind: String, except: String): List<String>

    @Query("SELECT * FROM extracts WHERE itemId = :itemId")
    suspend fun forItem(itemId: Long): List<ExtractRow>

    @Query("SELECT kind, COUNT(*) AS n FROM extracts GROUP BY kind")
    fun observeKindCounts(): Flow<List<KindCount>>

    @Query("SELECT key, COUNT(*) AS n, MAX(day) AS lastDay FROM extracts WHERE kind = 'thread' GROUP BY key HAVING COUNT(*) >= 2 ORDER BY lastDay DESC")
    fun observeThreads(): Flow<List<ThreadRow>>

    @Query("SELECT i.* FROM items i JOIN extracts e ON e.itemId = i.id WHERE e.kind = 'thread' AND e.key = :key AND i.dupOf = 0 ORDER BY i.day DESC")
    fun observeThread(key: String): Flow<List<Item>>

    @Query("DELETE FROM extracts WHERE itemId NOT IN (SELECT id FROM items)")
    suspend fun deleteOrphans()
}

data class KindCount(val kind: String, val n: Int)
data class ThreadRow(val key: String, val n: Int, val lastDay: Long)

@Dao
interface SourceDao {
    @Query("SELECT * FROM sources ORDER BY priority")
    fun observeAll(): Flow<List<SourceState>>

    @Query("SELECT * FROM sources ORDER BY priority")
    suspend fun all(): List<SourceState>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(s: SourceState)

    @Update
    suspend fun update(s: SourceState)

    @Insert
    suspend fun log(l: FetchLog)

    @Query("SELECT * FROM fetch_log WHERE sourceId = :id ORDER BY at DESC LIMIT 10")
    fun observeLog(id: String): Flow<List<FetchLog>>

    @Query("DELETE FROM fetch_log WHERE at < :before")
    suspend fun trimLog(before: Long)
}

@Database(
    entities = [
        SourceState::class, Item::class, Mcq::class, MistakeEntry::class, QuizResult::class, Answer::class,
        CardState::class, ExtractRow::class, FetchLog::class, StudyDay::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun items(): ItemDao
    abstract fun mcqs(): McqDao
    abstract fun study(): StudyDao
    abstract fun explore(): ExploreDao
    abstract fun sources(): SourceDao

    companion object {
        const val NAME = "newsone.db"
        fun open(context: Context): AppDb = Room.databaseBuilder(context, AppDb::class.java, NAME).build()
    }
}
