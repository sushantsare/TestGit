@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.newsone.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.newsone.R
import com.sushant.newsone.data.AnswerIn
import com.sushant.newsone.data.Mcq
import com.sushant.newsone.data.QuizResult
import com.sushant.newsone.data.QuizType
import com.sushant.newsone.data.TopicStat
import com.sushant.newsone.data.Topics
import com.sushant.newsone.data.today
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.LocalNav
import com.sushant.newsone.ui.components.BarRow
import com.sushant.newsone.ui.components.EmptyState
import com.sushant.newsone.ui.components.EmptyType
import com.sushant.newsone.ui.components.GroupedItem
import com.sushant.newsone.ui.components.HeroCard
import com.sushant.newsone.ui.components.InfoBox
import com.sushant.newsone.ui.components.Label
import com.sushant.newsone.ui.components.ScoreRing
import com.sushant.newsone.ui.components.ScreenScaffold
import com.sushant.newsone.ui.components.SegmentRow
import com.sushant.newsone.ui.components.TabTitle
import com.sushant.newsone.ui.components.Tile
import com.sushant.newsone.ui.components.TrendLine
import com.sushant.newsone.ui.components.groupPos
import com.sushant.newsone.ui.components.rememberHaptics
import com.sushant.newsone.ui.components.shortDate
import com.sushant.newsone.ui.theme.AppEffects
import com.sushant.newsone.ui.theme.LocalSemanticColors
import com.sushant.newsone.ui.theme.LocalSpacing
import com.sushant.newsone.ui.theme.OptionShape
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.delay

/** What to play (route arguments). [reviewOf] > 0 = review a finished quiz (read-only). */
data class PlaySpec(
    val type: String, val topic: String, val from: Long, val to: Long, val count: Int,
    val full: Boolean, val timer: Boolean, val reviewOf: Long = 0L,
)

private val COUNTS = listOf(10, 20, 50, 0) // 0 = all

@Composable
fun QuizHubScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val today by vm.todayFlow.collectAsStateWithLifecycle()
    val todayCount by remember(today) { vm.repo.observeMcqCount(today) }.collectAsStateWithLifecycle(0)
    val total by vm.repo.observeMcqTotal().collectAsStateWithLifecycle(0)
    val mistakes by vm.repo.observeMistakeCount().collectAsStateWithLifecycle(0)
    val results by vm.repo.observeResults(10).collectAsStateWithLifecycle(emptyList())
    val stats by vm.repo.observeTopicStats(today - 30).collectAsStateWithLifecycle(emptyList())
    var start by rememberSaveable { mutableStateOf<String?>(null) }
    val acc = stats.sumOf { it.total }.let { t -> if (t == 0) null else stats.sumOf { it.hits } * 100 / t }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TabTitle(stringResource(R.string.quiz_title), Modifier.weight(1f))
            IconButton(onClick = { nav.navigate("stats") }, modifier = Modifier.padding(end = sp.xs).testTag("quiz_stats_icon")) { Icon(painterResource(R.drawable.ic_insights), stringResource(R.string.stats)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            HeroCard(onClick = { start = QuizType.TODAY.key }, tag = "quiz_today") {
                Icon(painterResource(R.drawable.ic_today_filled), null)
                Spacer(Modifier.height(sp.s))
                Text(stringResource(R.string.quiz_today), style = MaterialTheme.typography.titleMedium)
                Text(if (todayCount > 0) pluralStringResource(R.plurals.mcqs_ready, todayCount, todayCount) else stringResource(R.string.no_mcqs_today), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(sp.s))
            Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                Tile(R.drawable.ic_category, stringResource(R.string.quiz_topic), pluralStringResource(R.plurals.mcq_count, total, total), Modifier.weight(1f), "quiz_topic") { start = QuizType.TOPIC.key }
                Tile(R.drawable.ic_replay, stringResource(R.string.quiz_mistakes), pluralStringResource(R.plurals.to_fix, mistakes, mistakes), Modifier.weight(1f), "quiz_mistakes") { start = QuizType.MISTAKES.key }
            }
            Spacer(Modifier.height(sp.s))
            Row(horizontalArrangement = Arrangement.spacedBy(sp.s)) {
                Tile(R.drawable.ic_date_range, stringResource(R.string.quiz_range), stringResource(R.string.quiz_range_body), Modifier.weight(1f), "quiz_range") { start = QuizType.RANGE.key }
                Tile(R.drawable.ic_insights, stringResource(R.string.stats), acc?.let { stringResource(R.string.stats_tile, it, results.size) } ?: stringResource(R.string.stats_empty), Modifier.weight(1f), "quiz_stats") { nav.navigate("stats") }
            }
            if (results.isNotEmpty()) {
                Label(stringResource(R.string.recent))
                results.take(5).forEachIndexed { i, r ->
                    GroupedItem(groupPos(i, minOf(5, results.size)), onClick = { nav.navigate("results/${r.id}") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(resultLabel(r), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text("${r.score}/${r.total} · ${minutes(r.durationMs)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${if (r.total == 0) 0 else r.score * 100 / r.total}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
    start?.let { t ->
        StartSheet(t, onDismiss = { start = null }) { route ->
            start = null
            nav.navigate(route)
        }
    }
}

@Composable
private fun resultLabel(r: QuizResult): String = when (r.type) {
    QuizType.TODAY.key -> stringResource(R.string.result_today, shortDate(r.day))
    QuizType.TOPIC.key -> stringResource(R.string.result_topic, r.label)
    QuizType.MISTAKES.key -> stringResource(R.string.quiz_mistakes)
    QuizType.WEEKLY.key -> stringResource(R.string.weekly_set)
    else -> r.label.ifBlank { stringResource(R.string.quiz_range) }
}

@Composable
private fun minutes(ms: Long): String {
    val m = (ms / 60_000).toInt()
    val s = ((ms / 1000) % 60).toInt()
    return if (m == 0) stringResource(R.string.duration_s, s) else stringResource(R.string.duration_ms, m, s)
}

/** Start sheet: (topic / date range when needed) · Instant check | Full test · 10 | 20 | 50 | All · Timer · Start. */
@Composable
private fun StartSheet(type: String, onDismiss: () -> Unit, onStart: (String) -> Unit) {
    val sp = LocalSpacing.current
    var full by rememberSaveable { mutableIntStateOf(0) }
    var count by rememberSaveable { mutableIntStateOf(1) }
    var timer by rememberSaveable { mutableStateOf(false) }
    var topic by rememberSaveable { mutableStateOf(Topics.all.first()) }
    var rangePicker by rememberSaveable { mutableStateOf(false) }
    val range = rememberDateRangePickerState(
        initialSelectedStartDateMillis = LocalDate.ofEpochDay(today() - 30).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        initialSelectedEndDateMillis = LocalDate.ofEpochDay(today()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    )
    fun day(ms: Long?) = ms?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
    val title = when (type) {
        QuizType.TODAY.key -> stringResource(R.string.quiz_today)
        QuizType.TOPIC.key -> stringResource(R.string.quiz_topic)
        QuizType.MISTAKES.key -> stringResource(R.string.quiz_mistakes)
        else -> stringResource(R.string.quiz_range)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("start_sheet")) {
        Column(Modifier.padding(horizontal = sp.xl).padding(bottom = sp.xl)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (type == QuizType.TOPIC.key) {
                Label(stringResource(R.string.topic))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
                    Topics.all.forEach { t -> com.sushant.newsone.ui.components.PlainFilterChip(t, topic == t, "start_topic_$t") { topic = t } }
                }
            }
            if (type == QuizType.RANGE.key) {
                Label(stringResource(R.string.dates))
                val f = day(range.selectedStartDateMillis) ?: (today() - 30)
                val t = day(range.selectedEndDateMillis) ?: f
                FilledTonalButton(onClick = { rangePicker = true }, modifier = Modifier.testTag("start_range")) { Text("${shortDate(f)} – ${shortDate(t)}") }
            }
            Label(stringResource(R.string.play_mode))
            SegmentRow(listOf(stringResource(R.string.mode_instant), stringResource(R.string.mode_full)), full, "start_mode") { full = it }
            Label(stringResource(R.string.questions))
            SegmentRow(COUNTS.map { if (it == 0) stringResource(R.string.all) else it.toString() }, count, "start_count") { count = it }
            Spacer(Modifier.height(sp.m))
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable { timer = !timer }.testTag("start_timer")) {
                Row(Modifier.padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.timer), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(if (timer) R.string.timer_on_body else R.string.timer_off_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(timer, null)
                }
            }
            Button(onClick = {
                val f = day(range.selectedStartDateMillis) ?: (today() - 30)
                val t = day(range.selectedEndDateMillis) ?: f
                val c = COUNTS[count]
                onStart("play?type=$type&topic=${android.net.Uri.encode(if (type == QuizType.TOPIC.key) topic else "")}&from=$f&to=$t&count=$c&full=${full == 1}&timer=$timer")
            }, modifier = Modifier.fillMaxWidth().padding(top = sp.l).height(sp.buttonHeight).testTag("start_go")) {
                Icon(painterResource(R.drawable.ic_play_arrow_filled), null)
                Spacer(Modifier.width(sp.s))
                Text(stringResource(R.string.start))
            }
        }
    }
    if (rangePicker) {
        AlertDialog(
            onDismissRequest = { rangePicker = false },
            confirmButton = { TextButton(onClick = { rangePicker = false }) { Text(stringResource(R.string.done)) } },
            text = { DateRangePicker(range, title = null, headline = null, modifier = Modifier.height(sp.huge * 6)) },
        )
    }
}

/** The quiz itself. Instant check shows right/wrong at once; Full test shows the score at the end. Keys 1..N pick. */
@Composable
fun QuizPlayScreen(vm: AppVm, spec: PlaySpec) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val sem = LocalSemanticColors.current
    val cs = MaterialTheme.colorScheme
    val type = QuizType.entries.firstOrNull { it.key == spec.type } ?: QuizType.TODAY
    val review = spec.reviewOf > 0
    val reviewData by produceState<List<Pair<Mcq, Int>>?>(null, spec) {
        value = if (review) vm.repo.reviewFor(spec.reviewOf).map { (m, a) -> m to a.chosen } else null
    }
    val questions by produceState<List<Mcq>?>(null, spec) {
        value = if (review) null else vm.repo.buildQuiz(type, spec.topic.ifEmpty { null }, spec.from, spec.to, spec.count.takeIf { it > 0 })
    }
    val qs = if (review) reviewData?.map { it.first } else questions
    var index by rememberSaveable { mutableIntStateOf(0) }
    val chosen = remember { mutableStateListOf<Int>() }
    var startedAt by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var secondsLeft by rememberSaveable { mutableIntStateOf(PER_Q) }
    var leaveDialog by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(qs) {
        val list = qs ?: return@LaunchedEffect
        if (chosen.size != list.size) {
            chosen.clear()
            if (review) chosen.addAll(reviewData.orEmpty().map { it.second }) else repeat(list.size) { chosen.add(-1) }
            startedAt = System.currentTimeMillis()
        }
    }
    val list = qs
    if (list == null) {
        Box(Modifier.fillMaxSize())
        return
    }
    if (list.isEmpty()) {
        ScreenScaffold(stringResource(R.string.quiz_title), onBack = { nav.popBackStack() }) { pad ->
            Box(Modifier.padding(pad)) { EmptyState(EmptyType.CLEARED, stringResource(R.string.no_mcqs_title), stringResource(R.string.no_mcqs_body)) }
        }
        return
    }
    val q = list[index.coerceIn(0, list.lastIndex)]
    val picked = chosen.getOrElse(index) { -1 }
    val answered = picked >= 0
    val showResult = review || (answered && !spec.full)
    val label = when (type) {
        QuizType.TOPIC -> spec.topic
        QuizType.RANGE -> "${shortDate(spec.from)} – ${shortDate(spec.to)}"
        else -> ""
    }
    fun finish() {
        val answers = list.mapIndexed { i, m -> AnswerIn(m, chosen.getOrElse(i) { -1 }) }.filter { it.chosen >= 0 }
        if (answers.isEmpty()) { nav.popBackStack()
            return }
        vm.saveResult(type, label, answers, System.currentTimeMillis() - startedAt) { id ->
            nav.navigate("results/$id") { popUpTo("quiz") { inclusive = false } }
        }
    }
    fun next() {
        if (index < list.lastIndex) { index++
            secondsLeft = PER_Q } else if (review) {
            nav.popBackStack()
        } else {
            finish()
        }
    }
    fun pick(i: Int) {
        if (review || (answered && !spec.full)) return
        chosen[index] = i
        if (!spec.full) { if (i == q.answer) haptics.confirm() else haptics.reject() } else haptics.tick()
    }
    if (spec.timer && !review) {
        LaunchedEffect(index) {
            secondsLeft = PER_Q
            while (secondsLeft > 0) {
                delay(AppEffects.TIMER_TICK_MS)
                secondsLeft--
            }
            next()
        }
    }
    BackHandler(!review && chosen.any { it >= 0 }) { leaveDialog = true }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().onKeyEvent { e ->
            if (e.type != KeyEventType.KeyUp) return@onKeyEvent false
            val n = when (e.key) { Key.One -> 0;
                Key.Two -> 1;
                Key.Three -> 2;
                Key.Four -> 3;
                Key.Five -> 4;
                else -> -1 }
            if (n in q.optionList.indices) { pick(n)
                true } else {
                false
            }
        },
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (!review && chosen.any { it >= 0 }) leaveDialog = true else nav.popBackStack() }, modifier = Modifier.testTag("quiz_close")) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
            Spacer(Modifier.weight(1f))
            if (spec.timer && !review) Text(String.format(java.util.Locale.ENGLISH, "0:%02d", secondsLeft), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = sp.l).testTag("quiz_timer"))
        }
        LinearProgressIndicator(progress = { (index + 1f) / list.size }, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.readerMargin).height(sp.progressHeight).clip(CircleShape))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.readerMargin)) {
            Spacer(Modifier.height(sp.l + sp.xxs))
            Text(stringResource(R.string.question_of, index + 1, list.size, q.topic), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(sp.s))
            Text(q.question, style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("quiz_question"))
            Spacer(Modifier.height(sp.l + sp.xs))
            q.optionList.forEachIndexed { i, o ->
                val state = when {
                    showResult && i == q.answer -> 1
                    showResult && i == picked -> 2
                    !showResult && i == picked -> 3
                    else -> 0
                }
                val bg = when (state) { 1 -> sem.correctContainer;
                    2 -> cs.errorContainer;
                    3 -> cs.primaryContainer;
                    else -> cs.surfaceContainer }
                val fg = when (state) { 1 -> sem.onCorrectContainer;
                    2 -> cs.onErrorContainer;
                    3 -> cs.onPrimaryContainer;
                    else -> cs.onSurface }
                val badge = when (state) { 1 -> sem.correct;
                    2 -> cs.error;
                    3 -> cs.primary;
                    else -> cs.surfaceContainerHighest }
                val badgeText = when (state) { 0 -> cs.onSurfaceVariant;
                    2 -> cs.onError;
                    3 -> cs.onPrimary;
                    else -> cs.surface }
                Surface(
                    shape = OptionShape, color = bg, contentColor = fg,
                    modifier = Modifier.fillMaxWidth().padding(bottom = sp.s).heightIn(min = sp.optionMinHeight).clip(OptionShape)
                        .clickable { pick(i) }.semantics { role = Role.RadioButton }.testTag("option_$i"),
                ) {
                    Row(Modifier.padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(sp.xxl + sp.xxs).clip(CircleShape).background(badge), contentAlignment = Alignment.Center) {
                            Text((i + 1).toString(), style = MaterialTheme.typography.labelLarge, color = badgeText)
                        }
                        Spacer(Modifier.width(sp.l - sp.xxs))
                        Text(o, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (showResult && q.explanation.isNotBlank() && q.explanation != "Sample question") {
                Spacer(Modifier.height(sp.xs))
                InfoBox(R.drawable.ic_info_filled, stringResource(R.string.why), tag = "quiz_why") { Text(q.explanation, style = MaterialTheme.typography.bodyLarge) }
            }
            if (showResult && q.itemId > 0) {
                TextButton(onClick = { nav.navigate("reader/${q.itemId}") }, modifier = Modifier.testTag("quiz_read_note")) { Text(stringResource(R.string.read_the_note)) }
            }
            Spacer(Modifier.height(sp.l))
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = sp.readerMargin, vertical = sp.m), horizontalArrangement = Arrangement.spacedBy(sp.s + sp.xxs)) {
            if (!review && !answered) {
                FilledTonalButton(onClick = { next() }, modifier = Modifier.weight(1f).height(sp.buttonHeight).testTag("quiz_skip")) { Text(stringResource(R.string.skip)) }
            }
            Button(
                onClick = { next() }, enabled = review || answered,
                modifier = Modifier.weight(1f).height(sp.buttonHeight).testTag("quiz_next"),
            ) { Text(stringResource(if (index == list.lastIndex) (if (review) R.string.done else R.string.finish) else R.string.next)) }
        }
    }
    if (leaveDialog) {
        AlertDialog(
            onDismissRequest = { leaveDialog = false },
            title = { Text(stringResource(R.string.leave_quiz_title)) },
            text = { Text(stringResource(R.string.leave_quiz_body)) },
            confirmButton = {
                TextButton(onClick = {
                    leaveDialog = false
                    finish()
                }, modifier = Modifier.testTag("leave_save")) { Text(stringResource(R.string.finish_now)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    leaveDialog = false
                    nav.popBackStack()
                }, modifier = Modifier.testTag("leave_discard")) { Text(stringResource(R.string.discard)) }
            },
        )
    }
}

private const val PER_Q = 30

@Composable
fun ResultsScreen(vm: AppVm, id: Long) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val r by produceState<QuizResult?>(null, id) { value = vm.repo.result(id) }
    val topics by produceState(emptyList<TopicStat>(), id) { value = vm.repo.resultTopics(id) }
    val wrong by produceState(0, id) { value = vm.repo.reviewFor(id).count { !it.second.correct } }
    val res = r
    ScreenScaffold("", onBack = { nav.popBackStack() }) { pad ->
        if (res == null) return@ScreenScaffold
        Column(Modifier.padding(pad).fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.readerMargin), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.score_of, res.score, res.total), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(sp.m))
                ScoreRing(if (res.total == 0) 0f else res.score.toFloat() / res.total, "${if (res.total == 0) 0 else res.score * 100 / res.total}%", minutes(res.durationMs))
                Spacer(Modifier.height(sp.l))
                if (topics.isNotEmpty()) {
                    InfoBox(R.drawable.ic_bar_chart, stringResource(R.string.by_topic), tag = "by_topic") {
                        topics.sortedByDescending { it.total }.forEach { BarRow(it.topic, if (it.total == 0) 0 else it.hits * 100 / it.total) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = sp.readerMargin, vertical = sp.m), horizontalArrangement = Arrangement.spacedBy(sp.s + sp.xxs)) {
                FilledTonalButton(onClick = { nav.navigate("play?type=${res.type}&review=$id") }, modifier = Modifier.weight(1f).height(sp.buttonHeight).testTag("review_all")) { Text(stringResource(R.string.review_all)) }
                Button(
                    onClick = { nav.navigate("play?type=${QuizType.MISTAKES.key}&count=0") }, enabled = wrong > 0,
                    modifier = Modifier.weight(1f).height(sp.buttonHeight).testTag("retry_wrong"),
                ) { Text(if (wrong > 0) stringResource(R.string.retry_wrong, wrong) else stringResource(R.string.all_right)) }
            }
        }
    }
}

@Composable
fun StatsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val today by vm.todayFlow.collectAsStateWithLifecycle()
    val since = remember(today) { LocalDate.ofEpochDay(today - 30).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val results by remember(since) { vm.repo.observeResultsSince(since) }.collectAsStateWithLifecycle(emptyList())
    val stats by remember(today) { vm.repo.observeTopicStats(today - 30) }.collectAsStateWithLifecycle(emptyList())
    val total = stats.sumOf { it.total }
    val acc = if (total == 0) 0 else stats.sumOf { it.hits } * 100 / total
    ScreenScaffold(stringResource(R.string.stats), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.readerMargin)) {
            if (results.isEmpty()) {
                EmptyState(EmptyType.FIRST_TIME, stringResource(R.string.stats_empty_title), stringResource(R.string.stats_empty_body))
                return@Column
            }
            HeroCard(tag = "stats_hero") {
                Text(stringResource(R.string.last_30_days), style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(sp.xs))
                Text(stringResource(R.string.stats_hero, acc, results.size), style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(sp.s + sp.xxs))
            InfoBox(R.drawable.ic_show_chart, stringResource(R.string.accuracy_trend), tag = "trend") {
                TrendLine(results.map { if (it.total == 0) 0f else it.score.toFloat() / it.total })
            }
            Spacer(Modifier.height(sp.s + sp.xxs))
            InfoBox(R.drawable.ic_trending_down, stringResource(R.string.weak_topics), tag = "weak") {
                stats.filter { it.total >= 3 }.sortedBy { it.hits.toFloat() / it.total }.take(3).ifEmpty { stats.take(3) }.forEach {
                    BarRow(it.topic, if (it.total == 0) 0 else it.hits * 100 / it.total)
                }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}
