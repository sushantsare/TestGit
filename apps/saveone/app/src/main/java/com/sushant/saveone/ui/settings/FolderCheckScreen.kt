@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.saveone.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.saveone.R
import com.sushant.saveone.data.FolderEntry
import com.sushant.saveone.data.FolderReport
import com.sushant.saveone.data.Formats
import com.sushant.saveone.data.Verdict
import com.sushant.saveone.ui.MainViewModel
import com.sushant.saveone.ui.components.GlossyButton
import com.sushant.saveone.ui.components.Group
import com.sushant.saveone.ui.components.SectionLabel
import com.sushant.saveone.ui.theme.Dimens
import com.sushant.saveone.ui.theme.LocalSaveOne
import com.sushant.saveone.ui.theme.LocalSpacing

/**
 * Folder check: every file in every WhatsApp status folder, and whether SaveOne shows it — with the reason
 * when it doesn't. Answers "I watched it but it isn't here" without guessing.
 */
@Composable
fun FolderCheckScreen(vm: MainViewModel, onBack: () -> Unit) {
    val reports by vm.folderReports.collectAsStateWithLifecycle()
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxSize()) {
        SubTopBar(stringResource(R.string.folder_check), onBack, subtitle = stringResource(R.string.folder_check_sub)) {
            IconButton(onClick = { vm.folderReports.value = null; vm.scanFolders() }, modifier = Modifier.testTag("fc_refresh")) {
                Icon(Icons.Rounded.Refresh, stringResource(R.string.refresh))
            }
        }
        val list = reports
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.testTag("fc_loading")) }
            return@Column
        }
        LazyColumn(
            Modifier.fillMaxSize().navigationBarsPadding().widthIn(max = Dimens.maxContent).testTag("fc_list"),
            contentPadding = PaddingValues(bottom = sp.xxl),
        ) {
            item {
                val total = list.sumOf { it.entries.size }
                val shown = list.sumOf { it.shown }
                SummaryCard(shown, total - shown)
            }
            list.forEach { r ->
                item(key = "h_${r.source}") { SectionLabel(r.source.label) }
                item(key = "s_${r.source}") { FolderHeader(r) }
                if (r.state == FolderReport.State.CONNECTED && r.entries.isNotEmpty()) {
                    item(key = "e_${r.source}") {
                        Spacer(Modifier.padding(top = sp.xxs))
                        Group(Modifier, *r.entries.sortedByDescending { it.modified }.map { e ->
                            val row: @Composable () -> Unit = { EntryRow(e) }
                            row
                        }.toTypedArray())
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.folder_check_why), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = sp.xl + sp.xs, vertical = sp.l),
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(shown: Int, skipped: Int) {
    val cs = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    Row(Modifier.padding(horizontal = sp.l), horizontalArrangement = Arrangement.spacedBy(Dimens.gridGap)) {
        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.extraLarge, color = LocalSaveOne.current.successContainer) {
            Column(Modifier.padding(sp.l + sp.xxs).semantics(mergeDescendants = true) {}) {
                Text("$shown", style = com.sushant.saveone.ui.theme.StatNumber, color = LocalSaveOne.current.onSuccessContainer)
                Text(stringResource(R.string.fc_shown), style = MaterialTheme.typography.titleSmall, color = LocalSaveOne.current.onSuccessContainer)
            }
        }
        Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.extraLarge, color = cs.surfaceContainerHigh) {
            Column(Modifier.padding(sp.l + sp.xxs).semantics(mergeDescendants = true) {}) {
                Text("$skipped", style = com.sushant.saveone.ui.theme.StatNumber, color = cs.onSurface)
                Text(stringResource(R.string.fc_skipped), style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FolderHeader(r: FolderReport) {
    val cs = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    val (text, color) = when (r.state) {
        FolderReport.State.CONNECTED -> pluralStringResource(R.plurals.fc_files, r.entries.size, r.entries.size, r.shown) to cs.onSurfaceVariant
        FolderReport.State.NOT_CONNECTED -> stringResource(R.string.fc_not_connected) to cs.onSurfaceVariant
        FolderReport.State.LOST -> stringResource(R.string.fc_lost) to cs.error
        FolderReport.State.NOT_FOUND -> stringResource(R.string.fc_not_found) to cs.onSurfaceVariant
    }
    Column(Modifier.padding(horizontal = sp.xl + sp.xs)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
        if (r.where.isNotBlank()) Text(r.where, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EntryRow(e: FolderEntry) {
    val cs = MaterialTheme.colorScheme
    val ex = LocalSaveOne.current
    val sp = LocalSpacing.current
    val video = e.mime?.startsWith("video") == true || e.name.endsWith(".mp4", true)
    val image = e.mime?.startsWith("image") == true || e.name.endsWith(".jpg", true) || e.name.endsWith(".webp", true)
    val (vIcon, vTint, vText) = when (e.verdict) {
        Verdict.SHOWN -> Triple(Icons.Rounded.CheckCircle, ex.success, stringResource(R.string.fc_v_shown))
        Verdict.SAVING -> Triple(Icons.Rounded.HourglassTop, cs.tertiary, stringResource(R.string.fc_v_saving))
        Verdict.HELPER -> Triple(Icons.Rounded.VisibilityOff, cs.onSurfaceVariant, stringResource(R.string.fc_v_helper))
        Verdict.NOT_MEDIA -> Triple(Icons.Rounded.VisibilityOff, cs.onSurfaceVariant, stringResource(R.string.fc_v_not_media))
        Verdict.EMPTY -> Triple(Icons.Rounded.FolderOff, cs.error, stringResource(R.string.fc_v_empty))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.m).semantics(mergeDescendants = true) {}.testTag("fc_entry"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(Dimens.avatar).clip(CircleShape).background(cs.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(if (video) Icons.Rounded.Videocam else if (image) Icons.Rounded.Image else Icons.Rounded.Description, null, tint = cs.onSecondaryContainer)
        }
        Spacer(Modifier.width(sp.m + sp.xxs))
        Column(Modifier.weight(1f)) {
            Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text("${Formats.size(e.size)} · ${Formats.timeAgo(e.modified)}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.width(sp.s))
        Column(horizontalAlignment = Alignment.End) {
            Icon(vIcon, null, tint = vTint, modifier = Modifier.size(Dimens.iconSmall + sp.xxs))
            Text(vText, style = MaterialTheme.typography.labelSmall, color = vTint, maxLines = 1)
        }
    }
}

