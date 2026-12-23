package com.sushant.vidone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.vidone.data.PlayerLayout
import com.sushant.vidone.data.ThemeMode
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Clicks through EVERY page like a user (standing rule: every page is tested) and saves screenshots to
 * Pictures/AppShots: fresh install (intro + 5-step guide), every Library tab, a course folder, the video menu,
 * the player in both layouts (tools, bookmarks with the seek-bar dot, kids lock unlocked by the four corners),
 * Network, Playlists, Private, every Settings page in light / dark / pure black, About → 5 taps → Diagnostics,
 * and font scale 1.4 / 2.0 with the VIS8 selected-state shots. Soft checks: one run shows every problem.
 */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<VpApp>()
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
    private fun tap(xFrac: Float, yFrac: Float) {
        val dm = app.resources.displayMetrics
        shell("input tap ${(dm.widthPixels * xFrac).toInt()} ${(dm.heightPixels * yFrac).toInt()}")
    }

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
        val opened = runCatching {
            scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        }.isSuccess
        // a back press on a top-level page can close the app (two-pane tablets): start it again on that page
        if (!opened) scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        settle()
    }

    /** Test videos from the test APK's assets: a course folder, plus one folder hidden by .nomedia. */
    private fun seedVideos() {
        val root = Environment.getExternalStorageDirectory()
        val course = File(root, "Movies/STET English Lectures").apply { mkdirs() }
        val hidden = File(root, "Movies/Hidden Clips").apply { mkdirs() }
        val assets = inst.context.assets
        listOf("Lecture 1 - Intro.mp4", "Lecture 2 - AC3 audio.mkv", "Lecture 1 - Intro.srt").forEach { n ->
            assets.open(n).use { i -> File(course, n).outputStream().use { i.copyTo(it) } }
        }
        assets.open("Lecture 1 - Intro.mp4").use { i -> File(hidden, "secret.mp4").outputStream().use { i.copyTo(it) } }
        File(hidden, ".nomedia").writeText("")
        val files = (course.listFiles().orEmpty().toList() + hidden.listFiles().orEmpty().toList()).map { it.absolutePath }.toTypedArray()
        val done = java.util.concurrent.CountDownLatch(files.size)
        android.media.MediaScannerConnection.scanFile(app, files, null) { _, _ -> done.countDown() }
        done.await(20, java.util.concurrent.TimeUnit.SECONDS)
    }

    @After fun restoreFont() { shell("settings put system font_scale 1.0") }

    @Test fun walkEveryScreen() {
        val pkg = app.packageName
        // fresh install: setup not done, light theme, empty database (all-files access is never revoked here:
        // revoking it kills the app process, which would end the test)
        runBlocking {
            app.prefs.set { it.copy(setupDone = false, theme = ThemeMode.LIGHT, pureBlack = false, playerLayout = PlayerLayout.CLEAN) }
            app.db.clearAllTables()
        }
        shell("settings put secure immersive_mode_confirmations confirmed") // the system's one-time full-screen hint would cover the player
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (has("intro")) shot("intro") // CI disables animations, so the intro is skipped there
        waitTag("step_count", 10_000); shot("setup_1_welcome")
        click("setup_next"); settle(); shot("setup_2_files")
        click("setup_skip_files"); settle(); shot("setup_3_layout")
        click("setup_layout_EVERYTHING"); settle(); shot("setup_3_layout_mx")
        click("setup_layout_CLEAN"); settle()
        click("setup_next"); settle(); shot("setup_4_look")
        click("setup_theme_2"); settle(); shot("setup_4_look_dark")
        click("setup_black"); settle(); shot("setup_4_look_black")
        click("setup_black"); click("setup_theme_1"); settle()
        click("setup_next"); settle(); shot("setup_5_done")
        click("setup_next"); settle()
        if (!runBlocking { app.prefs.settings.first().setupDone }) problem("setup not saved as done")

        // Library without file access: the Allow card
        if (has("empty_action")) shot("library_no_access")

        // grant all-files access the way Settings would, then seed and rescan
        shell("appops set $pkg MANAGE_EXTERNAL_STORAGE allow")
        seedVideos()
        scenario.recreate(); settle()
        app.repo.rescan()
        runCatching { compose.waitUntil(20_000) { has("folder:STET English Lectures") } }.onFailure { problem("course folder not found by the scan") }
        shot("library_folders")
        // the count line under the tab buttons, and a real gap between the search box and the tab buttons
        if (!has("page_total")) problem("no count line on Library")
        // Settings: the gear on phones, the last rail item on wide windows (never both, never in the bottom bar)
        if (has("rail")) {
            if (!has("nav:settings")) problem("no Settings at the bottom of the rail")
            if (has("open_settings")) problem("gear shown as well as the rail's Settings")
        } else {
            if (!has("open_settings")) problem("no gear on Library")
            if (has("nav:settings")) problem("Settings in the bottom bar")
            click("open_settings"); settle(); if (!has("pure_black") && !has("theme_0")) problem("gear did not open Settings"); back()
        }
        runCatching {
            val search = compose.onNodeWithTag("open_search", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val tabs = compose.onNodeWithTag("libtab_0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val gapDp = (tabs.top - search.bottom) / app.resources.displayMetrics.density
            if (gapDp < 8f) problem("search box and tab buttons only ${gapDp.toInt()} dp apart")
        }
        if (has("folder:Hidden Clips")) problem(".nomedia folder is listed")

        // library tabs and sort sheet
        click("libtab_1"); settle(); shot("library_all_videos")
        click("libtab_2"); settle(); shot("library_recent_empty")
        click("libtab_0"); settle()
        click("sort"); settle(); shot("sort_sheet"); back()

        // folder (course) → video menu
        click("folder:STET English Lectures"); settle(); shot("folder")
        if (!has("page_total")) problem("no count and size under the folder name")
        // tablets open the folder in the right-hand pane of Library (no separate folder screen, no folder menu)
        val twoPane = runCatching { compose.waitUntil(3_000) { has("folderMenu") } }.isFailure
        if (!twoPane) { click("folderMenu"); settle(); shot("folder_menu"); back() }
        waitTag("video:Lecture 1 - Intro.mp4")
        runCatching { compose.onNodeWithTag("video:Lecture 1 - Intro.mp4", useUnmergedTree = true).performTouchInput { longClick() } }
        settle(); shot(if (twoPane) "video_menu_pane" else "selection_mode"); back()

        // player, clean layout: tools, bookmark (dot on the seek bar), kids lock
        click("video:Lecture 1 - Intro.mp4"); Thread.sleep(2_500); compose.waitForIdle()
        if (!has("playPause")) click("playerSurface")
        click("playPause"); settle(); shot("player_clean_paused") // paused, so the short clip doesn't end mid-test
        if (has("p:more")) problem("Clean layout shows the ⋮ as well as Tools (same panel twice)")
        click("p:tools"); settle(); shot("player_tools")
        click("tool:bookmark"); settle(); shot("player_bookmarks")
        // Clean layout: "Add bookmark" lives in the top bar only (never twice), so the panel has no Add button
        if (has("addBookmark")) problem("Bookmarks panel repeats the top bar's Add bookmark")
        back(); if (!has("p:bookmarkAdd")) click("playerSurface")
        click("p:bookmarkAdd"); settle()
        runCatching { compose.onNodeWithTag("bookmarkNote").performTextInput("Definition of a sonnet") }
        click("saveBookmark"); settle()
        if (!has("p:bookmarkAdd")) click("playerSurface")
        settle(); shot("player_bookmark_dot")
        val bm = runBlocking { app.db.dao().bookmarkCount() }
        if (bm < 1) {
            problem("bookmark not saved")
        } else if (compose.onAllNodesWithTag("seekbar", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) {
            problem("no seek bar")
        }
        // kids lock: locks every touch; four corners clockwise unlock it
        click("p:tools"); settle(); click("tool:kidsLock"); settle(); shot("kids_locked")
        tap(0.5f, 0.5f); settle(); if (!has("kids_lock")) problem("kids lock opened by a centre tap")
        tap(0.04f, 0.06f); tap(0.96f, 0.06f); tap(0.96f, 0.94f); tap(0.04f, 0.94f); settle()
        if (has("kids_lock")) problem("kids lock did not open with the four corners") else shot("kids_unlocked")
        // the phone's Back: first press shows the pill and stays in the player, the second press leaves
        click("playPause"); settle() // playing again: Back while playing must not freeze
        back()
        if (!has("exit_pill")) problem("first Back did not show 'Press back again to exit'") else shot("player_exit_pill")
        if (!has("playPause") && !has("playerSurface")) problem("first Back left the player")
        back(); Thread.sleep(1_500); settle()
        if (has("playerSurface")) problem("second Back did not leave the player")
        if (app.engine.ui.value.isPlaying) problem("video still playing after leaving the player (background play off)")
        if (!has("video:Lecture 2 - AC3 audio.mkv")) { click("libtab_0"); click("folder:STET English Lectures") }

        // player, MX-style layout (play/pause in the bottom row) and the MKV with AC3 audio (FFmpeg)
        runBlocking { app.prefs.set { it.copy(playerLayout = PlayerLayout.EVERYTHING) } }
        click("video:Lecture 2 - AC3 audio.mkv"); Thread.sleep(3_000); compose.waitForIdle()
        if (!has("playPause")) click("playerSurface")
        shot("player_mx_ac3"); click("playPause"); settle()
        if (has("errorText")) problem("AC3 video failed to play")
        click("p:more"); settle(); shot("player_mx_tools")
        back(); back(); back(); settle() // close panel, then Back twice (pill)
        runBlocking { app.prefs.set { it.copy(playerLayout = PlayerLayout.CLEAN) } }

        // library with history: the resume button is the one way to resume (no Continue-watching row)
        open("home"); settle(); shot("library_resume_fab")
        if (!has("resume_fab")) problem("no resume button on Library after playing")
        if (has("continue")) problem("a Continue-watching row is back on Library")
        click("libtab_1"); settle(); shot("library_all_after_play")
        click("libtab_2"); settle(); shot("library_recent")
        // course folders: Continue is on the page, so the resume button is not
        click("libtab_0"); settle(); click("folder:STET English Lectures"); settle()
        if (has("continueCourse") && has("resume_fab")) problem("course folder shows Continue and the resume button together")
        shot("course_folder_after_play"); back()

        // Library has no way into the Private folder (Settings only)
        open("home"); if (has("private")) problem("Private folder reachable from Library")
        // the other pages
        listOf("network", "playlists", "search", "private", "courses").forEach { r ->
            open(r); shot("page_$r")
            if (r == "search") inst.uiAutomation.executeShellCommand("input keyevent KEYCODE_ESCAPE").close() // keyboard first
            back()
            open("home")
        }

        // pages reached by tapping (not deep-linkable): Add a computer, Customize tabs
        open("network"); click("addComputer"); settle(); shot("page_add_computer"); back(); open("home")
        open("settings"); click("customizeTabs"); settle(); shot("page_customize_tabs"); back(); open("home")

        // settings and its sub-pages in light, dark, pure black
        open("settings"); shot("settings_light")
        listOf("open_gestures", "open_subs", "open_sound", "open_hidden").forEach { t -> click(t); settle(); shot("settings_$t"); back() }
        click("playerLayout"); settle(); shot("settings_layout_dialog"); back()
        click("theme_2"); settle(); shot("settings_dark")
        click("pure_black"); settle(); shot("settings_black")
        open("home"); shot("library_black")
        open("settings"); click("pure_black"); click("theme_1"); settle()

        // about → 5 taps on the version → hidden diagnostics
        click("open_about"); settle(); shot("about")
        repeat(5) { click("about_version") }
        settle()
        if (waitTag("diag_export")) shot("diagnostics")
        back(); back()

        // large fonts: pages at 1.4 and 2.0, and the VIS8 selected / unselected shots of the longest label
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f")
            scenario.recreate(); settle()
            listOf("home", "settings", "about", "network").forEach { r -> open(r); shot("font${f}_$r") }
            open("settings"); click("theme_0"); settle(); shot("font${f}_segment_longest_selected")
            click("theme_1"); settle(); shot("font${f}_segment_longest_unselected")
        }
        shell("settings put system font_scale 1.0")
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
