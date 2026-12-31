package com.sushant.cueone.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresPermission
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

enum class MicKind { PHONE, WIRED, BLUETOOTH }

/** One microphone he can choose. [key] is what is remembered. */
data class Mic(val key: String, val kind: MicKind, val name: String, val deviceId: Int)

/**
 * The microphones that are plugged in right now, and how to record from one of them. CameraX 1.7 has no public way
 * to name a device, so the choice goes through Android's own routing: the camcorder source always means the phone's
 * microphone, the plain microphone source means the plugged-in one, and Bluetooth is the communication device.
 */
class Mics(private val context: Context) {
    private val am = context.getSystemService(AudioManager::class.java)

    private fun toMic(d: AudioDeviceInfo): Mic? {
        val kind = when (d.type) {
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> MicKind.PHONE
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY, AudioDeviceInfo.TYPE_LINE_ANALOG -> MicKind.WIRED
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> MicKind.BLUETOOTH
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && d.type == AudioDeviceInfo.TYPE_BLE_HEADSET) MicKind.BLUETOOTH else return null
        }
        if (kind == MicKind.BLUETOOTH && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val name = if (kind == MicKind.PHONE) "" else d.productName?.toString().orEmpty().takeIf { it.isNotBlank() && it != Build.MODEL }.orEmpty()
        return Mic(if (kind == MicKind.PHONE) PHONE else "${kind.name}:$name", kind, name, d.id)
    }

    fun list(): List<Mic> {
        val found = am.getDevices(AudioManager.GET_DEVICES_INPUTS).mapNotNull(::toMic).distinctBy { it.key }
        return found.ifEmpty { listOf(Mic(PHONE, MicKind.PHONE, "", 0)) }.sortedBy { it.kind.ordinal }
    }

    /** Changes when something is plugged in or out. */
    val changes: Flow<List<Mic>> = callbackFlow {
        val cb = object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) { trySend(list()) }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) { trySend(list()) }
        }
        trySend(list())
        am.registerAudioDeviceCallback(cb, android.os.Handler(android.os.Looper.getMainLooper()))
        awaitClose { am.unregisterAudioDeviceCallback(cb) }
    }.distinctUntilChanged().conflate()

    /** Bluetooth microphones only work while they are the communication device. */
    fun route(mic: Mic) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (mic.kind == MicKind.BLUETOOTH) {
            val out = am.availableCommunicationDevices.firstOrNull { (it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) }
            if (out != null) am.setCommunicationDevice(out)
        } else {
            unroute()
        }
    }

    fun unroute() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.communicationDevice?.type.let { it == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it == AudioDeviceInfo.TYPE_BLE_HEADSET }) am.clearCommunicationDevice()
    }

    /** What the running recording really uses, as Android reports it. */
    fun recordingFrom(): Mic? = am.activeRecordingConfigurations.firstNotNullOfOrNull { c -> c.audioDevice?.let(::toMic) }

    /** Loudness 0..1 while the camera waits. Cancelling the coroutine frees the microphone before it returns. */
    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    suspend fun meter(mic: Mic, onLevel: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(CHUNK * 2)
        val rec = runCatching { AudioRecord(source(mic), RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 2) }
            .onFailure { Log.w(TAG, "meter: ${it.message}") }.getOrNull() ?: return@withContext
        try {
            if (rec.state != AudioRecord.STATE_INITIALIZED) return@withContext
            am.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.id == mic.deviceId }?.let { rec.preferredDevice = it }
            rec.startRecording()
            val buf = ShortArray(CHUNK)
            while (true) {
                ensureActive()
                val n = rec.read(buf, 0, CHUNK)
                if (n <= 0) break
                var peak = 0
                for (i in 0 until n) peak = maxOf(peak, abs(buf[i].toInt()))
                onLevel(peak / Short.MAX_VALUE.toFloat())
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "meter stopped: ${e.message}")
        } finally {
            runCatching { rec.stop() }
            rec.release()
            onLevel(0f)
        }
    }

    companion object {
        const val PHONE = "phone"
        const val TAG = "CueOne"
        private const val RATE = 44_100
        private const val CHUNK = 2_205 // 50 ms

        fun source(m: Mic): Int = if (m.kind == MicKind.PHONE) MediaRecorder.AudioSource.CAMCORDER else MediaRecorder.AudioSource.MIC

        /** The remembered microphone if it is here; with nothing remembered, a plugged-in one wins over the phone's. */
        fun choose(list: List<Mic>, key: String): Mic {
            val phone = list.firstOrNull { it.kind == MicKind.PHONE } ?: list.first()
            if (key.isEmpty()) return list.firstOrNull { it.kind == MicKind.WIRED } ?: phone
            return list.firstOrNull { it.key == key } ?: phone
        }
    }
}
