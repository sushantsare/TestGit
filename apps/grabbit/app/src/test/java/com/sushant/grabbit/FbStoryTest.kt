package com.sushant.grabbit

import com.sushant.grabbit.engine.FbStoryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FbStoryTest {
    // Shaped like a real story page: several JSON script blobs, the story list deep inside one of them
    private val page = """
        <html><head><script type="application/json" data-sjs>{"require":[["ScheduledServerJS",{"x":1}]]}</script></head><body>
        <script type="application/json" data-content-len="999" data-sjs>
        {"require":[["RelayPrefetchedStreamCache","next",[],["adp_StoriesViewer",{"__bbox":{"result":{"data":{"bucket":{
          "story_bucket_owner":{"__typename":"User","name":"Asha Verma","id":"1001"},
          "unified_stories":{"edges":[
            {"node":{"id":"UzpfSVNDOjExMQ==","story_card_info":{},"attachments":[{"media":{"__typename":"Photo","id":"1",
               "image":{"uri":"https:\/\/scontent.xx.fbcdn.net\/v\/photo1.jpg?oh=a&oe=b","width":1080}}}]}},
            {"node":{"id":"UzpfSVNDOjIyMg==","attachments":[{"media":{"__typename":"Video","id":"2",
               "browser_native_sd_url":"https:\/\/video.xx.fbcdn.net\/v\/sd.mp4?x=1",
               "browser_native_hd_url":"https:\/\/video.xx.fbcdn.net\/v\/hd.mp4?x=1",
               "playable_duration_in_ms":15200,
               "preferred_thumbnail":{"image":{"uri":"https:\/\/scontent.xx.fbcdn.net\/v\/thumb2.jpg"}}}}]}},
            {"node":{"id":"UzpfSVNDOjMzMw==","attachments":[{"media":{"__typename":"Video","id":"3",
               "videoDeliveryLegacyFields":{"x":1},
               "progressive_urls":[{"progressive_url":"https:\/\/video.xx.fbcdn.net\/v\/p_sd.mp4","metadata":{"quality":"SD"}},
                                   {"progressive_url":"https:\/\/video.xx.fbcdn.net\/v\/p_hd.mp4","metadata":{"quality":"HD"}}],
               "previewImage":{"uri":"https:\/\/scontent.xx.fbcdn.net\/v\/thumb3.jpg"}}}]}}
          ]}}}}}}]]]}
        </script>
        <script type="application/json">{"other":{"attachments":[{"media":{"__typename":"Photo","image":{"uri":"https://ads.example/ad.jpg"}}}],"id":"ad"}}</script>
        </body></html>
    """.trimIndent()

    @Test fun readsEveryStoryInOrder() {
        val items = FbStoryParser.items(page)
        assertEquals(3, items.size) // the unrelated card outside the story list is ignored
        assertEquals(listOf("UzpfSVNDOjExMQ==", "UzpfSVNDOjIyMg==", "UzpfSVNDOjMzMw=="), items.map { it.id })
        val (photo, vid, prog) = items.map { it.media }
        assertFalse(photo.video); assertEquals("https://scontent.xx.fbcdn.net/v/photo1.jpg?oh=a&oe=b", photo.url)
        assertTrue(vid.video); assertEquals("https://video.xx.fbcdn.net/v/hd.mp4?x=1", vid.url) // HD over SD
        assertEquals(15L, vid.duration); assertEquals("https://scontent.xx.fbcdn.net/v/thumb2.jpg", vid.thumb)
        assertEquals("https://video.xx.fbcdn.net/v/p_hd.mp4", prog.url) // HD progressive file
        assertEquals("https://scontent.xx.fbcdn.net/v/thumb3.jpg", prog.thumb)
        assertEquals("mp4", vid.ext)
    }

    @Test fun readsOwner() = assertEquals("Asha Verma", FbStoryParser.owner(page))

    @Test fun emptyPageHasNoStories() {
        assertTrue(FbStoryParser.items("<html><body>Log in to Facebook</body></html>").isEmpty())
        assertEquals("", FbStoryParser.owner("<html></html>"))
    }
}
