package com.sushant.videoplayer

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.videoplayer.data.VpDb
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Audit STAB8: every schema version must open with its migration and keep the data (watch history, bookmarks,
 * playlists). The exported schemas (app/schemas, committed after the first build) are the source. When the
 * version goes 1 → 2: create v1 with a play_state row and a bookmark, run MIGRATION_1_2, assert both are still there.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), VpDb::class.java)

    @Test fun currentSchemaOpens() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        assumeTrue("schema not committed yet (first build)", assets.list(VpDb::class.java.name)?.isNotEmpty() == true)
        helper.createDatabase(DB, 1).close()
    }

    private companion object { const val DB = "migration-test" }
}
