package com.sushant.splitone

import android.app.Application
import android.os.StrictMode
import com.sushant.splitone.data.AppDb
import com.sushant.splitone.data.Diagnostics
import com.sushant.splitone.data.SettingsRepository
import com.sushant.splitone.media.Notes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency container (small apps). Bigger apps switch to Hilt (android-apk-builder §5). */
class App : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var settings: SettingsRepository
        private set
    val db: AppDb by lazy { AppDb.open(this) }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) { // audit T4: main-thread disk/network and leaked closables are logged in debug builds
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks().penaltyLog().build())
        }
        Diagnostics.install(this)
        settings = SettingsRepository(this, appScope)
        Notes.channels(this)
    }
}
