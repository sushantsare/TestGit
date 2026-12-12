package com.sushant.vocabone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.vocabone.data.MeaningDraft
import com.sushant.vocabone.data.SuggestedMeaning
import com.sushant.vocabone.data.Suggestions
import com.sushant.vocabone.data.ThemeMode
import com.sushant.vocabone.data.WordDraft
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Clicks through EVERY screen like a user (standing rule: every page is tested) and saves screenshots to
 * Pictures/AppShots: fresh install (intro + guide), every tab, add/validate/delete/undo, Settings in light, dark
 * and pure black, About → 5 taps → Diagnostics, and font scale 1.4 / 2.0 with the VIS8 selected-state shots.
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
        runCatching { compose.onNodeWithTag("words_list").performScrollToNode(hasTestTag(tag)) }.onFailure { problem("scroll to $tag") }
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

    @After fun restoreFont() { shell("settings put system font_scale 1.0") }

    @Test fun walkEveryScreen() {
        // fresh install state: setup not done, light theme, no words
        runBlocking {
            app.settings.setSetupDone(false)
            app.settings.setTheme(ThemeMode.LIGHT)
            app.settings.setPureBlack(false)
            app.db.clearAllTables()
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (has("intro")) shot("intro")
        waitTag("step_count", 10_000)
        shot("setup_1_welcome")
        for (i in 2..7) {
            click("setup_next")
            settle()
            shot("setup_$i")
            if (i == 6) { click("setup_theme_2")
                settle()
                shot("setup_6_dark")
                click("setup_black")
                settle()
                shot("setup_6_black")
                click("setup_theme_1")
                settle() }
        }
        click("setup_next")
        settle()

        // Words empty → add first word from the empty state (no network on CI: type everything by hand)
        waitTag("empty_first_time")
        shot("words_empty")
        click("empty_action")
        settle()
        shot("edit_empty")
        click("save")
        settle()
        shot("edit_error") // Save with no word shows the error, saves nothing
        runCatching { compose.onNodeWithTag("field_word").assertIsFocused() }.onFailure { problem("blank save did not focus the word field") }
        compose.onNodeWithTag("field_word").performTextInput("Abundant")
        compose.onNodeWithTag("field_meaning_0").performTextInput("More than enough")
        click("add_syn_0")
        compose.onNodeWithTag("input_syn_0").performTextInput("plentiful, ample")
        compose.onNodeWithTag("input_syn_0").performImeAction()
        click("remove_syn_0_ample") // only the × removes a term
        click("add_ant_0")
        compose.onNodeWithTag("input_ant_0").performTextInput("scarce") // typed, not confirmed: Save must keep it
        settle()
        shot("edit_filled")
        click("save")
        settle()
        waitTag("words_list")
        shot("words_one")
        runBlocking {
            val saved = app.repo.findByText("Abundant")?.let { app.repo.get(it.id) }
            if (saved?.antonyms?.none { it.equals("scarce", true) } != false) problem("unconfirmed antonym was dropped on save")
            if (saved?.synonyms?.any { it.equals("ample", true) } != false) problem("the × did not remove a synonym")
            // a word saved offline stays "details pending" when it is edited again before the fetch
            val pid = app.repo.save(WordDraft(text = "Zzpending"), pending = true)
            app.repo.save(WordDraft(id = pid, text = "Zzpending"))
            if (app.repo.get(pid)?.word?.pendingAutofill != true) problem("editing a pending word cleared its pending auto-fill")
            app.repo.storeSuggestions(pid, Suggestions("Zzpending", listOf(SuggestedMeaning("noun", "A test meaning"))))
        }
        // background suggestions show a review button on the word page, and closing the sheet clears "pending"
        val pendingId = runBlocking { app.repo.findByText("Zzpending")!!.id }
        open("home")
        scrollTo("word_$pendingId")
        click("word_$pendingId")
        if (!waitTag("suggestions_ready")) problem("suggestions-ready button missing on the word page")
        shot("word_suggestions_ready")
        click("suggestions_ready")
        settle()
        shot("edit_suggestions_sheet")
        back() // closes the sheet without adding
        settle()
        if (runBlocking { app.repo.get(pendingId)?.word?.pendingAutofill } == true) problem("closing the suggestions sheet left the word pending")
        back() // leaves the editor
        if (has("discard")) click("discard")
        settle()
        back() // word page → Words (phone); clears the list-detail selection (tablet)
        settle()

        // the panel's chips and "Add selected" keep working: tap to select, tap to unselect, add
        runBlocking {
            app.repo.storeSuggestions(pendingId, Suggestions("Zzpending", listOf(SuggestedMeaning("noun", "A test meaning", synonyms = listOf("alpha", "beta", "gamma", "delta")))))
        }
        scrollTo("word_$pendingId")
        click("word_$pendingId")
        if (waitTag("suggestions_ready")) {
            click("suggestions_ready")
            if (!waitTag("pick_syn_0_3")) problem("suggestion chips missing")
            click("pick_syn_0_3") // was not preselected → selected
            click("pick_syn_0_0") // was preselected → unselected
            runCatching { compose.onNodeWithTag("pick_syn_0_3").assertIsSelected() }.onFailure { problem("tapping a suggestion chip did not select it") }
            runCatching { compose.onNodeWithTag("pick_syn_0_0").assertIsNotSelected() }.onFailure { problem("tapping a selected chip did not unselect it") }
            shot("suggestions_picked")
            click("add_selected")
            settle()
            if (has("add_selected")) problem("Add selected did not close the panel")
            if (!has("remove_syn_0_delta") || has("remove_syn_0_alpha")) problem("Add selected did not add exactly the picked synonyms")
            back()
            if (has("discard")) click("discard")
            settle()
        } else {
            problem("suggestions-ready button missing the second time")
        }
        back()
        settle()
        runBlocking { app.repo.delete(pendingId) }

        // live auto-fill with the keyboard open (needs internet; skipped quietly when offline)
        open("home")
        click("fab_add")
        compose.onNodeWithTag("field_word").performTextInput("serene")
        click("autofill")
        if (waitQuiet("pick_syn_0_0", 15_000)) {
            val unpicked = (0..9).map { "pick_syn_0_$it" }.firstOrNull { t -> has(t) && runCatching { compose.onNodeWithTag(t).assertIsNotSelected() }.isSuccess }
            if (unpicked != null) {
                click(unpicked)
                runCatching { compose.onNodeWithTag(unpicked).assertIsSelected() }.onFailure { problem("live auto-fill: chip tap ignored after typing") }
            }
            shot("autofill_live_sheet")
            click("add_selected")
            settle()
            if (has("add_selected")) problem("live auto-fill: Add selected ignored after typing")
            back()
            if (has("discard")) click("discard")
        }
        settle()
        runBlocking { app.repo.findByText("serene")?.let { app.repo.delete(it.id) } }
        open("home")

        // seed realistic words for the rest of the walk
        runBlocking { SampleWords.base.drop(1).forEach { app.repo.save(it) } }
        settle()
        shot("words_list")
        // duplicate check
        click("fab_add")
        settle()
        compose.onNodeWithTag("field_word").performTextInput("abundant")
        settle()
        shot("edit_duplicate")
        if (!has("open_duplicate")) problem("no duplicate warning")
        back()
        if (has("discard")) click("discard")
        settle()

        // word page → edit → back
        val fair = runBlocking { app.repo.findByText("Fair")!!.id }
        // a synonym that is also a saved word ("Just") opens that word from Fair's page
        runBlocking { app.repo.save(WordDraft(text = "Just", meanings = listOf(MeaningDraft("adjective", "Based on what is morally right", "", listOf("fair"), listOf("unjust"))))) }
        open("home")
        scrollTo("word_$fair")
        click("word_$fair")
        settle()
        waitTag("detail_word")
        shot("word_page")
        if (!waitTag("chip_open_just")) problem("synonym that is a saved word cannot be opened")
        click("chip_open_just")
        if (!waitTag("detail_word")) problem("chip did not open the saved word")
        settle()
        back()
        settle()
        click("edit_word")
        settle()
        shot("edit_existing")
        back()
        settle()
        back()

        // search by a synonym
        click("search_bar")
        settle()
        compose.onNodeWithTag("search_field").performTextInput("plenti") // matches the synonym "plentiful"
        if (!waitTag("search_result_0")) problem("search found nothing for a saved synonym")
        settle()
        shot("search_synonym")
        click("search_scope_2")
        if (!waitTag("search_add")) problem("no-match state missing for antonym search")
        settle()
        shot("search_antonyms")
        click("search_scope_0")
        compose.onNodeWithTag("search_field").performTextClearance()
        compose.onNodeWithTag("search_field").performTextInput("zxqv")
        if (!waitTag("search_add")) problem("no-match state missing")
        settle()
        shot("search_no_match")
        back()
        settle()
        if (has("search_field")) { back()
            settle() } // first back only hides the keyboard

        // practice: flashcards, quick quiz, exam
        click("tab_practice")
        settle()
        shot("practice")
        click("revise_now")
        settle()
        waitTag("flashcard")
        shot("flashcard_front")
        click("flashcard")
        settle()
        shot("flashcard_back")
        click("got")
        settle()
        click("missed")
        settle()
        shot("flashcard_next")
        back()
        open("practice")
        click("open_quiz")
        settle()
        shot("quiz_setup")
        click("count_0")
        click("start")
        settle()
        waitTag("q_word")
        shot("quiz_question")
        var n = 0
        while (!has("score") && n < 40) {
            if (has("check")) { click("option_0")
                click("check") } else {
                click("option_0")
            }
            settle()
            if (n == 0) shot("quiz_feedback")
            if (has("next")) click("next")
            settle()
            n++
        }
        waitTag("score")
        shot("quiz_result")
        click("done")
        settle()
        open("practice")
        click("open_exam")
        settle()
        shot("exam_setup")
        // custom negative marking: −1/2
        click("negative_3")
        if (!waitTag("fraction_field")) problem("custom negative marking dialog missing")
        compose.onNodeWithTag("fraction_field").performTextClearance()
        compose.onNodeWithTag("fraction_field").performTextInput("1/2")
        shot("exam_custom_negative")
        click("fraction_ok")
        settle()
        click("count_0")
        click("start")
        settle()
        waitTag("q_word")
        shot("exam_question")
        click("option_1")
        settle()
        shot("exam_selected")
        var m = 0
        while (!has("score") && m < 60) { if (has("option_0")) click("option_0")
            if (has("next")) click("next")
            compose.waitForIdle()
            m++ }
        settle()
        waitTag("score")
        shot("exam_result")
        click("review")
        settle()
        shot("exam_review")
        back()
        click("done")
        settle()

        // mistakes + progress
        open("mistakes")
        shot("mistakes")
        if (has("mistakes_menu")) {
            click("mistakes_menu")
            click("clear_list")
            if (!waitTag("confirm_clear")) problem("clearing mistakes did not ask first")
            shot("mistakes_clear_confirm")
            back()
            if (!has("mistakes_list")) problem("mistakes cleared without confirming")
        }
        open("progress")
        shot("progress")

        // settings in light, dark, pure black
        click("tab_settings")
        settle()
        shot("settings_light")
        click("theme_2")
        settle()
        shot("settings_dark")
        click("pure_black")
        settle()
        shot("settings_black")
        click("tab_home")
        settle()
        shot("words_black")
        click("tab_practice")
        settle()
        shot("practice_black")
        click("tab_progress")
        settle()
        shot("progress_black")
        click("tab_settings")
        settle()
        click("pure_black")
        click("theme_1")
        settle()
        click("daily_goal")
        settle()
        shot("goal_dialog")
        click("goal_ok")
        settle()

        // about → 5 taps on the version → hidden diagnostics
        click("open_about")
        settle()
        shot("about")
        repeat(5) { click("about_version") }
        settle()
        if (waitTag("diag_export")) shot("diagnostics")
        back()
        back()

        // delete with Undo from the word page
        open("home")
        scrollTo("word_$fair")
        click("word_$fair")
        settle()
        click("word_menu")
        click("delete_word")
        Thread.sleep(300)
        shot("deleted_snackbar")
        runCatching { compose.onNodeWithText(app.getString(R.string.undo)).performClick() }.onFailure { problem("no Undo on the snackbar") }
        settle()
        if (runBlocking { app.repo.findByText("Fair") } == null) problem("Undo did not restore the word")

        // large fonts: every tab at 1.4 and 2.0, and the VIS8 selected/unselected shots of the longest label
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f")
            scenario.recreate()
            settle()
            listOf("home", "practice", "progress", "settings", "about").forEach { r ->
                open(r)
                shot("font${f}_$r")
            }
            open("settings")
            click("theme_0")
            settle()
            shot("font${f}_segment_longest_selected")
            click("theme_1")
            settle()
            shot("font${f}_segment_longest_unselected")
        }
        shell("settings put system font_scale 1.0")
        open("about")
        shot("about_deeplink")
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
