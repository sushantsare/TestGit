package com.sushant.cueone.test

import android.os.Build
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What happened during the test, in plain words. Kept in memory only and shared only when he taps Share. */
object Report {
    private val lines = ArrayDeque<String>()
    var listenedWhileOthersRecorded = false
    var silencedWhileOthersRecorded = false
    var voiceSeconds = 0.0

    @Synchronized fun add(s: String) {
        lines.addLast(SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) + "  " + s)
        if (lines.size > 200) lines.removeFirst()
        Log.i("CueTest", s)
    }

    @Synchronized fun clear() {
        lines.clear(); listenedWhileOthersRecorded = false; silencedWhileOthersRecorded = false; voiceSeconds = 0.0
    }

    fun verdict() = when {
        silencedWhileOthersRecorded -> "Android silenced the text layer while the camera was recording."
        listenedWhileOthersRecorded -> "The text layer could still hear while the camera was recording."
        else -> "No camera recording was seen yet."
    }

    @Synchronized fun text() = buildString {
        append("CueOne voice test\n${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n")
        append(verdict()).append("\n\n"); lines.forEach { append(it).append('\n') }
    }
}
