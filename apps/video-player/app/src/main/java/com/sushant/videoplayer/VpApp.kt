package com.sushant.videoplayer

import android.app.Application
import android.os.StrictMode
import androidx.media3.common.util.UnstableApi
import com.sushant.videoplayer.data.*
import com.sushant.videoplayer.playback.Engine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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
    val engine by lazy { Engine(this, repo, prefs, appScope) }
    val thumbs by lazy { Thumbs(this) }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) { // audit T4: main-thread disk/network and leaked closables are logged in debug builds
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks().penaltyLog().build())
        }
        Diagnostics.install(this)
        if (BuildConfig.DEBUG) runCatching { Class.forName("com.sushant.videoplayer.DebugSetup").getMethod("run").invoke(null) }
        prefs = Prefs(this, appScope)
        flags = LocalFlags(this, appScope)
        pin = PinStore(this, appScope)
        SmbPool.lookup = { id -> db.dao().server(id) }
    }
}
