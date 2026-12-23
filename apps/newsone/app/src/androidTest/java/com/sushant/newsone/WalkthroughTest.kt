package com.sushant.newsone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.newsone.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Clicks through EVERY screen like a user (standing rule: every page is tested) and saves screenshots to
 * Pictures/AppShots: fresh install (intro + guide), every tab and every inner screen (reader, search, sources,
 * settings, quiz start/play/results/review, stats, flashcards, calendar, bookmarks, weekly, Explore tables),
 * light, dark and pure black, About → 5 taps → Diagnostics, and font scale 1.4 / 2.0 with VIS8 shots.
 * Soft checks: problems are collected with a screenshot and the test fails at the end, so one run shows them all.
 */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val problems = mutableListOf<String>()

    private fun log(m: String) = Log.i("Walk", m)
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun problem(what: String) { problems += what
        log("PROBLEM $what")
        shot("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40)) }
    private fun waitQuiet(tag: String, ms: Long): Boolean = runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess
    private fun waitTag(tag: String, ms: Long = 8_000): Boolean =
        runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess.also { if (!it) problem("missing $tag") }
    private fun click(tag: String) {
        dismissSystemDialogs()
        if (!waitTag(tag)) return
        runCatching { compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }
            .onFailure { problem("click $tag: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }
    private fun scrollTo(tag: String) {
        runCatching { compose.onNodeWithTag("feed").performScrollToNode(hasTestTag(tag)) }.onFailure { problem("scroll to $tag") }
        compose.waitForIdle()
    }
    private fun settle() { compose.waitForIdle()
        Thread.sleep(900)
        compose.waitForIdle() }

    /** A slow emulator can show "<system app> isn't responding"; tap Wait so it doesn't eat our input. */
    private fun dismissSystemDialogs() {
        val d = androidx.test.uiautomator.UiDevice.getInstance(inst)
        repeat(2) {
            d.findObject(androidx.test.uiautomator.By.text("Wait"))?.let { w ->
                w.click()
                d.waitForIdle()
            }
        }
    }
    private fun back() { dismissSystemDialogs()
        inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        settle() }
    private fun shell(cmd: String) { inst.uiAutomation.executeShellCommand(cmd).close()
        Thread.sleep(600) }

    private var shots = 0
    private fun shot(name: String) {
        runCatching {
            Thread.sleep(400)
            val bmp = inst.uiAutomation.takeScreenshot() ?: return
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "%03d_%s.png".format(++shots, name))
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
            }
            val r = app.contentResolver
            val uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            r.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            log("shot $name")
        }
    }

    private fun open(route: String) {
        scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        settle()
    }

    private fun tagPrefix(p: String) = SemanticsMatcher("tag starts with $p") { n ->
        n.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(p) == true
    }

    @After fun restoreFont() { shell("settings put system font_scale 1.0") }

    @Test fun walkEveryScreen() {
        // fresh install state: setup not done, light theme, no news
        runBlocking {
            app.settings.setSetupDone(false)
            app.settings.setTheme(ThemeMode.LIGHT)
            app.settings.setPureBlack(false)
            app.db.clearAllTables()
            app.repo.ensureSources()
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (has("intro")) shot("intro")
        waitTag("step_count", 10_000)
        shot("setup_1_welcome")
        for (i in 2..6) {
            click("setup_next")
            settle()
            shot("setup_$i")
            if (i == 5) {
                click("setup_theme_2")
                settle()
                shot("setup_5_dark")
                click("setup_black")
                settle()
                shot("setup_5_black")
                click("setup_theme_1")
                settle()
            }
        }
        click("setup_next") // finish: first fetch starts
        settle()
        shot("home_first_fetch")

        // sample news for a stable walkthrough (the real first fetch may or may not reach the sites from CI)
        runBlocking {
            app.db.clearAllTables()
            app.repo.ensureSources()
            SampleNews.seed(app, 10)
        }
        open("home")
        waitTag("feed")
        shot("home")
        click("topic_Bihar")
        settle()
        shot("home_topic_bihar")
        click("topic_all")
        settle()

        // reader: open the first row, swipe to the next note, text and note sheets, bookmark
        val firstRow = compose.onAllNodes(tagPrefix("row_"), useUnmergedTree = true)
        runCatching { firstRow.onFirst().performClick() }.onFailure { problem("open first row") }
        settle()
        waitTag("reader_hero")
        shot("reader")
        if (!has("key_facts")) log("no key facts on this note (ok for some items)")
        runCatching { compose.onNodeWithTag("reader_pager").performTouchInput { swipeLeft() } }
        settle()
        shot("reader_next")
        click("reader_text")
        settle()
        shot("reader_text_sheet")
        back()
        click("reader_note")
        settle()
        runCatching { compose.onNodeWithTag("note_field").performTextInput("Remember the MPC") }
        click("save_note")
        settle()
        shot("reader_with_note")
        click("reader_bookmark")
        settle()
        back()

        // search
        open("search")
        waitTag("search_field")
        runCatching { compose.onNodeWithTag("search_field").performTextInput("repo") }
        settle()
        shot("search_results")
        back()

        // sources + source sheet + download a month
        open("sources")
        waitTag("src_pib")
        shot("sources")
        click("src_pib")
        settle()
        shot("source_sheet")
        back()
        click("download_month")
        settle()
        shot("download_month")
        back()

        // settings (all dialogs)
        open("settings")
        waitTag("auto_fetch")
        shot("settings")
        click("keep_old")
        settle()
        shot("settings_keep")
        click("keep_CUSTOM")
        settle()
        shot("settings_keep_custom")
        back()
        click("theme")
        settle()
        shot("settings_theme")
        click("theme_pick_2")
        settle()
        click("theme_ok")
        settle()
        shot("settings_dark")
        click("pure_black")
        settle()
        shot("settings_black")
        open("home")
        waitTag("feed")
        shot("home_black")
        runBlocking { app.settings.setPureBlack(false) }
        settle()
        shot("home_dark")
        runBlocking { app.settings.setTheme(ThemeMode.LIGHT) }
        settle()
        open("settings")
        click("reminder_time")
        settle()
        shot("settings_time")
        back()
        click("export_pdf")
        settle()
        shot("settings_pdf")
        back()

        // about → hidden diagnostics (5 taps on the version line)
        click("open_about")
        settle()
        shot("about")
        repeat(5) { runCatching { compose.onNodeWithTag("about_version").performClick() } }
        settle()
        if (has("diag_title") || has("diag_export")) shot("diagnostics") else log("diagnostics not opened by taps (checked by e2e)")
        back()

        // quiz: start sheet, play (instant), results, review, stats
        open("quiz")
        waitTag("quiz_today")
        shot("quiz_tab")
        click("quiz_today")
        settle()
        shot("quiz_start_sheet")
        click("start_go")
        settle()
        waitTag("quiz_question")
        shot("quiz_play")
        click("option_1")
        settle()
        shot("quiz_answered")
        repeat(10) {
            if (has("quiz_next")) { click("quiz_next")
                settle()
                if (has("option_0")) click("option_0") }
        }
        waitQuiet("review_all", 6_000)
        shot("quiz_results")
        if (has("review_all")) {
            click("review_all")
            settle()
            shot("quiz_review")
            back()
        }
        open("stats")
        settle()
        shot("stats")
        open("quiz")
        click("quiz_topic")
        settle()
        shot("quiz_topic_sheet")
        back()

        // revise: flashcards flip + answer, calendar, bookmarks, weekly
        open("revise")
        waitTag("revise_flash")
        shot("revise_tab")
        click("revise_flash")
        settle()
        if (has("flashcard")) {
            shot("flashcard_front")
            click("flashcard")
            settle()
            shot("flashcard_back")
            click("knew_it")
            settle()
        } else {
            shot("flashcards_empty")
        }
        back()
        click("revise_calendar")
        settle()
        shot("calendar")
        back()
        open("bookmarks")
        settle()
        shot("bookmarks")
        back()
        open("revise")
        click("revise_weekly")
        settle()
        shot("weekly")
        back()

        // explore: threads, who's who, numbers, awards, important days
        open("explore")
        waitTag("ex_threads")
        shot("explore_tab")
        for (t in listOf("ex_threads", "ex_who", "ex_numbers", "ex_awards", "ex_days")) {
            open("explore")
            click(t)
            settle()
            shot(t)
            if (t == "ex_threads" && has("thread_0")) {
                click("thread_0")
                settle()
                shot("thread_timeline")
                back()
            }
            back()
        }

        // snackbar: long-press a row to bookmark, swipe the snackbar away (no Undo is run)
        open("home")
        waitTag("feed")
        runCatching { firstRow.onFirst().performTouchInput { longClick() } }
        settle()
        if (has("snackbar")) {
            shot("snackbar")
            runCatching { compose.onNodeWithTag("snackbar").performTouchInput { swipeRight() } }
            settle()
            if (has("snackbar")) problem("snackbar did not swipe away")
        }

        // large fonts: 1.4 and 2.0 on Home, Quiz start (VIS8 selected/unselected) and Settings
        for (scale in listOf("1.4", "2.0")) {
            shell("settings put system font_scale $scale")
            settle()
            open("home")
            settle()
            shot("home_font_$scale")
            open("quiz")
            click("quiz_today")
            settle()
            shot("vis8_start_sel_mode0_$scale")
            click("start_mode_1")
            settle()
            shot("vis8_start_sel_mode1_$scale")
            back()
            open("settings")
            settle()
            shot("settings_font_$scale")
        }
        shell("settings put system font_scale 1.0")

        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
