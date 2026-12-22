package com.sushant.gymone

import android.app.Application
import android.os.StrictMode
import com.sushant.gymone.data.AppDb
import com.sushant.gymone.data.Backup
import com.sushant.gymone.data.Diagnostics
import com.sushant.gymone.data.Reminder
import com.sushant.gymone.data.Repo
import com.sushant.gymone.data.RestTimer
import com.sushant.gymone.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency container. */
class App : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var settings: SettingsRepository
        private set
    val db: AppDb by lazy { AppDb.open(this) }
    val repo: Repo by lazy { Repo(this) }
    val backup: Backup by lazy { Backup(this) }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) { // audit T4
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks().penaltyLog().build())
        }
        Diagnostics.install(this)
        settings = SettingsRepository(this, appScope)
        appScope.launch {
            Reminder.createChannel(this@App)
            repo.seedPlan()
            repo.closeForgotten()
        }
        RestTimer(this).start()
    }
}
