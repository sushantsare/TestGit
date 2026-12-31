package com.sushant.cueone

import android.app.Application
import android.os.StrictMode
import com.sushant.cueone.camera.Quiet
import com.sushant.cueone.data.AppDb
import com.sushant.cueone.data.Diagnostics
import com.sushant.cueone.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency container (small app). */
class App : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var settings: SettingsRepository
        private set
    lateinit var quiet: Quiet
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
        quiet = Quiet(this, settings)
        // the app was killed while recording: Do Not Disturb must not stay on
        appScope.launch { quiet.off() }
    }
}
