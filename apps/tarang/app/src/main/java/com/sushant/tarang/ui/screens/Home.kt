@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.sushant.tarang.ui.theme.PageTitle
import androidx.media3.common.util.UnstableApi
import com.sushant.tarang.R
import com.sushant.tarang.data.*
import com.sushant.tarang.ui.LocalDockPadding
import com.sushant.tarang.ui.LocalNav
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.R0
import com.sushant.tarang.ui.components.*
import java.util.Calendar

// ------------------------------------------------------------------ Welcome / permission
@Composable
fun WelcomeScreen(denied: Boolean, permanentlyDenied: Boolean, onAllow: () -> Unit, onOpenSettings: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(cs.background).systemBarsPadding().padding(horizontal = 32.dp).testTag("welcome"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(132.dp)
        Spacer(Modifier.height(28.dp))
        Text(if (denied) "Tarang needs your music" else "Welcome to Tarang", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            if (permanentlyDenied) "Music access is turned off. Open Settings → Permissions → Music and audio, and choose Allow."
            else "To play the songs on your phone, Tarang needs to see your music and audio files. It doesn't look at photos or other files, and nothing leaves your phone.",
            style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        if (permanentlyDenied) Button(onClick = onOpenSettings, Modifier.fillMaxWidth().height(56.dp).testTag("open_settings")) { Text("Open Settings") }
        else Button(onClick = onAllow, Modifier.fillMaxWidth().height(56.dp).testTag("allow_music")) { Text("Allow access to music") }
    }
}

/** Hour used for the greeting (tests can pin it to check every time of day). */
internal object GreetingClock {
    var hourOverride by mutableStateOf<Int?>(null)
    fun hour(): Int = hourOverride ?: Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
}

private fun greeting(): String = when (GreetingClock.hour()) {
    in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..21 -> "Good evening"; else -> "Good night"
}

// ------------------------------------------------------------------ Home
@Composable
fun HomeScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val lib by vm.library.collectAsState()
    val scanning by vm.scanning.collectAsState()
    val ui by vm.player.ui.collectAsState()
    val song by vm.currentSong.collectAsState()
    val counts by vm.counts.collectAsState()
    val liked by vm.liked.collectAsState()
    val cs = MaterialTheme.colorScheme

    val sel = rememberSongSelection()
    val where = rememberPlayingWhere()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    ScrollTopOnReselect(R0.HOME) { listState.animateScrollToItem(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val gl = rememberGreetLayout(constraints.maxWidth.toFloat())
    LazyColumn(Modifier.fillMaxSize().testTag("home"), state = listState, contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
        // room for the greeting, which is drawn above the list so it can morph into the top bar
        item(key = "greet_space") { Spacer(Modifier.fillMaxWidth().statusBarsPadding().height(with(LocalDensity.current) { gl.headerH.toDp() })) }
        if (!lib.loaded || (scanning && lib.songs.isEmpty())) {
            item { Box(Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 12.dp), contentAlignment = Alignment.Center) { PixelLoader(72.dp) } }
            item { Text("Finding your music…", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = cs.onSurfaceVariant) }
            items(6) { ShimmerRow(cs.surfaceContainerHigh) }
            return@LazyColumn
        }
        if (lib.songs.isEmpty()) {
            item {
                EmptyState(Icons.Rounded.MusicOff, "No songs found", "Copy some music to your phone, or check which folders Tarang looks in.", Modifier.testTag("home_empty")) {
                    Button(onClick = { vm.rescan() }) { Text("Look again") }
                    OutlinedButton(onClick = { nav.go(R0.SCAN_FOLDERS) }) { Text("Folders to scan") }
                }
            }
            return@LazyColumn
        }
        // mixes
        item { SectionLabel("Made for you") }
        item {
            val mixes = MixKind.HOME.map { it to vm.repo.mix(it, lib) }.filter { it.second.isNotEmpty() }
            val likedSongs = remember(lib, liked) { lib.songs.filter { it.id in liked } }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item { MixCard("Liked songs", plural(liked.size, "song"), Icons.Rounded.Favorite, 0, likedSongs, "mix_liked") { nav.go(R0.LIKED) } }
                items(mixes) { (k, l) -> MixCard(k.title, k.subtitle, null, k.ordinal + 1, l, "mix_${k.name.lowercase()}") { nav.go(R0.mix(k.name)) } }
                item { MixCard("Shuffle all", plural(lib.songs.size, "song"), Icons.Rounded.Shuffle, 2, lib.songs, "mix_shuffle") { vm.player.playList(lib.songs, shuffle = true, kind = "Library", label = "All songs") } }
            }
        }
        // folders
        if (lib.folders.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Your folders", Modifier.weight(1f).testTag("your_folders"))
                    // (the title has more space above it than below, so the button moves down to sit on the same line)
                    TextButton(onClick = { nav.tab(R0.FOLDERS) }, modifier = Modifier.padding(top = 16.dp).testTag("see_all")) { Text("See all") }
                }
            }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // four folders here; "See all" (or the Folders tab) has the rest
                    items(lib.folders.sortedByDescending { it.songs.size }.take(4), key = { it.path }) { f ->
                        val on = where.folderPath == f.path
                        Column(Modifier.width(144.dp).clip(RoundedCornerShape(24.dp)).background(if (on) cs.primaryContainer else cs.surfaceContainer)
                            .clickable { nav.go(R0.folder(f.path)) }.semantics { if (on) stateDescription = "Playing now" }.padding(10.dp).testTag("home_folder_${f.name}")) {
                            CoverMosaic(f.songs, 124.dp, 18.dp)
                            Spacer(Modifier.height(8.dp))
                            TileText(f.name, plural(f.songs.size, "song"), on)
                        }
                    }
                }
            }
        }
        // most played
        val top = counts.values.sortedByDescending { it.plays }.mapNotNull { lib.byId[it.songId] }.take(5)
        if (top.isNotEmpty()) {
            item { SectionLabel("Most played") }
            itemsIndexed(top, key = { _, it -> "top${it.id}" }) { i, t ->
                SongRow(t, index = i, count = top.size, selected = t.id in sel.ids, onLongClick = { sel.start(t.id) },
                    onClick = { if (sel.active) sel.toggle(t.id) else vm.player.tapSong(t, top, "Mix", "Most played") }, onMore = { nav.songMenu(t) },
                    meta = "${t.artist} · ${plural(counts[t.id]?.plays ?: 0, "play")}")
            }
        }
    }
    GreetingHeader(gl, listState) {
        // (while songs are selected the pill makes room for the selection bar; its space stays so nothing shifts)
        if (sel.active) Spacer(Modifier.size(115.dp, 44.dp)) else TabTopActions(R0.HOME, TopAction(Icons.Rounded.Search, "Search", "open_search") { nav.go(R0.SEARCH) },
            TopAction(Icons.Rounded.Settings, "Settings", "open_settings") { nav.go(R0.SETTINGS) })
    }
    if (sel.active) {
        Box(Modifier.fillMaxWidth().background(cs.background)) { SelectionBar(sel) }
        SelectionToolbar(sel, counts.values.sortedByDescending { it.plays }.mapNotNull { lib.byId[it.songId]?.id }.take(5), Modifier.align(Alignment.BottomCenter))
    }
    }
}

/**
 * Where the greeting goes. "Good morning" stays on one line when it fits beside the icon and the Search | Settings
 * pill at full size (tablets, landscape); otherwise "Good" + icon sit on the pill's row and the second word goes below.
 * Words shrink only when a big system font would make them touch something. All sizes in px.
 */
private class GreetLayout(
    val text: String, val words: List<String>, val fontSp: Float, val oneLine: Boolean,
    val w1: Float, val w2: Float, val space: Float, val lineH: Float, val row1H: Float, val headerH: Float, val pillW: Float,
)

private val PILL_GUESS = 112.dp

@Composable
private fun rememberGreetLayout(width: Float): GreetLayout {
    val d = LocalDensity.current
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val text = greeting()
    var pillW by remember { mutableFloatStateOf(with(d) { PILL_GUESS.toPx() }) }
    GreetPill.width = { pillW = it }
    return remember(text, width, pillW, d) {
        val words = text.split(" ", limit = 2).let { if (it.size == 1) it + "" else it }
        fun px(v: androidx.compose.ui.unit.Dp) = with(d) { v.toPx() }
        fun w(t: String, sp: Float) = measurer.measure(t, PageTitle.copy(fontSize = sp.sp), maxLines = 1, softWrap = false).size
        val full = PageTitle.fontSize.value
        val left = px(20.dp); val gap = px(12.dp); val icon = px(46.dp)
        val pillLeft = width - pillW
        val one = w(text, full).width
        val oneLine = left + one + gap + icon + gap <= pillLeft
        var sp = full
        if (!oneLine) {
            while (sp > 20f && (left + w(words[0], sp).width + gap + icon + gap > pillLeft || left + w(words[1], sp).width + left > width)) sp -= 1f
        }
        val s1 = w(words[0], sp); val s2 = w(words[1], sp)
        val space = w(words[0] + " " + words[1], sp).width - s1.width - s2.width
        val lineH = s1.height.toFloat()
        val row1H = maxOf(px(56.dp), lineH)
        val headerH = row1H + (if (oneLine) 0f else lineH) + px(8.dp)
        GreetLayout(text, words, sp, oneLine, s1.width.toFloat(), s2.width.toFloat(), space.toFloat(), lineH, row1H, headerH, pillW)
    }
}

private object GreetPill { var width: (Float) -> Unit = {} }

/**
 * The greeting above the list. Scrolling, it shrinks and slides into the small centred title of the top bar (the icon
 * shrinks and follows); it tracks the finger both ways. The Search | Settings pill never moves; the bar's background
 * fades in under it.
 */
@Composable
private fun GreetingHeader(gl: GreetLayout, state: androidx.compose.foundation.lazy.LazyListState, actions: @Composable () -> Unit) {
    val d = LocalDensity.current
    val cs = MaterialTheme.colorScheme
    fun px(v: androidx.compose.ui.unit.Dp) = with(d) { v.toPx() }
    val barH = px(56.dp)
    val travel = (gl.headerH - barH).coerceAtLeast(1f)
    val c by remember(state, travel) { derivedStateOf { if (state.firstVisibleItemIndex > 0) 1f else (state.firstVisibleItemScrollOffset / travel).coerceIn(0f, 1f) } }
    BoxWithConstraints(Modifier.fillMaxWidth().statusBarsPadding()) {
        val width = constraints.maxWidth.toFloat()
        // the bar's background (under the status bar too) fades in as the greeting arrives
        if (c > 0.01f) Box(Modifier.fillMaxWidth().offset { androidx.compose.ui.unit.IntOffset(0, -1000) }.height(with(d) { (barH + 1000f).toDp() })
            .graphicsLayer { alpha = c }.background(cs.background).then(if (c > 0.5f) Modifier.testTag("collapsed_title") else Modifier))
        // expanded spots
        val left = px(20.dp); val gap = px(12.dp); val iconBig = px(46.dp); val iconSmall = px(22.dp)
        val row1Mid = gl.row1H / 2f
        val e1 = androidx.compose.ui.geometry.Offset(left, row1Mid - gl.lineH / 2f)
        val e2 = if (gl.oneLine) androidx.compose.ui.geometry.Offset(left + gl.w1 + gl.space, e1.y) else androidx.compose.ui.geometry.Offset(left, gl.row1H)
        val eIconX = if (gl.oneLine) e2.x + gl.w2 + gap else left + gl.w1 + gap
        // collapsed spots: one small line in the middle of the bar (moved left only if it would touch the pill)
        val k = (18f / d.fontScale) / gl.fontSp                 // fixed-size small title
        val textW = (gl.w1 + gl.space + gl.w2) * k
        val total = textW                                         // the small title is text only (the icon fades away)
        var startX = (width - total) / 2f
        val maxRight = width - gl.pillW - px(8.dp)
        if (startX + total > maxRight) startX = (maxRight - total).coerceAtLeast(px(16.dp))
        val cY = barH / 2f - gl.lineH * k / 2f
        val c1 = androidx.compose.ui.geometry.Offset(startX, cY)
        val c2 = androidx.compose.ui.geometry.Offset(startX + (gl.w1 + gl.space) * k, cY)
        val cIconX = startX + textW + px(8.dp)
        fun lerpO(a: androidx.compose.ui.geometry.Offset, b: androidx.compose.ui.geometry.Offset) = androidx.compose.ui.geometry.Offset(a.x + (b.x - a.x) * c, a.y + (b.y - a.y) * c)
        val p1 = lerpO(e1, c1); val p2 = lerpO(e2, c2)
        val sc = 1f + (k - 1f) * c
        val style = PageTitle.copy(fontSize = gl.fontSp.sp, color = cs.onSurface)
        Box(Modifier.semantics(mergeDescendants = true) { heading(); contentDescription = gl.text }.testTag("greeting")) {
            // the layer goes first so the test tag (and the screen reader) see where the word really is
            Text(gl.words[0], style = style, maxLines = 1, softWrap = false, modifier = Modifier
                .graphicsLayer { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f); translationX = p1.x; translationY = p1.y; scaleX = sc; scaleY = sc }
                .testTag("greet_word1"))
            Text(gl.words[1], style = style, maxLines = 1, softWrap = false, modifier = Modifier
                .graphicsLayer { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f); translationX = p2.x; translationY = p2.y; scaleX = sc; scaleY = sc }
                .testTag("greet_word2"))
            // the sun/moon belongs to the big greeting only: it shrinks and fades out as the greeting shrinks,
            // and is gone before the small title reaches the bar (it comes back when scrolled up)
            val iconA = (1f - c / 0.6f).coerceIn(0f, 1f)
            if (iconA > 0.01f) {
                val iconSize = iconBig + (iconSmall - iconBig) * c
                val iconX = eIconX + (cIconX - eIconX) * c
                val iconY = (row1Mid - iconBig / 2f) + ((barH / 2f - iconSmall / 2f) - (row1Mid - iconBig / 2f)) * c
                Box(Modifier.graphicsLayer { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f); translationX = iconX; translationY = iconY
                    val s2 = iconSize / iconBig; scaleX = s2; scaleY = s2; alpha = iconA }) { GreetingIcon() }
            }
        }
        // Search | Settings: fixed on the first row
        Box(Modifier.fillMaxWidth().height(with(d) { gl.row1H.toDp() }), contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.onSizeChanged { GreetPill.width(it.width.toFloat()) }) { actions() }
        }
    }
}

/** A small playful icon for the time of day, in a Pixel "cookie" shape, next to the greeting. */
@Composable
private fun GreetingIcon() {
    val h = GreetingClock.hour()
    val (icon, bg, fg) = when (h) {
        in 5..11 -> Triple(Icons.Rounded.WbSunny, androidx.compose.ui.graphics.Color(0xFFFFE08A), androidx.compose.ui.graphics.Color(0xFF7A4B00))
        in 12..16 -> Triple(Icons.Rounded.LightMode, androidx.compose.ui.graphics.Color(0xFFFFD49A), androidx.compose.ui.graphics.Color(0xFF7A3E00))
        in 17..21 -> Triple(Icons.Rounded.WbTwilight, androidx.compose.ui.graphics.Color(0xFFFFCFB0), androidx.compose.ui.graphics.Color(0xFF8A3A12))
        else -> Triple(Icons.Rounded.Bedtime, androidx.compose.ui.graphics.Color(0xFFCFD6FF), androidx.compose.ui.graphics.Color(0xFF26306B))
    }
    val spin by androidx.compose.animation.core.rememberInfiniteTransition(label = "gi").animateFloat(0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(24000, easing = androidx.compose.animation.core.LinearEasing)), label = "r")
    Box(Modifier.size(46.dp).testTag("greeting_icon"), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin }.clip(CookieShape(9, 0.08f)).background(bg))
        Icon(icon, null, tint = fg, modifier = Modifier.size(26.dp))
    }
}

/** Pixel's own loader: a shape that keeps changing form while it spins (Material 3 Expressive). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PixelLoader(size: androidx.compose.ui.unit.Dp) {
    ContainedLoadingIndicator(Modifier.size(size).testTag("pixel_loader"))
}

@Composable
/**
 * A "Made for you" card. Mixes (On repeat, Recently added…) show a cover mosaic of their top 4 songs; Liked songs and
 * Shuffle all show a blurred mosaic of their songs with their icon on top in a solid, contrasting circle.
 */
private fun MixCard(title: String, sub: String, icon: ImageVector?, tone: Int, songs: List<Song>, tag: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = listOf(cs.primaryContainer to cs.onPrimaryContainer, cs.secondaryContainer to cs.onSecondaryContainer, cs.tertiaryContainer to cs.onTertiaryContainer)[tone % 3]
    Column(Modifier.width(156.dp).clip(RoundedCornerShape(24.dp)).background(bg).clickable(onClick = onClick).padding(12.dp).testTag(tag)) {
        Box(Modifier.size(132.dp).clip(RoundedCornerShape(18.dp)).background(fg.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
            if (songs.isNotEmpty()) Box(if (icon != null) Modifier.blur(10.dp) else Modifier) { CoverMosaic(songs, 132.dp, 18.dp) }
            if (icon != null) Box(Modifier.size(58.dp).clip(androidx.compose.foundation.shape.CircleShape).background(fg).testTag("${tag}_icon"),
                contentAlignment = Alignment.Center) { Icon(icon, null, tint = bg, modifier = Modifier.size(30.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        Text(title, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Up to three covers fanned out (folder / playlist art). */
@Composable
fun CoverStack(songs: List<Song>, size: androidx.compose.ui.unit.Dp, gather: () -> Float = { 0f }) {
    val picks = songs.distinctBy { it.albumId }.take(3)
    Box(Modifier.size(size)) {
        if (picks.size >= 3) {
            // [gather] 0 = fanned out, 1 = the front cover alone, filling the whole square
            val side = size * 0.62f; val front = size * 0.64f
            Box(Modifier.align(Alignment.TopEnd).size(side).graphicsLayer { val g = gather(); alpha = (1f - 1.6f * g).coerceAtLeast(0f); val m = (size - side).toPx() / 2 * g; translationX = -m; translationY = m }) { Cover(picks[2], side, RoundedCornerShape(16.dp)) }
            Box(Modifier.align(Alignment.BottomStart).size(side).graphicsLayer { val g = gather(); alpha = (1f - 1.6f * g).coerceAtLeast(0f); val m = (size - side).toPx() / 2 * g; translationX = m; translationY = -m }) { Cover(picks[1], side, RoundedCornerShape(16.dp)) }
            Box(Modifier.align(Alignment.Center).size(front).graphicsLayer { alpha = (1f - 1.6f * gather()).coerceAtLeast(0f) }.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.background))
            Box(Modifier.align(Alignment.Center).graphicsLayer { val k = 1f + (size / (front - 6.dp) - 1f) * gather(); scaleX = k; scaleY = k }) { Cover(picks[0], front - 6.dp, RoundedCornerShape(16.dp)) }
        } else if (picks.isNotEmpty()) Cover(picks[0], size, RoundedCornerShape(20.dp))
        else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


/** The launcher icon drawn from its two vector layers. */
@Composable
fun AppIcon(size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 3))) {
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize().graphicsLayerScale(1.5f))
    }
}

private fun Modifier.graphicsLayerScale(s: Float) = this.then(Modifier.graphicsLayer { scaleX = s; scaleY = s })
