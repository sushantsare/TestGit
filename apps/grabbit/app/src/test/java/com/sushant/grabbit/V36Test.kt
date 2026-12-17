package com.sushant.grabbit

import com.sushant.grabbit.engine.FbPreview
import com.sushant.grabbit.engine.FbPreviewParser
import com.sushant.grabbit.engine.FbStory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V36Test {
    @Test fun shareLinksStopAtTheFirstRealPage() {
        assertTrue(FbStory.isFinal("https://www.facebook.com/reel/1234567890123456/?mibextid=abc"))
        assertTrue(FbStory.isFinal("https://www.facebook.com/watch/?v=10153231379946729"))
        assertTrue(FbStory.isFinal("https://m.facebook.com/stories/123/456/"))
        assertTrue(FbStory.isFinal("https://www.facebook.com/somepage/videos/1234567890/"))
        assertTrue(FbStory.isFinal("https://www.facebook.com/photo.php?fbid=123"))
        assertTrue(FbStory.isFinal("https://www.facebook.com/permalink.php?story_fbid=1&id=2"))
        assertTrue(FbStory.isFinal("https://fb.watch/abcDEF/"))
        assertFalse(FbStory.isFinal("https://www.facebook.com/share/r/1AbCdEf/"))
        assertFalse(FbStory.isFinal("https://www.facebook.com/login/?next=x"))
        assertFalse(FbStory.isFinal("https://www.facebook.com/checkpoint/1"))
        assertFalse(FbStory.isFinal("https://www.facebook.com/"))
        assertFalse(FbStory.isFinal("https://www.instagram.com/reel/abc/"))
    }

    @Test fun previewOnlyForVideos() {
        assertTrue(FbPreview.looksLikeVideo("https://www.facebook.com/reel/1234567890/"))
        assertTrue(FbPreview.looksLikeVideo("https://www.facebook.com/watch/?v=101"))
        assertTrue(FbPreview.looksLikeVideo("https://www.facebook.com/page/videos/101/"))
        assertTrue(FbPreview.looksLikeVideo("https://fb.watch/xyz/"))
        assertFalse(FbPreview.looksLikeVideo("https://www.facebook.com/photo/?fbid=1"))
        assertFalse(FbPreview.looksLikeVideo("https://www.facebook.com/page/posts/pfbid0abc"))
        assertFalse(FbPreview.looksLikeVideo("https://www.facebook.com/share/p/1Ab/"))
        assertFalse(FbPreview.looksLikeVideo("https://www.youtube.com/watch?v=abc"))
    }

    @Test fun readsPreviewTags() {
        val html = """<html><head><meta property="og:title" content="Sunset &amp; waves | Some Page" />
            <meta content='https://scontent.xx.fbcdn.net/v/t15/pic.jpg?a=1&amp;b=2' property='og:image'>
            <meta name="twitter:title" content="other"></head><body>"""
        val t = FbPreviewParser.tags(html)
        assertEquals("Sunset & waves | Some Page", FbPreviewParser.title(t))
        assertEquals("https://scontent.xx.fbcdn.net/v/t15/pic.jpg?a=1&b=2", t["og:image"])
        assertNull(FbPreviewParser.title(mapOf("og:title" to "Facebook")))
        assertNull(FbPreviewParser.title(mapOf("og:title" to "Log in or sign up to view")))
        assertNull(FbPreviewParser.title(emptyMap()))
        assertEquals("It's “ok”", FbPreviewParser.unescape("It&#039;s &#x201C;ok&#8221;"))
    }
}
