package com.sushant.grabbit.engine

import android.net.Uri
import com.sushant.grabbit.data.Cookies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Facebook stories (photos and videos). The download engine has no Facebook story support, so Grabbit opens
 * the story page with the user's own Facebook login, reads the story list the page carries, and downloads
 * each photo or video file directly (like an Instagram carousel).
 */
object FbStory {
    data class Story(val user: String, val items: List<GalleryItem>, val diag: String)

    internal const val DESKTOP =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private fun isFb(host: String?) = host != null && host.lowercase().let { it == "facebook.com" || it.endsWith(".facebook.com") || it == "fb.com" || it.endsWith(".fb.com") }

    /** facebook.com/stories/<bucket>[/<story>] */
    fun isStory(url: String): Boolean {
        val u = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        return isFb(u.host) && u.pathSegments.firstOrNull() == "stories" && u.pathSegments.size >= 2
    }

    /** facebook.com/share/... links from Facebook's Share button; may lead to a story. */
    fun isShare(url: String): Boolean {
        val u = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        return isFb(u.host) && u.pathSegments.firstOrNull() == "share"
    }

    // Share links already followed: the quick preview and the full lookup ask for the same link, so only one goes out
    private val followed = java.util.Collections.synchronizedMap(LinkedHashMap<String, String>())

    /**
     * True when [url] is already a real Facebook page (a video, reel, story, photo or post), so following can stop
     * there instead of asking Facebook again. Share links, login and checkpoint pages are not final.
     */
    fun isFinal(url: String): Boolean {
        val m = Regex("""^https?://([^/?#]+)(/[^?#]*)?""").find(url) ?: return false
        val host = m.groupValues[1].lowercase()
        if (!(host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch")) return false
        val path = m.groupValues[2].lowercase()
        if (host == "fb.watch") return path.length > 1
        if (path.startsWith("/share/") || path.startsWith("/login") || path.startsWith("/checkpoint") || path.length <= 1) return false
        return Regex("""^/(reel|watch|stories|photo|photos|videos|posts|permalink\.php|story\.php|groups|[^/]+/(videos|posts|photos|reels?))\b""").containsMatchIn(path)
    }

    /** Where a facebook.com/share/... link leads (null if it can't be followed). Stops at the first real page. */
    suspend fun follow(url: String): String? = withContext(Dispatchers.IO) {
        followed[url]?.let { return@withContext it }
        var cur = url
        repeat(5) {
            val c = (URL(cur).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false; connectTimeout = 10_000; readTimeout = 10_000
                setRequestProperty("User-Agent", DESKTOP)
                Cookies.headerFor("www.facebook.com").takeIf { it.isNotBlank() }?.let { setRequestProperty("Cookie", it) }
            }
            try {
                val code = c.responseCode
                val loc = c.getHeaderField("Location")
                if (code !in 300..399 || loc.isNullOrBlank()) return@withContext cur.takeIf { it != url }?.also { remember(url, it) }
                cur = URL(URL(cur), loc).toString()
                if (isStory(cur) || isFinal(cur)) return@withContext cur.also { remember(url, it) }
            } catch (e: Exception) {
                return@withContext null
            } finally { c.disconnect() }
        }
        cur.takeIf { it != url }?.also { remember(url, it) }
    }

    private fun remember(from: String, to: String) {
        followed[from] = to
        while (followed.size > 30) followed.remove(followed.keys.first())
    }

    suspend fun resolve(url: String): Story = withContext(Dispatchers.IO) {
        val u = Uri.parse(url)
        val seg = u.pathSegments
        val bucket = seg.getOrNull(1).orEmpty()
        val wanted = seg.getOrNull(2)?.takeIf { it.isNotBlank() }
        val single = u.getQueryParameter("view_single")?.let { it == "1" || it == "true" } == true

        val cookie = Cookies.headerFor("www.facebook.com")
        val hasSession = Regex("""(?:^|;\s*)c_user=""").containsMatchIn(cookie) && Regex("""(?:^|;\s*)xs=""").containsMatchIn(cookie)
        val diag = mutableListOf("Facebook story reader", "login saved: ${cookie.isNotBlank()}, session: $hasSession, bucket: ${bucket.isNotBlank()}, story id: ${wanted != null}")
        if (!hasSession) throw FriendlyError(
            "Facebook stories need your Facebook login. Go to Settings → Accounts → Facebook and log in, then try again.",
            diag.joinToString("\n"),
        )
        val page = "https://www.facebook.com/stories/$bucket/" + (wanted?.let { "$it/" } ?: "")
        var found: List<FbStoryParser.Item> = emptyList()
        var user = ""
        var loginWall = false
        for (target in listOf(page, "$page?view_single=false")) {
            val (code, finalUrl, html) = get(target, cookie)
            diag += "story page → HTTP $code, ${html.length / 1024} KB${if (finalUrl != target) ", moved" else ""}"
            if ("/login" in finalUrl || "login_form" in html && "c_user" !in html) loginWall = true
            if (code != 200 || html.isBlank()) continue
            found = FbStoryParser.items(html)
            user = FbStoryParser.owner(html)
            diag += "stories found: ${found.size} (videos ${found.count { it.media.video }}), owner: ${user.isNotBlank()}"
            if (found.isNotEmpty()) break
        }
        if (found.isEmpty()) throw FriendlyError(
            if (loginWall) "Your Facebook login has expired. Go to Settings → Accounts → Facebook, log out, log in again, then retry."
            else "Couldn't find this story. Stories disappear after 24 hours, and some are only visible to certain people. Open it in Facebook to check it's still there.",
            diag.joinToString("\n"),
        )
        val match = wanted?.let { w -> found.firstOrNull { it.id == w || it.id.contains(w) || w.contains(it.id) && it.id.isNotBlank() } }
        diag += "shared story matched: ${match != null}"
        val items = when {
            match != null && single -> listOf(match)
            match != null -> listOf(match) + found.filter { it !== match } // the shared one first
            else -> found
        }
        Story(user, items.map { it.media }, diag.joinToString("\n"))
    }

    internal data class Page(val code: Int, val finalUrl: String, val html: String)

    internal fun get(url: String, cookie: String): Page {
        var cur = url
        repeat(4) {
            val c = (URL(cur).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false; connectTimeout = 15_000; readTimeout = 25_000
                setRequestProperty("User-Agent", DESKTOP)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                setRequestProperty("Sec-Fetch-Mode", "navigate")
                setRequestProperty("Sec-Fetch-Site", "none")
                setRequestProperty("Sec-Fetch-Dest", "document")
                setRequestProperty("Upgrade-Insecure-Requests", "1")
                setRequestProperty("Cookie", cookie)
            }
            try {
                val code = c.responseCode
                val loc = c.getHeaderField("Location")
                if (code in 300..399 && !loc.isNullOrBlank()) { cur = URL(URL(cur), loc).toString(); return@repeat }
                val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                return Page(code, cur, body)
            } catch (e: java.io.IOException) {
                return Page(-1, cur, "")
            } finally { c.disconnect() }
        }
        return Page(-2, cur, "")
    }
}

/** Pure reading of a Facebook story page (unit-tested). Walks all the page's JSON, so layout changes don't break it. */
object FbStoryParser {
    data class Item(val id: String, val media: GalleryItem)

    private val VIDEO_KEYS = listOf("browser_native_hd_url", "playable_url_quality_hd", "hd_src", "hd_src_no_ratelimit")
    private val VIDEO_SD_KEYS = listOf("browser_native_sd_url", "playable_url", "sd_src", "sd_src_no_ratelimit")

    /** Every JSON blob the page carries (script tags), parsed. */
    fun blobs(html: String): List<Any> {
        val out = mutableListOf<Any>()
        Regex("""<script[^>]*type="application/json"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL).findAll(html).forEach { m ->
            val t = m.groupValues[1].trim()
            runCatching { if (t.startsWith("[")) JSONArray(t) else JSONObject(t) }.getOrNull()?.let { out += it }
        }
        return out
    }

    internal fun walk(o: Any?, f: (JSONObject) -> Unit) {
        when (o) {
            is JSONObject -> { f(o); for (k in o.keys()) walk(o.opt(k), f) }
            is JSONArray -> for (i in 0 until o.length()) walk(o.opt(i), f)
        }
    }

    private fun uri(o: Any?): String = when (o) {
        is JSONObject -> o.optString("uri").ifBlank { o.optString("url") }
        is String -> o
        else -> ""
    }

    private fun videoUrl(m: JSONObject): String {
        for (k in VIDEO_KEYS) m.optString(k).takeIf { it.startsWith("http") }?.let { return it }
        // Newer pages keep the links one level down (e.g. "videoDeliveryLegacyFields")
        var nested = ""
        walk(m) { o -> if (nested.isBlank() && o !== m) for (k in VIDEO_KEYS) o.optString(k).takeIf { it.startsWith("http") }?.let { nested = it; return@walk } }
        if (nested.isNotBlank()) return nested
        // Newer pages: a list of progressive files with a quality label
        val prog = mutableListOf<Pair<String, String>>()
        walk(m) { o -> o.optJSONArray("progressive_urls")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { p ->
                val url = p.optString("progressive_url")
                if (url.startsWith("http")) prog += url to p.optJSONObject("metadata")?.optString("quality").orEmpty()
            }
        } }
        prog.firstOrNull { it.second.equals("HD", true) }?.let { return it.first }
        for (k in VIDEO_SD_KEYS) m.optString(k).takeIf { it.startsWith("http") }?.let { return it }
        var sd = ""
        walk(m) { o -> if (sd.isBlank() && o !== m) for (k in VIDEO_SD_KEYS) o.optString(k).takeIf { it.startsWith("http") }?.let { sd = it; return@walk } }
        if (sd.isNotBlank()) return sd
        return prog.firstOrNull()?.first.orEmpty()
    }

    private fun thumbOf(m: JSONObject): String =
        listOf("preferred_thumbnail", "previewImage", "thumbnailImage", "image", "story_thumbnail").firstNotNullOfOrNull { k ->
            val v = m.opt(k)
            (if (v is JSONObject && v.has("image")) uri(v.opt("image")) else uri(v)).takeIf { it.startsWith("http") }
        }.orEmpty()

    /** The largest photo version the media object carries. */
    private fun photoUrl(m: JSONObject): String =
        listOf("viewer_image", "photo_image", "image", "large_share_image", "blurred_image").mapNotNull { k ->
            val v = m.opt(k)
            val u = uri(v).takeIf { it.startsWith("http") } ?: return@mapNotNull null
            val size = (v as? JSONObject)?.let { it.optInt("width", 0) * it.optInt("height", 0) } ?: 0
            u to size
        }.maxByOrNull { it.second }?.first.orEmpty()

    internal fun media(m: JSONObject): GalleryItem? = when (m.optString("__typename")) {
        "Video" -> videoUrl(m).takeIf { it.isNotBlank() }?.let {
            GalleryItem(it, true, thumbOf(m), (m.optDouble("playable_duration_in_ms", 0.0) / 1000).toLong()
                .takeIf { d -> d > 0 } ?: m.optDouble("length_in_second", 0.0).toLong())
        }
        "Photo" -> photoUrl(m).takeIf { it.isNotBlank() }?.let { GalleryItem(it, false, it) }
        else -> null
    }

    /** Story cards (one photo or video each), in the page's order, without repeats. */
    fun items(html: String): List<Item> {
        val out = LinkedHashMap<String, Item>()
        fun take(node: JSONObject) {
            // A story card: has an id and attachments, each holding one media object
            val atts = node.optJSONArray("attachments") ?: return
            val id = node.optString("id")
            for (i in 0 until atts.length()) {
                val a = atts.optJSONObject(i) ?: continue
                val m = a.optJSONObject("media") ?: continue
                media(m)?.let { g -> out.putIfAbsent(g.url.substringBefore('?'), Item(id, g)) }
            }
        }
        val all = blobs(html)
        // Prefer the page's story list ("unified_stories"); otherwise any story card on the page
        all.forEach { b -> walk(b) { o -> o.optJSONObject("unified_stories")?.let { us -> walk(us) { take(it) } } } }
        if (out.isEmpty()) all.forEach { b -> walk(b) { o -> if (o.has("story_card_info") || o.has("story_card_seen_state") || o.optString("__typename") == "Story") take(o) } }
        if (out.isEmpty()) all.forEach { b -> walk(b) { take(it) } }
        return out.values.toList()
    }

    /** Name of the person or page whose story this is. */
    fun owner(html: String): String {
        var name = ""
        blobs(html).forEach { b -> walk(b) { o ->
            if (name.isBlank()) o.optJSONObject("story_bucket_owner")?.optString("name")?.takeIf { it.isNotBlank() }?.let { name = it }
        } }
        if (name.isBlank()) blobs(html).forEach { b -> walk(b) { o ->
            if (name.isBlank() && o.optJSONObject("unified_stories") != null)
                o.optJSONObject("owner")?.optString("name")?.takeIf { it.isNotBlank() }?.let { name = it }
        } }
        return name
    }
}
