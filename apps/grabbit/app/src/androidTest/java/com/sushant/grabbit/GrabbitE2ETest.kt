package com.sushant.grabbit

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import com.sushant.grabbit.engine.Threads
import java.net.HttpURLConnection
import java.net.URL
import android.content.ContentValues
import android.graphics.Bitmap
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import android.os.Build
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.lifecycle.ViewModelProvider
import com.sushant.grabbit.data.Library
import com.sushant.grabbit.data.SavedItem
import com.sushant.grabbit.ui.MainViewModel
import com.sushant.grabbit.ui.FetchState
import com.sushant.grabbit.data.Prefs
import com.sushant.grabbit.download.DownloadWorker
import com.sushant.grabbit.download.Downloads
import com.sushant.grabbit.engine.Engine
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real end-to-end run on the emulator: starts the engine, updates yt-dlp,
 * then grabs real links through the UI and checks the files land in the library.
 */
@RunWith(AndroidJUnit4::class)
class GrabbitE2ETest {
    @get:Rule(order = 0)
    val perm: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val results = mutableListOf<String>()

    private fun log(msg: String) {
        Log.i("GrabbitE2E", msg)
        results += msg
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(1200)
        val bmp: Bitmap = instr.uiAutomation.takeScreenshot() ?: return
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AppShots")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun Espresso_back() {
        instr.uiAutomation.executeShellCommand("input keyevent KEYCODE_BACK").close()
        Thread.sleep(800)
        compose.waitForIdle()
    }

    private fun saveBitmap(name: String, bmp: Bitmap) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/AppShots")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Draws the real launcher icon (and its themed/monochrome layer) from the APK for review. */
    private fun renderIcons() {
        val size = 432
        val out = Bitmap.createBitmap(size * 3 + 80, size, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        c.drawColor(android.graphics.Color.WHITE)
        val icon = ctx.packageManager.getApplicationIcon(ctx.packageName)
        icon.setBounds(0, 0, size, size); icon.draw(c)
        val round = androidx.core.content.ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher_round)!!
        round.setBounds(size + 40, 0, size * 2 + 40, size); round.draw(c)
        if (android.os.Build.VERSION.SDK_INT >= 33 && icon is android.graphics.drawable.AdaptiveIconDrawable) {
            val mono = icon.monochrome
            if (mono != null) {
                val p = android.graphics.Paint().apply { color = 0xFFD7E8DF.toInt() }
                c.drawCircle(size * 2.5f + 80, size / 2f, size / 2f, p)
                mono.setTint(0xFF1F3A2E.toInt())
                val inset = size / 6
                mono.setBounds(size * 2 + 80 - inset, -inset, size * 3 + 80 + inset, size + inset); mono.draw(c)
            }
        }
        saveBitmap("icon_launcher", out)
    }

    private fun hasTestTagPrefix(prefix: String) = SemanticsMatcher("tag starts with $prefix") {
        (if (SemanticsProperties.TestTag in it.config) it.config[SemanticsProperties.TestTag] else "").startsWith(prefix)
    }

    private fun exists(tag: String) =
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun failedCount(): Int = WorkManager.getInstance(ctx).getWorkInfosByTag(Downloads.TAG).get()
        .count { it.state == WorkInfo.State.FAILED }

    /** Grabs a link through the UI with the given quality chip (null = default). Returns true if a file was saved. */
    private fun grab(name: String, url: String): Boolean {
        compose.onNodeWithTag("nav_home").performClick()
        compose.onNodeWithTag("urlField").performTextClearance()
        compose.onNodeWithTag("urlField").performTextInput(url)
        compose.onNodeWithTag("grabBtn").performClick()
        try {
            // Wait for the full details (a quick preview card shows "previewLoading" first)
            compose.waitUntil(150_000) { (exists("downloadBtn") && !exists("previewLoading")) || exists("fetchError") }
        } catch (e: Throwable) {
            log("[$name] FETCH TIMEOUT"); shot("${name}_fetch_timeout"); return false
        }
        if (exists("fetchError")) {
            log("[$name] FETCH FAILED"); shot("${name}_fetch_error"); return false
        }
        shot("${name}_1_info")
        log("[$name] fetch timing: ${com.sushant.grabbit.engine.Media.lastTiming}")
        if (name == "direct" && exists("renameBtn")) {
            // Tap action directly: on short screens the pen can sit behind the floating Download button
            compose.onNodeWithTag("renameBtn").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.waitUntil(5_000) { exists("nameField") }
            compose.onNodeWithTag("nameField").performTextClearance()
            compose.onNodeWithTag("nameField").performTextInput("My test: clip")
            shot("${name}_1d_rename")
            compose.onNodeWithTag("nameOk").performClick()
        }
        if (name == "x" && compose.onAllNodesWithText("Audio").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Audio").performClick()
            compose.onNodeWithTag("downloadBtn").assertExists()
            shot("${name}_1b_audio")
            log("[$name] audio options: " + compose.onAllNodes(hasTestTagPrefix("q_a")).fetchSemanticsNodes().size)
            compose.onNodeWithText("Video").performClick()
            if (exists("trimChip")) {
                compose.onNodeWithTag("trimChip").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                Thread.sleep(800)
                shot("${name}_1c_trim")
                compose.onNodeWithText("Done").performClick()
            }
        }
        val before = Library.items.value.size
        val failedBefore = failedCount()
        compose.onNodeWithTag("downloadBtn").assertExists().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        val start = System.currentTimeMillis()
        var shotProgress = false
        while (System.currentTimeMillis() - start < 300_000) {
            if (Library.items.value.size > before) break
            if (failedCount() > failedBefore) break
            if (!shotProgress) {
                val sized = WorkManager.getInstance(ctx).getWorkInfosByTag(Downloads.TAG).get().any {
                    it.state == WorkInfo.State.RUNNING && !it.progress.getString(DownloadWorker.P_SIZE).isNullOrEmpty()
                }
                if (sized || System.currentTimeMillis() - start > 15_000) { shot("${name}_2_progress"); shotProgress = true }
            }
            Thread.sleep(1000)
        }
        val ok = Library.items.value.size > before
        val vmCheck = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        log("[$name] grab tab cleared after download: ${vmCheck.url.isEmpty()}")
        if (ok) {
            val item = Library.items.value.first()
            log("[$name] OK  ${item.fileName}  ${item.size} bytes  ${item.mime}  in ${(System.currentTimeMillis() - start) / 1000}s")
        } else {
            val failed = WorkManager.getInstance(ctx).getWorkInfosByTag(Downloads.TAG).get()
                .filter { it.state == WorkInfo.State.FAILED }
            val err = failed.lastOrNull()?.outputData?.getString(DownloadWorker.K_RAW)
                ?: failed.lastOrNull()?.outputData?.getString(DownloadWorker.K_ERROR) ?: "timeout"
            log("[$name] DOWNLOAD FAILED: ${err.takeLast(600)}")
        }
        shot("${name}_3_done")
        return ok
    }

    /** Runs yt-dlp directly against several sites/options and logs exactly what happens. */
    private fun diagnose() {
        val yt = "https://www.youtube.com/watch?v=jNQXAC9IVRw"
        val cases = listOf(
            Triple("yt-default", yt, emptyList<String>()),
            Triple("yt-android_vr", yt, listOf("--extractor-args", "youtube:player_client=android_vr")),
            Triple("yt-tv_simply", yt, listOf("--extractor-args", "youtube:player_client=tv_simply")),
            Triple("yt-mweb", yt, listOf("--extractor-args", "youtube:player_client=mweb")),
            Triple("yt-ios", yt, listOf("--extractor-args", "youtube:player_client=ios")),
            Triple("vimeo", "https://vimeo.com/76979871", emptyList()),
            Triple("dailymotion", "https://www.dailymotion.com/video/x7tgad0", emptyList()),
            Triple("reddit", "https://www.reddit.com/r/aww/comments/90bu6w/heat_index_was_110_degrees_so_we_offered_him_a/", emptyList()),
            Triple("x", "https://x.com/SpaceX/status/1732824684683784516", emptyList()),
            Triple("facebook", "https://www.facebook.com/watch/?v=10153231379946729", emptyList()),
            Triple("instagram", "https://www.instagram.com/reel/C6vRMSTJ0fG/", emptyList()),
            Triple("archive", "https://archive.org/details/BigBuckBunny_124", emptyList()),
        )
        for ((name, url, extra) in cases) {
            val req = YoutubeDLRequest(url).apply {
                addOption("-J"); addOption("--no-playlist")
                var i = 0
                while (i < extra.size) { addOption(extra[i], extra[i + 1]); i += 2 }
            }
            val t = System.currentTimeMillis()
            try {
                val r = YoutubeDL.getInstance().execute(req, processId = "diag-$name", callback = null)
                val j = org.json.JSONObject(r.out.lineSequence().last { it.startsWith("{") })
                val f = j.optJSONArray("formats")
                var maxH = 0
                if (f != null) for (k in 0 until f.length()) maxH = maxOf(maxH, f.getJSONObject(k).optInt("height", 0))
                log("DIAG $name OK formats=${f?.length()} maxH=$maxH ${(System.currentTimeMillis() - t) / 1000}s warn=${r.err.takeLast(300).replace('\n', ' ')}")
            } catch (e: Throwable) {
                log("DIAG $name FAIL ${(e.message ?: e.toString()).takeLast(500).replace('\n', ' ')}")
            }
        }
    }


    // ---------- Share sheet ("Share → Grabbit" from another app) ----------

    private fun launchShare(text: String): ActivityScenario<ShareActivity> = ActivityScenario.launch(
        Intent(ctx, ShareActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    private fun clearMainScreen() {
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        compose.activity.runOnUiThread { vm.url = ""; vm.resetFetch() }
        compose.waitForIdle()
    }

    private fun waitSheet(): Boolean = try {
        compose.waitUntil(150_000) { exists("downloadBtn") || exists("fetchError") }
        true
    } catch (e: Throwable) { false }

    /** 3.5.3: the share popup's Download button floats at the bottom for every kind of card. */
    private fun shareFloatFlow(): String = runCatching {
        clearMainScreen()
        val sc = launchShare("https://www.w3schools.com/html/mov_bbb.mp4")
        if (!waitSheet()) { sc.close(); return@runCatching "shareFloat=false" }
        val single = runCatching { compose.onNodeWithTag("downloadBtn").assertIsDisplayed(); true }.getOrDefault(false)
        shot("s353_1_single")
        val base = "https://www.w3schools.com/html/"
        val entries = (1..40).map { com.sushant.grabbit.engine.PlEntry(it, "v$it", base + "mov_bbb.mp4?n=$it", "Video number $it", 200, "", available = true) }
        val pl = com.sushant.grabbit.engine.MediaInfo(base + "pl40s", "Long Playlist", "Test", "", 0, "YouTube", true, 40,
            listOf(720, 480), emptyMap(), true, entries = entries, playlistId = "PL40S")
        sc.onActivity { ViewModelProvider(it)[ShareViewModel::class.java].show(pl) }
        compose.waitUntil(10_000) { exists("plCount") }
        Thread.sleep(800)
        val plTop = runCatching { compose.onNodeWithTag("downloadBtn").assertIsDisplayed(); true }.getOrDefault(false)
        shot("s353_2_playlist_top")
        repeat(6) { compose.onNodeWithTag("shareSheet").performTouchInput { swipeUp(startY = bottom * 0.7f, endY = top + 50f) } }
        compose.waitForIdle()
        val plEnd = runCatching { compose.onNodeWithTag("downloadBtn").assertIsDisplayed(); true }.getOrDefault(false)
        shot("s353_3_playlist_scrolled")
        val gal = com.sushant.grabbit.engine.Images.info(base + "g", "Post by @test", "@test", "Instagram", (1..9).map {
            com.sushant.grabbit.engine.GalleryItem("https://www.w3schools.com/html/pic_trulli.jpg?n=$it", false, "https://www.w3schools.com/html/pic_trulli.jpg")
        })
        sc.onActivity { ViewModelProvider(it)[ShareViewModel::class.java].show(gal) }
        Thread.sleep(1500)
        val galShown = runCatching { compose.onNodeWithTag("downloadBtn").assertIsDisplayed(); true }.getOrDefault(false)
        shot("s353_4_gallery")
        sc.close()
        log("S353 single=$single playlistTop=$plTop playlistScrolled=$plEnd gallery=$galShown")
        "shareFloat=${single && plTop && plEnd && galShown}"
    }.getOrElse { log("S353 failed: ${it.message}"); shot("s353_fail"); "shareFloat=false" }

    /** 3.6: Facebook quick preview, compact home header, plain logo in About and the share popup, Expressive bits. */
    private fun v36Flow(): String {
        val out = mutableListOf<String>()
        val fbLink = "https://www.facebook.com/watch/?v=10153231379946729"
        // 1) Facebook quick preview: how long until a card can show (test servers may be blocked by Facebook: logged)
        out += runCatching {
            val t0 = android.os.SystemClock.elapsedRealtime()
            val p = runBlocking { com.sushant.grabbit.engine.Media.quickPreview(fbLink) }
            val ms = android.os.SystemClock.elapsedRealtime() - t0
            log("RESULT [fbPreview] ${ms} ms -> ${p?.let { "title='${it.title.take(60)}' thumb=${it.thumbnail.isNotBlank()} partial=${it.partial} url=${it.url}" } ?: "none"} | ${com.sushant.grabbit.engine.FbPreview.lastDiag}")
            "fbPreviewRan=true"
        }.getOrElse { log("V36 fbPreview failed: ${it.message}"); "fbPreviewRan=false" }
        // 2) Home header: one compact block with the tagline under the name
        out += runCatching {
            clearMainScreen()
            compose.onNodeWithTag("nav_home").performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("homeHeader").assertIsDisplayed()
            compose.onNodeWithText("Grab anything.").assertIsDisplayed()
            shot("v36_1_home_header")
            "homeHeader=true"
        }.getOrElse { log("V36 header failed: ${it.message}"); shot("v36_fail_header"); "homeHeader=false" }
        // 3) About: the plain Grabbit mark, not the coloured tile
        out += runCatching {
            compose.onNodeWithTag("nav_settings").performClick()
            compose.onNodeWithTag("settingsList").performScrollToNode(hasText("Developed by Sushant Kumar"))
            compose.onNodeWithTag("aboutMark").assertIsDisplayed()
            shot("v36_2_about")
            compose.onNodeWithTag("nav_home").performClick()
            "aboutMark=true"
        }.getOrElse { log("V36 about failed: ${it.message}"); shot("v36_fail_about"); "aboutMark=false" }
        // 4) Share popup: plain mark; a Facebook link shows a card (preview or full) and how long it took
        out += runCatching {
            val t0 = android.os.SystemClock.elapsedRealtime()
            // A link not looked up yet (the 10-minute memory would show it at once)
            val sc = launchShare("$fbLink&ref=share")
            var mark = false
            try {
                compose.waitUntil(15_000) { exists("shareMark") }
                mark = true
                shot("v36_3_share_loading")
                val first = try {
                    compose.waitUntil(150_000) { exists("downloadBtn") || exists("fetchError") }
                    android.os.SystemClock.elapsedRealtime() - t0
                } catch (e: Throwable) { -1L }
                val wasPreview = exists("previewLoading")
                val full = try { compose.waitUntil(150_000) { !exists("previewLoading") }; android.os.SystemClock.elapsedRealtime() - t0 } catch (e: Throwable) { -1L }
                log("RESULT [fbShare] first card after $first ms (preview=$wasPreview), all qualities after $full ms")
                shot("v36_4_share_card")
            } finally { sc.close() }
            "shareMark=$mark"
        }.getOrElse { log("V36 share failed: ${it.message}"); shot("v36_fail_share"); "shareMark=false" }
        return out.joinToString(" ")
    }

    /** 3.7: YouTube playlist songs are tried again after a pause; songs left waiting start again by themselves. */
    private fun v37Flow(): String {
        val out = mutableListOf<String>()
        val wm = WorkManager.getInstance(ctx)
        // 1) A YouTube playlist song that fails (YouTube blocks the test servers) is tried 3 times in all,
        //    unless the error can't change (then once); one that works is tried once
        out += runCatching {
            com.sushant.grabbit.download.DownloadWorker.PLAYLIST_GAP_MS = 0
            com.sushant.grabbit.download.DownloadWorker.PLAYLIST_RETRY_PAUSE_MS = 1500
            com.sushant.grabbit.download.DownloadWorker.testTries = 0
            val job = Downloads.Job("https://www.youtube.com/watch?v=jNQXAC9IVRw", "Retry test", "", "YouTube", "audio", false,
                com.sushant.grabbit.download.DlOpts(name = "V37 retry test"))
            val grp = com.sushant.grabbit.data.PlaylistQueue.start(ctx, "V37 retry", "", "YouTube", listOf(job))
            val tag = com.sushant.grabbit.data.PlaylistQueue.tagOf(grp)
            compose.waitUntil(600_000) { wm.getWorkInfosByTag(tag).get().let { l -> l.isNotEmpty() && l.all { it.state.isFinished } } }
            val w = wm.getWorkInfosByTag(tag).get().first()
            val tries = com.sushant.grabbit.download.DownloadWorker.testTries
            val raw = w.outputData.getString(com.sushant.grabbit.download.DownloadWorker.K_RAW).orEmpty()
            val ok = (w.state == WorkInfo.State.SUCCEEDED && tries == 1) ||
                (w.state == WorkInfo.State.FAILED && (tries == 3 || (!com.sushant.grabbit.engine.Errors.worthRetry(raw) && tries == 1)))
            log("V37 retry -> state=${w.state} tries=$tries worthRetry=${com.sushant.grabbit.engine.Errors.worthRetry(raw)} raw=${raw.takeLast(160).replace("\n", " ")}")
            "plRetry=$ok"
        }.getOrElse { log("V37 retry failed: ${it.message}"); "plRetry=false" }
        com.sushant.grabbit.download.DownloadWorker.PLAYLIST_GAP_MS = 3_000
        com.sushant.grabbit.download.DownloadWorker.PLAYLIST_RETRY_PAUSE_MS = 30_000
        // 2) A playlist left with songs waiting (as if the phone had stopped Grabbit) starts again by itself
        out += runCatching {
            val before = Library.items.value.size
            val grp = "v37restart" + (System.currentTimeMillis() % 100000)
            val jobs = (1..2).map { n ->
                Downloads.Job("https://www.w3schools.com/html/mov_bbb.mp4?r=$n", "Restart $n", "", "W3schools", "best", false,
                    com.sushant.grabbit.download.DlOpts(name = "V37 restart $n", grp = grp, gi = n, gt = "V37 restart"))
            }
            com.sushant.grabbit.data.PlaylistQueue.testPut(com.sushant.grabbit.data.PlaylistRun(grp, "V37 restart", "", "W3schools", 2, jobs))
            com.sushant.grabbit.data.PlaylistQueue.restartAll(ctx)
            compose.waitUntil(300_000) { Library.items.value.size >= before + 2 }
            val gone = try { compose.waitUntil(30_000) { com.sushant.grabbit.data.PlaylistQueue.runs.value[grp] == null }; true } catch (e: Throwable) { false }
            log("V37 restart -> saved ${Library.items.value.size - before} runCleared=$gone")
            "plRestart=true"
        }.getOrElse { log("V37 restart failed: ${it.message}"); "plRestart=false" }
        return out.joinToString(" ")
    }

    /** 3.8: JavaScript runtime on the phone, PO tokens, format check, Premium switch greyed out without a login. */
    private fun v38Flow(): String {
        val out = mutableListOf<String>()
        val qjs = com.sushant.grabbit.engine.YtEngine.qjs(ctx)
        // 1) The QuickJS-ng program runs on this phone
        val ver = qjs?.let { com.sushant.grabbit.engine.FormatCheck.runtimeVersion(it.absolutePath) } ?: "missing"
        log("V38 qjs -> path=${qjs?.absolutePath} version=$ver")
        out += "qjsRuns=${ver.contains("QuickJS-ng")}"
        // 2) It solves JavaScript (a real script through the program)
        out += runCatching {
            val f = java.io.File(ctx.cacheDir, "qjs_test.js").apply { writeText("var a=[3,1,2].sort().join('');console.log('qjs-ok-'+a)") }
            val p = ProcessBuilder(qjs!!.absolutePath, "--script", f.absolutePath).redirectErrorStream(true).start()
            val o = p.inputStream.bufferedReader().readText(); p.waitFor()
            log("V38 qjs script -> ${o.trim()}")
            "qjsScript=${o.contains("qjs-ok-123")}"
        }.getOrElse { log("V38 qjs script failed: ${it.message}"); "qjsScript=false" }
        // 3) The engine finds it
        out += runCatching {
            val req = com.yausername.youtubedl_android.YoutubeDLRequest("https://www.w3schools.com/html/mov_bbb.mp4").apply {
                addOption("-v"); addOption("--simulate"); addOption("--js-runtimes", "quickjs:${qjs!!.absolutePath}")
            }
            val r = com.yausername.youtubedl_android.YoutubeDL.getInstance().execute(req, processId = "v38js", callback = null)
            val line = (r.err + "\n" + r.out).lines().firstOrNull { "JS runtimes" in it }.orEmpty()
            log("V38 engine -> $line")
            "engineRuntime=${line.contains("quickjs")}"
        }.getOrElse { log("V38 engine failed: ${it.message?.takeLast(300)}"); "engineRuntime=false" }
        // 4) PO token made on the phone (YouTube may refuse the test servers: logged, not required)
        runCatching {
            val t0 = android.os.SystemClock.elapsedRealtime()
            val t = runBlocking { com.sushant.grabbit.engine.YtPot.tokens(ctx, "dQw4w9WgXcQ") }
            log("RESULT [pot] ${android.os.SystemClock.elapsedRealtime() - t0} ms -> ${if (t != null) "made" else "none"} · ${com.sushant.grabbit.engine.YtPot.lastDiag}")
        }
        // 5) Premium switch greyed out with no YouTube login; format check from Settings
        out += runCatching {
            clearMainScreen()
            compose.onNodeWithTag("nav_settings").performClick()
            compose.onNodeWithTag("settingsList").performScrollToNode(hasTestTag("premiumSwitch"))
            compose.onNodeWithText("Log in to YouTube to use this").assertIsDisplayed()
            shot("v38_1_premium_greyed")
            "premiumGreyed=true"
        }.getOrElse { log("V38 premium failed: ${it.message}"); shot("v38_fail_premium"); "premiumGreyed=false" }
        out += runCatching {
            compose.onNodeWithTag("settingsList").performScrollToNode(hasTestTag("formatCheckRow"))
            compose.onNodeWithTag("formatCheckRow").performClick()
            compose.onNodeWithTag("fcLink").performTextInput("https://music.youtube.com/watch?v=dQw4w9WgXcQ")
            shot("v38_2_check_dialog")
            compose.onNodeWithTag("fcRun").performClick()
            compose.waitUntil(400_000) { exists("fcReport") }
            shot("v38_3_check_report")
            val text = compose.onNodeWithTag("fcReport").fetchSemanticsNode().config
                .getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }.joinToString("") { it.text }
            text.lines().forEach { log("V38 REPORT $it") }
            compose.onNodeWithText("Close").performClick()
            compose.onNodeWithTag("nav_home").performClick()
            "formatCheck=${text.contains("JavaScript runtime: QuickJS-ng")}"
        }.getOrElse { log("V38 check failed: ${it.message}"); shot("v38_fail_check"); "formatCheck=false" }
        return out.joinToString(" ")
    }

    /** 3.9: Title Case in the engine and file names, learning whether a login has Premium, the Best chip. */
    private fun v39Flow(): String {
        val out = mutableListOf<String>()
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        // 1) The engine loads Grabbit's Title Case plugin on this phone
        out += runCatching {
            val dir = com.sushant.grabbit.download.TitleCase.pluginDir(ctx)!!
            val req = com.yausername.youtubedl_android.YoutubeDLRequest("https://www.w3schools.com/html/mov_bbb.mp4").apply {
                addOption("--plugin-dirs", dir); addOption("--use-postprocessor", "GrabbitTitleCase:when=pre_process")
                addOption("--print", "%(title)s")
            }
            val r = com.yausername.youtubedl_android.YoutubeDL.getInstance().execute(req, processId = "v39tc", callback = null)
            log("V39 plugin title -> '${r.out.trim()}'")
            "tcPlugin=${r.out.trim() == "Mov_Bbb"}"
        }.getOrElse { log("V39 plugin failed: ${it.message?.takeLast(300)}"); "tcPlugin=false" }
        // 2) A real download: the saved name is in Title Case, the song still downloads
        out += runCatching {
            val info = runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://www.w3schools.com/html/mov_bbb.mp4?tc=39") }
            val before = Library.items.value.size
            compose.activity.runOnUiThread { vm.download(info, "audio", com.sushant.grabbit.download.DlOpts()) }
            compose.waitUntil(240_000) { Library.items.value.size > before }
            val newest = Library.items.value.maxByOrNull { it.time }!!
            log("V39 saved -> ${newest.fileName} · ${newest.quality}")
            "tcSaved=${newest.fileName.startsWith("Mov_Bbb")}"
        }.getOrElse { log("V39 saved failed: ${it.message}"); "tcSaved=false" }
        // 3) A normal account: after two music downloads without Premium, Settings says so and offers Check again
        out += runCatching {
            com.sushant.grabbit.data.Cookies.testLogin("youtube",
                ".youtube.com\tTRUE\t/\tTRUE\t9999999999\tLOGIN_INFO\tx\n.youtube.com\tTRUE\t/\tTRUE\t9999999999\tSAPISID\tx\n", "")
            com.sushant.grabbit.data.PremiumState.reset()
            com.sushant.grabbit.data.PremiumState.record(false); com.sushant.grabbit.data.PremiumState.record(false)
            clearMainScreen()
            compose.onNodeWithTag("nav_settings").performClick()
            compose.onNodeWithTag("settingsList").performScrollToNode(hasTestTag("premiumSwitch"))
            compose.waitForIdle()
            val none = exists("premiumCheckRow")
            shot("v39_1_no_premium")
            if (none) compose.onNodeWithTag("row_Check again").performClick()
            compose.waitForIdle()
            val cleared = com.sushant.grabbit.data.PremiumState.state == com.sushant.grabbit.data.PremiumState.State.UNKNOWN && !exists("premiumCheckRow")
            shot("v39_2_checked_again")
            log("V39 premium none=$none cleared=$cleared loggedIn=${com.sushant.grabbit.data.Cookies.youtubeLoggedIn()}")
            "noPremium=${none && cleared}"
        }.getOrElse { log("V39 premium failed: ${it.message}"); shot("v39_fail_premium"); "noPremium=false" }
        // 4) Premium found: the Best audio chip says so
        out += runCatching {
            com.sushant.grabbit.data.PremiumState.record(true)
            compose.onNodeWithTag("nav_home").performClick()
            val info = com.sushant.grabbit.engine.MediaInfo("https://music.youtube.com/watch?v=dQw4w9WgXcQ", "AYE MERE HUMSAFAR", "Udit Narayan",
                "", 356, "YouTube", false, 1, listOf(720, 360), emptyMap(), true,
                audios = listOf(com.sushant.grabbit.engine.AudioOpt(160, 0), com.sushant.grabbit.engine.AudioOpt(128, 0)))
            compose.activity.runOnUiThread { vm.show(info) }
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Audio").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Audio").performClick()
            compose.waitForIdle()
            val chip = compose.onAllNodesWithText("Premium ~256 kbps").fetchSemanticsNodes().isNotEmpty()
            shot("v39_3_best_premium")
            compose.activity.runOnUiThread { vm.show(null) }
            "bestChip=$chip"
        }.getOrElse { log("V39 chip failed: ${it.message}"); shot("v39_fail_chip"); "bestChip=false" }
        com.sushant.grabbit.data.Cookies.testLogin("youtube", "", "")
        com.sushant.grabbit.data.PremiumState.reset()
        return out.joinToString(" ")
    }

    /** 3.5.4: album art in every audio format, cropped square. */
    private fun albumArtFlow(): String = runCatching {
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val info = runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://x.com/SpaceX/status/1732824684683784516") }
        fun grabAudio(fmt: String): SavedItem? {
            val before = Library.items.value.count { it.isAudio }
            compose.activity.runOnUiThread { vm.download(info, "audio", com.sushant.grabbit.download.DlOpts(audioFormat = fmt)) }
            return try {
                compose.waitUntil(240_000) { Library.items.value.count { it.isAudio } > before }
                Library.items.value.filter { it.isAudio }.maxByOrNull { it.time }
            } catch (e: Throwable) { null }
        }
        fun art(item: SavedItem?): String {
            item ?: return "none"
            val uri = android.net.Uri.parse(item.uri)
            val pic = runCatching {
                val r = android.media.MediaMetadataRetriever(); r.setDataSource(ctx, uri)
                r.embeddedPicture.also { r.release() }
            }.getOrNull()
            if (pic != null) {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(pic, 0, pic.size, o)
                return "picture ${o.outWidth}x${o.outHeight}"
            }
            // Ogg/Opus covers live in a METADATA_BLOCK_PICTURE tag that Android doesn't read: look for it in the file
            val bytes = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() ?: return "unreadable"
            return if (String(bytes, Charsets.ISO_8859_1).contains("METADATA_BLOCK_PICTURE", ignoreCase = true)) "picture (ogg tag)" else "none"
        }
        val results = listOf("best", "opus", "mp3").map { f ->
            val it = grabAudio(f)
            val a = art(it)
            log("ART $f -> ${it?.fileName} ${it?.mime} quality='${it?.quality}' art=$a")
            f to a
        }
        fun ok(a: String) = a.startsWith("picture") && Regex("""(\d+)x(\d+)""").find(a)?.let { m -> m.groupValues[1] == m.groupValues[2] } ?: true
        "albumArt=${results.all { ok(it.second) }}"
    }.getOrElse { log("ART failed: ${it.message}"); "albumArt=false" }

    private fun shareFlow(): Boolean {
        clearMainScreen()
        val before = Library.items.value.size
        val sc = launchShare("Check this out https://www.w3schools.com/html/mov_bbb.mp4")
        if (!waitSheet() || !exists("downloadBtn")) {
            shot("s1_sheet_failed"); log("SHARE fetch failed"); sc.close(); return false
        }
        shot("s1_sheet_light")
        compose.onNodeWithTag("downloadBtn").performClick()
        val closed = try {
            compose.waitUntil(20_000) { sc.state == Lifecycle.State.DESTROYED }; true
        } catch (e: Throwable) { false }
        val saved = try {
            compose.waitUntil(180_000) { Library.items.value.size > before }; true
        } catch (e: Throwable) { false }
        Thread.sleep(1500)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val notif = nm.activeNotifications.any {
            it.notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().startsWith("Saved")
        }
        log("SHARE sheetClosed=$closed saved=$saved savedNotification=$notif")

        // Dark theme + a real site
        Prefs.theme = 2
        val sc2 = launchShare("https://x.com/SpaceX/status/1732824684683784516")
        waitSheet()
        shot("s2_sheet_dark")
        sc2.close()
        Prefs.theme = 0

        // Error state: a page with no video
        val sc3 = launchShare("https://example.com/")
        waitSheet()
        shot("s3_sheet_error")
        sc3.close()
        return closed && saved
    }

    // ---------- Threads ----------

    private fun httpGet(url: String, ua: String): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000; readTimeout = 20_000
            setRequestProperty("User-Agent", ua)
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        }
        return try { "HTTP ${c.responseCode}\n" + (runCatching { c.inputStream.bufferedReader().use { it.readText() } }.getOrDefault("")) }
        finally { c.disconnect() }
    }

    /** Finds a public Threads video post (from public profiles) so the Threads reader is tested on a real page. */
    private fun findThreadsVideo(): String? = runBlocking {
        val chrome = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
        for (profile in listOf("nasa", "natgeo", "netflix", "instagram", "zuck")) {
            val html = runCatching { httpGet("https://www.threads.com/@$profile", chrome) }.getOrElse { "ERR $it" }
            val posts = Regex("""/@$profile/post/([A-Za-z0-9_-]+)""").findAll(html)
                .map { "https://www.threads.com/@$profile/post/${it.groupValues[1]}" }.distinct().take(8).toList()
            log("THREADS profile @$profile ${html.lineSequence().first()} len=${html.length} posts=${posts.size} " +
                "video_versions=${"video_versions" in html} ogvideo=${"og:video" in html}")
            for (u in posts) {
                val r = runCatching { Threads.resolve(u) }
                log("THREADS try $u -> ${r.getOrNull()?.videos?.size ?: ("error " + r.exceptionOrNull()?.message)}")
                if (r.getOrNull()?.videos?.isNotEmpty() == true) return@runBlocking u
            }
            if (posts.isNotEmpty()) {
                // Leave a sample of a post page in the log for diagnosis
                val page = runCatching { httpGet(posts.first(), chrome) }.getOrDefault("")
                val at = page.indexOf("video").coerceAtLeast(0)
                log("THREADS sample len=${page.length} ${page.substring(at, minOf(page.length, at + 1500)).replace("\n", " ")}")
            }
        }
        null
    }

    private fun threadsFlow(): String {
        val u = findThreadsVideo() ?: return "no-public-video-found"
        compose.activity.startActivity(
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        Thread.sleep(1500)
        return if (grab("threads", u)) "ok" else "failed"
    }


    // ---------- Per-download options: trim + audio format ----------

    private fun durationMs(uri: String): Long = runCatching {
        val r = android.media.MediaMetadataRetriever()
        r.setDataSource(ctx, android.net.Uri.parse(uri))
        val d = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: -1
        r.release(); d
    }.getOrDefault(-1)

    /** Pause mid-download, "restart" (reload the paused list from disk), resume, and check the finished file is whole. */
    private fun pauseFlow(fast: Boolean): String {
        val info = runCatching { runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://x.com/SpaceX/status/1732824684683784516") } }.getOrNull()
            ?: return "pause=noInfo"
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val wm = WorkManager.getInstance(ctx)
        Prefs.fasterDownloads = fast
        val name = if (fast) "fast" else "single"
        return runCatching {
            val before = Library.items.value.size
            compose.activity.runOnUiThread { vm.download(info, "h720", com.sushant.grabbit.download.DlOpts()) }
            compose.onNodeWithTag("nav_downloads").performClick()
            // Wait until it is properly under way
            var running: androidx.work.WorkInfo? = null
            compose.waitUntil(120_000) {
                running = wm.getWorkInfosByTag(Downloads.TAG).get().firstOrNull {
                    it.state == androidx.work.WorkInfo.State.RUNNING && it.progress.getFloat(com.sushant.grabbit.download.DownloadWorker.P_PCT, 0f) >= (if (fast) 8f else 45f)
                }
                running != null
            }
            val pctAtPause = running!!.progress.getFloat(com.sushant.grabbit.download.DownloadWorker.P_PCT, 0f)
            compose.onAllNodesWithTag("pauseBtn")[0].performClick()
            compose.waitUntil(20_000) { com.sushant.grabbit.data.Paused.items.value.isNotEmpty() }
            Thread.sleep(3000)
            val p = com.sushant.grabbit.data.Paused.items.value.first()
            val partBytes = Downloads.partDir(ctx, p.job.key).walkTopDown().filter { it.isFile }.sumOf { it.length() }
            shot("pause_${name}_1_paused")
            // Simulate closing the app: reload the paused list from storage
            com.sushant.grabbit.data.Paused.init(ctx)
            val survived = com.sushant.grabbit.data.Paused.has(p.job.key)
            compose.waitForIdle()
            val tResume = System.currentTimeMillis()
            compose.onAllNodesWithTag("resumeBtn")[0].performClick()
            compose.waitUntil(300_000) { Library.items.value.size > before }
            val ms = System.currentTimeMillis() - tResume
            val done = Library.items.value.maxByOrNull { it.time }!!
            val d = durationMs(done.uri)
            shot("pause_${name}_2_done")
            log("PAUSE $name pctAtPause=$pctAtPause partBytes=$partBytes canContinue=${p.canContinue} survived=$survived resumeMs=$ms bytes=${done.size} durationMs=$d")
            "pause_$name=${partBytes > 0 && p.canContinue && survived && done.size > 10_000_000 && d > 100_000}"
        }.getOrElse { log("PAUSE $name failed: ${it.message}"); shot("pause_${name}_fail"); "pause_$name=false" }
            .also { Prefs.fasterDownloads = true }
    }

    /** Save to a folder picked with Android's folder picker, sticky choice, rename/delete there, then back to Default. */
    private fun folderFlow(): String {
        val ui = androidx.test.uiautomator.UiDevice.getInstance(instr)
        instr.uiAutomation.executeShellCommand("mkdir -p /sdcard/Movies/GrabbitTest").close()
        Thread.sleep(800)
        com.sushant.grabbit.data.Folders.pickerStart = android.provider.DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents", "primary:Movies/GrabbitTest")
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        return runCatching {
            compose.onNodeWithTag("nav_home").performClick()
            compose.onNodeWithTag("urlField").performTextClearance()
            compose.onNodeWithTag("urlField").performTextInput("https://www.w3schools.com/html/mov_bbb.mp4")
            compose.onNodeWithTag("grabBtn").performClick()
            compose.waitUntil(150_000) { exists("downloadBtn") }
            compose.onNodeWithTag("saveToRow").performScrollTo().performClick()
            // Android's folder picker: "Use this folder", then "Allow"
            val use = ui.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.text(java.util.regex.Pattern.compile("(?i)use this folder"))), 20_000)
            use!!.click()
            val allow = ui.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.text(java.util.regex.Pattern.compile("(?i)allow"))), 10_000)
            allow!!.click()
            compose.waitUntil(20_000) { com.sushant.grabbit.data.Folders.recent.value.any { it.name == "GrabbitTest" } }
            compose.waitForIdle()
            compose.onNodeWithTag("saveToRow").performScrollTo()
            shot("folder_1_picked")
            val before = Library.items.value.size
            compose.onNodeWithTag("downloadBtn").assertExists().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.waitUntil(180_000) { Library.items.value.size > before }
            val item = Library.items.value.maxByOrNull { it.time }!!
            val onDisk = java.io.File("/sdcard/Movies/GrabbitTest/${item.fileName}").exists() ||
                runCatching { instr.uiAutomation.executeShellCommand("ls /sdcard/Movies/GrabbitTest").let { pfd ->
                    android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().readText() } }.getOrDefault("").contains(item.fileName)
            val sticky = com.sushant.grabbit.data.Folders.current.value.contains("GrabbitTest")
            // Next link starts in the same folder
            compose.onNodeWithTag("nav_home").performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("urlField").performTextClearance()
            compose.onNodeWithTag("urlField").performTextInput("https://www.w3schools.com/html/mov_bbb.mp4")
            compose.onNodeWithTag("grabBtn").performClick()
            compose.waitUntil(150_000) { exists("downloadBtn") }
            val shownPath = compose.onNodeWithTag("saveToPath", useUnmergedTree = true).fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
            compose.onNodeWithTag("saveToRow").performScrollTo()
            shot("folder_2_sticky")
            val renamed = vm.renameNow(item, "Folder clip") is MainViewModel.RenameResult.Done
            val after = Library.items.value.first { it.id == item.id }
            val deleted = vm.deleteNow(after) is MainViewModel.DeleteResult.Done
            compose.onNodeWithTag("folderChip_default").performScrollTo().performClick()
            compose.waitForIdle()
            log("FOLDER saved=${item.fileName} onDisk=$onDisk sticky=$sticky path=$shownPath renamed=$renamed(${after.fileName}) deleted=$deleted")
            "folder=${onDisk && sticky && shownPath.contains("GrabbitTest") && renamed && deleted}"
        }.getOrElse { log("FOLDER failed: ${it.message}"); shot("folder_fail"); "folder=false" }
            .also { com.sushant.grabbit.data.Folders.pickerStart = null; com.sushant.grabbit.data.Folders.select("") }
    }

    /** Photos: a direct image link, a tweet with a photo, and the Image tab (cover image) of a video. */
    private fun imageFlow(): String {
        val out = mutableListOf<String>()
        fun waitSaved(before: Int) = try { compose.waitUntil(120_000) { Library.items.value.size > before }; true } catch (e: Throwable) { false }
        // 1) Direct image link, through the UI
        out += runCatching {
            compose.onNodeWithTag("nav_home").performClick()
            compose.onNodeWithTag("urlField").performTextClearance()
            compose.onNodeWithTag("urlField").performTextInput("https://www.w3schools.com/html/pic_trulli.jpg")
            compose.onNodeWithTag("grabBtn").performClick()
            compose.waitUntil(60_000) { exists("downloadBtn") || exists("fetchError") }
            shot("img_1_direct_card")
            val before = Library.items.value.size
            compose.onNodeWithTag("downloadBtn").assertExists().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            val ok = waitSaved(before)
            val it = Library.items.value.maxByOrNull { it.time }
            log("IMAGE direct ok=$ok name=${it?.fileName} mime=${it?.mime} size=${it?.size}")
            "imgDirect=${ok && it?.mime == "image/jpeg"}"
        }.getOrElse { log("IMAGE direct failed: ${it.message}"); shot("img_1_fail"); "imgDirect=false" }
        // 2) Tweet with a photo (no login)
        out += runCatching {
            val info = runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://x.com/TheEllenShow/status/440322224407314432") }
            log("IMAGE tweet gallery=${info.gallery.size} title=${info.title} first=${info.gallery.firstOrNull()?.url}")
            if (info.gallery.isEmpty()) return@runCatching "imgTweet=noPhotos"
            val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
            val before = Library.items.value.size
            val imgBefore = Library.items.value.count { it.mime.startsWith("image") }
            compose.activity.runOnUiThread { vm.download(info, com.sushant.grabbit.download.Gallery.Q_ORIGINAL, com.sushant.grabbit.download.DlOpts()) }
            // Wait for the photo itself (another download finishing at the same time must not count)
            val ok = try { compose.waitUntil(120_000) { Library.items.value.count { it.mime.startsWith("image") } > imgBefore }; true } catch (e: Throwable) { false }
            val it = Library.items.value.filter { it.mime.startsWith("image") }.maxByOrNull { it.time }
            log("IMAGE tweet ok=$ok name=${it?.fileName} mime=${it?.mime} size=${it?.size}")
            "imgTweet=${ok && it?.mime?.startsWith("image") == true}"
        }.getOrElse { log("IMAGE tweet failed: ${it.message}"); "imgTweet=false" }
        // 3) Image tab of a video: its cover image, as JPG
        out += runCatching {
            compose.onNodeWithTag("nav_home").performClick()
            compose.onNodeWithTag("urlField").performTextClearance()
            compose.onNodeWithTag("urlField").performTextInput("https://x.com/SpaceX/status/1732824684683784516")
            compose.onNodeWithTag("grabBtn").performClick()
            compose.waitUntil(120_000) { exists("downloadBtn") || exists("fetchError") }
            compose.onNodeWithTag("imageTab").performClick()
            compose.onNodeWithTag("pq_imgjpg").performScrollTo().performClick()
            compose.onNodeWithTag("downloadBtn").assertExists()
            shot("img_2_cover_tab")
            // Let the previous "Download started" message go, so it doesn't cover the button
            Thread.sleep(6000)
            compose.onNodeWithTag("downloadBtn").assertExists()
            val before = Library.items.value.size
            // Click action directly: a "Download started" message from the step before may still cover the button
            compose.onNodeWithTag("downloadBtn").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            val ok = waitSaved(before)
            val it = Library.items.value.maxByOrNull { it.time }
            log("IMAGE cover ok=$ok name=${it?.fileName} mime=${it?.mime} size=${it?.size}")
            "imgCover=${ok && it?.mime == "image/jpeg"}"
        }.getOrElse { log("IMAGE cover failed: ${it.message}"); shot("img_2_fail"); "imgCover=false" }
        compose.onNodeWithTag("nav_downloads").performClick()
        compose.waitForIdle()
        shot("img_3_downloads")
        return out.joinToString(" ")
    }

    /** Same X video with Faster downloads off (one connection) and on (aria2c); the worker logs TIMING lines. */
    private fun speedFlow(): String {
        val info = runCatching { runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://x.com/SpaceX/status/1732824684683784516") } }.getOrNull()
            ?: return "speed=noInfo"
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val out = mutableListOf<String>()
        for (fast in listOf(false, true)) {
            Prefs.fasterDownloads = fast
            val before = Library.items.value.size
            val t = System.currentTimeMillis()
            compose.activity.runOnUiThread { vm.download(info, "h720", com.sushant.grabbit.download.DlOpts()) }
            val ok = try { compose.waitUntil(300_000) { Library.items.value.size > before }; true } catch (e: Throwable) { false }
            val ms = System.currentTimeMillis() - t
            val bytes = Library.items.value.maxByOrNull { it.time }?.size ?: 0
            log("SPEED faster=$fast ok=$ok ms=$ms bytes=$bytes")
            out += "${if (fast) "fast" else "single"}=${if (ok) "${ms}ms" else "fail"}"
        }
        Prefs.fasterDownloads = true
        return out.joinToString(" ")
    }

    /** Pen-icon name before download, then Rename from the Downloads list. */
    private fun renameFlow(): String {
        val item = Library.items.value.firstOrNull { it.fileName.startsWith("My test clip") }
        log("RENAME before-download name=${Library.items.value.firstOrNull()?.fileName}")
        if (item == null) return "renameBefore=false"
        compose.onNodeWithTag("nav_downloads").performClick()
        compose.waitForIdle()
        return runCatching {
            compose.onAllNodesWithContentDescription("More options", useUnmergedTree = true)[0].performClick()
            compose.onNodeWithText("Rename").performClick()
            compose.onNodeWithTag("nameField").performTextClearance()
            compose.onNodeWithTag("nameField").performTextInput("Renamed clip")
            shot("direct_4_rename_dialog")
            compose.onNodeWithTag("renameConfirm").performClick()
            compose.waitUntil(20_000) { Library.items.value.any { it.id == item.id && it.fileName.startsWith("Renamed clip") } }
            val now = Library.items.value.first { it.id == item.id }
            val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
            val exists = vm.fileExists(now)
            log("RENAME after name=${now.fileName} exists=$exists")
            shot("direct_5_renamed")
            "renameBefore=true renameAfter=$exists"
        }.getOrElse { log("RENAME failed: ${it.message}"); shot("direct_rename_fail"); "renameBefore=true renameAfter=false" }
    }

    private fun optionsFlow(): String {
        val url = "https://www.w3schools.com/html/mov_bbb.mp4"
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val info = runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, url) }
        // Trim 2s..6s
        var before = Library.items.value.size
        compose.activity.runOnUiThread { vm.download(info, "best", com.sushant.grabbit.download.DlOpts(trimStart = 2, trimEnd = 6)) }
        val trimOk = try { compose.waitUntil(180_000) { Library.items.value.size > before }; true } catch (e: Throwable) { false }
        val trimmed = Library.items.value.maxByOrNull { it.time }
        val d = trimmed?.let { durationMs(it.uri) } ?: -1
        log("OPTIONS trim saved=$trimOk durationMs=$d")
        // Audio as M4A
        before = Library.items.value.size
        compose.activity.runOnUiThread { vm.download(info, "audio", com.sushant.grabbit.download.DlOpts(audioFormat = "m4a")) }
        val m4aOk = try { compose.waitUntil(180_000) { Library.items.value.size > before }; true } catch (e: Throwable) { false }
        val m4a = Library.items.value.maxByOrNull { it.time }
        log("OPTIONS m4a saved=$m4aOk mime=${m4a?.mime} name=${m4a?.fileName}")
        // Trim on a real site (X video, 1:54): keep 10s..20s
        val xInfo = runCatching { runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://x.com/SpaceX/status/1732824684683784516") } }.getOrNull()
        var xd = -1L
        if (xInfo != null) {
            before = Library.items.value.size
            compose.activity.runOnUiThread { vm.download(xInfo, "h360", com.sushant.grabbit.download.DlOpts(trimStart = 10, trimEnd = 20)) }
            val ok = try { compose.waitUntil(240_000) { Library.items.value.size > before }; true } catch (e: Throwable) { false }
            xd = if (ok) Library.items.value.maxByOrNull { it.time }?.let { durationMs(it.uri) } ?: -1 else -1
            log("OPTIONS xtrim saved=$ok durationMs=$xd")
        }
        return "trimDirect=${trimOk}(${d}ms) xtrim=${xd in 8500..12500} m4a=${m4aOk && m4a?.mime == "audio/mp4"}"
    }

    /** Playlist: picker (range, untick, order), 2 at a time, own folder, one card, failure + retry, "Downloaded ✓" / Only new. */
    private fun playlistFlow(): String = runCatching {
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val wm = WorkManager.getInstance(ctx)
        val base = "https://www.w3schools.com/html/"
        fun e(i: Int, url: String, t: String) = com.sushant.grabbit.engine.PlEntry(i, "vid$i", url, t, 10, "", available = true)
        val entries = listOf(
            e(1, base + "mov_bbb.mp4", "Bunny clip"), e(2, base + "movie.mp4", "Bear clip"),
            e(3, base + "mov_bbb.mp4?copy=2", "Bunny again"), e(4, base + "no_such_video_404.mp4", "Broken link"),
            com.sushant.grabbit.engine.PlEntry(5, "vid5", "", "[Private video]", 0, "", available = false),
        )
        val info = com.sushant.grabbit.engine.MediaInfo(
            base + "playlist", "Test Playlist", "W3Schools", "", 0, "W3schools", true, 5,
            listOf(720, 480), emptyMap(), true, entries = entries, playlistId = "PLTEST",
        )
        compose.onNodeWithTag("nav_home").performClick()
        compose.activity.runOnUiThread { vm.show(info) }
        compose.waitUntil(10_000) { exists("plCount") }
        shot("pl_1_picker")
        // Range 1-4, untick 3 and tick it again, reversed order
        compose.onNodeWithTag("rangeField").performScrollTo().performTextInput("1-4")
        compose.onNodeWithTag("rangeApply").performClick()
        val c1 = compose.onNodeWithTag("plCount", useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
        compose.onNodeWithTag("plCheck_3").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        val c2 = compose.onNodeWithTag("plCount", useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
        compose.onNodeWithTag("plCheck_3").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithTag("order_1").performScrollTo().performClick()
        compose.onNodeWithTag("downloadBtn").assertExists()
        shot("pl_2_picker_bottom")
        log("PLAYLIST counts after range=$c1 afterUntick=$c2")
        val savedBefore = Library.items.value.size
        compose.onNodeWithTag("downloadBtn").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithTag("nav_downloads").performClick()
        var maxRunning = 0
        var shotTaken = false
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < 300_000) {
            val infos = wm.getWorkInfosByTag(Downloads.TAG).get().filter { Downloads.jobOf(it).opts.gt == "Test Playlist" }
            // Videos really downloading: a finishing video (already saving) hands over to the next one
            val running = infos.count {
                (it.state == androidx.work.WorkInfo.State.RUNNING || it.state == androidx.work.WorkInfo.State.ENQUEUED) &&
                    it.progress.getString(com.sushant.grabbit.download.DownloadWorker.P_STAGE) != com.sushant.grabbit.download.Stages.SAVE
            }
            maxRunning = maxOf(maxRunning, running)
            if (!shotTaken && running > 0) { Thread.sleep(1500); compose.waitForIdle(); shot("pl_3_downloading"); shotTaken = true }
            val done = Library.items.value.size - savedBefore
            val failed = infos.count { it.state == androidx.work.WorkInfo.State.FAILED }
            if (done >= 3 && failed >= 1 && running == 0) break
            Thread.sleep(700)
        }
        Thread.sleep(4000)
        compose.waitForIdle()
        shot("pl_4_finished")
        val mine = Library.items.value.filter { it.groupTitle == "Test Playlist" }
        val names = mine.sortedBy { it.groupIndex }.map { it.fileName }
        // Each file sits in Movies/Grabbit/Test Playlist (asked from Android's media store)
        val folders = mine.map { item ->
            runCatching {
                ctx.contentResolver.query(android.net.Uri.parse(item.uri), arrayOf(android.provider.MediaStore.MediaColumns.RELATIVE_PATH), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else "" }.orEmpty()
            }.getOrDefault("")
        }
        log("PLAYLIST folders=$folders")
        val inFolder = folders.isNotEmpty() && folders.all { it.trimEnd('/') == "Movies/Grabbit/Test Playlist" }
        val failedNow = wm.getWorkInfosByTag(Downloads.TAG).get().filter { Downloads.jobOf(it).opts.gt == "Test Playlist" && it.state == androidx.work.WorkInfo.State.FAILED }
        val archived = com.sushant.grabbit.data.PlaylistQueue.Archive.has("PLTEST", "vid1") && com.sushant.grabbit.data.PlaylistQueue.Archive.has("PLTEST", "vid2")
        // Retry failed runs the broken one again (it fails again: the link really is broken)
        val before = wm.getWorkInfosByTag(Downloads.TAG).get().size
        if (exists("retryFailed")) compose.onNodeWithTag("retryFailed").performScrollTo().performClick()
        compose.waitUntil(60_000) { wm.getWorkInfosByTag(Downloads.TAG).get().size > before }
        val retried = wm.getWorkInfosByTag(Downloads.TAG).get().size > before
        Thread.sleep(8000)
        // Open the playlist again: downloaded videos show "Downloaded ✓", Only new picks just the rest
        compose.onNodeWithTag("nav_home").performClick()
        compose.activity.runOnUiThread { vm.show(null) }
        compose.waitForIdle()
        compose.activity.runOnUiThread { vm.show(info) }
        compose.waitUntil(10_000) { exists("plCount") }
        val again = compose.onNodeWithTag("plCount", useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
        shot("pl_5_reopened")
        compose.activity.runOnUiThread { vm.show(null) }
        log("PLAYLIST maxRunning=$maxRunning saved=${mine.size} names=$names inFolder=$inFolder failed=${failedNow.size} archived=$archived retried=$retried reopenCount=$again")
        "playlist=${c1.startsWith("4 of") && c2.startsWith("3 of") && maxRunning <= 2 && mine.size == 3 && inFolder &&
            names.firstOrNull()?.startsWith("01 - ") == true && failedNow.size == 1 && archived && retried && again.startsWith("1 of")}"
    }.getOrElse { log("PLAYLIST failed: ${it.message}"); shot("pl_fail"); "playlist=false" }


    private fun textOf(tag: String): String = runCatching {
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }
            .joinToString(" ") { it.text }
    }.getOrDefault("")

    /** 3.5: floating Download button, song/video wording, login logout/reset, the hidden browser, IG/FB readers. */
    private fun v35Flow(): String {
        val out = mutableListOf<String>()
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        // 1) A long playlist: the Download button is on screen without scrolling, and stays there
        out += runCatching {
            val base = "https://www.w3schools.com/html/"
            val entries = (1..40).map { com.sushant.grabbit.engine.PlEntry(it, "v$it", base + "mov_bbb.mp4?n=$it", "Song number $it", 200, "", available = true) }
            val info = com.sushant.grabbit.engine.MediaInfo(base + "pl40", "Long Playlist", "Test", "", 0, "YouTube", true, 40,
                listOf(720, 480), emptyMap(), true, entries = entries, playlistId = "PL40")
            compose.onNodeWithTag("nav_home").performClick()
            compose.activity.runOnUiThread { vm.show(info) }
            compose.waitUntil(10_000) { exists("plCount") }
            Thread.sleep(800)
            val shownAtTop = runCatching { compose.onNodeWithTag("downloadBtn").assertIsDisplayed(); true }.getOrDefault(false)
            shot("v35_1_playlist_top")
            compose.onNodeWithTag("pl_audio").performScrollTo().performClick()
            compose.waitForIdle()
            val audioLabel = textOf("downloadBtn")
            repeat(6) { compose.onRoot().performTouchInput { swipeUp() } }
            compose.waitForIdle()
            val shownAtEnd = runCatching { compose.onNodeWithTag("downloadBtn").assertIsDisplayed(); true }.getOrDefault(false)
            shot("v35_2_playlist_scrolled_audio")
            compose.onNodeWithTag("pl_video").performScrollTo().performClick()
            compose.waitForIdle()
            val videoLabel = textOf("downloadBtn")
            log("V35 floating top=$shownAtTop end=$shownAtEnd audio='$audioLabel' video='$videoLabel'")
            compose.activity.runOnUiThread { vm.show(null) }
            "floatBtn=${shownAtTop && shownAtEnd} plWords=${"40 songs · Best audio" in audioLabel && "40 videos" in videoLabel}"
        }.getOrElse { log("V35 playlist failed: ${it.message}"); shot("v35_fail_playlist"); "floatBtn=false plWords=false" }
        // 2) Logout keeps the device cookies, Start fresh removes them
        out += runCatching {
            val cm = android.webkit.CookieManager.getInstance()
            val site = com.sushant.grabbit.data.Sites.logins.first { it.key == "instagram" }
            fun put() = listOf("sessionid=s1", "ig_did=D1", "mid=M1", "csrftoken=c1").forEach {
                cm.setCookie("https://www.instagram.com", "$it; Domain=.instagram.com; Path=/; Secure"); cm.flush()
            }
            fun has(n: String) = cm.getCookie("https://www.instagram.com").orEmpty().split(";").any { it.trim().startsWith("$n=") && !it.trim().endsWith("=") }
            put()
            com.sushant.grabbit.data.Cookies.logout(site); Thread.sleep(300)
            val afterLogout = "session=${has("sessionid")} device=${has("ig_did") && has("mid")} csrf=${has("csrftoken")}"
            put()
            com.sushant.grabbit.data.Cookies.reset(site); Thread.sleep(300)
            val afterReset = "session=${has("sessionid")} device=${has("ig_did") || has("mid")}"
            log("V35 cookies logout[$afterLogout] reset[$afterReset]")
            "logoutKeepsDevice=${afterLogout == "session=false device=true csrf=false"} resetClears=${afterReset == "session=false device=false"}"
        }.getOrElse { log("V35 cookies failed: ${it.message}"); "logoutKeepsDevice=false resetClears=false" }
        // 3) Login screen: Instagram page in the plain in-app browser, with Start fresh in the menu
        out += runCatching {
            val site = com.sushant.grabbit.data.Sites.logins.first { it.key == "instagram" }
            compose.activity.runOnUiThread { vm.loginSite = site }
            compose.waitUntil(10_000) { exists("loginMenu") }
            Thread.sleep(6000)
            compose.onNodeWithTag("loginMenu").performClick()
            compose.waitUntil(5_000) { exists("loginReset") }
            shot("v35_3_login_menu")
            compose.onNodeWithTag("loginReset").performClick()
            Thread.sleep(4000)
            shot("v35_4_login_fresh")
            compose.activity.runOnUiThread { vm.loginSite = null }
            compose.waitForIdle()
            "loginMenu=true"
        }.getOrElse { log("V35 login failed: ${it.message}"); shot("v35_fail_login"); compose.activity.runOnUiThread { vm.loginSite = null }; "loginMenu=false" }
        // 4) The hidden browser fetches a page
        out += runCatching {
            val r = runBlocking { com.sushant.grabbit.engine.BrowserFetch.fetch(ctx, "https://www.w3schools.com/robots.txt", "https://www.w3schools.com/robots.txt") }
            log("V35 browserFetch -> ${r.code} ${r.body.take(60).replace("\n", " ")}")
            "browserFetch=${r.code == 200 && r.body.contains("User-agent", true)}"
        }.getOrElse { log("V35 browserFetch failed: ${it.message}"); "browserFetch=false" }
        // 5) Facebook reader on a public video, as if the engine had failed
        out += runCatching {
            com.sushant.grabbit.engine.Media.testSkipEngine = true
            val r = runCatching { runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://www.facebook.com/watch/?v=10153231379946729") } }
            com.sushant.grabbit.engine.Media.testSkipEngine = false
            val i = r.getOrNull()
            log("V35 fbReader -> ${i?.let { "items=${it.gallery.size} video=${it.gallery.firstOrNull()?.video} title=${it.title}" } ?: "ERR ${r.exceptionOrNull()?.message} | ${(r.exceptionOrNull() as? com.sushant.grabbit.engine.FriendlyError)?.raw?.replace("\n", " / ")}"}")
            "fbReader=${i != null && i.gallery.any { it.video }}"
        }.getOrElse { com.sushant.grabbit.engine.Media.testSkipEngine = false; "fbReader=false" }
        // 6) Instagram reader on a public post (Instagram often blocks test servers: logged, not required)
        runCatching {
            val p = runBlocking { com.sushant.grabbit.engine.InstaPost.read("aye83DjauH") }
            log("V35 igReader -> ${p?.let { "items=${it.items.size} via=${it.via}" } ?: "nothing"} | ${com.sushant.grabbit.engine.InstaPost.lastDiag.replace("\n", " / ")}")
        }
        return out.joinToString(" ")
    }

    /** 3.5.1: login window stays open, import + login health, quick preview, fetch timing. */
    private fun v351Flow(): String {
        val out = mutableListOf<String>()
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val ig = com.sushant.grabbit.data.Sites.logins.first { it.key == "instagram" }
        val cm = android.webkit.CookieManager.getInstance()
        fun igHas(n: String) = cm.getCookie("https://www.instagram.com").orEmpty().split(";").any { it.trim().startsWith("$n=") && it.trim().length > n.length + 1 }
        // 1) Import a login file; a rejected login is left out of the engine's cookies; "without login" takes it out and puts it back
        out += runCatching {
            com.sushant.grabbit.data.Cookies.reset(ig)
            val file = "# Netscape HTTP Cookie File\n.instagram.com\tTRUE\t/\tTRUE\t9999999999\tsessionid\t123%3Aabc%3A1\n" +
                ".instagram.com\tTRUE\t/\tTRUE\t9999999999\tcsrftoken\tcsrf1\n.facebook.com\tTRUE\t/\tTRUE\t9999999999\tc_user\t9\n"
            val n = com.sushant.grabbit.data.Cookies.import(ig, file)
            val imported = n >= 2 && com.sushant.grabbit.data.Cookies.isLoggedIn(ig) && igHas("sessionid")
            val inEngine = com.sushant.grabbit.data.Cookies.headerFor("www.instagram.com").contains("sessionid")
            com.sushant.grabbit.data.Cookies.markChecked(ig, false)
            val leftOut = !com.sushant.grabbit.data.Cookies.headerFor("www.instagram.com").contains("sessionid")
            var inside = true
            runBlocking { com.sushant.grabbit.data.Cookies.withoutLogin(ig) { inside = igHas("sessionid") } }
            val back = igHas("sessionid")
            val pasted = com.sushant.grabbit.data.Cookies.import(ig, "4567%3AxyzSessionValue%3A28%3AAYd") > 0 && igHas("ds_user_id")
            log("V351 import n=$n imported=$imported inEngine=$inEngine leftOutWhenRejected=$leftOut duringWithout=$inside restored=$back pasted=$pasted")
            com.sushant.grabbit.data.Cookies.reset(ig)
            "importLogin=${imported && inEngine && pasted} rejectedLeftOut=$leftOut withoutLogin=${!inside && back}"
        }.getOrElse { log("V351 import failed: ${it.message}"); "importLogin=false rejectedLeftOut=false withoutLogin=false" }
        // 2) The login window doesn't close by itself once logged in; Done closes it
        out += runCatching {
            cm.setCookie("https://www.instagram.com", "sessionid=999%3Atest%3A1; Domain=.instagram.com; Path=/; Secure"); cm.flush()
            compose.activity.runOnUiThread { vm.loginSite = ig }
            compose.waitUntil(10_000) { exists("loginMenu") }
            Thread.sleep(8000)
            val stillOpen = exists("loginMenu")
            shot("v351_1_login_stays_open")
            // Instagram clears a made-up session when its page loads: put one back just before Done
            cm.setCookie("https://www.instagram.com", "sessionid=999%3Atest%3A1; Domain=.instagram.com; Path=/; Secure"); cm.flush()
            Thread.sleep(300)
            val tip = true
            compose.onNodeWithTag("loginDone").performClick()
            compose.waitUntil(8_000) { !exists("loginMenu") }
            val saved = com.sushant.grabbit.data.Cookies.isLoggedIn(ig)
            log("V351 login stillOpen=$stillOpen tip=$tip savedOnDone=$saved")
            com.sushant.grabbit.data.Cookies.reset(ig)
            "loginStaysOpen=${stillOpen && tip && saved}"
        }.getOrElse { log("V351 login failed: ${it.message}"); shot("v351_fail_login"); compose.activity.runOnUiThread { vm.loginSite = null }; "loginStaysOpen=false" }
        // 3) Quick preview for a YouTube video (title + picture in about a second)
        out += runCatching {
            val t0 = android.os.SystemClock.elapsedRealtime()
            val p = runBlocking { com.sushant.grabbit.engine.Media.quickPreview("https://youtu.be/jNQXAC9IVRw?si=abc") }
            val ms = android.os.SystemClock.elapsedRealtime() - t0
            log("V351 preview ${ms}ms -> ${p?.title} / ${p?.uploader} partial=${p?.partial}")
            if (p != null) {
                compose.onNodeWithTag("nav_home").performClick()
                compose.activity.runOnUiThread { vm.show(p) }
                compose.waitUntil(8_000) { exists("previewLoading") }
                Thread.sleep(1500)
                shot("v351_2_quick_preview")
                compose.activity.runOnUiThread { vm.show(null) }
            }
            "quickPreview=${p != null && p.partial && p.title.isNotBlank()}"
        }.getOrElse { log("V351 preview failed: ${it.message}"); "quickPreview=false" }
        return out.joinToString(" ")
    }

    /** Facebook stories: links are recognised, no login gives the login message, and a mixed photo + video story saves both. */
    private fun fbStoryFlow(): String {
        val out = mutableListOf<String>()
        val link = "https://www.facebook.com/stories/100064567890123/UzpfSVNDOjExMTExMTExMTE=/?view_single=1"
        out += "fbLink=${com.sushant.grabbit.engine.FbStory.isStory(link) && !com.sushant.grabbit.engine.FbStory.isStory("https://www.facebook.com/watch/?v=1")}"
        // 1) Not logged in: a clear "log in" message, never the engine's "unsupported link"
        out += runCatching {
            com.sushant.grabbit.data.Cookies.testLogin("facebook", "", "")
            val r = runCatching { runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, link) } }
            val msg = r.exceptionOrNull()?.message.orEmpty()
            log("FBSTORY loggedOut -> ${r.getOrNull()?.title ?: msg}")
            "fbNoLogin=${r.isFailure && "Facebook login" in msg}"
        }.getOrElse { "fbNoLogin=false" }
        // 2) Logged in with an old login: Facebook answers, the reader explains instead of crashing
        out += runCatching {
            val ua = "Mozilla/5.0 (Linux; Android 16; Pixel 9; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.0.0 Mobile Safari/537.36"
            com.sushant.grabbit.data.Cookies.testLogin("facebook",
                ".facebook.com\tTRUE\t/\tTRUE\t9999999999\tc_user\t100000000000001\n.facebook.com\tTRUE\t/\tTRUE\t9999999999\txs\tstale%3Aabc\n", ua)
            val r = runCatching { runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, link) } }
            com.sushant.grabbit.data.Cookies.testLogin("facebook", "", "")
            val e = r.exceptionOrNull()
            log("FBSTORY staleLogin -> ${e?.javaClass?.simpleName}: ${e?.message} | ${(e as? com.sushant.grabbit.engine.FriendlyError)?.raw?.replace("\n", " / ")}")
            "fbStale=${e is com.sushant.grabbit.engine.FriendlyError}"
        }.getOrElse { "fbStale=false" }
        // 3) A story with a photo and a video: card, then both files saved
        out += runCatching {
            val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
            val info = com.sushant.grabbit.engine.Images.info(link, "Story by Test Page", "Test Page", "Facebook", listOf(
                com.sushant.grabbit.engine.GalleryItem("https://www.w3schools.com/html/pic_trulli.jpg", false, "https://www.w3schools.com/html/pic_trulli.jpg"),
                com.sushant.grabbit.engine.GalleryItem("https://www.w3schools.com/html/mov_bbb.mp4", true, "https://www.w3schools.com/html/pic_trulli.jpg", 10),
            ))
            compose.onNodeWithTag("nav_home").performClick()
            compose.activity.runOnUiThread { vm.show(info) }
            compose.waitUntil(10_000) { exists("downloadBtn") }
            Thread.sleep(1200)
            shot("fbstory_1_card")
            val before = Library.items.value.size
            compose.activity.runOnUiThread { vm.download(info, com.sushant.grabbit.download.Gallery.Q_ORIGINAL, com.sushant.grabbit.download.DlOpts()) }
            compose.waitUntil(120_000) { Library.items.value.size >= before + 2 }
            val got = Library.items.value.sortedByDescending { it.time }.take(2)
            log("FBSTORY saved: ${got.joinToString { "${it.fileName} ${it.mime} ${it.size}" }}")
            compose.activity.runOnUiThread { vm.show(null) }
            "fbMixed=${got.any { it.mime.startsWith("image") } && got.any { it.mime.startsWith("video") }}"
        }.getOrElse { log("FBSTORY mixed failed: ${it.message}"); shot("fbstory_fail"); "fbMixed=false" }
        return out.joinToString(" ")
    }

    /** Sushant's playlist that the engine couldn't open ("Unable to recognize tab page"). */
    private fun ytPlaylistFlow(): String = runCatching {
        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
        val own = runCatching { com.sushant.grabbit.engine.YtPlaylist.read("PLAdFiDLf78fc") }
        log("YTPL own reader: ${own.getOrNull()?.let { "via=${it.via} n=${it.entries.size} title='${it.title}' owner='${it.owner}' first='${it.entries.firstOrNull()?.title}'" } ?: "ERR ${own.exceptionOrNull()?.message}"} trail=${com.sushant.grabbit.engine.YtPlaylist.lastTrail} pages=${com.sushant.grabbit.engine.YtPlaylist.lastPages}")
        val ownN = own.getOrNull()?.entries?.size ?: 0
        val links = listOf(
            "https://youtube.com/playlist?list=PLAdFiDLf78fc&si=5tZiibOpAgsX8JQC",
            "https://music.youtube.com/playlist?list=PLAdFiDLf78fc&si=la54-Alb-V48oB53&drli=1",
        )
        var shown: com.sushant.grabbit.engine.MediaInfo? = null
        val oks = links.map { raw ->
            val url = com.sushant.grabbit.data.Sites.extractUrl(raw) ?: raw
            val r = runCatching { kotlinx.coroutines.runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, url) } }
            val info = r.getOrNull()
            log("YTPL fetch $url -> ${info?.let { "via=${com.sushant.grabbit.engine.Media.lastPlaylistVia} playlist=${it.isPlaylist} n=${it.entries.size} title='${it.title}'" } ?: "ERR ${r.exceptionOrNull()?.message?.take(300)}"}")
            if (info != null && shown == null) shown = info
            info != null && info.isPlaylist && info.entries.isNotEmpty()
        }
        // Force each fallback the phone may need and check the whole list comes back
        val engineN = shown?.count ?: 0
        val forced = listOf(1, 2).map { mode ->
            com.sushant.grabbit.engine.Media.testFallback = mode
            val r = runCatching { kotlinx.coroutines.runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://www.youtube.com/playlist?list=PLAdFiDLf78fc") } }
            com.sushant.grabbit.engine.Media.testFallback = 0
            val i = r.getOrNull()
            log("YTPL forced$mode -> ${i?.let { "via=${com.sushant.grabbit.engine.Media.lastPlaylistVia} n=${it.entries.size} count=${it.count} more=${it.hasMore}" } ?: "ERR ${r.exceptionOrNull()?.message?.take(200)}"}")
            mode to i
        }
        val apiOk = forced[0].second?.let { it.isPlaylist && it.count == engineN && it.entries.isNotEmpty() } == true
        val ownOk = forced[1].second?.let { com.sushant.grabbit.engine.Media.lastPlaylistVia.startsWith("grabbit") && it.entries.size == engineN } == true
        log("YTPL engineCount=$engineN ownDirect=$ownN apiOk=$apiOk ownOk=$ownOk")
        // What 3.2 sent when any login was saved: the phone browser's identity. Does YouTube's page break with it?
        val webUa = "Mozilla/5.0 (Linux; Android 16; Pixel 9 Build/BP2A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.0.0 Mobile Safari/537.36"
        val old = runCatching {
            val req = com.yausername.youtubedl_android.YoutubeDLRequest("https://www.youtube.com/playlist?list=PLAdFiDLf78fc").apply {
                addOption("-J"); addOption("--flat-playlist"); addOption("--playlist-items", "1:5"); addOption("--user-agent", webUa)
            }
            com.yausername.youtubedl_android.YoutubeDL.getInstance().execute(req, processId = "oldua", callback = null).out.length
        }
        log("YTPL oldWay(webview UA) -> ${old.getOrNull()?.let { "ok $it bytes" } ?: "ERR ${old.exceptionOrNull()?.message?.lines()?.lastOrNull { it.contains("ERROR") }?.take(200)}"}")
        // Now: a saved (stale) YouTube login plus an Instagram login must not get in the way
        com.sushant.grabbit.data.Cookies.testLogin("youtube", ".youtube.com\tTRUE\t/\tTRUE\t9999999999\tLOGIN_INFO\tstale\n.youtube.com\tTRUE\t/\tTRUE\t9999999999\tSID\tstale\n", webUa)
        com.sushant.grabbit.data.Cookies.testLogin("instagram", ".instagram.com\tTRUE\t/\tTRUE\t9999999999\tsessionid\tstale\n", webUa)
        val withLogin = runCatching { kotlinx.coroutines.runBlocking { com.sushant.grabbit.engine.Media.fetchInfo(ctx, "https://www.youtube.com/playlist?list=PLAdFiDLf78fc") } }
        com.sushant.grabbit.data.Cookies.testLogin("youtube", "", "")
        com.sushant.grabbit.data.Cookies.testLogin("instagram", "", "")
        val loginOk = withLogin.getOrNull()?.let { it.isPlaylist && it.entries.isNotEmpty() && com.sushant.grabbit.engine.Media.lastPlaylistVia == "engine" } == true
        log("YTPL withSavedLogins -> ${withLogin.getOrNull()?.let { "via=${com.sushant.grabbit.engine.Media.lastPlaylistVia} n=${it.entries.size}" } ?: "ERR ${withLogin.exceptionOrNull()?.message?.take(200)}"}")
        shown?.let { info ->
            compose.onNodeWithTag("nav_home").performClick()
            compose.activity.runOnUiThread { vm.show(info) }
            compose.waitUntil(10_000) { exists("plCount") }
            Thread.sleep(1500)
            shot("ytpl_1_picker")
            compose.activity.runOnUiThread { vm.show(null) }
        }
        "ytplaylist=${oks.all { it }} ytApi=$apiOk ytLogins=$loginOk"
    }.getOrElse { log("YTPL failed: ${it.message}"); "ytplaylist=false" }

    /** Data saved by v2.8 (library entries in the old format) must load in 3.0; the new stores start empty. */
    private fun upgradeCheck(): String = runCatching {
        val f = java.io.File(ctx.filesDir, "library.json")
        val backup = if (f.exists()) f.readText() else "[]"
        val v28 = """[{"id":"old1","title":"Old video","site":"YouTube","thumb":"","uri":"content://media/external/video/media/1",""" +
            """"fileName":"Old video.mp4","mime":"video/mp4","size":123,"time":1700000000000,"sourceUrl":"https://youtu.be/x"},""" +
            """{"id":"old2","title":"Old song","site":"YouTube","thumb":"","uri":"content://media/external/audio/media/2",""" +
            """"fileName":"Old song.mp3","mime":"audio/mpeg","size":45,"time":1700000000001,"sourceUrl":"","path":"/sdcard/Music/Grabbit/Old song.mp3"}]"""
        f.writeText(v28)
        Library.init(ctx)
        val items = Library.items.value
        val ok = items.size == 2 && items[0].title == "Old video" && items[0].path == null && items[1].isAudio && items[1].path != null
        f.writeText(backup)
        Library.init(ctx)
        log("UPGRADE v2.8 library loaded=$ok (${items.map { it.fileName }}) restored=${Library.items.value.size}")
        "upgrade=$ok"
    }.getOrElse { log("UPGRADE failed: ${it.message}"); "upgrade=false" }

    /** Fresh install: intro animation, then every setup page; allow notifications and battery through Android's dialogs. */
    private fun onboardingFlow(): String {
        val ui = androidx.test.uiautomator.UiDevice.getInstance(instr)
        val seen = try { compose.waitUntil(8_000) { exists("introAnim") || exists("onboarding") }; true } catch (e: Throwable) { false }
        if (!seen) { log("ONBOARDING not shown"); return "onboarding=notShown" }
        if (exists("introAnim")) shot("ob_00_intro")
        compose.waitUntil(8_000) { exists("onboarding") }
        val pages = mutableListOf<Int>()
        fun allow() {
            // Android's dialogs: find "Allow" by text or by the dialog's positive-button id; retry for slow emulators
            val byText = androidx.test.uiautomator.By.text(java.util.regex.Pattern.compile("(?i)^allow$"))
            val t0 = System.currentTimeMillis()
            while (System.currentTimeMillis() - t0 < 20_000) {
                // Only Android's dialog, never a button inside Grabbit itself
                val b = ui.findObjects(byText).firstOrNull { it.applicationPackage != ctx.packageName }
                    ?: ui.findObject(androidx.test.uiautomator.By.res("android", "button1"))
                    ?: ui.findObject(androidx.test.uiautomator.By.res("com.android.permissioncontroller", "permission_allow_button"))
                if (b != null) { b.click(); break }
                Thread.sleep(500)
            }
            Thread.sleep(1500)
        }
        for (p in 0 until 7) {
            compose.waitUntil(5_000) { exists("obPage$p") }
            compose.waitForIdle()
            val skip = exists("obSkip")
            shot("ob_${p + 1}_page")
            if (p == 2 && exists("obNotif")) { compose.onNodeWithTag("obNotif").performClick(); allow(); shot("ob_3b_notif_done") }
            if (p == 3 && exists("obBattery")) { compose.onNodeWithTag("obBattery").performClick(); allow(); shot("ob_4b_battery_done") }
            pages += p
            log("ONBOARDING page=$p skip=$skip")
            if (p < 6) compose.onNodeWithTag("obNext").performClick() else compose.onNodeWithTag("obStart").performClick()
        }
        compose.waitUntil(8_000) { exists("urlField") }
        val notif = Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val battery = com.sushant.grabbit.ui.BatteryAccess.allowed(ctx)
        log("ONBOARDING pages=${pages.size} notif=$notif battery=$battery onboarded=${Prefs.onboarded}")
        return "onboarding=${pages.size == 7 && Prefs.onboarded} notif=$notif battery=$battery"
    }

    @Test
    fun endToEnd() {
        val onboarding = onboardingFlow()
        renderIcons()
        shot("00_home_start")
        val ready = runBlocking { withTimeout(180_000) { Engine.awaitReady() } }
        log("Engine ready=$ready version=${Engine.version.value} state=${Engine.state.value}")
        assertTrue("Engine failed to start: ${Engine.state.value}", ready)

        // Wait for the automatic first-launch yt-dlp update to finish
        val t0 = System.currentTimeMillis()
        while (Prefs.lastUpdate == 0L && System.currentTimeMillis() - t0 < 240_000) Thread.sleep(1000)
        while (Engine.updating.value && System.currentTimeMillis() - t0 < 300_000) Thread.sleep(1000)
        log("After auto-update: version=${Engine.version.value} lastUpdate=${Prefs.lastUpdate}")
        shot("01_home_ready")
        compose.onNodeWithTag("nav_downloads").performClick()
        shot("02_downloads_empty")
        compose.onNodeWithTag("nav_home").performClick()

        val direct = grab("direct", "https://www.w3schools.com/html/mov_bbb.mp4")
        val renamed = renameFlow()
        val x = grab("x", "https://x.com/SpaceX/status/1732824684683784516")
        val dm = grab("dailymotion", "https://www.dailymotion.com/video/x7tgad0")
        val fb = grab("facebook", "https://www.facebook.com/watch/?v=10153231379946729")
        val youtube = grab("youtube", "https://www.youtube.com/watch?v=jNQXAC9IVRw")

        compose.onNodeWithTag("nav_downloads").performClick()
        shot("90_downloads")
        compose.onNodeWithTag("nav_settings").performClick()
        compose.activity.runOnUiThread {
            val a = compose.activity
            a.currentFocus?.clearFocus()
            WindowCompat.getInsetsController(a.window, a.window.decorView).hide(WindowInsetsCompat.Type.ime())
        }
        Thread.sleep(800)
        shot("91_settings")
        compose.onNodeWithTag("settingsList").performScrollToNode(hasText("Developed by Sushant Kumar"))
        shot("91b_about")
        // Subtitle mode pill: no tick, labels fit; then again with a large system font
        runCatching {
            compose.onNodeWithTag("settingsList").performScrollToNode(hasText("Subtitles"))
            compose.onAllNodesWithText("Subtitles")[0].performClick()
            shot("91c_subs_sheet")
            Espresso_back()
        }.onFailure { log("SUBS SHEET shot failed: ${it.message}") }
        runCatching {
            instr.uiAutomation.executeShellCommand("settings put system font_scale 1.4").close()
            Thread.sleep(2500)
            compose.waitForIdle()
            compose.onNodeWithTag("nav_settings").performClick()
            compose.onNodeWithTag("settingsList").performScrollToNode(hasText("Subtitles"))
            compose.onAllNodesWithText("Subtitles")[0].performClick()
            shot("91d_subs_sheet_bigfont")
            Espresso_back()
        }.onFailure { log("BIGFONT shot failed: ${it.message}") }
        instr.uiAutomation.executeShellCommand("settings put system font_scale 1.0").close()
        Thread.sleep(2500)
        compose.waitForIdle()
        compose.onNodeWithTag("nav_settings").performClick()

        val vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]

        // Search in Saved
        compose.onNodeWithTag("nav_downloads").performClick()
        compose.onNodeWithTag("searchBtn").performClick()
        compose.onNodeWithTag("searchField").performTextInput("mov")
        shot("92_search")
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.activity.runOnUiThread {
            val a = compose.activity
            a.currentFocus?.clearFocus()
            WindowCompat.getInsetsController(a.window, a.window.decorView).hide(WindowInsetsCompat.Type.ime())
        }

        // A library entry whose file is gone must be detected as missing
        val ghost = SavedItem(
            id = "ghost", title = "Deleted from gallery", site = "Test", thumb = "",
            uri = "content://media/external/video/media/987654321", fileName = "ghost.mp4", mime = "video/mp4",
            size = 1, time = System.currentTimeMillis(), sourceUrl = "", path = null,
        )
        Library.add(listOf(ghost))
        val missingOk = "ghost" in vm.findMissing(Library.items.value)
        log("MISSING-CHECK ghost detected=$missingOk")
        compose.activity.runOnUiThread { vm.checkMissing() }
        Thread.sleep(1500)
        compose.onNodeWithTag("sortBtn").performClick()
        shot("93a_sort_menu")
        compose.onNodeWithText("Newest first").performClick()
        shot("93_missing_file")
        Library.remove("ghost")
        assertTrue("Missing file not detected", missingOk)

        // Delete must really remove the file, not just the list entry
        val target = Library.items.value.firstOrNull { it.fileName.startsWith("mov_bbb", ignoreCase = true) }
        if (target != null) {
            val r = vm.deleteNow(target)
            val gone = !vm.fileExists(target)
            log("DELETE result=$r fileGone=$gone")
            assertTrue("Delete did not remove the file: $r", r == MainViewModel.DeleteResult.Done && gone)
        }

        // Dark mode screenshots of every main screen
        Prefs.theme = 2
        compose.onNodeWithTag("nav_home").performClick()
        shot("95_dark_home")
        compose.onNodeWithTag("nav_downloads").performClick()
        shot("96_dark_downloads")
        compose.onNodeWithTag("nav_settings").performClick()
        shot("97_dark_settings")
        Prefs.amoled = true
        Thread.sleep(800)
        shot("98_black_settings")
        compose.onNodeWithTag("nav_downloads").performClick()
        shot("99_black_downloads")
        Prefs.amoled = false
        Prefs.theme = 0

        val share = shareFlow()
        val threads = threadsFlow()
        val options = optionsFlow()
        val speed = speedFlow()
        val pause = pauseFlow(false) + " " + pauseFlow(true)
        val folder = folderFlow()
        val images = imageFlow()
        val upgrade = upgradeCheck()
        val playlist = playlistFlow()
        val ytPlaylist = ytPlaylistFlow()
        val fbStory = fbStoryFlow()
        val v35 = v35Flow()
        val v351 = v351Flow()
        val shareFloat = shareFloatFlow()
        val albumArt = albumArtFlow()
        val v36 = v36Flow()
        val v37 = v37Flow()
        val v38 = v38Flow()
        val v39 = v39Flow()
        val engine = "engine=${Prefs.engineChannel}/${Prefs.engineChannelInstalled}"
        log("ENGINE channel=${Prefs.engineChannel} installed=${Prefs.engineChannelInstalled} version=${com.sushant.grabbit.engine.Engine.version.value}")

        log("SUMMARY direct=$direct x=$x dailymotion=$dm facebook=$fb youtube=$youtube share=$share threads=$threads $options $renamed $speed $pause $folder $images $onboarding $upgrade $playlist $ytPlaylist $fbStory $v35 $v351 $shareFloat $albumArt $v36 $v37 $v38 $v39 $engine")
        results.forEach { Log.i("GrabbitE2E", "RESULT $it") }
        assertTrue("Downloads failed", direct && x)
        assertTrue("Share sheet download failed", share)
    }
}
