@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.splitone.ui.screens

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.splitone.R
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.ui.AppVm
import com.sushant.splitone.ui.LocalNav
import com.sushant.splitone.ui.components.ScreenScaffold
import com.sushant.splitone.ui.theme.Dimens
import com.sushant.splitone.ui.theme.LocalAppColors
import com.sushant.splitone.ui.theme.LocalSpacing

/** Live progress of one split. Leaving is fine: the work goes on with a notification. */
@Composable
fun SplittingScreen(vm: AppVm, id: Long) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val flow = remember(id) { vm.split(id) }
    val s by flow.collectAsStateWithLifecycle(initialValue = null)
    var seen by remember { mutableStateOf(false) }
    val split = s
    LaunchedEffect(split?.split?.state, split == null) {
        if (split != null) seen = true
        if (split == null && seen) nav.popBackStack()
        if (split?.split?.state == SplitState.READY.name) nav.navigate("split/$id") { popUpTo("splitting/{id}") { inclusive = true } }
    }
    // a simple time-left estimate from the speed so far
    var startAt by remember { mutableStateOf(0L to 0f) }
    val progress = split?.split?.progress ?: 0f
    LaunchedEffect(split != null) { if (split != null) startAt = SystemClock.elapsedRealtime() to progress }
    val shown by animateFloatAsState(progress, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "ring")

    ScreenScaffold(split?.split?.name ?: stringResource(R.string.splitting_title), onBack = { nav.popBackStack() }) { pad ->
        if (split == null) return@ScreenScaffold
        Column(Modifier.padding(pad).fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(sp.xxl))
                val failed = split.split.splitState == SplitState.FAILED
                Ring(if (failed) 0f else shown, stringResource(R.string.percent, (progress * PERCENT).toInt()))
                Spacer(Modifier.height(sp.xl))
                val total = split.total
                val current = (split.parts.count { it.done } + 1).coerceAtMost(total)
                if (failed) {
                    Text(stringResource(R.string.split_failed_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(sp.s))
                    Text(stringResource(R.string.split_failed_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(sp.xl))
                    Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                        OutlinedButton(onClick = { vm.deleteSplit(id); nav.popBackStack() }, modifier = Modifier.testTag("failed_delete")) { Text(stringResource(R.string.delete)) }
                        Button(onClick = { vm.retry(id) }, modifier = Modifier.testTag("failed_retry")) { Text(stringResource(R.string.retry)) }
                    }
                } else {
                    Text(
                        stringResource(R.string.splitting_part, current, total), style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center, modifier = Modifier.testTag("splitting_part"),
                    )
                    Spacer(Modifier.height(sp.xs))
                    val (t0, p0) = startAt
                    val elapsed = SystemClock.elapsedRealtime() - t0
                    val leftSec = if (progress - p0 > MIN_FOR_ETA && t0 > 0) ((elapsed * (1 - progress) / (progress - p0)) / MS).toLong() else -1L
                    val mode = stringResource(if (split.split.reencode || split.split.badge) R.string.mode_remade else R.string.mode_full)
                    val eta = when {
                        leftSec < 0 -> ""
                        leftSec < MINUTE -> " · " + stringResource(R.string.left_sec, leftSec.coerceAtLeast(1))
                        else -> " · " + stringResource(R.string.left_min, (leftSec + MINUTE - 1) / MINUTE)
                    }
                    Text(mode + eta, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(sp.xl))
                    val c = LocalAppColors.current
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(c.info).padding(sp.m),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.Outlined.Info, null, tint = c.onInfo, modifier = Modifier.size(Dimens.iconSmall))
                        Spacer(Modifier.width(sp.s))
                        Text(stringResource(R.string.splitting_leave), style = MaterialTheme.typography.bodySmall, color = c.onInfo)
                    }
                }
                Spacer(Modifier.height(sp.xl))
            }
            if (split.split.splitState == SplitState.SPLITTING) {
                HorizontalDivider(color = LocalAppColors.current.cardBorder)
                OutlinedButton(
                    onClick = { vm.deleteSplit(id); nav.popBackStack() },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = sp.screen, vertical = sp.m).testTag("cancel_split"),
                ) { Text(stringResource(R.string.cancel)) }
            }
        }
    }
}

@Composable
private fun Ring(value: Float, label: String) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val bar = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(Dimens.ringSize).semantics { progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f) }.testTag("ring"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = Dimens.ringStroke.toPx()
            val inset = w / 2
            val arc = Size(size.width - w, size.height - w)
            drawArc(track, 0f, FULL, false, Offset(inset, inset), arc, style = Stroke(w))
            drawArc(bar, START, FULL * value, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text(label, style = MaterialTheme.typography.displaySmall)
    }
}

private const val PERCENT = 100
private const val FULL = 360f
private const val START = -90f
private const val MIN_FOR_ETA = 0.03f
private const val MS = 1000
private const val MINUTE = 60L
