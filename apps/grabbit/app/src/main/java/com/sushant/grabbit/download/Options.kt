package com.sushant.grabbit.download

/**
 * Per-download choices made on the result card / share sheet. Stored with the job (input data + a tag)
 * so Retry keeps them.
 */
data class DlOpts(
    /** Subtitle language code ("" = none), e.g. "en", "hi". */
    val subLang: String = "",
    /** True when the chosen subtitles are auto-generated / auto-translated. */
    val subAuto: Boolean = false,
    /** "embed" (inside the video), "file" (separate .srt), "both". */
    val subMode: String = "embed",
    /** Trim range in seconds; -1 = not trimmed. */
    val trimStart: Long = -1,
    val trimEnd: Long = -1,
    /** One file per chapter. */
    val splitChapters: Boolean = false,
    /** Audio downloads: "mp3", "m4a", "opus" or "best" (original, no conversion). */
    val audioFormat: String = "best",
    /** File name chosen by the user ("" = use the title). */
    val name: String = "",
    /** Folder to save into (tree uri); "" = Default. */
    val folder: String = "",
    /** Video format for this download only; -1 = the Settings choice. */
    val videoFormat: Int = -1,
    /** Playlist download: run key (one card in Downloads), playlist id, title, video number and id, subfolder. */
    val grp: String = "",
    val plId: String = "",
    val gt: String = "",
    val gi: Int = 0,
    val vid: String = "",
    val sub: String = "",
) {
    val trimmed get() = trimStart >= 0 && trimEnd > trimStart
    val keepSubFiles get() = subLang.isNotEmpty() && subMode != "embed"

    fun encode(): String = listOf(
        "sl=$subLang", "sa=${if (subAuto) 1 else 0}", "sm=$subMode", "ts=$trimStart", "te=$trimEnd",
        "ch=${if (splitChapters) 1 else 0}", "af=$audioFormat",
        "nm=${java.net.URLEncoder.encode(name, "UTF-8")}",
        "fd=${java.net.URLEncoder.encode(folder, "UTF-8")}",
        "vf=$videoFormat",
        "gr=$grp", "gi=$gi",
        "pl=${java.net.URLEncoder.encode(plId, "UTF-8")}",
        "gt=${java.net.URLEncoder.encode(gt, "UTF-8")}",
        "vi=${java.net.URLEncoder.encode(vid, "UTF-8")}",
        "sb=${java.net.URLEncoder.encode(sub, "UTF-8")}",
    ).joinToString(";")

    companion object {
        fun decode(s: String?): DlOpts {
            if (s.isNullOrBlank()) return DlOpts()
            val m = s.split(';').mapNotNull { p -> p.indexOf('=').takeIf { it > 0 }?.let { p.substring(0, it) to p.substring(it + 1) } }.toMap()
            return DlOpts(
                subLang = m["sl"].orEmpty(),
                subAuto = m["sa"] == "1",
                subMode = m["sm"]?.takeIf { it in setOf("embed", "file", "both") } ?: "embed",
                trimStart = m["ts"]?.toLongOrNull() ?: -1,
                trimEnd = m["te"]?.toLongOrNull() ?: -1,
                splitChapters = m["ch"] == "1",
                audioFormat = m["af"]?.takeIf { it in AUDIO_FORMATS } ?: "best",
                name = m["nm"]?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }.orEmpty(),
                folder = m["fd"]?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }.orEmpty(),
                videoFormat = m["vf"]?.toIntOrNull() ?: -1,
                grp = m["gr"].orEmpty(),
                gi = m["gi"]?.toIntOrNull() ?: 0,
                plId = m["pl"]?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }.orEmpty(),
                gt = m["gt"]?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }.orEmpty(),
                vid = m["vi"]?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }.orEmpty(),
                sub = m["sb"]?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull() }.orEmpty(),
            )
        }

        val AUDIO_FORMATS = listOf("mp3", "m4a", "opus", "best")
    }
}

/** Settings that apply to every download (read from Prefs by the worker). */
data class GlobalOpts(
    /** 0 = most compatible (H.264/AAC in MP4), 1 = highest quality (VP9/AV1 allowed). */
    val videoFormat: Int = 0,
    val faster: Boolean = true,
    val embedThumb: Boolean = true,
    /** SponsorBlock categories to remove from YouTube videos (empty = off). */
    val sponsorCats: Set<String> = emptySet(),
    /** Use aria2c (many connections per file) for whole-file downloads. */
    val multiConn: Boolean = false,
    /** YouTube playlist songs: fewer connections each, so YouTube doesn't push back on a long run. */
    val gentle: Boolean = false,
)

/** Builds the yt-dlp options for one download. Pure, so it is unit-tested. */
object DownloadArgs {
    /**
     * Crops the cover picture to its centre square (max 640 px) while it is converted. It's converted to PNG
     * so the crop runs for every source picture (a JPG source isn't converted to JPG again, so it wouldn't be cropped).
     */
    const val ALBUM_ART_CROP = "ThumbnailsConvertor+FFmpeg_o:-vf \"crop='if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)',scale='min(640,iw)':-1\""

    const val CHAPTER_PREFIX = "ch_"

    fun build(
        quality: String, playlist: Boolean, outDir: String, opts: DlOpts, g: GlobalOpts, isYouTube: Boolean,
        /** YouTube Premium: ask for the ~256 kbps streams first (Opus 774, AAC 141). */
        premiumAudio: Boolean = false,
        /** The quick Premium try: only the Premium streams, nothing else (a miss falls back to the full route). */
        premiumStrict: Boolean = false,
        /** Folder holding Grabbit's Title Case plugin for the engine (null = names as the site gives them). */
        titleCaseDir: String? = null,
    ): List<Pair<String, String?>> {
        val a = mutableListOf<Pair<String, String?>>()
        fun o(k: String, v: String? = null) { a += k to v }
        o("--no-mtime"); o("--no-warnings")
        // Names in Title Case (song tags, file names); a name typed with the pencil is used exactly as typed
        // (playlist songs carry an automatic name, "001 - Title", which is not one the user typed)
        val typedName = opts.name.isNotBlank() && opts.grp.isBlank()
        if (titleCaseDir != null) {
            o("--plugin-dirs", titleCaseDir)
            o("--use-postprocessor", if (typedName) "GrabbitTitleCase:when=pre_process;skip=title,track" else "GrabbitTitleCase:when=pre_process")
        }
        if (typedName) {
            o("--replace-in-metadata", "title,track")
            o("(?s)^.*$", opts.name.replace("\\", "\\\\"))
        }
        o(if (playlist) "--yes-playlist" else "--no-playlist")
        if (playlist) o("--ignore-errors")
        val template = if (playlist) "%(playlist_index)03d - %(title).70B [%(id).30B].%(ext)s" else "%(title).80B [%(id).40B].%(ext)s"
        o("-o", "$outDir/$template")
        if (g.faster) o("--concurrent-fragments", "8")
        if (g.faster && g.multiConn) {
            // One file over many connections (YouTube, X, direct links); streams in small pieces keep the native downloader
            o("--downloader", "aria2c")
            o("--downloader", "dash,m3u8:native")
            val n = if (g.gentle) 4 else 16
            o("--downloader-args", "aria2c:-x $n -s $n -k 1M --file-allocation=none --summary-interval=1")
        }

        val audio = quality == "audio" || (quality.length > 1 && quality[0] == 'a' && quality.drop(1).all { it.isDigit() })
        if (audio) {
            val kbps = if (quality.startsWith("a")) quality.drop(1).toIntOrNull() else null
            // YouTube: the normal audio first, never its "Stable volume" copy (format ids ending in -drc, squashed
            // dynamic range) unless that's all there is; the video's own sound (/b) only as the very last resort
            val nd = if (isYouTube) "[format_id!*=-drc]" else ""
            o("-f", when {
                kbps != null -> if (isYouTube) "ba[abr>=${kbps - 8}]$nd/ba$nd/ba[abr>=${kbps - 8}]/ba/b" else "ba[abr>=${kbps - 8}]/ba/b"
                premiumAudio && premiumStrict -> "774/141"
                premiumAudio -> "774/141/ba$nd/ba/b"
                isYouTube -> "ba$nd/ba/b"
                else -> "ba/b"
            })
            // Lets Grabbit say what the file really is (codec, bitrate, Premium) once it's saved
            if (!playlist) o("--write-info-json")
            if (kbps != null) o("-S", "+abr")
            o("-x")
            o("--audio-format", opts.audioFormat)
            if (opts.audioFormat != "best") o("--audio-quality", if (kbps != null) "${kbps}K" else "0")
            o("--embed-metadata")
            // Album art for every audio format (Original/Opus too), cropped to the centre square so
            // YouTube Music covers fill a music player's square slot instead of a 16:9 frame
            if (g.embedThumb) {
                o("--embed-thumbnail"); o("--convert-thumbnails", "png")
                o("--ppa", ALBUM_ART_CROP)
            }
        } else {
            val h = quality.removePrefix("h").toIntOrNull()
            o("-f", if (isYouTube) "bv*+ba[format_id!*=-drc]/bv*+ba/b" else "bv*+ba/b")
            if (g.videoFormat == 0) {
                // Most compatible: H.264 + AAC plays in every gallery and player
                o("-S", if (h != null) "res:$h,vcodec:h264,acodec:aac" else "res,vcodec:h264,acodec:aac")
                o("--merge-output-format", "mp4")
            } else {
                // Highest quality: best codec at the resolution (VP9/AV1), MP4 when possible, else MKV
                o("-S", if (h != null) "res:$h" else "res")
                o("--merge-output-format", "mp4/mkv")
            }
            o("--embed-metadata")
            if (opts.subLang.isNotEmpty()) {
                o(if (opts.subAuto) "--write-auto-subs" else "--write-subs")
                o("--sub-langs", opts.subLang)
                o("--convert-subs", "srt")
                if (opts.subMode != "file") o("--embed-subs")
            }
        }
        // Trim is done after the download by Trimmer (yt-dlp's --download-sections fails on phones)
        if (!playlist && opts.splitChapters) {
            o("--split-chapters")
            o("-o", "chapter:$outDir/$CHAPTER_PREFIX%(section_number)03d - %(section_title).90B.%(ext)s")
        }
        if (isYouTube && g.sponsorCats.isNotEmpty()) o("--sponsorblock-remove", g.sponsorCats.sorted().joinToString(","))
        return a
    }
}
