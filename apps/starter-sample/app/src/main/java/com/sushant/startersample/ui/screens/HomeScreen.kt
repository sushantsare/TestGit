package com.sushant.startersample.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.startersample.R
import com.sushant.startersample.ui.AppVm
import com.sushant.startersample.ui.LocalNav
import com.sushant.startersample.ui.components.AppCard
import com.sushant.startersample.ui.components.EmptyState
import com.sushant.startersample.ui.components.EmptyType
import com.sushant.startersample.ui.components.NavRow
import com.sushant.startersample.ui.components.ScreenScaffold
import com.sushant.startersample.ui.components.SectionHeader
import com.sushant.startersample.ui.go
import com.sushant.startersample.ui.tab
import com.sushant.startersample.ui.theme.LocalSpacing

@Composable
fun HomeScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val items by vm.items.collectAsStateWithLifecycle()
    ScreenScaffold(stringResource(R.string.app_name)) { pad ->
        if (items.isEmpty()) {
            EmptyState(
                EmptyType.FIRST_TIME, stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body),
                icon = Icons.Outlined.Inventory2, actionLabel = stringResource(R.string.home_empty_action),
                onAction = { nav.go("items?add=true") }, modifier = Modifier.padding(pad),
            )
        } else {
            Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen).testTag("home_list")) {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(sp.l)) {
                        Text(stringResource(R.string.home_total), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            pluralStringResource(R.plurals.items_count, items.size, items.size),
                            style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("home_count"),
                        )
                        Spacer(Modifier.height(sp.m))
                        FilledTonalButton(onClick = { nav.tab("items") }, modifier = Modifier.testTag("home_open_items")) {
                            Text(stringResource(R.string.home_open_items))
                        }
                    }
                }
                SectionHeader(stringResource(R.string.home_recent))
                AppCard(Modifier.fillMaxWidth()) {
                    items.take(RECENT).forEach { item ->
                        NavRow(Icons.Outlined.StickyNote2, item.title, item.note.ifBlank { null }, tag = "recent_${item.id}") { nav.tab("items") }
                    }
                }
                Spacer(Modifier.height(sp.xl))
            }
        }
    }
}

private const val RECENT = 3
