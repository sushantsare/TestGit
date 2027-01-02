package com.sushant.pageone

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.pageone.data.MIGRATION_1_2
import com.sushant.pageone.data.MIGRATION_2_3
import com.sushant.pageone.data.MIGRATION_3_4
import com.sushant.pageone.data.MIGRATION_2_3_SQL
import com.sushant.pageone.data.IndexDb
import com.sushant.pageone.data.PageOneDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 1.0.4 → 2.0.2 update: an old (version 1) database opens, keeps its data, and gains per-PDF find history. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test
    fun upgradeFrom1To2KeepsDataAndAddsFindHistory() { runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migtest.db"
        ctx.deleteDatabase(name)
        // make a version-1 database: today's schema without the new table, marked as version 1
        Room.databaseBuilder(ctx, PageOneDb::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().apply { openHelper.writableDatabase; close() }
        SQLiteDatabase.openDatabase(ctx.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("DROP TABLE find_history")
            dropV3(db)
            db.execSQL("INSERT INTO search_history (`query`, at) VALUES ('old', 1)")
            db.execSQL("UPDATE room_master_table SET identity_hash = 'v1'")
            db.version = 1
        }
        val db = Room.databaseBuilder(ctx, PageOneDb::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
        val dao = db.reading()
        assertEquals(listOf("old"), dao.searchHistory().first().map { it.query })
        dao.addFind(com.sushant.pageone.data.FindHistoryEntity("fp1", "drama", 2))
        assertEquals(listOf("drama"), dao.findHistory("fp1").first().map { it.query })
        assertEquals(emptyList<String>(), dao.findHistory("fp2").first().map { it.query })
        db.close(); ctx.deleteDatabase(name)
    } }

    private fun dropV3(db: SQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS marks"); db.execSQL("DROP TABLE IF EXISTS covers")
        listOf("BEFORE_UPDATE", "BEFORE_DELETE", "AFTER_UPDATE", "AFTER_INSERT").forEach { db.execSQL("DROP TRIGGER IF EXISTS room_fts_content_sync_page_fts_$it") }
        db.execSQL("DROP TABLE IF EXISTS page_fts"); db.execSQL("DROP TABLE IF EXISTS page_text"); db.execSQL("DROP TABLE IF EXISTS index_state")
    }

    /** 1.0.9 → 2.0.2: a version-2 database goes up to version 4 and keeps its data; search lives in its own database. */
    @Test
    fun upgradeFrom2To4KeepsDataAndIndexSearchWorks() { runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migtest3.db"; val idxName = "migidx3.db"
        ctx.deleteDatabase(name); ctx.deleteDatabase(idxName)
        Room.databaseBuilder(ctx, PageOneDb::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().apply { openHelper.writableDatabase; close() }
        SQLiteDatabase.openDatabase(ctx.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            dropV3(db)
            db.execSQL("INSERT INTO search_history (`query`, at) VALUES ('kept', 1)")
            db.execSQL("UPDATE room_master_table SET identity_hash = 'v2'")
            db.version = 2
        }
        val db = Room.databaseBuilder(ctx, PageOneDb::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
        assertEquals(listOf("kept"), db.reading().searchHistory().first().map { it.query })
        db.close()
        val idx = IndexDb.create(ctx, idxName)
        val ix = idx.index()
        ix.putPages(listOf(
            com.sushant.pageone.data.PageTextEntity(fingerprint = "a", page = 13, text = "Energy flows from one trophic level to the next."),
            com.sushant.pageone.data.PageTextEntity(fingerprint = "b", page = 2, text = "शिक्षक भर्ती परीक्षा का पाठ्यक्रम"),
        ))
        val hits = ix.search(com.sushant.pageone.data.FtsQuery.of("trophic lev")!!)
        assertEquals(1, hits.size); assertEquals(13, hits[0].page)
        org.junit.Assert.assertTrue(hits[0].snip, hits[0].snip.contains("[[trophic]]"))
        val hi = ix.search(com.sushant.pageone.data.FtsQuery.of("परीक्षा")!!).size + (if (ix.search(com.sushant.pageone.data.FtsQuery.of("परीक्षा")!!).isEmpty()) ix.searchLike("परीक्षा").size else 0)
        assertEquals(1, hi)
        val row = ix.rowOf("a", 13)!!
        ix.putPages(listOf(com.sushant.pageone.data.PageTextEntity(id = row, fingerprint = "a", page = 13, text = "Food chain", ocr = true)))
        assertEquals(0, ix.search(com.sushant.pageone.data.FtsQuery.of("trophic")!!).size)
        assertEquals(1, ix.search(com.sushant.pageone.data.FtsQuery.of("chain")!!).size)
        idx.close(); ctx.deleteDatabase(name); ctx.deleteDatabase(idxName)
    } }

    /** 2.0.1 → 2.0.2: the search index (with OCR text) is copied out of the version-3 database before it is dropped. */
    @Test
    fun upgradeFrom3CopiesTheIndexOut() { runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migtest4.db"; val idxName = "migidx4.db"
        ctx.deleteDatabase(name); ctx.deleteDatabase(idxName)
        Room.databaseBuilder(ctx, PageOneDb::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().apply { openHelper.writableDatabase; close() }
        SQLiteDatabase.openDatabase(ctx.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("DROP TABLE IF EXISTS marks"); db.execSQL("DROP TABLE IF EXISTS covers")
            MIGRATION_2_3_SQL.forEach { db.execSQL(it) }
            db.execSQL("INSERT INTO page_text (id, fingerprint, page, text, ocr, lines) VALUES (7, 'scan', 4, 'photosynthesis happens in leaves', 1, '')")
            db.execSQL("INSERT INTO page_fts (rowid, text) VALUES (7, 'photosynthesis happens in leaves')")
            db.execSQL("INSERT INTO index_state VALUES ('scan', '/x/scan.pdf', 9, '4', 1, 0, 1)")
            db.execSQL("INSERT INTO search_history (`query`, at) VALUES ('kept', 1)")
            db.execSQL("UPDATE room_master_table SET identity_hash = 'v3'")
            db.version = 3
        }
        val idx = IndexDb.create(ctx, idxName)
        IndexDb.importOld(ctx, idx, name)
        val hits = idx.index().search(com.sushant.pageone.data.FtsQuery.of("photosynthesis")!!)
        assertEquals(1, hits.size); assertEquals(4, hits[0].page)
        // importing again does nothing (no duplicates)
        IndexDb.importOld(ctx, idx, name)
        assertEquals(1, idx.index().search(com.sushant.pageone.data.FtsQuery.of("photosynthesis")!!).size)
        val db = Room.databaseBuilder(ctx, PageOneDb::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
        assertEquals(listOf("kept"), db.reading().searchHistory().first().map { it.query })
        val left = db.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE name IN ('page_text','page_fts','index_state')").use { it.count }
        assertEquals(0, left)
        db.close(); idx.close(); ctx.deleteDatabase(name); ctx.deleteDatabase(idxName)
    } }
}
