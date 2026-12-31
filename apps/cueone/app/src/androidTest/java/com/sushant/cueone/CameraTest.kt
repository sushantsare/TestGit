package com.sushant.cueone

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.content.ContentUris
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Rect
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle.State
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.cueone.data.CamSettings
import com.sushant.cueone.data.KeyAction
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.data.Settings
import com.sushant.cueone.data.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The camera screen used with real touches while it keeps moving. The camera is the emulator's virtual one; the
 * recordings are real files that are opened and checked. Problems are collected, so one run shows them all.
 */
@RunWith(AndroidJUnit4::class)
class CameraTest {
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val ui get() = inst.uiAutomation
    private val nm get() = app.getSystemService(NotificationManager::class.java)
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val problems = mutableListOf<String>()
    private val tablet get() = app.resources.configuration.smallestScreenWidthDp >= 600

    // ---------- eyes and fingers

    private fun find(n: AccessibilityNodeInfo?, id: String): Rect? {
        if (n == null) return null
        if (n.viewIdResourceName == id) return Rect().also(n::getBoundsInScreen)
        for (i in 0 until n.childCount) find(n.getChild(i), id)?.let { return it }
        return null
    }
    private fun at(id: String): Rect? = find(ui.rootInActiveWindow, id)
    private fun problem(what: String) {
        problems += what
        Log.i("Walk", "PROBLEM $what")
        Shots.screen("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40))
    }
    private fun check(what: String, ok: Boolean) { if (!ok) problem(what) }
    private fun shot(n: String) {
        Shots.screen("cam_$n")
        Log.i("Walk", "shot $n")
    }
    private fun until(ms: Long, test: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + ms
        while (SystemClock.uptimeMillis() < end) {
            if (test()) return true
            Thread.sleep(150)
        }
        return false
    }
    private fun wait(id: String, ms: Long = 15_000) = until(ms) { at(id) != null }.also { if (!it) problem("missing $id") }
    private fun gone(id: String, ms: Long = 20_000) = until(ms) { at(id) == null }.also { if (!it) problem("still there $id") }
    private fun touch(action: Int, down: Long, x: Float, y: Float) {
        val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }
        ui.injectInputEvent(e, true)
        e.recycle()
    }
    private fun tap(id: String, after: Long = 900): Boolean {
        if (!wait(id)) return false
        val r = at(id) ?: return false
        val t = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, t, r.exactCenterX(), r.exactCenterY())
        Thread.sleep(60)
        touch(MotionEvent.ACTION_UP, t, r.exactCenterX(), r.exactCenterY())
        Thread.sleep(after)
        return true
    }
    private fun drag(x: Float, y1: Float, y2: Float) {
        val t = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, t, x, y1)
        for (i in 1..STEPS) {
            touch(MotionEvent.ACTION_MOVE, t, x, y1 + (y2 - y1) * i / STEPS)
            Thread.sleep(16)
        }
        touch(MotionEvent.ACTION_UP, t, x, y2)
        Thread.sleep(700)
    }
    private fun key(code: Int) {
        inst.sendKeyDownUpSync(code)
        Thread.sleep(700)
    }
    private fun shell(cmd: String) {
        ui.executeShellCommand(cmd).close()
        Thread.sleep(900)
    }
    private fun open(route: String, ms: Long = 1_200) {
        scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        Thread.sleep(ms)
    }
    private fun now() = runBlocking { app.settings.flow.first() }

    // ---------- the videos

    private fun videos(): List<Uri> = app.contentResolver
        .query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Video.Media._ID), "${MediaStore.Video.Media.DISPLAY_NAME} LIKE 'CueOne %'", null, "_id DESC")!!
        .use { c -> buildList { while (c.moveToNext()) add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0))) } }

    private class Facts(val seconds: Float, val width: Int, val height: Int, val sound: Boolean) {
        override fun toString() = "${width}x$height ${seconds}s sound=$sound"
        fun shape(w: Int, h: Int) = width * h == height * w
    }

    private fun facts(u: Uri, name: String): Facts {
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
        Log.i("Walk", "video $name $f")
        m.getFrameAtTime(500_000)?.let { Shots.save("frame_$name", it) }
        m.release()
        return f
    }

    private fun record(ms: Long, counting: () -> Unit = {}, during: () -> Unit = {}): Uri? {
        val before = videos().size
        Thread.sleep(1_500)
        if (!tap("record", 0)) return null
        counting()
        if (!wait("timer", 20_000)) return null
        during()
        Thread.sleep(ms)
        tap("record", 0)
        if (!gone("timer")) return null
        until(8_000) { videos().size > before }
        Thread.sleep(700)
        val v = videos()
        check("one new video, not ${v.size - before}", v.size == before + 1)
        return v.firstOrNull()
    }

    private var id = 0L

    @Before fun ready() {
        listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).forEach { ui.grantRuntimePermission(app.packageName, it) }
        ui.serviceInfo = ui.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS }
        runBlocking {
            app.settings.setSetupDone(true)
            app.settings.setTheme(ThemeMode.LIGHT)
            app.settings.setPureBlack(false)
            app.settings.setLook(ScriptLook())
            app.settings.setCam(CamSettings())
            app.settings.setKeys(Settings.DEFAULT_KEYS)
            app.settings.setDndAsked(false)
            app.db.clearAllTables()
            id = app.db.scripts().put(MainActivity.samples(1).first())
        }
        videos().forEach { app.contentResolver.delete(it, null, null) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun tidyUp() {
        shell("settings put system font_scale 1.0")
        shell("cmd notification disallow_dnd ${app.packageName}")
    }

    @Test fun recordForReal() {
        tap("script_0")
        wait("record")
        Thread.sleep(4_000)
        shot("ready")
        // first time: the Do Not Disturb question; "Not now" records at once
        tap("record", 300)
        if (wait("dialog_no")) shot("silence_question")
        tap("dialog_no", 0)
        // Cancel leaves no video (no picture before it: that takes longer than the countdown on a slow emulator)
        tap("cancel_count")
        gone("count")
        Thread.sleep(3_500)
        check("cancel leaves no video", videos().isEmpty() && at("timer") == null)
        check("and the camera is ready again", at("record") != null)

        // vertical 9:16 with Do Not Disturb allowed
        shell("cmd notification allow_dnd ${app.packageName}")
        val first = record(2_500, counting = { shot("counting") }) {
            shot("recording")
            check("Do Not Disturb on while recording: ${nm.currentInterruptionFilter}", nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS)
            Thread.sleep(4_000)
            shot("recording_scrolled")
            at("script")?.let { drag(it.exactCenterX(), it.exactCenterY(), it.exactCenterY() + it.height() / 3f) }
            shot("recording_swiped_back")
        }
        check("Do Not Disturb off again: ${nm.currentInterruptionFilter}", nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL)
        shot("saved")
        if (first == null) {
            problem("no first video")
        } else {
            val f = facts(first, "9x16")
            check("9:16 video $f", tablet || f.shape(9, 16))
            check("long enough $f", f.seconds > 5)
            check("has sound $f", f.sound)
        }

        // options: grid and lock, zoom, then 3:4
        tap("options")
        if (wait("options_sheet")) shot("options")
        tap("opt_grid")
        if (at("options_sheet") == null) tap("options")
        tap("opt_lock")
        if (at("options_sheet") != null) key(KeyEvent.KEYCODE_BACK)
        shot("grid_locked")
        tap("zoom")
        shot("zoomed")
        option("opt_shape")
        Thread.sleep(3_500)
        shot("other_shape")
        if (now().cam.wide) record(2_500)?.let { u -> facts(u, "3x4").let { f -> check("3:4 video $f", tablet || f.shape(3, 4)) } } else problem("shape did not change")
        option("opt_shape")

        // front and back, where there are two (the emulator can have one camera: then there is no button)
        if (at("flip") != null) {
            val was = now().cam.front
            tap("flip")
            Thread.sleep(3_500)
            shot("flipped")
            check("flip changes the camera", now().cam.front != was)
            tap("flip")
            Thread.sleep(2_500)
        } else {
            Log.i("Walk", "one camera, no flip button")
        }

        // swapped, line dragged, then horizontal
        val before = at("script")
        option("opt_swap")
        Thread.sleep(1_500)
        check("swap moves the script: $before -> ${at("script")}", before != null && at("script").let { it != null && (it.left != before.left || it.top != before.top) })
        shot("swapped")
        at("drag_line")?.let { l -> drag(l.exactCenterX(), l.exactCenterY(), l.exactCenterY() + 250f) } ?: problem("no line to drag")
        shot("line_dragged")
        if (!tablet) {
            option("opt_turn")
            Thread.sleep(4_000)
            shot("horizontal")
            record(2_500) {
                shot("recording_horizontal")
                scenario.onActivity { check("cannot turn while recording", it.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LOCKED) }
                lightClock("horizontal")
            }?.let { u -> facts(u, "16x9").let { f -> check("16:9 video $f", f.shape(16, 9)) } }
            tap("options")
            shot("options_horizontal")
            tap("opt_turn")
            Thread.sleep(4_000)
            if (at("options_sheet") != null) key(KeyEvent.KEYCODE_BACK)
        }
        end()
    }

    @Test fun keysLeavingAndTheLastVideo() {
        runBlocking { app.settings.setDndAsked(true) }
        tap("script_0")
        wait("record")
        Thread.sleep(3_000)
        val pace = now().look.wpm
        key(KeyEvent.KEYCODE_VOLUME_UP)
        check("volume up is faster", now().look.wpm == pace + ScriptLook.WPM_STEP)
        runBlocking { app.settings.setKeys(mapOf(KeyEvent.KEYCODE_VOLUME_DOWN to KeyAction.RECORD)) }
        Thread.sleep(700)
        key(KeyEvent.KEYCODE_VOLUME_DOWN)
        if (wait("timer", 20_000)) {
            Thread.sleep(2_500)
            key(KeyEvent.KEYCODE_VOLUME_DOWN)
            gone("timer")
        }
        until(8_000) { videos().size == 1 }
        check("a key records and stops: ${videos().size}", videos().size == 1)

        // a remote that sends Enter, right after a touch: Android would swallow the first one
        runBlocking { app.settings.setKeys(mapOf(KeyEvent.KEYCODE_ENTER to KeyAction.RECORD)) }
        Thread.sleep(1_500)
        tap("zoom")
        val had = videos().size
        key(KeyEvent.KEYCODE_ENTER)
        if (wait("timer", 20_000)) {
            Thread.sleep(2_500)
            at("script")?.let { drag(it.exactCenterX(), it.exactCenterY(), it.exactCenterY() + 100f) }
            key(KeyEvent.KEYCODE_ENTER)
            gone("timer")
        }
        until(8_000) { videos().size == had + 1 }
        check("Enter from a remote records and stops", videos().size == had + 1)

        // leaving the app while recording keeps the video
        Thread.sleep(1_500)
        tap("record", 0)
        if (wait("timer", 20_000)) {
            Thread.sleep(3_000)
            scenario.moveToState(State.CREATED)
            until(10_000) { videos().size == 3 }
            Thread.sleep(1_500)
            scenario.moveToState(State.RESUMED)
            Thread.sleep(4_000)
        }
        check("video kept when the app is left: ${videos().size}", videos().size == 3)
        videos().firstOrNull()?.let { u -> facts(u, "left").let { check("and it plays $it", it.seconds > 1) } }
        wait("record")
        shot("after_leaving")

        // last video: play, delete
        tap("last_video")
        if (wait("video_screen")) {
            Thread.sleep(1_500)
            shot("video")
            lightClock("last video")
            tap("play")
            shot("video_playing")
            tap("delete_video")
            shot("video_delete")
            tap("dialog_yes")
            until(8_000) { videos().size == 2 }
            check("video deleted", videos().size == 2)
            check("back on the camera", wait("camera"))
        }
        end()
    }

    @Test fun bigLettersAndPureBlack() {
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f")
            scenario.recreate()
            open("camera/$id", 4_000)
            shot("font$f")
            tap("options")
            shot("font${f}_options")
            key(KeyEvent.KEYCODE_BACK)
        }
        shell("settings put system font_scale 1.0")
        runBlocking {
            app.settings.setTheme(ThemeMode.DARK)
            app.settings.setPureBlack(true)
        }
        scenario.recreate()
        for (r in listOf("home", "edit/$id", "settings", "script", "colours", "keys", "theme", "about", "camera/$id")) {
            open(r, 2_000)
            shot("black_${r.substringBefore('/')}")
        }
        end()
    }

    /** White clock and battery on the black screen, although the theme is light. */
    private fun lightClock(where: String) = scenario.onActivity { check("clock can be read, $where", !WindowCompat.getInsetsController(it.window, it.window.decorView).isAppearanceLightStatusBars) }

    private fun option(tag: String) {
        if (at("options_sheet") == null) tap("options")
        tap(tag)
        if (at("options_sheet") != null) key(KeyEvent.KEYCODE_BACK)
    }

    private fun end() {
        scenario.close()
        assertTrue("Problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private companion object { const val STEPS = 12 }
}
