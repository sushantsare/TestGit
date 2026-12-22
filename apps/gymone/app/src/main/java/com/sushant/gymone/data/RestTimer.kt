package com.sushant.gymone.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.sushant.gymone.App
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Ends the rest at the right moment, on every screen: vibration plus a short beep over the music, then the next set. */
class RestTimer(private val app: App) {
    fun start() {
        app.appScope.launch {
            app.settings.active.map { it?.restEnds ?: 0L }.distinctUntilChanged().collectLatest { ends ->
                wakeAt(ends)
                if (ends <= 0) return@collectLatest
                val wait = ends - AppClock.now()
                if (wait > 0) delay(wait)
                app.settings.changeActive { a -> if (a.restEnds == ends) a.copy(restEnds = 0) else a }
                // a rest that ended while the app was closed is over; don't buzz hours later
                if (wait > -LATE_MS && app.settings.flow.first().restAlert) alert()
            }
        }
    }

    /** While he is in another app Android may pause this one; an exact alarm wakes it when the rest is over. */
    private fun wakeAt(ends: Long) {
        val am = app.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(app, 1, Intent(app, RestReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pi)
        if (ends > AppClock.now() && (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ends, pi)
    }

    private suspend fun alert() {
        val v = if (Build.VERSION.SDK_INT >= 31) app.getSystemService(VibratorManager::class.java).defaultVibrator else vibratorOld()
        val wave = VibrationEffect.createWaveform(longArrayOf(0, 250, 120, 250), -1)
        // the alarm kind also works while another app is open
        if (Build.VERSION.SDK_INT >= 33) v?.vibrate(wave, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)) else v?.vibrate(wave)
        // the device can refuse a tone while audio is busy; the vibration is enough then
        val tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, VOLUME) }.getOrNull() ?: return
        try {
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, TONE_MS)
            delay(TONE_MS + 200L)
        } finally {
            tone.release()
        }
    }

    private fun vibratorOld(): Vibrator? = app.getSystemService(Vibrator::class.java)

    private companion object {
        const val VOLUME = 90
        const val TONE_MS = 400
        const val LATE_MS = 5_000L
    }
}

/** Only wakes the app; the timer above then does its usual vibration and beep. */
class RestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val done = goAsync()
        (context.applicationContext as App).appScope.launch {
            try { delay(AWAKE_MS) } finally { done.finish() }
        }
    }
    private companion object { const val AWAKE_MS = 2_000L }
}
