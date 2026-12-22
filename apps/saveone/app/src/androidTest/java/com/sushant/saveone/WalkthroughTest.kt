package com.sushant.saveone

import android.Manifest
import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import com.sushant.saveone.ui.MainViewModel
import com.sushant.saveone.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.pow

/**
 * Clicks through every screen like a user and saves screenshots to Pictures/AppShots:
 * first-launch guide, every main screen in light / dark / pure black, font 1.4 and 2.0, states,
 * the tablet two-pane tap test, the swipeable snackbar and the card-contrast check.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val timeout: org.junit.rules.Timeout = org.junit.rules.Timeout.seconds(1500)
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val perms: GrantPermissionRule = if (Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
        else GrantPermissionRule.grant(Manifest.permission.READ_EXTERNAL_STORAGE)

    private val inst = InstrumentationRegistry.getInstrumentation()
    private val ctx = inst.targetContext
    private val app get() = ctx.applicationContext as SaveOneApp
    private val device = UiDevice.getInstance(inst)
    private val failures = ArrayList<String>()
    private val tablet get() = ctx.resources.configuration.smallestScreenWidthDp >= 600
    private val prefix get() = if (tablet) "tab_" else ""

    private fun shot(name: String) {
        inst.waitForIdleSync(); Thread.sleep(1000)
        val bmp: Bitmap = inst.uiAutomation.takeScreenshot() ?: return
        save(bmp, "$prefix$name")
    }

    private fun save(bmp: Bitmap, name: String) {
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png"); put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AppShots")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun step(name: String, block: () -> Unit) {
        Log.i("SaveOneWalk", "step $name start")
        try { block(); Log.i("SaveOneWalk", "step $name ok") } catch (t: Throwable) {
            failures += "$name: ${t.message?.take(300)}"; Log.e("SaveOneWalk", "step $name failed", t); runCatching { shot("FAIL_$name") }
        }
    }

    private fun waitTag(tag: String, ms: Long = 10000) = compose.waitUntil(ms) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    private fun waitText(t: String, ms: Long = 10000) = compose.waitUntil(ms) { compose.onAllNodesWithText(t, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    private fun gone(tag: String, ms: Long = 10000) = compose.waitUntil(ms) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
    private fun tag(t: String): SemanticsNodeInteraction = compose.onNodeWithTag(t, useUnmergedTree = true)
    /** Click a node; if the compose injector refuses, tap its centre with UiAutomator instead. */
    private fun click(t: String) {
        compose.waitForIdle()
        // the other tab can stay composed off-screen: use the copy that is on screen
        val w = ctx.resources.displayMetrics.widthPixels
        val all = compose.onAllNodesWithTag(t, useUnmergedTree = true)
        val idx = all.fetchSemanticsNodes().indexOfFirst { it.boundsInWindow.width > 0f && it.boundsInWindow.center.x in 0f..w.toFloat() }.coerceAtLeast(0)
        val node = all[idx]
        try { node.performClick() } catch (e: Throwable) {
            val c = node.fetchSemanticsNode().boundsInWindow.center
            device.click(c.x.toInt(), c.y.toInt())
        }
        compose.waitForIdle()
    }
    private fun back() { device.pressBack(); compose.waitForIdle(); Thread.sleep(600) }
    private fun shell(cmd: String): String {
        val pfd = inst.uiAutomation.executeShellCommand(cmd)
        return android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
    }
    private fun vmOf(sc: ActivityScenario<MainActivity>): MainViewModel {
        var vm: MainViewModel? = null
        sc.onActivity { vm = ViewModelProvider(it)[MainViewModel::class.java] }
        return vm!!
    }

    private fun fresh(onboarded: Boolean, theme: ThemeMode = ThemeMode.LIGHT, pureBlack: Boolean = false, dir: File? = null) = runBlocking {
        app.prefs.awaitReady()
        app.prefs.resetAll()
        app.database.clearAllTables()
        File(ctx.filesDir, "kept").deleteRecursively()
        val root = dir ?: Seed.statuses(ctx)
        app.prefs.testDir = root.absolutePath
        app.prefs.update { it.copy(onboarded = onboarded, theme = theme, pureBlack = pureBlack, keepDays = 7) }
        app.prefs.privateInfoShown = true
        app.prefs.importDone = true
        app.repository.refresh()
        app.repository.markSeenAndGetNew(app.repository.status.value.items)
    }

    // ---------------------------------------------------------------- card contrast (CIELAB ΔL*)
    private fun lstar(c: Int): Double {
        fun lin(v: Int): Double { val s = v / 255.0; return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4) }
        val y = 0.2126 * lin((c shr 16) and 255) + 0.7152 * lin((c shr 8) and 255) + 0.0722 * lin(c and 255)
        return if (y > 216.0 / 24389) 116 * cbrt(y) - 16 else y * 24389 / 27
    }

    /** Samples a Settings group card next to the page behind it; fails below the norm for that theme. */
    private fun cardContrast(label: String, minDelta: Double, pageMustBeBlack: Boolean) {
        // the Theme card at the top of Settings: just left of its button group is card, the screen edge is page
        val b = tag("theme_row").fetchSemanticsNode().boundsInWindow
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        val y = b.center.y.toInt().coerceIn(0, bmp.height - 1)
        val card = bmp.getPixel((b.left - 10).toInt().coerceIn(0, bmp.width - 1), y)
        val page = bmp.getPixel(bmp.width - 3, y) // right screen edge (the left edge is the rail on tablets)
        val d = abs(lstar(card) - lstar(page))
        Log.i("SaveOneWalk", "contrast $label card=${Integer.toHexString(card)} page=${Integer.toHexString(page)} dL=${"%.1f".format(d)}")
        if (d < minDelta) failures += "contrast_$label: ΔL*=${"%.1f".format(d)} < $minDelta"
        if (pageMustBeBlack && (page and 0xFFFFFF) != 0) failures += "contrast_$label: page not pure black (${Integer.toHexString(page)})"
    }

    private fun settingsTour(name: String, theme: ThemeMode, pure: Boolean) {
        fresh(onboarded = true, theme = theme, pureBlack = pure)
        val sc = ActivityScenario.launch(MainActivity::class.java)
        step("${name}_home") { waitTag("tile", 15000); Thread.sleep(1500); shot("${name}_01_home") }
        step("${name}_viewer") { compose.onAllNodesWithTag("tile", useUnmergedTree = true).onFirst().performClick(); waitTag("viewer"); Thread.sleep(1200); shot("${name}_02_viewer"); if (!tablet) back() }
        step("${name}_saved") {
            tag("save_all").performClick(); Thread.sleep(1500)
            tag("tab_saved").performClick(); waitTag("saved_tile"); Thread.sleep(1200); shot("${name}_03_saved")
        }
        step("${name}_settings") {
            tag("tab_settings").performClick(); waitTag("theme_row"); Thread.sleep(800); shot("${name}_04_settings")
            when {
                pure -> cardContrast(name, 8.0, true)
                else -> cardContrast(name, 3.5, false)
            }
        }
        step("${name}_folder_check") {
            tag("folders_row").performScrollTo().performClick(); waitTag("setup_folder_check"); shot("${name}_05_folders")
            tag("setup_folder_check").performScrollTo().performClick(); waitTag("fc_list", 15000); Thread.sleep(800); shot("${name}_06_folder_check")
            back(); back()
        }
        sc.close()
    }

    @Test fun walkthrough() {
        // ---------- first launch: intro animation + setup guide ----------
        fresh(onboarded = false)
        runBlocking { app.prefs.update { it.copy(onboarded = false) } }
        app.prefs.importDone = false
        val sc = ActivityScenario.launch(MainActivity::class.java)
        step("intro") { waitTag("intro", 8000); Thread.sleep(500); shot("00_intro") }
        step("guide_welcome") { waitTag("guide", 8000); Thread.sleep(800); shot("01_guide_welcome") }
        step("guide_connect") {
            tag("guide_next").performClick(); waitText("Step 2"); Thread.sleep(700); shot("02_guide_connect")
        }
        step("guide_theme") {
            tag("guide_next").performClick(); waitText("Pick your look"); Thread.sleep(700); shot("03_guide_theme")
            tag("guide_theme_2").performClick(); Thread.sleep(800)
            tag("guide_pure_black").performClick(); Thread.sleep(900); shot("03b_guide_theme_pure_black")
            tag("guide_theme_1").performClick(); Thread.sleep(800)
        }
        step("guide_done") {
            tag("guide_next").performClick(); waitText("all set"); Thread.sleep(900); shot("04_guide_done")
            tag("guide_next").performClick(); waitTag("tile", 15000)
        }
        step("home") { Thread.sleep(1500); shot("05_home_statuses") }
        step("home_scroll") {
            shell("dumpsys gfxinfo ${ctx.packageName} reset")
            repeat(4) { tag("status_grid").performTouchInput { swipeUp() }; Thread.sleep(300); tag("status_grid").performTouchInput { swipeDown() }; Thread.sleep(300) }
            Log.i("SaveOneWalk", "T7 home scroll: ${shell("dumpsys gfxinfo ${ctx.packageName}").lines().firstOrNull { it.contains("Janky frames") }?.trim()}")
        }
        step("save_one") {
            compose.onAllNodesWithContentDescription("Save to gallery", useUnmergedTree = true).onFirst().performClick()
            Thread.sleep(1200); shot("06_after_first_save")
        }
        step("snackbar_swipe") {
            compose.onAllNodesWithContentDescription("Save to gallery", useUnmergedTree = true).onFirst().performClick()
            waitTag("snackbar_swipe", 6000)
            Thread.sleep(400)
            tag("snackbar_swipe").performTouchInput { swipeRight() }
            gone("snackbar_swipe", 4000)
        }
        step("viewer_photo") {
            compose.onAllNodesWithTag("tile", useUnmergedTree = true).onFirst().performClick()
            waitTag("viewer"); Thread.sleep(900); shot("07_viewer_photo")
        }
        step("viewer_swipe") {
            shell("dumpsys gfxinfo ${ctx.packageName} reset")
            repeat(4) { tag("viewer").performTouchInput { swipeLeft() }; Thread.sleep(450) }
            repeat(4) { tag("viewer").performTouchInput { swipeRight() }; Thread.sleep(450) }
            Log.i("SaveOneWalk", "T7 viewer swipe: ${shell("dumpsys gfxinfo ${ctx.packageName}").lines().firstOrNull { it.contains("Janky frames") }?.trim()}")
        }
        step("viewer_video") {
            repeat(2) { tag("viewer").performTouchInput { swipeLeft() }; Thread.sleep(600) }
            Thread.sleep(1800); shot("08_viewer_video")
            if (compose.onAllNodesWithTag("play_pause", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) {
                tag("loop").performClick(); Thread.sleep(400); shot("08b_viewer_video_loop")
            }
            tag("viewer_save").performClick(); Thread.sleep(1500); shot("09_viewer_saved")
        }
        step("viewer_details") {
            tag("viewer_info").performClick(); waitText("Done", 5000); Thread.sleep(500); shot("09b_details")
            compose.onAllNodesWithText("Done", useUnmergedTree = true).onFirst().performClick(); Thread.sleep(500)
        }
        if (!tablet) step("back_home") { tag("viewer_back").performClick(); gone("viewer") }
        step("selection") {
            compose.onAllNodesWithTag("tile", useUnmergedTree = true)[2].performTouchInput { longClick() }
            Thread.sleep(400)
            compose.onAllNodesWithTag("tile", useUnmergedTree = true)[3].performClick()
            waitTag("selection_toolbar"); Thread.sleep(500); shot("10_select_many")
            tag("sel_save").performClick(); Thread.sleep(1200)
        }
        step("select_button") {
            Thread.sleep(1200); click("select_btn"); waitTag("selection_toolbar"); Thread.sleep(500); shot("10b_select_button")
            back()
        }
        step("save_all") { tag("save_all").performClick(); Thread.sleep(1500); shot("11_all_saved") }
        step("saved_tab") { tag("tab_saved").performClick(); waitTag("saved_tile"); Thread.sleep(1200); shot("12_saved_tab") }
        step("eye_toggle") {
            compose.onAllNodesWithTag("eye", useUnmergedTree = true).onFirst().performClick()
            Thread.sleep(1200); shot("12b_eye_in_gallery")
            tag("filter_in_gallery").performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithTag("saved_tile", useUnmergedTree = true).fetchSemanticsNodes().size == 1 }
            Thread.sleep(1000); shot("12c_in_gallery_filter")
            tag("filter_in_gallery").performClick(); Thread.sleep(500)
        }
        step("saved_select") {
            Thread.sleep(1200)
            val w = ctx.resources.displayMetrics.widthPixels
            val nodes = compose.onAllNodesWithTag("select_btn", useUnmergedTree = true).fetchSemanticsNodes()
            Log.i("SaveOneWalk", "saved select buttons: " + nodes.joinToString { it.boundsInWindow.toString() })
            val c = nodes.first { it.boundsInWindow.width > 0f && it.boundsInWindow.center.x in 0f..w.toFloat() }.boundsInWindow.center
            device.click(c.x.toInt(), c.y.toInt())
            waitTag("selection_toolbar"); Thread.sleep(500); shot("12d_saved_select"); back() }
        step("saved_viewer_delete") {
            compose.onAllNodesWithTag("saved_tile", useUnmergedTree = true).onFirst().performClick(); waitTag("viewer"); Thread.sleep(900)
            shot("13_saved_viewer")
            tag("viewer_delete").performClick(); Thread.sleep(800); shot("14_deleted_undo")
            if (!tablet) back()
        }
        step("settings") { tag("tab_settings").performClick(); waitTag("settings_list"); Thread.sleep(700); shot("15_settings") }
        step("settings_scrolled") { tag("folders_row").performScrollTo(); Thread.sleep(500); shot("15b_settings_lower") }
        step("keep_sheet") {
            tag("keep_row").performScrollTo().performClick(); waitText("Keep statuses"); Thread.sleep(900); shot("16_keep_sheet")
            back()
        }
        step("bin") {
            compose.onNodeWithText("Recycle bin").performScrollTo().performClick(); waitText("30 days"); Thread.sleep(800); shot("17_recycle_bin"); back()
        }
        step("about") {
            compose.onNodeWithText("About SaveOne").performScrollTo().performClick(); waitText("sushant.sare@gmail.com"); Thread.sleep(600); shot("18_about")
        }
        step("hidden_diagnostics") {
            repeat(5) { tag("version_chip").performClick(); Thread.sleep(120) }
            waitTag("export_log"); Thread.sleep(600); shot("19_diagnostics")
            tag("diag_folder_check").performScrollTo().performClick(); waitTag("fc_list", 15000); Thread.sleep(900); shot("20_folder_check")
            back(); back(); back()
        }
        step("folders") { tag("folders_row").performScrollTo().performClick(); waitTag("continue"); Thread.sleep(600); shot("21_folders"); back() }
        step("notif_rationale") {
            compose.onNodeWithText("New status alerts").performScrollTo().performClick(); Thread.sleep(700)
            if (compose.onAllNodesWithText("Turn on alerts?").fetchSemanticsNodes().isNotEmpty()) { shot("22_alerts_reason"); compose.onNodeWithText("Not now").performClick() }
            else shot("22_alerts_on")
        }
        step("landscape") {
            tag("tab_statuses").performClick(); Thread.sleep(500)
            device.setOrientationLeft(); Thread.sleep(3000); compose.waitForIdle()
            waitTag("tile"); Thread.sleep(1500); shot("23_landscape_home")
            device.setOrientationNatural(); Thread.sleep(2000)
        }
        sc.close()

        // ---------- tablet two-pane: tapping a thumbnail must open it in the right pane (bug fixed in 3.0.0) ----------
        if (tablet) {
            fresh(onboarded = true)
            val tb = ActivityScenario.launch(MainActivity::class.java)
            val vm = vmOf(tb)
            step("tablet_tap_preview") {
                waitTag("tile", 15000); waitTag("viewer", 10000); Thread.sleep(1200)
                // every tap on another thumbnail must change what the right pane shows
                for (i in listOf(2, 1, 0)) { // top row: the tip snackbar can cover the second row
                    val before = vm.viewerKey.value
                    compose.onAllNodesWithTag("tile", useUnmergedTree = true)[i].performClick()
                    compose.waitUntil(5000) { vm.viewerKey.value != null && vm.viewerKey.value != before }
                    Thread.sleep(900)
                    shot("24_tablet_tap_$i")
                }
            }
            tb.close()
        }

        // ---------- dark and pure black ----------
        settingsTour("dark", ThemeMode.DARK, false)
        settingsTour("black", ThemeMode.DARK, true)
        fresh(onboarded = true)
        val lightCheck = ActivityScenario.launch(MainActivity::class.java)
        step("light_contrast") { waitTag("tab_settings", 15000); tag("tab_settings").performClick(); waitTag("theme_row"); Thread.sleep(800); cardContrast("light", 3.5, false) }
        lightCheck.close()

        // ---------- large fonts ----------
        for (scale in listOf("1.4", "2.0")) {
            shell("settings put system font_scale $scale")
            fresh(onboarded = true)
            val f = ActivityScenario.launch(MainActivity::class.java)
            val n = scale.replace(".", "")
            step("font_${n}_home") { waitTag("tile", 15000); Thread.sleep(1500); shot("30_font${n}_home") }
            step("font_${n}_viewer") { compose.onAllNodesWithTag("tile", useUnmergedTree = true).onFirst().performClick(); waitTag("viewer"); Thread.sleep(1200); shot("31_font${n}_viewer"); if (!tablet) back() }
            step("font_${n}_settings") { tag("tab_settings").performClick(); waitTag("settings_list"); Thread.sleep(800); shot("32_font${n}_settings") }
            step("font_${n}_select") {
                tag("tab_statuses").performClick(); Thread.sleep(500)
                click("select_btn"); waitTag("selection_toolbar"); Thread.sleep(500); shot("33_font${n}_selection"); back()
            }
            f.close()
            shell("settings put system font_scale 1.0")
        }

        // ---------- lock ----------
        fresh(onboarded = true, theme = ThemeMode.DARK)
        val lk = ActivityScenario.launch(MainActivity::class.java)
        step("lock_screen") {
            waitTag("tile", 15000)
            runBlocking { app.prefs.update { it.copy(appLock = true) } }; app.lockNow()
            waitTag("lock_screen"); Thread.sleep(1500); shot("40_lock_screen")
            app.unlock(); runBlocking { app.prefs.update { it.copy(appLock = false) } }
        }
        lk.close()

        // ---------- states ----------
        val empty = File(ctx.filesDir, "test-empty").apply { deleteRecursively(); File(this, "WHATSAPP").mkdirs() }
        fresh(onboarded = true, dir = empty)
        val st = ActivityScenario.launch(MainActivity::class.java)
        step("empty_state") { Thread.sleep(2500); shot("41_empty_statuses") }
        step("saved_empty") { tag("tab_saved").performClick(); Thread.sleep(1500); shot("42_empty_saved") }
        st.close()

        val lostDir = Seed.statuses(ctx).also { File(it, "LOST_WHATSAPP").writeText("x") }
        fresh(onboarded = true, dir = lostDir)
        val lost = ActivityScenario.launch(MainActivity::class.java)
        step("lost_access") { waitText("lost access"); Thread.sleep(800); shot("43_access_lost") }
        lost.close()

        Log.i("SaveOneWalk", "failures=${failures.size} ${failures.joinToString(" || ")}")
        assertTrue("Walkthrough failures: $failures", failures.isEmpty())
    }
}
