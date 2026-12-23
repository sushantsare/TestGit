@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.omr.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import com.sushant.omr.R
import com.sushant.omr.data.Format
import com.sushant.omr.data.Sheet
import com.sushant.omr.ui.theme.CapFontScale
import com.sushant.omr.ui.theme.Dimens
import com.sushant.omr.ui.theme.LocalAppColors
import com.sushant.omr.ui.theme.LocalSpacing
import com.sushant.omr.ui.theme.SheetShapes
import com.sushant.omr.ui.theme.SheetType

const val BUBBLE_FONT_CAP = 1.3f
const val KEY_FONT_CAP = 1.6f

/** Width of one bubble's touch area when [options] bubbles, the number and the flag share [width]. */
@Composable
fun bubbleCell(width: Dp, options: Int): Dp {
    val sp = LocalSpacing.current
    val room = width - Dimens.rowNumber - Dimens.touchTarget - sp.xs * 2 - sp.m
    return min(Dimens.bubbleCell, room / options).coerceAtLeast(Dimens.bubbleCellMin)
}

/** An empty ring that swells into a filled rounded square. Drawn in one pass, so 60 of them on screen stay cheap. */
@Composable
fun Bubble(letter: String, on: Boolean, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val p by animateFloatAsState(if (on) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "bubble")
    val ring = cs.outline
    val fill = cs.primary
    Box(
        modifier.size(Dimens.bubbleOn).drawBehind {
            val s = lerp(Dimens.bubble.toPx(), Dimens.bubbleOn.toPx(), p)
            val r = lerp(s / 2, Dimens.bubbleCorner.toPx(), p.coerceIn(0f, 1f))
            val at = Offset((size.width - s) / 2, (size.height - s) / 2)
            val w = Dimens.border.toPx()
            if (p < 1f) {
                drawRoundRect(ring, at + Offset(w / 2, w / 2), Size(s - w, s - w), CornerRadius(r), style = Stroke(w))
            }
            if (p > 0f) drawRoundRect(fill, at, Size(s, s), CornerRadius(r), alpha = p.coerceIn(0f, 1f))
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, style = if (on) SheetType.bubbleFilled else SheetType.bubble, color = if (on) cs.onPrimary else cs.onSurfaceVariant)
    }
}

/** One question on the sheet: number, bubbles, review-later flag. */
@Composable
fun SheetRow(
    q: Int, options: Int, chosen: Int, marked: Boolean, current: Boolean, cell: Dp, modifier: Modifier = Modifier,
    onPick: (Int, Int) -> Unit, onMark: (Int) -> Unit,
) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    CapFontScale(BUBBLE_FONT_CAP) {
        Row(
            modifier.fillMaxWidth().height(Dimens.sheetRow).padding(horizontal = sp.xs).clip(SheetShapes.row)
                .background(if (current) cs.primaryContainer else Color.Transparent)
                .padding(start = sp.s).testTag("row_$q"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                q.toString(), style = MaterialTheme.typography.labelLarge, color = if (current) cs.onPrimaryContainer else cs.onSurfaceVariant,
                maxLines = 1, softWrap = false, modifier = Modifier.width(Dimens.rowNumber).clearAndSetSemantics { },
            )
            repeat(options) { k ->
                val label = stringResource(R.string.cd_option, q, Format.letter(k))
                Box(
                    Modifier.width(cell).height(Dimens.touchTarget).clip(SheetShapes.row)
                        .selectable(chosen == k, role = Role.RadioButton) { onPick(q, k) }
                        .semantics { contentDescription = label }.testTag("b_${q}_$k"),
                    contentAlignment = Alignment.Center,
                ) { Bubble(Format.letter(k), chosen == k, Modifier.clearAndSetSemantics { }) }
            }
            Spacer(Modifier.weight(1f))
            FlagButton(q, marked, onDark = current) { onMark(q) }
        }
    }
}

@Composable
fun FlagButton(q: Int, marked: Boolean, onDark: Boolean = false, container: Color = Color.Transparent, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tint = when {
        marked -> cs.tertiary
        onDark -> cs.onPrimaryContainer
        else -> cs.outline
    }
    val label = stringResource(R.string.cd_mark, q)
    IconToggleButton(
        checked = marked, onCheckedChange = { onClick() },
        colors = IconButtonDefaults.iconToggleButtonColors(
            containerColor = container, contentColor = tint, checkedContainerColor = container, checkedContentColor = tint,
        ),
        modifier = Modifier.size(Dimens.touchTarget).testTag("flag_$q"),
    ) {
        Icon(
            painterResource(if (marked) R.drawable.ic_flag_filled else R.drawable.ic_flag), label,
        )
    }
}

/** A locked row: read out as one sentence, nothing to tap. */
@Composable
fun LockedRow(q: Int, sheet: Sheet, cell: Dp) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val chosen = sheet.answers[q]
    val marked = q in sheet.marks
    val text = (if (chosen == null) stringResource(R.string.cd_row_blank, q) else stringResource(R.string.cd_row_answer, q, Format.letter(chosen))) +
        if (marked) stringResource(R.string.cd_row_marked) else ""
    CapFontScale(BUBBLE_FONT_CAP) {
        Row(
            Modifier.fillMaxWidth().height(Dimens.sheetRow).padding(horizontal = sp.xs).padding(start = sp.s)
                .testTag("locked_$q").clearAndSetSemantics { contentDescription = text },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                q.toString(), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant, maxLines = 1, softWrap = false,
                modifier = Modifier.width(Dimens.rowNumber),
            )
            repeat(sheet.test.options) { k ->
                Box(Modifier.width(cell), contentAlignment = Alignment.Center) { Bubble(Format.letter(k), chosen == k) }
            }
            Spacer(Modifier.weight(1f))
            if (marked) {
                Box(Modifier.size(Dimens.touchTarget), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_flag_filled), null, tint = cs.tertiary)
                }
            }
        }
    }
}

/** The A–E keys, the standout of the answer sheet. */
@Composable
fun LetterKey(k: Int, height: Dp, modifier: Modifier = Modifier, container: Color = LocalAppColors.current.key, onClick: () -> Unit) {
    val label = stringResource(R.string.cd_key, Format.letter(k))
    CapFontScale(KEY_FONT_CAP) {
        Button(
            onClick = onClick,
            shapes = ButtonDefaults.shapes(shape = SheetShapes.key, pressedShape = SheetShapes.keyPressed),
            colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = MaterialTheme.colorScheme.onSurface),
            contentPadding = PaddingValues(),
            modifier = modifier.height(height).semantics { contentDescription = label }.testTag("key_$k"),
        ) { Text(Format.letter(k), style = SheetType.key, modifier = Modifier.clearAndSetSemantics { }) }
    }
}

@Composable
fun KeyRow(options: Int, modifier: Modifier = Modifier, container: Color = LocalAppColors.current.key, onKey: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.s - LocalSpacing.current.xxs)) {
        repeat(options) { k -> LetterKey(k, Dimens.key, Modifier.weight(1f), container) { onKey(k) } }
    }
}

@Composable
fun KeyColumn(options: Int, modifier: Modifier = Modifier, onKey: (Int) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
        repeat(options) { k -> LetterKey(k, Dimens.keyWide, Modifier.fillMaxWidth()) { onKey(k) } }
    }
}
