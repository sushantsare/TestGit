package com.sushant.chatone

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
import com.sushant.chatone.ui.AppRoot
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.theme.AppTheme
import com.sushant.chatone.ui.theme.isDark
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val vm: AppVm by viewModels()
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as App
        // the splash stays until settings are read, so the theme is right on the first frame (no blocking read)
        splash.setKeepOnScreenCondition { app.settings.state.value == null || !app.ready.value }
        enableEdgeToEdge()
        if (BuildConfig.DEBUG) debugHooks(app, intent)
        // after a restore (rotation, or process death then Recents) the old launch intent must not be replayed
        if (savedInstanceState == null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            pendingRoute = routeOf(intent)
        }
        setContent {
            val loaded by app.settings.state.collectAsStateWithLifecycle()
            val ready by app.ready.collectAsStateWithLifecycle()
            val s = loaded
            if (s != null && ready) {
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
        routeOf(intent)?.let { pendingRoute = it }
    }

    /** Notification taps carry a route; invite links (chatone://u/<name>, chatone://g/<code>) become one. */
    private fun routeOf(i: Intent): String? {
        i.getStringExtra(EXTRA_ROUTE)?.let { return it }
        val d = i.data ?: return null
        if (d.scheme != "chatone") return null
        return com.sushant.chatone.ui.screens.inviteRoute(d.toString())
    }

    /** Debug builds only (tests and e2e audit): --ez skipSetup true, --ez demo true (sample chats, no network). */
    private fun debugHooks(app: App, i: Intent) {
        val skip = i.getBooleanExtra(EXTRA_SKIP_SETUP, false)
        val demo = i.getBooleanExtra(EXTRA_DEMO, false)
        if (!skip && !demo) return
        app.appScope.launch {
            if (skip || demo) app.settings.setSetupDone(true)
            if (demo) app.repo.enterDemo()
        }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val EXTRA_DEMO = "demo"
        const val EXTRA_SKIP_SETUP = "skipSetup"
    }
}
