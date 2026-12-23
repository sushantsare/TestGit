package com.sushant.omr

import android.Manifest
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.omr.data.NewTest
import com.sushant.omr.data.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Uses the whole app the way he would and saves a picture of every page: the guide, a first test filled with keys,
 * bubbles and one question at a time, pausing, jumping, submitting, the finished sheet, Settings in every theme,
 * About, Diagnostics, sideways, and big fonts. Problems are collected so one run shows them all.
 */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val problems = mutableListOf<String>()

    private fun shot(name: String) = Shots.screen(name)
    private fun nodes(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true)
    private fun has(tag: String) = nodes(tag).fetchSemanticsNodes().isNotEmpty()
    private fun problem(what: String) {
        problems += what
        Log.i("Walk", "PROBLEM $what")
        shot("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40))
    }

    private fun expect(ok: Boolean, what: String) { if (!ok) problem(what) }
    private fun waitTag(tag: String, ms: Long = 8_000): Boolean =
        runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess.also { if (!it) problem("missing $tag") }

    private fun click(tag: String) {
        if (!waitTag(tag)) return
        runCatching { nodes(tag).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }
            .onFailure { problem("click $tag: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }

    private fun settle() {
        compose.waitForIdle()
        Thread.sleep(900)
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        click(tag)
        settle()
    }

    private fun back() {
        inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        settle()
    }

    private fun shell(cmd: String) {
        inst.uiAutomation.executeShellCommand(cmd).close()
        Thread.sleep(600)
    }

    private fun open(route: String) {
        scenario.onActivity { a ->
            a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        settle()
    }

    private fun type(tag: String, text: String) {
        runCatching {
            compose.onNodeWithTag(tag).performTextClearance()
            compose.onNodeWithTag(tag).performTextInput(text)
        }.onFailure { problem("type $tag: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }

    private fun text(tag: String) = nodes(tag).fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }
    private fun live() = app.engine.live.value
    private fun theme(m: ThemeMode, black: Boolean = false) {
        runBlocking {
            app.settings.setTheme(m)
            app.settings.setPureBlack(black)
        }
        settle()
    }

    private fun grantNotifications() {
        if (Build.VERSION.SDK_INT >= 33) inst.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun startTest(questions: Int = 150, options: Int = 5) {
        scenario.onActivity {
            app.engine.discard()
            app.engine.start(NewTest("शिक्षक भर्ती मॉक 8", "C", "हिन्दी", questions, options, 150))
        }
    }

    @After fun restore() {
        shell("settings put system font_scale 1.0")
        shell("settings put system user_rotation 0")
    }

    @Test fun walkEveryScreen() {
        runBlocking {
            app.engine.awaitReady()
            app.db.clearAllTables()
            app.settings.setSetupDone(false)
            app.settings.setTheme(ThemeMode.LIGHT)
            app.settings.setPureBlack(false)
            app.settings.setOneView(false)
            app.settings.setName("")
            app.settings.setSubject("")
            app.settings.setPaperSet("")
            app.settings.setAskedNotifications(false)
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        guide()
        firstTest()
        looks()
        sidewaysAndSizes()
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private fun guide() {
        waitTag("step_count", 10_000)
        settle()
        shot("setup_1")
        tap("setup_next")
        shot("setup_2")
        tap("setup_minutes")
        shot("setup_2_minutes")
        tap("quick_3")
        tap("number_done")
        tap("setup_next")
        tap("key_1")
        tap("key_4")
        tap("b_41_0")
        shot("setup_3")
        tap("setup_next")
        tap("setup_theme_2")
        shot("setup_4_dark")
        tap("setup_black")
        shot("setup_4_black")
        tap("setup_theme_1")
        tap("setup_next")
        shot("setup_5")
        back()
        expect(text("step_count") == "Step 4 of 5", "Back in the guide goes one step back")
        tap("setup_next")
        tap("setup_next")
        waitTag("start_test")
    }

    private fun firstTest() {
        shot("home_first")
        type("field_name", "TRE 4.0 Mock 7")
        type("field_subject", "English")
        tap("tile_questions")
        type("number_field", "500")
        tap("number_done")
        shot("number_error")
        expect(has("number_sheet"), "a wrong number must not close the sheet")
        type("number_field", "150")
        tap("number_done")
        tap("tile_set")
        shot("set_sheet")
        tap("set_1")
        tap("tile_options")
        shot("options_sheet")
        tap("options_1")
        shot("home_filled")
        tap("start_test")
        if (Build.VERSION.SDK_INT >= 33 && has("notif_sheet")) {
            shot("notification_sheet")
            grantNotifications()
            tap("notif_skip")
        }
        waitTag("rows")
        shot("rows_start")
        expect(live()?.test?.name == "TRE 4.0 Mock 7", "test name saved")
        expect(live()?.test?.paperSet == "B", "paper set saved")
        var on = false
        scenario.onActivity { a -> on = screenKeptOn(a.window.decorView) }
        expect(on, "screen must stay on during a test")

        // the fast way: letter keys
        val keys = listOf(1, 3, 0, 4, 2, 1, 1, 0, 3, 2, 4, 0)
        keys.forEach { click("key_$it") }
        settle()
        shot("rows_filled")
        expect(live()?.answers == keys.mapIndexed { i, k -> i + 1 to k }.toMap(), "keys fill questions 1 to 12 in order: ${live()?.answers}")
        expect(live()?.test?.cursor == 13, "the next question is 13")

        // bubbles: change, clear, and move the highlight
        tap("b_12_3")
        expect(live()?.answers?.get(12) == 3, "tapping another bubble changes the answer")
        expect(live()?.test?.cursor == 12, "tapping a bubble selects its row")
        tap("b_12_3")
        expect(live()?.answers?.containsKey(12) == false, "tapping the filled bubble clears it")
        tap("flag_11")
        expect(live()?.marks == setOf(11), "review-later mark")

        // jump
        tap("jump")
        shot("jump_sheet")
        type("jump_field", "151")
        tap("jump_go")
        shot("jump_error")
        expect(has("jump_sheet"), "a wrong question number must not close the sheet")
        type("jump_field", "143")
        tap("jump_go")
        expect(live()?.test?.cursor == 143, "jumped to 143")
        waitTag("row_143")
        shot("rows_143")
        repeat(9) { click("key_0") }
        settle()
        expect(live()?.answers?.get(150) == 0 && live()?.test?.cursor == 150, "the last question is reachable and the end is safe")
        shot("rows_end")
        tap("jump")
        tap("review_11")
        expect(live()?.test?.cursor == 11, "review-later chip jumps there")

        // one question at a time
        tap("view")
        shot("one_question")
        val q = live()?.test?.cursor ?: 0
        tap("next")
        expect(live()?.test?.cursor == q + 1, "next")
        click("one_2")
        settle()
        expect(live()?.answers?.get(q + 1) == 2 && live()?.test?.cursor == q + 2, "an answer moves on by itself")
        tap("previous")
        shot("one_question_answered")
        tap("one_2")
        expect(live()?.answers?.containsKey(q + 1) == false && live()?.test?.cursor == q + 1, "tapping again clears and stays")

        // pause: locked and hidden
        tap("pause")
        waitTag("paused_clock")
        shot("paused")
        expect(!has("one_0") && !has("rows"), "the sheet is hidden while paused")
        val left = app.engine.remaining()
        Thread.sleep(2_500)
        expect(app.engine.remaining() == left, "the clock stands still while paused")
        back()
        waitTag("paused_card")
        shot("home_paused")
        tap("discard")
        shot("discard_dialog")
        tap("dialog_no")
        expect(live() != null, "Keep it keeps the test")
        tap("resume")
        waitTag("clock")
        back()
        expect(live()?.test?.paused == true && has("paused_clock"), "Back pauses")
        tap("resume")
        tap("view")

        // submit
        tap("submit")
        shot("submit_dialog")
        tap("dialog_no")
        expect(live() != null, "Keep going keeps the test")
        tap("submit")
        tap("dialog_yes")
        waitTag("share_pdf")
        shot("finished")
        expect(live() == null, "submitted")
        val row = runBlocking { app.db.tests().observePast().first().first() }
        expect(row.submittedAt != null && row.pauses == 2, "saved with 2 pauses: ${row.pauses}")
        val locked = compose.onAllNodesWithTag("locked_1").fetchSemanticsNodes().firstOrNull()
        expect(locked != null && locked.config.getOrNull(SemanticsActions.OnClick) == null, "a submitted sheet cannot be tapped")
        runCatching { compose.onNodeWithTag("locked_rows").performScrollToNode(hasTestTag("locked_150")) }.onFailure { problem("row 150 on the finished sheet") }
        settle()
        shot("finished_end")
        back()
        waitTag("start_test")
        expect(runBlocking { app.settings.flow.first() }.draft.name == "TRE 4.0 Mock 8", "the next test is named Mock 8")
        expect(nodes("field_name").fetchSemanticsNodes().firstOrNull()?.config?.getOrNull(SemanticsProperties.EditableText)?.text == "TRE 4.0 Mock 8", "Home shows the next name")
        shot("home_after")
        tap("past_0")
        waitTag("share_pdf")
        back()
    }

    private fun screenKeptOn(v: android.view.View): Boolean {
        val window = (v.layoutParams as? WindowManager.LayoutParams)?.flags ?: 0
        if (window and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0 || v.keepScreenOn) return true
        return v is android.view.ViewGroup && (0 until v.childCount).any { screenKeptOn(v.getChildAt(it)) }
    }

    private fun looks() {
        tap("open_settings")
        shot("settings_light")
        expect(!has("black"), "pure black only shows in dark")
        tap("theme_2")
        shot("settings_dark")
        tap("black")
        shot("settings_black")
        tap("open_about")
        shot("about_black")
        repeat(5) { click("about_version") }
        settle()
        waitTag("diag_export")
        shot("diagnostics")
        tap("diag_clear")
        shot("snackbar")
        back()
        tap("about_licences")
        shot("licences")
        tap("licences_close")
        back()
        back()
        val id = runBlocking { app.db.tests().observePast().first().first().id }
        listOf("black" to true, "dark" to false).forEach { (n, black) ->
            theme(ThemeMode.DARK, black)
            open("home")
            shot("home_$n")
            open("finished/$id")
            shot("finished_$n")
            startTest()
            listOf(1, 3, 0, 4, 2, 1).forEachIndexed { i, k -> scenario.onActivity { app.engine.fill(i + 1, k, false) } }
            scenario.onActivity { app.engine.moveTo(7) }
            open("sheet")
            shot("rows_$n")
            tap("view")
            shot("one_$n")
            tap("view")
            tap("submit")
            shot("submit_$n")
            tap("dialog_no")
            tap("pause")
            shot("paused_$n")
            open("home")
            shot("home_paused_$n")
            scenario.onActivity { app.engine.discard() }
            settle()
        }
        theme(ThemeMode.LIGHT)
        open("about")
        shot("about")
    }

    private fun sidewaysAndSizes() {
        val id = runBlocking { app.db.tests().observePast().first().first().id }
        startTest()
        open("sheet")
        shell("settings put system accelerometer_rotation 0")
        shell("settings put system user_rotation 1")
        settle()
        waitTag("clock")
        expect(live()?.test?.paused == false, "turning the phone does not pause")
        shot("sideways_rows")
        tap("key_0")
        tap("view")
        shot("sideways_one")
        tap("view")
        tap("pause")
        shot("sideways_paused")
        open("home")
        shot("sideways_home")
        open("finished/$id")
        shot("sideways_finished")
        shell("settings put system user_rotation 0")
        settle()

        startTest(options = 6)
        open("sheet")
        shot("rows_six_options")
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f")
            settle()
            startTest()
            open("sheet")
            waitTag("rows")
            shot("font${f}_rows")
            tap("view")
            shot("font${f}_one")
            tap("submit")
            shot("font${f}_submit")
            tap("dialog_no")
            tap("view")
            tap("jump")
            shot("font${f}_jump")
            back()
            tap("pause")
            shot("font${f}_paused")
            open("home")
            shot("font${f}_home_paused")
            scenario.onActivity { app.engine.discard() }
            settle()
            listOf("home", "finished/$id", "settings", "about").forEach { r ->
                open(r)
                shot("font${f}_" + r.substringBefore('/'))
            }
            open("settings")
            tap("theme_0")
            shot("font${f}_segment_longest_selected")
            tap("theme_1")
        }
        shell("settings put system font_scale 1.0")
        settle()
    }
}
