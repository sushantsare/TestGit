@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package com.sushant.vocabone.ui.screens

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sushant.vocabone.App
import com.sushant.vocabone.R
import com.sushant.vocabone.data.Repo
import com.sushant.vocabone.data.WordFull
import com.sushant.vocabone.data.normalize
import com.sushant.vocabone.data.settingsStore
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.components.GroupedItem
import com.sushant.vocabone.ui.components.Label
import com.sushant.vocabone.ui.components.SegmentRow
import com.sushant.vocabone.ui.components.WordRowContent
import com.sushant.vocabone.ui.components.groupPos
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.AppEffects
import com.sushant.vocabone.ui.theme.LocalSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchHit(val word: WordFull, val via: String?, val viaAntonym: Boolean)

class SearchVm(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as App
    val query: StateFlow<String> = saved.getStateFlow("q", "")
    val scope: StateFlow<Int> = saved.getStateFlow("scope", 0)
    private val _hits = MutableStateFlow<List<SearchHit>?>(null)
    val hits: StateFlow<List<SearchHit>?> = _hits
    private val recentKey = stringPreferencesKey("recentSearches")
    val recents: StateFlow<List<String>> = app.settingsStore.data
        .map { p -> p[recentKey]?.split('\n')?.filter { it.isNotBlank() }.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // debounced in the ViewModel so a typed query always ends in results or "No match", even if the
        // screen recomposes or the keyboard hides while the search is running
        viewModelScope.launch {
            combine(query, scope) { q, sc -> q to sc }.debounce(AppEffects.SEARCH_DEBOUNCE_MS).collectLatest { (q, sc) -> run(q, sc) }
        }
    }

    fun setQuery(q: String) { saved["q"] = q }
    fun setScope(i: Int) { saved["scope"] = i }

    private suspend fun run(q: String, scopeIdx: Int) {
        val n = normalize(q)
        if (n.isEmpty()) { _hits.value = null
            return }
        val sc = Repo.Scope.entries[scopeIdx]
        _hits.value = app.repo.search(n, sc).map { w ->
            val direct = w.word.norm.contains(n) && sc == Repo.Scope.ALL
            val syn = w.synonyms.firstOrNull { normalize(it).contains(n) }
            val ant = w.antonyms.firstOrNull { normalize(it).contains(n) }
            when {
                direct -> SearchHit(w, null, false)
                sc != Repo.Scope.ANT && syn != null -> SearchHit(w, syn, false)
                ant != null -> SearchHit(w, ant, true)
                else -> SearchHit(w, syn, false)
            }
        }
    }

    /** Saved only on the search key or when a result is opened (max 5). */
    fun saveRecent(q: String) = viewModelScope.launch {
        val t = q.trim()
        if (t.isEmpty()) return@launch
        app.settingsStore.edit { p ->
            val list = (listOf(t) + (p[recentKey]?.split('\n').orEmpty())).filter { it.isNotBlank() }.distinctBy { normalize(it) }.take(5)
            p[recentKey] = list.joinToString("\n")
        }
    }

    fun forget(q: String) = viewModelScope.launch {
        app.settingsStore.edit { p -> p[recentKey] = p[recentKey]?.split('\n').orEmpty().filter { it != q }.joinToString("\n") }
    }
}

@Composable
fun SearchScreen(vm: SearchVm = viewModel()) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val q by vm.query.collectAsStateWithLifecycle()
    val scope by vm.scope.collectAsStateWithLifecycle()
    val hits by vm.hits.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    BackHandler { nav.popBackStack() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().imePadding()) {
        Surface(
            shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = sp.xxs,
            modifier = Modifier.fillMaxWidth().padding(horizontal = sp.m, vertical = sp.s).heightIn(min = sp.searchHeight),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = sp.xs)) {
                IconButton(onClick = { nav.popBackStack() }, modifier = Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back)) }
                TextField(
                    value = q, onValueChange = vm::setQuery, singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.saveRecent(q) }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f).focusRequester(focus).testTag("search_field"),
                )
                if (q.isNotEmpty()) IconButton(onClick = { vm.setQuery("") }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear)) }
            }
        }
        SegmentRow(
            listOf(stringResource(R.string.filter_all), stringResource(R.string.filter_synonyms), stringResource(R.string.filter_antonyms)),
            scope, "search_scope", Modifier.padding(horizontal = sp.l, vertical = sp.xs),
        ) { vm.setScope(it) }
        val list = hits
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = sp.l, vertical = sp.s),
            verticalArrangement = Arrangement.spacedBy(sp.groupGap),
        ) {
            if (list == null) {
                if (recents.isNotEmpty()) {
                    item { Label(stringResource(R.string.recent_searches)) }
                    itemsIndexed(recents, key = { _, r -> "r_$r" }) { i, r ->
                        GroupedItem(groupPos(i, recents.size), onClick = { vm.setQuery(r) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(R.drawable.ic_history), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(sp.l))
                                Text(r, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                IconButton(onClick = { vm.forget(r) }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove)) }
                            }
                        }
                    }
                }
            } else if (list.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(top = sp.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.search_no_match, q.trim()), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(sp.s))
                        FilledTonalButton(onClick = { nav.go("edit?id=0&word=" + android.net.Uri.encode(q.trim())) }, modifier = Modifier.padding(top = sp.l).testTag("search_add")) {
                            Text(stringResource(R.string.search_add_it, q.trim()))
                        }
                    }
                }
            } else {
                item { Label(pluralStringResource(R.plurals.match_count, list.size, list.size)) }
                itemsIndexed(list, key = { _, h -> h.word.word.id }) { i, h ->
                    GroupedItem(groupPos(i, list.size), modifier = Modifier.testTag("search_result_$i"), onClick = {
                        vm.saveRecent(q)
                        nav.go("word/${h.word.word.id}")
                    }) {
                        WordRowContent(h.word)
                        if (h.via != null) {
                            val tmpl = stringResource(if (h.viaAntonym) R.string.match_antonym else R.string.match_synonym, "\u0000")
                            Text(
                                buildAnnotatedString {
                                    val parts = tmpl.split("\u0000")
                                    append(parts.getOrElse(0) { "" })
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) { append(h.via) }
                                    append(parts.getOrElse(1) { "" })
                                },
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = sp.xs),
                            )
                        }
                    }
                }
            }
        }
    }
}
