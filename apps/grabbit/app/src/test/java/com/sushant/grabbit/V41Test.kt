package com.sushant.grabbit

import android.content.SharedPreferences
import com.sushant.grabbit.data.PremiumState
import com.sushant.grabbit.download.DlOpts
import com.sushant.grabbit.download.DownloadArgs
import com.sushant.grabbit.download.GlobalOpts
import com.sushant.grabbit.download.TitleCase
import com.sushant.grabbit.engine.YtEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 3.9: quick Premium try, learning whether a login has Premium, Title Case names. */
class V41Test {
    private fun List<Pair<String, String?>>.v(k: String) = firstOrNull { it.first == k }?.second

    @Test fun titleCase() {
        val cases = mapOf(
            "AYE MERE HUMSAFAR" to "Aye Mere Humsafar",
            "TUM HI HO DJ MIX" to "Tum Hi Ho DJ Mix",
            "Tum Hi Ho - AR Rahman ft. KK" to "Tum Hi Ho - AR Rahman Ft. KK",
            "tum hi ho - arijit singh" to "Tum Hi Ho - Arijit Singh",
            "T-Series" to "T-Series",
            "don't stop (OFFICIAL VIDEO)" to "Don't Stop (OFFICIAL VIDEO)",
            "Qayamat Se Qayamat Tak | 4K" to "Qayamat Se Qayamat Tak | 4K",
            "आये मेरे हमसफ़र" to "आये मेरे हमसफ़र",
            "dj snake" to "DJ Snake",
            "ROCKY III" to "Rocky III",
            "i love you" to "I Love You",
            "AR RAHMAN HITS" to "AR Rahman Hits",
            "lofi mix 2026" to "LoFi Mix 2026",
            "" to "",
        )
        cases.forEach { (inp, want) -> assertEquals(inp, want, TitleCase.apply(inp)) }
        // Applying twice changes nothing
        cases.values.forEach { assertEquals(it, TitleCase.apply(it)) }
    }

    @Test fun quickPremiumAsksOnlyForPremium() {
        val a = DownloadArgs.build("audio", false, "/x", DlOpts(), GlobalOpts(), true, premiumAudio = true, premiumStrict = true)
        assertEquals("774/141", a.v("-f"))
        val full = DownloadArgs.build("audio", false, "/x", DlOpts(), GlobalOpts(), true, premiumAudio = true)
        assertEquals("774/141/ba[format_id!*=-drc]/ba/b", full.v("-f"))
        // Strict only means anything with Premium
        assertEquals("ba[format_id!*=-drc]/ba/b", DownloadArgs.build("audio", false, "/x", DlOpts(), GlobalOpts(), true, premiumStrict = true).v("-f"))
        assertEquals("web_music,web", YtEngine.premiumClients("https://music.youtube.com/watch?v=abcdefghijk"))
        assertEquals("web,web_music", YtEngine.premiumClients("https://www.youtube.com/watch?v=abcdefghijk"))
        assertEquals("youtube:player_client=web_music,web",
            YtEngine.args("https://music.youtube.com/watch?v=abcdefghijk", "/q", null, "web_music,web").v("--extractor-args"))
    }

    @Test fun titleCasePluginAndTypedNames() {
        val plain = DownloadArgs.build("best", false, "/x", DlOpts(), GlobalOpts(), false, titleCaseDir = "/p")
        assertEquals("/p", plain.v("--plugin-dirs"))
        assertEquals("GrabbitTitleCase:when=pre_process", plain.v("--use-postprocessor"))
        assertNull(plain.v("--replace-in-metadata"))
        // A name typed with the pencil: tags get it exactly, the plugin leaves title/track alone
        val typed = DownloadArgs.build("audio", false, "/x", DlOpts(name = "my EXACT name \\ x"), GlobalOpts(), true, titleCaseDir = "/p")
        assertEquals("GrabbitTitleCase:when=pre_process;skip=title,track", typed.v("--use-postprocessor"))
        assertEquals("title,track", typed.v("--replace-in-metadata"))
        assertEquals("my EXACT name \\\\ x", typed.v("(?s)^.*$"))
        // A playlist song's automatic name is not a typed one
        val pl = DownloadArgs.build("audio", false, "/x", DlOpts(name = "001 - Song", grp = "g1", gi = 1), GlobalOpts(), true, titleCaseDir = "/p")
        assertEquals("GrabbitTitleCase:when=pre_process", pl.v("--use-postprocessor"))
        assertNull(pl.v("--replace-in-metadata"))
        // No plugin folder: nothing added (names as before)
        assertNull(DownloadArgs.build("best", false, "/x", DlOpts(), GlobalOpts(), false).v("--plugin-dirs"))
    }

    @Test fun learnsPremium() {
        var clock = 1_000_000L
        PremiumState.initForTest(MapPrefs(), { clock })
        assertEquals(PremiumState.State.UNKNOWN, PremiumState.state)
        PremiumState.record(false)
        assertTrue("one miss isn't enough", PremiumState.worthTrying())
        PremiumState.record(false)
        assertEquals(PremiumState.State.NONE, PremiumState.state)
        assertFalse(PremiumState.worthTrying())
        clock += PremiumState.NONE_FOR_MS + 1
        assertTrue("after 3 days it's tried again", PremiumState.worthTrying())
        PremiumState.record(true)
        assertEquals(PremiumState.State.FOUND, PremiumState.state)
        PremiumState.record(false); assertEquals(PremiumState.State.FOUND, PremiumState.state)
        PremiumState.record(false); assertEquals("Premium ended", PremiumState.State.NONE, PremiumState.state)
        PremiumState.reset()
        assertEquals(PremiumState.State.UNKNOWN, PremiumState.state)
    }

    /** In-memory SharedPreferences for the test. */
    private class MapPrefs : SharedPreferences {
        val m = HashMap<String, Any?>()
        override fun getAll(): MutableMap<String, *> = m
        override fun getString(k: String?, d: String?) = m[k] as String? ?: d
        override fun getStringSet(k: String?, d: MutableSet<String>?) = d
        override fun getInt(k: String?, d: Int) = m[k] as Int? ?: d
        override fun getLong(k: String?, d: Long) = m[k] as Long? ?: d
        override fun getFloat(k: String?, d: Float) = m[k] as Float? ?: d
        override fun getBoolean(k: String?, d: Boolean) = m[k] as Boolean? ?: d
        override fun contains(k: String?) = m.containsKey(k)
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            val e = HashMap<String, Any?>(); var clear = false
            override fun putString(k: String?, v: String?) = this.also { e[k!!] = v }
            override fun putStringSet(k: String?, v: MutableSet<String>?) = this.also { e[k!!] = v }
            override fun putInt(k: String?, v: Int) = this.also { e[k!!] = v }
            override fun putLong(k: String?, v: Long) = this.also { e[k!!] = v }
            override fun putFloat(k: String?, v: Float) = this.also { e[k!!] = v }
            override fun putBoolean(k: String?, v: Boolean) = this.also { e[k!!] = v }
            override fun remove(k: String?) = this.also { e[k!!] = null }
            override fun clear() = this.also { clear = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() { if (clear) m.clear(); e.forEach { (k, v) -> if (v == null) m.remove(k) else m[k] = v } }
        }
    }
}
