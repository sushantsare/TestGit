@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.gymone.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.BuildConfig
import com.sushant.gymone.R
import com.sushant.gymone.data.DeviceState
import com.sushant.gymone.data.Logic
import com.sushant.gymone.data.Reminder
import com.sushant.gymone.data.Settings
import com.sushant.gymone.data.ThemeMode
import com.sushant.gymone.data.Workout
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.NumberDialog
import com.sushant.gymone.ui.components.ScreenScaffold
import com.sushant.gymone.ui.components.SectionHeader
import com.sushant.gymone.ui.components.Sheet
import com.sushant.gymone.ui.components.Stepper
import com.sushant.gymone.ui.components.SwitchRow
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped
import com.sushant.gymone.ui.theme.isDark
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch



private const val STEP = 15
private const val MIN_REST = 15
private const val MAX_REST = 600
private const val HOUR = 60

fun timeText(minutes: Int): String = LocalTime.of(minutes / HOUR, minutes % HOUR).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)).uppercase()

/** "today, 7:10 AM" / "Mon 21 Dec, 7:10 AM" */
fun whenText(ms: Long): String {
    val t = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
    val day = if (t.toLocalDate() == LocalDate.now()) "today" else Logic.dateText(t.toLocalDate().toEpochDay())
    return "$day, ${timeText(t.hour * HOUR + t.minute)}"
}

private val themeNames = listOf("Follow phone", "Light", "Dark")

@Composable
fun SettingsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val dev by vm.device.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val ask = rememberReminderAsk(vm) { snack.show("Allow notifications for GymOne in phone settings") }
    val dark = isDark(s.theme)
    ScreenScaffold("Settings", { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen).testTag("settings_list")) {
            SectionHeader("Workout")
            GroupColumn {
                GroupRow(0, 3, "Rest timer", "Heavy ${Logic.clock(s.restHeavy.toLong())}, small ${Logic.clock(s.restSmall.toLong())}", Modifier.testTag("set_rest"), onClick = { open = "rest" })
                SwitchRow(1, 3, "Vibrate and beep", "When rest is over", s.restAlert, "set_alert") { v -> vm.set { it.copy(restAlert = v) } }
                SwitchRow(2, 3, "Keep screen on", "During a workout", s.keepScreenOn, "set_screen") { v -> vm.set { it.copy(keepScreenOn = v) } }
            }
            SectionHeader("Reminder")
            SwitchRow(0, 1, "Morning reminder", "${timeText(s.reminderAt)} on training days", s.reminderOn && Reminder.canNotify(ctx), "set_reminder", onRow = { open = "time" }) { v -> if (v) ask(null) else vm.reminder(false) }
            SectionHeader("Appearance")
            GroupColumn {
                val n = if (dark) 2 else 1
                GroupRow(0, n, "Theme", themeNames[s.theme.ordinal], Modifier.testTag("set_theme"), onClick = { open = "theme" })
                if (dark) SwitchRow(1, 2, "Pure black", "Darker dark mode for OLED screens", s.pureBlack, "pure_black") { v -> vm.set { it.copy(pureBlack = v) } }
            }
            SectionHeader("More")
            GroupColumn {
                GroupRow(0, 3, "Goal weight", Logic.kg(s.goalKg), Modifier.testTag("set_goal"), onClick = { open = "goal" })
                GroupRow(1, 3, "Backup and restore", backupLine(dev), Modifier.testTag("open_backup"), onClick = { nav.go("backup") })
                GroupRow(2, 3, "About", "Version ${BuildConfig.VERSION_NAME}", Modifier.testTag("open_about"), onClick = { nav.go("about") })
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
    when (open) {
        "rest" -> RestSheet(s, { open = null }) { a, b -> vm.set { it.copy(restHeavy = a, restSmall = b) } }
        "goal" -> NumberDialog("Goal weight in kg", s.goalKg, 30.0..200.0, true, { open = null }) { v -> vm.set { it.copy(goalKg = v) } }
        "time" -> TimeDialog(s.reminderAt, { open = null }) { t -> ask(t) }
        "theme" -> Sheet({ open = null }, "Theme", tag = "theme_sheet") {
            GroupColumn {
                themeNames.forEachIndexed { i, n ->
                    val on = s.theme.ordinal == i
                    GroupRow(i, 3, n, modifier = Modifier.semantics { selected = on }.testTag("theme_$i"), selected = on, onClick = { vm.set { it.copy(theme = ThemeMode.entries[i]) }; open = null }, trailing = if (on) { { Icon(painterResource(R.drawable.ic_check), null) } } else null)
                }
            }
        }
    }
}

fun backupLine(d: DeviceState) = when { d.driveFailed -> "Google Drive backup failed"; d.lastBackup > 0 -> "Last backup ${whenText(d.lastBackup)}"; d.driveOn || d.phoneCopy -> "On, after every workout"; else -> "Off" }

/** Turns the reminder on after Android's own permission question; a refusal keeps it off and says where to change it. */
@Composable
fun rememberReminderAsk(vm: AppVm, onRefused: () -> Unit): (Int?) -> Unit {
    val ctx = LocalContext.current
    var at by rememberSaveable { mutableIntStateOf(-1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.reminder(ok, at.takeIf { it >= 0 })
        if (!ok) onRefused()
    }
    return { minutes ->
        at = minutes ?: -1
        when {
            Reminder.canNotify(ctx) -> vm.reminder(true, minutes)
            android.os.Build.VERSION.SDK_INT >= 33 -> launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else -> { vm.reminder(false, minutes); onRefused() }
        }
    }
}

@Composable
fun TimeDialog(start: Int, onClose: () -> Unit, onSave: (Int) -> Unit) {
    val t = rememberTimePickerState(start / HOUR, start % HOUR, false)
    AlertDialog(
        onDismissRequest = onClose, title = { Text("Reminder time") },
        text = { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            // the picker draws its digits in the display style; ours is sized for the big day title
            val type = MaterialTheme.typography
            MaterialTheme(typography = type.copy(displayLarge = type.displaySmall.capped())) { TimePicker(t) }
        } },
        confirmButton = { TextButton({ onSave(t.hour * HOUR + t.minute); onClose() }, Modifier.testTag("time_save")) { Text("Save") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

@Composable
private fun RestSheet(s: Settings, onClose: () -> Unit, onSave: (Int, Int) -> Unit) {
    val sp = LocalSpacing.current
    var a by rememberSaveable { mutableIntStateOf(s.restHeavy) }
    var b by rememberSaveable { mutableIntStateOf(s.restSmall) }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    Sheet(onClose, "Rest timer", "Heavy is for big lifts like squat and bench press. An exercise with its own rest time in Plan keeps it.", "rest_sheet") {
        Column(verticalArrangement = Arrangement.spacedBy(sp.m)) {
            val st = MaterialTheme.typography.headlineSmall
            Stepper(Logic.clock(a.toLong()), "", "heavy", { a = (a - STEP).coerceAtLeast(MIN_REST) }, { a = (a + STEP).coerceAtMost(MAX_REST) }, { type = "a" }, size = Dimens.stepperSmall, label = "Heavy", style = st)
            Stepper(Logic.clock(b.toLong()), "", "small", { b = (b - STEP).coerceAtLeast(MIN_REST) }, { b = (b + STEP).coerceAtMost(MAX_REST) }, { type = "b" }, size = Dimens.stepperSmall, label = "Small", style = st)
        }
        Spacer(Modifier.height(sp.l))
        BigButton("Save", { onSave(a, b); onClose() }, Modifier.fillMaxWidth().testTag("rest_save"))
    }
    if (type != null) NumberDialog("Rest in seconds", (if (type == "a") a else b).toDouble(), MIN_REST.toDouble()..MAX_REST.toDouble(), false, { type = null }) { if (type == "a") a = it.toInt() else b = it.toInt() }
}
