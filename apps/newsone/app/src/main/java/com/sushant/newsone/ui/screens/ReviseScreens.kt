@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.newsone.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.newsone.R
import com.sushant.newsone.data.FlashCard
import com.sushant.newsone.data.Item
import com.sushant.newsone.data.Topics
import com.sushant.newsone.data.today
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.LocalNav
import com.sushant.newsone.ui.components.DayHeader
import com.sushant.newsone.ui.components.EmptyState
import com.sushant.newsone.ui.components.EmptyType
import com.sushant.newsone.ui.components.GroupedItem
import com.sushant.newsone.ui.components.HeroCard
import com.sushant.newsone.ui.components.OneLinerCard
import com.sushant.newsone.ui.components.ScreenScaffold
import com.sushant.newsone.ui.components.TabTitle
import com.sushant.newsone.ui.components.Tile
import com.sushant.newsone.ui.components.TopicTag
import com.sushant.newsone.ui.components.groupPos
import com.sushant.newsone.ui.components.rememberHaptics
import com.sushant.newsone.ui.components.shortDate
import com.sushant.newsone.ui.theme.AppEffects
import com.sushant.newsone.ui.theme.FlashcardShape
import com.sushant.newsone.ui.theme.LocalSpacing
import com.sushant.newsone.ui.theme.rememberReducedMotion
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Monday–Sunday of the latest finished or current week (the weekly set is "ready Sunday"). */
private fun weekRange(today: Long): Pair<Long, Long> {
    val d = LocalDate.ofEpochDay(today)
    val mon = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return mon.toEpochDay() to minOf(mon.plusDays(6).toEpochDay(), today)
}

@Composable
fun ReviseScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val today by vm.todayFlow.collectAsStateWithLifecycle()
    val due by produceState(0, today) { value = vm.repo.dueCardCount() }
    val bookmarks by vm.repo.observeBookmarks().collectAsStateWithLifecycle(emptyList())
    val (wFrom, wTo) = weekRange(today)
    val sunday = LocalDate.ofEpochDay(today).dayOfWeek == DayOfWeek.SUNDAY
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabTitle(stringResource(R.string.revise_title))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            HeroCard(onClick = { nav.navigate("flash") }, tag = "revise_flash") {
                Icon(painterResource(R.drawable.ic_style_filled), null)
                Spacer(Modifier.height(sp.s))
                Text(stringResource(R.string.flashcards), style = MaterialTheme.typography.titleMedium)
                Text(if (due > 0) pluralStringResource(R.plurals.cards_due, due, due) else stringResource(R.string.no_cards_due), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(sp.s))
            Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                Tile(
                    R.drawable.ic_event_repeat, stringResource(R.string.weekly_set),
                    if (sunday) stringResource(R.string.weekly_ready, shortDate(wFrom), shortDate(wTo)) else stringResource(R.string.weekly_soon, shortDate(wFrom), shortDate(wTo)),
                    Modifier.weight(1f), "revise_weekly",
                ) { nav.navigate("weekly") }
                Tile(R.drawable.ic_calendar_month, stringResource(R.string.month_calendar), LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)), Modifier.weight(1f), "revise_calendar") { nav.navigate("calendar") }
            }
            Row(Modifier.fillMaxWidth().padding(start = sp.xs, end = sp.s, top = sp.l, bottom = sp.s), verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.bookmarks), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (bookmarks.size > 3) Text(stringResource(R.string.see_all, bookmarks.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { nav.navigate("bookmarks") }.padding(sp.s).testTag("see_bookmarks"))
            }
            if (bookmarks.isEmpty()) {
                Text(stringResource(R.string.no_bookmarks_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = sp.xs))
            }
            val shown = bookmarks.take(5)
            shown.forEachIndexed { i, it -> BookmarkRow(it, groupPos(i, shown.size)) { nav.navigate("reader/${it.id}") } }
            Spacer(Modifier.height(sp.xl))
        }
    }
}

@Composable
private fun BookmarkRow(item: Item, pos: com.sushant.newsone.ui.components.GroupPos, onClick: () -> Unit) {
    GroupedItem(pos, onClick = onClick, modifier = Modifier.testTag("bm_${item.id}")) {
        Text(item.oneLiner, style = MaterialTheme.typography.bodyLarge, maxLines = 3)
        val extra = if (item.note.isNotBlank()) " · " + stringResource(R.string.has_note) else ""
        Text("${item.firstTopic} · ${shortDate(item.day)}$extra", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun BookmarksScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val list by vm.repo.observeBookmarks().collectAsStateWithLifecycle(emptyList())
    ScreenScaffold(stringResource(R.string.bookmarks), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            if (list.isEmpty()) EmptyState(EmptyType.CLEARED, stringResource(R.string.no_bookmarks), stringResource(R.string.no_bookmarks_hint))
            list.forEachIndexed { i, it -> BookmarkRow(it, groupPos(i, list.size)) { nav.navigate("reader/${it.id}") } }
            Spacer(Modifier.height(sp.xl))
        }
    }
}

/** Flashcards: question on the front, tap (or swipe up) to flip; Knew it / Didn't know (smart repeat). */
@Composable
fun FlashcardScreen(vm: AppVm, from: Long, to: Long, topicArg: String) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val reduced = rememberReducedMotion()
    var topic by rememberSaveable { mutableStateOf(topicArg) }
    var span by rememberSaveable { mutableIntStateOf(if (from > 0) -1 else 30) }
    var menu by remember { mutableStateOf(false) }
    val t = today()
    val (f, tt) = if (span < 0) from to (if (to > 0) to else t) else (t - span) to t
    val cards by produceState<List<FlashCard>?>(null, f, tt, topic) { value = vm.repo.cards(f, tt, topic.ifEmpty { null }, dueOnly = true) }
    var index by rememberSaveable(f, tt, topic) { mutableIntStateOf(0) }
    var flipped by rememberSaveable(index) { mutableStateOf(false) }
    val rot by animateFloatAsState(if (flipped) 180f else 0f, if (reduced) androidx.compose.animation.core.snap() else AppEffects.flip(), label = "flip")

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }, modifier = Modifier.testTag("flash_close")) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
            Text(stringResource(R.string.flashcards), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.testTag("flash_filter")) { Icon(painterResource(R.drawable.ic_tune), stringResource(R.string.filter)) }
                DropdownMenu(menu, { menu = false }) {
                    listOf(7 to R.string.range_7, 30 to R.string.range_30, 365 to R.string.range_365).forEach { (d, label) ->
                        DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = {
                            span = d
                            menu = false
                        })
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.filter_any_topic)) }, onClick = {
                        topic = ""
                        menu = false
                    })
                    Topics.all.forEach { tp ->
                        DropdownMenuItem(text = { Text(tp) }, onClick = {
                            topic = tp
                            menu = false
                        })
                    }
                }
            }
        }
        val list = cards
        when {
            list == null -> Box(Modifier.weight(1f))

            list.isEmpty() || index >= list.size -> Box(Modifier.weight(1f)) {
                EmptyState(EmptyType.CLEARED, stringResource(if (list.isEmpty()) R.string.no_cards_title else R.string.cards_done_title), stringResource(if (list.isEmpty()) R.string.no_cards_body else R.string.cards_done_body))
            }

            else -> {
                val c = list[index]
                LinearProgressIndicator(progress = { (index + 1f) / list.size }, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.readerMargin).height(sp.progressHeight).clip(CircleShape))
                val front = stringResource(R.string.tap_to_flip)
                Surface(
                    shape = FlashcardShape, color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(sp.l)
                        .graphicsLayer {
                            rotationY = rot
                            cameraDistance = 12f * density
                        }
                        .clip(FlashcardShape)
                        .clickable { flipped = !flipped }
                        .pointerInput(index) { detectVerticalDragGestures { _, dy -> if (dy < -8f) flipped = true } }
                        .semantics { contentDescription = if (flipped) c.back else "${c.front}. $front" }
                        .testTag("flashcard"),
                ) {
                    Column(Modifier.fillMaxSize().padding(sp.xl).graphicsLayer { rotationY = if (rot > 90f) 180f else 0f }) {
                        TopicTag(c.item.firstTopic)
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            Text(if (rot > 90f) c.back else c.front, style = MaterialTheme.typography.headlineMedium)
                        }
                        if (rot <= 90f) Text(front, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = sp.readerMargin, vertical = sp.m), horizontalArrangement = Arrangement.spacedBy(sp.s + sp.xxs)) {
                    FilledTonalButton(onClick = {
                        haptics.tick()
                        vm.answerCard(c, false)
                        index++
                    }, modifier = Modifier.weight(1f).height(sp.buttonHeight).testTag("didnt_know")) { Text(stringResource(R.string.didnt_know)) }
                    Button(onClick = {
                        haptics.confirm()
                        vm.answerCard(c, true)
                        index++
                    }, modifier = Modifier.weight(1f).height(sp.buttonHeight).testTag("knew_it")) { Text(stringResource(R.string.knew_it)) }
                }
            }
        }
    }
}

/** Month calendar: days with news shaded, the selected day's one-liners below. */
@Composable
fun CalendarScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val today by vm.todayFlow.collectAsStateWithLifecycle()
    var ym by rememberSaveable { mutableStateOf(YearMonth.from(LocalDate.ofEpochDay(today)).toString()) }
    val month = YearMonth.parse(ym)
    var selected by rememberSaveable { mutableStateOf(today) }
    val first = month.atDay(1).toEpochDay()
    val last = month.atEndOfMonth().toEpochDay()
    val days by remember(first, last) { vm.repo.observeDaysWithItems(first, last) }.collectAsStateWithLifecycle(emptyList())
    val items by remember(selected) { vm.repo.observeDay(selected) }.collectAsStateWithLifecycle(emptyList())
    val title = month.atDay(1).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
    ScreenScaffold(title, onBack = { nav.popBackStack() }, actions = {
        IconButton(onClick = { ym = month.minusMonths(1).toString() }, modifier = Modifier.testTag("cal_prev")) { Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.previous_month)) }
        IconButton(onClick = { if (month < YearMonth.now()) ym = month.plusMonths(1).toString() }, enabled = month < YearMonth.now(), modifier = Modifier.testTag("cal_next")) { Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_month)) }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            Row(Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                    Text(d, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            val lead = month.atDay(1).dayOfWeek.value - 1
            val cells = lead + month.lengthOfMonth()
            for (row in 0 until (cells + 6) / 7) {
                Row(Modifier.fillMaxWidth().padding(vertical = sp.xxs)) {
                    for (col in 0 until 7) {
                        val n = row * 7 + col - lead + 1
                        if (n < 1 || n > month.lengthOfMonth()) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val day = month.atDay(n).toEpochDay()
                            val has = day in days
                            val sel = day == selected
                            Surface(
                                shape = CircleShape,
                                color = when { sel -> cs.primary;
                                    has -> cs.surfaceContainer;
                                    else -> androidx.compose.ui.graphics.Color.Transparent },
                                contentColor = if (sel) {
                                    cs.onPrimary
                                } else if (day > today) {
                                    cs.onSurface.copy(alpha = 0.38f)
                                } else {
                                    cs.onSurface
                                },
                                modifier = Modifier.weight(1f).height(sp.calendarCell).padding(horizontal = sp.xxs).clip(CircleShape)
                                    .clickable(enabled = day <= today) { selected = day }.testTag("cal_$n"),
                            ) { Box(contentAlignment = Alignment.Center) { Text(n.toString(), style = MaterialTheme.typography.labelLarge) } }
                        }
                    }
                }
            }
            DayHeader(selected, today, items.size)
            if (items.isEmpty()) {
                Text(stringResource(R.string.no_news_day), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(sp.s))
            } else {
                OneLinerCard(items, onOpen = { nav.navigate("reader/${it.id}") })
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}

/** Weekly revision set: this week's one-liners + a weekly quiz. */
@Composable
fun WeeklyScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val today by vm.todayFlow.collectAsStateWithLifecycle()
    val (from, to) = weekRange(today)
    val items by produceState(emptyList<Item>(), from, to) { value = vm.repo.itemsForPdf(from, to, false) }
    ScreenScaffold(stringResource(R.string.weekly_set), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
                Text(stringResource(R.string.weekly_body, shortDate(from), shortDate(to), items.size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(sp.xs))
                if (items.isEmpty()) EmptyState(EmptyType.CLEARED, stringResource(R.string.weekly_empty), stringResource(R.string.weekly_empty_body))
                items.groupBy { it.day }.forEach { (day, list) ->
                    DayHeader(day, today, list.size)
                    OneLinerCard(list, onOpen = { nav.navigate("reader/${it.id}") })
                }
                Spacer(Modifier.height(sp.l))
            }
            Button(
                onClick = { nav.navigate("play?type=weekly&from=$from&to=$to&count=20") }, enabled = items.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = sp.readerMargin, vertical = sp.m).height(sp.buttonHeight).testTag("weekly_quiz"),
            ) { Text(stringResource(R.string.weekly_quiz)) }
        }
    }
}
