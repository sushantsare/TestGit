package com.sushant.pageone.data

import android.content.Context
import android.media.MediaScannerConnection
import java.io.File

/**
 * Deleted PDFs go here first (2.0.2), so every delete can be undone from the snackbar. The folder is the app's own
 * space on the phone (Android › data › com.sushant.pageone › files › Trash) and is emptied after 30 days, or when
 * the app is uninstalled.
 */
object Trash {
    private const val KEEP_MS = 30L * 86_400_000L
    data class Item(val original: String, val trashed: File)

    private fun dir(c: Context): File = File(c.getExternalFilesDir(null) ?: c.filesDir, "Trash").apply { mkdirs() }

    /** Move files to the trash. Returns the ones that moved (the rest couldn't be removed). */
    fun move(c: Context, paths: List<String>): List<Item> {
        purge(c)
        val out = ArrayList<Item>()
        for (p in paths) {
            val f = File(p); if (!f.exists()) continue
            val t = File(dir(c), "${System.currentTimeMillis()}-${Library.sha1(p).take(8)}.pdf")
            val moved = f.renameTo(t) || runCatching { f.copyTo(t, overwrite = true); check(t.length() == f.length()); f.delete() }.getOrDefault(false)
            if (moved) { File(t.path + ".path").writeText(p); out += Item(p, t) } else t.delete()
            MediaScannerConnection.scanFile(c, arrayOf(p), null, null)
        }
        return out
    }

    /** Put trashed files back where they were. Returns how many came back. */
    fun restore(c: Context, items: List<Item>): Int {
        var n = 0
        for (it in items) {
            val back = File(it.original)
            if (back.exists()) continue
            back.parentFile?.mkdirs()
            val ok = it.trashed.renameTo(back) || runCatching { it.trashed.copyTo(back); it.trashed.delete() }.getOrDefault(false)
            if (ok) { File(it.trashed.path + ".path").delete(); n++; MediaScannerConnection.scanFile(c, arrayOf(it.original), arrayOf("application/pdf"), null) }
        }
        return n
    }

    fun purge(c: Context) {
        val now = System.currentTimeMillis()
        dir(c).listFiles()?.forEach { f ->
            val t = f.name.substringBefore('-').toLongOrNull() ?: f.lastModified()
            if (now - t > KEEP_MS) f.delete()
        }
    }
}
