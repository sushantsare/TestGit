@file:Suppress("MagicNumber") // sample data for tests

package com.sushant.omr

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.omr.data.AnswerRow
import com.sushant.omr.data.MarkRow
import com.sushant.omr.data.NewTest
import com.sushant.omr.data.TestRow
import com.sushant.omr.ui.AppRoot
import com.sushant.omr.ui.AppVm
import com.sushant.omr.ui.theme.AppTheme
import com.sushant.omr.ui.theme.isDark
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val vm: AppVm by viewModels()
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as App
        // the splash stays until settings are read, so the theme is right on the first frame (no blocking read)
        splash.setKeepOnScreenCondition { app.settings.state.value == null }
        enableEdgeToEdge()
        if (BuildConfig.DEBUG && savedInstanceState == null) debugHooks(app, intent)
        // after a restore (rotation, or process death then Recents) the old launch intent must not be replayed
        if (savedInstanceState == null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            pendingRoute = intent.getStringExtra(EXTRA_ROUTE)
        }
        setContent {
            val loaded by app.settings.state.collectAsStateWithLifecycle()
            val s = loaded
            if (s != null) {
                val dark = isDark(s.theme)
                DisposableEffect(dark) {
                    // status/navigation bar icons follow the app's own theme, not only the phone's
                    val t = Color.TRANSPARENT
                    enableEdgeToEdge(
                        statusBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
                        navigationBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
                    )
                    onDispose { }
                }
                AppTheme(s.theme, s.pureBlack) {
                    AppRoot(vm = vm, pendingRoute = pendingRoute, onRouteConsumed = { pendingRoute = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute = it }
    }

    override fun onStart() {
        super.onStart()
        (application as App).presence.onStart()
    }

    override fun onStop() {
        super.onStop()
        (application as App).presence.onStop(rotating = isChangingConfigurations)
    }

    /** Debug builds only (tests and e2e audit): skip the guide, add past sheets, start a test of a few seconds. */
    private fun debugHooks(app: App, i: Intent) {
        val seed = i.getIntExtra(EXTRA_SEED, 0)
        val seconds = i.getIntExtra(EXTRA_TEST_SECONDS, 0)
        val skip = i.getBooleanExtra(EXTRA_SKIP_SETUP, false)
        app.mainScope.launch {
            if (skip) app.settings.setSetupDone(true)
            if (seed > 0) seedPast(app, seed)
            if (seconds > 0) {
                app.engine.awaitReady()
                app.engine.discard()
                val n = NewTest("Quick test", "B", "English", i.getIntExtra(EXTRA_QUESTIONS, 150), 5, 1)
                if (app.engine.start(n, seconds * 1_000L)) pendingRoute = "sheet"
            }
        }
    }

    private suspend fun seedPast(app: App, count: Int) {
        val now = System.currentTimeMillis()
        repeat(count) { n ->
            val id = now - (n + 1) * DAY_MS
            val q = 150
            app.db.tests().insert(
                TestRow(
                    id = id, name = "TRE 4.0 Mock ${count - n}", paperSet = "ABCD"[n % 4].toString(), subject = "English", questions = q, options = 5,
                    durationMs = 9_000_000, startedAt = id, remainingMs = 1_260_000, pauses = n % 3, submittedAt = id + 7_740_000,
                ),
            )
            app.db.tests().putAnswers((1..q).filter { it % 9 != 0 }.map { AnswerRow(id, it, (it * 7 + n) % 5) })
            listOf(12, 41, 87).forEach { app.db.tests().putMark(MarkRow(id, it)) }
        }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val EXTRA_SEED = "seed"
        const val EXTRA_SKIP_SETUP = "skipSetup"
        const val EXTRA_TEST_SECONDS = "testSeconds"
        const val EXTRA_QUESTIONS = "questions"
        private const val DAY_MS = 86_400_000L
    }
}
