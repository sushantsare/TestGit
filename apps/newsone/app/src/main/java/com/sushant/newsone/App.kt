package com.sushant.newsone

import android.app.Application
import android.os.StrictMode
import com.sushant.newsone.data.AppDb
import com.sushant.newsone.data.Diagnostics
import com.sushant.newsone.data.FetchSchedule
import com.sushant.newsone.data.Notify
import com.sushant.newsone.data.Reminders
import com.sushant.newsone.data.Repo
import com.sushant.newsone.data.SettingsRepository
import com.sushant.newsone.data.WeeklyBackup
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
    val repo: Repo by lazy { Repo(this, db) }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) { // audit T4
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks().penaltyLog().build())
        }
        Diagnostics.install(this)
        settings = SettingsRepository(this, appScope)
        Notify.createChannels(this)
        appScope.launch {
            repo.ensureSources()
            val s = settings.flow.first()
            if (s.setupDone) FetchSchedule.schedule(this@App, s.autoFetch)
            if (s.reminderOn) Reminders.schedule(this@App, true, s.reminderMinutes)
            if (s.weeklyBackup) WeeklyBackup.schedule(this@App, true)
        }
    }
}
