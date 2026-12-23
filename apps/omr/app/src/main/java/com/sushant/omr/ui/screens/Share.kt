package com.sushant.omr.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android checks the folder on disk here, so it is done off the main thread. */
suspend fun shareUri(ctx: Context, file: File): Uri = withContext(Dispatchers.IO) { FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file) }

/** Opens Android's share menu with the PDF. */
suspend fun sharePdf(ctx: Context, file: File) {
    val uri = shareUri(ctx, file)
    val send = Intent(Intent.ACTION_SEND).setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(file.name, uri) // carries the read grant and the preview to the share menu
    ctx.startActivity(Intent.createChooser(send, null))
}
