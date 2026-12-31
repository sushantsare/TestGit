package com.sushant.cueone

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.sushant.cueone.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Audit T2: Google's Accessibility Test Framework on every screen, light and dark. Any error fails. API 34+. */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule(order = 0)
    val access: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()

    @Test fun everyScreenPassesAtf() {
        assumeTrue("ATF in Compose needs API 34+", Build.VERSION.SDK_INT >= 34)
        val id = runBlocking {
            app.settings.setSetupDone(true)
            app.db.clearAllTables()
            app.db.scripts().put(MainActivity.samples(1).first())
        }
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
        compose.enableAccessibilityChecks()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { theme ->
            runBlocking { app.settings.setTheme(theme) }
            listOf("home", "edit/$id", "settings", "script", "colours", "keys", "theme", "about", "diagnostics").forEach { r ->
                scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, r).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
                Thread.sleep(900)
                compose.waitForIdle()
                compose.onRoot().tryPerformAccessibilityChecks()
            }
        }
    }
}
