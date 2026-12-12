package com.sushant.vocabone.ui.screens

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sushant.vocabone.App
import com.sushant.vocabone.R
import com.sushant.vocabone.data.NegMark
import com.sushant.vocabone.data.Negative
import com.sushant.vocabone.data.QType
import com.sushant.vocabone.data.Question
import com.sushant.vocabone.data.QuizBuilder
import com.sushant.vocabone.data.QuizResult
import com.sushant.vocabone.data.TimeMode
import com.sushant.vocabone.data.formatScoreX100
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.components.Group
import com.sushant.vocabone.ui.components.GroupedItem
import com.sushant.vocabone.ui.components.ItemRow
import com.sushant.vocabone.ui.components.Label
import com.sushant.vocabone.ui.components.StatTiles
import com.sushant.vocabone.ui.components.VTopBar
import com.sushant.vocabone.ui.components.groupPos
import com.sushant.vocabone.ui.components.rememberHaptics
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.AppEffects
import com.sushant.vocabone.ui.theme.LocalSemanticColors
import com.sushant.vocabone.ui.theme.LocalSpacing
import com.sushant.vocabone.ui.theme.OptionShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

data class QuizUi(
    val loading: Boolean = true,
    val exam: Boolean = false,
    val questions: List<Question> = emptyList(),
    val index: Int = 0,
    /** chosen option per question; -1 = not answered / skipped */
    val answers: List<Int> = emptyList(),
    /** practice: the current question has been answered (feedback showing) */
    val checked: Boolean = false,
    /** odd-one-out / exam: selected but not yet confirmed */
    val selection: Int = -1,
    val secondsLeft: Int = -1,
    val finished: Boolean = false,
    val negative: NegMark = NegMark.OFF,
    /** Why there are no questions: the chosen list (mistakes / due) is empty, or too few usable words. */
    val emptyReason: String = "",
    val startedAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0,
    val reviewing: Boolean = false,
) {
    val current get() = questions.getOrNull(index)
    val correct get() = questions.indices.count { answers.getOrNull(it) == questions[it].answer }
    val wrong get() = questions.indices.count { answers.getOrNull(it)?.let { a -> a >= 0 && a != questions[it].answer } == true }
    val skipped get() = questions.size - correct - wrong
}

/** Quick quiz / mistakes / due practice (instant feedback) and exam mode (timer, negative marking, feedback at the end). */
class QuizVm(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as App
    private val json = Json { ignoreUnknownKeys = true }
    private val mode: String = saved.get<String>("mode") ?: "quick"
    private val _ui = MutableStateFlow(QuizUi(exam = mode == "exam"))
    val ui: StateFlow<QuizUi> = _ui
    private var perQuestionSec = 0

    init {
        viewModelScope.launch {
            val s = app.settings.flow.first()
            val restored = saved.get<String>("questions")?.let { runCatching { json.decodeFromString(ListSerializer(Question.serializer()), it) }.getOrNull() }
            val exam = mode == "exam"
            val qs = restored ?: run {
                val all = app.repo.all()
                // an empty mistakes / due list says so instead of quietly quizzing every word
                val from = when (mode) { "mistakes" -> app.repo.mistakeWords();
                    "due" -> app.repo.due(500);
                    else -> all }
                val prefs = s.quiz
                QuizBuilder(all, synonymsAsQuestions = if (exam) true else prefs.synonymsAsQuestions, antonymTraps = if (exam) true else prefs.antonymTraps)
                    .questions(if (exam) s.exam.count else prefs.count, if (exam) s.exam.types else prefs.types, from, noRepeat = mode == "mistakes" || mode == "due")
            }
            saved["questions"] = json.encodeToString(ListSerializer(Question.serializer()), qs)
            val answers = saved.get<String>("answers")?.let { runCatching { json.decodeFromString(ListSerializer(Int.serializer()), it) }.getOrNull() } ?: List(qs.size) { -1 }
            perQuestionSec = if (exam && s.exam.timeMode == TimeMode.PER_QUESTION) s.exam.perQuestionSec else 0
            val total = if (exam && s.exam.timeMode == TimeMode.TOTAL) s.exam.totalMin * 60 else -1
            _ui.value = QuizUi(
                emptyReason = if (qs.isEmpty() && (mode == "mistakes" || mode == "due")) mode else "",
                loading = false, exam = exam, questions = qs, answers = answers, index = saved.get<Int>("index") ?: 0,
                negative = if (exam) s.exam.mark else NegMark.OFF,
                secondsLeft = saved.get<Int>("secondsLeft") ?: if (perQuestionSec > 0) perQuestionSec else total,
                // a finished quiz stays finished after process death (no second result is saved)
                finished = saved.get<Boolean>("finished") ?: false,
                startedAt = saved.get<Long>("startedAt") ?: System.currentTimeMillis(),
                durationMs = saved.get<Long>("durationMs") ?: 0L,
            )
            saved["startedAt"] = _ui.value.startedAt
            if (exam && (perQuestionSec > 0 || total > 0) && !_ui.value.finished) tick()
        }
    }

    private fun persist() { val u = _ui.value
        saved["answers"] = json.encodeToString(ListSerializer(Int.serializer()), u.answers)
        saved["index"] = u.index
        saved["secondsLeft"] = u.secondsLeft
        saved["finished"] = u.finished
        saved["durationMs"] = u.durationMs }

    private fun tick() = viewModelScope.launch {
        while (true) {
            delay(AppEffects.TIMER_TICK_MS)
            val u = _ui.value
            if (u.finished) break
            if (u.secondsLeft <= 1) {
                if (perQuestionSec > 0) next(skip = u.selection < 0) else finish()
            } else {
                _ui.value = u.copy(secondsLeft = u.secondsLeft - 1)
            }
            saved["secondsLeft"] = _ui.value.secondsLeft
        }
    }

    /** Practice: tapping an option answers it at once (except odd-one-out, which uses Check). Exam: selects. */
    fun choose(i: Int, haptic: (Boolean) -> Unit) {
        val u = _ui.value
        val q = u.current ?: return
        if (u.checked) return
        if (u.exam || q.type == QType.ODD) { _ui.value = u.copy(selection = i)
            return }
        answer(i, haptic)
    }

    fun check(haptic: (Boolean) -> Unit) { val u = _ui.value
        if (u.selection >= 0) answer(u.selection, haptic) }

    private fun answer(i: Int, haptic: (Boolean) -> Unit) {
        val u = _ui.value
        val q = u.current ?: return
        val ok = i == q.answer
        haptic(ok)
        _ui.value = u.copy(answers = u.answers.toMutableList().also { it[u.index] = i }, checked = true, selection = i)
        persist()
        viewModelScope.launch { app.repo.recordAnswer(q.wordId, ok, if (ok) null else q.options[i], schedule = false) }
    }

    /** Next question (exam: records the selection, or a skip). */
    fun next(skip: Boolean = false) {
        val u = _ui.value
        var answers = u.answers
        if (u.exam) {
            val q = u.current ?: return
            val pick = if (skip) -1 else u.selection
            answers = answers.toMutableList().also { it[u.index] = pick }
            if (pick >= 0) viewModelScope.launch { app.repo.recordAnswer(q.wordId, pick == q.answer, if (pick == q.answer) null else q.options[pick], schedule = false) }
        }
        if (u.index >= u.questions.lastIndex) { _ui.value = u.copy(answers = answers)
            finish()
            return }
        _ui.value = u.copy(answers = answers, index = u.index + 1, checked = false, selection = -1, secondsLeft = if (perQuestionSec > 0) perQuestionSec else u.secondsLeft)
        persist()
    }

    private fun finish() {
        val u = _ui.value
        if (u.finished) return
        val done = u.copy(finished = true, durationMs = System.currentTimeMillis() - u.startedAt)
        _ui.value = done
        persist()
        viewModelScope.launch {
            app.repo.saveResult(QuizResult(exam = done.exam, total = done.questions.size, correct = done.correct, wrong = done.wrong, skipped = done.skipped,
                netScoreX100 = done.negative.netX100(done.correct, done.wrong), negative = done.negative.encode(), durationMs = done.durationMs))
        }
    }

    fun review(on: Boolean) { _ui.value = _ui.value.copy(reviewing = on) }
}

@Composable
fun QuizScreen(@Suppress("UNUSED_PARAMETER") appVm: AppVm, vm: QuizVm = viewModel()) {
    val nav = LocalNav.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    var askLeave by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = !ui.finished || ui.reviewing) { if (ui.reviewing) { vm.review(false) } else { askLeave = true } }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        when {
            ui.loading -> Unit

            ui.questions.isEmpty() -> NotEnough(ui.emptyReason) { nav.popBackStack() }

            ui.finished && ui.reviewing -> Review(ui) { vm.review(false) }

            ui.finished -> Result(ui, onReview = { vm.review(true) }, onMistakes = {
                nav.popBackStack()
                nav.go("mistakes")
            }, onDone = { nav.popBackStack() })

            else -> QuestionView(ui, vm, onClose = { askLeave = true })
        }
    }
    if (askLeave) {
        AlertDialog(
            onDismissRequest = { askLeave = false },
            title = { Text(stringResource(R.string.leave_quiz_title)) },
            confirmButton = {
                TextButton(onClick = {
                    askLeave = false
                    nav.popBackStack()
                }, modifier = Modifier.testTag("leave")) { Text(stringResource(R.string.leave)) }
            },
            dismissButton = { TextButton(onClick = { askLeave = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun NotEnough(list: String, onBack: () -> Unit) {
    val sp = LocalSpacing.current
    val msg = when (list) {
        "mistakes" -> R.string.no_mistakes_to_practise
        "due" -> R.string.nothing_due_quiz
        else -> R.string.not_enough_for_quiz
    }
    Column(Modifier.fillMaxSize().padding(sp.xl).testTag("not_enough"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(stringResource(msg), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.l))
        FilledTonalButton(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}

@Composable
private fun QuestionView(ui: QuizUi, vm: QuizVm, onClose: () -> Unit) {
    val sp = LocalSpacing.current
    val sem = LocalSemanticColors.current
    val haptics = rememberHaptics()
    val q = ui.current ?: return
    val hap: (Boolean) -> Unit = { ok -> if (ok) haptics.confirm() else haptics.reject() }
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = sp.xs, end = sp.s), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close)) }
            Text("${ui.index + 1} / ${ui.questions.size}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            if (ui.exam && ui.secondsLeft >= 0) {
                val m = ui.secondsLeft / 60
                val s = ui.secondsLeft % 60
                Row(
                    Modifier.background(MaterialTheme.colorScheme.errorContainer, CircleShape).padding(horizontal = sp.m, vertical = sp.s - sp.xxs)
                        .semantics { contentDescription = "$m:${"%02d".format(s)}" }.testTag("timer"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_timer), null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(sp.l + sp.xxs))
                    Spacer(Modifier.width(sp.xs))
                    Text("$m:${"%02d".format(s)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            } else {
                Spacer(Modifier.size(sp.xxxl))
            }
        }
        LinearProgressIndicator(progress = { (ui.index + 1f) / ui.questions.size }, modifier = Modifier.fillMaxWidth().padding(horizontal = sp.l + sp.xs).height(sp.progressHeight))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.l)) {
            Text(
                stringResource(when (q.type) { QType.SYNONYM -> R.string.q_choose_synonym;
                    QType.ANTONYM -> R.string.q_choose_antonym;
                    QType.REVERSE -> R.string.q_reverse;
                    QType.ODD -> R.string.q_odd }).uppercase(),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = sp.xs, top = sp.xl),
            )
            Text(if (q.type == QType.ODD) stringResource(R.string.q_odd_prompt) else q.prompt, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(start = sp.xs, top = sp.xs).testTag("q_word"))
            val hint = if (q.type == QType.ODD) stringResource(R.string.q_odd_hint) else q.hint
            if (hint.isNotBlank()) Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = sp.xs, top = sp.xs))
            Spacer(Modifier.height(sp.xl))
            Column(verticalArrangement = Arrangement.spacedBy(sp.m - sp.xxs)) {
                q.options.forEachIndexed { i, o ->
                    val isAns = i == q.answer
                    val picked = ui.selection == i
                    val (bg, fg, border) = when {
                        ui.checked && isAns -> Triple(sem.synContainer, sem.onSynContainer, sem.onSynContainer)
                        ui.checked && picked -> Triple(sem.antContainer, sem.onAntContainer, sem.onAntContainer)
                        picked -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, MaterialTheme.colorScheme.primary)
                        else -> Triple(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurface, Color.Transparent)
                    }
                    Surface(
                        onClick = { vm.choose(i, hap) }, shape = OptionShape, color = bg, contentColor = fg,
                        border = BorderStroke(sp.xxs, border), modifier = Modifier.fillMaxWidth().heightIn(min = sp.optionMinHeight).testTag("option_$i"),
                    ) {
                        Row(Modifier.padding(horizontal = sp.l), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(sp.xxl).background(if (ui.checked && (isAns || picked)) fg else MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape), contentAlignment = Alignment.Center) {
                                Text("${i + 1}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = if (ui.checked && (isAns || picked)) bg else MaterialTheme.colorScheme.onSurface)
                            }
                            Spacer(Modifier.width(sp.l - sp.xxs))
                            Text(o, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(vertical = sp.m))
                            if (ui.checked && isAns) {
                                Icon(painterResource(R.drawable.ic_check_circle), stringResource(R.string.correct))
                            } else if (ui.checked && picked) {
                                Icon(painterResource(R.drawable.ic_cancel), stringResource(R.string.wrong))
                            }
                        }
                    }
                }
            }
            if (ui.checked && !ui.exam) {
                val ok = ui.answers.getOrNull(ui.index) == q.answer
                Surface(shape = OptionShape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = sp.l)) {
                    // announced by TalkBack as soon as it appears
                    Column(Modifier.padding(sp.l).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                        Text(stringResource(if (ok) R.string.correct else R.string.not_quite), style = MaterialTheme.typography.titleSmall, color = if (ok) sem.onSynContainer else sem.onAntContainer)
                        Text(
                            stringResource(R.string.answer_line, q.options[q.answer]), style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = sp.xxs).testTag("feedback"),
                        )
                    }
                }
            }
            Spacer(Modifier.height(sp.l))
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.m)) {
            when {
                ui.exam -> Row(horizontalArrangement = Arrangement.spacedBy(sp.m - sp.xxs)) {
                    FilledTonalButton(onClick = { vm.next(skip = true) }, modifier = Modifier.weight(1f).heightIn(min = sp.xxxl + sp.s).testTag("skip")) { Text(stringResource(R.string.skip)) }
                    Button(onClick = { vm.next() }, enabled = ui.selection >= 0, modifier = Modifier.weight(1f).heightIn(min = sp.xxxl + sp.s).testTag("next")) { Text(stringResource(R.string.next)) }
                }

                !ui.checked && q.type == QType.ODD -> Button(onClick = { vm.check(hap) }, enabled = ui.selection >= 0, modifier = Modifier.fillMaxWidth().heightIn(min = sp.xxxl + sp.s).testTag("check")) { Text(stringResource(R.string.check)) }

                ui.checked -> Button(onClick = { vm.next() }, modifier = Modifier.fillMaxWidth().heightIn(min = sp.xxxl + sp.s).testTag("next")) { Text(stringResource(R.string.next)) }

                else -> Spacer(Modifier.height(sp.xxxl + sp.s))
            }
        }
    }
}

@Composable
private fun mmss(ms: Long): String {
    val s = ms / 1000
    return stringResource(R.string.duration_min_s, s / 60, s % 60)
}

@Composable
private fun Result(ui: QuizUi, onReview: () -> Unit, onMistakes: () -> Unit, onDone: () -> Unit) {
    val sp = LocalSpacing.current
    val sem = LocalSemanticColors.current
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        VTopBar(stringResource(if (ui.exam) R.string.exam_result else R.string.quiz_result), navIcon = R.drawable.ic_close, navLabel = R.string.close, onNav = onDone)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.l)) {
            val score = if (ui.exam) formatScoreX100(ui.negative.netX100(ui.correct, ui.wrong)) else ui.correct.toString()
            Row(Modifier.fillMaxWidth().padding(top = sp.l), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
                Text(score, style = MaterialTheme.typography.displayLarge, modifier = Modifier.testTag("score"))
                Text("/${ui.questions.size}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val pct = if (ui.questions.isEmpty()) 0 else ui.correct * 100 / ui.questions.size
            Text(
                if (ui.exam && !ui.negative.off) stringResource(R.string.after_negative, ui.negative.label, mmss(ui.durationMs)) else stringResource(R.string.result_line, pct, mmss(ui.durationMs)),
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = sp.xs, bottom = sp.l),
            )
            if (ui.exam) {
                // Wrong tile also shows the marks cut, e.g. "6 (−1.5)"
                val cut = if (ui.negative.off || ui.wrong == 0) "" else " (−" + formatScoreX100(ui.correct * 100 - ui.negative.netX100(ui.correct, ui.wrong)) + ")"
                StatTiles(listOf(ui.correct.toString() to stringResource(R.string.correct), ui.wrong.toString() + cut to stringResource(R.string.wrong), ui.skipped.toString() to stringResource(R.string.skipped)),
                    listOf(sem.onSynContainer, sem.onAntContainer, null))
                Label(stringResource(R.string.by_type))
                val byType = QType.entries.mapNotNull { t ->
                    val idx = ui.questions.indices.filter { ui.questions[it].type == t }
                    if (idx.isEmpty()) null else t to (idx.count { ui.answers.getOrNull(it) == ui.questions[it].answer } to idx.size)
                }
                Group {
                    byType.forEachIndexed { i, (t, v) ->
                        GroupedItem(groupPos(i, byType.size)) { ItemRow(stringResource(typeLabel(t)), trailing = { Text("${v.first}/${v.second}", style = MaterialTheme.typography.titleMedium) }) }
                    }
                }
            } else {
                StatTiles(listOf(ui.correct.toString() to stringResource(R.string.correct), ui.wrong.toString() to stringResource(R.string.wrong), ui.wrong.toString() to stringResource(R.string.to_mistakes)),
                    listOf(sem.onSynContainer, sem.onAntContainer, null))
                Label(stringResource(R.string.review))
                ReviewList(ui, limit = 5)
            }
            Spacer(Modifier.height(sp.l))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.m), horizontalArrangement = Arrangement.spacedBy(sp.m - sp.xxs)) {
            if (ui.exam) {
                FilledTonalButton(onClick = onReview, modifier = Modifier.weight(1f).heightIn(min = sp.xxxl + sp.s).testTag("review")) { Text(stringResource(R.string.review)) }
            } else {
                FilledTonalButton(onClick = onMistakes, modifier = Modifier.weight(1f).heightIn(min = sp.xxxl + sp.s).testTag("to_mistakes")) { Text(stringResource(R.string.mistakes)) }
            }
            Button(onClick = onDone, modifier = Modifier.weight(1f).heightIn(min = sp.xxxl + sp.s).testTag("done")) { Text(stringResource(R.string.done)) }
        }
    }
}

@Composable
private fun ReviewList(ui: QuizUi, limit: Int = Int.MAX_VALUE) {
    val sem = LocalSemanticColors.current
    // wrong answers first, then skipped, then right
    val order = ui.questions.indices.sortedBy { i ->
        val a = ui.answers.getOrNull(i) ?: -1
        if (a >= 0 && a != ui.questions[i].answer) {
            0
        } else if (a < 0) {
            1
        } else {
            2
        }
    }.take(limit)
    Group {
        order.forEachIndexed { n, i ->
            val q = ui.questions[i]
            val a = ui.answers.getOrNull(i) ?: -1
            val ok = a == q.answer
            GroupedItem(groupPos(n, order.size)) {
                ItemRow(
                    "${q.prompt} → ${stringResource(typeLabel(q.type)).lowercase()}",
                    if (ok) q.options[q.answer] else stringResource(R.string.you_vs_right, if (a >= 0) q.options[a] else "—", q.options[q.answer]),
                    lead = { Icon(painterResource(if (ok) R.drawable.ic_check_circle else R.drawable.ic_cancel), null, tint = if (ok) sem.onSynContainer else sem.onAntContainer) },
                )
            }
        }
    }
}

@Composable
private fun Review(ui: QuizUi, onBack: () -> Unit) {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        VTopBar(stringResource(R.string.review), onNav = onBack)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = sp.l)) {
            item { ReviewList(ui) }
            item { Spacer(Modifier.height(sp.xl)) }
        }
    }
}
