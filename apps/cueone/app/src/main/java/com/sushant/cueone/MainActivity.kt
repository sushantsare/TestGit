package com.sushant.cueone

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.cueone.camera.CamVm
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.Script
import com.sushant.cueone.ui.AppRoot
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.theme.AppTheme
import com.sushant.cueone.ui.theme.isDark
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val vm: AppVm by viewModels()
    private val cam: CamVm by viewModels()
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
        val screen = ComposeView(this)
        screen.setContent {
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
                    AppRoot(vm = vm, cam = cam, pendingRoute = pendingRoute, onRouteConsumed = { pendingRoute = null })
                }
            }
        }
        setContentView(KeyFrame(this, cam::onKey).apply { addView(screen) })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute = it }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = cam.onKey(event) || super.dispatchKeyEvent(event)

    override fun onStart() {
        super.onStart()
        cam.foreground()
    }

    override fun onStop() {
        cam.background()
        super.onStop()
    }

    /** Debug builds only (tests and e2e audit): skip the guide, add sample scripts. */
    private fun debugHooks(app: App, i: Intent) {
        val seed = i.getIntExtra(EXTRA_SEED, 0)
        val skip = i.getBooleanExtra(EXTRA_SKIP_SETUP, false)
        if (!skip && seed <= 0) return
        app.appScope.launch {
            if (skip) app.settings.setSetupDone(true)
            if (seed > 0) app.db.scripts().putAll(samples(seed))
        }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val EXTRA_SEED = "seed"
        const val EXTRA_SKIP_SETUP = "skipSetup"
        private const val HOUR_MS = 3_600_000L

        fun samples(count: Int, now: Long = System.currentTimeMillis()): List<Script> = List(count) { n ->
            val body = SAMPLE_TEXT[n % SAMPLE_TEXT.size]
            Script(title = SAMPLE_TITLES[n % SAMPLE_TITLES.size], body = body, words = Logic.words(body), updatedAt = now - n * 9 * HOUR_MS)
        }

        private val SAMPLE_TITLES = listOf("Phone ki battery kyun kharab hoti hai", "TRE 4.0 ki taiyari: pehla mahina", "हिंदी में AI क्या है?", "3 settings to change today", "Channel intro")
        private val SAMPLE_TEXT = listOf(
            "Doston, ek baat batao. Kya aap bhi raat bhar phone charge par laga kar so jaate hain?\n\nAgar haan, to yeh video aapke liye hai. Aaj main aapko " +
                "bataunga ki battery asal mein kab kharab hoti hai, aur use bachane ke teen aasan tareeke kya hain.\n\nPehla tareeka: phone ko 80% tak charge karo. " +
                "Roz 100% tak bharne se battery jaldi purani hoti hai.\n\nDoosra tareeka: charge karte waqt game mat khelo. Phone garam hota hai, aur garmi " +
                "battery ki sabse badi dushman hai.\n\nTeesra tareeka: achha charger use karo.\n\nBas itna hi. Milte hain agle video mein.",
            "Namaskar, aaj hum baat karenge ki pehle tees din mein kya padhna hai aur kya chhodna hai.\n\nSabse pehle syllabus ko teen hisson mein baanto.",
            "नमस्ते दोस्तों, आज का सवाल बहुत सीधा है। AI आखिर है क्या?\n\nआसान भाषा में, AI एक ऐसा प्रोग्राम है जो उदाहरण देखकर सीखता है।",
            "Your phone came with these three settings turned on. Most people never check them.\n\nOpen Settings and follow along with me.",
            "Hi, I am Sushant. On this channel we talk about phones, apps and exams.",
        )
    }
}
