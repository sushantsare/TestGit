package com.sushant.grabbit

import com.sushant.grabbit.engine.Errors
import com.sushant.grabbit.engine.FormatCheck
import com.sushant.grabbit.engine.YtEngine
import com.sushant.grabbit.engine.YtPot
import com.sushant.grabbit.engine.YtPotParser
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 3.8: JavaScript runtime, YouTube Music client, PO tokens, format check. */
class V40Test {
    private fun List<Pair<String, String?>>.v(k: String) = firstOrNull { it.first == k }?.second

    @Test fun runtimeOnEveryYouTubeRequest() {
        val a = YtEngine.args("https://www.youtube.com/watch?v=abcdefghijk", "/data/app/lib/arm64/libqjs.so")
        assertEquals("quickjs:/data/app/lib/arm64/libqjs.so", a.v("--js-runtimes"))
        assertNull(a.v("--extractor-args"))
        // No runtime found: nothing added (same as before 3.8)
        assertTrue(YtEngine.args("https://www.youtube.com/watch?v=abcdefghijk", null).isEmpty())
    }

    @Test fun musicLinksUseTheMusicClientFirst() {
        val a = YtEngine.args("https://music.youtube.com/watch?v=abcdefghijk&si=x", "/q")
        assertEquals("youtube:player_client=web_music,default", a.v("--extractor-args"))
        assertTrue(YtEngine.isMusic("https://MUSIC.youtube.com/playlist?list=1"))
        assertFalse(YtEngine.isMusic("https://www.youtube.com/watch?v=music"))
    }

    @Test fun poTokenArgs() {
        val pot = YtPot.Tokens("CgtWaXNpdG9y", "GVS-tok_1=", "PLAYER-tok")
        val a = YtEngine.args("https://music.youtube.com/watch?v=abcdefghijk", "/q", pot).v("--extractor-args")!!
        assertEquals("youtube:player_client=web_music,web,default;visitor_data=CgtWaXNpdG9y;player_skip=webpage,configs;" +
            "po_token=web.gvs+GVS-tok_1=,web_music.gvs+GVS-tok_1=,web.player+PLAYER-tok,web_music.player+PLAYER-tok", a)
        val b = YtEngine.args("https://www.youtube.com/watch?v=abcdefghijk", "/q", YtPot.Tokens("V", "G", null)).v("--extractor-args")!!
        assertEquals("youtube:player_client=web,default;visitor_data=V;player_skip=webpage,configs;po_token=web.gvs+G,web_music.gvs+G", b)
    }

    @Test fun videoIds() {
        assertEquals("dQw4w9WgXcQ", YtEngine.videoId("https://music.youtube.com/watch?v=dQw4w9WgXcQ&list=RD"))
        assertEquals("dQw4w9WgXcQ", YtEngine.videoId("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals("dQw4w9WgXcQ", YtEngine.videoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertNull(YtEngine.videoId("https://www.youtube.com/playlist?list=PL123"))
    }

    private fun challengeArray() = JSONArray()
        .put("msg").put(JSONArray().put(JSONObject.NULL).put("var x=1;")).put(JSONArray().put(JSONObject.NULL).put("https://u"))
        .put("hash").put("PROGRAM").put("trayride").put(JSONObject.NULL).put("blob")

    @Test fun challengePlain() {
        val j = JSONObject(YtPotParser.challenge(JSONArray().put(challengeArray()).toString()))
        assertEquals("var x=1;", j.getString("script"))
        assertEquals("PROGRAM", j.getString("program"))
        assertEquals("trayride", j.getString("globalName"))
    }

    @Test fun challengeScrambled() {
        val plain = challengeArray().toString().toByteArray().map { (it - 97).toByte() }.toByteArray()
        val scrambled = java.util.Base64.getEncoder().encodeToString(plain).replace('+', '-').replace('/', '_')
        val j = JSONObject(YtPotParser.challenge(JSONArray().put(JSONObject.NULL).put(scrambled).toString()))
        assertEquals("PROGRAM", j.getString("program"))
        assertEquals("trayride", j.getString("globalName"))
    }

    @Test fun integrityAndTokens() {
        val token = java.util.Base64.getEncoder().encodeToString(byteArrayOf(1, 2, (-1).toByte()))
        val (bytes, ttl) = YtPotParser.integrity(JSONArray().put(token).put(43200).toString())
        assertEquals("1,2,255", bytes)
        assertEquals(43200L, ttl)
        assertEquals("_-8", YtPotParser.u8ToBase64("255,239").removeSuffix("="))
    }

    @Test fun potOnlyWhereItCanHelp() {
        assertTrue(Errors.potMayHelp("ERROR: unable to download video data: HTTP Error 403: Forbidden"))
        assertTrue(Errors.potMayHelp("ERROR: [youtube] x: Requested format is not available. Use --list-formats"))
        assertTrue(Errors.potMayHelp("ERROR: [youtube] x: Sign in to confirm you're not a bot"))
        assertFalse(Errors.potMayHelp("ERROR: [youtube] x: Private video. Sign in if you've been granted access"))
        assertFalse(Errors.potMayHelp("ERROR: [youtube] x: Video unavailable. HTTP Error 403"))
        assertFalse(Errors.potMayHelp("Connection reset by peer"))
    }

    @Test fun formatCheckSummary() {
        val out = """
            [youtube] Extracting URL: https://music.youtube.com/watch?v=abcdefghijk
            WARNING: [youtube] abcdefghijk: web_music client https formats require a GVS PO Token which was not provided.
            ID      EXT   RESOLUTION FPS CH |   FILESIZE   TBR PROTO | VCODEC          VBR ACODEC      ABR ASR MORE INFO
            ---------------------------------------------------------------------------------------------------------------
            sb0     mhtml 48x27        0    |                  mhtml | images                                  storyboard
            139     m4a   audio only      2 |    1.10MiB   49k https | audio only          mp4a.40.5   49k 22k low, m4a_dash
            251-drc webm  audio only      2 |    3.62MiB  131k https | audio only          opus       131k 48k low, DRC, webm_dash
            251     webm  audio only      2 |    3.62MiB  131k https | audio only          opus       131k 48k low, webm_dash
            774     webm  audio only      2 |    7.10MiB  256k https | audio only          opus       256k 48k high, webm_dash
            18      mp4   640x360     25  2 |   10.01MiB  500k https | avc1.42001E       mp4a.40.2       44k 360p
        """.trimIndent()
        val s = FormatCheck.summary(FormatCheck.Way("C · test", 4200, out, null))
        assertTrue(s, s.contains("Formats: 5 in all, 4 audio only"))
        assertTrue(s, s.contains("Best audio: 774 · about 256 kbps"))
        assertTrue(s, s.contains("WARNING: [youtube] abcdefghijk: web_music client"))
        val f = FormatCheck.summary(FormatCheck.Way("A", 900, "", "ERROR: [youtube] x: Sign in to confirm you're not a bot"))
        assertTrue(f, f.contains("Formats: 0 in all") && f.contains("Sign in to confirm"))
    }
}
