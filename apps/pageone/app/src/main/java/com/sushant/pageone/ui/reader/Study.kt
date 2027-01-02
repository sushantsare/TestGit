@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.reader

import android.app.SearchManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.sushant.pageone.data.MarkEntity
import com.sushant.pageone.data.Outputs
import com.sushant.pageone.ui.components.ConnectedButtons
import com.sushant.pageone.ui.theme.GroupShapes
import com.sushant.pageone.ui.theme.Ic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ======================= practice mode =======================

/** Answers on one page, blurred; tap one to show it, tap again to hide. In "Cover an area", drag to hide anything yourself. */
@Composable
fun BoxScope.PracticeLayer(vm: ReaderVm, index: Int, geo: PageGeo, bmp: Bitmap?, widthPx: Int) {
    LaunchedEffect(index, vm.practice) { if (vm.practice) vm.ensureCovers(index) }
    val covers = vm.coversOn(index)
    val density = LocalDensity.current
    for (c in covers) {
        val shown = c.key in vm.revealed
        for ((ri, r) in c.rects.withIndex()) {
            val px = geo.toPx(RectF(r.left - 3, r.top - 2, r.right + 3, r.bottom + 2))
            val w = px.width.roundToInt().coerceAtLeast(1); val h = px.height.roundToInt().coerceAtLeast(1)
            Box(Modifier.offset { IntOffset(px.left.roundToInt(), px.top.roundToInt()) }
                .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                .clip(RoundedCornerShape(6.dp))
                .then(if (shown) Modifier else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest))
                .pointerInput(c.key) { detectTapGestures(onTap = { vm.toggleReveal(c.key) }, onLongPress = { if (c.manualId > 0) vm.removeCover(c.manualId) }) }
                .semantics { contentDescription = if (shown) "Answer shown, tap to hide" else "Hidden answer, tap to show" }
                .testTag(if (shown) "cover_shown" else "cover")) {
                if (!shown) {
                    val crop = remember(bmp, px, widthPx) {
                        bmp?.let { b ->
                            val k = b.width / widthPx.toFloat()
                            val x = (px.left * k).roundToInt().coerceIn(0, b.width - 1); val y = (px.top * k).roundToInt().coerceIn(0, b.height - 1)
                            val cw = (px.width * k).roundToInt().coerceIn(1, b.width - x); val ch = (px.height * k).roundToInt().coerceIn(1, b.height - y)
                            runCatching { Bitmap.createBitmap(b, x, y, cw, ch).asImageBitmap() }.getOrNull()
                        }
                    }
                    crop?.let { Image(it, null, Modifier.fillMaxSize().blur(9.dp, BlurredEdgeTreatment.Rectangle), contentScale = ContentScale.FillBounds) }
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)))
                    if (ri == 0 && h > with(density) { 18.dp.toPx() }) Text("Tap to show", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp))
                }
            }
        }
    }
    if (vm.coverMode) {
        var start by remember { mutableStateOf<Offset?>(null) }
        var end by remember { mutableStateOf<Offset?>(null) }
        Box(Modifier.matchParentSize().testTag("cover_draw").pointerInput(index) {
            detectDragGestures(onDragStart = { start = it; end = it }, onDragEnd = {
                val s = start; val e = end
                if (s != null && e != null && kotlin.math.abs(e.x - s.x) > 20 && kotlin.math.abs(e.y - s.y) > 12) {
                    val a = geo.toPoint(Offset(minOf(s.x, e.x), minOf(s.y, e.y))); val b = geo.toPoint(Offset(maxOf(s.x, e.x), maxOf(s.y, e.y)))
                    vm.addCover(index, RectF(a.x, a.y, b.x, b.y))
                }
                start = null; end = null
            }) { ch, _ -> ch.consume(); end = ch.position }
        }) {
            val s = start; val e = end
            if (s != null && e != null) {
                val l = minOf(s.x, e.x); val t = minOf(s.y, e.y)
                Box(Modifier.offset { IntOffset(l.roundToInt(), t.roundToInt()) }
                    .size(with(density) { kotlin.math.abs(e.x - s.x).toDp() }, with(density) { kotlin.math.abs(e.y - s.y).toDp() })
                    .clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)))
            }
        }
    }
}

/** Bottom bar in practice mode: how many are hidden · Show all / Hide all · Cover an area · done. */
@Composable
fun PracticeBar(vm: ReaderVm, modifier: Modifier) {
    val hidden = vm.hiddenCount().coerceAtLeast(0)
    Surface(modifier.widthIn(max = 520.dp).fillMaxWidth().testTag("practice_bar"), shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 6.dp) {
        Column(Modifier.animateContentSize().padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.School, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Practice", style = MaterialTheme.typography.titleSmall)
                    Text(if (vm.coverMode) "Drag over anything to hide it · long-press a cover to remove"
                        else if (hidden == 0) "No answers hidden on pages seen so far" else "$hidden hidden · tap one to check",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, modifier = Modifier.testTag("practice_count"))
                }
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { vm.endPractice() }, modifier = Modifier.testTag("practice_end")) { Icon(Ic.Close, "End practice") }
            }
            Row(Modifier.padding(top = 6.dp, end = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val anyShown = vm.revealed.isNotEmpty()
                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { if (anyShown) vm.hideAllAnswers() else vm.showAllAnswers() },
                    modifier = Modifier.weight(1f).testTag("practice_toggle_all")) {
                    Icon(if (anyShown) Ic.VisibilityOff else Ic.Visibility, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(if (anyShown) "Hide all" else "Show all")
                }
                if (vm.coverMode) Button(shapes = ButtonDefaults.shapes(), onClick = { vm.coverMode = false }, modifier = Modifier.weight(1f).testTag("practice_cover")) {
                    Icon(Ic.Check, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Done covering")
                } else OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = { vm.coverMode = true }, modifier = Modifier.weight(1f).testTag("practice_cover")) {
                    Icon(Ic.CropSquare, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Cover an area")
                }
            }
        }
    }
}

// ======================= My marks =======================

@Composable
fun MarksSheet(vm: ReaderVm, onGo: (Int) -> Unit) {
    val context = LocalContext.current
    var filter by remember { mutableIntStateOf(0) }
    val all = vm.allMarks().sortedWith(compareBy({ it.first.page }, { it.first.createdAt }))
    val shown = all.filter { (m, _) -> when (filter) { 1 -> m.kind == MarkEntity.HIGHLIGHT || m.kind == MarkEntity.UNDERLINE; 2 -> m.kind == MarkEntity.NOTE; else -> true } }
    var saving by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().heightIn(min = 360.dp).padding(bottom = 16.dp)) {
        Row(Modifier.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("My marks", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (all.isNotEmpty()) {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { Outputs.shareText(context, vm.marksText(vm.ref.name.removeSuffix(".pdf"))) },
                    modifier = Modifier.testTag("marks_share")) { Icon(Ic.Share, "Share my marks") }
                IconButton(shapes = IconButtonDefaults.shapes(), enabled = !saving, onClick = { saving = true; vm.exportMarksPdf { saving = false } },
                    modifier = Modifier.testTag("marks_export")) { Icon(Ic.Download, "Save my marks as a PDF") }
            }
        }
        ConnectedButtons(listOf("All", "Highlights", "Notes"), filter, { filter = it }, Modifier.padding(horizontal = 24.dp, vertical = 10.dp).fillMaxWidth(),
            height = 40.dp, fill = true, tagPrefix = "marks_filter")
        if (shown.isEmpty()) Text(if (all.isEmpty()) "Nothing marked yet. Select text and tap Highlight or Underline, or add a note with the pen." else "Nothing here with this filter.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp).testTag("marks_empty"))
        else LazyColumn(Modifier.heightIn(max = 520.dp).padding(horizontal = 12.dp).testTag("marks_list")) {
            itemsIndexed(shown, key = { i, p -> "${p.first.id}_${p.first.page}_$i" }) { i, (m, saved) ->
                Surface(onClick = { onGo(m.page) }, shape = GroupShapes.of(i, shown.size), color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp).testTag("mark_$i")) {
                    Row(Modifier.heightIn(min = 64.dp).padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(m.color or 0xFF000000.toInt())))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("Page ${m.page + 1} · " + listOf("Highlight", "Underline", "Note", "Drawing")[m.kind] + if (saved) "" else " · not saved yet",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            if (m.text.isNotBlank()) Text(m.text.trim(), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        if (saved) IconButton(shapes = IconButtonDefaults.shapes(), onClick = { vm.removeMark(m.id) }) {
                            Icon(Ic.Close, "Remove from list", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ======================= translate & look up =======================

object Translate {
    fun isHindi(s: String) = s.count { it in 'ऀ'..'ॿ' } > s.count { it.isLetter() } / 3

    fun modelReady(toHindi: Boolean): Boolean = runCatching {
        Tasks.await(RemoteModelManager.getInstance().isModelDownloaded(TranslateRemoteModel.Builder(TranslateLanguage.HINDI).build()))
    }.getOrDefault(false)

    /** True on mobile data (or any network that may cost money). */
    fun metered(c: android.content.Context): Boolean = runCatching {
        (c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).isActiveNetworkMetered
    }.getOrDefault(true)

    /** On-device translation. The Hindi model (about 30 MB) downloads once, the first time (2.0.2: on mobile data only when you say so). */
    fun run(text: String, toHindi: Boolean, allowMobile: Boolean = false): String {
        val opts = TranslatorOptions.Builder()
            .setSourceLanguage(if (toHindi) TranslateLanguage.ENGLISH else TranslateLanguage.HINDI)
            .setTargetLanguage(if (toHindi) TranslateLanguage.HINDI else TranslateLanguage.ENGLISH).build()
        val t = Translation.getClient(opts)
        try {
            Tasks.await(t.downloadModelIfNeeded(if (allowMobile) DownloadConditions.Builder().build() else DownloadConditions.Builder().requireWifi().build()))
            return Tasks.await(t.translate(text))
        } finally { t.close() }
    }
}

@Composable
fun TranslateSheet(vm: ReaderVm) {
    val context = LocalContext.current
    val text = vm.translateText
    var toHindi by remember(text) { mutableStateOf(!Translate.isHindi(text)) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var allowMobile by remember { mutableStateOf(false) }
    var askData by remember { mutableStateOf(false) }
    var waitWifi by remember { mutableStateOf(false) }
    LaunchedEffect(text, toHindi, allowMobile, waitWifi) {
        result = null; error = null
        val ready = withContext(Dispatchers.IO) { Translate.modelReady(toHindi) }
        // the 30 MB model on mobile data only after you say yes
        if (!ready && !allowMobile && !waitWifi && Translate.metered(context)) { askData = true; return@LaunchedEffect }
        askData = false
        downloading = !ready
        val r = withContext(Dispatchers.IO) { runCatching { Translate.run(text.take(4000), toHindi, allowMobile) } }
        downloading = false
        r.onSuccess { result = it }.onFailure { error = "Couldn’t translate. The first time needs internet to get the Hindi model (about 30 MB)." }
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text("Translate", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
        ConnectedButtons(listOf("English → Hindi", "Hindi → English"), if (toHindi) 0 else 1, { toHindi = it == 0 },
            Modifier.padding(horizontal = 24.dp, vertical = 12.dp).fillMaxWidth(), height = 40.dp, fill = true, tagPrefix = "tr_dir")
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp))
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().heightIn(min = 96.dp).testTag("tr_result")) {
            Box(Modifier.padding(20.dp)) {
                when {
                    askData -> Column {
                        Text("Translation needs the Hindi model once (about 30 MB). You're on mobile data.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton({ allowMobile = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("tr_download")) { Text("Download now") }
                            TextButton({ waitWifi = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.testTag("tr_wifi")) { Text("Wait for Wi-Fi") }
                        }
                    }
                    result != null -> Text(result!!, style = MaterialTheme.typography.bodyLarge)
                    error != null -> Text(error!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    else -> Column {
                        Text(if (downloading && waitWifi) "Waiting for Wi-Fi to get the Hindi model (about 30 MB)" else if (downloading) "Getting the Hindi model · only the first time (about 30 MB)" else "Translating…",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp)); LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
        }
        Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = { lookUp(context, text, toHindi) }, modifier = Modifier.testTag("tr_lookup")) {
                Icon(Ic.Search, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Look up meaning")
            }
            if (result != null) FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { Outputs.shareText(context, "$text\n\n$result") }) {
                Icon(Ic.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Share")
            }
        }
    }
}

fun lookUp(context: android.content.Context, text: String, inHindi: Boolean) {
    val q = text.trim().take(120) + if (inHindi) " meaning in Hindi" else " meaning"
    val web = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(web) }.onFailure {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(q))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

// ======================= named bookmarks =======================

@Composable
fun BookmarkNameDialog(page: Int, current: String?, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(current.orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, icon = { Icon(Ic.Label, null) }, title = { Text("Name this bookmark") },
        text = {
            OutlinedTextField(name, { name = it.take(60) }, singleLine = true, placeholder = { Text("e.g. Tenses rules") }, supportingText = { Text("Page ${page + 1}") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { onSave(name) }),
                modifier = Modifier.fillMaxWidth().testTag("bm_name_field"))
        },
        confirmButton = { TextButton({ onSave(name) }, modifier = Modifier.testTag("bm_name_save"), shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Text("Save") } },
        dismissButton = { TextButton(onDismiss, shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Text("Cancel") } })
}

/** Lays out plain text on A4 pages (the My marks export). */
object MarksPdf {
    fun write(text: String, out: java.io.OutputStream) {
        val doc = android.graphics.pdf.PdfDocument()
        val title = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 15f; isFakeBoldText = true; color = android.graphics.Color.rgb(25, 28, 26) }
        val body = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 11.5f; color = android.graphics.Color.rgb(40, 44, 42) }
        val w = 595; val h = 842; val m = 48
        val paras = text.split("\n")
        var pageNo = 1
        var page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(w, h, pageNo).create())
        var y = m.toFloat()
        for ((i, p) in paras.withIndex()) {
            val paint = if (i == 0 || p.startsWith("Page ")) title else body
            val layout = android.text.StaticLayout.Builder.obtain(p.ifEmpty { " " }, 0, p.ifEmpty { " " }.length, paint, w - 2 * m).setLineSpacing(2f, 1f).build()
            if (y + layout.height > h - m) {
                doc.finishPage(page); pageNo++
                page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(w, h, pageNo).create()); y = m.toFloat()
            }
            page.canvas.save(); page.canvas.translate(m.toFloat(), y); layout.draw(page.canvas); page.canvas.restore()
            y += layout.height + if (paint === title) 4f else 2f
        }
        doc.finishPage(page)
        doc.writeTo(out); doc.close()
    }
}
