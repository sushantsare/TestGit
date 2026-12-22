package com.sushant.saveone

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.sushant.saveone.data.Source
import com.sushant.saveone.ui.MainViewModel
import com.sushant.saveone.ui.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Test hooks for the e2e audit, honoured in debug builds only:
 * `--ez skipSetup true`, `--ei seed N` (N fake statuses in a test folder), `--es route home|statuses|saved|items|settings|about|bin|folders|check`.
 */
object DebugHooks {
    suspend fun apply(app: SaveOneApp, vm: MainViewModel, i: Intent?) {
        if (!BuildConfig.DEBUG || i == null) return
        if (i.getBooleanExtra("skipSetup", false) && !app.prefs.current.onboarded) {
            app.prefs.importDone = true
            vm.finishOnboarding()
        }
        val seed = i.getIntExtra("seed", 0)
        if (seed > 0) {
            val root = withContext(Dispatchers.IO) { fill(app, seed) }
            app.prefs.testDir = root.absolutePath
            vm.refreshNow()
        }
        when (i.getStringExtra("route")) {
            "home", "statuses" -> { vm.closeViewer(); vm.go(Screen.HOME); vm.setTab(0) }
            "saved", "items" -> { vm.closeViewer(); vm.go(Screen.HOME); vm.setTab(1) }
            "settings" -> vm.go(Screen.SETTINGS)
            "about" -> vm.go(Screen.ABOUT)
            "bin" -> vm.go(Screen.BIN)
            "folders" -> vm.openSetup(true)
            "check" -> vm.openFolderCheck(Screen.SETTINGS)
        }
    }

    private fun fill(app: SaveOneApp, n: Int): File {
        val root = File(app.filesDir, "e2e-statuses").apply { deleteRecursively(); mkdirs() }
        val wa = File(root, Source.WHATSAPP.name).apply { mkdirs() }
        val now = System.currentTimeMillis()
        val bmp = Bitmap.createBitmap(96, 170, Bitmap.Config.RGB_565)
        val c = Canvas(bmp)
        for (k in 0 until n) {
            c.drawColor(Color.HSVToColor(floatArrayOf((k * 37 % 360).toFloat(), 0.55f, 0.85f)))
            val f = File(wa, "IMG-E2E-%05d.jpg".format(k))
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 70, it) }
            f.setLastModified(now - k * 60_000L)
        }
        bmp.recycle()
        return root
    }
}
