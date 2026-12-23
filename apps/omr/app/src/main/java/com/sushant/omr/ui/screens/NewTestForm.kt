@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.omr.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.sushant.omr.R
import com.sushant.omr.data.Draft
import com.sushant.omr.data.Format
import com.sushant.omr.ui.components.CardSurface
import com.sushant.omr.ui.components.MainButton
import com.sushant.omr.ui.components.SegmentRow
import com.sushant.omr.ui.components.rememberHaptics
import com.sushant.omr.ui.theme.Dimens
import com.sushant.omr.ui.theme.GroupShapes
import com.sushant.omr.ui.theme.LocalSpacing

private val QUICK_QUESTIONS = listOf(50, 100, 120, 150)
private val QUICK_MINUTES = listOf(60, 90, 120, 150)
private const val MAX_DIGITS = 3

/** Which small sheet is open over the form. */
enum class Edit { QUESTIONS, MINUTES, SET, OPTIONS }

class FormActions(val onQuestions: (Int) -> Unit, val onMinutes: (Int) -> Unit, val onSet: (String) -> Unit, val onOptions: (Int) -> Unit)

/** A label and value that opens its editor. */
@Composable
fun ValueTile(label: String, value: String, @DrawableRes icon: Int, tag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    CardSurface(modifier) {
        Row(
            Modifier.clickable(onClickLabel = stringResource(R.string.cd_edit), onClick = onClick).padding(horizontal = sp.l, vertical = sp.m).testTag(tag),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.headlineSmall)
            }
            Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Dimens.iconSmall))
        }
    }
}

/** A card you type in directly (test name, subject). */
@Composable
fun TextCard(label: String, hint: String, state: TextFieldState, tag: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val style = MaterialTheme.typography.titleMedium
    BasicTextField(
        state = state,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label }.testTag(tag),
        inputTransformation = InputTransformation.maxLength(Draft.MAX_TEXT),
        textStyle = style.copy(color = cs.onSurface),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = source,
        cursorBrush = SolidColor(cs.primary),
        decorator = { field ->
            Surface(
                color = cs.surfaceContainer, shape = MaterialTheme.shapes.large,
                border = if (focused) BorderStroke(Dimens.focusBorder, cs.primary) else null,
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.m)) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = if (focused) cs.primary else cs.onSurfaceVariant)
                    Spacer(Modifier.height(sp.xs))
                    Box {
                        if (state.text.isEmpty()) Text(hint, style = style, color = cs.onSurfaceVariant)
                        field()
                    }
                }
            }
        },
    )
}

@Composable
fun NewTestForm(draft: Draft, name: TextFieldState, subject: TextFieldState, nameHint: String, onEdit: (Edit) -> Unit, onStart: () -> Unit) {
    val sp = LocalSpacing.current
    Column(verticalArrangement = Arrangement.spacedBy(sp.s)) {
        TextCard(stringResource(R.string.test_name), nameHint, name, "field_name")
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            ValueTile(stringResource(R.string.questions), draft.questions.toString(), R.drawable.ic_edit, "tile_questions", Modifier.weight(1f).fillMaxHeight()) { onEdit(Edit.QUESTIONS) }
            ValueTile(stringResource(R.string.minutes), draft.minutes.toString(), R.drawable.ic_edit, "tile_minutes", Modifier.weight(1f).fillMaxHeight()) { onEdit(Edit.MINUTES) }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
            ValueTile(
                stringResource(R.string.paper_set), draft.paperSet.ifEmpty { stringResource(R.string.set_none) }, R.drawable.ic_expand_more, "tile_set",
                Modifier.weight(1f).fillMaxHeight(),
            ) { onEdit(Edit.SET) }
            ValueTile(stringResource(R.string.options), Format.range(draft.options), R.drawable.ic_expand_more, "tile_options", Modifier.weight(1f).fillMaxHeight()) { onEdit(Edit.OPTIONS) }
        }
        TextCard(stringResource(R.string.subject), stringResource(R.string.subject_hint), subject, "field_subject")
        Spacer(Modifier.height(sp.xs))
        MainButton(stringResource(R.string.start_test), "start_test", icon = R.drawable.ic_play_arrow_filled, big = true, onClick = onStart)
    }
}

/** The editor for the tile that was tapped. */
@Composable
fun EditSheet(edit: Edit, draft: Draft, actions: FormActions, onClose: () -> Unit) {
    when (edit) {
        Edit.QUESTIONS -> NumberSheet(stringResource(R.string.questions), draft.questions, Draft.QUESTIONS, QUICK_QUESTIONS, actions.onQuestions, onClose)

        Edit.MINUTES -> NumberSheet(stringResource(R.string.minutes), draft.minutes, Draft.MINUTES, QUICK_MINUTES, actions.onMinutes, onClose)

        Edit.SET -> ChoiceSheet(
            stringResource(R.string.paper_set_title), Draft.SETS.map { stringResource(R.string.set_letter, it) } + stringResource(R.string.set_none),
            Draft.SETS.indexOf(draft.paperSet).let { if (it < 0) Draft.SETS.size else it }, "set", onClose,
        ) { actions.onSet(Draft.SETS.getOrElse(it) { "" }) }

        Edit.OPTIONS -> ChoiceSheet(
            stringResource(R.string.options), Draft.OPTIONS.map { Format.range(it) }, Draft.OPTIONS.indexOf(draft.options), "options", onClose,
        ) { actions.onOptions(Draft.OPTIONS[it]) }
    }
}

@Composable
fun BottomSheet(title: String, tag: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    val sp = LocalSpacing.current
    ModalBottomSheet(
        onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurface, modifier = Modifier.testTag(tag),
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = sp.l, end = sp.l, bottom = sp.l), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = Dimens.formMaxWidth).fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = sp.m).semantics { heading() })
                content()
            }
        }
    }
}

/** A number typed with the phone's number keyboard; a wrong number is explained only after Done. */
@Composable
fun NumberField(state: TextFieldState, range: IntRange, error: Boolean, tag: String, action: ImeAction, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    OutlinedTextField(
        state = state,
        modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag(tag),
        label = { Text(stringResource(R.string.number_range, range.first, range.last)) },
        textStyle = MaterialTheme.typography.headlineMedium,
        isError = error,
        supportingText = if (error) {
            { Text(stringResource(R.string.number_error, range.first, range.last)) }
        } else {
            null
        },
        inputTransformation = InputTransformation.maxLength(MAX_DIGITS),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = action),
        onKeyboardAction = { onDone() },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            errorContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

@Composable
private fun NumberSheet(title: String, value: Int, range: IntRange, quick: List<Int>, onSave: (Int) -> Unit, onClose: () -> Unit) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val state = rememberTextFieldState(value.toString(), TextRange(0, value.toString().length))
    var error by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.text) { if (error && state.text.toString().toIntOrNull() in range) error = false }
    val done = {
        val n = state.text.toString().toIntOrNull()
        if (n != null && n in range) {
            onSave(n)
            onClose()
        } else {
            haptics.reject()
            error = true
        }
    }
    BottomSheet(title, "number_sheet", onClose) {
        NumberField(state, range, error, "number_field", ImeAction.Done, done)
        Spacer(Modifier.height(sp.m))
        SegmentRow(quick.map { it.toString() }, quick.indexOf(state.text.toString().toIntOrNull()), "quick", container = MaterialTheme.colorScheme.surfaceContainer) { state.setTextAndPlaceCursorAtEnd(quick[it].toString()) }
        Spacer(Modifier.height(sp.l))
        MainButton(stringResource(R.string.done), "number_done", onClick = done)
    }
}

@Composable
private fun ChoiceSheet(title: String, labels: List<String>, selected: Int, tag: String, onClose: () -> Unit, onPick: (Int) -> Unit) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    BottomSheet(title, "${tag}_sheet", onClose) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Surface(
                selected = on,
                onClick = {
                    haptics.tick()
                    onPick(i)
                    onClose()
                },
                color = if (on) cs.primary else cs.surfaceContainer, contentColor = if (on) cs.onPrimary else cs.onSurface,
                shape = GroupShapes.at(i, labels.size), modifier = Modifier.fillMaxWidth().padding(bottom = sp.xxs).testTag("${tag}_$i"),
            ) {
                Row(Modifier.heightIn(min = Dimens.button).padding(horizontal = sp.l, vertical = sp.m), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
