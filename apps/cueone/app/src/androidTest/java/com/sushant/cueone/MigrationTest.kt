package com.sushant.cueone

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.cueone.data.AppDb
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Audit STAB8: version 1 opens from its saved schema. The first change of the database adds its migration here. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDb::class.java)

    @Test fun currentSchemaOpens() {
        helper.createDatabase("migration-test", 1).apply {
            execSQL("INSERT INTO scripts(title, body, words, updatedAt) VALUES('a', 'b', 1, 1)")
            close()
        }
    }
}
