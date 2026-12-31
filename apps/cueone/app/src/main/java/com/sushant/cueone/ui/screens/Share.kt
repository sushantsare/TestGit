package com.sushant.cueone.ui.screens

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Android checks the folder on disk here, so it is done off the main thread. */
suspend fun shareUri(ctx: Context, file: File): Uri = withContext(Dispatchers.IO) { FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file) }
