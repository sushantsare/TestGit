package com.sushant.omr

import android.app.Application
import android.os.StrictMode
import android.util.Log
import com.sushant.omr.data.AppDb
import com.sushant.omr.data.DeviceTime
import com.sushant.omr.data.Diagnostics
import com.sushant.omr.data.SettingsRepository
import com.sushant.omr.data.TestEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency container (small app). */
class App : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var settings: SettingsRepository
        private set
    lateinit var engine: TestEngine
        private set
    lateinit var presence: Presence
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
        engine = TestEngine(db.tests(), DeviceTime(this), appScope)
        val notifier = Notifier(this)
        presence = Presence(this, engine, notifier, mainScope)
        mainScope.launch {
            engine.finished.collect { f ->
                Diagnostics.count(this@App, if (f.timeUp) "test_time_up" else "test_submitted")
                engine.flush()
                Log.i("OMR", "submitted timeUp=${f.timeUp} foreground=${presence.foreground}")
                settings.advanceName()
                if (f.timeUp && !presence.foreground) db.tests().byId(f.id)?.let { notifier.timeUp(it.id, it.name) }
            }
        }
        presence.install()
        mainScope.launch { engine.load() }
    }
}
