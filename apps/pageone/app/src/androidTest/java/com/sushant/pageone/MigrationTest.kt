package com.sushant.pageone

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.pageone.data.MIGRATION_1_2
import com.sushant.pageone.data.PageOneDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** 1.0.4 → 1.0.5 update: an old (version 1) database opens, keeps its data, and gains per-PDF find history. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test
    fun upgradeFrom1To2KeepsDataAndAddsFindHistory() { runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migtest.db"
        ctx.deleteDatabase(name)
        // make a version-1 database: today's schema without the new table, marked as version 1
        Room.databaseBuilder(ctx, PageOneDb::class.java, name).addMigrations(MIGRATION_1_2).build().apply { openHelper.writableDatabase; close() }
        SQLiteDatabase.openDatabase(ctx.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("DROP TABLE find_history")
            db.execSQL("INSERT INTO search_history (`query`, at) VALUES ('old', 1)")
            db.execSQL("UPDATE room_master_table SET identity_hash = 'v1'")
            db.version = 1
        }
        val db = Room.databaseBuilder(ctx, PageOneDb::class.java, name).addMigrations(MIGRATION_1_2).build()
        val dao = db.reading()
        assertEquals(listOf("old"), dao.searchHistory().first().map { it.query })
        dao.addFind(com.sushant.pageone.data.FindHistoryEntity("fp1", "drama", 2))
        assertEquals(listOf("drama"), dao.findHistory("fp1").first().map { it.query })
        assertEquals(emptyList<String>(), dao.findHistory("fp2").first().map { it.query })
        db.close(); ctx.deleteDatabase(name)
    } }
}
