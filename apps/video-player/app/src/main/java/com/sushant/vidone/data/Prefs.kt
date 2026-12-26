package com.sushant.vidone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class PlayerLayout { CLEAN, EVERYTHING }
enum class Decoder { AUTO, HW, SW }
enum class SortBy { NAME, DATE, SIZE, LENGTH, LAST_PLAYED }

/** How one list is sorted. The default everywhere is by name, A at the top and Z at the bottom, 1 before 2 before 10. */
@Serializable
data class SortPick(val by: SortBy = SortBy.NAME, val asc: Boolean = true)
enum class SubSize { SMALL, MEDIUM, LARGE, XLARGE }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    // player
    val playerLayout: PlayerLayout = PlayerLayout.CLEAN,
    val gestureBrightness: Boolean = true,
    val gestureVolume: Boolean = true,
    val gestureSeek: Boolean = true,
    val gestureDoubleTap: Boolean = true,
    val gesturePinch: Boolean = true,
    val gestureHold2x: Boolean = true,
    val doubleTapSec: Int = 10,
    val defaultSpeed: Float = 1f,
    val pipOnLeave: Boolean = true,
    val backgroundPlay: Boolean = false,
    val autoNext: Boolean = true,
    val resume: Boolean = true,
    val decoder: Decoder = Decoder.AUTO,
    // subtitles
    val subSize: SubSize = SubSize.MEDIUM,
    val subColor: Int = 0xFFFFFFFF.toInt(),
    val subBackground: Boolean = true,
    val subBottomPad: Int = 24,
    // audio
    val eqEnabled: Boolean = false,
    val eqPreset: Int = -1, // -1 = custom
    val eqBands: List<Int> = emptyList(), // millibels per band
    val bassBoost: Int = 0, // 0..1000
    val boostMax: Int = 200, // 100..200 %
    // library
    val sortBy: SortBy = SortBy.NAME, // the home screen: folders and All videos
    val sortAsc: Boolean = true,
    /** Folders (by path, USB folders too) sorted another way than A to Z; each keeps its own. */
    val folderSorts: Map<String, SortPick> = emptyMap(),
    /** False in settings saved before 1.4.0, when "newest first" was the default for everything. */
    val sortByNameDefault: Boolean = false,
    val libraryGrid: Boolean = false,
    val folderGrid: Boolean = false,
    val showHiddenFolders: Boolean = false,
    val respectNomedia: Boolean = true, // folders with a .nomedia file stay out of the library
    val newTagDays: Int = 7, // "NEW" badge on unplayed videos added in the last N days (0 = off)
    // playback polish
    val pauseOnUnplug: Boolean = true, // pause when wired or Bluetooth headphones disconnect
    val fadeIn: Boolean = true, // short volume rise on start and after a seek
    val setupDone: Boolean = false,
    /** The floating play button on the home screen and in folders. */
    val floatingPlay: Boolean = true,
)

/** The home screen's own sort. */
val Settings.homeSort: SortPick get() = SortPick(sortBy, sortAsc)

/** The sort of one folder: its own pick, else A to Z. The home screen's sort never reaches into folders. */
fun Settings.sortOf(folder: String): SortPick = folderSorts[folder] ?: SortPick()

fun Settings.withFolderSort(folder: String, pick: SortPick): Settings =
    copy(folderSorts = if (pick == SortPick()) folderSorts - folder else folderSorts + (folder to pick))

/** Settings from before 1.4.0: the old default (newest first) becomes A to Z once; any other choice stays. */
fun Settings.upgraded(): Settings = if (sortByNameDefault) {
    this
} else if (sortBy == SortBy.DATE && !sortAsc) {
    copy(sortBy = SortBy.NAME, sortAsc = true, sortByNameDefault = true)
} else {
    copy(sortByNameDefault = true)
}

/** One DataStore per file, created once (two instances for the same file throw). */
val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Flags and secrets that must not travel with backups (PIN hash, "already asked" flags); excluded in backup rules. */
val Context.deviceStateStore: DataStore<Preferences> by preferencesDataStore(name = "device_state")

/** The audio and subtitle track picked for each video ("audio|<key>", "text|<key>"); restored when it plays again. */
val Context.trackMemoryStore: DataStore<Preferences> by preferencesDataStore(name = "track_memory")

/**
 * App settings as one immutable object, stored as JSON in Preferences DataStore. [now] is an in-memory copy so
 * the player can read it synchronously; [update] changes it instantly and writes in the background (no Save button).
 * [loaded] turns true after the first read: the splash screen waits for it, so the theme is right on the first frame.
 */
class Prefs(private val context: Context, private val scope: CoroutineScope) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val key = stringPreferencesKey("json")
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    val now: Settings get() = _settings.value

    init {
        scope.launch(Dispatchers.IO) {
            val p = context.settingsStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }.first()
            p[key]?.let { raw -> runCatching { json.decodeFromString(Settings.serializer(), raw) }.getOrNull() }.let { _settings.value = (it ?: _settings.value).upgraded() }
            com.sushant.vidone.StartTrace.mark("prefs_loaded")
            _loaded.value = true
        }
    }

    fun update(f: (Settings) -> Settings) {
        val n = f(_settings.value)
        _settings.value = n
        scope.launch(Dispatchers.IO) { context.settingsStore.edit { it[key] = json.encodeToString(Settings.serializer(), n) } }
    }

    /** Suspending write for tests and the setup guide, so the value is on disk before the next step. */
    suspend fun set(f: (Settings) -> Settings) {
        _loaded.first { it } // never let the first disk read overwrite this change
        val n = f(_settings.value)
        _settings.value = n
        context.settingsStore.edit { it[key] = json.encodeToString(Settings.serializer(), n) }
    }
}

/** Device-only flags (excluded from backup). Cached in memory so screens can read them without a disk read. */
class LocalFlags(private val context: Context, private val scope: CoroutineScope) {
    private val notif = booleanPreferencesKey("askedNotif")
    private val hold = booleanPreferencesKey("holdHint")
    private val cache = MutableStateFlow(emptyPreferences())

    init {
        scope.launch(Dispatchers.IO) {
            cache.value = context.deviceStateStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }.first()
        }
    }

    private fun set(k: Preferences.Key<Boolean>, v: Boolean) {
        cache.value = cache.value.toMutablePreferences().apply { this[k] = v }
        scope.launch(Dispatchers.IO) { context.deviceStateStore.edit { it[k] = v } }
    }

    var askedNotifications: Boolean
        get() = cache.value[notif] ?: false
        set(v) = set(notif, v)
    var holdHintShown: Boolean
        get() = cache.value[hold] ?: false
        set(v) = set(hold, v)
}
