package com.sushant.vidone

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.data.Access
import com.sushant.vidone.data.SEED_ROOT
import com.sushant.vidone.data.VideoEntity
import com.sushant.vidone.ui.AppRoot
import com.sushant.vidone.ui.MainVm
import com.sushant.vidone.ui.screens.looksLikeUrl
import com.sushant.vidone.ui.theme.VpTheme
import com.sushant.vidone.ui.theme.isDark
import kotlinx.coroutines.launch

@UnstableApi
class MainActivity : AppCompatActivity() {
    private val vm: MainVm by viewModels()
    private val app get() = application as VpApp
    private var startRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        StartTrace.mark("activity_onCreate")
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // the splash stays until settings are read, so the theme and start screen are right on the first frame
        splash.setKeepOnScreenCondition { !app.prefs.loaded.value }
        enableEdgeToEdge()
        if (BuildConfig.DEBUG) debugHooks(intent)
        // after a restore (rotation, or process death then Recents) the old launch intent must not be replayed
        if (savedInstanceState == null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) handleIntent(intent)
        setContent {
            val loaded by app.prefs.loaded.collectAsStateWithLifecycle()
            val s by vm.settings.collectAsStateWithLifecycle()
            if (loaded) {
                LaunchedEffect(Unit) { StartTrace.mark("compose_start"); androidx.compose.runtime.withFrameNanos { }; StartTrace.mark("first_frame") }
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
                VpTheme(s.theme, s.pureBlack) {
                    AppRoot(vm, startRoute, onRouteConsumed = { startRoute = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        i ?: return
        when (i.action) {
            Intent.ACTION_SEND -> {
                val text = i.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                val url = Regex("https?://\\S+").find(text)?.value
                if (url != null && looksLikeUrl(url)) vm.playUrl(this, url) else startRoute = "network"
            }

            ACTION_OPEN_URL -> startRoute = "network"

            else -> i.getStringExtra(EXTRA_ROUTE)?.let { startRoute = it }
        }
    }

    override fun onResume() {
        super.onResume()
        val before = vm.hasAccess.value
        val now = Access.has(this)
        vm.hasAccess.value = now
        if (now && !before) vm.rescan()
        app.usb.refresh()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.privateUnlocked.value = false // the Private folder locks when you leave the app
    }

    /** Debug builds only (tests and the e2e audit): --ez skipSetup true, --ei seed N (N fake videos for the large-data check). */
    private fun debugHooks(i: Intent) {
        if (!i.getBooleanExtra(EXTRA_SKIP_SETUP, false)) return
        val seed = i.getIntExtra(EXTRA_SEED, 0)
        lifecycleScope.launch {
            app.prefs.set { it.copy(setupDone = true) }
            if (seed > 0) app.repo.keepSeeded = true
            if (seed > 0) {
                app.db.dao().putVideos(List(seed) { n ->
                    val folder = "${SEED_ROOT}Folder ${n / 50 + 1}"
                    VideoEntity(path = "$folder/Video ${n + 1}.mp4", uri = "file://$folder/Video ${n + 1}.mp4", folder = folder,
                        title = "Video ${n + 1}", fileName = "Video ${n + 1}.mp4", durationMs = 60_000L * (n % 90 + 1), size = 1_000_000L * (n % 700 + 1),
                        width = 1920, height = 1080, dateAdded = System.currentTimeMillis() - n * 3_600_000L, mediaId = -1L - n)
                })
            }
        }
    }

    companion object {
        const val ACTION_OPEN_URL = "com.sushant.vidone.OPEN_URL"
        const val EXTRA_ROUTE = "route"
        const val EXTRA_SKIP_SETUP = "skipSetup"
        const val EXTRA_SEED = "seed"
    }
}
