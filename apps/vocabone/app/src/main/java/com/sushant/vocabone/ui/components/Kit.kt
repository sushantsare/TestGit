@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sushant.vocabone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import com.sushant.vocabone.R
import com.sushant.vocabone.data.WordFull
import com.sushant.vocabone.ui.theme.LocalSpacing

/** Standard top bar: navigation icon (back or close), title, actions. */
@Composable
fun VTopBar(title: String, navIcon: Int = R.drawable.ic_arrow_back, navLabel: Int = R.string.back, onNav: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onNav != null) IconButton(onClick = onNav, modifier = Modifier.testTag("back")) { Icon(painterResource(navIcon), stringResource(navLabel)) }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

/** Big tab title (Practice, Progress, Settings). */
@Composable
fun TabTitle(text: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Text(text, style = MaterialTheme.typography.headlineLarge, modifier = modifier.padding(start = sp.xl - sp.xs, top = sp.m, bottom = sp.xs).semantics { heading() })
}

/** Section label in primary (e.g. "Questions", "Appearance"). */
@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = sp.xs, top = sp.l + sp.xxs, bottom = sp.s).semantics { heading() },
    )
}

/** Caption in caps (SYNONYMS / ANTONYMS). */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    val sp = LocalSpacing.current
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.padding(top = sp.m + sp.xxs, bottom = sp.s - sp.xxs))
}

/** Places children in one line and drops the ones that don't fit (whole chips, never clipped). */
@Composable
fun FitRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val gap = LocalSpacing.current.xs
    Layout(content, modifier) { measurables, c ->
        val g = gap.roundToPx()
        val ps = measurables.map { it.measure(c.copy(minWidth = 0)) }
        var x = 0
        var h = 0
        val shown = mutableListOf<Pair<androidx.compose.ui.layout.Placeable, Int>>()
        for (p in ps) {
            if (x + p.width > c.maxWidth) break
            shown += p to x
            x += p.width + g
            h = maxOf(h, p.height)
        }
        layout(c.maxWidth, h) { shown.forEach { (p, px) -> p.placeRelative(px, 0) } }
    }
}

/** One A–Z list row: word + POS, one-line meaning, then 2 synonym + 1–2 antonym chips (or the pending tag). */
@Composable
fun WordRowContent(w: WordFull) {
    val sp = LocalSpacing.current
    Row(verticalAlignment = Alignment.Bottom) {
        Text(w.word.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (w.firstPos.isNotBlank()) {
            Spacer(Modifier.width(sp.s - sp.xxs))
            Text(posShort(w.firstPos), style = MaterialTheme.typography.labelMedium.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.primary)
        }
    }
    if (w.firstDefinition.isNotBlank()) {
        Text(w.firstDefinition, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = sp.xxs))
    }
    if (w.word.pendingAutofill) {
        Spacer(Modifier.height(sp.s))
        Text(
            stringResource(R.string.details_pending), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = sp.s, vertical = sp.xxs),
        )
    } else if (w.synonyms.isNotEmpty() || w.antonyms.isNotEmpty()) {
        Spacer(Modifier.height(sp.s))
        FitRow(Modifier.fillMaxWidth()) {
            w.synonyms.take(2).forEach { RelationChip(it, Relation.SYN) }
            w.antonyms.take(2).forEach { RelationChip(it, Relation.ANT) }
        }
    }
}

fun posShort(pos: String): String = when (pos.lowercase()) {
    "noun" -> "n.";
    "verb" -> "v.";
    "adjective" -> "adj.";
    "adverb" -> "adv.";
    "preposition" -> "prep."
    "conjunction" -> "conj.";
    "pronoun" -> "pron.";
    "interjection" -> "interj.";
    "phrase" -> "phr.";
    else -> pos
}

/** Wrapping chip list for the word page and editor. */
@Composable
fun ChipWrap(content: @Composable () -> Unit) {
    val sp = LocalSpacing.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.s - sp.xxs), verticalArrangement = Arrangement.spacedBy(sp.s - sp.xxs)) { content() }
}

/** Filter chip without a checkmark: selection changes colour only, so width and padding never change. */
@Composable
fun PlainFilterChip(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) }, modifier = Modifier.testTag(tag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    )
}

/** Sticky bottom call-to-action (one filled button). */
@Composable
fun BottomCta(text: String, icon: Int? = null, tag: String, enabled: Boolean = true, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = sp.l, vertical = sp.m)) {
        Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = sp.xxxl + sp.s).testTag(tag)) {
            if (icon != null) { Icon(painterResource(icon), null)
                Spacer(Modifier.width(sp.s)) }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Grouped list section helper. */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.groupGap), content = content)
}

/** Leading icon in a 40dp tonal circle (only where the icon names a mode). */
@Composable
fun LeadIcon(icon: Int) {
    Box(
        Modifier.size(LocalSpacing.current.xxl + LocalSpacing.current.s).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
}

/** A row inside a [GroupedItem]: lead, texts, trailing. */
@Composable
fun ItemRow(title: String, subtitle: String? = null, lead: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    val sp = LocalSpacing.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = sp.listRowMin - sp.xl)) {
        if (lead != null) { lead()
            Spacer(Modifier.width(sp.l - sp.xxs)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) { Spacer(Modifier.width(sp.m))
            trailing() }
    }
}

/** Three stat tiles in a grouped row. */
@Composable
fun StatTiles(items: List<Pair<String, String>>, colors: List<androidx.compose.ui.graphics.Color?> = emptyList()) {
    val sp = LocalSpacing.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.groupGap)) {
        items.forEachIndexed { i, (v, l) ->
            val shape = when (i) {
                0 -> androidx.compose.foundation.shape.RoundedCornerShape(topStart = sp.l + sp.xs, bottomStart = sp.l + sp.xs, topEnd = sp.xs, bottomEnd = sp.xs)
                items.lastIndex -> androidx.compose.foundation.shape.RoundedCornerShape(topStart = sp.xs, bottomStart = sp.xs, topEnd = sp.l + sp.xs, bottomEnd = sp.l + sp.xs)
                else -> androidx.compose.foundation.shape.RoundedCornerShape(sp.xs)
            }
            Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(vertical = sp.m + sp.xxs, horizontal = sp.s), horizontalAlignment = Alignment.CenterHorizontally) {
                    // three tiles share one row: number and label shrink to fit (FitText) instead of being cut off
                    FitText(v, style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold), color = colors.getOrNull(i) ?: MaterialTheme.colorScheme.onSurface)
                    FitText(l, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

val NoPadding = PaddingValues()
