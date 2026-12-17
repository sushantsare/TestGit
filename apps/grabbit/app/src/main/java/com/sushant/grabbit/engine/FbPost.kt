package com.sushant.grabbit.engine

import android.net.Uri
import com.sushant.grabbit.data.Cookies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Facebook videos, reels and photo posts (one photo or many), read by Grabbit itself.
 * Used for photos (the engine has no Facebook photo support) and for videos when the engine fails.
 * Routes: the page as a plain request (with the login when there is one), then the page opened in
 * Grabbit's hidden browser (a real browser, with the login).
 */
object FbPost {
    data class Post(val user: String, val items: List<GalleryItem>, val via: String)

    @Volatile var lastDiag: String = ""

    private fun isFb(host: String?) = host != null && host.lowercase().let {
        it == "facebook.com" || it.endsWith(".facebook.com") || it == "fb.watch" || it == "fb.com" || it.endsWith(".fb.com")
    }

    fun isFacebook(url: String) = isFb(runCatching { Uri.parse(url).host }.getOrNull())

    /** Photo links (single photos and photo sets): Grabbit reads these first. */
    fun isPhoto(url: String): Boolean {
        val u = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (!isFb(u.host)) return false
        val p = u.path.orEmpty().lowercase()
        return p.startsWith("/photo") || "/photos/" in p || p.startsWith("/media/set")
    }

    /** The video or photo id in the link, when it has one. */
    fun targetId(url: String): String? {
        val u = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        u.getQueryParameter("v")?.takeIf { it.all(Char::isDigit) }?.let { return it }
        u.getQueryParameter("fbid")?.takeIf { it.all(Char::isDigit) }?.let { return it }
        val p = u.path.orEmpty()
        Regex("""/(?:reel|videos(?:/[^/]+)?|watch/live|photos/[^/]+)/(\d{6,})""").find(p)?.let { return it.groupValues[1] }
        return null
    }

    suspend fun read(url: String): Post? = withContext(Dispatchers.IO) {
        val target = targetId(url)
        val cookie = Cookies.headerFor("www.facebook.com").ifBlank { Cookies.live("https://www.facebook.com/") }
        val loggedIn = Regex("""(?:^|;\s*)c_user=""").containsMatchIn(cookie)
        val diag = mutableListOf("Facebook reader · logged in: $loggedIn · id in link: ${target != null}")
        val page = url.replace("://m.facebook.com", "://www.facebook.com").replace("://web.facebook.com", "://www.facebook.com")
        var post: Post? = null
        runCatching {
            val r = FbStory.get(page, cookie)
            val items = FbPostParser.items(r.html, target, isPhoto(page))
            diag += "page → HTTP ${r.code}, ${r.html.length / 1024} KB, ${items.size} item(s)"
            if (items.isNotEmpty()) post = Post(FbPostParser.owner(r.html), items, "page")
        }.onFailure { diag += "page failed: ${it.message?.take(120)}" }
        if (post == null) runCatching {
            val r = BrowserFetch.run(Cookies.context, page, "done(200, document.documentElement.outerHTML);", FbStory.DESKTOP)
            val items = FbPostParser.items(r.body, target, isPhoto(page))
            diag += "browser page → ${r.code}, ${r.body.length / 1024} KB, ${items.size} item(s)"
            if (items.isNotEmpty()) post = Post(FbPostParser.owner(r.body), items, "browser page")
        }.onFailure { diag += "browser page failed: ${it.message?.take(120)}" }
        diag += "result: ${post?.let { "${it.items.size} item(s) via ${it.via}" } ?: "nothing"}"
        lastDiag = diag.joinToString("\n")
        post
    }

    suspend fun info(url: String): MediaInfo {
        val p = read(url) ?: throw FriendlyError(
            if ("logged in: true" in lastDiag) "Couldn't get this Facebook post. Check it still opens in Facebook. If it does, log out and in again in Settings → Accounts → Facebook."
            else "Couldn't get this Facebook post. If it's not public, log in at Settings → Accounts → Facebook and try again.",
            lastDiag,
        )
        val kind = when {
            p.items.all { it.video } -> "Facebook video"
            p.items.none { it.video } -> if (p.items.size > 1) "Facebook photos" else "Facebook photo"
            else -> "Facebook post"
        }
        return Images.info(url, if (p.user.isBlank()) kind else "$kind by ${p.user}", p.user, "Facebook", p.items)
    }
}

/** Pure reading of a Facebook post / video page (unit-tested). */
object FbPostParser {
    private fun typed(o: JSONObject) = o.optString("__typename").let { it == "Video" || it == "Photo" }

    /** The stories (status) bar that a logged-in page also carries: never read a photo or post from there. */
    private fun storyKey(k: String) = "unified_stories" in k || "story_bucket" in k || "stories_tray" in k || k == "stories"
    private fun storyCard(o: JSONObject) = o.has("story_card_info") || o.has("story_card_seen_state")

    /** Like [FbStoryParser.walk], but skips every part of the page that belongs to the stories bar. */
    internal fun walkPost(o: Any?, f: (JSONObject) -> Unit) {
        when (o) {
            is JSONObject -> {
                if (storyCard(o)) return
                f(o)
                for (k in o.keys()) if (!storyKey(k)) walkPost(o.opt(k), f)
            }
            is JSONArray -> for (i in 0 until o.length()) walkPost(o.opt(i), f)
        }
    }

    /** The page's own preview picture (for a photo page, the photo itself); null for Facebook's generic images. */
    fun previewImage(html: String): GalleryItem? {
        val tags = FbPreviewParser.tags(html)
        // A video page's preview picture is only its cover: never hand that over as the post
        if (tags["og:type"].orEmpty().contains("video") || tags.keys.any { it.startsWith("og:video") }) return null
        val img = tags["og:image"]?.takeIf { it.startsWith("http") } ?: return null
        if ("rsrc.php" in img || "static.xx.fbcdn.net" in img) return null
        return GalleryItem(img, false, img)
    }

    /**
     * The post's photos and videos. In order: the photo open in the photo viewer; the item whose id is in the
     * link ([target]); for a photo page ([photoPage]) its preview picture; a photo set (all_subattachments);
     * the post's attachment list; the first video; the preview picture. The stories bar is never used.
     */
    fun items(html: String, target: String?, photoPage: Boolean = false): List<GalleryItem> {
        val blobs = FbStoryParser.blobs(html)
        // 0) The photo open in Facebook's photo viewer
        var viewer: GalleryItem? = null
        blobs.forEach { b -> if (viewer == null) walkPost(b) { o ->
            if (viewer == null) o.optJSONObject("currMedia")?.takeIf { typed(it) && (target == null || it.optString("id") == target) }
                ?.let { m -> FbStoryParser.media(m)?.let { viewer = it } }
        } }
        viewer?.let { return listOf(it) }
        // 1) The exact item named in the link
        if (target != null) {
            var hit: GalleryItem? = null
            blobs.forEach { b -> if (hit == null) walkPost(b) { o ->
                if (hit == null && typed(o) && (o.optString("id") == target || o.optString("videoId") == target)) {
                    FbStoryParser.media(o)?.let { hit = it }
                }
            } }
            hit?.let { return listOf(it) }
        }
        // A photo page whose photo wasn't found above: its preview picture is that photo
        if (photoPage) previewImage(html)?.let { return listOf(it) }
        // 2) A photo set: every photo (or video) in the post
        val set = LinkedHashMap<String, GalleryItem>()
        blobs.forEach { b -> if (set.isEmpty()) walkPost(b) { o ->
            if (set.isNotEmpty()) return@walkPost
            o.optJSONObject("all_subattachments")?.optJSONArray("nodes")?.let { nodes ->
                for (i in 0 until nodes.length()) nodes.optJSONObject(i)?.optJSONObject("media")?.let { m ->
                    FbStoryParser.media(m)?.let { set.putIfAbsent(it.url.substringBefore('?'), it) }
                }
            }
        } }
        if (set.isNotEmpty()) return set.values.toList()
        // 3) The first attachment list with media
        blobs.forEach { b ->
            var found: List<GalleryItem> = emptyList()
            walkPost(b) { o ->
                if (found.isNotEmpty()) return@walkPost
                val atts = o.optJSONArray("attachments") ?: return@walkPost
                val got = (0 until atts.length()).mapNotNull { atts.optJSONObject(it)?.optJSONObject("media")?.let(FbStoryParser::media) }
                if (got.isNotEmpty()) found = got
            }
            if (found.isNotEmpty()) return found
        }
        // 4) The first playable video on a video page
        blobs.forEach { b ->
            var v: GalleryItem? = null
            walkPost(b) { o -> if (v == null && o.optString("__typename") == "Video") FbStoryParser.media(o)?.let { v = it } }
            v?.let { return listOf(it) }
        }
        // 5) The page's preview picture
        previewImage(html)?.let { return listOf(it) }
        return emptyList()
    }

    fun owner(html: String): String {
        var name = ""
        FbStoryParser.blobs(html).forEach { b -> FbStoryParser.walk(b) { o ->
            if (name.isNotBlank()) return@walk
            o.optJSONObject("owner")?.optString("name")?.takeIf { it.isNotBlank() }?.let { name = it }
            o.optJSONArray("actors")?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() }?.let { if (name.isBlank()) name = it }
        } }
        return name
    }
}

/**
 * Quick preview for Facebook videos and reels: the title and picture from the page's link-preview tags
 * (the same small header Facebook gives to apps that show link previews). Shown in a second or two while the
 * download engine reads the full page; returns null whenever it isn't sure.
 */
object FbPreview {
    private const val CRAWLER = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"

    /** Video and reel links only: photo posts and stories go their own way. */
    fun looksLikeVideo(url: String): Boolean {
        val m = Regex("""^https?://([^/?#]+)(/[^?#]*)?(\?[^#]*)?""").find(url) ?: return false
        val host = m.groupValues[1].lowercase()
        if (host == "fb.watch") return m.groupValues[2].length > 1
        if (!(host == "facebook.com" || host.endsWith(".facebook.com"))) return false
        val path = m.groupValues[2].lowercase()
        return path.startsWith("/reel/") || path.startsWith("/watch") || "/videos/" in path ||
            path.startsWith("/share/r/") || path.startsWith("/share/v/")
    }

    @Volatile var lastDiag: String = ""

    suspend fun preview(url: String): MediaInfo? = withContext(Dispatchers.IO) {
        val diag = mutableListOf<String>()
        try {
            if (FbStory.isStory(url) || FbPost.isPhoto(url)) return@withContext null
            val target = if (FbStory.isShare(url)) FbStory.follow(url) ?: return@withContext null else url
            diag += "target: $target"
            if (!looksLikeVideo(target) || FbStory.isShare(target)) return@withContext null
            val page = target.replace("://m.facebook.com", "://www.facebook.com").replace("://web.facebook.com", "://www.facebook.com")
            // 1) The page as a browser asks for it (with the login when there is one): one request, no engine
            runCatching {
                val cookie = Cookies.headerFor("www.facebook.com")
                val r = FbStory.get(page, cookie)
                val tags = FbPreviewParser.tags(r.html)
                val video = FbPostParser.items(r.html, FbPost.targetId(page)).firstOrNull { it.video }
                val thumb = tags["og:image"].orEmpty().ifBlank { video?.thumb.orEmpty() }
                val owner = FbPostParser.owner(r.html)
                diag += "page → HTTP ${r.code}, ${r.html.length / 1024} KB, tags ${tags.size}, video ${video != null}, picture ${thumb.isNotBlank()}"
                val title = FbPreviewParser.title(tags) ?: if (video != null) (if (owner.isBlank()) "Facebook video" else "Facebook video by $owner") else null
                // A video found on the page is enough: the picture fills in with the full details if the page had none
                if (title != null && (thumb.isNotBlank() || video != null)) return@withContext info(target, title, owner, thumb, video?.duration ?: 0)
            }.onFailure { diag += "page failed: ${it.message?.take(100)}" }
            // 2) The small link-preview header Facebook gives to link-preview apps
            runCatching {
                val tags = FbPreviewParser.tags(head(page, CRAWLER))
                val title = FbPreviewParser.title(tags)
                val image = tags["og:image"].orEmpty()
                diag += "preview header → tags ${tags.size}, title ${title != null}, picture ${image.isNotBlank()}"
                if (title != null && image.isNotBlank()) return@withContext info(target, title, "", image, 0)
            }.onFailure { diag += "preview header failed: ${it.message?.take(100)}" }
            null
        } finally { lastDiag = diag.joinToString(" · ") }
    }

    private fun info(url: String, title: String, owner: String, thumb: String, duration: Long) = MediaInfo(
        url, title, owner, thumb, duration, "Facebook", false, 1, emptyList(), emptyMap(), true, partial = true,
    )

    /** The page's <head> only (stops reading there), logged out. */
    private fun head(url: String, ua: String): String {
        val c = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
            connectTimeout = 5000; readTimeout = 5000; instanceFollowRedirects = true
            setRequestProperty("User-Agent", ua)
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        }
        try {
            if (c.responseCode != 200) return ""
            val sb = StringBuilder()
            c.inputStream.bufferedReader().use { r ->
                val buf = CharArray(16 * 1024)
                while (sb.length < 600_000) {
                    val n = r.read(buf); if (n < 0) break
                    sb.append(buf, 0, n)
                    if (sb.indexOf("</head>", (sb.length - n - 7).coerceAtLeast(0)) >= 0) break
                }
            }
            return sb.toString()
        } finally { c.disconnect() }
    }
}

/** Reads link-preview (og:) tags from a page (pure, unit-tested). */
object FbPreviewParser {
    private val META = Regex("""<meta\s[^>]*>""", RegexOption.IGNORE_CASE)
    private val KEY = Regex("""(?:property|name)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val CONTENT = Regex("""content\s*=\s*("([^"]*)"|'([^']*)')""", RegexOption.IGNORE_CASE)

    fun tags(html: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        META.findAll(html).forEach { m ->
            val k = KEY.find(m.value)?.groupValues?.get(1)?.lowercase() ?: return@forEach
            if (!k.startsWith("og:") && !k.startsWith("twitter:")) return@forEach
            val c = CONTENT.find(m.value)?.let { it.groupValues[2].ifEmpty { it.groupValues[3] } } ?: return@forEach
            if (k !in out) out[k] = unescape(c)
        }
        return out
    }

    /** A real title, or null for Facebook's login and error pages. */
    fun title(tags: Map<String, String>): String? {
        val t = (tags["og:title"] ?: tags["twitter:title"])?.trim().orEmpty()
        if (t.isBlank()) return null
        val low = t.lowercase()
        if (low == "facebook" || low.startsWith("log in") || low.startsWith("log into") || low.contains("content isn't available") ||
            low.startsWith("error")) return null
        return t
    }

    fun unescape(s: String): String = s
        .replace(Regex("""&#x([0-9a-fA-F]+);""")) { m -> m.groupValues[1].toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value }
        .replace(Regex("""&#(\d+);""")) { m -> m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value }
        .replace("&quot;", "\"").replace("&#039;", "'").replace("&apos;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
}
