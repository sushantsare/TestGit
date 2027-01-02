package com.sushant.pageone.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Text of one page, for "search inside all PDFs". Page -1 holds the PDF's title and author.
 * [lines] is only filled for pages read by OCR: one line per row, "l,t,r,b\ttext" in page points,
 * so find-in-page can draw highlights on scanned pages.
 */
@Entity(tableName = "page_text", indices = [Index(value = ["fingerprint", "page"], unique = true)])
data class PageTextEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val page: Int,
    val text: String,
    val ocr: Boolean = false,
    val lines: String = "",
)

/** Search index kept in step by [IndexDao.putPages] (no triggers, so updates from older versions behave the same). */
@Fts4
@Entity(tableName = "page_fts")
data class PageFts(@PrimaryKey @ColumnInfo(name = "rowid") val rowid: Long, val text: String)

/** How far each PDF has been read for search. */
@Entity(tableName = "index_state")
data class IndexStateEntity(
    @PrimaryKey val fingerprint: String,
    val path: String,
    val pages: Int,
    val scanPages: String,     // comma list of pages with no text (need OCR)
    val ocrDone: Int,          // how many of those have been read
    val skipOcr: Boolean,      // "Not now" was tapped
    val indexedAt: Long,
)

data class PageHit(val fingerprint: String, val page: Int, val snip: String)

@Dao
interface IndexDao {
    @Query("SELECT * FROM index_state")
    suspend fun states(): List<IndexStateEntity>

    @Query("SELECT * FROM index_state")
    fun statesFlow(): Flow<List<IndexStateEntity>>

    @Query("SELECT * FROM index_state WHERE fingerprint = :fp")
    suspend fun state(fp: String): IndexStateEntity?

    @Query("SELECT * FROM index_state WHERE fingerprint = :fp")
    fun stateFlow(fp: String): Flow<IndexStateEntity?>

    @Upsert suspend fun putState(s: IndexStateEntity)

    @Query("DELETE FROM index_state WHERE fingerprint = :fp")
    suspend fun dropState(fp: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertPage(p: PageTextEntity): Long
    @Query("DELETE FROM page_text WHERE id = :id") suspend fun deleteRow(id: Long)
    @Query("DELETE FROM page_fts WHERE rowid = :id") suspend fun ftsDelete(id: Long)
    @Query("INSERT INTO page_fts(rowid, text) VALUES (:id, :text)") suspend fun ftsInsert(id: Long, text: String)

    /** Add or replace page texts, keeping the search index in step. */
    @Transaction
    suspend fun putPages(list: List<PageTextEntity>) {
        for (p in list) {
            rowOf(p.fingerprint, p.page)?.let { old -> ftsDelete(old); deleteRow(old) }
            val id = insertPage(p.copy(id = 0))
            ftsInsert(id, p.text)
        }
    }

    @Query("SELECT id FROM page_text WHERE fingerprint = :fp AND page = :page")
    suspend fun rowOf(fp: String, page: Int): Long?

    @Query("DELETE FROM page_fts WHERE rowid IN (SELECT id FROM page_text WHERE fingerprint = :fp)")
    suspend fun dropFts(fp: String)
    @Query("DELETE FROM page_text WHERE fingerprint = :fp")
    suspend fun dropPagesOnly(fp: String)
    @Transaction suspend fun dropPages(fp: String) { dropFts(fp); dropPagesOnly(fp) }

    @Query("SELECT * FROM page_text WHERE fingerprint = :fp AND page = :page")
    suspend fun page(fp: String, page: Int): PageTextEntity?

    @Query("SELECT * FROM page_text WHERE fingerprint = :fp AND ocr = 1")
    suspend fun ocrPages(fp: String): List<PageTextEntity>

    @Query(
        """SELECT t.fingerprint AS fingerprint, t.page AS page,
           snippet(page_fts, '[[', ']]', '…', -1, 9) AS snip
           FROM page_fts JOIN page_text t ON t.id = page_fts.rowid
           WHERE page_fts MATCH :q ORDER BY t.fingerprint, t.page LIMIT 3000"""
    )
    suspend fun search(q: String): List<PageHit>

    /** Plain substring search (used for Hindi and other scripts the FTS tokenizer may not split well). */
    @Query("SELECT * FROM page_text WHERE text LIKE '%' || :w || '%' LIMIT 3000")
    suspend fun searchLike(w: String): List<PageTextEntity>

    @Query("DELETE FROM page_text")
    suspend fun clearPagesOnly()
    @Query("DELETE FROM page_fts")
    suspend fun clearFts()
    @Transaction suspend fun clearPages() { clearFts(); clearPagesOnly() }

    @Query("DELETE FROM index_state")
    suspend fun clearStates()
}

object FtsQuery {
    /** "trophic lev" → "trophic*" "lev*" (each word quoted, prefix inside the quotes), so typing shows results live. */
    fun of(input: String): String? {
        val words = input.trim().split(Regex("[\\s\\p{Punct}&&[^'’]]+")).map { it.replace("\"", "") }.filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        return words.joinToString(" ") { "\"$it*\"" }
    }

    /** Words of a query (as typed). */
    fun words(input: String) = input.trim().split(Regex("[\\s\\p{Punct}&&[^'’]]+")).map { it.replace("\"", "") }.filter { it.isNotBlank() }

    /** A snippet with [[ ]] marks around the words, made by hand (for the plain search). */
    fun snippet(text: String, words: List<String>): String {
        val flat = text.replace('\n', ' ')
        val first = words.map { flat.indexOf(it, ignoreCase = true) }.filter { it >= 0 }.minOrNull() ?: 0
        val a = (first - 40).coerceAtLeast(0); val b = (first + 80).coerceAtMost(flat.length)
        var part = (if (a > 0) "…" else "") + flat.substring(a, b) + (if (b < flat.length) "…" else "")
        for (w in words) part = part.replace(Regex(Regex.escape(w), RegexOption.IGNORE_CASE)) { "[[" + it.value + "]]" }
        return part
    }

    /** Splits a snippet with [[ ]] marks into (text, highlighted) parts. */
    fun parts(snip: String): List<Pair<String, Boolean>> {
        val out = ArrayList<Pair<String, Boolean>>()
        var rest = snip.replace('\n', ' ')
        while (rest.isNotEmpty()) {
            val a = rest.indexOf("[[")
            if (a < 0) { out += rest to false; break }
            if (a > 0) out += rest.substring(0, a) to false
            val b = rest.indexOf("]]", a + 2)
            if (b < 0) { out += rest.substring(a + 2) to true; break }
            out += rest.substring(a + 2, b) to true
            rest = rest.substring(b + 2)
        }
        return out
    }
}


/**
 * 2.0.2: the search index has its own database file, left out of Android backup (it can grow to tens of MB and
 * is rebuilt from the PDFs anyway); pageone.db keeps the small things that matter — bookmarks, stars, positions.
 */
@Database(entities = [PageTextEntity::class, PageFts::class, IndexStateEntity::class], version = 1, exportSchema = true)
abstract class IndexDb : RoomDatabase() {
    abstract fun index(): IndexDao

    companion object {
        const val NAME = "pageone-index.db"
        fun create(context: android.content.Context, name: String = NAME): IndexDb = Room.databaseBuilder(context, IndexDb::class.java, name).build()

        /**
         * Before 2.0.2 the index lived in pageone.db (version 3). Copy it across once — OCR results take hours to redo —
         * before pageone.db is opened and its migration to version 4 drops those tables.
         */
        fun importOld(context: android.content.Context, idx: IndexDb, mainName: String = "pageone.db") {
            val main = context.getDatabasePath(mainName)
            if (!main.exists()) return
            val version = runCatching {
                android.database.sqlite.SQLiteDatabase.openDatabase(main.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY).use { it.version }
            }.getOrDefault(0)
            if (version != 3) return
            val w = idx.openHelper.writableDatabase
            val empty = w.query("SELECT COUNT(*) FROM page_text").use { c -> !c.moveToFirst() || c.getLong(0) == 0L }
            if (!empty) return
            runCatching {
                w.execSQL("ATTACH DATABASE ? AS old", arrayOf<Any>(main.path))
                try {
                    w.beginTransaction()
                    try {
                        w.execSQL("INSERT OR IGNORE INTO page_text (id, fingerprint, page, text, ocr, lines) SELECT id, fingerprint, page, text, ocr, lines FROM old.page_text")
                        w.execSQL("INSERT INTO page_fts (rowid, text) SELECT id, text FROM old.page_text")
                        w.execSQL("INSERT OR IGNORE INTO index_state SELECT fingerprint, path, pages, scanPages, ocrDone, skipOcr, indexedAt FROM old.index_state")
                        w.setTransactionSuccessful()
                    } finally { w.endTransaction() }
                } finally { w.execSQL("DETACH DATABASE old") }
            }.onFailure { android.util.Log.w("PageOneIndex", "couldn't copy the old index; it will be rebuilt", it) }
        }
    }
}
