@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sushant.pageone.ui.tools

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Outputs
import com.sushant.pageone.data.SafeSave
import com.sushant.pageone.pdf.NumberSpec
import com.sushant.pageone.pdf.PasswordSpec
import com.sushant.pageone.pdf.PdfDoc
import com.sushant.pageone.pdf.Stamps
import com.sushant.pageone.pdf.WatermarkSpec
import com.sushant.pageone.ui.MainVm
import com.sushant.pageone.ui.components.ColorTray
import com.sushant.pageone.ui.components.ConnectedButtons
import com.sushant.pageone.ui.theme.Ic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import kotlin.math.roundToInt

/** Saved watermark presets (same storage as before 2.0.2, so presets made in Edit PDF are still there). */
object StampStore {
    private fun sp(c: android.content.Context) = c.getSharedPreferences("pageone_edit", android.content.Context.MODE_PRIVATE)
    fun presets(c: android.content.Context): List<Pair<String, WatermarkSpec>> = sp(c).getString("wm", "")!!.split('\u0002').filter { it.isNotBlank() }.mapNotNull { row ->
        val f = row.split('\u0001'); if (f.size < 9) return@mapNotNull null
        runCatching { f[0] to WatermarkSpec(text = f[1], logo = f[2].ifBlank { null }, kind = f[3].toInt(), position = f[4].toInt(), opacity = f[5].toFloat(), size = f[6].toFloat(), rotation = f[7].toFloat(), color = f[8].toInt()) }.getOrNull()
    }
    fun addPreset(c: android.content.Context, name: String, s: WatermarkSpec) {
        val row = listOf(name, s.text, s.logo.orEmpty(), s.kind, s.position, s.opacity, s.size, s.rotation, s.color).joinToString("\u0001")
        val keep = presets(c).filter { it.first != name }.map { (n, w) -> listOf(n, w.text, w.logo.orEmpty(), w.kind, w.position, w.opacity, w.size, w.rotation, w.color).joinToString("\u0001") }
        sp(c).edit().putString("wm", (listOf(row) + keep).take(8).joinToString("\u0002")).apply()
    }
    /** Logo pictures live in app storage (edit_assets, kept from Edit PDF so existing presets still find their logos). */
    fun copyLogo(c: android.content.Context, u: Uri): String? = runCatching {
        val dir = File(c.filesDir, "edit_assets").apply { mkdirs() }
        File(dir, "logo_${System.nanoTime()}.png").also { f -> c.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { i.copyTo(it) } } }.path
    }.getOrNull()
}

val WatermarkColors = listOf(0xFF386947.toInt(), 0xFF1F1F1F.toInt(), 0xFFD33A2C.toInt(), 0xFF1F4FBF.toInt(), 0xFFEF6C00.toInt(), 0xFF6A1B9A.toInt())

@Composable internal fun SheetTitle(t: String, sub: String? = null) {
    Text(t, style = MaterialTheme.typography.titleLargeEmphasized, modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = if (sub == null) 12.dp else 2.dp))
    if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp))
}

@Composable private fun Seg(labels: List<String>, sel: Int, tag: String, onSel: (Int) -> Unit) =
    ConnectedButtons(labels, sel, onSel, Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(), height = 40.dp, fill = true, tagPrefix = tag)

@Composable private fun Row2(title: String, content: @Composable RowScope.() -> Unit) =
    Row(Modifier.padding(horizontal = 24.dp, vertical = 4.dp).fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f)); content()
    }

@Composable private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, tag: String, onChange: (Float) -> Unit) =
    Row(Modifier.padding(horizontal = 24.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(96.dp))
        com.sushant.pageone.ui.components.ValueSlider(value, onChange, range, label, Modifier.weight(1f).testTag(tag))
    }

@Composable private fun Actions(vararg b: Pair<String, () -> Unit>, enabledLast: Boolean = true, tags: List<String> = emptyList()) =
    FlowRow(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        b.forEachIndexed { i, (t, a) ->
            val m = Modifier.testTag(tags.getOrElse(i) { "btn_$t" })
            if (i == b.size - 1) Button(onClick = a, enabled = enabledLast, shapes = ButtonDefaults.shapes(), modifier = m) { Text(t) }
            else TextButton(onClick = a, shapes = ButtonDefaults.shapes(), modifier = m) { Text(t) }
        }
    }

/** Watermark settings with a live preview. Used from the reader (one PDF) and Home (many PDFs at once). */
@Composable
fun WatermarkPanel(start: WatermarkSpec, pages: Int, previewPage: Int, preview: () -> PdfDoc?, removable: Boolean = false, onRemoveOurs: () -> Unit = {},
                   actionLabel: String = "Add to $pages page${if (pages == 1) "" else "s"}", onApply: (WatermarkSpec) -> Unit) {
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(start) }
    var presets by remember { mutableStateOf(StampStore.presets(ctx)) }
    var naming by remember { mutableStateOf(false) }
    var range by remember { mutableIntStateOf(if (start.fromPage > 0 || start.toPage < pages - 1) 1 else 0) }
    var from by remember { mutableStateOf("${start.fromPage + 1}") }
    var to by remember { mutableStateOf("${minOf(start.toPage, pages - 1) + 1}") }
    val logo by produceState<Bitmap?>(null, s.logo) { value = s.logo?.let { p -> kotlinx.coroutines.withContext(Dispatchers.IO) { runCatching { android.graphics.BitmapFactory.decodeFile(p) }.getOrNull() } } }
    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) StampStore.copyLogo(ctx, u)?.let { s = s.copy(logo = it, kind = if (s.kind == WatermarkSpec.TEXT) WatermarkSpec.BOTH else s.kind) } }
    SheetTitle("Watermark")
    val doc = preview()
    val bmp by produceState<Bitmap?>(null, doc, previewPage) { value = doc?.render(previewPage, 600) }
    val sz = doc?.sizes?.getOrNull(previewPage)
    Box(Modifier.padding(horizontal = 40.dp).fillMaxWidth().aspectRatio((sz?.width ?: 595f) / (sz?.height ?: 842f)).heightIn(max = 300.dp).clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLowest).testTag("wm_preview")) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
        Canvas(Modifier.fillMaxSize()) { drawIntoCanvas { cv -> val k = size.width / (sz?.width ?: 595f); cv.nativeCanvas.save(); cv.nativeCanvas.scale(k, k)
            Stamps.drawWatermark(cv.nativeCanvas, sz?.width ?: 595f, sz?.height ?: 842f, s, logo); cv.nativeCanvas.restore() } }
    }
    Seg(listOf("Logo", "Text", "Both"), s.kind, "wm_kind") { s = s.copy(kind = it); if (it != WatermarkSpec.TEXT && s.logo == null) pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    if (s.kind != WatermarkSpec.TEXT) Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton({ pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, shapes = ButtonDefaults.shapes()) {
            Icon(Ic.Image, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (s.logo == null) "Choose logo" else "Change logo") }
    }
    if (s.kind != WatermarkSpec.LOGO) OutlinedTextField(s.text, { s = s.copy(text = it) }, singleLine = true, label = { Text("Text") }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("wm_text"))
    Seg(listOf("Diagonal", "Band", "Tiled", "Corner"), s.position, "wm_pos") { s = s.copy(position = it, rotation = if (it == WatermarkSpec.DIAGONAL || it == WatermarkSpec.TILED) (if (s.rotation == 0f) -32f else s.rotation) else 0f) }
    SliderRow("See-through", 1f - s.opacity, 0f..0.97f, "${((1f - s.opacity) * 100).roundToInt()}%", "wm_opacity") { s = s.copy(opacity = 1f - it) }
    SliderRow("Size", s.size, 0.15f..1f, "${(s.size * 100).roundToInt()}%", "wm_size") { s = s.copy(size = it) }
    SliderRow("Rotation", s.rotation, -90f..90f, "${s.rotation.roundToInt()}°", "wm_rot") { s = s.copy(rotation = it.roundToInt().toFloat()) }
    ColorTray(WatermarkColors, s.color, "watermark", { s = s.copy(color = it or 0xFF000000.toInt()) }, Modifier.padding(horizontal = 24.dp, vertical = 8.dp).horizontalScroll(rememberScrollState()))
    Seg(listOf("All pages", "Some pages"), range, "wm_range") { range = it }
    if (range == 1) Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(from, { from = it.filter { c -> c.isDigit() }.take(5) }, singleLine = true, label = { Text("From") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        OutlinedTextField(to, { to = it.filter { c -> c.isDigit() }.take(5) }, singleLine = true, label = { Text("To") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
    }
    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { (name, p) -> FilterChip(false, { s = p.copy(fromPage = s.fromPage, toPage = s.toPage) }, { Text(name) }, leadingIcon = { Icon(Ic.Bookmark, null, Modifier.size(16.dp)) }) }
        AssistChip({ naming = true }, { Text("Save as preset") }, leadingIcon = { Icon(Ic.Add, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("wm_save_preset"))
    }
    if (removable) TextButton(onRemoveOurs, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(horizontal = 12.dp).testTag("wm_remove_ours")) {
        Icon(Ic.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Remove the watermark PageOne added before") }
    Actions(actionLabel to {
        val f = if (range == 1) (from.toIntOrNull() ?: 1) - 1 else 0; val t = if (range == 1) (to.toIntOrNull() ?: pages) - 1 else Int.MAX_VALUE
        onApply(s.copy(fromPage = f.coerceAtLeast(0), toPage = t))
    }, tags = listOf("wm_apply"))
    if (naming) {
        var name by remember { mutableStateOf("My channel watermark") }
        AlertDialog(onDismissRequest = { naming = false }, title = { Text("Name this preset") }, text = { OutlinedTextField(name, { name = it.take(40) }, singleLine = true) },
            confirmButton = { Button({ StampStore.addPreset(ctx, name.ifBlank { "Watermark" }, s); presets = StampStore.presets(ctx); naming = false }, shapes = ButtonDefaults.shapes()) { Text("Save") } },
            dismissButton = { TextButton({ naming = false }, shapes = ButtonDefaults.shapes()) { Text("Cancel") } })
    }
}

/** Page numbers, header and footer. */
@Composable
fun NumbersPanel(pages: Int, onApply: (NumberSpec) -> Unit) {
    var s by remember { mutableStateOf(NumberSpec()) }
    SheetTitle("Page numbers, header and footer")
    Row2("Page numbers") { Switch(s.numbers, { s = s.copy(numbers = it) }, thumbContent = com.sushant.pageone.ui.components.switchThumb(s.numbers), modifier = Modifier.testTag("pn_on")) }
    if (s.numbers) Seg(listOf("3", "3 / $pages", "Page 3 of $pages"), s.format, "pn_fmt") { s = s.copy(format = it) }
    Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(150.dp, 120.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).padding(8.dp)) {
            for (i in 0 until 6) {
                val col = i % 3; val top = i < 3
                Box(Modifier.align(androidx.compose.ui.BiasAlignment(col - 1f, if (top) -1f else 1f)).size(40.dp, 22.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (s.position == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh).clickable { s = s.copy(position = i) }.testTag("pn_pos_$i"))
            }
        }
        Column(Modifier.padding(start = 16.dp)) {
            Text("Position", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(listOf("Top · left", "Top · centre", "Top · right", "Bottom · left", "Bottom · centre", "Bottom · right")[s.position], style = MaterialTheme.typography.bodyLarge)
            Text("Start at", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton({ s = s.copy(start = (s.start - 1).coerceAtLeast(0)) }, modifier = Modifier.size(36.dp).testTag("pn_minus"), shapes = IconButtonDefaults.shapes()) { Icon(Ic.Remove, "Less") }
                Text("${s.start}", style = MaterialTheme.typography.titleMediumEmphasized, modifier = Modifier.padding(horizontal = 12.dp).testTag("pn_start"))
                FilledTonalIconButton({ s = s.copy(start = s.start + 1) }, modifier = Modifier.size(36.dp).testTag("pn_plus"), shapes = IconButtonDefaults.shapes()) { Icon(Ic.Add, "More") }
            }
        }
    }
    OutlinedTextField(s.header, { s = s.copy(header = it) }, singleLine = true, label = { Text("Header") }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("pn_header"))
    OutlinedTextField(s.footer, { s = s.copy(footer = it) }, singleLine = true, label = { Text("Footer") }, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().testTag("pn_footer"))
    Seg(listOf("All pages", "Skip first page"), if (s.skipFirst) 1 else 0, "pn_skip") { s = s.copy(skipFirst = it == 1) }
    Actions("Add to $pages pages" to { onApply(s) }, enabledLast = s.numbers || s.header.isNotBlank() || s.footer.isNotBlank(), tags = listOf("pn_apply"))
}

/** Lock with a password, or take the password off. */
@Composable
fun PasswordPanel(isProtected: Boolean, onApply: (PasswordSpec) -> Unit) {
    var mode by remember { mutableIntStateOf(if (isProtected) 1 else 0) }
    var pw by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var print by remember { mutableStateOf(true) }
    var copy by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(true) }
    SheetTitle("Password")
    Seg(listOf("Lock", "Remove password"), mode, "pw_mode") { mode = it }
    if (mode == 0) {
        OutlinedTextField(pw, { pw = it }, singleLine = true, label = { Text("Password") }, visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { IconButton({ show = !show }, shapes = IconButtonDefaults.shapes()) { Icon(if (show) Ic.VisibilityOff else Ic.Visibility, if (show) "Hide" else "Show") } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("pw_field"))
        OutlinedTextField(again, { again = it }, singleLine = true, label = { Text("Type it again") }, visualTransformation = PasswordVisualTransformation(),
            isError = again.isNotEmpty() && again != pw, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().testTag("pw_again"))
        Text("Without the password, people can…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 24.dp, top = 6.dp))
        val sw: (Boolean) -> (@Composable () -> Unit)? = { on -> com.sushant.pageone.ui.components.switchThumb(on) }
        Row2("Print") { Switch(print, { print = it }, thumbContent = sw(print), modifier = Modifier.testTag("pw_print")) }
        Row2("Copy text") { Switch(copy, { copy = it }, thumbContent = sw(copy), modifier = Modifier.testTag("pw_copy")) }
        Row2("Edit or fill in") { Switch(edit, { edit = it }, thumbContent = sw(edit), modifier = Modifier.testTag("pw_edit")) }
        Row2("Need the password just to open it") { Switch(open, { open = it }, thumbContent = sw(open), modifier = Modifier.testTag("pw_open")) }
        Text("Keep the password safe: PageOne can’t get it back for you.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        Actions("Lock PDF" to { onApply(PasswordSpec(false, pw, open, print, copy, edit)) }, enabledLast = pw.length >= 4 && pw == again, tags = listOf("pw_lock"))
    } else {
        Text(if (isProtected) "This PDF has a password. Taking it off means it opens without one." else "This PDF doesn’t have a password.",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
        Actions("Remove password" to { onApply(PasswordSpec(true, "", false, true, true, true)) }, enabledLast = isProtected, tags = listOf("pw_remove"))
    }
}

/** Watermark many PDFs at once (Home → select PDFs → Watermark). One batch at a time. */
object Batch {
    val progress = MutableStateFlow<Triple<String, Int, Int>?>(null)
    private val lock = Mutex()

    fun run(vm: MainVm, paths: List<String>, spec: WatermarkSpec, label: String, asCopies: Boolean) {
        val app = vm.a
        if (lock.isLocked) { vm.message("A watermark is already being added — wait for it to finish"); return }
        app.appScope.launch(Dispatchers.IO) {
            lock.withLock {
                var done = 0; var failed = 0
                for ((i, path) in paths.withIndex()) {
                    progress.value = Triple(label, i, paths.size)
                    val src = File(path)
                    val r = runCatching {
                        if (!asCopies) {
                            val oldFp = app.library.fingerprintOf(path)
                            SafeSave.replace(app, src) { tmp -> Stamps.apply(src, null, tmp, watermark = spec) }
                            app.library.fileReplaced(path, oldFp)
                        } else {
                            val parent = src.parentFile?.takeIf { it.canWrite() }
                            val name = src.name.removeSuffix(".pdf") + " (watermarked)"
                            if (parent != null) {
                                val f = Outputs.unique(parent, "$name.pdf")
                                SafeSave.replace(app, f, backup = false) { tmp -> Stamps.apply(src, null, tmp, watermark = spec) }
                                app.library.afterFileChanged(f.path)
                            } else {
                                val tmp = File(app.cacheDir, "wm_${System.nanoTime()}.pdf")
                                try { Stamps.apply(src, null, tmp, watermark = spec); Outputs.create(app, name) { out -> tmp.inputStream().use { it.copyTo(out) } }.path?.let { app.library.afterFileChanged(it) } }
                                finally { tmp.delete() }
                            }
                        }
                    }
                    if (r.isSuccess) done++ else failed++
                }
                progress.value = null
                vm.message(if (failed == 0) "Watermark added to $done PDF${if (done == 1) "" else "s"}" else "Watermark added to $done · $failed couldn’t be changed (protected?)")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchWatermarkSheet(vm: MainVm, paths: List<String>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val first = paths.firstOrNull() ?: return onClose()
    var doc by remember { mutableStateOf<PdfDoc?>(null) }
    LaunchedEffect(first) { doc = kotlinx.coroutines.withContext(Dispatchers.IO) { runCatching { PdfDoc.open(ctx, DocRef.ofFile(first), null) }.getOrNull() } }
    DisposableEffect(first) { onDispose { doc?.close() } }
    var spec by remember { mutableStateOf<WatermarkSpec?>(null) }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            WatermarkPanel(WatermarkSpec(), doc?.pageCount ?: 1, 0, preview = { doc }, actionLabel = "Add to ${paths.size} PDF${if (paths.size == 1) "" else "s"}") { spec = it }
        }
    }
    spec?.let { s ->
        val label = StampStore.presets(ctx).firstOrNull { it.second.text == s.text && it.second.logo == s.logo }?.first ?: "Watermark"
        SaveChoiceDialog("Save the watermarked PDFs?", "Saving over the originals keeps the old versions for 30 days.", onDismiss = { spec = null },
            onSave = { spec = null; onClose(); Batch.run(vm, paths, s, label, false) }, onCopy = { spec = null; onClose(); Batch.run(vm, paths, s, label, true) },
            saveTag = "batch_save", copyTag = "batch_copies", copyLabel = "Save as copies")
    }
}

/** "Save" (replace, old version kept 30 days) or "Save as copy" — the buttons stack when they don't fit side by side. */
@Composable
fun SaveChoiceDialog(title: String, text: String, onDismiss: () -> Unit, onSave: () -> Unit, onCopy: () -> Unit,
                     saveTag: String = "choice_save", copyTag: String = "choice_copy", copyLabel: String = "Save as copy", saveLabel: String = "Save") {
    AlertDialog(onDismissRequest = onDismiss, icon = { Icon(Ic.Save, null) }, title = { Text(title) }, text = { Text(text) },
        confirmButton = {
            com.sushant.pageone.ui.components.DialogActions(
                listOf(Triple(saveLabel, saveTag, onSave), Triple(copyLabel, copyTag, onCopy), Triple("Cancel", "choice_cancel", onDismiss)))
        })
}

/** "Adding “My channel watermark” · 2 of 3 PDFs" while a batch runs. */
@Composable
fun BatchPill(modifier: Modifier) {
    val p by Batch.progress.collectAsState()
    val (label, i, n) = p ?: return
    Surface(modifier.widthIn(max = 480.dp).fillMaxWidth().testTag("batch_pill"), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.inverseSurface) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Text("Adding “$label” · ${i + 1} of $n PDFs", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.inverseOnSurface)
            Spacer(Modifier.height(8.dp))
            LinearWavyProgressIndicator(progress = { (i + 0.5f) / n }, modifier = Modifier.fillMaxWidth())
        }
    }
}
