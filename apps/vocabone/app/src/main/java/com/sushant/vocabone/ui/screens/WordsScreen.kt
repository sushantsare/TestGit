@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.sushant.vocabone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.core.os.bundleOf
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sushant.vocabone.R
import com.sushant.vocabone.data.WordFull
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.LocalSnack
import com.sushant.vocabone.ui.components.EmptyState
import com.sushant.vocabone.ui.components.EmptyType
import com.sushant.vocabone.ui.components.GroupedItem
import com.sushant.vocabone.ui.components.WordRowContent
import com.sushant.vocabone.ui.components.groupPos
import com.sushant.vocabone.ui.components.polygonShape
import com.sushant.vocabone.ui.components.rememberHaptics
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.Dimens
import com.sushant.vocabone.ui.theme.LocalSpacing
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.launch

private const val AZ = "ABCDEFGHIJKLMNOPQRSTUVWXYZ#"
private const val AZ_MIN_WORDS = 30

/** First letter bucket: A–Z, everything else under #. */
fun letterOf(text: String): Char = text.trim().firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'

data class Section(val letter: Char, val words: List<WordFull>)

fun sections(list: List<WordFull>): List<Section> =
    list.groupBy { letterOf(it.word.text) }.toSortedMap(compareBy { if (it == '#') '{' else it }).map { (k, v) -> Section(k, v.sortedBy { it.word.norm }) }

@Composable
fun WordsScreen(vm: AppVm) {
    val words by vm.words.collectAsStateWithLifecycle()
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val list = words
    val deleted = stringResource(R.string.word_deleted, "%s")
    val undo = stringResource(R.string.undo)
    // expanded windows (≥ 840 dp): list-detail, the list pane beside the selected word's page (DESIGN_SPEC)
    val expanded = LocalConfiguration.current.screenWidthDp >= Dimens.expandedWidth
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    if (expanded && selected != null) BackHandler { selected = null }
    val content: @Composable () -> Unit = {
        WordsContent(
            words = list,
            onSearch = { nav.go("search") },
            onOpen = {
                if (expanded) {
                    selected = it.word.id
                } else {
                    nav.go("word/${it.word.id}")
                }
            },
            onAdd = { nav.go("edit?id=0&word=") },
            onDelete = { w ->
                if (selected == w.word.id) selected = null
                vm.delete(w) { gone -> snack.show(deleted.replace("%s", gone.word.text), undo) { vm.restore(gone) } }
            },
            onMenu = { nav.go(it) },
        )
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!expanded) {
            content()
        } else {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(LocalSpacing.current.listPaneWidth).fillMaxHeight()) { content() }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(Modifier.weight(1f).fillMaxHeight().testTag("detail_pane")) {
                    val id = selected
                    if (id == null) {
                        EmptyState(EmptyType.CLEARED, stringResource(R.string.pick_a_word_title), stringResource(R.string.pick_a_word_body), icon = null)
                    } else {
                        key(id) {
                            val owner = checkNotNull(LocalViewModelStoreOwner.current)
                            val base = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty
                            val extras = MutableCreationExtras(base).apply { set(DEFAULT_ARGS_KEY, bundleOf("id" to id)) }
                            WordDetailScreen(id, viewModel(key = "pane_word_$id", extras = extras), onBack = { selected = null })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WordsContent(
    words: List<WordFull>?,
    onSearch: () -> Unit,
    onOpen: (WordFull) -> Unit,
    onAdd: () -> Unit,
    onDelete: (WordFull) -> Unit,
    onMenu: (String) -> Unit,
    selectedId: Long? = null,
) {
    val sp = LocalSpacing.current
    val state = rememberLazyListState()
    val secs = remember(words) { sections(words.orEmpty()) }
    // list index of each letter header (header + its items)
    val headerIndex = remember(secs) {
        var i = 0
        secs.associate { s -> (s.letter to i).also { i += 1 + s.words.size } }
    }
    val expanded by remember { derivedStateOf { state.firstVisibleItemIndex == 0 || !state.isScrollInProgress || state.lastScrolledBackward } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            SearchPill(onSearch, onMenu)
            if (words != null && words.isNotEmpty()) {
                val n = NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")).format(words.size)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) { append(n) }
                        append(" ")
                        append(pluralStringResource(R.plurals.word_count_suffix, words.size))
                    },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = sp.l + sp.xs, top = sp.m, bottom = sp.xs).testTag("word_count"),
                )
            }
            when {
                words == null -> Spacer(Modifier.weight(1f))

                words.isEmpty() -> Box(Modifier.weight(1f)) {
                    EmptyState(
                        EmptyType.FIRST_TIME, stringResource(R.string.empty_words_title), stringResource(R.string.empty_words_body),
                        illustration = {
                            Box(
                                Modifier.size(sp.emptyBadge).clip(polygonShape(MaterialShapes.Cookie9Sided)).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) { Icon(painterResource(R.drawable.ic_book_5_filled), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(sp.emptyGlyph)) }
                        },
                        actionLabel = stringResource(R.string.add_word), onAction = onAdd,
                    )
                }

                else -> Box(Modifier.weight(1f)) {
                    val showAz = words.size >= AZ_MIN_WORDS
                    LazyColumn(
                        state = state, modifier = Modifier.fillMaxSize().testTag("words_list"),
                        contentPadding = PaddingValues(start = sp.m, end = if (showAz) sp.xl + sp.xxs else sp.m, bottom = sp.fabHeight + sp.xxl),
                        verticalArrangement = Arrangement.spacedBy(sp.groupGap),
                    ) {
                        secs.forEach { sec ->
                            stickyHeader(key = "h_${sec.letter}", contentType = "header") { LetterHeader(sec) }
                            sec.words.forEachIndexed { i, w ->
                                item(key = w.word.id, contentType = "word") {
                                    GroupedItem(
                                        groupPos(i, sec.words.size),
                                        modifier = Modifier.animateItem().testTag("word_${w.word.id}"),
                                        onClick = { onOpen(w) }, onLongClick = { onDelete(w) },
                                        selected = selectedId == w.word.id,
                                    ) { WordRowContent(w) }
                                }
                            }
                        }
                    }
                    if (showAz) AzScroller(state, headerIndex, Modifier.align(Alignment.CenterEnd))
                }
            }
        }
        if (words != null && words.isNotEmpty()) {
            ExtendedFloatingActionButton(
                onClick = onAdd, expanded = expanded,
                icon = { Icon(painterResource(R.drawable.ic_add), null) },
                text = { Text(stringResource(R.string.add_word)) },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(sp.l).testTag("fab_add"),
            )
        }
    }
}

@Composable
private fun SearchPill(onSearch: () -> Unit, onMenu: (String) -> Unit) {
    val sp = LocalSpacing.current
    var menu by remember { mutableStateOf(false) }
    Surface(
        onClick = onSearch, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = sp.m, vertical = sp.s).heightIn(min = sp.searchHeight).testTag("search_bar"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = sp.l + sp.xxs, end = sp.xs)) {
            Icon(painterResource(R.drawable.ic_search), null)
            Spacer(Modifier.width(sp.l - sp.xxs))
            Text(stringResource(R.string.search_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.testTag("words_menu")) { Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.mistakes_list)) }, onClick = {
                        menu = false
                        onMenu("mistakes")
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.backup)) }, onClick = {
                        menu = false
                        onMenu("settings")
                    })
                }
            }
        }
    }
}

@Composable
private fun LetterHeader(sec: Section) {
    val sp = LocalSpacing.current
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(start = sp.s, top = sp.m, bottom = sp.s).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(sec.letter.toString(), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(sp.m))
        Text(pluralStringResource(R.plurals.letter_count, sec.words.size, sec.words.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A–Z fast scroller: tap or drag; a tick per letter change. Hidden under 30 words. */
@Composable
private fun AzScroller(state: LazyListState, headerIndex: Map<Char, Int>, modifier: Modifier) {
    val sp = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    var height by remember { mutableIntStateOf(1) }
    var active by remember { mutableStateOf<Char?>(null) }
    val current by remember(headerIndex) {
        derivedStateOf { headerIndex.entries.lastOrNull { it.value <= state.firstVisibleItemIndex }?.key }
    }
    val small = LocalConfiguration.current.screenHeightDp < 640
    val letters = if (small) "ACEGIKMOQSUWY#" else AZ
    fun jump(y: Float) {
        val i = (y / height * letters.length).toInt().coerceIn(0, letters.lastIndex)
        val l = letters[i]
        val target = headerIndex[l] ?: headerIndex.entries.firstOrNull { it.key >= l }?.value ?: return
        if (active != l) { active = l
            haptics.tick() }
        scope.launch { state.scrollToItem(target) }
    }
    val label = stringResource(R.string.search_hint)
    Column(
        modifier.fillMaxHeight().padding(vertical = sp.xl).width(sp.azBarWidth + sp.s)
            .onSizeChanged { height = it.height.coerceAtLeast(1) }
            .pointerInput(headerIndex) { detectTapGestures { jump(it.y) } }
            .pointerInput(headerIndex) { detectVerticalDragGestures(onDragEnd = { active = null }, onDragCancel = { active = null }) { ch, _ -> jump(ch.position.y) } }
            .semantics { contentDescription = label }.testTag("az_scroller"),
        verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        letters.forEach { c ->
            val on = c == (active ?: current)
            Box(
                Modifier.size(sp.l + sp.xxs).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    c.toString(), style = MaterialTheme.typography.labelSmall,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
