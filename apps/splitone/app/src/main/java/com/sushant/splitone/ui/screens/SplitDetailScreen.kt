@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.splitone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.CheckCircle as FilledCheck
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.splitone.R
import com.sushant.splitone.data.Part
import com.sushant.splitone.data.PostTarget
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.media.Posting
import com.sushant.splitone.media.SplitPlan
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.LocalNav
import com.sushant.splitone.ui.LocalPoster
import com.sushant.splitone.ui.LocalSnack
import com.sushant.splitone.ui.components.AccentButton
import com.sushant.splitone.ui.components.AppCard
import com.sushant.splitone.ui.components.ConfirmDialog
import com.sushant.splitone.ui.components.ProgressLine
import com.sushant.splitone.ui.components.ScreenScaffold
import com.sushant.splitone.ui.components.Thumb
import com.sushant.splitone.ui.components.rememberHaptics
import com.sushant.splitone.ui.components.targetLabel
import com.sushant.splitone.ui.go
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalAppColors
import com.sushant.splitone.ui.theme.LocalSpacing

@Composable
fun SplitDetailScreen(vm: AppVm, id: Long) {
    val nav = LocalNav.current
    SplitDetailContent(vm, id, onBack = { nav.popBackStack() })
}

/** One split: post the next part, share in batches, preview and tick parts. Also the right pane on tablets. */
@Composable
fun SplitDetailContent(vm: AppVm, id: Long, onBack: (() -> Unit)?) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val post = LocalPoster.current
    val sp = LocalSpacing.current
    val flow = remember(id) { vm.split(id) }
    val loaded by flow.collectAsStateWithLifecycle(initialValue = null)
    var seen by remember(id) { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val s = loaded
    LaunchedEffect(s == null) {
        if (s != null) {
            seen = true
        } else if (seen && onBack != null) {
            onBack()
        }
    }
    LaunchedEffect(s?.split?.state) {
        if (s?.split?.state == SplitState.SPLITTING.name && onBack != null) nav.navigate("splitting/$id") { popUpTo("split/{id}") { inclusive = true } }
    }
    val unmarked = stringResource(R.string.part_unmarked)
    val undo = stringResource(R.string.undo)
    val haptics = rememberHaptics()

    ScreenScaffold(
        s?.split?.name.orEmpty(), onBack = onBack,
        actions = {
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.testTag("detail_menu")) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.change_post_to)) }, leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Send, null) },
                        onClick = { menu = false; vm.openTargetSheet(id) }, modifier = Modifier.testTag("menu_target"),
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete_split)) }, leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                        onClick = { menu = false; confirmDelete = true }, modifier = Modifier.testTag("menu_delete"),
                    )
                }
            }
        },
    ) { pad ->
        if (s == null) return@ScreenScaffold
        val target = runCatching { PostTarget.valueOf(s.split.target) }.getOrDefault(PostTarget.WHATSAPP)
        val batches = SplitPlan.batches(s.total, Posting.BATCH)
        val nextBatch = batches.getOrNull(s.split.shareBatch.coerceAtMost(batches.lastIndex))
        LazyColumn(
            Modifier.padding(pad).fillMaxSize().testTag("detail_list"),
            contentPadding = PaddingValues(start = sp.screen, end = sp.screen, top = sp.xs, bottom = sp.xxl),
        ) {
            item(key = "top", contentType = "top") {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = sp.l, vertical = sp.m), verticalArrangement = Arrangement.spacedBy(sp.s + sp.xxs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.posted_of_target, s.posted, s.total, stringResource(targetLabel(target))) +
                                    if (batches.size > 1 && !s.allPosted) " · " + stringResource(R.string.batch_of, (s.split.shareBatch + 1).coerceAtMost(batches.size), batches.size) else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                            )
                            if (!s.allPosted && nextBatch != null) {
                                TextButton(
                                    onClick = {
                                        val parts = s.ordered.filter { it.idx in nextBatch }
                                        post(s, parts, if (batches.size > 1) s.split.shareBatch + 1 else null)
                                    },
                                    modifier = Modifier.testTag("share_all"),
                                ) {
                                    Text(if (batches.size > 1) stringResource(R.string.share_range, nextBatch.first, nextBatch.last) else stringResource(R.string.share_all))
                                }
                            }
                        }
                        ProgressLine(if (s.total == 0) 0f else s.posted.toFloat() / s.total, color = if (s.allPosted) LocalAppColors.current.success else MaterialTheme.colorScheme.primary)
                        val next = s.nextPart
                        if (next == null) {
                            Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = LocalAppColors.current.success)
                                Spacer(Modifier.width(sp.s))
                                Text(stringResource(R.string.all_parts_posted_n, s.total), style = MaterialTheme.typography.titleSmall, color = LocalAppColors.current.success)
                            }
                        } else {
                            AccentButton(stringResource(R.string.post_part, next.idx), Icons.AutoMirrored.Outlined.Send, Modifier.fillMaxWidth().testTag("post_next")) {
                                post(s, listOf(next), null)
                            }
                        }
                    }
                }
            }
            items(s.ordered, key = { it.id }, contentType = { "part" }) { p ->
                PartRow(
                    p, isNext = p.idx == s.nextPart?.idx,
                    onOpen = { nav.go("preview/$id/${p.idx}") },
                    onToggle = {
                        haptics.tick()
                        if (p.posted) {
                            vm.setPosted(p, false)
                            snack.show(unmarked.format(p.idx), undo) { vm.setPosted(p, true) }
                        } else {
                            haptics.confirm()
                            vm.setPosted(p, true)
                        }
                    },
                )
                HorizontalDivider(color = LocalAppColors.current.cardBorder)
            }
        }
    }
    if (confirmDelete && s != null) {
        ConfirmDialog(
            stringResource(R.string.delete_split_title), stringResource(R.string.delete_split_body, SplitPlan.size(s.bytes)), stringResource(R.string.delete),
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; vm.deleteSplit(id); onBack?.invoke() },
        )
    }
}

@Composable
private fun PartRow(p: Part, isNext: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = sp.s, horizontal = sp.xs).testTag("part_${p.idx}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(p.thumb.takeIf { p.done }, Dimens.thumbPartW, Dimens.thumbPartH, play = true)
        Spacer(Modifier.width(sp.m))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.part_n, p.idx), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(SplitPlan.clock(p.durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            p.posted -> Text(stringResource(R.string.posted), style = MaterialTheme.typography.labelMedium, color = c.success)

            isNext -> Text(
                stringResource(R.string.next), style = MaterialTheme.typography.labelMedium, color = c.onInfo,
                modifier = Modifier.clip(MaterialTheme.shapes.small).background(c.info).padding(horizontal = sp.s + sp.xxs, vertical = sp.xs),
            )
        }
        Box(
            Modifier.size(Dimens.touchTarget).toggleable(value = p.posted, role = Role.Checkbox, onValueChange = { onToggle() }).testTag("tick_${p.idx}"),
            contentAlignment = Alignment.Center,
        ) {
            if (p.posted) {
                Icon(Icons.Filled.FilledCheck, stringResource(R.string.cd_mark_not_posted, p.idx), tint = c.success)
            } else {
                Icon(Icons.Outlined.RadioButtonUnchecked, stringResource(R.string.cd_mark_posted, p.idx), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
