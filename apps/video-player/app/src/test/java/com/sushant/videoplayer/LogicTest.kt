package com.sushant.videoplayer

import com.sushant.videoplayer.data.AbLoop
import com.sushant.videoplayer.data.BugReport
import com.sushant.videoplayer.data.Fade
import com.sushant.videoplayer.data.Fmt
import com.sushant.videoplayer.data.KidsUnlock
import com.sushant.videoplayer.data.KidsUnlock.Corner
import com.sushant.videoplayer.data.NaturalOrder
import com.sushant.videoplayer.data.NewTag
import com.sushant.videoplayer.data.Nomedia
import com.sushant.videoplayer.data.SubtitleParser
import com.sushant.videoplayer.data.cornerOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun durations() {
        assertEquals("0:00", Fmt.duration(0))
        assertEquals("0:59", Fmt.duration(59_999))
        assertEquals("58:40", Fmt.duration(3_520_000))
        assertEquals("1:04:12", Fmt.duration(3_852_000))
        assertEquals("+0:45", Fmt.signed(45_000))
        assertEquals("−1:10", Fmt.signed(-70_000))
    }

    @Test fun resumeAndWatched() {
        assertEquals(0L, Fmt.resumeFrom(3_000, 600_000))          // too early to bother
        assertEquals(120_000L, Fmt.resumeFrom(120_000, 600_000))
        assertEquals(0L, Fmt.resumeFrom(595_000, 600_000))        // at the very end: start again
        assertTrue(Fmt.isWatched(540_000, 600_000))
        assertFalse(Fmt.isWatched(100_000, 600_000))
    }

    @Test fun naturalOrderPutsLecture2BeforeLecture10() {
        val names = listOf("Lecture 10", "Lecture 2", "lecture 1", "Lecture 2a")
        assertEquals(listOf("lecture 1", "Lecture 2", "Lecture 2a", "Lecture 10"), names.sortedWith(NaturalOrder.by { it }))
    }

    @Test fun abLoop() {
        var ab = AbLoop()
        ab = ab.withPoint(10_000); assertFalse(ab.active)
        ab = ab.withPoint(10_200); assertFalse("B too close to A is ignored", ab.active)
        ab = ab.withPoint(20_000); assertTrue(ab.active)
        assertEquals(10_000L, ab.check(20_000))
        assertNull(ab.check(15_000))
    }

    @Test fun subtitlesSrt() {
        val cues = SubtitleParser.parse("a.srt", "1\n00:00:01,000 --> 00:00:04,000\nHello <i>there</i>\n\n2\n00:00:05,500 --> 00:00:07,000\nSecond\n")
        assertEquals(2, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(5_500L, cues[1].startMs)
        assertTrue(cues[0].text.contains("Hello"))
    }

    @Test fun fadeRisesGentlyToFull() {
        assertEquals(0.15f, Fade.volumeAt(0), 0.001f)
        assertEquals(1f, Fade.volumeAt(Fade.STEPS), 0.001f)
        var prev = 0f
        for (i in 0..Fade.STEPS) { val v = Fade.volumeAt(i); assertTrue("never goes down", v >= prev); prev = v }
        assertTrue("whole ramp under half a second", Fade.STEPS * Fade.STEP_MS <= 500)
    }

    @Test fun newTagOnlyForUnplayedRecentVideos() {
        val now = 100L * 86_400_000L
        val day = 86_400_000L
        assertTrue(NewTag.isNew(now - 2 * day, playedEver = false, days = 7, now = now))
        assertFalse("played", NewTag.isNew(now - 2 * day, playedEver = true, days = 7, now = now))
        assertFalse("too old", NewTag.isNew(now - 8 * day, playedEver = false, days = 7, now = now))
        assertFalse("setting off", NewTag.isNew(now - day, playedEver = false, days = 0, now = now))
        assertTrue(NewTag.isNew(now - 20 * day, playedEver = false, days = 30, now = now))
    }

    @Test fun nomediaHidesTheFolderAndEverythingBelowIt() {
        val marked = setOf("/storage/emulated/0/WhatsApp/Media/.Statuses", "/storage/emulated/0/Secret")
        assertTrue(Nomedia.inside("/storage/emulated/0/Secret", marked))
        assertTrue(Nomedia.inside("/storage/emulated/0/Secret/Clips/2026", marked))
        assertFalse(Nomedia.inside("/storage/emulated/0/SecretMovies", marked))
        assertFalse(Nomedia.inside("/storage/emulated/0/Movies", marked))
        assertFalse(Nomedia.inside("/storage/emulated/0/Movies", emptySet()))
    }

    @Test fun kidsLockNeedsAllFourCornersClockwise() {
        val k = KidsUnlock()
        assertFalse(k.tap(Corner.TOP_LEFT)); assertFalse(k.tap(Corner.TOP_RIGHT)); assertFalse(k.tap(Corner.BOTTOM_RIGHT))
        assertTrue(k.tap(Corner.BOTTOM_LEFT))
        // wrong order starts again
        val w = KidsUnlock()
        w.tap(Corner.TOP_LEFT); w.tap(Corner.BOTTOM_RIGHT)
        assertEquals(0, w.progress)
        assertFalse(w.tap(Corner.TOP_RIGHT))
        // a fresh top-left after a mistake counts as the first tap
        w.tap(Corner.TOP_LEFT); w.tap(Corner.TOP_RIGHT); w.tap(Corner.BOTTOM_RIGHT)
        assertTrue(w.tap(Corner.BOTTOM_LEFT))
    }

    @Test fun cornersOfTheScreen() {
        assertEquals(Corner.TOP_LEFT, cornerOf(10f, 10f, 1000f, 500f))
        assertEquals(Corner.TOP_RIGHT, cornerOf(990f, 10f, 1000f, 500f))
        assertEquals(Corner.BOTTOM_RIGHT, cornerOf(990f, 490f, 1000f, 500f))
        assertEquals(Corner.BOTTOM_LEFT, cornerOf(10f, 490f, 1000f, 500f))
        assertNull(cornerOf(500f, 250f, 1000f, 500f))
    }

    @Test fun bugReportHasEverythingClaudeNeeds() {
        val text = BugReport.build(
            BugReport.Facts(
                app = "Video Player", versionName = "1.0.0", versionCode = 1, android = "17", api = 37, device = "Google Pixel 8",
                fontScale = 1.4f, widthDp = 411, heightDp = 914, theme = "DARK", pureBlack = true,
                counters = mapOf("videos_played" to 3L), crashLog = "=== old\nA\n=== 04 Dec 2026 · v1.0.0\njava.lang.IllegalStateException: boom",
                recentLog = "I/VideoPlayer: hello", time = "04 Dec 2026 10:00:00",
            ),
        )
        listOf("version: 1.0.0 (1)", "API 37", "Google Pixel 8", "fontScale: 1.4", "411x914 dp", "theme: DARK · pureBlack: true",
            "videos_played = 3", "IllegalStateException: boom", "I/VideoPlayer: hello").forEach { assertTrue(it, text.contains(it)) }
        assertTrue("only the last crash", !text.contains("=== old"))
    }
}
