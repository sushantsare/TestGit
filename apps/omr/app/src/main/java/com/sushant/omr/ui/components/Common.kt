@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.omr.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.sushant.omr.R
import com.sushant.omr.ui.theme.Dimens
import com.sushant.omr.ui.theme.GroupShapes
import com.sushant.omr.ui.theme.LocalSpacing
import com.sushant.omr.ui.theme.SheetShapes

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
    text: String, tag: String, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, big: Boolean = false, enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(), onClick: () -> Unit,
) {
    Button(
        onClick = onClick, enabled = enabled, colors = colors,
        shapes = ButtonDefaults.shapes(shape = CircleShape, pressedShape = SheetShapes.pressed),
        contentPadding = PaddingValues(horizontal = LocalSpacing.current.xl, vertical = LocalSpacing.current.s),
        modifier = modifier.fillMaxWidth().heightIn(min = if (big) Dimens.buttonBig else Dimens.button).testTag(tag),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null)
            Spacer(Modifier.width(LocalSpacing.current.s))
        }
        Text(text, style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge)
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

/** One row of a grouped list. */
@Composable
fun GroupRow(
    index: Int, count: Int, title: String, modifier: Modifier = Modifier, subtitle: String = "", tag: String,
    onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {},
) {
    val sp = LocalSpacing.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface, shape = GroupShapes.at(index, count),
        modifier = modifier.fillMaxWidth().padding(bottom = sp.xxs),
    ) {
        Row(Modifier.heightIn(min = Dimens.listRow), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f).heightIn(min = Dimens.listRow).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                    .padding(start = sp.l, end = sp.s, top = sp.m, bottom = sp.m).testTag(tag),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            trailing()
        }
    }
}

/** Theme choice plus the Pure black switch (only in dark mode). Used by Settings and the setup guide. */
@Composable
fun LookCard(theme: Int, dark: Boolean, pureBlack: Boolean, tag: String, onTheme: (Int) -> Unit, onBlack: (Boolean) -> Unit) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val count = if (dark) 2 else 1
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = GroupShapes.at(0, count), modifier = Modifier.fillMaxWidth().padding(bottom = sp.xxs)) {
        Column(Modifier.padding(sp.l)) {
            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = sp.m))
            SegmentRow(
                listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                theme, "${tag}theme", onSelect = onTheme,
            )
        }
    }
    if (dark) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = GroupShapes.at(1, count), modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = Dimens.listRow)
                    .toggleable(pureBlack, role = Role.Switch) {
                        haptics.tick()
                        onBlack(it)
                    }
                    .padding(horizontal = sp.l, vertical = sp.m).testTag("${tag}black"),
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
}

/**
 * Connected button group. Equal widths and no checkmark: selecting changes colour only, so every label keeps the same
 * space on both sides (selected-state symmetry rule).
 */
@Composable
fun SegmentRow(options: List<String>, selected: Int, tagPrefix: String, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surfaceContainerHigh, onSelect: (Int) -> Unit) {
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

/** Card surface used by the setup tiles. */
@Composable
fun CardSurface(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.large, content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface, shape = shape, modifier = modifier, content = content)
}
