@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.cueone.R
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.LocalNav
import com.sushant.cueone.ui.components.GroupItem
import com.sushant.cueone.ui.components.LookPreview
import com.sushant.cueone.ui.components.PlainIcon
import com.sushant.cueone.ui.components.ScreenScaffold
import com.sushant.cueone.ui.components.SectionLabel
import com.sushant.cueone.ui.components.SegmentRow
import com.sushant.cueone.ui.components.ValueSlider
import com.sushant.cueone.ui.components.rememberHaptics
import com.sushant.cueone.ui.go
import com.sushant.cueone.ui.theme.AppShape
import com.sushant.cueone.ui.theme.BackSwatches
import com.sushant.cueone.ui.theme.CapFontScale
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.HueStops
import com.sushant.cueone.ui.theme.LocalSpacing
import com.sushant.cueone.ui.theme.ScriptPairs
import com.sushant.cueone.ui.theme.TextSwatches
import com.sushant.cueone.ui.theme.lightStops
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

@Composable
fun ScriptLookScreen(vm: AppVm) {
    val nav = LocalNav.current
    val s by vm.settings.collectAsStateWithLifecycle()
    ScriptLookContent(s.look, onBack = { nav.popBackStack() }, onColours = { nav.go("colours") }) { l -> vm.setLook { l } }
}

@Composable
fun ScriptLookContent(look: ScriptLook, onBack: () -> Unit, onColours: () -> Unit, onChange: (ScriptLook) -> Unit) {
    val sp = LocalSpacing.current
    // the sliders move this copy, so the preview follows the finger; the choice is saved when the finger lifts
    var l by remember(look) { mutableStateOf(look) }
    ScreenScaffold(stringResource(R.string.look_short), onBack = onBack) { pad ->
        Column(Modifier.padding(pad)) {
            LookPreview(l, stringResource(R.string.sample), Modifier.fillMaxWidth().padding(horizontal = sp.screen).height(Dimens.look).testTag("look_preview"))
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = sp.screen).testTag("look_screen")) {
                SectionLabel(stringResource(R.string.colours))
                GroupItem(0, 1) { PairRow(l, Modifier.padding(sp.l), onColours) { onChange(l.copy(back = it.first.toArgb(), text = it.second.toArgb())) } }
                SectionLabel(stringResource(R.string.scrolling))
                GroupItem(0, if (l.auto) 2 else 1) {
                    Box(Modifier.padding(sp.m)) { SegmentRow(listOf(stringResource(R.string.auto), stringResource(R.string.manual)), if (l.auto) 0 else 1, "scroll") { onChange(l.copy(auto = it == 0)) } }
                }
                if (l.auto) {
                    GroupItem(1, 2) {
                        SlideRow(R.drawable.ic_speed, stringResource(R.string.speed), stringResource(R.string.wpm, l.wpm), l.wpm.toFloat(), ScriptLook.WPM.first.toFloat()..ScriptLook.WPM.last.toFloat(), "speed", { onChange(l) }) { l = l.copy(wpm = (it / STEP).roundToInt() * STEP) }
                    }
                }
                SectionLabel(stringResource(R.string.text))
                GroupItem(0, TEXT_ROWS) { SlideRow(R.drawable.ic_format_size, stringResource(R.string.text_size), l.size.toString(), l.size.toFloat(), ScriptLook.SIZE.first.toFloat()..ScriptLook.SIZE.last.toFloat(), "size", { onChange(l) }) { l = l.copy(size = it.roundToInt()) } }
                GroupItem(1, TEXT_ROWS) { SlideRow(R.drawable.ic_arrow_range, stringResource(R.string.text_width), stringResource(R.string.percent, l.widthPercent), l.widthPercent.toFloat(), ScriptLook.WIDTH.first.toFloat()..ScriptLook.WIDTH.last.toFloat(), "width", { onChange(l) }) { l = l.copy(widthPercent = it.roundToInt()) } }
                GroupItem(2, TEXT_ROWS) { SlideRow(R.drawable.ic_format_line_spacing, stringResource(R.string.line_spacing), l.spacing.toString(), l.spacing, ScriptLook.SPACING_MIN..ScriptLook.SPACING_MAX, "spacing", { onChange(l) }) { l = l.copy(spacing = (it * TEN).roundToInt() / TEN) } }
                Spacer(Modifier.height(sp.xl))
            }
        }
    }
}

private const val STEP = 5
private const val TEXT_ROWS = 3
private const val TEN = 10f

@Composable
private fun SlideRow(icon: Int, title: String, value: String, v: Float, range: ClosedFloatingPointRange<Float>, tag: String, onDone: () -> Unit, onMove: (Float) -> Unit) {
    val sp = LocalSpacing.current
    Column(Modifier.padding(horizontal = sp.l, vertical = sp.m)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.l), modifier = Modifier.clearAndSetSemantics { }) {
            Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            // side by side, or one under the other when big letters need the room
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        ValueSlider(v, range, Modifier.semantics {
            contentDescription = title
            stateDescription = value
        }.testTag("slider_$tag"), onDone = onDone, onMove = onMove)
    }
}

/** Ready colour pairs, then his own. The chosen one squares off and gets a ring; nothing else moves. */
@Composable
fun PairRow(look: ScriptLook, modifier: Modifier = Modifier, onOwn: (() -> Unit)? = null, onPick: (Pair<Color, Color>) -> Unit) {
    val haptics = rememberHaptics()
    val names = stringArrayResource(R.array.pair_names)
    FlowRow(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
        ScriptPairs.forEachIndexed { i, p ->
            val on = p.first.toArgb() == look.back && p.second.toArgb() == look.text
            Box(Modifier.size(Dimens.touchTarget).selectable(on, role = Role.RadioButton) {
                haptics.tick()
                onPick(p)
            }.semantics { contentDescription = names[i] }.testTag("pair_$i"), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(Dimens.pair).clip(if (on) AppShape.pairOn else CircleShape).background(p.first)
                        .border(if (on) Dimens.ring else Dimens.hairline, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, if (on) AppShape.pairOn else CircleShape),
                    contentAlignment = Alignment.Center,
                ) { CapFontScale(1f) { Text(stringResource(R.string.aa), style = MaterialTheme.typography.titleMedium, color = p.second, modifier = Modifier.clearAndSetSemantics { }) } }
            }
        }
        if (onOwn != null) PlainIcon(R.drawable.ic_palette, stringResource(R.string.own_colours), "own_colours", container = MaterialTheme.colorScheme.surfaceContainerHighest, onClick = onOwn)
    }
}

@Composable
fun ColoursScreen(vm: AppVm) {
    val nav = LocalNav.current
    val s by vm.settings.collectAsStateWithLifecycle()
    ColoursContent(s.look, { nav.popBackStack() }) { l -> vm.setLook { l } }
}

@Composable
fun ColoursContent(look: ScriptLook, onBack: () -> Unit, onChange: (ScriptLook) -> Unit) {
    val sp = LocalSpacing.current
    var l by remember(look) { mutableStateOf(look) }
    val easy = Logic.contrast(l.text, l.back) >= Logic.EASY_TO_READ
    ScreenScaffold(stringResource(R.string.own_colours), onBack = onBack) { pad ->
        Column(Modifier.padding(pad)) {
            LookPreview(l, stringResource(R.string.sample), Modifier.fillMaxWidth().padding(horizontal = sp.screen).height(Dimens.look))
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = sp.screen).testTag("colours_screen")) {
                SectionLabel(stringResource(R.string.text_colour))
                ColourGroup("text", TextSwatches, Color(l.text), { l = l.copy(text = it.toArgb()) }) { onChange(l) }
                SectionLabel(stringResource(R.string.back_colour))
                ColourGroup("back", BackSwatches, Color(l.back), { l = l.copy(back = it.toArgb()) }) { onChange(l) }
                Row(Modifier.padding(top = sp.m, bottom = sp.xl).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("easy"), horizontalArrangement = Arrangement.spacedBy(sp.s), verticalAlignment = Alignment.CenterVertically) {
                    val c = if (easy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                    Icon(painterResource(R.drawable.ic_contrast), null, tint = c, modifier = Modifier.size(Dimens.iconMedium))
                    Text(stringResource(if (easy) R.string.easy_to_read else R.string.hard_to_read), style = MaterialTheme.typography.bodyMedium, color = c)
                }
            }
        }
    }
}

/** Six ready colours, any hue, and how light it is. Hue and lightness are kept here so they survive black and white. */
@Composable
private fun ColourGroup(tag: String, swatches: List<Color>, now: Color, onMove: (Color) -> Unit, onDone: () -> Unit) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val names = stringArrayResource(if (tag == "text") R.array.text_colours else R.array.back_colours)
    val hsl = remember { FloatArray(3).also { ColorUtils.colorToHSL(now.toArgb(), it) } }
    var hue by rememberSaveable { mutableFloatStateOf(hsl[0]) }
    var light by rememberSaveable { mutableFloatStateOf(hsl[2]) }
    fun mix() = onMove(Color(ColorUtils.HSLToColor(floatArrayOf(hue, SATURATION, light))))
    GroupItem(0, 2) {
        FlowRow(Modifier.fillMaxWidth().padding(sp.m).selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            swatches.forEachIndexed { i, c ->
                val on = c.toArgb() == now.toArgb()
                Box(Modifier.size(Dimens.touchTarget).selectable(on, role = Role.RadioButton) {
                    haptics.tick()
                    val f = FloatArray(3)
                    ColorUtils.colorToHSL(c.toArgb(), f)
                    hue = f[0]
                    light = f[2]
                    onMove(c)
                    onDone()
                }.semantics { contentDescription = names[i] }.testTag("${tag}_$i"), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(Dimens.swatch).clip(CircleShape).background(c).border(if (on) Dimens.ring else Dimens.hairline, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape))
                }
            }
        }
    }
    GroupItem(1, 2) {
        Column(Modifier.padding(horizontal = sp.l, vertical = sp.m)) {
            BarSlider(stringResource(R.string.any_colour), hue / FULL, Brush.horizontalGradient(HueStops), "${tag}_hue", onDone) {
                hue = it * FULL
                if (light !in MID) light = HALF_LIGHT // black and white have no hue: show the colour he picks
                mix()
            }
            BarSlider(stringResource(R.string.light_or_dark), light, Brush.horizontalGradient(lightStops(Color(ColorUtils.HSLToColor(floatArrayOf(hue, SATURATION, HALF_LIGHT))))), "${tag}_light", onDone) {
                light = it
                mix()
            }
        }
    }
}

private const val FULL = 360f
private const val SATURATION = 0.75f
private const val HALF_LIGHT = 0.5f
private val MID = 0.03f..0.97f

@Composable
private fun BarSlider(label: String, v: Float, brush: Brush, tag: String, onDone: () -> Unit, onMove: (Float) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = LocalSpacing.current.xs).clearAndSetSemantics { })
    ValueSlider(v.coerceIn(0f, 1f), 0f..1f, Modifier.semantics { contentDescription = label }.testTag("slider_$tag"), track = {
        Box(Modifier.fillMaxWidth().height(Dimens.hueBar).clip(CircleShape).background(brush).border(Dimens.hairline, MaterialTheme.colorScheme.outlineVariant, CircleShape))
    }, onDone = onDone, onMove = onMove)
}
