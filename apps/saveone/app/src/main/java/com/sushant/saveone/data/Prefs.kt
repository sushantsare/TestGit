package com.sushant.saveone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sushant.saveone.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

data class Settings(
    val onboarded: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val autoSave: Boolean = false,
    val alerts: Boolean = false,
    val appLock: Boolean = false,
    val sortNewest: Boolean = true,
    /** null = all connected sources */
    val sourceFilter: Source? = null,
    /** false (default) = new saves stay hidden inside SaveOne; true = they go straight to the Gallery. */
    val newSavesVisible: Boolean = false,
    /** Dark mode with pure black backgrounds (OLED). */
    val pureBlack: Boolean = false,
    /** Keep a private copy of every status for this many days (0 = off). */
    val keepDays: Int = KEEP_DEFAULT,
) {
    companion object {
        const val KEEP_DEFAULT = 7
        val KEEP_CHOICES = listOf(0, 3, 7, 14)
    }
}

/** One DataStore per file, created once (two instances for the same file throw). */
val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Folder access and one-time flags: excluded from backups because folder permissions never move to another phone. */
val Context.deviceStateStore: DataStore<Preferences> by preferencesDataStore(name = "device_state")

/**
 * Settings live in Preferences DataStore (never SharedPreferences). Both files are read once at start into an
 * in-memory copy (the splash screen stays up until [ready]), so screens and workers read values instantly; every
 * change updates the copy at once and is written to disk in the background.
 */
class Prefs(private val ctx: Context, private val scope: CoroutineScope) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic")
        val autoSave = booleanPreferencesKey("autoSave")
        val alerts = booleanPreferencesKey("alerts")
        val appLock = booleanPreferencesKey("appLock")
        val sortNewest = booleanPreferencesKey("sortNewest")
        val source = stringPreferencesKey("source")
        val newSavesVisible = booleanPreferencesKey("newSavesVisible")
        val pureBlack = booleanPreferencesKey("pureBlack")
        val keepDays = intPreferencesKey("keepDays")
        fun folder(s: Source) = stringPreferencesKey("folder_${s.name}")
        val testDir = stringPreferencesKey("testDir")
        val notifAsked = booleanPreferencesKey("notifAsked")
        val storageAsked = booleanPreferencesKey("storageAsked")
        val privateInfo = booleanPreferencesKey("privateInfo")
        val hintSelect = booleanPreferencesKey("hintSelect")
        val importDone = booleanPreferencesKey("importDone")
    }

    private val writeLock = Mutex()
    private val sp = MutableStateFlow<Preferences?>(null)
    private val dev = MutableStateFlow<Preferences?>(null)

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    init {
        scope.launch {
            sp.value = ctx.settingsStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.first()
            dev.value = ctx.deviceStateStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.first()
            _ready.value = true
        }
    }

    /** Workers and tests: wait until both files were read once. */
    suspend fun awaitReady() { ready.first { it } }

    private fun s(): Preferences = sp.value ?: emptyPreferences()
    private fun d(): Preferences = dev.value ?: emptyPreferences()

    private fun toSettings(p: Preferences) = Settings(
        onboarded = p[K.onboarded] ?: false,
        theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        dynamicColor = p[K.dynamic] ?: false,
        autoSave = p[K.autoSave] ?: false,
        alerts = p[K.alerts] ?: false,
        appLock = p[K.appLock] ?: false,
        sortNewest = p[K.sortNewest] ?: true,
        sourceFilter = p[K.source]?.let { v -> Source.entries.firstOrNull { it.name == v } },
        newSavesVisible = p[K.newSavesVisible] ?: false,
        pureBlack = p[K.pureBlack] ?: false,
        keepDays = p[K.keepDays] ?: Settings.KEEP_DEFAULT,
    )

    val settings: StateFlow<Settings> = sp.map { toSettings(it ?: emptyPreferences()) }
        .stateIn(scope, SharingStarted.Eagerly, Settings())

    /** Source -> stored folder reference ("treeUri" or "treeUri\ndocId"). */
    val folders: StateFlow<Map<Source, String>> = dev.map { p ->
        Source.entries.mapNotNull { s -> (p ?: emptyPreferences())[K.folder(s)]?.let { s to it } }.toMap()
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** Current settings, read straight from the in-memory copy (never stale after [update]). */
    val current: Settings get() = toSettings(s())

    fun update(block: (Settings) -> Settings) {
        val n = block(current)
        editSettings { p ->
            p[K.onboarded] = n.onboarded
            p[K.theme] = n.theme.name
            p[K.dynamic] = n.dynamicColor
            p[K.autoSave] = n.autoSave
            p[K.alerts] = n.alerts
            p[K.appLock] = n.appLock
            p[K.sortNewest] = n.sortNewest
            if (n.sourceFilter == null) p.remove(K.source) else p[K.source] = n.sourceFilter.name
            p[K.newSavesVisible] = n.newSavesVisible
            p[K.pureBlack] = n.pureBlack
            p[K.keepDays] = n.keepDays
        }
    }

    private fun editSettings(change: (MutablePreferences) -> Unit) {
        val m = s().toMutablePreferences().also(change)
        sp.value = m
        scope.launch { writeLock.withLock { ctx.settingsStore.edit { it.clear(); it.plusAssign(m) } } }
    }

    private fun editDevice(change: (MutablePreferences) -> Unit) {
        val m = d().toMutablePreferences().also(change)
        dev.value = m
        scope.launch { writeLock.withLock { ctx.deviceStateStore.edit { it.clear(); it.plusAssign(m) } } }
    }

    fun setFolder(source: Source, ref: String?) = editDevice { if (ref == null) it.remove(K.folder(source)) else it[K.folder(source)] = ref }

    /** Test hook: when set, statuses are read from <dir>/<SOURCE> folders instead of WhatsApp. */
    var testDir: String?
        get() = d()[K.testDir]
        set(v) = editDevice { if (v == null) it.remove(K.testDir) else it[K.testDir] = v }

    /** Test helper: forget everything (settings, folders, flags). */
    fun resetAll() {
        editSettings { it.clear() }
        editDevice { it.clear() }
    }

    private fun flag(key: Preferences.Key<Boolean>) = d()[key] ?: false
    private fun setFlag(key: Preferences.Key<Boolean>, v: Boolean) = editDevice { it[key] = v }

    var notifAsked: Boolean
        get() = flag(K.notifAsked)
        set(v) = setFlag(K.notifAsked, v)
    var storageAsked: Boolean
        get() = flag(K.storageAsked)
        set(v) = setFlag(K.storageAsked, v)
    var privateInfoShown: Boolean
        get() = flag(K.privateInfo)
        set(v) = setFlag(K.privateInfo, v)
    var hintSelectShown: Boolean
        get() = flag(K.hintSelect)
        set(v) = setFlag(K.hintSelect, v)
    /** The one-time "bring over your Saveo saves" step was finished or skipped. */
    var importDone: Boolean
        get() = flag(K.importDone)
        set(v) = setFlag(K.importDone, v)
}
