package com.sushant.cueone.test

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.OrientationEventListener
import android.view.Surface
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import java.io.File

class LayerService : AccessibilityService(), Ears.Ui, ScriptView.Actions {
    private var view: ScriptView? = null
    private var ears: Ears? = null
    private var follower: Follower? = null
    private var engine = Engine.BUILT_IN
    private var wav: File? = null
    /** How the phone is held: 0 upright, 90 turned right, 270 turned left. */
    private var held = 0
    private lateinit var tilt: OrientationEventListener
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private val dm by lazy { getSystemService(DisplayManager::class.java) }
    private val screenTurned = object : DisplayManager.DisplayListener {
        override fun onDisplayChanged(id: Int) = place()
        override fun onDisplayAdded(id: Int) = Unit
        override fun onDisplayRemoved(id: Int) = Unit
    }

    override fun onServiceConnected() {
        instance = this
        tilt = object : OrientationEventListener(this) {
            override fun onOrientationChanged(o: Int) {
                if (o == ORIENTATION_UNKNOWN || view?.locked == true) return
                val h = when (o) { in 0..30, in 330..359 -> 0; in 60..120 -> 90; in 240..300 -> 270; else -> return }
                if (h != held) { held = h; Report.add("Phone held: ${name(h)}"); place() }
            }
        }
        dm.registerDisplayListener(screenTurned, Handler(Looper.getMainLooper()))
    }

    private fun name(h: Int) = when (h) { 0 -> "vertical"; 90 -> "horizontal, turned right"; else -> "horizontal, turned left" }

    override fun onConfigurationChanged(c: Configuration) = place()
    override fun onAccessibilityEvent(e: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
    override fun onUnbind(i: Intent?): Boolean { close(); instance = null; dm.unregisterDisplayListener(screenTurned); return false }

    fun show(script: String, e: Engine, sound: File?) {
        takeDown(); Report.clear()   // not close(): that would stop the mic service we just started
        engine = e; wav = sound
        val f = Follower(script).also { follower = it }
        val v = ScriptView(this, script, f, this)
        val p = WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.START
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        p.title = "CueOne layer"
        p.isFitInsetsIgnoringVisibility = true
        p.fitInsetsTypes = 0
        view = v
        fit(p); wm.addView(v, p)
        Report.add("Layer shown, ${f.words.size} words")
        tilt.enable()
        listen()
    }

    private fun listen() { ears?.stop(); ears = Ears(this, engine, wav, this).also { it.start() } }

    /** The layer always covers the half of the phone nearest its lens; only the text turns. */
    private fun fit(p: WindowManager.LayoutParams) {
        val d = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val s = Point().also { @Suppress("DEPRECATION") d.getRealSize(it) }
        val screen = when (d.rotation) { Surface.ROTATION_90 -> 90; Surface.ROTATION_180 -> 180; Surface.ROTATION_270 -> 270; else -> 0 }
        p.x = 0; p.y = 0; p.width = s.x; p.height = s.y
        when (screen) {
            0 -> p.height = s.y / 2
            90 -> p.width = s.x / 2
            270 -> { p.width = s.x / 2; p.x = s.x - p.width }
            else -> { p.height = s.y / 2; p.y = s.y - p.height }
        }
        view?.setTurn(((360 - held - screen) % 360 + 360) % 360, when (held) { 90 -> 1; 270 -> 2; else -> 0 })
    }

    private fun place() {
        val v = view ?: return
        val p = v.layoutParams as? WindowManager.LayoutParams ?: return
        fit(p); wm.updateViewLayout(v, p)
        Report.add("Layer placed: ${p.width}x${p.height} at ${p.x},${p.y}, text turned ${v.turn}")
    }

    // test hook used by the automatic check
    fun hold(h: Int) { held = h; place() }

    override fun mic(level: Float, silenced: Boolean, others: Int) { view?.mic(level, silenced, others) }
    override fun note(text: String) { view?.note(text) }
    override fun heard(text: String, done: Boolean) {
        val v = view ?: return
        v.heard(text)
        if (v.busy || v.paused) return
        if (follower?.heard(text) == true) { v.paint(); Report.add("Moved to word ${follower?.pos}") }
    }

    override fun pause(on: Boolean) { if (on) { ears?.stop(); ears = null } else listen() }
    override fun lock(on: Boolean) = Unit
    override fun close() {
        takeDown()
        stopService(Intent(this, MicService::class.java))
    }

    private fun takeDown() {
        ears?.stop(); ears = null
        view?.let { runCatching { wm.removeView(it) }; Report.add("Layer closed. ${Report.verdict()}") }
        view = null
        if (::tilt.isInitialized) tilt.disable()
    }

    companion object { var instance: LayerService? = null; private set }
}
