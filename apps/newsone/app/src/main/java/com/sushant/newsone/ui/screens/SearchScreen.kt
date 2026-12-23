@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.newsone.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sushant.newsone.App
import com.sushant.newsone.R
import com.sushant.newsone.data.Item
import com.sushant.newsone.data.Mcq
import com.sushant.newsone.data.Topics
import com.sushant.newsone.data.settingsStore
import com.sushant.newsone.data.today
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.LocalNav
import com.sushant.newsone.ui.components.EmptyState
import com.sushant.newsone.ui.components.EmptyType
import com.sushant.newsone.ui.components.GroupedItem
import com.sushant.newsone.ui.components.Label
import com.sushant.newsone.ui.components.PlainFilterChip
import com.sushant.newsone.ui.components.groupPos
import com.sushant.newsone.ui.components.shortDate
import com.sushant.newsone.ui.theme.AppEffects
import com.sushant.newsone.ui.theme.LocalSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One search result row: a one-liner/note, or an MCQ. */
sealed interface Hit {
    data class News(val item: Item, val inNote: Boolean) : Hit
    data class Question(val mcq: Mcq) : Hit
}

class SearchVm(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as App
    private val recentKey = stringPreferencesKey("recentSearches")
    val query: StateFlow<String> = saved.getStateFlow("q", "")
    val type: StateFlow<Int> = saved.getStateFlow("type", 0)
    val range: StateFlow<Int> = saved.getStateFlow("range", 0)
    val topic: StateFlow<String> = saved.getStateFlow("topic", "")
    val results = MutableStateFlow<List<Hit>?>(null)
    val recents: StateFlow<List<String>> = app.settingsStore.data
        .map { p -> p[recentKey]?.split('\n')?.filter { it.isNotBlank() }.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(q: String) { saved["q"] = q }
    fun setType(i: Int) { saved["type"] = i }
    fun setRange(i: Int) { saved["range"] = i }
    fun setTopic(t: String) { saved["topic"] = t }

    /** 0 any · 1 last 7 days · 2 last 30 days · 3 last year */
    private fun from(r: Int): Long = when (r) { 1 -> today() - 7;
        2 -> today() - 30;
        3 -> today() - 365;
        else -> 0L }

    suspend fun run(q: String, t: Int, r: Int, topicName: String) {
        if (q.isBlank()) { results.value = null
            return }
        val hits = app.repo.search(q, topicName, from(r), today())
        val needle = q.trim().lowercase()
        results.value = buildList {
            if (t == 0 || t == 1 || t == 2) {
                hits.items.forEach { i ->
                    val inNote = needle !in i.oneLiner.lowercase() && needle !in i.title.lowercase()
                    if (t == 0 || (t == 1 && !inNote) || (t == 2 && inNote)) add(Hit.News(i, inNote))
                }
            }
            if (t == 0 || t == 3) hits.mcqs.forEach { add(Hit.Question(it)) }
        }
    }

    fun saveRecent(q: String) = viewModelScope.launch {
        val t = q.trim()
        if (t.length < 2) return@launch
        app.settingsStore.edit { p ->
            p[recentKey] = (listOf(t) + (p[recentKey]?.split('\n').orEmpty())).filter { it.isNotBlank() }.distinctBy { it.lowercase() }.take(5).joinToString("\n")
        }
    }

    fun forget(q: String) = viewModelScope.launch {
        app.settingsStore.edit { p -> p[recentKey] = p[recentKey]?.split('\n').orEmpty().filter { it != q }.joinToString("\n") }
    }
}

@Composable
fun SearchScreen(@Suppress("UNUSED_PARAMETER") appVm: AppVm, vm: SearchVm = viewModel()) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val q by vm.query.collectAsStateWithLifecycle()
    val type by vm.type.collectAsStateWithLifecycle()
    val range by vm.range.collectAsStateWithLifecycle()
    val topic by vm.topic.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val recents by vm.recents.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(q, type, range, topic) {
        delay(AppEffects.SEARCH_DEBOUNCE_MS)
        vm.run(q, type, range, topic)
    }
    var rangeMenu by remember { mutableStateOf(false) }
    var topicMenu by remember { mutableStateOf(false) }
    val ranges = listOf(R.string.filter_any_date, R.string.range_7, R.string.range_30, R.string.range_365).map { stringResource(it) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.m, vertical = sp.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.popBackStack() }, modifier = Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.cd_back)) }
                TextField(
                    q, vm::setQuery, singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.saveRecent(q) }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f).focusRequester(focus).testTag("search_field"),
                )
                if (q.isNotEmpty()) IconButton(onClick = { vm.setQuery("") }, modifier = Modifier.testTag("search_clear")) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear)) }
            }
        }
        val types = listOf(R.string.topic_all, R.string.filter_oneliners, R.string.filter_notes, R.string.filter_mcqs).map { stringResource(it) }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(sp.s), contentPadding = PaddingValues(horizontal = sp.screen)) {
            itemsIndexed(types) { i, t -> PlainFilterChip(t, type == i, "search_type_$i") { vm.setType(i) } }
        }
        Row(Modifier.padding(horizontal = sp.screen), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            Box {
                PlainFilterChip(ranges[range], range != 0, "search_range") { rangeMenu = true }
                DropdownMenu(rangeMenu, { rangeMenu = false }) {
                    ranges.forEachIndexed { i, r ->
                        DropdownMenuItem(text = { Text(r) }, onClick = {
                            vm.setRange(i)
                            rangeMenu = false
                        })
                    }
                }
            }
            Box {
                PlainFilterChip(topic.ifEmpty { stringResource(R.string.filter_any_topic) }, topic.isNotEmpty(), "search_topic") { topicMenu = true }
                DropdownMenu(topicMenu, { topicMenu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.filter_any_topic)) }, onClick = {
                        vm.setTopic("")
                        topicMenu = false
                    })
                    Topics.all.forEach { t ->
                        DropdownMenuItem(text = { Text(t) }, onClick = {
                            vm.setTopic(t)
                            topicMenu = false
                        })
                    }
                }
            }
        }
        val list = results
        LazyColumn(contentPadding = PaddingValues(start = sp.screen, end = sp.screen, bottom = sp.xl), modifier = Modifier.fillMaxSize().testTag("search_results")) {
            when {
                list == null -> if (recents.isNotEmpty()) {
                    item { Label(stringResource(R.string.recent_searches)) }
                    itemsIndexed(recents, key = { _, r -> "r_$r" }) { i, r ->
                        GroupedItem(groupPos(i, recents.size), onClick = { vm.setQuery(r) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(r, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                IconButton(onClick = { vm.forget(r) }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.remove_recent)) }
                            }
                        }
                    }
                }

                list.isEmpty() -> item { EmptyState(EmptyType.NO_RESULTS, stringResource(R.string.no_results, q), stringResource(R.string.no_results_body)) }

                else -> {
                    item { Label(pluralStringResource(R.plurals.results_count, list.size, list.size)) }
                    itemsIndexed(list, key = { _, h -> if (h is Hit.News) "n${h.item.id}" else "m${(h as Hit.Question).mcq.id}" }) { i, h ->
                        when (h) {
                            is Hit.News -> GroupedItem(groupPos(i, list.size), onClick = {
                                vm.saveRecent(q)
                                nav.navigate("reader/${h.item.id}")
                            }) {
                                Text(bold(h.item.oneLiner, q), style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(sp.xxs))
                                val kind = stringResource(if (h.inNote) R.string.kind_note else R.string.kind_oneliner)
                                Text("$kind · ${h.item.firstTopic} · ${shortDate(h.item.day)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            is Hit.Question -> GroupedItem(groupPos(i, list.size), onClick = {
                                vm.saveRecent(q)
                                if (h.mcq.itemId > 0) nav.navigate("reader/${h.mcq.itemId}")
                            }) {
                                Text(bold(h.mcq.question, q), style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(sp.xxs))
                                Text("${stringResource(R.string.kind_mcq)} · ${h.mcq.topic} · ${shortDate(h.mcq.day)} · ${h.mcq.optionList.getOrNull(h.mcq.answer).orEmpty()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The match in bold. */
private fun bold(text: String, q: String) = buildAnnotatedString {
    val i = if (q.isBlank()) -1 else text.lowercase().indexOf(q.trim().lowercase())
    if (i < 0) { append(text)
        return@buildAnnotatedString }
    append(text.substring(0, i))
    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(text.substring(i, i + q.trim().length)) }
    append(text.substring(i + q.trim().length))
}
