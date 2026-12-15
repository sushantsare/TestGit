package com.sushant.grabbit.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sushant.grabbit.data.Cookies
import com.sushant.grabbit.data.LoginSite

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(site: LoginSite, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }

    var finished by remember { mutableStateOf(false) }
    // How often the login page came back without a login (a loop), and whether the site asked to confirm it's you
    var loginPageLoads by remember { mutableIntStateOf(0) }
    var checkpoint by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    // The window never closes by itself: sites often show more steps after the login cookie appears
    // ("Save login info?", "confirm it's you"). It's saved when the user taps Done.
    var sessionSeen by remember { mutableStateOf(Cookies.hasSession(site)) }
    fun finish() {
        if (finished) return
        if (!Cookies.hasSession(site)) {
            ctx.toast("You're not logged in yet. Finish logging in to ${site.name}, then tap Done.")
            return
        }
        val n = Cookies.save(site, webView?.settings?.userAgentString.orEmpty())
        if (n > 0) {
            finished = true
            Cookies.markChecked(site, null) // checked again on first use
            ctx.toast("Logged in to ${site.name}")
            onClose()
        }
    }
    val done = { finish() }

    BackHandler {
        val w = webView
        if (w != null && w.canGoBack()) w.goBack() else onClose()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Log in to ${site.name}") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = {
                    Button(onClick = done, modifier = Modifier.padding(end = 4.dp).testTag("loginDone")) { Text("Done") }
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.testTag("loginMenu")) {
                            Icon(Icons.Rounded.MoreVert, "More")
                        }
                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Start fresh") },
                                leadingIcon = { Icon(Icons.Rounded.RestartAlt, null) },
                                onClick = {
                                    menu = false
                                    Cookies.reset(site)
                                    webView?.clearCache(true)
                                    webView?.clearHistory()
                                    loginPageLoads = 0; checkpoint = false
                                    webView?.loadUrl(site.loginUrl)
                                    ctx.toast("Cleared ${site.name}'s saved data. Log in again.")
                                },
                                modifier = Modifier.testTag("loginReset"),
                            )
                        }
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(
                "Log in normally below. Grabbit saves the login automatically when it's done.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            val tip = when {
                sessionSeen && !checkpoint -> "Logged in to ${site.name} ✓. Finish any steps on the page, then tap Done."
                checkpoint -> "${site.name} wants to confirm it's you. Follow the steps on the page. If it asks, open the ${site.name} app and tap \"This was me\", then come back."
                loginPageLoads >= 2 -> "Login page came back? Open the ${site.name} app (or your email) and approve the new login (\"This was me\"), then log in again. Still stuck? Tap ⋮ → Start fresh."
                else -> null
            }
            if (tip != null) Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag("loginTip"),
            ) { Text(tip, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp)) }
            if (progress in 1..99) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    WebView(c).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        // Look like regular Chrome so sites don't refuse the login page (not for Meta's sites)
                        if (site.looksLikeChrome) settings.userAgentString = settings.userAgentString
                            .replace("; wv", "")
                            .replace(Regex("""Version/\d+\.\d+\s"""), "")
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                progress = 5
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (Cookies.isCheckpoint(url)) checkpoint = true
                                else if (url.orEmpty().contains("login", ignoreCase = true) && !Cookies.hasSession(site)) loginPageLoads++
                                // Logged in? Say so, but let the user finish the site's steps and tap Done
                                sessionSeen = Cookies.hasSession(site)
                            }
                        }
                        loadUrl(site.loginUrl)
                        webView = this
                    }
                },
            )
        }
    }
}
