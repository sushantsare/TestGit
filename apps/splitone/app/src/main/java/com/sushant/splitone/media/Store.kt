package com.sushant.splitone.media

import android.content.Context
import java.io.File

/** Parts live in the app's private files (hidden from the gallery): files/splits/<id>/part_<n>.mp4 + thumb_<n>.jpg. */
object Store {
    fun dir(context: Context, splitId: Long): File = File(File(context.filesDir, "splits"), splitId.toString()).apply { mkdirs() }
    fun part(context: Context, splitId: Long, n: Int): File = File(dir(context, splitId), "part_$n.mp4")
    fun thumb(context: Context, splitId: Long, n: Int): File = File(dir(context, splitId), "thumb_$n.jpg")
    fun delete(context: Context, splitId: Long) { File(File(context.filesDir, "splits"), splitId.toString()).deleteRecursively() }
    fun deleteAll(context: Context) { File(context.filesDir, "splits").deleteRecursively() }
    fun freeBytes(context: Context): Long = context.filesDir.usableSpace
}
