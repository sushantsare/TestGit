package com.sushant.gymone

import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sushant.gymone.data.DemoData
import com.sushant.gymone.data.Settings
import com.sushant.gymone.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Audit T2: Google's Accessibility Test Framework on every screen, light and dark. API 34+. */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val routes = listOf("today", "plan", "exercises", "progress", "settings", "backup", "about", "calendar", "strength/squat", "exercise/straight_bar_pushdown", "exercise/squat", "pick/3", "diagnostics")

    @Test fun everyScreenPassesAtf() {
        assumeTrue("ATF in Compose needs API 34+", Build.VERSION.SDK_INT >= 34)
        runBlocking {
            app.settings.setActive(null)
            app.db.clearAllTables()
            app.settings.update { Settings() }
            DemoData.fill(app, 5)
            app.settings.update { it.copy(setupDone = true) }
        }
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
        compose.enableAccessibilityChecks()
        val bad = mutableListOf<String>()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { theme ->
            runBlocking { app.settings.update { it.copy(theme = theme) } }
            routes.forEach { r ->
                scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, r).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
                compose.waitForIdle(); Thread.sleep(600); compose.waitForIdle()
                runCatching { compose.onRoot().tryPerformAccessibilityChecks() }.onFailure { bad += "$theme $r: ${it.message?.take(700)}" }
            }
        }
        bad.forEach { android.util.Log.e("Walk", "A11Y $it") }
        assertTrue(bad.joinToString("\n\n"), bad.isEmpty())
    }
}
