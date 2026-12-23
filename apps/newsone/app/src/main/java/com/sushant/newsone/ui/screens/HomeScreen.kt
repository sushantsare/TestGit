@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.newsone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.newsone.R
import com.sushant.newsone.data.Item
import com.sushant.newsone.data.SourceState
import com.sushant.newsone.data.Sources
import com.sushant.newsone.data.Topics
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.LocalNav
import com.sushant.newsone.ui.LocalSnack
import com.sushant.newsone.ui.components.DayHeader
import com.sushant.newsone.ui.components.EmptyState
import com.sushant.newsone.ui.components.EmptyType
import com.sushant.newsone.ui.components.OneLinerCard
import com.sushant.newsone.ui.components.PlainFilterChip
import com.sushant.newsone.ui.components.rememberHaptics
import com.sushant.newsone.ui.theme.Dimens
import com.sushant.newsone.ui.theme.LocalSpacing
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun HomeScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val feed by vm.feed.collectAsStateWithLifecycle()
    val topic by vm.topic.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val failed by vm.failed.collectAsStateWithLifecycle()
    val sources by vm.sources.collectAsStateWithLifecycle()
    val fetch by vm.fetch.collectAsStateWithLifecycle()
    val today by vm.todayFlow.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()

    val removed = stringResource(R.string.bookmark_removed)
    val added = stringResource(R.string.bookmarked)
    val undo = stringResource(R.string.undo)
    val toggleBookmark: (Item) -> Unit = { i ->
        haptics.longPress()
        vm.setBookmark(i.id, !i.bookmarked)
        if (i.bookmarked) snack.show(removed, undo) { vm.setBookmark(i.id, true) } else snack.show(added)
    }

    // pull to refresh ends silently when nothing new came in; new items get one short message
    var pulled by remember { mutableStateOf(false) }
    val newMsg = fetch.lastNew?.let { pluralStringResource(R.plurals.new_items, it, it) }
    LaunchedEffect(fetch.running, fetch.lastNew) {
        if (pulled && !fetch.running) {
            pulled = false
            if ((fetch.lastNew ?: 0) > 0 && newMsg != null) snack.show(newMsg)
        }
    }
    val pull = rememberPullToRefreshState()
    LaunchedEffect(pull) {
        snapshotFlow { pull.distanceFraction >= 1f }.distinctUntilChanged().map { it }.collect { past -> if (past) haptics.tick() }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = sp.l + sp.xs, end = sp.xs).heightIn(min = sp.huge), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { nav.navigate("search") }, modifier = Modifier.testTag("open_search")) { Icon(painterResource(R.drawable.ic_search), stringResource(R.string.cd_search)) }
            IconButton(onClick = { nav.navigate("sources") }, modifier = Modifier.testTag("open_sources")) { Icon(painterResource(R.drawable.ic_rss_feed), stringResource(R.string.cd_sources)) }
            IconButton(onClick = { nav.navigate("settings") }, modifier = Modifier.testTag("open_settings")) { Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.cd_settings)) }
        }
        PullToRefreshBox(
            isRefreshing = fetch.running && pulled,
            onRefresh = {
                pulled = true
                vm.refresh()
            },
            state = pull,
            modifier = Modifier.weight(1f).testTag("home_refresh"),
            indicator = {
                // M3 Expressive contained loading indicator (G3.1)
                PullToRefreshDefaults.LoadingIndicator(state = pull, isRefreshing = fetch.running && pulled, modifier = Modifier.align(Alignment.TopCenter))
            },
        ) {
            val list = feed
            when {
                list == null -> Box(Modifier.fillMaxSize())
                list.isEmpty() && topic.isEmpty() && !s.firstFetchDone -> FirstFetch(sources, fetch.step)
                else -> Feed(vm, list, topic, today, progress.read, progress.total, progress.quiz, progress.streak, failed, sources, onOpen = { nav.navigate("reader/${it.id}") }, onLong = toggleBookmark)
            }
        }
    }
}

@Composable
private fun Feed(
    vm: AppVm, list: List<Item>, topic: String, today: Long, read: Int, total: Int, quiz: String?, streak: Int,
    failed: List<SourceState>, sources: List<SourceState>, onOpen: (Item) -> Unit, onLong: (Item) -> Unit,
) {
    val sp = LocalSpacing.current
    val nav = LocalNav.current
    val days = remember(list) { list.groupBy { it.day }.toList() }
    val state = rememberLazyListState()
    val enabled = sources.filter { it.enabled }
    val offline = enabled.isNotEmpty() && enabled.all { it.lastStatus == "failed" && it.lastError == "No connection" }
    LaunchedEffect(state, list.size) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.collect { last ->
            if (last >= state.layoutInfo.totalItemsCount - 3 && list.size >= 150) vm.loadMore()
        }
    }
    LazyColumn(state = state, contentPadding = PaddingValues(start = sp.screen, end = sp.screen, bottom = sp.xl), modifier = Modifier.fillMaxSize().testTag("feed")) {
        if (offline) {
            item("offline") {
                Banner(stringResource(R.string.offline_bar), R.drawable.ic_cloud_off, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface) { vm.refresh() }
            }
        } else if (failed.isNotEmpty()) {
            item("failed") {
                val text = if (failed.size == 1) {
                    stringResource(R.string.source_failed, Sources.name(failed[0].id))
                } else {
                    pluralStringResource(R.plurals.sources_failed, failed.size, failed.size)
                }
                Banner(text, R.drawable.ic_error, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, onBody = { nav.navigate("sources") }) {
                    vm.refresh(if (failed.size == 1) failed[0].id else null)
                }
            }
        }
        item("progress") { ProgressPill(read, total, quiz, streak) }
        item("topics") { TopicChips(topic) { vm.topic.value = it } }
        if (list.isEmpty()) {
            item("empty") {
                EmptyState(
                    if (topic.isEmpty()) EmptyType.CLEARED else EmptyType.NO_RESULTS,
                    stringResource(if (topic.isEmpty()) R.string.empty_day_title else R.string.empty_topic_title),
                    stringResource(if (topic.isEmpty()) R.string.empty_day_body else R.string.empty_topic_body),
                )
            }
        }
        days.forEach { (day, dayItems) ->
            item("h$day") { DayHeader(day, today, dayItems.size) }
            item("d$day") { OneLinerCard(dayItems, onOpen, onLong) }
        }
    }
}

@Composable
private fun Banner(text: String, icon: Int, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, onBody: (() -> Unit)? = null, onRetry: () -> Unit) {
    val sp = LocalSpacing.current
    Surface(
        shape = MaterialTheme.shapes.medium, color = bg, contentColor = fg,
        modifier = Modifier.fillMaxWidth().padding(bottom = sp.s + sp.xxs).clip(MaterialTheme.shapes.medium)
            .then(if (onBody != null) Modifier.clickable(onClick = onBody) else Modifier).testTag("banner"),
    ) {
        Row(Modifier.padding(start = sp.l, end = sp.xs), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, modifier = Modifier.size(Dimens.iconSmall))
            Spacer(Modifier.width(sp.s + sp.xxs))
            Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f).padding(vertical = sp.m))
            TextButton(onClick = onRetry, modifier = Modifier.testTag("banner_retry")) { Text(stringResource(R.string.retry), color = fg) }
        }
    }
}

/** Slim progress bar: read count · today's quiz · streak (not a button). */
@Composable
private fun ProgressPill(read: Int, total: Int, quiz: String?, streak: Int) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val line = stringResource(R.string.progress_line, read, total, quiz ?: stringResource(R.string.quiz_not_taken))
    val streakCd = pluralStringResource(R.plurals.streak_cd, streak, streak)
    Surface(shape = MaterialTheme.shapes.medium, color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, modifier = Modifier.fillMaxWidth().testTag("progress")) {
        Row(Modifier.heightIn(min = sp.progressBar).padding(horizontal = sp.l).semantics(mergeDescendants = true) { contentDescription = "$line. $streakCd" }, verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_task_alt_filled), null, modifier = Modifier.size(Dimens.iconSmall))
            Spacer(Modifier.width(sp.s + sp.xxs))
            Text(line, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Icon(painterResource(R.drawable.ic_local_fire_department_filled), null, tint = cs.tertiary, modifier = Modifier.size(Dimens.iconSmall))
            Spacer(Modifier.width(sp.xs))
            Text(streak.toString(), style = MaterialTheme.typography.labelLarge, color = cs.tertiary)
        }
    }
}

@Composable
fun TopicChips(selected: String, onSelect: (String) -> Unit) {
    val sp = LocalSpacing.current
    val all = stringResource(R.string.topic_all)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(sp.s), contentPadding = PaddingValues(vertical = sp.s), modifier = Modifier.fillMaxWidth().testTag("topic_chips")) {
        item { PlainFilterChip(all, selected.isEmpty(), "topic_all") { onSelect("") } }
        items(Topics.all) { t -> PlainFilterChip(t, selected == t, "topic_$t") { onSelect(if (selected == t) "" else t) } }
    }
}

/** First launch: the first week is being fetched; each source's progress is shown. */
@Composable
private fun FirstFetch(sources: List<SourceState>, step: String) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val sem = com.sushant.newsone.ui.theme.LocalSemanticColors.current
    LazyColumn(contentPadding = PaddingValues(horizontal = sp.xl), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize().testTag("first_fetch")) {
        item {
            Spacer(Modifier.height(sp.xxxl))
            Box(Modifier.size(Dimens.heroIcon).clip(MaterialTheme.shapes.extraLarge).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_newspaper), null, tint = cs.primary, modifier = Modifier.size(Dimens.iconLarge))
            }
            Spacer(Modifier.height(sp.xl))
            Text(stringResource(R.string.first_fetch_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(sp.s))
            Text(stringResource(R.string.first_fetch_body), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(sp.xl))
        }
        items(sources.filter { it.enabled }, key = { it.id }) { src ->
            val name = Sources.name(src.id)
            val (status, color) = when {
                src.lastStatus == "ok" -> pluralStringResource(R.plurals.items_count, src.lastCount, src.lastCount) to sem.ok
                src.lastStatus == "failed" -> src.lastError to sem.failure
                step == name -> stringResource(R.string.source_fetching) to cs.primary
                else -> stringResource(R.string.source_waiting) to cs.surfaceContainerHighest
            }
            Row(Modifier.fillMaxWidth().padding(vertical = sp.s), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(sp.topicDot).clip(CircleShape).background(color))
                Spacer(Modifier.width(sp.m))
                Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(status, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            }
        }
    }
}
