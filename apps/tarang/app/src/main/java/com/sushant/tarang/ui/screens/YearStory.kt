@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.Canvas
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sushant.tarang.data.*
import com.sushant.tarang.ui.LocalNav
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.components.Cover
import com.sushant.tarang.ui.theme.RoundTitle
import java.util.Calendar

/** Everything the "Your year in music" story shows (pure, unit-tested). */
data class YearStory(
    val year: Int, val totalMs: Long, val plays: Int, val topSongs: List<Pair<Song, Int>>, val topArtists: List<Pair<String, Long>>,
    val topMonth: Int?, val topMonthMs: Long, val partOfDay: String?,
)

/** The story appears once there are a few hours of listening in the year. */
const val YEAR_STORY_MIN_MS = 3L * 60 * 60 * 1000

private val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
fun monthName(m: Int) = MONTHS[m.coerceIn(0, 11)]

fun startOfYear(year: Int): Long = Calendar.getInstance().apply { clear(); set(year, Calendar.JANUARY, 1) }.timeInMillis

fun buildYearStory(rows: List<PlayEntity>, year: Int, byId: Map<Long, Song>): YearStory {
    val from = startOfYear(year); val to = startOfYear(year + 1)
    val inY = rows.filter { it.startedAt in from until to }
    val counted = inY.filter { it.counted }
    val topSongs = counted.groupingBy { it.songId }.eachCount().entries.sortedByDescending { it.value }
        .mapNotNull { e -> byId[e.key]?.let { it to e.value } }.take(5)
    val artistMs = HashMap<String, Long>()
    inY.forEach { p -> byId[p.songId]?.artists?.filter { it != UNKNOWN_ARTIST }?.forEach { a -> artistMs[a] = (artistMs[a] ?: 0) + p.listenedMs } }
    val months = LongArray(12); val parts = LongArray(4)
    val cal = Calendar.getInstance()
    inY.forEach {
        cal.timeInMillis = it.startedAt
        months[cal.get(Calendar.MONTH)] += it.listenedMs
        val h = cal.get(Calendar.HOUR_OF_DAY)
        parts[when (h) { in 5..11 -> 0; in 12..16 -> 1; in 17..20 -> 2; else -> 3 }] += it.listenedMs
    }
    val topMonth = months.indices.maxByOrNull { months[it] }?.takeIf { months[it] > 0 }
    val part = parts.indices.maxByOrNull { parts[it] }?.takeIf { parts[it] > 0 }?.let { listOf("Morning", "Afternoon", "Evening", "Night")[it] }
    return YearStory(year, inY.sumOf { it.listenedMs }, counted.size, topSongs,
        artistMs.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }, topMonth, topMonth?.let { months[it] } ?: 0L, part)
}

/** Stats → "Your 2026 in music": tap the right side for the next page, the left side to go back. */
@Composable
fun YearStoryScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val lib by vm.library.collectAsState()
    val year = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val rows by remember { vm.repo.dao.playsSince(startOfYear(year)) }.collectAsState(null)
    val story = remember(rows, lib) { rows?.let { buildYearStory(it, year, lib.byId) } }
    val cs = MaterialTheme.colorScheme
    var page by rememberSaveable { mutableIntStateOf(0) }
    val pages = 6
    BackHandler(page > 0) { page-- }
    val palette = listOf(cs.primaryContainer to cs.onPrimaryContainer, cs.tertiaryContainer to cs.onTertiaryContainer,
        cs.secondaryContainer to cs.onSecondaryContainer, cs.primary to cs.onPrimary, cs.tertiary to cs.onTertiary, cs.inverseSurface to cs.inverseOnSurface)
    val (bg, fg) = palette[page % palette.size]
    val bgAnim by androidx.compose.animation.animateColorAsState(bg, tween(400), label = "ybg")
    Box(Modifier.fillMaxSize().background(bgAnim).testTag("year_story")
        .pointerInput(Unit) {
            detectTapGestures { o -> if (o.x > size.width / 3f) { if (page < pages - 1) page++ } else if (page > 0) page-- }
        }) {
        // a soft, blurred collage of your top covers behind every page
        story?.let { st -> StoryCollage(st.topSongs.map { it.first }, fg) }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // story progress: one segment per page
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(pages) { i ->
                    Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(fg.copy(alpha = if (i <= page) 0.9f else 0.25f)))
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = nav::back, modifier = Modifier.testTag("story_close")) { Icon(Icons.Rounded.Close, "Close", tint = fg) }
                Spacer(Modifier.weight(1f))
                Text("${page + 1} of $pages", style = MaterialTheme.typography.labelLarge, color = fg.copy(alpha = 0.8f), modifier = Modifier.padding(end = 16.dp))
            }
            if (story == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = fg) }; return@Column }
            AnimatedContent(page, Modifier.fillMaxSize().semantics { contentDescription = "Page ${page + 1} of $pages. Tap the right side for the next page." },
                transitionSpec = { (fadeIn(tween(300)) + scaleIn(tween(300), 0.94f)) togetherWith fadeOut(tween(180)) }, label = "story") { pg ->
                Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 12.dp).testTag("story_page_$pg"), verticalArrangement = Arrangement.Center) {
                    when (pg) {
                        0 -> {
                            Big("Your $year", fg)
                            Spacer(Modifier.height(12.dp))
                            Small("in music", fg)
                            Spacer(Modifier.height(40.dp))
                            Small("You listened for", fg)
                            // the hours count up when the page opens
                            val k = remember { androidx.compose.animation.core.Animatable(0f) }
                            LaunchedEffect(Unit) { k.animateTo(1f, tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
                            Text(formatListen((story.totalMs * k.value).toLong()), style = RoundTitle, fontSize = 52.sp, lineHeight = 58.sp, color = fg, fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.testTag("story_hours"))
                            Small(plural(story.plays, "play"), fg)
                        }
                        1 -> {
                            Small("Your top songs", fg)
                            Spacer(Modifier.height(16.dp))
                            story.topSongs.forEachIndexed { i, (s, n) ->
                                Row(Modifier.fillMaxWidth().slideInAt(i).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${i + 1}", style = RoundTitle, fontSize = 28.sp, color = fg, modifier = Modifier.width(36.dp))
                                    Cover(s, 52.dp, RoundedCornerShape(14.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(s.title, color = fg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${s.artist} · ${plural(n, "play")}", color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            if (story.topSongs.isEmpty()) Small("Songs count after 30 seconds of listening.", fg)
                        }
                        2 -> {
                            Small("Your top artists", fg)
                            Spacer(Modifier.height(16.dp))
                            story.topArtists.forEachIndexed { i, (a, ms) ->
                                Row(Modifier.fillMaxWidth().slideInAt(i).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${i + 1}", style = RoundTitle, fontSize = 28.sp, color = fg, modifier = Modifier.width(36.dp))
                                    ArtistAvatar(a, 48.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(a, color = fg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(formatListen(ms), color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            if (story.topArtists.isEmpty()) Small("Artists appear when your songs have artist details.", fg)
                        }
                        3 -> {
                            Small("Your biggest month", fg)
                            Spacer(Modifier.height(12.dp))
                            Big(story.topMonth?.let { monthName(it) } ?: "—", fg)
                            Spacer(Modifier.height(12.dp))
                            if (story.topMonth != null) Small("${formatListen(story.topMonthMs)} of music", fg)
                        }
                        4 -> {
                            Small("Your favourite time to listen", fg)
                            Spacer(Modifier.height(16.dp))
                            Icon(when (story.partOfDay) { "Morning" -> Icons.Rounded.WbSunny; "Afternoon" -> Icons.Rounded.LightMode; "Evening" -> Icons.Rounded.WbTwilight; else -> Icons.Rounded.Bedtime },
                                null, tint = fg, modifier = Modifier.size(72.dp))
                            Spacer(Modifier.height(12.dp))
                            Big(story.partOfDay ?: "—", fg)
                        }
                        else -> {
                            // trophy page (a short burst of confetti falls over it, drawn above the page)
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(120.dp).clip(CircleShape).background(fg.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.EmojiEvents, null, tint = fg, modifier = Modifier.size(72.dp))
                                }
                                Spacer(Modifier.height(20.dp))
                                Text("Your $year in music", style = RoundTitle, fontSize = 30.sp, color = fg, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(16.dp))
                                Trophy("Listened", formatListen(story.totalMs), fg)
                                story.topSongs.firstOrNull()?.let { Trophy("Top song", it.first.title, fg) }
                                story.topArtists.firstOrNull()?.let { Trophy("Top artist", it.first, fg) }
                                story.topMonth?.let { Trophy("Top month", monthName(it), fg) }
                                story.partOfDay?.let { Trophy("Favourite time", it, fg) }
                                Spacer(Modifier.height(20.dp))
                                Box(Modifier.size(44.dp).clip(CircleShape).background(fg.copy(alpha = 0.15f))
                                    .clickable(onClickLabel = "Share my year") {
                                        val text = buildString {
                                            append("My $year in music on Tarang\n")
                                            append("Listened: ${formatListen(story.totalMs)}\n")
                                            story.topSongs.firstOrNull()?.let { append("Top song: ${it.first.title} — ${it.first.artist}\n") }
                                            story.topArtists.firstOrNull()?.let { append("Top artist: ${it.first}\n") }
                                            story.topMonth?.let { append("Top month: ${monthName(it)}\n") }
                                        }
                                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share my year"))
                                    }.semantics { contentDescription = "Share my year" }.testTag("story_share"), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Share, null, tint = fg, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (story != null && page == pages - 1) Confetti(fg)
    }
}

@Composable private fun Big(text: String, c: Color) =
    Text(text, style = RoundTitle, fontSize = 44.sp, lineHeight = 50.sp, color = c, fontWeight = FontWeight.ExtraBold)

@Composable private fun Small(text: String, c: Color) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = c.copy(alpha = 0.85f))

@Composable private fun Trophy(label: String, value: String, c: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp)).background(c.copy(alpha = 0.1f)).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(label, color = c.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, color = c, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.4f), textAlign = TextAlign.End)
    }
}


/** Rows slide in from the right one after another (a short delay each) when a page opens. */
@Composable
private fun Modifier.slideInAt(i: Int): Modifier {
    val k = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(90L * i); k.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 300f)) }
    return this.graphicsLayer { translationX = (1f - k.value) * 160f * density; alpha = k.value.coerceIn(0f, 1f) }
}

/** Your top covers as a big, soft, blurred collage behind the story (blur needs Android 12+; older phones just see it faint). */
@Composable
private fun StoryCollage(songs: List<com.sushant.tarang.data.Song>, fg: Color) {
    if (songs.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize().testTag("story_collage")) {
        val side = maxOf(maxWidth, maxHeight)
        Box(Modifier.requiredSize(side).align(Alignment.Center).graphicsLayer { alpha = 0.28f }.blur(48.dp)) { CoverMosaic(songs, side, 0.dp) }
    }
}

/** A short burst of confetti in the page's colours (falls once; nothing with "Remove animations"). */
@Composable
private fun Confetti(fg: Color) {
    val t = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(2600, easing = androidx.compose.animation.core.LinearEasing)) }
    if (t.value >= 1f) return
    val cs = MaterialTheme.colorScheme
    val cols = listOf(fg, cs.primary, cs.tertiary, cs.secondary, cs.primaryContainer)
    val bits = remember { List(70) { i -> val r = java.util.Random(i * 7919L); floatArrayOf(r.nextFloat(), r.nextFloat() * 0.35f, 0.6f + r.nextFloat() * 0.8f, r.nextFloat() * 360f, (r.nextFloat() - 0.5f) * 0.3f) } }
    Canvas(Modifier.fillMaxSize().testTag("story_confetti")) {
        val p = t.value
        bits.forEachIndexed { i, b ->
            val x = size.width * (b[0] + b[4] * p)
            val y = size.height * (-0.1f + (b[1] + b[2] * p) * 1.1f)
            rotate(b[3] + p * 540f * (if (i % 2 == 0) 1 else -1), androidx.compose.ui.geometry.Offset(x, y)) {
                drawRect(cols[i % cols.size].copy(alpha = (1f - p).coerceIn(0f, 1f)), topLeft = androidx.compose.ui.geometry.Offset(x - 6f, y - 3f),
                    size = androidx.compose.ui.geometry.Size(12f, 6f))
            }
        }
    }
}
