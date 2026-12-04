package com.sushant.videoplayer.playback

import android.content.Context
import android.os.Handler
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/** Shared audio-sync offset (µs). Positive = audio arrives later (Bluetooth), so video is shown later too. */
object AvSync {
    @Volatile var audioDelayUs: Long = 0
}

/** Video renderer that draws frames shifted by the audio delay, so Bluetooth headphones stay in sync with the picture. */
@UnstableApi
class SyncedVideoRenderer(builder: MediaCodecVideoRenderer.Builder) : MediaCodecVideoRenderer(builder) {
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        super.render(positionUs - AvSync.audioDelayUs, elapsedRealtimeUs)
    }
}

/**
 * Renderers: phone decoders first; FFmpeg audio decoders (AC3, E-AC3, DTS, TrueHD...) take over for formats the phone can't play.
 * Decoder setting: Auto = phone first, FFmpeg fallback; Software = FFmpeg first; Hardware = phone only.
 */
@UnstableApi
class VpRenderersFactory(context: Context, decoder: com.sushant.videoplayer.data.Decoder) : DefaultRenderersFactory(context) {
    init {
        setExtensionRendererMode(when (decoder) {
            com.sushant.videoplayer.data.Decoder.SW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            com.sushant.videoplayer.data.Decoder.HW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
            else -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        })
        setEnableDecoderFallback(true)
    }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        val start = out.size
        super.buildVideoRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, allowedVideoJoiningTimeMs, out)
        val i = (start until out.size).firstOrNull { out[it].javaClass == MediaCodecVideoRenderer::class.java } ?: return
        val synced = runCatching {
            SyncedVideoRenderer(
                MediaCodecVideoRenderer.Builder(context)
                    .setMediaCodecSelector(mediaCodecSelector)
                    .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
                    .setEnableDecoderFallback(enableDecoderFallback)
                    .setEventHandler(eventHandler)
                    .setEventListener(eventListener)
                    .setMaxDroppedFramesToNotify(DefaultRenderersFactory.MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
            )
        }.getOrNull() ?: return
        out[i] = synced
    }

    /** True when the FFmpeg decoder library is inside this APK. */
    companion object {
        fun ffmpegAvailable(): Boolean = runCatching { Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary") }.isSuccess &&
            runCatching { Class.forName("androidx.media3.decoder.ffmpeg.FfmpegLibrary").getMethod("isAvailable").invoke(null) as Boolean }.getOrDefault(false)
    }
}
