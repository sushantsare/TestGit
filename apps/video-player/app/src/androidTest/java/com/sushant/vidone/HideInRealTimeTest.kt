package com.sushant.vidone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * His 1.3.0 bug: after a pinch the side bar never went away. Real fingers (injected touches) and the real clock, no
 * compose test rule: the zoom number, the brightness bar and the volume bar must each show and then leave by themselves.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class HideInRealTimeTest {
    private val app get() = ApplicationProvider.getApplicationContext<VpApp>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()

    private var shots = 0
    private fun screen(name: String): Bitmap {
        val b = inst.uiAutomation.takeScreenshot()!!
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "rt_%02d_%s.png".format(++shots, name)); put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
        }
        app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)?.let { u -> app.contentResolver.openOutputStream(u)?.use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return b.copy(Bitmap.Config.ARGB_8888, false)
    }

    /** Pixels that differ between two screenshots in an area given in fractions of the screen. */
    private fun changed(a: Bitmap, b: Bitmap, x0: Float, x1: Float): Int {
        var n = 0
        for (x in (a.width * x0).toInt() until (a.width * x1).toInt() step 2) {
            for (y in (a.height * 0.25f).toInt() until (a.height * 0.6f).toInt() step 2) {
                val p = a.getPixel(x, y); val q = b.getPixel(x, y)
                if (abs(Color.red(p) - Color.red(q)) + abs(Color.green(p) - Color.green(q)) + abs(Color.blue(p) - Color.blue(q)) > 60) n++
            }
        }
        return n
    }

    private fun send(action: Int, down: Long, pts: List<Pair<Float, Float>>) {
        val props = Array(pts.size) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(pts.size) { i -> MotionEvent.PointerCoords().apply { x = pts[i].first; y = pts[i].second; pressure = 1f; size = 1f } }
        val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, pts.size, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        inst.uiAutomation.injectInputEvent(e, true); e.recycle()
    }

    private fun swipeUp(x: Float, h: Int, name: String): Bitmap {
        val t = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_DOWN, t, listOf(x to h * 0.7f))
        for (i in 1..12) { send(MotionEvent.ACTION_MOVE, t, listOf(x to h * (0.7f - i * 0.02f))); Thread.sleep(20) }
        Thread.sleep(500); val seen = screen("$name during")
        send(MotionEvent.ACTION_UP, t, listOf(x to h * 0.46f))
        return seen
    }

    /** [drift]: the first finger already slides sideways before the second lands; [wait]: it rests that long first. */
    private fun pinch(w: Int, h: Int, name: String, drift: Boolean = false, wait: Long = 0): Bitmap {
        val t = SystemClock.uptimeMillis(); val y = h / 2f; val c = w / 2f
        fun p(d: Float) = listOf(c - d to y, c + d to y)
        send(MotionEvent.ACTION_DOWN, t, p(if (drift) 60f else 120f).take(1))
        if (drift) for (i in 1..6) { send(MotionEvent.ACTION_MOVE, t, p(60f + i * 10).take(1)); Thread.sleep(20) }
        Thread.sleep(wait)
        send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), t, p(120f))
        for (i in 1..12) { send(MotionEvent.ACTION_MOVE, t, p(120f + i * 8)); Thread.sleep(20) }
        Thread.sleep(500); val seen = screen("$name during")
        send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), t, p(216f))
        send(MotionEvent.ACTION_UP, t, p(216f).take(1))
        return seen
    }

    @Test fun nothingStaysOnTheVideo() {
        inst.uiAutomation.executeShellCommand("appops set ${app.packageName} MANAGE_EXTERNAL_STORAGE allow").close()
        inst.uiAutomation.executeShellCommand("settings put secure immersive_mode_confirmations confirmed").close(); Thread.sleep(800) // the system's own hint would cover the middle
        runBlocking { app.prefs.set { it.copy(setupDone = true) } }
        val f = File(Environment.getExternalStorageDirectory(), "Movies/pinch.mp4")
        inst.context.assets.open("Lecture 1 - Intro.mp4").use { i -> f.outputStream().use { i.copyTo(it) } }
        val problems = ArrayList<String>()
        val i = Intent(app, PlayerActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(Uri.fromFile(f), "video/mp4").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<PlayerActivity>(i).use { sc ->
            inst.runOnMainSync { app.engine.setRepeatOne(true) }
            Thread.sleep(5_000)
            var w = 0; var h = 0
            sc.onActivity { a -> w = a.window.decorView.width; h = a.window.decorView.height }
            inst.runOnMainSync { app.engine.pause() } // a still picture: only the number or the bar can change it
            Thread.sleep(1_500)
            val at = app.engine.ui.value.positionMs
            data class Step(val name: String, val x0: Float, val x1: Float, val act: () -> Bitmap)
            listOf(
                Step("zoom", 0.4f, 0.6f) { pinch(w, h, "zoom") },
                Step("brightness", 0f, 0.2f) { swipeUp(w * 0.25f, h, "brightness") },
                Step("volume", 0.8f, 1f) { swipeUp(w * 0.75f, h, "volume") },
                Step("zoom late finger", 0.4f, 0.6f) { pinch(w, h, "zoom_late", drift = true) },
                Step("zoom after resting", 0.4f, 0.6f) { pinch(w, h, "zoom_rest", wait = 700) },
            ).forEach { s ->
                val during = s.act(); Thread.sleep(2_200)
                val after = screen("${s.name} after"); Thread.sleep(1_500); val later = screen("${s.name} later")
                val gone = changed(during, after, s.x0, s.x1); val calm = changed(after, later, s.x0, s.x1)
                Log.i("Walk", "REALTIME ${s.name} left the screen: $gone pixels changed, then $calm")
                if (gone < 150) problems += "${s.name} is still on the screen 2 s after the fingers lifted ($gone)"
                if (calm > 50) problems += "${s.name}: the screen still changes later ($calm)"
            }
            if (abs(app.engine.ui.value.positionMs - at) > 500) problems += "pinching moved the video from $at to ${app.engine.ui.value.positionMs}"
        }
        inst.runOnMainSync { app.engine.setRepeatOne(false); app.engine.setBoost(100) }
        f.delete(); runBlocking { app.db.clearAllTables() }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
