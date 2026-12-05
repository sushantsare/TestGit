@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.sushant.splitone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.data.SplitWithParts
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real job, end to end: a 100-second video is shared to SplitOne, split at 90 sec, and the parts are checked
 * (2 parts, each ≤ 90 s, together the whole video, playable MP4s with thumbnails). Then the same with the part
 * number badge on (re-made parts). Screens are saved to Pictures/AppShots like the walkthrough.
 */
@RunWith(AndroidJUnit4::class)
class SplitE2ETest {
    @get:org.junit.Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()

    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun waitTag(tag: String, ms: Long = 20_000) = compose.waitUntil(ms) { has(tag) }
    private fun click(tag: String) { waitTag(tag); compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().performClick(); compose.waitForIdle() }

    private var shots = 100
    private fun shot(name: String) {
        runCatching {
            Thread.sleep(500)
            val bmp = inst.uiAutomation.takeScreenshot() ?: return
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "%03d_%s.png".format(++shots, name))
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
            }
            val uri = app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            app.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** A plain test video made on the phone: a still picture for [seconds] at a low frame rate. */
    private fun makeVideo(out: File, seconds: Int) {
        val png = File(out.parentFile, "frame.png")
        val b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        Canvas(b).apply {
            drawColor(android.graphics.Color.rgb(230, 138, 30))
            drawText("SplitOne test", 40f, 180f, Paint().apply { textSize = 48f; color = android.graphics.Color.WHITE })
        }
        FileOutputStream(png).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val done = CountDownLatch(1)
        var error: Throwable? = null
        inst.runOnMainSync {
            val item = MediaItem.Builder().setUri(Uri.fromFile(png)).setImageDurationMs(seconds * 1000L).build()
            val edited = EditedMediaItem.Builder(item).setFrameRate(FPS).build()
            Transformer.Builder(app).addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) { done.countDown() }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { error = exportException; done.countDown() }
            }).build().start(edited, out.path)
        }
        assertTrue("making the test video timed out", done.await(4, TimeUnit.MINUTES))
        error?.let { throw it }
    }

    private fun durationMs(f: File): Long {
        val r = MediaMetadataRetriever()
        return try { r.setDataSource(f.path); r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong() } finally { r.release() }
    }

    private fun waitReady(timeoutMs: Long): SplitWithParts {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            val s = runBlocking { app.db.splits().all().firstOrNull() }
            if (s != null && s.split.state != SplitState.SPLITTING.name) return s
            Thread.sleep(1000)
        }
        error("split not finished in time")
    }

    private fun splitVia(share: Uri, badge: Boolean): SplitWithParts {
        runBlocking { app.db.clearAllTables(); app.settings.setSetupDone(true); app.settings.setLengthMode(90) }
        val i = Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, share).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val scenario = ActivityScenario.launch<MainActivity>(i)
        waitTag("start_split", 60_000)
        shot(if (badge) "e2e_setup_badge" else "e2e_setup")
        if (badge) click("badge_switch")
        Thread.sleep(500)
        click("start_split")
        Thread.sleep(1500)
        shot(if (badge) "e2e_splitting_badge" else "e2e_splitting")
        val s = waitReady(if (badge) 6 * 60_000L else 2 * 60_000L)
        Thread.sleep(2000)
        shot(if (badge) "e2e_detail_badge" else "e2e_detail")
        scenario.close()
        return s
    }

    @Test fun splitsARealVideo() {
        val dir = File(app.cacheDir, "share").apply { mkdirs() }
        val video = File(dir, "sample.mp4")
        makeVideo(video, SECONDS)
        val srcMs = durationMs(video)
        Log.i("E2E", "source $srcMs ms, ${video.length()} bytes")
        val share = FileProvider.getUriForFile(app, app.packageName + ".files", video)

        listOf(false, true).forEach { badge ->
            val s = splitVia(share, badge)
            assertEquals("state (${s.split.error})", SplitState.READY.name, s.split.state)
            assertEquals(2, s.total)
            var sum = 0L
            s.ordered.forEach { p ->
                val f = File(p.path)
                assertTrue("part ${p.idx} exists", f.exists() && f.length() > 0)
                assertTrue("thumbnail ${p.idx}", File(p.thumb).exists())
                val d = durationMs(f)
                Log.i("E2E", "badge=$badge part ${p.idx}: $d ms (planned ${p.durationMs})")
                assertTrue("part ${p.idx} is $d ms, over 90 s", d <= LIMIT_MS)
                sum += d
            }
            assertTrue("parts add up to the source ($sum vs $srcMs)", kotlin.math.abs(sum - srcMs) <= TOLERANCE_MS)
            assertNotNull(s.nextPart)
        }
    }

    private companion object {
        const val W = 640
        const val H = 360
        const val FPS = 10
        const val SECONDS = 100
        const val LIMIT_MS = 90_100L
        const val TOLERANCE_MS = 600L
    }
}
