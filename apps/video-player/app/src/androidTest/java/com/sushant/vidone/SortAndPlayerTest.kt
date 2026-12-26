package com.sushant.vidone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sushant.vidone.data.PlayerLayout
import com.sushant.vidone.data.SortBy
import com.sushant.vidone.data.SortPick
import com.sushant.vidone.data.sortOf
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 1.4.0: a folder of 16 episodes opens with 1 at the top and plays 1 → 2; its own sort leaves everything else alone;
 * previous / next sit around play; the zoom number shows in the middle and goes away; the brightness and volume bars too.
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class SortAndPlayerTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<VpApp>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val problems = mutableListOf<String>()
    private val dir get() = File(Environment.getExternalStorageDirectory(), "Movies/Show")
    private fun problem(m: String) { problems += m; Log.i("Walk", "PROBLEM sort/player: $m"); shot("PROBLEM") }
    private fun until(ms: Long, f: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { if (runCatching(f).getOrDefault(false)) return true; Thread.sleep(100) }
        return false
    }
    private fun nodes(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true)
    private fun has(tag: String) = nodes(tag).fetchSemanticsNodes().isNotEmpty()
    private fun box(tag: String) = nodes(tag).onFirst().fetchSemanticsNode().boundsInRoot
    private fun click(tag: String) {
        if (!until(10_000) { has(tag) }) { problem("missing $tag"); return }
        nodes(tag).onFirst().performClick(); compose.waitForIdle(); Thread.sleep(700)
    }
    private var shots = 0
    private fun shot(name: String) {
        runCatching {
            val bmp = inst.uiAutomation.takeScreenshot() ?: return
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "sp_%02d_%s.png".format(++shots, name)); put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
            }
            val uri = app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            app.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    private fun title() = app.engine.ui.value.item?.title
    private fun showControls() { if (!has("playPause")) { nodes("playerSurface").onFirst().performClick(); compose.mainClock.advanceTimeBy(600); until(2_000) { has("playPause") }; Thread.sleep(300) } }
    private fun <T> main(f: () -> T): T { var r: Result<T>? = null; inst.runOnMainSync { r = runCatching(f) }; return r!!.getOrThrow() }

    @Test fun episodesAndPlayer() {
        inst.uiAutomation.executeShellCommand("appops set ${app.packageName} MANAGE_EXTERNAL_STORAGE allow").close(); Thread.sleep(800)
        inst.uiAutomation.executeShellCommand("settings put secure immersive_mode_confirmations confirmed").close()
        runBlocking { app.prefs.set { it.copy(setupDone = true, fadeIn = false, playerLayout = PlayerLayout.CLEAN, sortBy = SortBy.NAME, sortAsc = true, folderSorts = emptyMap(), folderGrid = false) } }
        dir.mkdirs()
        // written 16 first, 1 last: "newest first" would put them in the right order by luck, so also date them backwards
        (1..16).forEach { n ->
            val f = File(dir, "Episode $n.mp4")
            inst.context.assets.open("Lecture 1 - Intro.mp4").use { i -> f.outputStream().use { i.copyTo(it) } }
            f.setLastModified(1_700_000_000_000L + n * 86_400_000L)
        }
        android.media.MediaScannerConnection.scanFile(app, dir.listFiles().orEmpty().map { it.path }.toTypedArray(), null, null)
        try {
            Thread.sleep(3_000); app.repo.rescan()
            if (!until(30_000) { app.repo.library.value.folder(dir.path)?.count == 16 }) problem("16 episodes not found")
            ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).use {
                click("folder:Show"); until(8_000) { has("video:Episode 1.mp4") }; Thread.sleep(800); shot("episodes")
                val order = listOf(1, 2, 3).map { n -> runCatching { box("video:Episode $n.mp4").top }.getOrDefault(-1f) }
                if (order.any { it < 0 } || order != order.sorted()) problem("episodes don't start 1, 2, 3 from the top: $order")
                click("folder_sort"); Thread.sleep(500); shot("folder_sort_sheet")
                click("sort_DATE"); Thread.sleep(500)
                val s = app.prefs.now
                if (s.sortOf(dir.path) != SortPick(SortBy.DATE, false)) problem("folder sort not saved: ${s.folderSorts}")
                if (s.sortBy != SortBy.NAME || s.sortOf("/other") != SortPick()) problem("one folder's sort changed other lists")
                click("sort_NAME"); Thread.sleep(400)
                click("sortdir_1")
                if (!until(4_000) { box("video:Episode 16.mp4").top < box("video:Episode 15.mp4").top && !has("video:Episode 1.mp4") }) problem("Z to A does not start at the top with episode 16")
                shot("folder_z_to_a"); click("sortdir_0"); if (!until(4_000) { has("video:Episode 1.mp4") }) problem("back to A to Z does not start at the top")
                if (app.prefs.now.folderSorts.isNotEmpty()) problem("back to A to Z should clear the folder's own pick")
                inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK); Thread.sleep(900)

                click("video:Episode 1.mp4")
                if (!until(10_000) { app.engine.ui.value.isPlaying && title() == "Episode 1" }) problem("Episode 1 doesn't play: ${title()}")
                showControls(); shot("player_buttons")
                transportLayout("wide")
                click("p:next"); if (!until(6_000) { title() == "Episode 2" }) problem("Next went to ${title()}")
                showControls(); main { app.engine.seekTo(0) } // after 5 s Previous restarts the video instead
                click("p:prev"); if (!until(6_000) { title() == "Episode 1" }) problem("Previous went to ${title()}")
                // it ends: episode 2 follows by itself
                until(8_000) { app.engine.ui.value.let { u -> u.isPlaying && u.durationMs > 0 } }
                main { app.engine.seekTo(app.engine.ui.value.durationMs - 1_500) }
                if (!until(12_000) { title() == "Episode 2" }) problem("after Episode 1 came ${title()}")

                until(8_000) { app.engine.ui.value.let { u -> u.isPlaying && u.positionMs > 500 } }
                main { app.engine.setRepeatOne(true) }; compose.waitForIdle()
                pinchAndBars()

                main { app.engine.pause() } // paused: the controls stay
                showControls(); click("p:aspect"); click("aspect:CROP"); shot("zoom_crop")
                if (!has("zoom_text")) problem("no number after picking Crop")
                compose.mainClock.advanceTimeBy(2_500); if (has("zoom_text")) problem("Crop number stays")

                // phone held upright: two rows, nothing on top of anything
                showControls(); click("p:rotate"); Thread.sleep(2_500); showControls(); shot("player_upright"); transportLayout("rotated")
            }
        } finally {
            main { app.engine.setRepeatOne(false) }
            dir.deleteRecursively()
            android.media.MediaScannerConnection.scanFile(app, (1..16).map { File(dir, "Episode $it.mp4").path }.toTypedArray(), null, null)
            runBlocking { app.prefs.set { it.copy(fadeIn = true) }; app.db.clearAllTables() }
        }
        assertTrue("Sort and player problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    /** Play is exactly in the middle, Previous and Next beside it, and no two buttons overlap. */
    private fun transportLayout(where: String) {
        val tags = listOf("p:prev", "playPause", "p:next", "p:lock", "p:aspect", "p:rotate", "p:pip")
        val b = tags.associateWith { t -> runCatching { box(t) }.getOrNull() }
        b.filter { it.value == null }.keys.forEach { problem("$where: no $it"); return }
        val surface = box("playerSurface")
        if (abs(b["playPause"]!!.center.x - surface.center.x) > 3f) problem("$where: play is not centred (${b["playPause"]!!.center.x} of ${surface.center.x})")
        if (b["p:prev"]!!.right > b["playPause"]!!.left + 1 || b["p:next"]!!.left < b["playPause"]!!.right - 1) problem("$where: Previous / Next not beside play")
        for (i in tags.indices) for (j in i + 1 until tags.size) if (b[tags[i]]!!.deflate(1f).overlaps(b[tags[j]]!!.deflate(1f))) problem("$where: ${tags[i]} overlaps ${tags[j]}")
    }

    private fun pinchAndBars() {
        val surface = compose.onNodeWithTag("playerSurface", useUnmergedTree = true)
        surface.performTouchInput {
            down(0, center - Offset(100f, 0f)); down(1, center + Offset(100f, 0f))
            repeat(8) { updatePointerBy(0, Offset(-15f, 0f)); updatePointerBy(1, Offset(15f, 0f)); move() }
        }
        Thread.sleep(300); shot("zoom_pinch")
        if (!has("zoom_text")) problem("no zoom number while pinching")
        if (has("side_bar")) problem("side bar shows while pinching")
        surface.performTouchInput { up(0); up(1) }
        compose.mainClock.advanceTimeBy(2_500) // under a compose test, delays run on the test's clock; HideInRealTimeTest uses the real one
        if (has("zoom_text")) problem("zoom number stays after the fingers lift")
        if (has("side_bar")) problem("side bar stays after a pinch")
        for ((name, x) in listOf("brightness" to 0.25f, "volume" to 0.75f)) {
            repeat(3) { i ->
                surface.performTouchInput {
                    down(Offset(width * x, height * 0.8f)); repeat(10) { moveBy(Offset(0f, -height * 0.06f)) }
                }
                Thread.sleep(250)
                if (!has("side_bar")) problem("no $name bar")
                shot("bar_${name}_$i")
                surface.performTouchInput { up() }
            }
            compose.mainClock.advanceTimeBy(2_500)
            if (has("side_bar")) problem("$name bar stays")
        }
        main { app.engine.setBoost(100) }
    }
}
