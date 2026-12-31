@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.cueone.BuildConfig
import com.sushant.cueone.R
import com.sushant.cueone.camera.CamVm
import com.sushant.cueone.camera.Mic
import com.sushant.cueone.camera.MicKind
import com.sushant.cueone.camera.Mics
import com.sushant.cueone.data.Settings
import com.sushant.cueone.data.ThemeMode
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.LocalNav
import com.sushant.cueone.ui.components.Chevron
import com.sushant.cueone.ui.components.GroupRow
import com.sushant.cueone.ui.components.ScreenScaffold
import com.sushant.cueone.ui.components.SectionLabel
import com.sushant.cueone.ui.components.ThemeChoice
import com.sushant.cueone.ui.components.rememberHaptics
import com.sushant.cueone.ui.components.testIds
import com.sushant.cueone.ui.go
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.LocalSpacing

private enum class Pick { HEIGHT, FPS, MIC }

/** Changes apply at once; no Save button. */
@Composable
fun SettingsScreen(vm: AppVm, cam: CamVm) {
    val nav = LocalNav.current
    val activity = LocalActivity.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val info by cam.cam.info.collectAsStateWithLifecycle()
    val mics by cam.micList.collectAsStateWithLifecycle()
    var pick by rememberSaveable { mutableStateOf<Pick?>(null) }
    var silent by remember { mutableStateOf(cam.canSilence()) }
    LifecycleResumeEffect(Unit) {
        silent = cam.canSilence()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) { cam.look() }
    val mic = Mics.choose(mics, s.cam.mic)
    SettingsContent(
        s, micName(mic), silent,
        SettingsActions(back = { nav.popBackStack() }, open = { nav.go(it) }, height = { pick = Pick.HEIGHT }, fps = { pick = Pick.FPS }, mic = { pick = Pick.MIC }, silence = { activity?.openSilenceAccess() }),
    )
    when (pick) {
        Pick.HEIGHT -> ChoiceSheet(stringResource(R.string.resolution), info.heights.map { it.toString() to heightName(it) }, s.cam.height.toString(), { pick = null }) { v -> cam.setCam { it.copy(height = v.toInt()) } }
        Pick.FPS -> ChoiceSheet(stringResource(R.string.fps), info.fps.map { it.toString() to stringResource(R.string.fps_value, it) }, s.cam.fps.toString(), { pick = null }) { v -> cam.setCam { it.copy(fps = v.toInt()) } }
        Pick.MIC -> ChoiceSheet(stringResource(R.string.microphone), mics.map { it.key to micName(it) }, mic.key, { pick = null }) { v -> cam.setCam { it.copy(mic = v) } }
        null -> Unit
    }
}

@Composable
fun micName(m: Mic): String = when (m.kind) {
    MicKind.PHONE -> stringResource(R.string.mic_phone)
    MicKind.WIRED -> if (m.name.isEmpty()) stringResource(R.string.mic_wired) else stringResource(R.string.mic_named, stringResource(R.string.mic_wired), m.name)
    MicKind.BLUETOOTH -> if (m.name.isEmpty()) stringResource(R.string.mic_bluetooth) else stringResource(R.string.mic_named, stringResource(R.string.mic_bluetooth), m.name)
}

private const val UHD = 2160
private fun heightName(h: Int) = if (h == UHD) "4K" else "${h}p"

class SettingsActions(val back: () -> Unit = {}, val open: (String) -> Unit = {}, val height: () -> Unit = {}, val fps: () -> Unit = {}, val mic: () -> Unit = {}, val silence: () -> Unit = {})

@Composable
fun SettingsContent(s: Settings, mic: String, silent: Boolean, act: SettingsActions) {
    val sp = LocalSpacing.current
    val theme = when (s.theme) {
        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
        ThemeMode.DARK -> stringResource(if (s.pureBlack) R.string.theme_dark_black else R.string.theme_dark)
    }
    ScreenScaffold(stringResource(R.string.settings_title), onBack = act.back) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen).testTag("settings_screen")) {
            SectionLabel(stringResource(R.string.sec_script))
            GroupRow(0, 1, stringResource(R.string.look_title), "open_script", icon = R.drawable.ic_text_fields, onClick = { act.open("script") },
                subtitle = stringResource(R.string.look_sub, stringResource(if (s.look.auto) R.string.auto else R.string.manual), s.look.size)) { Chevron() }
            SectionLabel(stringResource(R.string.sec_video))
            GroupRow(0, 2, stringResource(R.string.resolution), "resolution", subtitle = heightName(s.cam.height), icon = R.drawable.ic_hd, onClick = act.height) { Chevron() }
            GroupRow(1, 2, stringResource(R.string.fps), "fps", subtitle = stringResource(R.string.fps_value, s.cam.fps), icon = R.drawable.ic_shutter_speed, onClick = act.fps) { Chevron() }
            SectionLabel(stringResource(R.string.sec_sound))
            val n = if (silent) 1 else 2
            GroupRow(0, n, stringResource(R.string.microphone), "microphone", subtitle = mic, icon = R.drawable.ic_mic, onClick = act.mic) { Chevron() }
            if (!silent) GroupRow(1, n, stringResource(R.string.silence_row), "silence", subtitle = stringResource(R.string.silence_row_sub), icon = R.drawable.ic_do_not_disturb_on, onClick = act.silence) { Icon(painterResource(R.drawable.ic_open_in_new), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            SectionLabel(stringResource(R.string.sec_buttons))
            GroupRow(0, 1, stringResource(R.string.keys_title), "open_keys", subtitle = stringResource(R.string.keys_sub, s.keys.size), icon = R.drawable.ic_settings_remote, onClick = { act.open("keys") }) { Chevron() }
            SectionLabel(stringResource(R.string.sec_app))
            GroupRow(0, 2, stringResource(R.string.theme), "open_theme", subtitle = theme, icon = R.drawable.ic_dark_mode, onClick = { act.open("theme") }) { Chevron() }
            GroupRow(1, 2, stringResource(R.string.about_title), "open_about", subtitle = stringResource(R.string.about_version, BuildConfig.VERSION_NAME), icon = R.drawable.ic_info, onClick = { act.open("about") }) { Chevron() }
            Spacer(Modifier.height(sp.xl))
        }
    }
}

/** One choice from a short list. */
@Composable
fun ChoiceSheet(title: String, options: List<Pair<String, String>>, selected: String, onClose: () -> Unit, footer: @Composable () -> Unit = {}, onPick: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, modifier = Modifier.testIds(), sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, sheetMaxWidth = Dimens.sheetMax) {
        ChoiceList(title, options, selected, footer) {
            onPick(it)
            onClose()
        }
    }
}

@Composable
fun ChoiceList(title: String, options: List<Pair<String, String>>, selected: String, footer: @Composable () -> Unit = {}, onPick: (String) -> Unit) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = sp.l).selectableGroup().testTag("choices")) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = sp.xl, vertical = sp.s).semantics { heading() })
        options.forEachIndexed { i, (key, name) ->
            Row(
                Modifier.fillMaxWidth().selectable(key == selected, role = Role.RadioButton) {
                    haptics.tick()
                    onPick(key)
                }.heightIn(min = Dimens.listRow).padding(horizontal = sp.xl, vertical = sp.s).testTag("choice_$i"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Box(Modifier.size(Dimens.icon)) { if (key == selected) Icon(painterResource(R.drawable.ic_check), null, tint = MaterialTheme.colorScheme.primary) }
            }
        }
        footer()
    }
}

@Composable
fun ThemeScreen(vm: AppVm) {
    val nav = LocalNav.current
    val s by vm.settings.collectAsStateWithLifecycle()
    ScreenScaffold(stringResource(R.string.theme), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(LocalSpacing.current.screen).testTag("theme_screen")) {
            ThemeChoice(s.theme.ordinal, s.pureBlack, { vm.setTheme(ThemeMode.entries[it]) }, { vm.setPureBlack(it) })
        }
    }
}
