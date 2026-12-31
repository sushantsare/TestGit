package com.sushant.cueone.data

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "scripts", indices = [Index("updatedAt")])
data class Script(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    /** Kept beside the text so the list never has to load every script. */
    val words: Int,
    val updatedAt: Long,
)

/** What the list shows. [title] falls back to the first words of the text. */
data class ScriptRow(val id: Long, val title: String, val start: String, val words: Int, val updatedAt: Long)

@Dao
interface ScriptDao {
    @Query("SELECT id, title, substr(body, 1, 80) AS start, words, updatedAt FROM scripts ORDER BY updatedAt DESC, id DESC")
    fun observeRows(): Flow<List<ScriptRow>>

    @Query("SELECT * FROM scripts WHERE id = :id")
    fun observe(id: Long): Flow<Script?>

    @Query("SELECT * FROM scripts WHERE id = :id")
    suspend fun byId(id: Long): Script?

    @Query("SELECT COUNT(*) FROM scripts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(s: Script): Long

    @Insert
    suspend fun putAll(s: List<Script>)

    @Query("DELETE FROM scripts WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Script::class], version = 1, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun scripts(): ScriptDao

    companion object {
        const val NAME = "cueone.db"
        fun open(context: Context): AppDb = Room.databaseBuilder(context, AppDb::class.java, NAME).build()
    }
}
