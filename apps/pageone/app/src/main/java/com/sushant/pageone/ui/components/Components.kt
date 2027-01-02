@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.layout.layout
import com.sushant.pageone.ui.theme.Ic

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sushant.pageone.ui.theme.GroupShapes
import com.sushant.pageone.ui.theme.Sizes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Material 3 Expressive polygon family drawn as smooth polar shapes (cookie, clover, sunny, flower, burst, circle). */
enum class ExpressiveKind(val bumps: Int, val depth: Float, val abs: Boolean = false) {
    COOKIE(9, 0.10f), CLOVER(4, 0.18f), SUNNY(8, 0.08f), FLOWER(3, 0.16f, true), BURST(12, 0.12f), CIRCLE(0, 0f)
}

class ExpressiveShape(private val kind: ExpressiveKind, private val rotationDeg: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = minOf(size.width, size.height) / 2f
        val cx = size.width / 2f; val cy = size.height / 2f
        val p = Path()
        val steps = 200
        val rot = rotationDeg / 180f * PI.toFloat()
        for (i in 0..steps) {
            val th = i / steps.toFloat() * 2f * PI.toFloat()
            val wave = if (kind.abs) abs(cos(kind.bumps * th + rot)) * 2f - 1f else cos(kind.bumps * th + rot)
            val rr = if (kind.bumps == 0) r else r * (1f - kind.depth) * (1f + kind.depth * wave)
            val x = cx + rr * cos(th - PI.toFloat() / 2); val y = cy + rr * sin(th - PI.toFloat() / 2)
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        return Outline.Generic(p)
    }
}

private val rotation = listOf(ExpressiveKind.COOKIE, ExpressiveKind.CLOVER, ExpressiveKind.SUNNY, ExpressiveKind.FLOWER, ExpressiveKind.BURST, ExpressiveKind.CIRCLE)
fun kindFor(index: Int) = rotation[((index % rotation.size) + rotation.size) % rotation.size]

@Composable
fun ShapedIcon(
    icon: ImageVector, kind: ExpressiveKind, size: Dp = Sizes.folderShape,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    iconSize: Dp = size * 0.46f, modifier: Modifier = Modifier,
) {
    Box(modifier.size(size).clip(ExpressiveShape(kind)).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = content, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun LargeTitle(title: String, subtitle: String?, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLargeEmphasized, modifier = Modifier.semantics { heading() })
            if (!subtitle.isNullOrEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

@Composable
fun TonalIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.material3.FilledTonalIconButton(onClick = onClick, shapes = androidx.compose.material3.IconButtonDefaults.shapes(),
        modifier = modifier.size(48.dp)) { Icon(icon, description) }
}

/** G5.1 top app bar with a subtitle; takes the surfaceContainer tone when content scrolls under it. */
@Composable
fun SmallTopBar(
    title: String, subtitle: String? = null, onBack: (() -> Unit)?, modifier: Modifier = Modifier,
    container: Color = Color.Transparent, scroll: androidx.compose.material3.TopAppBarScrollBehavior? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
        containerColor = if (container == Color.Transparent) MaterialTheme.colorScheme.surface else container,
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer)
    val nav: @Composable () -> Unit = { if (onBack != null) IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onBack, modifier = Modifier.testTag("back")) { Icon(Ic.ArrowBack, "Back") } }
    val t: @Composable () -> Unit = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) }
    if (subtitle.isNullOrEmpty()) androidx.compose.material3.TopAppBar(title = t, modifier = modifier, navigationIcon = nav, actions = actions, colors = colors, scrollBehavior = scroll)
    else androidx.compose.material3.TopAppBar(title = t, subtitle = { Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) }, modifier = modifier,
        navigationIcon = nav, actions = actions, colors = colors, scrollBehavior = scroll)
}

/**
 * G5.1 large flexible top bar: a big title (and subtitle) that shrinks into a slim bar as the list scrolls,
 * taking the surfaceContainer tone once collapsed. Pass the same [scroll] to the list via Modifier.nestedScroll.
 */
@Composable
fun LargeBar(
    title: String, subtitle: String?, scroll: androidx.compose.material3.TopAppBarScrollBehavior,
    onBack: (() -> Unit)? = null, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {},
) {
    // Title on the same line as the buttons (no empty first row). As you scroll, the title shrinks into a slim
    // tinted bar and the subtitle fades; the bar follows the finger and settles at either end.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val expanded = if (subtitle.isNullOrEmpty()) Sizes.barExpanded else Sizes.barExpandedSub
    val limit = with(density) { (Sizes.barCollapsed - expanded).toPx() }
    androidx.compose.runtime.SideEffect { if (scroll.state.heightOffsetLimit != limit) scroll.state.heightOffsetLimit = limit }
    val f = scroll.state.collapsedFraction.coerceIn(0f, 1f)
    val height = expanded + with(density) { scroll.state.heightOffset.toDp() }
    val bg = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceContainer, f)
    val titleStyle = androidx.compose.ui.text.lerp(MaterialTheme.typography.headlineLargeEmphasized, MaterialTheme.typography.titleLargeEmphasized, f)
    val subAlpha = (1f - f * 2.5f).coerceIn(0f, 1f)
    Surface(color = bg, modifier = modifier.fillMaxWidth().testTag("top_bar")) {
        Row(Modifier.statusBarsPadding().fillMaxWidth().height(height).padding(start = if (onBack != null) 4.dp else 20.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onBack, modifier = Modifier.testTag("back")) { Icon(Ic.ArrowBack, "Back") }
            Column(Modifier.weight(1f).padding(start = if (onBack != null) 4.dp else 0.dp, end = 8.dp)) {
                // a long name (e.g. a folder) steps down in size before it is cut short
                Text(title, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() },
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                        minFontSize = MaterialTheme.typography.titleLarge.fontSize, maxFontSize = titleStyle.fontSize, stepSize = 1.sp))
                if (!subtitle.isNullOrEmpty() && subAlpha > 0f)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer { alpha = subAlpha }.height(Sizes.barSubtitle * subAlpha).clipToBounds())
            }
            actions()
        }
    }
}

/** One button in a [ActionGroup]. [anchored] is drawn in the button's box, e.g. its dropdown menu. */
class GroupAction(val icon: ImageVector, val label: String, val tag: String, val enabled: Boolean = true,
                  val anchored: (@Composable () -> Unit)? = null, val modifier: Modifier = Modifier, val onClick: () -> Unit)

/**
 * Connected button group (G2.3) for actions: buttons 2dp apart, full outer corners, 8dp inner corners.
 * Pressing a button tightens its inner corners and widens it while its neighbours give way, then it springs back.
 */
@Composable
fun ActionGroup(actions: List<GroupAction>, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
                elevation: Dp = 0.dp, size: Dp = 48.dp, joinStart: Boolean = false) {
    val sources = remember(actions.size) { List(actions.size) { androidx.compose.foundation.interaction.MutableInteractionSource() } }
    val pressed = sources.map { it.collectIsPressedAsState().value }
    val anyPressed = pressed.indexOfFirst { it }
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    Row(modifier.testTag("action_group"), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        actions.forEachIndexed { i, a ->
            val w by animateDpAsState(when { pressed[i] -> size + 8.dp; anyPressed >= 0 -> size - 4.dp; else -> size + 4.dp }, spatial, label = "w")
            val inner by animateDpAsState(if (pressed[i]) 4.dp else 8.dp, spatial, label = "c")
            val outer = size / 2
            val lead = if (i == 0 && !joinStart) outer else inner
            val shape = RoundedCornerShape(topStart = lead, bottomStart = lead,
                topEnd = if (i == actions.lastIndex) outer else inner, bottomEnd = if (i == actions.lastIndex) outer else inner)
            Box {
                Surface(onClick = a.onClick, enabled = a.enabled, shape = shape, color = container, shadowElevation = elevation,
                    interactionSource = sources[i], modifier = a.modifier.size(w, size).testTag(a.tag)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(a.icon, a.label, tint = LocalContentColor.current.copy(alpha = if (a.enabled) 1f else 0.38f))
                    }
                }
                a.anchored?.invoke()
            }
        }
    }
}

@Composable
fun SearchPill(hint: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(Sizes.searchPill).testTag("search_pill")) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Ic.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(14.dp))
            Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Connected button group (M3 Expressive): selected item fully rounded, neighbours 8dp inner corners. */
@Composable
fun ConnectedButtons(
    labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier,
    height: Dp = Sizes.connectedButtonH, trailingIcon: ImageVector? = null, onTrailing: (() -> Unit)? = null, tagPrefix: String = "seg",
    fill: Boolean = false,
) {
    val total = labels.size + if (trailingIcon != null) 1 else 0
    // G2.3 connected button group: real M3E toggle buttons. Selecting changes colour only, never size or padding,
    // so every label keeps equal space on both sides (selected-state symmetry rule).
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { i, l ->
            val shapes = when (i) {
                0 -> androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonShapes()
                total - 1 -> androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> androidx.compose.material3.ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            androidx.compose.material3.ToggleButton(
                checked = i == selected, onCheckedChange = { onSelect(i) }, shapes = shapes,
                colors = segColors(),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = (if (fill) Modifier.weight(1f) else Modifier).height(height).semantics { role = Role.RadioButton }.testTag("${tagPrefix}_$i"),
            ) { Text(l, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
        }
        if (trailingIcon != null && onTrailing != null) {
            androidx.compose.material3.ToggleButton(
                checked = false, onCheckedChange = { onTrailing() }, shapes = androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShapes(),
                colors = segColors(),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(width = height + 4.dp, height = height).testTag("${tagPrefix}_dir"),
            ) { Icon(trailingIcon, "Change order", Modifier.size(18.dp)) }
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.weight(1f).semantics { heading() })
        trailing?.invoke()
    }
}

/** One row of a grouped list: surfaceContainerLow, 24/6dp segmented corners, 3dp gaps between rows. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GroupedRow(
    index: Int, count: Int, onClick: (() -> Unit)?, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
    selected: Boolean = false, minHeight: Dp = Sizes.rowMin, container: Color? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val bg = container ?: if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    Row(
        modifier.fillMaxWidth().heightIn(min = minHeight).clip(GroupShapes.of(index, count)).background(bg)
            .then(if (onClick != null) Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick, role = Role.Button) else Modifier)
            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), content = content,
    )
}

@Composable
fun RowTexts(title: String, meta: String?, modifier: Modifier = Modifier, progress: Float? = null) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!meta.isNullOrEmpty()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (progress != null && progress > 0f) ProgressLine(progress, Modifier.padding(top = 6.dp))
    }
}

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, height: Dp = Sizes.progressBar) {
    // G3.2 wavy linear progress (flattens near 0 and 100% by itself)
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), label = "p")
    androidx.compose.material3.LinearWavyProgressIndicator(progress = { f }, modifier = modifier.fillMaxWidth())
}

@Composable
fun FolderRow(index: Int, count: Int, name: String, meta: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    GroupedRow(index, count, onClick, modifier.testTag("folder_row"), selected = selected) {
        ShapedIcon(folderIcon(name), kindFor(index))
        RowTexts(name, meta, Modifier.weight(1f))
        Icon(Ic.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun folderIcon(name: String): ImageVector {
    val n = name.lowercase()
    return when {
        "whatsapp" in n -> Ic.Chat
        "telegram" in n -> Ic.Send
        n.startsWith("download") -> Ic.Download
        "pyq" in n || "paper" in n || "exam" in n -> Ic.Quiz
        "book" in n || "lucent" in n -> Ic.MenuBook
        "admit" in n || "card" in n -> Ic.Badge
        "pageone" in n -> Ic.AutoAwesome
        else -> Ic.Folder
    }
}

/** Small first-page preview read from the thumbnail cache. */
@Composable
fun PdfThumb(file: File?, version: Int, modifier: Modifier = Modifier, width: Dp = Sizes.pdfThumbW, height: Dp = Sizes.pdfThumbH) {
    val bmp by produceState<android.graphics.Bitmap?>(null, file?.path, version) {
        value = if (file == null) null else withContext(Dispatchers.IO) { runCatching { if (file.exists()) BitmapFactory.decodeFile(file.path) else null }.getOrNull() }
    }
    Box(modifier.size(width, height).shadow(1.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).background(if (bmp != null) Color.White else MaterialTheme.colorScheme.surfaceContainerHighest)) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(5) { i -> Box(Modifier.fillMaxWidth(if (i % 2 == 1) 0.6f else 1f).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outlineVariant)) }
        }
    }
}

enum class EmptyType { FIRST_TIME, CLEARED, NO_RESULTS }

@Composable
fun EmptyState(
    type: EmptyType, title: String, body: String, modifier: Modifier = Modifier,
    icon: ImageVector? = null, kind: ExpressiveKind = ExpressiveKind.SUNNY,
    container: Color = MaterialTheme.colorScheme.primaryContainer, content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    actionLabel: String? = null, onAction: (() -> Unit)? = null, secondLabel: String? = null, onSecond: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (icon != null && type != EmptyType.NO_RESULTS) {
            val s = if (type == EmptyType.FIRST_TIME) Sizes.emptyIllustration else 96.dp
            ShapedIcon(icon, kind, s, container, content, iconSize = s * 0.4f)
            Spacer(Modifier.height(24.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 280.dp))
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (secondLabel != null && onSecond != null) FilledTonalButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onSecond) { Text(secondLabel) }
                Button(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onAction, modifier = Modifier.testTag("empty_action")) { Text(actionLabel) }
            }
        }
    }
}

// ---------- settings rows

@Composable
fun SettingSwitch(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit, index: Int, count: Int, tag: String) {
    GroupedRow(index, count, onClick = { onChange(!checked) }, minHeight = 56.dp, modifier = Modifier.testTag(tag)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, thumbContent = switchThumb(checked), modifier = Modifier.testTag("${tag}_switch"))
    }
}

/** M3 Expressive switch: a ✓ on the knob when on (2.0.2). */
fun switchThumb(on: Boolean): (@Composable () -> Unit)? =
    if (on) ({ Icon(Ic.Check, null, Modifier.size(SwitchDefaults.IconSize)) }) else null

/**
 * Dialog buttons (2.0.2): the first is the main action (tonal), the rest are text buttons. They sit side by side,
 * main one on the right, when they fit; otherwise they stack right-aligned, main one on top — never squeezed.
 */
@Composable
fun DialogActions(actions: List<Triple<String, String, () -> Unit>>, enabled: Boolean = true, busy: Boolean = false) {
    val items: List<@Composable () -> Unit> = actions.mapIndexed { i, (label, tag, onClick) ->
        @Composable {
            if (i == 0) FilledTonalButton(onClick, enabled = enabled && !busy, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag(tag)) {
                if (busy) { LoadingIndicator(Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
                Text(label, maxLines = 1, softWrap = false)
            }
            else TextButton(onClick, enabled = enabled && !busy, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag(tag)) { Text(label, maxLines = 1, softWrap = false) }
        }
    }
    androidx.compose.ui.layout.Layout(content = { items.forEach { it() } }, modifier = Modifier.fillMaxWidth()) { ms, c ->
        val gap = 8.dp.roundToPx()
        val ps = ms.map { it.measure(c.copy(minWidth = 0)) }
        val rowW = ps.sumOf { it.width } + gap * (ps.size - 1)
        if (rowW <= c.maxWidth) {
            val h = ps.maxOf { it.height }
            layout(c.maxWidth, h) { var x = c.maxWidth; ps.forEach { p -> x -= p.width; p.placeRelative(x, (h - p.height) / 2); x -= gap } }
        } else {
            val h = ps.sumOf { it.height } + gap * (ps.size - 1)
            layout(c.maxWidth, h) { var y = 0; ps.forEach { p -> p.placeRelative(c.maxWidth - p.width, y); y += p.height + gap } }
        }
    }
}

/** M3 Expressive slider with the value shown in a bubble above the thumb while dragging, and beside the track. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueSlider(value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, label: String, modifier: Modifier = Modifier, steps: Int = 0) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val pressed by source.collectIsPressedAsState()
        val dragged by source.collectIsDraggedAsState()
        val state = remember(range, steps) { androidx.compose.material3.SliderState(value = value, steps = steps, valueRange = range) }
        androidx.compose.runtime.SideEffect { if (state.value != value) state.value = value }
        Slider(state = state, onValueChange = onChange, modifier = Modifier.weight(1f), interactionSource = source,
            thumb = { _ ->
                // M3 Expressive: a value bubble rises above the thumb while it is held or dragged
                Box(contentAlignment = Alignment.Center) {
                    SliderDefaults.Thumb(interactionSource = source)
                    if (pressed || dragged) Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface,
                        modifier = Modifier.layout { m, c ->
                            val p = m.measure(c.copy(minWidth = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity, minHeight = 0))
                            layout(0, 0) { p.place(-p.width / 2, -p.height - 14.dp.roundToPx()) }
                        }.testTag("slider_bubble")) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), maxLines = 1)
                    }
                }
            })
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp).widthIn(min = 40.dp), maxLines = 1)
    }
}

@Composable
fun SettingNav(icon: ImageVector, title: String, subtitle: String?, onClick: (() -> Unit)?, index: Int, count: Int, tag: String, chevron: Boolean = true) {
    GroupedRow(index, count, onClick = onClick, minHeight = 56.dp, modifier = Modifier.testTag(tag)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null && chevron) Icon(Ic.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A settings row that does something right away (no ›, which is for rows that open a screen). Shows progress and an optional trailing action. */
@Composable
fun SettingAction(icon: ImageVector, title: String, subtitle: String?, onClick: (() -> Unit)?, index: Int, count: Int, tag: String,
                  progress: Float? = null, trailing: @Composable (() -> Unit)? = null) {
    GroupedRow(index, count, onClick = onClick, minHeight = 56.dp, modifier = Modifier.testTag(tag)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (progress != null) LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().testTag("${tag}_progress"))
        }
        trailing?.invoke()
    }
}

/** Grouped list column with 3dp gaps, 12dp from the edges. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp), content = content)
}

// ---------- bottom navigation (drawn by each tab screen so nothing jumps during back)

enum class Tab { HOME, RECENT, STARRED }

/** G5.2 short navigation bar (64dp; the 80dp bar is deprecated). Outlined icons, filled when selected. */
@Composable
fun BottomNav(current: Tab, onSelect: (Tab) -> Unit) {
    androidx.compose.material3.ShortNavigationBar(modifier = Modifier.testTag("bottom_nav")) {
        ShortItem(Tab.HOME, current, Ic.HomeFilled, Ic.HomeOutlined, "Home", onSelect)
        ShortItem(Tab.RECENT, current, Ic.HistoryFilled, Ic.HistoryOutlined, "Recent", onSelect)
        ShortItem(Tab.STARRED, current, Ic.StarFilled, Ic.StarOutlined, "Starred", onSelect)
    }
}

@Composable
private fun ShortItem(tab: Tab, current: Tab, on: ImageVector, off: ImageVector, label: String, onSelect: (Tab) -> Unit) {
    val sel = tab == current
    androidx.compose.material3.ShortNavigationBarItem(
        selected = sel, onClick = { onSelect(tab) },
        icon = { Icon(if (sel) on else off, null) }, label = { Text(label) },
        modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
    )
}

@Composable
private fun NavItem(tab: Tab, current: Tab, on: ImageVector, off: ImageVector, label: String, onSelect: (Tab) -> Unit) {
    val sel = tab == current
    Column(
        Modifier.clip(MaterialTheme.shapes.large).clickable(role = Role.Tab) { onSelect(tab) }.padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("tab_${tab.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp, 32.dp).clip(MaterialTheme.shapes.large).background(if (sel) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent), contentAlignment = Alignment.Center) {
            Icon(if (sel) on else off, null, tint = if (sel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold,
            color = if (sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Navigation rail for medium/expanded windows. */
@Composable
fun SideRail(current: Tab, onSelect: (Tab) -> Unit, fab: @Composable () -> Unit) {
    Column(Modifier.fillMaxHeight().width(96.dp).testTag("side_rail").statusBarsPadding().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        fab()
        Spacer(Modifier.height(12.dp))
        NavItem(Tab.HOME, current, Ic.HomeFilled, Ic.HomeOutlined, "Home", onSelect)
        NavItem(Tab.RECENT, current, Ic.HistoryFilled, Ic.HistoryOutlined, "Recent", onSelect)
        NavItem(Tab.STARRED, current, Ic.StarFilled, Ic.StarOutlined, "Starred", onSelect)
    }
}

/** Skeleton row shown while the first scan runs. */
@Composable
fun SkeletonRow(index: Int, count: Int) {
    val c = MaterialTheme.colorScheme.surfaceContainerHigh
    GroupedRow(index, count, onClick = null) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(c))
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(0.6f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(c))
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(0.4f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(c))
        }
    }
}

@Composable
fun OutlinedChoiceBorder(on: Boolean): Modifier =
    if (on) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)


/** Connected-group colours: tonal when unselected, primary when selected (selection changes colour only, never size). */
@Composable
private fun segColors() = androidx.compose.material3.ToggleButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    checkedContainerColor = MaterialTheme.colorScheme.primary, checkedContentColor = MaterialTheme.colorScheme.onPrimary,
)

// ---------- M3 Expressive menus (2.0.2): rounded, separated groups instead of thin divider lines

/** A menu whose items sit in rounded groups with small gaps between them (M3 Expressive vertical menu). */
@Composable
fun ExpressiveMenu(expanded: Boolean, onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(expanded, onDismiss, modifier = modifier.widthIn(min = 220.dp), shape = RoundedCornerShape(24.dp),
        containerColor = Color.Transparent, tonalElevation = 0.dp, shadowElevation = 0.dp) {
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}

/** One group of a menu: an optional small label, then its items, in a rounded container. */
@Composable
fun MenuGroup(label: String? = null, first: Boolean = false, last: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val big = 20.dp; val small = 6.dp
    Surface(shape = RoundedCornerShape(topStart = if (first) big else small, topEnd = if (first) big else small, bottomStart = if (last) big else small, bottomEnd = if (last) big else small),
        color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 4.dp)) {
            if (label != null) Text(label, style = MaterialTheme.typography.labelMediumEmphasized, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp))
            content()
        }
    }
}

/** A menu item; [strong] ones are emphasized. */
@Composable
fun MenuItem(icon: ImageVector, label: String, tag: String, onClick: () -> Unit, strong: Boolean = false, enabled: Boolean = true, trailing: String? = null) =
    DropdownMenuItem({ Text(label, style = if (strong) MaterialTheme.typography.bodyLargeEmphasized else MaterialTheme.typography.bodyLarge) }, onClick,
        leadingIcon = { Icon(icon, null) }, enabled = enabled, modifier = Modifier.testTag(tag),
        trailingIcon = trailing?.let { t -> { Text(t, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } })
