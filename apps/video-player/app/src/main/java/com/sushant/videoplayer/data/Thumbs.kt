package com.sushant.videoplayer.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Video thumbnails: Android's own cached thumbnail when possible, otherwise a frame from the file. Kept in memory. */
class Thumbs(private val context: Context) {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val gate = Semaphore(3)

    fun cached(key: String): Bitmap? = cache.get(key)

    suspend fun load(key: String, uri: String, mediaId: Long = 0): Bitmap? {
        cache.get(key)?.let { return it }
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                val bmp = runCatching {
                    when {
                        Build.VERSION.SDK_INT >= 29 && uri.startsWith("content://") ->
                            context.contentResolver.loadThumbnail(Uri.parse(uri), Size(384, 216), null)

                        mediaId > 0 ->
                            @Suppress("DEPRECATION")
                            MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, mediaId, MediaStore.Video.Thumbnails.MINI_KIND, null)

                        else -> frame(key)
                    }
                }.getOrNull() ?: runCatching { frame(key) }.getOrNull()
                bmp?.also { cache.put(key, it) }
            }
        }
    }

    private fun frame(path: String): Bitmap? {
        if (!path.startsWith("/") || !File(path).exists()) return null
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            val at = (dur * 1000 / 10).coerceAtLeast(0)
            val b = if (Build.VERSION.SDK_INT >= 27) {
                r.getScaledFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 384, 216)
            } else {
                r.getFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            b
        } finally { runCatching { r.release() } }
    }
}
