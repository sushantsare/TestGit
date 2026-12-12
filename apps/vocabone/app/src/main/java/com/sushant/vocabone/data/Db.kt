package com.sushant.vocabone.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** A saved word. [norm] = lowercase trimmed text, unique (duplicate check). */
@Entity(tableName = "words", indices = [Index(value = ["norm"], unique = true)])
data class Word(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val norm: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** Saved offline: auto-fill suggestions still to fetch / review. */
    val pendingAutofill: Boolean = false,
    // spaced revision (one schedule per word)
    val intervalDays: Int = 0,
    val dueDay: Long = 0, // epoch day; 0 = new (due now)
    val correctTotal: Int = 0,
    val lapses: Int = 0,
)

@Entity(
    tableName = "meanings",
    foreignKeys = [ForeignKey(entity = Word::class, parentColumns = ["id"], childColumns = ["wordId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("wordId")],
)
data class Meaning(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wordId: Long,
    val pos: String = "",
    val definition: String = "",
    val example: String = "",
    val position: Int = 0,
)

/** A synonym or antonym of one meaning. type: "SYN" | "ANT". */
@Entity(
    tableName = "relations",
    foreignKeys = [ForeignKey(entity = Meaning::class, parentColumns = ["id"], childColumns = ["meaningId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("meaningId"), Index("termNorm")],
)
data class RelationTerm(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meaningId: Long,
    val type: String,
    val term: String,
    val termNorm: String,
    val position: Int = 0,
)

@Entity(
    tableName = "mistakes",
    foreignKeys = [ForeignKey(entity = Word::class, parentColumns = ["id"], childColumns = ["wordId"], onDelete = ForeignKey.CASCADE)],
)
data class Mistake(
    @PrimaryKey val wordId: Long,
    val wrongAnswer: String,
    val correctStreak: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "results")
data class QuizResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exam: Boolean,
    val total: Int,
    val correct: Int,
    val wrong: Int,
    val skipped: Int,
    /** Net score ×100 (negative marking), so 38.5 → 3850. */
    val netScoreX100: Int,
    val negative: String,
    val durationMs: Long,
    val takenAt: Long = System.currentTimeMillis(),
)

/** Words revised per day (streak + daily goal). */
@Entity(tableName = "daily_log")
data class DailyLog(@PrimaryKey val day: Long, val revised: Int)

/** Auto-fill result fetched in the background for a word saved offline (JSON of [Suggestions]). */
@Entity(
    tableName = "pending_suggestions",
    foreignKeys = [ForeignKey(entity = Word::class, parentColumns = ["id"], childColumns = ["wordId"], onDelete = ForeignKey.CASCADE)],
)
data class PendingSuggestion(@PrimaryKey val wordId: Long, val json: String, val fetchedAt: Long = System.currentTimeMillis())

data class MeaningWithTerms(
    @Embedded val meaning: Meaning,
    @Relation(parentColumn = "id", entityColumn = "meaningId") val terms: List<RelationTerm>,
) {
    val synonyms get() = terms.filter { it.type == SYN }.sortedBy { it.position }.map { it.term }
    val antonyms get() = terms.filter { it.type == ANT }.sortedBy { it.position }.map { it.term }
}

data class WordFull(
    @Embedded val word: Word,
    @Relation(entity = Meaning::class, parentColumn = "id", entityColumn = "wordId") val meanings: List<MeaningWithTerms>,
) {
    val sorted get() = meanings.sortedBy { it.meaning.position }
    val firstPos get() = sorted.firstOrNull { it.meaning.pos.isNotBlank() }?.meaning?.pos.orEmpty()
    val firstDefinition get() = sorted.firstOrNull { it.meaning.definition.isNotBlank() }?.meaning?.definition.orEmpty()
    val synonyms get() = sorted.flatMap { it.synonyms }.distinct()
    val antonyms get() = sorted.flatMap { it.antonyms }.distinct()
}

data class MistakeRow(@Embedded val mistake: Mistake, @ColumnInfo(name = "text") val text: String)

const val SYN = "SYN"
const val ANT = "ANT"

@Dao
interface WordDao {
    @Transaction
    @Query("SELECT * FROM words ORDER BY norm COLLATE NOCASE")
    fun observeAll(): Flow<List<WordFull>>

    @Transaction
    @Query("SELECT * FROM words")
    suspend fun allFull(): List<WordFull>

    @Transaction
    @Query("SELECT * FROM words WHERE id = :id")
    fun observe(id: Long): Flow<WordFull?>

    @Transaction
    @Query("SELECT * FROM words WHERE id = :id")
    suspend fun get(id: Long): WordFull?

    @Query("SELECT * FROM words WHERE norm = :norm LIMIT 1")
    suspend fun byNorm(norm: String): Word?

    @Query("SELECT id FROM words WHERE norm = :norm LIMIT 1")
    fun observeIdByNorm(norm: String): Flow<Long?>

    @Query("SELECT COUNT(*) FROM words")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM words")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM words WHERE dueDay <= :today")
    fun observeDueCount(today: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM words WHERE intervalDays >= :days")
    fun observeMasteredCount(days: Int): Flow<Int>

    @Transaction
    @Query("SELECT * FROM words WHERE dueDay <= :today ORDER BY dueDay, norm LIMIT :limit")
    suspend fun due(today: Long, limit: Int): List<WordFull>

    @Query("SELECT COUNT(*) FROM words WHERE dueDay <= :today")
    suspend fun dueCount(today: Long): Int

    @Query("SELECT * FROM words WHERE pendingAutofill = 1")
    suspend fun pending(): List<Word>

    @Insert
    suspend fun insertWord(w: Word): Long

    @Update
    suspend fun updateWord(w: Word)

    @Query("DELETE FROM words WHERE id = :id")
    suspend fun deleteWord(id: Long)

    @Insert
    suspend fun insertMeaning(m: Meaning): Long

    @Query("DELETE FROM meanings WHERE wordId = :wordId")
    suspend fun deleteMeanings(wordId: Long)

    @Insert
    suspend fun insertTerms(t: List<RelationTerm>)

    @Query("DELETE FROM words")
    suspend fun deleteAll()

    // search: the word itself, or any synonym / antonym (prefix first, then contains)
    @Query(
        """SELECT DISTINCT w.id FROM words w
           LEFT JOIN meanings m ON m.wordId = w.id
           LEFT JOIN relations r ON r.meaningId = m.id
           WHERE (:scope != 'ANT' AND :scope != 'SYN' AND w.norm LIKE :like)
              OR ((:scope = 'ALL' OR :scope = r.type) AND r.termNorm LIKE :like)
           LIMIT 200""",
    )
    suspend fun searchIds(like: String, scope: String): List<Long>

    @Transaction
    @Query("SELECT * FROM words WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<WordFull>
}

@Dao
interface StudyDao {
    @Query("SELECT m.*, w.text AS text FROM mistakes m JOIN words w ON w.id = m.wordId ORDER BY m.addedAt DESC")
    fun observeMistakes(): Flow<List<MistakeRow>>

    @Query("SELECT COUNT(*) FROM mistakes")
    fun observeMistakeCount(): Flow<Int>

    @Query("SELECT * FROM mistakes WHERE wordId = :id")
    suspend fun mistake(id: Long): Mistake?

    @Query("SELECT m.*, w.text AS text FROM mistakes m JOIN words w ON w.id = m.wordId")
    suspend fun allMistakeRows(): List<MistakeRow>

    @Query("SELECT * FROM results ORDER BY takenAt")
    suspend fun allResults(): List<QuizResult>

    @Query("SELECT COUNT(*) FROM results WHERE takenAt = :at")
    suspend fun resultsAt(at: Long): Int

    @Query("SELECT wordId FROM mistakes")
    suspend fun mistakeIds(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMistake(m: Mistake)

    @Query("DELETE FROM mistakes WHERE wordId = :id")
    suspend fun deleteMistake(id: Long)

    @Query("DELETE FROM mistakes")
    suspend fun clearMistakes()

    @Insert
    suspend fun insertResult(r: QuizResult): Long

    @Query("SELECT * FROM results ORDER BY takenAt DESC LIMIT :limit")
    fun observeResults(limit: Int): Flow<List<QuizResult>>

    @Query("SELECT * FROM daily_log WHERE day = :day")
    suspend fun log(day: Long): DailyLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(l: DailyLog)

    @Query("SELECT * FROM daily_log WHERE day >= :from ORDER BY day DESC")
    fun observeLogs(from: Long): Flow<List<DailyLog>>

    @Query("SELECT * FROM daily_log ORDER BY day DESC LIMIT 400")
    suspend fun recentLogs(): List<DailyLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPending(p: PendingSuggestion)

    @Query("SELECT * FROM pending_suggestions WHERE wordId = :id")
    suspend fun pendingFor(id: Long): PendingSuggestion?

    @Query("SELECT * FROM pending_suggestions WHERE wordId = :id")
    fun observePendingFor(id: Long): Flow<PendingSuggestion?>

    @Query("DELETE FROM pending_suggestions WHERE wordId = :id")
    suspend fun deletePending(id: Long)
}

@Database(
    entities = [Word::class, Meaning::class, RelationTerm::class, Mistake::class, QuizResult::class, DailyLog::class, PendingSuggestion::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun words(): WordDao
    abstract fun study(): StudyDao

    companion object {
        const val NAME = "vocabone.db"
        fun open(context: Context): AppDb = Room.databaseBuilder(context, AppDb::class.java, NAME).build()
    }
}
