@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.sushant.newsone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.sushant.newsone.R
import com.sushant.newsone.data.Item
import com.sushant.newsone.data.Mcq
import com.sushant.newsone.data.ReaderFont
import com.sushant.newsone.data.Sources
import com.sushant.newsone.data.StaticGk
import com.sushant.newsone.ui.AppVm
import com.sushant.newsone.ui.LocalNav
import com.sushant.newsone.ui.LocalSnack
import com.sushant.newsone.ui.components.Bullets
import com.sushant.newsone.ui.components.HeroCard
import com.sushant.newsone.ui.components.InfoBox
import com.sushant.newsone.ui.components.SegmentRow
import com.sushant.newsone.ui.components.dayLabel
import com.sushant.newsone.ui.components.rememberHaptics
import com.sushant.newsone.ui.components.rememberOpenUrl
import com.sushant.newsone.ui.theme.Dimens
import com.sushant.newsone.ui.theme.LocalSemanticColors
import com.sushant.newsone.ui.theme.LocalSpacing
import com.sushant.newsone.ui.theme.readerStyle
import java.io.File

private val SCALES = listOf(0.9f, 1f, 1.15f, 1.3f)
private val SPACINGS = listOf(1.4f, 1.6f, 1.85f)

/** The full note. Swipe left/right moves to the next/previous item of the same day. */
@Composable
fun ReaderScreen(vm: AppVm, id: Long) {
    val nav = LocalNav.current
    val sp = LocalSpacing.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val ids by produceState(listOf(id), id) {
        val first = vm.repo.item(id)
        value = if (first == null) listOf(id) else vm.repo.dayIds(first.day).ifEmpty { listOf(id) }
    }
    val start = ids.indexOf(id).coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = start) { ids.size }
    LaunchedEffect(ids) { if (pager.currentPage != start) pager.scrollToPage(start) }
    val current = ids.getOrNull(pager.currentPage) ?: id
    val item by remember(current) { vm.repo.observeItem(current) }.collectAsStateWithLifecycle(null)
    var textSheet by rememberSaveable { mutableStateOf(false) }
    var noteSheet by rememberSaveable { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(s.keepScreenOn) {
        view.keepScreenOn = s.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(item?.id) { item?.let { vm.markRead(it) } }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = sp.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }, modifier = Modifier.testTag("back")) { Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.cd_back)) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { textSheet = true }, modifier = Modifier.testTag("reader_text")) { Icon(painterResource(R.drawable.ic_format_size), stringResource(R.string.text_settings)) }
            IconButton(onClick = { noteSheet = true }, modifier = Modifier.testTag("reader_note")) { Icon(painterResource(R.drawable.ic_edit_note), stringResource(R.string.add_note)) }
            val bm = item?.bookmarked == true
            IconButton(onClick = { item?.let { vm.setBookmark(it.id, !bm) } }, modifier = Modifier.testTag("reader_bookmark")) {
                Icon(painterResource(if (bm) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark), stringResource(if (bm) R.string.cd_bookmarked else R.string.bookmark), tint = if (bm) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalPager(pager, modifier = Modifier.weight(1f).testTag("reader_pager"), key = { ids[it] }) { page ->
            val pid = ids[page]
            val entry by remember(pid) { vm.repo.observeItem(pid) }.collectAsStateWithLifecycle(null)
            val shown = entry
            if (shown != null) Note(vm, shown, s.readerScale, s.readerSpacing, s.readerFont) else Box(Modifier.fillMaxSize())
        }
    }

    val cur = item
    if (textSheet) TextSheet(vm, s.readerScale, s.readerSpacing, s.readerFont, s.keepScreenOn) { textSheet = false }
    if (noteSheet && cur != null) NoteSheet(vm, cur) { noteSheet = false }
}

@Composable
private fun Note(vm: AppVm, item: Item, scale: Float, spacing: Float, font: ReaderFont) {
    val sp = LocalSpacing.current
    val cs = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val openUrl = rememberOpenUrl()
    val today by vm.todayFlow.collectAsStateWithLifecycle()
    val linked by produceState(emptyList<Mcq>(), item.id) { value = vm.repo.linkedMcqs(item.id) }
    // saved images are checked off the main thread (no disk reads while composing)
    val images by produceState(emptyList<String>(), item.images) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { item.images.split('\n').filter { it.isNotBlank() && File(it).exists() } }
    }
    val gk = remember(item.id) { StaticGk.forText(item.title + " " + item.body.take(800)) }
    val highlights = remember(item.highlights) { item.highlights.split('\n').filter { it.isNotBlank() }.toSet() }
    val family = if (font == ReaderFont.SERIF) FontFamily.Serif else MaterialTheme.typography.bodyLarge.fontFamily
    val body = MaterialTheme.typography.bodyLarge.readerStyle(scale, spacing, family)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = sp.readerMargin).navigationBarsPadding()) {
        HeroCard(tag = "reader_hero") {
            Text(stringResource(R.string.one_liner_caption), style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(sp.s - sp.xxs))
            Text(item.oneLiner, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
            Spacer(Modifier.height(sp.m))
            val from = stringResource(R.string.from_source, Sources.name(item.sourceId))
            val also = if (item.alsoOn.isNotBlank()) " · " + stringResource(R.string.also_on, item.alsoOn.replace(",", ", ")) else ""
            Text("${item.topicList.joinToString(", ")} · ${dayLabel(item.day, today)} · $from$also", style = MaterialTheme.typography.labelMedium)
            if (!item.url.contains("example.org") && item.url.startsWith("http")) {
                TextButton(onClick = { openUrl(item.url.substringBefore('#')) }, modifier = Modifier.testTag("open_original")) {
                    Icon(painterResource(R.drawable.ic_open_in_new), null, tint = cs.onPrimaryContainer)
                    Spacer(Modifier.padding(start = sp.xs))
                    Text(stringResource(R.string.open_original), color = cs.onPrimaryContainer)
                }
            }
        }
        val facts = item.facts.split('\n').filter { it.isNotBlank() }
        if (facts.size >= 2) {
            Spacer(Modifier.height(sp.s + sp.xxs))
            InfoBox(R.drawable.ic_format_list_bulleted, stringResource(R.string.key_facts), tag = "key_facts") { Bullets(facts) }
        }
        if (item.note.isNotBlank()) {
            Spacer(Modifier.height(sp.s + sp.xxs))
            InfoBox(R.drawable.ic_edit_note, stringResource(R.string.my_note)) { Text(item.note, style = body) }
        }
        if (!item.oneLinerOnly && item.body.isNotBlank()) {
            Text(stringResource(R.string.full_note), style = MaterialTheme.typography.titleMedium, color = cs.primary, modifier = Modifier.padding(top = sp.l, bottom = sp.s))
            images.forEach { path ->
                AsyncImage(
                    model = File(path), contentDescription = stringResource(R.string.cd_news_image), contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(sp.imageHeight).clip(MaterialTheme.shapes.large).padding(bottom = sp.s),
                )
            }
            item.body.split("\n\n").filter { it.isNotBlank() }.forEach { para ->
                val on = para in highlights
                Text(
                    para, style = body,
                    modifier = Modifier.fillMaxWidth().padding(bottom = sp.m)
                        .then(if (on) Modifier.clip(MaterialTheme.shapes.extraSmall).background(cs.tertiaryContainer) else Modifier)
                        .combinedClickable(onClick = {}, onLongClick = {
                            haptics.longPress()
                            if (on) vm.removeHighlight(item, para) else vm.addHighlight(item, para)
                        }),
                    color = if (on) cs.onTertiaryContainer else cs.onSurface,
                )
            }
            Text(stringResource(R.string.highlight_hint), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(bottom = sp.s))
        }
        if (gk.isNotEmpty()) {
            Spacer(Modifier.height(sp.s + sp.xxs))
            InfoBox(R.drawable.ic_lightbulb_filled, stringResource(R.string.static_gk), tag = "static_gk") { Bullets(gk) }
        }
        linked.firstOrNull()?.let { m ->
            Spacer(Modifier.height(sp.s + sp.xxs))
            LinkedQuestion(m)
        }
        Spacer(Modifier.height(sp.xl))
    }
}

/** The related MCQ: tap an option to see right/wrong in place. */
@Composable
private fun LinkedQuestion(m: Mcq) {
    val sp = LocalSpacing.current
    val sem = LocalSemanticColors.current
    val cs = MaterialTheme.colorScheme
    var picked by rememberSaveable(m.id) { mutableIntStateOf(-1) }
    InfoBox(R.drawable.ic_quiz_filled, stringResource(R.string.linked_question), tag = "linked_mcq") {
        Text(m.question, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = sp.s))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(sp.s), verticalArrangement = Arrangement.spacedBy(sp.s)) {
            m.optionList.forEachIndexed { i, o ->
                val state = when {
                    picked < 0 -> 0
                    i == m.answer -> 1
                    i == picked -> 2
                    else -> 0
                }
                AssistChip(
                    onClick = { if (picked < 0) picked = i }, label = { Text(o) },
                    colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                        containerColor = when (state) { 1 -> sem.correctContainer;
                            2 -> cs.errorContainer;
                            else -> cs.surfaceContainerHighest },
                        labelColor = when (state) { 1 -> sem.onCorrectContainer;
                            2 -> cs.onErrorContainer;
                            else -> cs.onSurface },
                    ),
                    border = null, modifier = Modifier.testTag("linked_opt_$i"),
                )
            }
        }
    }
}

@Composable
private fun TextSheet(vm: AppVm, scale: Float, spacing: Float, font: ReaderFont, screenOn: Boolean, onDismiss: () -> Unit) {
    val sp = LocalSpacing.current
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("text_sheet")) {
        Column(Modifier.padding(horizontal = sp.xl).padding(bottom = sp.xl)) {
            Text(stringResource(R.string.reader_text), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.text_size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.l, bottom = sp.s))
            SegmentRow(listOf("A−", "A", "A+", "A++"), SCALES.indexOfFirst { it >= scale - 0.01f }.coerceAtLeast(0), "text_size") { vm.setReader(SCALES[it], spacing, font, screenOn) }
            Text(stringResource(R.string.line_spacing), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.l, bottom = sp.s))
            SegmentRow(listOf(stringResource(R.string.spacing_tight), stringResource(R.string.spacing_normal), stringResource(R.string.spacing_loose)), SPACINGS.indexOfFirst { it >= spacing - 0.01f }.coerceAtLeast(0), "line_spacing") { vm.setReader(scale, SPACINGS[it], font, screenOn) }
            Text(stringResource(R.string.font), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = sp.l, bottom = sp.s))
            SegmentRow(listOf(stringResource(R.string.font_sans), stringResource(R.string.font_serif)), font.ordinal, "reader_font") { vm.setReader(scale, spacing, ReaderFont.entries[it], screenOn) }
            Row(
                Modifier.fillMaxWidth().padding(top = sp.l).clip(MaterialTheme.shapes.medium).clickable { vm.setReader(scale, spacing, font, !screenOn) }.padding(vertical = sp.m).testTag("keep_screen_on"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.keep_screen_on), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(screenOn, null)
            }
        }
    }
}

@Composable
private fun NoteSheet(vm: AppVm, item: Item, onDismiss: () -> Unit) {
    val sp = LocalSpacing.current
    val snack = LocalSnack.current
    val saved = stringResource(R.string.note_saved)
    var text by rememberSaveable(item.id) { mutableStateOf(item.note) }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("note_sheet")) {
        Column(Modifier.padding(horizontal = sp.xl).padding(bottom = sp.xl)) {
            Text(stringResource(R.string.my_note), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(sp.m))
            OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth().testTag("note_field"), minLines = 3, placeholder = { Text(stringResource(R.string.note_hint)) })
            Row(Modifier.fillMaxWidth().padding(top = sp.m), horizontalArrangement = Arrangement.End) {
                if (item.note.isNotBlank()) {
                    TextButton(onClick = {
                        vm.setNote(item.id, "")
                        onDismiss()
                    }) { Text(stringResource(R.string.delete_note)) }
                }
                Spacer(Modifier.padding(start = sp.s))
                Button(onClick = {
                    vm.setNote(item.id, text)
                    snack.show(saved)
                    onDismiss()
                }, modifier = Modifier.height(Dimens.touchTarget).testTag("save_note")) { Text(stringResource(R.string.save)) }
            }
        }
    }
}
