@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.sushant.cueone.R
import com.sushant.cueone.ui.theme.AppShape
import com.sushant.cueone.ui.theme.Dimens
import com.sushant.cueone.ui.theme.GroupShapes
import com.sushant.cueone.ui.theme.LocalSpacing

/** One haptics map for the whole app (android-ui-designer §18). No VIBRATE permission needed. */
class Haptics(private val view: View) {
    fun tick() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    fun confirm() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    fun reject() = view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/** Every inner screen's frame: top bar with Back, optional second line, content. */
@Composable
fun ScreenScaffold(title: String, subtitle: String = "", onBack: () -> Unit, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                        if (subtitle.isNotEmpty()) {
                            Text(
                                subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = { PlainIcon(R.drawable.ic_arrow_back, stringResource(R.string.cd_back), "back", onClick = onBack) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background),
            )
        },
        content = content,
    )
}

/** Icon-only button: a true circle that squares slightly while pressed. */
@Composable
fun PlainIcon(
    @DrawableRes icon: Int, label: String, tag: String, modifier: Modifier = Modifier,
    container: Color = Color.Transparent, content: Color = MaterialTheme.colorScheme.onSurface, enabled: Boolean = true, onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick, enabled = enabled, shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.iconButtonColors(containerColor = container, contentColor = content),
        modifier = modifier.size(Dimens.touchTarget).testTag(tag),
    ) { Icon(painterResource(icon), label) }
}

/** The one filled action of a screen. */
@Composable
fun MainButton(
    text: String, tag: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(), onClick: () -> Unit,
) {
    Button(
        onClick = onClick, enabled = enabled, colors = colors,
        shapes = ButtonDefaults.shapes(shape = CircleShape, pressedShape = AppShape.pressed),
        contentPadding = PaddingValues(horizontal = LocalSpacing.current.xl, vertical = LocalSpacing.current.s),
        modifier = modifier.heightIn(min = Dimens.button).testTag(tag),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null)
            Spacer(Modifier.width(LocalSpacing.current.s))
        }
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

/** Quiet text action under or beside a main button. */
@Composable
fun QuietButton(text: String, tag: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    TextButton(
        onClick = onClick, shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.textButtonColors(contentColor = color),
        modifier = modifier.heightIn(min = Dimens.touchTarget).testTag(tag),
    ) { Text(text, style = MaterialTheme.typography.labelMedium) }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = sp.xl, bottom = sp.s).semantics { heading() },
    )
}

/** One piece of a grouped list: big outer corners, small inner ones. */
@Composable
fun GroupItem(index: Int, count: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface, shape = GroupShapes.at(index, count),
        modifier = modifier.fillMaxWidth().padding(bottom = LocalSpacing.current.xxs), content = content,
    )
}

/** A settings row: icon, title, current value, and where it leads. */
@Composable
fun GroupRow(
    index: Int, count: Int, title: String, tag: String, modifier: Modifier = Modifier, subtitle: String = "", @DrawableRes icon: Int? = null,
    onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {},
) {
    val sp = LocalSpacing.current
    GroupItem(index, count, modifier) {
        Row(
            Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = Dimens.listRow)
                .padding(horizontal = sp.l, vertical = sp.s).testTag(tag),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.l),
        ) {
            if (icon != null) Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
            trailing()
        }
    }
}

@Composable
fun Chevron() = Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)

/** A big single choice (guide, theme). The tick sits outside the label, so nothing shifts when it is chosen. */
@Composable
fun ChoiceCard(@DrawableRes icon: Int, text: String, on: Boolean, tag: String, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    Surface(
        selected = on, onClick = onClick, shape = AppShape.option,
        color = if (on) cs.primaryContainer else cs.surfaceContainer, contentColor = if (on) cs.onPrimaryContainer else cs.onSurface,
        modifier = Modifier.fillMaxWidth().padding(bottom = sp.s).semantics { role = Role.RadioButton }.testTag(tag),
    ) {
        Row(Modifier.heightIn(min = Dimens.option).padding(horizontal = sp.l + sp.xs, vertical = sp.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(sp.l)) {
            Icon(painterResource(icon), null)
            Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Box(Modifier.size(Dimens.icon)) { if (on) Icon(painterResource(R.drawable.ic_check), null) }
        }
    }
}

/** Theme choice plus the Pure black switch. Used by Settings and the setup guide. */
@Composable
fun ThemeChoice(theme: Int, pureBlack: Boolean, onTheme: (Int) -> Unit, onBlack: (Boolean) -> Unit) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    Column(Modifier.selectableGroup()) {
        ChoiceCard(R.drawable.ic_contrast, stringResource(R.string.theme_system), theme == 0, "theme_0") {
            haptics.tick()
            onTheme(0)
        }
        ChoiceCard(R.drawable.ic_light_mode, stringResource(R.string.theme_light), theme == 1, "theme_1") {
            haptics.tick()
            onTheme(1)
        }
        ChoiceCard(R.drawable.ic_dark_mode, stringResource(R.string.theme_dark), theme == 2, "theme_2") {
            haptics.tick()
            onTheme(2)
        }
    }
    if (theme != 1) {
        Row(
            Modifier.fillMaxWidth().toggleable(pureBlack, role = Role.Switch) {
                haptics.tick()
                onBlack(it)
            }.heightIn(min = Dimens.listRow)
                .padding(horizontal = sp.l + sp.xs, vertical = sp.s).testTag("pure_black"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.pure_black), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.pure_black_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(sp.m))
            Switch(checked = pureBlack, onCheckedChange = null)
        }
    }
}

/**
 * Connected button group. Equal widths and no checkmark: selecting changes colour only, so every label keeps the same
 * space on both sides (selected-state symmetry rule).
 */
@Composable
fun SegmentRow(options: List<String>, selected: Int, tagPrefix: String, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surfaceContainerHighest, onSelect: (Int) -> Unit) {
    val haptics = rememberHaptics()
    val cs = MaterialTheme.colorScheme
    val colors = ToggleButtonColors(
        containerColor = container, contentColor = cs.onSurface,
        disabledContainerColor = container, disabledContentColor = cs.onSurfaceVariant,
        checkedContainerColor = cs.primary, checkedContentColor = cs.onPrimary,
    )
    Row(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, label ->
            ToggleButton(
                checked = i == selected,
                onCheckedChange = {
                    haptics.tick()
                    onSelect(i)
                },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = colors,
                contentPadding = PaddingValues(horizontal = LocalSpacing.current.s),
                modifier = Modifier.weight(1f).heightIn(min = Dimens.touchTarget).semantics { role = Role.RadioButton }.testTag("${tagPrefix}_$i"),
            ) { FitText(label, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

/** Slider whose value lives outside: [onMove] while the finger moves, [onDone] when it lifts. */
@Composable
fun ValueSlider(
    value: Float, range: ClosedFloatingPointRange<Float>, modifier: Modifier = Modifier,
    track: @Composable (SliderState) -> Unit = { SliderDefaults.Track(it) }, onDone: () -> Unit, onMove: (Float) -> Unit,
) {
    val state = rememberSliderState(value, trackRange = range)
    LaunchedEffect(value) { if (!state.isDragging && state.value != value) state.value = value }
    Slider(state = state, onValueChange = {
        state.value = it
        onMove(it)
    }, onValueChangeFinished = onDone, modifier = modifier, track = track)
}
