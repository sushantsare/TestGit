package com.sushant.pageone

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Library
import com.sushant.pageone.ui.AppRoot
import com.sushant.pageone.ui.MainVm
import com.sushant.pageone.ui.theme.PageOneTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** Something the activity was asked to do (open a PDF from another app, or a launcher shortcut). */
sealed class Incoming {
    data class Open(val ref: DocRef) : Incoming()
    data object Continue : Incoming()
    data object Search : Incoming()
    data object Starred : Incoming()
}

/** Volume keys → reader page turns (only consumed while the reader listens and the setting is on). */
object KeyBus {
    val events = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    @Volatile var listening = false
}

class MainActivity : AppCompatActivity() {
    internal val vm: MainVm by viewModels()
    val incoming = MutableStateFlow<Incoming?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)   // a rotation rebuilds the screen: the PDF was already opened once
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { if (vm.settings.value.appLock) vm.locked.value = true }
        })
        setContent {
            val s by vm.settings.collectAsState()
            androidx.compose.runtime.LaunchedEffect(s.appLock) { applySecure(s.appLock) }
            PageOneTheme(s.themeMode, s.wallpaperColors, s.pureBlack) { AppRoot(vm, this) }
        }
    }

    private fun applySecure(on: Boolean) {
        // while app lock is on, Recents shows a blank card instead of your PDF
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onResume() { super.onResume(); vm.refreshAccess() }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        i ?: return
        incoming.value = when (i.action) {
            Intent.ACTION_VIEW -> i.data?.let { Incoming.Open(refFor(it).also { r -> noteSource(i, r) }) }
            Intent.ACTION_SEND -> streamOf(i)?.let { Incoming.Open(refFor(it).also { r -> noteSource(i, r) }) }
            ACTION_CONTINUE -> Incoming.Continue
            ACTION_SEARCH -> Incoming.Search
            ACTION_STARRED -> Incoming.Starred
            else -> null
        } ?: incoming.value
    }

    @Suppress("DEPRECATION")
    private fun streamOf(i: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra(Intent.EXTRA_STREAM)

    /** Remember which app sent us a PDF that isn't a file on the phone yet, for "Opened from WhatsApp". */
    private fun noteSource(i: Intent, ref: DocRef) {
        if (ref.path != null) return
        vm.sources[ref.uri] = sourceLabel(i, Uri.parse(ref.uri))
    }

    private fun sourceLabel(i: Intent, uri: Uri): String {
        val pkgs = buildList {
            runCatching { referrer?.takeIf { it.scheme == "android-app" }?.host }.getOrNull()?.let(::add)
            @Suppress("DEPRECATION")
            runCatching { (i.getParcelableExtra<Uri>(Intent.EXTRA_REFERRER))?.host }.getOrNull()?.let(::add)
            i.getStringExtra(Intent.EXTRA_REFERRER_NAME)?.let { runCatching { Uri.parse(it).host }.getOrNull() }?.let(::add)
            uri.authority?.let { auth ->
                when {
                    auth.startsWith("com.whatsapp.w4b") -> add("com.whatsapp.w4b")
                    auth.startsWith("com.whatsapp") -> add("com.whatsapp")
                    auth.startsWith("org.telegram") -> add("org.telegram.messenger")
                    auth.startsWith("com.google.android.gm") -> add("com.google.android.gm")
                    auth.startsWith("com.google.android.apps.docs") -> add("com.google.android.apps.docs")
                    else -> runCatching { packageManager.resolveContentProvider(auth, 0)?.packageName }.getOrNull()?.let(::add)
                }
            }
        }.filter { it.isNotBlank() && it != packageName && it != "com.android.providers.downloads" && it != "com.android.externalstorage" && it != "android" }
        for (p in pkgs) {
            val label = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString() }.getOrNull()
                ?: KNOWN[p]
            if (!label.isNullOrBlank()) return label
        }
        return "another app"
    }

    private fun refFor(uri: Uri): DocRef {
        val path = Library.pathFromUri(contentResolver, uri)
        if (path != null) return DocRef.ofFile(path)
        val name = Library.displayName(contentResolver, uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Document.pdf"
        return DocRef(uri.toString(), null, name)
    }

    private companion object Sources {
        val KNOWN = mapOf("com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WhatsApp Business", "org.telegram.messenger" to "Telegram",
            "com.google.android.gm" to "Gmail", "com.google.android.apps.docs" to "Drive")
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (KeyBus.listening && vm.settings.value.volumeKeys &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            if (event.action == KeyEvent.ACTION_DOWN) KeyBus.events.tryEmit(if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) 1 else -1)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    companion object {
        const val ACTION_CONTINUE = "com.sushant.pageone.CONTINUE"
        const val ACTION_SEARCH = "com.sushant.pageone.SEARCH"
        const val ACTION_STARRED = "com.sushant.pageone.STARRED"
    }
}
