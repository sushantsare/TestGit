@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import com.sushant.cueone.R
import com.sushant.cueone.camera.CamInfo
import com.sushant.cueone.data.CamSettings
import com.sushant.cueone.ui.components.rememberHaptics
import com.sushant.cueone.ui.components.testIds
import com.sushant.cueone.ui.theme.AppShape
import com.sushant.cueone.ui.theme.CapFontScale
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.LocalSpacing

class OptionActions(
    val wide: () -> Unit = {}, val turn: () -> Unit = {}, val swap: () -> Unit = {}, val grid: () -> Unit = {}, val steady: () -> Unit = {},
    val lock: () -> Unit = {}, val settings: () -> Unit = {},
)

private class Opt(val tag: String, val icon: Int, val label: String, val on: Boolean?, val act: () -> Unit)

@Composable
fun OptionsSheet(c: CamSettings, info: CamInfo, locked: Boolean, onClose: () -> Unit, act: OptionActions) {
    ModalBottomSheet(onDismissRequest = onClose, modifier = Modifier.testIds(), sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, sheetMaxWidth = Dimens.sheetMax) {
        OptionsContent(c, info, locked, act)
    }
}

/** Everything that is not needed for every video. Big screens follow the window's shape, so "Turn" is not offered there. */
@Composable
fun OptionsContent(c: CamSettings, info: CamInfo, locked: Boolean, act: OptionActions) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val big = LocalConfiguration.current.smallestScreenWidthDp >= BIG_SCREEN
    val shape = if (c.horizontal) (if (c.wide) "4:3" else "16:9") else (if (c.wide) "3:4" else "9:16")
    val opts = listOfNotNull(
        Opt("opt_shape", R.drawable.ic_aspect_ratio, stringResource(R.string.opt_shape, shape), null, act.wide),
        if (big) null else Opt("opt_turn", R.drawable.ic_mobile_rotate, stringResource(if (c.horizontal) R.string.opt_vertical else R.string.opt_turn), null, act.turn),
        Opt("opt_swap", if (c.horizontal) R.drawable.ic_swap_horiz else R.drawable.ic_swap_vert, stringResource(R.string.opt_swap), null, act.swap),
        Opt("opt_grid", R.drawable.ic_grid_on, stringResource(R.string.opt_grid), c.grid, act.grid),
        if (info.steady) Opt("opt_steady", R.drawable.ic_video_stable, stringResource(R.string.opt_steady), c.steady, act.steady) else null,
        Opt("opt_lock", R.drawable.ic_lock, stringResource(R.string.opt_lock), locked, act.lock),
        Opt("opt_settings", R.drawable.ic_settings, stringResource(R.string.settings_title), null, act.settings),
    )
    FlowRow(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = sp.l).padding(bottom = sp.xl).testTag("options_sheet"), maxItemsInEachRow = PER_ROW, horizontalArrangement = Arrangement.SpaceEvenly, verticalArrangement = Arrangement.spacedBy(sp.m)) {
        opts.forEach { o ->
            val on = o.on == true
            Column(
                Modifier.width(Dimens.optionTile).clip(AppShape.option)
                    .then(if (o.on != null) {
                        Modifier.toggleable(on, role = Role.Switch) {
                            haptics.tick()
                            o.act()
                        }
                    } else {
                        Modifier.clickable(role = Role.Button) {
                            haptics.tick()
                            o.act()
                        }
                    })
                    .padding(vertical = sp.s).testTag(o.tag),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(sp.xs),
            ) {
                Box(Modifier.size(Dimens.optionChip, Dimens.optionChipHeight).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent), contentAlignment = Alignment.Center) {
                    Icon(painterResource(o.icon), null, tint = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                }
                CapFontScale(LABEL_CAP) { Text(o.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, maxLines = 2) }
            }
        }
        repeat((PER_ROW - opts.size % PER_ROW) % PER_ROW) { Spacer(Modifier.width(Dimens.optionTile)) }
    }
}

private const val PER_ROW = 4
private const val LABEL_CAP = 1.3f
private const val BIG_SCREEN = 600
