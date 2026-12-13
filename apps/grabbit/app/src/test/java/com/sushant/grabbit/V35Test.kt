package com.sushant.grabbit

import com.sushant.grabbit.download.AudioLabel
import com.sushant.grabbit.engine.FbPostParser
import com.sushant.grabbit.engine.InstaPostParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V35Test {
    @Test fun audioLabels() {
        assertEquals("Opus · 256 kbps · Premium", AudioLabel.label("774", "opus", 255.6, "best"))
        assertEquals("AAC · 256 kbps · Premium", AudioLabel.label("141", "mp4a.40.2", 256.0, "best"))
        assertEquals("Opus · 160 kbps", AudioLabel.label("251", "opus", 160.0, "best"))
        assertEquals("Opus · 160 kbps", AudioLabel.label("251", "opus", 160.0, "opus"))
        assertEquals("MP3 (from Opus 160 kbps)", AudioLabel.label("251", "opus", 160.0, "mp3"))
        assertEquals("M4A (from Opus 256 kbps Premium)", AudioLabel.label("774", "opus", 256.0, "m4a"))
        assertEquals("AAC · 129 kbps", AudioLabel.label("140", "mp4a.40.2", 129.4, "m4a"))
        assertEquals("", AudioLabel.label("18", "none", 0.0, "best"))
    }

    private fun page(json: String) = """<html><script type="application/json" data-sjs>$json</script></html>"""

    @Test fun facebookPhotoSet() {
        val html = page("""{"x":{"attachments":[{"all_subattachments":{"nodes":[
            {"media":{"__typename":"Photo","id":"1","image":{"uri":"https://s.fbcdn.net/a_small.jpg","width":320,"height":240},
                      "viewer_image":{"uri":"https://s.fbcdn.net/a_big.jpg","width":2048,"height":1536}}},
            {"media":{"__typename":"Photo","id":"2","image":{"uri":"https://s.fbcdn.net/b.jpg","width":960,"height":720}}}]}}],
            "owner":{"name":"Ravi Kumar"}}}""")
        val items = FbPostParser.items(html, null)
        assertEquals(listOf("https://s.fbcdn.net/a_big.jpg", "https://s.fbcdn.net/b.jpg"), items.map { it.url })
        assertTrue(items.none { it.video })
        assertEquals("Ravi Kumar", FbPostParser.owner(html))
    }

    @Test fun facebookVideoById() {
        val html = page("""{"a":[{"__typename":"Video","id":"999","browser_native_hd_url":"https://v.fbcdn.net/other.mp4"},
            {"__typename":"Video","id":"10153231379946729","videoDeliveryLegacyFields":{"browser_native_sd_url":"https://v.fbcdn.net/sd.mp4",
              "browser_native_hd_url":"https://v.fbcdn.net/hd.mp4"}}]}""")
        val items = FbPostParser.items(html, "10153231379946729")
        assertEquals("https://v.fbcdn.net/hd.mp4", items.single().url)
        assertTrue(items.single().video)
    }

    @Test fun instagramPostPage() {
        val html = page("""{"require":[["RelayPrefetchedStreamCache","next",[],["k",{"__bbox":{"result":{"data":{"xig_polaris_media":{
            "if_not_gated_logged_out":{"code":"ABC123","user":{"username":"natgeo"},"carousel_media":[
              {"image_versions2":{"candidates":[{"url":"https://ig/p1_big.jpg","width":1080,"height":1350},{"url":"https://ig/p1_s.jpg","width":320,"height":400}]}},
              {"image_versions2":{"candidates":[{"url":"https://ig/v_thumb.jpg","width":1080,"height":1920}]},
               "video_versions":[{"url":"https://ig/v.mp4","width":720,"height":1280}],"video_duration":12.5}]}}}}}}]]]}""")
        val items = InstaPostParser.fromPage(html, "ABC123")
        assertEquals(listOf("https://ig/p1_big.jpg", "https://ig/v.mp4"), items.map { it.url })
        assertEquals(listOf(false, true), items.map { it.video })
        assertEquals("natgeo", InstaPostParser.owner(html, "ABC123"))
    }
}
