@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.screens

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.navigation.NavHostController
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.sushant.pageone.data.SafeSave
import com.sushant.pageone.ui.reader.SaveMode
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Library
import com.sushant.pageone.data.Outputs
import com.sushant.pageone.pdf.PdfDoc
import com.sushant.pageone.pdf.PdfTools
import com.sushant.pageone.ui.MainVm
import com.sushant.pageone.ui.components.*
import com.sushant.pageone.ui.theme.Ic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The password the reader opened the PDF with, handed to Organise (never put in a navigation route). */
object OrganiseSession { @Volatile var password: String? = null }

/**
 * Organise state lives in a ViewModel (2.0.2): turning the phone or switching dark mode used to lose every change.
 * Open page documents are closed when the screen is left for good.
 */
class OrganiseVm(seed: String) : androidx.lifecycle.ViewModel() {
    var src by mutableStateOf<Uri?>(uriOf(seed))
    var srcFile by mutableStateOf<File?>(null)
    var srcName by mutableStateOf("")
    var password: String? = OrganiseSession.password.also { OrganiseSession.password = null }
    val pages = mutableStateListOf<OrgPage>()
    var nextId by mutableLongStateOf(1L)
    val docs = mutableStateMapOf<String, PdfDoc>()
    var selected by mutableStateOf(setOf<Long>())
    var dirty by mutableStateOf(false)
    var working by mutableStateOf(false)
    var loadedFor: Uri? = null
    val undo = ArrayList<List<OrgPage>>()
    override fun onCleared() { docs.values.forEach { it.close() }; docs.clear() }
}

/** One tile in the organiser. [src] null = blank page. */
data class OrgPage(val id: Long, val src: File?, val index: Int, val rot: Int = 0, val w: Float = 595f, val h: Float = 842f)

/**
 * Google's document scanner (edges found, page straightened and cleaned) → a PDF. Needs no camera permission:
 * the scanner runs in Google Play services. [onPdf] gets the scanned PDF.
 */
@Composable
fun rememberScanner(onPdf: (Uri) -> Unit, onError: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) GmsDocumentScanningResult.fromActivityResultIntent(r.data)?.pdf?.uri?.let(onPdf)
    }
    return remember(ctx) {
        {
            val act = ctx as? Activity
            if (act == null) onError("Scanner isn’t available") else {
                val opts = GmsDocumentScannerOptions.Builder().setGalleryImportAllowed(true).setPageLimit(100)
                    .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF).setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL).build()
                GmsDocumentScanning.getClient(opts).getStartScanIntent(act)
                    .addOnSuccessListener { launcher.launch(IntentSenderRequest.Builder(it).build()) }
                    .addOnFailureListener { onError("The scanner needs Google Play services. Update it and try again.") }
            }
        }
    }
}

/** Scan → save as "Scan 11 Dec 2026, 4.05 pm.pdf" in Documents › PageOne → open it. */
@Composable
fun rememberScanToPdf(vm: MainVm, nav: NavHostController): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    return rememberScanner(onPdf = { uri ->
        scope.launch {
            val name = "Scan " + SimpleDateFormat("d MMM yyyy, h.mm a", Locale.ENGLISH).format(Date())
            val out = withContext(Dispatchers.IO) { runCatching { Outputs.create(ctx, name) { o -> ctx.contentResolver.openInputStream(uri)?.use { it.copyTo(o) } } } }
            out.onSuccess { f ->
                f.path?.let { vm.lib.afterFileChanged(it) }
                vm.a.local.count("scan")
                nav.navigate(MainVm.readerRoute(if (f.path != null) DocRef.ofFile(f.path) else DocRef(f.uri.toString(), null, f.name)))
            }.onFailure { vm.message("Couldn’t save the scan") }
        }
    }, onError = { vm.message(it) })
}

@Composable
fun OrganiseScreen(vm: MainVm, nav: NavHostController, seed: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val st: OrganiseVm = androidx.lifecycle.viewmodel.compose.viewModel(key = "organise:$seed") { OrganiseVm(seed) }
    var src by st::src
    var srcFile by st::srcFile
    var srcName by st::srcName
    val pages = st.pages
    var nextId by st::nextId
    val docs = st.docs
    var selected by st::selected
    var dirty by st::dirty
    var working by st::working
    var addMenu by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    val undo = st.undo
    fun snapshot() { undo += pages.toList(); if (undo.size > 30) undo.removeAt(0); dirty = true }

    LaunchedEffect(src) {
        val u = src ?: return@LaunchedEffect
        if (st.loadedFor == u && srcFile != null) return@LaunchedEffect      // already loaded (screen came back after turning the phone)
        val f = withContext(Dispatchers.IO) { runCatching { localFile(ctx, u) }.getOrNull() } ?: run { vm.message("Can’t read this file"); return@LaunchedEffect }
        val d = withContext(Dispatchers.IO) { runCatching { PdfDoc.open(ctx, DocRef(u.toString(), f.path, f.name), st.password) }.getOrNull() }
        if (d == null) { vm.message(if (st.password == null) "This PDF is locked or damaged. Open it from the reader to organise it with its password." else "This PDF is damaged"); return@LaunchedEffect }
        st.loadedFor = u
        srcFile = f; srcName = Library.displayName(ctx.contentResolver, u) ?: f.name
        docs[f.path] = d
        pages.clear(); undo.clear(); selected = emptySet(); dirty = false
        repeat(d.pageCount) { i -> pages += OrgPage(nextId++, f, i, w = d.sizes[i].width, h = d.sizes[i].height) }
    }

    fun insert(file: File) {
        scope.launch {
            val d = withContext(Dispatchers.IO) { runCatching { PdfDoc.open(ctx, DocRef.ofFile(file.path), null) }.getOrNull() } ?: run { vm.message("Couldn’t add those pages"); return@launch }
            docs[file.path] = d
            snapshot()
            val at = pages.indexOfLast { it.id in selected }.let { if (it < 0) pages.size else it + 1 }
            pages.addAll(at, (0 until d.pageCount).map { OrgPage(nextId++, file, it, w = d.sizes[it].width, h = d.sizes[it].height) })
            vm.message(if (d.pageCount == 1) "1 page added" else "${d.pageCount} pages added")
        }
    }
    fun copyIn(uri: Uri): File = File(File(ctx.cacheDir, "organise").apply { mkdirs() }, "in_${System.nanoTime()}.pdf").also { f ->
        ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { i.copyTo(it) } }
    }
    val pickSrc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) src = it }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) scope.launch { insert(withContext(Dispatchers.IO) { copyIn(u) }) } }
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { list ->
        if (list.isNotEmpty()) scope.launch {
            val f = File(File(ctx.cacheDir, "organise").apply { mkdirs() }, "photos_${System.nanoTime()}.pdf")
            if (withContext(Dispatchers.IO) { runCatching { PdfTools.imagesToPdf(ctx, list, f) }.isSuccess }) insert(f) else vm.message("Couldn’t add those photos")
        }
    }
    val scan = rememberScanner(onPdf = { u -> scope.launch { insert(withContext(Dispatchers.IO) { copyIn(u) }) } }, onError = { vm.message(it) })

    val pickCopy = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { u -> if (u != null) save(SaveMode.TO_URI, u) }
    fun save(mode: SaveMode, target: Uri? = null) {
        val f = srcFile ?: return
        val specs = pages.map { PdfTools.PageSpec(it.src, it.index, it.rot, it.w, it.h) }
        val pw = st.password
        scope.launch {
            working = true
            val path = src?.let { if (it.scheme == "file") it.path else Library.pathFromUri(ctx.contentResolver, it) }
            val r = withContext(Dispatchers.IO) { runCatching {
                when (mode) {
                    SaveMode.REPLACE -> {
                        val p = path ?: error("Not a file on this phone")
                        val oldFp = vm.lib.fingerprintOf(p)
                        SafeSave.replace(ctx, File(p)) { tmp -> tmp.outputStream().use { PdfTools.organise(f, pw, specs, it) } }
                        vm.lib.fileReplaced(p, oldFp)
                        "Saved · the old version is kept for 30 days" to DocRef.ofFile(p)
                    }
                    SaveMode.TO_URI -> {
                        val u = target ?: error("No place picked")
                        ctx.contentResolver.openOutputStream(u, "wt")!!.use { PdfTools.organise(f, pw, specs, it) }
                        val p = Library.pathFromUri(ctx.contentResolver, u); p?.let { vm.lib.afterFileChanged(it) }
                        val nm = Library.displayName(ctx.contentResolver, u) ?: "PDF"
                        "Saved as $nm" to (if (p != null) DocRef.ofFile(p) else DocRef(u.toString(), null, nm))
                    }
                    SaveMode.TO_PHONE -> {
                        val out = Outputs.create(ctx, srcName.removeSuffix(".pdf"), downloads = true) { PdfTools.organise(f, pw, specs, it) }
                        out.path?.let { vm.lib.afterFileChanged(it) }
                        "Saved ${out.name} to Download › PageOne" to (if (out.path != null) DocRef.ofFile(out.path) else DocRef(out.uri.toString(), null, out.name))
                    }
                }
            } }
            withContext(Dispatchers.Main.immediate) {
                working = false
                r.onSuccess { (msg, ref) ->
                    dirty = false; vm.a.local.count("organise")
                    // 2.0.2: never go back to a reader still showing the old file — open the saved PDF fresh instead
                    val fromReader = nav.previousBackStackEntry?.destination?.route?.startsWith("reader") == true
                    if (fromReader || mode == SaveMode.REPLACE) {
                        nav.popBackStack()
                        if (fromReader) nav.popBackStack()
                        nav.navigate(MainVm.readerRoute(ref))
                        vm.message(msg)
                    } else { nav.popBackStack(); vm.message(msg, "Open") { nav.navigate(MainVm.readerRoute(ref)) } }
                }.onFailure { vm.message(if (it is SafeSave.BackupFailed) it.message!! else "Couldn’t save: ${it.message ?: "unknown error"}") }
            }
        }
    }

    BackHandler { when { selected.isNotEmpty() -> selected = emptySet(); dirty -> askLeave = true; else -> nav.popBackStack() } }
    val grid = rememberLazyGridState()
    var dragId by remember { mutableStateOf<Long?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }

    Column(Modifier.fillMaxSize().testTag("organise")) {
        SmallTopBar(if (selected.isEmpty()) "Organise pages" else "${selected.size} selected",
            if (srcFile == null) null else "$srcName · ${pages.size} page${if (pages.size == 1) "" else "s"}",
            onBack = { if (selected.isNotEmpty()) selected = emptySet() else if (dirty) askLeave = true else nav.popBackStack() }) {
            if (srcFile != null) {
                IconButton(shapes = IconButtonDefaults.shapes(), enabled = undo.isNotEmpty(), onClick = {
                    undo.removeLastOrNull()?.let { pages.clear(); pages.addAll(it); selected = selected.filter { id -> pages.any { p -> p.id == id } }.toSet() }
                }, modifier = Modifier.testTag("org_undo")) { Icon(Ic.Undo, "Undo") }
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = { selected = if (selected.size == pages.size) emptySet() else pages.map { it.id }.toSet() },
                    modifier = Modifier.testTag("org_select_all")) { Icon(Ic.SelectAll, "Select all") }
            }
        }
        if (srcFile == null) {
            Column(Modifier.weight(1f).padding(16.dp)) {
                Group { SettingNav(Ic.PictureAsPdf, "Choose a PDF", "Reorder, turn, delete, copy or add pages", { pickSrc.launch(arrayOf("application/pdf")) }, 0, 1, "org_pick") }
            }
        } else Box(Modifier.weight(1f)) {
            LazyVerticalGrid(GridCells.Adaptive(108.dp), state = grid, modifier = Modifier.fillMaxSize().testTag("org_grid")
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { o -> grid.layoutInfo.visibleItemsInfo.firstOrNull { Rect(it.offset.x.toFloat(), it.offset.y.toFloat(), (it.offset.x + it.size.width).toFloat(), (it.offset.y + it.size.height).toFloat()).contains(o) }
                            ?.let { dragId = it.key as Long; drag = Offset.Zero; snapshot() } },
                        onDragEnd = { dragId = null; drag = Offset.Zero }, onDragCancel = { dragId = null; drag = Offset.Zero },
                    ) { ch, d ->
                        ch.consume(); drag += d
                        val id = dragId ?: return@detectDragGesturesAfterLongPress
                        val info = grid.layoutInfo.visibleItemsInfo
                        val cur = info.firstOrNull { it.key == id } ?: return@detectDragGesturesAfterLongPress
                        val c = Offset(cur.offset.x + cur.size.width / 2f + drag.x, cur.offset.y + cur.size.height / 2f + drag.y)
                        val t = info.firstOrNull { it.key != id && Rect(it.offset.x.toFloat(), it.offset.y.toFloat(), (it.offset.x + it.size.width).toFloat(), (it.offset.y + it.size.height).toFloat()).contains(c) }
                        if (t != null) {
                            val from = pages.indexOfFirst { it.id == id }; val to = pages.indexOfFirst { it.id == t.key }
                            if (from >= 0 && to >= 0) { pages.add(to, pages.removeAt(from)); drag += Offset((cur.offset.x - t.offset.x).toFloat(), (cur.offset.y - t.offset.y).toFloat()) }
                        }
                    }
                },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                itemsIndexed(pages, key = { _, p -> p.id }) { i, p ->
                    val dragging = p.id == dragId
                    val sel = p.id in selected
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = (if (dragging) Modifier.zIndex(2f).graphicsLayer { translationX = drag.x; translationY = drag.y; scaleX = 1.06f; scaleY = 1.06f } else Modifier.animateItem())
                            .pointerInput(p.id) { detectTapGestures { selected = if (sel) selected - p.id else selected + p.id } }.testTag("org_page_$i")) {
                        OrgThumb(p, docs[p.src?.path], sel)
                        Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            // bottom: page actions for the selection, or add pages
            Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalFloatingToolbar(expanded = true, modifier = Modifier.testTag("org_toolbar")) {
                    if (selected.isEmpty()) {
                        Box {
                            TextButton(onClick = { addMenu = true }, modifier = Modifier.testTag("org_add"), shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Icon(Ic.Add, null); Spacer(Modifier.width(6.dp)); Text("Add pages") }
                            com.sushant.pageone.ui.components.ExpressiveMenu(addMenu, { addMenu = false }) { com.sushant.pageone.ui.components.MenuGroup(first = true, last = true) {
                                DropdownMenuItem({ Text("Blank page") }, { addMenu = false; snapshot(); val ref = pages.lastOrNull(); pages += OrgPage(nextId++, null, 0, w = ref?.w ?: 595f, h = ref?.h ?: 842f) },
                                    leadingIcon = { Icon(Ic.NoteAdd, null) }, modifier = Modifier.testTag("org_add_blank"))
                                DropdownMenuItem({ Text("Pages from a PDF") }, { addMenu = false; pickPdf.launch(arrayOf("application/pdf")) }, leadingIcon = { Icon(Ic.PictureAsPdf, null) })
                                DropdownMenuItem({ Text("Photos") }, { addMenu = false; pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, leadingIcon = { Icon(Ic.Image, null) })
                                DropdownMenuItem({ Text("Scan with camera") }, { addMenu = false; scan() }, leadingIcon = { Icon(Ic.DocumentScanner, null) })
                            } }
                        }
                    } else {
                        fun turn(deg: Int) { snapshot(); for (k in pages.indices) if (pages[k].id in selected) pages[k] = pages[k].copy(rot = (pages[k].rot + deg + 360) % 360) }
                        IconButton(onClick = { turn(-90) }, modifier = Modifier.testTag("org_rot_left"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.RotateLeft, "Turn left") }
                        IconButton(onClick = { turn(90) }, modifier = Modifier.testTag("org_rot_right"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.RotateRight, "Turn right") }
                        IconButton(onClick = {
                            snapshot(); val at = pages.indexOfLast { it.id in selected } + 1
                            pages.addAll(at, pages.filter { it.id in selected }.map { it.copy(id = nextId++) })
                        }, modifier = Modifier.testTag("org_duplicate"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.FilterNone, "Duplicate") }
                        IconButton(onClick = {
                            if (selected.size == pages.size) vm.message("A PDF needs at least one page")
                            else { snapshot(); val n = selected.size; pages.removeAll { it.id in selected }; selected = emptySet(); vm.message(if (n == 1) "Page deleted" else "$n pages deleted", "Undo") { undo.removeLastOrNull()?.let { pages.clear(); pages.addAll(it) } } }
                        }, modifier = Modifier.testTag("org_delete"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.Delete, "Delete") }
                        IconButton(onClick = { snapshot(); val moved = pages.filter { it.id in selected }; pages.removeAll { it.id in selected }; pages.addAll(0, moved) },
                            modifier = Modifier.testTag("org_to_start"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.VerticalAlignTop, "Move to the start") }
                    }
                }
                FloatingActionButton(onClick = { if (dirty) askSave = true else vm.message("No changes yet") }, modifier = Modifier.testTag("org_save"),
                    containerColor = MaterialTheme.colorScheme.primaryContainer) { Icon(Ic.Check, "Save") }
            }
        }
    }
    if (askSave) {
        val onPhone = src?.let { it.scheme == "file" || Library.pathFromUri(ctx.contentResolver, it) != null } == true
        com.sushant.pageone.ui.tools.SaveChoiceDialog("Save the new page order?",
            if (onPhone) "Save changes this PDF; the old version is kept for 30 days, so you can put it back." else "This PDF came from another app, so it is saved into Download › PageOne.",
            onDismiss = { askSave = false }, saveLabel = if (onPhone) "Save" else "Save to phone",
            onSave = { askSave = false; save(if (onPhone) SaveMode.REPLACE else SaveMode.TO_PHONE) },
            onCopy = { askSave = false; pickCopy.launch(com.sushant.pageone.data.Format.fileName(srcName.removeSuffix(".pdf") + " (organised)")) },
            saveTag = "org_save_replace", copyTag = "org_save_copy",
            saveTag = "org_save_over", copyTag = "org_save_copy")
    }
    if (askLeave) AlertDialog(onDismissRequest = { askLeave = false }, title = { Text("Leave without saving?") }, text = { Text("Your page changes will be lost.") },
        confirmButton = { com.sushant.pageone.ui.components.DialogActions(listOf(
            Triple("Save", "org_leave_save") { askLeave = false; askSave = true },
            Triple("Leave", "org_leave") { askLeave = false; nav.popBackStack() })) })
    if (working) WorkingDialog("Saving pages…", 0, 0)
}

@Composable
private fun OrgThumb(p: OrgPage, doc: PdfDoc?, selected: Boolean) {
    val bmp by produceState<android.graphics.Bitmap?>(null, p.src?.path, p.index, doc) { value = if (p.src != null) doc?.render(p.index, 260) else null }
    val turned = p.rot % 180 != 0
    val ratio = if (turned) p.h / p.w else p.w / p.h
    Box(Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(0.4f, 2.5f)).shadow(if (selected) 4.dp else 1.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp))
        .background(Color.White).then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier),
        contentAlignment = Alignment.Center) {
        bmp?.let { b ->
            // a turned page: draw the image at the page's own shape, then turn it to fill the tile
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Image(b.asImageBitmap(), null, Modifier.requiredSize(if (turned) maxHeight else maxWidth, if (turned) maxWidth else maxHeight).rotate(p.rot.toFloat()))
            }
        }
        if (p.src == null) Text("Blank", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        if (selected) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(Ic.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}
