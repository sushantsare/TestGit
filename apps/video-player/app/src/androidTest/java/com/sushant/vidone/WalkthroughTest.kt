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
 * Pictures/AppShots: fresh install (intro + 5-step guide), the three home views, a folder, every menu, the round play button
 * (size, hiding with the scroll, its switch), the player in both layouts (tools, bookmarks, lock, seek line that
 * never grows, closing by itself at the end), Network, Private, every Settings page in light / dark / pure black, About → 5 taps → Diagnostics,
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
    private fun waitTag(tag: String, ms: Long = 8_000): Boolean {
        if (runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess) return true
        // "Pixel Launcher isn't responding" on a slow emulator covers the app: close that box and look again
        if (dismissSystemBox() && runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess) return true
        problem("missing $tag"); return false
    }
    private fun dismissSystemBox(): Boolean = inst.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText("Wait").orEmpty().any { n ->
        generateSequence(n) { it.parent }.firstOrNull { it.isClickable }?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) == true
    }.also { if (it) Thread.sleep(800) }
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

    private fun fabShown() = runCatching {
        val n = compose.onAllNodesWithTag("resume_fab", useUnmergedTree = true).fetchSemanticsNodes()
        n.isNotEmpty() && n.first().boundsInRoot.let { it.width > 10f && it.height > 10f && it.top < app.resources.displayMetrics.heightPixels }
    }.getOrDefault(false)

    /** Extra rows for the scroll check (database entries only, no files). */
    private fun seedRows(n: Int) {
        runBlocking {
            app.repo.keepSeeded = true
            app.db.dao().putVideos(List(n) { i ->
                val f = "${com.sushant.vidone.data.SEED_ROOT}Rows"; val name = "Clip %02d.mp4".format(i + 1)
                com.sushant.vidone.data.VideoEntity(path = "$f/$name", uri = "file://$f/$name", folder = f, title = name.removeSuffix(".mp4"), fileName = name,
                    durationMs = 60_000L, size = 5_000_000L, width = 1280, height = 720, dateAdded = 1_700_000_000_000L - i, mediaId = -10L - i)
            })
        }
        Thread.sleep(800)
    }
    private fun clearRows() = runBlocking {
        app.repo.keepSeeded = false
        app.db.dao().deleteVideos(app.db.dao().allVideos().map { it.path }.filter { it.startsWith(com.sushant.vidone.data.SEED_ROOT) })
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
        // the format and USB tests before this one already gave file access: then the step only has Next
        click(if (has("setup_skip_files")) "setup_skip_files" else "setup_next"); settle(); shot("setup_3_layout")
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
        if (!has("page_total")) problem("no count line on the home screen")
        // no tabs any more: no bottom bar, no rail; the name on the left, Search and Settings on the right
        if (has("rail") || has("nav:home") || has("nav:settings")) problem("a tab bar is back")
        listOf("app_title", "open_search", "open_settings").forEach { if (!has(it)) problem("home top bar misses $it") }
        click("open_settings"); settle(); if (!has("theme_0")) problem("gear did not open Settings"); back()
        click("open_search"); settle(); shot("search_open"); inst.uiAutomation.executeShellCommand("input keyevent KEYCODE_ESCAPE").close(); Thread.sleep(600); back()
        if (!has("libtab_0")) { open("home") }
        if (has("folder:Hidden Clips")) problem(".nomedia folder is listed")

        // library tabs and sort sheet
        click("libtab_1"); settle(); shot("library_all_videos")
        click("libtab_2"); settle(); shot("library_recent_empty")
        click("libtab_0"); settle()
        click("sort"); settle(); shot("sort_sheet"); back()

        // folder menu from the home screen (hold a folder)
        runCatching { compose.onNodeWithTag("folder:STET English Lectures", useUnmergedTree = true).performTouchInput { longClick() } }
        settle(); shot("home_folder_menu")
        listOf("menu:playall", "menu:hidefolder").forEach { if (!has(it)) problem("folder menu misses $it") }
        listOf("menu:course", "menu:grid").forEach { if (has(it)) problem("folder menu still has $it") }
        back()

        // folder → video menu
        click("folder:STET English Lectures"); settle(); shot("folder")
        if (!has("page_total")) problem("no count and size under the folder name")
        // tablets open the folder in the right-hand pane of Library (no separate folder screen, no folder menu)
        val twoPane = runCatching { compose.waitUntil(3_000) { has("folderMenu") } }.isFailure
        if (!twoPane) { click("folderMenu"); settle(); shot("folder_menu"); back() }
        waitTag("video:Lecture 1 - Intro.mp4")
        runCatching { compose.onNodeWithTag("video:Lecture 1 - Intro.mp4", useUnmergedTree = true).performTouchInput { longClick() } }
        settle(); shot("selection_mode"); back()
        click("videoMenu:Lecture 1 - Intro.mp4"); settle(); shot("video_menu")
        listOf("menu:play", "menu:share", "menu:watched", "menu:rename", "menu:move", "menu:hide", "menu:details", "menu:delete").forEach { if (!has(it)) problem("video menu misses $it") }
        if (has("menu:playlist")) problem("video menu still offers playlists")
        click("menu:details"); settle(); Thread.sleep(1_500); shot("video_details"); back()

        // player, clean layout: tools, bookmark (dot on the seek line), lock
        click("video:Lecture 1 - Intro.mp4"); Thread.sleep(2_500); compose.waitForIdle()
        if (!has("playPause")) click("playerSurface")
        click("playPause"); settle(); shot("player_clean_paused") // paused, so the short clip doesn't end mid-test
        listOf("p:tools", "p:bookmarkAdd", "p:prev", "p:next", "p:lock", "p:aspect", "p:rotate", "p:pip").forEach { if (!has(it)) problem("player misses $it") }
        // corners: Tools far right of the bookmark; the lock bottom left; screen size, rotation, PiP bottom right
        runCatching {
            fun box(t: String) = compose.onAllNodesWithTag(t, useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
            val w = app.resources.displayMetrics.widthPixels
            if (box("p:tools").left < box("p:bookmarkAdd").right - 1) problem("Tools is not right of the bookmark")
            if (box("p:lock").left > w / 4f) problem("lock is not bottom left")
            if (box("p:pip").right < w * 0.75f) problem("PiP is not bottom right")
            if (box("playPause").top < box("seekbar").top) problem("play is not under the seek line")
            // the seek line's dot stays the same size while it is dragged
            val before = box("seek_dot")
            compose.onNodeWithTag("seekbar", useUnmergedTree = true).performTouchInput { down(centerLeft + androidx.compose.ui.geometry.Offset(40f, 0f)); moveBy(androidx.compose.ui.geometry.Offset(120f, 0f)) }
            compose.waitForIdle(); val during = box("seek_dot"); shot("player_seek_drag")
            if (kotlin.math.abs(during.width - before.width) > 1f || kotlin.math.abs(during.height - before.height) > 1f) problem("seek dot grew on touch: $before → $during")
            if (kotlin.math.abs(during.top - before.top) > 1f) problem("seek line moved up or down on touch: $before → $during")
            compose.onNodeWithTag("seekbar", useUnmergedTree = true).performTouchInput { up() }
            settle(); if (!has("playPause")) click("playerSurface")
        }.onFailure { problem("player corner check: ${it.message?.take(60)}") }
        if (has("p:more")) problem("Clean layout shows the ⋮ as well as Tools (same panel twice)")
        click("p:tools"); settle(); shot("player_tools")
        listOf("tool:subs", "tool:speed").forEach { if (!has(it)) problem("Tools misses $it") }
        if (has("tool:kidsLock")) problem("Kids lock is back in Tools")
        click("tool:subs"); settle(); shot("player_subs_panel"); back()
        if (!has("p:tools")) click("playerSurface")
        click("p:tools"); settle(); click("tool:speed"); settle(); shot("player_speed_panel"); back()
        if (!has("p:tools")) click("playerSurface")
        click("p:tools"); settle(); click("tool:bookmark"); settle(); shot("player_bookmarks")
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
        // lock: every control goes, the padlock stays and opens it again
        if (!has("p:lock")) click("playerSurface")
        click("p:lock"); settle(); shot("player_locked")
        tap(0.5f, 0.5f); settle(); if (has("p:tools")) problem("controls show while locked")
        if (!has("unlock")) tap(0.5f, 0.5f)
        runCatching { compose.onNodeWithTag("unlock", useUnmergedTree = true).performTouchInput { longClick() } }.onFailure { problem("no padlock while locked") }
        settle(); if (!has("playPause")) click("playerSurface")
        // the phone's Back: first press shows the pill and stays in the player, the second press leaves
        click("playPause"); settle() // playing again: Back while playing must not freeze
        back()
        if (!has("exit_pill")) problem("first Back did not show 'Press back again to exit'") else shot("player_exit_pill")
        if (!has("playPause") && !has("playerSurface")) problem("first Back left the player")
        back(); Thread.sleep(1_500); settle()
        if (has("playerSurface")) problem("second Back did not leave the player")
        if (app.engine.ui.value.isPlaying) problem("video still playing after leaving the player (background play off)")
        if (!has("video:Lecture 2 - AC3 audio.mkv")) { open("home"); click("folder:STET English Lectures") }

        // player, MX-style layout (play/pause in the bottom row) and the MKV with AC3 audio (FFmpeg)
        runBlocking { app.prefs.set { it.copy(playerLayout = PlayerLayout.EVERYTHING) } }
        click("video:Lecture 2 - AC3 audio.mkv"); Thread.sleep(3_000); compose.waitForIdle()
        if (!has("playPause")) click("playerSurface")
        shot("player_mx_ac3"); click("playPause"); settle()
        if (has("errorText")) problem("AC3 video failed to play")
        click("p:more"); settle(); shot("player_mx_tools")
        back(); back(); back(); settle() // close panel, then Back twice (pill)
        runBlocking { app.prefs.set { it.copy(playerLayout = PlayerLayout.CLEAN) } }

        // home with history: the round play button is the one way to resume
        open("home"); settle(); shot("home_play_button")
        if (!has("resume_fab")) problem("no floating play button after playing")
        if (has("continue")) problem("a Continue-watching row is back")
        runCatching {
            val b = compose.onNodeWithTag("resume_fab", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot; val d = app.resources.displayMetrics.density
            if (kotlin.math.abs(b.width / d - 64f) > 1.5f || kotlin.math.abs(b.height / d - 64f) > 1.5f) problem("play button is ${b.width / d} × ${b.height / d} dp, not 64")
        }
        click("libtab_1"); settle(); shot("home_all_videos_after_play")
        click("libtab_2"); settle(); shot("home_recent")
        click("libtab_0"); settle(); click("folder:STET English Lectures"); settle(); shot("folder_after_play"); back()

        // it hides going down the list and returns going up (40 more videos make the list long enough)
        seedRows(60); open("home"); click("libtab_1"); settle()
        val list = "video:Clip 01.mp4"
        waitTag(list)
        shell("input swipe 500 1500 500 700 250"); settle(); shot("scrolled_down")
        if (fabShown()) problem("play button did not hide going down")
        shell("input swipe 500 900 500 1200 250"); settle(); shot("scrolled_up_a_little")
        if (!fabShown()) problem("play button did not return going up")
        click("libtab_0"); settle(); clearRows()

        // its switch in Settings
        open("settings"); click("floating_play"); settle(); open("home"); settle()
        if (has("resume_fab")) problem("play button still there with its switch off")
        open("settings"); click("floating_play"); settle(); open("home"); settle()
        if (!has("resume_fab")) problem("play button did not come back with its switch on")

        // a video that ends with nothing after it closes the player: home again, no Replay / Go back page
        click("folder:STET English Lectures"); settle(); click("video:Lecture 2 - AC3 audio.mkv"); Thread.sleep(2_000)
        inst.runOnMainSync { if (app.engine.hasNext()) app.engine.next() } // the two were added in the same second: either can be last
        runCatching { compose.waitUntil(10_000) { app.engine.ui.value.let { it.isPlaying && it.durationMs > 0 } } }
        inst.runOnMainSync { app.engine.seekTo((app.engine.ui.value.durationMs - 1_500).coerceAtLeast(0)); if (!app.engine.ui.value.isPlaying) app.engine.playPause() }
        runCatching { compose.waitUntil(12_000) { !has("playerSurface") } }.onFailure { problem("player did not close at the end of the last video") }
        settle(); shot("after_last_video_ended")

        // Library has no way into the Private folder (Settings only)
        open("home"); if (has("private")) problem("Private folder reachable from Library")
        // the other pages
        listOf("network", "search", "private").forEach { r ->
            open(r); shot("page_$r")
            if (r == "search") inst.uiAutomation.executeShellCommand("input keyevent KEYCODE_ESCAPE").close() // keyboard first
            back()
            open("home")
        }

        // pages reached by tapping: Network from Settings, then Add a computer
        open("settings"); click("open_network"); settle(); if (!has("addComputer")) problem("Settings → Network did not open"); back()
        open("network"); click("addComputer"); settle(); shot("page_add_computer"); back(); open("home")
        if (has("customizeTabs")) problem("Customize tabs is back")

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
