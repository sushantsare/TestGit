package com.sushant.tarang.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Base64

/**
 * Reads and writes the details of an .opus file (Ogg pages holding Opus sound). The details live in one packet near the start,
 * "OpusTags"; only that packet is rewritten. The sound packets are copied byte for byte: the page numbers and checksums around
 * them are the only thing that changes. (jaudiotagger, used for the other formats, has no OPUS support.)
 */
object OggOpus {
    class Tags(val vendor: ByteArray, val comments: MutableList<ByteArray>, private val tail: ByteArray) {
        private fun eq(c: ByteArray) = c.indexOf('='.code.toByte())
        private fun key(c: ByteArray): String = eq(c).let { e -> if (e < 0) "" else String(c, 0, e, Charsets.US_ASCII).uppercase() }

        fun all(vararg keys: String): List<String> = comments.filter { key(it) in keys }
            .map { c -> val e = eq(c); String(c, e + 1, c.size - e - 1, Charsets.UTF_8) }
        fun first(vararg keys: String): String? = keys.firstNotNullOfOrNull { k -> all(k).firstOrNull { it.isNotBlank() } }
        fun remove(vararg keys: String) { comments.removeAll { key(it) in keys } }
        fun set(name: String, value: String?) {
            remove(name)
            if (!value.isNullOrBlank()) comments += "$name=${value.trim()}".toByteArray(Charsets.UTF_8)
        }

        /** The front cover (or else the first picture), stored as a FLAC picture block. */
        fun cover(): ByteArray? {
            val l = all("METADATA_BLOCK_PICTURE").mapNotNull { runCatching { picture(it) }.getOrNull() }
            return (l.firstOrNull { it.first == 3 } ?: l.firstOrNull())?.second
        }
        private fun picture(b64: String): Pair<Int, ByteArray> {
            val b = ByteBuffer.wrap(Base64.getMimeDecoder().decode(b64))
            val type = b.int
            repeat(2) { val n = b.int; b.position(b.position() + n) }      // picture type name, description
            b.position(b.position() + 16)                                  // width, height, depth, colours
            return type to ByteArray(b.int).also { b.get(it) }
        }
        fun setCover(jpeg: ByteArray, width: Int, height: Int) {
            remove("METADATA_BLOCK_PICTURE", "COVERART", "COVERARTMIME")
            val mime = "image/jpeg".toByteArray(Charsets.US_ASCII)
            val b = ByteBuffer.allocate(32 + mime.size + jpeg.size)
            b.putInt(3); b.putInt(mime.size); b.put(mime); b.putInt(0)
            b.putInt(width); b.putInt(height); b.putInt(24); b.putInt(0)
            b.putInt(jpeg.size); b.put(jpeg)
            comments += "METADATA_BLOCK_PICTURE=".toByteArray(Charsets.US_ASCII) + Base64.getEncoder().encode(b.array())
        }

        internal fun packet(): ByteArray {
            val o = ByteArrayOutputStream()
            fun le(n: Int) = o.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(n).array(), 0, 4)
            fun raw(b: ByteArray) = o.write(b, 0, b.size)
            raw(TAGS); le(vendor.size); raw(vendor); le(comments.size)
            comments.forEach { le(it.size); raw(it) }
            if (tail.isNotEmpty() && (tail[0].toInt() and 1) == 1) raw(tail)     // extra data that must be kept (RFC 7845)
            return o.toByteArray()
        }
    }

    private class Page(val head: ByteArray, val lacing: ByteArray, val body: ByteArray) {
        val serial get() = le().getInt(14)
        val seq get() = le().getInt(18)
        private fun le() = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN)
        fun write(out: OutputStream, seq: Int) {
            val h = le()
            h.putInt(18, seq); h.putInt(22, 0)
            h.putInt(22, crc(crc(crc(0, head), lacing), body))
            out.write(head); out.write(lacing); out.write(body)
        }
    }

    private val HEAD = "OpusHead".toByteArray(Charsets.US_ASCII)
    private val TAGS = "OpusTags".toByteArray(Charsets.US_ASCII)
    private val OGGS = "OggS".toByteArray(Charsets.US_ASCII)
    private val CRC = IntArray(256) { i ->
        var r = i shl 24
        repeat(8) { r = if (r < 0) (r shl 1) xor 0x04c11db7 else r shl 1 }
        r
    }
    private fun crc(start: Int, b: ByteArray): Int {
        var c = start
        for (x in b) c = (c shl 8) xor CRC[(c ushr 24) xor (x.toInt() and 0xff)]
        return c
    }
    private fun ByteArray.has(p: ByteArray, at: Int = 0) = size >= at + p.size && p.indices.all { this[at + it] == p[it] }
    private fun size(lacing: ByteArray) = lacing.sumOf { it.toInt() and 0xff }

    private fun page(inp: DataInputStream): Page? {
        val first = inp.read()
        if (first < 0) return null
        val head = ByteArray(27)
        head[0] = first.toByte()
        inp.readFully(head, 1, 26)
        if (!head.has(OGGS)) throw IOException("the file is damaged")
        val lacing = ByteArray(head[26].toInt() and 0xff)
        inp.readFully(lacing)
        val body = ByteArray(size(lacing))
        inp.readFully(body)
        return Page(head, lacing, body)
    }

    /** True when the first bytes of a file ([start], 300 or more) say it is Opus sound in an Ogg file. */
    fun isOpus(start: ByteArray) = start.size > 27 && start.has(OGGS) && start.has(HEAD, 27 + (start[26].toInt() and 0xff))

    private class Start(val first: Page, val tags: Tags, val nextSeq: Int)

    /** Reads up to the end of the details; the stream is then at the first sound page. */
    private fun start(inp: DataInputStream): Start {
        val p0 = page(inp) ?: throw EOFException("the file is empty")
        if (!p0.body.has(HEAD)) throw IOException("not an OPUS song")
        val packet = ByteArrayOutputStream()
        while (true) {
            val p = page(inp) ?: throw EOFException("the file is damaged")
            if (p.serial != p0.serial) throw IOException("the file has more than one track")
            packet.write(p.body, 0, p.body.size)
            val end = p.lacing.indexOfFirst { it != 0xff.toByte() }
            if (end >= 0) {
                if (end != p.lacing.size - 1) throw IOException("the file is built in an unusual way")
                return Start(p0, parse(packet.toByteArray()), p.seq + 1)
            }
            if (packet.size() > 64 * 1024 * 1024) throw IOException("the file is damaged")
        }
    }

    private fun parse(b: ByteArray): Tags {
        if (!b.has(TAGS)) throw IOException("the file is damaged")
        val r = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        r.position(8)
        fun chunk(): ByteArray {
            val n = r.int
            if (n < 0 || n > r.remaining()) throw IOException("the file is damaged")
            return ByteArray(n).also { r.get(it) }
        }
        val vendor = chunk()
        val n = r.int
        val list = ArrayList<ByteArray>()
        repeat(n) { list += chunk() }
        return Tags(vendor, list, ByteArray(r.remaining()).also { r.get(it) })
    }

    fun read(inp: InputStream): Tags = start(DataInputStream(BufferedInputStream(inp, 64 * 1024))).tags
    fun read(f: File): Tags = f.inputStream().use { read(it) }

    /** Copies [src] to [dst] with [change] applied to its details. */
    fun rewrite(src: File, dst: File, change: (Tags) -> Unit) {
        DataInputStream(BufferedInputStream(src.inputStream(), 256 * 1024)).use { inp ->
            BufferedOutputStream(dst.outputStream(), 256 * 1024).use { out ->
                val s = start(inp)
                change(s.tags)
                s.first.write(out, 0)
                val data = s.tags.packet()
                val full = data.size / 255
                val lace = ByteArray(full + 1) { if (it < full) 0xff.toByte() else (data.size % 255).toByte() }
                var seq = 1; var at = 0; var pos = 0
                while (at < lace.size) {
                    val n = minOf(255, lace.size - at)
                    val last = at + n == lace.size
                    val l = lace.copyOfRange(at, at + n)
                    val len = size(l)
                    val h = ByteBuffer.allocate(27).order(ByteOrder.LITTLE_ENDIAN)
                    h.put(OGGS); h.put(0.toByte()); h.put((if (at > 0) 1 else 0).toByte())     // 1 = goes on from the page before
                    h.putLong(if (last) 0L else -1L); h.putInt(s.first.serial); h.putInt(0); h.putInt(0); h.put(n.toByte())
                    Page(h.array(), l, data.copyOfRange(pos, pos + len)).write(out, seq++)
                    at += n; pos += len
                }
                val shift = seq - s.nextSeq
                while (true) {
                    val p = page(inp) ?: break
                    p.write(out, if (p.serial == s.first.serial) p.seq + shift else p.seq)
                }
            }
        }
    }

    /** A fingerprint of the sound itself (packets and their times), without the page numbering around it. */
    fun soundPrint(f: File): String = DataInputStream(BufferedInputStream(f.inputStream(), 256 * 1024)).use { inp ->
        val md = MessageDigest.getInstance("SHA-256")
        val s = start(inp)
        md.update(s.first.body)
        while (true) {
            val p = page(inp) ?: break
            md.update(p.head, 5, 9)         // page kind and time
            md.update(p.lacing); md.update(p.body)
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }
}
