@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.saveone.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.saveone.BuildConfig
import com.sushant.saveone.R
import com.sushant.saveone.data.Diagnostics
import com.sushant.saveone.data.Formats
import com.sushant.saveone.data.Settings
import com.sushant.saveone.ui.MainViewModel
import com.sushant.saveone.ui.Screen
import com.sushant.saveone.ui.components.AppIcon
import com.sushant.saveone.ui.components.ColorIcon
import com.sushant.saveone.ui.components.ConnectedGroup
import com.sushant.saveone.ui.components.EmptyState
import com.sushant.saveone.ui.components.GlossyButton
import com.sushant.saveone.ui.components.Group
import com.sushant.saveone.ui.components.MediaImage
import com.sushant.saveone.ui.components.ScreenTitle
import com.sushant.saveone.ui.components.SectionLabel
import com.sushant.saveone.ui.components.SettingRow
import com.sushant.saveone.ui.components.TonalButton
import com.sushant.saveone.ui.components.dpToPx
import com.sushant.saveone.ui.components.rememberHaptics
import com.sushant.saveone.ui.theme.Dimens
import com.sushant.saveone.ui.theme.LocalSaveOne
import com.sushant.saveone.ui.theme.LocalSpacing
import com.sushant.saveone.ui.theme.StatNumber
import com.sushant.saveone.ui.theme.ThemeMode
import com.sushant.saveone.work.Notifier
import kotlinx.coroutines.launch

/** Inner-screen top bar (medium flexible): back button, then a big title with an optional line under it. */
@Composable
fun SubTopBar(title: String, onBack: () -> Unit, subtitle: String? = null, action: (@Composable () -> Unit)? = null) {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs).heightIn(min = Dimens.toolbarHeight), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("back")) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
            Spacer(Modifier.weight(1f))
            action?.invoke()
        }
        Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(horizontal = sp.l + sp.xs).semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = sp.l + sp.xs, vertical = sp.xxs))
        Spacer(Modifier.height(sp.m))
    }
}

/** Settings. [authenticate] shows the fingerprint / PIN sheet (needed before turning App lock on). */
@Composable
fun SettingsScreen(vm: MainViewModel, authenticate: (onOk: () -> Unit) -> Unit, lockAvailable: Boolean, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val bin by vm.bin.collectAsStateWithLifecycle()
    val kept by vm.keptUsage.collectAsStateWithLifecycle()
    var notifAsk by rememberSaveable { mutableStateOf(false) }
    var showAllAsk by rememberSaveable { mutableStateOf(false) }
    var keepSheet by rememberSaveable { mutableStateOf(false) }
    var hiddenCount by rememberSaveable { mutableIntStateOf(0) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }
    LaunchedEffect(resumeTick) { vm.loadKeptUsage() }
    val canNotify = remember(resumeTick, s.alerts) { Notifier.canNotify(ctx) }
    val sp = LocalSpacing.current
    val nothingHidden = stringResource(R.string.nothing_hidden)

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.repo.prefs.notifAsked = true
        if (ok) vm.updateSettings { it.copy(alerts = true) }
        resumeTick++
    }
    fun openNotifSettings() {
        runCatching { ctx.startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, ctx.packageName)) }
    }
    fun toggleAlerts() {
        if (s.alerts) { vm.updateSettings { it.copy(alerts = false) }; return }
        val needsPerm = Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPerm) notifAsk = true
        else if (!Notifier.canNotify(ctx)) openNotifSettings()
        else vm.updateSettings { it.copy(alerts = true) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = Dimens.bottomBarPad).widthIn(max = Dimens.maxContent).testTag("settings_list")) {
        ScreenTitle(stringResource(R.string.settings), Modifier.statusBarsPadding().padding(start = sp.l + sp.xs, end = sp.m, top = sp.s))

        SectionLabel(stringResource(R.string.sec_appearance))
        val darkish = s.theme != ThemeMode.LIGHT
        val themeRow: @Composable () -> Unit = {
            Column(Modifier.padding(horizontal = sp.l, vertical = sp.m + sp.xxs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorIcon(Icons.Rounded.Palette)
                    Spacer(Modifier.width(sp.l))
                    Text(stringResource(R.string.set_theme), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(sp.m))
                ConnectedGroup(
                    ThemeMode.entries.map { stringResource(themeLabel(it)) }, ThemeMode.entries.indexOf(s.theme),
                    { i -> vm.updateSettings { it.copy(theme = ThemeMode.entries[i]) } },
                    icons = listOf(Icons.Rounded.BrightnessAuto, Icons.Rounded.LightMode, Icons.Rounded.DarkMode),
                    tagPrefix = "theme", fill = true, modifier = Modifier.testTag("theme_row"),
                )
            }
        }
        val pureRow: @Composable () -> Unit = {
            SettingRow(Icons.Rounded.Contrast, Color.Unspecified, stringResource(R.string.set_pure_black), stringResource(R.string.set_pure_black_d), checked = s.pureBlack, modifier = Modifier.testTag("pure_black")) {
                vm.updateSettings { it.copy(pureBlack = !it.pureBlack) }
            }
        }
        val wallRow: @Composable () -> Unit = {
            SettingRow(Icons.Rounded.Wallpaper, Color.Unspecified, stringResource(R.string.set_dynamic), stringResource(R.string.set_dynamic_d), checked = s.dynamicColor) {
                vm.updateSettings { it.copy(dynamicColor = !it.dynamicColor) }
            }
        }
        val appearance = buildList {
            add(themeRow)
            if (darkish) add(pureRow)   // Pure black only matters in dark mode (shown for Auto and Dark)
            if (Build.VERSION.SDK_INT >= 31) add(wallRow)
        }
        Group(Modifier, *appearance.toTypedArray())

        SectionLabel(stringResource(R.string.sec_saving))
        Group(
            Modifier,
            {
                Column(Modifier.padding(horizontal = sp.l, vertical = sp.m + sp.xxs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ColorIcon(Icons.Rounded.Save)
                        Spacer(Modifier.width(sp.l))
                        Text(stringResource(R.string.set_new_saves), style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(sp.m))
                    ConnectedGroup(
                        listOf(stringResource(R.string.new_saves_hidden_short), stringResource(R.string.new_saves_gallery)),
                        if (s.newSavesVisible) 1 else 0, { i -> vm.updateSettings { it.copy(newSavesVisible = i == 1) } },
                        icons = listOf(Icons.Rounded.Lock, Icons.Rounded.PhotoLibrary), tagPrefix = "newsaves", fill = true, modifier = Modifier.testTag("new_saves_row"),
                    )
                    Spacer(Modifier.height(sp.s))
                    Text(
                        stringResource(if (s.newSavesVisible) R.string.new_saves_gallery_d else R.string.new_saves_hidden_d),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            {
                SettingRow(Icons.Rounded.Visibility, Color.Unspecified, stringResource(R.string.set_show_all), stringResource(R.string.set_show_all_d)) {
                    scope.launch { hiddenCount = vm.repo.hiddenIds().size; if (hiddenCount == 0) vm.showSnack(nothingHidden) else showAllAsk = true }
                }
            },
            {
                val sub = if (s.keepDays <= 0) stringResource(R.string.keep_off_d)
                else pluralStringResource(R.plurals.keep_on_d, s.keepDays, s.keepDays, kept.first, sizeText(kept.second))
                SettingRow(Icons.Rounded.History, Color.Unspecified, stringResource(R.string.set_keep), sub, modifier = Modifier.testTag("keep_row"),
                    trailing = { Text(keepLabel(s.keepDays), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }) { keepSheet = true }
            },
            {
                SettingRow(Icons.Rounded.AutoAwesome, Color.Unspecified, stringResource(R.string.set_autosave), stringResource(R.string.set_autosave_d), checked = s.autoSave) {
                    vm.updateSettings { it.copy(autoSave = !it.autoSave) }
                }
            },
            {
                val blocked = s.alerts && !canNotify
                SettingRow(
                    Icons.Rounded.NotificationsActive, Color.Unspecified, stringResource(R.string.set_alerts),
                    stringResource(if (blocked) R.string.set_alerts_blocked else R.string.set_alerts_d),
                    checked = s.alerts, subtitleColor = if (blocked) MaterialTheme.colorScheme.error else null,
                ) { if (blocked) openNotifSettings() else toggleAlerts() }
            },
        )

        SectionLabel(stringResource(R.string.sec_privacy))
        Group(Modifier, {
            SettingRow(
                Icons.Rounded.Fingerprint, Color.Unspecified, stringResource(R.string.set_lock),
                stringResource(if (lockAvailable) R.string.set_lock_d else R.string.set_lock_unavailable),
                checked = s.appLock, enabled = lockAvailable || s.appLock,
            ) {
                if (s.appLock) vm.updateSettings { it.copy(appLock = false) }
                else authenticate { vm.updateSettings { it.copy(appLock = true) } }
            }
        })

        SectionLabel(stringResource(R.string.sec_data))
        val connected = status.connected.sortedBy { it.ordinal }.joinToString(" · ") { it.label }.ifBlank { stringResource(R.string.not_connected) }
        val dataRows = buildList<@Composable () -> Unit> {
            add { SettingRow(Icons.Rounded.FolderOpen, Color.Unspecified, stringResource(R.string.set_folders), connected, modifier = Modifier.testTag("folders_row")) { vm.openSetup(true) } }
            if (vm.saveoInstalled) add { SettingRow(Icons.Rounded.DriveFileMove, Color.Unspecified, stringResource(R.string.set_import), stringResource(R.string.set_import_d), modifier = Modifier.testTag("import_row")) { vm.openImport() } }
            add { SettingRow(Icons.Rounded.Delete, Color.Unspecified, stringResource(R.string.set_bin), pluralStringResource(R.plurals.set_bin_d, bin.size, bin.size)) { vm.go(Screen.BIN) } }
        }
        Group(Modifier, *dataRows.toTypedArray())

        SectionLabel(stringResource(R.string.sec_more))
        Group(Modifier, {
            SettingRow(Icons.Rounded.Info, Color.Unspecified, stringResource(R.string.set_about), stringResource(R.string.version_x, BuildConfig.VERSION_NAME)) { vm.go(Screen.ABOUT) }
        })
    }

    if (keepSheet) KeepSheet(s.keepDays, onDismiss = { keepSheet = false }) { d -> keepSheet = false; vm.setKeepDays(d) }
    if (showAllAsk) AlertDialog(
        onDismissRequest = { showAllAsk = false },
        title = { Text(pluralStringResource(R.plurals.show_all_q, hiddenCount, hiddenCount)) },
        text = { Text(stringResource(R.string.show_all_body)) },
        confirmButton = { TextButton(onClick = { showAllAsk = false; vm.showAllInGallery() }, modifier = Modifier.testTag("show_all_ok")) { Text(stringResource(R.string.show_in_gallery)) } },
        dismissButton = { TextButton(onClick = { showAllAsk = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (notifAsk) AlertDialog(
        onDismissRequest = { notifAsk = false },
        title = { Text(stringResource(R.string.notif_reason_title)) },
        text = { Text(stringResource(R.string.notif_reason_body)) },
        confirmButton = {
            TextButton(onClick = {
                notifAsk = false
                val activity = ctx as? android.app.Activity
                if (Build.VERSION.SDK_INT >= 33) {
                    val permanentlyDenied = vm.repo.prefs.notifAsked && activity != null &&
                        !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                    if (permanentlyDenied) openNotifSettings() else notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }) { Text(stringResource(R.string.allow)) }
        },
        dismissButton = { TextButton(onClick = { notifAsk = false }) { Text(stringResource(R.string.not_now)) } },
    )
}

@Composable
private fun keepLabel(days: Int): String = if (days <= 0) stringResource(R.string.keep_off) else pluralStringResource(R.plurals.keep_days, days, days)

/** Keep statuses: Off / 3 / 7 / 14 days. */
@Composable
private fun KeepSheet(current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val sp = LocalSpacing.current
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = sp.xl).padding(bottom = sp.xl)) {
            Text(stringResource(R.string.set_keep), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(sp.s))
            Text(stringResource(R.string.keep_sheet_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(sp.l))
            val choices = Settings.KEEP_CHOICES
            ConnectedGroup(choices.map { keepLabel(it) }, choices.indexOf(current).coerceAtLeast(0), { onPick(choices[it]) }, tagPrefix = "keep", fill = true)
        }
    }
}

private fun sizeText(b: Long): String = when {
    b >= 1024L * 1024 * 1024 -> "%.1f GB".format(b / 1024f / 1024f / 1024f)
    b >= 1024 * 1024 -> "%.0f MB".format(b / 1024f / 1024f)
    b >= 1024 -> "%d KB".format(b / 1024)
    else -> "$b B"
}

private fun themeLabel(m: ThemeMode) = when (m) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

/** Recycle bin: one row per item with a Restore button, and Restore all / Empty bin at the bottom. */
@Composable
fun BinScreen(vm: MainViewModel, onBack: () -> Unit) {
    val bin by vm.bin.collectAsStateWithLifecycle()
    var confirmEmpty by rememberSaveable { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Long?>(null) }
    val px = dpToPx(Dimens.thumb)
    val sp = LocalSpacing.current
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SubTopBar(stringResource(R.string.bin_title), onBack, subtitle = pluralStringResource(R.plurals.bin_sub, bin.size, bin.size))
            if (bin.isEmpty()) EmptyState(stringResource(R.string.bin_empty_title), stringResource(R.string.bin_empty_body), icon = Icons.Rounded.Delete)
            else LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = Dimens.gridBottom)) {
                item {
                    Group(Modifier, *bin.mapIndexed { _, it ->
                        val row: @Composable () -> Unit = {
                            val uri = it.binPath?.let { p -> Uri.fromFile(java.io.File(p)) } ?: Uri.parse(it.mediaUri)
                            val days = Formats.binDaysLeft(it.deletedAt ?: 0)
                            Row(Modifier.fillMaxWidth().clickable { picked = it.id }.padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(Dimens.thumb).clip(androidx.compose.foundation.shape.RoundedCornerShape(Dimens.thumbCorner)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                                    MediaImage(uri, it.mediaKind, Modifier.fillMaxSize(), sizePx = px)
                                }
                                Spacer(Modifier.width(sp.m + sp.xxs))
                                Column(Modifier.weight(1f)) {
                                    val kind = stringResource(if (it.mediaKind == com.sushant.saveone.data.MediaKind.VIDEO) R.string.video else R.string.photo)
                                    Text(if (it.durationMs > 0) "$kind · ${Formats.duration(it.durationMs)}" else kind, style = MaterialTheme.typography.titleMedium)
                                    Text(pluralStringResource(R.plurals.days_left, days, days), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                androidx.compose.material3.FilledTonalIconButton(onClick = { vm.restore(listOf(it.id)) }) {
                                    Icon(Icons.Rounded.RestoreFromTrash, stringResource(R.string.restore))
                                }
                            }
                        }
                        row
                    }.toTypedArray())
                }
                item {
                    Text(stringResource(R.string.bin_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = sp.xl + sp.xs, vertical = sp.l))
                }
            }
        }
        if (bin.isNotEmpty()) Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(sp.l),
            horizontalArrangement = Arrangement.spacedBy(sp.m),
        ) {
            TonalButton(stringResource(R.string.restore_all), { vm.restore(bin.map { it.id }) }, icon = Icons.Rounded.Restore, large = true)
            androidx.compose.material3.Button(
                onClick = { confirmEmpty = true }, shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                modifier = Modifier.heightIn(min = Dimens.toolbarHeight - sp.s).testTag("empty_bin"),
            ) { Icon(Icons.Rounded.DeleteForever, null); Spacer(Modifier.width(sp.s)); Text(stringResource(R.string.empty_bin), style = MaterialTheme.typography.titleMedium) }
        }
    }
    if (confirmEmpty) AlertDialog(
        onDismissRequest = { confirmEmpty = false },
        title = { Text(pluralStringResource(R.plurals.empty_bin_q, bin.size, bin.size)) },
        text = { Text(stringResource(R.string.empty_bin_body)) },
        confirmButton = { TextButton(onClick = { confirmEmpty = false; vm.emptyBin() }) { Text(stringResource(R.string.delete_forever), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text(stringResource(R.string.cancel)) } },
    )
    picked?.let { id ->
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(stringResource(R.string.bin_title)) },
            text = { Text(stringResource(R.string.empty_bin_body)) },
            confirmButton = { TextButton(onClick = { picked = null; vm.restore(listOf(id)) }) { Text(stringResource(R.string.restore)) } },
            dismissButton = { TextButton(onClick = { picked = null; vm.deleteForever(listOf(id)) }) { Text(stringResource(R.string.delete_forever), color = MaterialTheme.colorScheme.error) } },
        )
    }
}

/** Hidden Diagnostics (5 taps on the version in About): stat cards, Folder check, crash log, bug report. */
@Composable
fun DiagnosticsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val usage by vm.usage.collectAsStateWithLifecycle()
    val tick by vm.crashTick.collectAsStateWithLifecycle()
    val saved by vm.savedAll.collectAsStateWithLifecycle()
    val kept by vm.keptUsage.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadKeptUsage() }
    val crashes = remember(tick) { vm.repo.diagnostics.crashes() }
    var open by remember { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxSize()) {
        SubTopBar(stringResource(R.string.set_diag), onBack, subtitle = stringResource(R.string.diag_sub))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = Dimens.maxContent)) {
            Column(Modifier.padding(horizontal = sp.l), verticalArrangement = Arrangement.spacedBy(Dimens.gridGap)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gridGap)) {
                    Stat(stringResource(R.string.diag_opens), "${usage[Diagnostics.OPENS] ?: 0}", Icons.Rounded.Visibility, cs.primaryContainer, cs.onPrimaryContainer, MaterialShapes.Cookie9Sided.toShape(), Modifier.weight(1f))
                    Stat(stringResource(R.string.diag_saved), "${saved.size}", Icons.Rounded.Download, cs.tertiaryContainer, cs.onTertiaryContainer, MaterialShapes.Clover4Leaf.toShape(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.gridGap)) {
                    Stat(stringResource(R.string.diag_crashes_n), "${crashes.size}", Icons.Rounded.BugReport, LocalSaveOne.current.successContainer, LocalSaveOne.current.onSuccessContainer, MaterialShapes.Sunny.toShape(), Modifier.weight(1f))
                    Stat(stringResource(R.string.diag_kept), "${kept.first}", Icons.Rounded.History, cs.secondaryContainer, cs.onSecondaryContainer, MaterialShapes.Pentagon.toShape(), Modifier.weight(1f))
                }
            }
            SectionLabel(stringResource(R.string.folder_check))
            Group(Modifier, {
                SettingRow(Icons.Rounded.Search, Color.Unspecified, stringResource(R.string.folder_check), stringResource(R.string.folder_check_d), modifier = Modifier.testTag("diag_folder_check")) {
                    vm.openFolderCheck(Screen.DIAG)
                }
            })
            SectionLabel(stringResource(R.string.diag_crashes))
            if (crashes.isEmpty()) Group(Modifier, {
                Row(Modifier.padding(sp.l), verticalAlignment = Alignment.CenterVertically) {
                    ColorIcon(Icons.Rounded.Verified, tint = LocalSaveOne.current.success)
                    Spacer(Modifier.width(sp.l))
                    Column {
                        Text(stringResource(R.string.diag_no_crashes), style = MaterialTheme.typography.titleMedium)
                        Text("SaveOne ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE}", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                }
            }) else Group(Modifier, *crashes.map { c ->
                val row: @Composable () -> Unit = {
                    Row(Modifier.fillMaxWidth().clickable { open = c.text }.padding(sp.l), verticalAlignment = Alignment.CenterVertically) {
                        ColorIcon(Icons.Rounded.BugReport, tint = cs.error)
                        Spacer(Modifier.width(sp.l))
                        Column(Modifier.weight(1f)) {
                            Text(Diagnostics.fmt(c.time), style = MaterialTheme.typography.bodyLarge)
                            Text(c.title, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
                row
            }.toTypedArray())
            Spacer(Modifier.height(sp.l))
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(sp.l), horizontalArrangement = Arrangement.spacedBy(sp.m)) {
            GlossyButton(stringResource(R.string.export_log), vm::exportLog, Modifier.weight(1f).testTag("export_log"), icon = Icons.Rounded.Share)
            TonalButton(stringResource(R.string.clear), vm::clearCrashes, icon = Icons.Rounded.DeleteSweep, large = true)
        }
    }
    open?.let { text ->
        AlertDialog(
            onDismissRequest = { open = null },
            confirmButton = { TextButton(onClick = { open = null }) { Text(stringResource(R.string.done)) } },
            text = { Text(text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) },
        )
    }
}

@Composable
private fun Stat(label: String, value: String, icon: ImageVector, bg: Color, fg: Color, shape: Shape, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Surface(modifier, shape = MaterialTheme.shapes.extraLarge, color = bg) {
        Column(Modifier.padding(sp.l + sp.xxs).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(sp.s)) {
            Box(Modifier.size(Dimens.statShape).clip(shape).background(fg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = bg) }
            Text(value, style = StatNumber, color = fg)
            Text(label, style = MaterialTheme.typography.titleSmall, color = fg)
        }
    }
}

/** About: big scalloped icon, name, version (tap it 5 times for Diagnostics), developer, licences. */
@Composable
fun AboutScreen(onBack: () -> Unit, onSecret: () -> Unit) {
    val ctx = LocalContext.current
    val email = stringResource(R.string.dev_email)
    val subject = stringResource(R.string.email_subject)
    var taps by remember { mutableIntStateOf(0) }
    var licences by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxSize()) {
        SubTopBar("", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = sp.xl).widthIn(max = Dimens.maxContent)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(Dimens.aboutShape).clip(MaterialShapes.Cookie12Sided.toShape()).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                    AppIcon(Dimens.aboutIcon)
                }
                Spacer(Modifier.height(sp.l + sp.xxs))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(sp.s))
                Surface(
                    shape = CircleShape, color = cs.secondaryContainer,
                    modifier = Modifier.clip(CircleShape).clickable { taps++; if (taps >= 5) { taps = 0; onSecret() } }.testTag("version_chip"),
                ) {
                    Text(stringResource(R.string.version_x, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.labelLarge, color = cs.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = sp.l, vertical = sp.s))
                }
                Spacer(Modifier.height(sp.m + sp.xxs))
                Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = Dimens.tileMin * 2).padding(horizontal = sp.xl))
            }
            SectionLabel(stringResource(R.string.about_developer))
            Group(
                Modifier,
                { SettingRow(Icons.Rounded.Person, Color.Unspecified, stringResource(R.string.dev_name), stringResource(R.string.developed_by), trailing = {}) {} },
                {
                    SettingRow(Icons.Rounded.Mail, Color.Unspecified, email, stringResource(R.string.tap_to_email)) {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).putExtra(Intent.EXTRA_SUBJECT, subject)) }
                    }
                },
            )
            SectionLabel(stringResource(R.string.about_legal))
            Group(Modifier, { SettingRow(Icons.Rounded.Description, Color.Unspecified, stringResource(R.string.about_licences), null) { licences = true } })
        }
    }
    if (licences) AlertDialog(
        onDismissRequest = { licences = false },
        confirmButton = { TextButton(onClick = { licences = false }) { Text(stringResource(R.string.done)) } },
        title = { Text(stringResource(R.string.about_licences)) },
        text = { Text(stringResource(R.string.licences_text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.verticalScroll(rememberScrollState())) },
    )
}

/** App lock: the app stays composed underneath; a big burst-shaped fingerprint button and Unlock. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    val cs = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    Box(Modifier.fillMaxSize().background(cs.surface).clickable(enabled = true, onClick = {}).testTag("lock_screen"), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(sp.xxl)) {
            AppIcon(Dimens.lockAppIcon)
            Spacer(Modifier.height(sp.xl))
            Text(stringResource(R.string.locked_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(sp.s))
            Text(stringResource(R.string.locked_body), color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(sp.xxxl + sp.xxl))
            Box(
                Modifier.size(Dimens.lockShape).clip(MaterialShapes.SoftBurst.toShape()).background(cs.primaryContainer)
                    .clickable(role = Role.Button) { haptics.tick(); onUnlock() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Fingerprint, stringResource(R.string.unlock), tint = cs.onPrimaryContainer, modifier = Modifier.size(Dimens.lockIcon)) }
            Spacer(Modifier.height(sp.xxxl))
            GlossyButton(stringResource(R.string.unlock), onUnlock, Modifier.width(Dimens.unlockWidth))
        }
    }
}

