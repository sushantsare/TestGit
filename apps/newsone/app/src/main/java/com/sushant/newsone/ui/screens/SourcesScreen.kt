@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.newsone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.newsone.R
import com.sushant.newsone.data.SourceState
import com.sushant.newsone.data.Sources
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.LocalNav
import com.sushant.newsone.ui.components.GroupedItem
import com.sushant.newsone.ui.components.Label
import com.sushant.newsone.ui.components.ScreenScaffold
import com.sushant.newsone.ui.components.groupPos
import com.sushant.newsone.ui.components.rememberHaptics
import com.sushant.newsone.ui.components.stampLabel
import com.sushant.newsone.ui.theme.Dimens
import com.sushant.newsone.ui.theme.LocalSemanticColors
import com.sushant.newsone.ui.theme.LocalSpacing
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SourcesScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val sources by vm.sources.collectAsStateWithLifecycle()
    var order by remember(sources.map { it.id }) { mutableStateOf(sources) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var monthSheet by rememberSaveable { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var rowH by remember { mutableIntStateOf(1) }
    LaunchedEffect(sources) { if (dragging == null) order = sources }

    ScreenScaffold(stringResource(R.string.sources_title), onBack = { nav.popBackStack() }, actions = {
        IconButton(onClick = { vm.refresh() }, modifier = Modifier.testTag("refresh_all")) { Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.refresh_all)) }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            Text(stringResource(R.string.sources_hint), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = sp.xs, top = sp.s, bottom = sp.s))
            Column(verticalArrangement = Arrangement.spacedBy(sp.groupGap)) {
                order.forEachIndexed { i, src ->
                    val isDrag = dragging == src.id
                    val moveUp = stringResource(R.string.move_up)
                    val moveDown = stringResource(R.string.move_down)
                    Box(
                        Modifier.onSizeChanged { rowH = it.height.coerceAtLeast(1) }
                            .graphicsLayer {
                                translationY = if (isDrag) dragY else 0f
                                shadowElevation = if (isDrag) 8f else 0f
                            }
                            .semantics {
                                customActions = listOfNotNull(
                                    if (i > 0) {
                                        CustomAccessibilityAction(moveUp) {
                                            order = order.move(i, i - 1)
                                            vm.reorder(order.map { it.id })
                                            true
                                        }
                                    } else {
                                        null
                                    },
                                    if (i < order.lastIndex) {
                                        CustomAccessibilityAction(moveDown) {
                                            order = order.move(i, i + 1)
                                            vm.reorder(order.map { it.id })
                                            true
                                        }
                                    } else {
                                        null
                                    },
                                )
                            },
                    ) {
                        GroupedItem(groupPos(i, order.size), onClick = { detail = src.id }, modifier = Modifier.testTag("src_${src.id}")) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painterResource(R.drawable.ic_drag_indicator), stringResource(R.string.cd_drag),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(Dimens.touchTarget).padding(sp.m).pointerInput(src.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                haptics.longPress()
                                                dragging = src.id
                                                dragY = 0f
                                            },
                                            onDragEnd = {
                                                dragging = null
                                                dragY = 0f
                                                vm.reorder(order.map { it.id })
                                            },
                                            onDragCancel = {
                                                dragging = null
                                                dragY = 0f
                                            },
                                        ) { change, amount ->
                                            change.consume()
                                            dragY += amount.y
                                            val from = order.indexOfFirst { it.id == src.id }
                                            val steps = (dragY / rowH).roundToInt()
                                            val to = (from + steps).coerceIn(0, order.lastIndex)
                                            if (to != from) {
                                                order = order.move(from, to)
                                                dragY -= (to - from) * rowH
                                                haptics.tick()
                                            }
                                        }
                                    },
                                )
                                StatusDot(src)
                                Spacer(Modifier.width(sp.m))
                                Column(Modifier.weight(1f)) {
                                    Text(Sources.name(src.id), style = MaterialTheme.typography.bodyLarge)
                                    Text(statusLine(src), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(src.enabled, { vm.setSourceEnabled(src, it) }, modifier = Modifier.testTag("src_switch_${src.id}"))
                            }
                        }
                    }
                }
            }
            Label(stringResource(R.string.archive))
            GroupedItem(com.sushant.newsone.ui.components.GroupPos.SINGLE, onClick = { monthSheet = true }, modifier = Modifier.testTag("download_month")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_download), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(sp.l))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.download_month), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.download_month_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
    detail?.let { id -> sources.firstOrNull { it.id == id }?.let { SourceSheet(vm, it) { detail = null } } }
    if (monthSheet) MonthSheet(vm) { monthSheet = false }
}

private fun <T> List<T>.move(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

@Composable
private fun StatusDot(src: SourceState) {
    val sem = LocalSemanticColors.current
    val color = when {
        !src.enabled -> MaterialTheme.colorScheme.outline
        src.lastStatus == "failed" -> sem.failure
        src.lastStatus == "ok" -> sem.ok
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Box(Modifier.size(LocalSpacing.current.topicDot).clip(CircleShape).background(color))
}

@Composable
private fun statusLine(src: SourceState): String = when {
    !src.enabled -> stringResource(R.string.source_off)

    src.lastStatus == "failed" -> stringResource(R.string.source_failed_line, stampLabel(src.lastRun), src.lastError)

    src.lastStatus == "ok" -> {
        val items = pluralStringResource(R.plurals.items_count, src.lastCount, src.lastCount)
        if (src.lastMcqs > 0) {
            stringResource(R.string.source_ok_mcq, stampLabel(src.lastRun), items, pluralStringResource(R.plurals.mcq_count, src.lastMcqs, src.lastMcqs))
        } else {
            stringResource(R.string.source_ok, stampLabel(src.lastRun), items)
        }
    }

    else -> stringResource(R.string.source_never)
}

/** Source detail: its last 10 runs, and Retry. */
@Composable
private fun SourceSheet(vm: AppVm, src: SourceState, onDismiss: () -> Unit) {
    val sp = LocalSpacing.current
    val log by remember(src.id) { vm.repo.observeLog(src.id) }.collectAsStateWithLifecycle(emptyList())
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("source_sheet")) {
        Column(Modifier.padding(horizontal = sp.xl).padding(bottom = sp.xl)) {
            Text(Sources.name(src.id), style = MaterialTheme.typography.titleLarge)
            Text(statusLine(src), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Label(stringResource(R.string.last_runs))
            if (log.isEmpty()) Text(stringResource(R.string.source_never), style = MaterialTheme.typography.bodyMedium)
            log.forEach { l ->
                Row(Modifier.fillMaxWidth().padding(vertical = sp.xs)) {
                    Text(stampLabel(l.at), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(sp.xxxl * 2))
                    Text(
                        if (l.ok) pluralStringResource(R.plurals.items_count, l.count, l.count) else l.error,
                        style = MaterialTheme.typography.bodyMedium, color = if (l.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = sp.l), horizontalArrangement = Arrangement.End) {
                Button(onClick = {
                    vm.refresh(src.id)
                    onDismiss()
                }, enabled = src.enabled, modifier = Modifier.testTag("source_retry")) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}

/** Download a month: year, month grid (months with saved news shaded), Download. */
@Composable
private fun MonthSheet(vm: AppVm, onDismiss: () -> Unit) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val now = LocalDate.now()
    var year by rememberSaveable { mutableIntStateOf(now.year) }
    var month by rememberSaveable { mutableIntStateOf(if (now.monthValue == 1) 12 else now.monthValue - 1) }
    val running by vm.month.collectAsStateWithLifecycle()
    val saved by remember(year) {
        vm.repo.observeDaysWithItems(LocalDate.of(year, 1, 1).toEpochDay(), LocalDate.of(year, 12, 31).toEpochDay())
    }.collectAsStateWithLifecycle(emptyList())
    val savedMonths = remember(saved) { saved.map { LocalDate.ofEpochDay(it).monthValue }.toSet() }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("month_sheet")) {
        Column(Modifier.padding(horizontal = sp.xl).padding(bottom = sp.xl)) {
            Text(stringResource(R.string.download_month), style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = sp.s)) {
                IconButton(onClick = { year-- }) { Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.previous_year)) }
                Text(year.toString(), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { if (year < now.year) year++ }, enabled = year < now.year) { Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_year)) }
            }
            for (row in 0 until 3) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                    for (col in 0 until 4) {
                        val m = row * 4 + col + 1
                        val future = year == now.year && m > now.monthValue
                        val sel = m == month
                        val bg = when { sel -> cs.primary;
                            m in savedMonths -> cs.surfaceContainerHighest;
                            else -> cs.surfaceContainer }
                        Surface(
                            shape = CircleShape, color = bg, contentColor = if (sel) cs.onPrimary else cs.onSurface,
                            modifier = Modifier.weight(1f).padding(vertical = sp.xs).height(Dimens.touchTarget).clip(CircleShape)
                                .clickable(enabled = !future) { month = m }.testTag("month_$m"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    Month.of(m).getDisplayName(TextStyle.SHORT, Locale.ENGLISH), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                                    color = if (future) {
                                        cs.onSurface.copy(alpha = 0.38f)
                                    } else if (sel) {
                                        cs.onPrimary
                                    } else {
                                        cs.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }
            val label = Month.of(month).getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            Text(
                stringResource(if (month in savedMonths) R.string.month_partly_saved else R.string.month_estimate, label),
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = sp.m),
            )
            if (running.running) {
                Spacer(Modifier.height(sp.m))
                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.downloading_step, running.step), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = sp.xs))
            }
            Button(
                onClick = { vm.downloadMonth(year, month) }, enabled = !running.running,
                modifier = Modifier.fillMaxWidth().padding(top = sp.l).height(sp.buttonHeight).testTag("download_go"),
            ) {
                Icon(painterResource(R.drawable.ic_download), null)
                Spacer(Modifier.width(sp.s))
                Text(stringResource(R.string.download_month_cta, label))
            }
        }
    }
}
