package com.sushant.pageone

import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.sushant.pageone.pdf.glyphs
import androidx.test.uiautomator.UiDevice
import com.sushant.pageone.ui.theme.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks through EVERY screen like a user (standing rule: every page is tested) with real PDFs on the emulator:
 * setup guide, Home, folder, search, reader (find, selection, pages/contents/bookmarks, reading options, night,
 * read aloud, annotate + save), menu, tools, Recent, Starred, Settings, About, hidden Diagnostics, duplicates,
 * password PDF, form PDF, opening from another app, dark and pure black. Screenshots go to Pictures/AppShots.
 */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val app get() = ApplicationProvider.getApplicationContext<PageOneApp>()
    private var shots = 0
    private var suffix = ""
    private val problems = mutableListOf<String>()

    private fun log(m: String) = Log.i("Walk", m)
    private fun problem(what: String) { problems += what; log("PROBLEM $what"); runCatching { shot("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40)) } }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun hasText(t: String) = compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    /** Polls (works even while an endless progress animation keeps the screen from ever being idle). */
    private fun poll(ms: Long, check: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            // waitUntil keeps the app's frames moving; if it gives up early (endless animation), keep polling
            if (runCatching { compose.waitUntil(400) { runCatching(check).getOrDefault(false) } }.isSuccess) return true
            if (runCatching(check).getOrDefault(false)) return true
            Thread.sleep(100)
        }
        return runCatching(check).getOrDefault(false)
    }
    private fun waitTag(tag: String, ms: Long = 10_000, soft: Boolean = false): Boolean =
        poll(ms) { has(tag) }.also { if (!it && !soft) problem("missing $tag") }
    private fun waitText(t: String, ms: Long = 10_000, soft: Boolean = false): Boolean =
        poll(ms) { hasText(t) }.also { if (!it && !soft) problem("missing text $t") }
    /** Back to Home without ever leaving the app (relaunches it if a back press did). */
    private fun toHome() {
        repeat(6) { if (runCatching { has("tab_home") }.getOrDefault(false)) return; back() }
        if (!runCatching { has("tab_home") }.getOrDefault(false)) {
            log("relaunching PageOne")
            app.startActivity(app.packageManager.getLaunchIntentForPackage(app.packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            poll(8_000) { has("tab_home") }
        }
    }
    private fun click(tag: String, soft: Boolean = false) {
        dismissSystemDialogs(); log("click $tag"); if (!waitTag(tag, soft = soft)) return
        runCatching { compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }
            .onFailure { if (!soft) problem("click $tag: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }
    private fun clickText(t: String) {
        log("clickText $t"); if (!waitText(t)) return
        runCatching { compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }
            .onFailure { problem("clickText $t: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }
    private fun type(tag: String, text: String) {
        if (!waitTag(tag)) return
        runCatching { compose.onNodeWithTag(tag).performTextClearance(); compose.onNodeWithTag(tag).performTextInput(text) }.onFailure { problem("type $tag") }
        compose.waitForIdle()
    }
    private fun back() { dismissSystemDialogs(); UiDevice.getInstance(inst).pressBack(); compose.waitForIdle(); Thread.sleep(600) }
    private fun dismissSystemDialogs() {
        runCatching {
            val d = UiDevice.getInstance(inst)
            val wait = d.findObject(By.text("Wait"))
            if (wait != null && d.findObject(By.textContains("isn't responding")) != null) { wait.click(); Thread.sleep(500) }
        }
    }
    private fun shell(cmd: String) = runCatching { inst.uiAutomation.executeShellCommand(cmd).close() }

    private fun shot(name: String) {
        Thread.sleep(900)
        compose.waitForIdle()
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        saveBitmap(name, bmp)
    }

    private fun saveBitmap(name: String, bmp: Bitmap) {
        shots++
        val file = "%02d_%s%s.png".format(shots, name, suffix)
        val cv = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
        }
        val r = app.contentResolver
        r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)?.let { uri -> r.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        log("shot $file")
    }

    /** Put the test PDFs on the phone the way they arrive from WhatsApp, Telegram and downloads. */
    private fun seed(): Map<String, Uri> {
        val assets = inst.context.assets
        val plan = listOf(
            "Lucent General English.pdf" to "Lucent Books",
            "STET 2025 Paper 2 English.pdf" to "Telegram",
            "STET 2025 Paper 2 English.pdf" to "WhatsApp Documents",
            "Admit Card - Sushant Kumar.pdf" to "WhatsApp Documents",
            "SBI Statement Oct 2026.pdf" to "",
            "British Drama Notes (scan).pdf" to "Notes",
            "TRE 3.0 English PYQ (with answers).pdf" to "Telegram",
        )
        val out = HashMap<String, Uri>()
        val r = app.contentResolver
        for ((name, folder) in plan) {
            val rel = Environment.DIRECTORY_DOWNLOADS + (if (folder.isEmpty()) "/" else "/$folder/")
            val existing = r.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?", arrayOf(name, rel), null)?.use { c ->
                if (c.moveToFirst()) Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, c.getLong(0).toString()) else null
            }
            if (existing != null) { out["$folder/$name"] = existing; continue }
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, rel); put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: continue
            r.openOutputStream(uri)?.use { o -> assets.open("pdfs/$name").use { it.copyTo(o) } }
            r.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            out["$folder/$name"] = uri
        }
        Thread.sleep(1500)
        log("seeded ${out.size} PDFs")
        return out
    }

    private fun openReaderFor(name: String) {
        // from Search: the quickest way to any PDF
        clickTab("home"); click("bar_search"); type("search_field", name.take(12))
        waitTag("pdf_row"); compose.onAllNodesWithTag("pdf_row", useUnmergedTree = true).onFirst().performClick(); compose.waitForIdle()
    }

    /** Show (true) or hide (false) the reader's toolbars by tapping the page. */
    private fun chrome(visible: Boolean) {
        repeat(2) {
            if (has("reader_find") == visible) return
            runCatching { compose.onNodeWithTag(if (has("pages")) "pages" else "pager").performTouchInput { click(Offset(width * 0.5f, height * 0.6f)) } }
            if (runCatching { compose.waitUntil(3_000) { has("reader_find") == visible } }.isSuccess) return
        }
        problem("reader toolbars did not ${if (visible) "show" else "hide"}")
    }

    private val pageMatcher = SemanticsMatcher("a page") { n ->
        (n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { null })?.matches(Regex("page_\\d+")) == true
    }
    private fun page() = compose.onAllNodes(pageMatcher, useUnmergedTree = true).onFirst()
    private fun waitPage(ms: Long = 10_000, soft: Boolean = false): Boolean =
        runCatching { compose.waitUntil(ms) { compose.onAllNodes(pageMatcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() } }.isSuccess
            .also { if (!it && !soft) problem("no page shown") }

    /** Reading options and Read aloud now live in the ⋮ menu. */
    private fun menu(item: String) { click("reader_menu"); waitTag("reader_menu_list"); click(item) }

    private fun systemBarsVisible(): Boolean? {
        var v: Boolean? = null
        inst.runOnMainSync {
            val act = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull()
            val ins = act?.window?.decorView?.let { androidx.core.view.ViewCompat.getRootWindowInsets(it) }
            v = ins?.isVisible(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        }
        return v
    }

    private fun clickTab(t: String) { repeat(3) { if (has("search_field")) back() }; if (has("tab_$t")) click("tab_$t") else { repeat(4) { if (!has("tab_$t")) back() }; click("tab_$t", soft = true) } }

    @Test
    fun walkEveryScreen() {
        shell("appops set ${app.packageName} MANAGE_EXTERNAL_STORAGE allow")
        // read aloud asks for notifications once; the system dialog would hide the app from the test
        shell("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        val seeded = seed()
        app.prefs.update { it.copy(setupDone = false, themeMode = ThemeMode.LIGHT, pureBlack = false, wallpaperColors = false) }
        val scenario = ActivityScenario.launch(MainActivity::class.java)

        // ---------- first launch: animation + setup guide
        waitTag("setup")
        Thread.sleep(1500); shot("setup_1_welcome")
        click("setup_next"); shot("setup_2_files")
        click("setup_next"); shot("setup_3_look")
        click("setup_next"); shot("setup_4_done")
        click("setup_next")

        // ---------- Home
        if (!waitTag("folder_row", 30_000)) problem("library scan found no folders")
        shot("home")
        compose.onNodeWithTag("home_list").performTouchInput { swipeUp() }; shot("home_scrolled")
        compose.onNodeWithTag("home_list").performTouchInput { swipeDown() }
        run {   // the sort arrow sits on the same line as Name / Date / Size
            val a = compose.onNodeWithTag("folder_sort_0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val b = compose.onNodeWithTag("folder_sort_dir", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            log("sort row: chip $a arrow $b")
            if (kotlin.math.abs(a.center.y - b.center.y) > 2f || kotlin.math.abs(a.height - b.height) > 2f) problem("sort arrow not in line")
        }
        click("folder_sort_1"); shot("home_sort_date"); click("folder_sort_0")
        // pull to refresh: the contained indicator comes down, checks, and goes back up
        // top bar: title beside Search | Settings; scrolling shrinks it, and dragging back opens it fully before refresh starts
        val barH = { compose.onNodeWithTag("top_bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.height }
        val restH = barH()
        compose.onNodeWithTag("home_list").performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.2f, durationMillis = 400) }
        Thread.sleep(600); shot("home_bar_collapsed")
        if (barH() >= restH - 4f) log("home list too short to collapse the bar")
        else {
            // a slow drag down, checked mid-gesture: the refresh indicator may only appear once the bar is fully open
            compose.onNodeWithTag("home_list").performTouchInput { down(Offset(width / 2f, height * 0.15f)) }
            var clash = false
            repeat(24) {
                compose.onNodeWithTag("home_list").performTouchInput { moveBy(Offset(0f, 18f)) }
                compose.waitForIdle()
                if (has("refresh_pulling") && barH() < restH - 4f) clash = true
            }
            shot("home_drag_back"); compose.onNodeWithTag("home_list").performTouchInput { up() }; Thread.sleep(2500)
            if (clash) problem("pull to refresh started before the title bar opened")
        }
        compose.onNodeWithTag("home_list").performTouchInput { swipeDown(startY = height * 0.1f, endY = height * 0.9f, durationMillis = 400) }; Thread.sleep(800)
        if (barH() < restH - 4f) problem("title bar did not open fully when scrolling back to the top")
        click("bar_search"); waitTag("search_field"); shot("home_search_open"); back(); repeat(2) { if (has("search_field")) back() }
        compose.onNodeWithTag("home_list").performTouchInput { swipe(Offset(width / 2f, 40f), Offset(width / 2f, height * 0.55f), 500) }
        Thread.sleep(250); shot("home_refreshing")
        Thread.sleep(2500)

        // ---------- + tools menu
        click("tools_fab"); Thread.sleep(600); shot("home_tools_menu")
        if ((0..3).any { !has("tool_$it") }) problem("+ menu items missing")
        click("tool_1"); waitTag("merge_go"); shot("tool_merge"); back()
        click("tools_fab"); click("tool_2"); waitTag("split_pick"); shot("tool_split"); back()
        click("tools_fab"); click("tool_3"); waitTag("compress_pick"); shot("tool_compress"); back()
        // Scan to PDF: Google's scanner should open (or explain itself) — the app must not crash
        run {
            click("tools_fab"); click("tool_0"); Thread.sleep(6000)
            val dev = UiDevice.getInstance(inst)
            log("scan: foreground package = ${dev.currentPackageName}")
            val out = java.io.ByteArrayOutputStream(); dev.dumpWindowHierarchy(out)
            out.toString().lines().filter { "text=\"" in it && "text=\"\"" !in it }.take(12).forEach { log("scan ui: " + it.trim().take(140)) }
            shot("scan_opened")
            dev.pressBack(); Thread.sleep(1500)
            val crash = app.crashFile().takeIf { it.exists() }?.readText().orEmpty()
            if (crash.contains("Exception") || crash.contains("Error")) { log("scan crash log:\n" + crash.takeLast(3000)); problem("Scan to PDF crashed the app") }
            if (dev.currentPackageName != app.packageName) {
                app.startActivity(app.packageManager.getLaunchIntentForPackage(app.packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); Thread.sleep(2500)
            }
            toHome()
        }

        // ---------- folder
        clickText("Lucent Books"); waitTag("folder_list"); shot("folder")
        compose.onAllNodesWithTag("pdf_row", useUnmergedTree = true).onFirst().performTouchInput { longClick() }
        waitTag("selection_bar"); shot("folder_selected"); back()
        click("pdf_sort_0"); shot("folder_sort_name")

        // ---------- reader
        compose.onAllNodesWithTag("pdf_row", useUnmergedTree = true).onFirst().performClick()
        if (!waitPage(15_000)) problem("reader did not show page 1")
        Thread.sleep(1500); shot("reader")
        chrome(false); Thread.sleep(700)
        // the system's one-time "Viewing full screen" note
        runCatching { UiDevice.getInstance(inst).findObject(androidx.test.uiautomator.By.text("Got it"))?.click() }; Thread.sleep(500)
        shot("reader_fullscreen")
        if (systemBarsVisible() == true) problem("status bar still showing in full screen reading")
        if (has("page_pill")) problem("page pill shows while not scrolling")
        compose.onNodeWithTag("pages").performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.3f, durationMillis = 600) }
        if (!waitTag("page_pill", 3_000, soft = true)) problem("page pill did not show while scrolling") else shot("reader_scroll_pill")
        if (runCatching { compose.waitUntil(5_000) { !has("page_pill") } }.isFailure) problem("page pill did not fade after scrolling")
        chrome(true)
        if (systemBarsVisible() == false) problem("status bar not back with the controls")
        // ---------- zoom: pinch holds, double-tap steps 2x → 3.5x → fit, pinch is never a double-tap
        fun area() = compose.onNodeWithTag("reader_area")
        fun pw() = page().fetchSemanticsNode().size.width.toFloat()
        val w0 = pw()
        area().performTouchInput { pinch(center - Offset(80f, 0f), center - Offset(240f, 0f), center + Offset(80f, 0f), center + Offset(240f, 0f)) }
        Thread.sleep(2000); shot("reader_zoomed")
        val w1 = pw(); log("zoom: fit $w0 -> pinch $w1")
        if (w1 < w0 * 2f) problem("pinch zoom did not hold")
        // 2.0.2: double-tap goes back to 100 % (fit width) from any other zoom, and from 100 % to 250 %
        area().performTouchInput { doubleClick(center) }; Thread.sleep(900)
        val w2 = pw(); log("zoom: double-tap -> $w2")
        if (kotlin.math.abs(w2 - w0) > w0 * 0.05f) problem("double tap did not return to fit")
        area().performTouchInput { doubleClick(center) }; Thread.sleep(900); shot("reader_double_tap")
        val w3 = pw(); log("zoom: double-tap -> $w3")
        if (w3 < w0 * 2.2f || w3 > w0 * 2.8f) problem("double tap from fit did not zoom to 250 %")
        area().performTouchInput { doubleClick(center) }; Thread.sleep(900)
        val w4 = pw(); log("zoom: double-tap -> $w4")
        if (kotlin.math.abs(w4 - w0) > w0 * 0.05f) problem("second double tap did not return to fit")
        area().performTouchInput { doubleClick(center) }; Thread.sleep(900)
        area().performTouchInput { doubleClick(center) }; Thread.sleep(900)
        if (kotlin.math.abs(pw() - w0) > w0 * 0.05f) problem("zoom not back to fit")
        chrome(true)
        // find
        click("reader_find"); waitTag("find_field"); shot("reader_find_empty")
        // live search: no search key, matches appear shortly after typing stops; nothing is saved yet
        type("find_field", "tense")
        if (!waitText(" of ", 15_000, soft = true)) problem("live search showed no '1 of N' count")
        shot("reader_find")
        click("find_next"); shot("reader_find_next")
        click("find_options"); waitTag("find_whole"); shot("reader_find_options"); click("find_whole"); Thread.sleep(1500)
        if (has("find_whole")) problem("Aa menu stayed open after choosing an option")
        click("find_options"); waitTag("find_whole"); shot("reader_find_options_on")
        compose.onNodeWithTag("find_whole").assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "On"))
        back(); Thread.sleep(400)
        shot("reader_find_whole_on")
        click("find_options"); waitTag("find_whole"); click("find_whole"); Thread.sleep(800)
        click("find_all"); waitTag("results_list"); shot("reader_find_results")
        compose.onNodeWithTag("results_list").onChildren().onFirst().performClick(); Thread.sleep(800)   // opening a result saves "tense"
        // clear: this PDF's recent searches appear, lined up, and × removes one
        click("find_clear"); Thread.sleep(600)
        if (!waitTag("find_recent_0", 5_000, soft = true)) problem("recent searches did not show for this PDF")
        else {
            shot("reader_find_recent")
            val ic = compose.onNodeWithTag("find_recent_icon_0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val tx = compose.onNodeWithTag("find_recent_text_0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            if (kotlin.math.abs(ic.center.y - tx.center.y) > 2f) problem("recent search icon not in line with its text")
        }
        type("find_field", "zzqxw"); Thread.sleep(400)
        if (!waitText("No matches", 15_000, soft = true)) problem("no 'No matches' for a missing word") else shot("reader_find_none")
        click("find_clear"); Thread.sleep(400)
        if (has("find_recent_0")) { click("find_recent_remove_0"); Thread.sleep(600); if (has("find_recent_0")) problem("× did not remove the recent search") }
        click("find_close")
        // selection (long press on text)
        page().performTouchInput { longClick(Offset(width * 0.3f, height * 0.12f)) }
        if (waitTag("selection_popup", 5_000, soft = true)) { shot("reader_selection"); click("sel_highlight") } else log("no text selection on this API")
        // pages / contents / bookmarks
        click("tb_bookmark"); Thread.sleep(400)
        // removing a bookmark can be undone
        click("tb_bookmark"); if (!waitText("Bookmark removed", 4_000, soft = true)) problem("no 'Bookmark removed' message")
        else { clickText("Undo"); Thread.sleep(800); chrome(true); click("tb_bookmark")
            if (!waitText("Bookmark removed", 4_000, soft = true)) problem("Undo did not bring the bookmark back") else { clickText("Undo"); Thread.sleep(600) } }
        chrome(true); click("tb_pages"); waitTag("thumb_grid"); shot("sheet_pages")
        click("sheet_tab_1"); waitTag("toc", soft = true); shot("sheet_contents")
        click("sheet_tab_2"); shot("sheet_bookmarks"); back()
        // reading options
        menu("m_options"); waitTag("opt_reflow"); shot("sheet_options")
        compose.onNodeWithTag("opt_reflow").performTouchInput { swipeUp() }; waitTag("opt_fullscreen", soft = true); shot("sheet_options_more")
        click("opt_reflow"); back(); waitTag("reflow"); shot("reader_reflow")
        chrome(true); menu("m_options"); click("opt_reflow"); click("opt_crop"); back(); shot("reader_crop")
        chrome(true); menu("m_options"); click("opt_crop"); click("scroll_mode_1"); back(); waitTag("pager"); shot("reader_paged")
        chrome(true); menu("m_options"); click("scroll_mode_0"); back()
        chrome(true)
        // night
        click("tb_night"); shot("reader_night"); click("tb_night")
        // read aloud
        menu("m_read_aloud")
        if (waitTag("read_aloud", 8_000, soft = true)) { click("speak_rate_3"); shot("reader_read_aloud"); click("speak_close") } else log("no TTS engine on this emulator")
        chrome(true)
        // annotate + save as copy
        click("pen_fab"); waitTag("annotate_bar"); shot("annotate")
        if (has("tool_options")) problem("tool options open before a second tap")
        click("tool_highlight"); waitTag("tool_options"); shot("annotate_highlighter_options")
        click("color_2"); click("hl_style_1"); shot("annotate_underline_style"); click("hl_style_0")
        page().performTouchInput { swipe(Offset(width * 0.12f, height * 0.2f), Offset(width * 0.7f, height * 0.2f), 400) }
        Thread.sleep(400); if (has("tool_options")) problem("tool options did not step aside while drawing")
        click("tool_pen"); click("tool_pen"); waitTag("tool_size"); shot("annotate_pen_options")
        compose.onNodeWithTag("tool_size").performTouchInput { swipeRight() }
        page().performTouchInput { swipe(Offset(width * 0.2f, height * 0.5f), Offset(width * 0.8f, height * 0.55f), 400) }
        shot("annotate_drawn")
        click("tool_undo"); Thread.sleep(300); shot("annotate_undone"); click("tool_redo")
        click("annotate_done"); waitTag("save_copy"); shot("save_dialog")
        // 2.0.2: Save as copy opens the system folder picker; press its Save button
        click("save_copy")
        run {
            val dev = UiDevice.getInstance(inst)
            val saveSel = By.text(java.util.regex.Pattern.compile("(?i)save"))
            if (dev.wait(androidx.test.uiautomator.Until.hasObject(saveSel), 10_000) != true) problem("Save as copy did not open the folder picker") else {
                shot("save_copy_picker")
                // the picker redraws while loading; find the button again right before tapping it
                var tapped = false
                repeat(4) { if (!tapped) tapped = runCatching { dev.wait(androidx.test.uiautomator.Until.findObject(saveSel), 3_000)!!.click() }.isSuccess; if (!tapped) Thread.sleep(500) }
                if (!tapped) problem("couldn't press Save in the folder picker")
                // a same-named file may exist: accept the replace prompt if DocumentsUI shows one
                dev.wait(androidx.test.uiautomator.Until.findObject(By.text(java.util.regex.Pattern.compile("(?i)ok|replace"))), 2_000)?.click()
                var back = false; val until = System.currentTimeMillis() + 15_000
                while (!back && System.currentTimeMillis() < until) { Thread.sleep(300); back = runCatching { hasText("Saved as") }.getOrDefault(false) }
                if (!back) problem("saving a copy through the picker failed")
            }
        }
        Thread.sleep(1500); shot("after_save")
        // menu
        chrome(true); click("reader_menu"); waitTag("reader_menu_list"); shot("reader_menu")
        if (!has("m_options") || !has("m_read_aloud") || !has("m_merge") || !has("m_details")) problem("⋮ menu groups incomplete")
        if (has("m_save_phone")) problem("Save to phone shown for a PDF already on the phone")
        back()
        menu("m_details"); shot("details"); back()
        click("reader_menu"); click("m_star"); Thread.sleep(600)
        // unstarring can be undone
        chrome(true); click("reader_menu"); click("m_star")
        if (!waitText("Removed from Starred", 4_000, soft = true)) problem("no 'Removed from Starred' message")
        else { clickText("Undo"); Thread.sleep(800); chrome(true); click("reader_menu"); waitTag("reader_menu_list")
            if (!hasText("Remove star")) problem("Undo did not star the PDF again"); back() }
        back()

        // ---------- Continue reading strip: × hides it, Undo brings it back, a swipe clears the snackbar
        clickTab("home")
        if (waitTag("continue_card", 5_000, soft = true)) {
            shot("home_continue")
            if (has("continue_hide")) problem("× still on the Continue reading card")
            // Gmail-style: mid-swipe, past the point of no return (background filled, icon popped)
            compose.onNodeWithTag("continue_swipe").performTouchInput { down(Offset(width * 0.85f, height / 2f)); moveBy(Offset(-width * 0.25f, 0f)); moveBy(Offset(-width * 0.25f, 0f)) }
            shot("home_continue_swiping")
            compose.onNodeWithTag("continue_swipe").performTouchInput { moveBy(Offset(width * 0.45f, 0f)); up() }   // pulled back: springs back
            Thread.sleep(800); if (!has("continue_card")) problem("a pulled-back swipe still removed the card")
            // swipe away + Undo, twice: the card must come back and stay
            repeat(2) { n ->
                compose.onNodeWithTag("continue_swipe").performTouchInput { swipeLeft(startX = width * 0.9f, endX = width * 0.05f, durationMillis = 400) }
                if (!waitText("Removed from Continue reading", 4_000, soft = true)) problem("no snackbar after hiding Continue reading")
                clickText("Undo"); Thread.sleep(1500)
                if (!has("continue_card")) problem("Undo #${n + 1} did not bring Continue reading back")
            }
            compose.onNodeWithTag("continue_swipe").performTouchInput { swipeRight(startX = width * 0.1f, endX = width * 0.95f, durationMillis = 400) }
            if (!waitText("Removed from Continue reading", 4_000, soft = true)) problem("no snackbar after hiding Continue reading")
            shot("home_continue_hidden")
            if (has("continue_card")) problem("Continue reading still showing after ×")
            compose.onAllNodesWithTag("snackbar_swipe", useUnmergedTree = true).onFirst().performTouchInput { swipeRight() }
            Thread.sleep(800); if (hasText("Removed from Continue reading")) problem("snackbar did not swipe away")
        } else problem("no Continue reading strip after reading")

        // ---------- Recent / Starred
        clickTab("recent"); waitTag("recent_list"); shot("recent")
        // Recent: swipe a row away + Undo, twice
        repeat(2) { n ->
            val before = compose.onAllNodesWithTag("recent_swipe", useUnmergedTree = true).fetchSemanticsNodes().size
            compose.onAllNodesWithTag("recent_swipe", useUnmergedTree = true).onFirst().performTouchInput { swipeLeft(startX = width * 0.9f, endX = width * 0.05f, durationMillis = 400) }
            if (!waitText("Removed from Recent", 4_000, soft = true)) problem("no 'Removed from Recent' message")
            clickText("Undo"); Thread.sleep(1500)
            val after = compose.onAllNodesWithTag("recent_swipe", useUnmergedTree = true).fetchSemanticsNodes().size
            if (after != before) problem("Recent Undo #${n + 1}: $before rows before, $after after")
        }
        clickTab("starred"); waitTag("starred_list"); shot("starred")
        clickTab("home")

        // ---------- search
        // the search button grows into the search view (container transform), full screen once open
        run {   // freeze the clock a few frames in: the view must still be small and sitting at the search button
            val btn = compose.onNodeWithTag("bar_search", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            compose.mainClock.autoAdvance = false
            compose.onNodeWithTag("bar_search").performClick()
            compose.mainClock.advanceTimeBy(64)
            val shape = runCatching { compose.onNodeWithTag("search_reveal", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }.getOrNull()
            shot("search_opening")
            compose.mainClock.autoAdvance = true
            log("search opening: button $btn, view $shape")
            if (shape == null) problem("search view did not start opening")
        }
        waitTag("search_field"); Thread.sleep(600)
        run {
            val r = compose.onNodeWithTag("search_reveal", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val root = compose.onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot
            if (r.width < root.width * 0.95f || r.height < root.height * 0.9f) problem("search view not full screen once open: $r of $root")
        }
        type("search_field", "stet"); waitTag("search_results"); shot("search")
        compose.onNodeWithTag("search_field").performImeAction(); Thread.sleep(500)   // search key saves it
        click("search_filter_1"); shot("search_starred")
        run {   // the filter group keeps its widths when one is selected
            val w0 = compose.onNodeWithTag("search_filter_0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width
            val w1 = compose.onNodeWithTag("search_filter_1", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width
            if (kotlin.math.abs(w0 - w1) > 2f) problem("search filters change width when selected: $w0 vs $w1")
        }
        click("search_filter_0"); click("search_clear"); Thread.sleep(500)
        if (!waitTag("search_recent_0", 4_000, soft = true)) problem("recent searches missing after pressing search")
        else {
            shot("search_recent")
            val ic = compose.onNodeWithTag("search_recent_icon_0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val tx = compose.onNodeWithTag("search_recent_text_0", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            if (kotlin.math.abs(ic.center.y - tx.center.y) > 2f) problem("recent search icon not in line with its text")
        }
        click("search_filter_2"); type("search_field", "stet"); shot("search_this_week"); back(); repeat(2) { if (has("search_field")) back() }
        Thread.sleep(800); if (has("search_field")) problem("search did not close")

        // ---------- film the search transform frame by frame (animations on, test clock stepped), opening and closing
        runCatching {
            inst.uiAutomation.executeShellCommand("settings put global animator_duration_scale 1").close(); Thread.sleep(400)
            clickTab("home")
            compose.onAllNodesWithTag("folder_row", useUnmergedTree = true).onFirst().performClick(); waitTag("bar_search")
            Thread.sleep(800)
            val frames = ArrayList<Bitmap>()
            fun grab() { frames += compose.onRoot().captureToImage().asAndroidBitmap() }
            compose.mainClock.autoAdvance = false
            compose.onNodeWithTag("bar_search").performClick()
            repeat(9) { compose.mainClock.advanceTimeBy(48); grab() }
            compose.mainClock.advanceTimeBy(600)
            compose.onNodeWithTag("search_back").performClick()
            repeat(9) { compose.mainClock.advanceTimeBy(48); grab() }
            compose.mainClock.autoAdvance = true
            // one strip: top row opening, bottom row closing
            val w = frames[0].width / 3; val h = frames[0].height / 3
            val strip = Bitmap.createBitmap(w * 9 + 8 * 6, h * 2 + 6, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(strip); c.drawColor(android.graphics.Color.WHITE)
            frames.forEachIndexed { i, f -> c.drawBitmap(Bitmap.createScaledBitmap(f, w, h, true), ((i % 9) * (w + 6)).toFloat(), ((i / 9) * (h + 6)).toFloat(), null) }
            saveBitmap("search_transform_frames", strip)
            repeat(2) { if (has("search_field")) back() }
            if (has("folder_list")) back()
        }.onFailure { log("filmstrip skipped: ${it.message}") }
        inst.uiAutomation.executeShellCommand("settings put global animator_duration_scale 0").close()

        // ---------- password PDF
        openReaderFor("SBI Statement")
        if (waitTag("password_field", 15_000)) {
            shot("password"); type("password_field", "0000"); click("password_open"); Thread.sleep(1500)
            shot("password_wrong")
            type("password_field", "1234"); click("password_open")
            if (!waitPage(15_000)) problem("password PDF did not open") else shot("password_opened")
        }
        back()

        // ---------- form PDF
        openReaderFor("Admit Card")
        if (waitPage(15_000)) {
            Thread.sleep(800); shot("one_page_centred")
            val pb = page().fetchSemanticsNode().boundsInRoot; val ab = compose.onNodeWithTag("reader_area").fetchSemanticsNode().boundsInRoot
            log("one page: page $pb area $ab")
            if (kotlin.math.abs(pb.center.x - ab.center.x) > ab.width * 0.03f || kotlin.math.abs(pb.center.y - ab.center.y) > ab.height * 0.06f) problem("one-page PDF not centred")
            if (waitTag("field_name", 10_000, soft = true)) {
                compose.onAllNodesWithTag("field_name", useUnmergedTree = true).onFirst().performClick()
                compose.onAllNodesWithTag("field_name", useUnmergedTree = true).onFirst().performTextInput("Sushant Kumar")
                shot("form_filled")
            } else problem("form fields not shown")
        }
        back()                                   // closes the keyboard
        if (!has("save_discard")) back()         // asks to save the form entries
        if (waitTag("save_discard", 5_000, soft = true)) { shot("form_unsaved_prompt"); click("save_discard") } else problem("no unsaved-changes prompt")
        if (!has("tab_home")) back()

        // ---------- settings, about, diagnostics, duplicates
        clickTab("home"); click("open_settings"); waitTag("settings_list"); shot("settings")
        compose.onNodeWithTag("settings_list").performTouchInput { swipeUp() }; shot("settings_scrolled")
        click("set_duplicates"); shot("duplicates"); back()
        click("set_about"); waitTag("about_version"); shot("about")
        repeat(5) { compose.onNodeWithTag("about_version").performClick() }
        waitTag("diagnostics"); shot("diagnostics"); back(); back()
        click("set_theme"); shot("theme_dialog"); back()
        back()

        // ---------- open a PDF from another app (VIEW intent)
        seeded["Telegram/STET 2025 Paper 2 English.pdf"]?.let { uri ->
            app.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .setClass(app, MainActivity::class.java))
            if (!waitPage(15_000)) problem("PDF from another app did not open") else shot("opened_from_other_app")
            back()
        }

        // ---------- a PDF shared by another app that isn't on the phone yet: source hint + Save to phone
        run {
            val dir = java.io.File(app.cacheDir, "share").apply { mkdirs() }
            val f = java.io.File(dir, "DOC-20261210-WA0007.pdf")
            seeded["Telegram/STET 2025 Paper 2 English.pdf"]?.let { u -> app.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { i.copyTo(it); it.write("\n%shared copy\n".toByteArray()) } } }
            val uri = androidx.core.content.FileProvider.getUriForFile(app, app.packageName + ".files", f)
            app.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .setClass(app, MainActivity::class.java))
            if (!waitPage(15_000)) problem("shared PDF did not open")
            if (!waitText("Opened from", 6_000, soft = true)) problem("no 'Opened from' hint") else shot("opened_from_hint")
            chrome(true); click("reader_menu"); waitTag("reader_menu_list")
            if (!has("m_save_phone") || !has("m_save_to")) problem("Save to phone missing for a shared PDF")
            shot("reader_menu_shared"); click("m_save_phone")
            if (waitTag("save_name", 5_000, soft = true)) { shot("save_to_phone_dialog"); click("save_phone_go") }
            if (!waitText("Download › PageOne", 15_000, soft = true) && !waitText("Already saved", 2_000, soft = true)) problem("Save to phone gave no result") else shot("saved_to_phone")
            back()
        }

        // ---------- phone turned sideways: all three tabs keep the same side rail
        UiDevice.getInstance(inst).setOrientationLeft(); Thread.sleep(2500); compose.waitForIdle()
        for (t in listOf("home", "recent", "starred", "home")) {
            clickTab(t); Thread.sleep(800); shot("landscape_$t")
            if (!has("side_rail") || has("bottom_nav")) problem("landscape $t: navigation not in the side rail")
        }
        UiDevice.getInstance(inst).setOrientationNatural(); Thread.sleep(2500); compose.waitForIdle()
        UiDevice.getInstance(inst).unfreezeRotation()
        if (!has("bottom_nav")) problem("portrait: bottom bar missing after turning back")

        // ---------- dark, then pure black
        app.prefs.update { it.copy(themeMode = ThemeMode.DARK) }; suffix = "_dark"
        clickTab("home"); shot("home"); clickTab("recent"); shot("recent"); clickTab("home")
        click("open_settings"); shot("settings"); back()
        openReaderFor("Lucent"); waitPage(); shot("reader"); back()
        app.prefs.update { it.copy(pureBlack = true) }; suffix = "_black"
        clickTab("home"); shot("home"); click("open_settings"); shot("settings"); back()
        app.prefs.update { it.copy(themeMode = ThemeMode.LIGHT, pureBlack = false) }; suffix = ""


        // ---------- 2.0.0: search inside every PDF, and a scanned PDF read by OCR
        run {
            val until = System.currentTimeMillis() + 60_000
            while (System.currentTimeMillis() < until && kotlinx.coroutines.runBlocking { app.indexDb.index().states().size } < 5) Thread.sleep(500)
            log("index states: ${kotlinx.coroutines.runBlocking { app.indexDb.index().states().map { it.path.substringAfterLast('/') + ":" + it.pages + ":" + it.scanPages } }}")
            clickTab("home"); click("bar_search"); type("search_field", "indefinite")
            if (!waitTag("inside_0", 15_000, soft = true)) problem("search did not find words inside PDFs")
            else {
                shot("search_inside")
                click("inside_0_page_0")
                if (!waitTag("find_count", 15_000, soft = true)) problem("opening an inside-PDF result did not show the words found")
                else shot("search_inside_opened")
                back(); back(); repeat(2) { if (has("search_field") || has("find_field")) back() }
            }
            clickTab("home"); click("bar_search"); type("search_field", "zzqxwv")
            if (!waitTag("no_name_match", 8_000, soft = true)) problem("no 'No PDF named' card") else shot("search_inside_none")
            back(); repeat(2) { if (has("search_field")) back() }

            openReaderFor("British Drama")
            waitPage(); chrome(true)
            click("reader_find"); waitTag("find_field"); type("find_field", "drama")
            if (!waitTag("scan_card", 15_000, soft = true)) {
                // read already in the background (the emulator counts as charging): the words must be findable
                if (waitTag("find_count", 10_000, soft = true)) { log("scan already read in the background"); shot("reader_scan_found_background") }
                else problem("scanned PDF: no 'This PDF is a scan' card and no matches")
            } else {
                shot("reader_scan_card")
                click("scan_read")
                if (waitTag("ocr_pill", 10_000, soft = true)) shot("reader_ocr_pill")
                val end = System.currentTimeMillis() + 120_000
                while (System.currentTimeMillis() < end && kotlinx.coroutines.runBlocking { app.indexDb.index().states().firstOrNull { it.path.contains("British") }?.ocrDone ?: 0 } < 3) {
                    runCatching { compose.waitForIdle() }; Thread.sleep(500)
                }
                Thread.sleep(1500)
                if (!waitTag("find_count", 20_000, soft = true)) problem("scanned PDF: words not found after reading its text")
                else { Thread.sleep(800); shot("reader_scan_found") }
            }
            toHome()
        }


        // ---------- 2.0.0: practice mode, named bookmarks, My marks, translate
        run {
            openReaderFor("TRE 3.0 Engl"); waitPage(); chrome(true)
            menu("m_practice")
            if (!waitTag("practice_bar", 6_000, soft = true)) problem("practice mode: no practice bar")
            else {
                if (!waitTag("cover", 10_000, soft = true)) problem("practice mode: answers were not hidden")
                else {
                    Thread.sleep(800)
                    val n = compose.onAllNodesWithTag("cover", useUnmergedTree = true).fetchSemanticsNodes().size
                    log("practice covers on screen: $n"); if (n < 4) problem("practice mode hid only $n answer lines on page 1")
                    shot("practice_hidden")
                    compose.onAllNodesWithTag("cover", useUnmergedTree = true).onFirst().performClick(); compose.waitForIdle()
                    if (!waitTag("cover_shown", 3_000, soft = true)) problem("practice mode: tapping a hidden answer did not show it") else shot("practice_one_shown")
                    click("practice_toggle_all"); shot("practice_all_shown"); click("practice_toggle_all")
                    click("practice_cover"); shot("practice_cover_mode")
                    page().performTouchInput { swipe(Offset(width * 0.2f, height * 0.6f), Offset(width * 0.8f, height * 0.68f), 400) }
                    Thread.sleep(800); shot("practice_cover_added"); click("practice_cover")
                }
                click("practice_end"); Thread.sleep(500)
                if (has("practice_bar")) problem("practice mode did not end")
            }
            // named bookmark
            chrome(true); click("tb_bookmark")
            if (!waitText("Name it", 4_000, soft = true)) problem("no 'Name it' after bookmarking")
            else {
                clickText("Name it")
                if (!waitTag("bm_name_field", 4_000, soft = true)) problem("bookmark name dialog did not open")
                else {
                    shot("bookmark_name_dialog"); type("bm_name_field", "Synonyms"); click("bm_name_save"); Thread.sleep(600)
                    chrome(true); click("tb_pages"); click("sheet_tab_2")
                    if (!waitText("Synonyms", 4_000, soft = true)) problem("named bookmark not shown in Bookmarks") else shot("bookmarks_named")
                    back()
                }
            }
            // highlight something, then My marks lists it (not saved yet)
            chrome(false)
            page().performTouchInput { longClick(Offset(width * 0.3f, height * 0.09f)) }
            if (waitTag("selection_popup", 5_000, soft = true)) {
                click("sel_highlight")
                if (waitTag("save_save", 4_000, soft = true)) { click("save_save"); Thread.sleep(2500); waitPage() }
            }
            chrome(true); menu("m_marks")
            if (!waitTag("marks_list", 5_000, soft = true)) { if (has("marks_empty")) shot("my_marks_empty") else problem("My marks did not open") }
            else { shot("my_marks"); if (!waitTag("mark_0", 2_000, soft = true)) problem("My marks: the saved highlight is not listed") }
            back()
            // translate a selection (needs the model download the first time; skipped if the emulator is offline)
            chrome(false)
            page().performTouchInput { longClick(Offset(width * 0.35f, height * 0.13f)) }
            if (waitTag("selection_popup", 5_000, soft = true)) {
                compose.onNodeWithContentDescription("More", useUnmergedTree = true).performClick(); compose.waitForIdle()
                if (waitTag("sel_translate", 3_000, soft = true)) {
                    click("sel_translate")
                    if (!waitTag("tr_result", 6_000, soft = true)) problem("translate sheet did not open")
                    else { Thread.sleep(20_000); shot("translate") }
                    back()
                } else problem("no Translate in the selection menu")
            }
            toHome()
        }


        // ---------- 2.0.0: reading ruler, auto-scroll, side by side, organise pages
        run {
            openReaderFor("Lucent Gener"); waitPage(); chrome(true)
            menu("m_ruler")
            if (!waitTag("ruler", 4_000, soft = true)) problem("reading ruler did not show") else {
                shot("ruler")
                compose.onNodeWithTag("ruler_handle", useUnmergedTree = true).performTouchInput { swipeDown(centerY, centerY + 300f, 400) }
                click("ruler_taller"); shot("ruler_moved_taller"); click("ruler_close")
                if (has("ruler")) problem("reading ruler did not close")
            }
            // auto-scroll draws every frame, so Compose never goes idle while it plays: run the clock by hand
            chrome(true); click("reader_menu"); waitTag("reader_menu_list")
            val before = compose.onAllNodes(hasTestTag("page_0"), useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top
            if (!has("m_autoscroll")) problem("auto-scroll menu item not found") else {
                compose.mainClock.autoAdvance = false
                try {
                    compose.onAllNodesWithTag("m_autoscroll", useUnmergedTree = true).onFirst().performClick()
                    compose.mainClock.advanceTimeBy(3_000)
                    inst.uiAutomation.takeScreenshot()?.let { saveBitmap("auto_scroll", it) }
                    if (compose.onAllNodesWithTag("auto_bar", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("auto-scroll bar did not show")
                    val after = compose.onAllNodes(hasTestTag("page_0"), useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top
                    log("auto-scroll: page 1 top $before → $after")
                    if (before != null && after != null && after >= before) problem("auto-scroll did not move the pages")
                    if (after == null) log("auto-scroll: page 1 already off screen")
                    compose.onAllNodesWithTag("auto_play", useUnmergedTree = true).onFirst().performClick()
                    compose.mainClock.advanceTimeBy(500)
                } finally { compose.mainClock.autoAdvance = true }
                click("auto_close")
            }
            chrome(true); menu("m_side")
            if (!waitTag("side_pick_0", 4_000, soft = true)) problem("side-by-side picker did not open") else {
                shot("side_pick"); click("side_pick_0")
                if (!waitTag("side_pane_1", 8_000, soft = true)) problem("side by side did not open") else {
                    Thread.sleep(1500); shot("side_by_side")
                    click("side_swap"); Thread.sleep(800); shot("side_swapped")
                    compose.onNodeWithTag("side_divider", useUnmergedTree = true).performTouchInput { swipeDown(centerY, centerY + 200f, 300) }
                    Thread.sleep(400); shot("side_resized")
                    back()
                }
            }
            chrome(true); menu("m_organise")
            if (!waitTag("org_page_0", 8_000, soft = true)) problem("organise pages did not open") else {
                shot("organise")
                click("org_page_0"); click("org_rot_right"); shot("organise_turned")
                click("org_duplicate"); click("org_page_0"); Thread.sleep(300)
                compose.onNodeWithTag("org_page_1", useUnmergedTree = true).performTouchInput { longClick(); }
                Thread.sleep(300)
                compose.onNodeWithTag("org_grid").performTouchInput { down(Offset(width * 0.5f, height * 0.12f)); advanceEventTime(800); moveBy(Offset(-width * 0.3f, 0f)); moveBy(Offset(-width * 0.05f, 0f)); up() }
                Thread.sleep(500); shot("organise_dragged")
                if (has("org_rot_left")) { click("org_select_all"); if (has("org_rot_left")) click("org_select_all") }
                click("org_add"); if (waitTag("org_add_blank", 3_000, soft = true)) { shot("organise_add_menu"); click("org_add_blank") }
                // 2.0.2: an on-phone PDF is saved in place (old version kept 30 days); Save as copy opens the folder picker
                click("org_save"); if (!waitTag("org_save_replace", 3_000, soft = true)) problem("organise: no save choice") else {
                    shot("organise_save")
                    val versions = java.io.File(app.filesDir, "versions")
                    val before = versions.listFiles()?.count { it.name.endsWith(".pdf") } ?: 0
                    click("org_save_replace")
                    val kept = poll(20_000) { (versions.listFiles()?.count { it.name.endsWith(".pdf") } ?: 0) > before }
                    if (!kept) problem("organise: saving did not keep the old version") else {
                        poll(8_000) { !has("organise") }
                        if (!waitPage(10_000, soft = true)) problem("organise: the saved PDF did not open again") else shot("organise_saved")
                    }
                }
            }
            toHome()
        }


        // ---------- 2.0.2: tools (watermark, page numbers, password), colour picker, selection, zoom, save dialog
        run {
            openReaderFor("TRE 3.0 Engl"); waitPage(); chrome(true)
            menu("m_watermark")
            if (!waitTag("wm_apply", 8_000, soft = true)) problem("watermark tool did not open") else {
                Thread.sleep(800); shot("tool_watermark"); click("wm_apply")
                if (!waitTag("stamp_save", 5_000, soft = true)) problem("watermark: no save choice") else {
                    shot("tool_watermark_save"); click("stamp_save")
                    if (!waitText("Saved", 30_000, soft = true)) problem("watermark: saving failed") else {
                        waitPage(10_000, soft = true); Thread.sleep(1500); shot("tool_watermarked")
                        val f = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).walk().firstOrNull { it.name.startsWith("TRE 3.0 Engl") && it.name.endsWith(".pdf") }
                        val has = f != null && com.sushant.pageone.pdf.Stamps.hasOurWatermark(f, null)
                        log("watermark in saved file ${f?.path}: $has")
                        if (!has) problem("watermark missing from the saved PDF")
                    }
                }
            }
            chrome(true); menu("m_numbers")
            if (!waitTag("pn_apply", 6_000, soft = true)) problem("page numbers tool did not open") else {
                shot("tool_numbers"); click("pn_apply")
                if (waitTag("stamp_copy", 5_000, soft = true)) { shot("tool_numbers_save"); click("choice_cancel") } else problem("page numbers: no save choice")
            }
            chrome(true); menu("m_password")
            if (!waitTag("pw_lock", 6_000, soft = true)) problem("password tool did not open") else { shot("tool_password"); back() }

            // any colour for the pen
            chrome(true); click("pen_fab")
            if (!waitTag("annotate_bar", 5_000, soft = true)) problem("annotate bar did not open") else {
                click("tool_pen"); if (!has("tool_options")) click("tool_pen")
                if (!waitTag("color_custom", 4_000, soft = true)) problem("pen options: no custom colour button") else {
                    shot("pen_options"); click("color_custom")
                    if (!waitTag("picker_square", 4_000, soft = true)) problem("colour picker did not open") else {
                        compose.onNodeWithTag("picker_square").performTouchInput { click(Offset(width * 0.8f, height * 0.3f)) }
                        compose.onNodeWithTag("picker_hue").performTouchInput { click(Offset(width * 0.6f, height * 0.5f)) }
                        Thread.sleep(400); shot("colour_picker"); click("picker_done"); Thread.sleep(400); shot("pen_custom_colour")
                    }
                }
                // a stroke, then leave: the save dialog must not squeeze its buttons
                if (has("tool_options")) click("tool_pen")
                page().performTouchInput { swipe(Offset(width * 0.2f, height * 0.4f), Offset(width * 0.7f, height * 0.45f), 400) }
                // Done asks how to save right away (stacked buttons when they don't fit side by side)
                Thread.sleep(500); click("annotate_done", soft = true)
                if (!waitTag("save_discard", 5_000, soft = true)) { back(); waitTag("save_discard", 4_000, soft = true) }
                if (has("save_discard")) { shot("save_dialog_new"); click("save_discard"); Thread.sleep(800) } else problem("leaving with marks did not ask to save")
            }

            // long-press a word: selection with handles and the Copy menu
            openReaderFor("Lucent Gener"); waitPage(); Thread.sleep(1500)
            // diagnosis: the letters PageOne reads from this PDF (long-press selection works from them)
            runCatching {
                val f = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).walk().first { it.name.startsWith("Lucent General") && it.name.endsWith(".pdf") }
                com.sushant.pageone.pdf.PdfTools.load(f, null).use { d ->
                    val g = with(com.sushant.pageone.pdf.PdfTools) { glyphs(d, 2) }
                    log("letters on page 3: ${g.text.length} · '${g.text.take(60).replace("\n", " | ")}'")
                    val w = g.wordAt(android.graphics.PointF(120f, 150f)); log("word at 120,150: ${w?.text} ${w?.rects}")
                }
            }.onFailure { log("letters check failed: $it") }
            // page 1 was turned by the Organise step above; page 3 is upright with a body line near the top
            var selected = false
            // the node may be cut off at the bottom of the screen, so place the press by the page's width (A4 = 595 pt):
            // around 120,150 pt is the word "is" in "An article is used…"
            for (y in listOf(150f, 142f, 158f)) {
                if (selected || !has("page_2")) break
                compose.onNodeWithTag("page_2", useUnmergedTree = true).performTouchInput { longClick(Offset(width * 120f / 595f, width * y / 595f)) }
                selected = waitTag("selection_popup", 3_000, soft = true)
            }
            if (!selected) problem("long-press did not select a word") else { Thread.sleep(300); shot("word_selected"); back() }

            // zoom out to the strip view and back; the % pill shows while pinching
            chrome(false)
            compose.onNodeWithTag(if (has("pages")) "pages" else "pager").performTouchInput {
                pinch(Offset(centerX - 300f, centerY), Offset(centerX - 40f, centerY), Offset(centerX + 300f, centerY), Offset(centerX + 40f, centerY), 500)
            }
            Thread.sleep(300); shot("zoomed_out")
            compose.onNodeWithTag(if (has("pages")) "pages" else "pager").performTouchInput { doubleClick(center) }
            Thread.sleep(600); shot("zoom_back")
            toHome()

            // Settings › Read now: no chevron, a real count
            clickTab("home"); click("open_settings", soft = true)
            if (waitTag("set_read_now", 5_000, soft = true)) { shot("settings_read_now"); back() }
            // many PDFs at once
            clickTab("home"); Thread.sleep(600)
            if (waitTag("folder_list", 3_000, soft = true) || true) {
                runCatching {
                    compose.onAllNodesWithTag("pdf_row", useUnmergedTree = true).onFirst().performTouchInput { longClick() }
                    if (waitTag("watermark_selected", 3_000, soft = true)) { click("watermark_selected"); if (waitTag("wm_apply", 5_000, soft = true)) { Thread.sleep(1000); shot("batch_watermark") }; back(); back() }
                }
            }
        }

        // ---------- app lock: coming back to PageOne brings up the unlock prompt by itself (no tap)
        val dev = UiDevice.getInstance(inst)
        dev.executeShellCommand("locksettings set-pin 1234")      // the emulator has no fingerprint; the phone PIN stands in
        try {
            app.prefs.update { it.copy(appLock = true) }
            val launch = app.packageManager.getLaunchIntentForPackage(app.packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            for (round in 1..2) {
                dev.pressHome(); Thread.sleep(1500)
                app.startActivity(launch)
                // keep the app's frames running while waiting (in tests the screen only updates when the test lets it)
                var shown = false
                val until = System.currentTimeMillis() + 8_000
                while (!shown && System.currentTimeMillis() < until) {
                    runCatching { compose.waitForIdle() }
                    shown = dev.hasObject(By.textContains("Unlock PageOne"))
                    if (!shown) Thread.sleep(200)
                }
                log("app lock round $round: prompt shown by itself = $shown")
                if (round == 1) shot("lock_prompt")
                if (!shown) {
                    log("lock screen in app: ${has("lock_screen")}")
                    val out = java.io.ByteArrayOutputStream(); dev.dumpWindowHierarchy(out)
                    out.toString().lines().filter { "text=\"" in it && "text=\"\"" !in it }.take(30).forEach { log("ui: " + it.trim().take(160)) }
                    problem("app lock: unlock prompt did not come up by itself (round $round)"); break
                }
                dev.executeShellCommand("input text 1234"); Thread.sleep(300); dev.pressEnter(); Thread.sleep(1500); runCatching { compose.waitForIdle() }
                log("app lock round $round: unlocked = ${!has("lock_screen")}")
            }
        } finally {
            app.prefs.update { it.copy(appLock = false) }
            dev.executeShellCommand("locksettings clear --old 1234")
        }

        runCatching { scenario.close() }          // the activity may already be in the background
        log("walkthrough done: $shots screenshots, ${problems.size} problems")
        assertTrue("Problems: $problems", problems.isEmpty())
    }
}
