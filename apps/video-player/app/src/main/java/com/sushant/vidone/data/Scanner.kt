package com.sushant.vidone.data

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

    /** A .dat file is only a video when it starts like one (Video CD or plain MPEG); most .dat files are something else. */
    private fun isVcd(f: File): Boolean = f.length() > 1_000_000 && isMpegStream(f)

    private fun isMpegStream(f: File): Boolean = runCatching {
        f.inputStream().use { s -> val b = ByteArray(12); s.read(b) == 12 && isVcdHeader(b) }
    }.getOrDefault(false)

    /** "RIFF....CDXA" or an MPEG program stream. Pure, unit-tested. */
    fun isVcdHeader(b: ByteArray): Boolean =
        (String(b, 0, 4, Charsets.ISO_8859_1) == "RIFF" && String(b, 8, 4, Charsets.ISO_8859_1) == "CDXA") || (b[0] == 0.toByte() && b[1] == 0.toByte() && b[2] == 1.toByte() && b[3] == 0xBA.toByte())

    /** Videos Android lists without a length (WMV, FLV, some AVI): asks the backup engine, once per file. */
    fun fillLengths(context: Context, listed: List<VideoEntity>, old: Map<String, VideoEntity>): List<VideoEntity> {
        val notes = File(context.cacheDir, "no_length.txt")
        val skip = runCatching { notes.readLines().toHashSet() }.getOrDefault(hashSetOf())
        return listed.map { v ->
            if (v.durationMs > 0) return@map v
            val prev = old[v.path]
            if (prev != null && prev.size == v.size && prev.durationMs > 0) return@map v.copy(durationMs = prev.durationMs, width = prev.width, height = prev.height)
            val id = "${v.path}|${v.size}"
            if (id in skip || !File(v.path).exists()) return@map v
            val info = com.sushant.vidone.playback.VlcLib.probe(context, v.path)
            if (info == null || info.durationMs <= 0) { runCatching { notes.appendText(id + "\n") }; return@map v }
            v.copy(durationMs = info.durationMs, width = if (v.width > 0) v.width else info.width, height = if (v.height > 0) v.height else info.height)
        }
    }

    /**
     * Video files Android leaves out of its own list because it doesn't know their type (RMVB, OGM, DIVX...): walks the
     * phone's storage for them. [known] holds the paths already found; [old] the entries from the last scan, so a file is
     * only opened (length, picture size) when it is new or changed.
     */
    fun scanRare(context: Context, known: Set<String>, old: Map<String, VideoEntity>, skipNomedia: Boolean, skipRoots: List<String> = emptyList()): List<VideoEntity> {
        if (android.os.Build.VERSION.SDK_INT >= 30 && !android.os.Environment.isExternalStorageManager()) return emptyList()
        // files that turned out not to be videos are remembered, so they aren't opened again on every start
        val notes = File(context.cacheDir, "not_videos.txt")
        val skip = runCatching { notes.readLines().toHashSet() }.getOrDefault(hashSetOf())
        val out = ArrayList<VideoEntity>()
        val roots = context.getExternalFilesDirs(null).filterNotNull().mapNotNull { d -> d.path.substringBefore("/Android/", "").ifEmpty { null } }.map(::File)
            .filter { r -> skipRoots.none { "${r.path}/".startsWith(it) } } // USB drives have their own page
        for (root in roots) {
            root.walkTopDown().onEnter { d -> d == root || !(d.name.startsWith(".") || (d.name == "Android" && d.parentFile == root) || (skipNomedia && File(d, ".nomedia").exists())) }.forEach { f ->
                val name = f.name
                if ((!isVideo(name) && !(name.endsWith(".dat", ignoreCase = true) && isVcd(f))) || f.path in known || !f.isFile || f.length() == 0L) return@forEach
                val prev = old[f.path]
                if (prev != null && prev.size == f.length() && prev.mediaId == 0L) { out += prev; return@forEach }
                val id = "${f.path}|${f.length()}"
                if (id in skip) return@forEach
                val info = com.sushant.vidone.playback.VlcLib.probe(context, f.path)?.takeIf { it.video != null }
                // DVD files don't say what is inside until they play: a real one is listed without its length
                if (info == null && !isMpegStream(f)) { runCatching { notes.appendText(id + "\n") }; return@forEach }
                out += VideoEntity(path = f.path, uri = android.net.Uri.fromFile(f).toString(), folder = f.parent ?: return@forEach, title = Fmt.titleOf(f.name), fileName = f.name,
                    durationMs = info?.durationMs ?: 0, size = f.length(), width = info?.width ?: 0, height = info?.height ?: 0, dateAdded = f.lastModified(), mediaId = 0)
            }
        }
        return out
    }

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

    val videoExt = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v", "ts", "flv", "wmv", "mpg", "mpeg", "m2ts", "vob", "ogv",
        "mts", "rm", "rmvb", "asf", "divx", "f4v", "3g2", "mxf", "ogm", "m2v", "mpv", "m1v", "mp2v", "tp", "trp", "nsv", "amv", "wtv", "dv", "mjpeg", "mjpg")
    fun isVideo(name: String) = name.substringAfterLast('.', "").lowercase() in videoExt
}
