@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.newsone.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.newsone.BuildConfig
import com.sushant.newsone.R
import com.sushant.newsone.data.Keep
import com.sushant.newsone.data.Notify
import com.sushant.newsone.data.ThemeMode
import com.sushant.newsone.data.today
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.LocalNav
import com.sushant.newsone.ui.LocalSnack
import com.sushant.newsone.ui.components.Group
import com.sushant.newsone.ui.components.GroupPos
import com.sushant.newsone.ui.components.GroupedItem
import com.sushant.newsone.ui.components.ItemRow
import com.sushant.newsone.ui.components.Label
import com.sushant.newsone.ui.components.ScreenScaffold
import com.sushant.newsone.ui.components.SegmentRow
import com.sushant.newsone.ui.components.groupPos
import com.sushant.newsone.ui.components.keepLabel
import com.sushant.newsone.ui.components.rememberHaptics
import com.sushant.newsone.ui.components.shortDate
import com.sushant.newsone.ui.components.timeLabel
import com.sushant.newsone.ui.go
import com.sushant.newsone.ui.theme.LocalSpacing
import com.sushant.newsone.ui.theme.isDark
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Settings (designer §27). Toggles apply instantly; no Save button; no Diagnostics row (hidden in About). */
@Composable
fun SettingsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val s by vm.settings.collectAsStateWithLifecycle()
    var keepDialog by rememberSaveable { mutableStateOf(false) }
    var themeDialog by rememberSaveable { mutableStateOf(false) }
    var timeDialog by rememberSaveable { mutableStateOf(false) }
    var readerSheet by rememberSaveable { mutableStateOf(false) }
    var pdfDialog by rememberSaveable { mutableStateOf(false) }
    var pendingNotif by rememberSaveable { mutableStateOf("") } // "summary" | "reminder"
    val notifOff = stringResource(R.string.notifications_off)
    val openSettingsLabel = stringResource(R.string.open_settings)
    val exportFailed = stringResource(R.string.export_failed)
    val badFile = stringResource(R.string.import_bad)
    val pdfDone = stringResource(R.string.pdf_done)
    val activity = ctx as? android.app.Activity
    fun openNotificationSettings() {
        runCatching {
            ctx.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName))
        }
    }
    var canNotify by remember { mutableStateOf(Notify.canNotify(ctx)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        canNotify = Notify.canNotify(ctx)
        onPauseOrDispose { }
    }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        canNotify = Notify.canNotify(ctx)
        if (ok) {
            if (pendingNotif == "summary") vm.setSummary(true) else vm.setReminder(true)
        } else if (Build.VERSION.SDK_INT >= 33 && activity != null && !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            snack.show(notifOff, openSettingsLabel) { openNotificationSettings() }
        } else {
            snack.show(notifOff)
        }
        pendingNotif = ""
    }

    /** Notifications are asked only here, when he turns one on (never in the guide or at launch). */
    fun toggleNotif(kind: String, on: Boolean) {
        haptics.tick()
        val set: (Boolean) -> Unit = { if (kind == "summary") vm.setSummary(it) else vm.setReminder(it) }
        when {
            on -> set(false)

            Build.VERSION.SDK_INT >= 33 && !Notify.canNotify(ctx) -> { pendingNotif = kind
                askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }

            !Notify.canNotify(ctx) -> openNotificationSettings()

            else -> set(true)
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri) { n -> snack.show(if (n < 0) exportFailed else ctx.resources.getQuantityString(R.plurals.export_done, n, n)) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri) { n -> snack.show(if (n < 0) badFile else ctx.resources.getQuantityString(R.plurals.import_done, n, n)) }
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            vm.setWeeklyBackup(true, uri.toString())
        }
    }
    val bookmarksLabel = stringResource(R.string.bookmarks)
    var pdfRange by remember { mutableStateOf(Triple(0L, 0L, false)) }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            val (from, to, bm) = pdfRange
            val title = if (bm) bookmarksLabel else "${shortDateText(from)} – ${shortDateText(to)}"
            vm.exportPdf(uri, title, from, to, bm) { ok -> snack.show(if (ok) pdfDone else exportFailed) }
        }
    }

    ScreenScaffold(stringResource(R.string.settings_title), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.l)) {
            Label(stringResource(R.string.grp_fetching))
            Group {
                GroupedItem(GroupPos.FIRST, onClick = {
                    haptics.tick()
                    vm.setAutoFetch(!s.autoFetch)
                }, modifier = Modifier.testTag("auto_fetch")) {
                    ItemRow(stringResource(R.string.auto_fetch), stringResource(R.string.auto_fetch_body), trailing = { Switch(s.autoFetch, null) })
                }
                GroupedItem(GroupPos.LAST, onClick = { keepDialog = true }, modifier = Modifier.testTag("keep_old")) {
                    ItemRow(stringResource(R.string.keep_old), keepLabel(s.keep, s.customKeepDays), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                }
            }

            Label(stringResource(R.string.grp_notifications))
            Group {
                GroupedItem(GroupPos.FIRST, onClick = { toggleNotif("summary", s.summaryOn) }, modifier = Modifier.testTag("daily_summary")) {
                    ItemRow(stringResource(R.string.daily_summary), stringResource(if (s.summaryOn && !canNotify) R.string.notif_blocked else R.string.daily_summary_body), trailing = { Switch(s.summaryOn && canNotify, null) })
                }
                GroupedItem(GroupPos.MIDDLE, onClick = { toggleNotif("reminder", s.reminderOn) }, modifier = Modifier.testTag("reminder")) {
                    ItemRow(
                        stringResource(R.string.revision_reminder),
                        if (s.reminderOn && !canNotify) {
                            stringResource(R.string.notif_blocked)
                        } else if (s.reminderOn) {
                            stringResource(R.string.reminder_at, timeLabel(s.reminderMinutes))
                        } else {
                            stringResource(R.string.off)
                        },
                        trailing = { Switch(s.reminderOn && canNotify, null) },
                    )
                }
                GroupedItem(GroupPos.LAST, onClick = { timeDialog = true }, modifier = Modifier.testTag("reminder_time")) {
                    ItemRow(stringResource(R.string.reminder_time), timeLabel(s.reminderMinutes), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                }
            }

            Label(stringResource(R.string.grp_appearance))
            val dark = isDark(s.theme)
            val rows = listOfNotNull("theme", if (dark) "black" else null, if (Build.VERSION.SDK_INT >= 31) "dynamic" else null, "reader")
            Group {
                rows.forEachIndexed { i, r ->
                    val pos = groupPos(i, rows.size)
                    when (r) {
                        "theme" -> GroupedItem(pos, onClick = { themeDialog = true }, modifier = Modifier.testTag("theme")) {
                            ItemRow(stringResource(R.string.theme), stringResource(listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark)[s.theme.ordinal]), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                        }

                        "black" -> GroupedItem(pos, onClick = {
                            haptics.tick()
                            vm.setPureBlack(!s.pureBlack)
                        }, modifier = Modifier.testTag("pure_black")) {
                            ItemRow(stringResource(R.string.pure_black), stringResource(R.string.pure_black_body), trailing = { Switch(s.pureBlack, null) })
                        }

                        "dynamic" -> GroupedItem(pos, onClick = {
                            haptics.tick()
                            vm.setDynamic(!s.dynamicColor)
                        }, modifier = Modifier.testTag("dynamic_color")) {
                            ItemRow(stringResource(R.string.wallpaper_colours), trailing = { Switch(s.dynamicColor, null) })
                        }

                        else -> GroupedItem(pos, onClick = { readerSheet = true }, modifier = Modifier.testTag("reader_text_setting")) {
                            ItemRow(stringResource(R.string.reader_text), stringResource(R.string.text_settings), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                        }
                    }
                }
            }

            Label(stringResource(R.string.grp_data))
            Group {
                GroupedItem(GroupPos.FIRST, onClick = { exportLauncher.launch("newsone-backup-${LocalDate.now()}.json") }, modifier = Modifier.testTag("export")) {
                    ItemRow(stringResource(R.string.backup_export), stringResource(R.string.backup_export_body))
                }
                GroupedItem(GroupPos.MIDDLE, onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, modifier = Modifier.testTag("import")) {
                    ItemRow(stringResource(R.string.backup_import), stringResource(R.string.backup_import_body))
                }
                GroupedItem(GroupPos.MIDDLE, onClick = {
                    haptics.tick()
                    if (s.weeklyBackup) {
                        vm.setWeeklyBackup(false, null)
                    } else if (s.backupFolder.isBlank()) {
                        folderLauncher.launch(null)
                    } else {
                        vm.setWeeklyBackup(true, null)
                    }
                }, modifier = Modifier.testTag("weekly_backup")) {
                    ItemRow(stringResource(R.string.weekly_backup), stringResource(if (s.backupFolder.isBlank()) R.string.weekly_backup_body else R.string.weekly_backup_folder_set), trailing = { Switch(s.weeklyBackup, null) })
                }
                if (s.weeklyBackup) {
                    GroupedItem(GroupPos.MIDDLE, onClick = { folderLauncher.launch(null) }, modifier = Modifier.testTag("backup_folder")) {
                        ItemRow(stringResource(R.string.backup_folder), stringResource(R.string.change_folder), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                    }
                }
                GroupedItem(GroupPos.LAST, onClick = { pdfDialog = true }, modifier = Modifier.testTag("export_pdf")) {
                    ItemRow(stringResource(R.string.export_pdf), stringResource(R.string.export_pdf_body), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                }
            }

            Label(stringResource(R.string.grp_about))
            GroupedItem(GroupPos.SINGLE, onClick = { nav.go("about") }, modifier = Modifier.testTag("open_about")) {
                ItemRow(stringResource(R.string.about_newsone), stringResource(R.string.about_version, BuildConfig.VERSION_NAME), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
            }
            Spacer(Modifier.height(sp.xl))
        }
    }

    if (keepDialog) {
        KeepDialog(s.keep, s.customKeepDays, onDismiss = { keepDialog = false }) { k, days ->
            vm.setKeep(k, days)
            keepDialog = false
        }
    }
    if (themeDialog) {
        AlertDialog(
            onDismissRequest = { themeDialog = false },
            title = { Text(stringResource(R.string.theme)) },
            text = {
                SegmentRow(listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)), s.theme.ordinal, "theme_pick") {
                    vm.setTheme(ThemeMode.entries[it])
                }
            },
            confirmButton = { TextButton(onClick = { themeDialog = false }, modifier = Modifier.testTag("theme_ok")) { Text(stringResource(R.string.done)) } },
        )
    }
    if (timeDialog) {
        val st = rememberTimePickerState(s.reminderMinutes / 60, s.reminderMinutes % 60, is24Hour = false)
        AlertDialog(
            onDismissRequest = { timeDialog = false },
            title = { Text(stringResource(R.string.reminder_time)) },
            text = { TimePicker(st) },
            confirmButton = {
                TextButton(onClick = {
                    timeDialog = false
                    vm.setReminder(s.reminderOn, st.hour * 60 + st.minute)
                }, modifier = Modifier.testTag("time_ok")) { Text(stringResource(R.string.done)) }
            },
            dismissButton = { TextButton(onClick = { timeDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (readerSheet) ReaderTextDialog(vm) { readerSheet = false }
    if (pdfDialog) {
        PdfDialog(onDismiss = { pdfDialog = false }) { from, to, bookmarks ->
            pdfDialog = false
            pdfRange = Triple(from, to, bookmarks)
            pdfLauncher.launch(if (bookmarks) "newsone-bookmarks.pdf" else "newsone-${shortDateText(from)}-${shortDateText(to)}.pdf".replace(' ', '-'))
        }
    }
}

private fun shortDateText(day: Long) = shortDate(day)

/** Keep old news: 3 months · 6 months · 1 year · Forever · Custom (number of days). */
@Composable
private fun KeepDialog(current: Keep, customDays: Int, onDismiss: () -> Unit, onPick: (Keep, Int?) -> Unit) {
    var pick by rememberSaveable { mutableStateOf(current) }
    var days by rememberSaveable { mutableStateOf(customDays.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.keep_old)) },
        text = {
            Column {
                Keep.entries.forEach { k ->
                    Row(Modifier.fillMaxWidth().testTag("keep_${k.name}"), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(pick == k, { pick = k })
                        Text(if (k == Keep.CUSTOM) stringResource(R.string.keep_custom) else keepLabel(k, customDays), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (pick == Keep.CUSTOM) {
                    OutlinedTextField(
                        days, { v -> days = v.filter { it.isDigit() }.take(4) }, label = { Text(stringResource(R.string.days)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("keep_days"),
                    )
                }
                Text(stringResource(R.string.keep_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(pick, if (pick == Keep.CUSTOM) days.toIntOrNull() else null) }, modifier = Modifier.testTag("keep_ok")) { Text(stringResource(R.string.done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Export PDF: a date range of one-liners, or bookmarks. */
@Composable
private fun PdfDialog(onDismiss: () -> Unit, onGo: (Long, Long, Boolean) -> Unit) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val range = rememberDateRangePickerState(
        initialSelectedStartDateMillis = LocalDate.ofEpochDay(today() - 30).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        initialSelectedEndDateMillis = LocalDate.ofEpochDay(today()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_pdf)) },
        text = {
            Column {
                SegmentRow(listOf(stringResource(R.string.pdf_range), stringResource(R.string.bookmarks)), mode, "pdf_mode") { mode = it }
                if (mode == 0) DateRangePicker(range, title = null, headline = null, showModeToggle = true, modifier = Modifier.height(LocalSpacing.current.huge * 6))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val f = range.selectedStartDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() } ?: (today() - 30)
                val t = range.selectedEndDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() } ?: f
                onGo(f, t, mode == 1)
            }, modifier = Modifier.testTag("pdf_go")) { Text(stringResource(R.string.export)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Reader text defaults (same controls as the reader's Aa sheet). */
@Composable
private fun ReaderTextDialog(vm: AppVm, onDismiss: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val scales = listOf(0.9f, 1f, 1.15f, 1.3f)
    val spacings = listOf(1.4f, 1.6f, 1.85f)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reader_text)) },
        text = {
            Column {
                Text(stringResource(R.string.text_size), style = MaterialTheme.typography.labelLarge)
                SegmentRow(listOf("A−", "A", "A+", "A++"), scales.indexOfFirst { it >= s.readerScale - 0.01f }.coerceAtLeast(0), "set_text_size") { vm.setReader(scales[it], s.readerSpacing, s.readerFont, s.keepScreenOn) }
                Spacer(Modifier.height(LocalSpacing.current.m))
                Text(stringResource(R.string.line_spacing), style = MaterialTheme.typography.labelLarge)
                SegmentRow(listOf(stringResource(R.string.spacing_tight), stringResource(R.string.spacing_normal), stringResource(R.string.spacing_loose)), spacings.indexOfFirst { it >= s.readerSpacing - 0.01f }.coerceAtLeast(0), "set_spacing") { vm.setReader(s.readerScale, spacings[it], s.readerFont, s.keepScreenOn) }
                Spacer(Modifier.height(LocalSpacing.current.m))
                Text(stringResource(R.string.font), style = MaterialTheme.typography.labelLarge)
                SegmentRow(listOf(stringResource(R.string.font_sans), stringResource(R.string.font_serif)), s.readerFont.ordinal, "set_font") { vm.setReader(s.readerScale, s.readerSpacing, com.sushant.newsone.data.ReaderFont.entries[it], s.keepScreenOn) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}
