package com.sushant.omr.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One test. It is unfinished while [submittedAt] is null (never more than one at a time). */
@Entity(tableName = "tests", indices = [Index("submittedAt")])
data class TestRow(
    @PrimaryKey val id: Long,
    val name: String,
    /** A–D, or empty when the paper has no set. */
    val paperSet: String,
    val subject: String,
    val questions: Int,
    val options: Int,
    val durationMs: Long,
    val startedAt: Long,
    /** End of the test on the wall clock and on the since-boot clock (only while running). */
    val deadlineWall: Long = 0,
    val deadlineElapsed: Long = 0,
    val bootCount: Int = 0,
    /** Time left, frozen while paused and after submitting. */
    val remainingMs: Long,
    val paused: Boolean = false,
    val pauses: Int = 0,
    val cursor: Int = 1,
    val submittedAt: Long? = null,
    val timeUp: Boolean = false,
) {
    val usedMs: Long get() = (durationMs - remainingMs).coerceAtLeast(0)
}

/** One filled bubble. Every tap writes only its own row, so quick taps can never overwrite each other. */
@Entity(
    tableName = "answers",
    primaryKeys = ["testId", "q"],
    foreignKeys = [ForeignKey(entity = TestRow::class, parentColumns = ["id"], childColumns = ["testId"], onDelete = ForeignKey.CASCADE)],
)
data class AnswerRow(val testId: Long, val q: Int, val choice: Int)

/** A question marked "review later". */
@Entity(
    tableName = "marks",
    primaryKeys = ["testId", "q"],
    foreignKeys = [ForeignKey(entity = TestRow::class, parentColumns = ["id"], childColumns = ["testId"], onDelete = ForeignKey.CASCADE)],
)
data class MarkRow(val testId: Long, val q: Int)

@Dao
interface TestDao {
    @Query("SELECT * FROM tests WHERE submittedAt IS NULL ORDER BY id DESC LIMIT 1")
    suspend fun active(): TestRow?

    @Query("SELECT * FROM tests WHERE submittedAt IS NOT NULL ORDER BY submittedAt DESC, id DESC")
    fun observePast(): Flow<List<TestRow>>

    @Query("SELECT * FROM tests WHERE id = :id")
    fun observe(id: Long): Flow<TestRow?>

    @Query("SELECT * FROM tests WHERE id = :id")
    suspend fun byId(id: Long): TestRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(test: TestRow)

    @Update
    suspend fun update(test: TestRow)

    @Query("UPDATE tests SET cursor = :q WHERE id = :id")
    suspend fun setCursor(id: Long, q: Int)

    @Query("DELETE FROM tests WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM answers WHERE testId = :id")
    suspend fun answers(id: Long): List<AnswerRow>

    @Query("SELECT * FROM marks WHERE testId = :id")
    suspend fun marks(id: Long): List<MarkRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAnswer(a: AnswerRow)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAnswers(a: List<AnswerRow>)

    @Query("DELETE FROM answers WHERE testId = :id AND q = :q")
    suspend fun clearAnswer(id: Long, q: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMark(m: MarkRow)

    @Query("DELETE FROM marks WHERE testId = :id AND q = :q")
    suspend fun clearMark(id: Long, q: Int)
}

@Database(entities = [TestRow::class, AnswerRow::class, MarkRow::class], version = 1, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun tests(): TestDao

    companion object {
        const val NAME = "omr.db"
        fun open(context: Context): AppDb = Room.databaseBuilder(context, AppDb::class.java, NAME).build()
    }
}
