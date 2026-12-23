package com.sushant.omr.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.omr.R
import com.sushant.omr.data.ThemeMode
import com.sushant.omr.ui.AppVm
import com.sushant.omr.ui.LocalNav
import com.sushant.omr.ui.components.GroupRow
import com.sushant.omr.ui.components.LookCard
import com.sushant.omr.ui.components.ScreenScaffold
import com.sushant.omr.ui.components.SectionLabel
import com.sushant.omr.ui.go
import com.sushant.omr.ui.theme.LocalSpacing
import com.sushant.omr.ui.theme.isDark

/** Changes apply at once; no Save button. */
@Composable
fun SettingsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    ScreenScaffold(stringResource(R.string.settings_title), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            SectionLabel(stringResource(R.string.settings_appearance), Modifier)
            LookCard(s.theme.ordinal, isDark(s.theme), s.pureBlack, "", onTheme = { vm.setTheme(ThemeMode.entries[it]) }, onBlack = { vm.setPureBlack(it) })
            SectionLabel(stringResource(R.string.settings_app))
            GroupRow(0, 2, stringResource(R.string.settings_notifications), subtitle = stringResource(R.string.channel_paused), tag = "open_notifications", onClick = {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                }
            }) { Icon(painterResource(R.drawable.ic_open_in_new), null, tint = soft, modifier = Modifier.padding(end = sp.l)) }
            GroupRow(1, 2, stringResource(R.string.settings_about), tag = "open_about", onClick = { nav.go("about") }) {
                Icon(painterResource(R.drawable.ic_chevron_right), null, tint = soft, modifier = Modifier.padding(end = sp.l))
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}
