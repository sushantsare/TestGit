package com.sushant.grabbit.download

import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sushant.grabbit.data.Cookies
import com.sushant.grabbit.data.Library
import com.sushant.grabbit.data.Prefs
import com.sushant.grabbit.engine.Engine
import com.sushant.grabbit.engine.Errors
import com.sushant.grabbit.engine.InstaStory
import com.sushant.grabbit.engine.isAudioQuality
import com.sushant.grabbit.data.Sites
import com.sushant.grabbit.engine.Threads
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class DownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    companion object {
        const val K_URL = "url"
        const val K_TITLE = "title"
        const val K_THUMB = "thumb"
        const val K_SITE = "site"
        const val K_QUALITY = "quality"
        const val K_PLAYLIST = "playlist"
        const val K_OPTS = "opts"
        const val K_KEY = "key"
        const val K_RESUME = "resume"
        const val K_GALLERY = "gallery"
        const val K_ERROR = "error"
        const val K_RAW = "raw"
        const val P_PCT = "p"
        const val P_STATUS = "status"
        const val P_SPEED = "speed"
        const val P_ETA = "eta"
        const val P_SIZE = "size"
        private val SPEED = Regex("""at\s+~?\s*([\d.]+\s*[KMG]i?B/s)""")
        private val ITEM = Regex("""Downloading item (\d+) of (\d+)""")

        const val P_STAGE = "stage"
        private const val TAG = "GrabbitE2E"
        /** YouTube playlist songs: gap before each one, pause before another try, and how many more tries. */
        @Volatile var PLAYLIST_GAP_MS = 3_000L
        @Volatile var PLAYLIST_RETRY_PAUSE_MS = 30_000L
        const val PLAYLIST_RETRIES = 2
        /** Test hook: how many times YouTube playlist items were tried. */
        @Volatile var testTries = 0

        fun buildRequest(
            ctx: Context, url: String, quality: String, playlist: Boolean, dir: File, opts: DlOpts,
            multiConnAllowed: Boolean = true, youtubeLogin: Boolean = false, premiumAudio: Boolean = false,
            noAlbumArt: Boolean = false, gentle: Boolean = false, pot: com.sushant.grabbit.engine.YtPot.Tokens? = null,
            premiumQuick: Boolean = false, titleCase: Boolean = true,
        ): YoutubeDLRequest {
            val r = YoutubeDLRequest(url)
            val g = GlobalOpts(if (opts.videoFormat >= 0) opts.videoFormat else Prefs.videoFormat, Prefs.fasterDownloads, Prefs.embedThumb && !noAlbumArt, Prefs.sponsorCats,
                multiConn = Engine.aria2Ready && multiConnAllowed, gentle = gentle)
            val yt = Sites.siteName(url) == "YouTube"
            DownloadArgs.build(quality, playlist, dir.absolutePath, opts, g, yt, premiumAudio, premiumStrict = premiumAudio && premiumQuick,
                titleCaseDir = if (titleCase) TitleCase.pluginDir(ctx) else null).forEach { (k, v) ->
                if (v == null) r.addOption(k) else r.addOption(k, v)
            }
            // The quick Premium try asks only the web players (one challenge to solve instead of three)
            Cookies.apply(ctx, r, url, youtubeLogin, pot,
                clients = if (premiumAudio && premiumQuick && pot == null) com.sushant.grabbit.engine.YtEngine.premiumClients(url) else null)
            return r
        }
    }

    private val nid = id.hashCode()
    private val title get() = inputData.getString(K_TITLE) ?: "Grabbit"

    private fun fg(text: String, pct: Int, indeterminate: Boolean): ForegroundInfo {
        val n = Notifs.progress(applicationContext, title, text, pct, indeterminate, id)
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(nid, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else ForegroundInfo(nid, n)
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = fg("Starting…", 0, true)

    /** A YouTube song or video started from a playlist: gentler pace, tried again if it fails. */
    private var ytPlaylistItem = false
    /** True while another try is still to come: a failure then shows no "failed" notification. */
    private var quietFail = false

    private fun fail(msg: String, raw: String): Result {
        if (!quietFail) Notifs.done(applicationContext, nid + 1, title, false, msg)
        return Result.failure(workDataOf(K_ERROR to msg, K_RAW to raw.takeLast(3000)))
    }

    private fun timing(msg: String) {
        if (com.sushant.grabbit.BuildConfig.DEBUG) android.util.Log.i(TAG, "TIMING $msg")
    }

    override suspend fun doWork(): Result {
        // Keep the CPU and Wi-Fi awake for the whole download, even with the screen off
        val pm = applicationContext.getSystemService(android.os.PowerManager::class.java)
        val wake = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "Grabbit:download").apply { setReferenceCounted(false) }
        @Suppress("DEPRECATION")
        val wifi = (applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager)
            ?.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Grabbit:download")
        runCatching { wake.acquire(6 * 60 * 60 * 1000L) }
        runCatching { wifi?.acquire() }
        val grp = DlOpts.decode(inputData.getString(K_OPTS)).grp
        ytPlaylistItem = grp.isNotBlank() && Sites.siteName(inputData.getString(K_URL).orEmpty()) == "YouTube"
        try {
            if (!ytPlaylistItem) return work()
            // YouTube playlist songs: a short gap before each one, and up to 2 more tries after a pause
            // (YouTube often refuses a few in a long run, then allows them a little later)
            if (!waitOrStop(PLAYLIST_GAP_MS)) return Result.failure(workDataOf(K_ERROR to "Cancelled"))
            var tries = 0
            while (true) {
                quietFail = tries < PLAYLIST_RETRIES
                testTries++
                val r = work()
                if (r !is Result.Failure || tries >= PLAYLIST_RETRIES || isStopped) return r
                val err = r.outputData.getString(K_ERROR).orEmpty()
                val raw = r.outputData.getString(K_RAW).orEmpty()
                if (err == "Cancelled" || com.sushant.grabbit.data.Paused.has(inputData.getString(K_KEY).orEmpty()) ||
                    !Errors.worthRetry(raw.ifBlank { err })) {
                    if (quietFail && err != "Cancelled") { quietFail = false; Notifs.done(applicationContext, nid + 1, title, false, err) }
                    return r
                }
                tries++
                timing("playlist item failed, try ${tries + 1} after a pause: ${raw.ifBlank { err }.take(200)}")
                setProgress(workDataOf(P_PCT to 0f, P_STATUS to "Trying again in a moment…"))
                if (!waitOrStop(PLAYLIST_RETRY_PAUSE_MS * tries)) return Result.failure(workDataOf(K_ERROR to "Cancelled"))
            }
        } finally {
            // Playlist: let the next waiting video start
            if (grp.isNotBlank()) runCatching { com.sushant.grabbit.data.PlaylistQueue.afterJob(applicationContext, grp, id) }
            runCatching { if (wake.isHeld) wake.release() }
            runCatching { if (wifi?.isHeld == true) wifi.release() }
        }
    }

    /** Waits [ms] unless the download is stopped or paused first; false when it was. */
    private suspend fun waitOrStop(ms: Long): Boolean {
        val key = inputData.getString(K_KEY).orEmpty()
        val end = SystemClock.elapsedRealtime() + ms
        while (SystemClock.elapsedRealtime() < end) {
            if (isStopped || com.sushant.grabbit.data.Paused.has(key)) return false
            kotlinx.coroutines.delay(250)
        }
        return true
    }

    /** Photo posts: fetch each chosen item directly (resumes half-done files), optional JPG, save to Pictures. */
    private suspend fun galleryWork(
        key: String, tmp: File, site: String, thumb: String, url: String, quality: String, stopped: () -> Result,
    ): Result {
        val ctx = applicationContext
        val opts = DlOpts.decode(inputData.getString(K_OPTS))
        val items = Gallery.load(ctx, key)
        if (items.isEmpty()) return fail("Nothing to download in this post. Open it again and pick the photos.", "")
        val nm = ctx.getSystemService(NotificationManager::class.java)
        var last = 0L
        for ((i, it) in items.withIndex()) {
            val f = File(tmp, String.format(java.util.Locale.US, "%03d.%s", i + 1, it.ext))
            val status = if (items.size > 1) "Downloading ${i + 1} of ${items.size}…" else "Downloading…"
            try {
                withContext(Dispatchers.IO) {
                    Gallery.fetch(it.url, f, { isStopped }) { done, total ->
                        val now = SystemClock.elapsedRealtime()
                        if (now - last < 500) return@fetch
                        last = now
                        val part = if (total > 0) done.toFloat() / total else 0f
                        val pct = (i + part) * 100f / items.size
                        val size = if (total > 0) "${Progress.bytes(done)} of ${Progress.bytes(total)}" else Progress.bytes(done)
                        setProgressAsync(workDataOf(P_PCT to pct, P_STATUS to status, P_SIZE to size, P_STAGE to Stages.DOWNLOAD))
                        nm.notify(nid, Notifs.progress(ctx, title, "$status  ${pct.toInt()}%", pct.toInt(), false, id))
                    }
                }
            } catch (e: Exception) {
                if (isStopped || com.sushant.grabbit.data.Paused.has(key)) return stopped()
                tmp.deleteRecursively()
                return fail("Couldn't download item ${i + 1} of ${items.size}. The link may have expired — open the post again and retry.",
                    e.toString())
            }
        }
        if (quality == Gallery.Q_JPG) {
            setProgress(workDataOf(P_PCT to 100f, P_STATUS to "Converting to JPG…", P_STAGE to Stages.WORK))
            withContext(Dispatchers.Default) {
                tmp.listFiles()?.filter { Saver.mimeOf(it.extension).startsWith("image") }?.forEach { runCatching { Gallery.toJpg(it) } }
            }
        }
        val folder = opts.folder.takeIf { it.isNotBlank() && com.sushant.grabbit.data.Folders.valid(ctx, it) }.orEmpty()
        val allImages = items.all { !it.video }
        val where = com.sushant.grabbit.data.Folders.label(ctx, folder, audio = false, image = allImages)
        setProgress(workDataOf(P_PCT to 0f, P_STATUS to "Saving to $where…", P_STAGE to Stages.SAVE))
        val saved = try {
            Saver.saveAll(ctx, tmp, title, site, thumb, url, name = opts.name, folder = folder, images = true)
        } catch (e: Exception) {
            return fail("Couldn't save the files: ${e.message ?: e}", e.toString())
        } finally {
            tmp.deleteRecursively()
        }
        if (saved.isEmpty()) return fail("Download finished but no file was produced.", "")
        Gallery.delete(ctx, key)
        Library.add(saved)
        val word = if (allImages) "photo" else "file"
        Notifs.done(ctx, nid + 1, title, true,
            if (saved.size > 1) "${saved.size} ${word}s saved to $where" else "Saved to $where", saved.singleOrNull())
        return Result.success()
    }

    private suspend fun work(): Result {
        val ctx = applicationContext
        val t0 = SystemClock.elapsedRealtime()
        val url = inputData.getString(K_URL) ?: return Result.failure(workDataOf(K_ERROR to "No link"))
        val quality = inputData.getString(K_QUALITY) ?: "best"
        val playlist = inputData.getBoolean(K_PLAYLIST, false)
        val site = inputData.getString(K_SITE) ?: ""
        val thumb = inputData.getString(K_THUMB) ?: ""

        runCatching { setForeground(fg("Preparing…", 0, true)) }
        setProgress(workDataOf(P_PCT to 0f, P_STATUS to "Preparing…"))

        if (!Engine.awaitReady()) return fail(Engine.failMessage(), "")

        val key = inputData.getString(K_KEY)?.ifBlank { null } ?: id.toString()
        val resuming = inputData.getBoolean(K_RESUME, false)
        val tmp = Downloads.partDir(ctx, key).apply { if (!resuming) deleteRecursively(); mkdirs() }
        if (resuming) timing("resume start: part files ${tmp.walkTopDown().filter { it.isFile }.map { "${it.name}=${it.length()}" }.toList()}")
        // Paused (not cancelled): keep the part file so Resume continues from here
        fun stoppedResult(): Result {
            if (!com.sushant.grabbit.data.Paused.has(key)) tmp.deleteRecursively()
            return Result.failure(workDataOf(K_ERROR to "Cancelled"))
        }
        if (inputData.getBoolean(K_GALLERY, false)) return galleryWork(key, tmp, site, thumb, url, quality, ::stoppedResult)

        // Threads: find the post's direct video file first (yt-dlp can't read Threads pages)
        val source = if (Threads.isThreads(url) || InstaStory.isStory(url)) {
            try {
                if (InstaStory.isStory(url)) InstaStory.resolve(url).video else Threads.resolve(url).videos.first()
            } catch (e: com.sushant.grabbit.engine.FriendlyError) {
                return fail(e.message ?: "Download failed", e.raw)
            } catch (e: Exception) {
                val raw = e.message ?: e.toString()
                return fail(Errors.friendly(raw), raw)
            }
        } else url
        var opts = DlOpts.decode(inputData.getString(K_OPTS))
        var subsDropped = false
        val nm = ctx.getSystemService(NotificationManager::class.java)
        var last = 0L
        var total = 0L
        var status = if (isAudioQuality(quality)) "Downloading audio…" else "Downloading…"
        var stage = Stages.DOWNLOAD
        var tDl = 0L
        var tWork = 0L
        var multi = true

        fun publish(pct: Float, speed: String, eta: Long, size: String, force: Boolean) {
            val now = SystemClock.elapsedRealtime()
            if (!force && now - last < 600) return
            last = now
            val busy = stage != Stages.DOWNLOAD || pct <= 0f
            setProgressAsync(workDataOf(P_PCT to pct, P_STATUS to status, P_SPEED to speed, P_ETA to eta, P_SIZE to size, P_STAGE to stage))
            val text = buildString {
                append(status)
                if (stage == Stages.DOWNLOAD) {
                    if (pct > 0) append("  ${pct.toInt()}%")
                    if (size.isNotEmpty()) append("  ·  $size")
                    if (speed.isNotEmpty()) append("  ·  $speed")
                }
            }
            nm.notify(nid, Notifs.progress(ctx, title, text, pct.toInt(), busy, id))
        }

        var ytLogin = false
        // Album art that can't be added (an odd picture or file type) must never cost the song itself
        var noAlbumArt = false
        // PO tokens made on the phone: only set for a second try when YouTube refused (see grabYt)
        var pot: com.sushant.grabbit.engine.YtPot.Tokens? = null
        // YouTube Premium audio: the best audio download, logged in, asks for the ~256 kbps stream first
        var premium = Prefs.premiumAudio && quality == "audio" && !playlist && Sites.siteName(source) == "YouTube" && Cookies.youtubeLoggedIn() &&
            com.sushant.grabbit.data.PremiumState.worthTrying()
        // Was the Premium route tried at all (to learn whether this login has Premium)
        val premiumTried = premium
        // First Premium try: only the web players and only the Premium streams; a miss falls back to the full route
        var premiumQuick = premium
        // Title Case plugin in the engine; switched off for this download if the engine can't load it
        var titleCase = true
        suspend fun grabOnce(o: DlOpts) = withContext(Dispatchers.IO) {
            val tStart = SystemClock.elapsedRealtime()
            YoutubeDL.getInstance().execute(buildRequest(ctx, source, quality, playlist, tmp, o, multi, ytLogin || premium, premium, noAlbumArt, ytPlaylistItem, pot, premiumQuick, titleCase), processId = id.toString(), callback = { p, eta, line ->
                if (line.contains("esuming") || line.contains("already been downloaded")) timing("RESUMED $line")
                val work = Stages.statusFor(line)
                val item = ITEM.find(line)
                var force = false
                if (work != null && work != status) {
                    if (stage == Stages.DOWNLOAD) tDl = SystemClock.elapsedRealtime() - tStart
                    stage = Stages.WORK; status = work; force = true
                } else if (item != null) {
                    stage = Stages.DOWNLOAD
                    status = "Downloading ${item.groupValues[1]} of ${item.groupValues[2]}…"; force = true
                }
                Progress.totalBytes(line)?.let { total = it }
                val aria = Stages.aria(line)
                val pct = (aria?.pct ?: p).coerceIn(0f, 100f)
                val speed = aria?.speed?.replace("iB", "B") ?: (SPEED.find(line)?.groupValues?.get(1) ?: "").replace("iB", "B")
                val size = if (aria != null) "${aria.done.replace("iB", "B")} of ${aria.total.replace("iB", "B")}" else Progress.sizeText(pct, total)
                publish(if (stage == Stages.WORK) 100f else pct, speed, eta, size, force)
            })
            val end = SystemClock.elapsedRealtime() - tStart
            if (tDl == 0L) tDl = end else tWork = end - tDl
        }

        /** YouTube downloads go logged out first; only if YouTube asks for a login is the saved one used. */
        suspend fun grabArt(o: DlOpts) {
            if (premium && premiumQuick) {
                try {
                    grabOnce(o); return
                } catch (e: Exception) {
                    if (isStopped) throw e
                    timing("Quick Premium try missed, asking every way: ${(e.message ?: e.toString()).take(200)}")
                    premiumQuick = false
                    tmp.listFiles()?.forEach { it.deleteRecursively() }
                }
            }
            if (premium) {
                try {
                    grabOnce(o); return
                } catch (e: Exception) {
                    // Premium stream refused or broken (some arrive unreadable): the normal stream, logged out
                    if (isStopped) throw e
                    timing("Premium audio failed, using the normal stream: ${(e.message ?: e.toString()).take(200)}")
                    premium = false
                    tmp.listFiles()?.forEach { it.deleteRecursively() }
                }
            }
            try {
                grabOnce(o)
            } catch (e: Exception) {
                val raw = e.message ?: e.toString()
                if (isStopped || ytLogin || !Cookies.youtubeLoggedIn() || Sites.siteName(source) != "YouTube" || !Errors.needsLogin(raw)) throw e
                ytLogin = true
                timing("YouTube wants a login, retrying with it")
                tmp.listFiles()?.forEach { it.deleteRecursively() }
                grabOnce(o)
            }
        }

        suspend fun grabSound(o: DlOpts) {
            grabArt(o)
            // A YouTube song that came out of the video file (no separate audio stream was offered logged out):
            // ask once more with the saved YouTube login, which usually gets the real audio streams
            if (isAudioQuality(quality) && !playlist && !ytLogin && !premium && Sites.siteName(source) == "YouTube" &&
                Cookies.youtubeLoggedIn() && AudioLabel.fromVideo(tmp)) {
                timing("YouTube gave only the video's sound, trying again with the login")
                ytLogin = true
                tmp.listFiles()?.forEach { it.deleteRecursively() }
                grabArt(o)
            }
        }

        /**
         * YouTube only: when YouTube refuses the streams, or a song still came out of the video file, one more try
         * with PO tokens made on the phone (logged out, the way YouTube's web player asks). Never the first try.
         */
        suspend fun grabYt(o: DlOpts) {
            val yt = Sites.siteName(source) == "YouTube"
            try { grabSound(o) } catch (e: Exception) {
                val raw = e.message ?: e.toString()
                if (isStopped || !yt || pot != null || !Errors.potMayHelp(raw)) throw e
                val t = com.sushant.grabbit.engine.YtPot.tokens(ctx, com.sushant.grabbit.engine.YtEngine.videoId(source)) ?: throw e
                timing("YouTube refused (${raw.take(160)}), trying again with a PO token")
                pot = t; premium = false; ytLogin = false
                tmp.listFiles()?.forEach { it.deleteRecursively() }
                grabOnce(o)
                return
            }
            if (yt && isAudioQuality(quality) && !playlist && pot == null && !isStopped && AudioLabel.fromVideo(tmp)) {
                val t = com.sushant.grabbit.engine.YtPot.tokens(ctx, com.sushant.grabbit.engine.YtEngine.videoId(source)) ?: return
                timing("Still the video's sound, trying again with a PO token")
                // Keep what we have, in case the second try does no better
                val keep = File(tmp.parentFile, tmp.name + "-keep").apply { deleteRecursively(); mkdirs() }
                tmp.listFiles()?.forEach { it.renameTo(File(keep, it.name)) }
                val before = Triple(pot, premium, ytLogin)
                pot = t; premium = false; ytLogin = false
                val better = runCatching { grabOnce(o) }.isSuccess && !AudioLabel.fromVideo(tmp)
                if (better) keep.deleteRecursively() else {
                    tmp.listFiles()?.forEach { it.deleteRecursively() }
                    keep.listFiles()?.forEach { it.renameTo(File(tmp, it.name)) }
                    keep.deleteRecursively()
                    pot = before.first; premium = before.second; ytLogin = before.third
                    timing("The PO-token try was no better, keeping the first file")
                }
            }
        }

        suspend fun grab(o: DlOpts) {
            try { grabYt(o) } catch (e: Exception) {
                val raw = (e.message ?: e.toString()).lowercase()
                // The Title Case plugin must never cost a download: without it, names stay as the site gives them
                if (!isStopped && titleCase && ("grabbittitlecase" in raw || "yt_dlp_plugins" in raw)) {
                    titleCase = false
                    timing("Title Case plugin failed, downloading without it: ${raw.take(200)}")
                    tmp.listFiles()?.forEach { it.deleteRecursively() }
                    grab(o)
                    return
                }
                val artFailed = listOf("embedthumbnail", "thumbnailsconvertor", "embed thumbnail", "mutagen", "atomicparsley", "thumbnail").any { it in raw }
                if (isStopped || noAlbumArt || !Prefs.embedThumb || !artFailed) throw e
                noAlbumArt = true
                timing("Album art failed, saving the song without it: ${raw.take(200)}")
                tmp.listFiles()?.forEach { it.deleteRecursively() }
                grabYt(o)
            }
        }

        try {
            try {
                try {
                    grab(opts)
                } catch (e: Exception) {
                    // aria2c couldn't handle this site: retry with yt-dlp's own downloader
                    val raw = (e.message ?: e.toString()).lowercase()
                    if (isStopped || !multi || !("aria2" in raw || "external downloader" in raw)) throw e
                    multi = false
                    timing("aria2c failed, retrying with native downloader")
                    tmp.listFiles()?.forEach { it.deleteRecursively() }
                    grab(opts)
                }
            } catch (e: Exception) {
                // Subtitles failed (e.g. YouTube refused them): don't lose the video — download it without subtitles
                if (isStopped || opts.subLang.isEmpty() || !Errors.isSubtitleError(e.message ?: e.toString())) throw e
                opts = opts.copy(subLang = "")
                subsDropped = true
                status = "Subtitles unavailable, downloading video…"
                tmp.listFiles()?.forEach { it.deleteRecursively() }
                grab(opts)
            }
        } catch (e: Exception) {
            if (isStopped || com.sushant.grabbit.data.Paused.has(key)) return stoppedResult()
            val raw = e.message ?: e.toString()
            // A playlist with a few broken items still counts if something was downloaded
            val partialPlaylist = playlist && tmp.walkTopDown().any {
                it.isFile && it.extension.lowercase() !in setOf("part", "ytdl")
            }
            if (!partialPlaylist) {
                tmp.deleteRecursively()
                return fail(Errors.friendly(raw), raw)
            }
        }

        // Learn whether this YouTube login has Premium (music links decide a miss; a hit counts from any link)
        if (premiumTried) runCatching {
            val got = AudioLabel.formatId(tmp).substringBefore('-') in setOf("774", "141")
            if (got || com.sushant.grabbit.engine.YtEngine.isMusic(source)) com.sushant.grabbit.data.PremiumState.record(got)
        }

        stage = Stages.WORK
        val tPost0 = SystemClock.elapsedRealtime()
        // Trim: keep only the chosen part of each downloaded file
        if (opts.trimmed && !playlist) {
            status = "Trimming…"; publish(100f, "", 0, "", true)
            val media = tmp.walkTopDown().filter { it.isFile && Saver.mimeOf(it.extension).let { m -> m.startsWith("video") || m.startsWith("audio") } }.toList()
            for (f in media) {
                val err = withContext(Dispatchers.IO) { Trimmer.trim(ctx, f, opts.trimStart, opts.trimEnd) }
                if (err != null) {
                    tmp.deleteRecursively()
                    return fail("Couldn't trim this file. Try again without trimming.", err)
                }
            }
        }
        // Split by chapters: keep the chapter files, drop the full-length original
        if (opts.splitChapters) {
            val media = tmp.walkTopDown().filter { it.isFile && Saver.mimeOf(it.extension).let { m -> m.startsWith("video") || m.startsWith("audio") } }.toList()
            if (media.any { it.name.startsWith(DownloadArgs.CHAPTER_PREFIX) }) {
                media.filterNot { it.name.startsWith(DownloadArgs.CHAPTER_PREFIX) }.forEach { it.delete() }
            }
        }
        val tSave0 = SystemClock.elapsedRealtime()
        val audioOnly = tmp.walkTopDown().filter { it.isFile }.all { Saver.mimeOf(it.extension).let { m -> !m.startsWith("video") } }
        // The chosen folder may have been deleted since: fall back to the Default folders
        val folder = opts.folder.takeIf { it.isNotBlank() && com.sushant.grabbit.data.Folders.valid(ctx, it) }.orEmpty()
        val folderLost = opts.folder.isNotBlank() && folder.isEmpty()
        val where = com.sushant.grabbit.data.Folders.label(ctx, folder, audioOnly) + if (opts.sub.isNotBlank()) "/${opts.sub}" else ""
        val audioLabel = AudioLabel.from(tmp, opts.audioFormat)
        stage = Stages.SAVE
        status = "Saving to $where…"
        publish(0f, "", 0, "", true)
        val saved = try {
            Saver.saveAll(ctx, tmp, title, site, thumb, url, keepSubs = opts.keepSubFiles, name = opts.name,
                onProgress = { d, t -> publish(d * 100f / t, "", 0, "${Progress.bytes(d)} of ${Progress.bytes(t)}", false) },
                folder = folder, sub = opts.sub)
        } catch (e: Exception) {
            return fail("Couldn't save the file: ${e.message ?: e}", e.toString())
        } finally {
            tmp.deleteRecursively()
        }
        if (saved.isEmpty()) return fail("Download finished but no file was produced. Try another format.", "")
        val now = SystemClock.elapsedRealtime()
        timing("site=$site multi=${multi && Engine.aria2Ready && Prefs.fasterDownloads} bytes=${saved.sumOf { it.size }} download=${tDl}ms processing=${tWork + (tSave0 - tPost0)}ms save=${now - tSave0}ms total=${now - t0}ms")

        if (opts.grp.isNotBlank()) {
            // Playlist video: tag it with its playlist, remember it for "Only new", one summary notification per playlist
            Library.add(saved.map { it.copy(group = opts.grp, groupTitle = opts.gt, groupIndex = opts.gi, quality = if (it.isAudio) audioLabel else "") })
            com.sushant.grabbit.data.PlaylistQueue.Archive.add(opts.plId, opts.vid)
            val done = Library.items.value.count { it.group == opts.grp }
            Notifs.done(ctx, opts.grp.hashCode(), opts.gt.ifBlank { "Playlist" }, true,
                "$done saved to $where · last: $title", null)
            return Result.success()
        }
        Library.add(saved.map { if (it.isAudio) it.copy(quality = audioLabel) else it })
        Notifs.done(ctx, nid + 1, title, true,
            (if (saved.size > 1) "${saved.size} files saved to $where" else "Saved to $where") +
                (if (subsDropped) " · without subtitles (the site refused them)" else "") +
                (if (folderLost) " · your chosen folder was gone, so it went to the default folder" else ""), saved.singleOrNull())
        return Result.success()
    }
}
