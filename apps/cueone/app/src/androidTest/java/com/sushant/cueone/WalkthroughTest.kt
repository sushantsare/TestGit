package com.sushant.cueone

import android.Manifest
import android.app.NotificationManager
import android.content.ContentUris
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.Lifecycle.State
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.cueone.data.CamSettings
import com.sushant.cueone.data.KeyAction
import com.sushant.cueone.data.ScriptFile
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.data.Settings
import com.sushant.cueone.data.ThemeMode
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Uses the app like he does and saves a picture of every screen. Problems are collected, so one run shows them all.
 * The camera is the emulator's virtual one; the recordings are real files that are opened and checked.
 */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val problems = mutableListOf<String>()
    private val tablet get() = app.resources.configuration.smallestScreenWidthDp >= 600

    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun problem(what: String) {
        problems += what
        Log.i("Walk", "PROBLEM $what")
        Shots.screen("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40))
    }
    private fun shot(n: String) {
        Shots.screen(n)
        Log.i("Walk", "shot $n")
    }
    private fun waitTag(tag: String, ms: Long = 10_000): Boolean = runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess.also { if (!it) problem("missing $tag") }
    private fun gone(tag: String, ms: Long = 10_000) = runCatching { compose.waitUntil(ms) { !has(tag) } }.isSuccess.also { if (!it) problem("still there $tag") }
    private fun check(what: String, ok: Boolean) { if (!ok) problem(what) }
    private fun settle(ms: Long = 700) {
        Thread.sleep(ms)
        compose.waitForIdle()
    }
    private fun click(tag: String) {
        if (!waitTag(tag)) return
        runCatching { compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }.onFailure { problem("click $tag: ${it.message?.take(60)}") }
        settle()
    }
    private fun back() {
        inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        settle()
    }
    private fun toList() { repeat(3) { if (!has("add") && !has("no_scripts")) back() } }
    private fun key(code: Int) {
        inst.sendKeyDownUpSync(code)
        settle(400)
    }
    private fun shell(cmd: String) {
        inst.uiAutomation.executeShellCommand(cmd).close()
        Thread.sleep(700)
    }
    private fun open(route: String) {
        scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        settle(1_000)
    }
    private fun now() = runBlocking { app.settings.flow.first() }

    private fun videos(): List<Uri> = app.contentResolver
        .query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Video.Media._ID), "${MediaStore.Video.Media.DISPLAY_NAME} LIKE 'CueOne %'", null, "_id DESC")!!
        .use { c -> buildList { while (c.moveToNext()) add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0))) } }

    private class Facts(val seconds: Float, val width: Int, val height: Int, val sound: Boolean) {
        override fun toString() = "${width}x$height ${seconds}s sound=$sound"
    }

    private fun facts(u: Uri): Facts {
        val m = MediaMetadataRetriever()
        m.setDataSource(app, u)
        fun i(k: Int) = m.extractMetadata(k)?.toIntOrNull() ?: 0
        val turned = i(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0
        val w = i(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val h = i(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        val x = MediaExtractor().apply { setDataSource(app, u, null) }
        val sound = (0 until x.trackCount).any { x.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/") }
        x.release()
        val f = Facts(i(MediaMetadataRetriever.METADATA_KEY_DURATION) / 1000f, if (turned) h else w, if (turned) w else h, sound)
        Log.i("Walk", "video $f")
        m.getFrameAtTime(500_000)?.let { Shots.save("frame_${f.width}x${f.height}", it) }
        m.release()
        return f
    }

    /** Records for [ms] and gives back the new video. */
    private fun record(ms: Long, during: () -> Unit = {}): Uri? {
        val before = videos().size
        if (!waitTag("record", 15_000)) return null
        settle(1_500)
        compose.onNodeWithTag("record").performClick()
        if (!waitTag("timer", 20_000)) return null
        during()
        Thread.sleep(ms)
        compose.onNodeWithTag("record").performClick()
        if (!gone("timer", 20_000)) return null
        settle(1_500)
        val v = videos()
        check("one new video, not ${v.size - before}", v.size == before + 1)
        return v.firstOrNull()
    }

    @Before fun fresh() {
        runBlocking {
            app.settings.setSetupDone(false)
            app.settings.setTheme(ThemeMode.LIGHT)
            app.settings.setPureBlack(false)
            app.settings.setLook(ScriptLook())
            app.settings.setCam(CamSettings())
            app.settings.setKeys(Settings.DEFAULT_KEYS)
            app.settings.setDndAsked(false)
            app.db.clearAllTables()
        }
    }

    @After fun tidyUp() {
        shell("settings put system font_scale 1.0")
        shell("cmd notification disallow_dnd ${app.packageName}")
    }

    private fun grant() = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).forEach { inst.uiAutomation.grantRuntimePermission(app.packageName, it) }

    @Test fun guideThenFirstScript() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitTag("step_count", 12_000)
        shot("guide_1")
        click("setup_next")
        grant() // what tapping "Allow" in Android's own window does
        scenario.moveToState(State.STARTED)
        scenario.moveToState(State.RESUMED)
        settle()
        shot("guide_2")
        click("setup_next")
        click("guide_manual")
        check("manual saved", !now().look.auto)
        shot("guide_3")
        click("guide_auto")
        click("setup_next")
        click("pair_2")
        check("pair saved", now().look.text == 0xFFFFE45C.toInt())
        shot("guide_4")
        click("pair_0")
        click("setup_next")
        click("theme_2")
        click("pure_black")
        shot("guide_5_black")
        click("theme_1")
        back()
        shot("guide_back")
        click("setup_next")
        click("setup_next")

        waitTag("no_scripts")
        shot("scripts_empty")
        click("empty_type")
        shot("edit_empty")
        compose.onNodeWithTag("field_title").performTextInput("Naya script")
        compose.onNodeWithTag("field_body").performTextInput("Doston, yeh pehla script hai. आज हम बात करेंगे।")
        settle(1_200)
        shot("edit_typed")
        toList()
        waitTag("script_0")
        shot("scripts_one")
        val saved = runBlocking { app.db.scripts().observeRows().first() }
        check("script saved by itself: $saved", saved.size == 1 && saved[0].title == "Naya script" && saved[0].words == 9)
        // an empty new script leaves nothing behind
        click("add")
        shot("scripts_add_open")
        click("add_type")
        waitTag("field_title")
        toList()
        check("empty script not kept", runBlocking { app.db.scripts().count() } == 1)
        // edit, delete, undo, swipe the message away
        click("more_0")
        shot("script_menu")
        click("edit")
        waitTag("field_title")
        toList()
        click("more_0")
        click("delete")
        shot("script_deleted")
        runCatching { compose.onAllNodesWithText(app.getString(R.string.undo)).onFirst().performClick() }.onFailure { problem("no Undo") }
        settle()
        check("undo brings it back", runBlocking { app.db.scripts().count() } == 1)
        click("more_0")
        click("delete")
        runCatching { compose.onNodeWithTag("snackbar").performTouchInput { swipeRight() } }.onFailure { problem("no message to swipe") }
        gone("snackbar", 4_000)
        check("swiping is not undo", runBlocking { app.db.scripts().count() } == 0)
        finish()
    }

    @Test fun recordForReal() {
        grant()
        runBlocking {
            app.settings.setSetupDone(true)
            app.db.scripts().put(MainActivity.samples(1).first())
        }
        videos().forEach { app.contentResolver.delete(it, null, null) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        click("script_0")
        waitTag("record", 15_000)
        settle(3_000)
        shot("camera_ready")
        // first time: the Do Not Disturb question; "Not now" records at once
        compose.onNodeWithTag("record").performClick()
        waitTag("dialog_no")
        shot("silence_question")
        compose.onNodeWithTag("dialog_no").performClick()
        if (waitTag("count")) {
            shot("counting")
            // Cancel leaves no video
            runCatching { compose.onNodeWithTag("cancel_count").performClick() }.onFailure { problem("cancel came too late") }
        }
        gone("count")
        settle(2_000)
        check("cancel leaves no video", videos().isEmpty())

        // vertical 9:16 with Do Not Disturb allowed
        shell("cmd notification allow_dnd ${app.packageName}")
        val nm = app.getSystemService(NotificationManager::class.java)
        val first = record(3_000) {
            shot("recording")
            check("Do Not Disturb on while recording: ${nm.currentInterruptionFilter}", nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS)
            Thread.sleep(2_000)
            shot("recording_scrolled")
            compose.onNodeWithTag("script").performTouchInput { swipeDown(startY = centerY, endY = centerY + 200f) }
            settle()
            shot("recording_swiped_back")
        }
        check("Do Not Disturb off again: ${nm.currentInterruptionFilter}", nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL)
        shot("saved")
        if (first == null) {
            problem("no first video")
        } else {
            val f = facts(first)
            check("9:16 video $f", tablet || f.height * 9 == f.width * 16)
            check("long enough $f", f.seconds > 4)
            check("has sound $f", f.sound)
        }

        // options, 3:4
        click("options")
        shot("options")
        click("opt_grid")
        click("opt_lock")
        back()
        shot("camera_grid_locked")
        click("zoom")
        click("options")
        click("opt_shape")
        back()
        settle(3_000)
        shot("camera_3x4")
        if (now().cam.wide) record(2_500)?.let { u -> facts(u).let { f -> check("3:4 video $f", tablet || f.height * 3 == f.width * 4) } } else Log.i("Walk", "this camera has no 3:4")
        runBlocking { app.settings.setCam(now().cam.copy(wide = false)) }
        settle(2_000)

        // swapped, then horizontal
        click("options")
        click("opt_swap")
        settle(1_500)
        shot("camera_swapped")
        if (!tablet) {
            click("options")
            click("opt_turn")
            settle(4_000)
            shot("camera_horizontal")
            record(2_500) {
                shot("recording_horizontal")
                scenario.onActivity { check("cannot turn while recording", it.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED) }
            }?.let { u -> facts(u).let { f -> check("16:9 video $f", f.width * 9 == f.height * 16) } }
            click("options")
            shot("options_horizontal")
            click("opt_turn")
            settle(3_000)
        }

        // keys: faster by default, then one that records
        val pace = now().look.wpm
        key(KeyEvent.KEYCODE_VOLUME_UP)
        check("volume up is faster", now().look.wpm == pace + ScriptLook.WPM_STEP)
        runBlocking { app.settings.setKeys(mapOf(KeyEvent.KEYCODE_VOLUME_DOWN to KeyAction.RECORD)) }
        settle()
        val n = videos().size
        key(KeyEvent.KEYCODE_VOLUME_DOWN)
        if (waitTag("timer", 20_000)) {
            Thread.sleep(2_000)
            key(KeyEvent.KEYCODE_VOLUME_DOWN)
            gone("timer", 20_000)
        }
        settle(1_500)
        check("a key records and stops", videos().size == n + 1)

        // leaving the app while recording keeps the video
        val m = videos().size
        settle(1_500)
        compose.onNodeWithTag("record").performClick()
        if (waitTag("timer", 20_000)) {
            Thread.sleep(2_500)
            scenario.moveToState(State.CREATED)
            Thread.sleep(2_500)
            scenario.moveToState(State.RESUMED)
            settle(3_000)
        }
        check("video kept when the app is left", videos().size == m + 1)
        videos().firstOrNull()?.let { u -> facts(u).let { check("and it plays $it", it.seconds > 1) } }
        check("camera is back", has("record"))
        shot("camera_after_leaving")

        // last video: play, delete
        click("last_video")
        waitTag("video_screen")
        settle(1_500)
        shot("video")
        click("play")
        settle(1_000)
        shot("video_playing")
        val k = videos().size
        click("delete_video")
        shot("video_delete")
        click("dialog_yes")
        settle(1_500)
        check("video deleted", videos().size == k - 1)
        check("back on the camera", has("camera"))
        finish()
    }

    @Test fun settingsAndLooks() {
        grant()
        runBlocking {
            app.settings.setSetupDone(true)
            app.db.scripts().putAll(MainActivity.samples(12))
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitTag("script_list")
        shot("scripts_light")
        click("open_settings")
        shot("settings_light")
        listOf("resolution", "fps", "microphone").forEach {
            click(it)
            waitTag("choices")
            shot(it)
            click("choice_0")
            gone("choices")
        }
        click("open_script")
        shot("look")
        click("scroll_1")
        check("manual", !now().look.auto)
        shot("look_manual")
        click("scroll_0")
        runCatching { compose.onNodeWithTag("slider_size").performScrollTo().performTouchInput { swipeRight() } }.onFailure { problem("size slider") }
        settle()
        check("size slider saves ${now().look.size}", now().look.size == ScriptLook.SIZE.last)
        shot("look_big")
        click("own_colours")
        shot("colours")
        click("text_1")
        click("back_2")
        check("colours saved", now().look.text == 0xFFFFE9A8.toInt() && now().look.back == 0xFF10233A.toInt())
        shot("colours_picked")
        runCatching { compose.onNodeWithTag("slider_text_hue").performScrollTo().performTouchInput { swipeRight() } }.onFailure { problem("hue slider") }
        settle()
        shot("colours_hue")
        back()
        back()
        click("open_keys")
        shot("keys")
        click("key_0")
        waitTag("choices")
        shot("key_choices")
        click("choice_4")
        check("key saved", now().keys[KeyEvent.KEYCODE_VOLUME_UP] == KeyAction.BACK_LINE)
        click("add_button")
        waitTag("learn_cancel")
        shot("press_a_button")
        key(KeyEvent.KEYCODE_ENTER)
        waitTag("choices")
        click("choice_0")
        shot("keys_remote")
        check("remote button added", now().keys.size == 3)
        back()
        click("open_theme")
        click("theme_2")
        shot("theme_dark")
        click("pure_black")
        shot("theme_black")
        back()
        shot("settings_black")
        back()
        shot("scripts_black")
        open("about")
        shot("about")
        repeat(5) { click("about_version") }
        if (waitTag("diag_export")) shot("diagnostics")
        runBlocking { app.settings.setTheme(ThemeMode.LIGHT) }
        val id = runBlocking { app.db.scripts().observeRows().first().first().id }
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f")
            scenario.recreate()
            settle(1_500)
            listOf("home", "edit/$id", "settings", "script", "colours", "keys", "theme", "about", "camera/$id").forEach { r ->
                open(r)
                if (r.startsWith("camera")) settle(2_500)
                shot("font${f}_${r.substringBefore('/')}")
            }
        }
        finish()
    }

    @Test fun files() {
        val dir = File(app.cacheDir, "t").apply { mkdirs() }
        val docx = File(dir, "My_script.docx")
        ZipOutputStream(docx.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("[Content_Types].xml"))
            z.write("<x/>".toByteArray())
            z.closeEntry()
            z.putNextEntry(ZipEntry("word/document.xml"))
            z.write(DOCX.toByteArray())
            z.closeEntry()
        }
        assertEquals("Doston, नमस्ते\nLine & two", (ScriptFile.read(app, Uri.fromFile(docx)) as ScriptFile.Result.Ok).body)
        val pdf = File(dir, "a.pdf")
        android.graphics.pdf.PdfDocument().apply {
            val p = startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(400, 400, 1).create())
            p.canvas.drawText("Hello from a PDF", 40f, 80f, android.graphics.Paint().apply { textSize = 20f })
            finishPage(p)
            pdf.outputStream().use { writeTo(it) }
            close()
        }
        val r = ScriptFile.read(app, Uri.fromFile(pdf))
        assertTrue("pdf: $r", r is ScriptFile.Result.Ok && r.body.contains("Hello from a PDF"))
        val old = File(dir, "old.doc").apply { writeBytes(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 1, 2)) }
        assertEquals(ScriptFile.Result.Failed(ScriptFile.Problem.OLD_WORD), ScriptFile.read(app, Uri.fromFile(old)))
        val empty = File(dir, "e.txt").apply { writeText("  \n ") }
        assertEquals(ScriptFile.Result.Failed(ScriptFile.Problem.NO_TEXT), ScriptFile.read(app, Uri.fromFile(empty)))
        val broken = File(dir, "b.docx").apply { writeBytes(docx.readBytes().copyOf(60)) }
        assertTrue(ScriptFile.read(app, Uri.fromFile(broken)) is ScriptFile.Result.Failed)
    }

    private fun finish() {
        scenario.close()
        assertTrue("Problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private companion object {
        const val DOCX = """<?xml version="1.0"?><w:document xmlns:w="w"><w:body><w:p><w:r><w:t>Doston, </w:t></w:r><w:r><w:t>नमस्ते</w:t></w:r></w:p><w:p><w:r><w:t>Line &amp; two</w:t></w:r></w:p></w:body></w:document>"""
    }
}
