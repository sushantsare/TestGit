package com.sushant.vidone

import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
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

    /** Every "135%" on screen right now. */
    private fun percents(): List<String> {
        val out = ArrayList<String>()
        fun walk(n: AccessibilityNodeInfo?) { n ?: return; n.text?.toString()?.let { if (Regex("\\d+%").containsMatchIn(it)) out += it }; for (i in 0 until n.childCount) walk(n.getChild(i)) }
        walk(inst.uiAutomation.rootInActiveWindow)
        return out
    }

    private fun send(action: Int, down: Long, pts: List<Pair<Float, Float>>) {
        val props = Array(pts.size) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(pts.size) { i -> MotionEvent.PointerCoords().apply { x = pts[i].first; y = pts[i].second; pressure = 1f; size = 1f } }
        val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, pts.size, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        inst.uiAutomation.injectInputEvent(e, true); e.recycle()
    }

    private fun swipeUp(x: Float, h: Int): List<String> {
        val t = SystemClock.uptimeMillis(); var seen = emptyList<String>()
        send(MotionEvent.ACTION_DOWN, t, listOf(x to h * 0.7f))
        for (i in 1..12) { send(MotionEvent.ACTION_MOVE, t, listOf(x to h * (0.7f - i * 0.02f))); Thread.sleep(20) }
        Thread.sleep(300); seen = percents()
        send(MotionEvent.ACTION_UP, t, listOf(x to h * 0.46f))
        return seen
    }

    private fun pinch(w: Int, h: Int): List<String> {
        val t = SystemClock.uptimeMillis(); val y = h / 2f; val c = w / 2f
        fun p(d: Float) = listOf(c - d to y, c + d to y)
        send(MotionEvent.ACTION_DOWN, t, p(120f).take(1))
        send(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), t, p(120f))
        for (i in 1..12) { send(MotionEvent.ACTION_MOVE, t, p(120f + i * 8)); Thread.sleep(20) }
        Thread.sleep(300); val seen = percents()
        send(MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), t, p(216f))
        send(MotionEvent.ACTION_UP, t, p(216f).take(1))
        return seen
    }

    @Test fun nothingStaysOnTheVideo() {
        inst.uiAutomation.executeShellCommand("appops set ${app.packageName} MANAGE_EXTERNAL_STORAGE allow").close(); Thread.sleep(800)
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
            listOf<Pair<String, () -> List<String>>>("zoom" to { pinch(w, h) }, "brightness" to { swipeUp(w * 0.25f, h) }, "volume" to { swipeUp(w * 0.75f, h) }, "zoom again" to { pinch(w, h) }).forEach { (name, act) ->
                val during = act(); Thread.sleep(2_200); val after = percents()
                Log.i("Walk", "REALTIME $name during=$during after=$after")
                if (during.size != 1) problems += "$name shows $during"
                if (after.isNotEmpty()) problems += "$name stays: $after"
            }
        }
        inst.runOnMainSync { app.engine.setRepeatOne(false); app.engine.setBoost(100) }
        f.delete(); runBlocking { app.db.clearAllTables() }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
