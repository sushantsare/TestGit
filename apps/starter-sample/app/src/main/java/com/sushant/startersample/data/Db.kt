package com.sushant.startersample.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Sample record. Replace with the app's own entities; bump the version and add a Migration + MigrationTest. */
@Entity(tableName = "items")
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface ItemDao {
    @Query("SELECT * FROM items ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<Item>>

    @Query("SELECT COUNT(*) FROM items")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: Item): Long

    @Insert
    suspend fun insertAll(items: List<Item>)

    @Delete
    suspend fun delete(item: Item)
}

@Database(entities = [Item::class], version = 1, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun items(): ItemDao

    companion object {
        const val NAME = "app.db"
        fun open(context: Context): AppDb = Room.databaseBuilder(context, AppDb::class.java, NAME).build()
    }
}
