package com.sushant.videoplayer.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import java.io.File

/** Reads every video Android knows about (MediaStore). With All files access the real paths are available. */
object Scanner {
    fun scan(context: Context): List<VideoEntity> {
        val out = ArrayList<VideoEntity>()
        val coll = MediaStore.Video.Media.EXTERNAL_CONTENT_URI

        @Suppress("DEPRECATION")
        val proj = arrayOf(
            MediaStore.Video.Media._ID, MediaStore.Video.Media.DATA, MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION, MediaStore.Video.Media.SIZE, MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT, MediaStore.Video.Media.DATE_ADDED,
        )
        runCatching {
            context.contentResolver.query(coll, proj, null, null, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(proj[0]); val iData = c.getColumnIndexOrThrow(proj[1]); val iName = c.getColumnIndexOrThrow(proj[2])
                val iDur = c.getColumnIndexOrThrow(proj[3]); val iSize = c.getColumnIndexOrThrow(proj[4]); val iW = c.getColumnIndexOrThrow(proj[5])
                val iH = c.getColumnIndexOrThrow(proj[6]); val iDate = c.getColumnIndexOrThrow(proj[7])
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val path = c.getString(iData) ?: continue
                    val name = c.getString(iName) ?: File(path).name
                    val folder = File(path).parent ?: continue
                    out += VideoEntity(
                        path = path,
                        uri = ContentUris.withAppendedId(coll, id).toString(),
                        folder = folder,
                        title = Fmt.titleOf(name),
                        fileName = name,
                        // MediaStore can report 0 for files it has not fully indexed yet: read them from the file
                        durationMs = c.getLong(iDur).takeIf { it > 0 } ?: durationOf(path),
                        size = c.getLong(iSize).takeIf { it > 0 } ?: File(path).length(),
                        width = c.getInt(iW),
                        height = c.getInt(iH),
                        dateAdded = c.getLong(iDate) * 1000,
                        mediaId = id,
                    )
                }
            }
        }
        return out
    }

    private fun durationOf(path: String): Long = runCatching {
        val r = android.media.MediaMetadataRetriever()
        try { r.setDataSource(path); r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L } finally { r.release() }
    }.getOrDefault(0L)

    private val subExt = listOf("srt", "vtt", "ass", "ssa")

    /** Subtitle files next to a video: same name (also "name.en.srt") in the same folder. */
    fun sidecarSubtitles(videoPath: String): List<File> {
        val f = File(videoPath)
        val dir = f.parentFile ?: return emptyList()
        val base = f.nameWithoutExtension
        return runCatching {
            dir.listFiles { x -> x.isFile && x.extension.lowercase() in subExt && x.name.startsWith(base) }?.sortedBy { it.name }.orEmpty()
        }.getOrDefault(emptyList())
    }

    fun isSubtitle(name: String) = name.substringAfterLast('.').lowercase() in subExt

    val videoExt = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v", "ts", "flv", "wmv", "mpg", "mpeg", "m2ts", "vob", "ogv")
    fun isVideo(name: String) = name.substringAfterLast('.').lowercase() in videoExt
}
