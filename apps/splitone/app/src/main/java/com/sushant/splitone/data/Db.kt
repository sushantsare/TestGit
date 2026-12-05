package com.sushant.splitone.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class SplitState { SPLITTING, READY, FAILED }

/** One source video cut into parts. [target] is a [PostTarget] name. */
@Entity(tableName = "splits")
data class Split(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sourceUri: String,
    val durationMs: Long,
    val sourceBytes: Long,
    val partSec: Int,
    val badge: Boolean,
    val target: String,
    val state: String = SplitState.SPLITTING.name,
    /** true when parts are re-made (badge on, or the file can't be cut as-is); cuts are then exact. */
    val reencode: Boolean = false,
    val progress: Float = 0f,
    val error: String? = null,
    /** "Share all" batch already shared (0 = none yet), when there are more than [com.sushant.splitone.media.Posting.BATCH] parts. */
    val shareBatch: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val usedAt: Long = System.currentTimeMillis(),
) {
    val splitState: SplitState get() = runCatching { SplitState.valueOf(state) }.getOrDefault(SplitState.FAILED)
}

@Entity(
    tableName = "parts",
    foreignKeys = [ForeignKey(entity = Split::class, parentColumns = ["id"], childColumns = ["splitId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("splitId")],
)
data class Part(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val splitId: Long,
    /** 1-based part number. */
    val idx: Int,
    val startUs: Long,
    val endUs: Long,
    val path: String,
    val thumb: String,
    val bytes: Long = 0,
    val done: Boolean = false,
    val posted: Boolean = false,
    val postedAt: Long = 0,
) {
    val durationMs: Long get() = (endUs - startUs) / 1000
}

data class SplitWithParts(
    @Embedded val split: Split,
    @Relation(parentColumn = "id", entityColumn = "splitId") val parts: List<Part>,
) {
    val ordered: List<Part> get() = parts.sortedBy { it.idx }
    val total: Int get() = parts.size
    val posted: Int get() = parts.count { it.posted }
    val nextPart: Part? get() = ordered.firstOrNull { !it.posted }
    val allPosted: Boolean get() = total > 0 && posted == total
    val bytes: Long get() = parts.sumOf { it.bytes }
    val ready: Boolean get() = split.splitState == SplitState.READY
}

@Dao
interface SplitDao {
    @Transaction
    @Query("SELECT * FROM splits ORDER BY usedAt DESC, id DESC")
    fun observeAll(): Flow<List<SplitWithParts>>

    @Transaction
    @Query("SELECT * FROM splits WHERE id = :id")
    fun observe(id: Long): Flow<SplitWithParts?>

    @Transaction
    @Query("SELECT * FROM splits WHERE id = :id")
    suspend fun get(id: Long): SplitWithParts?

    @Transaction
    @Query("SELECT * FROM splits ORDER BY usedAt DESC, id DESC")
    suspend fun all(): List<SplitWithParts>

    @Insert
    suspend fun insert(split: Split): Long

    @Insert
    suspend fun insertParts(parts: List<Part>)

    @Update
    suspend fun update(split: Split)

    @Update
    suspend fun updatePart(part: Part)

    @Query("DELETE FROM parts WHERE splitId = :id")
    suspend fun deleteParts(id: Long)

    @Query("UPDATE splits SET progress = :progress WHERE id = :id")
    suspend fun setProgress(id: Long, progress: Float)

    @Query("UPDATE splits SET state = :state, error = :error WHERE id = :id")
    suspend fun setState(id: Long, state: String, error: String?)

    @Query("UPDATE splits SET usedAt = :at WHERE id = :id")
    suspend fun touch(id: Long, at: Long = System.currentTimeMillis())

    @Query("UPDATE splits SET target = :target WHERE id = :id")
    suspend fun setTarget(id: Long, target: String)

    @Query("UPDATE splits SET shareBatch = :batch WHERE id = :id")
    suspend fun setShareBatch(id: Long, batch: Int)

    @Query("UPDATE parts SET posted = :posted, postedAt = :at WHERE id IN (:ids)")
    suspend fun setPosted(ids: List<Long>, posted: Boolean, at: Long)

    @Query("DELETE FROM splits WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM splits")
    suspend fun deleteAll()
}

@Database(entities = [Split::class, Part::class], version = 1, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun splits(): SplitDao

    companion object {
        const val NAME = "app.db"
        fun open(context: Context): AppDb = Room.databaseBuilder(context, AppDb::class.java, NAME).build()
    }
}
