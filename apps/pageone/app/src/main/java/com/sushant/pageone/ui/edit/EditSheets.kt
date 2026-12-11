package com.sushant.pageone.ui.edit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PointF
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sushant.pageone.pdf.edit.*
import com.sushant.pageone.ui.MainVm
import com.sushant.pageone.ui.components.ConnectedButtons
import com.sushant.pageone.ui.theme.GroupShapes
import com.sushant.pageone.ui.theme.Ic
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSheets(vm: EditVm, main: MainVm) {
    if (vm.sheet == EditSheet.NONE) return
    ModalBottomSheet(onDismissRequest = { vm.sheet = EditSheet.NONE; vm.textBoxEditing = null; vm.repeatedFocus = null },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            when (vm.sheet) {
                EditSheet.ADD -> if (vm.textBoxEditing != null) TextBoxEditor(vm) else AddSheet(vm)
                EditSheet.STAMPS -> StampSheet(vm)
                EditSheet.SHAPE -> ShapeSheet(vm)
                EditSheet.LINK -> LinkSheet(vm)
                EditSheet.REDACT -> RedactSheet(vm)
                EditSheet.REPEATED -> RepeatedSheet(vm)
                EditSheet.CLEAN -> CleanSheet(vm)
                EditSheet.MORE -> MoreSheet(vm)
                EditSheet.WATERMARK -> WatermarkSheet(vm)
                EditSheet.SIGN -> SignSheet(vm)
                EditSheet.NUMBERS -> NumbersSheet(vm)
                EditSheet.PASSWORD -> PasswordSheet(vm)
                EditSheet.NONE -> {}
            }
        }
    }
}

@Composable private fun Title(t: String, sub: String? = null) {
    Text(t, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = if (sub == null) 12.dp else 2.dp))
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
        Slider(value, onChange, valueRange = range, modifier = Modifier.weight(1f).testTag(tag))
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(48.dp), maxLines = 1)
    }

@Composable private fun Buttons(vararg b: Pair<String, () -> Unit>, enabledLast: Boolean = true, tags: List<String> = emptyList()) =
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        b.forEachIndexed { i, (t, a) ->
            val m = Modifier.testTag(tags.getOrElse(i) { "btn_$t" })
            if (i == b.size - 1) Button(onClick = a, enabled = enabledLast, modifier = m) { Text(t) } else TextButton(onClick = a, modifier = m) { Text(t) }
        }
    }

@Composable private fun ColorRow(selected: Int, onPick: (Int) -> Unit) =
    Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        InkColors.forEach { c ->
            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(if (c == selected) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                .clickable { onPick(c) }.testTag("color_${InkColors.indexOf(c)}"))
        }
    }

// ======================= Add =======================

@Composable
private fun AddSheet(vm: EditVm) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var cameraFile by remember { mutableStateOf<java.io.File?>(null) }
    fun placePicture(f: java.io.File) {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(f.path, o)
        val ratio = if (o.outWidth > 0 && o.outHeight > 0) o.outHeight.toFloat() / o.outWidth else 0.75f
        val w = 220f; vm.add(Overlay.Picture(vm.page, vm.center(vm.page, w, w * ratio), f.path)); vm.sheet = EditSheet.NONE
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) vm.copyIn(u)?.let { placePicture(it) } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) cameraFile?.let { placePicture(it) } }
    Title("Add")
    var pictureMenu by remember { mutableStateOf(false) }
    val tiles = listOf(
        Triple(Ic.TextFields, "Text box") { vm.add(Overlay.Text(vm.page, vm.center(vm.page, 220f, 40f), "Your text", TextStyle(size = 14f))); vm.textBoxEditing = vm.edits.overlays.size - 1 },
        Triple(Ic.Image, "Picture") { pictureMenu = true },
        Triple(Ic.Interests, "Shape") { vm.add(Overlay.Shape(vm.page, vm.center(vm.page, 160f, 80f), Overlay.Shape.BOX, InkColors[1], 2.5f, false)); vm.sheet = EditSheet.SHAPE },
        Triple(Ic.Approval, "Stamp") { vm.sheet = EditSheet.STAMPS },
        Triple(Ic.Event, "Date") { vm.add(Overlay.Stamp(vm.page, vm.center(vm.page, 130f, 32f), Painter.today(), InkColors[2], symbol = false)); vm.sheet = EditSheet.NONE },
        Triple(Ic.Link, "Link") { vm.sheet = EditSheet.NONE; vm.tool = EditTool.ADD; vm.drawing = true },
    )
    LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 260.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(tiles.size) { i ->
            val (icon, label, act) = tiles[i]
            Surface(onClick = act, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.height(96.dp).testTag("add_$i")) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                    Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
    if (pictureMenu) AlertDialog(onDismissRequest = { pictureMenu = false }, title = { Text("Add a picture") }, text = {
        Column {
            ListItem({ Text("From gallery") }, leadingContent = { Icon(Ic.Image, null) }, modifier = Modifier.clickable { pictureMenu = false; gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.testTag("pic_gallery"))
            ListItem({ Text("Take a photo") }, leadingContent = { Icon(Ic.PhotoCamera, null) }, modifier = Modifier.clickable {
                pictureMenu = false
                val f = java.io.File(vm.assets(), "cam_${System.nanoTime()}.jpg"); cameraFile = f
                camera.launch(androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f))
            })
        }
    }, confirmButton = { TextButton({ pictureMenu = false }) { Text("Cancel") } })
}

@Composable
private fun TextBoxEditor(vm: EditVm) {
    val i = vm.textBoxEditing ?: return
    val o = vm.edits.overlays.getOrNull(i) as? Overlay.Text ?: return
    var text by remember(i) { mutableStateOf(o.text) }
    var st by remember(i) { mutableStateOf(o.style) }
    fun apply() {
        val h = Painter.height(text, st, o.box.width()).coerceAtLeast(st.size * 1.3f)
        vm.updateItem(i, o.copy(text = text, style = st, box = RectF(o.box.left, o.box.top, o.box.right, o.box.top + h)))
    }
    Title("Text box")
    OutlinedTextField(text, { text = it }, label = { Text("Text") }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("tb_text"), minLines = 2)
    Seg(listOf("Sans", "Serif", "Mono"), st.family, "tb_font") { st = st.copy(family = it) }
    SliderRow("Size", st.size, 6f..72f, "${st.size.roundToInt()}", "tb_size") { st = st.copy(size = it.roundToInt().toFloat()) }
    Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(st.bold, { st = st.copy(bold = !st.bold) }, { Text("Bold") }, leadingIcon = { Icon(Ic.FormatBold, null, Modifier.size(18.dp)) })
        FilterChip(st.italic, { st = st.copy(italic = !st.italic) }, { Text("Italic") }, leadingIcon = { Icon(Ic.FormatItalic, null, Modifier.size(18.dp)) })
    }
    Seg(listOf("Left", "Centre", "Right"), st.align.coerceAtMost(2), "tb_align") { st = st.copy(align = it) }
    ColorRow(st.color) { st = st.copy(color = it) }
    Buttons("Done" to { apply(); vm.textBoxEditing = null; vm.sheet = EditSheet.NONE }, tags = listOf("tb_done"))
}

@Composable
private fun StampSheet(vm: EditVm) {
    var own by remember { mutableStateOf<String?>(null) }
    val pickPic = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) vm.copyIn(u)?.let { f -> vm.add(Overlay.Picture(vm.page, vm.center(vm.page, 90f, 90f), f.path)); vm.sheet = EditSheet.NONE }
    }
    Title("Stamps")
    val items = listOf(Triple("✓", 0xFF2E7D32.toInt(), true), Triple("✗", 0xFFC62828.toInt(), true), Triple("★", 0xFFEF8F00.toInt(), true),
        Triple("IMPORTANT", 0xFFC62828.toInt(), false), Triple("REVISE", 0xFFC62828.toInt(), false), Triple("DONE", 0xFF2E7D32.toInt(), false))
    LazyVerticalGrid(GridCells.Fixed(3), Modifier.heightIn(max = 340.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items.size) { i ->
            val (label, color, symbol) = items[i]
            Surface(onClick = {
                vm.add(Overlay.Stamp(vm.page, vm.center(vm.page, if (symbol) 36f else 120f, 36f), label, color, symbol)); vm.sheet = EditSheet.NONE
            }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.height(72.dp).testTag("stamp_$i")) {
                Box(contentAlignment = Alignment.Center) {
                    if (symbol) Text(label, color = Color(color), style = MaterialTheme.typography.headlineMedium)
                    else Text(label, color = Color(color), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.border(2.dp, Color(color), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }
        item { Surface(onClick = { vm.add(Overlay.Stamp(vm.page, vm.center(vm.page, 130f, 32f), Painter.today(), InkColors[2], false)); vm.sheet = EditSheet.NONE },
            shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.height(72.dp)) {
            Box(contentAlignment = Alignment.Center) { Text(Painter.today(), color = Color(InkColors[2]), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) } } }
        item { Surface(onClick = { pickPic.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.height(72.dp)) {
            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { Icon(Ic.Image, null, tint = MaterialTheme.colorScheme.primary); Text(" My picture", style = MaterialTheme.typography.labelLarge) } } }
        item { Surface(onClick = { own = "" }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.height(72.dp).testTag("stamp_own")) {
            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { Icon(Ic.Add, null, tint = MaterialTheme.colorScheme.primary); Text(" Own words", style = MaterialTheme.typography.labelLarge) } } }
    }
    own?.let { t ->
        var v by remember { mutableStateOf(t) }
        AlertDialog(onDismissRequest = { own = null }, title = { Text("Stamp words") }, text = { OutlinedTextField(v, { v = it.take(24).uppercase() }, singleLine = true, modifier = Modifier.testTag("stamp_words")) },
            confirmButton = { TextButton({ own = null; if (v.isNotBlank()) { vm.add(Overlay.Stamp(vm.page, vm.center(vm.page, 30f + v.length * 9f, 34f), v.trim(), 0xFFC62828.toInt(), false)); vm.sheet = EditSheet.NONE } }) { Text("Add") } },
            dismissButton = { TextButton({ own = null }) { Text("Cancel") } })
    }
}

@Composable
private fun ShapeSheet(vm: EditVm) {
    val i = (vm.sel as? Sel.Item)?.index ?: return
    val o = vm.edits.overlays.getOrNull(i) as? Overlay.Shape ?: return
    Title(listOf("Line", "Arrow", "Box", "Circle")[o.kind])
    Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Ic.HorizontalRule, Ic.ArrowRightAlt, Ic.CropSquare, Ic.Circle).forEachIndexed { k, ic ->
            FilledTonalIconToggleButton(o.kind == k, { vm.updateItem(i, o.copy(kind = k)) }, modifier = Modifier.size(52.dp).testTag("shape_$k")) { Icon(ic, listOf("Line", "Arrow", "Box", "Circle")[k]) }
        }
    }
    ColorRow(o.color) { vm.updateItem(i, o.copy(color = it)) }
    SliderRow("Thickness", o.width, 0.5f..12f, "%.1f".format(o.width), "shape_width") { vm.updateItem(i, o.copy(width = it), record = false) }
    if (o.kind >= 2) Row2("Fill") { Switch(o.fill, { vm.updateItem(i, o.copy(fill = it)) }, modifier = Modifier.testTag("shape_fill")) }
}

@Composable
private fun LinkSheet(vm: EditVm) {
    val area = vm.linkArea ?: return
    var mode by remember { mutableIntStateOf(0) }
    var url by remember { mutableStateOf("https://") }
    var pg by remember { mutableStateOf("") }
    val n = vm.doc?.pageCount ?: 1
    Title("Link this area")
    Seg(listOf("Open a website", "Go to a page"), mode, "link_mode") { mode = it }
    if (mode == 0) OutlinedTextField(url, { url = it.trim() }, singleLine = true, label = { Text("Web address") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("link_url"))
    else OutlinedTextField(pg, { pg = it.filter { c -> c.isDigit() }.take(5) }, singleLine = true, label = { Text("Page (1–$n)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("link_page"))
    val ok = if (mode == 0) url.length > 9 && url.contains('.') else pg.toIntOrNull()?.let { it in 1..n } == true
    Buttons("Cancel" to { vm.linkArea = null; vm.sheet = EditSheet.NONE }, "Add link" to {
        vm.addLink(LinkSpec(area.first, area.second, if (mode == 0) url else null, if (mode == 1) pg.toInt() - 1 else null)); vm.linkArea = null; vm.sheet = EditSheet.NONE
    }, enabledLast = ok, tags = listOf("link_cancel", "link_add"))
}

// ======================= Redact =======================

@Composable
private fun RedactSheet(vm: EditVm) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    Title("Remove for good", "Removed text is really taken out of the PDF, not just covered.")
    Seg(listOf("Draw box", "Select text", "Find & remove"), vm.redactMode, "redact_mode") { vm.redactMode = it }
    when (vm.redactMode) {
        0, 1 -> {
            Text(if (vm.redactMode == 0) "Drag a box over anything on the page — words and pictures under it are removed and a black box marks the spot."
                else "Drag across the words you want gone, then tap Remove selected words.",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
            Buttons((if (vm.redactMode == 0) "Draw a box" else "Select words") to { vm.drawing = true; vm.sheet = EditSheet.NONE }, tags = listOf("redact_start"))
        }
        else -> {
            var term by remember { mutableStateOf("") }
            var found by remember { mutableStateOf<List<Found>?>(null) }
            var links by remember { mutableStateOf<Map<Int, Set<Int>>>(emptyMap()) }
            var withLinks by remember { mutableStateOf(true) }
            var busy by remember { mutableStateOf(false) }
            var list by remember { mutableStateOf(EditStore.cleanup(ctx)) }
            LaunchedEffect(term) {
                found = null; if (term.trim().length < 2) return@LaunchedEffect
                kotlinx.coroutines.delay(350); busy = true
                found = vm.findAll(term); links = vm.linksWith(term); busy = false
            }
            OutlinedTextField(term, { term = it }, singleLine = true, leadingIcon = { Icon(Ic.Search, null) }, placeholder = { Text("e.g. @freepdfhall") },
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("redact_find"))
            val f = found
            Text(when { busy -> "Looking through every page…"; f == null -> "Type at least 2 letters"; else -> "Found ${f.size} time${if (f.size == 1) "" else "s"} on ${f.map { it.page }.distinct().size} pages" + if (links.isNotEmpty()) " · also ${links.values.sumOf { it.size }} web links" else "" },
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).testTag("redact_count"))
            if (links.isNotEmpty()) Row2("Also remove the links they open") { Switch(withLinks, { withLinks = it }) }
            Text("My cleanup list", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 24.dp, top = 10.dp, bottom = 6.dp))
            Row(Modifier.padding(horizontal = 20.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                list.forEach { t -> InputChip(false, { term = t }, { Text(t) }, trailingIcon = { Icon(Ic.Close, "Remove $t from the list", Modifier.size(16.dp).clickable { list = list - t; EditStore.setCleanup(ctx, list) }) }) }
                AssistChip({ if (term.isNotBlank()) { list = (list + term.trim()).distinct(); EditStore.setCleanup(ctx, list) } }, { Text("Add") }, leadingIcon = { Icon(Ic.Add, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("cleanup_add"))
            }
            Buttons("Clean with list" to {
                scope.launch { busy = true; var n = 0; for (t in list) { val fl = vm.findAll(t); n += fl.size; vm.removeEverywhere(fl, vm.linksWith(t)) }; busy = false; vm.message = "Cleaned $n places"; vm.sheet = EditSheet.NONE }
            }, "Remove all ${f?.size ?: 0}" to { vm.removeEverywhere(f.orEmpty(), if (withLinks) links else emptyMap()); vm.message = "Removed ${f?.size ?: 0} places"; vm.sheet = EditSheet.NONE },
                enabledLast = !f.isNullOrEmpty() || links.isNotEmpty(), tags = listOf("cleanup_run", "redact_remove_all"))
        }
    }
}

// ======================= Repeated items =======================

@Composable
private fun RepeatedSheet(vm: EditVm) {
    val list = vm.repeated
    val n = vm.doc?.pageCount ?: 0
    val focus = vm.repeatedFocus
    if (focus != null) {
        Title(focus.label, "Found on ${focus.pages.size} of $n pages")
        BeforeAfter(vm, focus)
        Buttons("Back" to { vm.repeatedFocus = null }, "Remove from all" to { vm.removeRepeated(focus); vm.repeatedFocus = null; vm.sheet = EditSheet.NONE }, tags = listOf("rep_back", "rep_remove_all"))
        return
    }
    if (list == null) {
        Title("Finding repeated items"); Text("Reading page ${vm.repeatedProgress.first + 1} of ${vm.repeatedProgress.second}", Modifier.padding(horizontal = 24.dp))
        LinearWavyProgressIndicator(progress = { if (vm.repeatedProgress.second == 0) 0f else vm.repeatedProgress.first / vm.repeatedProgress.second.toFloat() }, modifier = Modifier.padding(24.dp).fillMaxWidth())
        return
    }
    val removable = list.filter { !it.keep }
    Title(if (removable.isEmpty()) "Nothing repeats on most pages" else "Found ${list.size} repeated item${if (list.size == 1) "" else "s"}", "Things that repeat on most pages. Tap one to preview.")
    Column(Modifier.padding(horizontal = 12.dp).testTag("rep_list")) {
        list.forEachIndexed { i, r ->
            Surface(onClick = { if (!r.keep) vm.repeatedFocus = r }, shape = GroupShapes.of(i, list.size), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp).testTag("rep_$i")) {
                Row(Modifier.heightIn(min = 64.dp).padding(start = 16.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(when (r.kind) { Repeated.IMAGE -> Ic.Image; Repeated.LINK -> Ic.Link; else -> if (r.keep) Ic.FormatListNumbered else Ic.Notes }, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(r.label, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (r.keep) "Looks like real page numbers · kept" else "${r.pages.size} of $n pages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (r.keep) Text("Keep", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else Button(onClick = { vm.removeRepeated(r) }, modifier = Modifier.testTag("rep_remove_$i")) { Text("Remove") }
                }
            }
        }
    }
    Row(Modifier.padding(start = 16.dp, end = 20.dp, top = 12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton({ vm.pickRepeated = true; vm.sheet = EditSheet.NONE }, Modifier.testTag("rep_tap")) { Icon(Ic.TouchApp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Or tap anything on the page") }
        Spacer(Modifier.weight(1f))
        if (removable.size > 1) Button({ removable.forEach { vm.removeRepeated(it) }; vm.sheet = EditSheet.NONE }, Modifier.testTag("rep_remove_n")) { Text("Remove ${removable.size}") }
    }
    Text("Removing other people’s watermarks and sharing the PDF again can get posts reported.", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
}

/** The first page it's on: before, and after with it gone (page colour over it). */
@Composable
private fun BeforeAfter(vm: EditVm, r: Repeated) {
    val doc = vm.doc ?: return
    val p = r.pages.firstOrNull() ?: return
    val bmp by produceState<Bitmap?>(null, p) { value = doc.render(p, 520) }
    val m = vm.models[p]
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (after in listOf(false, true)) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (after) "After" else "Before", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 6.dp))
            Box(Modifier.fillMaxWidth().aspectRatio((m?.w ?: 595f) / (m?.h ?: 842f)).clip(RoundedCornerShape(8.dp)).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))) {
                bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                if (after && m != null) Canvas(Modifier.fillMaxSize()) {
                    val k = size.width / m.w
                    r.removal[p]?.forEach { (op, gs) ->
                        m.ops.getOrNull(op)?.glyphs?.forEach { g -> if (gs.isEmpty() || g.index in gs) drawRect(Color.White, Offset(g.box.left * k - 1, g.box.top * k - 1), androidx.compose.ui.geometry.Size(g.box.width() * k + 2, g.box.height() * k + 2)) }
                        m.images.firstOrNull { it.op == op }?.let { drawRect(Color.White, Offset(it.box.left * k, it.box.top * k), androidx.compose.ui.geometry.Size(it.box.width() * k, it.box.height() * k)) }
                    }
                    if (r.kind == Repeated.LINK) drawRect(Color.White, Offset(r.box.left * k, r.box.top * k), androidx.compose.ui.geometry.Size(r.box.width() * k, r.box.height() * k))
                }
            }
        }
    }
}

// ======================= Clean scan =======================

@Composable
private fun CleanSheet(vm: EditVm) {
    val doc = vm.doc ?: return
    val p = vm.page
    val bmp by produceState<Bitmap?>(null, p) { value = doc.render(p, 720) }
    val cleaned by produceState<Bitmap?>(null, bmp, vm.cleanStrength) { val b = bmp; value = if (b == null) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Clean.apply(b.copy(Bitmap.Config.ARGB_8888, true), vm.cleanStrength) } }
    var split by remember { mutableFloatStateOf(0.5f) }
    var w by remember { mutableIntStateOf(1) }
    Title("Clean scan", "Faint grey or coloured watermarks fade; black text stays sharp.")
    val m = vm.models[p]
    Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().aspectRatio((m?.w ?: 595f) / (m?.h ?: 842f)).clip(RoundedCornerShape(8.dp)).background(Color.White)
        .onSizeChanged { w = it.width }.pointerInput(Unit) { detectDragGestures { ch, d -> ch.consume(); split = (split + d.x / w).coerceIn(0.05f, 0.95f) } }.testTag("clean_preview")) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
        cleaned?.let { c -> Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { cv -> cv.nativeCanvas.drawBitmap(c, android.graphics.Rect((c.width * split).toInt(), 0, c.width, c.height),
                android.graphics.RectF(size.width * split, 0f, size.width, size.height), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)) }
            drawRect(Color(0xFF386947), Offset(size.width * split - 1.5f, 0f), androidx.compose.ui.geometry.Size(3f, size.height))
        } }
        Text("Before", Modifier.align(Alignment.TopStart).padding(8.dp).background(Color(0xCC1F1F1F), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
        Text("After", Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color(0xCC1F1F1F), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
    SliderRow("Strength", vm.cleanStrength, 0f..1f, "${(vm.cleanStrength * 100).roundToInt()}%", "clean_strength") { vm.cleanStrength = it }
    val scans = remember(vm.models.size) { vm.scanPages() }
    Buttons("This page" to { vm.applyClean(listOf(p)); vm.sheet = EditSheet.NONE }, "All ${maxOf(scans.size, doc.pageCount)} pages" to {
        vm.applyClean((0 until doc.pageCount).toList()); vm.sheet = EditSheet.NONE }, tags = listOf("clean_page", "clean_all"))
}

// ======================= More tools =======================

@Composable
private fun MoreSheet(vm: EditVm) {
    Title("More tools")
    val rows = listOf(
        Triple(Ic.BrandingWatermark, "Watermark" to "Your logo or text on every page") { vm.sheet = EditSheet.WATERMARK },
        Triple(Ic.Signature, "Sign" to "Draw once, place anywhere") { vm.sheet = EditSheet.SIGN },
        Triple(Ic.FormatListNumbered, "Page numbers" to "And headers and footers") { vm.sheet = EditSheet.NUMBERS },
        Triple(Ic.Lock, "Password" to "Lock, permissions, or remove") { vm.sheet = EditSheet.PASSWORD },
        Triple(Ic.FindReplace, "Find repeated items" to "Remove watermarks and junk") { vm.sheet = EditSheet.REPEATED },
        Triple(Ic.AutoFixHigh, "Clean scan" to "Fade faint marks on scans") { vm.sheet = EditSheet.CLEAN },
    )
    Column(Modifier.padding(horizontal = 12.dp)) {
        rows.forEachIndexed { i, (icon, t, act) ->
            Surface(onClick = act, shape = GroupShapes.of(i, rows.size), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp).testTag("more_$i")) {
                Row(Modifier.heightIn(min = 60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = 16.dp)) { Text(t.first, style = MaterialTheme.typography.bodyLarge); Text(t.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

// ======================= Watermark =======================

@Composable
private fun WatermarkSheet(vm: EditVm) {
    val n = vm.doc?.pageCount ?: 1
    WatermarkPanel(vm.edits.watermark ?: WatermarkSpec(), n, vm.page, preview = { vm.doc }, logoOf = { vm.logoBitmap(it) },
        removable = vm.hasOurWatermark, onRemoveOurs = { vm.removeOurWatermark(); vm.message = "PageOne watermark removed"; vm.sheet = EditSheet.NONE },
        copyIn = { vm.copyIn(it)?.path }) { spec -> vm.setWatermark(spec); vm.sheet = EditSheet.NONE; vm.message = "Watermark added" }
}

/** Watermark settings with a live preview. Used in Edit PDF and for many PDFs at once from Home. */
@Composable
fun WatermarkPanel(start: WatermarkSpec, pages: Int, previewPage: Int, preview: () -> com.sushant.pageone.pdf.PdfDoc?, logoOf: (String?) -> Bitmap?,
                   removable: Boolean = false, onRemoveOurs: () -> Unit = {}, copyIn: (Uri) -> String?, actionLabel: String = "Add to $pages page${if (pages == 1) "" else "s"}", onApply: (WatermarkSpec) -> Unit) {
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(start) }
    var presets by remember { mutableStateOf(EditStore.presets(ctx)) }
    var naming by remember { mutableStateOf(false) }
    var range by remember { mutableIntStateOf(if (start.fromPage > 0 || start.toPage < pages - 1) 1 else 0) }
    var from by remember { mutableStateOf("${start.fromPage + 1}") }
    var to by remember { mutableStateOf("${minOf(start.toPage, pages - 1) + 1}") }
    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) copyIn(u)?.let { s = s.copy(logo = it, kind = if (s.kind == WatermarkSpec.TEXT) WatermarkSpec.BOTH else s.kind) } }
    Title("Watermark")
    // live preview on the current page
    val doc = preview()
    val bmp by produceState<Bitmap?>(null, doc, previewPage) { value = doc?.render(previewPage, 600) }
    val sz = doc?.sizes?.getOrNull(previewPage)
    Box(Modifier.padding(horizontal = 40.dp).fillMaxWidth().aspectRatio((sz?.width ?: 595f) / (sz?.height ?: 842f)).heightIn(max = 300.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).testTag("wm_preview")) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
        Canvas(Modifier.fillMaxSize()) { drawIntoCanvas { cv -> val k = size.width / (sz?.width ?: 595f); cv.nativeCanvas.save(); cv.nativeCanvas.scale(k, k)
            Painter.watermark(cv.nativeCanvas, sz?.width ?: 595f, sz?.height ?: 842f, s, logoOf(s.logo)); cv.nativeCanvas.restore() } }
    }
    Seg(listOf("Logo", "Text", "Both"), s.kind, "wm_kind") { s = s.copy(kind = it); if (it != WatermarkSpec.TEXT && s.logo == null) pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    if (s.kind != WatermarkSpec.TEXT) Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton({ pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Icon(Ic.Image, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (s.logo == null) "Choose logo" else "Change logo") }
    }
    if (s.kind != WatermarkSpec.LOGO) OutlinedTextField(s.text, { s = s.copy(text = it) }, singleLine = true, label = { Text("Text") }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("wm_text"))
    Seg(listOf("Diagonal", "Band", "Tiled", "Corner"), s.position, "wm_pos") { s = s.copy(position = it, rotation = if (it == WatermarkSpec.DIAGONAL || it == WatermarkSpec.TILED) (if (s.rotation == 0f) -32f else s.rotation) else 0f) }
    SliderRow("See-through", 1f - s.opacity, 0f..0.97f, "${((1f - s.opacity) * 100).roundToInt()}%", "wm_opacity") { s = s.copy(opacity = 1f - it) }
    SliderRow("Size", s.size, 0.15f..1f, "${(s.size * 100).roundToInt()}%", "wm_size") { s = s.copy(size = it) }
    SliderRow("Rotation", s.rotation, -90f..90f, "${s.rotation.roundToInt()}°", "wm_rot") { s = s.copy(rotation = it.roundToInt().toFloat()) }
    ColorRow(s.color) { s = s.copy(color = it) }
    Seg(listOf("All pages", "Some pages"), range, "wm_range") { range = it }
    if (range == 1) Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(from, { from = it.filter { c -> c.isDigit() }.take(5) }, singleLine = true, label = { Text("From") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        OutlinedTextField(to, { to = it.filter { c -> c.isDigit() }.take(5) }, singleLine = true, label = { Text("To") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
    }
    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { (name, p) -> FilterChip(false, { s = p.copy(fromPage = s.fromPage, toPage = s.toPage) }, { Text(name) }, leadingIcon = { Icon(Ic.Bookmark, null, Modifier.size(16.dp)) }) }
        AssistChip({ naming = true }, { Text("Save as preset") }, leadingIcon = { Icon(Ic.Add, null, Modifier.size(18.dp)) }, modifier = Modifier.testTag("wm_save_preset"))
    }
    if (removable) TextButton(onRemoveOurs, Modifier.padding(horizontal = 12.dp).testTag("wm_remove_ours")) { Icon(Ic.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Remove the watermark PageOne added before") }
    Buttons(actionLabel to {
        val f = if (range == 1) (from.toIntOrNull() ?: 1) - 1 else 0; val t = if (range == 1) (to.toIntOrNull() ?: pages) - 1 else Int.MAX_VALUE
        onApply(s.copy(fromPage = f.coerceAtLeast(0), toPage = t))
    }, tags = listOf("wm_apply"))
    if (naming) {
        var name by remember { mutableStateOf("My channel watermark") }
        AlertDialog(onDismissRequest = { naming = false }, title = { Text("Name this preset") }, text = { OutlinedTextField(name, { name = it.take(40) }, singleLine = true) },
            confirmButton = { TextButton({ EditStore.addPreset(ctx, name.ifBlank { "Watermark" }, s); presets = EditStore.presets(ctx); naming = false }) { Text("Save") } },
            dismissButton = { TextButton({ naming = false }) { Text("Cancel") } })
    }
}

// ======================= Sign =======================

@Composable
private fun SignSheet(vm: EditVm) {
    val ctx = LocalContext.current
    val strokes = remember { mutableStateListOf<List<PointF>>() }
    var cur by remember { mutableStateOf<List<PointF>>(emptyList()) }
    var color by remember { mutableIntStateOf(InkColors[0]) }
    var saved by remember { mutableStateOf(EditStore.signatures(ctx)) }
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize(1, 1)) }
    fun place(s: List<List<PointF>>) {
        val w = 170f; val aspect = size.height.toFloat() / size.width.coerceAtLeast(1)
        vm.add(Overlay.Ink(vm.page, vm.center(vm.page, w, w * aspect), s, color, 1.6f)); vm.sheet = EditSheet.NONE
    }
    Title("Your signature")
    Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(170.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        .onSizeChanged { size = it }
        .pointerInput(Unit) {
            detectDragGestures(onDragStart = { o -> cur = listOf(PointF(o.x / size.width, o.y / size.height)) }, onDragEnd = { if (cur.size > 1) strokes += cur; cur = emptyList() }) { ch, _ ->
                ch.consume(); cur = cur + PointF(ch.position.x / size.width, ch.position.y / size.height)
            }
        }.testTag("sign_pad")) {
        Canvas(Modifier.fillMaxSize()) {
            drawLine(Color(0xFFBBBBBB), Offset(24.dp.toPx(), size.height - 30.dp.toPx()), Offset(size.width - 24.dp.toPx(), size.height - 30.dp.toPx()), 1.dp.toPx())
            for (s in strokes + listOf(cur)) if (s.size > 1) {
                val path = Path(); path.moveTo(s[0].x * size.width, s[0].y * size.height); s.drop(1).forEach { path.lineTo(it.x * size.width, it.y * size.height) }
                drawPath(path, Color(color), style = Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
        }
        if (strokes.isEmpty() && cur.isEmpty()) Text("Sign above the line", Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 8.dp), color = Color(0xFF999999), style = MaterialTheme.typography.bodySmall)
    }
    Row(Modifier.padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        InkColors.take(3).forEach { c -> Box(Modifier.size(32.dp).clip(CircleShape).background(Color(c)).border(if (c == color) 3.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape).clickable { color = c }) }
        Spacer(Modifier.weight(1f))
        TextButton({ strokes.clear() }, Modifier.testTag("sign_clear")) { Icon(Ic.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Clear") }
    }
    if (saved.isNotEmpty()) {
        Text("Saved signatures · tap to place", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 24.dp, bottom = 6.dp))
        Row(Modifier.padding(horizontal = 20.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            saved.forEachIndexed { i, sig ->
                Box(Modifier.size(110.dp, 48.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).clickable { place(sig) }.testTag("sign_saved_$i")) {
                    Canvas(Modifier.fillMaxSize().padding(4.dp)) { for (s in sig) if (s.size > 1) { val path = Path(); path.moveTo(s[0].x * size.width, s[0].y * size.height); s.drop(1).forEach { path.lineTo(it.x * size.width, it.y * size.height) }; drawPath(path, Color(0xFF1F1F1F), style = Stroke(1.5.dp.toPx())) } }
                }
            }
        }
    }
    Buttons("Save signature" to { if (strokes.isNotEmpty()) { EditStore.addSignature(ctx, strokes.toList()); saved = EditStore.signatures(ctx); vm.message = "Signature saved" } },
        "Place" to { place(strokes.toList()) }, enabledLast = strokes.isNotEmpty(), tags = listOf("sign_save", "sign_place"))
}

// ======================= Page numbers =======================

@Composable
private fun NumbersSheet(vm: EditVm) {
    val n = vm.doc?.pageCount ?: 1
    var s by remember { mutableStateOf(vm.edits.numbers ?: NumberSpec()) }
    Title("Page numbers, header and footer")
    Row2("Page numbers") { Switch(s.numbers, { s = s.copy(numbers = it) }, modifier = Modifier.testTag("pn_on")) }
    if (s.numbers) Seg(listOf("3", "3 / $n", "Page 3 of $n"), s.format, "pn_fmt") { s = s.copy(format = it) }
    Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(150.dp, 120.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)).padding(8.dp)) {
            for (i in 0 until 6) {
                val col = i % 3; val top = i < 3
                Box(Modifier.align(BiasAlign(col - 1f, if (top) -1f else 1f)).size(40.dp, 22.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (s.position == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh).clickable { s = s.copy(position = i) }.testTag("pn_pos_$i"))
            }
        }
        Column(Modifier.padding(start = 16.dp)) {
            Text("Position", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(listOf("Top · left", "Top · centre", "Top · right", "Bottom · left", "Bottom · centre", "Bottom · right")[s.position], style = MaterialTheme.typography.bodyLarge)
            Text("Start at", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton({ s = s.copy(start = (s.start - 1).coerceAtLeast(0)) }, Modifier.size(36.dp).testTag("pn_minus")) { Icon(Ic.Remove, "Less") }
                Text("${s.start}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp).testTag("pn_start"))
                FilledTonalIconButton({ s = s.copy(start = s.start + 1) }, Modifier.size(36.dp).testTag("pn_plus")) { Icon(Ic.Add, "More") }
            }
        }
    }
    OutlinedTextField(s.header, { s = s.copy(header = it) }, singleLine = true, label = { Text("Header") }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("pn_header"))
    OutlinedTextField(s.footer, { s = s.copy(footer = it) }, singleLine = true, label = { Text("Footer") }, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().testTag("pn_footer"))
    Seg(listOf("All pages", "Skip first page"), if (s.skipFirst) 1 else 0, "pn_skip") { s = s.copy(skipFirst = it == 1) }
    Buttons(*(if (vm.edits.numbers != null) arrayOf("Remove" to { vm.setNumbers(null); vm.sheet = EditSheet.NONE }) else emptyArray()),
        "Add to $n pages" to { vm.setNumbers(s); vm.sheet = EditSheet.NONE; vm.message = "Page numbers added" }, enabledLast = s.numbers || s.header.isNotBlank() || s.footer.isNotBlank(),
        tags = if (vm.edits.numbers != null) listOf("pn_remove", "pn_apply") else listOf("pn_apply"))
}

private fun BiasAlign(h: Float, v: Float) = androidx.compose.ui.BiasAlignment(h, v)

// ======================= Password =======================

@Composable
private fun PasswordSheet(vm: EditVm) {
    var mode by remember { mutableIntStateOf(0) }
    var pw by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var print by remember { mutableStateOf(true) }
    var copy by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(true) }
    Title("Password")
    Seg(listOf("Lock", "Remove password"), mode, "pw_mode") { mode = it }
    if (mode == 0) {
        OutlinedTextField(pw, { pw = it }, singleLine = true, label = { Text("Password") }, visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { IconButton({ show = !show }) { Icon(if (show) Ic.VisibilityOff else Ic.Visibility, if (show) "Hide" else "Show") } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().testTag("pw_field"))
        OutlinedTextField(again, { again = it }, singleLine = true, label = { Text("Type it again") }, visualTransformation = PasswordVisualTransformation(),
            isError = again.isNotEmpty() && again != pw, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().testTag("pw_again"))
        Text("Without the password, people can…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 24.dp, top = 6.dp))
        Row2("Print") { Switch(print, { print = it }, modifier = Modifier.testTag("pw_print")) }
        Row2("Copy text") { Switch(copy, { copy = it }, modifier = Modifier.testTag("pw_copy")) }
        Row2("Edit or fill in") { Switch(edit, { edit = it }, modifier = Modifier.testTag("pw_edit")) }
        Row2("Need the password just to open it") { Switch(open, { open = it }, modifier = Modifier.testTag("pw_open")) }
        Text("Keep the password safe: PageOne can’t get it back for you.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        Buttons("Lock PDF" to { vm.setPassword(PasswordSpec(false, pw, open, print, copy, edit)); vm.sheet = EditSheet.NONE; vm.message = "Locked when you save" },
            enabledLast = pw.length >= 4 && pw == again, tags = listOf("pw_lock"))
    } else {
        Text(if (vm.isProtected) "This PDF has a password. Saving removes it, so it opens without one." else "This PDF doesn’t have a password.",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
        Buttons("Remove password" to { vm.setPassword(PasswordSpec(true, "", false, true, true, true)); vm.sheet = EditSheet.NONE; vm.message = "Password removed when you save" },
            enabledLast = vm.isProtected, tags = listOf("pw_remove"))
    }
}

// ======================= Crop (replace a picture: same shape as the old one) =======================

@Composable
fun CropDialog(file: String, aspect: Float, onDone: (RectF) -> Unit, onCancel: () -> Unit) {
    val bmp = remember(file) { runCatching { BitmapFactory.decodeFile(file, BitmapFactory.Options().apply { inSampleSize = 2 }) }.getOrNull() }
    var box by remember { mutableStateOf(androidx.compose.ui.unit.IntSize(1, 1)) }
    var scale by remember { mutableFloatStateOf(1f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    Dialog(onCancel, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF111111)).statusBarsPadding().navigationBarsPadding().testTag("crop_dialog")) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onCancel) { Icon(Ic.Close, "Cancel", tint = Color.White) }
                Text("Fit your photo", color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Button({
                    val b = bmp ?: return@Button onCancel()
                    // the frame is the middle of the screen; work out which part of the photo sits inside it
                    val frame = frameOf(box, aspect)
                    val fit = minOf(box.width / b.width.toFloat(), box.height / b.height.toFloat()) * scale
                    val imgL = box.width / 2f - b.width * fit / 2 + off.x; val imgT = box.height / 2f - b.height * fit / 2 + off.y
                    val l = ((frame.left - imgL) / (b.width * fit)).coerceIn(0f, 1f); val t = ((frame.top - imgT) / (b.height * fit)).coerceIn(0f, 1f)
                    val r = ((frame.right - imgL) / (b.width * fit)).coerceIn(0f, 1f); val btm = ((frame.bottom - imgT) / (b.height * fit)).coerceIn(0f, 1f)
                    onDone(RectF(l, t, maxOf(r, l + 0.01f), maxOf(btm, t + 0.01f)))
                }, Modifier.testTag("crop_use")) { Text("Use") }
            }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().onSizeChanged { box = it }.pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ -> scale = (scale * zoom).coerceIn(0.5f, 6f); off += pan }
            }) {
                bmp?.let { b ->
                    Canvas(Modifier.fillMaxSize()) {
                        val fit = minOf(size.width / b.width, size.height / b.height) * scale
                        drawIntoCanvas { cv -> cv.nativeCanvas.drawBitmap(b, null, android.graphics.RectF(size.width / 2 - b.width * fit / 2 + off.x, size.height / 2 - b.height * fit / 2 + off.y,
                            size.width / 2 + b.width * fit / 2 + off.x, size.height / 2 + b.height * fit / 2 + off.y), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)) }
                        val f = frameOf(androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()), aspect)
                        val dim = Color.Black.copy(alpha = 0.55f)
                        drawRect(dim, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, f.top)); drawRect(dim, Offset(0f, f.bottom), androidx.compose.ui.geometry.Size(size.width, size.height - f.bottom))
                        drawRect(dim, Offset(0f, f.top), androidx.compose.ui.geometry.Size(f.left, f.height())); drawRect(dim, Offset(f.right, f.top), androidx.compose.ui.geometry.Size(size.width - f.right, f.height()))
                        drawRect(Color.White, Offset(f.left, f.top), androidx.compose.ui.geometry.Size(f.width(), f.height()), style = Stroke(2.dp.toPx()))
                    }
                }
            }
            Text("Same shape as the old picture · drag and pinch to choose what shows", color = Color(0xFFDDDDDD), style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().padding(16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

private fun frameOf(box: androidx.compose.ui.unit.IntSize, aspect: Float): RectF {
    val maxW = box.width * 0.86f; val maxH = box.height * 0.8f
    var w = maxW; var h = w / aspect.coerceIn(0.1f, 10f)
    if (h > maxH) { h = maxH; w = h * aspect }
    return RectF((box.width - w) / 2, (box.height - h) / 2, (box.width + w) / 2, (box.height + h) / 2)
}
