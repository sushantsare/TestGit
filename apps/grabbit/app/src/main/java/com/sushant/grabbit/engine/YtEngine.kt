package com.sushant.grabbit.engine

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

/**
 * What every YouTube request to the engine gets on top of the usual options:
 *  - a JavaScript runtime (QuickJS-ng, shipped in the app) so yt-dlp can solve YouTube's signature and "n"
 *    challenges and see every format, instead of only the few that need no solving;
 *  - for YouTube Music links, YouTube Music's own web client first (with the login when one is sent);
 *  - optionally, PO tokens made on the phone ([YtPot]), used only as a second attempt.
 */
object YtEngine {
    /** The QuickJS-ng program inside the app (packaged as a native library so Android lets it run). */
    fun qjs(ctx: Context): File? =
        File(ctx.applicationInfo.nativeLibraryDir, "libqjs.so").takeIf { it.isFile && it.canExecute() }

    /** True for YouTube Music links. */
    fun isMusic(url: String) = Regex("""^https?://music\.youtube\.com/""", RegexOption.IGNORE_CASE).containsMatchIn(url)

    /** The options to add (pure, unit-tested). [qjsPath] null = no runtime available. */
    fun args(url: String, qjsPath: String?, pot: YtPot.Tokens? = null, clientsOverride: String? = null): List<Pair<String, String?>> {
        val out = mutableListOf<Pair<String, String?>>()
        if (qjsPath != null) out += "--js-runtimes" to "quickjs:$qjsPath"
        val ex = mutableListOf<String>()
        val clients = when {
            clientsOverride != null -> clientsOverride
            pot != null && isMusic(url) -> "web_music,web,default"
            pot != null -> "web,default"
            isMusic(url) -> "web_music,default"
            else -> null
        }
        if (clients != null) ex += "player_client=$clients"
        if (pot != null) {
            // Tokens made for this visitor id: the engine must use the same id and skip the web page
            ex += "visitor_data=${pot.visitorData}"
            ex += "player_skip=webpage,configs"
            val t = mutableListOf("web.gvs+${pot.gvs}", "web_music.gvs+${pot.gvs}")
            pot.player?.let { t += listOf("web.player+$it", "web_music.player+$it") }
            ex += "po_token=" + t.joinToString(",")
        }
        if (ex.isNotEmpty()) out += "--extractor-args" to "youtube:" + ex.joinToString(";")
        return out
    }

    fun apply(ctx: Context, req: YoutubeDLRequest, url: String, pot: YtPot.Tokens? = null, clients: String? = null) {
        args(url, qjs(ctx)?.absolutePath, pot, clients).forEach { (k, v) -> if (v == null) req.addOption(k) else req.addOption(k, v) }
    }

    /**
     * The quick Premium try: only the web players (YouTube Music's first for music links), which share one
     * challenge, instead of every player the engine would ask when logged in.
     */
    fun premiumClients(url: String) = if (isMusic(url)) "web_music,web" else "web,web_music"

    /** The video id in a YouTube link (watch?v=, youtu.be/, shorts/, music), or null. */
    fun videoId(url: String): String? =
        Regex("""(?:[?&]v=|youtu\.be/|/shorts/|/live/|/embed/)([A-Za-z0-9_-]{11})""").find(url)?.groupValues?.get(1)
}
