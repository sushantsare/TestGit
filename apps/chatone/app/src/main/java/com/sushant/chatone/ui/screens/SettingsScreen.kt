package com.sushant.chatone.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as SystemSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.chatone.App
import com.sushant.chatone.R
import com.sushant.chatone.data.AccountState
import com.sushant.chatone.data.ThemeMode
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.LocalNav
import com.sushant.chatone.ui.LocalSnack
import com.sushant.chatone.ui.components.AppCard
import com.sushant.chatone.ui.components.Avatar
import com.sushant.chatone.ui.components.NavRow
import com.sushant.chatone.ui.components.ScreenScaffold
import com.sushant.chatone.ui.components.SectionHeader
import com.sushant.chatone.ui.components.SegmentRow
import com.sushant.chatone.ui.components.SwitchRow
import com.sushant.chatone.ui.go
import com.sushant.chatone.ui.problemTexts
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalSpacing
import com.sushant.chatone.ui.theme.isDark

/** Settings: profile, privacy, appearance, notifications, account, about. Toggles apply at once. */
@Composable
fun SettingsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val texts = problemTexts()
    val s by vm.settings.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val me = (account as? AccountState.Ready)?.me
    var hidden by remember { mutableStateOf<Boolean?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var notifOk by remember { mutableStateOf(true) }
    var batteryOk by remember { mutableStateOf(true) }
    val app = ctx.applicationContext as App
    LaunchedEffect(me?.id) { hidden = runCatching { vm.repo.myProfileRow()?.hiddenFromSearch }.getOrNull() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notifOk = app.notifier.canPost()
        batteryOk = Build.VERSION.SDK_INT < 23 || ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
    }

    ScreenScaffold(stringResource(R.string.tab_settings)) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            if (me != null) {
                AppCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().clickable { nav.go("profile") }.padding(sp.l).testTag("open_profile"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(me.displayName, me.id, Dimens.avatarList)
                        Spacer(Modifier.width(sp.l))
                        Column(Modifier.weight(1f)) {
                            Text(me.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("@${me.username}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            SectionHeader(stringResource(R.string.settings_privacy))
            AppCard(Modifier.fillMaxWidth()) {
                SwitchRow(
                    Icons.Outlined.VisibilityOff, stringResource(R.string.hide_from_search), stringResource(R.string.hide_from_search_sub),
                    hidden == true, enabled = hidden != null && me != null, tag = "hide_search",
                ) { on ->
                    val old = hidden
                    hidden = on
                    vm.act(onError = { hidden = old; snack.show(texts(it)) }) {
                        vm.repo.updateProfile(me!!.displayName, me.bio, on)
                    }
                }
            }
            SectionHeader(stringResource(R.string.settings_appearance))
            SegmentRow(
                listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                s.theme.ordinal, "theme",
            ) { vm.setTheme(ThemeMode.entries[it]) }
            Spacer(Modifier.height(sp.m))
            val dark = isDark(s.theme)
            AppCard(Modifier.fillMaxWidth()) {
                SwitchRow(
                    Icons.Outlined.Contrast, stringResource(R.string.pure_black),
                    stringResource(if (dark) R.string.pure_black_sub else R.string.pure_black_sub_off),
                    s.pureBlack && dark, enabled = dark, tag = "pure_black",
                ) { vm.setPureBlack(it) }
            }
            SectionHeader(stringResource(R.string.settings_notifications))
            AppCard(Modifier.fillMaxWidth()) {
                NavRow(
                    Icons.Outlined.Notifications, stringResource(R.string.notif_settings),
                    stringResource(if (notifOk) R.string.notif_on else R.string.notif_off), "open_notif",
                ) {
                    val i = Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(SystemSettings.EXTRA_APP_PACKAGE, ctx.packageName)
                    runCatching { ctx.startActivity(i) }
                }
                if (!batteryOk) {
                    NavRow(Icons.Outlined.BatteryAlert, stringResource(R.string.battery_title), stringResource(R.string.battery_fix), "fix_battery") {
                        requestBatteryExemption(ctx)
                    }
                }
            }
            SectionHeader(stringResource(R.string.settings_account))
            AppCard(Modifier.fillMaxWidth()) {
                NavRow(Icons.AutoMirrored.Outlined.Logout, stringResource(R.string.sign_out), me?.let { "@${it.username}" }, "sign_out") { confirmSignOut = true }
            }
            SectionHeader(stringResource(R.string.settings_about))
            AppCard(Modifier.fillMaxWidth()) {
                NavRow(Icons.Outlined.Info, stringResource(R.string.about_title), tag = "open_about") { nav.go("about") }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.sign_out_title)) },
            text = { Text(stringResource(R.string.sign_out_body)) },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; vm.act(onError = { snack.show(texts(it)) }) { vm.repo.signOut() } }, modifier = Modifier.testTag("confirm_sign_out")) {
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Opens the system prompt that lets ChatOne run in the background (reliable notifications). */
fun requestBatteryExemption(ctx: android.content.Context) {
    val direct = Intent(SystemSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
    runCatching { ctx.startActivity(direct) }.onFailure {
        runCatching { ctx.startActivity(Intent(SystemSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
}
