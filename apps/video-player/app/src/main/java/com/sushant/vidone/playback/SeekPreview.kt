package com.sushant.vidone.playback

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import androidx.core.net.toUri
import com.sushant.vidone.data.UsbKey
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Small frames for the timeline preview while dragging (local files only; streams and shares show the time alone).
 * One retriever stays open for the current video; frames are cached per 2-second step so dragging back and forth
 * doesn't decode the same spot twice.
 */
class SeekPreview(private val context: android.content.Context) {
    private val lock = Mutex()
    private var path: String? = null
    private var retriever: MediaMetadataRetriever? = null
    private val cache = object : LruCache<Long, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: Bitmap) = value.byteCount
    }

    fun supports(key: String?): Boolean = key != null && (UsbKey.isUsb(key) || (key.startsWith("/") && File(key).exists()))

    /** A frame near [positionMs] of the local file [key], or null when there's none. */
    suspend fun frame(key: String, uri: String, positionMs: Long): Bitmap? {
        if (!supports(key)) return null
        val step = (positionMs / STEP_MS) * STEP_MS
        lock.withLock { if (path == key) cache.get(step)?.let { return it } }
        return withContext(Dispatchers.IO) {
            lock.withLock {
                if (path != key) {
                    runCatching { retriever?.release() }
                    retriever = runCatching { MediaMetadataRetriever().apply { if (UsbKey.isUsb(key)) setDataSource(context, uri.toUri()) else setDataSource(key) } }.getOrNull()
                    path = key
                    cache.evictAll()
                }
                val r = retriever ?: return@withLock null
                runCatching {
                    if (Build.VERSION.SDK_INT >= 27) {
                        r.getScaledFrameAtTime(step * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 256, 144)
                    } else {
                        r.getFrameAtTime(step * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                }.getOrNull()?.also { cache.put(step, it) }
            }
        }
    }

    suspend fun release() = lock.withLock {
        runCatching { retriever?.release() }
        retriever = null; path = null; cache.evictAll()
    }

    private companion object { const val STEP_MS = 2_000L }
}
