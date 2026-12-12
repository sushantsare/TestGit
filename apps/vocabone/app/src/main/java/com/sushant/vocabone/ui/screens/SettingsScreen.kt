@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.vocabone.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.vocabone.BuildConfig
import com.sushant.vocabone.R
import com.sushant.vocabone.data.Reminders
import com.sushant.vocabone.data.ThemeMode
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.LocalSnack
import com.sushant.vocabone.ui.components.Group
import com.sushant.vocabone.ui.components.GroupPos
import com.sushant.vocabone.ui.components.GroupedItem
import com.sushant.vocabone.ui.components.ItemRow
import com.sushant.vocabone.ui.components.Label
import com.sushant.vocabone.ui.components.SegmentRow
import com.sushant.vocabone.ui.components.TabTitle
import com.sushant.vocabone.ui.components.rememberHaptics
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.LocalSpacing
import com.sushant.vocabone.ui.theme.isDark
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val GOALS = listOf(10, 20, 30, 50)

fun timeLabel(minutes: Int): String = LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))

/** Settings (designer §27). Toggles apply instantly; no Save button; no Diagnostics row (hidden). */
@Composable
fun SettingsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val ctx = LocalContext.current
    val haptics = rememberHaptics()
    val s by vm.settings.collectAsStateWithLifecycle()
    var goalDialog by rememberSaveable { mutableStateOf(false) }
    var timeDialog by rememberSaveable { mutableStateOf(false) }
    var importUri by rememberSaveable { mutableStateOf<String?>(null) }
    val badFile = stringResource(R.string.import_bad)
    val exportFailed = stringResource(R.string.export_failed)
    val notifOff = stringResource(R.string.notifications_off)
    val openSettingsLabel = stringResource(R.string.open_settings)
    val activity = ctx as? android.app.Activity
    fun openNotificationSettings() {
        runCatching {
            ctx.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName),
            )
        }
    }
    // re-checked every time the screen resumes (the user may have changed it in system settings)
    var canNotify by remember { mutableStateOf(Reminders.canNotify(ctx)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        canNotify = Reminders.canNotify(ctx)
        onPauseOrDispose { }
    }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        canNotify = Reminders.canNotify(ctx)
        if (ok) {
            vm.setReminder(true)
        } else if (Build.VERSION.SDK_INT >= 33 && activity != null &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            // denied for good: the system won't ask again, so offer the settings page instead
            snack.show(notifOff, openSettingsLabel) { openNotificationSettings() }
        } else {
            snack.show(notifOff)
        }
    }
    val reminderBlocked = s.reminderOn && !canNotify
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri) { n -> snack.show(if (n < 0) exportFailed else ctx.resources.getQuantityString(R.plurals.export_done, n, n)) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importUri = uri.toString() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().verticalScroll(rememberScrollState())) {
        TabTitle(stringResource(R.string.nav_settings))
        Column(Modifier.padding(horizontal = sp.l)) {
            Label(stringResource(R.string.appearance))
            SegmentRow(
                listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                s.theme.ordinal, "theme",
            ) { vm.setTheme(ThemeMode.entries[it]) }
            Spacer(Modifier.height(sp.s))
            val dark = isDark(s.theme)
            val canDynamic = Build.VERSION.SDK_INT >= 31
            val rows = listOfNotNull(if (dark) "black" else null, if (canDynamic) "dynamic" else null)
            Group {
                rows.forEachIndexed { i, r ->
                    val pos = com.sushant.vocabone.ui.components.groupPos(i, rows.size)
                    if (r == "black") {
                        GroupedItem(pos, onClick = {
                            haptics.tick()
                            vm.setPureBlack(!s.pureBlack)
                        }, modifier = Modifier.testTag("pure_black")) {
                            ItemRow(stringResource(R.string.pure_black), stringResource(R.string.pure_black_sub), trailing = { Switch(s.pureBlack, null) })
                        }
                    } else {
                        GroupedItem(pos, onClick = {
                            haptics.tick()
                            vm.setDynamic(!s.dynamicColor)
                        }, modifier = Modifier.testTag("dynamic_color")) {
                            ItemRow(stringResource(R.string.wallpaper_colours), trailing = { Switch(s.dynamicColor, null) })
                        }
                    }
                }
            }

            Label(stringResource(R.string.goal_reminder))
            Group {
                GroupedItem(GroupPos.FIRST, onClick = { goalDialog = true }, modifier = Modifier.testTag("daily_goal")) {
                    ItemRow(stringResource(R.string.daily_goal), pluralStringResource(R.plurals.goal_value, s.dailyGoal, s.dailyGoal), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                }
                GroupedItem(GroupPos.MIDDLE, onClick = {
                    haptics.tick()
                    if (reminderBlocked) {
                        openNotificationSettings()
                    } else if (!s.reminderOn && Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(ctx)) {
                        askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.setReminder(!s.reminderOn)
                    }
                }, modifier = Modifier.testTag("reminder")) {
                    if (reminderBlocked) {
                        // reminder is on but notifications were turned off in system settings
                        ItemRow(
                            stringResource(R.string.reminder), stringResource(R.string.reminder_blocked),
                            trailing = { Text(stringResource(R.string.turn_on), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("reminder_turn_on")) },
                        )
                    } else {
                        ItemRow(stringResource(R.string.reminder), stringResource(R.string.reminder_sub, timeLabel(s.reminderMinutes)), trailing = { Switch(s.reminderOn, null) })
                    }
                }
                GroupedItem(GroupPos.MIDDLE, onClick = { timeDialog = true }, modifier = Modifier.testTag("reminder_time")) {
                    ItemRow(stringResource(R.string.reminder_time), timeLabel(s.reminderMinutes), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                }
                // the system page for this one notification channel (sound, vibration, pop-up)
                GroupedItem(GroupPos.LAST, onClick = {
                    Reminders.createChannel(ctx)
                    runCatching {
                        ctx.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, Reminders.CHANNEL),
                        )
                    }
                }, modifier = Modifier.testTag("reminder_channel")) {
                    ItemRow(stringResource(R.string.reminder_style), stringResource(R.string.reminder_style_sub))
                }
            }

            Label(stringResource(R.string.practice))
            Group {
                GroupedItem(GroupPos.FIRST, onClick = { nav.go("setup_quiz?exam=false") }, modifier = Modifier.testTag("quiz_defaults")) {
                    ItemRow(stringResource(R.string.quiz_defaults), pluralStringResource(R.plurals.n_questions, s.quiz.count, s.quiz.count), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                }
                GroupedItem(GroupPos.MIDDLE, onClick = { nav.go("setup_quiz?exam=true") }, modifier = Modifier.testTag("exam_defaults")) {
                    ItemRow(stringResource(R.string.exam_defaults), pluralStringResource(R.plurals.n_questions, s.exam.count, s.exam.count) + " · " + (if (s.exam.mark.off) stringResource(R.string.off) else s.exam.mark.label), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
                }
                GroupedItem(GroupPos.LAST, onClick = {
                    haptics.tick()
                    vm.setAutofill(!s.autofill)
                }, modifier = Modifier.testTag("autofill_setting")) {
                    ItemRow(stringResource(R.string.auto_fill), stringResource(R.string.autofill_setting_sub), trailing = { Switch(s.autofill, null) })
                }
            }

            Label(stringResource(R.string.backup))
            Group {
                GroupedItem(GroupPos.FIRST, onClick = { exportLauncher.launch("vocabone-backup-${LocalDate.now()}.json") }, modifier = Modifier.testTag("export")) {
                    ItemRow(stringResource(R.string.export_words), stringResource(R.string.export_sub))
                }
                // what the backup file includes: words always, the rest by switch (his choice)
                GroupedItem(GroupPos.MIDDLE, onClick = {
                    haptics.tick()
                    vm.setBackupParts(!s.backupMistakes, s.backupHistory)
                }, modifier = Modifier.testTag("backup_mistakes")) {
                    ItemRow(stringResource(R.string.backup_include_mistakes), stringResource(R.string.backup_include_mistakes_sub), trailing = { Switch(s.backupMistakes, null) })
                }
                GroupedItem(GroupPos.MIDDLE, onClick = {
                    haptics.tick()
                    vm.setBackupParts(s.backupMistakes, !s.backupHistory)
                }, modifier = Modifier.testTag("backup_history")) {
                    ItemRow(stringResource(R.string.backup_include_history), stringResource(R.string.backup_include_history_sub), trailing = { Switch(s.backupHistory, null) })
                }
                GroupedItem(GroupPos.LAST, onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, modifier = Modifier.testTag("import")) {
                    ItemRow(stringResource(R.string.import_words), stringResource(R.string.import_sub))
                }
            }

            Label(stringResource(R.string.about))
            GroupedItem(GroupPos.SINGLE, onClick = { nav.go("about") }, modifier = Modifier.testTag("open_about")) {
                ItemRow(stringResource(R.string.about_vocabone), stringResource(R.string.version, BuildConfig.VERSION_NAME), trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null) })
            }
            Spacer(Modifier.height(sp.xl))
        }
    }

    if (goalDialog) {
        var pick by rememberSaveable { mutableStateOf(GOALS.indexOf(s.dailyGoal).takeIf { it >= 0 } ?: 1) }
        AlertDialog(
            onDismissRequest = { goalDialog = false },
            title = { Text(stringResource(R.string.daily_goal)) },
            text = { SegmentRow(GOALS.map { it.toString() }, pick, "goal") { pick = it } },
            confirmButton = {
                TextButton(onClick = {
                    vm.setGoal(GOALS[pick])
                    goalDialog = false
                }, modifier = Modifier.testTag("goal_ok")) { Text(stringResource(R.string.done)) }
            },
            dismissButton = { TextButton(onClick = { goalDialog = false }) { Text(stringResource(R.string.cancel)) } },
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
    importUri?.let { u ->
        AlertDialog(
            onDismissRequest = { importUri = null },
            title = { Text(stringResource(R.string.import_title)) },
            text = { Text(stringResource(R.string.import_body)) },
            confirmButton = {
                TextButton(onClick = {
                    importUri = null
                    vm.import(android.net.Uri.parse(u), replace = false) { n -> snack.show(if (n < 0) badFile else ctx.resources.getQuantityString(R.plurals.import_done, n, n)) }
                }, modifier = Modifier.testTag("import_merge")) {
                    Text(stringResource(R.string.import_merge))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    importUri = null
                    vm.import(android.net.Uri.parse(u), replace = true) { n -> snack.show(if (n < 0) badFile else ctx.resources.getQuantityString(R.plurals.import_done, n, n)) }
                }) {
                    Text(stringResource(R.string.import_replace))
                }
            },
        )
    }
}
