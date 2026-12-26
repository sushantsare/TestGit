package com.sushant.vidone.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.R
import com.sushant.vidone.data.*
import com.sushant.vidone.ui.*
import com.sushant.vidone.ui.components.*
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.Sym
import com.sushant.vidone.ui.theme.VpShapes
import kotlinx.coroutines.withTimeoutOrNull

/** "SanDisk USB · 21.4 GB free of 64 GB" on top of the folder list while a drive is plugged in. */
@Composable
fun UsbCard(d: UsbDrive, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    SegmentedListItem(
        onClick = onClick, shapes = ListItemDefaults.segmentedShapes(0, 1), colors = segSelectedColors(), modifier = modifier.testTag("usb_card"),
        leadingContent = {
            Box(Modifier.size(Dimens.folderThumb).clip(VpShapes.thumb).background(c.primary), contentAlignment = Alignment.Center) { Icon(Sym.Usb, null, tint = c.onPrimary) }
        },
        supportingContent = { Text(usbSize(d), maxLines = 1, overflow = TextOverflow.Ellipsis, color = c.onSecondaryContainer) },
        trailingContent = { Icon(Sym.ChevronRight, null, tint = c.onSecondaryContainer, modifier = Modifier.size(Dimens.iconSmall)) },
    ) { Text(d.name.ifBlank { stringResource(R.string.usb_drive) }, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun usbSize(d: UsbDrive): String =
    if (d.total > 0) stringResource(R.string.usb_free, Fmt.size(d.free), Fmt.size(d.total)) else stringResource(R.string.usb_drive)

/** One folder of a USB drive: its folders, then its videos. Same rows, sorting and list/grid as the library; read only. */
@UnstableApi
@Composable
fun UsbScreen(vm: MainVm, id: String, path: String) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val usb = vm.app.usb
    val s by vm.settings.collectAsStateWithLifecycle()
    val drives by usb.drives.collectAsStateWithLifecycle()
    val states by vm.states.collectAsStateWithLifecycle()
    val drive = drives.firstOrNull { it.id == id }
    var tries by remember { mutableIntStateOf(0) }
    var listing by remember { mutableStateOf<UsbStore.Listing?>(null) }
    var metas by remember { mutableStateOf(mapOf<String, UsbStore.Meta>()) }
    var inside by remember { mutableStateOf(mapOf<String, Inside>()) }
    var sortSheet by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Video?>(null) }
    LaunchedEffect(id, path, tries, drive != null) {
        val l = usb.list(id, path)
        // what each folder holds, before the list shows: folders with nothing to play are left out (at most 1.5 s)
        val counts = HashMap<String, Inside>()
        withTimeoutOrNull(COUNT_LIMIT_MS) {
            (l as? UsbStore.Listing.Ok)?.items?.filter { it.isDir }?.forEach { d ->
                (usb.list(id, d.path) as? UsbStore.Listing.Ok)?.items?.let { all -> val v = all.filter { !it.isDir && Scanner.isVideo(it.name) }; counts[d.path] = Inside(v.size, v.sumOf { it.size }, all.count { it.isDir }) }
            }
        }
        inside = counts
        listing = l
        val items = (l as? UsbStore.Listing.Ok)?.items ?: return@LaunchedEffect
        items.filter { !it.isDir && Scanner.isVideo(it.name) }.forEach { v -> metas = metas + (v.path to usb.meta(v)) }
    }
    val wrongPlace = stringResource(R.string.usb_wrong_place)
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val tree = r.data?.data
        if (tree != null && drive != null) {
            if (!usb.keepAccess(drive, tree)) vm.say(wrongPlace)
            tries++
        }
    }
    val title = if (path.isEmpty()) drive?.name.orEmpty().ifBlank { stringResource(R.string.usb_drive) } else path.substringAfterLast('/')
    InnerScaffold(title, subtitle = drive?.let { usbSize(it) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when (val l = listing) {
                null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.testTag("usb_loading")) }

                UsbStore.Listing.Removed -> EmptyState(Sym.Usb, stringResource(R.string.usb_gone_t), stringResource(R.string.usb_gone_b), Modifier.padding(top = sp.xl),
                    action = stringResource(R.string.back), onAction = { nav.popBackStack("home", inclusive = false) })

                UsbStore.Listing.NeedsAccess -> EmptyState(Sym.Usb, stringResource(R.string.usb_allow_t), stringResource(R.string.usb_allow_b), Modifier.padding(top = sp.xl),
                    action = stringResource(R.string.usb_allow), onAction = { drive?.let { d -> runCatching { allow.launch(usb.accessIntent(d)) } } })

                is UsbStore.Listing.Ok -> {
                    val d = drive ?: return@Column
                    val dirs = remember(l, inside) { l.items.filter { it.isDir && inside[it.path]?.empty != true }.sortedWith(NaturalOrder.by { it.name }) }
                    val videos = remember(l, metas, states, s) {
                        val st = states.associateBy { it.key }
                        sortVideos(l.items.filter { !it.isDir && Scanner.isVideo(it.name) }.map { e -> e.toVideo(d, metas[e.path] ?: usb.knownMeta(e), st[UsbKey.of(d.id, e.path)]) }, s.sortOf(UsbKey.of(id, path)))
                    }
                    if (dirs.isEmpty() && videos.isEmpty()) {
                        EmptyState(Sym.VideoLibrary, stringResource(R.string.no_videos_here_t), stringResource(R.string.no_videos_here_b), Modifier.padding(top = sp.xl))
                        return@Column
                    }
                    val count = listOfNotNull(if (dirs.isNotEmpty()) pluralStringResourceSafe(R.plurals.folders_count, dirs.size) else null,
                        if (videos.isNotEmpty()) pluralStringResourceSafe(R.plurals.videos_count, videos.size) else null).joinToString(" · ")
                    CountRow(count, s.folderGrid, onSort = { sortSheet = true }) { vm.updateSettings { it.copy(folderGrid = !it.folderGrid) } }
                    val play: (Video) -> Unit = { v -> vm.play(ctx, videos, videos.indexOf(v).coerceAtLeast(0)) }
                    val open: (UsbEntry) -> Unit = { e -> nav.navigate("usb/${enc(id)}?path=${enc(e.path)}") }
                    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                    TopOnNewSort(s.sortOf(UsbKey.of(id, path))) { listState.scrollToItem(0); gridState.scrollToItem(0) }
                    if (s.folderGrid) {
                        LazyVerticalGrid(GridCells.Adaptive(Dimens.illustrationFirst - sp.s), Modifier.fillMaxSize(), gridState, contentPadding = PaddingValues(start = sp.l, end = sp.l, bottom = sp.xl),
                            horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
                            item(span = { GridItemSpan(maxLineSpan) }) { DirGroup(dirs, inside, open) }
                            items(videos, key = { it.key }) { v -> VideoCell(v, { play(v) }, { menuFor = v }) }
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(bottom = sp.xl)) {
                            if (dirs.isNotEmpty()) item { Box(Modifier.padding(horizontal = sp.l).padding(bottom = sp.m)) { DirGroup(dirs, inside, open) } }
                            itemsGrouped(videos, onPlay = play, onMenu = { menuFor = it })
                        }
                    }
                    menuFor?.let { VideoMenu(vm, it, videos, readOnly = true) { menuFor = null } }
                }
            }
        }
    }
    if (sortSheet) {
        val key = UsbKey.of(id, path)
        SortSheet(s.sortOf(key), onPick = { p -> vm.updateSettings { it.withFolderSort(key, p) } }, onDismiss = { sortSheet = false }, folder = title)
    }
}

private const val COUNT_LIMIT_MS = 1_500L

private data class Inside(val videos: Int, val size: Long, val folders: Int) { val empty get() = videos == 0 && folders == 0 }

@Composable
private fun DirGroup(dirs: List<UsbEntry>, inside: Map<String, Inside>, onOpen: (UsbEntry) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        dirs.forEachIndexed { i, d ->
            SegmentedListItem(
                onClick = { onOpen(d) }, shapes = ListItemDefaults.segmentedShapes(i, dirs.size), colors = segColors(), modifier = Modifier.testTag("usbdir:${d.name}"),
                leadingContent = {
                    Box(Modifier.size(Dimens.folderThumb).clip(VpShapes.thumb).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Sym.Folder, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                },
                supportingContent = inside[d.path]?.let { x ->
                    {
                        Text(listOfNotNull(if (x.folders > 0) pluralStringResourceSafe(R.plurals.folders_count, x.folders) else null,
                            if (x.videos > 0) pluralStringResourceSafe(R.plurals.videos_count, x.videos) + " · " + Fmt.size(x.size) else null).joinToString(" · "), maxLines = 1)
                    }
                },
            ) { Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}
