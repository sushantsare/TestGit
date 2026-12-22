package com.sushant.gymone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
data class Settings(
    val setupDone: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val goalKg: Double = 75.0,
    val restHeavy: Int = 150,
    val restSmall: Int = 75,
    val restAlert: Boolean = true,
    val keepScreenOn: Boolean = true,
    val reminderOn: Boolean = false,
    /** minutes after midnight */
    val reminderAt: Int = 300,
    /** epoch day of setup; 0 = not set up yet */
    val firstDay: Long = 0,
    /** two sets per exercise before this date */
    val easeUntil: Long = 0,
    /** Monday of the last week he confirmed on the new-week card */
    val weekAck: Long = 0,
    /** exercises he chose to keep although they are stuck, with the Monday it was asked: "id@monday" */
    val stuckKept: List<String> = emptyList(),
)

/** Backup choices belong to this phone (a file permission can't move to another one). */
data class DeviceState(
    val driveUri: String = "", val driveOn: Boolean = false, val phoneCopy: Boolean = false,
    val lastBackup: Long = 0, val lastDrive: Long = 0, val driveFailed: Boolean = false, val phoneUri: String = "",
)

/** The workout in progress; saved on every change so it continues exactly where it stopped. */
@Serializable
data class Active(
    val workoutId: Long,
    /** 0 = warm-up, 1..n = exercises, n + 1 = cardio */
    val page: Int = 0,
    val warmDoneMs: Long = 0, val warmSince: Long = 0, val warmOver: Boolean = false,
    val restEnds: Long = 0, val restTotal: Int = 0, val restItem: Long = 0,
    val cardioDoneMs: Long = 0, val cardioSince: Long = 0,
    val lastTouch: Long = 0,
) {
    fun warmMs(now: Long) = warmDoneMs + if (warmSince > 0) now - warmSince else 0
    fun cardioMs(now: Long) = cardioDoneMs + if (cardioSince > 0) now - cardioSince else 0
}

/** One DataStore per file, created once (two instances for the same file throw). */
val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Flags that must not travel with Android backups; excluded in the backup rules. */
val Context.deviceStateStore: DataStore<Preferences> by preferencesDataStore(name = "device_state")

class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private object Keys {
        val setupDone = booleanPreferencesKey("setupDone")
        val theme = stringPreferencesKey("theme")
        val pureBlack = booleanPreferencesKey("pureBlack")
        val goalKg = doublePreferencesKey("goalKg")
        val restHeavy = intPreferencesKey("restHeavy")
        val restSmall = intPreferencesKey("restSmall")
        val restAlert = booleanPreferencesKey("restAlert")
        val keepScreenOn = booleanPreferencesKey("keepScreenOn")
        val reminderOn = booleanPreferencesKey("reminderOn")
        val reminderAt = intPreferencesKey("reminderAt")
        val firstDay = longPreferencesKey("firstDay")
        val easeUntil = longPreferencesKey("easeUntil")
        val weekAck = longPreferencesKey("weekAck")
        val stuckKept = stringPreferencesKey("stuckKept")
        val active = stringPreferencesKey("active")
        val driveUri = stringPreferencesKey("driveUri")
        val driveOn = booleanPreferencesKey("driveOn")
        val driveFailed = booleanPreferencesKey("driveFailed")
        val phoneCopy = booleanPreferencesKey("phoneCopy")
        val phoneUri = stringPreferencesKey("phoneUri")
        val lastBackup = longPreferencesKey("lastBackup")
        val lastDrive = longPreferencesKey("lastDrive")
    }

    private fun DataStore<Preferences>.safe(): Flow<Preferences> = data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    val flow: Flow<Settings> = context.settingsStore.safe().map { p ->
        val d = Settings()
        Settings(
            setupDone = p[Keys.setupDone] ?: d.setupDone,
            theme = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.theme,
            pureBlack = p[Keys.pureBlack] ?: d.pureBlack,
            goalKg = p[Keys.goalKg] ?: d.goalKg,
            restHeavy = p[Keys.restHeavy] ?: d.restHeavy,
            restSmall = p[Keys.restSmall] ?: d.restSmall,
            restAlert = p[Keys.restAlert] ?: d.restAlert,
            keepScreenOn = p[Keys.keepScreenOn] ?: d.keepScreenOn,
            reminderOn = p[Keys.reminderOn] ?: d.reminderOn,
            reminderAt = p[Keys.reminderAt] ?: d.reminderAt,
            firstDay = p[Keys.firstDay] ?: d.firstDay,
            easeUntil = p[Keys.easeUntil] ?: d.easeUntil,
            weekAck = p[Keys.weekAck] ?: d.weekAck,
            stuckKept = p[Keys.stuckKept]?.split(',')?.filter { it.isNotBlank() } ?: d.stuckKept,
        )
    }

    val state: StateFlow<Settings?> = flow.stateIn(scope, SharingStarted.Eagerly, null)

    val device: Flow<DeviceState> = context.deviceStateStore.safe().map { p ->
        DeviceState(
            driveUri = p[Keys.driveUri].orEmpty(), driveOn = p[Keys.driveOn] ?: false, phoneCopy = p[Keys.phoneCopy] ?: false,
            lastBackup = p[Keys.lastBackup] ?: 0, lastDrive = p[Keys.lastDrive] ?: 0, driveFailed = p[Keys.driveFailed] ?: false,
            phoneUri = p[Keys.phoneUri].orEmpty(),
        )
    }

    val active: Flow<Active?> = context.deviceStateStore.safe().map { p -> decode(p[Keys.active]) }

    private fun decode(s: String?): Active? = s?.takeIf { it.isNotBlank() }?.let { runCatching { Json.decodeFromString<Active>(it) }.getOrNull() }

    suspend fun now(): Settings = flow.first()

    suspend fun update(change: (Settings) -> Settings) {
        val s = change(now())
        context.settingsStore.edit { p ->
            p[Keys.setupDone] = s.setupDone
            p[Keys.theme] = s.theme.name
            p[Keys.pureBlack] = s.pureBlack
            p[Keys.goalKg] = s.goalKg
            p[Keys.restHeavy] = s.restHeavy
            p[Keys.restSmall] = s.restSmall
            p[Keys.restAlert] = s.restAlert
            p[Keys.keepScreenOn] = s.keepScreenOn
            p[Keys.reminderOn] = s.reminderOn
            p[Keys.reminderAt] = s.reminderAt
            p[Keys.firstDay] = s.firstDay
            p[Keys.easeUntil] = s.easeUntil
            p[Keys.weekAck] = s.weekAck
            p[Keys.stuckKept] = s.stuckKept.joinToString(",")
        }
    }

    suspend fun updateDevice(change: (DeviceState) -> DeviceState) {
        val s = change(device.first())
        context.deviceStateStore.edit { p ->
            p[Keys.driveUri] = s.driveUri
            p[Keys.driveOn] = s.driveOn
            p[Keys.driveFailed] = s.driveFailed
            p[Keys.phoneCopy] = s.phoneCopy
            p[Keys.phoneUri] = s.phoneUri
            p[Keys.lastBackup] = s.lastBackup
            p[Keys.lastDrive] = s.lastDrive
        }
    }

    suspend fun setActive(a: Active?) {
        context.deviceStateStore.edit { it[Keys.active] = if (a == null) "" else Json.encodeToString(Active.serializer(), a) }
    }

    /** Atomic change, so a tick of the timer and a tap can never overwrite each other. */
    suspend fun changeActive(change: (Active) -> Active?) {
        context.deviceStateStore.edit { p ->
            val a = decode(p[Keys.active]) ?: return@edit
            val next = change(a)
            p[Keys.active] = if (next == null) "" else Json.encodeToString(Active.serializer(), next)
        }
    }
}
