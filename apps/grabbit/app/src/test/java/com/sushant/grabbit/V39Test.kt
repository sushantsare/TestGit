package com.sushant.grabbit

import com.sushant.grabbit.data.Sites
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 3.7.2: a YouTube login is recognised even when YouTube never sets LOGIN_INFO; other sites are unchanged. */
class V39Test {
    private fun site(key: String) = Sites.logins.first { it.key == key }

    @Test fun youtubeLoginSeenFromGoogleAccountCookiesOnYoutube() {
        val yt = site("youtube")
        listOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PSID", "__Secure-3PSID", "SID").forEach {
            assertTrue(it, yt.isSessionCookie(it, "youtube.com"))
            assertTrue(it, yt.isSessionCookie(it, ".youtube.com"))
            assertTrue(it, yt.isSessionCookie(it, "m.youtube.com"))
        }
        assertTrue(yt.isSessionCookie("LOGIN_INFO", "youtube.com"))   // still accepted when YouTube does set it
        assertTrue(yt.isSessionCookie("LOGIN_INFO", null))
    }

    @Test fun googleCookiesOnGoogleAloneDoNotCount() {
        val yt = site("youtube")
        // signed in to Google, but the YouTube step not done yet: not a YouTube login
        assertFalse(yt.isSessionCookie("SAPISID", "google.com"))
        assertFalse(yt.isSessionCookie("SID", ".google.com"))
        assertFalse(yt.isSessionCookie("SID", "notyoutube.com"))
        assertFalse(yt.isSessionCookie("SID", null))
        // cookies that say nothing about a login
        assertFalse(yt.isSessionCookie("VISITOR_INFO1_LIVE", "youtube.com"))
        assertFalse(yt.isSessionCookie("YSC", "youtube.com"))
        assertFalse(yt.isSessionCookie("PREF", "youtube.com"))
    }

    @Test fun otherSitesStillNeedExactlyTheirOwnSessionCookie() {
        val expected = mapOf("instagram" to "sessionid", "threads" to "sessionid", "facebook" to "c_user", "x" to "auth_token",
            "reddit" to "reddit_session", "tiktok" to "sessionid", "pinterest" to "_pinterest_sess", "vimeo" to "vimeo")
        expected.forEach { (key, cookie) ->
            val s = site(key)
            assertTrue(key, s.altSession.isEmpty())
            assertTrue(key, s.isSessionCookie(cookie, s.domains.first()))
            assertTrue(key, s.isSessionCookie(cookie, null))
            listOf("SID", "SAPISID", "LOGIN_INFO", "csrftoken", "datr").filter { it != cookie }
                .forEach { assertFalse("$key/$it", s.isSessionCookie(it, s.domains.first())) }
        }
    }
}
