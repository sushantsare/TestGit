package com.sushant.startersample.ui.screens

import android.os.StrictMode
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.startersample.R
import com.sushant.startersample.data.ThemeMode
import com.sushant.startersample.ui.AppVm
import com.sushant.startersample.ui.LocalNav
import com.sushant.startersample.ui.components.AppCard
import com.sushant.startersample.ui.components.NavRow
import com.sushant.startersample.ui.components.ScreenScaffold
import com.sushant.startersample.ui.components.SectionHeader
import com.sushant.startersample.ui.components.SegmentRow
import com.sushant.startersample.ui.components.SwitchRow
import com.sushant.startersample.ui.go
import com.sushant.startersample.ui.theme.LocalSpacing
import com.sushant.startersample.ui.theme.isDark

/** Standard Settings (designer §27). Toggles apply instantly; no Save button. No Diagnostics row (hidden). */
@Composable
fun SettingsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    ScreenScaffold(stringResource(R.string.tab_settings)) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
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
            SectionHeader(stringResource(R.string.settings_language))
            var lang by remember { mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags()) }
            SegmentRow(
                listOf(stringResource(R.string.lang_english), stringResource(R.string.lang_hindi)),
                if (lang.startsWith("hi")) 1 else 0, "lang",
            ) { i ->
                lang = if (i == 1) "hi" else "en"
                // must run on the main thread; the system LocaleManager reads its own file there (allowed, nothing else)
                val old = StrictMode.allowThreadDiskReads()
                try {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
                } finally {
                    StrictMode.setThreadPolicy(old)
                }
            }
            SectionHeader(stringResource(R.string.settings_about))
            AppCard(Modifier.fillMaxWidth()) {
                NavRow(Icons.Outlined.Info, stringResource(R.string.about_title), tag = "open_about") { nav.go("about") }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}
