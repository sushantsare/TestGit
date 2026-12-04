package com.sushant.videoplayer

import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sushant.videoplayer.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Audit T2: Google's Accessibility Test Framework on every screen, light and dark. Any error fails. API 34+. */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<VpApp>()
    private val routes = listOf("home", "network", "playlists", "settings", "gestures", "subtitles", "sound", "about", "diagnostics")

    @Test fun everyScreenPassesAtf() {
        assumeTrue("ATF in Compose needs API 34+", Build.VERSION.SDK_INT >= 34)
        runBlocking { app.prefs.set { it.copy(setupDone = true) } }
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
        compose.enableAccessibilityChecks()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { theme ->
            runBlocking { app.prefs.set { it.copy(theme = theme) } }
            routes.forEach { r ->
                scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, r).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
                compose.waitForIdle(); Thread.sleep(600); compose.waitForIdle()
                compose.onRoot().tryPerformAccessibilityChecks()
            }
        }
    }
}
