package com.sushant.grabbit.engine

import android.content.Context
import android.os.SystemClock
import com.sushant.grabbit.data.Cookies
import com.sushant.grabbit.data.Prefs
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * "Check formats": asks YouTube for one link's formats in each way Grabbit can (before 3.8, with the
 * JavaScript runtime, with the login, with a PO token) and writes what came back into one shareable report.
 */
object FormatCheck {
    data class Way(val name: String, val ms: Long, val output: String, val error: String?)

    suspend fun run(ctx: Context, url: String, step: (String) -> Unit = {}): String = withContext(Dispatchers.IO) {
        Engine.awaitReady()
        val qjs = YtEngine.qjs(ctx)
        val loggedIn = Cookies.youtubeLoggedIn()
        val ways = mutableListOf<Way>()

        step("Without the JavaScript runtime…")
        ways += ask("A · Before 3.8: no JavaScript runtime, logged out", url) { }
        step("With the JavaScript runtime…")
        ways += ask("B · JavaScript runtime, logged out", url) { Cookies.apply(ctx, it, url, false) }
        if (loggedIn) {
            step("With your YouTube login…")
            ways += ask("C · JavaScript runtime + your YouTube login", url) { Cookies.apply(ctx, it, url, true) }
        }
        step("Making a PO token…")
        val pot = YtPot.tokens(ctx, YtEngine.videoId(url))
        if (pot != null) {
            step("With the PO token…")
            ways += ask("D · JavaScript runtime + PO token, logged out", url) { Cookies.apply(ctx, it, url, false, pot) }
        }

        buildString {
            val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
            append("Grabbit $ver · Android ${android.os.Build.VERSION.RELEASE} · ${android.os.Build.SUPPORTED_ABIS.firstOrNull()}\n")
            append("Engine (yt-dlp) ${Engine.version.value.orEmpty()}\n")
            append("JavaScript runtime: ${qjs?.let { runtimeVersion(it.absolutePath) } ?: "missing"}\n")
            append("YouTube login: ${if (loggedIn) "yes" else "no"} · Premium audio setting: ${if (Prefs.premiumAudio) "on" else "off"}\n")
            append("PO token: ${YtPot.lastDiag}\n")
            append("Link: $url\n")
            ways.forEach { w -> append("\n").append(summary(w)) }
        }
    }

    private fun ask(name: String, url: String, setup: (YoutubeDLRequest) -> Unit): Way {
        val t0 = SystemClock.elapsedRealtime()
        val req = YoutubeDLRequest(url).apply { addOption("-F") }
        return runCatching {
            setup(req)
            val r = YoutubeDL.getInstance().execute(req, processId = "fcheck", callback = null)
            Way(name, SystemClock.elapsedRealtime() - t0, r.out + "\n" + r.err, null)
        }.getOrElse { Way(name, SystemClock.elapsedRealtime() - t0, "", it.message ?: it.toString()) }
    }

    /** The parts of one way's output that matter: audio formats, how many formats in all, warnings, errors (pure). */
    fun summary(w: Way): String = buildString {
        append("=== ${w.name} (${w.ms / 1000.0} s)\n")
        val lines = (w.output + "\n" + w.error.orEmpty()).lines()
        val table = lines.filter { Regex("""^[0-9]{2,3}(-drc|-\d+)?\s""").containsMatchIn(it) || Regex("""^\S+\s+(m4a|webm|mp4|mp3|3gp)\s""").containsMatchIn(it) }
        val audio = table.filter { "audio only" in it }
        append("Formats: ${table.size} in all, ${audio.size} audio only\n")
        val best = audio.mapNotNull { l -> Regex("""(\d+)k\b""").findAll(l).map { it.groupValues[1].toInt() }.maxOrNull()?.let { it to l } }.maxByOrNull { it.first }
        best?.let { append("Best audio: ${it.second.substringBefore(' ')} · about ${it.first} kbps\n") }
        if (audio.isNotEmpty()) { append("Audio:\n"); audio.forEach { append("  ").append(it.trim().replace(Regex("\\s{2,}"), " ")).append("\n") } }
        lines.filter { it.startsWith("WARNING:") }.distinct().take(12).forEach { append(it.trim()).append("\n") }
        lines.filter { it.startsWith("ERROR:") }.distinct().take(4).forEach { append(it.trim()).append("\n") }
        if (table.isEmpty() && w.error != null) append("Failed: ${w.error.lines().lastOrNull { it.isNotBlank() }?.take(300)}\n")
    }

    /** "QuickJS-ng version 0.18.0" from the program itself (proves it runs on this phone). */
    fun runtimeVersion(path: String): String = runCatching {
        val p = ProcessBuilder(path, "--help").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor(10, TimeUnit.SECONDS)
        out.lineSequence().firstOrNull { it.contains("QuickJS") }?.trim() ?: "present but gave no version"
    }.getOrElse { "can't run: ${it.message}" }
}
