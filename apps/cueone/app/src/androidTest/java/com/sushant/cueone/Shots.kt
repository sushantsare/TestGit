package com.sushant.cueone

import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry

/** Pictures outlive the uninstall after a test run only in shared storage. */
object Shots {
    private var n = 0

    fun screen(name: String) {
        Thread.sleep(400)
        InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.let { save(name, it) }
    }

    fun save(name: String, bmp: Bitmap, extra: ByteArray? = null) {
        runCatching {
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "%03d_%s.png".format(++n, name))
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
            }
            val r = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
            val uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            r.openOutputStream(uri)?.use { o ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, o)
                extra?.let(o::write)
            }
        }
    }
}
