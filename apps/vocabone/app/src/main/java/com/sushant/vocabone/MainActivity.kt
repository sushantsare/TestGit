package com.sushant.vocabone

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.net.Uri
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
import com.sushant.vocabone.data.MeaningDraft
import com.sushant.vocabone.data.WordDraft
import com.sushant.vocabone.ui.AppRoot
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.theme.AppTheme
import com.sushant.vocabone.ui.theme.isDark
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val vm: AppVm by viewModels()
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // phones stay portrait (his choice); tablets and large screens rotate freely
        if (resources.configuration.smallestScreenWidthDp < 600) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val app = application as App
        splash.setKeepOnScreenCondition { app.settings.state.value == null }
        enableEdgeToEdge()
        if (BuildConfig.DEBUG) debugHooks(app, intent)
        if (savedInstanceState == null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            pendingRoute = routeFrom(intent)
        }
        setContent {
            val loaded by app.settings.state.collectAsStateWithLifecycle()
            val s = loaded
            if (s != null) {
                val dark = isDark(s.theme)
                DisposableEffect(dark) {
                    val t = Color.TRANSPARENT
                    enableEdgeToEdge(
                        statusBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
                        navigationBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
                    )
                    onDispose { }
                }
                AppTheme(s.theme, s.pureBlack, s.dynamicColor) {
                    AppRoot(vm = vm, pendingRoute = pendingRoute, onRouteConsumed = { pendingRoute = null })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDay() // date-bound counts refresh after midnight
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        routeFrom(intent)?.let { pendingRoute = it }
    }

    /** Text selected in another app ("Add to VocabOne") opens the editor with that word; otherwise an explicit route extra. */
    private fun routeFrom(i: Intent): String? {
        if (i.action == Intent.ACTION_PROCESS_TEXT) {
            val text = i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()?.lines()?.firstOrNull()?.take(MAX_WORD).orEmpty()
            return if (text.isBlank()) null else "edit?id=0&word=" + Uri.encode(text)
        }
        return i.getStringExtra(EXTRA_ROUTE)
    }

    /** Debug builds only (tests and e2e audit): --ez skipSetup true, --ei seed <words>. */
    private fun debugHooks(app: App, i: Intent) {
        val seed = i.getIntExtra(EXTRA_SEED, 0)
        val skip = i.getBooleanExtra(EXTRA_SKIP_SETUP, false)
        if (!skip && seed <= 0) return
        app.appScope.launch {
            if (skip) app.settings.setSetupDone(true)
            if (seed > 0) SampleWords.seed(app, seed)
        }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val EXTRA_SEED = "seed"
        const val EXTRA_SKIP_SETUP = "skipSetup"
        private const val MAX_WORD = 80
    }
}

/** Debug/test data: real exam-style words first, then numbered fillers for large-data checks. */
object SampleWords {
    val base = listOf(
        WordDraft(text = "Abundant", meanings = listOf(MeaningDraft("adjective", "Existing in large quantities; more than enough", "The forest has an abundant supply of fruit.", listOf("plentiful", "ample", "copious"), listOf("scarce", "sparse")))),
        WordDraft(text = "Adversity", meanings = listOf(MeaningDraft("noun", "A difficult or unpleasant situation", "", listOf("hardship", "misfortune", "trouble"), listOf("prosperity")))),
        WordDraft(text = "Alleviate", meanings = listOf(MeaningDraft("verb", "To make pain or a problem less severe", "", listOf("ease", "relieve", "soothe"), listOf("aggravate", "worsen")))),
        WordDraft(text = "Ambiguous", meanings = listOf(MeaningDraft("adjective", "Open to more than one meaning", "", listOf("vague", "unclear", "equivocal"), listOf("explicit", "clear")))),
        WordDraft(text = "Audacious", meanings = listOf(MeaningDraft("adjective", "Showing a willingness to take bold risks", "", listOf("bold", "daring", "fearless"), listOf("timid", "cautious")))),
        WordDraft(text = "Benevolent", meanings = listOf(MeaningDraft("adjective", "Well-meaning and kindly", "", listOf("kind", "generous", "charitable"), listOf("malevolent", "cruel")))),
        WordDraft(text = "Brevity", meanings = listOf(MeaningDraft("noun", "Concise and exact use of words", "", listOf("conciseness", "succinctness", "terseness"), listOf("verbosity")))),
        WordDraft(text = "Candid", meanings = listOf(MeaningDraft("adjective", "Truthful and straightforward", "", listOf("frank", "honest", "open"), listOf("guarded", "evasive")))),
        WordDraft(text = "Cordial", meanings = listOf(MeaningDraft("adjective", "Warm and friendly", "", listOf("amiable", "friendly", "genial"), listOf("hostile", "unfriendly")))),
        WordDraft(text = "Fair", meanings = listOf(
            MeaningDraft("adjective", "Treating people equally without favouritism", "A fair trial is everyone's right.", listOf("just", "impartial", "unbiased", "equitable"), listOf("unjust", "biased")),
            MeaningDraft("adjective", "Light in colour, especially of skin or hair", "", listOf("light", "pale", "blond"), listOf("dark")),
        )),
    )

    suspend fun seed(app: App, n: Int) {
        base.take(n).forEach { app.repo.save(it) }
        for (k in base.size until n) app.repo.save(WordDraft(text = "Sampleword ${k + 1}", meanings = listOf(MeaningDraft("noun", "Sample meaning ${k + 1}", "", listOf("alpha$k", "beta$k", "gamma$k"), listOf("delta$k")))))
    }
}
