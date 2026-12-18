package com.sushant.grabbit.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * PO tokens made on the phone, the way YouTube's own web player makes them: YouTube's BotGuard program runs in a
 * hidden WebView, YouTube checks its answer and returns an integrity token, and BotGuard's minter then turns an
 * id (the visitor id, or a video id) into a PO token. No Play Services involved.
 *
 * Used only as a second attempt for YouTube downloads (and in the format check), never by default: a Premium
 * login doesn't need them, and the normal route stays exactly as it was.
 */
object YtPot {
    /** [gvs] goes with every stream request, [player] with the video's player request. */
    data class Tokens(val visitorData: String, val gvs: String, val player: String?)

    private const val TAG = "GrabbitPot"
    private const val API_KEY = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
    private const val REQUEST_KEY = "O43z0dpjhgX20SCx4KAo"
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/138.0.0.0 Safari/537.36"

    @Volatile var lastDiag: String = ""

    private val lock = Mutex()
    private var minter: Minter? = null
    private var visitor: String? = null
    private var gvsToken: String? = null

    /** Tokens for [videoId] (null = only the stream token), or null when they couldn't be made. */
    suspend fun tokens(ctx: Context, videoId: String?): Tokens? = runCatching {
        withTimeout(60_000) {
            lock.withLock {
                val m = minter?.takeIf { !it.expired() } ?: run {
                    minter?.close(); minter = null; gvsToken = null
                    val v = visitorData()
                    val made = Minter.create(ctx.applicationContext)
                    visitor = v; minter = made
                    made
                }
                val v = visitor!!
                val gvs = gvsToken ?: m.mint(v).also { gvsToken = it }
                val player = videoId?.let { m.mint(it) }
                lastDiag = "ok: visitor ${v.take(8)}…, stream token ${gvs.length} chars, player token ${player?.length ?: 0} chars"
                Tokens(v, gvs, player)
            }
        }
    }.getOrElse {
        lastDiag = "failed: ${it.javaClass.simpleName}: ${it.message?.take(300)}"
        Log.w(TAG, lastDiag)
        lock.tryLock().let { got -> if (got) { minter?.close(); minter = null; gvsToken = null; lock.unlock() } }
        null
    }

    /** A fresh visitor id from YouTube (the id the stream token is made for). */
    private suspend fun visitorData(): String = withContext(Dispatchers.IO) {
        val body = """{"context":{"client":{"clientName":"WEB","clientVersion":"2.20251215.01.00","hl":"en","gl":"US"}}}"""
        val r = post("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false", body,
            mapOf("Content-Type" to "application/json", "X-Youtube-Client-Name" to "1", "X-Youtube-Client-Version" to "2.20251215.01.00"))
        JSONObject(r).optJSONObject("responseContext")?.optString("visitorData")?.takeIf { it.isNotBlank() }
            ?: error("YouTube gave no visitor id")
    }

    internal fun post(url: String, body: String, headers: Map<String, String>): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("User-Agent", UA)
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("HTTP $code from ${URL(url).path}: ${text.take(200)}")
            return text
        } finally { c.disconnect() }
    }

    internal fun botguardPost(path: String, body: String) = post("https://www.youtube.com/api/jnn/v1/$path", body, mapOf(
        "Accept" to "application/json", "Content-Type" to "application/json+protobuf",
        "x-goog-api-key" to API_KEY, "x-user-agent" to "grpc-web-javascript/0.1",
    ))

    /** The BotGuard program running in a hidden WebView, ready to mint tokens until [expired]. */
    private class Minter private constructor(private val web: WebView, private val until: Long) {
        fun expired() = System.currentTimeMillis() > until

        suspend fun mint(id: String): String {
            val bytes = id.toByteArray().joinToString(",") { (it.toInt() and 0xff).toString() }
            val r = onMain<String> { done -> web.evaluateJavascript("grabbitMint(new Uint8Array([$bytes]))") { done.complete(it ?: "") } }
            val s = JSONObject("{\"v\":$r}").optString("v")
            if (s.isBlank() || s.startsWith("ERR")) error("Minting failed: ${s.take(200)}")
            return YtPotParser.u8ToBase64(s)
        }

        fun close() { Handler(Looper.getMainLooper()).post { runCatching { web.destroy() } } }

        companion object {
            @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
            suspend fun create(ctx: Context): Minter {
                val html = ctx.assets.open("botguard.html").bufferedReader().use { it.readText() }
                val bridge = Bridge()
                val web = onMain<WebView> { ready ->
                    val w = WebView(ctx)
                    w.settings.javaScriptEnabled = true
                    w.settings.userAgentString = UA
                    w.addJavascriptInterface(bridge, "GrabbitPot")
                    w.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) { ready.complete(w) }
                    }
                    w.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null)
                }
                try {
                    // 1) YouTube's BotGuard challenge (program + interpreter)
                    val challenge = withContext(Dispatchers.IO) { YtPotParser.challenge(botguardPost("Create", "[\"$REQUEST_KEY\"]")) }
                    // 2) Run it in the page
                    onMain<Unit> { d -> web.evaluateJavascript("grabbitRun($challenge)", null); d.complete(Unit) }
                    val response = withTimeout(30_000) { bridge.result.await() }
                    if (response.startsWith("ERR")) error("BotGuard failed: ${response.take(300)}")
                    // 3) YouTube checks the answer and returns the integrity token
                    val (tok, ttl) = withContext(Dispatchers.IO) {
                        YtPotParser.integrity(botguardPost("GenerateIT", JSONArray().put(REQUEST_KEY).put(response).toString()))
                    }
                    onMain<String> { done -> web.evaluateJavascript("grabbitSetToken(new Uint8Array([$tok]))") { r -> done.complete(r ?: "") } }
                    // Keep 10 minutes of margin before YouTube's expiry
                    return Minter(web, System.currentTimeMillis() + (ttl - 600).coerceAtLeast(60) * 1000L)
                } catch (e: Throwable) {
                    Handler(Looper.getMainLooper()).post { runCatching { web.destroy() } }
                    throw e
                }
            }

        }
    }

    /** Runs [block] on the main thread; [block] completes the value, which is then awaited. */
    private suspend fun <T> onMain(block: (CompletableDeferred<T>) -> Unit): T {
        val d = CompletableDeferred<T>()
        Handler(Looper.getMainLooper()).post { try { block(d) } catch (e: Throwable) { d.completeExceptionally(e) } }
        return withTimeout(30_000) { d.await() }
    }

    /** Called by the page when BotGuard has answered (or failed). */
    private class Bridge {
        val result = CompletableDeferred<String>()
        @JavascriptInterface fun done(response: String) { result.complete(response) }
        @JavascriptInterface fun fail(error: String) { result.complete("ERR $error") }
    }
}

/** Pure helpers for YouTube's BotGuard replies (unit-tested). */
object YtPotParser {
    /** The Create reply → a JSON object for the page: interpreter script, program and global name. */
    fun challenge(raw: String): String {
        val outer = JSONArray(raw)
        val data = if (outer.length() > 1 && outer.opt(1) is String) JSONArray(descramble(outer.getString(1))) else outer.getJSONArray(0)
        fun firstString(a: JSONArray?): String? = a?.let { arr -> (0 until arr.length()).map { arr.opt(it) }.firstOrNull { it is String } as String? }
        val script = firstString(data.optJSONArray(1)) ?: error("No BotGuard script in the reply")
        return JSONObject()
            .put("script", script)
            .put("program", data.getString(4))
            .put("globalName", data.getString(5))
            .toString()
    }

    /** The GenerateIT reply → the integrity token as comma-separated bytes, and its lifetime in seconds. */
    fun integrity(raw: String): Pair<String, Long> {
        val a = JSONArray(raw)
        val bytes = decode(a.getString(0))
        return bytes.joinToString(",") { (it.toInt() and 0xff).toString() } to a.optLong(1, 3600)
    }

    /** "1,2,3" (bytes from the page) → the base64url text YouTube expects. */
    fun u8ToBase64(csv: String): String {
        val b = csv.split(',').filter { it.isNotBlank() }.map { it.trim().toInt().toByte() }.toByteArray()
        return java.util.Base64.getEncoder().encodeToString(b).replace('+', '-').replace('/', '_')
    }

    fun decode(s: String): ByteArray =
        java.util.Base64.getMimeDecoder().decode(s.replace('-', '+').replace('_', '/').replace('.', '='))

    /** YouTube scrambles the challenge: base64, then every byte shifted by 97. */
    fun descramble(s: String): String = decode(s).map { (it + 97).toByte() }.toByteArray().decodeToString()
}
