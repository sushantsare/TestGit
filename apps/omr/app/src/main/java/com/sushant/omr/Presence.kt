package com.sushant.omr

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.sushant.omr.data.TestEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The rules about leaving a test. Leaving the app or answering a call pauses it; the power button does not (the clock
 * keeps running with the screen off). Also makes sure the sheet submits on time while the phone sleeps.
 */
class Presence(private val app: Context, private val engine: TestEngine, private val notifier: Notifier, private val scope: CoroutineScope) {
    private val power = app.getSystemService(PowerManager::class.java)
    private val audio = app.getSystemService(AudioManager::class.java)
    private val alarms = app.getSystemService(AlarmManager::class.java)
    var foreground = false
        private set
    private var inCall = false
    private var armedFor = 0L

    private val timeUpIntent by lazy {
        PendingIntent.getBroadcast(app, 0, Intent(app, TimeUpReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
    private val onAlarm = AlarmManager.OnAlarmListener { engine.check() }

    fun install() {
        val unlocked = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                // unlocked, but the phone went somewhere else than this app: that is leaving
                scope.launch {
                    delay(UNLOCK_GRACE_MS)
                    if (!foreground) leave("unlocked elsewhere")
                }
            }
        }
        ContextCompat.registerReceiver(app, unlocked, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED)
        scope.launch {
            engine.live.collect { s -> if (s != null && !s.test.paused) arm(s.test.deadlineElapsed) else disarm() }
        }
        scope.launch {
            while (isActive) {
                if (engine.running) {
                    engine.check()
                    watchCalls()
                }
                delay(TICK_MS)
            }
        }
    }

    fun onStart() {
        foreground = true
        notifier.clearPaused()
        engine.check()
    }

    /** [rotating] is a configuration change, which is not leaving. */
    fun onStop(rotating: Boolean) {
        if (rotating) return
        foreground = false
        if (power.isInteractive) leave("left the app") else Log.i(TAG, "screen off, clock keeps running")
    }

    private fun leave(why: String) {
        if (engine.pause()) Log.i(TAG, "paused: $why")
        val s = engine.live.value ?: return
        if (s.test.paused) notifier.paused(s.test)
    }

    private fun watchCalls() {
        val now = audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION
        if (now && !inCall) {
            if (foreground) { if (engine.pause()) Log.i(TAG, "paused: call") } else leave("call")
        }
        inCall = now
    }

    /** Exact while the app is alive; the second alarm wakes a closed app and may come a little late, but the sheet
     *  is still submitted at the right time because nothing can be filled after the deadline. */
    @SuppressLint("MissingPermission") // an exact alarm with a listener needs no permission
    private fun arm(at: Long) {
        if (armedFor == at) return
        disarm()
        armedFor = at
        runCatching {
            alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, TAG, onAlarm, Handler(Looper.getMainLooper()))
            alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, timeUpIntent)
        }.onFailure { Log.w(TAG, "alarm not set", it) }
    }

    private fun disarm() {
        if (armedFor == 0L) return
        armedFor = 0L
        alarms.cancel(onAlarm)
        alarms.cancel(timeUpIntent)
    }

    private companion object {
        const val TAG = "OMR"
        const val TICK_MS = 1_000L
        const val UNLOCK_GRACE_MS = 3_000L
    }
}

/** Wakes a closed app when the time is over. Not exported: only our own alarm can call it. */
class TimeUpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        val result = goAsync()
        app.mainScope.launch {
            try {
                app.engine.awaitReady()
                app.engine.check()
                app.engine.flush()
            } finally {
                result.finish()
            }
        }
    }
}
