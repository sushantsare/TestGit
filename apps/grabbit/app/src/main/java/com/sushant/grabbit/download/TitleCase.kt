package com.sushant.grabbit.download

import android.content.Context
import java.io.File

/**
 * Names in Title Case: the first letter of every word capital, the rest small ("AYE MERE HUMSAFAR" and
 * "aye mere humsafar" both become "Aye Mere Humsafar").
 *  - Words always written in capitals (DJ, MTV, AR, 4K, II…) stay that way.
 *  - In a title typed in mixed case, words the uploader wrote fully in capitals (AR, KK) are kept too; in an
 *    all-capitals title they aren't (the capitals mean nothing there).
 *  - Scripts without capitals (Hindi) are left alone. A name typed with the pencil is never changed.
 * The same rules run inside the download engine for the song tags (assets/titlecase_plugin.py).
 */
object TitleCase {
    val KEEP: Map<String, String> = listOf(
        "DJ", "MC", "MTV", "AR", "BTS", "EXO", "USA", "UK", "UAE", "EDM", "LoFi", "HD", "HDR", "UHD", "FHD", "4K", "8K",
        "3D", "VR", "TV", "OST", "BGM", "EP", "LP", "NCS", "KK", "MJ", "RD", "SPB", "ABBA", "AC/DC", "NYC", "BBC", "HBO",
        "WWE", "IPL", "ICC", "ISRO", "UPSC", "BPSC", "STET", "TRE", "CTET", "NEET", "JEE", "SSC", "MCQ", "PDF", "VEVO",
        "II", "III", "IV", "VI", "VII", "VIII", "IX", "XI", "XII", "XIII", "XIV", "XV", "XX",
    ).associateBy { it.uppercase() }

    private val TOKEN = Regex("""[^\s\-/()\[\]{}|,.:;!?"“”«»_+&*#@~]+|.""", RegexOption.DOT_MATCHES_ALL)
    private fun Char.cased() = lowercaseChar() != uppercaseChar()

    fun apply(text: String): String {
        if (text.isBlank()) return text
        val letters = text.filter { it.cased() }
        if (letters.isEmpty()) return text
        val mixed = letters.any { it.isUpperCase() } && letters.any { it.isLowerCase() }
        return TOKEN.findAll(text).joinToString("") { m ->
            val tok = m.value
            val cased = tok.filter { it.cased() }
            when {
                cased.isEmpty() -> tok
                KEEP[tok.uppercase()] != null -> KEEP.getValue(tok.uppercase())
                mixed && cased.length >= 2 && cased.all { it.isUpperCase() } -> tok
                else -> {
                    var first = true
                    tok.map { c -> if (c.cased()) (if (first) c.uppercaseChar() else c.lowercaseChar()).also { first = false } else c }
                        .joinToString("")
                }
            }
        }
    }

    /** The engine plugin folder (written from the app's copy when missing or changed), or null if it can't be. */
    fun pluginDir(ctx: Context): String? = runCatching {
        val root = File(ctx.noBackupFilesDir, "ytdlp-plugins")
        val f = File(root, "grabbit/yt_dlp_plugins/postprocessor/grabbit_titlecase.py")
        val code = ctx.assets.open("titlecase_plugin.py").bufferedReader().use { it.readText() }
        if (!f.isFile || f.readText() != code) { f.parentFile?.mkdirs(); f.writeText(code) }
        root.absolutePath
    }.getOrNull()
}
