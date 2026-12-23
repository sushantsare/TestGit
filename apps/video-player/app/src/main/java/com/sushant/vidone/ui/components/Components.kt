@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package com.sushant.vidone.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.sushant.vidone.R
import com.sushant.vidone.VpApp
import com.sushant.vidone.data.Fmt
import com.sushant.vidone.data.Video
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.LocalVp
import com.sushant.vidone.ui.theme.Sym
import com.sushant.vidone.ui.theme.ThumbPalette
import com.sushant.vidone.ui.theme.ThumbScrim
import com.sushant.vidone.ui.theme.VpShapes
import kotlinx.coroutines.flow.first

/** Card on the page background: a tonal container (surfaceContainer), never the bare page (§43.5 #3). */
@Composable
fun VpCard(modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.extraLarge, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(shape).background(LocalVp.current.card)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

/** Shapes of the segmented-list row being drawn (set by [GroupedList]); rows that support it read it. */
val LocalSegment = compositionLocalOf<ListItemShapes?> { null }

/** Rows sit in tonal containers (surfaceContainer), never on the bare page (§43.5 #3, card-contrast norm). */
@Composable
fun segColors(): ListItemColors = ListItemDefaults.colors(containerColor = LocalVp.current.card, contentColor = MaterialTheme.colorScheme.onSurface)

@Composable
fun segSelectedColors(): ListItemColors = ListItemDefaults.colors(
    containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
)

/**
 * Material 3 Expressive segmented list: big outer corners, small inner corners, 2 dp gaps (§41 G4.2).
 * [item] gets its row's shapes; [LocalSegment] carries them too for rows such as [SettingRow].
 */
@Composable
fun <T> GroupedList(items: List<T>, modifier: Modifier = Modifier, key: ((T) -> Any)? = null, item: @Composable (T, ListItemShapes) -> Unit) {
    val sp = LocalSpacing.current
    Column(modifier.padding(horizontal = sp.l), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        items.forEachIndexed { i, t ->
            val shapes = ListItemDefaults.segmentedShapes(i, items.size)
            if (key != null) {
                key(key(t)) { CompositionLocalProvider(LocalSegment provides shapes) { item(t, shapes) } }
            } else {
                CompositionLocalProvider(LocalSegment provides shapes) { item(t, shapes) }
            }
        }
    }
}

/** Surface for one free-form segmented row (custom layouts that are not a list item). */
@Composable
fun GroupRow(shapes: ListItemShapes, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(shapes.shape).background(LocalVp.current.card), content = content)
}

/** Expressive wavy progress line (done part waves, the rest is a flat track). */
@Composable
fun WavyBar(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, track: Color = LocalVp.current.track) {
    LinearWavyProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = modifier, color = color, trackColor = track)
}

/** Video thumbnail with duration label and wavy progress. Gradient placeholder of the same size while loading. */
@Composable
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
fun Thumb(video: Video?, width: Dp, height: Dp, modifier: Modifier = Modifier, showDuration: Boolean = true, progress: Float = video?.progress ?: 0f, seed: Int = 0, shape: Shape = VpShapes.thumb) {
    val app = LocalContext.current.applicationContext as VpApp
    val sp = LocalSpacing.current
    val key = video?.key
    var bmp by remember(key) { mutableStateOf(key?.let { app.thumbs.cached(it) }) }
    LaunchedEffect(key) { if (bmp == null && video != null) bmp = app.thumbs.load(video.key, video.e.uri, video.e.mediaId) }
    val (a, b) = ThumbPalette[Math.floorMod(key?.hashCode() ?: seed, ThumbPalette.size)]
    Box(modifier.size(width, height).clip(shape).background(Brush.linearGradient(listOf(a, b)))) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (showDuration && video != null && video.e.durationMs > 0) {
            Text(
                Fmt.duration(video.e.durationMs), color = ThumbScrim.text, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = sp.s, bottom = if (progress in 0.001f..0.999f) sp.m else sp.s)
                    .background(ThumbScrim.bg, VpShapes.badge).padding(horizontal = sp.xs + sp.xxs),
            )
        }
        if (progress in 0.001f..0.999f) {
            WavyBar(progress, Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = sp.s, vertical = sp.xs).height(Dimens.progressSmallH),
                color = MaterialTheme.colorScheme.primary, track = ThumbScrim.track)
        }
    }
}

/** A short status word next to a title ("New", "Course", "2 new"): coloured text, no pill (§43.5). */
@Composable
fun Badge(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Text(text, color = color, style = MaterialTheme.typography.labelLarge, maxLines = 1)
}

/**
 * One video row (segmented list item): thumbnail, 2-line title, watched / in progress / New, ⋮ menu. Long-press
 * selects. [shapes] come from the group it sits in (falls back to [LocalSegment], then a single rounded row).
 */
@Composable
fun VideoRow(
    v: Video, onClick: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier,
    sub: String = listOf(Fmt.badge(v.e.width, v.e.height), Fmt.size(v.e.size)).filter { it.isNotEmpty() }.joinToString(" · "),
    selected: Boolean? = null, onLongClick: (() -> Unit)? = null, highlight: String = "", shapes: ListItemShapes? = null,
) {
    val vp = LocalVp.current
    val sp = LocalSpacing.current
    val seg = shapes ?: LocalSegment.current ?: ListItemDefaults.segmentedShapes(0, 1)
    SegmentedListItem(
        onClick = onClick, shapes = seg, onLongClick = onLongClick,
        colors = if (selected == true) segSelectedColors() else segColors(),
        modifier = modifier.testTag("video:${v.e.fileName}"),
        leadingContent = {
            Box {
                Thumb(v, Dimens.thumbCardW, Dimens.thumbCardH)
                if (selected == true) {
                    Icon(Sym.CheckCircleFilled, null, tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopStart).padding(sp.xs).background(MaterialTheme.colorScheme.surface, CircleShape))
                }
            }
        },
        supportingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    v.watched -> { Icon(Sym.CheckCircleFilled, null, tint = vp.success, modifier = Modifier.size(Dimens.iconTiny)); Spacer(Modifier.width(sp.xs)); Text(stringResource(R.string.watched), maxLines = 1) }
                    v.inProgress -> Text(stringResource(R.string.in_progress), maxLines = 1)
                    v.isNew -> Badge(stringResource(R.string.new_word))
                }
                if (sub.isNotEmpty()) Text((if (v.watched || v.inProgress || v.isNew) " · " else "") + sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        trailingContent = if (selected == null) {
            { IconButton(onClick = onMenu) { Icon(Sym.MoreVert, stringResource(R.string.more_options_for, v.e.title), tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
        } else {
            null
        },
    ) { Text(highlighted(v.e.title, highlight), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

/** Videos as a segmented group (short lists inside a scrolling column). */
@Composable
fun VideoGroup(
    videos: List<Video>, onOpen: (Video) -> Unit, onMenu: (Video) -> Unit, modifier: Modifier = Modifier,
    selected: Set<String>? = null, onLongClick: ((Video) -> Unit)? = null, highlight: String = "", sub: ((Video) -> String)? = null,
) {
    GroupedList(videos, modifier, key = { it.key }) { v, shapes ->
        if (sub != null) {
            VideoRow(v, { onOpen(v) }, { onMenu(v) }, sub = sub(v), selected = selected?.let { v.key in it }, onLongClick = onLongClick?.let { f -> { f(v) } }, highlight = highlight, shapes = shapes)
        } else {
            VideoRow(v, { onOpen(v) }, { onMenu(v) }, selected = selected?.let { v.key in it }, onLongClick = onLongClick?.let { f -> { f(v) } }, highlight = highlight, shapes = shapes)
        }
    }
}

@Composable
fun VideoCell(v: Video, onClick: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null, selected: Boolean? = null) {
    val sp = LocalSpacing.current
    Column(modifier.clip(VpShapes.tile).background(LocalVp.current.card).combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(sp.s)) {
        BoxWithConstraints {
            val w = maxWidth
            Box {
                Thumb(v, w, w * 9 / 16, shape = VpShapes.thumbSmall)
                if (selected == true) {
                    Icon(Sym.CheckCircleFilled, null, tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopStart).padding(sp.s).background(MaterialTheme.colorScheme.surface, CircleShape))
                }
            }
        }
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = sp.s, start = sp.xs)) {
                Text(v.e.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(when { v.watched -> stringResource(R.string.watched); v.inProgress -> stringResource(R.string.in_progress); v.isNew -> stringResource(R.string.new_word); else -> Fmt.size(v.e.size) },
                    style = MaterialTheme.typography.bodySmall, color = if (v.isNew && !v.watched && !v.inProgress) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            if (selected == null) IconButton(onClick = onMenu, modifier = Modifier.size(Dimens.touchTarget)) { Icon(Sym.MoreVert, stringResource(R.string.more_options_for, v.e.title), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
fun highlighted(text: String, q: String): androidx.compose.ui.text.AnnotatedString {
    val vp = LocalVp.current
    return androidx.compose.ui.text.buildAnnotatedString {
        if (q.isBlank()) { append(text); return@buildAnnotatedString }
        var i = 0
        val lower = text.lowercase(); val ql = q.lowercase().trim()
        while (i < text.length) {
            val j = lower.indexOf(ql, i)
            if (j < 0 || ql.isEmpty()) { append(text.substring(i)); break }
            append(text.substring(i, j))
            pushStyle(androidx.compose.ui.text.SpanStyle(background = vp.markBg, color = vp.markFg))
            append(text.substring(j, j + ql.length)); pop()
            i = j + ql.length
        }
    }
}

/** Small caption line above a list ("6 folders · 301 videos" + an action on the right). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    val sp = LocalSpacing.current
    Row(modifier.fillMaxWidth().padding(start = sp.xl, end = sp.m, top = sp.xs, bottom = sp.s), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).semantics { heading() })
        trailing?.invoke()
    }
}

@Composable
fun GroupTitle(text: String) {
    val sp = LocalSpacing.current
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = sp.xl + sp.xs, end = sp.xl, top = sp.l + sp.xs, bottom = sp.s).semantics { heading() })
}

/**
 * Expressive connected button group (single choice): equal widths, the selected one turns into a full pill.
 * The check icon only shows when there is room; label space stays equal on both sides (selected-state symmetry).
 */
@Composable
fun ConnectedChoice(options: List<String>, selected: Int, tagPrefix: String, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val haptics = rememberHaptics()
    val sp = LocalSpacing.current
    Row(modifier.fillMaxWidth().padding(horizontal = sp.l), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, label ->
            ToggleButton(
                checked = i == selected,
                onCheckedChange = { if (i != selected) { haptics.tick(); onSelect(i) } },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.colors(),
                modifier = Modifier.weight(1f).heightIn(min = Dimens.buttonGroupHeight).semantics { role = Role.RadioButton }.testTag("${tagPrefix}_$i"),
                contentPadding = PaddingValues(horizontal = sp.s),
            ) { FitText(label) }
        }
    }
}

/** Empty / error / permission states: cookie-shaped icon tile + title + body + one action. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null, tint: Pair<Color, Color>? = null) {
    val (bg, fg) = tint ?: (MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer)
    val sp = LocalSpacing.current
    Column(modifier.fillMaxWidth().padding(horizontal = sp.xxl + sp.s, vertical = sp.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(Dimens.illustrationCleared).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg, modifier = Modifier.size(Dimens.iconLarge)) }
        Spacer(Modifier.height(sp.xl))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.s))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = Dimens.bodyMaxWidth + sp.l))
        if (action != null && onAction != null) {
            Spacer(Modifier.height(sp.xl))
            Button(onClick = onAction, modifier = Modifier.widthIn(min = Dimens.bodyMaxWidth - sp.huge).heightIn(min = Dimens.searchBarHeight).testTag("empty_action")) { Text(action, style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/**
 * Settings row: icon, title, optional subtitle, and a switch / value / chevron on the right. Inside a
 * [SettingsGroup] it is a segmented list item (toggle rows use the checked variant); elsewhere a plain row.
 */
@Composable
fun SettingRow(icon: ImageVector?, title: String, subtitle: String? = null, value: String? = null, checked: Boolean? = null, chevron: Boolean = false,
    danger: Boolean = false, tag: String? = null, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    val tagMod = if (tag != null) Modifier.testTag(tag) else Modifier
    val leading: (@Composable () -> Unit)? = icon?.let { { Icon(it, null, tint = if (danger) color else MaterialTheme.colorScheme.onSurfaceVariant) } }
    val supporting: (@Composable () -> Unit)? = subtitle?.let { { Text(it) } }
    val trailing: (@Composable () -> Unit)? = when {
        checked != null -> { { Switch(checked = checked, onCheckedChange = null, thumbContent = if (checked) { { Icon(Sym.CheckFilled, null, Modifier.size(SwitchDefaults.IconSize)) } } else null) } }
        value != null -> { { Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1) } }
        chevron -> { { Icon(Sym.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
        else -> null
    }
    val seg = LocalSegment.current
    if (seg != null) {
        if (checked != null) {
            // the switch shows the state; the row itself keeps the normal container (no "selected" tint on every
            // switched-on row), and TalkBack reads it as one switch
            SegmentedListItem(onClick = { haptics.tick(); onClick() }, shapes = seg, colors = segColors(),
                modifier = tagMod.semantics(mergeDescendants = true) { role = Role.Switch; toggleableState = androidx.compose.ui.state.ToggleableState(checked) },
                leadingContent = leading, supportingContent = supporting, trailingContent = trailing) { Text(title, color = color) }
        } else {
            SegmentedListItem(onClick = onClick, shapes = seg, modifier = tagMod, colors = segColors(),
                leadingContent = leading, supportingContent = supporting, trailingContent = trailing) { Text(title, color = color) }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.listRowMin - sp.s)
            .clickable(role = if (checked != null) Role.Switch else Role.Button) { if (checked != null) haptics.tick(); onClick() }
            .padding(horizontal = sp.l + sp.xxs, vertical = sp.m).then(tagMod),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(sp.l)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = color)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}

/** A group of settings rows drawn as one segmented list. */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, rows: List<@Composable () -> Unit>) {
    GroupedList(rows, modifier) { r, _ -> r() }
}

/** Circular wavy progress with the percent inside (course progress). */
@Composable
fun ProgressRing(percent: Int, size: Dp = Dimens.ring, color: Color = MaterialTheme.colorScheme.primary) {
    Box(Modifier.size(size).semantics { contentDescription = "$percent percent done" }, contentAlignment = Alignment.Center) {
        CircularWavyProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxSize(), color = color, trackColor = LocalVp.current.track)
        Text("$percent%", style = MaterialTheme.typography.titleMediumEmphasized)
    }
}

@Composable
fun MiniBar(fraction: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    WavyBar(fraction, modifier.height(Dimens.progressSmallH), color = color)
}

/** Expressive shaped icon (folder icons, tab icons): rounded polygon background + icon. */
@Composable
fun ShapedIcon(icon: ImageVector, shape: Shape, container: Color, content: Color, size: Dp = Dimens.folderShape) {
    Box(Modifier.size(size).clip(shape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = content, modifier = Modifier.size(size / 2))
    }
}

/** Text input dialog (rename, new playlist, bookmark note...). */
@Composable
fun InputDialog(title: String, label: String, initial: String = "", confirm: String, maxLen: Int = 200, keyboard: KeyboardType = KeyboardType.Text,
    onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(text, { text = it.take(maxLen) }, label = { Text(label) }, singleLine = maxLen <= 80, shape = VpShapes.fieldShape,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard), modifier = Modifier.fillMaxWidth().testTag("input"))
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank() || maxLen > 80, modifier = Modifier.testTag("input_ok")) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, danger: Boolean = true, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm")) { Text(confirm, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Radio choice dialog. */
@Composable
fun <T> ChoiceDialog(title: String, options: List<Pair<T, String>>, selected: T, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    val sp = LocalSpacing.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEachIndexed { i, (v, label) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = Dimens.touchTarget).clickable { onPick(v) }.testTag("choice_$i"), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = v == selected, onClick = null); Spacer(Modifier.width(sp.m)); Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** Sheet row: icon + label, full width, ≥ 56 dp tall. */
@Composable
fun SheetItem(icon: ImageVector, label: String, danger: Boolean = false, tag: String? = null, onClick: () -> Unit) {
    val c = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().heightIn(min = Dimens.searchBarHeight).clickable(onClick = onClick).padding(horizontal = sp.xl).then(if (tag != null) Modifier.testTag(tag) else Modifier),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (danger) c else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(sp.l))
        Text(label, style = MaterialTheme.typography.titleMedium, color = c)
    }
}

/** Quick-action tile row at the top of a sheet (Play · Add to tab · Playlist · Share). */
@Composable
fun QuickActions(items: List<Triple<ImageVector, String, () -> Unit>>, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Row(modifier.fillMaxWidth().padding(horizontal = sp.l, vertical = sp.xs), horizontalArrangement = Arrangement.spacedBy(sp.s)) {
        items.forEachIndexed { i, (icon, label, go) ->
            Column(
                Modifier.weight(1f).heightIn(min = Dimens.qaTile).clip(VpShapes.tile).background(LocalVp.current.searchBar).clickable(onClick = go)
                    .padding(vertical = sp.m).testTag("qa_$i"),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(sp.xs + sp.xxs))
                FitText(label)
            }
        }
    }
}

private const val MIN_REFRESH_MS = 900L

/**
 * Pull to refresh (house rule, Dec 2026): the Material 3 Expressive contained loading indicator, a haptic tick when
 * the pull passes the release point, and no message afterwards when nothing new came in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshBox(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val state = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    val haptics = rememberHaptics()
    val refreshingState = rememberUpdatedState(refreshing)
    val armed by remember { derivedStateOf { state.distanceFraction >= 1f } }
    LaunchedEffect(armed) { if (armed && !refreshing) haptics.tick() }
    // A scan of a small library ends in a few milliseconds, so the indicator used to spring back the instant it was
    // released. After a pull it stays for at least MIN_REFRESH_MS, then until the scan is really done.
    var holding by remember { mutableStateOf(false) }
    LaunchedEffect(holding) {
        if (holding) {
            kotlinx.coroutines.delay(MIN_REFRESH_MS)
            snapshotFlow { refreshingState.value }.first { !it }
            holding = false
        }
    }
    val showing = refreshing || holding
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = showing, onRefresh = { holding = true; onRefresh() }, modifier = modifier.testTag("refresh"), state = state,
        indicator = {
            androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.LoadingIndicator(
                state = state, isRefreshing = showing, modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        content = content,
    )
}

/**
 * Slider on the current state-based API (the value/onValueChange overload is deprecated in material3 1.5; house
 * rule: no deprecated elements). [value] comes from outside; [onChange] runs while the thumb moves.
 */
@Composable
fun AppSlider(
    value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, modifier: Modifier = Modifier,
    colors: SliderColors = SliderDefaults.colors(), onDone: (() -> Unit)? = null,
) {
    val state = remember(range) { SliderState(value = value.coerceIn(range), trackRange = range) }
    SideEffect { if (!state.isDragging) state.value = value.coerceIn(range) }
    Slider(state = state, onValueChange = { state.value = it; onChange(it) }, modifier = modifier, onValueChangeFinished = onDone, colors = colors)
}
