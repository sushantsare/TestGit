@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.omr.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.sushant.omr.R
import com.sushant.omr.data.Format
import com.sushant.omr.data.Sheet
import com.sushant.omr.ui.AppVm
import com.sushant.omr.ui.LocalNav
import com.sushant.omr.ui.LocalSnack
import com.sushant.omr.ui.components.LockedRow
import com.sushant.omr.ui.components.MainButton
import com.sushant.omr.ui.components.ScreenScaffold
import com.sushant.omr.ui.components.bubbleCell
import com.sushant.omr.ui.root
import com.sushant.omr.ui.theme.Dimens
import com.sushant.omr.ui.theme.LocalSpacing
import com.sushant.omr.ui.theme.SheetShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A submitted sheet: locked for good, ready to share. */
@Composable
fun FinishedScreen(vm: AppVm, id: Long) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var sheet by remember(id) { mutableStateOf<Sheet?>(null) }
    var working by remember { mutableStateOf(false) }
    val missing = stringResource(R.string.sheet_missing)
    val failed = stringResource(R.string.share_failed)
    LaunchedEffect(id) {
        val found = vm.submitted(id)
        sheet = found
        if (found == null) {
            withContext(Dispatchers.Main) { nav.root("home") }
            snack.show(missing)
        }
    }
    val s = sheet ?: return
    FinishedContent(s, working, onBack = { nav.popBackStack() }) {
        if (working) return@FinishedContent
        working = true
        scope.launch {
            runCatching { sharePdf(ctx, vm.pdf(s)) }.onFailure { snack.show(failed) }
            working = false
        }
    }
}

@Composable
fun FinishedContent(sheet: Sheet, working: Boolean, onBack: () -> Unit, onShare: () -> Unit) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val t = sheet.test
    val paperSet = if (t.paperSet.isEmpty()) "" else stringResource(R.string.set_letter, t.paperSet)
    ScreenScaffold(t.name, Format.details(t.subject, paperSet), onBack) { pad ->
        val short = LocalWindowInfo.current.containerDpSize.height < Dimens.shortHeight
        val top: @Composable () -> Unit = {
            if (short) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.l)) {
                    Box(Modifier.weight(1f)) { Status(sheet) }
                    ShareButton(working, Modifier.weight(1f), big = false, onShare)
                }
            } else {
                Status(sheet)
            }
        }
        Column(Modifier.padding(pad).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), contentAlignment = Alignment.TopCenter,
            ) {
                val columns = if (maxWidth >= Dimens.twoPane) ((maxWidth - sp.xl * 2) / Dimens.sheetColumn).toInt().coerceIn(2, 3) else 1
                if (columns > 1) {
                    val per = BLOCK * columns
                    LazyColumn(
                        Modifier.testTag("locked_rows"), contentPadding = PaddingValues(start = sp.xl, end = sp.xl, top = sp.xs, bottom = sp.xxl), verticalArrangement = Arrangement.spacedBy(sp.l),
                    ) {
                        item("status", "status") { top() }
                        items((t.questions + per - 1) / per, key = { it }, contentType = { "block" }) { b ->
                            BlockRow(columns, b * per, t.questions) { q, width -> LockedRow(q, sheet, bubbleCell(width, t.options)) }
                        }
                    }
                } else {
                    Column(Modifier.widthIn(max = Dimens.formMaxWidth).padding(horizontal = sp.s)) {
                        val cell = bubbleCell(minOf(this@BoxWithConstraints.maxWidth, Dimens.formMaxWidth) - sp.l, t.options)
                        Box(Modifier.padding(top = sp.xs, bottom = sp.s)) { top() }
                        Surface(color = cs.surfaceContainer, shape = SheetShapes.card, modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
                            LazyColumn(Modifier.testTag("locked_rows"), contentPadding = PaddingValues(vertical = sp.xs)) {
                                items(t.questions, key = { it + 1 }, contentType = { "row" }) { i -> LockedRow(i + 1, sheet, cell) }
                            }
                        }
                    }
                }
            }
            if (short) return@Column
            Surface(color = cs.surfaceContainerHigh, shape = SheetShapes.panel, modifier = Modifier.fillMaxWidth().shadow(Dimens.panelShadow, SheetShapes.panel)) {
                Box(Modifier.navigationBarsPadding().padding(sp.l), contentAlignment = Alignment.Center) {
                    ShareButton(working, Modifier.widthIn(max = Dimens.formMaxWidth), big = true, onShare)
                }
            }
        }
    }
}

@Composable
private fun ShareButton(working: Boolean, modifier: Modifier, big: Boolean, onShare: () -> Unit) =
    MainButton(stringResource(R.string.share_pdf), "share_pdf", modifier, icon = R.drawable.ic_share, big = big, enabled = !working, onClick = onShare)

@Composable
private fun Status(sheet: Sheet) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val t = sheet.test
    val pauses = if (t.pauses == 0) stringResource(R.string.no_pauses) else pluralStringResource(R.plurals.pauses, t.pauses, t.pauses)
    Surface(color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth().testTag("status")) {
        Row(Modifier.padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_lock_filled), null)
            Spacer(Modifier.width(sp.m))
            Column {
                Text(
                    if (t.timeUp) stringResource(R.string.finished_time_up) else stringResource(R.string.finished_in, Format.span(t.usedMs)),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(Format.details(Format.dateTime(t.submittedAt ?: t.startedAt), pauses), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
