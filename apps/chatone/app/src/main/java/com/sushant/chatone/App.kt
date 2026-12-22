package com.sushant.chatone

import android.app.Application
import android.os.StrictMode
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.sushant.chatone.data.AccountState
import com.sushant.chatone.data.AppDb
import com.sushant.chatone.data.ChatRepository
import com.sushant.chatone.data.Crypto
import com.sushant.chatone.data.Diagnostics
import com.sushant.chatone.data.SettingsRepository
import com.sushant.chatone.data.createRemote
import com.sushant.chatone.push.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manual dependency container (Application holder). */
class App : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var settings: SettingsRepository
        private set
    val db: AppDb by lazy { AppDb.open(this) }
    val notifier: Notifier by lazy { Notifier(this, db) }
    val repo: ChatRepository by lazy {
        ChatRepository(this, createRemote(), db, Crypto(this), appScope) { m, chat -> notifier.show(m, chat) }
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) { // audit T4: main-thread disk/network and leaked closables are logged in debug builds
            StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
            StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().detectActivityLeaks().penaltyLog().build())
        }
        Diagnostics.install(this)
        settings = SettingsRepository(this, appScope)
        startFirebase()
        // the network client reads files when it starts, so it is built off the main thread (splash waits for it)
        appScope.launch(Dispatchers.IO) {
            notifier.createChannels()
            val r = repo
            withContext(Dispatchers.Main) {
                ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
                    override fun onStart(owner: LifecycleOwner) = r.onForeground(true)
                    override fun onStop(owner: LifecycleOwner) = r.onForeground(false)
                })
                ready.value = true
            }
            // publish this phone's push token whenever an account becomes ready on it
            r.account.filterIsInstance<AccountState.Ready>().distinctUntilChangedBy { it.me.id }.onEach {
                runCatching {
                    FirebaseMessaging.getInstance().token.addOnSuccessListener { t -> appScope.launch { r.saveFcmToken(t) } }
                }
            }.launchIn(appScope)
        }
    }

    /** True once [repo] exists; the splash screen stays up until then. */
    val ready = kotlinx.coroutines.flow.MutableStateFlow(false)

    private fun startFirebase() {
        if (FirebaseApp.getApps(this).isNotEmpty()) return
        val opts = FirebaseOptions.Builder()
            .setProjectId(BuildConfig.FB_PROJECT_ID)
            .setApplicationId(BuildConfig.FB_APP_ID)
            .setApiKey(BuildConfig.FB_API_KEY)
            .setGcmSenderId(BuildConfig.FB_SENDER_ID)
            .build()
        runCatching { FirebaseApp.initializeApp(this, opts) }
    }
}
