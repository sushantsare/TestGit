package com.sushant.gymone

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.data.DemoData
import com.sushant.gymone.ui.AppRoot
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.theme.AppTheme
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val vm: AppVm by viewModels()
    private var pendingRoute by mutableStateOf<String?>(null)

    @SuppressLint("SourceLockedOrientationActivity")
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // phones stay portrait (a workout is always one hand, upright); tablets rotate freely
        if (resources.configuration.smallestScreenWidthDp < TABLET_DP) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val app = application as App
        // the splash stays until settings are read, so the theme is right on the first frame (no blocking read)
        splash.setKeepOnScreenCondition { app.settings.state.value == null }
        enableEdgeToEdge()
        if (BuildConfig.DEBUG) debugHooks(app, intent)
        // after a restore (rotation, or process death then Recents) the old launch intent must not be replayed
        if (savedInstanceState == null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            pendingRoute = intent.getStringExtra(EXTRA_ROUTE)
        }
        setContent {
            val loaded by app.settings.state.collectAsStateWithLifecycle()
            val s = loaded
            if (s != null) AppTheme(s.theme, s.pureBlack) { AppRoot(vm = vm, pendingRoute = pendingRoute, onRouteConsumed = { pendingRoute = null }) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDay()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute = it }
    }

    /** Debug builds only (tests and e2e audit): --ez skipSetup true, --ei seed <weeks of history>. */
    private fun debugHooks(app: App, i: Intent) {
        val seed = i.getIntExtra(EXTRA_SEED, 0)
        val skip = i.getBooleanExtra(EXTRA_SKIP_SETUP, false)
        if (!skip && seed <= 0) return
        app.appScope.launch {
            if (seed > 0) DemoData.fill(app, seed)
            val soon = i.getIntExtra(EXTRA_REMIND_IN, 0)
            if (soon > 0) {
                val t = java.time.LocalTime.now().plusMinutes(soon.toLong())
                app.settings.update { it.copy(reminderOn = true, reminderAt = t.hour * 60 + t.minute) }
                com.sushant.gymone.data.Reminder.schedule(app)
            }
            if (skip) app.settings.update { it.copy(setupDone = true) }
        }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val EXTRA_SEED = "seed"
        const val EXTRA_REMIND_IN = "remindIn"
        const val EXTRA_SKIP_SETUP = "skipSetup"
        private const val TABLET_DP = 600
    }
}
