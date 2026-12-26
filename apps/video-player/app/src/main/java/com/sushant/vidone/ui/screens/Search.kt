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
import com.sushant.vidone.ui.theme.Sym

/** Search (from the lens on the home screen, or inside one folder). */
@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun SearchScreen(vm: MainVm, folder: String = "") {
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
            // from a folder page the search stays inside that folder
            lib.videos.filter { (folder.isEmpty() || it.e.folder == folder) && (it.e.title.contains(debounced, true) || Fmt.folderName(it.e.folder).contains(debounced, true)) }
                .sortedWith(NaturalOrder.by { it.e.title })
        }
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SwipeSnackbarHost(LocalSnack.current.host) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(q, { q = it }, modifier = Modifier.fillMaxWidth().padding(Space.l, Space.s).focusRequester(focus).testTag("searchField"),
                placeholder = { Text(if (folder.isEmpty()) stringResource(R.string.search_hint) else stringResource(R.string.search_in_x, Fmt.folderName(folder)), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true, shape = RoundedCornerShape(50),
                leadingIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Sym.ArrowBack, stringResource(R.string.back)) } },
                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Sym.Close, stringResource(R.string.clear)) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { if (q.isNotBlank()) recent = (listOf(q.trim()) + recent).distinct().take(6) }))
            when {
                debounced.isEmpty() -> {
                    if (recent.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.recent_searches))
                        recent.forEach { r ->
                            Row(Modifier.fillMaxWidth().clickable { q = r }.heightIn(min = Dimens.touchTarget).padding(start = Space.xl, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Sym.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(Space.l))
                                Text(r, Modifier.weight(1f)); IconButton(onClick = { recent = recent - r }) { Icon(Sym.Close, stringResource(R.string.remove)) }
                            }
                        }
                    } else {
                        EmptyState(Sym.Search, stringResource(R.string.search_t), stringResource(R.string.search_b), Modifier.padding(top = Dimens.avatar))
                    }
                }

                results.isEmpty() -> EmptyState(Sym.SearchOff, stringResource(R.string.no_results_for, debounced), stringResource(R.string.no_results_b), Modifier.padding(top = Dimens.avatar))

                else -> LazyColumn(contentPadding = PaddingValues(bottom = Space.xl)) {
                    item { SectionLabel(pluralStringResourceSafe(R.plurals.results_count, results.size)) }
                    itemsGrouped(results, onPlay = { v -> recent = (listOf(debounced) + recent).distinct().take(6); vm.play(ctx, results, results.indexOf(v)) },
                        onMenu = { v -> menuFor = v }, sub = { v -> Fmt.folderName(v.e.folder) }, highlight = debounced)
                }
            }
        }
    }
    menuFor?.let { VideoMenu(vm, it, results) { menuFor = null } }
}
