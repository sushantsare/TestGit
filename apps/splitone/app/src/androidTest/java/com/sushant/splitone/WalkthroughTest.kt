package com.sushant.splitone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.splitone.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Clicks through EVERY screen like a user (standing rule: every page is tested) and saves screenshots to
 * Pictures/AppShots: fresh install (intro + guide), Home (empty and with splits), Split detail (tick, untick + Undo),
 * the target sheet, Split setup states, Settings dialogs in light, dark and pure black, About → 5 taps →
 * Diagnostics, and font scale 1.4 / 2.0 with the VIS8 selected-state shots. The real cutting is in SplitE2ETest.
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
        // fresh install state: setup not done, light theme, no splits
        runBlocking { app.settings.setSetupDone(false); app.settings.setTheme(ThemeMode.LIGHT); app.settings.setPureBlack(false); app.db.clearAllTables() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (has("intro")) shot("intro") // CI disables animations, so the intro is skipped there
        waitTag("step_count", 10_000); shot("guide_1")
        click("setup_next"); settle(); shot("guide_2")
        click("setup_next"); settle(); shot("guide_3_notifications")
        if (has("setup_not_now")) click("setup_not_now") else click("setup_allow")
        settle()

        // home (empty)
        waitTag("empty_first_time"); shot("home_empty")

        // home with splits: up next, splitting, all posted
        runBlocking { Sample.seed(app, 3) }
        settle(); waitTag("up_next"); shot("home_with_splits")
        val id = runBlocking { app.db.splits().all().first { it.total == 6 }.split.id }

        // split detail: tick part 4, untick it again with Undo
        // opened by route so phone and tablet (where tapping Up next only selects it) walk the same way
        open("split/$id"); waitTag("post_next"); shot("detail")
        click("tick_4"); settle(); shot("detail_ticked")
        if (runBlocking { app.db.splits().get(id)!!.posted } != 4) problem("tick did not mark part 4")
        click("tick_4"); Thread.sleep(300); shot("detail_unticked_snackbar")
        runCatching { compose.onNodeWithText(app.getString(R.string.undo)).performClick() }.onFailure { problem("no Undo on the snackbar") }
        settle()
        if (runBlocking { app.db.splits().get(id)!!.posted } != 4) problem("Undo did not restore part 4")
        click("detail_menu"); settle(); shot("detail_menu")
        click("menu_target"); settle(); waitTag("target_sheet"); shot("target_sheet")
        back()
        click("part_5"); settle(); waitTag("player"); shot("preview_missing_file")
        back(); back()

        // splitting screen of the 34-part split (sample, no real work)
        val splitting = runBlocking { app.db.splits().all().first { it.total == 34 }.split.id }
        open("splitting/$splitting"); waitTag("ring"); shot("splitting")
        back()

        // settings in light, dark, pure black + their dialogs
        open("settings"); shot("settings_light")
        click("set_length"); settle(); shot("settings_length_dialog"); click("length_2"); settle()
        click("set_reminder"); settle(); shot("settings_reminder_dialog"); click("reminder_2"); settle()
        click("set_target"); settle(); waitTag("target_sheet"); shot("settings_target_sheet"); back()
        click("theme_2"); settle(); shot("settings_dark")
        click("pure_black"); settle(); shot("settings_black")
        open("home"); shot("home_black")
        open("split/$id"); shot("detail_black")
        open("settings"); click("pure_black"); click("theme_1"); settle()
        click("delete_all"); settle(); shot("delete_all_confirm"); back()

        // about → 5 taps on the version → hidden diagnostics
        click("open_about"); settle(); shot("about")
        repeat(5) { click("about_version") }
        settle()
        if (waitTag("diag_export")) shot("diagnostics")
        back(); back()

        // large fonts: main screens at 1.4 and 2.0 (opened by route: the font change recreates the activity),
        // and the VIS8 selected/unselected shots of the longest label
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f")
            scenario.recreate(); settle()
            listOf("home", "split/$id", "settings", "about").forEach { r -> open(r); shot("font${f}_${r.replace('/', '_')}") }
            open("settings"); click("theme_0"); settle(); shot("font${f}_segment_longest_selected")
            click("theme_1"); settle(); shot("font${f}_segment_longest_unselected")
        }
        shell("settings put system font_scale 1.0")
        open("about"); shot("about_deeplink")
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
