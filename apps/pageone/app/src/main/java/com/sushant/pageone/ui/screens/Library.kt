@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.screens

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.sushant.pageone.ui.theme.Ic

import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import com.sushant.pageone.data.*
import com.sushant.pageone.ui.MainVm
import com.sushant.pageone.ui.Routes
import com.sushant.pageone.ui.components.*
import com.sushant.pageone.ui.goTab
import com.sushant.pageone.ui.theme.Sizes
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private fun countText(n: Int) = if (n == 1) "1 PDF" else "$n PDFs"

fun openAllFilesSettings(context: android.content.Context) {
    val i = Intent(AndroidSettings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName))
    runCatching { context.startActivity(i) }.onFailure { context.startActivity(Intent(AndroidSettings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
}

// ======================= HOME =======================

@Composable
fun HomeScreen(vm: MainVm, nav: NavHostController) {
    val wide = LocalConfigurationWidth() >= WIDE_DP
    if (wide) {
        var selected by rememberSaveable { mutableStateOf<String?>(null) }
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).sideInsets()) {
            SideRail(Tab.HOME, { nav.goTab(it) }) {
                Box { ToolsFab(vm, nav, compact = true) }
            }
            Box(Modifier.width(440.dp).fillMaxHeight()) { HomeList(vm, nav, onFolder = { selected = it }, selectedFolder = selected, showFab = false, showNav = false) }
            Surface(Modifier.weight(1f).fillMaxHeight().statusBarsPadding().padding(16.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                val folder = selected ?: vm.lib.pdfs.collectAsState().value.groupBy { it.folder }.keys.minOrNull()
                if (folder != null) FolderContent(vm, nav, folder, embedded = true)
                else EmptyState(EmptyType.CLEARED, "Pick a folder", "Its PDFs show up here.", Modifier.padding(top = 120.dp), icon = Ic.Folder, kind = ExpressiveKind.CLOVER)
            }
        }
    } else {
        Box(Modifier.fillMaxSize()) { HomeList(vm, nav, onFolder = { nav.navigate(Routes.folder(it)) }, selectedFolder = null, showFab = true, showNav = true) }
    }
}

/** Screens wider than this (tablets, phones turned sideways) get the side rail instead of the bottom bar. */
const val WIDE_DP = 840

/** Insets on the left/right edge when the phone is sideways: the camera cut-out and side navigation buttons. */
@Composable
fun Modifier.sideInsets() = windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal))

/**
 * Frame shared by Home, Recent and Starred so the navigation never moves when you switch tabs:
 * a side rail (with the tools button) on wide screens, the bottom bar otherwise.
 */
@Composable
private fun TabFrame(vm: MainVm, nav: NavHostController, tab: Tab, content: @Composable ColumnScope.() -> Unit) {
    if (LocalConfigurationWidth() >= WIDE_DP) {
        Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).sideInsets()) {
            SideRail(tab, { nav.goTab(it) }) { Box { ToolsFab(vm, nav, compact = true) } }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                // lists keep a comfortable reading width instead of stretching edge to edge
                Column(Modifier.widthIn(max = 720.dp).fillMaxSize(), content = content)
            }
        }
    } else Column(Modifier.fillMaxSize()) {
        content()
        BottomNav(tab) { nav.goTab(it) }
    }
}

@Composable
fun LocalConfigurationWidth(): Int = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp

@Composable
private fun HomeList(vm: MainVm, nav: NavHostController, onFolder: (String) -> Unit, selectedFolder: String?, showFab: Boolean, showNav: Boolean) {
    val context = LocalContext.current
    val s by vm.settings.collectAsState()
    val pdfs by vm.lib.pdfs.collectAsState()
    val recents by vm.lib.recents.collectAsState()
    val positions by vm.lib.positions.collectAsState()
    val scan by vm.lib.scan.collectAsState()
    val access by vm.access.collectAsState()
    val thumbs by vm.lib.thumbVersion.collectAsState()
    val folders = remember(pdfs, s.folderSort, s.folderSortAsc) { vm.lib.folders(pdfs, s.folderSort, s.folderSortAsc) }
    val total = remember(pdfs) { pdfs.sumOf { it.size } }
    val last = recents.firstOrNull()
    val lastPage = last?.let { positions[it.fingerprint]?.page } ?: 0
    // Continue reading: hidden by its ×, by the Settings switch, or once that PDF has been read to the end
    val finished = last != null && last.pages > 0 && lastPage + 1 >= last.pages
    val showContinue = s.showContinue && last != null && last.openedAt > s.continueHiddenAt && !finished

    val bar = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var searching by rememberSaveable { mutableStateOf(false) }
    val searchAnchor = remember { SearchAnchor() }
    // each time the Continue card is hidden it gets a new identity, so Undo brings back a fresh (not swiped-off) card
    var continueEpoch by rememberSaveable { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f)) {
                LargeBar(
                    "PageOne",
                    when {
                        !access -> "Allow access to find your PDFs"
                        scan.running && pdfs.isEmpty() -> "Finding your PDFs…"
                        else -> "${countText(pdfs.size)} · ${Format.size(total)}"
                    },
                    bar,
                ) {
                    // Search | Settings: one connected group, always in the bar; search opens right there
                    ActionGroup(listOf(
                        GroupAction(Ic.Search, "Search", "bar_search", modifier = Modifier.searchAnchor(searchAnchor)) { searching = true },
                        GroupAction(Ic.Settings, "Settings", "open_settings") { nav.navigate(Routes.SETTINGS) },
                    ))
                }
                RefreshBox(vm, Modifier.weight(1f)) {
                    LazyColumn(Modifier.fillMaxSize().nestedScroll(bar.nestedScrollConnection).testTag("home_list"), contentPadding = PaddingValues(bottom = 120.dp)) {
                        if (showContinue && last != null) item(key = "continue_$continueEpoch") {
                            ContinueStrip(vm, last, lastPage, thumbs, Modifier.animateItem(),
                                onResume = { vm.viewModelScopeLaunch { nav.navigate(MainVm.readerRoute(vm.lib.resolve(last.fingerprint, last.name, last.uri, last.path))) } },
                                onHide = {
                                    continueEpoch++
                                    val before = s.continueHiddenAt
                                    vm.update { it.copy(continueHiddenAt = System.currentTimeMillis()) }
                                    vm.message("Removed from Continue reading", "Undo") { vm.update { it.copy(continueHiddenAt = before) } }
                                })
                        }
                        if (!access) item { AccessCard(onAllow = { openAllFilesSettings(context) }, onOpen = { }, vm = vm, nav = nav) }
                        else if (scan.running && pdfs.isEmpty()) {
                            item { ScanningCard(scan.found) }
                            items(4) { i -> Box(Modifier.padding(horizontal = 12.dp, vertical = 1.5.dp)) { SkeletonRow(i, 4) } }
                        } else if (pdfs.isEmpty() && scan.done) item {
                            EmptyState(EmptyType.FIRST_TIME, "No PDFs found", "PDFs you download or receive on WhatsApp and Telegram show up here.",
                                Modifier.padding(top = 32.dp), icon = Ic.PictureAsPdf, kind = ExpressiveKind.COOKIE)
                        } else {
                            item(key = "folders_header") {
                                SectionHeader("Folders", Modifier.animateItem()) {
                                    ConnectedButtons(
                                        listOf("Name", "Date", "Size"), s.folderSort.ordinal, { i -> vm.update { it.copy(folderSort = SortKey.entries[i]) } },
                                        trailingIcon = if (s.folderSortAsc) Ic.ArrowUpward else Ic.ArrowDownward,
                                        onTrailing = { vm.update { it.copy(folderSortAsc = !it.folderSortAsc) } }, tagPrefix = "folder_sort",
                                    )
                                }
                            }
                            itemsIndexed(folders, key = { _, f -> f.path }) { i, f ->
                                Box(Modifier.animateItem().padding(horizontal = 12.dp, vertical = 1.5.dp)) {
                                    FolderRow(i, folders.size, f.name, "${countText(f.count)} · ${Format.size(f.size)}", { onFolder(f.path) }, selected = f.path == selectedFolder)
                                }
                            }
                        }
                    }
                }
            }
            if (showNav) BottomNav(Tab.HOME) { nav.goTab(it) }
        }
        if (showFab) ToolsFab(vm, nav, compact = false)
        // the search button grows into the full search view (container transform) and shrinks back into it
        SearchReveal(searching, searchAnchor, onClose = { searching = false }, Modifier.fillMaxSize()) {
            SearchScreen(vm, nav, onClose = { searching = false }, handleBack = false)
        }
    }
}

/**
 * Pull down to refresh (G3.7): contained loading indicator that grows as you pull, a haptic tick at the release
 * point, stays at least a moment so it never flickers, and stays silent when nothing new turns up.
 */
@Composable
fun RefreshBox(vm: MainVm, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val state = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(state) {
        var armed = false
        snapshotFlow { state.distanceFraction >= 1f }.collect { past ->
            if (past && !armed && !refreshing) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.GestureThresholdActivate)
            armed = past
        }
    }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshing = true
            scope.launch {
                val started = System.currentTimeMillis()
                vm.lib.scanAndWait()
                val left = com.sushant.pageone.ui.theme.AppMotion.REFRESH_MIN_MS - (System.currentTimeMillis() - started)
                if (left > 0) kotlinx.coroutines.delay(left)
                refreshing = false
            }
        },
        state = state, modifier = modifier.testTag("refresh"),
        indicator = {
            androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.LoadingIndicator(
                state = state, isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).then(if (state.distanceFraction > 0.02f) Modifier.testTag("refresh_pulling") else Modifier))
        },
        content = content,
    )
}

/** For other packages: run [block] in the app view model's scope. */
object Launch { fun MainVm.launchIn(block: suspend () -> Unit) = viewModelScopeLaunch(block) }

internal fun MainVm.viewModelScopeLaunch(block: suspend () -> Unit) {
    a.appScope.launch(kotlinx.coroutines.Dispatchers.Main) { block() }
}

/** Continue reading (option B, compact strip). Only the round Resume button opens the PDF; × hides the strip. */
@Composable
private fun ContinueStrip(vm: MainVm, r: RecentEntity, page: Int, thumbs: Int, modifier: Modifier = Modifier, onResume: () -> Unit, onHide: () -> Unit) {
    val key = r.path ?: r.uri
    LaunchedEffect(key) { vm.lib.ensureThumb(DocRef(r.uri, r.path, r.name)) }
    val s by vm.settings.collectAsState()
    // one-time hint, the first time the card ever appears: a small sideways nudge
    val nudge = remember { androidx.compose.animation.core.Animatable(0f) }
    val reduced = com.sushant.pageone.ui.theme.rememberReducedMotion()
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val nudgePx = with(LocalDensity.current) { 28.dp.toPx() }
    LaunchedEffect(s.continueHintShown) {
        if (!s.continueHintShown) {
            if (!reduced) { kotlinx.coroutines.delay(700); nudge.animateTo(-nudgePx, spring); nudge.animateTo(0f, spring) }
            vm.update { it.copy(continueHintShown = true) }
        }
    }
    SwipeAway(onSwiped = onHide, shape = MaterialTheme.shapes.extraLarge, icon = Ic.VisibilityOff, label = "Remove from Continue reading",
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("continue_swipe")) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = nudge.value }.testTag("continue_card")
                .semantics { customActions = listOf(androidx.compose.ui.semantics.CustomAccessibilityAction("Remove from Continue reading") { onHide(); true }) }) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                PdfThumb(vm.lib.thumbFile(key), thumbs, width = 56.dp, height = 74.dp)
                Column(Modifier.weight(1f).padding(start = 14.dp, end = 12.dp)) {
                    Text(r.name.removeSuffix(".pdf"), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (r.pages > 0) {
                        Text("Page ${page + 1} of ${r.pages}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                        ProgressLine((page + 1f) / r.pages)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    androidx.compose.material3.FilledIconButton(onClick = onResume, shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
                        modifier = Modifier.size(64.dp).testTag("resume")) { Icon(Ic.PlayArrowFilled, "Resume", Modifier.size(32.dp)) }
                    Text("Resume", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun AccessCard(onAllow: () -> Unit, onOpen: () -> Unit, vm: MainVm, nav: NavHostController) {
    val ctx = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = Library.displayName(ctx.contentResolver, uri) ?: "Document.pdf"
            nav.navigate(MainVm.readerRoute(DocRef(uri.toString(), null, name)))
        }
    }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("access_card")) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ShapedIcon(Ic.FolderOpen, ExpressiveKind.COOKIE, 88.dp, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, iconSize = 40.dp)
            Spacer(Modifier.height(18.dp))
            Text("Find every PDF on your phone", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            Text("PageOne needs “All files access” to list your folders. Your files never leave this phone.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(22.dp))
            Button(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onAllow, modifier = Modifier.testTag("allow_access")) { Text("Allow access") }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { pick.launch(arrayOf("application/pdf")) }, modifier = Modifier.testTag("open_a_file")) {
                Icon(Ic.Description, null); Spacer(Modifier.width(8.dp)); Text("Open a file")
            }
        }
    }
}

@Composable
private fun ScanningCard(found: Int) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("scanning")) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ExpressiveSpinner()
            Spacer(Modifier.height(12.dp))
            Text("Scanning your phone", style = MaterialTheme.typography.titleMedium)
            Text(if (found > 0) "$found PDFs found so far" else "Looking in every folder…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSpinner(modifier: Modifier = Modifier) { LoadingIndicator(modifier.size(56.dp)) }

// ======================= + TOOLS MENU =======================

@Composable
fun BoxScope.ToolsFab(vm: MainVm, nav: NavHostController, compact: Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    BackHandler(open) { open = false }
    val scan = rememberScanToPdf(vm, nav)
    fun go(route: String) { if (route == Routes.SCAN) scan() else nav.navigate(route) }
    val items = listOf(
        Triple(Ic.DocumentScanner, "Scan to PDF", Routes.SCAN),
        Triple(Ic.MergeType, "Merge PDFs & images", Routes.merge()),
        Triple(Ic.ContentCut, "Split or extract pages", Routes.split()),
        Triple(Ic.Compress, "Compress PDF", Routes.compress()),
    )
    if (compact) {
        // rail: the FAB opens a menu next to it
        Box {
            androidx.compose.material3.FloatingActionButton(onClick = { open = true }, modifier = Modifier.testTag("tools_fab")) { Icon(Ic.Add, "Page tools") }
            com.sushant.pageone.ui.components.ExpressiveMenu(open, { open = false }) { com.sushant.pageone.ui.components.MenuGroup(first = true, last = true) {
                items.forEachIndexed { i, (icon, label, route) ->
                    DropdownMenuItem({ Text(label) }, { open = false; go(route) }, leadingIcon = { Icon(icon, null) }, modifier = Modifier.testTag("tool_$i"))
                }
            } }
        }
        return
    }
    AnimatedVisibility(open, enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()), exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        modifier = Modifier.matchParentSize()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .clickable(remember { MutableInteractionSource() }, null) { open = false })
    }
    // G2.6 FAB menu: the + morphs into a close button and the tools spring out one by one
    androidx.compose.material3.FloatingActionButtonMenu(
        expanded = open,
        button = {
            androidx.compose.material3.ToggleFloatingActionButton(
                checked = open, onCheckedChange = { open = it },
                containerSize = androidx.compose.material3.ToggleFloatingActionButtonDefaults.containerSizeMedium(),
                containerCornerRadius = androidx.compose.material3.ToggleFloatingActionButtonDefaults.containerCornerRadiusMedium(),
                modifier = Modifier.testTag("tools_fab"),
            ) {
                Icon(Ic.Add, if (open) "Close tools" else "Page tools", Modifier.rotate(checkedProgress * 135f).size(28.dp))
            }
        },
        modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 64.dp),
    ) {
        items.forEachIndexed { i, (icon, label, route) ->
            FloatingActionButtonMenuItem(
                onClick = { open = false; go(route) }, text = { Text(label) }, icon = { Icon(icon, null) },
                modifier = Modifier.testTag("tool_$i"),
            )
        }
    }
}

// ======================= FOLDER =======================

@Composable
fun FolderScreen(vm: MainVm, nav: NavHostController, path: String) {
    FolderContent(vm, nav, path, embedded = false)
}

@Composable
fun PdfRow(
    vm: MainVm, p: PdfEntity, index: Int, count: Int, s: Settings, thumbs: Int,
    selected: Boolean = false, selecting: Boolean = false, onClick: () -> Unit, onLong: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null, nameOverride: AnnotatedString? = null, metaPrefix: String? = null,
) {
    val positions by vm.lib.positions.collectAsState()
    val stars by vm.lib.stars.collectAsState()
    val meta = listOfNotNull(
        metaPrefix,
        if (s.rowPages && p.pages > 0) (if (p.pages == 1) "1 page" else "${p.pages} pages") else if (s.rowPages && p.pages < 0) "Protected" else null,
        if (s.rowSizeDate) Format.size(p.size) else null,
        if (s.rowSizeDate) Format.shortDate(p.modified) else null,
    ).joinToString(" · ")
    val prog = if (s.rowProgress && p.fingerprint.isNotEmpty() && p.pages > 0) positions[p.fingerprint]?.let { (it.page + 1f) / p.pages } else null
    val starred = p.fingerprint.isNotEmpty() && stars.any { it.fingerprint == p.fingerprint }
    // a PDF found by the latest refresh is tinted for a few seconds once it's on screen, then looks like the rest
    val newOnes by vm.lib.newPaths.collectAsState()
    val isNew = p.path in newOnes
    var tintOn by remember(p.path) { mutableStateOf(isNew) }
    LaunchedEffect(isNew) { if (isNew) { tintOn = true; kotlinx.coroutines.delay(com.sushant.pageone.ui.theme.AppMotion.NEW_TINT_MS); tintOn = false; vm.lib.seenNew(p.path) } }
    val normal = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val bg by androidx.compose.animation.animateColorAsState(if (tintOn) MaterialTheme.colorScheme.primaryContainer else normal,
        com.sushant.pageone.ui.theme.AppMotion.tintFade(), label = "newTint")
    GroupedRow(index, count, onClick, Modifier.testTag(if (tintOn) "pdf_row_new" else "pdf_row"), onLongClick = onLong, selected = selected, minHeight = Sizes.pdfRowMin, container = bg) {
        if (s.rowThumb) PdfThumb(vm.lib.thumbFile(p.path), thumbs)
        Column(Modifier.weight(1f)) {
            if (nameOverride != null) Text(nameOverride, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (prog != null) ProgressLine(prog, Modifier.padding(top = 6.dp))
        }
        when {
            selecting -> Icon(if (selected) Ic.CheckCircle else Ic.RadioButtonUnchecked, null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            trailing != null -> trailing()
            else -> IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { vm.toggleStarPath(p) }, modifier = Modifier.testTag("star_toggle")) {
                Icon(if (starred) Ic.StarFilled else Ic.StarOutlined, if (starred) "Remove star" else "Star",
                    tint = if (starred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun FolderContent(vm: MainVm, nav: NavHostController, path: String, embedded: Boolean) {
    val context = LocalContext.current
    val s by vm.settings.collectAsState()
    val all by vm.lib.pdfs.collectAsState()
    val thumbs by vm.lib.thumbVersion.collectAsState()
    val items = remember(all, path, s.pdfSort, s.pdfSortAsc) { vm.lib.sortPdfs(all.filter { it.folder == path }, s.pdfSort, s.pdfSortAsc) }
    var selected by remember(path) { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }
    var batchWm by remember { mutableStateOf<List<String>?>(null) }
    batchWm?.let { paths -> com.sushant.pageone.ui.tools.BatchWatermarkSheet(vm, paths) { batchWm = null; selected = emptySet() } }
    val scope = rememberCoroutineScope()

    val bar = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var searching by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val searchAnchor = remember { SearchAnchor() }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).then(if (embedded) Modifier else Modifier.statusBarsPadding())
                .padding(horizontal = 4.dp, vertical = 8.dp).testTag("selection_bar"), verticalAlignment = Alignment.CenterVertically) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { selected = emptySet() }) { Icon(Ic.Close, "Cancel selection") }
                Text("${selected.size} selected", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { shareMany(context, selected.toList()) }) { Icon(Ic.Share, "Share") }
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = {
                    items.filter { it.path in selected }.forEach { vm.toggleStarPath(it) }; selected = emptySet()
                }) { Icon(Ic.StarOutlined, "Star") }
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { batchWm = selected.toList() }, modifier = Modifier.testTag("watermark_selected")) { Icon(Ic.BrandingWatermark, "Watermark") }
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { confirmDelete = true }, modifier = Modifier.testTag("delete_selected")) { Icon(Ic.Delete, "Delete") }
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { selected = items.map { it.path }.toSet() }) { Icon(Ic.SelectAll, "Select all") }
            }
        } else if (embedded) {
            SmallTopBar(Format.folderName(path), "${countText(items.size)} · ${Format.size(items.sumOf { it.size })}", onBack = null, modifier = Modifier.padding(top = 0.dp))
        } else {
            LargeBar(Format.folderName(path), "${countText(items.size)} · ${Format.size(items.sumOf { it.size })}", bar, onBack = { nav.popBackStack() }) {
                ActionGroup(listOf(
                    GroupAction(Ic.Search, "Search in this folder", "bar_search", modifier = Modifier.searchAnchor(searchAnchor)) { searching = true },
                    GroupAction(Ic.MoreVert, "More options", "folder_menu", anchored = {
                        com.sushant.pageone.ui.components.ExpressiveMenu(menu, { menu = false }) { com.sushant.pageone.ui.components.MenuGroup(first = true, last = true) {
                            DropdownMenuItem({ Text("Select all") }, { menu = false; selected = items.map { it.path }.toSet() },
                                leadingIcon = { Icon(Ic.SelectAll, null) }, enabled = items.isNotEmpty(), modifier = Modifier.testTag("folder_select_all"))
                            DropdownMenuItem({ Text("Refresh") }, { menu = false; vm.lib.scan(force = true) },
                                leadingIcon = { Icon(Ic.Refresh, null) }, modifier = Modifier.testTag("folder_refresh"))
                        } }
                    }) { menu = true },
                ))
            }
        }
        RefreshBox(vm, Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize().nestedScroll(bar.nestedScrollConnection).testTag("folder_list"), contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                SectionHeader("PDFs") {
                    ConnectedButtons(listOf("Name", "Date", "Size"), s.pdfSort.ordinal, { i -> vm.update { it.copy(pdfSort = SortKey.entries[i]) } },
                        trailingIcon = if (s.pdfSortAsc) Ic.ArrowUpward else Ic.ArrowDownward,
                        onTrailing = { vm.update { it.copy(pdfSortAsc = !it.pdfSortAsc) } }, tagPrefix = "pdf_sort")
                }
            }
            if (items.isEmpty()) item {
                EmptyState(EmptyType.CLEARED, "No PDFs here", "This folder has no PDFs any more.", Modifier.padding(top = 60.dp), icon = Ic.FolderOff, kind = ExpressiveKind.CLOVER)
            }
            itemsIndexed(items, key = { _, p -> p.path }) { i, p ->
                Box(Modifier.padding(horizontal = 12.dp, vertical = 1.5.dp)) {
                    PdfRow(vm, p, i, items.size, s, thumbs, selected = p.path in selected, selecting = selecting,
                        onClick = { if (selecting) selected = if (p.path in selected) selected - p.path else selected + p.path else nav.navigate(MainVm.readerRoute(vm.refOf(p))) },
                        onLong = { selected = selected + p.path })
                }
            }
        }
        }
    }
    if (!embedded) {
        SearchReveal(searching, searchAnchor, onClose = { searching = false }, Modifier.fillMaxSize()) {
            SearchScreen(vm, nav, onClose = { searching = false }, folder = path, handleBack = false)
        }
    }
    }
    // 2.0.2: deleting moves PDFs to PageOne's trash, so it needs no "can't be undone" question — the snackbar has Undo
    if (confirmDelete) LaunchedEffect(Unit) {
        val paths = selected.toList(); confirmDelete = false; selected = emptySet()
        trashFiles(vm, paths)
    }
}

fun shareMany(context: android.content.Context, paths: List<String>) {
    val uris = ArrayList(paths.map { FileProvider.getUriForFile(context, context.packageName + ".files", File(it)) })
    val i = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).setType("application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (uris.size == 1) i.putExtra(Intent.EXTRA_STREAM, uris[0]) else i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    context.startActivity(Intent.createChooser(i, null))
}

/** Move PDFs to PageOne's trash (kept 30 days) and offer Undo. */
suspend fun trashFiles(vm: MainVm, paths: List<String>, done: String? = null) {
    val items = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.sushant.pageone.data.Trash.move(vm.a, paths) }
    items.forEach { vm.lib.removeOne(it.original) }
    val n = items.size
    val msg = done ?: if (n == paths.size) "Deleted ${countText(n)}" else "Deleted $n of ${paths.size}. Some files couldn't be removed"
    if (n == 0) { vm.message("Couldn’t delete ${if (paths.size == 1) "this file" else "these files"}"); return }
    vm.message(msg, "Undo") {
        vm.a.appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.sushant.pageone.data.Trash.restore(vm.a, items); items.forEach { vm.lib.addOne(it.original) }
        }
    }
}

// ======================= SEARCH =======================

@Composable
fun SearchScreen(vm: MainVm, nav: NavHostController, onClose: () -> Unit = { nav.popBackStack() }, folder: String? = null, handleBack: Boolean = true) {
    if (handleBack) BackHandler { onClose() }
    val recent by vm.lib.searchHistory.collectAsState()
    val scope = rememberCoroutineScope()
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val s by vm.settings.collectAsState()
    val all by vm.lib.pdfs.collectAsState()
    val stars by vm.lib.stars.collectAsState()
    val thumbs by vm.lib.thumbVersion.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val weekAgo = remember { System.currentTimeMillis() - 7 * 86_400_000L }
    val results = remember(q, filter, all, stars, folder) {
        val starFps = stars.map { it.fingerprint }.toSet()
        all.asSequence()
            .filter { folder == null || filter != 0 || it.folder == folder }
            .filter { q.isBlank() || it.name.contains(q.trim(), ignoreCase = true) }
            .filter { when (filter) { 1 -> it.fingerprint in starFps; 2 -> it.modified >= weekAgo; else -> true } }
            .sortedByDescending { it.modified }.take(300).toList()
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // slightly lifted search field (level 3)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth().height(56.dp)) {
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onClose, modifier = Modifier.testTag("search_back")) { Icon(Ic.ArrowBack, "Back") }
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) Text(if (folder != null) "Search in ${Format.folderName(folder)}" else "Search your PDFs", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BasicTextField(q, { q = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); scope.launch { vm.lib.addSearch(q) } }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("search_field"))
            }
            if (q.isNotEmpty()) IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { q = "" }, modifier = Modifier.testTag("search_clear")) { Icon(Ic.Close, "Clear") }
        }
        }
        // filters: one connected button group — selecting changes colour only, never width
        ConnectedButtons(listOf(if (folder != null) "This folder" else "All", "Starred", "This week"), filter, { filter = it },
            Modifier.padding(horizontal = 16.dp).fillMaxWidth(), height = 40.dp, fill = true, tagPrefix = "search_filter")
        Spacer(Modifier.height(10.dp))
        if (q.isBlank() && recent.isNotEmpty()) {
            // recent searches (grouped list) while the box is empty
            Text("Recent searches", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 24.dp, top = 6.dp, bottom = 8.dp))
            val shown = recent.take(5)
            Column(Modifier.padding(horizontal = 12.dp).testTag("search_recent")) {
                shown.forEachIndexed { i, h ->
                    Surface(onClick = { q = h; scope.launch { vm.lib.addSearch(h) } }, shape = com.sushant.pageone.ui.theme.GroupShapes.of(i, shown.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp).testTag("search_recent_$i")) {
                        Row(Modifier.heightIn(min = 56.dp).padding(start = 18.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Ic.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("search_recent_icon_$i"))
                            Text(h, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 16.dp).testTag("search_recent_text_$i"))
                            IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { scope.launch { vm.lib.removeSearch(h) } },
                                modifier = Modifier.testTag("search_recent_remove_$i")) { Icon(Ic.Close, "Remove $h", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        } else if (q.isBlank() && results.isEmpty()) {
            EmptyState(EmptyType.NO_RESULTS, "Nothing here yet", if (filter != 0) "Try All." else "PDFs on your phone show up here.", Modifier.padding(top = 80.dp),
                actionLabel = if (filter != 0) "Clear filters" else null, onAction = if (filter != 0) ({ filter = 0 }) else null)
        } else {
            // words typed: file names first, then the pages inside your PDFs that contain them
            val progress by vm.a.indexer.progress.collectAsState()
            var inside by remember { mutableStateOf<List<com.sushant.pageone.data.DocHits>>(emptyList()) }
            var insideFor by remember { mutableStateOf("") }
            LaunchedEffect(q, progress.done) {
                if (q.isBlank()) { inside = emptyList(); insideFor = ""; return@LaunchedEffect }
                kotlinx.coroutines.delay(250)
                inside = vm.a.indexer.search(q, vm.lib); insideFor = q
            }
            val starFps = remember(stars) { stars.map { it.fingerprint }.toSet() }
            val byFp = remember(all) { all.filter { it.fingerprint.isNotEmpty() }.associateBy { it.fingerprint } }
            val shownInside = remember(inside, filter, folder, starFps, byFp) {
                inside.filter { h ->
                    val p = byFp[h.fingerprint]
                    (folder == null || filter != 0 || p?.folder == folder) && when (filter) {
                        1 -> h.fingerprint in starFps
                        2 -> (p?.modified ?: 0L) >= weekAgo
                        else -> true
                    }
                }
            }
            val pageCount = shownInside.sumOf { it.pages.size }
            LazyColumn(Modifier.weight(1f).testTag("search_results"), contentPadding = PaddingValues(bottom = 32.dp)) {
                if (progress.running && q.isNotBlank()) item(key = "indexing") { IndexingCard(progress.done, progress.total) }
                if (q.isNotBlank()) item(key = "h_names") { SearchHeader("File names") }
                if (results.isEmpty()) {
                    if (q.isNotBlank()) item(key = "no_names") {
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth().testTag("no_name_match")) {
                            Text("No PDF named “${q.trim()}”", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp))
                        }
                    }
                } else itemsIndexed(results.take(if (shownInside.isEmpty()) 300 else 20), key = { _, p -> p.path }) { i, p ->
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 1.5.dp)) {
                        PdfRow(vm, p, i, minOf(results.size, if (shownInside.isEmpty()) 300 else 20), s.copy(rowSizeDate = false), thumbs, onClick = { if (q.isNotBlank()) scope.launch { vm.lib.addSearch(q) }; nav.navigate(MainVm.readerRoute(vm.refOf(p))) },
                            nameOverride = highlight(p.name, q.trim()), metaPrefix = Format.folderName(p.folder))
                    }
                }
                if (q.isNotBlank() && (shownInside.isNotEmpty() || insideFor == q)) {
                    item(key = "h_inside") {
                        SearchHeader(if (shownInside.isEmpty()) (if (progress.running) "Inside your PDFs · so far, none" else "Inside your PDFs · no pages with these words")
                            else "Inside your PDFs · ${shownInside.size} PDF${if (shownInside.size == 1) "" else "s"}, $pageCount page${if (pageCount == 1) "" else "s"}")
                    }
                    itemsIndexed(shownInside, key = { _, h -> "in_" + h.fingerprint }) { i, h ->
                        InsideCard(vm, h, i, shownInside.size, byFp[h.fingerprint]?.path, thumbs) { page ->
                            scope.launch { vm.lib.addSearch(q) }
                            nav.navigate(MainVm.readerRoute(h.ref, page, q.trim()))
                        }
                    }
                }
                if (q.isNotBlank() && results.isEmpty() && shownInside.isEmpty() && insideFor == q && !progress.running) item(key = "none") {
                    EmptyState(EmptyType.NO_RESULTS, "No results for “${q.trim()}”",
                        if (filter != 0) "Try All, or check the spelling." else "Check the spelling or try fewer words.", Modifier.padding(top = 40.dp),
                        actionLabel = if (filter != 0) "Clear filters" else null, onAction = if (filter != 0) ({ filter = 0 }) else null)
                }
            }
        }
    }
}

@Composable
private fun SearchHeader(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 8.dp))
}

@Composable
private fun IndexingCard(done: Int, total: Int) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth().testTag("indexing_card")) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.ManageSearch, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Text("Getting your PDFs ready for search", style = MaterialTheme.typography.titleMedium)
            }
            Text("Reading ${done + 1} of $total PDFs · results fill in as it goes", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
            LinearWavyProgressIndicator(progress = { if (total == 0) 0f else done.toFloat() / total }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** One PDF with the pages where your words appear; tap a page to open it there with the words highlighted. */
@Composable
private fun InsideCard(vm: MainVm, h: com.sushant.pageone.data.DocHits, index: Int, count: Int, path: String?, thumbs: Int, onOpen: (Int) -> Unit) {
    var all by remember(h.fingerprint) { mutableStateOf(false) }
    val pages = if (all) h.pages else h.pages.take(3)
    Surface(shape = com.sushant.pageone.ui.theme.GroupShapes.of(index, count), color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.5.dp).fillMaxWidth().testTag("inside_$index")) {
        Column(Modifier.padding(vertical = 12.dp)) {
            // 2.0.2: the same 14 dp gap between thumbnail and name as every other list
            Row(Modifier.clickable { onOpen(h.pages.firstOrNull()?.page ?: 0) }.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PdfThumb(vm.lib.thumbFile(path ?: h.ref.uri), thumbs)
                Column(Modifier.weight(1f)) {
                    Text(h.ref.name.removeSuffix(".pdf"), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val n = h.pages.size
                    Text(h.folderLabel + " · " + (if (n == 0) "title or author" else if (n == 1) "1 page" else "$n pages"), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
            pages.forEachIndexed { i, ph ->
                // page lines start under the name, so the card reads as one column
                Row(Modifier.fillMaxWidth().clickable { onOpen(ph.page) }.padding(start = 16.dp + com.sushant.pageone.ui.theme.Sizes.pdfThumbW + 14.dp, end = 16.dp, top = 8.dp, bottom = 8.dp).testTag("inside_${index}_page_$i"),
                    verticalAlignment = Alignment.Top) {
                    Text("p.${ph.page + 1}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(52.dp))
                    Text(snippetText(ph.snip), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }
            if (h.pages.size > 3) TextButton({ all = !all }, modifier = Modifier.padding(start = 4.dp + com.sushant.pageone.ui.theme.Sizes.pdfThumbW + 14.dp).testTag("inside_${index}_more"), shapes = ButtonDefaults.shapes()) {
                Text(if (all) "Show fewer" else "Show all ${h.pages.size} pages")
            }
        }
    }
}

@Composable
private fun snippetText(snip: String): AnnotatedString {
    val hl = MaterialTheme.colorScheme.primaryContainer; val on = MaterialTheme.colorScheme.onPrimaryContainer
    return buildAnnotatedString {
        com.sushant.pageone.data.FtsQuery.parts(snip).forEach { (t, mark) ->
            if (mark) withStyle(SpanStyle(background = hl, color = on, fontWeight = FontWeight.SemiBold)) { append(t) } else append(t)
        }
    }
}

fun highlight(text: String, q: String): AnnotatedString = buildAnnotatedString {
    if (q.isEmpty()) { append(text); return@buildAnnotatedString }
    var i = 0
    while (true) {
        val j = text.indexOf(q, i, ignoreCase = true)
        if (j < 0) { append(text.substring(i)); break }
        append(text.substring(i, j))
        withStyle(SpanStyle(fontWeight = FontWeight.Black)) { append(text.substring(j, j + q.length)) }
        i = j + q.length
    }
}

// ======================= RECENT =======================

@Composable
fun RecentScreen(vm: MainVm, nav: NavHostController) {
    val recents by vm.lib.recents.collectAsState()
    val positions by vm.lib.positions.collectAsState()
    val stars by vm.lib.stars.collectAsState()
    val thumbs by vm.lib.thumbVersion.collectAsState()
    var menu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.lib.cleanRecents() }
    val groups = remember(recents) { recents.groupBy { Format.dayGroup(it.openedAt) } }
    val bar = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    TabFrame(vm, nav, Tab.RECENT) {
        LargeBar("Recent", if (recents.isEmpty()) null else "Last opened first", bar) {
            if (recents.isNotEmpty()) Box(Modifier.padding(end = 8.dp)) {
                TonalIconButton(Ic.MoreVert, "More options", { menu = true }, Modifier.testTag("recent_menu"))
                com.sushant.pageone.ui.components.ExpressiveMenu(menu, { menu = false }) { com.sushant.pageone.ui.components.MenuGroup(first = true, last = true) {
                    DropdownMenuItem({ Text("Clear all history") }, { menu = false; confirmClear = true }, leadingIcon = { Icon(Ic.DeleteSweep, null) },
                        modifier = Modifier.testTag("clear_history"))
                } }
            }
        }
        LazyColumn(Modifier.weight(1f).nestedScroll(bar.nestedScrollConnection).testTag("recent_list"), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (recents.isEmpty()) item {
                EmptyState(EmptyType.FIRST_TIME, "Nothing opened yet", "PDFs you open from PageOne, WhatsApp or any app show up here.",
                    Modifier.padding(top = 100.dp), icon = Ic.History, kind = ExpressiveKind.CLOVER,
                    container = MaterialTheme.colorScheme.secondaryContainer, content = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            for (day in Format.Day.entries) {
                val list = groups[day].orEmpty()
                if (list.isEmpty()) continue
                item(key = "h_$day") { SectionHeader(when (day) { Format.Day.TODAY -> "Today"; Format.Day.YESTERDAY -> "Yesterday"; else -> "Earlier" }, color = MaterialTheme.colorScheme.primary) }
                // the restore count is part of the key: a row brought back by Undo is a new row, never a swiped-off one
                itemsIndexed(list, key = { _, r -> "${r.fingerprint}_${vm.restoreEpoch}" }) { i, r ->
                    val pos = positions[r.fingerprint]
                    val prog = if (r.pages > 0 && pos != null) (pos.page + 1f) / r.pages else null
                    val finished = pos != null && r.pages > 0 && pos.page >= r.pages - 1
                    val meta = Format.opened(r.openedAt) + when {
                        finished -> " · finished"
                        pos != null && r.pages > 0 && pos.page > 0 -> " · page ${pos.page + 1} of ${r.pages}"
                        else -> ""
                    }
                    SwipeToRemove(onRemove = { vm.removeRecent(r) }, modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.5.dp).testTag("recent_swipe"), index = i, count = list.size) {
                        RefRow(vm, r.fingerprint, r.name, r.uri, r.path, meta, prog, i, list.size, thumbs, starred = stars.any { it.fingerprint == r.fingerprint },
                            onStar = { vm.toggleStar(DocRef(r.uri, r.path, r.name), r.fingerprint, r.pages) },
                            onClick = { vm.viewModelScopeLaunch { nav.navigate(MainVm.readerRoute(vm.lib.resolve(r.fingerprint, r.name, r.uri, r.path))) } })
                    }
                }
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear all history?") },
        text = { Text("Recent will be empty. Your PDFs, stars and reading positions stay.") },
        confirmButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { confirmClear = false; vm.clearRecents() }, modifier = Modifier.testTag("confirm_clear")) { Text("Clear") } },
        dismissButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { confirmClear = false }) { Text("Cancel") } },
    )
}

/** Row for something identified by fingerprint (Recent, Starred). */
@Composable
fun RefRow(
    vm: MainVm, fp: String, name: String, uri: String, path: String?, meta: String, progress: Float?, index: Int, count: Int, thumbs: Int,
    starred: Boolean, onStar: () -> Unit, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null, container: androidx.compose.ui.graphics.Color? = null,
) {
    val s by vm.settings.collectAsState()
    val key = path ?: uri
    LaunchedEffect(key) { vm.lib.ensureThumb(DocRef(uri, path, name)) }
    GroupedRow(index, count, onClick, Modifier.testTag("ref_row"), minHeight = Sizes.pdfRowMin, container = container) {
        if (s.rowThumb) PdfThumb(vm.lib.thumbFile(key), thumbs)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (s.rowProgress && progress != null) ProgressLine(progress, Modifier.padding(top = 6.dp))
        }
        if (trailing != null) trailing()
        else IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onStar) {
            Icon(if (starred) Ic.StarFilled else Ic.StarOutlined, if (starred) "Remove star" else "Star",
                tint = if (starred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Swipe from end to start to remove (red background with an icon); also works as a plain row. */
@Composable
fun SwipeToRemove(onRemove: () -> Unit, modifier: Modifier = Modifier, index: Int, count: Int, content: @Composable () -> Unit) =
    SwipeAway(onRemove, com.sushant.pageone.ui.theme.GroupShapes.of(index, count), Ic.VisibilityOff, "Remove from Recent", modifier, content)

private fun Modifier.onWidth(f: (Int) -> Unit) = this.onSizeChanged { f(it.width) }

// ======================= STARRED =======================

@Composable
fun StarredScreen(vm: MainVm, nav: NavHostController) {
    val stars by vm.lib.stars.collectAsState()
    val positions by vm.lib.positions.collectAsState()
    val thumbs by vm.lib.thumbVersion.collectAsState()
    var order by remember(stars) { mutableStateOf(stars) }
    var dragging by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { 75.dp.toPx() }
    val bar = androidx.compose.material3.TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    TabFrame(vm, nav, Tab.STARRED) {
        LargeBar("Starred", if (stars.isEmpty()) null else "Drag to reorder", bar)
        LazyColumn(Modifier.weight(1f).nestedScroll(bar.nestedScrollConnection).testTag("starred_list"), contentPadding = PaddingValues(bottom = 24.dp)) {
            if (order.isEmpty()) item {
                EmptyState(EmptyType.FIRST_TIME, "No starred PDFs yet", "Tap the star on any PDF to keep it here for quick access.",
                    Modifier.padding(top = 100.dp), icon = Ic.StarOutlined, kind = ExpressiveKind.SUNNY)
            }
            itemsIndexed(order, key = { _, st -> st.fingerprint }) { i, st ->
                val pos = positions[st.fingerprint]
                val isDrag = dragging == st.fingerprint
                Box(Modifier.padding(horizontal = 12.dp, vertical = 1.5.dp).zIndex(if (isDrag) 1f else 0f)
                    .graphicsLayer { translationY = if (isDrag) dragY else 0f; scaleX = if (isDrag) 1.02f else 1f; scaleY = if (isDrag) 1.02f else 1f }
                    .then(if (isDrag) Modifier.shadow(6.dp, MaterialTheme.shapes.large) else Modifier)) {
                    RefRow(vm, st.fingerprint, st.name, st.uri, st.path,
                        listOfNotNull(if (st.pages > 0) "${st.pages} pages" else null, pos?.let { "page ${it.page + 1}" }).joinToString(" · "),
                        if (st.pages > 0 && pos != null) (pos.page + 1f) / st.pages else null, i, order.size, thumbs, starred = true, onStar = {},
                        onClick = { vm.viewModelScopeLaunch { nav.navigate(MainVm.readerRoute(vm.lib.resolve(st.fingerprint, st.name, st.uri, st.path))) } },
                        trailing = {
                            Row {
                                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { vm.toggleStar(DocRef(st.uri, st.path, st.name), st.fingerprint, st.pages) }) {
                                    Icon(Ic.Star, "Remove star", tint = MaterialTheme.colorScheme.primary)
                                }
                                Box(Modifier.size(48.dp).testTag("drag_handle").pointerInput(st.fingerprint) {
                                    detectDragGestures(
                                        onDragStart = { dragging = st.fingerprint; dragY = 0f },
                                        onDragEnd = { dragging = null; dragY = 0f; vm.reorderStars(order) },
                                        onDragCancel = { dragging = null; dragY = 0f },
                                    ) { change, d ->
                                        change.consume()
                                        dragY += d.y
                                        val idx = order.indexOfFirst { it.fingerprint == st.fingerprint }
                                        if (dragY > rowPx * 0.6f && idx < order.size - 1) {
                                            order = order.toMutableList().apply { add(idx + 1, removeAt(idx)) }; dragY -= rowPx
                                        } else if (dragY < -rowPx * 0.6f && idx > 0) {
                                            order = order.toMutableList().apply { add(idx - 1, removeAt(idx)) }; dragY += rowPx
                                        }
                                    }
                                }, contentAlignment = Alignment.Center) { Icon(Ic.DragIndicator, "Drag to reorder", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        })
                }
            }
        }
    }
}
