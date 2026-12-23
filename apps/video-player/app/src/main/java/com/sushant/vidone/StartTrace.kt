package com.sushant.vidone

import android.os.Process
import android.os.SystemClock
import android.util.Log

/**
 * Cold-start milestones (audit T6): one log line each, time since the process started. The e2e run saves them next
 * to the start-up numbers, so a slow start shows which step took the time. Each milestone is logged once per process.
 */
object StartTrace {
    private val done = mutableSetOf<String>()

    fun mark(step: String) {
        if (!synchronized(done) { done.add(step) }) return
        Log.i("VidOneStart", "$step +${SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()}ms")
    }
}
