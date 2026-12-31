package com.sushant.cueone.camera

import android.app.NotificationManager
import android.content.Context
import android.util.Log
import com.sushant.cueone.data.SettingsRepository

/**
 * Do Not Disturb while recording: calls and messages stay silent, alarms still ring. If he already has Do Not Disturb
 * on, nothing is touched. The "we turned it on" note survives a crash, so it is always switched off again.
 */
class Quiet(context: Context, private val settings: SettingsRepository) {
    private val nm = context.getSystemService(NotificationManager::class.java)

    fun allowed(): Boolean = nm.isNotificationPolicyAccessGranted

    suspend fun on() {
        if (!allowed() || nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return
        settings.setDndOn(true)
        set(NotificationManager.INTERRUPTION_FILTER_ALARMS)
    }

    suspend fun off() {
        if (!settings.dndOn()) return
        if (allowed()) set(NotificationManager.INTERRUPTION_FILTER_ALL)
        settings.setDndOn(false)
    }

    private fun set(filter: Int) {
        runCatching { nm.setInterruptionFilter(filter) }.onFailure { Log.w(Mics.TAG, "dnd: ${it.message}") }
        Log.i(Mics.TAG, "dnd filter=$filter")
    }
}
