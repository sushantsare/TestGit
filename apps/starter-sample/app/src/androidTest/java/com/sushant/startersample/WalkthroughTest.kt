package com.sushant.startersample

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.startersample.data.ThemeMode
import kotlinx.coroutines.flow.first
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
    private fun problem(what: String) { problems += what; log("PROBLEM $what"); shot("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40)) }
    private fun waitTag(tag: String, ms: Long = 8_000): Boolean =
        runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess.also { if (!it) problem("missing $tag") }
    private fun click(tag: String) {
        if (!waitTag(tag)) return
        runCatching { compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }
            .onFailure { problem("click $tag: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }
    private fun settle() { compose.waitForIdle(); Thread.sleep(900); compose.waitForIdle() }
    private fun back() { inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK); settle() }
    private fun shell(cmd: String) { inst.uiAutomation.executeShellCommand(cmd).close(); Thread.sleep(600) }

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
        // fresh install state: setup not done, light theme, no items
        runBlocking { app.settings.setSetupDone(false); app.settings.setTheme(ThemeMode.LIGHT); app.settings.setPureBlack(false); app.db.clearAllTables() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (has("intro")) shot("intro") // CI disables animations, so the intro is skipped there
        waitTag("step_count", 10_000); shot("setup_1_welcome")
        click("setup_next"); settle(); shot("setup_2_look")
        click("setup_theme_2"); settle(); shot("setup_2_look_dark")
        click("setup_black"); settle(); shot("setup_2_look_black")
        click("setup_theme_1"); settle()
        click("setup_next"); settle(); shot("setup_3_done")
        click("setup_next"); settle()

        // home (empty) → add first item from the empty state
        waitTag("empty_first_time"); shot("home_empty")
        click("empty_action"); settle(); shot("items_add_dialog")
        click("save"); settle(); shot("items_add_error") // Save always enabled: shows the error, saves nothing
        compose.onNodeWithTag("field_title").performTextInput("Milk and bread"); click("save"); settle()
        waitTag("items_list"); shot("items_one")
        click("fab_add"); settle(); compose.onNodeWithTag("field_title").performTextInput("दवाई लेनी है"); click("save"); settle()
        shot("items_two")
        // reversible single delete: instant + Undo snackbar (no dialog)
        val newest = runBlocking { app.db.items().observeAll().first().first() }
        click("delete_${newest.id}"); Thread.sleep(300); shot("items_deleted_snackbar")
        runCatching { compose.onNodeWithText(app.getString(R.string.undo)).performClick() }.onFailure { problem("no Undo on the snackbar") }
        settle()
        if (runBlocking { app.db.items().count() } != 2) problem("Undo did not restore the item")
        click("tab_home"); settle(); waitTag("home_count"); shot("home_with_items")

        // settings in light, dark, pure black
        click("tab_settings"); settle(); shot("settings_light")
        click("theme_2"); settle(); shot("settings_dark")
        click("pure_black"); settle(); shot("settings_black")
        click("tab_home"); settle(); shot("home_black")
        click("tab_items"); settle(); shot("items_black")
        click("tab_settings"); settle(); click("pure_black"); click("theme_1"); settle()

        // about → 5 taps on the version → hidden diagnostics
        click("open_about"); settle(); shot("about")
        repeat(5) { click("about_version") }
        settle()
        if (waitTag("diag_export")) shot("diagnostics")
        back(); back()

        // large fonts: every screen at 1.4 and 2.0 (opened by route: the font change recreates the activity),
        // and the VIS8 selected/unselected shots of the longest label
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f")
            scenario.recreate(); settle()
            listOf("home", "items", "settings", "about").forEach { r -> open(r); shot("font${f}_$r") }
            open("settings"); click("theme_0"); settle(); shot("font${f}_segment_longest_selected")
            click("theme_1"); settle(); shot("font${f}_segment_longest_unselected")
        }
        shell("settings put system font_scale 1.0")
        open("about"); shot("about_deeplink")
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
