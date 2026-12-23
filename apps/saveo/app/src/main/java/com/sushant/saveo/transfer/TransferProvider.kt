package com.sushant.saveo.transfer

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.sushant.saveo.SaveoApp
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileNotFoundException

/**
 * Read-only access to each saved item for the one-tap move to SaveOne: content://com.sushant.saveo.transfer/item/<id>.
 * Not exported — SaveOne can open an item only with the read grant Saveo attaches to the transfer intent.
 * Works for hidden saves (private vault) and Gallery saves alike, without temporary copies.
 */
class TransferProvider : ContentProvider() {
    override fun onCreate() = true

    private fun item(uri: Uri) = uri.lastPathSegment?.toLongOrNull()?.let { id ->
        val app = context!!.applicationContext as SaveoApp
        runBlocking { app.database.dao().byId(id) }
    }?.takeIf { it.deletedAt == null }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("read only")
        val it = item(uri) ?: throw FileNotFoundException(uri.toString())
        val src = Uri.parse(it.mediaUri)
        return if (src.scheme == "file") ParcelFileDescriptor.open(File(src.path!!), ParcelFileDescriptor.MODE_READ_ONLY)
        else context!!.contentResolver.openFileDescriptor(src, "r") ?: throw FileNotFoundException(uri.toString())
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val c = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
        item(uri)?.let { c.addRow(arrayOf(it.originalName, it.sizeBytes)) }
        return c
    }

    override fun getType(uri: Uri): String? = item(uri)?.mime
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
