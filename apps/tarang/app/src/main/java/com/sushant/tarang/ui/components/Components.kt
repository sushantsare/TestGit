@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.components

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushant.tarang.data.Covers
import com.sushant.tarang.data.Song
import com.sushant.tarang.ui.theme.PageTitle

val LocalCovers = staticCompositionLocalOf<Covers> { error("no covers") }

/** Album cover from the song file; a soft tonal tile with the first letter when the song has no cover. */
@Composable
fun Cover(song: Song?, size: Dp, shape: Shape, modifier: Modifier = Modifier) {
    val covers = LocalCovers.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val initial = song?.let { covers.cached(it.id, px) }
    val edited by covers.changes.collectAsState()
    val bmp by produceState(initial, song?.id, px, song?.id?.let { edited[it] }) { value = song?.let { covers.load(it, px) } }
    Box(modifier.size(size).clip(shape)) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else CoverPlaceholder(song?.title ?: "", Modifier.fillMaxSize())
    }
}

@Composable
fun CoverPlaceholder(title: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val pairs = listOf(cs.primaryContainer to cs.onPrimaryContainer, cs.secondaryContainer to cs.onSecondaryContainer, cs.tertiaryContainer to cs.onTertiaryContainer)
    val (bg, fg) = pairs[(title.hashCode() and 0x7fffffff) % pairs.size]
    // fully solid (the lighter end is mixed onto the surface, never see-through): a see-through placeholder let the
    // cover's shadow show through as a dark frame
    BoxWithConstraints(modifier.background(Brush.linearGradient(listOf(bg, bg.copy(alpha = 0.75f).compositeOver(cs.surface)))), contentAlignment = Alignment.Center) {
        if (maxWidth >= 40.dp) Text(title.trim().take(1).uppercase().ifEmpty { "♪" }, color = fg, fontWeight = FontWeight.Bold,
            fontSize = (maxWidth.value * 0.38f).sp)
        else Icon(Icons.Rounded.MusicNote, null, tint = fg, modifier = Modifier.size(maxWidth * 0.5f))
    }
}

/** A tab's fixed top: the big title and the top-bar buttons share one row (no empty band above the title). */
@Composable
fun PageHeader(title: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, bottom = 10.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.text.BasicText(title, Modifier.weight(1f).semantics { heading() }.testTag("page_title"),
            style = PageTitle.copy(color = MaterialTheme.colorScheme.onSurface), maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = PageTitle.fontSize))
        Spacer(Modifier.width(12.dp))
        actions()
    }
}

/** The phone's own density (with its font size), kept so text inside a fixed-size control can go back to following it. */
val LocalUserDensity = staticCompositionLocalOf<Density?> { null }

/**
 * Text inside stays at its designed size whatever the phone's font size. Only for tight, fixed-size controls
 * (mini player, bottom bar, pill groups, player buttons, small top-bar title) where bigger text would be cut off.
 */
@Composable
fun FixedFontScale(content: @Composable () -> Unit) {
    val d = LocalDensity.current
    val user = LocalUserDensity.current ?: d
    CompositionLocalProvider(LocalUserDensity provides user, LocalDensity provides Density(d.density, 1f), content = content)
}

/** Inside a [FixedFontScale] area: text that people read (lists, lyrics) follows the phone's font size again. */
@Composable
fun UserFontScale(content: @Composable () -> Unit) {
    val user = LocalUserDensity.current
    if (user == null) content() else CompositionLocalProvider(LocalDensity provides user, content = content)
}

/** When the tab of this page is tapped while you are already on it, run [toTop] (smoothly scroll back to the top). */
@Composable
fun ScrollTopOnReselect(route: String, toTop: suspend () -> Unit) {
    val nav = com.sushant.tarang.ui.LocalNav.current
    LaunchedEffect(nav) { nav.reselect.collect { if (it == route) toTop() } }
}

/**
 * The Search | … pill of the three tabs. Each tab keeps an empty spot of the same size where the pill sits (so the
 * page lays out exactly as before); the pill itself is drawn once, above all three tabs, by AppRoot. So switching tabs
 * never fades it: Search stays still and the right-hand button rolls to the new tab's icon.
 */
class TabPill {
    class Entry(val actions: List<TopAction>, val pos: androidx.compose.ui.geometry.Offset, val w: Float)
    val entries = androidx.compose.runtime.mutableStateMapOf<String, Entry>()
}
val LocalTabPill = staticCompositionLocalOf<TabPill?> { null }

@Composable
fun TabTopActions(route: String, vararg actions: TopAction?) {
    val host = LocalTabPill.current
    if (host == null) { TopActions(*actions); return }
    val list = actions.filterNotNull()
    val latest by rememberUpdatedState(list)
    androidx.compose.runtime.DisposableEffect(route) { onDispose { host.entries.remove(route) } }
    val w = if (list.size == 1) 44.dp else 52.dp * list.size + 3.dp * (list.size - 1)
    Box(Modifier.padding(end = 8.dp).size(w, 44.dp).onGloballyPositioned { c ->
        host.entries[route] = TabPill.Entry(latest, c.positionInRoot(), c.size.width.toFloat())
    })
    SideEffect { host.entries[route]?.let { e -> host.entries[route] = TabPill.Entry(list, e.pos, e.w) } }
}

/** One icon button in a page's top bar. */
data class TopAction(val icon: ImageVector, val desc: String, val tag: String? = null, val onClick: () -> Unit)

/**
 * Top-bar icon buttons: one icon sits in a filled circle; two or more side by side become a connected button group
 * (one pill split into parts: round outer ends, small inner corners, a small gap). The pressed part squishes a little.
 */
@Composable
fun TopActions(vararg actions: TopAction?, modifier: Modifier = Modifier, container: Color = Color.Unspecified, content: Color = Color.Unspecified) {
    val list = actions.filterNotNull()
    if (list.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    val bgc = if (container == Color.Unspecified) cs.surfaceContainerHigh else container
    val fgc = if (content == Color.Unspecified) cs.onSurface else content
    Row(modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        list.forEachIndexed { i, a ->
            val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val pressed by src.collectIsPressedAsState()
            val press by androidx.compose.animation.core.animateFloatAsState(if (pressed) 1f else 0f,
                androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 600f), label = "press")
            val single = list.size == 1
            val outer = 22.dp
            val inner = 6.dp + (22.dp - 6.dp) * press          // a pressed part rounds out its inner corners
            val start = if (single || i == 0) outer else inner
            val end = if (single || i == list.lastIndex) outer else inner
            Box(
                Modifier.size(if (single) 44.dp else 52.dp, 44.dp)
                    .graphicsLayer { val k = 1f - 0.06f * press; scaleX = k; scaleY = 1f - 0.03f * press }
                    .clip(RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end))
                    .background(bgc)
                    .clickable(interactionSource = src, indication = androidx.compose.material3.ripple(), onClickLabel = a.desc, onClick = a.onClick)
                    .semantics { contentDescription = a.desc }
                    .let { m -> if (a.tag != null) m.testTag(a.tag) else m },
                contentAlignment = Alignment.Center,
            ) { Icon(a.icon, null, tint = fgc, modifier = Modifier.size(22.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InnerTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { TopActions(TopAction(Icons.AutoMirrored.Rounded.ArrowBack, "Back", "back", onBack), modifier = Modifier.padding(start = 8.dp)) },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        windowInsets = WindowInsets.statusBars,   // sits below the clock, never under it
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp).semantics { heading() })

@OptIn(ExperimentalFoundationApi::class)
/** Which song plays now and whether it is playing (given once at the app root, read by every song card). */
val LocalNowPlaying = compositionLocalOf { NowPlaying(null, false) }
data class NowPlaying(val songId: Long?, val isPlaying: Boolean)

/**
 * Corners for one card of a grouped (connected) list: the first card is round on top, the last round at the bottom,
 * the ones between have small corners, and a lone card is round all over.
 */
fun groupCorners(index: Int, count: Int, big: Dp = 24.dp, small: Dp = 4.dp): List<Dp> {
    val top = if (index <= 0) big else small
    val bottom = if (index >= count - 1) big else small
    return listOf(top, top, bottom, bottom)
}

/**
 * One song as a card in a grouped list. The song playing now (wherever it was started from) turns into an
 * accent-coloured pill with a round cover and dancing bars (bars freeze while paused).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: Song, playing: Boolean = false, onClick: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier,
    number: Int? = null, meta: String? = null, selected: Boolean = false, onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null, index: Int = 0, count: Int = 1,
) {
    val cs = MaterialTheme.colorScheme
    val now = LocalNowPlaying.current
    val isNow = playing || song.id == now.songId
    val spec = androidx.compose.animation.core.spring<Float>(dampingRatio = 1f, stiffness = 500f)
    val p by androidx.compose.animation.core.animateFloatAsState(if (isNow) 1f else 0f, spec, label = "now")
    val sel by androidx.compose.animation.core.animateFloatAsState(if (selected) 1f else 0f, spec, label = "sel")
    val corners = groupCorners(index, count)
    val pill = 40.dp
    fun mix(a: Dp, t: Float) = a + (pill - a) * t
    val shape = RoundedCornerShape(mix(corners[0], p), mix(corners[1], p), mix(corners[3], p), mix(corners[2], p))
    val base = cs.surfaceContainer
    val bg = androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.lerp(base, cs.primaryContainer, p), cs.secondaryContainer, sel)
    val fg = androidx.compose.ui.graphics.lerp(cs.onSurface, cs.onPrimaryContainer, p)
    val fg2 = androidx.compose.ui.graphics.lerp(cs.onSurfaceVariant, cs.onPrimaryContainer.copy(alpha = 0.8f), p)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 3.dp)
            .graphicsLayer { val k = 1f - 0.03f * sel; scaleX = k; scaleY = k }
            .testTag("song_${song.id}")
            .clip(shape).background(bg)
            .then(if (sel > 0f) Modifier.border(1.5.dp, cs.primary.copy(alpha = sel), shape) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onClickLabel = "Play")
            .heightIn(min = if (number != null) 62.dp else 70.dp)
            .padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp)
            .semantics { if (isNow) stateDescription = "Playing now" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            selected -> Box(Modifier.size(if (number != null) 30.dp else 52.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, "Selected", tint = cs.onPrimary)
            }
            number != null -> Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                if (isNow) DancingBars(cs.primary, now.isPlaying, height = 16.dp)
                else Text("$number", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
            }
            else -> {
                val r = 14.dp + (26.dp - 14.dp) * p
                Cover(song, 52.dp, RoundedCornerShape(r))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1,
                overflow = if (isNow) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = if (isNow) Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500) else Modifier)
            Text(meta ?: song.artist, style = MaterialTheme.typography.bodyMedium, color = fg2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) trailing()
        if (isNow && number == null) DancingBars(cs.primary, now.isPlaying, Modifier.padding(horizontal = 6.dp), height = 16.dp)
        IconButton(onClick = onMore, modifier = Modifier.testTag("more_${song.id}")) { Icon(Icons.Rounded.MoreVert, "More options for ${song.title}", tint = fg2) }
    }
}

/**
 * One card of a connected list (artists, albums, playlists, folders, genres, search results): the press shade stays inside
 * its own rounded shape. What is playing now turns into an accent pill with dancing bars, exactly like a song card.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListCard(index: Int, count: Int, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier, playing: Boolean = false, onLongClick: (() -> Unit)? = null,
             longLabel: String? = null, bars: Boolean = true, content: @Composable RowScope.(Color, Color) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val p by androidx.compose.animation.core.animateFloatAsState(if (playing) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 500f), label = "cardNow")
    val c = groupCorners(index, count).map { it + (40.dp - it) * p }
    val fg = androidx.compose.ui.graphics.lerp(cs.onSurface, cs.onPrimaryContainer, p)
    val fg2 = androidx.compose.ui.graphics.lerp(cs.onSurfaceVariant, cs.onPrimaryContainer.copy(alpha = 0.8f), p)
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 3.dp).testTag(tag)
        .clip(RoundedCornerShape(c[0], c[1], c[3], c[2])).background(androidx.compose.ui.graphics.lerp(cs.surfaceContainer, cs.primaryContainer, p))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = longLabel)
        .semantics { if (playing) stateDescription = "Playing now" }
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        content(fg, fg2)
        if (playing && bars) DancingBars(fg, LocalNowPlaying.current.isPlaying, Modifier.padding(start = 8.dp).testTag("card_playing"), height = 16.dp)
    }
}

/** The usual text of a [ListCard]: a name and one line under it. */
@Composable
fun RowScope.CardText(title: String, sub: String, fg: Color, fg2: Color) = Column(Modifier.weight(1f)) {
    Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = fg)
    Text(sub, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = fg2)
}

/** Which album, folder, artists, playlist and genre the song playing now belongs to (their cards are marked in every list). */
class PlayingWhere(val albumId: Long?, val folderPath: String?, val artists: List<String>, val playlist: String?, val genre: String?)
@Composable
fun rememberPlayingWhere(): PlayingWhere {
    val vm = com.sushant.tarang.ui.LocalVm.current
    val id = LocalNowPlaying.current.songId
    val lib by vm.library.collectAsState()
    val kind by vm.hub.contextKind.collectAsState(); val label by vm.hub.contextLabel.collectAsState()
    return remember(id, lib, kind, label) {
        val s = id?.let { lib.byId[it] }
        PlayingWhere(s?.albumId, s?.folderPath, s?.artists.orEmpty(), label.takeIf { s != null && kind == "Playlist" }, label.takeIf { s != null && kind == "Genre" })
    }
}

@Composable
fun ListItemRow(
    title: String, subtitle: String? = null, icon: ImageVector? = null, iconTone: Int = -1,
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, enabled: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().let { if (onClick != null) it.clickable(enabled = enabled, onClick = onClick) else it }
            .heightIn(min = if (subtitle != null) 72.dp else 56.dp).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            if (iconTone >= 0) {
                val (bg, fg) = listOf(cs.primaryContainer to cs.onPrimaryContainer, cs.secondaryContainer to cs.onSecondaryContainer, cs.tertiaryContainer to cs.onTertiaryContainer)[iconTone % 3]
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg) }
            } else Icon(icon, null, tint = cs.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.38f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
    }
}


@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(120.dp).clip(RoundedCornerShape(40.dp)).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = cs.onSurface)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.widthIn(max = 300.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = actions)
    }
}

@Composable
fun PlayButtons(onPlay: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier, compactShuffle: Boolean = false, sidePadding: Dp = 16.dp) {
    Row(modifier.fillMaxWidth().padding(horizontal = sidePadding), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = onPlay, modifier = Modifier.weight(1f).height(52.dp).testTag("play_all")) {
            Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Play all")
        }
        if (compactShuffle) FilledTonalIconButton(onClick = onShuffle, modifier = Modifier.size(52.dp).testTag("shuffle_all")) { Icon(Icons.Rounded.Shuffle, "Shuffle all") }
        else FilledTonalButton(onClick = onShuffle, modifier = Modifier.weight(1f).height(52.dp).testTag("shuffle_all")) {
            Icon(Icons.Rounded.Shuffle, null); Spacer(Modifier.width(8.dp)); Text("Shuffle")
        }
    }
}

@Composable
fun TextInputDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit, label: String = "Name") {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(text, { text = it }, label = { Text(label) }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth().testTag("dialog_input"))
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()); onDismiss() }, enabled = text.isNotBlank(), modifier = Modifier.testTag("dialog_ok")) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit, icon: ImageVector? = null, destructive: Boolean = true) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = icon?.let { { Icon(it, null) } },
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            if (destructive) Button(onClick = { onConfirm(); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm")) { Text(confirm) }
            else TextButton(onClick = { onConfirm(); onDismiss() }, modifier = Modifier.testTag("confirm")) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Connected segmented buttons (Material 3 Expressive): outer ends fully round, tight inner corners. */
/**
 * A connected pill group (Material 3 Expressive): joined pills with round outer ends and small inner corners.
 * The selected pill fills with the accent colour and rounds out fully; [check] adds a ✓ to it (for choices, not for tabs).
 * The labels keep the same space on both sides in every state and shrink a little instead of overflowing; their size
 * ignores the phone's font size (fixed-size control). [descriptions] gives screen readers the full words.
 */
@Composable
fun SegmentedRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier,
                 check: Boolean = true, descriptions: List<String>? = null, tagPrefix: String = "chip_", height: Dp = 44.dp,
                 tags: List<String>? = null) {
    val cs = MaterialTheme.colorScheme
    FixedFontScale {
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            options.forEachIndexed { i, o ->
                val on = i == selected
                val round by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f,
                    androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 600f), label = "seg")
                val full = height / 2
                val inner = 8.dp + (full - 8.dp) * round
                val l = if (i == 0) full else inner; val r = if (i == options.lastIndex) full else inner
                val fg = if (on) cs.onPrimary else cs.onSurface
                BoxWithConstraints(Modifier.weight(1f).height(height).clip(RoundedCornerShape(l, r, r, l))
                    .background(if (on) cs.primary else cs.surfaceContainerHigh)
                    .clickable(onClickLabel = descriptions?.getOrNull(i) ?: o) { onSelect(i) }
                    .semantics(mergeDescendants = true) { contentDescription = descriptions?.getOrNull(i) ?: o; this.selected = on }
                    .testTag("$tagPrefix${tags?.getOrNull(i) ?: o}")
                    .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    // the ✓ shows only when it fits beside the full-size label; it never squeezes the text,
                    // and the padding stays equal on both sides
                    val labelPx = remember(o, style) { measurer.measure(o, style, maxLines = 1).size.width }
                    val roomPx = with(LocalDensity.current) { maxWidth.toPx() }
                    val tickPx = with(LocalDensity.current) { 24.dp.toPx() }
                    val showTick = on && check && labelPx + tickPx <= roomPx
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        if (showTick) { Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(18.dp).testTag("seg_check")); Spacer(Modifier.width(6.dp)) }
                        androidx.compose.foundation.text.BasicText(o, style = style.copy(color = fg),
                            maxLines = 1, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 14.sp))
                    }
                }
            }
        }
    }
}

fun Modifier.describe(text: String) = semantics { contentDescription = text }


/**
 * A small bottom sheet to pick one choice: a title and the choices as connected pill groups ([perRow] per row), the
 * current one filled. Picking closes it. Used for sorting.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> PickerSheet(title: String, options: List<T>, selected: T, label: (T) -> String, tag: String, onDismiss: () -> Unit, perRow: Int = 3, onPick: (T) -> Unit) {
    val state = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, modifier = Modifier.testTag(tag)) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 20.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp))
            options.chunked(perRow).forEachIndexed { row, chunk ->
                if (row > 0) Spacer(Modifier.height(6.dp))
                SegmentedRow(chunk.map(label), chunk.indexOf(selected), { i ->
                    val v = chunk[i]
                    scope.launch { state.hide() }.invokeOnCompletion { onPick(v) }
                }, tagPrefix = "${tag}_", tags = chunk.map { label(it) }, height = 48.dp)
            }
        }
    }
}
