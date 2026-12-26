package com.sushant.vidone.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.core.net.toUri
import java.io.File
import kotlin.concurrent.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Video thumbnails: Android's own cached thumbnail when possible, otherwise a frame from the file.
 * Kept in memory, and frames we had to extract ourselves are also saved to disk (cache/thumbs) so they
 * aren't decoded again on every launch. The disk key includes size and date, so an edited file gets a new frame.
 */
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
                            context.contentResolver.loadThumbnail(uri.toUri(), Size(384, 216), null)

                        mediaId > 0 ->
                            @Suppress("DEPRECATION")
                            MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, mediaId, MediaStore.Video.Thumbnails.MINI_KIND, null)

                        else -> diskFrame(key)
                    }
                }.getOrNull() ?: runCatching { diskFrame(key) }.getOrNull() ?: runCatching { usbFrame(key, uri) }.getOrNull()
                bmp?.also { cache.put(key, it) }
            }
        }
    }

    private val dir by lazy { File(context.cacheDir, "thumbs").apply { mkdirs() } }

    /** A video on a USB drive (kept in memory only: the drive may be gone next time). */
    private fun usbFrame(key: String, uri: String): Bitmap? {
        if (!UsbKey.isUsb(key)) return null
        return grab { it.setDataSource(context, uri.toUri()) } ?: rare.withLock { com.sushant.vidone.playback.VlcLib.frame(context, uri, 0) }
    }
    private val rare = java.util.concurrent.locks.ReentrantLock()

    private fun diskKey(path: String): File? {
        val f = File(path)
        if (!path.startsWith("/") || !f.exists()) return null
        val id = "$path|${f.length()}|${f.lastModified()}".hashCode().toUInt().toString(16)
        return File(dir, "$id.webp")
    }

    /** A frame from the disk cache, or extracted once and saved there. */
    private fun diskFrame(path: String): Bitmap? {
        val file = diskKey(path) ?: return null
        if (file.exists()) {
            android.graphics.BitmapFactory.decodeFile(file.path)?.let { return it }
            file.delete()
        }
        val b = frame(path) ?: return null
        runCatching {
            val tmp = File(dir, file.name + ".tmp")
            tmp.outputStream().use { out ->
                @Suppress("DEPRECATION")
                val fmt = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                b.compress(fmt, 80, out)
            }
            tmp.renameTo(file)
        }
        trim()
        return b
    }

    /** Keep the disk cache under ~40 MB, oldest first. */
    private fun trim() {
        val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (f in files) {
            if (total <= 40L * 1024 * 1024) break
            total -= f.length(); f.delete()
        }
    }

    private fun frame(path: String): Bitmap? {
        if (!path.startsWith("/") || !File(path).exists()) return null
        // types Android can't read (WMV, RMVB...) get their picture from the backup engine, one at a time
        return grab { it.setDataSource(path) } ?: rare.withLock {
            com.sushant.vidone.playback.VlcLib.probe(context, path)?.takeIf { it.video != null }?.let { com.sushant.vidone.playback.VlcLib.frame(context, path, it.durationMs) }
        }
    }

    private fun grab(open: (MediaMetadataRetriever) -> Unit): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            open(r)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            val at = (dur * 1000 / 10).coerceAtLeast(0)
            if (Build.VERSION.SDK_INT >= 27) {
                r.getScaledFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 384, 216)
            } else {
                r.getFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } catch (_: Exception) {
            null
        } finally { runCatching { r.release() } }
    }
}
