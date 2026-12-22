package com.sushant.saveone.data

import android.content.Context
import android.os.Build
import com.sushant.saveone.BuildConfig
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CrashEntry(val file: File, val time: Long, val title: String, val text: String)

private val Context.usageStore by preferencesDataStore(name = "usage")

/**
 * Crash log + usage counters for the hidden Diagnostics screen. No personal content (file names, pictures)
 * is ever written: only counts, app version, device and stack traces.
 */
class Diagnostics(private val ctx: Context, private val scope: CoroutineScope) {
    private val dir by lazy { File(ctx.filesDir, "crashes").apply { mkdirs() } }
    private val _usage = MutableStateFlow<Map<String, Long>>(emptyMap())

    init {
        scope.launch {
            val p = ctx.usageStore.data.first()
            _usage.value = p.asMap().mapNotNull { (k, v) -> (v as? Long)?.let { k.name to it } }.toMap() + _usage.value
        }
    }
    val usage: StateFlow<Map<String, Long>> = _usage.asStateFlow()

    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val now = System.currentTimeMillis()
                val body = buildString {
                    appendLine("Time: ${fmt(now)}")
                    appendLine("App: SaveOne ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    appendLine("Thread: ${t.name}")
                    appendLine()
                    append(e.stackTraceToString())
                }
                File(dir, "crash_$now.txt").writeText(body)
                // keep the newest 30
                dir.listFiles()?.sortedByDescending { it.name }?.drop(30)?.forEach { it.delete() }
            }
            previous?.uncaughtException(t, e)
        }
    }

    fun crashes(): List<CrashEntry> = (dir.listFiles() ?: emptyArray()).sortedByDescending { it.name }.map { f ->
        val text = runCatching { f.readText() }.getOrDefault("")
        val time = f.name.removePrefix("crash_").removeSuffix(".txt").toLongOrNull() ?: f.lastModified()
        val firstApp = text.lines().firstOrNull { it.trim().startsWith("at com.sushant") }?.trim()?.removePrefix("at ")
        val ex = text.lines().firstOrNull { it.contains("Exception") || it.contains("Error") }?.substringBefore(':')?.substringAfterLast('.')
        CrashEntry(f, time, listOfNotNull(ex, firstApp?.substringBefore('(')?.substringAfterLast('.', "")).joinToString(" · ").ifBlank { "Crash" }, text)
    }

    fun clearCrashes() { dir.listFiles()?.forEach { it.delete() } }

    /** One text file with every crash, for sharing. */
    fun exportFile(): File {
        val out = File(ctx.cacheDir, "logs").apply { mkdirs() }
        val f = File(out, "saveone-log.txt")
        f.writeText(buildString {
            appendLine("SaveOne ${BuildConfig.VERSION_NAME} diagnostics · ${fmt(System.currentTimeMillis())}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
            appendLine("Usage: " + _usage.value.entries.joinToString { "${it.key}=${it.value}" })
            appendLine()
            crashes().forEach { appendLine("==== ${fmt(it.time)}"); appendLine(it.text); appendLine() }
            if (crashes().isEmpty()) appendLine("No crashes recorded.")
        })
        return f
    }

    fun count(key: String, by: Long = 1) {
        _usage.value = _usage.value + (key to ((_usage.value[key] ?: 0L) + by))
        scope.launch { ctx.usageStore.edit { p -> val k = longPreferencesKey(key); p[k] = (p[k] ?: 0L) + by } }
    }

    companion object {
        const val SAVED = "saved"
        const val SHARED = "shared"
        const val REPOSTED = "reposted"
        const val OPENS = "app_opens"
        const val VIEWED = "viewed"
        fun fmt(t: Long): String = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.ENGLISH).format(Date(t))
    }
}
