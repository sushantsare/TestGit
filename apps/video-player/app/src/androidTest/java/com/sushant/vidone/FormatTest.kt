package com.sushant.vidone

import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.util.Log
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Item 17: plays one small sample of every container / picture / sound combination in assets/formats and checks that
 * the picture is really drawn (not one flat colour), the clock moves and a sound track is there. Also: the library
 * finds the types Android doesn't list, and the backup engine obeys pause, seek and speed.
 * The pass/fail table goes to the log ("Walk FORMAT ...").
 */
@UnstableApi
@RunWith(AndroidJUnit4::class)
class FormatTest {
    private val app get() = ApplicationProvider.getApplicationContext<VpApp>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val dir get() = File(Environment.getExternalStorageDirectory(), "Movies/Formats")
    private fun log(m: String) = Log.i("Walk", m)
    private fun <T> main(f: () -> T): T { var r: Result<T>? = null; inst.runOnMainSync { r = runCatching(f) }; return r!!.getOrThrow() }
    private fun until(ms: Long, f: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { if (f()) return true; Thread.sleep(100) }
        return false
    }

    private fun texture(v: View): TextureView? = if (v is TextureView) v else (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { texture(g.getChildAt(it)) } }

    /** True when the picture has real detail: many different colours in a small copy of it. */
    private fun drawn(a: PlayerActivity): Boolean {
        val b: Bitmap = main { texture(a.window.decorView)?.takeIf { it.isAvailable }?.getBitmap(48, 27) } ?: return false
        val seen = HashSet<Int>()
        for (x in 0 until b.width) for (y in 0 until b.height) seen += b.getPixel(x, y) and 0xF0F0F0
        return seen.size >= 8
    }

    @Test fun everyFormatPlays() {
        inst.uiAutomation.executeShellCommand("appops set ${app.packageName} MANAGE_EXTERNAL_STORAGE allow").close(); Thread.sleep(800)
        runBlocking { app.prefs.set { it.copy(setupDone = true, autoNext = false, fadeIn = false) } }
        dir.mkdirs()
        val names = inst.context.assets.list("formats").orEmpty().sorted()
        names.forEach { n -> inst.context.assets.open("formats/$n").use { i -> File(dir, n).outputStream().use { i.copyTo(it) } } }
        val failed = mutableListOf<String>()
        try {
            for (n in names) {
                // the emulator decodes in software and stalls at times: a second try, and both are in the log
                val ok = plays(n) || plays(n)
                if (!ok && n !in KNOWN_GAPS) failed += n
            }
            backupControls(failed)
            // the library lists all of them, the ones Android leaves out included
            app.repo.rescan()
            val found = until(90_000) { val have = app.repo.library.value.videos.map { it.e.fileName }.toSet(); names.all { it in have } }
            val lib = app.repo.library.value.videos.filter { it.e.folder == dir.path }
            val missing = names - lib.map { it.e.fileName }.toSet()
            log("FORMAT library found=${lib.size}/${names.size} missing=$missing noLength=${lib.filter { it.e.durationMs <= 0 }.map { it.e.fileName }}")
            if (!found) failed += "library misses $missing"
            // a preview picture for types Android can't read
            listOf("wmv2-wma2.wmv", "rv20-ac3.rmvb").forEach { n ->
                val v = lib.firstOrNull { it.e.fileName == n } ?: return@forEach
                val t = runBlocking { app.thumbs.load(v.key, v.e.uri, v.e.mediaId) }
                log("FORMAT thumbnail $n ${t != null}")
                if (t == null) failed += "thumbnail $n"
            }
        } finally {
            dir.deleteRecursively()
            android.media.MediaScannerConnection.scanFile(app, names.map { File(dir, it).path }.toTypedArray(), null, null)
            runBlocking { app.prefs.set { it.copy(autoNext = true, fadeIn = true) }; app.db.clearAllTables() }
        }
        assertTrue("Formats that failed: $failed", failed.isEmpty())
    }

    private fun plays(n: String): Boolean {
        // looped from the very start: these clips last 4 seconds, and a finished video closes the player
        val f = File(dir, n)
        main { app.engine.open(listOf(com.sushant.vidone.playback.PlayItem(f.path, android.net.Uri.fromFile(f).toString(), n, dir.path)), 0); app.engine.setRepeatOne(true) }
        val i = Intent(app, PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_RESUME, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        var picture = false; var clock = false; var sound = false; var ok = false
        ActivityScenario.launch<PlayerActivity>(i).use { sc ->
            var act: PlayerActivity? = null
            runCatching { sc.onActivity { act = it } }
            until(20_000) {
                val u = app.engine.ui.value
                if (u.item?.uri?.endsWith(n) == true) {
                    clock = clock || (u.isPlaying && u.positionMs > 300)
                    sound = sound || u.audioTracks.isNotEmpty()
                    picture = picture || (act?.let { drawn(it) } == true)
                }
                (clock && picture && (sound || "only" in n)) || u.error != null
            }
            val u = app.engine.ui.value
            ok = clock && picture && (sound || "only" in n)
            log("FORMAT ${if (ok) "PASS" else "FAIL"} $n engine=${if (u.backupEngine) "backup" else "main"} picture=$picture clock=$clock sound=$sound size=${u.videoW}x${u.videoH} length=${u.durationMs} playing=${u.isPlaying} buffering=${u.buffering} at=${u.positionMs} error=${u.error}")
        }
        until(3_000) { main { app.engine.screens } == 0 }
        return ok
    }

    /** Pause, seek, speed and resume through the same controls, on the backup engine. */
    private fun backupControls(failed: MutableList<String>) {
        val f = File(dir, "wmv2-wma2.wmv")
        val i = Intent(app, PlayerActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.fromFile(f), "video/*").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ActivityScenario.launch<PlayerActivity>(i).use {
            main { app.engine.setRepeatOne(true) }
            fun need(what: String, ok: Boolean) { log("FORMAT backup $what ${if (ok) "PASS" else "FAIL"}"); if (!ok) failed += "backup $what" }
            need("plays", until(10_000) { app.engine.ui.value.let { u -> u.backupEngine && u.isPlaying && u.positionMs > 200 } })
            main { app.engine.pause() }
            need("pause", until(3_000) { !app.engine.ui.value.isPlaying })
            main { app.engine.seekTo(2_000) }; Thread.sleep(800)
            need("seek while paused", main { app.engine.player.currentPosition } in 1_000..3_200)
            main { app.engine.setSpeed(1.5f); app.engine.playPause() }
            need("resume", until(3_000) { app.engine.ui.value.isPlaying })
            need("speed", main { app.engine.player.playbackParameters.speed } == 1.5f)
            need("repeat one kept on the backup engine", main { app.engine.player.repeatMode } == androidx.media3.common.Player.REPEAT_MODE_ONE)
            need("length", app.engine.ui.value.durationMs in 3_000..5_500)
        }
        until(3_000) { main { app.engine.screens } == 0 }
    }

    /** Neither engine draws Cinepak (a 1990s CD-ROM format): sound only. Listed so the log shows when that changes. */
    private companion object { val KNOWN_GAPS = setOf("cinepak-pcm.avi") }
}
