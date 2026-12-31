package com.sushant.cueone.data

import android.content.Context
import android.view.KeyEvent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How the script looks and moves. Colours are 0xAARRGGBB. */
data class ScriptLook(
    val auto: Boolean = true,
    /** Reading pace in words a minute (Auto only). */
    val wpm: Int = 130,
    val size: Int = 28,
    val widthPercent: Int = 92,
    val spacing: Float = 1.4f,
    val text: Int = -0x1,
    val back: Int = -0x1000000,
) {
    companion object {
        val WPM = 60..260
        val SIZE = 18..48
        val WIDTH = 50..100
        const val SPACING_MIN = 1.1f
        const val SPACING_MAX = 2f
        const val WPM_STEP = 10
    }
}

data class CamSettings(
    val height: Int = 1080,
    val fps: Int = 30,
    val front: Boolean = true,
    /** 3:4 instead of 9:16 (4:3 instead of 16:9 when horizontal). */
    val wide: Boolean = false,
    val horizontal: Boolean = false,
    /** Camera first (top / left) instead of the script. Remembered separately for each position. */
    val swapV: Boolean = false,
    val swapH: Boolean = false,
    /** Part of the screen the script gets. */
    val split: Float = 0.5f,
    val grid: Boolean = false,
    val steady: Boolean = true,
    /** Empty = the plugged-in microphone if there is one, otherwise the phone's. */
    val mic: String = "",
)

data class Settings(
    val setupDone: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val look: ScriptLook = ScriptLook(),
    val cam: CamSettings = CamSettings(),
    val keys: Map<Int, KeyAction> = DEFAULT_KEYS,
) {
    companion object {
        val DEFAULT_KEYS = mapOf(KeyEvent.KEYCODE_VOLUME_UP to KeyAction.FASTER, KeyEvent.KEYCODE_VOLUME_DOWN to KeyAction.SLOWER)
    }
}

/** One DataStore per file, created once (two instances for the same file throw). */
val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Things about this phone only; excluded in the backup rules. */
val Context.deviceStateStore: DataStore<Preferences> by preferencesDataStore(name = "device_state")

/**
 * Settings live in Preferences DataStore. [state] is null until the first read finishes; the splash screen stays up
 * until then, so the theme is known before the first frame without a blocking read on the main thread.
 */
class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private object K {
        val setupDone = booleanPreferencesKey("setupDone")
        val theme = stringPreferencesKey("theme")
        val pureBlack = booleanPreferencesKey("pureBlack")
        val auto = booleanPreferencesKey("auto")
        val wpm = intPreferencesKey("wpm")
        val size = intPreferencesKey("textSize")
        val width = intPreferencesKey("textWidth")
        val spacing = floatPreferencesKey("lineSpacing")
        val text = intPreferencesKey("textColor")
        val back = intPreferencesKey("backColor")
        val height = intPreferencesKey("videoHeight")
        val fps = intPreferencesKey("fps")
        val front = booleanPreferencesKey("front")
        val wide = booleanPreferencesKey("wide")
        val horizontal = booleanPreferencesKey("horizontal")
        val swapV = booleanPreferencesKey("swapV")
        val swapH = booleanPreferencesKey("swapH")
        val split = floatPreferencesKey("split")
        val grid = booleanPreferencesKey("grid")
        val steady = booleanPreferencesKey("steady")
        val mic = stringPreferencesKey("mic")
        val keys = stringPreferencesKey("keys")
        val dndAsked = booleanPreferencesKey("dndAsked")
        val dndOn = booleanPreferencesKey("dndOn")
        val lastVideo = stringPreferencesKey("lastVideo")
    }

    val flow: Flow<Settings> = context.settingsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val l = ScriptLook()
            val c = CamSettings()
            Settings(
                setupDone = p[K.setupDone] ?: false,
                theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                pureBlack = p[K.pureBlack] ?: false,
                look = ScriptLook(
                    p[K.auto] ?: l.auto, p[K.wpm] ?: l.wpm, p[K.size] ?: l.size, p[K.width] ?: l.widthPercent,
                    p[K.spacing] ?: l.spacing, p[K.text] ?: l.text, p[K.back] ?: l.back,
                ),
                cam = CamSettings(
                    p[K.height] ?: c.height, p[K.fps] ?: c.fps, p[K.front] ?: c.front, p[K.wide] ?: c.wide, p[K.horizontal] ?: c.horizontal,
                    p[K.swapV] ?: c.swapV, p[K.swapH] ?: c.swapH, p[K.split] ?: c.split, p[K.grid] ?: c.grid, p[K.steady] ?: c.steady, p[K.mic] ?: c.mic,
                ),
                keys = p[K.keys]?.let(Logic::readKeys) ?: Settings.DEFAULT_KEYS,
            )
        }

    val state: StateFlow<Settings?> = flow.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun setSetupDone(done: Boolean) { context.settingsStore.edit { it[K.setupDone] = done } }
    suspend fun setTheme(mode: ThemeMode) { context.settingsStore.edit { it[K.theme] = mode.name } }
    suspend fun setPureBlack(on: Boolean) { context.settingsStore.edit { it[K.pureBlack] = on } }

    suspend fun setLook(l: ScriptLook) {
        context.settingsStore.edit {
            it[K.auto] = l.auto
            it[K.wpm] = l.wpm.coerceIn(ScriptLook.WPM)
            it[K.size] = l.size.coerceIn(ScriptLook.SIZE)
            it[K.width] = l.widthPercent.coerceIn(ScriptLook.WIDTH)
            it[K.spacing] = l.spacing.coerceIn(ScriptLook.SPACING_MIN, ScriptLook.SPACING_MAX)
            it[K.text] = l.text
            it[K.back] = l.back
        }
    }

    suspend fun setCam(c: CamSettings) {
        context.settingsStore.edit {
            it[K.height] = c.height
            it[K.fps] = c.fps
            it[K.front] = c.front
            it[K.wide] = c.wide
            it[K.horizontal] = c.horizontal
            it[K.swapV] = c.swapV
            it[K.swapH] = c.swapH
            it[K.split] = c.split
            it[K.grid] = c.grid
            it[K.steady] = c.steady
            it[K.mic] = c.mic
        }
    }

    suspend fun setKeys(m: Map<Int, KeyAction>) { context.settingsStore.edit { it[K.keys] = Logic.writeKeys(m) } }

    suspend fun dndAsked(): Boolean = context.deviceStateStore.data.first()[K.dndAsked] ?: false
    suspend fun setDndAsked(v: Boolean) { context.deviceStateStore.edit { it[K.dndAsked] = v } }
    suspend fun dndOn(): Boolean = context.deviceStateStore.data.first()[K.dndOn] ?: false
    suspend fun setDndOn(v: Boolean) { context.deviceStateStore.edit { it[K.dndOn] = v } }
    suspend fun lastVideo(): String = context.deviceStateStore.data.first()[K.lastVideo].orEmpty()
    suspend fun setLastVideo(v: String) { context.deviceStateStore.edit { it[K.lastVideo] = v } }
}
