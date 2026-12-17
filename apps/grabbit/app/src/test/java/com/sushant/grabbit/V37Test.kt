package com.sushant.grabbit

import com.sushant.grabbit.download.AudioLabel
import com.sushant.grabbit.download.DlOpts
import com.sushant.grabbit.download.DownloadArgs
import com.sushant.grabbit.download.GlobalOpts
import com.sushant.grabbit.engine.Errors
import com.sushant.grabbit.engine.PlaylistParser
import com.sushant.grabbit.engine.YtPlaylistParser
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 3.7: no "Stable volume" (DRC) audio, honest labels, playlist songs that need a login, retries. */
class V37Test {
    private fun f(q: String, yt: Boolean, o: DlOpts = DlOpts(), premium: Boolean = false, g: GlobalOpts = GlobalOpts()) =
        DownloadArgs.build(q, false, "/x", o, g, yt, premium)
    private fun List<Pair<String, String?>>.v(k: String) = firstOrNull { it.first == k }?.second

    @Test fun youtubeAvoidsStableVolumeCopy() {
        assertEquals("ba[format_id!*=-drc]/ba/b", f("audio", true).v("-f"))
        assertEquals("774/141/ba[format_id!*=-drc]/ba/b", f("audio", true, premium = true).v("-f"))
        assertEquals("ba[abr>=152][format_id!*=-drc]/ba[format_id!*=-drc]/ba[abr>=152]/ba/b", f("a160", true).v("-f"))
        assertEquals("bv*+ba[format_id!*=-drc]/bv*+ba/b", f("best", true).v("-f"))
        assertEquals("bv*+ba[format_id!*=-drc]/bv*+ba/b", f("h720", true).v("-f"))
    }

    @Test fun otherSitesUnchanged() {
        assertEquals("ba/b", f("audio", false).v("-f"))
        assertEquals("ba[abr>=152]/ba/b", f("a160", false).v("-f"))
        assertEquals("bv*+ba/b", f("best", false).v("-f"))
        assertEquals("bv*+ba/b", f("h720", false).v("-f"))
    }

    @Test fun gentleConnectionsOnlyWhenAsked() {
        val normal = DownloadArgs.build("best", false, "/x", DlOpts(), GlobalOpts(faster = true, multiConn = true), true)
        assertTrue(normal.v("--downloader-args")!!.contains("-x 16 -s 16"))
        val gentle = DownloadArgs.build("best", false, "/x", DlOpts(), GlobalOpts(faster = true, multiConn = true, gentle = true), true)
        assertTrue(gentle.v("--downloader-args")!!.contains("-x 4 -s 4"))
    }

    @Test fun honestLabels() {
        assertEquals("Opus · 160 kbps · Stable volume", AudioLabel.label("251-drc", "opus", 160.0, "best"))
        assertEquals("AAC · 96 kbps · from video", AudioLabel.label("18", "mp4a.40.2", 96.0, "best", fromVideo = true))
        assertEquals("AAC · from video", AudioLabel.label("18", "mp4a.40.2", 0.0, "best", fromVideo = true))
        assertEquals("MP3 (from Opus 160 kbps) · Stable volume", AudioLabel.label("251-drc", "opus", 160.0, "mp3"))
        // Unchanged for normal streams
        assertEquals("Opus · 160 kbps", AudioLabel.label("251", "opus", 160.0, "best"))
        assertEquals("Opus · 256 kbps · Premium", AudioLabel.label("774", "opus", 256.0, "best"))
    }

    @Test fun retryOnlyWhatCanChange() {
        assertTrue(Errors.worthRetry("ERROR: [youtube] abc: HTTP Error 429: Too Many Requests"))
        assertTrue(Errors.worthRetry("ERROR: [youtube] abc: Sign in to confirm you're not a bot"))
        assertTrue(Errors.worthRetry("ERROR: unable to download video data: HTTP Error 403: Forbidden"))
        assertTrue(Errors.worthRetry("Connection reset by peer"))
        assertFalse(Errors.worthRetry("ERROR: [youtube] abc: Private video. Sign in if you've been granted access"))
        assertFalse(Errors.worthRetry("ERROR: [youtube] abc: Video unavailable. This video has been removed by the uploader"))
        assertFalse(Errors.worthRetry("ERROR: [youtube] abc: The uploader has not made this video available in your country"))
        assertFalse(Errors.worthRetry(""))
    }

    private fun pl(vararg e: Pair<String, String>) = JSONObject().put("entries", JSONArray().apply {
        e.forEachIndexed { i, (title, avail) ->
            put(JSONObject().put("id", "id$i").put("title", title).put("url", "https://www.youtube.com/watch?v=id$i")
                .apply { if (avail.isNotEmpty()) put("availability", avail) })
        }
    })

    @Test fun loginSongsPickableWhenLoggedIn() {
        val j = pl("Song" to "", "Age song" to "needs_auth", "Premium song" to "premium_only", "Gone" to "private", "[Deleted video]" to "")
        val out = PlaylistParser.entries(j, 0, "YouTube")
        assertEquals(listOf(true, false, false, false, false), out.map { it.available })
        val inn = PlaylistParser.entries(j, 0, "YouTube", loggedIn = true)
        assertEquals(listOf(true, true, true, false, false), inn.map { it.available })
    }

    @Test fun ownReaderLoginSongs() {
        val v = listOf(
            YtPlaylistParser.Vid("a", "Song", 200, "", true),
            YtPlaylistParser.Vid("b", "Age song", 200, "", false),
            YtPlaylistParser.Vid("c", "[Private video]", 0, "", false),
        )
        assertEquals(listOf(true, false, false), YtPlaylistParser.toEntries(v).map { it.available })
        assertEquals(listOf(true, true, false), YtPlaylistParser.toEntries(v, loggedIn = true).map { it.available })
    }
}
