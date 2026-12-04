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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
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
import com.sushant.vidone.ui.theme.ThumbPalette
import com.sushant.vidone.ui.theme.ThumbScrim
import com.sushant.vidone.ui.theme.VpShapes

/** Card on the paper background (Expressive: big rounded corners, no border in grouped lists). */
@Composable
fun VpCard(modifier: Modifier = Modifier, shape: Shape = VpShapes.groupItem(0, 1), onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val vp = LocalVp.current
    Column(
        modifier.clip(shape).background(vp.card).border(Dimens.border, vp.cardBorder, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

/**
 * Expressive grouped list: items share one card look with 3 dp gaps, big outer corners and small inner corners.
 * [item] draws one row inside its own clipped surface.
 */
@Composable
fun <T> GroupedList(items: List<T>, modifier: Modifier = Modifier, key: ((T) -> Any)? = null, item: @Composable (T, Shape) -> Unit) {
    val sp = LocalSpacing.current
    Column(modifier.padding(horizontal = sp.l), verticalArrangement = Arrangement.spacedBy(Dimens.groupGap)) {
        items.forEachIndexed { i, t ->
            val shape = VpShapes.groupItem(i, items.size)
            if (key != null) key(key(t)) { item(t, shape) } else item(t, shape)
        }
    }
}

/** Surface for one grouped-list row. */
@Composable
fun GroupRow(shape: Shape, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(shape).background(LocalVp.current.card), content = content)
}

/** Expressive wavy progress line (done part waves, the rest is a flat track). */
@Composable
fun WavyBar(fraction: Float, modifier: Modifier = Modifier, color: Color = LocalVp.current.saffron, track: Color = LocalVp.current.track) {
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
                color = LocalVp.current.saffron, track = ThumbScrim.track)
        }
    }
}

@Composable
fun Badge(text: String, container: Color = LocalVp.current.saffron, content: Color = LocalVp.current.onSaffron) {
    val sp = LocalSpacing.current
    Text(text, color = content, style = MaterialTheme.typography.labelSmall, maxLines = 1,
        modifier = Modifier.background(container, VpShapes.badge).padding(horizontal = sp.s))
}

/** One video row: big thumbnail, 2-line title, watched / in-progress / NEW, ⋮ menu. Long-press selects. */
@Composable
fun VideoRow(
    v: Video, onClick: () -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier,
    sub: String = listOf(Fmt.badge(v.e.width, v.e.height), Fmt.size(v.e.size)).filter { it.isNotEmpty() }.joinToString(" · "),
    selected: Boolean? = null, onLongClick: (() -> Unit)? = null, highlight: String = "", card: Boolean = false,
) {
    val vp = LocalVp.current
    val sp = LocalSpacing.current
    Row(
        modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .background(if (selected == true) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = if (card) sp.m else sp.l, vertical = if (card) sp.m else sp.s).testTag("video:${v.e.fileName}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            if (card) Thumb(v, Dimens.thumbCardW, Dimens.thumbCardH) else Thumb(v, Dimens.thumbW, Dimens.thumbH)
            if (selected == true) {
                Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopStart).padding(sp.xs).background(MaterialTheme.colorScheme.surface, CircleShape))
            }
        }
        Spacer(Modifier.width(sp.m + sp.xxs))
        Column(Modifier.weight(1f)) {
            Text(highlighted(v.e.title, highlight), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(sp.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                when {
                    v.watched -> { Icon(Icons.Filled.CheckCircle, null, tint = vp.success, modifier = Modifier.size(Dimens.iconTiny)); Spacer(Modifier.width(sp.xs)); Text(stringResource(R.string.watched), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    v.inProgress -> Text(stringResource(R.string.in_progress), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    v.isNew -> Badge(stringResource(R.string.new_badge))
                }
                if (sub.isNotEmpty()) {
                    Text((if (v.watched || v.inProgress || v.isNew) " · " else "") + sub, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (selected == null) IconButton(onClick = onMenu) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options_for, v.e.title), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Videos as an Expressive grouped list of cards (folder / all videos / recent). */
@Composable
fun VideoGroup(
    videos: List<Video>, onOpen: (Video) -> Unit, onMenu: (Video) -> Unit, modifier: Modifier = Modifier,
    selected: Set<String>? = null, onLongClick: ((Video) -> Unit)? = null, highlight: String = "", sub: ((Video) -> String)? = null,
) {
    GroupedList(videos, modifier, key = { it.key }) { v, shape ->
        GroupRow(shape) {
            if (sub != null) {
                VideoRow(v, { onOpen(v) }, { onMenu(v) }, sub = sub(v), selected = selected?.let { v.key in it }, onLongClick = onLongClick?.let { f -> { f(v) } }, highlight = highlight, card = true)
            } else {
                VideoRow(v, { onOpen(v) }, { onMenu(v) }, selected = selected?.let { v.key in it }, onLongClick = onLongClick?.let { f -> { f(v) } }, highlight = highlight, card = true)
            }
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
                    Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.TopStart).padding(sp.s).background(MaterialTheme.colorScheme.surface, CircleShape))
                }
            }
        }
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = sp.s, start = sp.xs)) {
                Text(v.e.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(when { v.watched -> stringResource(R.string.watched); v.inProgress -> stringResource(R.string.in_progress); v.isNew -> stringResource(R.string.new_word); else -> Fmt.size(v.e.size) },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            if (selected == null) IconButton(onClick = onMenu, modifier = Modifier.size(Dimens.touchTarget)) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options_for, v.e.title), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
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

/** Big Expressive headline row ("Library") with optional actions on the right. */
@Composable
fun Headline(text: String, modifier: Modifier = Modifier, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val sp = LocalSpacing.current
    Row(modifier.fillMaxWidth().padding(start = sp.l + sp.xs, end = sp.s, top = sp.l, bottom = sp.s), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // e.g. "248 videos · 36.4 GB on this phone" (PageOne style total)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("page_total"))
            }
        }
        actions()
    }
}

/** Search-bar app bar: a big pill that opens Search, with one trailing action. */
@Composable
fun SearchPill(hint: String, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    val sp = LocalSpacing.current
    Row(
        modifier.padding(horizontal = sp.l).fillMaxWidth().heightIn(min = Dimens.searchBarHeight).clip(VpShapes.searchBar)
            .background(LocalVp.current.searchBar).clickable(role = Role.Button, onClick = onClick).padding(start = sp.l + sp.xxs, end = sp.xs).testTag("open_search"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(sp.m))
        Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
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
                colors = ToggleButtonColors(
                    containerColor = LocalVp.current.searchBar, contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledContainerColor = LocalVp.current.searchBar, disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    checkedContainerColor = MaterialTheme.colorScheme.primary, checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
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
        Box(Modifier.size(Dimens.illustrationCleared).clip(MaterialShapes.Cookie9Sided.toShape()).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg, modifier = Modifier.size(Dimens.iconLarge)) }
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

/** Settings row: rounded icon tile, title, optional subtitle, and a switch / value / chevron on the right. */
@Composable
fun SettingRow(icon: ImageVector?, title: String, subtitle: String? = null, value: String? = null, checked: Boolean? = null, chevron: Boolean = false,
    danger: Boolean = false, tag: String? = null, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val sp = LocalSpacing.current
    val haptics = rememberHaptics()
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.listRowMin - sp.s)
            .clickable(role = if (checked != null) Role.Switch else Role.Button) { if (checked != null) haptics.tick(); onClick() }
            .padding(start = sp.l + sp.xxs, end = sp.l + sp.xxs, top = sp.m, bottom = sp.m)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(Dimens.avatar).clip(VpShapes.chip).background(LocalVp.current.searchBar), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = if (danger) color else MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(sp.l))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = color)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            checked != null -> Switch(checked = checked, onCheckedChange = null, thumbContent = if (checked) {
                { Icon(Icons.Filled.Check, null, Modifier.size(SwitchDefaults.IconSize)) }
            } else {
                null
            })

            value != null -> Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)

            chevron -> Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A group of settings rows drawn as one Expressive grouped card. */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, rows: List<@Composable () -> Unit>) {
    GroupedList(rows, modifier) { r, shape -> GroupRow(shape) { r() } }
}

/** Circular wavy progress with the percent inside (course progress). */
@Composable
fun ProgressRing(percent: Int, size: Dp = Dimens.ring, color: Color = LocalVp.current.success) {
    Box(Modifier.size(size).semantics { contentDescription = "$percent percent done" }, contentAlignment = Alignment.Center) {
        CircularWavyProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxSize(), color = color, trackColor = LocalVp.current.track)
        Text("$percent%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun MiniBar(fraction: Float, modifier: Modifier = Modifier, color: Color = LocalVp.current.success) {
    WavyBar(fraction, modifier.height(Dimens.progressSmallH), color = color)
}

/** Cookie-shaped saffron play button (Expressive). */
@Composable
fun SaffronPlay(onClick: () -> Unit, desc: String, size: Dp = Dimens.heroPlay) {
    val vp = LocalVp.current
    Box(Modifier.size(size).clip(MaterialShapes.Cookie9Sided.toShape()).background(vp.saffron).clickable(onClick = onClick).semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.PlayArrow, null, tint = vp.onSaffron, modifier = Modifier.size(size / 2))
    }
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
