package com.sushant.vidone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.BuildConfig
import com.sushant.vidone.R
import com.sushant.vidone.data.*
import com.sushant.vidone.ui.*
import com.sushant.vidone.ui.components.*
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.PlayerColors
import com.sushant.vidone.ui.theme.SubtitlePalette
import com.sushant.vidone.ui.theme.VpShapes
import com.sushant.vidone.ui.theme.isDark

/** Settings (designer §27, Expressive grouped cards). Toggles apply instantly; no Save button. No Diagnostics row (hidden behind About). */
@UnstableApi
@Composable
fun SettingsScreen(vm: MainVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val tabs by vm.navTabs.collectAsStateWithLifecycle()
    val dark = isDark(s.theme)
    var pick by remember { mutableStateOf<String?>(null) }
    var clearHist by remember { mutableStateOf(false) }
    var bio by remember { mutableStateOf(vm.app.pin.biometric) }
    TabScaffold(vm, "settings") { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = sp.xl)) {
            Headline(stringResource(R.string.settings))

            GroupTitle(stringResource(R.string.appearance))
            ConnectedChoice(
                listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                s.theme.ordinal, "theme",
            ) { i -> vm.updateSettings { it.copy(theme = ThemeMode.entries[i]) } }
            Spacer(Modifier.height(sp.m))
            SettingsGroup(rows = listOf(
                {
                    SettingRow(Icons.Outlined.Contrast, stringResource(R.string.pure_black),
                        stringResource(if (dark) R.string.pure_black_sub else R.string.pure_black_sub_off),
                        checked = s.pureBlack && dark, tag = "pure_black") { if (dark) vm.updateSettings { it.copy(pureBlack = !it.pureBlack) } }
                },
                { SettingRow(Icons.Outlined.Tab, stringResource(R.string.customize_tabs), tabs.joinToString(", ") { it.label }, chevron = true, tag = "customizeTabs") { nav.navigate("tabs") } },
            ))

            GroupTitle(stringResource(R.string.player))
            SettingsGroup(rows = listOf(
                { SettingRow(Icons.Outlined.DashboardCustomize, stringResource(R.string.player_layout), value = stringResource(if (s.playerLayout == PlayerLayout.CLEAN) R.string.layout_clean_short else R.string.layout_every_short), tag = "playerLayout") { pick = "layout" } },
                { SettingRow(Icons.Outlined.Swipe, stringResource(R.string.gestures), stringResource(R.string.gestures_b), chevron = true, tag = "open_gestures") { nav.navigate("gestures") } },
                { SettingRow(Icons.Outlined.Forward10, stringResource(R.string.double_tap_skips), value = stringResource(R.string.seconds_short, s.doubleTapSec), tag = "skip") { pick = "skip" } },
                { SettingRow(Icons.Outlined.Speed, stringResource(R.string.default_speed), value = Fmt.speed(s.defaultSpeed), tag = "speed") { pick = "speed" } },
                { SettingRow(Icons.Outlined.History, stringResource(R.string.resume), stringResource(R.string.resume_b), checked = s.resume, tag = "resume") { vm.updateSettings { it.copy(resume = !it.resume) } } },
                { SettingRow(Icons.Outlined.PictureInPictureAlt, stringResource(R.string.pip_on_leave), stringResource(R.string.pip_on_leave_b), checked = s.pipOnLeave, tag = "pip") { vm.updateSettings { it.copy(pipOnLeave = !it.pipOnLeave) } } },
                { SettingRow(Icons.Outlined.Headphones, stringResource(R.string.background_play), stringResource(R.string.background_play_b), checked = s.backgroundPlay, tag = "bg") { vm.updateSettings { it.copy(backgroundPlay = !it.backgroundPlay) } } },
                { SettingRow(Icons.Outlined.SkipNext, stringResource(R.string.auto_next), checked = s.autoNext, tag = "autonext") { vm.updateSettings { it.copy(autoNext = !it.autoNext) } } },
                { SettingRow(Icons.Outlined.Memory, stringResource(R.string.decoder), stringResource(R.string.decoder_b), value = stringResource(when (s.decoder) { Decoder.AUTO -> R.string.dec_auto; Decoder.HW -> R.string.dec_hw; Decoder.SW -> R.string.dec_sw }), tag = "decoder") { pick = "decoder" } },
            ))

            GroupTitle(stringResource(R.string.subtitles_audio))
            SettingsGroup(rows = listOf(
                { SettingRow(Icons.Outlined.Subtitles, stringResource(R.string.subtitle_style), stringResource(R.string.subtitle_style_b), chevron = true, tag = "open_subs") { nav.navigate("subtitles") } },
                { SettingRow(Icons.Outlined.Equalizer, stringResource(R.string.eq_boost), chevron = true, tag = "open_sound") { nav.navigate("sound") } },
                { SettingRow(Icons.Outlined.HeadsetOff, stringResource(R.string.pause_unplug), stringResource(R.string.pause_unplug_b), checked = s.pauseOnUnplug, tag = "unplug") { vm.updateSettings { it.copy(pauseOnUnplug = !it.pauseOnUnplug) }; vm.app.engine.rebuildIfIdle() } },
                { SettingRow(Icons.AutoMirrored.Outlined.VolumeUp, stringResource(R.string.fade_in), stringResource(R.string.fade_in_b), checked = s.fadeIn, tag = "fade") { vm.updateSettings { it.copy(fadeIn = !it.fadeIn) } } },
            ))

            GroupTitle(stringResource(R.string.library_privacy))
            SettingsGroup(rows = buildList<@Composable () -> Unit> {
                add { SettingRow(Icons.Outlined.FolderOff, stringResource(R.string.hidden_folders), chevron = true, tag = "open_hidden") { nav.navigate("hidden") } }
                add { SettingRow(Icons.Outlined.VisibilityOff, stringResource(R.string.respect_nomedia), stringResource(R.string.respect_nomedia_b), checked = s.respectNomedia, tag = "nomedia") { vm.updateSettings { it.copy(respectNomedia = !it.respectNomedia) } } }
                add { SettingRow(Icons.Outlined.NewReleases, stringResource(R.string.new_tag), stringResource(R.string.new_tag_b), value = if (s.newTagDays == 0) stringResource(R.string.off) else androidx.compose.ui.res.pluralStringResource(R.plurals.days_n, s.newTagDays, s.newTagDays), tag = "newtag") { pick = "new" } }
                add { SettingRow(Icons.Outlined.Lock, stringResource(R.string.private_folder), stringResource(R.string.private_settings_b), chevron = true, tag = "open_private") { nav.navigate("private") } }
                if (vm.app.pin.hasPin) add { SettingRow(Icons.Outlined.Fingerprint, stringResource(R.string.unlock_fingerprint), checked = bio, tag = "bio") { bio = !bio; vm.app.pin.biometric = bio } }
                add { SettingRow(Icons.Outlined.DeleteSweep, stringResource(R.string.clear_history), stringResource(R.string.clear_history_b), tag = "clear_history") { clearHist = true } }
            })

            GroupTitle(stringResource(R.string.more))
            SettingsGroup(rows = listOf(
                { SettingRow(Icons.Outlined.Info, stringResource(R.string.about), stringResource(R.string.version_x, BuildConfig.VERSION_NAME), chevron = true, tag = "open_about") { nav.navigate("about") } },
            ))
        }
    }
    when (pick) {
        "layout" -> LayoutPickDialog(s.playerLayout, { pick = null }) { v -> vm.updateSettings { it.copy(playerLayout = v) }; pick = null }

        "skip" -> ChoiceDialog(stringResource(R.string.double_tap_skips), listOf(5, 10, 15, 30).map { it to androidx.compose.ui.res.pluralStringResource(R.plurals.seconds_long, it, it) }, s.doubleTapSec, { pick = null }) { v ->
            vm.updateSettings { it.copy(doubleTapSec = v) }; vm.app.engine.rebuildSeekIncrements(); pick = null }

        "speed" -> ChoiceDialog(stringResource(R.string.default_speed), listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).map { it to Fmt.speed(it) }, s.defaultSpeed, { pick = null }) { v -> vm.updateSettings { it.copy(defaultSpeed = v) }; pick = null }

        "decoder" -> ChoiceDialog(stringResource(R.string.decoder), listOf(Decoder.AUTO to stringResource(R.string.dec_auto_long), Decoder.HW to stringResource(R.string.dec_hw_long), Decoder.SW to stringResource(R.string.dec_sw_long)),
            s.decoder, { pick = null }) { v -> vm.updateSettings { it.copy(decoder = v) }; vm.app.engine.rebuildIfIdle(); pick = null }

        "new" -> ChoiceDialog(stringResource(R.string.new_tag), listOf(0 to stringResource(R.string.off), 3 to androidx.compose.ui.res.pluralStringResource(R.plurals.days_n, 3, 3), 7 to androidx.compose.ui.res.pluralStringResource(R.plurals.days_n, 7, 7), 14 to androidx.compose.ui.res.pluralStringResource(R.plurals.days_n, 14, 14), 30 to androidx.compose.ui.res.pluralStringResource(R.plurals.days_n, 30, 30)),
            s.newTagDays, { pick = null }) { v -> vm.updateSettings { it.copy(newTagDays = v) }; pick = null }
    }
    if (clearHist) ConfirmDialog(stringResource(R.string.clear_history_q), stringResource(R.string.clear_history_b2), stringResource(R.string.clear), onDismiss = { clearHist = false }) { vm.clearHistory(); clearHist = false }
}

/** Player layout choice with a small picture of each (Clean + Tools panel / Everything on screen, MX style). */
@Composable
fun LayoutPickDialog(current: PlayerLayout, onDismiss: () -> Unit, onPick: (PlayerLayout) -> Unit) {
    val sp = LocalSpacing.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.player_layout)) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(sp.m)) {
            listOf(PlayerLayout.CLEAN to (R.string.layout_clean to R.string.layout_clean_b), PlayerLayout.EVERYTHING to (R.string.layout_every to R.string.layout_every_b)).forEach { (k, t) ->
                val on = k == current
                Surface(onClick = { onPick(k) }, shape = VpShapes.tile,
                    border = androidx.compose.foundation.BorderStroke(if (on) Dimens.border * 2 else Dimens.border, if (on) MaterialTheme.colorScheme.primary else LocalVp.current.cardBorder),
                    color = LocalVp.current.card, modifier = Modifier.testTag("layout:${k.name}").semantics { selected = on }) {
                    Column(Modifier.padding(sp.m)) {
                        LayoutPreview(k)
                        Row(Modifier.padding(top = sp.m), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = on, onClick = null); Spacer(Modifier.width(sp.m))
                            Column { Text(stringResource(t.first), style = MaterialTheme.typography.titleSmall); Text(stringResource(t.second), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } })
}

@Composable
private fun LayoutPreview(k: PlayerLayout) {
    val sp = LocalSpacing.current
    Box(Modifier.fillMaxWidth().height(Dimens.illustrationCleared).clip(VpShapes.thumbSmall).background(PlayerColors.preview)) {
        if (k == PlayerLayout.CLEAN) {
            Box(Modifier.align(Alignment.Center).size(Dimens.avatar).clip(VpShapes.thumbSmall).background(PlayerColors.accent))
            Row(Modifier.align(Alignment.BottomStart).padding(sp.s).clip(VpShapes.chip).background(PlayerColors.panel).padding(sp.xs), horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                repeat(3) { Box(Modifier.size(Dimens.iconSmall + sp.s, Dimens.iconTiny / 2 + sp.xs).clip(CircleShape).background(PlayerColors.chip)) }
            }
        } else {
            Row(Modifier.align(Alignment.TopStart).padding(sp.s), horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
                repeat(5) { Box(Modifier.size(Dimens.iconSmall + sp.xs, Dimens.iconTiny / 2 + sp.xs).clip(CircleShape).background(PlayerColors.chip)) }
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = sp.s), horizontalArrangement = Arrangement.spacedBy(sp.s), verticalAlignment = Alignment.CenterVertically) {
                repeat(2) { Box(Modifier.size(Dimens.iconSmall).clip(VpShapes.badge).background(PlayerColors.chip)) }
                Box(Modifier.size(Dimens.iconMedium).clip(CircleShape).background(PlayerColors.accent))
                repeat(2) { Box(Modifier.size(Dimens.iconSmall).clip(VpShapes.badge).background(PlayerColors.chip)) }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(start = sp.s, end = sp.s, bottom = sp.xl + sp.s).fillMaxWidth().height(Dimens.hairline * 3).background(PlayerColors.chip))
    }
}

@UnstableApi
@Composable
fun GesturesScreen(vm: MainVm) {
    val s by vm.settings.collectAsStateWithLifecycle()
    InnerScaffold(stringResource(R.string.gestures)) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            SettingsGroup(rows = listOf(
                { SettingRow(Icons.Outlined.LightMode, stringResource(R.string.g_brightness), stringResource(R.string.g_brightness_b), checked = s.gestureBrightness, tag = "g_bright") { vm.updateSettings { it.copy(gestureBrightness = !it.gestureBrightness) } } },
                { SettingRow(Icons.AutoMirrored.Outlined.VolumeUp, stringResource(R.string.g_volume), stringResource(R.string.g_volume_b), checked = s.gestureVolume, tag = "g_vol") { vm.updateSettings { it.copy(gestureVolume = !it.gestureVolume) } } },
                { SettingRow(Icons.Outlined.SwipeRight, stringResource(R.string.g_seek), stringResource(R.string.g_seek_b), checked = s.gestureSeek, tag = "g_seek") { vm.updateSettings { it.copy(gestureSeek = !it.gestureSeek) } } },
                { SettingRow(Icons.Outlined.TouchApp, stringResource(R.string.g_double), stringResource(R.string.g_double_b, s.doubleTapSec), checked = s.gestureDoubleTap, tag = "g_double") { vm.updateSettings { it.copy(gestureDoubleTap = !it.gestureDoubleTap) } } },
                { SettingRow(Icons.Outlined.ZoomOutMap, stringResource(R.string.g_pinch), stringResource(R.string.g_pinch_b), checked = s.gesturePinch, tag = "g_pinch") { vm.updateSettings { it.copy(gesturePinch = !it.gesturePinch) } } },
                { SettingRow(Icons.Outlined.FastForward, stringResource(R.string.g_hold), stringResource(R.string.g_hold_b), checked = s.gestureHold2x, tag = "g_hold") { vm.updateSettings { it.copy(gestureHold2x = !it.gestureHold2x) } } },
            ), modifier = Modifier.padding(top = LocalSpacing.current.s))
        }
    }
}

@UnstableApi
@Composable
fun SubtitleStyleScreen(vm: MainVm) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    InnerScaffold(stringResource(R.string.subtitle_style)) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(bottom = sp.xl)) {
            Box(Modifier.padding(sp.l).fillMaxWidth().height(Dimens.illustrationFirst - sp.l).clip(VpShapes.hero).background(PlayerColors.preview), contentAlignment = Alignment.BottomCenter) {
                SubtitleText(stringResource(R.string.subtitle_sample), s, Modifier.padding(bottom = sp.l))
            }
            GroupTitle(stringResource(R.string.size))
            ConnectedChoice(listOf(stringResource(R.string.size_s), stringResource(R.string.size_m), stringResource(R.string.size_l), stringResource(R.string.size_xl)), s.subSize.ordinal, "subsize") { i ->
                vm.updateSettings { it.copy(subSize = SubSize.entries[i]) }
            }
            GroupTitle(stringResource(R.string.colour))
            Row(Modifier.padding(horizontal = sp.xl), horizontalArrangement = Arrangement.spacedBy(sp.m + sp.xxs)) {
                val selectedLabel = stringResource(R.string.selected)
                SubtitlePalette.forEachIndexed { i, c ->
                    val on = s.subColor == argb(c)
                    Box(Modifier.size(Dimens.colorDot).clip(CircleShape).background(c)
                        .border(if (on) Dimens.border * 3 else Dimens.border, if (on) MaterialTheme.colorScheme.primary else LocalVp.current.cardBorder, CircleShape)
                        .clickable { vm.updateSettings { it.copy(subColor = argb(c)) } }.testTag("subcolor_$i")
                        .semantics { if (on) contentDescription = selectedLabel }, contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.Outlined.Check, null, tint = PlayerColors.onLight)
                    }
                }
            }
            Spacer(Modifier.height(sp.m))
            SettingsGroup(rows = listOf(
                { SettingRow(Icons.Outlined.FormatColorFill, stringResource(R.string.sub_background), stringResource(R.string.sub_background_b), checked = s.subBackground, tag = "subbg") { vm.updateSettings { it.copy(subBackground = !it.subBackground) } } },
            ))
            GroupTitle(stringResource(R.string.sub_position))
            Slider(value = s.subBottomPad.toFloat(), onValueChange = { v -> vm.updateSettings { it.copy(subBottomPad = v.toInt()) } }, valueRange = 8f..120f, modifier = Modifier.padding(horizontal = sp.xl).testTag("subpos"))
        }
    }
}

private fun argb(c: Color): Int = android.graphics.Color.argb((c.alpha * 255).toInt(), (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())

@UnstableApi
@Composable
fun SoundScreen(vm: MainVm) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val eq = vm.app.engine.eqInfo()
    val sp = LocalSpacing.current
    InnerScaffold(stringResource(R.string.eq_boost)) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(bottom = sp.xl)) {
            SettingsGroup(rows = listOf(
                { SettingRow(Icons.Outlined.Equalizer, stringResource(R.string.equalizer), stringResource(R.string.equalizer_b), checked = s.eqEnabled, tag = "eq_on") { vm.updateSettings { it.copy(eqEnabled = !it.eqEnabled) }; vm.app.engine.applyFx() } },
            ), modifier = Modifier.padding(top = sp.s))
            if (eq == null) {
                Text(stringResource(R.string.eq_after_play), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = sp.xl, vertical = sp.s))
            } else {
                GroupTitle(stringResource(R.string.preset))
                val presets = (0 until eq.numberOfPresets).map { it to eq.getPresetName(it.toShort()) }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = sp.l), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                    FilterChip(selected = s.eqPreset < 0, onClick = { vm.updateSettings { it.copy(eqPreset = -1) }; vm.app.engine.applyFx() }, label = { Text(stringResource(R.string.custom)) }, shape = VpShapes.chip)
                    presets.forEach { (i, n) -> FilterChip(selected = s.eqPreset == i, onClick = { vm.updateSettings { it.copy(eqPreset = i, eqEnabled = true) }; vm.app.engine.applyFx() }, label = { Text(n) }, shape = VpShapes.chip) }
                }
                GroupTitle(stringResource(R.string.bands))
                val range = eq.bandLevelRange
                val bands = (0 until eq.numberOfBands).toList()
                bands.forEach { b ->
                    val freq = eq.getCenterFreq(b.toShort()) / 1000
                    val cur = s.eqBands.getOrNull(b) ?: eq.getBandLevel(b.toShort()).toInt()
                    Row(Modifier.padding(horizontal = sp.xl), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (freq >= 1000) "${freq / 1000} kHz" else "$freq Hz", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(sp.huge))
                        Slider(value = cur.toFloat(), onValueChange = { v ->
                            vm.updateSettings { st -> val l = (st.eqBands.takeIf { it.size == bands.size } ?: bands.map { eq.getBandLevel(it.toShort()).toInt() }).toMutableList(); l[b] = v.toInt(); st.copy(eqBands = l, eqPreset = -1, eqEnabled = true) }
                            vm.app.engine.applyFx()
                        }, valueRange = range[0].toFloat()..range[1].toFloat(), modifier = Modifier.weight(1f))
                        Text("${cur / 100} dB", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(sp.huge - sp.s), textAlign = TextAlign.End)
                    }
                }
            }
            GroupTitle(stringResource(R.string.bass_boost))
            Slider(value = s.bassBoost.toFloat(), onValueChange = { v -> vm.updateSettings { it.copy(bassBoost = v.toInt()) }; vm.app.engine.applyFx() }, valueRange = 0f..1000f, modifier = Modifier.padding(horizontal = sp.xl).testTag("bass"))
            GroupTitle(stringResource(R.string.boost_limit))
            Text(stringResource(R.string.boost_limit_b, s.boostMax), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = sp.xl))
            Slider(value = s.boostMax.toFloat(), onValueChange = { v -> vm.updateSettings { it.copy(boostMax = (v / 10).toInt() * 10) } }, valueRange = 100f..200f, modifier = Modifier.padding(horizontal = sp.xl).testTag("boostmax"))
        }
    }
}

@UnstableApi
@Composable
fun HiddenFoldersScreen(vm: MainVm) {
    val lib by vm.library.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    InnerScaffold(stringResource(R.string.hidden_folders)) { pad ->
        if (lib.hiddenFolders.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize()) { EmptyState(Icons.Outlined.FolderOff, stringResource(R.string.no_hidden_t), stringResource(R.string.no_hidden_b), Modifier.padding(top = sp.xxl + sp.s)) }
        } else {
            LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(top = sp.s, bottom = sp.xl)) {
                item {
                    GroupedList(lib.hiddenFolders.toList()) { p, shape ->
                        GroupRow(shape) {
                            Row(Modifier.fillMaxWidth().heightIn(min = Dimens.listRowMin - sp.s).padding(start = sp.l, end = sp.s), verticalAlignment = Alignment.CenterVertically) {
                                ShapedIcon(Icons.Outlined.FolderOff, VpShapes.folderIcon(p.hashCode()), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Dimens.avatar)
                                Spacer(Modifier.width(sp.l))
                                Column(Modifier.weight(1f)) { Text(Fmt.folderName(p), style = MaterialTheme.typography.titleMedium); Text(p, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                                TextButton(onClick = { vm.unhideFolder(p) }, modifier = Modifier.testTag("unhide_${Fmt.folderName(p)}")) { Text(stringResource(R.string.show)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
