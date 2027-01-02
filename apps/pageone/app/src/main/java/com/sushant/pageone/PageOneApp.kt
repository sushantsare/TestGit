package com.sushant.pageone

import android.app.Application
import android.util.Log
import com.sushant.pageone.data.Library
import com.sushant.pageone.data.LocalPrefs
import com.sushant.pageone.data.PageOneDb
import com.sushant.pageone.data.Prefs
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PageOneApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** Search index: its own database since 2.0.2 (copied over from pageone.db once, before that one upgrades). */
    val indexDb by lazy { com.sushant.pageone.data.IndexDb.create(this) }
    val db by lazy { com.sushant.pageone.data.IndexDb.importOld(this, indexDb); PageOneDb.create(this) }
    val prefs by lazy { Prefs(this) }
    val local by lazy { LocalPrefs(this) }
    val library by lazy { Library(this, db, prefs, appScope) }
    val indexer by lazy { db; com.sushant.pageone.data.Indexer(this, indexDb, prefs, appScope) }

    override fun onCreate() {
        super.onCreate()
        installCrashLog()
        PDFBoxResourceLoader.init(applicationContext)
        library.afterEnrich = { indexer.indexAll(it) }
        library.afterScan = { keep -> indexer.cleanStale(keep) }
        // housekeeping, off the main thread: trash and earlier versions after 30 days, stale temporary copies after a day
        appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { com.sushant.pageone.data.Trash.purge(this@PageOneApp) }
            runCatching { com.sushant.pageone.data.Backups.prune(this@PageOneApp) }
            val old = System.currentTimeMillis() - 86_400_000L
            listOf("organise", "open", "share").forEach { d -> File(cacheDir, d).listFiles()?.forEach { if (it.lastModified() < old) it.delete() } }
            cacheDir.listFiles()?.forEach { if (it.isFile && (it.name.startsWith("out_") || it.name.startsWith("wm_") || it.name.startsWith("dec_")) && it.lastModified() < old) it.delete() }
        }
    }

    /** Crashes are written to a local log (Diagnostics). Nothing leaves the phone. */
    private fun installCrashLog() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val f = crashFile()
                f.parentFile?.mkdirs()
                if (f.length() > 200_000) f.writeText("")
                f.appendText(
                    "=== " + SimpleDateFormat("d MMM yyyy, h:mm:ss a", Locale.ENGLISH).format(Date()) +
                        " · v${BuildConfig.VERSION_NAME} · Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.MODEL} · thread ${t.name}\n" +
                        Log.getStackTraceString(e) + "\n",
                )
            }
            previous?.uncaughtException(t, e)
        }
    }

    fun crashFile() = File(filesDir, "crash/crash.log")
}
