package com.sushant.cueone.camera

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.sushant.cueone.data.CamSettings
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What this camera can do, so the app only offers what works. */
data class CamInfo(
    val ready: Boolean = false,
    val failed: Boolean = false,
    val hasFront: Boolean = true,
    val hasBack: Boolean = true,
    val heights: List<Int> = listOf(1080),
    val fps: List<Int> = listOf(30),
    val steady: Boolean = false,
    val zoomMin: Float = 1f,
    val zoomMax: Float = 1f,
    /** False after a 3:4 try that this camera could not record. */
    val wideWorks: Boolean = true,
)

sealed interface Finished {
    data class Saved(val uri: Uri, val seconds: Long, val interrupted: Boolean) : Finished
    data object Nothing : Finished
}

/** The camera and the recorder. Everything runs on the main thread, as CameraX asks. */
class Cam(private val context: Context) {
    private val _info = MutableStateFlow(CamInfo())
    val info: StateFlow<CamInfo> = _info.asStateFlow()
    private val _request = MutableStateFlow<SurfaceRequest?>(null)
    val request: StateFlow<SurfaceRequest?> = _request.asStateFlow()
    private val _zoom = MutableStateFlow(1f)
    val zoom: StateFlow<Float> = _zoom.asStateFlow()

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var capture: VideoCapture<Recorder>? = null
    private var preview: Preview? = null
    private var recording: Recording? = null
    private var rotation = 0

    fun setRotation(r: Int) {
        rotation = r
        if (recording != null) return
        preview?.targetRotation = r
        capture?.targetRotation = r
    }

    /** Opens the camera with [s]. Falls back step by step: without steadying, then at the camera's own frame rate. */
    @SuppressLint("RestrictedApi") // Recorder.setAudioSource: see Mics
    suspend fun open(owner: LifecycleOwner, s: CamSettings, mic: Mic) {
        val p = provider ?: runCatching { ProcessCameraProvider.awaitInstance(context) }.getOrElse {
            Log.w(Mics.TAG, "no camera: ${it.message}")
            _info.update { i -> i.copy(ready = false, failed = true) }
            return
        }.also { provider = it }
        val front = p.has(CameraSelector.DEFAULT_FRONT_CAMERA)
        val back = p.has(CameraSelector.DEFAULT_BACK_CAMERA)
        if (!front && !back) {
            _info.update { it.copy(ready = false, failed = true, hasFront = false, hasBack = false) }
            return
        }
        val selector = if ((s.front && front) || !back) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val i = p.getCameraInfo(selector)
        val caps = Recorder.getVideoCapabilities(i)
        val heights = caps.getSupportedQualities(DynamicRange.SDR).map(::heightOf).distinct().sorted().ifEmpty { listOf(DEFAULT_HEIGHT) }
        val rates = rates(i)
        val steady = caps.isStabilizationSupported
        val tries = listOf(Try(s.fps.takeIf { it in rates }, s.steady && steady), Try(s.fps.takeIf { it in rates }, false), Try(null, false)).distinct()
        var opened: Camera? = null
        for (t in tries) {
            opened = runCatching { bind(p, owner, selector, s, mic, t) }.onFailure { Log.w(Mics.TAG, "open $t: ${it.message}") }.getOrNull()
            if (opened != null) break
        }
        camera = opened
        val z = opened?.cameraInfo?.zoomState?.value
        val size = capture?.resolutionInfo?.resolution
        val gotWide = size != null && abs(max(size.width, size.height).toFloat() / min(size.width, size.height) - WIDE_RATIO) < RATIO_SLACK
        _zoom.value = 1f
        _info.value = CamInfo(
            ready = opened != null, failed = opened == null, hasFront = front, hasBack = back, heights = heights, fps = rates, steady = steady,
            zoomMin = z?.minZoomRatio ?: 1f, zoomMax = z?.maxZoomRatio ?: 1f, wideWorks = !s.wide || size == null || gotWide,
        )
        Log.i(Mics.TAG, "camera ready=${opened != null} front=${selector == CameraSelector.DEFAULT_FRONT_CAMERA} size=$size fps=${capture?.targetFrameRate} steady=${capture?.isVideoStabilizationEnabled}")
    }

    /** Reads what a camera can do without opening it (Settings). */
    suspend fun look(front: Boolean) {
        if (_info.value.ready) return
        val p = provider ?: runCatching { ProcessCameraProvider.awaitInstance(context) }.getOrNull()?.also { provider = it } ?: return
        val want = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val other = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        val sel = listOf(want, other).firstOrNull { p.has(it) } ?: return
        val i = p.getCameraInfo(sel)
        val heights = Recorder.getVideoCapabilities(i).getSupportedQualities(DynamicRange.SDR).map(::heightOf).distinct().sorted()
        if (heights.isNotEmpty()) _info.update { it.copy(heights = heights, fps = rates(i)) }
    }

    private data class Try(val fps: Int?, val steady: Boolean)

    @SuppressLint("RestrictedApi")
    private fun bind(p: ProcessCameraProvider, owner: LifecycleOwner, selector: CameraSelector, s: CamSettings, mic: Mic, t: Try): Camera {
        val ratio = if (s.wide) AspectRatio.RATIO_4_3 else AspectRatio.RATIO_16_9
        val q = qualityOf(s.height)
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(q, FallbackStrategy.lowerQualityOrHigherThan(q)))
            .setAspectRatio(ratio).setAudioSource(Mics.source(mic)).build()
        val vc = VideoCapture.Builder(recorder).setTargetRotation(rotation).setMirrorMode(MirrorMode.MIRROR_MODE_OFF).setVideoStabilizationEnabled(t.steady)
            .apply { if (t.fps != null) setTargetFrameRate(Range(t.fps, t.fps)) }.build()
        val pv = Preview.Builder().setTargetRotation(rotation)
            .setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy(ratio, AspectRatioStrategy.FALLBACK_RULE_AUTO)).build())
            .build()
        pv.setSurfaceProvider { _request.value = it }
        p.unbindAll()
        val c = p.bindToLifecycle(owner, selector, pv, vc)
        preview = pv
        capture = vc
        return c
    }

    fun close() {
        recording?.stop()
        provider?.unbindAll()
        camera = null
        capture = null
        preview = null
        _request.value = null
        _info.update { it.copy(ready = false) }
    }

    fun setZoom(z: Float) {
        val i = _info.value
        val v = z.coerceIn(i.zoomMin, i.zoomMax)
        camera?.cameraControl?.setZoomRatio(v)
        _zoom.value = v
    }

    fun zoomed(z: Float) { _zoom.value = z }

    /** Holds focus, brightness and colours as they are at the middle of the picture, where he is. */
    fun lock(on: Boolean) {
        val c = camera?.cameraControl ?: return
        if (!on) {
            c.cancelFocusAndMetering()
            return
        }
        val all = FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
        val middle = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(MIDDLE, MIDDLE)
        c.startFocusAndMetering(FocusMeteringAction.Builder(middle, all).setLockingMode(all).disableAutoCancel().build())
    }

    fun start(onStart: () -> Unit, onStatus: (seconds: Long, level: Float) -> Unit, onDone: (Finished) -> Unit): Boolean {
        val vc = capture ?: return false
        if (recording != null) return false
        val name = "CueOne " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss", Locale.ROOT))
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "$name.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/CueOne")
        }
        val out = MediaStoreOutputOptions.Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI).setContentValues(values).build()
        val pending = vc.output.prepareRecording(context, out)
        val sound = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val ready = if (sound) pending.withAudioEnabled() else pending
        recording = ready.start(ContextCompat.getMainExecutor(context)) { e ->
            when (e) {
                is VideoRecordEvent.Start -> onStart()

                is VideoRecordEvent.Status -> onStatus(e.recordingStats.recordedDurationNanos / NANOS, e.recordingStats.audioStats.audioAmplitude.toFloat())

                is VideoRecordEvent.Finalize -> {
                    recording = null
                    val uri = e.outputResults.outputUri
                    val secs = e.recordingStats.recordedDurationNanos / NANOS
                    val a = e.recordingStats.audioStats
                    Log.i(Mics.TAG, "saved error=${e.error} seconds=$secs bytes=${e.recordingStats.numBytesRecorded} audio=${a.audioState} uri=$uri")
                    // storage full, camera taken away or app closed still leave a good file
                    val lost = e.error == VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA || uri == Uri.EMPTY || e.recordingStats.numBytesRecorded == 0L
                    onDone(if (lost) Finished.Nothing else Finished.Saved(uri, secs, e.error != VideoRecordEvent.Finalize.ERROR_NONE))
                }
            }
        }
        return true
    }

    fun stop() { recording?.stop() }

    companion object {
        private const val DEFAULT_HEIGHT = 1080
        private const val WIDE_RATIO = 4f / 3f
        private const val RATIO_SLACK = 0.05f
        private const val MIDDLE = 0.5f
        private const val NANOS = 1_000_000_000L
        private val QUALITIES = listOf(480 to Quality.SD, 720 to Quality.HD, 1080 to Quality.FHD, 2160 to Quality.UHD)
        private val RATES = listOf(24, 30, 60)

        fun qualityOf(height: Int): Quality = QUALITIES.firstOrNull { it.first == height }?.second ?: Quality.FHD
        fun heightOf(q: Quality): Int = QUALITIES.firstOrNull { it.second == q }?.first ?: DEFAULT_HEIGHT

        private fun rates(i: CameraInfo): List<Int> = RATES.filter { r -> i.supportedFrameRateRanges.any { it.lower <= r && it.upper >= r } }.ifEmpty { listOf(30) }

        fun freeBytes(): Long = runCatching { StatFs(Environment.getExternalStorageDirectory().path).availableBytes }.getOrDefault(Long.MAX_VALUE)

        private fun ProcessCameraProvider.has(s: CameraSelector) = runCatching { hasCamera(s) }.getOrDefault(false)
    }
}
