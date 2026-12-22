package com.sushant.gymone.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.BackupData
import com.sushant.gymone.data.DeviceState
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.components.AppCard
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.Btn
import com.sushant.gymone.ui.components.ConfirmDialog
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.ScreenScaffold
import com.sushant.gymone.ui.components.SwitchRow
import com.sushant.gymone.ui.theme.LocalSpacing
import kotlinx.coroutines.launch


/** Creates the backup file in Google Drive through Android's own file screen; no sign-in inside the app. */
@Composable
fun rememberDriveConnect(vm: AppVm, onResult: (Boolean) -> Unit): () -> Unit {
    val snack = LocalSnack.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(com.sushant.gymone.data.Backup.MIME)) { uri -> if (uri != null) vm.connectDrive(uri, onResult) }
    return { try { launcher.launch(com.sushant.gymone.data.Backup.FILE) } catch (e: android.content.ActivityNotFoundException) { snack.show("No file app found") } }
}

/** Pick a backup file, check it, then ask before anything is replaced. */
@Composable
fun rememberRestore(vm: AppVm, onDone: () -> Unit): (Boolean) -> Unit {
    val snack = LocalSnack.current
    var found by remember { mutableStateOf<BackupData?>(null) }
    val check: (BackupData?) -> Unit = { b -> if (b == null) snack.show("This file is not a GymOne backup, or it could not be opened") else found = b }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.readBackup(uri, check) }
    found?.let { b ->
        ConfirmDialog("Restore this backup?", "Saved ${whenText(b.createdAt)}, with ${b.workouts.size} workouts. It replaces everything in the app now.", "Restore", { found = null }) { vm.restore(b) { onDone() } }
    }
    return { fromDrive ->
        if (fromDrive) vm.readBackup(null, check) else try { launcher.launch(arrayOf("application/json", "application/octet-stream", "text/*")) } catch (e: android.content.ActivityNotFoundException) { snack.show("No file app found") }
    }
}

@Composable
fun BackupScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val dev by vm.device.collectAsStateWithLifecycle()
    var busy by remember { mutableStateOf(false) }
    val connect = rememberDriveConnect(vm) { ok -> snack.show(if (ok) "Backed up to the file you chose" else "Could not write the backup file") }
    val restore = rememberRestore(vm) { snack.show("Backup restored") }
    BackupContent(
        dev, busy, onBack = { nav.popBackStack() }, onConnect = connect,
        onNow = { busy = true; vm.backupNow { ok -> busy = false; snack.show(if (ok) "Backed up" else "Backup failed. Check the internet and try again") } },
        onRestore = { restore(true) }, onFile = { restore(false) },
        onAuto = { v -> vm.deviceSet({ it.copy(driveOn = v) }) }, onPhone = { v -> vm.deviceSet({ it.copy(phoneCopy = v) }, backup = v) },
        onDisconnect = { vm.disconnectDrive() },
    )
}

@Composable
fun BackupContent(
    dev: DeviceState, busy: Boolean, onBack: () -> Unit, onConnect: () -> Unit, onNow: () -> Unit, onRestore: () -> Unit, onFile: () -> Unit,
    onAuto: (Boolean) -> Unit, onPhone: (Boolean) -> Unit, onDisconnect: () -> Unit,
) {
    val sp = LocalSpacing.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val linked = dev.driveUri.isNotEmpty()
    val phone = android.os.Build.VERSION.SDK_INT >= 29
    ScreenScaffold("Backup and restore", onBack) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            AppCard {
                Text("Google Drive", style = MaterialTheme.typography.titleMedium)
                if (linked) {
                    Text(when { dev.driveFailed -> "Backup failed"; dev.lastDrive > 0 -> "Backed up"; else -> "Connected" }, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = sp.m).testTag("backup_state"))
                    Text(
                        when { dev.driveFailed && dev.lastDrive > 0 -> "Last good backup ${whenText(dev.lastDrive)}"; dev.driveFailed -> "Try again, or connect once more"; dev.lastDrive > 0 -> whenText(dev.lastDrive).replaceFirstChar { it.uppercase() }; else -> "No backup yet" },
                        style = MaterialTheme.typography.bodyMedium, color = muted,
                    )
                    Spacer(Modifier.height(sp.l))
                    Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                        if (dev.driveFailed) BigButton("Connect again", onConnect, Modifier.weight(1f).testTag("drive_connect")) else BigButton(if (busy) "Backing up" else "Back up now", onNow, Modifier.weight(1f).testTag("backup_now"), enabled = !busy)
                        BigButton("Restore", onRestore, Modifier.weight(1f).testTag("backup_restore"), Btn.TONAL)
                    }
                } else {
                    Text("Android opens its file screen. Choose Drive on the left, then tap Save. After that it is automatic.", style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.padding(top = sp.xs, bottom = sp.l))
                    BigButton("Connect Google Drive", onConnect, Modifier.fillMaxWidth().testTag("drive_connect"), Btn.TONAL, R.drawable.ic_add_to_drive)
                }
            }
            Spacer(Modifier.height(sp.l))
            GroupColumn {
                val n = 1 + (if (phone) 1 else 0) + if (linked) 2 else 0
                var i = 0
                if (linked) SwitchRow(i++, n, "Back up after every workout", "Google Drive", dev.driveOn, "backup_auto", onChange = onAuto)
                if (phone) SwitchRow(i++, n, "Copy on this phone", "Downloads, GymOne folder", dev.phoneCopy, "backup_phone", onChange = onPhone)
                GroupRow(i++, n, "Restore from a file", "Choose a backup file", Modifier.testTag("backup_file"), onClick = onFile)
                if (linked) GroupRow(i, n, "Disconnect Google Drive", "Backups in Drive stay there", Modifier.testTag("drive_off"), onClick = onDisconnect)
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}
