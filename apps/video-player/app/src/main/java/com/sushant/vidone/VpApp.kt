package com.sushant.vidone

import android.app.Application
import android.os.StrictMode
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.data.*
import com.sushant.vidone.playback.Engine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@UnstableApi
class VpApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val db by lazy { VpDb.build(this) }
    lateinit var prefs: Prefs
        private set
    lateinit var flags: LocalFlags
        private set
    lateinit var pin: PinStore
        private set
    val repo by lazy { Repo(this, db, appScope, prefs.settings) }
    val usb by lazy { UsbStore(this, appScope).also { u -> repo.usbRoots = { u.drives.value.map { "/storage/${it.id}/" } } } }
    val engine by lazy { Engine(this, repo, prefs, usb, appScope) }
    val thumbs by lazy { Thumbs(this) }

    override fun onCreate() {
        StartTrace.mark("app_onCreate")
        super.onCreate()
        if (BuildConfig.DEBUG) { // audit T4: main-thread disk/network and leaked closables are logged in debug builds
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks().penaltyLog().build())
        }
        Diagnostics.install(this)
        if (BuildConfig.DEBUG) runCatching { Class.forName("com.sushant.vidone.DebugSetup").getMethod("run").invoke(null) }
        prefs = Prefs(this, appScope)
        flags = LocalFlags(this, appScope)
        pin = PinStore(this, appScope)
        SmbPool.lookup = { id -> db.dao().server(id) }
        SmbPool.textRemoved = getString(R.string.smb_removed)
        SmbPool.textBadLink = getString(R.string.smb_bad_link)
        // startup stays light: fonts are read off the main thread before the first screen needs them, and the
        // shared-folder list (Network only) is loaded once the first screen is up (SmbPool falls back to the database)
        StartTrace.mark("app_ready")
        appScope.launch(Dispatchers.Default) {
            runCatching {
                val r = androidx.compose.ui.text.font.createFontFamilyResolver(this@VpApp)
                r.preload(com.sushant.vidone.ui.theme.GoogleSans)
                r.preload(com.sushant.vidone.ui.theme.GoogleSansFlex)
            }
        }
        appScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(STARTUP_SETTLE_MS)
            db.dao().serversFlow().collect { list -> SmbPool.known = list.associateBy { it.id } }
        }
    }

    private companion object { const val STARTUP_SETTLE_MS = 3_000L }
}
