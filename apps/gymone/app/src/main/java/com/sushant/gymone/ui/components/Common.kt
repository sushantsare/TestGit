@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.gymone.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.sushant.gymone.R
import com.sushant.gymone.data.Library
import com.sushant.gymone.data.Logic
import com.sushant.gymone.ui.theme.ButtonShapes
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.GroupShapes
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.LocalSpacing
import com.sushant.gymone.ui.theme.capped

/** One haptics map for the whole app (android-ui-designer §18). */
class Haptics(private val view: View) {
    fun tick() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    fun longPress() = view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    fun confirm() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    fun reject() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/** Inner screens: small top bar with Back. */
@Composable
fun ScreenScaffold(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack, modifier = Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") } },
                actions = { actions() },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background),
            )
        },
        content = content,
    )
}

/** Title of the Plan and Progress tabs. */
@Composable
fun TabTitle(text: String) {
    val sp = LocalSpacing.current
    Text(text, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = sp.xs, top = sp.m, bottom = sp.l).semantics { heading() })
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = modifier.padding(start = sp.xs, top = sp.gutter, bottom = sp.s).semantics { heading() })
}

@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSpacing.current
    Column(
        modifier.fillMaxWidth().clip(GroupShapes.single).background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(sp.l),
        content = content,
    )
}

fun groupShape(i: Int, n: Int): Shape = when {
    n == 1 -> GroupShapes.single
    i == 0 -> GroupShapes.first
    i == n - 1 -> GroupShapes.last
    else -> GroupShapes.middle
}

/** One row of a grouped list: title, second line, and something at the end. */
@Composable
fun GroupRow(
    i: Int, n: Int, title: String, subtitle: String? = null, modifier: Modifier = Modifier, selected: Boolean = false,
    onClick: (() -> Unit)? = null, leading: (@Composable () -> Unit)? = null, trailing: (@Composable RowScope.() -> Unit)? = null, stack: Boolean = false,
) {
    // with very large text the end text goes under the row text instead of squeezing it
    val under = stack && LocalDensity.current.fontScale > STACK_FROM
    val sp = LocalSpacing.current
    val bg by animateColorAsState(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer, label = "row")
    Row(
        modifier.fillMaxWidth().clip(groupShape(i, n)).background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = Dimens.rowMin)
            .padding(start = if (leading != null) sp.s else sp.l, end = sp.l, top = sp.s, bottom = sp.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(sp.m)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (under && trailing != null) Row { trailing() }
        }
        if (trailing != null && !under) { Spacer(Modifier.width(sp.m)); trailing() }
    }
}
private const val STACK_FROM = 1.5f

@Composable
fun GroupColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.xxs), content = content)

/** The text at the end of a row: accent when it means progress. */
@Composable
fun EndText(text: String, accent: Boolean = false) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun SwitchRow(i: Int, n: Int, title: String, subtitle: String?, checked: Boolean, tag: String, onRow: (() -> Unit)? = null, onChange: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    val sp = LocalSpacing.current
    val toggle = { haptics.tick(); onChange(!checked) }
    // one element for screen readers; with [onRow] the row opens details and only the switch toggles
    Row(
        Modifier.fillMaxWidth().clip(groupShape(i, n)).background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (onRow != null) Modifier.clickable(onClick = onRow) else Modifier.clickable(role = Role.Switch) { toggle() }.semantics { stateDescription = if (checked) "On" else "Off" })
            .heightIn(min = Dimens.rowMin).padding(horizontal = sp.l, vertical = sp.s).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(sp.m))
        Switch(checked, onCheckedChange = if (onRow != null) { _ -> toggle() } else null, modifier = Modifier.testTag("${tag}_switch").then(if (onRow != null) Modifier.semantics { contentDescription = title } else Modifier))
    }
}

enum class Btn { MAIN, TONAL, OUTLINE, ICE, GRAPHITE, WHITE }

@Composable
fun BigButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, kind: Btn = Btn.MAIN, icon: Int? = null,
    height: Dp = Dimens.button, enabled: Boolean = true, style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val c = LocalAppColors.current
    val s = MaterialTheme.colorScheme
    val (bg, fg) = when (kind) {
        Btn.MAIN -> c.big to c.onBig
        Btn.TONAL -> s.secondaryContainer to s.onSecondaryContainer
        Btn.OUTLINE -> Color.Transparent to s.onSurface
        Btn.ICE -> c.ice to c.onIce
        Btn.GRAPHITE -> c.heroButton to c.onHero
        Btn.WHITE -> s.background to s.onBackground
    }
    val shapes = when {
        height >= Dimens.buttonBig -> ButtonDefaults.shapes(ButtonShapes.big, ButtonShapes.bigPressed)
        height >= Dimens.button -> ButtonDefaults.shapes(ButtonShapes.normal, ButtonShapes.normalPressed)
        else -> ButtonDefaults.shapes(ButtonShapes.small, ButtonShapes.smallPressed)
    }
    val sp = LocalSpacing.current
    Button(
        onClick = onClick, shapes = shapes, modifier = modifier.heightIn(min = height), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
        border = if (kind == Btn.OUTLINE) BorderStroke(Dimens.line, s.outline) else null,
        contentPadding = PaddingValues(horizontal = sp.m, vertical = sp.s),
    ) {
        if (icon != null) { Icon(painterResource(icon), null, Modifier.size(Dimens.icon)); Spacer(Modifier.width(sp.s)) }
        Text(text, style = style, textAlign = TextAlign.Center)
    }
}

/** Round icon button on the graphite area or on cards. */
@Composable
fun RoundButton(icon: Int, label: String, tag: String, modifier: Modifier = Modifier, bg: Color = LocalAppColors.current.heroButton, fg: Color = LocalAppColors.current.onHero, onClick: () -> Unit) {
    IconButton(
        onClick = onClick, modifier = modifier.size(Dimens.roundButton).testTag(tag), shape = CircleShape,
        colors = IconButtonDefaults.iconButtonColors(containerColor = bg, contentColor = fg),
    ) { Icon(painterResource(icon), label) }
}

/** − value + with big targets; tap the number to type it. */
@Composable
fun Stepper(
    value: String, unit: String, tag: String, onMinus: () -> Unit, onPlus: () -> Unit, onType: () -> Unit, modifier: Modifier = Modifier,
    size: Dp = Dimens.stepper, label: String? = null, style: TextStyle = MaterialTheme.typography.displaySmall, container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val sp = LocalSpacing.current
    val h = rememberHaptics()
    val what = label ?: unit
    @Composable
    fun Step(icon: Int, desc: String, t: String, onClick: () -> Unit) {
        Button(
            onClick = { h.tick(); onClick() }, shapes = ButtonDefaults.shapes(ButtonShapes.normal, ButtonShapes.normalPressed),
            modifier = Modifier.size(size).testTag(t), contentPadding = PaddingValues(Dimens.zero),
            colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = MaterialTheme.colorScheme.onSurface),
        ) { Icon(painterResource(icon), desc) }
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (label != null) Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(Dimens.stepperLabel))
        Step(R.drawable.ic_remove, "Less, $what", "${tag}_minus", onMinus)
        Row(
            Modifier.weight(1f).heightIn(min = Dimens.touchTarget).clip(MaterialTheme.shapes.medium)
                .clickable(role = Role.Button, onClickLabel = "Type the number", onClick = onType).testTag("${tag}_value"),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Row {
                Text(value, style = style.capped(), modifier = Modifier.alignByBaseline(), maxLines = 1)
                if (unit.isNotEmpty() && label == null) {
                    Spacer(Modifier.width(sp.s))
                    Text(unit, style = MaterialTheme.typography.titleMedium.capped(1.3f), modifier = Modifier.alignByBaseline(), maxLines = 1)
                }
            }
        }
        Step(R.drawable.ic_add, "More, $what", "${tag}_plus", onPlus)
    }
}

/** Mon to Sun in one row. Selecting changes colour and corners only, never the size. */
@Composable
fun DayRow(selected: Set<Int>, tag: String, modifier: Modifier = Modifier, onTap: (Int) -> Unit) {
    val h = rememberHaptics()
    val sp = LocalSpacing.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.xs)) {
        Library.dayNames.forEachIndexed { i, name ->
            val on = i + 1 in selected
            val corner by animateDpAsState(if (on) Dimens.dayChipSquare else Dimens.dayChipRound, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner")
            val bg by animateColorAsState(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.motionScheme.fastEffectsSpec(), label = "bg")
            Box(
                Modifier.weight(1f).heightIn(min = Dimens.dayChip).clip(RoundedCornerShape(corner.coerceAtLeast(Dimens.zero))).background(bg)
                    .clickable(role = Role.Button) { h.tick(); onTap(i + 1) }.semantics { this.selected = on }.testTag("${tag}_${i + 1}"),
                contentAlignment = Alignment.Center,
            ) { FitText(name, style = MaterialTheme.typography.labelMedium, color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface) }
        }
    }
}

@Composable
fun PickChip(text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    val h = rememberHaptics()
    val corner by animateDpAsState(if (on) Dimens.dayChipSquare else Dimens.iconSmall, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner")
    val sp = LocalSpacing.current
    Box(
        Modifier.heightIn(min = Dimens.touchTarget).clickable(role = Role.Button) { h.tick(); onClick() }.semantics { selected = on }.testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.heightIn(min = Dimens.chip).clip(RoundedCornerShape(corner.coerceAtLeast(Dimens.zero)))
                .background(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = sp.l),
            contentAlignment = Alignment.Center,
        ) { Text(text, style = MaterialTheme.typography.labelMedium, color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface) }
    }
}

/** Two or three equal choices joined together (connected group). */
@Composable
fun SegmentRow(options: List<String>, selected: Int, tagPrefix: String, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val h = rememberHaptics()
    val sp = LocalSpacing.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.xxs)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val round = Dimens.dayChipRound
            val inner by animateDpAsState(if (on) round else sp.s, MaterialTheme.motionScheme.fastSpatialSpec(), label = "inner")
            val s = inner.coerceAtLeast(Dimens.zero)
            val e = if (i == options.lastIndex) round else s
            val b = if (i == 0) round else s
            Box(
                Modifier.weight(1f).heightIn(min = Dimens.touchTarget).clip(RoundedCornerShape(b, e, e, b))
                    .background(if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(role = Role.RadioButton) { if (!on) { h.tick(); onSelect(i) } }.semantics { this.selected = on }.testTag("${tagPrefix}_$i"),
                contentAlignment = Alignment.Center,
            ) {
                FitText(label, modifier = Modifier.padding(horizontal = sp.s), style = MaterialTheme.typography.labelMedium, color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun Sheet(onClose: () -> Unit, title: String, subtitle: String? = null, tag: String, content: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSpacing.current
    ModalBottomSheet(
        onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = sp.gutter).padding(bottom = sp.gutter).testTag(tag)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.xs))
            Spacer(Modifier.heightIn(min = sp.l))
            content()
        }
    }
}

/** Typing a number instead of tapping + many times. Wrong input shows the allowed range and saves nothing. */
@Composable
fun NumberDialog(title: String, start: Double, range: ClosedFloatingPointRange<Double>, decimal: Boolean, onClose: () -> Unit, onSave: (Double) -> Unit) {
    val first = Logic.num(start)
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(first, TextRange(0, first.length))) }
    var bad by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val save = {
        val v = field.text.trim().replace(',', '.').toDoubleOrNull()
        if (v == null || v !in range || (!decimal && v % 1.0 != 0.0)) bad = true else { onSave(v); onClose() }
    }
    AlertDialog(
        onDismissRequest = onClose, title = { Text(title) },
        text = {
            OutlinedTextField(
                field, { field = it; bad = false }, singleLine = true, isError = bad, modifier = Modifier.focusRequester(focus).testTag("number_field"),
                textStyle = MaterialTheme.typography.titleLarge,
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                supportingText = if (bad) { { Text("Enter a number from ${Logic.num(range.start)} to ${Logic.num(range.endInclusive)}") } } else null,
            )
        },
        confirmButton = { TextButton(onClick = save, modifier = Modifier.testTag("number_save")) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, yes: String, onClose: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onClose, title = { Text(title) }, text = { Text(body) },
    confirmButton = { TextButton(onClick = { onClose(); onYes() }, modifier = Modifier.testTag("confirm_yes")) { Text(yes) } },
    dismissButton = { TextButton(onClick = onClose, modifier = Modifier.testTag("confirm_no")) { Text("Cancel") } },
)

/** A plain empty page: icon, one line of what goes here, and what to do. */
@Composable
fun EmptyState(icon: Int, title: String, body: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    val sp = LocalSpacing.current
    Column(modifier.fillMaxWidth().padding(sp.xl).testTag("empty"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(sp.s)) {
        Icon(painterResource(icon), null, Modifier.size(Dimens.emptyIcon), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = Dimens.bodyMaxWidth))
        if (action != null) BigButton(action, onAction, Modifier.testTag("empty_action"), Btn.TONAL)
    }
}

@Composable
fun Muscle(name: String, primary: Boolean) {
    val c = LocalAppColors.current
    val sp = LocalSpacing.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(Dimens.dot).clip(CircleShape).background(if (primary) c.musclePrimary else c.muscleSecondary))
        Spacer(Modifier.width(sp.s))
        Text(name, style = MaterialTheme.typography.labelMedium)
    }
}
