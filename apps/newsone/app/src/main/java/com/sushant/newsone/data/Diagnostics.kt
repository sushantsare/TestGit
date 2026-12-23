package com.sushant.newsone.data

import android.content.Context
import android.os.Build
import android.os.Process
import com.sushant.newsone.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Crash log and usage counters kept in the app's private storage, plus the "bug report" file Sushant can send
 * to Claude from the hidden Diagnostics screen. No personal content (notes, names, amounts) is ever logged.
 */
object Diagnostics {
    private const val MAX_LOG_BYTES = 200_000L
    private const val LOG_LINES = 200
    private fun crashFile(c: Context) = File(c.filesDir, "crash.log")
    private val io = Executors.newSingleThreadExecutor()

    fun install(context: Context) {
        val app = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                val f = crashFile(app)
                if (f.length() > MAX_LOG_BYTES) f.writeText("")
                f.appendText("=== ${stamp()} · v${BuildConfig.VERSION_NAME} · ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} · thread ${t.name}\n$sw\n")
            }
            prev?.uncaughtException(t, e)
        }
    }

    fun crashLog(context: Context): String = crashFile(context).takeIf { it.exists() }?.readText().orEmpty()
    fun crashCount(context: Context): Int = crashLog(context).lines().count { it.startsWith("=== ") }
    fun clear(context: Context) { crashFile(context).delete() }

    fun count(context: Context, key: String, n: Int = 1) = io.execute {
        val f = File(context.applicationContext.filesDir, "counters.txt")
        val map = read(f).toMutableMap()
        map[key] = (map[key] ?: 0L) + n
        f.writeText(map.entries.joinToString("\n") { "${it.key}=${it.value}" })
    }

    /** One line to logcat under the fixed tag "NewsOne" (e2e and the bug report read it). [context] kept for call symmetry. */
    @Suppress("UNUSED_PARAMETER")
    fun log(context: Context, msg: String) { android.util.Log.i(TAG, msg) }
    const val TAG = "NewsOne"

    fun counters(context: Context): Map<String, Long> = read(File(context.filesDir, "counters.txt"))

    private fun read(f: File): Map<String, Long> = if (!f.exists()) {
        emptyMap()
    } else {
        f.readLines().mapNotNull { l -> l.split('=').takeIf { it.size == 2 }?.let { it[0] to (it[1].toLongOrNull() ?: 0L) } }.toMap()
    }

    /** The app's own last log lines (an app may read its own logcat; no permission needed). */
    fun recentLog(lines: Int = LOG_LINES): String = runCatching {
        val p = ProcessBuilder("logcat", "-d", "-t", lines.toString(), "--pid=${Process.myPid()}").redirectErrorStream(true).start()
        p.inputStream.bufferedReader().use { it.readText() }
    }.getOrDefault("(log not available)")

    fun stamp(t: Long = System.currentTimeMillis()): String = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.ENGLISH).format(Date(t))
}

/** Everything Claude needs to reproduce a bug, in one small text file. Pure function so it is unit-tested. */
object BugReport {
    data class Facts(
        val app: String, val versionName: String, val versionCode: Int,
        val android: String, val api: Int, val device: String,
        val fontScale: Float, val widthDp: Int, val heightDp: Int,
        val theme: String, val pureBlack: Boolean,
        val counters: Map<String, Long>, val crashLog: String, val recentLog: String, val time: String,
    )

    fun build(f: Facts): String = buildString {
        appendLine("# Bug report · ${f.app}")
        appendLine("time: ${f.time}")
        appendLine("version: ${f.versionName} (${f.versionCode})")
        appendLine("android: ${f.android} (API ${f.api}) · device: ${f.device}")
        appendLine("screen: ${f.widthDp}x${f.heightDp} dp · fontScale: ${f.fontScale}")
        appendLine("theme: ${f.theme} · pureBlack: ${f.pureBlack}")
        appendLine()
        appendLine("## Counters")
        if (f.counters.isEmpty()) appendLine("(none)") else f.counters.toSortedMap().forEach { (k, v) -> appendLine("$k = $v") }
        appendLine()
        appendLine("## Last crash")
        val last = f.crashLog.split("=== ").lastOrNull { it.isNotBlank() }
        appendLine(if (last == null) "(no crash recorded)" else "=== " + last.trim())
        appendLine()
        appendLine("## Recent app log")
        appendLine(f.recentLog.trim().ifEmpty { "(empty)" })
    }
}
