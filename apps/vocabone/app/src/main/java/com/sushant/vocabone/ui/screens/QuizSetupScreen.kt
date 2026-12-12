@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sushant.vocabone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.vocabone.R
import com.sushant.vocabone.data.ExamPrefs
import com.sushant.vocabone.data.NegMark
import com.sushant.vocabone.data.Negative
import com.sushant.vocabone.data.QType
import com.sushant.vocabone.data.QuizPrefs
import com.sushant.vocabone.data.TimeMode
import com.sushant.vocabone.data.WordsFrom
import com.sushant.vocabone.ui.AppVm
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.components.BottomCta
import com.sushant.vocabone.ui.components.Group
import com.sushant.vocabone.ui.components.GroupPos
import com.sushant.vocabone.ui.components.GroupedItem
import com.sushant.vocabone.ui.components.ItemRow
import com.sushant.vocabone.ui.components.Label
import com.sushant.vocabone.ui.components.PlainFilterChip
import com.sushant.vocabone.ui.components.SegmentRow
import com.sushant.vocabone.ui.components.VTopBar
import com.sushant.vocabone.ui.components.rememberHaptics
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.LocalSpacing

private fun Set<QType>.names() = joinToString(",") { it.name }
private fun String.qtypes() = split(',').mapNotNull { n -> QType.entries.firstOrNull { it.name == n } }.toSet()

private val QuizPrefsSaver = listSaver<QuizPrefs?, Any>(
    save = { p -> if (p == null) emptyList() else listOf(p.count, p.types.names(), p.from.name, p.synonymsAsQuestions, p.antonymTraps) },
    restore = { l -> if (l.isEmpty()) null else QuizPrefs(l[0] as Int, (l[1] as String).qtypes(), WordsFrom.valueOf(l[2] as String), l[3] as Boolean, l[4] as Boolean) },
)

private val ExamPrefsSaver = listSaver<ExamPrefs?, Any>(
    save = { p ->
        if (p == null) emptyList() else listOf(p.count, p.timeMode.name, p.perQuestionSec, p.totalMin, p.negative.name, p.types.names(), p.customNum, p.customDen)
    },
    restore = { l ->
        if (l.isEmpty()) return@listSaver null
        ExamPrefs(
            l[0] as Int, TimeMode.valueOf(l[1] as String), l[2] as Int, l[3] as Int, Negative.valueOf(l[4] as String),
            (l[5] as String).qtypes(), l[6] as Int, l[7] as Int,
        )
    },
)

private val QUIZ_COUNTS = listOf(10, 20, 30)
private val EXAM_COUNTS = listOf(25, 50)

@Composable
fun QuizSetupScreen(vm: AppVm, exam: Boolean) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    // unsaved choices survive rotation and process death
    var q by rememberSaveable(stateSaver = QuizPrefsSaver) { mutableStateOf<QuizPrefs?>(null) }
    var e by rememberSaveable(stateSaver = ExamPrefsSaver) { mutableStateOf<ExamPrefs?>(null) }
    if (q == null) q = s.quiz
    if (e == null) e = s.exam
    val quiz = q!!
    val ex = e!!
    var customFor by rememberSaveable { mutableStateOf<String?>(null) }
    val haptics = rememberHaptics()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        VTopBar(stringResource(if (exam) R.string.exam_mode else R.string.quick_quiz), navIcon = R.drawable.ic_close, navLabel = R.string.close, onNav = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = sp.l)) {
            Label(stringResource(R.string.questions))
            val counts = if (exam) EXAM_COUNTS else QUIZ_COUNTS
            val cur = if (exam) ex.count else quiz.count
            val custom = stringResource(R.string.custom)
            SegmentRow(
                counts.map { it.toString() } + (if (cur in counts) custom else "$custom · $cur"),
                counts.indexOf(cur).takeIf { it >= 0 } ?: counts.size, "count",
            ) { i ->
                if (i == counts.size) { customFor = "count" } else if (exam) { e = ex.copy(count = counts[i]) } else { q = quiz.copy(count = counts[i]) }
            }

            if (exam) {
                Label(stringResource(R.string.time_limit))
                SegmentRow(
                    listOf(stringResource(R.string.per_question), stringResource(R.string.total), stringResource(R.string.none)),
                    ex.timeMode.ordinal, "time",
                ) { e = ex.copy(timeMode = TimeMode.entries[it]) }
                if (ex.timeMode != TimeMode.NONE) {
                    Spacer(Modifier.height(sp.s))
                    GroupedItem(GroupPos.SINGLE, onClick = { customFor = if (ex.timeMode == TimeMode.PER_QUESTION) "perq" else "total" }, modifier = Modifier.testTag("time_value")) {
                        val total = if (ex.timeMode == TimeMode.PER_QUESTION) (ex.perQuestionSec * ex.count + 59) / 60 else ex.totalMin
                        ItemRow(
                            stringResource(if (ex.timeMode == TimeMode.PER_QUESTION) R.string.time_per_question else R.string.time_total),
                            if (ex.timeMode == TimeMode.PER_QUESTION) {
                                stringResource(R.string.seconds_each_total, ex.perQuestionSec, total)
                            } else {
                                pluralStringResource(R.plurals.minutes, ex.totalMin, ex.totalMin)
                            },
                            trailing = { Icon(painterResource(R.drawable.ic_edit), null) },
                        )
                    }
                }
                Label(stringResource(R.string.negative_marking))
                // Off · −1/4 · −1/3 · Custom (shows the custom fraction once set); Custom opens a fraction dialog
                SegmentRow(
                    Negative.entries.map {
                        when (it) {
                            Negative.OFF -> stringResource(R.string.off)
                            Negative.CUSTOM -> if (ex.negative == Negative.CUSTOM) NegMark(ex.customNum, ex.customDen).label else stringResource(R.string.custom)
                            else -> NegMark(it.num, it.den).label
                        }
                    },
                    ex.negative.ordinal, "negative",
                ) { i ->
                    if (Negative.entries[i] == Negative.CUSTOM) {
                        customFor = "neg"
                    } else {
                        e = ex.copy(negative = Negative.entries[i])
                    }
                }
            }

            Label(stringResource(R.string.question_types))
            val types = if (exam) ex.types else quiz.types
            FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
                QType.entries.forEach { t ->
                    PlainFilterChip(stringResource(typeLabel(t)), t in types, "type_${t.name}") {
                        val next = if (t in types) types - t else types + t
                        if (next.isNotEmpty()) { haptics.tick()
                            if (exam) { e = ex.copy(types = next) } else { q = quiz.copy(types = next) } }
                    }
                }
            }

            if (!exam) {
                Label(stringResource(R.string.words_from))
                SegmentRow(
                    listOf(stringResource(R.string.from_all), stringResource(R.string.from_due), stringResource(R.string.from_mistakes)),
                    quiz.from.ordinal, "from",
                ) { q = quiz.copy(from = WordsFrom.entries[it]) }
                Label(stringResource(R.string.options))
                Group {
                    GroupedItem(GroupPos.FIRST, onClick = { q = quiz.copy(synonymsAsQuestions = !quiz.synonymsAsQuestions) }, modifier = Modifier.testTag("opt_syn")) {
                        ItemRow(stringResource(R.string.opt_syn_questions), stringResource(R.string.opt_syn_questions_sub), trailing = { Switch(quiz.synonymsAsQuestions, null) })
                    }
                    GroupedItem(GroupPos.LAST, onClick = { q = quiz.copy(antonymTraps = !quiz.antonymTraps) }, modifier = Modifier.testTag("opt_traps")) {
                        ItemRow(stringResource(R.string.opt_ant_traps), stringResource(R.string.opt_ant_traps_sub), trailing = { Switch(quiz.antonymTraps, null) })
                    }
                }
            }
            Spacer(Modifier.height(sp.xl))
        }
        BottomCta(
            if (exam) stringResource(R.string.start_exam) else pluralStringResource(R.plurals.start_n_questions, quiz.count, quiz.count),
            icon = if (exam) R.drawable.ic_timer_filled else R.drawable.ic_play_arrow_filled, tag = "start",
        ) {
            if (exam) { vm.setExam(ex)
                nav.popBackStack()
                nav.go("quiz?mode=exam") } else { vm.setQuiz(quiz)
                nav.popBackStack()
                nav.go("quiz?mode=" + if (quiz.from == WordsFrom.MISTAKES) {
                    "mistakes"
                } else if (quiz.from == WordsFrom.DUE) {
                    "due"
                } else {
                    "quick"
                }) }
        }
    }

    if (customFor == "neg") {
        FractionDialog(NegMark(ex.customNum, ex.customDen), onDismiss = { customFor = null }) { m ->
            customFor = null
            e = ex.copy(negative = Negative.CUSTOM, customNum = m.num, customDen = m.den)
        }
    }
    customFor?.takeIf { it != "neg" }?.let { what ->
        val (title, range, start) = when (what) {
            "perq" -> Triple(stringResource(R.string.time_per_question), 5..300, ex.perQuestionSec)
            "total" -> Triple(stringResource(R.string.time_total), 1..240, ex.totalMin)
            else -> Triple(stringResource(R.string.questions), 5..200, if (exam) ex.count else quiz.count)
        }
        NumberDialog(title, range, start, onDismiss = { customFor = null }) { v ->
            customFor = null
            when (what) {
                "perq" -> { e = ex.copy(perQuestionSec = v) }
                "total" -> { e = ex.copy(totalMin = v) }
                else -> { if (exam) { e = ex.copy(count = v) } else { q = quiz.copy(count = v) } }
            }
        }
    }
}

@Composable
fun NumberDialog(title: String, range: IntRange, start: Int, onDismiss: () -> Unit, onOk: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(start.toString()) }
    val v = text.toIntOrNull()
    val ok = v != null && v in range
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { t -> text = t.filter { it.isDigit() }.take(3) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text(stringResource(R.string.range_hint, range.first, range.last)) },
                isError = !ok, modifier = Modifier.fillMaxWidth().testTag("number_field"),
            )
        },
        confirmButton = { TextButton(onClick = { if (ok) onOk(v!!) }, enabled = ok, modifier = Modifier.testTag("number_ok")) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Custom negative marking: marks cut per wrong answer, typed as a fraction such as 1/2. */
@Composable
fun FractionDialog(start: NegMark, onDismiss: () -> Unit, onOk: (NegMark) -> Unit) {
    var text by rememberSaveable { mutableStateOf(start.encode()) }
    val m = NegMark.parse(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_negative)) },
        text = {
            OutlinedTextField(
                // Ascii keyboard: the number pad has no "/" key on most phones
                value = text, onValueChange = { t -> text = t.filter { it.isDigit() || it == '/' }.take(5) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                supportingText = { Text(stringResource(R.string.custom_negative_hint)) },
                isError = m == null, modifier = Modifier.fillMaxWidth().testTag("fraction_field"),
            )
        },
        confirmButton = { TextButton(onClick = { m?.let(onOk) }, enabled = m != null, modifier = Modifier.testTag("fraction_ok")) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
