@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.splitone.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Filter1
import androidx.compose.material.icons.outlined.SdCardAlert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sushant.splitone.R
import com.sushant.splitone.data.PostTarget
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.media.SplitPlan
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.LocalNav
import com.sushant.splitone.ui.NEW_SPLIT
import com.sushant.splitone.ui.NewSplitVm
import com.sushant.splitone.ui.PlanUi
import com.sushant.splitone.ui.Probing
import com.sushant.splitone.ui.components.AccentButton
import com.sushant.splitone.ui.components.AppCard
import com.sushant.splitone.ui.components.FitText
import com.sushant.splitone.ui.components.ScreenScaffold
import com.sushant.splitone.ui.components.SwitchRow
import com.sushant.splitone.ui.components.TargetPickerSheet
import com.sushant.splitone.ui.components.Thumb
import com.sushant.splitone.ui.components.rememberHaptics
import com.sushant.splitone.ui.components.targetLabel
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalAppColors
import com.sushant.splitone.ui.theme.LocalSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Split setup: preview, part length, badge, where to post, then "Split into N parts". */
@Composable
fun NewSplitScreen(vm: AppVm, nvm: NewSplitVm = viewModel()) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val source by vm.pendingSource.collectAsStateWithLifecycle()
    LaunchedEffect(source) { source?.let { nvm.load(it) } }
    val probe by nvm.probe.collectAsStateWithLifecycle()
    val plan by nvm.plan.collectAsStateWithLifecycle()
    val sec by nvm.partSec.collectAsStateWithLifecycle()
    val badge by nvm.badge.collectAsStateWithLifecycle()
    val targetName by nvm.target.collectAsStateWithLifecycle()
    val target = targetName?.let { runCatching { PostTarget.valueOf(it) }.getOrNull() } ?: PostTarget.WHATSAPP
    val thumb by nvm.thumb.collectAsStateWithLifecycle()
    val sheet by vm.targetSheet.collectAsStateWithLifecycle()
    var custom by rememberSaveable { mutableStateOf(false) }
    var lowSpace by remember { mutableStateOf<List<SplitWithParts>?>(null) }
    val scope = rememberCoroutineScope()
    val repick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? -> if (uri != null) vm.setSource(uri) }
    val info = (probe as? Probing.Ready)?.info

    val start: () -> Unit = {
        scope.launch {
            val id = nvm.start() ?: return@launch
            // navigation must run on the main thread whatever dispatcher resumed us
            withContext(Dispatchers.Main) { nav.navigate("splitting/$id") { popUpTo("new") { inclusive = true } } }
        }
    }
    val tryStart: () -> Unit = {
        val p = plan
        if (p != null && nvm.freeBytes() < p.bytesNeeded) {
            scope.launch { lowSpace = nvm.deletable() }
        } else {
            start()
        }
    }

    ScreenScaffold(info?.name ?: stringResource(R.string.new_split_title), onBack = { nav.popBackStack() }) { pad ->
        when (probe) {
            Probing.Loading -> Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

            Probing.Failed -> CantOpen(Modifier.padding(pad)) { repick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }

            is Probing.Ready -> Column(Modifier.padding(pad).fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
                    Box(
                        Modifier.fillMaxWidth().height(Dimens.videoPreview).clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable(role = Role.Button) { nav.navigate("source") }
                            .testTag("source_preview"),
                        contentAlignment = Alignment.Center,
                    ) {
                        thumb?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                        Box(Modifier.size(Dimens.playButton).clip(CircleShape).background(LocalAppColors.current.scrim), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.PlayArrow, stringResource(R.string.cd_play_video), tint = LocalAppColors.current.onScrim, modifier = Modifier.size(Dimens.playIcon))
                        }
                        Text(
                            SplitPlan.clock(info!!.durationUs / 1000), style = MaterialTheme.typography.labelMedium, color = LocalAppColors.current.onScrim,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(sp.s).clip(MaterialTheme.shapes.small)
                                .background(LocalAppColors.current.scrim).padding(horizontal = sp.s, vertical = sp.xxs),
                        )
                    }
                    Text(
                        stringResource(R.string.part_length), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = sp.xs, top = sp.l, bottom = sp.s),
                    )
                    LengthChips(sec, onPreset = { nvm.setPartSec(it) }, onCustom = { custom = true })
                    Spacer(Modifier.height(sp.s + sp.xxs))
                    AppCard(Modifier.fillMaxWidth()) {
                        SwitchRow(
                            Icons.Outlined.Filter1, stringResource(R.string.badge_title), stringResource(R.string.badge_sub, plan?.cuts?.size ?: 1),
                            badge, tag = "badge_switch",
                        ) { nvm.setBadge(it) }
                    }
                    Spacer(Modifier.height(sp.s + sp.xxs))
                    AppCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable { vm.openTargetSheet(NEW_SPLIT) }
                                .padding(horizontal = sp.l, vertical = sp.m).testTag("post_to"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(sp.l))
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.post_to), style = MaterialTheme.typography.bodyLarge)
                                Text(stringResource(targetLabel(target)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Outlined.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(sp.xl))
                }
                HorizontalDivider(color = LocalAppColors.current.cardBorder)
                Column(Modifier.fillMaxWidth().padding(horizontal = sp.screen, vertical = sp.m), horizontalAlignment = Alignment.CenterHorizontally) {
                    plan?.let { p ->
                        Text(summaryText(p, sec), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.testTag("plan_summary"))
                        Spacer(Modifier.height(sp.s))
                        AccentButton(
                            if (p.cuts.size == 1) stringResource(R.string.keep_one_part) else stringResource(R.string.split_into, p.cuts.size),
                            Icons.Outlined.ContentCut, Modifier.fillMaxWidth().testTag("start_split"),
                        ) { tryStart() }
                    }
                }
            }
        }
    }

    if (custom) CustomLengthSheet(sec, info?.durationUs ?: 0L, onDismiss = { custom = false }) { nvm.setPartSec(it); custom = false }
    sheet?.takeIf { it.splitId == NEW_SPLIT }?.let { t -> TargetPickerSheet(vm, t, current = target) { nvm.setTarget(it) } }
    lowSpace?.let { list ->
        LowSpaceSheet(
            plan, nvm.freeBytes(), list, onDelete = { s -> vm.deleteSplit(s.split.id); lowSpace = list - s },
            onCancel = { lowSpace = null }, onAnyway = { lowSpace = null; start() },
        )
    }
}

@Composable
private fun summaryText(p: PlanUi, sec: Int): String = when (val s = p.summary) {
    is SplitPlan.Summary.Even -> pluralStringResource(R.plurals.summary_even, s.count, s.count, s.sec)
    is SplitPlan.Summary.EvenPlusLast -> stringResource(R.string.summary_last, s.count + 1, s.count, s.sec, s.lastSec)
    is SplitPlan.Summary.UpTo -> pluralStringResource(R.plurals.summary_upto, p.cuts.size, p.cuts.size, sec)
} + if (p.reencode) stringResource(R.string.summary_remade) else ""

/** 90 · 60 · 30 · Custom, equal widths; colour-only selection (no checkmark, same size selected or not).
 *  At large font sizes the row becomes a 2 × 2 grid so no label is squeezed (DESIGN_SPEC §6). */
@Composable
private fun LengthChips(sec: Int, onPreset: (Int) -> Unit, onCustom: () -> Unit) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val isCustom = sec !in SplitPlan.PRESETS
    val labels = SplitPlan.PRESETS.map { stringResource(R.string.sec_label, it) } +
        (if (isCustom) stringResource(R.string.sec_label, sec) else stringResource(R.string.custom))
    val chip: @Composable (Int, Modifier) -> Unit = { i, m ->
        val selected = if (i < SplitPlan.PRESETS.size) sec == SplitPlan.PRESETS[i] else isCustom
        FilterChip(
            selected = selected,
            onClick = {
                haptics.tick()
                if (i < SplitPlan.PRESETS.size) onPreset(SplitPlan.PRESETS[i]) else onCustom()
            },
            label = { FitText(labels[i], Modifier.fillMaxWidth()) },
            shape = MaterialTheme.shapes.small,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = LocalAppColors.current.card,
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            modifier = m.heightIn(min = Dimens.touchTarget).testTag("len_$i"),
        )
    }
    if (LocalDensity.current.fontScale >= Dimens.chipGridFontScale) {
        Column(verticalArrangement = Arrangement.spacedBy(sp.s)) {
            listOf(0 to 1, 2 to 3).forEach { (a, b) ->
                Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) { chip(a, Modifier.weight(1f)); chip(b, Modifier.weight(1f)) }
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) { (0..3).forEach { chip(it, Modifier.weight(1f)) } }
    }
}

@Composable
private fun CustomLengthSheet(current: Int, durationUs: Long, onDismiss: () -> Unit, onUse: (Int) -> Unit) {
    val sp = LocalSpacing.current
    var v by remember { mutableFloatStateOf(current.coerceIn(SplitPlan.MIN_SEC, SplitPlan.MAX_SEC).toFloat()) }
    val n = v.toInt()
    val parts = if (durationUs <= 0) 1 else SplitPlan.exact(durationUs, n * 1_000_000L).size
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = LocalAppColors.current.card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = sp.xl).padding(bottom = sp.xl).navigationBarsPadding().testTag("custom_sheet")) {
            Text(stringResource(R.string.custom_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(sp.xs))
            Text(stringResource(R.string.custom_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(sp.l))
            Text(stringResource(R.string.sec_label, n), style = MaterialTheme.typography.displaySmall, modifier = Modifier.align(Alignment.CenterHorizontally).testTag("custom_value"))
            Slider(
                value = v, onValueChange = { v = it.toInt().toFloat() },
                valueRange = SplitPlan.MIN_SEC.toFloat()..SplitPlan.MAX_SEC.toFloat(),
                modifier = Modifier.fillMaxWidth().testTag("custom_slider"),
            )
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.sec_label, SplitPlan.MIN_SEC), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(pluralStringResource(R.plurals.parts, parts, parts), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.sec_label, SplitPlan.MAX_SEC), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(sp.l))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.s, Alignment.End)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                Button(onClick = { onUse(n) }, modifier = Modifier.testTag("custom_use")) { Text(stringResource(R.string.use_sec, n)) }
            }
        }
    }
}

@Composable
private fun LowSpaceSheet(plan: PlanUi?, free: Long, list: List<SplitWithParts>, onDelete: (SplitWithParts) -> Unit, onCancel: () -> Unit, onAnyway: () -> Unit) {
    val sp = LocalSpacing.current
    ModalBottomSheet(onDismissRequest = onCancel, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = LocalAppColors.current.card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = sp.xl).padding(bottom = sp.xl).navigationBarsPadding().testTag("low_space")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.SdCardAlert, null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(sp.m))
                Text(stringResource(R.string.low_space_title), style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(sp.s))
            Text(
                stringResource(R.string.low_space_body, SplitPlan.size(plan?.bytesNeeded ?: 0), SplitPlan.size(free)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            list.take(MAX_LIST).forEach { s ->
                Spacer(Modifier.height(sp.s))
                AppCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = sp.m, vertical = sp.s), verticalAlignment = Alignment.CenterVertically) {
                        Thumb(s.ordered.firstOrNull()?.thumb, Dimens.thumbPartW, Dimens.thumbPartH)
                        Spacer(Modifier.width(sp.m))
                        Column(Modifier.weight(1f)) {
                            Text(s.split.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Text(
                                if (s.allPosted) stringResource(R.string.all_posted_size, SplitPlan.size(s.bytes)) else SplitPlan.size(s.bytes),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { onDelete(s) }) { Text(stringResource(R.string.delete)) }
                    }
                }
            }
            Spacer(Modifier.height(sp.l))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.s, Alignment.End)) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                Button(onClick = onAnyway, modifier = Modifier.testTag("split_anyway")) { Text(stringResource(R.string.split_anyway)) }
            }
        }
    }
}

private const val MAX_LIST = 3

@Composable
private fun CantOpen(modifier: Modifier, onPick: () -> Unit) {
    val sp = LocalSpacing.current
    Column(modifier.fillMaxSize().padding(sp.xl).testTag("cant_open"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(Dimens.iconLarge))
        Spacer(Modifier.height(sp.l))
        Text(stringResource(R.string.cant_open_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.s))
        Text(stringResource(R.string.cant_open_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.xl))
        Button(onClick = onPick) { Text(stringResource(R.string.pick_another)) }
    }
}
