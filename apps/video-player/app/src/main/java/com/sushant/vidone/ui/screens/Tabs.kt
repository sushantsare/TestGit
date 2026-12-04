package com.sushant.vidone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.vidone.R
import com.sushant.vidone.data.*
import com.sushant.vidone.ui.*
import com.sushant.vidone.ui.components.*
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Space

// ---------------------------------------------------------------- Search

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun SearchScreen(vm: MainVm) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val lib by vm.library.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    var debounced by remember { mutableStateOf("") }
    var recent by rememberSaveable { mutableStateOf(listOf<String>()) }
    var menuFor by remember { mutableStateOf<Video?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(q) { kotlinx.coroutines.delay(250); debounced = q.trim() }
    val results = remember(debounced, lib) {
        if (debounced.isEmpty()) {
            emptyList()
        } else {
            lib.videos.filter { it.e.title.contains(debounced, true) || Fmt.folderName(it.e.folder).contains(debounced, true) }
                .sortedWith(NaturalOrder.by { it.e.title })
        }
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(LocalSnack.current.host) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(q, { q = it }, modifier = Modifier.fillMaxWidth().padding(Space.l, Space.s).focusRequester(focus).testTag("searchField"),
                placeholder = { Text(stringResource(R.string.search_hint)) }, singleLine = true, shape = RoundedCornerShape(50),
                leadingIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) } },
                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear)) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { if (q.isNotBlank()) recent = (listOf(q.trim()) + recent).distinct().take(6) }))
            when {
                debounced.isEmpty() -> {
                    if (recent.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.recent_searches))
                        recent.forEach { r ->
                            Row(Modifier.fillMaxWidth().clickable { q = r }.heightIn(min = Dimens.touchTarget).padding(start = Space.xl, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(Space.l))
                                Text(r, Modifier.weight(1f)); IconButton(onClick = { recent = recent - r }) { Icon(Icons.Outlined.Close, stringResource(R.string.remove)) }
                            }
                        }
                    } else {
                        EmptyState(Icons.Outlined.Search, stringResource(R.string.search_t), stringResource(R.string.search_b), Modifier.padding(top = Dimens.avatar))
                    }
                }

                results.isEmpty() -> EmptyState(Icons.Outlined.SearchOff, stringResource(R.string.no_results_for, debounced), stringResource(R.string.no_results_b), Modifier.padding(top = Dimens.avatar))

                else -> LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
                    item { SectionLabel(pluralStringResourceSafe(R.plurals.results_count, results.size)) }
                    items(results, key = { it.key }) { v ->
                        VideoRow(v, onClick = { recent = (listOf(debounced) + recent).distinct().take(6); vm.play(ctx, results, results.indexOf(v)) },
                            onMenu = { menuFor = v }, sub = Fmt.folderName(v.e.folder), highlight = debounced)
                    }
                }
            }
        }
    }
    menuFor?.let { VideoMenu(vm, it, results) { menuFor = null } }
}

// ---------------------------------------------------------------- Courses

@UnstableApi
@Composable
fun CoursesScreen(vm: MainVm) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val lib by vm.library.collectAsStateWithLifecycle()
    val marks by vm.bookmarks.collectAsStateWithLifecycle()
    val courses = remember(lib) { lib.folders.filter { it.isCourse }.sortedByDescending { f -> f.videos.maxOfOrNull { it.state?.lastPlayedAt ?: 0 } ?: 0 } }
    val cont = remember(courses) { courses.flatMap { it.videos }.filter { it.inProgress }.maxByOrNull { it.state?.lastPlayedAt ?: 0 } }
    val total = if (courses.isEmpty()) null else pluralStringResourceSafe(R.plurals.videos_count, courses.sumOf { it.count }) + " · " + Fmt.size(courses.sumOf { it.size })
    TabScaffold(vm, "courses", topBar = { TabTopBar(stringResource(R.string.courses), total) { IconButton(onClick = { nav.navigate("search") }) { Icon(Icons.Outlined.Search, stringResource(R.string.search)) } } }) { pad ->
        if (courses.isEmpty()) {
            Box(Modifier.padding(pad).fillMaxSize()) {
                EmptyState(Icons.Outlined.School, stringResource(R.string.no_courses_t), stringResource(R.string.no_courses_b), Modifier.padding(top = Dimens.avatar),
                    tint = LocalVp.current.info to LocalVp.current.onInfo)
            }
            return@TabScaffold
        }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = Space.xl)) {
            if (cont != null) item { ContinueCard(cont, vm, stringResource(R.string.continue_learning)); Spacer(Modifier.height(Space.m)) }
            items(courses, key = { it.path }) { f ->
                VpCard(Modifier.padding(horizontal = Space.l, vertical = (Space.xs + Space.xxs)).fillMaxWidth().testTag("course:${f.name}"), onClick = { nav.navigate("folder/" + enc(f.path)) }) {
                    Row(Modifier.padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
                        Thumb(f.next ?: f.videos.firstOrNull(), Dimens.thumbCardW, Dimens.thumbCardH, showDuration = false, progress = 0f)
                        Spacer(Modifier.width(Space.m))
                        Column(Modifier.weight(1f)) {
                            Text(f.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(stringResource(R.string.course_line, f.done, f.count, f.next?.e?.title ?: stringResource(R.string.course_finished)),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            MiniBar(f.percent / 100f, Modifier.padding(top = Space.s).fillMaxWidth())
                        }
                        Spacer(Modifier.width((Space.s + Space.xxs)))
                        Text("${f.percent}%", style = MaterialTheme.typography.titleMedium, color = LocalVp.current.success)
                    }
                }
            }
            val latest = marks.filter { m -> courses.any { it.path == m.folder } }.take(5)
            if (latest.isNotEmpty()) {
                item { GroupTitle(stringResource(R.string.latest_bookmarks)) }
                items(latest, key = { "b${it.id}" }) { b ->
                    BookmarkRow(b, onClick = {
                        val f = lib.folder(b.folder); val v = lib.video(b.videoKey)
                        if (f != null && v != null) { val q = vm.folderQueue(f); vm.app.engine.open(q.map { it.toItem() }, q.indexOf(v).coerceAtLeast(0), b.positionMs); ctx.startActivity(android.content.Intent(ctx, com.sushant.vidone.PlayerActivity::class.java)) }
                    }, onEdit = { nav.navigate("folder/" + enc(b.folder)) }, onDelete = { vm.deleteBookmark(b) })
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Custom tab

@UnstableApi
@Composable
fun CustomTabScreen(vm: MainVm, id: Long) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val tabs by vm.customTabs.collectAsStateWithLifecycle()
    val items by vm.tabItems.collectAsStateWithLifecycle()
    val lib by vm.library.collectAsStateWithLifecycle()
    val pls by vm.playlists.collectAsStateWithLifecycle()
    val plItems by vm.playlistItems.collectAsStateWithLifecycle()
    val tab = tabs.firstOrNull { it.id == id }
    var menuFor by remember { mutableStateOf<Video?>(null) }
    val mine = items.filter { it.tabId == id }
    val folders = mine.filter { it.kind == "FOLDER" }.mapNotNull { lib.folder(it.ref) }
    val videos = mine.filter { it.kind == "VIDEO" }.mapNotNull { lib.video(it.ref) }
    val lists = mine.filter { it.kind == "PLAYLIST" }.mapNotNull { r -> pls.firstOrNull { it.id.toString() == r.ref } }
    TabScaffold(vm, "custom/$id", topBar = {
        TabTopBar(tab?.name ?: "") {
            IconButton(onClick = { nav.navigate("search") }) { Icon(Icons.Outlined.Search, stringResource(R.string.search)) }
            IconButton(onClick = { nav.navigate("tabedit?id=$id&add=") }, modifier = Modifier.testTag("editTab")) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_tab)) }
        }
    }) { pad ->
        if (mine.isEmpty() || tab == null) {
            Box(Modifier.padding(pad).fillMaxSize()) {
                EmptyState(tab?.let { TabIcons.of(it.icon) } ?: Icons.Outlined.Tab, stringResource(R.string.tab_empty_t), stringResource(R.string.tab_empty_b), Modifier.padding(top = Dimens.avatar))
            }
            return@TabScaffold
        }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = Space.xl)) {
            if (folders.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.tab_folders)) }
                item {
                    VpCard(Modifier.padding(horizontal = Space.l).fillMaxWidth()) {
                        folders.forEachIndexed { i, f ->
                            Row(Modifier.fillMaxWidth().clickable { nav.navigate("folder/" + enc(f.path)) }.heightIn(min = Dimens.ring).padding((Space.m + Space.xxs), Space.s), verticalAlignment = Alignment.CenterVertically) {
                                FolderIcon(f.copy(isCourse = f.isCourse || tab.courseView))
                                Spacer(Modifier.width((Space.m + Space.xxs)))
                                Column(Modifier.weight(1f)) {
                                    Text(f.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(pluralStringResourceSafe(R.plurals.videos_count, f.count) + if (tab.courseView || f.isCourse) " · " + stringResource(R.string.pct_done, f.percent) else "",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (tab.courseView || f.isCourse) MiniBar(f.percent / 100f, Modifier.padding(top = (Space.xs + Space.xxs)).width(Dimens.introStage))
                                }
                                if (tab.courseView) f.next?.let { n -> SaffronPlay({ val q = vm.folderQueue(f); vm.play(ctx, q, q.indexOf(n)) }, stringResource(R.string.resume_x, n.e.title), Dimens.avatar) }
                            }
                            if (i < folders.lastIndex) HorizontalDivider(color = LocalVp.current.cardBorder)
                        }
                    }
                }
            }
            if (videos.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.videos)) }
                items(videos, key = { "v" + it.key }) { v -> VideoRow(v, { vm.play(ctx, videos, videos.indexOf(v)) }, { menuFor = v }, sub = Fmt.folderName(v.e.folder)) }
            }
            if (lists.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.playlists)) }
                items(lists, key = { "p" + it.id }) { p ->
                    val n = plItems.count { it.playlistId == p.id }
                    Row(Modifier.fillMaxWidth().clickable { nav.navigate("playlist/${p.id}") }.heightIn(min = Space.huge).padding(horizontal = Space.xl), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Outlined.QueueMusic, null, tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(Space.l))
                        Column { Text(p.name, style = MaterialTheme.typography.titleMedium); Text(pluralStringResourceSafe(R.plurals.videos_count, n), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
    menuFor?.let { VideoMenu(vm, it, videos) { menuFor = null } }
}

// ---------------------------------------------------------------- Customize tabs

@UnstableApi
@Composable
fun CustomizeTabsScreen(vm: MainVm) {
    val nav = LocalNav.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val tabs by vm.customTabs.collectAsStateWithLifecycle()
    val bar by vm.navTabs.collectAsStateWithLifecycle()
    val vp = LocalVp.current
    var deleting by remember { mutableStateOf<CustomTabEntity?>(null) }
    val slots = s.tabSlots
    val notInBar = BuiltIn.all.filter { it.key !in slots }.map { it.key } + tabs.map { "custom:${it.id}" }.filter { it !in slots }

    fun labelOf(key: String): Triple<String, androidx.compose.ui.graphics.vector.ImageVector, Int> =
        if (key.startsWith("custom:")) {
            tabs.firstOrNull { "custom:${it.id}" == key }?.let { Triple(it.name, TabIcons.of(it.icon), it.color) } ?: Triple("?", Icons.Outlined.Tab, -1)
        } else {
            BuiltIn.all.firstOrNull { it.key == key }?.let { Triple(it.label, it.icon, -1) } ?: Triple("?", Icons.Outlined.Tab, -1)
        }

    @Composable fun TabLine(key: String, fixed: Boolean, inBar: Boolean, index: Int = -1) {
        val (label, icon, color) = if (key == "library") {
            Triple(BuiltIn.library.label, BuiltIn.library.icon, -1)
        } else if (key == "settings") {
            Triple(BuiltIn.settings.label, BuiltIn.settings.icon, -1)
        } else {
            labelOf(key)
        }
        val (bg, fg) = if (color >= 0) vp.cat[color % vp.cat.size] else MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        Row(Modifier.fillMaxWidth().heightIn(min = Space.huge).padding(start = Space.l, end = Space.s).testTag("tabrow:$label"), verticalAlignment = Alignment.CenterVertically) {
            if (fixed) {
                Icon(Icons.Outlined.Lock, stringResource(R.string.fixed), tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(Dimens.iconSmall))
            } else {
                Column {
                    IconButton(onClick = { if (index > 0) vm.setSlots(slots.toMutableList().apply { add(index - 1, removeAt(index)) }) }, enabled = inBar && index > 0, modifier = Modifier.size(Space.xxl)) {
                        Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.move_up), modifier = Modifier.size(Dimens.iconSmall)) }
                    IconButton(onClick = { if (index in 0 until slots.lastIndex) vm.setSlots(slots.toMutableList().apply { add(index + 1, removeAt(index)) }) }, enabled = inBar && index in 0 until slots.lastIndex, modifier = Modifier.size(Space.xxl)) {
                        Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.move_down), modifier = Modifier.size(Dimens.iconSmall)) }
                }
            }
            Spacer(Modifier.width((Space.s + Space.xxs)))
            Box(Modifier.size(Dimens.avatar).clip(RoundedCornerShape(Space.m)).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg) }
            Spacer(Modifier.width((Space.m + Space.xxs)))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(when {
                    key == "library" -> stringResource(R.string.always_first)
                    key == "settings" -> stringResource(R.string.always_last)
                    key.startsWith("custom:") -> stringResource(R.string.your_tab)
                    else -> stringResource(R.string.built_in)
                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!fixed) {
                if (key.startsWith("custom:")) {
                    IconButton(onClick = { nav.navigate("tabedit?id=${key.removePrefix("custom:")}&add=") }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_x, label)) }
                }
                if (inBar) {
                    IconButton(onClick = { vm.setSlots(slots - key) }, modifier = Modifier.testTag("remove:$label")) { Icon(Icons.Outlined.RemoveCircleOutline, stringResource(R.string.remove_from_bar, label)) }
                } else {
                    IconButton(onClick = { if (slots.size < 3) vm.setSlots(slots + key) else vm.say("The bar is full. Remove a tab first.") }, modifier = Modifier.testTag("add:$label")) {
                        Icon(Icons.Outlined.AddCircleOutline, stringResource(R.string.add_to_bar, label)) }
                }
            }
        }
    }

    InnerScaffold(stringResource(R.string.customize_tabs), fab = {
        ExtendedFloatingActionButton(onClick = { nav.navigate("tabedit?id=0&add=") }, containerColor = vp.saffron, contentColor = vp.onSaffron,
            modifier = Modifier.testTag("newTab")) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(Space.s)); Text(stringResource(R.string.new_tab)) }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.illustrationCleared)) {
            item {
                VpCard(Modifier.padding(horizontal = Space.l).fillMaxWidth()) {
                    Text(stringResource(R.string.preview), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding((Space.m + Space.xxs), (Space.s + Space.xxs), (Space.m + Space.xxs), 0.dp))
                    NavigationBar(containerColor = vp.card, tonalElevation = 0.dp) {
                        bar.forEachIndexed { i, t ->
                            val (bg, fg) = if (i == 0) MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer else androidx.compose.ui.graphics.Color.Transparent to MaterialTheme.colorScheme.onSurfaceVariant
                            NavigationBarItem(selected = i == 0, onClick = {}, icon = { Icon(t.icon, null, tint = fg) }, label = { Text(t.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(indicatorColor = bg))
                        }
                    }
                }
            }
            item { GroupTitle(stringResource(R.string.in_bar_n, bar.size)) }
            item { TabLine("library", fixed = true, inBar = true) }
            slots.forEachIndexed { i, k -> item(key = "s$k") { TabLine(k, fixed = false, inBar = true, index = i) } }
            item { TabLine("settings", fixed = true, inBar = true) }
            if (notInBar.isNotEmpty()) {
                item { GroupTitle(stringResource(R.string.not_in_bar)) }
                notInBar.forEach { k -> item(key = "n$k") { TabLine(k, fixed = false, inBar = false) } }
            }
            item { Text(stringResource(R.string.tabs_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Space.xl, Space.m)) }
            if (tabs.isNotEmpty()) {
                item { GroupTitle(stringResource(R.string.your_tabs)) }
                items(tabs, key = { "d${it.id}" }) { t ->
                    SettingRow(TabIcons.of(t.icon), t.name, stringResource(R.string.delete_tab_hint), danger = false) { deleting = t }
                }
            }
        }
    }
    deleting?.let { t ->
        ConfirmDialog(stringResource(R.string.delete_tab_q, t.name), stringResource(R.string.delete_tab_b), stringResource(R.string.delete), onDismiss = { deleting = null }) {
            vm.deleteTab(t.id); deleting = null
        }
    }
}

// ---------------------------------------------------------------- New / edit tab

@UnstableApi
@Composable
fun EditTabScreen(vm: MainVm, id: Long, addSpec: String) {
    val nav = LocalNav.current
    val tabs by vm.customTabs.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val existing = tabs.firstOrNull { it.id == id }
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var icon by rememberSaveable(existing?.id) { mutableStateOf(existing?.icon ?: "star") }
    var color by rememberSaveable(existing?.id) { mutableStateOf(existing?.color ?: 0) }
    var course by rememberSaveable(existing?.id) { mutableStateOf(existing?.courseView ?: false) }
    var touched by rememberSaveable { mutableStateOf(false) }
    val vp = LocalVp.current
    val (bg, fg) = vp.cat[color % vp.cat.size]
    InnerScaffold(stringResource(if (existing == null) R.string.new_tab else R.string.edit_tab)) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Space.xl)) {
            Column(Modifier.fillMaxWidth().padding(vertical = Space.s), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(Space.huge, Dimens.chipHeight).clip(RoundedCornerShape(50)).background(bg), contentAlignment = Alignment.Center) { Icon(TabIcons.of(icon), null, tint = fg) }
                Spacer(Modifier.height((Space.xs + Space.xxs)))
                Text(name.ifBlank { stringResource(R.string.tab_name) }, style = MaterialTheme.typography.labelLarge)
            }
            OutlinedTextField(name, { name = Fmt.cleanTabName(it); touched = true }, label = { Text(stringResource(R.string.tab_name)) }, singleLine = true,
                supportingText = { Text("${name.length}/${Fmt.TAB_NAME_MAX}") },
                isError = touched && name.isBlank(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.l).testTag("tabName"))
            GroupTitle(stringResource(R.string.icon))
            Column(Modifier.padding(horizontal = Space.l)) {
                TabIcons.all.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy((Space.xs + Space.xxs))) {
                        row.forEach { (k, v) ->
                            val on = k == icon
                            Box(Modifier.weight(1f).height(Dimens.touchTarget).clip(RoundedCornerShape(Space.m)).background(if (on) bg else androidx.compose.ui.graphics.Color.Transparent)
                                .border(if (on) Space.xxs else 0.dp, if (on) fg else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(Space.m))
                                .clickable { icon = k }.semantics { contentDescription = k; selected = on }, contentAlignment = Alignment.Center) {
                                Icon(v, null, tint = if (on) fg else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(Modifier.height((Space.xs + Space.xxs)))
                }
            }
            GroupTitle(stringResource(R.string.colour))
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.l), horizontalArrangement = Arrangement.SpaceBetween) {
                vp.cat.forEachIndexed { i, (_, cfg) ->
                    Box(Modifier.size((Space.xl + Space.xs + Space.xxs)).clip(CircleShape).background(cfg).border(if (i == color) Dimens.groupGap else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        .clickable { color = i }.semantics { contentDescription = "Colour ${i + 1}"; selected = i == color })
                }
            }
            Spacer(Modifier.height(Space.s))
            SettingRow(null, stringResource(R.string.course_view), stringResource(R.string.course_view_b), checked = course) { course = !course }
            val barFull = existing == null && s.tabSlots.size >= 3
            if (barFull) Text(stringResource(R.string.bar_full_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.xl))
            Button(onClick = {
                touched = true
                if (name.isBlank()) return@Button
                vm.saveTab(CustomTabEntity(existing?.id ?: 0, name.trim(), icon, color, course), addToBar = existing == null) { newId ->
                    val parts = addSpec.split('|', limit = 3)
                    if (parts.size == 3) vm.addToTab(newId, parts[0], parts[1], parts[2], true)
                }
                nav.popBackStack()
            }, modifier = Modifier.fillMaxWidth().padding(Space.l).heightIn(min = Dimens.touchTarget).testTag("saveTab")) {
                Text(stringResource(if (existing == null) R.string.create_tab else R.string.save))
            }
        }
    }
}
