package com.sushant.grabbit.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.coroutines.resume

/**
 * Runs a request from inside a hidden copy of Grabbit's own browser, on the site's own page.
 * Sites like Instagram and Facebook check that requests come from a real browser (its network
 * fingerprint and its cookies), which plain app requests can't fake. This uses the same browser
 * and the same login as the Accounts screen.
 */
object BrowserFetch {
    data class Result(val code: Int, val body: String)

    private const val TIMEOUT = 20_000L

    /**
     * Opens [page] (a small page on the site, so requests count as the site's own), then runs [script]:
     * JavaScript that must end by calling `done(status, text)`. Returns what it passed.
     */
    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    suspend fun run(ctx: Context, page: String, script: String, userAgent: String? = null): Result =
        withTimeoutOrNull(TIMEOUT) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    val web = WebView(ctx.applicationContext)
                    var finished = false
                    fun finish(r: Result) {
                        if (finished) return
                        finished = true
                        Handler(Looper.getMainLooper()).post { runCatching { web.stopLoading(); web.destroy() } }
                        if (cont.isActive) cont.resume(r)
                    }
                    web.settings.javaScriptEnabled = true
                    web.settings.domStorageEnabled = true
                    if (!userAgent.isNullOrBlank()) web.settings.userAgentString = userAgent
                    android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                    web.addJavascriptInterface(object {
                        @JavascriptInterface
                        fun done(code: Int, text: String?) = Handler(Looper.getMainLooper()).post { finish(Result(code, text.orEmpty())) }
                    }, "GrabbitBridge")
                    var ran = false
                    web.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (ran) return
                            ran = true
                            view?.evaluateJavascript(
                                "(function(){var done=function(c,t){GrabbitBridge.done(c,String(t))};try{$script}catch(e){done(-1,'script error: '+e)}})();",
                                null,
                            )
                        }

                        override fun onReceivedError(view: WebView?, req: android.webkit.WebResourceRequest?, err: android.webkit.WebResourceError?) {
                            if (req?.isForMainFrame == true && !ran) finish(Result(-2, "page error: ${err?.description}"))
                        }
                    }
                    cont.invokeOnCancellation { Handler(Looper.getMainLooper()).post { runCatching { web.destroy() } } }
                    web.loadUrl(page)
                }
            }
        } ?: Result(-3, "timed out")

    /** A plain request ([method] GET or POST, [form] = url-encoded body) made by the hidden browser. */
    suspend fun fetch(
        ctx: Context, page: String, url: String, headers: Map<String, String> = emptyMap(),
        method: String = "GET", form: String? = null, userAgent: String? = null,
    ): Result {
        val h = JSONObject(headers.filterValues { it.isNotBlank() }).toString()
        val body = if (form != null) ", body:${JSONObject.quote(form)}" else ""
        val js = "fetch(${JSONObject.quote(url)},{method:${JSONObject.quote(method)},credentials:'include',headers:$h$body})" +
            ".then(function(r){return r.text().then(function(t){done(r.status,t)})})" +
            ".catch(function(e){done(-1,'fetch failed: '+e)});"
        return run(ctx, page, js, userAgent)
    }
}
