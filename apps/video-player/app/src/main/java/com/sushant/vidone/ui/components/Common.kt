@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.vidone.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.sushant.vidone.R
import com.sushant.vidone.ui.theme.AppMotion
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.IconInk
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Sym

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

/** House card: a tonal container (surfaceContainer; #1A1A1A in pure black), no border (§43.5 #3). */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalVp.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = c.card),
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
        Icon(Sym.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The guide's shapes, fewest sides to most (every one has five or more), one per page; the last page is a circle. */
private val guideShapes = listOf(MaterialShapes.Pentagon, MaterialShapes.Cookie6Sided, MaterialShapes.Cookie7Sided, MaterialShapes.Cookie9Sided, MaterialShapes.Cookie12Sided)

/**
 * Setup guide's next button, bottom right (house rule, Dec 2026, Pixel Play style): one Material 3 Expressive shape
 * that morphs into the next shape on every page and turns a full circle per step; on the last page it becomes a
 * circle with a tick. The step's label ("Get started", "Allow file access", "Next") sits beside it.
 */
@Composable
fun MorphButton(step: Int, last: Boolean, label: String, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    val reduced = com.sushant.vidone.ui.theme.rememberReducedMotion()
    val target = if (last) MaterialShapes.Circle else guideShapes[(step - 1).coerceIn(0, guideShapes.lastIndex)]
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target !== to) {
            from = to; to = target
            if (reduced) progress.snapTo(1f) else { progress.snapTo(0f); progress.animateTo(1f, AppMotion.morph()) }
        }
    }
    val morph = remember(from, to) { androidx.graphics.shapes.Morph(from, to) }
    val turn by animateFloatAsState(if (reduced) 0f else step * 360f, AppMotion.turn(), label = "turn")
    val color = MaterialTheme.colorScheme.primary
    Row(
        Modifier.clip(CircleShape).clickable(onClick = onClick).semantics { contentDescription = label; role = Role.Button }.padding(start = sp.m).testTag("setup_next"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, maxLines = 1,
            modifier = Modifier.clearAndSetSemantics { })
        Spacer(Modifier.width(sp.m))
        Box(Modifier.size(Dimens.morphButtonHeight), contentAlignment = Alignment.Center) {
            Box(
                Modifier.matchParentSize().graphicsLayer { rotationZ = turn }.drawBehind {
                    val path = morph.toPath(progress.value)
                    path.transform(Matrix().apply { scale(size.width, size.height) })
                    drawPath(path, color)
                },
            )
            Icon(if (last) Sym.Check else Sym.ArrowForward, null, tint = MaterialTheme.colorScheme.onPrimary)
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

/** The app's symbol without a background: black on the light theme, white on dark and pure black (Sushant, Dec 2026). */
@Composable
fun AppSymbol(size: Dp, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Icon(Sym.VideoLibrary, null, tint = if (dark) IconInk.onDark else IconInk.onLight, modifier = modifier.size(size))
}
