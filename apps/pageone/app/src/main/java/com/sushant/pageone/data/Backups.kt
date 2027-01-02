package com.sushant.pageone.data

import android.content.Context
import java.io.File

/**
 * "Save" over a PDF keeps the old version here for 30 days, so it can be put back (reader Save, Organise pages,
 * watermark, page numbers, password). Lives in app storage (left out of Android backup); removed after 30 days.
 *
 * 2.0.2: each backup has a short name (`<time>-<hash>.pdf`) with the original path in a small `.path` file beside it.
 * The old names held the whole folder path and failed silently past Android's 255-byte limit (long or Hindi paths).
 */
object Backups {
    private const val KEEP_MS = 30L * 86_400_000L
    private fun dir(c: Context) = File(c.filesDir, "versions").apply { mkdirs() }

    data class Version(val file: File, val original: String, val at: Long)

    /** Copy [original] into the versions folder. Returns false if it couldn't (the caller must not save over it then). */
    fun keep(c: Context, original: File): Boolean {
        prune(c)
        if (!original.exists()) return true          // nothing to keep
        val stamp = System.currentTimeMillis()
        val base = "$stamp-${Library.sha1(original.path).take(12)}"
        val f = File(dir(c), "$base.pdf"); val meta = File(dir(c), "$base.path")
        return runCatching {
            original.copyTo(f, overwrite = true)
            meta.writeText(original.path)
            check(f.length() == original.length())
        }.onFailure { f.delete(); meta.delete() }.isSuccess
    }

    fun versionsOf(c: Context, path: String): List<Version> = all(c).filter { it.original == path }

    private fun all(c: Context): List<Version> = (dir(c).listFiles() ?: emptyArray()).mapNotNull { f ->
        when {
            f.name.endsWith(".pdf") && f.name.contains('-') -> {
                val meta = File(f.parentFile, f.name.removeSuffix(".pdf") + ".path")
                val orig = runCatching { meta.readText() }.getOrNull() ?: return@mapNotNull null
                Version(f, orig, f.name.substringBefore('-').toLongOrNull() ?: f.lastModified())
            }
            f.name.contains('~') -> {          // before 2.0.2: "<time>~<path with | for />"
                val i = f.name.indexOf('~')
                Version(f, f.name.substring(i + 1).replace('|', '/'), f.name.substring(0, i).toLongOrNull() ?: f.lastModified())
            }
            else -> null
        }
    }.sortedByDescending { it.at }

    fun prune(c: Context) {
        val now = System.currentTimeMillis()
        all(c).forEach { v -> if (now - v.at > KEEP_MS) { v.file.delete(); File(v.file.parentFile, v.file.name.removeSuffix(".pdf") + ".path").delete() } }
    }
}

/**
 * Replacing a PDF safely (2.0.2): the new file is written to a temporary file in the same folder and checked,
 * the old version is kept in [Backups] (if that fails, nothing is replaced), then the new file is moved into place
 * in one step — so a crash, a full disk or a failed write never leaves a half-written PDF.
 */
object SafeSave {
    class BackupFailed : Exception("Couldn’t keep a copy of the old version, so nothing was changed")

    fun replace(c: Context, target: File, backup: Boolean = true, write: (File) -> Unit) {
        val tmp = File(target.parentFile, ".${target.name.take(40)}.${System.nanoTime()}.pageone")
        try {
            write(tmp)
            check(tmp.length() > 0) { "The new file came out empty" }
            checkPdf(tmp)
            if (backup && !Backups.keep(c, target)) throw BackupFailed()
            runCatching {
                java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
            }.recoverCatching {
                java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }.getOrThrow()
        } finally { tmp.delete() }
    }

    /** The file must open as a PDF (a locked one counts: Android can't read it without the password). */
    fun checkPdf(f: File) {
        android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            try { android.graphics.pdf.PdfRenderer(pfd).use { check(it.pageCount > 0) { "The new file has no pages" } } }
            catch (_: SecurityException) { /* password-protected output */ }
        }
    }
}
