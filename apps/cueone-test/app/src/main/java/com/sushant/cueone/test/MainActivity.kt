package com.sushant.cueone.test

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

class MainActivity : Activity() {
    private lateinit var script: EditText
    private lateinit var engines: RadioGroup
    private lateinit var mic: Button
    private lateinit var access: Button
    private lateinit var start: Button
    private lateinit var result: TextView

    @android.annotation.SuppressLint("ResourceType")   // plain radio button numbers, not resources
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val dp = resources.displayMetrics.density
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; val p = (20 * dp).toInt(); setPadding(p, p, p, p) }
        fun add(v: android.view.View, top: Int = 12) = col.addView(v, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = (top * dp).toInt() })
        fun title(s: String) = add(TextView(this).apply { text = s; textSize = 18f; setTypeface(typeface, android.graphics.Typeface.BOLD) }, 22)
        add(TextView(this).apply { text = "CueOne voice test"; textSize = 26f; setTypeface(typeface, android.graphics.Typeface.BOLD) }, 0)
        title("1. Allow two things")
        mic = Button(this).apply { isAllCaps = false; setOnClickListener { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) } }.also { add(it) }
        access = Button(this).apply { isAllCaps = false; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }.also { add(it) }
        title("2. Your script")
        script = EditText(this).apply { setText(SAMPLE); textSize = 16f; minLines = 5 }.also { add(it) }
        title("3. Who understands your voice")
        engines = RadioGroup(this).apply {
            Engine.entries.forEach { e -> addView(RadioButton(context).apply { id = 100 + e.ordinal; text = e.label; textSize = 16f }) }
            check(100)
        }.also { add(it) }
        title("4. Start, then record a video")
        start = Button(this).apply { isAllCaps = false; text = "Start and open camera"; setOnClickListener { go(true, null) } }.also { add(it) }
        title("Result")
        result = TextView(this).apply { textSize = 14f; setTextIsSelectable(true) }.also { add(it) }
        add(Button(this).apply { isAllCaps = false; text = "Share result"
            setOnClickListener { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Report.text()), "Share result")) } })
        val scroll = ScrollView(this).apply { addView(col) }
        scroll.setOnApplyWindowInsetsListener { v, i ->
            val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            v.setPadding(s.left, s.top, s.right, s.bottom); i
        }
        setContentView(scroll)
        auto(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); auto(i) }
    override fun onResume() { super.onResume(); refresh() }
    override fun onRequestPermissionsResult(c: Int, p: Array<String>, r: IntArray) { super.onRequestPermissionsResult(c, p, r); refresh() }

    private fun micOk() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun refresh() {
        val layer = LayerService.instance != null
        mic.text = if (micOk()) "✓ Microphone allowed" else "Allow the microphone"
        mic.isEnabled = !micOk()
        access.text = if (layer) "✓ Text layer allowed" else "Turn on \"CueOne Test\" in Accessibility"
        start.isEnabled = micOk() && layer
        result.text = Report.text()
    }

    private fun go(camera: Boolean, wav: File?) {
        val s = LayerService.instance ?: return refresh()
        if (!micOk() || script.text.isBlank()) return
        startForegroundService(Intent(this, MicService::class.java))
        s.show(script.text.toString().trim(), Engine.entries[engines.checkedRadioButtonId - 100], wav)
        if (camera) try { startActivity(Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)) }
        catch (e: Exception) { Report.add("Open your camera app yourself: ${e.message}"); refresh() }
    }

    // hooks for the automatic check: --es wav name, --ei hold degrees
    private fun auto(i: Intent) {
        if (i.hasExtra("hold")) LayerService.instance?.hold(i.getIntExtra("hold", 0))
        i.getStringExtra("wav")?.let { n -> window.decorView.postDelayed({ go(false, File(getExternalFilesDir(null), File(n).name)) }, 800) }
    }

    private companion object {
        const val SAMPLE = "Phone mein message aata hai: \"Storage full.\" Aap 500 photos delete karte ho, do-chaar videos uda dete ho. " +
            "Phir storage check karte ho, aur number hila bhi nahi. To delete kiya hua data gaya kahan?\n\n" +
            "Sach ye hai ki wo kahin gaya hi nahi. Jab aap Gallery se photo delete karte ho, wo pehle Trash mein jaati hai. " +
            "Aur wahan aam taur par 30 din tak padi rehti hai.\n\n" +
            "अब यही लाइन हिंदी में: आपने कचरा घर से बाहर नहीं फेंका, बस एक कमरे से दूसरे कमरे में रख दिया."
    }
}
