package com.sushant.pageone.data

import android.content.Context
import java.io.File

/**
 * "Save" over a PDF keeps the old version here for 30 days, so it can be put back
 * (Edit PDF and Organise pages). Lives in app storage; removed by itself after 30 days.
 */
object Backups {
    private const val KEEP_MS = 30L * 86_400_000L
    private fun dir(c: Context) = File(c.filesDir, "versions").apply { mkdirs() }

    data class Version(val file: File, val original: String, val at: Long)

    fun keep(c: Context, original: File) {
        prune(c)
        val stamp = System.currentTimeMillis()
        val f = File(dir(c), "$stamp~" + original.path.replace('/', '|'))
        runCatching { original.copyTo(f, overwrite = true) }
    }

    fun versionsOf(c: Context, path: String): List<Version> = (dir(c).listFiles() ?: emptyArray()).mapNotNull { f ->
        val i = f.name.indexOf('~'); if (i < 0) return@mapNotNull null
        val orig = f.name.substring(i + 1).replace('|', '/')
        if (orig != path) null else Version(f, orig, f.name.substring(0, i).toLongOrNull() ?: f.lastModified())
    }.sortedByDescending { it.at }

    fun restore(v: Version) { v.file.copyTo(File(v.original), overwrite = true) }

    fun prune(c: Context) {
        val now = System.currentTimeMillis()
        dir(c).listFiles()?.forEach { f -> val t = f.name.substringBefore('~').toLongOrNull() ?: f.lastModified(); if (now - t > KEEP_MS) f.delete() }
    }
}
