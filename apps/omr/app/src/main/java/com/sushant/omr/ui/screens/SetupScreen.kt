package com.sushant.omr.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.omr.R
import com.sushant.omr.data.Draft
import com.sushant.omr.data.Format
import com.sushant.omr.data.ThemeMode
import com.sushant.omr.ui.AppVm
import com.sushant.omr.ui.components.Bubble
import com.sushant.omr.ui.components.KeyRow
import com.sushant.omr.ui.components.LookCard
import com.sushant.omr.ui.components.ShapeMorphNextButton
import com.sushant.omr.ui.components.SheetRow
import com.sushant.omr.ui.components.bubbleCell
import com.sushant.omr.ui.components.rememberHaptics
import com.sushant.omr.ui.theme.AppMotion
import com.sushant.omr.ui.theme.Dimens
import com.sushant.omr.ui.theme.LocalSpacing
import com.sushant.omr.ui.theme.SheetShapes
import com.sushant.omr.ui.theme.isDark
import com.sushant.omr.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val STEPS = 5
private const val PRACTICE_STEP = 3
private const val LOOK_STEP = 4
private const val SLIDE_PART = 5
private const val INTRO_BUBBLES = 5
private const val INTRO_FILLED = 1
private const val PRACTICE_FROM = 41
private const val PRACTICE_LAST = 44
private const val SAMPLE_LEFT_MS = 4_360_000L

/** Fresh installs only: the opening animation, then the five-page guide. Nothing here asks for a permission. */
@Composable
fun SetupScreen(vm: AppVm) {
    var intro by rememberSaveable { mutableStateOf(true) }
    if (intro) Intro { intro = false } else Guide(vm)
}

/** Five bubbles pop in one after another, B fills like an answer, then the name appears. */
@Composable
private fun Intro(onDone: () -> Unit) {
    val reduced = rememberReducedMotion()
    val sp = LocalSpacing.current
    val pops = remember { List(INTRO_BUBBLES) { Animatable(0f) } }
    val title = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    var filled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (reduced) {
            onDone()
            return@LaunchedEffect
        }
        pops.forEach { p ->
            launch { p.animateTo(1f, AppMotion.introPop()) }
            delay(AppMotion.INTRO_STEP_MS)
        }
        delay(AppMotion.INTRO_STEP_MS)
        filled = true
        title.animateTo(1f, AppMotion.introPop())
        delay(AppMotion.INTRO_HOLD_MS)
        out.animateTo(0f, AppMotion.introOut())
        onDone()
    }
    val appName = stringResource(R.string.app_name)
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone() }
            .graphicsLayer { alpha = out.value }.clearAndSetSemantics { contentDescription = appName }.testTag("intro"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.introGap)) {
                pops.forEachIndexed { k, p -> Bubble(Format.letter(k), filled && k == INTRO_FILLED, Modifier.scale(p.value)) }
            }
            Spacer(Modifier.height(sp.xl))
            Text(
                appName, style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.graphicsLayer {
                    alpha = title.value.coerceIn(0f, 1f)
                    scaleX = title.value
                    scaleY = title.value
                },
            )
        }
    }
}

@Composable
private fun Guide(vm: AppVm) {
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(1) }
    var forward by remember { mutableStateOf(true) }
    var edit by rememberSaveable { mutableStateOf<Edit?>(null) }
    fun go(to: Int) {
        forward = to > step
        step = to.coerceIn(1, STEPS)
    }
    BackHandler(step > 1) { go(step - 1) }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(step, modifier = Modifier.weight(1f), transitionSpec = {
            val dir = if (forward) 1 else -1
            (slideInHorizontally(AppMotion.stepIn()) { it / SLIDE_PART * dir } + fadeIn(AppMotion.stepIn())) togetherWith
                (slideOutHorizontally(AppMotion.stepOut()) { -it / SLIDE_PART * dir } + fadeOut(AppMotion.stepOut()))
        }, contentAlignment = Alignment.TopCenter, label = "step") { st ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max = Dimens.formMaxWidth).fillMaxWidth().padding(bottom = sp.l)) {
                    when (st) {
                        1 -> Page(R.string.setup_1_title, R.string.setup_1_body) { SampleForm() }

                        2 -> Page(R.string.setup_2_title, R.string.setup_2_body) { UsualTest(s.draft) { edit = it } }

                        PRACTICE_STEP -> Page(R.string.setup_3_title, R.string.setup_3_body, wide = true) { Practice() }

                        LOOK_STEP -> Page(R.string.setup_4_title, R.string.setup_4_body) {
                            LookCard(s.theme.ordinal, isDark(s.theme), s.pureBlack, "setup_", onTheme = { vm.setTheme(ThemeMode.entries[it]) }, onBlack = { vm.setPureBlack(it) })
                        }

                        else -> Page(R.string.setup_5_title, R.string.setup_5_body) { SamplePaused() }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xl, vertical = sp.l), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.setup_step, step, STEPS), style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).testTag("step_count"),
            )
            ShapeMorphNextButton(step, STEPS, stringResource(if (step == STEPS) R.string.setup_open else R.string.setup_next), {
                if (step == STEPS) vm.finishSetup() else go(step + 1)
            })
        }
    }
    edit?.let { e -> EditSheet(e, s.draft, FormActions(vm::setQuestions, vm::setMinutes, vm::setPaperSet, vm::setOptions)) { edit = null } }
}

@Composable
private fun Page(title: Int, body: Int, wide: Boolean = false, content: @Composable () -> Unit) {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxWidth().padding(top = sp.xxl)) {
        Text(stringResource(title), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = sp.xl).semantics { heading() })
        Text(
            stringResource(body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = sp.xl, end = sp.xl, top = sp.m, bottom = sp.xl),
        )
        Column(Modifier.padding(horizontal = if (wide) sp.s else sp.xl)) { content() }
    }
}

/** The real form with sample values, as a picture: touches pass over it. */
@Composable
private fun SampleForm() {
    val sp = LocalSpacing.current
    val sample = stringResource(R.string.sample_test)
    val name = remember(sample) { TextFieldState(sample) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.clearAndSetSemantics { }.pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (it.pressed && !it.previousPressed) it.consume() } }
        },
    ) { Box(Modifier.padding(sp.l)) { NewTestForm(Draft(paperSet = "B"), name, remember { TextFieldState() }, "", {}, {}) } }
}

@Composable
private fun UsualTest(draft: Draft, onEdit: (Edit) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
        ValueTile(stringResource(R.string.questions), draft.questions.toString(), R.drawable.ic_edit, "setup_questions", Modifier.fillMaxWidth()) { onEdit(Edit.QUESTIONS) }
        ValueTile(stringResource(R.string.minutes), draft.minutes.toString(), R.drawable.ic_edit, "setup_minutes", Modifier.fillMaxWidth()) { onEdit(Edit.MINUTES) }
        ValueTile(stringResource(R.string.options), Format.range(draft.options), R.drawable.ic_expand_more, "setup_options", Modifier.fillMaxWidth()) { onEdit(Edit.OPTIONS) }
    }
}

/** Four real rows and the real keys. Nothing is saved. */
@Composable
private fun Practice() {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val answers = remember { mutableStateMapOf(41 to 3, 42 to 0) }
    var at by rememberSaveable { mutableIntStateOf(43) }
    var marks by remember { mutableStateOf(setOf(41)) }
    BoxWithConstraints {
        val cell = bubbleCell(maxWidth, INTRO_BUBBLES)
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = SheetShapes.card, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = sp.xs)) {
                for (q in PRACTICE_FROM..PRACTICE_LAST) {
                    SheetRow(q, INTRO_BUBBLES, answers[q] ?: -1, q in marks, q == at, cell, onPick = { row, k ->
                        haptics.tick()
                        at = row
                        if (answers[row] == k) answers.remove(row) else answers[row] = k
                    }, onMark = { marks = if (it in marks) marks - it else marks + it })
                }
            }
        }
    }
    KeyRow(INTRO_BUBBLES, Modifier.padding(top = sp.l), container = MaterialTheme.colorScheme.surfaceContainerHigh) { k ->
        haptics.tick()
        answers[at] = k
        at = if (at < PRACTICE_LAST) at + 1 else PRACTICE_FROM
    }
}

@Composable
private fun SamplePaused() {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.primaryContainer, contentColor = cs.onPrimaryContainer, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        Column(Modifier.padding(sp.xl)) {
            Text(stringResource(R.string.paused), style = MaterialTheme.typography.titleSmall)
            Text(Format.clock(SAMPLE_LEFT_MS), style = MaterialTheme.typography.displayMedium)
            Text(Format.details(stringResource(R.string.sample_test), stringResource(R.string.set_letter, "B")), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
