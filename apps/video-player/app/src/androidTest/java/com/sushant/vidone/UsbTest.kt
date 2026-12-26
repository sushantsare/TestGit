package com.sushant.vidone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.vidone.data.UsbKey
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Item 16, with Android's own virtual disk standing in for a pen drive: the card appears, folders and videos open,
 * a video plays with its subtitles, and pulling the drive out while it plays keeps the place and closes the player.
 * Then the same drive again the way phones that hide it work: through Android's folder access.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class UsbTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<VpApp>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val problems = mutableListOf<String>()
    private fun log(m: String) = Log.i("Walk", "USB $m")
    private fun problem(m: String) { problems += m; log("PROBLEM $m"); shot("PROBLEM") }
    private fun sh(cmd: String): String = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(cmd)).use { String(it.readBytes()) }.trim()
    private fun until(ms: Long, f: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { if (runCatching(f).getOrDefault(false)) return true; Thread.sleep(150) }
        return false
    }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun click(tag: String) {
        if (!until(10_000) { has(tag) }) { problem("missing $tag"); return }
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performClick(); compose.waitForIdle(); Thread.sleep(900)
    }
    private var shots = 0
    private fun shot(name: String) {
        runCatching {
            Thread.sleep(500)
            val bmp = inst.uiAutomation.takeScreenshot() ?: return
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "usb_%02d_%s.png".format(++shots, name)); put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
            }
            val uri = app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            app.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Taps the first node on screen (any app) whose text matches. */
    private fun tapText(vararg texts: String, ms: Long = 6_000): Boolean = until(ms) {
        val root = inst.uiAutomation.rootInActiveWindow ?: return@until false
        root.findAccessibilityNodeInfosByText("Wait").firstOrNull { it.text?.toString() == "Wait" }?.let { w -> generateSequence(w) { it.parent }.firstOrNull { it.isClickable }?.performAction(AccessibilityNodeInfo.ACTION_CLICK); Thread.sleep(800) }
        val n = texts.firstNotNullOfOrNull { t -> root.findAccessibilityNodeInfosByText(t).firstOrNull { it.text?.toString().equals(t, ignoreCase = true) } } ?: return@until false
        var c: AccessibilityNodeInfo? = n
        while (c != null && !c.isClickable) c = c.parent
        (c?.isEnabled == true && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)).also { if (it) Thread.sleep(1_200) }
    }

    @Test fun penDrive() {
        val pkg = app.packageName
        sh("appops set $pkg MANAGE_EXTERNAL_STORAGE allow")
        runBlocking { app.prefs.set { it.copy(setupDone = true, fadeIn = false) } }
        sh("sm set-virtual-disk true")
        var disk = ""
        until(20_000) { disk = sh("sm list-disks").lines().firstOrNull { it.startsWith("disk:") }.orEmpty(); disk.isNotEmpty() }
        log("disk=$disk")
        assumeTrue("this emulator has no virtual disk", disk.isNotEmpty())
        try {
            sh("sm partition $disk public")
            if (!until(40_000) { app.usb.refresh(); Thread.sleep(500); app.usb.drives.value.isNotEmpty() }) {
                log("volumes=${sh("sm list-volumes all")}"); problem("the drive never showed up"); return
            }
            val d = app.usb.drives.value.first()
            log("drive id=${d.id} name=${d.name} dir=${d.dir} free=${d.free} total=${d.total}")
            val root = d.dir ?: File("/storage/${d.id}")
            val lectures = File(root, "Lectures").apply { mkdirs() }
            listOf("Lecture 1 - Intro.mp4", "Lecture 1 - Intro.srt", "Lecture 2 - AC3 audio.mkv").forEach { n -> inst.context.assets.open(n).use { i -> File(lectures, n).outputStream().use { i.copyTo(it) } } }
            inst.context.assets.open("formats/wmv2-wma2.wmv").use { i -> File(root, "Old clip.wmv").outputStream().use { i.copyTo(it) } }
            File(root, "notes.txt").writeText("not a video")

            ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use {
                if (!until(10_000) { has("usb_card") }) problem("no USB card on the home screen")
                if (!until(15_000) { !app.repo.scanning.value && app.repo.library.value.videos.none { v -> v.key.startsWith("/storage/${d.id}/") } }) problem("the drive's videos are in the normal library as well")
                shot("home_card")
                click("usb_card")
                if (!until(8_000) { has("video:Old clip.wmv") }) problem("video on the drive not listed")
                if (has("usbdir:Alarms")) problem("empty folders of the drive are listed")
                Thread.sleep(2_500); shot("drive_root")
                click("usbdir:Lectures"); until(8_000) { has("video:Lecture 2 - AC3 audio.mkv") }; Thread.sleep(2_000); shot("drive_folder")
                click("videoMenu:Lecture 1 - Intro.mp4"); shot("drive_video_menu")
                listOf("menu:play", "menu:share", "menu:watched", "menu:details").forEach { t -> if (!has(t)) problem("USB menu misses $t") }
                listOf("menu:rename", "menu:move", "menu:hide", "menu:delete").forEach { t -> if (has(t)) problem("USB menu offers $t") }
                click("menu:play")
                if (!until(10_000) { app.engine.ui.value.let { u -> u.isPlaying && u.positionMs > 500 } }) problem("the drive's video doesn't play: ${app.engine.ui.value.error}")
                if (!until(4_000) { app.engine.ui.value.externalSubs.isNotEmpty() }) problem("subtitles beside the drive's video not found")
                if (app.engine.ui.value.count != 2) problem("queue is ${app.engine.ui.value.count}, not the folder's 2 videos")
                shot("drive_playing")
                // pull it out while playing
                val key = app.engine.ui.value.item?.key.orEmpty()
                val vol = sh("sm list-volumes public").lines().firstOrNull { l -> d.id in l }?.substringBefore(' ').orEmpty()
                sh("sm unmount $vol")
                if (!until(12_000) { !has("playerSurface") && app.usb.drives.value.isEmpty() }) problem("the player stayed open after the drive was pulled out")
                Thread.sleep(700); shot("drive_removed")
                val saved = runBlocking { app.db.dao().state(key) }
                if (saved == null || !UsbKey.isUsb(saved.key)) problem("the place in the drive's video was not saved")
                it.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, "home").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
                Thread.sleep(1_000)
                if (has("resume_fab")) { click("resume_fab"); shot("drive_missing_message"); if (has("playerSurface")) problem("opened a video whose drive is out") }

                // plugged in again, the folder hidden by the phone: Android's folder access
                app.usb.hideDirs = true
                sh("sm mount $vol")
                if (!until(20_000) { app.usb.refresh(); Thread.sleep(400); has("usb_card") }) { problem("the drive didn't come back after replugging"); return@use }
                click("usb_card"); if (!until(5_000) { has("empty_action") }) problem("no Allow page for a hidden drive")
                shot("drive_allow")
                click("empty_action"); Thread.sleep(2_500); shot("drive_android_picker")
                var ok = tapText("USE THIS FOLDER", "Use this folder", ms = 4_000)
                if (!ok) { ok = tapText("Lectures", ms = 12_000); Thread.sleep(1_500); ok = ok && tapText("USE THIS FOLDER", "Use this folder", ms = 12_000) }
                val allowed = ok && tapText("ALLOW", "Allow")
                log("folder access picker: use=$ok allow=$allowed grants=${app.contentResolver.persistedUriPermissions.map { p -> p.uri }}")
                if (allowed) {
                    if (!until(8_000) { has("usbdir:Lectures") || has("video:Lecture 1 - Intro.mp4") }) problem("nothing listed through Android's folder access")
                    shot("drive_through_access")
                    if (has("usbdir:Lectures")) click("usbdir:Lectures")
                    click("video:Lecture 1 - Intro.mp4")
                    if (!until(10_000) { app.engine.ui.value.let { u -> u.isPlaying && u.positionMs > 300 } }) problem("doesn't play through Android's folder access: ${app.engine.ui.value.error}")
                    if (!until(4_000) { app.engine.ui.value.externalSubs.isNotEmpty() }) problem("no subtitles through Android's folder access")
                } else {
                    problem("could not give folder access in the test")
                }
            }
        } finally {
            app.usb.hideDirs = false
            sh("sm set-virtual-disk false")
            runBlocking { app.db.clearAllTables() }
        }
        assertTrue("USB problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }
}
