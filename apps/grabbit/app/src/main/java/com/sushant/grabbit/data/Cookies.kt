package com.sushant.grabbit.data

import android.content.Context
import android.webkit.CookieManager
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

/**
 * Logins are captured from the in-app WebView and written as Netscape cookie files that yt-dlp reads
 * with --cookies. They live in noBackupFilesDir, so they never go into Android backups or device transfer.
 * The engine also sends the same browser identity (user agent) the login used, so sites like Instagram
 * accept the session instead of treating it as a different device.
 */
object Cookies {
    private lateinit var app: Context

    private fun dir() = File(app.noBackupFilesDir, "logins").apply { mkdirs() }
    private fun siteFile(site: LoginSite) = File(dir(), "${site.key}.txt")
    private fun combined() = File(app.noBackupFilesDir, "cookies.txt")

    fun init(ctx: Context) {
        app = ctx.applicationContext
        // Move logins saved by older versions (settings file + filesDir) out of anything that is backed up
        val edit = Prefs.p.edit()
        var moved = false
        Sites.logins.forEach { s ->
            val old = Prefs.p.getString("ck_${s.key}", null)
            if (old != null) {
                siteFile(s).writeText(old)
                edit.remove("ck_${s.key}")
                moved = true
            }
        }
        edit.apply()
        File(app.filesDir, "cookies.txt").delete()
        if (moved) rebuild()
    }

    /** App context, for readers that need Grabbit's hidden browser. */
    val context: Context get() = app

    /** Live cookie header from Grabbit's browser for [url] (fresher than the saved copy). */
    fun live(url: String): String = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull().orEmpty()

    fun isLoggedIn(site: LoginSite): Boolean = siteFile(site).let { it.exists() && it.length() > 0 }

    /** True when the saved login includes the site's session cookie (a complete login). */
    fun sessionSaved(site: LoginSite): Boolean =
        siteFile(site).let { f -> f.exists() && f.readLines().any { l -> l.split('\t').let { it.size >= 6 && site.isSessionCookie(it[5], it[0]) } } }

    /** True once the WebView holds the site's session cookie, i.e. the login really finished. */
    fun hasSession(site: LoginSite): Boolean {
        val cm = CookieManager.getInstance()
        return site.domains.any { d ->
            listOf("https://www.$d", "https://$d", "https://m.$d").any { u ->
                cm.getCookie(u)?.split(";")?.any { site.isSessionCookie(it.trim().substringBefore('='), d) } == true
            }
        }
    }

    /** Saves the WebView's cookies for this site. Returns how many cookies were found. */
    fun save(site: LoginSite, userAgent: String): Int {
        // A (new) YouTube login: what was learnt about Premium belongs to the old one
        if (site.key == "youtube") PremiumState.reset()
        val cm = CookieManager.getInstance()
        cm.flush()
        val expiry = System.currentTimeMillis() / 1000 + 60L * 60 * 24 * 365
        val sb = StringBuilder()
        var count = 0
        for (d in site.domains) {
            val seen = HashSet<String>()
            for (u in listOf("https://www.$d", "https://$d", "https://m.$d")) {
                val raw = cm.getCookie(u) ?: continue
                raw.split(";").forEach { part ->
                    val kv = part.trim()
                    val i = kv.indexOf('=')
                    if (i > 0) {
                        val name = kv.substring(0, i)
                        if (seen.add(name)) {
                            sb.append(".$d\tTRUE\t/\tTRUE\t$expiry\t$name\t${kv.substring(i + 1)}\n")
                            count++
                        }
                    }
                }
            }
        }
        if (count > 0) {
            siteFile(site).writeText(sb.toString())
            if (userAgent.isNotBlank()) Prefs.loginUserAgent = userAgent
            rebuild()
        }
        return count
    }

    /**
     * Cookies that only say "this is a phone the site has seen before", not who is logged in.
     * Logout keeps them, so logging in again doesn't look like a brand-new device (Instagram and
     * Facebook hold logins from new devices for approval, and their login page just reloads).
     */
    val DEVICE_COOKIES = setOf("datr", "sb", "ig_did", "mid", "ig_nrcb", "dpr", "wd", "locale", "guest_id", "personalization_id")

    private fun origins(site: LoginSite) = site.domains.flatMap { d -> listOf("https://www.$d", "https://$d", "https://m.$d") }

    private fun expire(cm: CookieManager, u: String, d: String, name: String) {
        cm.setCookie(u, "$name=; Max-Age=0; Path=/")
        cm.setCookie(u, "$name=; Max-Age=0; Path=/; Domain=.$d")
        cm.setCookie(u, "$name=; Max-Age=0; Path=/; Secure")
        cm.setCookie(u, "$name=; Max-Age=0; Path=/; Domain=.$d; Secure")
    }

    /** Logs out: removes the login and the site's stored page data, but keeps the device cookies. */
    fun logout(site: LoginSite) = clear(site, keepDevice = true)

    /** "Start fresh": removes everything Grabbit's browser holds for this site, device cookies too. */
    fun reset(site: LoginSite) = clear(site, keepDevice = false)

    private fun clear(site: LoginSite, keepDevice: Boolean) {
        if (site.key == "youtube") PremiumState.reset()
        siteFile(site).delete()
        status.edit().remove(site.key).apply()
        rebuild()
        val cm = CookieManager.getInstance()
        for (d in site.domains) {
            for (u in listOf("https://www.$d", "https://$d", "https://m.$d")) {
                cm.getCookie(u)?.split(";")?.forEach { part ->
                    val name = part.trim().substringBefore('=')
                    if (name.isNotEmpty() && !(keepDevice && name in DEVICE_COOKIES)) expire(cm, u, d, name)
                }
            }
        }
        cm.flush()
        // Old page data (local storage, databases) can confuse the next login: clear it for this site
        runCatching { origins(site).forEach { android.webkit.WebStorage.getInstance().deleteOrigin(it) } }
    }

    /** Where a page that appears during login means the site wants the user to confirm it's them. */
    fun isCheckpoint(url: String?): Boolean {
        val u = url.orEmpty().lowercase()
        return listOf("/challenge", "/checkpoint", "two_step_verification", "/auth_platform", "login/device-based",
            "/codesubmit", "approvals_code", "/login/identify", "suspicious").any { it in u }
    }

    // ---- Is the saved login really accepted by the site? ----
    private val status get() = app.getSharedPreferences("login_status", Context.MODE_PRIVATE)

    /** true = the site accepted the login, false = it rejected it (sent its login page), null = not checked yet. */
    fun checked(site: LoginSite): Boolean? = when (status.getString(site.key, "")) { "ok" -> true; "bad" -> false; else -> null }

    fun markChecked(site: LoginSite, ok: Boolean?) {
        if (!::app.isInitialized) return
        if (checked(site) == ok) return
        status.edit().putString(site.key, when (ok) { true -> "ok"; false -> "bad"; null -> "" }).apply()
        rebuild() // a rejected login isn't handed to the download engine
    }

    private val AUTH = mapOf(
        "instagram" to setOf("sessionid", "ds_user_id", "rur", "shbid", "shbts", "fbsr_124024574287414"),
        "facebook" to setOf("c_user", "xs", "fr", "presence"),
        "threads" to setOf("sessionid", "ds_user_id"),
    )

    /**
     * Runs [block] with the site's login taken out of Grabbit's browser, then puts it back. Used when the site
     * rejects the login: the login would otherwise make even public posts fail.
     */
    suspend fun <T> withoutLogin(site: LoginSite, block: suspend () -> T): T {
        val names = AUTH[site.key] ?: return block()
        val cm = CookieManager.getInstance()
        val saved = mutableListOf<Pair<String, String>>() // url to "name=value"
        for (d in site.domains) for (u in listOf("https://www.$d")) {
            cm.getCookie(u)?.split(";")?.map { it.trim() }?.filter { it.substringBefore('=') in names }?.forEach { kv ->
                saved += u to kv
                expire(cm, u, d, kv.substringBefore('='))
            }
        }
        cm.flush()
        try {
            return block()
        } finally {
            saved.forEach { (u, kv) ->
                val d = site.domains.first { u.endsWith(it) }
                cm.setCookie(u, "$kv; Domain=.$d; Path=/; Secure")
            }
            cm.flush()
        }
    }

    /**
     * Imports a login copied from a computer's browser: a cookies.txt file (Netscape format), a cookie header
     * ("name=value; name2=value2"), or for Instagram just the sessionid value. Returns how many cookies were taken.
     */
    fun import(site: LoginSite, text: String): Int {
        val t = text.trim()
        val pairs = mutableListOf<Pair<String, String>>()
        if ('\t' in t && t.lines().any { it.split('\t').size >= 7 }) {
            t.lines().filter { !it.startsWith("#") || it.startsWith("#HttpOnly_") }.forEach { line ->
                val f = line.removePrefix("#HttpOnly_").split('\t')
                if (f.size >= 7 && site.domains.any { d -> f[0].trimStart('.').let { it == d || it.endsWith(".$d") } }) pairs += f[5] to f[6].trim()
            }
        } else if ('=' in t) {
            t.split(';').map { it.trim() }.filter { '=' in it }.forEach { pairs += it.substringBefore('=').trim() to it.substringAfter('=').trim() }
        } else if (site.key == "instagram" && t.length > 20 && ' ' !in t) {
            pairs += "sessionid" to t
            Regex("""^(\d+)%3A""").find(t)?.let { pairs += "ds_user_id" to it.groupValues[1] }
        }
        if (pairs.none { it.first == site.session }) return 0
        val cm = CookieManager.getInstance()
        val d = site.domains.first()
        pairs.forEach { (n, v) -> cm.setCookie("https://www.$d", "$n=$v; Domain=.$d; Path=/; Secure") }
        cm.flush()
        val n = save(site, Prefs.loginUserAgent)
        markChecked(site, null)
        return n
    }

    private fun rebuild() {
        val all = Sites.logins.filter { checked(it) != false }
            .mapNotNull { s -> siteFile(s).takeIf { it.exists() }?.readText() }.joinToString("")
        val f = combined()
        if (all.isBlank()) f.delete() else f.writeText("# Netscape HTTP Cookie File\n$all")
    }

    fun hasAny(): Boolean = combined().let { it.exists() && it.length() > 0 }

    /** Cookie header for a plain HTTP request to [host] (used by the Threads reader). */
    fun headerFor(host: String): String =
        if (!hasAny()) "" else CookieText.header(combined().readText(), host)

    private val youtube get() = Sites.logins.first { it.key == "youtube" }

    /** Test hook: saves login cookies for [key] as if the user had logged in ("" = log out). */
    fun testLogin(key: String, text: String, ua: String) {
        val s = Sites.logins.first { it.key == key }
        if (text.isEmpty()) siteFile(s).delete() else siteFile(s).writeText(text)
        Prefs.loginUserAgent = ua
        rebuild()
    }

    fun youtubeLoggedIn(): Boolean = ::app.isInitialized && isLoggedIn(youtube)

    /**
     * Adds the saved logins to an engine request for [url].
     * YouTube is special: public videos and playlists work best logged out (a saved login goes stale as
     * YouTube rotates it, and the phone browser's identity makes YouTube send pages the engine can't read).
     * So YouTube gets its login only when [youtubeLogin] is true — used as a retry when a video needs it —
     * and never the phone browser's user agent.
     */
    fun apply(ctx: Context, req: YoutubeDLRequest, url: String, youtubeLogin: Boolean = false,
              pot: com.sushant.grabbit.engine.YtPot.Tokens? = null, clients: String? = null) {
        if (Sites.siteName(url) == "YouTube") {
            // JavaScript runtime, YouTube Music's own client for music links, PO tokens when given
            com.sushant.grabbit.engine.YtEngine.apply(ctx, req, url, pot, clients)
            if (youtubeLogin && youtubeLoggedIn() && pot == null) {
                val f = File(app.noBackupFilesDir, "youtube_cookies.txt")
                f.writeText("# Netscape HTTP Cookie File\n" + siteFile(youtube).readText())
                req.addOption("--cookies", f.absolutePath)
            }
            return
        }
        val f = combined()
        if (f.exists() && f.length() > 0) {
            req.addOption("--cookies", f.absolutePath)
            val ua = Prefs.loginUserAgent
            if (ua.isNotBlank()) req.addOption("--user-agent", ua)
        }
    }
}

/** Pure helpers for Netscape cookie text (unit-tested). */
object CookieText {
    /** Builds "a=1; b=2" from cookie lines whose domain matches [host]. */
    fun header(text: String, host: String): String {
        val h = host.lowercase().removePrefix("www.")
        return text.lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapNotNull { line ->
                val p = line.split('\t')
                if (p.size < 7) return@mapNotNull null
                val d = p[0].trimStart('.').lowercase()
                if (h == d || h.endsWith(".$d")) "${p[5]}=${p[6]}" else null
            }
            .distinct()
            .joinToString("; ")
    }
}
