package com.sushant.omr

import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sushant.omr.data.AnswerRow
import com.sushant.omr.data.NewTest
import com.sushant.omr.data.TestRow
import com.sushant.omr.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Audit T2: Google's Accessibility Test Framework on every screen, light and dark. Any error fails. API 34+. */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()

    @Test fun everyScreenPassesAtf() {
        assumeTrue("ATF in Compose needs API 34+", Build.VERSION.SDK_INT >= 34)
        val id = 1_766_400_000_000L
        runBlocking {
            app.settings.setSetupDone(true)
            app.settings.setOneView(false)
            app.db.tests().insert(TestRow(id, "Mock 6", "B", "English", 50, 5, 3_600_000, id, remainingMs = 0, submittedAt = id))
            app.db.tests().putAnswer(AnswerRow(id, 1, 1))
        }
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
        compose.enableAccessibilityChecks()
        fun check(route: String) {
            scenario.onActivity { a ->
                a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
            compose.waitForIdle()
            Thread.sleep(600)
            compose.waitForIdle()
            compose.onRoot().tryPerformAccessibilityChecks()
        }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { theme ->
            runBlocking { app.settings.setTheme(theme) }
            scenario.onActivity {
                app.engine.discard()
                app.engine.start(NewTest("Mock 7", "B", "", 50, 5, 60))
            }
            check("sheet")
            runBlocking { app.settings.setOneView(true) }
            check("sheet")
            runBlocking { app.settings.setOneView(false) }
            scenario.onActivity { app.engine.pause() }
            check("sheet")
            check("home")
            scenario.onActivity { app.engine.discard() }
            listOf("home", "finished/$id", "settings", "about", "diagnostics").forEach { check(it) }
        }
    }
}
