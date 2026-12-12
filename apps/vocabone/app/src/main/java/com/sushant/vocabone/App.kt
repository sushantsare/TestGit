package com.sushant.vocabone

import android.app.Application
import android.os.StrictMode
import com.sushant.vocabone.data.AppDb
import com.sushant.vocabone.data.Diagnostics
import com.sushant.vocabone.data.PendingFill
import com.sushant.vocabone.data.Reminders
import com.sushant.vocabone.data.Repo
import com.sushant.vocabone.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Manual dependency container (proven template wiring; one database, one repository, one settings store). */
class App : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var settings: SettingsRepository
        private set
    val db: AppDb by lazy { AppDb.open(this) }
    val repo: Repo by lazy { Repo(db) }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) { // audit T4
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks().penaltyLog().build())
        }
        Diagnostics.install(this)
        settings = SettingsRepository(this, appScope)
        Reminders.createChannel(this)
        appScope.launch {
            val s = settings.flow.first()
            if (s.reminderOn) Reminders.schedule(this@App, true, s.reminderMinutes)
            if (repo.pendingWords().isNotEmpty()) PendingFill.enqueue(this@App)
        }
    }
}
