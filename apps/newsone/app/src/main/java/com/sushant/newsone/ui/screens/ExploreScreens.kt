package com.sushant.newsone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.newsone.R
import com.sushant.newsone.data.Extract
import com.sushant.newsone.data.ExtractRow
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.LocalNav
import com.sushant.newsone.ui.components.EmptyState
import com.sushant.newsone.ui.components.EmptyType
import com.sushant.newsone.ui.components.GroupedItem
import com.sushant.newsone.ui.components.ScreenScaffold
import com.sushant.newsone.ui.components.TabTitle
import com.sushant.newsone.ui.components.groupPos
import com.sushant.newsone.ui.components.shortDate
import com.sushant.newsone.ui.theme.LocalSpacing
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The five Explore sections, each with a count or the next item. */
@Composable
fun ExploreScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val counts by vm.repo.observeKindCounts().collectAsStateWithLifecycle(emptyList())
    val threads by vm.repo.observeThreads().collectAsStateWithLifecycle(emptyList())
    val days by vm.repo.observeKind(Extract.DAY).collectAsStateWithLifecycle(emptyList())
    fun n(kind: String) = counts.firstOrNull { it.kind == kind }?.n ?: 0
    val nextDay = remember(days) { nextImportantDay(days) }
    val rows = listOf(
        Section(R.drawable.ic_timeline, R.string.story_threads, pluralStringResource(R.plurals.threads_count, threads.size, threads.size), "threads", "ex_threads"),
        Section(R.drawable.ic_badge, R.string.whos_who, pluralStringResource(R.plurals.appointments_count, n(Extract.WHO), n(Extract.WHO)), "table/${Extract.WHO}", "ex_who"),
        Section(R.drawable.ic_pin, R.string.numbers_sheet, pluralStringResource(R.plurals.numbers_count, n(Extract.NUMBER), n(Extract.NUMBER)), "table/${Extract.NUMBER}", "ex_numbers"),
        Section(R.drawable.ic_emoji_events, R.string.awards_sports, pluralStringResource(R.plurals.winners_count, n(Extract.AWARD) + n(Extract.SPORT), n(Extract.AWARD) + n(Extract.SPORT)), "table/awards", "ex_awards"),
        Section(R.drawable.ic_event, R.string.important_days, nextDay?.let { stringResource(R.string.next_day, it.second, it.first) } ?: stringResource(R.string.days_count, BuiltInDays.list.size), "table/${Extract.DAY}", "ex_days"),
    )
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabTitle(stringResource(R.string.explore_title))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            rows.forEachIndexed { i, r ->
                GroupedItem(groupPos(i, rows.size), onClick = { nav.navigate(r.route) }, modifier = Modifier.testTag(r.tag)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(r.icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(sp.l))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(r.title), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                            Text(r.sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(stringResource(R.string.explore_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(sp.s))
        }
    }
}

/** One Explore section row. */
private data class Section(val icon: Int, val title: Int, val sub: String, val route: String, val tag: String)

/** Days built into the app (stable dates) plus days found in the news. */
object BuiltInDays {
    val list = listOf(
        "1 January" to "Global Family Day", "12 January" to "National Youth Day", "24 January" to "National Girl Child Day", "25 January" to "National Voters' Day",
        "30 January" to "Martyrs' Day", "4 February" to "World Cancer Day", "21 February" to "International Mother Language Day", "28 February" to "National Science Day",
        "8 March" to "International Women's Day", "22 March" to "World Water Day", "22 March" to "Bihar Diwas", "7 April" to "World Health Day", "22 April" to "Earth Day",
        "24 April" to "National Panchayati Raj Day", "1 May" to "International Labour Day", "11 May" to "National Technology Day", "5 June" to "World Environment Day",
        "21 June" to "International Yoga Day", "1 July" to "National Doctors' Day", "11 July" to "World Population Day", "29 July" to "International Tiger Day",
        "29 August" to "National Sports Day", "5 September" to "Teachers' Day", "14 September" to "Hindi Diwas", "2 October" to "Gandhi Jayanti",
        "31 October" to "National Unity Day", "14 November" to "Children's Day", "26 November" to "Constitution Day", "1 December" to "World AIDS Day",
        "14 December" to "National Energy Conservation Day",
    )
}

private val dm = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)

/** The next day on or after today: (name, "14 Dec"). */
private fun nextImportantDay(found: List<ExtractRow>): Pair<String, String>? {
    val now = MonthDay.now()
    val all = (BuiltInDays.list + found.map { it.value to it.key }).mapNotNull { (date, name) ->
        runCatching { MonthDay.parse(date, dm) to name }.getOrNull()
    }.distinctBy { it.second.lowercase() }
    val next = all.filter { !it.first.isBefore(now) }.minByOrNull { it.first } ?: all.minByOrNull { it.first } ?: return null
    return next.second to next.first.atYear(LocalDate.now().year).format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
}

@Composable
fun ThreadsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val threads by vm.repo.observeThreads().collectAsStateWithLifecycle(emptyList())
    ScreenScaffold(stringResource(R.string.story_threads), onBack = { nav.popBackStack() }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = sp.screen)) {
            if (threads.isEmpty()) item { EmptyState(EmptyType.FIRST_TIME, stringResource(R.string.threads_empty), stringResource(R.string.explore_fills)) }
            itemsIndexed(threads, key = { _, t -> t.key }) { i, t ->
                GroupedItem(groupPos(i, threads.size), onClick = { nav.navigate("thread/${android.net.Uri.encode(t.key)}") }, modifier = Modifier.testTag("thread_$i")) {
                    Text(t.key.replaceFirstChar { it.titlecase(Locale.ENGLISH) }, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                    Text(stringResource(R.string.thread_sub, pluralStringResource(R.plurals.updates_count, t.n, t.n), shortDate(t.lastDay)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** A story thread: dated updates on a timeline; tap one to read it. */
@Composable
fun ThreadScreen(vm: AppVm, key: String) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val items by remember(key) { vm.repo.observeThread(key) }.collectAsStateWithLifecycle(emptyList())
    ScreenScaffold(key.replaceFirstChar { it.titlecase(Locale.ENGLISH) }, onBack = { nav.popBackStack() }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(horizontal = sp.screen)) {
            if (items.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.thread_range, pluralStringResource(R.plurals.updates_count, items.size, items.size), shortDate(items.last().day), shortDate(items.first().day)),
                        style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.padding(start = sp.xs, top = sp.s, bottom = sp.m),
                    )
                }
            }
            itemsIndexed(items, key = { _, it -> it.id }) { i, it ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.width(sp.xl).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                        if (i < items.lastIndex) Box(Modifier.padding(top = sp.l).width(sp.timelineLine).fillMaxHeight().background(cs.surfaceContainerHighest))
                        Box(Modifier.padding(top = sp.l).size(sp.timelineDot).clip(CircleShape).background(cs.primary))
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium, color = cs.surfaceContainer,
                        modifier = Modifier.weight(1f).padding(bottom = sp.m).clip(MaterialTheme.shapes.medium).clickable { nav.navigate("reader/${it.id}") }.testTag("event_$i"),
                    ) {
                        Column(Modifier.padding(horizontal = sp.l, vertical = sp.m)) {
                            Text(shortDate(it.day), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = cs.primary)
                            Spacer(Modifier.height(sp.xxs))
                            Text(it.oneLiner, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}

/** Who's who · Numbers sheet · Awards & sports · Important days: a searchable 3-column table. */
@Composable
fun TableScreen(vm: AppVm, kind: String) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val awards by vm.repo.observeKind(Extract.AWARD).collectAsStateWithLifecycle(emptyList())
    val sports by vm.repo.observeKind(Extract.SPORT).collectAsStateWithLifecycle(emptyList())
    val rows by remember(kind) { vm.repo.observeKind(if (kind == "awards") Extract.AWARD else kind) }.collectAsStateWithLifecycle(emptyList())
    var filter by rememberSaveable { mutableStateOf("") }
    val data: List<Triple<String, String, String>> = when (kind) {
        "awards" -> (awards + sports).sortedByDescending { it.day }.map { Triple(it.key, it.value, shortDate(it.day)) }

        Extract.DAY -> (BuiltInDays.list.map { Triple(it.second, it.first, "") } + rows.map { Triple(it.key, it.value, shortDate(it.day)) }).distinctBy { it.first.lowercase() }
            .sortedBy { runCatching { MonthDay.parse(it.second, dm) }.getOrNull() ?: MonthDay.of(12, 31) }

        Extract.NUMBER -> rows.map { Triple(it.value, it.key, shortDate(it.day)) }

        else -> rows.map { Triple(it.key, it.value, shortDate(it.day)) }
    }
    val itemIds: List<Long> = when (kind) {
        "awards" -> (awards + sports).sortedByDescending { it.day }.map { it.itemId }
        else -> emptyList()
    }
    val (title, h1, h2, h3) = when (kind) {
        Extract.WHO -> listOf(R.string.whos_who, R.string.col_post, R.string.col_person, R.string.col_date)
        Extract.NUMBER -> listOf(R.string.numbers_sheet, R.string.col_figure, R.string.col_what, R.string.col_date)
        Extract.DAY -> listOf(R.string.important_days, R.string.col_day, R.string.col_date, R.string.col_found)
        else -> listOf(R.string.awards_sports, R.string.col_award, R.string.col_winner, R.string.col_date)
    }
    val shown = data.filter { filter.isBlank() || it.first.contains(filter, true) || it.second.contains(filter, true) }
    ScreenScaffold(stringResource(title), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = sp.screen)) {
            androidx.compose.material3.OutlinedTextField(
                filter, { filter = it }, singleLine = true, placeholder = { Text(stringResource(R.string.filter_table)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().padding(bottom = sp.s).testTag("table_filter"),
            )
            if (shown.isEmpty()) {
                EmptyState(EmptyType.FIRST_TIME, stringResource(R.string.table_empty), stringResource(R.string.explore_fills))
                return@Column
            }
            Surface(shape = MaterialTheme.shapes.large, color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(Modifier.testTag("table")) {
                    item {
                        Row(Modifier.fillMaxWidth().background(cs.surfaceContainerHighest).padding(horizontal = sp.m, vertical = sp.s + sp.xxs)) {
                            listOf(h1 to 1.1f, h2 to 1.2f, h3 to 0.7f).forEach { (h, w) ->
                                Text(stringResource(h), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = cs.onSurfaceVariant, modifier = Modifier.weight(w))
                            }
                        }
                    }
                    itemsIndexed(shown) { i, r ->
                        if (i > 0) HorizontalDivider(color = cs.surfaceContainerHighest)
                        val itemId = itemIds.getOrNull(data.indexOf(r)) ?: rows.firstOrNull { it.key == r.first || it.value == r.first }?.itemId
                        Row(
                            Modifier.fillMaxWidth().then(if (itemId != null && itemId > 0) Modifier.clickable { nav.navigate("reader/$itemId") } else Modifier)
                                .padding(horizontal = sp.m, vertical = sp.m).testTag("trow_$i"),
                        ) {
                            Text(r.first, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.1f).padding(end = sp.s))
                            Text(r.second, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.2f).padding(end = sp.s))
                            Text(r.third, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(0.7f))
                        }
                    }
                }
            }
        }
    }
}
