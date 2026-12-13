package com.sushant.grabbit.engine

import android.net.Uri
import com.sushant.grabbit.data.Cookies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
            val items = FbPostParser.items(r.html, target)
            diag += "page → HTTP ${r.code}, ${r.html.length / 1024} KB, ${items.size} item(s)"
            if (items.isNotEmpty()) post = Post(FbPostParser.owner(r.html), items, "page")
        }.onFailure { diag += "page failed: ${it.message?.take(120)}" }
        if (post == null) runCatching {
            val r = BrowserFetch.run(Cookies.context, page, "done(200, document.documentElement.outerHTML);", FbStory.DESKTOP)
            val items = FbPostParser.items(r.body, target)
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

    /**
     * The post's photos and videos. With [target] (an id from the link) the matching item wins; otherwise
     * the post's own attachments: a photo set (all_subattachments) or its attachment list.
     */
    fun items(html: String, target: String?): List<GalleryItem> {
        val blobs = FbStoryParser.blobs(html)
        // 1) The exact item named in the link
        if (target != null) {
            var hit: GalleryItem? = null
            blobs.forEach { b -> if (hit == null) FbStoryParser.walk(b) { o ->
                if (hit == null && typed(o) && (o.optString("id") == target || o.optString("videoId") == target)) {
                    FbStoryParser.media(o)?.let { hit = it }
                }
            } }
            hit?.let { return listOf(it) }
        }
        // 2) A photo set: every photo (or video) in the post
        val set = LinkedHashMap<String, GalleryItem>()
        blobs.forEach { b -> if (set.isEmpty()) FbStoryParser.walk(b) { o ->
            if (set.isNotEmpty()) return@walk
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
            FbStoryParser.walk(b) { o ->
                if (found.isNotEmpty()) return@walk
                val atts = o.optJSONArray("attachments") ?: return@walk
                val got = (0 until atts.length()).mapNotNull { atts.optJSONObject(it)?.optJSONObject("media")?.let(FbStoryParser::media) }
                if (got.isNotEmpty()) found = got
            }
            if (found.isNotEmpty()) return found
        }
        // 4) The first playable video on a video page
        blobs.forEach { b ->
            var v: GalleryItem? = null
            FbStoryParser.walk(b) { o -> if (v == null && o.optString("__typename") == "Video") FbStoryParser.media(o)?.let { v = it } }
            v?.let { return listOf(it) }
        }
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
