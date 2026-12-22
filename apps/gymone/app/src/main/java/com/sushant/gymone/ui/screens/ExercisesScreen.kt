package com.sushant.gymone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.gymone.R
import com.sushant.gymone.data.Equip
import com.sushant.gymone.data.Exercise
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Part
import com.sushant.gymone.ui.AppVm
import com.sushant.gymone.ui.GymData
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.components.BigButton
import com.sushant.gymone.ui.components.Btn
import com.sushant.gymone.ui.components.EmptyState
import com.sushant.gymone.ui.components.EndText
import com.sushant.gymone.ui.components.Models
import com.sushant.gymone.ui.components.PickChip
import com.sushant.gymone.ui.components.RoundButton
import com.sushant.gymone.ui.components.Sheet
import com.sushant.gymone.ui.components.groupShape
import com.sushant.gymone.ui.components.rememberHaptics
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.LocalSpacing



data class Filters(val equip: Set<Equip> = emptySet(), val fav: Boolean = false, val mine: Boolean = false) {
    val on: Boolean get() = equip.isNotEmpty() || fav || mine
}

/** Pure: which exercises match (unit-tested). Search also finds muscles and equipment. */
fun findExercises(query: String, part: Part?, f: Filters, favourites: Set<String>, planned: Set<String>): List<Exercise> {
    val words = query.trim().lowercase().split(' ', '-').filter { it.isNotEmpty() }
    return Library.all.filter { e ->
        val text = (listOf(e.name, e.part.label, e.equip.label) + e.primary).joinToString(" ").lowercase()
        (part == null || e.part == part) && (f.equip.isEmpty() || e.equip in f.equip) && (!f.fav || e.id in favourites) && (!f.mine || e.id in planned) && words.all { it in text }
    }.sortedWith(compareBy({ if (part == null && words.isEmpty()) it.part.ordinal else 0 }, { if (words.isNotEmpty() && words.none { w -> w in it.name.lowercase() }) 1 else 0 }, { it.name }))
}

@Composable
fun ExercisesScreen(vm: AppVm) {
    val nav = LocalNav.current
    val data by vm.data.collectAsStateWithLifecycle()
    val d = data ?: return
    ExerciseList(d, null, onOpen = { nav.go("exercise/$it") }) { ex ->
        val days = d.plan.filter { it.exerciseId == ex.id }.map { it.day }.distinct().sorted()
        if (days.isNotEmpty()) EndText(days.joinToString { Library.dayNames[it - 1] }, true)
    }
}

/** Opened from Plan: the same list, each row with an add button for that day. */
@Composable
fun PickScreen(vm: AppVm, day: Int) {
    val nav = LocalNav.current
    val h = rememberHaptics()
    val data by vm.data.collectAsStateWithLifecycle()
    val d = data ?: return
    val s = MaterialTheme.colorScheme
    ExerciseList(d, day, onOpen = { nav.go("exercise/$it") }, onBack = { nav.popBackStack() }) { ex ->
        val on = d.plan.any { it.day == day && it.exerciseId == ex.id }
        RoundButton(
            if (on) R.drawable.ic_check else R.drawable.ic_add, if (on) "Remove ${ex.name} from ${Library.dayNames[day - 1]}" else "Add ${ex.name} to ${Library.dayNames[day - 1]}", "pick_${ex.id}",
            bg = if (on) LocalAppColors.current.big else s.secondaryContainer, fg = if (on) LocalAppColors.current.onBig else s.onSecondaryContainer,
        ) { h.tick(); vm.toggleDay(day, ex.id) }
    }
}

@Composable
fun Thumb(ex: Exercise, size: Dp) {
    Box(Modifier.size(size).clip(MaterialTheme.shapes.medium).background(LocalAppColors.current.hero)) {
        Image(Models.thumbBitmap(LocalContext.current, ex.part), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
fun ExerciseList(d: GymData, day: Int?, onOpen: (String) -> Unit, onBack: (() -> Unit)? = null, trailing: @Composable (Exercise) -> Unit) {
    val sp = LocalSpacing.current
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var typing by rememberSaveable { mutableStateOf(false) }
    var part by rememberSaveable { mutableStateOf<Part?>(null) }
    var equip by rememberSaveable { mutableStateOf(listOf<String>()) }
    var fav by rememberSaveable { mutableStateOf(false) }
    var mine by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val filters = Filters(equip.map { Equip.valueOf(it) }.toSet(), fav, mine)
    val planned = remember(d.plan) { d.plan.map { it.exerciseId }.toSet() }
    val searching = typing || query.isNotEmpty()
    // while searching, the whole library is searched, not only the chosen body part
    val list = remember(query, part, filters, d.favourites, planned, searching) { findExercises(query, if (searching) null else part, filters, d.favourites, planned) }
    val state = rememberLazyListState()
    fun leaveSearch() { query = ""; typing = false; focus.clearFocus() }
    BackHandler(searching) { leaveSearch() }
    LaunchedEffect(query, part, filters) { state.scrollToItem(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        if (onBack != null && day != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack, Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") }
                Text("Add to ${Library.dayNames[day - 1]}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            }
        }
        SearchField(query, searching, filters.on, { query = it }, { if (it) typing = true }, { leaveSearch() }, { sheet = true })
        AnimatedVisibility(!searching) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = sp.screen), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                PickChip("All", part == null, "part_all") { part = null }
                Part.entries.forEach { p -> PickChip(p.label, part == p, "part_${p.name.lowercase()}") { part = p } }
            }
        }
        if (filters.on) {
            Row(Modifier.fillMaxWidth().padding(horizontal = sp.gutter), verticalAlignment = Alignment.CenterVertically) {
                val what = filters.equip.map { it.label } + listOfNotNull(if (fav) "Favourites" else null, if (mine) "In my plan" else null)
                Text(what.joinToString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).testTag("filter_text"))
                TextButton({ equip = emptyList(); fav = false; mine = false }, Modifier.testTag("filter_clear_line")) { Text("Clear") }
            }
        } else {
            Spacer(Modifier.height(sp.s))
        }
        if (list.isEmpty()) {
            EmptyState(R.drawable.ic_search, "No exercise found", if (filters.on) "Try fewer filters or another word." else "Try another word, like curl or chest.", Modifier.verticalScroll(rememberScrollState()))
        } else {
            LazyColumn(Modifier.weight(1f).testTag("exercise_list"), state, PaddingValues(start = sp.screen, end = sp.screen, bottom = sp.xl), verticalArrangement = Arrangement.spacedBy(sp.xxs)) {
                itemsIndexed(list, key = { _, e -> e.id }) { i, e ->
                    ExerciseRow(i, list.size, e, query, { focus.clearFocus(); onOpen(e.id) }) { trailing(e) }
                }
            }
        }
    }
    if (sheet) {
        FilterSheet(filters, planned, d.favourites, if (searching) null else part, query, { sheet = false }) { f -> equip = f.equip.map { it.name }; fav = f.fav; mine = f.mine; sheet = false }
    }
}

@Composable
private fun ExerciseRow(i: Int, n: Int, e: Exercise, query: String, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    val sp = LocalSpacing.current
    Row(
        Modifier.fillMaxWidth().clip(groupShape(i, n)).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onClick).padding(sp.s).testTag("ex_${e.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(e, Dimens.thumb)
        Spacer(Modifier.width(sp.m))
        Column(Modifier.weight(1f)) {
            Text(mark(e.name, query), style = MaterialTheme.typography.titleMedium)
            Text("${e.part.label}, ${e.equip.label.lowercase()}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(sp.s))
        trailing()
        Spacer(Modifier.width(sp.s))
    }
}

/** Underlines the part of the name that matches the search. */
private fun mark(name: String, query: String): AnnotatedString = buildAnnotatedString {
    val q = query.trim()
    val at = if (q.isEmpty()) -1 else name.indexOf(q, ignoreCase = true)
    if (at < 0) { append(name) } else {
        append(name.substring(0, at))
        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(name.substring(at, at + q.length)) }
        append(name.substring(at + q.length))
    }
}

@Composable
private fun SearchField(query: String, searching: Boolean, filtered: Boolean, onQuery: (String) -> Unit, onFocus: (Boolean) -> Unit, onLeave: () -> Unit, onFilter: () -> Unit) {
    val sp = LocalSpacing.current
    val s = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val fr = remember { FocusRequester() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = sp.screen, vertical = sp.s).heightIn(min = Dimens.searchBar).clip(CircleShape).background(s.surfaceContainerHigh)
            .clickable(remember { MutableInteractionSource() }, null) { fr.requestFocus() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searching) {
            IconButton(onLeave, Modifier.testTag("search_back")) { Icon(painterResource(R.drawable.ic_arrow_back), "Close search") }
        } else {
            Box(Modifier.size(Dimens.touchTarget), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_search), null, tint = s.onSurfaceVariant) }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text("Search exercises", style = MaterialTheme.typography.bodyLarge, color = s.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics { })
            BasicTextField(
                query, onQuery, Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).focusRequester(fr).onFocusChanged { onFocus(it.isFocused) }.semantics { contentDescription = "Search exercises" }.testTag("search_field"),
                singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = s.onSurface), cursorBrush = SolidColor(s.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                decorationBox = { inner -> Box(Modifier.heightIn(min = Dimens.touchTarget), contentAlignment = Alignment.CenterStart) { inner() } },
            )
        }
        if (query.isNotEmpty()) IconButton({ onQuery("") }, Modifier.testTag("search_clear")) { Icon(painterResource(R.drawable.ic_close), "Clear search") }
        IconButton(onFilter, Modifier.testTag("open_filter")) {
            Icon(painterResource(if (filtered) R.drawable.ic_tune_filled else R.drawable.ic_tune), if (filtered) "Filters, on" else "Filters", tint = if (filtered) s.primary else s.onSurfaceVariant)
        }
        Spacer(Modifier.width(sp.xs))
    }
}

@Composable
private fun FilterSheet(start: Filters, planned: Set<String>, favourites: Set<String>, part: Part?, query: String, onClose: () -> Unit, onApply: (Filters) -> Unit) {
    val sp = LocalSpacing.current
    var f by remember { mutableStateOf(start) }
    val n = remember(f) { findExercises(query, part, f, favourites, planned).size }
    Sheet(onClose, "Filter", tag = "filter_sheet") {
        Text("Equipment", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            Equip.entries.forEach { e -> PickChip(e.label, e in f.equip, "equip_${e.name.lowercase()}") { f = f.copy(equip = if (e in f.equip) f.equip - e else f.equip + e) } }
        }
        Spacer(Modifier.height(sp.m))
        ToggleLine("Favourites only", f.fav, "filter_fav") { f = f.copy(fav = it) }
        ToggleLine("Already in my plan", f.mine, "filter_mine") { f = f.copy(mine = it) }
        Spacer(Modifier.height(sp.m))
        Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            BigButton("Clear", { f = Filters() }, Modifier.weight(1f).testTag("filter_clear"), Btn.OUTLINE)
            BigButton("Show $n", { onApply(f) }, Modifier.weight(1f).testTag("filter_apply"))
        }
    }
}

@Composable
private fun ToggleLine(text: String, on: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    val h = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.button).clickable(role = Role.Switch) { h.tick(); onChange(!on) }.semantics { stateDescription = if (on) "On" else "Off" }.testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Switch(on, null)
    }
}
