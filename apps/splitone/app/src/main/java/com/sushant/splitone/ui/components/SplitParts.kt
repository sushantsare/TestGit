@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sushant.splitone.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.sushant.splitone.R
import com.sushant.splitone.data.Part
import com.sushant.splitone.data.PostTarget
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.media.Posting
import com.sushant.splitone.media.SplitPlan
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.AskPost
import com.sushant.splitone.ui.TargetSheet
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalAppColors
import com.sushant.splitone.ui.theme.LocalSpacing
import java.io.File

/** Video thumbnail with a tile behind it (shown while loading or when there is no frame yet). */
@Composable
fun Thumb(path: String?, w: Dp, h: Dp, modifier: Modifier = Modifier, duration: String? = null, play: Boolean = false) {
    Box(
        modifier.size(w, h).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Movie, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        if (path != null) {
            val f = remember(path) { File(path) }
            AsyncImage(model = f, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (play) Icon(Icons.Filled.PlayArrow, null, tint = LocalAppColors.current.onScrim)
        if (duration != null) {
            Text(
                duration, style = cappedStyle(MaterialTheme.typography.labelSmall), color = LocalAppColors.current.onScrim, maxLines = 1, softWrap = false,
                modifier = Modifier.align(Alignment.BottomEnd).padding(LocalSpacing.current.xs)
                    .clip(MaterialTheme.shapes.extraSmall).background(LocalAppColors.current.scrim)
                    .padding(horizontal = LocalSpacing.current.xs),
            )
        }
    }
}

/** One segment per part: posted = green, next = saffron, the rest = track. */
@Composable
fun PartSegments(s: SplitWithParts, modifier: Modifier = Modifier, height: Dp = Dimens.segHeight, highlight: Int? = null) {
    val c = LocalAppColors.current
    val next = s.nextPart?.idx
    val shown = if (s.total > MAX_SEGMENTS) null else s.ordered
    if (shown == null) {
        ProgressLine(if (s.total == 0) 0f else s.posted.toFloat() / s.total, modifier, c.success)
        return
    }
    Row(modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(Dimens.segGap)) {
        shown.forEach { p ->
            val color = when {
                p.posted -> c.success
                p.idx == next -> c.accent
                else -> MaterialTheme.colorScheme.surfaceContainerHighest
            }
            Box(
                Modifier.weight(p.durationMs.coerceAtLeast(1).toFloat()).fillMaxHeight().clip(MaterialTheme.shapes.extraSmall).background(color)
                    .then(if (highlight == p.idx) Modifier.border(Dimens.selectedOutline, MaterialTheme.colorScheme.onSurface, MaterialTheme.shapes.extraSmall) else Modifier),
            )
        }
    }
}

private const val MAX_SEGMENTS = 20

@Composable
fun ProgressLine(value: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Box(modifier.fillMaxWidth().height(Dimens.barHeight).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

/** "Up next": the split being posted, with one big Post button. On tablets ([selected]) the button lives in the right pane. */
@Composable
fun UpNextCard(s: SplitWithParts, onOpen: () -> Unit, onPost: () -> Unit, selected: Boolean = false, showPost: Boolean = true) {
    val sp = LocalSpacing.current
    val next = s.nextPart ?: return
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("up_next"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
        border = if (selected) BorderStroke(Dimens.selectedOutline, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(Modifier.padding(sp.m + sp.xxs), verticalAlignment = Alignment.CenterVertically) {
            Thumb(s.ordered.firstOrNull()?.thumb, Dimens.thumbUpW, Dimens.thumbUpH, duration = SplitPlan.clock(s.split.durationMs))
            Spacer(Modifier.width(sp.m))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.up_next), style = MaterialTheme.typography.labelMedium)
                Text(s.split.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(sp.s))
                PartSegments(s)
                Spacer(Modifier.height(sp.s + sp.xxs))
                if (showPost) {
                    Button(onClick = onPost, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).testTag("up_next_post")) {
                        Icon(Icons.AutoMirrored.Outlined.Send, null, Modifier.size(Dimens.iconSmall))
                        Spacer(Modifier.width(sp.s))
                        FitText(stringResource(R.string.post_part_of, next.idx, s.total))
                    }
                } else {
                    Text(stringResource(R.string.up_next_on_right, s.posted, s.total), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** A split in the "All splits" list; the action matches its state. */
@Composable
fun SplitCard(s: SplitWithParts, onOpen: () -> Unit, onPost: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit, selected: Boolean = false) {
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("split_${s.split.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = c.card),
        border = BorderStroke(if (selected) Dimens.selectedOutline else Dimens.border, if (selected) MaterialTheme.colorScheme.primary else c.cardBorder),
    ) {
        Row(Modifier.padding(sp.m), verticalAlignment = Alignment.CenterVertically) {
            Thumb(s.ordered.firstOrNull { it.done }?.thumb, Dimens.thumbSplitW, Dimens.thumbSplitH, duration = SplitPlan.clock(s.split.durationMs))
            Spacer(Modifier.width(sp.m))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sp.xs + sp.xxs)) {
                Text(s.split.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    pluralStringResource(R.plurals.parts_each, s.total, s.total, s.split.partSec),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                when (s.split.splitState) {
                    SplitState.SPLITTING -> {
                        ProgressLine(s.split.progress)
                        val doneParts = s.parts.count { it.done }
                        StatusRow {
                            Text(
                                stringResource(R.string.splitting_part, (doneParts + 1).coerceAtMost(s.total), s.total),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                stringResource(R.string.percent, (s.split.progress * PERCENT).toInt()), style = MaterialTheme.typography.labelMedium,
                                color = c.onInfo, modifier = Modifier.clip(MaterialTheme.shapes.small).background(c.info).padding(horizontal = sp.s, vertical = sp.xs),
                            )
                        }
                    }

                    SplitState.FAILED -> StatusRow {
                        Text(stringResource(R.string.split_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onRetry, modifier = Modifier.testTag("retry_${s.split.id}")) { Text(stringResource(R.string.retry)) }
                    }

                    SplitState.READY -> {
                        ProgressLine(if (s.total == 0) 0f else s.posted.toFloat() / s.total, color = if (s.allPosted) c.success else MaterialTheme.colorScheme.primary)
                        StatusRow {
                            if (s.allPosted) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.CheckCircle, null, tint = c.success, modifier = Modifier.size(Dimens.iconSmall))
                                    Spacer(Modifier.width(sp.xs))
                                    Text(stringResource(R.string.all_posted), style = MaterialTheme.typography.labelLarge, color = c.success)
                                }
                                TextButton(onClick = onDelete, modifier = Modifier.testTag("delete_parts_${s.split.id}")) { Text(stringResource(R.string.delete_parts)) }
                            } else {
                                Text(
                                    stringResource(R.string.posted_of, s.posted, s.total), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FilledTonalButton(onClick = onPost, modifier = Modifier.testTag("post_${s.split.id}")) {
                                    Icon(Icons.AutoMirrored.Outlined.Send, null, Modifier.size(Dimens.iconSmall))
                                    Spacer(Modifier.width(sp.xs))
                                    Text(stringResource(R.string.post_part, s.nextPart?.idx ?: 1), maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val PERCENT = 100

/** Status text + action: side by side when they fit, the action drops to its own line at large font sizes. */
@Composable
private fun StatusRow(content: @Composable () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/** Small numbers inside fixed-size boxes (thumbnail duration) grow with the system font only up to [max]. */
@Composable
fun cappedStyle(style: androidx.compose.ui.text.TextStyle, max: Float = Dimens.fixedBoxFontScale): androidx.compose.ui.text.TextStyle {
    val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
    return if (fs <= max) style else style.copy(fontSize = style.fontSize * (max / fs))
}

/** "Did part 4 post?" — SplitOne can't see inside WhatsApp, so it asks once on return. */
@Composable
fun AskPostSheet(a: AskPost, onAnswer: (Boolean) -> Unit) {
    val sp = LocalSpacing.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { onAnswer(false) }, sheetState = state, containerColor = LocalAppColors.current.card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = sp.xl).padding(bottom = sp.xl).navigationBarsPadding().testTag("ask_post")) {
            Text(
                if (a.first == a.last) stringResource(R.string.ask_post_one, a.first) else stringResource(R.string.ask_post_many, a.first, a.last),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(sp.s))
            Text(stringResource(R.string.ask_post_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(sp.xl))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.s, Alignment.End)) {
                OutlinedButton(onClick = { onAnswer(false) }, modifier = Modifier.testTag("ask_not_yet")) { Text(stringResource(R.string.not_yet)) }
                val h = rememberHaptics()
                Button(onClick = { h.confirm(); onAnswer(true) }, modifier = Modifier.testTag("ask_yes")) { Text(stringResource(R.string.yes_posted)) }
            }
        }
    }
}

/** "Post to": WhatsApp · WhatsApp Business · Ask every time (installed apps only). */
@Composable
fun TargetPickerSheet(vm: AppVm, t: TargetSheet, current: PostTarget? = null, onNewSplit: (PostTarget) -> Unit = {}) {
    val sp = LocalSpacing.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val splits by vm.splits.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val selected = current ?: when (val id = t.splitId) {
        null -> settings.target
        else -> splits?.firstOrNull { it.split.id == id }?.split?.target?.let { runCatching { PostTarget.valueOf(it) }.getOrNull() } ?: settings.target
    }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { vm.closeTargetSheet() }, sheetState = state, containerColor = LocalAppColors.current.card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = sp.xl).padding(bottom = sp.xl).navigationBarsPadding().testTag("target_sheet")) {
            Text(stringResource(R.string.post_to), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(sp.xs))
            val missing = t.notInstalled
            Text(
                if (missing != null) stringResource(R.string.target_missing, stringResource(targetLabel(missing))) else stringResource(R.string.post_to_body),
                style = MaterialTheme.typography.bodyMedium,
                color = if (missing != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(sp.s))
            PostTarget.entries.filter { Posting.installed(ctx, it) }.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget + sp.s)
                        .selectable(selected = option == selected, role = Role.RadioButton) { vm.chooseTarget(option, onNewSplit) }
                        .testTag("target_${option.name}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(targetIcon(option), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(sp.l))
                    Text(stringResource(targetLabel(option)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    RadioButton(selected = option == selected, onClick = null)
                }
            }
            Spacer(Modifier.height(sp.s))
            Text(stringResource(R.string.post_to_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun targetLabel(t: PostTarget): Int = when (t) {
    PostTarget.WHATSAPP -> R.string.target_whatsapp
    PostTarget.BUSINESS -> R.string.target_business
    PostTarget.ASK -> R.string.target_ask
}

private fun targetIcon(t: PostTarget) = when (t) {
    PostTarget.WHATSAPP -> Icons.AutoMirrored.Outlined.Chat
    PostTarget.BUSINESS -> Icons.Outlined.Storefront
    PostTarget.ASK -> Icons.Outlined.Apps
}

/** After the last part is marked posted: offer to free the space (the original video is untouched). */
@Composable
fun AllPostedDialog(vm: AppVm, splitId: Long, onDeleted: () -> Unit) {
    val splits by vm.splits.collectAsStateWithLifecycle()
    val s = splits?.firstOrNull { it.split.id == splitId }
    if (s == null) { vm.dismissAllPosted(); return }
    DeletePartsDialog(
        s, title = stringResource(R.string.all_parts_posted), icon = true,
        onDismiss = { vm.dismissAllPosted() },
        onDelete = { vm.dismissAllPosted(); vm.deleteSplit(splitId); onDeleted() },
    )
}

@Composable
fun DeletePartsDialog(s: SplitWithParts, title: String, icon: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit) {
    val iconContent: (@Composable () -> Unit)? = if (icon) {
        { Icon(Icons.Outlined.TaskAlt, null, tint = LocalAppColors.current.success) }
    } else {
        null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = iconContent,
        title = { Text(title) },
        text = { Text(pluralStringResource(R.plurals.delete_parts_body, s.total, s.total, SplitPlan.size(s.bytes))) },
        confirmButton = { Button(onClick = onDelete, modifier = Modifier.testTag("confirm_delete")) { Text(stringResource(R.string.delete_parts)) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("keep_parts")) { Text(stringResource(R.string.keep)) } },
        modifier = Modifier.testTag("delete_dialog"),
    )
}

/** Plain confirm for permanent actions (delete a split, delete everything). */
@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                modifier = Modifier.testTag("confirm"),
            ) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Accent pill button (the house "main action" colour). */
@Composable
fun AccentButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Button(
        onClick = onClick, enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
        modifier = modifier.heightIn(min = Dimens.touchTarget),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(Dimens.iconSmall)); Spacer(Modifier.width(LocalSpacing.current.s)) }
        FitText(text)
    }
}
