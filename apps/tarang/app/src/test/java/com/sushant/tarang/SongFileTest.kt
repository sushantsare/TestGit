package com.sushant.tarang

import com.sushant.tarang.data.Names
import com.sushant.tarang.data.OggOpus
import com.sushant.tarang.data.TagWriter
import com.sushant.tarang.data.splitArtists
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Names tidied for the screen, and the OPUS details writer compared with files made by an independent writer. */
class SongFileTest {
    @Test fun wideCommasAndSpaces() {
        assertEquals("Jagjit Singh, Chitra Singh", Names.showArtist("Jagjit Singh，  Chitra Singh"))
        assertEquals(listOf("Jagjit Singh", "Chitra Singh"), splitArtists(Names.showArtist("Jagjit Singh，  Chitra Singh")))
        assertEquals("A, B & C", Names.showArtist("A ,B  &  C"))
        assertEquals("10,000 Reasons", Names.show("10,000 Reasons"))
    }

    @Test fun capitals() {
        mapOf("tum hi ho" to "Tum Hi Ho", "TUM HI HO" to "Tum Hi Ho", "aadmi aadmi Ko" to "Aadmi Aadmi Ko", "KESARIYA" to "Kesariya",
            "kesariya (from \"brahmastra\")" to "Kesariya (From \"Brahmastra\")", "lo-fi mix" to "Lo-Fi Mix", "don't stop" to "Don't Stop", "DON'T STOP" to "Don't Stop",
            // short forms, special spellings, numbers and Hindi stay
            "KK" to "KK", "DJ snake" to "DJ Snake", "KK LIVE" to "KK Live", "My iPhone" to "My iPhone", "AUD-20261120-WA0003" to "AUD-20261120-WA0003",
            "a.r. rahman" to "A.R. Rahman", "तुम ही हो" to "तुम ही हो", "Unknown album" to "Unknown album", "Tum Hi Ho feat. arijit" to "Tum Hi Ho feat. Arijit", "" to "")
            .forEach { (raw, want) -> assertEquals(want, Names.show(raw)) }
        assertEquals("Arijit Singh, Shreya Ghoshal", Names.showArtist("ARIJIT SINGH, Shreya Ghoshal"))
        assertEquals("AR Rahman", Names.showArtist("AR RAHMAN"))
        assertEquals("Unknown artist", Names.showArtist("Unknown artist"))
        assertEquals("Pritam feat. Arijit Singh", Names.showArtist("pritam feat. arijit singh"))
    }

    @Test fun typedNamesStay() {
        Names.use(setOf("kk")); assertEquals("kk", Names.showArtist("kk")); assertEquals("Kk Live", Names.show("kk live")); Names.use(emptySet())
        assertEquals("Kk", Names.show("kk"))
    }

    private fun res(n: String) = javaClass.classLoader!!.getResourceAsStream(n)!!.readBytes()
    private fun file(b: ByteArray) = File.createTempFile("song", ".opus").apply { writeBytes(b); deleteOnExit() }

    @Test fun opusEditMatchesIndependentWriter() {
        val src = file(res("before.opus")); val dst = file(ByteArray(0)); val cover = res("cover.bin")
        assertTrue(OggOpus.isOpus(res("before.opus").copyOf(512)))
        assertFalse(OggOpus.isOpus(ByteArray(512)))
        assertEquals("old title", OggOpus.read(src).first("TITLE"))
        OggOpus.rewrite(src, dst) { t -> t.set("TITLE", "तुम ही हो"); t.set("LYRICS", "[00:01.00]One\n[00:02.00]Two"); t.setCover(cover, 500, 500) }
        assertArrayEquals("same bytes as the independent writer", res("after.opus"), dst.readBytes())
        val t = OggOpus.read(dst)
        assertEquals("तुम ही हो", t.first("TITLE")); assertEquals("1989-04-26", t.first("DATE")); assertArrayEquals(cover, t.cover())
        assertEquals(OggOpus.soundPrint(src), OggOpus.soundPrint(dst))
        // and back to small again: many pages become one
        val again = file(ByteArray(0))
        OggOpus.rewrite(dst, again) { x -> x.remove("METADATA_BLOCK_PICTURE", "LYRICS"); x.set("TITLE", "old title") }
        assertEquals(OggOpus.soundPrint(src), OggOpus.soundPrint(again)); assertEquals(src.length(), again.length())
    }

    @Test fun detailsOfEveryAwkwardLength() {
        val src = file(res("before.opus")); val dst = file(ByteArray(0)); val print = OggOpus.soundPrint(src)
        val base = OggOpus.read(src).let { t -> 16 + t.vendor.size + t.comments.sumOf { 4 + it.size } }
        for (total in listOf(255, 510, 255 * 255 - 1, 255 * 255, 255 * 255 + 1, 255 * 510)) {
            val n = (total - base - 4 - "COMMENT=".length).let { if (it < 1) it + 255 else it }
            OggOpus.rewrite(src, dst) { it.set("COMMENT", "x".repeat(n)) }
            assertEquals(n, OggOpus.read(dst).first("COMMENT")!!.length); assertEquals(print, OggOpus.soundPrint(dst))
        }
    }

    @Test fun damagedFilesAreRefused() {
        val b = res("before.opus")
        assertTrue(runCatching { OggOpus.read(file(b.copyOf(120))) }.isFailure)
        assertTrue(runCatching { OggOpus.rewrite(file(b.copyOf(b.size - 10)), file(ByteArray(0))) {} }.isFailure)
    }

    @Test fun fileNames() {
        assertNull(TagWriter.nameProblem("Tum Hi Ho (Live)")); assertNull(TagWriter.nameProblem("तुम ही हो"))
        listOf("", "  ", "a/b", "a?b", ".hidden", "x".repeat(300)).forEach { assertNotNull(it, TagWriter.nameProblem(it)) }
    }
}
