package com.sushant.chatone.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.sushant.chatone.R
import com.sushant.chatone.ui.theme.Dimens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs

/** Round avatar: the person's initials on a colour picked from their id (theme containers only). */
@Composable
fun Avatar(name: String, seed: String, size: Dp = Dimens.avatar, group: Boolean = false, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val pairs: List<Pair<Color, Color>> = listOf(
        cs.primaryContainer to cs.onPrimaryContainer,
        cs.secondaryContainer to cs.onSecondaryContainer,
        cs.tertiaryContainer to cs.onTertiaryContainer,
        cs.surfaceContainerHighest to cs.onSurface,
    )
    val (bg, fg) = pairs[abs(seed.hashCode()) % pairs.size]
    Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        if (group) {
            Icon(Icons.Outlined.Groups, null, tint = fg, modifier = Modifier.size(size / 2))
        } else {
            Text(
                initials(name), color = fg,
                style = if (size >= Dimens.avatarLarge) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
            )
        }
    }
}

fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/** Chat list time: today → clock time, this week → weekday, older → short date. */
@Composable
fun listTime(ms: Long): String {
    if (ms <= 0) return ""
    val ctx = LocalContext.current
    val zone = ZoneId.systemDefault()
    val d = Instant.ofEpochMilli(ms).atZone(zone)
    val today = LocalDate.now(zone)
    return when {
        d.toLocalDate() == today -> DateFormat.getTimeFormat(ctx).format(java.util.Date(ms))
        d.toLocalDate() == today.minusDays(1) -> ctx.getString(R.string.yesterday)
        d.toLocalDate().isAfter(today.minusDays(7)) -> d.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        else -> d.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }
}

@Composable
fun clockTime(ms: Long): String = DateFormat.getTimeFormat(LocalContext.current).format(java.util.Date(ms))

/** Date chip text inside a chat. */
@Composable
fun dayLabel(ms: Long): String {
    val ctx = LocalContext.current
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (day) {
        today -> ctx.getString(R.string.today)
        today.minusDays(1) -> ctx.getString(R.string.yesterday)
        else -> day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
}

fun sameDay(a: Long, b: Long): Boolean {
    val z = ZoneId.systemDefault()
    return Instant.ofEpochMilli(a).atZone(z).toLocalDate() == Instant.ofEpochMilli(b).atZone(z).toLocalDate()
}

/** "online" when seen in the last 90 s (the app ticks every 45 s while open). */
fun isOnline(lastSeen: Long, now: Long = System.currentTimeMillis()) = lastSeen > 0 && now - lastSeen < 90_000

@Composable
fun lastSeenText(lastSeen: Long): String {
    val ctx = LocalContext.current
    if (lastSeen <= 0) return ""
    if (isOnline(lastSeen)) return ctx.getString(R.string.online)
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(lastSeen).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    val time = DateFormat.getTimeFormat(ctx).format(java.util.Date(lastSeen))
    return when (day) {
        today -> ctx.getString(R.string.last_seen_today, time)
        today.minusDays(1) -> ctx.getString(R.string.last_seen_yesterday, time)
        else -> ctx.getString(R.string.last_seen_on, day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())))
    }
}
