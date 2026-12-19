package com.sushant.tarang

import com.sushant.tarang.data.*
import com.sushant.tarang.playback.Biquad
import com.sushant.tarang.ui.screens.buildStats
import com.sushant.tarang.ui.screens.hourLabel
import com.sushant.tarang.ui.screens.buildYearStory
import com.sushant.tarang.ui.screens.startOfYear
import com.sushant.tarang.playback.TarangFx
import com.sushant.tarang.playback.FxParams
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class LogicTest {
    @Test fun newDefaults() {
        val d = com.sushant.tarang.data.Settings()
        assertFalse("'Even out loud and quiet songs' is off by default", d.volumeLevelling)
        assertEquals("moving background starts on Calm", 2, d.bgMotion)
        assertTrue(d.swipeToStop)
    }

    // ---------------- lyrics
    @Test fun lrcSyncedLinesSortedWithOffset() {
        val l = LrcParser.parse("[ti:Test]\n[offset:+500]\n[00:12.30]Second\n[00:05.00]First\n[01:00]Third", "x")!!
        assertTrue(l.synced)
        assertEquals(listOf("First", "Second", "Third"), l.lines.map { it.text })
        assertEquals(4_500L, l.lines[0].timeMs)
        assertEquals(11_800L, l.lines[1].timeMs)
        assertEquals(1, l.indexAt(12_000))
        assertEquals(-1, l.indexAt(1_000))
    }

    @Test fun lrcRepeatedStampsAndPlainText() {
        val l = LrcParser.parse("[00:01.00][00:30.00]Chorus\n[00:10.00]Verse", "x")!!
        assertEquals(listOf(1_000L, 10_000L, 30_000L), l.lines.map { it.timeMs })
        val p = LrcParser.parse("\n\nLine one\nLine two", "x")!!
        assertFalse(p.synced); assertEquals("Line one", p.lines.first().text)
        assertNull(LrcParser.parse("   ", "x"))
    }

    // ---------------- artists and formatting
    @Test fun artistsSplit() {
        assertEquals(listOf("Arijit Singh", "Shreya Ghoshal"), splitArtists("Arijit Singh, Shreya Ghoshal"))
        assertEquals(listOf("Pritam", "Arijit Singh"), splitArtists("Pritam feat. Arijit Singh"))
        assertEquals(listOf("A", "B", "C"), splitArtists("A & B / C"))
        assertEquals(listOf(UNKNOWN_ARTIST), splitArtists("  "))
    }

    @Test fun formatting() {
        assertEquals("3:05", formatDuration(185_000))
        assertEquals("1:01:01", formatDuration(3_661_000))
        assertEquals("0:00", formatDuration(-5))
        assertEquals("2 h 5 m", formatListen(125 * 60_000L))
        assertEquals("45 m", formatListen(45 * 60_000L))
        assertEquals("1 song", plural(1, "song"))
        assertEquals("1,200 songs", plural(1200, "song"))
        assertEquals("4.2 MB", formatSize(4_200_000))
        assertEquals("10 PM – 11 PM", hourLabel(22))
        assertEquals("12 AM – 1 AM", hourLabel(0))
    }

    // ---------------- equalizer filter maths
    @Test fun biquadPeakingHitsGainAtCentre() {
        val b = Biquad(); b.peaking(44_100.0, 1_000.0, 1.0, 6.0)
        assertEquals(6.0, b.responseDb(44_100.0, 1_000.0), 0.1)
        assertTrue(b.responseDb(44_100.0, 50.0) < 0.5)
        val s = Biquad(); s.lowShelf(44_100.0, 110.0, 9.0)
        assertTrue(s.responseDb(44_100.0, 30.0) > 7.5)
        assertTrue(s.responseDb(44_100.0, 5_000.0) < 0.5)
    }

    // ---------------- play/pause morph
    @Test fun playPauseMorphEndsOnBothIcons() {
        // morph 0 = play triangle tip at the right middle; 1 = the right pause bar's top-right corner
        assertEquals(0.85f, com.sushant.tarang.ui.components.playPausePoint(1, 2, 0f), 0.001f)
        assertEquals(0.76f, com.sushant.tarang.ui.components.playPausePoint(1, 2, 1f), 0.001f)
        assertEquals((0.85f + 0.76f) / 2, com.sushant.tarang.ui.components.playPausePoint(1, 2, 0.5f), 0.001f)
    }

    // ---------------- stats
    @Test fun streakCountsDaysInARow() {
        assertEquals(3, streakDays(setOf(10, 9, 8, 5), 10))
        assertEquals(2, streakDays(setOf(9, 8), 10))      // yesterday still counts
        assertEquals(0, streakDays(setOf(7), 10))
    }

    @Test fun statsSumRealListeningAndRankSongs() {
        val day = 86_400_000L
        val now = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 20, 21, 0, 0) }.timeInMillis
        val from = now - 3 * day
        val period = StatsPeriod(from, from - 7 * day, (0 until 7).map { "d$it" to from + it * day })
        fun song(id: Long, artist: String) = Song(id, "S$id", artist, "Al", 1, artist, 200_000, 1, "audio/mpeg", "", "/m", "m", "f", 0, 0, 0)
        val byId = mapOf(1L to song(1, "Arijit Singh"), 2L to song(2, "Arijit Singh, Pritam"))
        val rows = listOf(
            PlayEntity(1, 1, from + day + 1000, 120_000, true),
            PlayEntity(2, 1, from + day + 5000, 90_000, true),
            PlayEntity(3, 2, from + 2 * day, 20_000, false),        // under 30 s: time counts, play doesn't
            PlayEntity(4, 2, from - 2 * day, 60_000, true),          // previous period
        )
        val st = buildStats(rows, period, 0, byId, now)
        assertEquals(230_000L, st.totalMs)
        assertEquals(60_000L, st.prevMs)
        assertEquals(2, st.plays)
        assertEquals(1L, st.topSongs.first().first.id)
        assertEquals("Arijit Singh", st.topArtists.first().first)
        assertEquals(210_000L, st.bars[1].second)
        assertEquals(1, st.songsHeard)
    }

    @Test fun unshuffleBringsBackTheOldOrder() {
        // queue was 1,2,3,4,5; shuffled with 3 playing first: 3,5,1,4,2; song 9 added while shuffled
        val now = listOf("3", "5", "1", "4", "2", "9")
        val order = com.sushant.tarang.playback.QueueOrder.restore(now, listOf(1L, 2L, 3L, 4L, 5L))
        assertEquals(listOf("1", "2", "3", "4", "5", "9"), order.map { now[it] })
        // duplicates are matched one by one
        val dup = listOf("2", "1", "2")
        assertEquals(listOf("1", "2", "2"), com.sushant.tarang.playback.QueueOrder.restore(dup, listOf(1L, 2L, 2L)).map { dup[it] })
    }

    // ---------------- 1.5.1
    @Test fun shortDurationsInSeconds() {
        assertEquals("45 s", formatListen(45_000))
        assertEquals("1 s", formatListen(1_500))
        assertEquals("1 m", formatListen(60_000))
        assertEquals("1 h 2 m", formatListen(62 * 60_000L))
        assertEquals("0 m", formatListen(0))
    }

    // ---------------- 1.5.0
    @Test fun yearStoryCountsOnlyThisYear() {
        fun song(id: Long, artist: String) = Song(id, "S$id", artist, "Al", 1, artist, 200_000, 1, "audio/mpeg", "", "/m", "m", "f", 0, 0, 0)
        val byId = mapOf(1L to song(1, "A"), 2L to song(2, "B"), 3L to song(3, "A, C"))
        val y = 2026
        val march = Calendar.getInstance().apply { set(y, Calendar.MARCH, 10, 8, 0, 0) }.timeInMillis       // morning
        val june = Calendar.getInstance().apply { set(y, Calendar.JUNE, 2, 22, 0, 0) }.timeInMillis         // night
        val rows = listOf(
            PlayEntity(1, 1, march, 3_600_000, true), PlayEntity(2, 1, march + 1000, 3_600_000, true),
            PlayEntity(3, 2, june, 600_000, true), PlayEntity(4, 3, june + 1000, 600_000, true),
            PlayEntity(5, 2, startOfYear(y) - 1000, 9_000_000, true),    // last year: left out
        )
        val st = buildYearStory(rows, y, byId)
        assertEquals(8_400_000L, st.totalMs)
        assertEquals(4, st.plays)
        assertEquals(1L, st.topSongs.first().first.id)
        assertEquals("A", st.topArtists.first().first)
        assertEquals(Calendar.MARCH, st.topMonth)
        assertEquals("Morning", st.partOfDay)
    }

    @Test fun genresSplitAndUnknown() {
        fun song(id: Long, g: String) = Song(id, "S$id", "A", "Al", 1, "A", 200_000, 1, "audio/mpeg", "", "/m", "m", "f", 0, 0, 0, g)
        val list = listOf(song(1, "Pop; Dance"), song(2, "pop"), song(3, ""))
        // same rule as Repo.buildLibrary
        val map = LinkedHashMap<String, MutableList<Song>>()
        list.forEach { sg ->
            val names = sg.genre.split(';', '/', ',').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            names.ifEmpty { listOf(UNKNOWN_GENRE) }.forEach { g -> val key = map.keys.firstOrNull { it.equals(g, true) } ?: g; map.getOrPut(key) { ArrayList() } += sg }
        }
        assertEquals(2, map["Pop"]?.size)
        assertEquals(1, map["Dance"]?.size)
        assertEquals(1, map[UNKNOWN_GENRE]?.size)
    }

    private fun pcm(seconds: Double, amp: Double, rate: Int = 44100): ByteBuffer {
        val frames = (seconds * rate).toInt()
        val b = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val v = (kotlin.math.sin(2 * Math.PI * 440 * i / rate) * amp * 32767).toInt().toShort()
            b.putShort(v); b.putShort(v)
        }
        b.flip(); return b
    }

    private fun rmsDb(fx: TarangFx, input: ByteBuffer, chunk: Int = 4096): Double {
        var sum = 0.0; var n = 0L
        val tail = ArrayList<Double>()
        while (input.hasRemaining()) {
            val part = input.slice().order(ByteOrder.nativeOrder()); val len = minOf(chunk, input.remaining())
            part.limit(len); input.position(input.position() + len)
            fx.queueInput(part)
            val out = fx.output.order(ByteOrder.nativeOrder())
            while (out.remaining() >= 2) { val x = out.short / 32768.0; tail += x * x }
        }
        // loudness of the last second (after the level has settled)
        val last = tail.takeLast(44100 * 2)
        last.forEach { sum += it; n++ }
        return 10 * kotlin.math.log10(sum / n)
    }

    @Test fun levellingBringsLoudAndQuietSongsTogether() {
        fun run(amp: Double): Double {
            val fx = TarangFx()
            fx.configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)); fx.flush()
            fx.update(FxParams(levelling = true))
            fx.beginSong(1, null)
            return rmsDb(fx, pcm(8.0, amp))
        }
        val loud = run(0.7); val quiet = run(0.07)       // 20 dB apart
        assertTrue("levelled songs should be within 4 dB ($loud vs $quiet)", kotlin.math.abs(loud - quiet) < 4.0)
        assertEquals(TarangFx.LEVEL_TARGET_DB, loud, 3.0)
    }

    @Test fun levellingOffLeavesSoundAlone() {
        val fx = TarangFx()
        fx.configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)); fx.flush()
        fx.update(FxParams(levelling = false))
        fx.beginSong(1, null)
        val db = rmsDb(fx, pcm(3.0, 0.07))
        assertEquals(20 * kotlin.math.log10(0.07 / kotlin.math.sqrt(2.0)), db, 0.5)
    }

    @Test fun levellingUsesCachedLoudnessAtOnce() {
        val fx = TarangFx()
        var measured: Float? = null
        fx.onMeasured = { _, db -> measured = db }
        fx.configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)); fx.flush()
        fx.update(FxParams(levelling = true))
        val quietDb = (20 * kotlin.math.log10(0.07 / kotlin.math.sqrt(2.0))).toFloat()
        fx.beginSong(7, quietDb)
        val db = rmsDb(fx, pcm(2.5, 0.07))
        assertEquals(TarangFx.LEVEL_TARGET_DB, db, 3.0)
        fx.beginSong(8, null); rmsDb(fx, pcm(0.2, 0.07))   // next song: song 7 gets reported... only if measured ≥ 3 s
        assertNull(measured)
    }
}
