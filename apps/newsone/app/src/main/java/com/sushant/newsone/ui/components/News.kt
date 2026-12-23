@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.sushant.newsone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.net.toUri
import com.sushant.newsone.R
import com.sushant.newsone.data.Item
import com.sushant.newsone.data.Keep
import com.sushant.newsone.ui.theme.Dimens
import com.sushant.newsone.ui.theme.LocalSemanticColors
import com.sushant.newsone.ui.theme.LocalSpacing
import com.sushant.newsone.ui.theme.OneLinerCardShape
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val shortFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

fun shortDate(day: Long): String = LocalDate.ofEpochDay(day).format(shortFmt)

/** "Today · Sat 12 Dec", "Yesterday · Fri 11 Dec", or "Thu 10 Dec". */
@Composable
fun dayLabel(day: Long, today: Long): String {
    val d = LocalDate.ofEpochDay(day).format(dayFmt)
    return when (day) {
        today -> stringResource(R.string.day_today, d)
        today - 1 -> stringResource(R.string.day_yesterday, d)
        else -> d
    }
}

/** "8:00 PM" for minutes of the day. */
fun timeLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return String.format(Locale.ENGLISH, "%d:%02d %s", h12, m, if (h < 12) "AM" else "PM")
}

/** "7:02 AM" for a timestamp today, "11 Dec" before. */
fun stampLabel(ms: Long): String {
    if (ms <= 0) return ""
    val z = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
    return if (z.toLocalDate() == LocalDate.now()) timeLabel(z.hour * 60 + z.minute) else z.toLocalDate().format(shortFmt)
}

@Composable
fun keepLabel(k: Keep, customDays: Int): String = when (k) {
    Keep.M3 -> stringResource(R.string.keep_3m)
    Keep.M6 -> stringResource(R.string.keep_6m)
    Keep.Y1 -> stringResource(R.string.keep_1y)
    Keep.FOREVER -> stringResource(R.string.keep_forever)
    Keep.CUSTOM -> pluralStringResource(R.plurals.keep_custom_days, customDays, customDays)
}

@Composable
fun topicColor(topic: String): Color = LocalSemanticColors.current.topic[topic] ?: MaterialTheme.colorScheme.primary

@Composable
fun TopicDot(topic: String, modifier: Modifier = Modifier) {
    Box(modifier.size(LocalSpacing.current.topicDot).clip(CircleShape).background(topicColor(topic)))
}

/** Topic tag (tertiary container), e.g. on the flashcard. */
@Composable
fun TopicTag(topic: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Text(
        topic, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier.clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = sp.s, vertical = sp.xxs),
    )
}

/** Date heading: "Today · Sat 12 Dec" in primary + "48 items". */
@Composable
fun DayHeader(day: Long, today: Long, count: Int, extra: String? = null) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().padding(start = sp.s, end = sp.s, top = sp.l, bottom = sp.s), verticalAlignment = Alignment.Bottom) {
        Text(dayLabel(day, today), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).semantics { heading() })
        Text(extra ?: pluralStringResource(R.plurals.items_count, count, count), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A day's one-liners in one card: topic dot + text, 1dp dividers, read rows dimmed (the Home signature element). */
@Composable
fun OneLinerCard(items: List<Item>, onOpen: (Item) -> Unit, onLong: ((Item) -> Unit)? = null, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    Surface(shape = OneLinerCardShape, color = cs.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = sp.l, vertical = sp.xs)) {
            items.forEachIndexed { i, it ->
                if (i > 0) HorizontalDivider(color = cs.surfaceContainerHighest)
                val topic = it.firstTopic
                Row(
                    Modifier.fillMaxWidth().heightIn(min = sp.oneLinerRowMin)
                        .combinedClickable(onClick = { onOpen(it) }, onLongClick = onLong?.let { f -> { f(it) } })
                        .padding(vertical = sp.m).semantics(mergeDescendants = true) { contentDescription = "$topic. ${it.oneLiner}" }
                        .testTag("row_${it.id}"),
                    verticalAlignment = Alignment.Top,
                ) {
                    TopicDot(topic, Modifier.padding(top = sp.xs + sp.xxs))
                    Spacer(Modifier.width(sp.m))
                    Text(
                        it.oneLiner, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = if (it.read) cs.onSurfaceVariant.copy(alpha = 0.62f) else cs.onSurface,
                        maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    if (it.bookmarked) {
                        Spacer(Modifier.width(sp.s))
                        Icon(painterResource(R.drawable.ic_bookmark_filled), stringResource(R.string.bookmark), tint = cs.primary, modifier = Modifier.size(Dimens.iconSmall))
                    }
                }
            }
        }
    }
}

/** Boxes in the reader / results: icon + primary title + content (Key facts, Static GK, Why). */
@Composable
fun InfoBox(icon: Int, title: String, modifier: Modifier = Modifier, tag: String = "", content: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSpacing.current
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth().then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier)) {
        Column(Modifier.padding(horizontal = sp.l, vertical = sp.m + sp.xxs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Dimens.iconSmall))
                Spacer(Modifier.width(sp.s - sp.xxs))
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
            }
            Spacer(Modifier.height(sp.s - sp.xxs))
            content()
        }
    }
}

@Composable
fun Bullets(lines: List<String>) {
    val sp = LocalSpacing.current
    lines.forEach { l ->
        Row(Modifier.padding(vertical = sp.xxs)) {
            Text("•", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(sp.s))
            Text(l, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Hero card (primaryContainer, 28dp): Today's quiz, Flashcards, one-liner hero. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, tag: String = "", content: @Composable ColumnScope.() -> Unit) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraLarge, color = cs.primaryContainer, contentColor = cs.onPrimaryContainer,
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier),
    ) { Column(Modifier.padding(sp.l + sp.xxs), content = content) }
}

/** A quiz/revise tile: icon, bold title, small meta. */
@Composable
fun Tile(icon: Int, title: String, meta: String, modifier: Modifier = Modifier, tag: String, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onClick).testTag(tag)) {
        Column(Modifier.fillMaxWidth().heightIn(min = sp.xxxl * 2 + sp.l).padding(sp.l), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
            Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(sp.xs))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Topic accuracy bar: name · track · percent. */
@Composable
fun BarRow(name: String, pct: Int) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth().padding(vertical = sp.xs).semantics(mergeDescendants = true) { contentDescription = "$name $pct%" }, verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(sp.xxxl * 2 + sp.l), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).height(sp.barHeight).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(pct.coerceIn(0, 100) / 100f).fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
        Text("$pct%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(sp.xxxl).padding(start = sp.s))
    }
}

/** Results score ring (the Results signature element). */
@Composable
fun ScoreRing(fraction: Float, big: String, small: String) {
    val sp = LocalSpacing.current
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = MaterialTheme.colorScheme.primary
    Box(Modifier.size(sp.scoreRing).semantics(mergeDescendants = true) { contentDescription = "$big $small" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = sp.scoreStroke.toPx()
            drawArc(track, 0f, 360f, false, style = Stroke(w))
            drawArc(fill, -90f, 360f * fraction.coerceIn(0f, 1f), false, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(big, style = MaterialTheme.typography.displaySmall)
            Text(small, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A simple accuracy line (Stats). */
@Composable
fun TrendLine(points: List<Float>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme.primary
    val sp = LocalSpacing.current
    Canvas(modifier.fillMaxWidth().height(sp.trendHeight)) {
        if (points.size < 2) return@Canvas
        val step = size.width / (points.size - 1)
        val w = sp.xs.toPx()
        for (i in 1 until points.size) {
            val a = Offset((i - 1) * step, size.height * (1f - points[i - 1].coerceIn(0f, 1f)))
            val b = Offset(i * step, size.height * (1f - points[i].coerceIn(0f, 1f)))
            drawLine(c, a, b, w, StrokeCap.Round)
        }
    }
}

/** Opens a link in the browser (Open original). */
@Composable
fun rememberOpenUrl(): (String) -> Unit {
    val ctx = LocalContext.current
    return { url -> runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, url.toUri()).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}
