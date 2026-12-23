package com.sushant.omr

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.omr.data.AppDb
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Audit STAB8: every schema version must open with its migration and keep the data. The exported schemas
 * (app/schemas, committed after the first build) are the source. When the version goes 1 → 2, add:
 *   helper.createDatabase(DB, 1).apply { execSQL("INSERT INTO tests(…) VALUES(…)"); close() }
 *   helper.runMigrationsAndValidate(DB, 2, true, MIGRATION_1_2) and assert the row is still there.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDb::class.java)

    @Test fun currentSchemaOpens() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        assumeTrue("schema not committed yet (first build)", assets.list(AppDb::class.java.name)?.isNotEmpty() == true)
        helper.createDatabase(DB, 1).apply {
            execSQL("INSERT INTO tests(id, name, paperSet, subject, questions, options, durationMs, startedAt, deadlineWall, deadlineElapsed, bootCount, remainingMs, paused, pauses, cursor, submittedAt, timeUp) VALUES(1, 'Mock 7', 'B', '', 150, 5, 9000000, 1, 0, 0, 0, 0, 0, 0, 1, 2, 0)")
            close()
        }
    }

    private companion object { const val DB = "migration-test" }
}
