package com.sushant.tarang.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.images.AndroidArtwork
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.CRC32

/** What the user changed. [fileName] = the new file name without its ending (null = keep); [details] = false when only the name changed. */
data class TagEdit(val title: String, val artist: String, val album: String, val albumArtist: String, val year: String, val genre: String, val cover: Uri?,
                   val fileName: String? = null, val details: Boolean = true)

/**
 * Writes edited details, a new cover or lyrics into the song file itself, so other apps see them too.
 * The change is made on a copy. The copy must read back with the new details and exactly the same sound before the song is
 * touched; the song is then read back once more, and put back as it was if anything differs.
 */
object TagWriter {
    /** [error] is null on success, else a plain message. [size] = the file's new size. */
    class Result(val error: String?, val size: Long = 0)

    private val JAUDIO = setOf("mp3", "m4a", "mp4", "flac", "ogg", "wma", "wav", "aif", "aiff", "dsf")
    private const val NO_LYRICS = "wav"
    private val lock = Any()

    /** The song's real kind, told from its first bytes (a wrong ending is common in downloads). Null = Tarang can't write into it. */
    private fun kind(start: ByteArray, fileName: String): String? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        fun at(i: Int, s: String) = start.size >= i + s.length && String(start, i, s.length, Charsets.ISO_8859_1) == s
        return when {
            OggOpus.isOpus(start) -> "opus"
            at(0, "OggS") -> "ogg".takeIf { String(start, Charsets.ISO_8859_1).contains("\u0001vorbis") }
            at(0, "\u001AE\u00DF\u00A3") -> null                            // WebM / Matroska
            at(0, "fLaC") -> "flac"
            at(4, "ftyp") -> "m4a"
            at(0, "RIFF") -> "wav"
            else -> ext.takeIf { it in JAUDIO && it !in setOf("ogg", "m4a", "mp4", "wav") }
        }
    }
    /** "2013-04-26" already says 2013: the full date is kept. */
    private fun sameYear(t: OggOpus.Tags, year: String) = (t.first("DATE", "YEAR") ?: "").let { if (year.isBlank()) it.isEmpty() else it.startsWith(year) }
    private fun startOf(inp: InputStream): ByteArray {
        val b = ByteArray(512); var n = 0
        while (n < b.size) { val r = inp.read(b, n, b.size - n); if (r < 0) break; n += r }
        return b.copyOf(n)
    }
    private fun kind(f: File, fileName: String) = kind(f.inputStream().use(::startOf), fileName)

    /** Null when details can be saved into this song, else why not (shown before the user starts typing). */
    fun cannotEdit(ctx: Context, song: Song): String? {
        val start = runCatching { ctx.contentResolver.openInputStream(song.uri)?.use(::startOf) }.getOrNull() ?: return "This song's file can't be opened."
        if (kind(start, song.fileName) != null) return null
        val ext = song.fileName.substringAfterLast('.', "").uppercase()
        return if (start.size > 3 && start[0] == 0x1A.toByte() && ext != "WEBM") "This is really a WebM file, so Tarang can't save details into it. You can still rename it."
        else "Tarang can't save details into ${ext.ifEmpty { "this kind of" }} files. You can still rename the file."
    }

    /** The year inside an .opus file. Android's index leaves it out, and an empty Year box would wipe it on Save. */
    fun yearInside(ctx: Context, song: Song): Int = runCatching {
        ctx.contentResolver.openInputStream(song.uri)?.use { OggOpus.read(it) }?.first("DATE", "YEAR")?.let { Regex("\\d{4}").find(it)?.value?.toInt() }
    }.getOrNull() ?: 0

    fun write(ctx: Context, song: Song, e: TagEdit): Result {
        val pic = if (e.cover != null) coverBytes(ctx, e.cover) ?: return Result("Couldn't read that picture") else null
        return save(ctx, song, opus = { t ->
            // a field with several entries (two ARTIST lines) stays as it is unless the user changed it
            fun put(key: String, value: String, shown: String, vararg also: String) {
                if (value.trim() == shown && t.all(key).size > 1) return
                t.remove(*also); t.set(key, value)
            }
            put("TITLE", e.title, song.title); put("ARTIST", e.artist, song.artist); put("ALBUM", e.album, song.album)
            put("ALBUMARTIST", e.albumArtist, song.albumArtist, "ALBUM ARTIST", "ALBUM_ARTIST")
            if (!sameYear(t, e.year)) { t.set("DATE", e.year); t.set("YEAR", e.year) }
            put("GENRE", e.genre, song.genre)
            if (pic != null) { val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(pic, 0, pic.size, o); t.setCover(pic, o.outWidth, o.outHeight) }
        }, opusOk = { t ->
            fun same(key: String, v: String, shown: String) = (v.trim() == shown && t.all(key).size > 1) || (t.first(key) ?: "") == v.trim()
            same("TITLE", e.title, song.title) && same("ARTIST", e.artist, song.artist) && same("ALBUM", e.album, song.album) && same("GENRE", e.genre, song.genre) &&
                sameYear(t, e.year) && (pic == null || t.cover()?.contentEquals(pic) == true)
        }, other = { tag ->
            fun put(k: FieldKey, v: String) { if (v.isBlank()) runCatching { tag.deleteField(k) } else tag.setField(k, v.trim()) }
            put(FieldKey.TITLE, e.title); put(FieldKey.ARTIST, e.artist); put(FieldKey.ALBUM, e.album)
            put(FieldKey.ALBUM_ARTIST, e.albumArtist); put(FieldKey.YEAR, e.year); put(FieldKey.GENRE, e.genre)
            if (pic != null) {
                val art = AndroidArtwork().apply { binaryData = pic; mimeType = "image/jpeg"; pictureType = 3 }
                tag.deleteArtworkField(); tag.setField(art)
            }
        }, otherOk = { tag ->
            tag.getFirst(FieldKey.TITLE) == e.title.trim() && tag.getFirst(FieldKey.ARTIST) == e.artist.trim() && tag.getFirst(FieldKey.ALBUM) == e.album.trim() &&
                (pic == null || tag.firstArtwork != null)
        })
    }

    /** Writes [text] (.lrc or plain lyrics) into the song file's lyrics field, so any player can show them. */
    fun writeLyrics(ctx: Context, song: Song, text: String): Result = save(ctx, song, noLyrics = true,
        opus = { t -> t.remove("UNSYNCEDLYRICS", "UNSYNCED LYRICS", "SYNCEDLYRICS"); t.set("LYRICS", text) },
        opusOk = { t -> (t.first("LYRICS") ?: "") == text.trim() },
        other = { tag -> if (text.isBlank()) runCatching { tag.deleteField(FieldKey.LYRICS) } else tag.setField(FieldKey.LYRICS, text.trim()) },
        otherOk = { tag -> tag.getFirst(FieldKey.LYRICS).isBlank() == text.isBlank() })

    /** Lyrics saved inside the song, or null. */
    fun readLyrics(ctx: Context, song: Song): String? {
        val start = ctx.contentResolver.openInputStream(song.uri)?.use(::startOf) ?: return null
        val k = kind(start, song.fileName) ?: return null
        if (k == "opus") return ctx.contentResolver.openInputStream(song.uri)?.use { OggOpus.read(it) }?.first("LYRICS", "SYNCEDLYRICS", "UNSYNCEDLYRICS", "UNSYNCED LYRICS")
        TagOptionSingleton.getInstance().isAndroid = true
        fun read(f: File) = AudioFileIO.read(f).tag?.getFirst(FieldKey.LYRICS)?.takeIf { it.isNotBlank() }
        // straight from the file when Android allows it, otherwise from a temporary copy (always allowed for music)
        if (song.path.endsWith(".$k", ignoreCase = true)) runCatching { return read(File(song.path)) }
        val tmp = File(ctx.cacheDir, "lyrics_probe.$k")
        return try {
            ctx.contentResolver.openInputStream(song.uri)?.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            read(tmp)
        } finally { tmp.delete() }
    }

    private fun save(ctx: Context, song: Song, noLyrics: Boolean = false, opus: (OggOpus.Tags) -> Unit, opusOk: (OggOpus.Tags) -> Boolean,
                     other: (org.jaudiotagger.tag.Tag) -> Unit, otherOk: (org.jaudiotagger.tag.Tag) -> Boolean): Result = synchronized(lock) {
        val cr = ctx.contentResolver
        val dir = File(ctx.cacheDir, "tagedit").apply { mkdirs() }
        val old = File(dir, "old.song")
        var new = File(dir, "new.song")
        try {
            cr.openInputStream(song.uri)?.use { inp -> old.outputStream().use { inp.copyTo(it) } } ?: return Result("Couldn't open the song file")
            val k = kind(old, song.fileName) ?: return Result("This file type can't hold song details")
            if (noLyrics && k == NO_LYRICS) return Result("This file type can't hold lyrics")
            new = File(dir, "new.$k")
            if (k == "opus") {
                OggOpus.rewrite(old, new, opus)
                if (!opusOk(OggOpus.read(new))) return Result("Couldn't save: the details didn't stay")
                if (OggOpus.soundPrint(old) != OggOpus.soundPrint(new)) return Result("Couldn't save safely, so nothing was changed")
            } else {
                TagOptionSingleton.getInstance().isAndroid = true
                old.copyTo(new, overwrite = true)
                val af = AudioFileIO.read(new)
                other(af.tagOrCreateAndSetDefault)
                af.commit()
                if (AudioFileIO.read(new).tag?.let(otherOk) != true) return Result("Couldn't save: the details didn't stay")
                val was = soundPrint(old)
                if (was != null && was != soundPrint(new)) return Result("Couldn't save safely, so nothing was changed")
            }
            val free = dir.usableSpace
            if (free in 1 until new.length()) return Result("Not enough free space on the phone")
            var problem: Throwable? = null
            try { put(cr, song.uri, new) } catch (t: Throwable) { problem = t }
            if (problem != null || crc(cr, song.uri) != crc(new.inputStream())) {
                runCatching { put(cr, song.uri, old) }                       // back to exactly what it was
                return Result("Couldn't save: ${problem?.message?.take(60) ?: "the file didn't take the change"}")
            }
            index(ctx, song.path)
            Result(null, new.length())
        } catch (t: Throwable) {
            Result("Couldn't save: ${t.message?.take(60) ?: "unknown problem"}")
        } finally { old.delete(); new.delete() }
    }

    /** Lets Android read the file again and waits for it: a rename must never overlap with Android still reading the old name. */
    private fun index(ctx: Context, path: String) {
        if (path.isEmpty()) return
        val done = java.util.concurrent.CountDownLatch(1)
        MediaScannerConnection.scanFile(ctx, arrayOf(path), null) { _, _ -> done.countDown() }
        done.await(10, java.util.concurrent.TimeUnit.SECONDS)
    }

    private fun put(cr: ContentResolver, uri: Uri, f: File) {
        cr.openOutputStream(uri, "wt")?.use { out -> f.inputStream().use { it.copyTo(out) } } ?: throw IOException("the file can't be opened for writing")
    }
    private fun crc(inp: InputStream): Long = inp.use { val c = CRC32(); val b = ByteArray(64 * 1024); while (true) { val n = it.read(b); if (n < 0) break; c.update(b, 0, n) }; c.value }
    private fun crc(cr: ContentResolver, uri: Uri): Long? = cr.openInputStream(uri)?.let { crc(it) }

    /** A fingerprint of every sound sample in the file, or null when Android can't open this kind of file. */
    fun soundPrint(f: File): String? {
        val x = MediaExtractor()
        return try {
            f.inputStream().use { x.setDataSource(it.fd) }
            val track = (0 until x.trackCount).firstOrNull { x.getTrackFormat(it).getString("mime")?.startsWith("audio/") == true } ?: return null
            x.selectTrack(track)
            val md = MessageDigest.getInstance("SHA-256"); val buf = ByteBuffer.allocate(1024 * 1024); var samples = 0
            while (true) {
                buf.clear()
                val n = x.readSampleData(buf, 0)
                if (n < 0) break
                md.update(buf.array(), buf.arrayOffset(), n); samples++
                x.advance()
            }
            if (samples == 0) null else md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) { null } finally { x.release() }
    }

    // ---------------- the file's name
    /** Why [name] (without its ending) can't be a file name, or null when it is fine. */
    fun nameProblem(name: String): String? = when {
        name.isBlank() -> "Type a file name"
        name.any { it in "\\/:*?\"<>|" || it.isISOControl() } -> "A file name can't have \\ / : * ? \" < > |"
        name.trim().startsWith(".") -> "A file name can't start with a dot"
        name.trim().toByteArray().size > 200 -> "This name is too long"
        else -> null
    }

    class Renamed(val error: String?, val fileName: String = "", val path: String = "")

    /** Renames the song's file, keeping its ending. Android keeps the song's id, so playlists, likes and stats stay with it. */
    fun rename(ctx: Context, song: Song, base: String): Renamed = synchronized(lock) {
        val cr = ctx.contentResolver
        val ext = song.fileName.substringAfterLast('.', "")
        val want = base.trim() + if (ext.isEmpty()) "" else ".$ext"
        if (want == song.fileName) return Renamed(null, song.fileName, song.path)
        val file = song.path.takeIf { it.isNotEmpty() }?.let(::File)
        val caseOnly = want.equals(song.fileName, ignoreCase = true)
        return try {
            if (!caseOnly && file != null && File(file.parentFile, want).exists()) return Renamed("A file with that name is already there")
            fun change(name: String) = if (Build.VERSION.SDK_INT >= 29) cr.update(song.uri, ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, name) }, null, null) else {
                val to = File(file!!.parentFile, name)
                @Suppress("DEPRECATION")
                if (!file.renameTo(to)) 0 else cr.update(song.uri, ContentValues().apply { put(MediaStore.MediaColumns.DATA, to.path); put(MediaStore.MediaColumns.DISPLAY_NAME, name) }, null, null)
            }
            // storage doesn't tell "song" from "Song", so a change of capitals goes through another name
            if (caseOnly && Build.VERSION.SDK_INT >= 29) change(base.trim() + "~" + if (ext.isEmpty()) "" else ".$ext")
            change(want)
            @Suppress("DEPRECATION")
            val now = cr.query(song.uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                if (c.moveToFirst()) (c.getString(0) ?: "") to (c.getString(1) ?: "") else null
            }
            when {
                now == null || now.first == song.fileName -> Renamed("Android didn't rename the file")
                now.first != want -> Renamed("Android named the file “${now.first}”", now.first, now.second)
                else -> { index(ctx, now.second); Renamed(null, now.first, now.second) }
            }
        } catch (t: Throwable) { Renamed("Couldn't rename: ${t.message?.take(60) ?: "unknown problem"}") }
    }

    private fun coverBytes(ctx: Context, uri: Uri): ByteArray? = runCatching {
        val src = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        val side = minOf(src.width, src.height)
        val sq = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val scaled = if (side > 800) Bitmap.createScaledBitmap(sq, 800, 800, true) else sq
        ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    }.getOrNull()
}
