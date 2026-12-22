@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.chatone.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asComposePath
import androidx.graphics.shapes.toPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.sushant.chatone.R
import com.sushant.chatone.ui.theme.AppMotion
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalAppColors
import com.sushant.chatone.ui.theme.LocalSpacing

/** One haptics map for the whole app (android-ui-designer §18). No VIBRATE permission needed. */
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

/** Top-bar Back button (same everywhere, tag "back"). */
@Composable
fun BackButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag("back")) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back))
    }
}

/** Every screen's frame: top bar (with Back when [onBack] is given), optional FAB, content. */
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    fab: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back))
                        }
                    }
                },
                actions = { actions() },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = fab,
        content = content,
    )
}

/** House card: surface colour from the theme, 1 dp border (#262626 in pure black via LocalAppColors). */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalAppColors.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = c.card),
        border = BorderStroke(Dimens.border, c.cardBorder),
    ) { Column(Modifier.padding(vertical = LocalSpacing.current.xs), content = content) }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = sp.xs, top = sp.l, bottom = sp.s).semantics { heading() },
    )
}

/** Settings row with a switch: the whole row toggles (tap target ≥ 48 dp), state announced by the Switch role. */
@Composable
fun SwitchRow(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, tag: String, onChange: (Boolean) -> Unit) {
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget)
            .clickable(enabled = enabled, role = Role.Switch) { haptics.tick(); onChange(!checked) }
            .padding(horizontal = sp.l, vertical = sp.m).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(sp.l))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun NavRow(icon: ImageVector, title: String, subtitle: String? = null, tag: String, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable(onClick = onClick)
            .padding(horizontal = sp.l, vertical = sp.m).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(sp.l))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Segmented choice with equal segments and NO checkmark (icon = {}): the filled container shows the choice, so
 * the label keeps equal left/right space in both states (selected-state symmetry rule). Labels use FitText.
 */
@Composable
fun SegmentRow(options: List<String>, selected: Int, tagPrefix: String, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val haptics = rememberHaptics()
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, label ->
            SegmentedButton(
                selected = i == selected,
                onClick = { if (i != selected) { haptics.tick(); onSelect(i) } },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                icon = {},
                label = { FitText(label) },
                modifier = Modifier.testTag("${tagPrefix}_$i"),
            )
        }
    }
}

/** Shapes of the setup guide's next button, fewest to most sides (every one has 5+), a circle on the last page. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
private val guideShapes = listOf(
    androidx.compose.material3.MaterialShapes.Pentagon,
    androidx.compose.material3.MaterialShapes.Cookie6Sided,
    androidx.compose.material3.MaterialShapes.Cookie9Sided,
    androidx.compose.material3.MaterialShapes.Cookie12Sided,
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
private val guideCircle = androidx.compose.material3.MaterialShapes.Circle

/** One Material 3 Expressive shape that morphs into the next one on every step, with a full turn per step. */
private class MorphShape(private val morph: androidx.graphics.shapes.Morph, private val progress: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline {
        val p = morph.toPath(progress, android.graphics.Path())
        // fit the shape's own bounds to the box, whatever coordinate space the polygons use
        val b = android.graphics.RectF().also { p.computeBounds(it, true) }
        if (b.width() > 0f && b.height() > 0f) {
            val m = android.graphics.Matrix()
            m.setRectToRect(b, android.graphics.RectF(0f, 0f, size.width, size.height), android.graphics.Matrix.ScaleToFit.FILL)
            p.transform(m)
        }
        return androidx.compose.ui.graphics.Outline.Generic(p.asComposePath())
    }
}

/** Setup guide's next button: label + a shape that morphs (pentagon → … → circle on the last step). */
@Composable
fun MorphButton(step: Int, last: Boolean, label: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val sp = LocalSpacing.current
    val target = if (last) guideCircle else guideShapes[(step - 1).coerceIn(0, guideShapes.lastIndex)]
    var from by remember { androidx.compose.runtime.mutableStateOf(target) }
    var to by remember { androidx.compose.runtime.mutableStateOf(target) }
    val progress = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(target) {
        if (target === to) return@LaunchedEffect
        from = to; to = target
        progress.snapTo(0f)
        progress.animateTo(1f, AppMotion.morph())
    }
    val morph = remember(from, to) { androidx.graphics.shapes.Morph(from, to) }
    val turn by animateFloatAsState(step * 360f, AppMotion.turn(), label = "turn")
    val round = Dimens.morphButtonHeight / 2
    Row(
        Modifier.heightIn(min = Dimens.morphButtonHeight).clip(RoundedCornerShape(round)).background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick).padding(start = sp.l + sp.xs, end = sp.xs + sp.xxs).testTag("setup_next"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(label, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        Spacer(Modifier.width(sp.m))
        Box(Modifier.size(Dimens.morphButton), contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().rotate(turn).clip(MorphShape(morph, progress.value)).background(c.accent))
            Icon(if (last) Icons.Outlined.Check else Icons.AutoMirrored.Outlined.ArrowForward, null, tint = c.onAccent)
        }
    }
}

/** Round icon on a tinted circle (feature rows, onboarding). */
@Composable
fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier.size(Dimens.avatar).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(Dimens.iconSmall)) }
}

@Composable
fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxSize().padding(horizontal = LocalSpacing.current.screen), content = content)
}
