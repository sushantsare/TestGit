package com.sushant.splitone

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.splitone.data.Part
import com.sushant.splitone.data.PostTarget
import com.sushant.splitone.data.Split
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.ui.AppRoot
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.screens.LockScreen
import com.sushant.splitone.ui.theme.AppTheme
import com.sushant.splitone.ui.theme.isDark
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val vm: AppVm by viewModels()
    private var pendingRoute by mutableStateOf<String?>(null)
    private var unlocked by mutableStateOf(false)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as App
        // the splash stays until settings are read, so the theme is right on the first frame (no blocking read)
        splash.setKeepOnScreenCondition { app.settings.state.value == null }
        enableEdgeToEdge()
        unlocked = savedInstanceState?.getBoolean(KEY_UNLOCKED) ?: false
        if (BuildConfig.DEBUG) debugHooks(app, intent)
        // after a restore (rotation, or process death then Recents) the old launch intent must not be replayed
        if (savedInstanceState == null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) handle(intent)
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
                LaunchedEffect(s.appLock) {
                    // with the lock on, Recents shows no picture of the app
                    if (s.appLock) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                AppTheme(s.theme, s.pureBlack) {
                    if (s.appLock && s.setupDone && !unlocked) {
                        LockScreen(onUnlock = { authenticate() }, onBack = { finish() })
                        LaunchedEffect(Unit) { authenticate() }
                    } else {
                        AppRoot(vm = vm, pendingRoute = pendingRoute, onRouteConsumed = { pendingRoute = null })
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_UNLOCKED, unlocked)
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        // back from WhatsApp after posting a part stays unlocked; away longer locks again
        if (stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > RELOCK_MS) unlocked = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent) {
        if (i.action == Intent.ACTION_SEND) {
            val uri = IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java) ?: i.clipData?.getItemAt(0)?.uri
            if (uri != null && (i.type?.startsWith("video/") == true || i.type == null)) {
                vm.setSource(uri)
                pendingRoute = "new"
            }
            return
        }
        i.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute = it }
    }

    private fun authenticate() {
        val allowed = if (Build.VERSION.SDK_INT >= 30) {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
        if (BiometricManager.from(this).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            // no fingerprint or screen lock set up any more: the lock can't be used, so it does not trap the user
            unlocked = true
            return
        }
        val b = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.lock_prompt_title))
            .setAllowedAuthenticators(allowed)
        if (Build.VERSION.SDK_INT < 30) b.setNegativeButtonText(getString(R.string.cancel))
        BiometricPrompt(
            this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlocked = true }
            },
        ).authenticate(b.build())
    }

    /** Debug builds only (tests and e2e audit): --ez skipSetup true, --ei seed <splits>. */
    private fun debugHooks(app: App, i: Intent) {
        val seed = i.getIntExtra(EXTRA_SEED, 0)
        val skip = i.getBooleanExtra(EXTRA_SKIP_SETUP, false)
        if (!skip && seed <= 0) return
        app.appScope.launch {
            if (skip) app.settings.setSetupDone(true)
            if (seed > 0) Sample.seed(app, seed)
        }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val EXTRA_SEED = "seed"
        const val EXTRA_SKIP_SETUP = "skipSetup"
        private const val KEY_UNLOCKED = "unlocked"
        private const val RELOCK_MS = 120_000L
    }
}

/** Sample splits for tests, screenshots and the e2e audit (no real files: thumbnails fall back to a tile). */
object Sample {
    private val names = listOf("Diwali at home", "STET English lecture – Unit 1", "Rahul's wedding dance", "Chhath ghat evening", "Physics revision · Optics")

    suspend fun seed(app: App, count: Int) {
        val dao = app.db.splits()
        val now = System.currentTimeMillis()
        repeat(count) { n ->
            val kind = n % 3
            val total = when (kind) { 0 -> 6; 1 -> 34; else -> 4 }
            val id = dao.insert(
                Split(
                    name = names[n % names.size] + if (n >= names.size) " ${n + 1}" else "",
                    sourceUri = "content://sample/$n", durationMs = total * 90_000L - 18_000, sourceBytes = 182L * 1024 * 1024,
                    partSec = 90, badge = false, target = PostTarget.WHATSAPP.name,
                    state = if (kind == 1) SplitState.SPLITTING.name else SplitState.READY.name,
                    progress = if (kind == 1) 0.64f else 1f, usedAt = now - n * 60_000L, createdAt = now - n * 60_000L,
                ),
            )
            dao.insertParts(
                (1..total).map { k ->
                    val end = if (k == total) total * 90_000_000L - 18_000_000 else k * 90_000_000L
                    Part(
                        splitId = id, idx = k, startUs = (k - 1) * 90_000_000L, endUs = end,
                        path = app.filesDir.path + "/splits/$id/part_$k.mp4", thumb = app.filesDir.path + "/splits/$id/thumb_$k.jpg",
                        bytes = 30L * 1024 * 1024,
                        done = kind != 1 || k <= 21, posted = (kind == 0 && k <= 3) || kind == 2, postedAt = if (kind == 1) 0 else now,
                    )
                },
            )
        }
    }
}
