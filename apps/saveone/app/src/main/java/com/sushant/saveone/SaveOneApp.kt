package com.sushant.saveone

import android.app.Application
import android.os.StrictMode
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.sushant.saveone.data.Diagnostics
import com.sushant.saveone.data.Prefs
import com.sushant.saveone.data.Repository
import com.sushant.saveone.data.SaveOneDb
import com.sushant.saveone.work.Background
import com.sushant.saveone.work.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SaveOneApp : Application(), ImageLoaderFactory {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val prefs by lazy { Prefs(this, appScope) }
    val diagnostics by lazy { Diagnostics(this, appScope) }
    val database by lazy { SaveOneDb.create(this) }
    val repository by lazy { Repository(this, database, prefs, diagnostics, appScope) }

    /** App lock: true while the lock screen must be shown. */
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    private var backgroundAt = 0L

    override fun onCreate() {
        super.onCreate()
        diagnostics.install()
        prefs // starts reading settings (DataStore, off the main thread)
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks().penaltyLog().build())
        }
        Notifier.createChannel(this)
        appScope.launch {
            prefs.awaitReady()
            val s = prefs.current
            _locked.value = s.appLock
            Background.sync(this@SaveOneApp, s)
        }
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                // Lock again after one minute in the background
                if (prefs.current.appLock && backgroundAt > 0 && System.currentTimeMillis() - backgroundAt > LOCK_AFTER_MS) _locked.value = true
            }
            override fun onStop(owner: LifecycleOwner) { backgroundAt = System.currentTimeMillis() }
        })
    }

    fun unlock() { _locked.value = false; backgroundAt = 0 }
    fun lockNow() { _locked.value = true }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(VideoFrameDecoder.Factory()) }
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.25).build() }
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("thumbs")).maxSizeBytes(150L * 1024 * 1024).build() }
        .crossfade(120)
        .respectCacheHeaders(false)
        .build()

    companion object { const val LOCK_AFTER_MS = 60_000L }
}
