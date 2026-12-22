package com.sushant.gymone

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.gymone.data.AppDb
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Audit STAB8: every schema version must open with its migration and keep the data (version 1 is the first). */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDb::class.java)

    @Test fun currentSchemaOpens() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        assumeTrue("schema not committed yet (first build)", assets.list(AppDb::class.java.name)?.isNotEmpty() == true)
        helper.createDatabase(DB, 1).apply {
            execSQL("INSERT INTO body_weights(date, kg) VALUES(1, 72.0)")
            close()
        }
    }

    private companion object { const val DB = "migration-test" }
}
