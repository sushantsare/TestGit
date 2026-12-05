package com.sushant.splitone.ui.screens

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.splitone.R
import com.sushant.splitone.data.Reminder
import com.sushant.splitone.data.ThemeMode
import com.sushant.splitone.media.SplitPlan
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.LocalNav
import com.sushant.splitone.ui.LocalSnack
import com.sushant.splitone.ui.components.AppCard
import com.sushant.splitone.ui.components.ConfirmDialog
import com.sushant.splitone.ui.components.NavRow
import com.sushant.splitone.ui.components.ScreenScaffold
import com.sushant.splitone.ui.components.SectionHeader
import com.sushant.splitone.ui.components.SegmentRow
import com.sushant.splitone.ui.components.SwitchRow
import com.sushant.splitone.ui.components.targetLabel
import com.sushant.splitone.ui.go
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalSpacing
import com.sushant.splitone.ui.theme.isDark

/** Settings (designer §27). Everything applies instantly; no Save button. No Diagnostics row (hidden). */
@Composable
fun SettingsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val all by vm.splits.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<String?>(null) }
    val noLock = stringResource(R.string.lock_none)
    val lengthOptions = listOf(0) + SplitPlan.PRESETS
    val lengthLabel: @Composable (Int) -> String = { m ->
        if (m == 0) stringResource(R.string.length_last_used, s.lastPartSec) else stringResource(R.string.sec_label, m)
    }
    val reminderLabel: @Composable (Reminder) -> String = { r ->
        stringResource(
            when (r) {
                Reminder.OFF -> R.string.reminder_off
                Reminder.MIN30 -> R.string.reminder_30
                Reminder.HOURS2 -> R.string.reminder_2h
                Reminder.NEXT_DAY -> R.string.reminder_day
            },
        )
    }

    ScreenScaffold(stringResource(R.string.settings_title), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            SectionHeader(stringResource(R.string.settings_appearance))
            SegmentRow(
                listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                s.theme.ordinal, "theme",
            ) { vm.setTheme(ThemeMode.entries[it]) }
            // Pure black only makes sense, and only shows, while the app is dark
            if (isDark(s.theme)) {
                Spacer(Modifier.height(sp.m))
                AppCard(Modifier.fillMaxWidth()) {
                    SwitchRow(Icons.Outlined.Contrast, stringResource(R.string.pure_black), stringResource(R.string.pure_black_sub), s.pureBlack, tag = "pure_black") { vm.setPureBlack(it) }
                }
            }

            SectionHeader(stringResource(R.string.settings_splitting))
            AppCard(Modifier.fillMaxWidth()) {
                InfoRow(Icons.Outlined.Timer, stringResource(R.string.default_length), lengthLabel(s.lengthMode), "set_length") { dialog = "length" }
                InfoRow(Icons.AutoMirrored.Outlined.Send, stringResource(R.string.post_to), stringResource(targetLabel(s.target)), "set_target") { vm.openTargetSheet(null) }
                InfoRow(Icons.Outlined.Notifications, stringResource(R.string.reminder_title), reminderLabel(s.reminder), "set_reminder") { dialog = "reminder" }
            }

            SectionHeader(stringResource(R.string.settings_security))
            AppCard(Modifier.fillMaxWidth()) {
                SwitchRow(Icons.Outlined.Fingerprint, stringResource(R.string.app_lock), stringResource(R.string.app_lock_sub), s.appLock, tag = "app_lock") { on ->
                    val allowed = if (Build.VERSION.SDK_INT >= 30) {
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    } else {
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                    }
                    if (on && BiometricManager.from(ctx).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) snack.show(noLock) else vm.setAppLock(on)
                }
                val list = all.orEmpty()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).padding(start = sp.l, end = sp.xs, top = sp.xs, bottom = sp.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Storage, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(sp.l))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.storage_used), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            pluralStringResource(R.plurals.storage_sub, list.size, list.size, SplitPlan.size(vm.storageUsed(list))),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("storage_sub"),
                        )
                    }
                    if (list.isNotEmpty()) {
                        TextButton(onClick = { dialog = "delete_all" }, modifier = Modifier.testTag("delete_all")) {
                            Text(stringResource(R.string.delete_all), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            SectionHeader(stringResource(R.string.settings_about))
            AppCard(Modifier.fillMaxWidth()) {
                NavRow(Icons.Outlined.Info, stringResource(R.string.about_app), tag = "open_about") { nav.go("about") }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }

    when (dialog) {
        "length" -> ChoiceDialog(
            stringResource(R.string.default_length), lengthOptions, s.lengthMode, { lengthLabel(it) }, "length",
            onDismiss = { dialog = null },
        ) { vm.setLengthMode(it); dialog = null }

        "reminder" -> ChoiceDialog(
            stringResource(R.string.reminder_title), Reminder.entries, s.reminder, { reminderLabel(it) }, "reminder",
            onDismiss = { dialog = null },
        ) { vm.setReminder(it); dialog = null }

        "delete_all" -> ConfirmDialog(
            stringResource(R.string.delete_all_title), stringResource(R.string.delete_all_body), stringResource(R.string.delete_all),
            onDismiss = { dialog = null },
        ) { dialog = null; vm.deleteAll() }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, value: String, tag: String, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable(onClick = onClick).padding(horizontal = sp.l, vertical = sp.m).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(sp.l))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<T>, selected: T, label: @Composable (T) -> String, tag: String, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    val sp = LocalSpacing.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEachIndexed { i, o ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).selectable(selected = o == selected, role = Role.RadioButton) { onPick(o) }
                            .testTag("${tag}_$i"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = o == selected, onClick = null)
                        Spacer(Modifier.width(sp.m))
                        Text(label(o), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
