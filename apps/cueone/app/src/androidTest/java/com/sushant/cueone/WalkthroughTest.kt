package com.sushant.cueone

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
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
 * The camera screen is in [CameraTest]: its sound level never rests, and this kind of test waits for a still screen.
 */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val problems = mutableListOf<String>()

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
        runCatching { compose.onNodeWithTag("slider_size").performScrollTo().performTouchInput { slide() } }.onFailure { problem("size slider") }
        settle()
        check("size slider saves ${now().look.size}", now().look.size == ScriptLook.SIZE.last)
        shot("look_big")
        click("own_colours")
        shot("colours")
        click("text_1")
        click("back_2")
        check("colours saved", now().look.text == 0xFFFFE9A8.toInt() && now().look.back == 0xFF10233A.toInt())
        shot("colours_picked")
        runCatching { compose.onNodeWithTag("slider_text_hue").performScrollTo().performTouchInput { slide() } }.onFailure { problem("hue slider") }
        settle()
        check("hue changes the text colour", now().look.text != 0xFFFFE9A8.toInt())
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
            listOf("home", "edit/$id", "settings", "script", "colours", "keys", "theme", "about").forEach { r ->
                open(r)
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

    /** Google's slider reports 10 dp more on each side than it can be touched, so start inside. */
    private fun TouchInjectionScope.slide() = swipe(center.copy(x = width * 0.05f), center.copy(x = width - 1f), 400)

    private fun finish() {
        scenario.close()
        assertTrue("Problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private companion object {
        const val DOCX = """<?xml version="1.0"?><w:document xmlns:w="w"><w:body><w:p><w:r><w:t>Doston, </w:t></w:r><w:r><w:t>नमस्ते</w:t></w:r></w:p><w:p><w:r><w:t>Line &amp; two</w:t></w:r></w:p></w:body></w:document>"""
    }
}
