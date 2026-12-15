package com.sushant.grabbit.engine

import com.sushant.grabbit.data.Cookies
import com.sushant.grabbit.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Instagram posts, reels and carousels (photos and videos), read by Grabbit itself.
 * Used first for photo posts, and for any post when the download engine fails. Tries several
 * routes, so one Instagram change doesn't break downloads:
 *  1. Instagram's media lookup, from Grabbit's hidden browser, with the user's login
 *  2. the same lookup as a plain request (login)
 *  3. the post page itself, opened in the hidden browser
 *  4. Instagram's logged-out post query, from the hidden browser
 *  5. the public embed page
 */
object InstaPost {
    data class Post(val user: String, val items: List<GalleryItem>, val via: String)

    private const val APP_ID = "936619743392459"
    private const val MOBILE = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private val CODE = Regex("""instagram\.com/(?:[^/?#]+/)?(?:p|reels?|tv)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)

    fun code(url: String): String? = CODE.find(url)?.groupValues?.get(1)

    /** Trail of the last read (shown in "Details" and sent with a report). */
    @Volatile var lastDiag: String = ""

    /** Test hook: skip routes (e.g. setOf(1, 2)) to check the others. */
    @Volatile var skip: Set<Int> = emptySet()

    // The photo check and the after-engine fallback may both ask for the same post: answer from memory for a minute
    private var cache: Triple<String, Long, Post?>? = null

    suspend fun read(code: String): Post? {
        cache?.let { (c, t, p) -> if (c == code && System.currentTimeMillis() - t < 60_000 && skip.isEmpty()) return p }
        return readNow(code).also { cache = Triple(code, System.currentTimeMillis(), it) }
    }

    private suspend fun readNow(code: String): Post? = withContext(Dispatchers.IO) {
        val ctx = Cookies.context
        val id = Images.instaMediaId(code)
        val live = Cookies.live("https://www.instagram.com/")
        val saved = Cookies.headerFor("www.instagram.com")
        val site = com.sushant.grabbit.data.Sites.logins.first { it.key == "instagram" }
        val hasLogin = "sessionid=" in live || "sessionid=" in saved
        // A login Instagram already rejected is left out (it would make even public posts fail)
        val loggedIn = hasLogin && Cookies.checked(site) != false
        var rejected = hasLogin && !loggedIn
        val diag = mutableListOf("Instagram reader · login saved: $hasLogin · ${when (Cookies.checked(site)) { true -> "accepted"; false -> "rejected by Instagram"; null -> "not checked yet" }}")
        val apiHeaders = mapOf(
            "X-IG-App-ID" to APP_ID, "X-ASBD-ID" to "359341", "X-IG-WWW-Claim" to "0",
            "X-Requested-With" to "XMLHttpRequest", "Accept" to "*/*",
        )
        fun fromApi(name: String, code: Int, body: String): Post? {
            val t = body.trimStart()
            val loginPage = t.startsWith("<") || "login_required" in body || "\"require_login\"" in body || "checkpoint_required" in body
            val item = runCatching { JSONObject(t).optJSONArray("items")?.optJSONObject(0) }.getOrNull()
            val items = item?.let { InstaPostParser.items(it) }.orEmpty()
            diag += "$name → HTTP $code, " + when {
                items.isNotEmpty() -> "${items.size} item(s)"
                t.startsWith("<") -> "Instagram sent its login page instead of the post (login not accepted)"
                loginPage -> "Instagram says the login isn't valid"
                else -> "no post in the answer: ${t.take(80)}"
            }
            if (loginPage && items.isEmpty()) rejected = true
            if (items.isNotEmpty()) Cookies.markChecked(site, true)
            return if (items.isEmpty()) null else Post(item!!.optJSONObject("user")?.optString("username").orEmpty(), items, name)
        }
        suspend fun route(n: Int, block: suspend () -> Post?): Post? =
            if (n in skip) null else runCatching { block() }.getOrElse { diag += "route $n failed: ${it.message?.take(120)}"; null }

        var post: Post? = null
        if (loggedIn) {
            post = route(1) {
                val csrf = Regex("""(?:^|;\s*)csrftoken=([^;]+)""").find(live)?.groupValues?.get(1).orEmpty()
                val r = BrowserFetch.fetch(ctx, "https://www.instagram.com/robots.txt",
                    "https://www.instagram.com/api/v1/media/$id/info/", apiHeaders + ("X-CSRFToken" to csrf))
                fromApi("browser lookup", r.code, r.body)
            }
            if (post == null) post = route(2) {
                val cookie = saved.ifBlank { live }
                val csrf = Regex("""(?:^|;\s*)csrftoken=([^;]+)""").find(cookie)?.groupValues?.get(1).orEmpty()
                val (c, body) = get("https://www.instagram.com/api/v1/media/$id/info/", apiHeaders + mapOf(
                    "User-Agent" to Prefs.loginUserAgent.ifBlank { MOBILE }, "X-CSRFToken" to csrf, "Cookie" to cookie,
                    "Referer" to "https://www.instagram.com/", "Origin" to "https://www.instagram.com",
                ))
                fromApi("app lookup", c, body)
            }
        }
        if (rejected) {
            Cookies.markChecked(site, false)
            diag += "Instagram rejected the saved login: trying again without it (public posts only)"
        }
        // Without an accepted login, the login cookies must not be sent at all
        suspend fun <T> noLogin(block: suspend () -> T): T = if (hasLogin && (rejected || !loggedIn)) Cookies.withoutLogin(site, block) else block()
        if (post == null) post = route(3) { noLogin {
            val r = BrowserFetch.run(ctx, "https://www.instagram.com/p/$code/", "done(200, document.documentElement.outerHTML);")
            val items = InstaPostParser.fromPage(r.body, code)
            val login = "/accounts/login" in r.body.take(4000) && items.isEmpty()
            diag += "post page → ${r.code}, ${r.body.length / 1024} KB, ${items.size} item(s)${if (login) ", login wall" else ""}"
            if (items.isEmpty()) null else Post(InstaPostParser.owner(r.body, code), items, "post page")
        } }
        if (post == null) post = route(4) { noLogin {
            val js = """
                fetch('/',{credentials:'include'}).then(function(r){return r.text()}).then(function(h){
                  var m=h.match(/\["LSD",\[\],\{"token":"([^"]+)"/)||h.match(/"lsd":"([^"]+)"/)||h.match(/"LSD",\[\],\{"token":"([^"]+)"/);
                  var lsd=m?m[1]:'';
                  var csrf=(document.cookie.match(/csrftoken=([^;]+)/)||[])[1]||'';
                  var body='lsd='+encodeURIComponent(lsd)+'&fb_api_caller_class=RelayModern'+
                    '&fb_api_req_friendly_name=PolarisLoggedOutDesktopWWWPostRootContentQuery&server_timestamps=true'+
                    '&variables='+encodeURIComponent(JSON.stringify({media_id:'$id'}))+'&doc_id=27130156389949648';
                  return fetch('/api/graphql',{method:'POST',credentials:'include',headers:{
                    'Content-Type':'application/x-www-form-urlencoded','X-IG-App-ID':'$APP_ID','X-ASBD-ID':'359341',
                    'X-FB-LSD':lsd,'X-CSRFToken':csrf,'X-FB-Friendly-Name':'PolarisLoggedOutDesktopWWWPostRootContentQuery',
                    'X-Requested-With':'XMLHttpRequest'},body:body}).then(function(r){return r.text().then(function(t){done(r.status,(lsd?'':'[no lsd]')+t)})});
                }).catch(function(e){done(-1,'query failed: '+e)});
            """.trimIndent()
            val r = BrowserFetch.run(ctx, "https://www.instagram.com/robots.txt", js)
            val body = r.body.removePrefix("[no lsd]")
            val media = runCatching { JSONObject(body).optJSONObject("data")?.optJSONObject("xig_polaris_media")?.optJSONObject("if_not_gated_logged_out") }.getOrNull()
            val items = media?.let { InstaPostParser.items(it) }.orEmpty()
            diag += "post query → ${r.code}${if (r.body.startsWith("[no lsd]")) " (no token)" else ""}, ${items.size} item(s)"
            if (items.isEmpty()) null else Post(media!!.optJSONObject("user")?.optString("username").orEmpty(), items, "post query")
        } }
        if (post == null) post = route(5) {
            val (c, html) = get("https://www.instagram.com/p/$code/embed/captioned/", mapOf("User-Agent" to MOBILE))
            val items = if (c == 200) InstaPostParser.fromEmbed(html) else emptyList()
            diag += "embed page → HTTP $c, ${items.size} item(s)"
            if (items.isEmpty()) null else Post(
                Regex(""""owner"\s*:\s*\{[^}]*?"username"\s*:\s*"([^"]+)"""").find(html.replace("\\\"", "\""))?.groupValues?.get(1)
                    ?: Regex("""class="UsernameText">([^<]+)<""").find(html)?.groupValues?.get(1).orEmpty(),
                items, "embed page",
            )
        }
        diag += "result: ${post?.let { "${it.items.size} item(s) via ${it.via}" } ?: "nothing"}"
        lastDiag = diag.joinToString("\n")
        post
    }

    /** The post as a card (photos and videos to pick), or a clear error with the trail in "Details". */
    suspend fun info(url: String, code: String): MediaInfo {
        val site = com.sushant.grabbit.data.Sites.logins.first { it.key == "instagram" }
        val p = read(code) ?: throw FriendlyError(
            when (Cookies.checked(site)) {
                false -> "Instagram isn't accepting Grabbit's login, so only public posts work right now, and this one didn't come through (it may be private). Fix the login in Settings → Accounts → Instagram: log in again, or import your login from a computer."
                true -> "Couldn't get this Instagram post. Check it still opens in Instagram; it may have been deleted or hidden."
                null -> "Couldn't get this Instagram post. If it's from a private account, log in at Settings → Accounts → Instagram (or import your login) and try again."
            },
            lastDiag,
        )
        val user = p.user
        return Images.info(url, if (user.isBlank()) "Instagram post" else "Post by @$user", if (user.isBlank()) "" else "@$user", "Instagram", p.items)
    }

    private fun get(url: String, headers: Map<String, String>): Pair<Int, String> {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            headers.forEach { (k, v) -> if (v.isNotBlank()) setRequestProperty(k, v) }
        }
        return try {
            val code = c.responseCode
            code to ((if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty())
        } catch (e: java.io.IOException) { -1 to "" } finally { c.disconnect() }
    }
}
