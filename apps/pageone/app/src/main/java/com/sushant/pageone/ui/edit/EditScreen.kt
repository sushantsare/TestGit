package com.sushant.pageone.ui.edit

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.sushant.pageone.PageOneApp
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.pdf.edit.*
import com.sushant.pageone.ui.MainVm
import com.sushant.pageone.ui.theme.Ic
import kotlin.math.roundToInt

/** Password of the PDF being edited, handed over by the reader (never put in a route). */
object EditSession { var password: String? = null }

private val Amber = Color(0xFFC98A1A)
private val Moved = Color(0xFF7CC48E)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditScreen(main: MainVm, nav: NavHostController, ref: DocRef, startPage: Int) {
    val app = LocalContext.current.applicationContext as PageOneApp
    val vm: EditVm = viewModel(key = "edit:" + ref.uri, initializer = { EditVm(app, ref, EditSession.password, startPage) })
    val doc = vm.doc
    var leave by remember { mutableStateOf(false) }
    LaunchedEffect(vm.message) { vm.message?.let { main.message(it); vm.message = null } }
    LaunchedEffect(doc) { if (doc != null) { vm.findRepeated(); vm.checkOurWatermark() } }
    // the list of repeated items comes up by itself once, when Edit opens and something repeats
    LaunchedEffect(vm.repeated) { val r = vm.repeated; if (r != null && !vm.repeatedShown && r.any { !it.keep }) { vm.repeatedShown = true; vm.sheet = EditSheet.REPEATED } }
    BackHandler {
        when {
            vm.editing != null -> vm.commitEditing()
            vm.sheet != EditSheet.NONE -> vm.sheet = EditSheet.NONE
            vm.sel != null -> vm.sel = null
            vm.drawing -> vm.drawing = false
            vm.hasChanges -> leave = true
            else -> nav.popBackStack()
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh).testTag("edit_screen")) {
        when {
            vm.failed != null -> Text(vm.failed!!, Modifier.align(Alignment.Center).padding(32.dp), style = MaterialTheme.typography.bodyLarge)
            doc == null -> LoadingIndicator(Modifier.align(Alignment.Center))
            else -> {
                val list = rememberLazyListState(initialFirstVisibleItemIndex = startPage.coerceAtLeast(0))
                LaunchedEffect(list.firstVisibleItemIndex) { vm.page = list.firstVisibleItemIndex }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val viewW = constraints.maxWidth
                    LazyColumn(state = list, modifier = Modifier.fillMaxSize().testTag("edit_pages"), contentPadding = PaddingValues(top = 108.dp, bottom = 140.dp, start = 10.dp, end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally, userScrollEnabled = !vm.drawing) {
                        items(doc.pageCount) { i -> EditPage(vm, i, (viewW - with(LocalDensity.current) { 20.dp.roundToPx() }).coerceAtMost(with(LocalDensity.current) { 720.dp.roundToPx() })) }
                    }
                }
            }
        }
        EditTop(vm, onBack = { if (vm.editing != null) vm.commitEditing() else if (vm.hasChanges) leave = true else nav.popBackStack() })
        val bottomMod = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
        if (doc != null) when {
            vm.editing != null -> EditingBar(vm, bottomMod)
            else -> Column(bottomMod, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectionBar(vm)
                if (vm.drawing) DrawingHint(vm)
                EditToolbar(vm)
            }
        }
    }
    EditSheets(vm, main)
    if (vm.askSave || leave) SaveEditsDialog(vm, leaving = leave, onDismiss = { vm.askSave = false; leave = false },
        onDiscard = { leave = false; vm.discardAll(); nav.popBackStack() }) { asCopy ->
        vm.askSave = false; leave = false
        vm.save(asCopy) { msg, newRef ->
            nav.popBackStack()
            // back in the reader, reopen what was saved so the edits show
            if (newRef != null) { nav.popBackStack(); nav.navigate(MainVm.readerRoute(newRef, vm.page)); main.message(msg) } else main.message(msg)
        }
    }
}

@Composable
private fun EditTop(vm: EditVm, onBack: () -> Unit) {
    val title = when {
        vm.editing != null -> "Editing text"
        vm.sel is Sel.Image || (vm.sel as? Sel.Item)?.let { vm.edits.overlays.getOrNull(it.index) is Overlay.Picture } == true -> "Picture"
        vm.tool == EditTool.REDACT -> "Redact"
        else -> "Edit PDF"
    }
    com.sushant.pageone.ui.reader.ReaderTop(title, vm.ref.name.removeSuffix(".pdf") + " · p.${vm.page + 1}", onBack = onBack) {
        com.sushant.pageone.ui.components.ActionGroup(listOf(
            com.sushant.pageone.ui.components.GroupAction(Ic.Undo, "Undo", "edit_undo", enabled = vm.canUndo) { vm.undo() },
            com.sushant.pageone.ui.components.GroupAction(Ic.Redo, "Redo", "edit_redo", enabled = vm.canRedo) { vm.redo() },
        ), container = com.sushant.pageone.ui.reader.floatColor, elevation = 3.dp, size = 52.dp)
    }
}

// ======================= one page =======================

@Composable
private fun EditPage(vm: EditVm, index: Int, widthPx: Int) {
    val doc = vm.doc ?: return
    val density = LocalDensity.current
    LaunchedEffect(index) { vm.model(index) }
    val m = vm.models[index]
    val size = doc.sizes[index]
    val pw = m?.w ?: size.width; val ph = m?.h ?: size.height
    val k = widthPx / pw                      // pixels per point
    val hPx = (ph * k).roundToInt()
    val bmp by produceState<Bitmap?>(null, index, widthPx) { value = doc.render(index, widthPx) }
    val strength = vm.edits.cleanScan[index]
    val cleaned by produceState<Bitmap?>(null, bmp, strength) {
        val b = bmp; value = if (b != null && strength != null) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Clean.apply(b.copy(Bitmap.Config.ARGB_8888, true), strength) } else null
    }
    val e = vm.edits
    val editingHere = vm.editing?.takeIf { it.page == index }
    val pageBg = Color.White

    Box(Modifier.size(with(density) { widthPx.toDp() }, with(density) { hPx.toDp() }).shadow(1.dp).background(Color.White).testTag("edit_page_$index")
        .pointerInput(index, vm.tool, vm.drawing, m, vm.redactMode) {
            if (m == null) return@pointerInput
            if (vm.drawing) {
                var start: Offset? = null
                detectDragGestures(onDragStart = { start = it; vm.dragBox = index to RectF(it.x / k, it.y / k, it.x / k, it.y / k) },
                    onDragEnd = { vm.finishDraw(); start = null }, onDragCancel = { vm.dragBox = null }) { ch, _ ->
                    ch.consume(); val s = start ?: return@detectDragGestures
                    val p = ch.position
                    vm.dragBox = index to RectF(minOf(s.x, p.x) / k, minOf(s.y, p.y) / k, maxOf(s.x, p.x) / k, maxOf(s.y, p.y) / k)
                }
            } else detectTapGestures { o ->
                val x = o.x / k; val y = o.y / k
                vm.tapAt(index, x, y)
            }
        }) {
        (cleaned ?: bmp)?.let { Image(it.asImageBitmap(), "Page ${index + 1}", Modifier.fillMaxSize()) }
        if (m != null) Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas { cv ->
                val c = cv.nativeCanvas
                c.save(); c.scale(k, k)
                val white = android.graphics.Paint().apply { color = android.graphics.Color.WHITE }
                val rm = e.removals[index].orEmpty()
                // 1. what's removed or moved away: page colour over it
                for ((op, gs) in rm) m.ops.getOrNull(op)?.glyphs?.forEach { g -> if (gs.isEmpty() || g.index in gs) c.drawRect(RectF(g.box).apply { inset(-0.8f, -0.8f) }, white) }
                for ((op, gs) in rm) if (gs.isEmpty()) m.images.firstOrNull { it.op == op }?.let { c.drawRect(it.box, white) }
                val mv = e.moves[index].orEmpty()
                val edited = e.textEdits[index].orEmpty()
                for (b in m.blocks) if (b.id in edited.keys || b.ops.any { it in mv }) c.drawRect(RectF(b.box).apply { inset(-1f, -1f) }, white)
                for (img in m.images) if (img.op in mv || e.imageBoxes[index]?.containsKey(img.op) == true) c.drawRect(img.box, white)
                // 2. moved paragraphs and pictures: the same pixels, drawn lower or higher
                val src = cleaned ?: bmp
                if (src != null) {
                    val sk = src.width / pw
                    fun copy(from: RectF, to: RectF) = c.drawBitmap(src, android.graphics.Rect((from.left * sk).toInt(), (from.top * sk).toInt(), (from.right * sk).toInt(), (from.bottom * sk).toInt()), to, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                    for (b in m.blocks) if (b.id !in edited.keys) { val dy = b.ops.firstNotNullOfOrNull { mv[it] }; if (dy != null) copy(b.box, RectF(b.box).apply { offset(0f, dy) }) }
                    for (img in m.images) { val to = vm.imageBox(index, img); if (to != null && (img.op in mv || e.imageBoxes[index]?.containsKey(img.op) == true)) copy(img.box, to) }
                }
                // 3. redaction boxes over pictures
                e.imageRedactions[index]?.values?.flatten()?.forEach { c.drawRect(it, android.graphics.Paint().apply { color = android.graphics.Color.BLACK }) }
                // 4. new text for edited paragraphs, then everything added
                for ((id, t) in edited) if (editingHere?.id != id) m.blocks.getOrNull(id)?.let { b -> Painter.draw(c, t.copy(box = vm.shownBox(index, b))) }
                Painter.draw(c, e.overlays.filter { it.page == index })
                e.numbers?.let { Painter.numbers(c, pw, ph, it, index, doc.pageCount) }
                e.watermark?.takeIf { index in it.fromPage..it.toPage }?.let { Painter.watermark(c, pw, ph, it, vm.logoBitmap(it.logo)) }
                c.restore()
            }
            // outlines: paragraphs (Text tool), pictures (Image tool)
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
            fun outline(r: RectF, color: Color, width: Float = 1.3f, dashed: Boolean = true) =
                drawRect(color, Offset((r.left - 2) * k, (r.top - 2) * k), androidx.compose.ui.geometry.Size((r.width() + 4) * k, (r.height() + 4) * k), style = Stroke(width * density.density, pathEffect = if (dashed) dash else null))
            val outlineColor = Color(0xFF7A8A7E)
            if (vm.tool == EditTool.TEXT && editingHere == null) for (b in m.blocks) outline(vm.shownBox(index, b), outlineColor)
            if (vm.tool == EditTool.IMAGE) for (img in m.images) if (!img.inForm) vm.imageBox(index, img)?.let { outline(it, outlineColor) }
            vm.flash[index]?.forEach { outline(it, Moved, 2.2f, dashed = false) }
            vm.dragBox?.takeIf { it.first == index }?.second?.let { r ->
                drawRect(if (vm.tool == EditTool.REDACT) Color.Black.copy(alpha = 0.55f) else Color(0x3338A0FF), Offset(r.left * k, r.top * k), androidx.compose.ui.geometry.Size(r.width() * k, r.height() * k))
            }
            vm.textPick?.takeIf { it.page == index }?.rects?.forEach { r -> drawRect(Color(0x5538A0FF), Offset(r.left * k, r.top * k), androidx.compose.ui.geometry.Size(r.width() * k, r.height() * k)) }
        }
        // selection handles
        val s = vm.sel
        if (m != null && s != null && s.page == index && vm.editing == null) SelectionFrame(vm, index, k)
        if (m != null && editingHere != null) InlineEditor(vm, m, editingHere, k)
    }
}

/** Selected picture or added item: drag to move, drag a corner to resize. */
@Composable
private fun BoxScope.SelectionFrame(vm: EditVm, page: Int, k: Float) {
    val density = LocalDensity.current
    val s = vm.sel ?: return
    val box: RectF = when (s) {
        is Sel.Image -> vm.models[page]?.images?.firstOrNull { it.op == s.op }?.let { vm.imageBox(page, it) }
        is Sel.Item -> vm.edits.overlays.getOrNull(s.index)?.box
        is Sel.Block -> null
    } ?: return
    val primary = MaterialTheme.colorScheme.primary
    var live by remember(s) { mutableStateOf(RectF(box)) }
    LaunchedEffect(box) { live = RectF(box) }
    fun commit() {
        when (s) {
            is Sel.Image -> vm.moveImage(page, s.op, live)
            is Sel.Item -> vm.edits.overlays.getOrNull(s.index)?.let { vm.updateItem(s.index, it.moved(0f, 0f, RectF(live)), record = false) }
            else -> {}
        }
    }
    Box(Modifier.offset { IntOffset((live.left * k).roundToInt(), (live.top * k).roundToInt()) }
        .size(with(density) { (live.width() * k).toDp() }, with(density) { (live.height() * k).toDp() })
        .border(2.dp, primary, RoundedCornerShape(2.dp)).testTag("edit_selection")
        .pointerInput(s) {
            detectDragGestures(onDragStart = { if (s is Sel.Item) vm.beginDrag() }, onDragEnd = { commit() }) { ch, d -> ch.consume(); live = RectF(live).apply { offset(d.x / k, d.y / k) }; if (s is Sel.Item) commit() }
        }) {
        for ((ax, ay) in listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f)) {
            Box(Modifier.align(BiasAlignment(ax * 2 - 1, ay * 2 - 1)).offset(x = if (ax == 0f) (-9).dp else 9.dp, y = if (ay == 0f) (-9).dp else 9.dp)
                .size(22.dp).background(Color.White, CircleShape).border(2.dp, primary, CircleShape)
                .pointerInput(s, ax, ay) {
                    detectDragGestures(onDragStart = { if (s is Sel.Item) vm.beginDrag() }, onDragEnd = { commit() }) { ch, d ->
                        ch.consume()
                        val r = RectF(live)
                        if (ax == 0f) r.left = minOf(r.left + d.x / k, r.right - 8) else r.right = maxOf(r.right + d.x / k, r.left + 8)
                        if (ay == 0f) r.top = minOf(r.top + d.y / k, r.bottom - 8) else r.bottom = maxOf(r.bottom + d.y / k, r.top + 8)
                        live = r; if (s is Sel.Item) commit()
                    }
                }.testTag("edit_handle"))
        }
    }
}

/** Typing into a paragraph, right on the page. */
@Composable
private fun BoxScope.InlineEditor(vm: EditVm, m: PageModel, e: Sel.Block, k: Float) {
    val density = LocalDensity.current
    val b = m.blocks.getOrNull(e.id) ?: return
    val f = vm.fit
    val st = f?.style ?: vm.draftStyle
    val box = vm.shownBox(e.page, b)
    val h = maxOf(f?.height ?: box.height(), box.height())
    val focus = remember { FocusRequester() }
    LaunchedEffect(e) { runCatching { focus.requestFocus() } }
    val over = (f?.overLines ?: 0) > 0 && !vm.keepOverflow
    val fontPx = st.size * k
    val cs = ComposeTextStyle(
        fontSize = with(density) { fontPx.toSp() }, lineHeight = with(density) { (fontPx * st.spacing).toSp() },
        fontFamily = when (st.family) { TextStyle.SERIF -> FontFamily.Serif; TextStyle.MONO -> FontFamily.Monospace; else -> FontFamily.SansSerif },
        fontWeight = if (st.bold) FontWeight.Bold else FontWeight.Normal, fontStyle = if (st.italic) FontStyle.Italic else FontStyle.Normal,
        color = Color(st.color), textAlign = when (st.align) { PageReader.ALIGN_CENTER -> TextAlign.Center; PageReader.ALIGN_RIGHT -> TextAlign.End; PageReader.ALIGN_JUSTIFY -> TextAlign.Justify; else -> TextAlign.Start },
    )
    BasicTextField(vm.draftText, { vm.draftText = it; vm.refit() }, textStyle = cs, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier.offset { IntOffset((box.left * k).roundToInt(), (box.top * k).roundToInt()) }
            .width(with(density) { (box.width() * k).toDp() }).heightIn(min = with(density) { (h * k).toDp() })
            .background(Color.White)
            .border(2.dp, if (over) Amber else MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
            .focusRequester(focus).testTag("edit_text_field"))
}

// ======================= bars =======================

@Composable
private fun EditToolbar(vm: EditVm) {
    fun pick(t: EditTool) {
        if (vm.tool == t) { vm.toolOptions = !vm.toolOptions; if (t == EditTool.ADD || t == EditTool.REDACT || t == EditTool.MORE) vm.sheet = sheetFor(t) }
        else { vm.tool = t; vm.sel = null; vm.drawing = false; vm.textPick = null; vm.toolOptions = false; if (t == EditTool.ADD || t == EditTool.REDACT || t == EditTool.MORE) vm.sheet = sheetFor(t) }
    }
    HorizontalFloatingToolbar(expanded = true, floatingActionButton = {
        FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = { vm.sel = null; vm.askSave = true }, modifier = Modifier.testTag("edit_done")) { Icon(Ic.Check, "Done") }
    }, modifier = Modifier.testTag("edit_toolbar")) {
        com.sushant.pageone.ui.reader.ToolIcon(Ic.TextFields, "Edit text", vm.tool == EditTool.TEXT, { pick(EditTool.TEXT) }, "et_text")
        com.sushant.pageone.ui.reader.ToolIcon(Ic.Image, "Pictures", vm.tool == EditTool.IMAGE, { pick(EditTool.IMAGE) }, "et_image")
        com.sushant.pageone.ui.reader.ToolIcon(Ic.AddBox, "Add", vm.tool == EditTool.ADD, { pick(EditTool.ADD) }, "et_add")
        com.sushant.pageone.ui.reader.ToolIcon(Ic.HideSource, "Redact", vm.tool == EditTool.REDACT, { pick(EditTool.REDACT) }, "et_redact")
        com.sushant.pageone.ui.reader.ToolIcon(Ic.MoreHoriz, "More tools", vm.tool == EditTool.MORE, { pick(EditTool.MORE) }, "et_more")
    }
}

private fun sheetFor(t: EditTool) = when (t) { EditTool.ADD -> EditSheet.ADD; EditTool.REDACT -> EditSheet.REDACT; EditTool.MORE -> EditSheet.MORE; else -> EditSheet.NONE }

@Composable
private fun DrawingHint(vm: EditVm) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.inverseSurface) {
        Row(Modifier.padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (vm.tool == EditTool.REDACT) (if (vm.redactMode == 1) "Drag across the words to remove" else "Drag over what to remove for good") else "Drag over the area to link",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.inverseOnSurface)
            TextButton({ vm.drawing = false; vm.textPick = null }) { Text("Done", color = MaterialTheme.colorScheme.inversePrimary) }
        }
    }
    vm.textPick?.let { f ->
        Button(onClick = { vm.redactFound(f, black = true); vm.textPick = null }, modifier = Modifier.testTag("redact_selected")) { Text("Remove selected words") }
    }
}

/** Under the page while something is selected: picture → Replace · Crop · Delete; added item → its own actions. */
@Composable
private fun SelectionBar(vm: EditVm) {
    val s = vm.sel ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cropFor by remember { mutableStateOf<Pair<String, Float>?>(null) }          // file + aspect
    var replaceOp by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) vm.copyIn(u)?.let { f -> val img = (vm.sel as? Sel.Image); val box = img?.let { im -> vm.models[im.page]?.images?.firstOrNull { it.op == im.op }?.let { vm.imageBox(im.page, it) } }
            cropFor = f.path to (box?.let { it.width() / it.height() } ?: 1f) }
    }
    @Composable fun pill(items: List<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>>) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            items.forEachIndexed { i, (icon, label, act) ->
                val shape = RoundedCornerShape(topStart = if (i == 0) 22.dp else 8.dp, bottomStart = if (i == 0) 22.dp else 8.dp, topEnd = if (i == items.size - 1) 22.dp else 8.dp, bottomEnd = if (i == items.size - 1) 22.dp else 8.dp)
                Surface(onClick = act, shape = shape, color = MaterialTheme.colorScheme.inverseSurface, modifier = Modifier.height(44.dp).testTag("sel_" + label.lowercase().replace(' ', '_'))) {
                    Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.inverseOnSurface); Spacer(Modifier.width(6.dp))
                        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.inverseOnSurface)
                    }
                }
            }
        }
    }
    when (s) {
        is Sel.Image -> pill(listOf(
            Triple(Ic.SwapHoriz, "Replace") { replaceOp = s.page to s.op; pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            Triple(Ic.Crop, "Crop") { replaceOp = s.page to s.op; scope.launch { vm.imageFile(s.page, s.op)?.let { f -> val box = vm.models[s.page]?.images?.firstOrNull { it.op == s.op }?.let { vm.imageBox(s.page, it) }; cropFor = f.path to (box?.let { it.width() / it.height() } ?: 1f) } } },
            Triple(Ic.Delete, "Delete") { vm.deleteImage(s.page, s.op) },
        ))
        is Sel.Item -> {
            val o = vm.edits.overlays.getOrNull(s.index) ?: return
            val del = Triple(Ic.Delete, "Delete") { vm.removeItem(s.index) }
            when (o) {
                is Overlay.Text -> pill(listOf(Triple(Ic.Edit, "Edit text") { vm.sheet = EditSheet.ADD; vm.textBoxEditing = s.index }, del))
                is Overlay.Shape -> pill(listOf(Triple(Ic.Palette, "Style") { vm.sheet = EditSheet.SHAPE }, del))
                is Overlay.Picture -> pill(listOf(Triple(Ic.Crop, "Crop") { cropFor = o.file to (o.box.width() / o.box.height()); replaceOp = -1 to s.index }, del))
                else -> pill(listOf(del))
            }
        }
        is Sel.Block -> {}
    }
    cropFor?.let { (file, aspect) ->
        CropDialog(file, aspect, onDone = { crop ->
            cropFor = null
            val r = replaceOp; replaceOp = null
            when {
                r == null -> {}
                r.first == -1 -> vm.edits.overlays.getOrNull(r.second)?.let { o -> if (o is Overlay.Picture) vm.updateItem(r.second, o.copy(file = file, crop = crop)) }
                else -> vm.replaceImage(r.first, r.second, file, crop)
            }
        }, onCancel = { cropFor = null; replaceOp = null })
    }
}


/** While typing: format strip (font, size, bold, italic, colour, alignment) + the fit warning. */
@Composable
private fun EditingBar(vm: EditVm, modifier: Modifier) {
    val f = vm.fit
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (f != null && f.overLines > 0 && !vm.keepOverflow) Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFFFF1D6), shadowElevation = 3.dp, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().testTag("fit_warning")) {
            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.ErrorOutline, null, tint = Amber); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("${f.overLines} line${if (f.overLines == 1) "" else "s"} over · no more room on this page", style = MaterialTheme.typography.labelLarge, color = Color(0xFF5A3D00))
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        @Composable fun chip(t: String, tag: String, a: () -> Unit) = Surface(onClick = a, shape = RoundedCornerShape(16.dp), color = Color(0xFFF2DDB0), modifier = Modifier.height(32.dp).testTag(tag)) {
                            Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { Text(t, style = MaterialTheme.typography.labelLarge, color = Color(0xFF5A3D00), maxLines = 1) }
                        }
                        chip("Shrink more", "fit_shrink") { vm.extraShrink *= 0.95f; vm.refit() }
                        chip("Move box", "fit_move") { vm.moveBoxInstead() }
                        chip("Keep", "fit_keep") { vm.keepOverflow = true; vm.refit() }
                    }
                }
            }
        }
        Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 4.dp, modifier = Modifier.testTag("format_strip")) {
            Row(Modifier.height(52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                var fam by remember { mutableStateOf(false) }
                val st = vm.draftStyle
                fun set(s: TextStyle) { vm.draftStyle = s; vm.refit() }
                Box {
                    Surface(onClick = { fam = true }, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.height(40.dp).testTag("fmt_font")) {
                        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) { Text(listOf("Sans", "Serif", "Mono")[st.family], style = MaterialTheme.typography.labelLarge); Icon(Ic.KeyboardArrowDown, null, Modifier.size(18.dp)) }
                    }
                    DropdownMenu(fam, { fam = false }) { listOf("Sans", "Serif", "Mono").forEachIndexed { i, n -> DropdownMenuItem({ Text(n) }, { fam = false; set(st.copy(family = i)) }) } }
                }
                IconButton(onClick = { set(st.copy(size = (st.size - 0.5f).coerceAtLeast(4f))) }, modifier = Modifier.size(36.dp).testTag("fmt_smaller")) { Icon(Ic.TextDecrease, "Smaller") }
                Text("%.1f".format(st.size).removeSuffix(".0"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.widthIn(min = 28.dp), textAlign = TextAlign.Center)
                IconButton(onClick = { set(st.copy(size = (st.size + 0.5f).coerceAtMost(96f))) }, modifier = Modifier.size(36.dp).testTag("fmt_bigger")) { Icon(Ic.TextIncrease, "Bigger") }
                IconToggleButton(st.bold, { set(st.copy(bold = it)) }, modifier = Modifier.size(40.dp).testTag("fmt_bold")) { Icon(Ic.FormatBold, "Bold") }
                IconToggleButton(st.italic, { set(st.copy(italic = it)) }, modifier = Modifier.size(40.dp).testTag("fmt_italic")) { Icon(Ic.FormatItalic, "Italic") }
                var colors by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { colors = true }, modifier = Modifier.size(40.dp).testTag("fmt_color")) { Box(Modifier.size(20.dp).background(Color(st.color), CircleShape).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)) }
                    DropdownMenu(colors, { colors = false }) {
                        Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InkColors.forEach { c -> Box(Modifier.size(32.dp).background(Color(c), CircleShape).border(if (c == st.color) 3.dp else 1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .pointerInput(c) { detectTapGestures { colors = false; set(st.copy(color = c)) } }) }
                        }
                    }
                }
                IconButton(onClick = { set(st.copy(align = (st.align + 1) % 4)) }, modifier = Modifier.size(40.dp).testTag("fmt_align")) {
                    Icon(when (st.align) { PageReader.ALIGN_CENTER -> Ic.FormatAlignCenter; PageReader.ALIGN_RIGHT -> Ic.FormatAlignRight; PageReader.ALIGN_JUSTIFY -> Ic.FormatAlignJustify; else -> Ic.FormatAlignLeft }, "Alignment")
                }
                FilledIconButton(onClick = { vm.commitEditing() }, modifier = Modifier.size(40.dp).testTag("fmt_done")) { Icon(Ic.Check, "Done") }
            }
        }
    }
}

val InkColors = listOf(0xFF1F1F1F.toInt(), 0xFFD33A2C.toInt(), 0xFF1F4FBF.toInt(), 0xFF2E7D32.toInt(), 0xFFEF6C00.toInt(), 0xFF6A1B9A.toInt())

@Composable
fun SaveEditsDialog(vm: EditVm, leaving: Boolean, onDismiss: () -> Unit, onDiscard: () -> Unit, onSave: (Boolean) -> Unit) {
    AlertDialog(onDismissRequest = { if (!vm.saving) onDismiss() }, icon = { Icon(Ic.Save, null) },
        title = { Text(if (leaving) "Save your edits before leaving?" else "Save your edits?") },
        text = { Text("Saving over the original keeps the old version for 30 days, so you can restore it.") },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                Button(onClick = { onSave(false) }, enabled = !vm.saving && vm.hasChanges, modifier = Modifier.fillMaxWidth().testTag("edit_save")) { Text("Save") }
                FilledTonalButton(onClick = { onSave(true) }, enabled = !vm.saving && vm.hasChanges, modifier = Modifier.fillMaxWidth().testTag("edit_save_copy")) { Text("Save as copy") }
                TextButton(onClick = { if (leaving) onDiscard() else onDismiss() }, modifier = Modifier.testTag("edit_discard")) {
                    Text(if (leaving) "Discard edits" else "Keep editing", color = if (leaving) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                }
            }
        })
}
