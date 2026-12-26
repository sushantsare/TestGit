package com.sushant.vidone

import androidx.compose.ui.graphics.Color
import com.sushant.vidone.data.AbLoop
import com.sushant.vidone.data.BugReport
import com.sushant.vidone.data.Fade
import com.sushant.vidone.data.Fmt
import com.sushant.vidone.data.Formats
import com.sushant.vidone.data.NaturalOrder
import com.sushant.vidone.data.NewTag
import com.sushant.vidone.data.Nomedia
import com.sushant.vidone.data.Scanner
import com.sushant.vidone.data.Settings
import com.sushant.vidone.data.SortBy
import com.sushant.vidone.data.SortPick
import com.sushant.vidone.data.SubtitleParser
import com.sushant.vidone.data.UsbKey
import com.sushant.vidone.data.homeSort
import com.sushant.vidone.data.sortOf
import com.sushant.vidone.data.upgraded
import com.sushant.vidone.data.withFolderSort
import com.sushant.vidone.ui.FabScroll
import com.sushant.vidone.ui.player.Aspect
import com.sushant.vidone.ui.player.aspectScale
import com.sushant.vidone.ui.theme.PlayerColors
import com.sushant.vidone.ui.theme.Warmth
import kotlinx.serialization.json.Json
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
        assertEquals(0L, Fmt.resumeFrom(3_000, 600_000)) // too early to bother
        assertEquals(120_000L, Fmt.resumeFrom(120_000, 600_000))
        assertEquals(0L, Fmt.resumeFrom(595_000, 600_000)) // at the very end: start again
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

    @Test fun floatingButtonHidesGoingDownAndReturnsGoingUp() {
        val f = FabScroll(slopPx = 30f)
        assertTrue(f.visible)
        f.moved(-10f); assertTrue("a finger wobble doesn't hide it", f.visible)
        f.moved(-25f); assertFalse("down the list hides it", f.visible)
        f.moved(10f); assertFalse("a small move up isn't enough", f.visible)
        f.moved(25f); assertTrue("up brings it back at once, not only at the top", f.visible)
        f.moved(0f); assertTrue("a list that can't scroll never hides it", f.visible)
        f.moved(-100f); f.reset(); assertTrue("a new list starts with the button", f.visible)
    }

    @Test fun usbKeysSurviveReplugging() {
        val k = UsbKey.of("ABCD-1234", "Movies/Hindi/a b.mkv")
        assertTrue(UsbKey.isUsb(k)); assertFalse(UsbKey.isUsb("/storage/emulated/0/a.mkv"))
        assertEquals("ABCD-1234", UsbKey.drive(k))
        assertEquals("Movies/Hindi/a b.mkv", UsbKey.path(k))
        assertEquals("Movies/Hindi", UsbKey.parent(UsbKey.path(k)))
        assertEquals("", UsbKey.parent("a.mkv"))
        assertEquals("", UsbKey.path(UsbKey.of("ABCD-1234", "")))
        assertEquals("ABCD-1234:Movies/Hindi/a b.mkv", UsbKey.docId(UsbKey.drive(k), UsbKey.path(k)))
    }

    @Test fun rareVideoTypesAreFound() {
        listOf("a.rmvb", "a.RM", "a.wmv", "a.asf", "a.divx", "a.f4v", "a.mts", "a.3g2", "a.mxf", "a.ogm", "a.vob", "a.mkv").forEach { assertTrue(it, Scanner.isVideo(it)) }
        listOf("a.dat", "a.txt", "a.jpg", "mkv").forEach { assertFalse(it, Scanner.isVideo(it)) }
        assertTrue(Scanner.isVcdHeader("RIFF1234CDXA".toByteArray()))
        assertFalse(Scanner.isVcdHeader("RIFF1234WAVE".toByteArray()))
    }

    @Test fun formatNamesAreShort() {
        assertEquals("H.265", Formats.name("video/hevc")); assertEquals("AC3", Formats.name("audio/ac3")); assertEquals("FOO", Formats.name("video/x-foo"))
    }

    @Test fun sortStartsAtoZAndOldPhonesMoveOnce() {
        assertEquals(SortPick(SortBy.NAME, true), Settings().homeSort)
        assertEquals(SortPick(SortBy.NAME, true), Settings().sortOf("/any"))
        // saved by 1.3.0 with its default, newest first
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val old = json.decodeFromString(Settings.serializer(), """{"sortBy":"DATE","sortAsc":false,"theme":"DARK"}""").upgraded()
        assertEquals(SortPick(SortBy.NAME, true), old.homeSort)
        // from then on "newest first" is his own choice and survives a restart
        val again = json.decodeFromString(Settings.serializer(), json.encodeToString(Settings.serializer(), old.copy(sortBy = SortBy.DATE, sortAsc = false))).upgraded()
        assertEquals(SortPick(SortBy.DATE, false), again.homeSort)
        // another choice made in 1.3.0 stays
        assertEquals(SortPick(SortBy.SIZE, false), Settings(sortBy = SortBy.SIZE, sortAsc = false).upgraded().homeSort)
    }

    @Test fun aFolderKeepsItsOwnSort() {
        val s = Settings().withFolderSort("/a", SortPick(SortBy.DATE, false))
        assertEquals(SortPick(SortBy.DATE, false), s.sortOf("/a"))
        assertEquals(SortPick(), s.sortOf("/b")); assertEquals(SortPick(), s.homeSort)
        assertTrue("A to Z needs no entry", s.withFolderSort("/a", SortPick()).folderSorts.isEmpty())
        assertEquals("the home sort never reaches into folders", SortPick(), s.copy(sortBy = SortBy.SIZE).sortOf("/b"))
    }

    @Test fun zoomPercentIsMeasuredAgainstFit() {
        assertEquals(1f, aspectScale(Aspect.FIT, 1920, 1080, 2400, 1080)!!, 0.001f)
        assertEquals(1.25f, aspectScale(Aspect.CROP, 1920, 1080, 2400, 1080)!!, 0.001f)
        assertEquals(640f / 1920f, aspectScale(Aspect.ORIGINAL, 640, 360, 2400, 1080)!!, 0.001f)
        assertEquals(null, aspectScale(Aspect.STRETCH, 1920, 1080, 2400, 1080))
        assertEquals(null, aspectScale(Aspect.CROP, 0, 0, 2400, 1080))
    }

    @Test fun barsWarmUpWithoutAVisibleStep() {
        assertEquals(0f, Warmth.ofBrightness(0.5f), 0f); assertEquals(1f, Warmth.ofBrightness(1f), 0f)
        assertEquals(0f, Warmth.ofVolume(1f, 2f), 0f); assertEquals(1f, Warmth.ofVolume(1.5f, 1.5f), 0f); assertEquals(0f, Warmth.ofVolume(1f, 1f), 0f)
        assertEquals(PlayerColors.lilac, Warmth.bar(0f)); assertEquals(Color(0xFFFF3B30), Warmth.bar(1f)); assertEquals(PlayerColors.white, Warmth.text(0f))
        for (i in 1..100) {
            for (f in listOf(Warmth::bar, Warmth::text)) {
                val a = f((i - 1) / 100f); val b = f(i / 100f)
                val step = maxOf(kotlin.math.abs(a.red - b.red), kotlin.math.abs(a.green - b.green), kotlin.math.abs(a.blue - b.blue))
                assertTrue("step at $i: $step", step < 0.03f)
            }
        }
    }

    @Test fun bugReportHasEverythingClaudeNeeds() {
        val text = BugReport.build(
            BugReport.Facts(
                app = "VidOne", versionName = "1.0.0", versionCode = 1, android = "17", api = 37, device = "Google Pixel 8",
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
