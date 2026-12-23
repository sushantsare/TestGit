@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.omr.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.omr.R
import com.sushant.omr.data.Format
import com.sushant.omr.data.Sheet
import com.sushant.omr.ui.AppVm
import com.sushant.omr.ui.LocalNav
import com.sushant.omr.ui.components.ConfirmDialog
import com.sushant.omr.ui.components.FlagButton
import com.sushant.omr.ui.components.KeyColumn
import com.sushant.omr.ui.components.KeyRow
import com.sushant.omr.ui.components.MainButton
import com.sushant.omr.ui.components.PlainIcon
import com.sushant.omr.ui.components.SheetRow
import com.sushant.omr.ui.components.bubbleCell
import com.sushant.omr.ui.components.polygonShape
import com.sushant.omr.ui.components.rememberHaptics
import com.sushant.omr.ui.theme.AppMotion
import com.sushant.omr.ui.theme.CapFontScale
import com.sushant.omr.ui.theme.Dimens
import com.sushant.omr.ui.theme.LocalSpacing
import com.sushant.omr.ui.theme.SheetShapes
import com.sushant.omr.ui.theme.SheetType
import com.sushant.omr.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val GONE_MS = 600L
private const val SECOND = 1_000L

/** Rows in one block when the sheet shows side-by-side columns (tablets). */
const val BLOCK = 10

class SheetActions(
    val onPick: (Int, Int) -> Unit = { _, _ -> }, val onKey: (Int) -> Unit = {}, val onOne: (Int) -> Unit = {}, val onMark: (Int) -> Unit = {},
    val onStep: (Int) -> Unit = {}, val onPause: () -> Unit = {}, val onView: () -> Unit = {}, val onJump: () -> Unit = {}, val onSubmit: () -> Unit = {},
)

@Composable
fun SheetScreen(vm: AppVm) {
    val nav = LocalNav.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val sheet = live
    if (sheet == null) {
        // submitting opens the finished sheet by itself; anything else that ends here goes Home
        if (ready) {
            LaunchedEffect(Unit) {
                delay(GONE_MS)
                if (nav.currentDestination?.route == "sheet") nav.popBackStack("home", inclusive = false)
            }
        }
        return
    }
    if (sheet.test.paused) {
        PausedContent(sheet.test.remainingMs) { vm.resume() }
        return
    }
    val view = LocalView.current
    DisposableEffect(view) { // the screen stays on while the test runs (his choice)
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { vm.pause() }
    var askSubmit by rememberSaveable { mutableStateOf(false) }
    var jump by rememberSaveable { mutableStateOf(false) }
    val n = sheet.test.questions
    SheetContent(
        sheet, oneView = s.oneView, left = { vm.remaining() },
        actions = SheetActions(
            onPick = { q, k ->
                haptics.tick()
                vm.moveTo(q)
                vm.fill(q, k, toggle = true)
            },
            onKey = { k ->
                haptics.tick()
                val q = vm.live.value?.test?.cursor ?: return@SheetActions
                if (vm.fill(q, k, toggle = false)) vm.moveTo(q + 1)
            },
            onOne = { k ->
                haptics.tick()
                val q = vm.live.value?.test?.cursor ?: return@SheetActions
                if (vm.fill(q, k, toggle = true) && q < n) {
                    scope.launch {
                        delay(AppMotion.NEXT_QUESTION_MS)
                        // move on only if he has not gone elsewhere or changed his mind meanwhile
                        val now = vm.live.value
                        if (now != null && now.test.cursor == q && now.answers[q] == k) vm.moveTo(q + 1)
                    }
                }
            },
            onMark = {
                haptics.tick()
                vm.mark(it)
            },
            onStep = { vm.moveTo((vm.live.value?.test?.cursor ?: 1) + it) },
            onPause = { vm.pause() },
            onView = { vm.setOneView(!s.oneView) },
            onJump = { jump = true },
            onSubmit = { askSubmit = true },
        ),
    )
    if (jump) JumpSheet(n, sheet.marks, onClose = { jump = false }) { vm.moveTo(it) }
    if (askSubmit) {
        ConfirmDialog(
            title = stringResource(R.string.submit_title), body = stringResource(R.string.submit_body),
            yes = stringResource(R.string.submit), no = stringResource(R.string.keep_going), onDismiss = { askSubmit = false },
        ) {
            askSubmit = false
            haptics.confirm()
            vm.submit()
        }
    }
}

@Composable
fun SheetContent(sheet: Sheet, oneView: Boolean, left: () -> Long, actions: SheetActions) {
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val tablet = maxWidth >= Dimens.twoPane && maxHeight >= Dimens.twoPaneMinHeight
        val short = !tablet && maxHeight < Dimens.shortHeight && maxWidth > maxHeight
        when {
            tablet -> TabletSheet(sheet, oneView, left, actions, maxWidth)
            short -> SidewaysSheet(sheet, oneView, left, actions)
            else -> PhoneSheet(sheet, oneView, left, actions)
        }
    }
}

// ---------- phone, upright

@Composable
private fun PhoneSheet(sheet: Sheet, oneView: Boolean, left: () -> Long, a: SheetActions) {
    val sp = LocalSpacing.current
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        ClockBar(oneView, left, a, Modifier.statusBarsPadding().padding(start = sp.m, end = sp.s))
        if (oneView) {
            Column(Modifier.weight(1f).widthIn(max = Dimens.formMaxWidth).fillMaxWidth().padding(horizontal = sp.l)) {
                QuestionTitle(sheet, a, Modifier.padding(vertical = sp.s))
                OptionStack(sheet, a, Modifier.weight(1f).fillMaxWidth())
            }
            Toolbar(a, Modifier.navigationBarsPadding().padding(start = sp.l, end = sp.l, top = sp.s, bottom = sp.m).widthIn(max = Dimens.formMaxWidth))
        } else {
            Column(Modifier.weight(1f).widthIn(max = Dimens.formMaxWidth).fillMaxWidth()) {
                Rows(sheet, a, Modifier.weight(1f).padding(horizontal = sp.s))
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = SheetShapes.panel,
                modifier = Modifier.fillMaxWidth().shadow(Dimens.panelShadow, SheetShapes.panel),
            ) {
                Column(Modifier.navigationBarsPadding().padding(start = sp.m, end = sp.m, top = sp.xs, bottom = sp.m), horizontalAlignment = Alignment.CenterHorizontally) {
                    QuestionLine(sheet, a, Modifier.widthIn(max = Dimens.formMaxWidth))
                    KeyRow(sheet.test.options, Modifier.padding(top = sp.s).widthIn(max = Dimens.formMaxWidth), onKey = a.onKey)
                }
            }
        }
    }
}

// ---------- phone, sideways

@Composable
private fun SidewaysSheet(sheet: Sheet, oneView: Boolean, left: () -> Long, a: SheetActions) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = sp.m, vertical = sp.s), horizontalArrangement = Arrangement.spacedBy(sp.m)) {
        if (oneView) {
            OptionStack(sheet, a, Modifier.weight(1f).fillMaxHeight())
        } else {
            Rows(sheet, a, Modifier.weight(1f).fillMaxHeight())
        }
        Panel(Modifier.width(Dimens.sidePanelPhone).fillMaxHeight()) {
            ClockBar(oneView, left, a)
            Spacer(Modifier.weight(1f))
            if (oneView) {
                QuestionTitle(sheet, a)
                Spacer(Modifier.weight(1f))
                Toolbar(a)
            } else {
                QuestionLine(sheet, a)
                KeyRow(sheet.test.options, Modifier.padding(top = sp.s), onKey = a.onKey)
            }
        }
    }
}

// ---------- tablet

@Composable
private fun TabletSheet(sheet: Sheet, oneView: Boolean, left: () -> Long, a: SheetActions, width: Dp) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(sp.xl), horizontalArrangement = Arrangement.spacedBy(sp.xl)) {
        Panel(Modifier.width(Dimens.sidePanel).fillMaxHeight()) {
            ClockBar(oneView, left, a)
            if (oneView) {
                QuestionTitle(sheet, a, Modifier.padding(vertical = sp.s))
                Spacer(Modifier.weight(1f))
                Toolbar(a)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = sp.xs)) {
                    QuestionText(sheet, Modifier.weight(1f))
                    PlainIcon(R.drawable.ic_pin, stringResource(R.string.cd_jump), "jump", onClick = a.onJump)
                }
                KeyColumn(sheet.test.options, Modifier.padding(top = sp.s).weight(1f).verticalScroll(rememberScrollState()), a.onKey)
                SubmitButton(a, Modifier.fillMaxWidth().padding(top = sp.s))
            }
        }
        if (oneView) {
            OptionStack(sheet, a, Modifier.widthIn(max = Dimens.formMaxWidth).fillMaxSize())
        } else {
            val room = width - Dimens.sidePanel - sp.xl * 3
            Blocks(sheet, a, maxOf(1, (room / Dimens.sheetColumn).toInt()), Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun Panel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.extraLarge, modifier = modifier) {
        Column(Modifier.padding(LocalSpacing.current.m), content = content)
    }
}

// ---------- pieces

@Composable
private fun ClockBar(oneView: Boolean, left: () -> Long, a: SheetActions, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().heightIn(min = Dimens.listRow), verticalAlignment = Alignment.CenterVertically) {
        Surface(onClick = a.onPause, shape = MaterialTheme.shapes.medium, color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer, modifier = Modifier.size(Dimens.touchTarget).testTag("pause")) {
            Box(contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_pause_filled), stringResource(R.string.cd_pause)) }
        }
        Clock(left, Modifier.weight(1f).padding(horizontal = sp.m))
        PlainIcon(
            if (oneView) R.drawable.ic_table_rows else R.drawable.ic_splitscreen, stringResource(if (oneView) R.string.cd_view_rows else R.string.cd_view_one),
            "view", container = cs.surfaceContainerHigh, onClick = a.onView,
        )
    }
}

/** Reads the real time left just after every full second, so it never drifts. */
@Composable
private fun Clock(left: () -> Long, modifier: Modifier = Modifier) {
    var ms by remember { mutableLongStateOf(left()) }
    LaunchedEffect(Unit) {
        while (true) {
            ms = left()
            delay(ms % SECOND + 1)
        }
    }
    val text = Format.clock(ms)
    val label = stringResource(R.string.cd_time_left, text)
    CapFontScale(CLOCK_CAP) {
        Text(text, style = MaterialTheme.typography.headlineMedium, maxLines = 1, softWrap = false, modifier = modifier.semantics { contentDescription = label }.testTag("clock"))
    }
}

@Composable
private fun QuestionText(sheet: Sheet, modifier: Modifier = Modifier) {
    Text(stringResource(R.string.question_n, sheet.test.cursor), style = MaterialTheme.typography.titleMedium, modifier = modifier.testTag("current_q"))
}

@Composable
private fun QuestionLine(sheet: Sheet, a: SheetActions, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Row(modifier.fillMaxWidth().heightIn(min = Dimens.button).padding(start = sp.s), verticalAlignment = Alignment.CenterVertically) {
        QuestionText(sheet, Modifier.weight(1f))
        PlainIcon(R.drawable.ic_pin, stringResource(R.string.cd_jump), "jump", onClick = a.onJump)
        Spacer(Modifier.width(sp.xs))
        SubmitButton(a)
    }
}

/** Quieter than the keys on purpose: submitting happens once, filling 150 times. */
@Composable
private fun SubmitButton(a: SheetActions, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Button(
        onClick = a.onSubmit, shapes = ButtonDefaults.shapes(shape = CircleShape, pressedShape = SheetShapes.pressed),
        colors = ButtonDefaults.buttonColors(containerColor = cs.secondaryContainer, contentColor = cs.onSecondaryContainer),
        contentPadding = PaddingValues(horizontal = LocalSpacing.current.xl),
        modifier = modifier.heightIn(min = Dimens.touchTarget).testTag("submit"),
    ) { CapFontScale(CLOCK_CAP) { Text(stringResource(R.string.submit), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) } }
}

@Composable
private fun Toolbar(a: SheetActions, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = SheetShapes.toolbar, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = Dimens.buttonBig).padding(horizontal = sp.s), verticalAlignment = Alignment.CenterVertically) {
            PlainIcon(R.drawable.ic_chevron_left, stringResource(R.string.cd_previous), "previous") { a.onStep(-1) }
            PlainIcon(R.drawable.ic_chevron_right, stringResource(R.string.cd_next), "next") { a.onStep(1) }
            Spacer(Modifier.weight(1f))
            PlainIcon(R.drawable.ic_pin, stringResource(R.string.cd_jump), "jump", onClick = a.onJump)
            Spacer(Modifier.width(sp.xs))
            SubmitButton(a)
        }
    }
}

@Composable
private fun QuestionTitle(sheet: Sheet, a: SheetActions, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    val q = sheet.test.cursor
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        CapFontScale(CLOCK_CAP) {
            Row(Modifier.weight(1f)) {
                Text(q.toString(), style = MaterialTheme.typography.displayMedium, modifier = Modifier.alignByBaseline().testTag("current_q"))
                Spacer(Modifier.width(sp.s))
                Text(
                    stringResource(R.string.of_n, sheet.test.questions), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        FlagButton(q, q in sheet.marks, container = MaterialTheme.colorScheme.surfaceContainer) { a.onMark(q) }
    }
}

/** Five wide answers. They share the height when it is short, and scroll if even that is not enough. */
@Composable
private fun OptionStack(sheet: Sheet, a: SheetActions, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val q = sheet.test.cursor
    val n = sheet.test.options
    BoxWithConstraints(modifier) {
        val each = ((maxHeight - sp.s * (n - 1)) / n).coerceIn(Dimens.optionMin, Dimens.option)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(sp.s)) {
            repeat(n) { k ->
                val on = sheet.answers[q] == k
                val label = stringResource(R.string.cd_option, q, Format.letter(k))
                Surface(
                    selected = on, onClick = { a.onOne(k) }, shape = if (on) SheetShapes.optionOn else SheetShapes.option,
                    color = if (on) cs.primary else cs.surfaceContainer, contentColor = if (on) cs.onPrimary else cs.onSurface,
                    modifier = Modifier.fillMaxWidth().height(each).semantics { contentDescription = label }.testTag("one_$k"),
                ) {
                    Box(contentAlignment = Alignment.Center) { CapFontScale(CLOCK_CAP) { Text(Format.letter(k), style = SheetType.option) } }
                }
            }
        }
    }
}

/** Keeps the current row in the comfortable middle: scrolls only when it nears an edge, so the rows don't jump about. */
@Composable
private fun FollowCursor(list: LazyListState, index: Int) {
    val reduced = rememberReducedMotion()
    LaunchedEffect(index) {
        val info = list.layoutInfo
        val height = info.viewportEndOffset - info.viewportStartOffset
        if (height <= 0) return@LaunchedEffect
        val row = info.visibleItemsInfo.firstOrNull { it.index == index }
        val size = info.visibleItemsInfo.firstOrNull()?.size ?: 0
        if (row != null && row.offset >= size && row.offset + row.size <= height * 3 / 4) return@LaunchedEffect
        if (row != null && row.size > height / 2 && row.offset >= 0 && row.offset + row.size <= height) return@LaunchedEffect
        val to = -((height - size) * 2 / 5).coerceAtLeast(0)
        if (reduced || row == null) list.scrollToItem(index, to) else list.animateScrollToItem(index, to)
    }
}

@Composable
private fun Rows(sheet: Sheet, a: SheetActions, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    val t = sheet.test
    val list = rememberLazyListState((t.cursor - 4).coerceAtLeast(0))
    FollowCursor(list, t.cursor - 1)
    BoxWithConstraints(modifier) {
        val cell = bubbleCell(maxWidth, t.options)
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = SheetShapes.card, modifier = Modifier.fillMaxWidth()) {
            LazyColumn(Modifier.testTag("rows"), state = list, contentPadding = PaddingValues(vertical = sp.xs)) {
                items(t.questions, key = { it + 1 }, contentType = { "row" }) { i ->
                    val q = i + 1
                    SheetRow(q, t.options, sheet.answers[q] ?: -1, q in sheet.marks, q == t.cursor, cell, onPick = a.onPick, onMark = a.onMark)
                }
            }
        }
    }
}

/** Side-by-side columns of ten questions, read downwards like the printed sheet. */
@Composable
private fun Blocks(sheet: Sheet, a: SheetActions, columns: Int, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    val t = sheet.test
    val per = BLOCK * columns
    val list = rememberLazyListState((t.cursor - 1) / per)
    FollowCursor(list, (t.cursor - 1) / per)
    LazyColumn(modifier.testTag("rows"), state = list, verticalArrangement = Arrangement.spacedBy(sp.l)) {
        items((t.questions + per - 1) / per, key = { it }, contentType = { "block" }) { b ->
            BlockRow(columns, b * per, t.questions) { q, width ->
                SheetRow(q, t.options, sheet.answers[q] ?: -1, q in sheet.marks, q == t.cursor, bubbleCell(width, t.options), onPick = a.onPick, onMark = a.onMark)
            }
        }
    }
}

/** One band of [columns] cards holding the questions after [from]. */
@Composable
fun BlockRow(columns: Int, from: Int, total: Int, row: @Composable (Int, Dp) -> Unit) {
    val sp = LocalSpacing.current
    BoxWithConstraints {
        val width = (maxWidth - sp.l * (columns - 1)) / columns
        Row(horizontalArrangement = Arrangement.spacedBy(sp.l)) {
            repeat(columns) { c ->
                val qs = (from + c * BLOCK + 1)..minOf(total, from + (c + 1) * BLOCK)
                if (qs.isEmpty()) return@repeat
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = SheetShapes.card, modifier = Modifier.width(width)) {
                    Column(Modifier.padding(vertical = sp.xs)) { qs.forEach { q -> row(q, width) } }
                }
            }
        }
    }
}

// ---------- paused and jump

@Composable
fun PausedContent(leftMs: Long, onResume: () -> Unit) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val flower = remember { polygonShape(MaterialShapes.Cookie9Sided) }
    BoxWithConstraints(Modifier.fillMaxSize().background(cs.background).windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.Center) {
        val short = maxHeight < Dimens.shortHeight
        val art: @Composable () -> Unit = {
            Box(Modifier.size(if (short) Dimens.appIcon else Dimens.heroShape).clip(flower).background(cs.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_pause_filled), null, tint = cs.onSecondaryContainer, modifier = Modifier.size(if (short) Dimens.touchTarget else Dimens.iconHero))
            }
        }
        val words: @Composable () -> Unit = {
            Column(Modifier.widthIn(max = Dimens.formMaxWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                CapFontScale(CLOCK_CAP) { Text(Format.clock(leftMs), style = MaterialTheme.typography.displayLarge, maxLines = 1, modifier = Modifier.testTag("paused_clock")) }
                Text(
                    stringResource(R.string.paused_body), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = sp.s, bottom = if (short) sp.l else sp.xxl + sp.s),
                )
                MainButton(stringResource(R.string.resume), "resume", icon = R.drawable.ic_play_arrow_filled, big = true, onClick = onResume)
            }
        }
        if (short) {
            Row(Modifier.padding(horizontal = sp.xl), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.xxl)) {
                art()
                Box(Modifier.weight(1f, fill = false)) { words() }
            }
        } else {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(sp.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                art()
                Spacer(Modifier.height(sp.xxl))
                words()
            }
        }
    }
}

@Composable
private fun JumpSheet(questions: Int, marks: Set<Int>, onClose: () -> Unit, onGo: (Int) -> Unit) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val state = rememberTextFieldState()
    var error by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.text) { if (error && state.text.toString().toIntOrNull() in 1..questions) error = false }
    val go = {
        val n = state.text.toString().toIntOrNull()
        if (n != null && n in 1..questions) {
            onGo(n)
            onClose()
        } else {
            haptics.reject()
            error = true
        }
    }
    BottomSheet(stringResource(R.string.jump_title), "jump_sheet", onClose) {
        NumberField(state, 1..questions, error, "jump_field", ImeAction.Go, go)
        if (marks.isNotEmpty()) {
            Text(stringResource(R.string.review_later), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = sp.l, bottom = sp.s))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
                marks.sorted().forEach { q ->
                    val label = stringResource(R.string.question_n, q)
                    Surface(
                        onClick = {
                            onGo(q)
                            onClose()
                        },
                        shape = MaterialTheme.shapes.medium, color = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer,
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = label }.testTag("review_$q"),
                    ) {
                        Row(Modifier.heightIn(min = Dimens.touchTarget).padding(horizontal = sp.l), verticalAlignment = Alignment.CenterVertically) {
                            Icon(painterResource(R.drawable.ic_flag_filled), null, modifier = Modifier.size(Dimens.iconSmall))
                            Spacer(Modifier.width(sp.s))
                            Text(q.toString(), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(sp.l))
        MainButton(stringResource(R.string.jump_go), "jump_go", onClick = go)
    }
}
