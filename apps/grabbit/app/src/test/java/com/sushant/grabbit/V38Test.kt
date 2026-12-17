package com.sushant.grabbit

import com.sushant.grabbit.engine.FbPostParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 3.7.1: a shared Facebook photo gives that photo, never a picture from the stories (status) bar. */
class V38Test {
    private fun page(json: String, head: String = "") =
        """<html><head>$head</head><script type="application/json" data-sjs>$json</script></html>"""

    // The stories bar comes first in the page data, as on a logged-in Facebook page
    private val storiesBar = """"viewer":{"unified_stories_buckets":{"edges":[{"node":{"unified_stories":{"edges":[{"node":{
        "story_card_info":{"x":1},"attachments":[{"media":{"__typename":"Photo","id":"55","image":{"uri":"https://s.fbcdn.net/STATUS.jpg","width":1080,"height":1920}}}]}}]}}}]}}"""

    @Test fun postNeverTakesTheStatusPhoto() {
        val html = page("""{$storiesBar,"post":{"attachments":[{"media":{"__typename":"Photo","id":"77",
            "image":{"uri":"https://s.fbcdn.net/POST.jpg","width":1440,"height":1080}}}]}}""")
        assertEquals(listOf("https://s.fbcdn.net/POST.jpg"), FbPostParser.items(html, null).map { it.url })
    }

    @Test fun storyCardOutsideTheBarIsSkippedToo() {
        val html = page("""{"a":{"story_card_seen_state":{"x":1},"attachments":[{"media":{"__typename":"Photo","id":"55",
            "image":{"uri":"https://s.fbcdn.net/STATUS.jpg"}}}]},"b":{"attachments":[{"media":{"__typename":"Photo","id":"77",
            "image":{"uri":"https://s.fbcdn.net/POST.jpg"}}}]}}""")
        assertEquals(listOf("https://s.fbcdn.net/POST.jpg"), FbPostParser.items(html, null).map { it.url })
    }

    @Test fun photoViewerFirst() {
        val html = page("""{$storiesBar,"currMedia":{"__typename":"Photo","id":"123","image":{"uri":"https://s.fbcdn.net/OPEN.jpg","width":2048,"height":1365}}}""")
        assertEquals(listOf("https://s.fbcdn.net/OPEN.jpg"), FbPostParser.items(html, "123", photoPage = true).map { it.url })
    }

    @Test fun photoPageFallsBackToItsPreviewPicture() {
        val og = """<meta property="og:image" content="https://scontent.fbcdn.net/v/SHARED.jpg?x=1&amp;y=2" />"""
        val html = page("""{$storiesBar}""", og)
        assertEquals(listOf("https://scontent.fbcdn.net/v/SHARED.jpg?x=1&y=2"), FbPostParser.items(html, "999", photoPage = true).map { it.url })
        assertTrue(FbPostParser.items(html, "999", photoPage = true).none { it.video })
    }

    @Test fun videoPageNeverReturnsItsCoverAsThePost() {
        val head = """<meta property="og:type" content="video.other" /><meta property="og:image" content="https://scontent.fbcdn.net/cover.jpg" />"""
        assertTrue(FbPostParser.items(page("""{"x":1}""", head), "42").isEmpty())
    }

    @Test fun genericFacebookImageIgnored() {
        val head = """<meta property="og:image" content="https://static.xx.fbcdn.net/rsrc.php/v3/logo.png" />"""
        assertTrue(FbPostParser.items(page("""{"x":1}""", head), "1", photoPage = true).isEmpty())
    }
}
