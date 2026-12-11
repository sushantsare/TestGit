package com.sushant.pageone.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** A highlight, underline, note or drawing you saved into a PDF, kept so "My marks" can list it. */
@Entity(tableName = "marks", indices = [Index("fingerprint")])
data class MarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val page: Int,
    val kind: Int,            // 0 highlight, 1 underline, 2 note, 3 drawing
    val color: Int,
    val text: String,
    val createdAt: Long,
) { companion object { const val HIGHLIGHT = 0; const val UNDERLINE = 1; const val NOTE = 2; const val DRAWING = 3 } }

/** An area you covered yourself in practice mode (page points). */
@Entity(tableName = "covers", indices = [Index("fingerprint")])
data class CoverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val page: Int,
    val l: Float, val t: Float, val r: Float, val b: Float,
)

@Dao
interface StudyDao {
    @Query("SELECT * FROM marks WHERE fingerprint = :fp ORDER BY page, createdAt")
    fun marks(fp: String): Flow<List<MarkEntity>>

    @Insert suspend fun addMarks(m: List<MarkEntity>)

    @Query("DELETE FROM marks WHERE id = :id")
    suspend fun removeMark(id: Long)

    @Query("SELECT * FROM covers WHERE fingerprint = :fp")
    fun covers(fp: String): Flow<List<CoverEntity>>

    @Insert suspend fun addCover(c: CoverEntity): Long

    @Query("DELETE FROM covers WHERE id = :id")
    suspend fun removeCover(id: Long)

    @Query("UPDATE marks SET fingerprint = :to WHERE fingerprint = :from")
    suspend fun moveMarks(from: String, to: String)

    @Query("UPDATE covers SET fingerprint = :to WHERE fingerprint = :from")
    suspend fun moveCovers(from: String, to: String)
}
