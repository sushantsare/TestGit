package com.sushant.newsone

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
import com.sushant.newsone.data.Extract
import com.sushant.newsone.data.ExtractRow
import com.sushant.newsone.data.Item
import com.sushant.newsone.data.Mcq
import com.sushant.newsone.data.McqGen
import com.sushant.newsone.data.Topics
import com.sushant.newsone.data.today
import com.sushant.newsone.ui.AppRoot
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.theme.AppTheme
import com.sushant.newsone.ui.theme.isDark
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val vm: AppVm by viewModels()
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as App
        splash.setKeepOnScreenCondition { app.settings.state.value == null }
        enableEdgeToEdge()
        if (BuildConfig.DEBUG) debugHooks(app, intent)
        if (savedInstanceState == null && (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            pendingRoute = intent.getStringExtra(EXTRA_ROUTE)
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
        vm.refreshDay() // date-bound screens refresh after midnight
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute = it }
        if (BuildConfig.DEBUG) debugHooks(application as App, intent)
    }

    /** Debug builds only (tests and e2e audit): --ez skipSetup true, --ei seed <days of sample news>,
     *  --ei fetchDays <n> (real fetch from the live sites, used by e2e to check every reader). */
    private fun debugHooks(app: App, i: Intent) {
        val seed = i.getIntExtra(EXTRA_SEED, 0)
        val skip = i.getBooleanExtra(EXTRA_SKIP_SETUP, false)
        val fetchDays = i.getIntExtra(EXTRA_FETCH, 0)
        if (!skip && seed <= 0 && fetchDays <= 0) return
        app.appScope.launch {
            if (skip) app.settings.setSetupDone(true)
            if (seed > 0) SampleNews.seed(app, seed)
            if (fetchDays > 0) {
                app.repo.ensureSources()
                com.sushant.newsone.data.FetchSchedule.now(app, fetchDays)
            }
        }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
        const val EXTRA_SEED = "seed"
        const val EXTRA_SKIP_SETUP = "skipSetup"
        const val EXTRA_FETCH = "fetchDays"
    }
}

/** Debug/test data: realistic sample one-liners (marked as samples by their example.org URLs) for tests and screenshots. */
object SampleNews {
    private val base = listOf(
        Triple(Topics.ECONOMY, "RBI keeps the repo rate unchanged at 5.25% in its December policy", "The Monetary Policy Committee kept the policy repo rate at 5.25% and retained a neutral stance. The GDP growth forecast for the year was kept at 7.0%."),
        Triple(Topics.BIHAR, "Bihar cabinet approves 1,200 new primary health sub-centres across 38 districts", "The state cabinet cleared the plan to open new health sub-centres in all districts over two years."),
        Triple(Topics.APPOINTMENTS, "Admiral R. Sharma appointed as Chief of Naval Staff", "The officer takes over the Navy's top post from the outgoing chief."),
        Triple(Topics.SCHEMES, "PM-KUSUM scheme extended to March 2028 with a higher solar pump subsidy", "The scheme supports farmers in installing solar pumps and grid-connected solar plants."),
        Triple(Topics.SPORTS, "India win the Hockey Junior World Cup, beating Germany 3–1 in the final", "India's junior men's team won the title after a 3–1 win."),
        Triple(Topics.REPORTS, "India ranked 39th in the Global Innovation Index 2026", "India held its place among the top innovators in lower-middle-income economies."),
        Triple(Topics.APPOINTMENTS, "Meera Iyer appointed as Chairperson of SEBI", "The appointment is for three years."),
        Triple(Topics.APPOINTMENTS, "Arun Prakash appointed as Chief Secretary of Bihar", "He takes charge from the first of next month."),
        Triple(Topics.APPOINTMENTS, "Nisha Verma appointed as Managing Director of NABARD", "The bank's board approved the appointment."),
        Triple(Topics.AWARDS, "Priya Nair awarded the Saraswati Samman 2026", "The award recognises an outstanding literary work in an Indian language."),
        Triple(Topics.SCITECH, "ISRO launches an earth observation satellite from Sriharikota", "The satellite will support weather and crop monitoring."),
        Triple(Topics.ENVIRONMENT, "Two new wetlands added to India's Ramsar list", "India's count of Ramsar sites rises further with the new additions."),
    )

    suspend fun seed(app: App, days: Int) {
        val db = app.db
        val t = today()
        repeat(days.coerceAtMost(40)) { d ->
            base.forEachIndexed { k, (topic, title, body) ->
                val day = t - d
                val url = "https://example.org/sample/$day/$k"
                val id = db.items().insert(
                    Item(sourceId = listOf("pib", "affairscloud", "drishti")[k % 3], url = url, title = title, oneLiner = title, body = body,
                        facts = if (k == 0) "Repo rate: 5.25% (unchanged)\nStance: neutral\nGDP forecast: 7.0%" else "",
                        topics = listOf(topic, Topics.NATIONAL).distinct().joinToString(","), day = day, read = d > 0 && k % 2 == 0),
                )
                if (id <= 0) return@forEachIndexed
                Extract.all("$title. $body", listOf(topic)).forEach { f ->
                    db.explore().insert(ExtractRow(kind = f.kind, key = f.key, value = f.value, itemId = id, day = day))
                }
            }
            // a few MCQs per day built the same way as real ones
            val people = listOf("Admiral R. Sharma", "Meera Iyer", "Arun Prakash", "Nisha Verma", "Priya Nair")
            val posts = listOf("Chief of Naval Staff", "Chairperson of SEBI", "Chief Secretary of Bihar", "Managing Director of NABARD")
            posts.forEachIndexed { i, post ->
                val g = McqGen.fromExtract(Extract.Found(Extract.WHO, post, people[i]), people, Topics.APPOINTMENTS, "Sample question", (t - d) * 7 + i) ?: return@forEachIndexed
                db.mcqs().insert(Mcq(question = g.question, options = g.options.joinToString(Mcq.SEP), answer = g.answer, explanation = "Sample question", topic = g.topic, day = t - d, sourceId = "affairscloud", hash = "sample-${t - d}-$i"))
            }
            McqGen.numberQuestion("India", "39th", "Global Innovation Index 2026", Topics.REPORTS, "Sample question", (t - d) * 11)?.let { g ->
                db.mcqs().insert(Mcq(question = g.question, options = g.options.joinToString(Mcq.SEP), answer = g.answer, explanation = "Sample question", topic = g.topic, day = t - d, sourceId = "drishti", hash = "sample-gii-${t - d}"))
            }
        }
        app.settings.setFirstFetchDone()
    }
}
