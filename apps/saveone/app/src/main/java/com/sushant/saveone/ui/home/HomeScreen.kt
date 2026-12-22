@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.saveone.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.saveone.R
import com.sushant.saveone.data.Formats
import com.sushant.saveone.data.LoadState
import com.sushant.saveone.data.Source
import com.sushant.saveone.ui.DateRangeKind
import com.sushant.saveone.ui.Media
import com.sushant.saveone.ui.MainViewModel
import com.sushant.saveone.ui.MediaFilter
import com.sushant.saveone.ui.components.AppIcon
import com.sushant.saveone.ui.components.ConnectedGroup
import com.sushant.saveone.ui.components.EmptyState
import com.sushant.saveone.ui.components.GlossyButton
import com.sushant.saveone.ui.components.MediaTile
import com.sushant.saveone.ui.components.RefreshBox
import com.sushant.saveone.ui.components.RepostIcon
import com.sushant.saveone.ui.components.SaveState
import com.sushant.saveone.ui.components.ScreenTitle
import com.sushant.saveone.ui.components.SoloToggle
import com.sushant.saveone.ui.components.dpToPx
import com.sushant.saveone.ui.components.rememberHaptics
import com.sushant.saveone.ui.theme.AppMotion
import com.sushant.saveone.ui.theme.Dimens
import com.sushant.saveone.ui.theme.LocalSpacing
import com.sushant.saveone.ui.theme.TileShape

/**
 * Home: Statuses / Saved (the bottom bar or rail switches them; a sideways swipe works too), each with a large
 * Expressive title, a connected filter group and a 2-column grid of big rounded tiles.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    val tab by vm.tab.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()
    val statuses by vm.statuses.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val savedKeys by vm.savedKeys.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val pager = rememberPagerState(initialPage = tab) { 2 }
    val sp = LocalSpacing.current

    // keep pager and VM tab in sync both ways
    LaunchedEffect(tab) { if (pager.currentPage != tab) pager.animateScrollToPage(tab) }
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { vm.setTab(it) } }

    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val selecting = selection != null
    val unsaved = remember(statuses, savedKeys) { statuses.count { it.status != null && !it.status.pending && it.status.matchKey !in savedKeys } }

    Box(
        modifier.fillMaxSize().onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val list = if (tab == 0) statuses else saved
            when {
                e.isCtrlPressed && e.key == Key.A -> { vm.selectAll(list.map { it.key }); true }
                e.key == Key.Escape && selecting -> { vm.clearSelection(); true }
                e.key == Key.Delete && selecting && tab == 1 -> { vm.delete(list.filter { it.key in selection.orEmpty() }.mapNotNull { it.saved?.id }); true }
                e.isCtrlPressed && e.key == Key.R -> { vm.refresh(userAsked = true); true }
                else -> false
            }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            if (selecting) SelectionBar(
                count = selection!!.size,
                onClose = vm::clearSelection,
                onSelectAll = { vm.selectAll((if (tab == 0) statuses else saved).map { it.key }) },
            ) else TitleBar(
                title = stringResource(if (tab == 0) R.string.tab_statuses else R.string.tab_saved),
                subtitle = if (tab == 0) statusesSubtitle(vm) else savedSubtitle(vm),
                brand = tab == 0,
                source = settings.sourceFilter,
                onSource = { sheet = "source" },
                onOpenWhatsApp = vm::openWhatsApp,
                onRefresh = { vm.refresh(userAsked = true) },
            )
            HorizontalPager(pager, Modifier.weight(1f), key = { it }, userScrollEnabled = !selecting, beyondViewportPageCount = 1) { page ->
                if (page == 0) StatusesPage(vm) else SavedPage(vm, onSort = { sheet = "sort" }, onDates = { sheet = "dates" })
            }
        }

        // Save all (extended FAB)
        AnimatedVisibility(
            visible = tab == 0 && !selecting && unsaved > 0,
            enter = AppMotion.popIn, exit = AppMotion.popOut,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(sp.l),
        ) {
            val haptics = rememberHaptics()
            ExtendedFloatingActionButton(
                onClick = { haptics.confirm(); vm.saveMany(vm.unsavedStatuses()) },
                icon = { Icon(Icons.Rounded.Download, null) },
                text = { Text(stringResource(R.string.save_all_n, unsaved), style = MaterialTheme.typography.titleMedium) },
                containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.testTag("save_all"),
            )
        }

        // Selection actions: vibrant floating toolbar
        AnimatedVisibility(
            visible = selecting,
            enter = AppMotion.barEnter, exit = AppMotion.barExit,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(sp.l),
        ) {
            val sel = selection.orEmpty()
            val items = (if (tab == 0) statuses else saved).filter { it.key in sel }
            SelectionToolbar(
                fromSaved = tab == 1,
                count = items.size,
                onSave = { vm.saveMany(items) },
                onShare = { vm.share(items) },
                onRepost = { vm.share(items, repostTo = items.firstOrNull()?.source?.pkg ?: "com.whatsapp") },
                onDelete = { vm.delete(items.mapNotNull { it.saved?.id }) },
                onShow = { vm.setVisible(items.mapNotNull { it.saved?.id }, true) },
                onHide = { vm.setVisible(items.mapNotNull { it.saved?.id }, false) },
            )
        }
    }

    when (sheet) {
        "source" -> OptionSheet(
            title = stringResource(R.string.show_from), onDismiss = { sheet = null },
            options = listOf<Pair<String, Source?>>(stringResource(R.string.all_sources) to null) + Source.entries.map { it.label to it },
            selected = settings.sourceFilter,
        ) { vm.setSourceFilter(it); sheet = null }
        "sort" -> OptionSheet(
            title = stringResource(R.string.sort_title), onDismiss = { sheet = null },
            options = listOf(stringResource(R.string.newest_first) to true, stringResource(R.string.oldest_first) to false),
            selected = settings.sortNewest,
        ) { v -> vm.updateSettings { it.copy(sortNewest = v) }; sheet = null }
        "dates" -> {
            val dk by vm.dateKind.collectAsStateWithLifecycle()
            OptionSheet(
                title = stringResource(R.string.dates_title), onDismiss = { sheet = null },
                options = listOf(
                    stringResource(R.string.dates_any) to DateRangeKind.ANY, stringResource(R.string.dates_today) to DateRangeKind.TODAY,
                    stringResource(R.string.dates_week) to DateRangeKind.WEEK, stringResource(R.string.dates_month) to DateRangeKind.MONTH,
                    stringResource(R.string.dates_pick) to DateRangeKind.CUSTOM,
                ),
                selected = dk,
            ) { k -> if (k == DateRangeKind.CUSTOM) sheet = "picker" else { vm.setDates(k); sheet = null } }
        }
        "picker" -> {
            val st = rememberDateRangePickerState()
            DatePickerDialog(
                onDismissRequest = { sheet = null },
                confirmButton = {
                    TextButton(enabled = st.selectedStartDateMillis != null, onClick = {
                        val a = st.selectedStartDateMillis; val b = st.selectedEndDateMillis ?: a
                        if (a != null && b != null) vm.setDates(DateRangeKind.CUSTOM, a, b)
                        sheet = null
                    }) { Text(stringResource(R.string.done)) }
                },
                dismissButton = { TextButton(onClick = { sheet = null }) { Text(stringResource(R.string.cancel)) } },
            ) { DateRangePicker(st, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun statusesSubtitle(vm: MainViewModel): String {
    val list by vm.statuses.collectAsStateWithLifecycle()
    val st by vm.status.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val today = remember(list) { val start = Formats.startOfDay(System.currentTimeMillis()); list.count { it.time >= start } }
    val where = settings.sourceFilter?.label ?: st.connected.sortedBy { it.ordinal }.joinToString(" · ") { it.label }.ifBlank { stringResource(R.string.not_connected) }
    return if (today == 0) stringResource(R.string.sub_no_new, where) else pluralStringResource(R.plurals.sub_new_today, today, today, where)
}

@Composable
private fun savedSubtitle(vm: MainViewModel): String {
    val all by vm.savedAll.collectAsStateWithLifecycle()
    val visible = remember(all) { all.count { it.visible } }
    return pluralStringResource(R.plurals.sub_saved, all.size, all.size, visible)
}

@Composable
private fun TitleBar(
    title: String, subtitle: String, brand: Boolean, source: Source?, onSource: () -> Unit, onOpenWhatsApp: () -> Unit, onRefresh: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val sp = LocalSpacing.current
    ScreenTitle(
        title,
        Modifier.statusBarsPadding().padding(start = sp.l + sp.xs, end = sp.xs, top = sp.s),
        subtitle = subtitle,
        leading = if (brand) ({ AppIcon(Dimens.titleAppIcon) }) else null,
    ) {
        val shortLabel = stringResource(when (source) { null -> R.string.src_all_short; Source.WHATSAPP -> R.string.src_wa_short; Source.BUSINESS -> R.string.src_b_short; Source.DUAL -> R.string.src_dual_short })
        Surface(onClick = onSource, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.heightIn(min = Dimens.avatar).testTag("source_chip")) {
            Row(Modifier.padding(start = sp.l, end = sp.s), verticalAlignment = Alignment.CenterVertically) {
                Text(shortLabel, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = Dimens.tileMinShort))
                Icon(Icons.Rounded.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.testTag("overflow")) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.more_options)) }
            DropdownMenu(menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
                DropdownMenuItem(text = { Text(stringResource(R.string.refresh)) }, leadingIcon = { Icon(Icons.Rounded.Refresh, null) }, onClick = { menu = false; onRefresh() })
                DropdownMenuItem(text = { Text(stringResource(R.string.open_whatsapp)) }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) }, onClick = { menu = false; onOpenWhatsApp() })
            }
        }
    }
}

@Composable
private fun SelectionBar(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit) {
    val sp = LocalSpacing.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = sp.xs, vertical = sp.m).heightIn(min = Dimens.toolbarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.close_selection)) }
        Text(pluralStringResource(R.plurals.n_selected, count, count), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f).padding(start = sp.xs))
        IconButton(onClick = onSelectAll, modifier = Modifier.testTag("select_all")) { Icon(Icons.Rounded.DoneAll, stringResource(R.string.select_all)) }
    }
}

@Composable
private fun FilterRow(vm: MainViewModel, savedTab: Boolean = false) {
    val raw by vm.filter.collectAsStateWithLifecycle()
    val f = if (!savedTab && raw == MediaFilter.IN_GALLERY) MediaFilter.ALL else raw
    val sp = LocalSpacing.current
    val kinds = listOf(MediaFilter.ALL, MediaFilter.PHOTOS, MediaFilter.VIDEOS)
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = sp.s, bottom = sp.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConnectedGroup(
            options = listOf(stringResource(R.string.filter_all), stringResource(R.string.filter_photos), stringResource(R.string.filter_videos)),
            selected = kinds.indexOf(f), onSelect = { vm.setFilter(kinds[it]) }, tagPrefix = "filter",
        )
        if (savedTab) {
            Spacer(Modifier.width(sp.s))
            SoloToggle(stringResource(R.string.filter_in_gallery), f == MediaFilter.IN_GALLERY, { on -> vm.setFilter(if (on) MediaFilter.IN_GALLERY else MediaFilter.ALL) }, Icons.Rounded.Visibility, Modifier.testTag("filter_in_gallery"))
        }
    }
}

private fun groupLabel(g: Formats.DayGroup) = when (g) {
    Formats.DayGroup.TODAY -> R.string.today
    Formats.DayGroup.YESTERDAY -> R.string.yesterday
    Formats.DayGroup.EARLIER -> R.string.earlier
}

/** Adds day-grouped tiles to a grid. */
private fun LazyGridScope.groupedTiles(
    items: List<Media>, timeOf: (Media) -> Long,
    header: @Composable (Formats.DayGroup, Int, Boolean) -> Unit,
    tile: @Composable LazyGridItemScope.(Media) -> Unit,
) {
    val now = System.currentTimeMillis()
    val groups = items.groupBy { Formats.dayGroup(timeOf(it), now) }
    val order = items.map { Formats.dayGroup(timeOf(it), now) }.distinct()
    order.forEachIndexed { idx, g ->
        val list = groups[g].orEmpty()
        item(key = "h_$g", span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header(g, list.size, idx == 0) }
        items(list.size, key = { list[it].key }, contentType = { "tile" }) { i -> tile(list[i]) }
    }
}

@Composable
private fun StatusesPage(vm: MainViewModel) {
    val st by vm.status.collectAsStateWithLifecycle()
    val list by vm.statuses.collectAsStateWithLifecycle()
    val savedKeys by vm.savedKeys.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val open by vm.viewerKey.collectAsStateWithLifecycle()
    val grid = rememberLazyGridState()
    val px = dpToPx(Dimens.tileRequest)
    val sp = LocalSpacing.current

    RefreshBox(onRefresh = { vm.refreshNow() }, modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(tileMin()), state = grid,
            contentPadding = PaddingValues(start = sp.l, end = sp.l, bottom = Dimens.gridBottom),
            horizontalArrangement = Arrangement.spacedBy(Dimens.gridGap), verticalArrangement = Arrangement.spacedBy(Dimens.gridGap),
            modifier = Modifier.fillMaxSize().testTag("status_grid"),
        ) {
            item(key = "filters", span = { GridItemSpan(maxLineSpan) }, contentType = "filters") { FilterRow(vm) }
            if (st.lost.isNotEmpty()) item(key = "lost", span = { GridItemSpan(maxLineSpan) }) { LostCard { vm.openSetup(false) } }
            when {
                st.load == LoadState.LOADING -> items(6, key = { "sk$it" }, contentType = { "sk" }) { Skeleton() }
                st.connected.isEmpty() && st.lost.isEmpty() && list.isEmpty() -> item(key = "setup", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(stringResource(R.string.not_setup_title), stringResource(R.string.not_setup_body)) {
                        GlossyButton(stringResource(R.string.connect), { vm.openSetup(false) }, modifier = Modifier.testTag("connect_btn"))
                    }
                }
                list.isEmpty() && filter != MediaFilter.ALL -> item(key = "fe", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(stringResource(R.string.filter_empty_title), stringResource(R.string.filter_empty_body), illustration = false)
                }
                list.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(stringResource(R.string.empty_title), stringResource(R.string.empty_body)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            GlossyButton(stringResource(R.string.open_whatsapp), vm::openWhatsApp, icon = Icons.AutoMirrored.Rounded.OpenInNew)
                            TextButton(onClick = { vm.refresh(userAsked = true) }, modifier = Modifier.padding(top = sp.xs)) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(Dimens.iconSmall)); Spacer(Modifier.width(sp.s)); Text(stringResource(R.string.refresh))
                            }
                        }
                    }
                }
                else -> groupedTiles(
                    list, { it.time },
                    header = { g, n, first -> GroupHeader(stringResource(groupLabel(g)), n, select = if (selection == null && first) ({ vm.startSelection() }) else null) },
                ) { m ->
                    val sel = selection
                    val state = when {
                        m.status != null && m.status.matchKey in savedKeys -> SaveState.SAVED
                        m.key in saving -> SaveState.SAVING
                        else -> SaveState.IDLE
                    }
                    MediaTile(
                        m, state, selecting = sel != null, selected = sel?.contains(m.key) == true,
                        durationOf = vm.repo::durationOf,
                        onClick = { if (sel != null) vm.toggleSelect(m.key) else { vm.openViewer(false, m.key); vm.maybeShowSelectHint() } },
                        onLongClick = { if (sel == null) vm.startSelection(m.key) else vm.toggleSelect(m.key) },
                        onSave = { vm.save(m) },
                        modifier = Modifier.animateItem().testTag("tile"),
                        sizePx = px,
                        current = vm.twoPane && open == m.key,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedPage(vm: MainViewModel, onSort: () -> Unit, onDates: () -> Unit) {
    val list by vm.saved.collectAsStateWithLifecycle()
    val all by vm.savedAll.collectAsStateWithLifecycle()
    val selection by vm.selection.collectAsStateWithLifecycle()
    val dk by vm.dateKind.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val open by vm.viewerKey.collectAsStateWithLifecycle()
    val grid = rememberLazyGridState()
    val px = dpToPx(Dimens.tileRequest)
    val sp = LocalSpacing.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(tileMin()), state = grid,
        contentPadding = PaddingValues(start = sp.l, end = sp.l, bottom = Dimens.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gridGap), verticalArrangement = Arrangement.spacedBy(Dimens.gridGap),
        modifier = Modifier.fillMaxSize().testTag("saved_grid"),
    ) {
        item(key = "filters", span = { GridItemSpan(maxLineSpan) }) { FilterRow(vm, savedTab = true) }
        if (dk != DateRangeKind.ANY) item(key = "dk", span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = sp.xs)) {
                Text(dateLabel(vm, dk), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.setDates(DateRangeKind.ANY) }) { Text(stringResource(R.string.clear_dates)) }
            }
        }
        when {
            all.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(stringResource(R.string.saved_empty_title), stringResource(R.string.saved_empty_body), icon = Icons.Rounded.Download)
            }
            list.isEmpty() && filter == MediaFilter.IN_GALLERY -> item(key = "ge", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(stringResource(R.string.gallery_empty_title), stringResource(R.string.gallery_empty_body), illustration = false)
            }
            list.isEmpty() -> item(key = "fe", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(stringResource(R.string.filter_empty_title), stringResource(R.string.filter_empty_body), illustration = false)
            }
            else -> groupedTiles(
                list, { it.saved?.savedAt ?: it.time },
                header = { g, n, first ->
                    GroupHeader(stringResource(groupLabel(g)), n, select = if (selection == null && first) ({ vm.startSelection() }) else null) {
                        if (first) {
                            RoundAction(Icons.Rounded.SwapVert, stringResource(R.string.sort), onSort)
                            RoundAction(Icons.Rounded.CalendarMonth, stringResource(R.string.dates), onDates, active = dk != DateRangeKind.ANY)
                        }
                    }
                },
            ) { m ->
                val sel = selection
                MediaTile(
                    m, null, selecting = sel != null, selected = sel?.contains(m.key) == true,
                    durationOf = vm.repo::durationOf,
                    onClick = { if (sel != null) vm.toggleSelect(m.key) else vm.openViewer(true, m.key) },
                    onLongClick = { if (sel == null) vm.startSelection(m.key) else vm.toggleSelect(m.key) },
                    onSave = {},
                    modifier = Modifier.animateItem().testTag("saved_tile"),
                    sizePx = px,
                    galleryVisible = m.saved?.visible,
                    onEye = { m.saved?.let { s -> vm.setVisible(listOf(s.id), !s.visible) } },
                    current = vm.twoPane && open == m.key,
                )
            }
        }
    }
}

@Composable
private fun dateLabel(vm: MainViewModel, dk: DateRangeKind): String = when (dk) {
    DateRangeKind.TODAY -> stringResource(R.string.dates_today)
    DateRangeKind.WEEK -> stringResource(R.string.dates_week)
    DateRangeKind.MONTH -> stringResource(R.string.dates_month)
    DateRangeKind.CUSTOM -> vm.customRangeValue?.let {
        val f = java.text.SimpleDateFormat("d MMM", java.util.Locale.ENGLISH)
        "${f.format(java.util.Date(it[0]))} – ${f.format(java.util.Date(it[1]))}"
    } ?: stringResource(R.string.dates_pick)
    DateRangeKind.ANY -> stringResource(R.string.dates_any)
}

@Composable
private fun RoundAction(icon: ImageVector, desc: String, onClick: () -> Unit, active: Boolean = false) {
    if (active) FilledIconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) { Icon(icon, desc, Modifier.size(Dimens.iconSmall)) }
    else IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) { Icon(icon, desc, Modifier.size(Dimens.icon)) }
}

/** "Today  [6]   Select" — bold group title, a count badge and the Select text button. */
@Composable
private fun GroupHeader(title: String, count: Int, select: (() -> Unit)?, trailing: @Composable () -> Unit = {}) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().padding(start = sp.xs, top = sp.m), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.width(sp.s))
        Box(
            Modifier.heightIn(min = Dimens.badge).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = sp.s),
            contentAlignment = Alignment.Center,
        ) { Text("$count", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer) }
        Spacer(Modifier.weight(1f))
        if (select != null) TextButton(onClick = select, modifier = Modifier.testTag("select_btn")) {
            Icon(Icons.Rounded.Checklist, null, Modifier.size(Dimens.iconSmall)); Spacer(Modifier.width(sp.xs + sp.xxs)); Text(stringResource(R.string.select))
        }
        trailing()
    }
}

@Composable
private fun Skeleton() {
    Box(Modifier.aspectRatio(0.8f).clip(TileShape).background(MaterialTheme.colorScheme.surfaceContainerHigh))
}

@Composable
private fun LostCard(onFix: () -> Unit) {
    val sp = LocalSpacing.current
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(vertical = sp.s)) {
        Row(Modifier.padding(sp.l + sp.xxs)) {
            Icon(Icons.Rounded.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(sp.m))
            Column {
                Text(stringResource(R.string.lost_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.height(sp.xs + sp.xxs))
                Text(stringResource(R.string.lost_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.height(sp.m))
                GlossyButton(stringResource(R.string.fix_now), onFix, large = false)
            }
        }
    }
}

/** Vibrant floating toolbar for the selected items (Save N / Share / Repost, or Show / Hide / Share / Delete). */
@Composable
private fun SelectionToolbar(fromSaved: Boolean, count: Int, onSave: () -> Unit, onShare: () -> Unit, onRepost: () -> Unit, onDelete: () -> Unit, onShow: () -> Unit, onHide: () -> Unit) {
    val colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()
    val enabled = count > 0
    val sp = LocalSpacing.current
    // Vibrant floating toolbar look (primaryContainer pill, level-3 shadow), drawn as a plain Surface so it never
    // runs the toolbar's own expand/collapse animation (that showed as a tall blob mid-animation in tests).
    Surface(
        shape = CircleShape, color = colors.toolbarContainerColor, contentColor = colors.toolbarContentColor,
        shadowElevation = sp.s - sp.xxs, modifier = Modifier.testTag("selection_toolbar"),
    ) { Row(Modifier.heightIn(min = Dimens.toolbarHeight).padding(horizontal = sp.s), verticalAlignment = Alignment.CenterVertically) {
        if (!fromSaved) {
            ToolbarPill(Icons.Rounded.Download, stringResource(R.string.save_n, count), enabled, onSave, Modifier.testTag("sel_save"))
            Spacer(Modifier.width(sp.xs))
            IconButton(onClick = onShare, enabled = enabled) { Icon(Icons.Rounded.Share, stringResource(R.string.share)) }
            IconButton(onClick = onRepost, enabled = enabled) { Icon(RepostIcon, stringResource(R.string.repost)) }
        } else {
            ToolbarPill(Icons.Rounded.Visibility, stringResource(R.string.show_in_gallery_short), enabled, onShow, Modifier.testTag("sel_show"))
            Spacer(Modifier.width(sp.xs))
            IconButton(onClick = onHide, enabled = enabled) { Icon(Icons.Rounded.VisibilityOff, stringResource(R.string.hide)) }
            IconButton(onClick = onShare, enabled = enabled) { Icon(Icons.Rounded.Share, stringResource(R.string.share)) }
            IconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.testTag("sel_delete")) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
        }
    }}
}

/** The labelled action inside the vibrant toolbar: a pill in the toolbar's content colour. */
@Composable
private fun ToolbarPill(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val sp = LocalSpacing.current
    Row(
        modifier.heightIn(min = Dimens.touchTarget).clip(CircleShape).background(if (enabled) cs.onPrimaryContainer else cs.onPrimaryContainer.copy(alpha = 0.38f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = sp.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = cs.primaryContainer, modifier = Modifier.size(Dimens.iconSmall))
        Spacer(Modifier.width(sp.s))
        Text(label, style = MaterialTheme.typography.labelLarge, color = cs.primaryContainer, maxLines = 1)
    }
}

@Composable
private fun <T> OptionSheet(title: String, options: List<Pair<String, T>>, selected: T, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    val sp = LocalSpacing.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = sp.xl, vertical = sp.s).semantics { heading() })
        options.forEach { (label, v) ->
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onPick(v) }.padding(horizontal = sp.l, vertical = sp.xs).heightIn(min = Dimens.touchTarget + sp.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = v == selected, onClick = null)
                Spacer(Modifier.width(sp.m))
                Text(label, style = MaterialTheme.typography.bodyLarge)
                if (v == selected) { Spacer(Modifier.weight(1f)); Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) }
            }
        }
        Spacer(Modifier.height(sp.xl))
    }
}

/** Smaller tiles when the screen is short (phone landscape), so several rows fit. */
val LocalShortWindow = androidx.compose.runtime.compositionLocalOf { false }

@Composable
private fun tileMin() = if (LocalShortWindow.current) Dimens.tileMinShort else Dimens.tileMin
