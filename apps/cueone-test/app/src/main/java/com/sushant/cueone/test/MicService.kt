package com.sushant.cueone.test

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

/** Keeps the microphone allowed while another app (the camera) is in front. */
class MicService : Service() {
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("mic", "Listening", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "mic").setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("CueOne Test is listening").setContentText("Close the text layer to stop").build()
        try { startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) }
        catch (e: Exception) { Report.add("Mic service: ${e.message}"); stopSelf() }
        return START_NOT_STICKY
    }
}
