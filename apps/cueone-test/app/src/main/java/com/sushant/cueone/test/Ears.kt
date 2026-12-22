package com.sushant.cueone.test

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.StorageService
import java.io.File
import java.io.OutputStream
import kotlin.math.sqrt

enum class Engine(val label: String, val lang: String) {
    BUILT_IN("Built-in offline (Hindi)", "hi-IN"),
    GOOGLE_HI("Google speech (Hindi)", "hi-IN"),
    GOOGLE_EN("Google speech (English, India)", "en-IN"),
}

/**
 * Owns the microphone itself (so Android's accessibility rule applies to this app) and passes the sound
 * to a speech engine. VOICE_RECOGNITION is the source Android allows next to a camera recording.
 */
class Ears(private val ctx: Context, private val engine: Engine, private val wav: File?, private val ui: Ui) {
    interface Ui {
        fun mic(level: Float, silenced: Boolean, others: Int)
        fun heard(text: String, done: Boolean)
        fun note(text: String)
    }

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    private var thread: Thread? = null
    private var google: Google? = null

    fun start() {
        running = true
        if (engine == Engine.BUILT_IN) {
            ui.note("Loading speech model…")
            StorageService.unpack(ctx, "model-hi", "model", { m -> if (running) listen(m) else m.close() }, { e -> fail("Speech model: ${e.message}") })
        } else {
            google = Google().also { it.open() }
            listen(null)
        }
    }

    fun stop() {
        running = false
        google?.close(); google = null
        thread?.join(800); thread = null
    }

    private fun fail(s: String) { Report.add(s); main.post { ui.note(s) } }

    @SuppressLint("MissingPermission")
    private fun listen(model: Model?) {
        thread = Thread({
            val rate = 16000
            val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rec = try {
                AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate * 2))
            } catch (e: Exception) { fail("Mic: ${e.message}"); model?.close(); return@Thread }
            val vosk = model?.let { Recognizer(it, rate.toFloat()) }
            try {
                rec.startRecording()
                if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) fail("The microphone did not start")
                else Report.add("Listening with ${engine.label}")
                main.post { ui.note("Listening") }
                loop(rec, vosk)
            } catch (e: Exception) {
                fail("Listening stopped: ${e.javaClass.simpleName} ${e.message}")
            } finally {
                runCatching { rec.stop() }; rec.release(); vosk?.close(); model?.close()
            }
        }, "ears").also { it.start() }
    }

    private fun loop(rec: AudioRecord, vosk: Recognizer?) {
        val am = ctx.getSystemService(AudioManager::class.java)
        val feed = wav?.takeIf { it.exists() }?.inputStream()?.buffered()?.also { it.skip(44) }
        val buf = ShortArray(1600)
        var tick = 0
        var silenced = false
        var others = 0
        var state = ""
        while (running) {
            val n = rec.read(buf, 0, buf.size)
            if (n <= 0) { Thread.sleep(20); continue }
            var sum = 0.0
            for (i in 0 until n) sum += buf[i].toDouble() * buf[i]
            val level = sqrt(sum / n).toFloat() / 32768f
            if (tick++ % 3 == 0) {
                silenced = rec.activeRecordingConfiguration?.isClientSilenced == true
                others = am.activeRecordingConfigurations.count { it.clientAudioSessionId != rec.audioSessionId }
                if (others > 0) if (silenced) Report.silencedWhileOthersRecorded = true else Report.listenedWhileOthersRecorded = true
                val now = "Mic ${if (silenced) "SILENCED by Android" else "open"}, other apps recording: $others"
                if (now != state) { state = now; Report.add(now) }
            }
            if (level > 0.01f) Report.voiceSeconds += n / 16000.0
            main.post { if (running) ui.mic(level, silenced, others) }
            // self-test: feed a sound file to the engine instead of the mic
            feed?.let { f ->
                val b = ByteArray(n * 2)
                val r = f.read(b)
                for (i in 0 until n) buf[i] = if (i * 2 + 1 < r) ((b[i * 2 + 1].toInt() shl 8) or (b[i * 2].toInt() and 0xff)).toShort() else 0
            }
            if (vosk != null) {
                if (vosk.acceptWaveForm(buf, n)) say(JSONObject(vosk.result).optString("text"), true)
                else say(JSONObject(vosk.partialResult).optString("partial"), false)
            } else google?.write(buf, n)
        }
        feed?.close()
    }

    private var last = ""
    private fun say(text: String, done: Boolean) {
        if (text.isBlank() || (text == last && !done)) return
        last = text
        if (done) Report.add("Heard: $text")
        main.post { if (running) ui.heard(text, done) }
    }

    /** Android's own speech service, given our sound through a pipe (Android 13+). All calls on the main thread except write. */
    private inner class Google : RecognitionListener {
        private var sr: SpeechRecognizer? = null
        @Volatile private var out: OutputStream? = null
        private var errors = 0

        fun open() {
            if (Build.VERSION.SDK_INT < 33) { fail("Google speech over the camera needs Android 13 or newer"); return }
            if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { fail("Google speech is not available on this phone"); return }
            begin()
        }

        private fun begin() {
            if (!running) return
            end()
            val (read, write) = ParcelFileDescriptor.createPipe().let { it[0] to it[1] }
            out = ParcelFileDescriptor.AutoCloseOutputStream(write)
            sr = SpeechRecognizer.createSpeechRecognizer(ctx).also {
                it.setRecognitionListener(this)
                it.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, engine.lang)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, read)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
                    putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
                })
            }
            read.close()
        }

        fun write(b: ShortArray, n: Int) {
            val o = out ?: return
            val bytes = ByteArray(n * 2)
            for (i in 0 until n) { bytes[i * 2] = b[i].toByte(); bytes[i * 2 + 1] = (b[i].toInt() shr 8).toByte() }
            try { o.write(bytes) } catch (_: Exception) { if (out === o) out = null }
        }

        private fun end() { runCatching { out?.close() }; out = null; sr?.destroy(); sr = null }
        fun close() = end()

        private fun text(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
        override fun onPartialResults(b: Bundle?) = say(text(b), false)
        override fun onSegmentResults(b: Bundle) { errors = 0; say(text(b), true) }
        override fun onResults(b: Bundle?) { errors = 0; say(text(b), true); begin() }
        override fun onEndOfSegmentedSession() = begin()
        override fun onError(code: Int) {
            // 6 and 7 only mean "nothing was said"
            if (code != 6 && code != 7) { errors++; fail("Google speech error $code") }
            if (errors < 5) main.postDelayed({ begin() }, 400) else fail("Google speech keeps failing on this phone (error $code)")
        }
        override fun onReadyForSpeech(b: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(v: Float) = Unit
        override fun onBufferReceived(b: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(t: Int, b: Bundle?) = Unit
    }
}
