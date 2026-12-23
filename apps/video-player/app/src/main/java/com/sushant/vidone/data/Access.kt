package com.sushant.vidone.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

/**
 * File access: "All files access" on Android 11+ (to find every video and subtitle, rename, move and delete),
 * READ/WRITE_EXTERNAL_STORAGE below that. Asked in the setup guide's File access step (skippable) and from the
 * Library's "Allow access" card; re-checked every time the app comes back to the front.
 */
object Access {
    fun has(context: Context): Boolean = if (Build.VERSION.SDK_INT >= 30) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    val legacyPermissions = arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)

    /** Android 11+: opens the system "All files access" page for this app. Returns false below Android 11. */
    fun openAllFilesPage(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        val ok = runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, ("package:${context.packageName}").toUri())) }.isSuccess
        if (!ok) runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        return true
    }

    fun openAppSettings(context: Context) {
        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ("package:${context.packageName}").toUri())) }
    }
}
