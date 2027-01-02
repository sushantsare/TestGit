package com.sushant.pageone.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

/** One PDF found on the phone (from the MediaStore scan). */
@Entity(tableName = "pdfs", indices = [Index("folder"), Index("fingerprint")])
data class PdfEntity(
    @PrimaryKey val path: String,
    val name: String,
    val folder: String,          // parent directory path
    val size: Long,
    val modified: Long,          // epoch millis
    val pages: Int = 0,          // 0 = not read yet
    val fingerprint: String = "",
    val mediaId: Long = 0,
)

/** Recently opened PDFs, keyed by content fingerprint so copies of the same file share one entry. */
@Entity(tableName = "recents")
data class RecentEntity(
    @PrimaryKey val fingerprint: String,
    val name: String,
    val uri: String,             // content:// or file path the file was last opened from
    val path: String?,           // real file path when known
    val pages: Int,
    val openedAt: Long,
)

@Entity(tableName = "stars")
data class StarEntity(
    @PrimaryKey val fingerprint: String,
    val name: String,
    val uri: String,
    val path: String?,
    val pages: Int,
    val sort: Int,
)

/** Where you stopped reading (shared by every copy of the same PDF). */
@Entity(tableName = "positions")
data class PositionEntity(
    @PrimaryKey val fingerprint: String,
    val page: Int,
    val zoom: Float,
    val offset: Int,
    val updatedAt: Long,
)

@Entity(tableName = "bookmarks", primaryKeys = ["fingerprint", "page"])
data class BookmarkEntity(val fingerprint: String, val page: Int, val label: String, val createdAt: Long)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(@PrimaryKey val query: String, val at: Long)

/** Find-in-PDF history, kept per PDF (by fingerprint). */
@Entity(tableName = "find_history", primaryKeys = ["fingerprint", "query"])
data class FindHistoryEntity(val fingerprint: String, val query: String, val at: Long)

@Dao
interface PdfDao {
    @Query("SELECT * FROM pdfs ORDER BY name COLLATE NOCASE")
    fun all(): Flow<List<PdfEntity>>

    @Query("SELECT * FROM pdfs")
    suspend fun allOnce(): List<PdfEntity>

    @Upsert suspend fun upsert(items: List<PdfEntity>)

    @Query("DELETE FROM pdfs WHERE path IN (:paths)")
    suspend fun delete(paths: List<String>)

    @Query("UPDATE pdfs SET pages = :pages, fingerprint = :fp WHERE path = :path")
    suspend fun setInfo(path: String, pages: Int, fp: String)

    @Query("SELECT * FROM pdfs WHERE fingerprint = :fp")
    suspend fun byFingerprint(fp: String): List<PdfEntity>

    @Query("SELECT * FROM pdfs WHERE path = :path")
    suspend fun byPath(path: String): PdfEntity?
}

@Dao
interface ReadingDao {
    @Query("SELECT * FROM recents ORDER BY openedAt DESC LIMIT 300")
    fun recents(): Flow<List<RecentEntity>>

    @Upsert suspend fun upsertRecent(r: RecentEntity)

    @Query("DELETE FROM recents WHERE fingerprint = :fp")
    suspend fun deleteRecent(fp: String)

    @Query("DELETE FROM recents")
    suspend fun clearRecents()

    @Query("SELECT * FROM recents ORDER BY openedAt DESC LIMIT 1")
    suspend fun lastRecent(): RecentEntity?

    @Query("SELECT * FROM stars ORDER BY sort")
    fun stars(): Flow<List<StarEntity>>

    @Query("SELECT * FROM stars ORDER BY sort")
    suspend fun starsOnce(): List<StarEntity>

    @Upsert suspend fun upsertStar(s: StarEntity)

    @Upsert suspend fun upsertStars(s: List<StarEntity>)

    @Query("DELETE FROM stars WHERE fingerprint = :fp")
    suspend fun deleteStar(fp: String)

    @Query("SELECT * FROM positions")
    fun positions(): Flow<List<PositionEntity>>

    @Query("SELECT * FROM positions WHERE fingerprint = :fp")
    suspend fun position(fp: String): PositionEntity?

    @Upsert suspend fun savePosition(p: PositionEntity)

    @Query("SELECT * FROM bookmarks WHERE fingerprint = :fp ORDER BY page")
    fun bookmarks(fp: String): Flow<List<BookmarkEntity>>

    @Upsert suspend fun addBookmark(b: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE fingerprint = :fp AND page = :page")
    suspend fun removeBookmark(fp: String, page: Int)

    @Query("SELECT * FROM search_history ORDER BY at DESC LIMIT 8")
    fun searchHistory(): Flow<List<SearchHistoryEntity>>

    @Upsert suspend fun addSearch(s: SearchHistoryEntity)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    @Query("DELETE FROM search_history WHERE `query` = :q")
    suspend fun removeSearch(q: String)

    @Query("SELECT * FROM find_history WHERE fingerprint = :fp ORDER BY at DESC LIMIT 5")
    fun findHistory(fp: String): Flow<List<FindHistoryEntity>>

    @Upsert suspend fun addFind(f: FindHistoryEntity)

    @Query("DELETE FROM find_history WHERE fingerprint = :fp AND `query` = :q")
    suspend fun removeFind(fp: String, q: String)

    // 2.0.2: moving everything to a PDF's new fingerprint after it was saved over (OR REPLACE: the moved row wins)
    @Query("UPDATE OR REPLACE recents SET fingerprint = :to WHERE fingerprint = :from") suspend fun moveRecent(from: String, to: String)
    @Query("UPDATE OR REPLACE stars SET fingerprint = :to WHERE fingerprint = :from") suspend fun moveStar(from: String, to: String)
    @Query("UPDATE OR REPLACE positions SET fingerprint = :to WHERE fingerprint = :from") suspend fun movePosition(from: String, to: String)
    @Query("UPDATE OR REPLACE bookmarks SET fingerprint = :to WHERE fingerprint = :from") suspend fun moveBookmarks(from: String, to: String)
    @Query("UPDATE OR REPLACE find_history SET fingerprint = :to WHERE fingerprint = :from") suspend fun moveFinds(from: String, to: String)

    @Query("DELETE FROM find_history")
    suspend fun clearFindHistory()
}

@Database(
    entities = [PdfEntity::class, RecentEntity::class, StarEntity::class, PositionEntity::class, BookmarkEntity::class, SearchHistoryEntity::class, FindHistoryEntity::class,
        MarkEntity::class, CoverEntity::class],
    version = 4,
    exportSchema = true,
)
abstract class PageOneDb : RoomDatabase() {
    abstract fun pdfs(): PdfDao
    abstract fun reading(): ReadingDao
    abstract fun study(): StudyDao

    companion object {
        fun create(context: Context): PageOneDb =
            Room.databaseBuilder(context, PageOneDb::class.java, "pageone.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
    }
}


/** 1.0.5: per-PDF find history. Only adds a table; nothing existing changes. */
val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `find_history` (`fingerprint` TEXT NOT NULL, `query` TEXT NOT NULL, `at` INTEGER NOT NULL, PRIMARY KEY(`fingerprint`, `query`))")
    }
}

/** 2.0.0: text of every page for "search inside all PDFs" (FTS4, kept in sync by triggers) and index progress. */
val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        MIGRATION_2_3_SQL.forEach { db.execSQL(it) }
    }
}

/** 2.0.2: the search index moved to its own database (see [IndexDb.importOld], which copies it first). */
val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        listOf("BEFORE_UPDATE", "BEFORE_DELETE", "AFTER_UPDATE", "AFTER_INSERT").forEach { db.execSQL("DROP TRIGGER IF EXISTS room_fts_content_sync_page_fts_$it") }
        db.execSQL("DROP TABLE IF EXISTS page_fts"); db.execSQL("DROP TABLE IF EXISTS page_text"); db.execSQL("DROP TABLE IF EXISTS index_state")
    }
}

val MIGRATION_2_3_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `page_text` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fingerprint` TEXT NOT NULL, `page` INTEGER NOT NULL, `text` TEXT NOT NULL, `ocr` INTEGER NOT NULL, `lines` TEXT NOT NULL)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_page_text_fingerprint_page` ON `page_text` (`fingerprint`, `page`)",
    "CREATE VIRTUAL TABLE IF NOT EXISTS `page_fts` USING FTS4(`text` TEXT NOT NULL)",
    "CREATE TABLE IF NOT EXISTS `index_state` (`fingerprint` TEXT NOT NULL, `path` TEXT NOT NULL, `pages` INTEGER NOT NULL, `scanPages` TEXT NOT NULL, `ocrDone` INTEGER NOT NULL, `skipOcr` INTEGER NOT NULL, `indexedAt` INTEGER NOT NULL, PRIMARY KEY(`fingerprint`))",
    "CREATE TABLE IF NOT EXISTS `marks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fingerprint` TEXT NOT NULL, `page` INTEGER NOT NULL, `kind` INTEGER NOT NULL, `color` INTEGER NOT NULL, `text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
    "CREATE INDEX IF NOT EXISTS `index_marks_fingerprint` ON `marks` (`fingerprint`)",
    "CREATE TABLE IF NOT EXISTS `covers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fingerprint` TEXT NOT NULL, `page` INTEGER NOT NULL, `l` REAL NOT NULL, `t` REAL NOT NULL, `r` REAL NOT NULL, `b` REAL NOT NULL)",
    "CREATE INDEX IF NOT EXISTS `index_covers_fingerprint` ON `covers` (`fingerprint`)",
)
