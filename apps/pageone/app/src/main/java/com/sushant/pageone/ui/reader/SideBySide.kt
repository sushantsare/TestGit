@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.reader

import android.app.Application
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.sushant.pageone.PageOneApp
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Library
import com.sushant.pageone.pdf.PdfDoc
import com.sushant.pageone.ui.MainVm
import com.sushant.pageone.ui.theme.GroupShapes
import com.sushant.pageone.ui.theme.Ic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object SideRoute {
    fun of(a: DocRef, pageA: Int, b: DocRef, pageB: Int = 0) =
        "side?ua=${Uri.encode(a.uri)}&pa=${Uri.encode(a.path ?: "")}&na=${Uri.encode(a.name)}&ga=$pageA" +
            "&ub=${Uri.encode(b.uri)}&pb=${Uri.encode(b.path ?: "")}&nb=${Uri.encode(b.name)}&gb=$pageB"
    const val PATTERN = "side?ua={ua}&pa={pa}&na={na}&ga={ga}&ub={ub}&pb={pb}&nb={nb}&gb={gb}"
}

/** "Side by side" sheet in the reader: pick what opens beside this PDF. */
@Composable
fun SidePickSheet(vm: ReaderVm, main: MainVm, nav: NavHostController) {
    val ctx = LocalContext.current
    val recents by main.lib.recents.collectAsState()
    val others = recents.filter { it.fingerprint != vm.fingerprint }.take(6)
    fun open(b: DocRef, pb: Int = 0) { vm.sheet = Sheet.NONE; nav.navigate(SideRoute.of(vm.ref, vm.page, b, pb)) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) open(DocRef(uri.toString(), null, Library.displayName(ctx.contentResolver, uri) ?: "Document.pdf"))
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Text("Open beside this PDF", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
        Text("Two PDFs on one screen, each scrolls on its own — e.g. the paper and its answer key.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 14.dp))
        val rows = buildList<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>> {
            add(Triple(Ic.FilterNone, "This PDF again · another page", { open(vm.ref, vm.page) }))
            others.forEach { r -> add(Triple(Ic.PictureAsPdf, r.name.removeSuffix(".pdf"), { with(com.sushant.pageone.ui.screens.Launch) { main.launchIn { open(main.lib.resolve(r.fingerprint, r.name, r.uri, r.path)) } } })) }
            add(Triple(Ic.FolderOpen, "Choose a file…", { pick.launch(arrayOf("application/pdf")) }))
        }
        Column(Modifier.padding(horizontal = 12.dp)) {
            rows.forEachIndexed { i, (icon, label, act) ->
                Surface(onClick = act, shape = GroupShapes.of(i, rows.size), color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp).testTag("side_pick_$i")) {
                    Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(16.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

class PaneVm(app: Application, val ref: DocRef) : AndroidViewModel(app) {
    var doc by mutableStateOf<PdfDoc?>(null)
    var error by mutableStateOf<String?>(null)
    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { PdfDoc.open(app, ref, null) } }
                .onSuccess { doc = it }
                .onFailure { error = if (it is com.sushant.pageone.pdf.PasswordNeeded) "This PDF has a password. Open it on its own first." else "Can’t open this PDF." }
        }
    }
    override fun onCleared() { doc?.close() }
}

@Composable
fun SideBySideScreen(nav: NavHostController, a: DocRef, pageA: Int, b: DocRef, pageB: Int) {
    val app = LocalContext.current.applicationContext as PageOneApp
    BackHandler { nav.popBackStack() }
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize(1, 1)) }
    var split by rememberSaveable { mutableFloatStateOf(0.5f) }
    var swapped by rememberSaveable { mutableStateOf(false) }
    val wide = size.width > size.height
    val first = if (swapped) b to pageB else a to pageA
    val second = if (swapped) a to pageA else b to pageB
    val va: PaneVm = viewModel(key = "paneA:" + first.first.uri + swapped, initializer = { PaneVm(app, first.first) })
    val vb: PaneVm = viewModel(key = "paneB:" + second.first.uri + swapped, initializer = { PaneVm(app, second.first) })
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh).statusBarsPadding().navigationBarsPadding().testTag("side_screen")) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { nav.popBackStack() }, modifier = Modifier.testTag("side_back")) { Icon(Ic.ArrowBack, "Back") }
            Text("Side by side", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(start = 4.dp))
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = { swapped = !swapped }, modifier = Modifier.testTag("side_swap")) { Icon(Ic.SwapHoriz, "Swap") }
        }
        Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { size = it }) {
            val handle: @Composable (Modifier) -> Unit = { m ->
                Box(m.pointerInput(wide) {
                    detectDragGestures { ch, d -> ch.consume(); split = (split + (if (wide) d.x / size.width else d.y / size.height)).coerceIn(0.2f, 0.8f) }
                }.testTag("side_divider"), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(if (wide) 4.dp else 40.dp, if (wide) 40.dp else 4.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)))
                }
            }
            if (wide) Row(Modifier.fillMaxSize()) {
                Pane(va, first.second, Modifier.weight(split).fillMaxHeight(), "side_pane_0")
                handle(Modifier.width(20.dp).fillMaxHeight())
                Pane(vb, second.second, Modifier.weight(1f - split).fillMaxHeight(), "side_pane_1")
            } else Column(Modifier.fillMaxSize()) {
                Pane(va, first.second, Modifier.weight(split).fillMaxWidth(), "side_pane_0")
                handle(Modifier.height(20.dp).fillMaxWidth())
                Pane(vb, second.second, Modifier.weight(1f - split).fillMaxWidth(), "side_pane_1")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Pane(vm: PaneVm, startPage: Int, modifier: Modifier, tag: String) {
    val doc = vm.doc
    val density = LocalDensity.current
    var w by remember { mutableIntStateOf(1) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var ox by remember { mutableFloatStateOf(0f) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = startPage.coerceAtLeast(0))
    Surface(modifier.padding(horizontal = 8.dp, vertical = 2.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxSize()) {
            val page = list.firstVisibleItemIndex + 1
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(vm.ref.name.removeSuffix(".pdf"), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (doc != null) Text("$page / ${doc.pageCount}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { w = it.width }.testTag(tag)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, z, _ ->
                        zoom = (zoom * z).coerceIn(1f, 4f)
                        ox = (ox + pan.x).coerceIn(-(w * zoom - w) / 2f, (w * zoom - w) / 2f)
                    }
                }) {
                when {
                    vm.error != null -> Text(vm.error!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp))
                    doc == null -> LoadingIndicator(Modifier.align(Alignment.Center))
                    else -> LazyColumn(state = list, modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = ox },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(doc.pageCount) { i ->
                            val pw = (w - with(density) { 16.dp.roundToPx() }).coerceAtLeast(10)
                            val sz = doc.sizes[i]
                            val bmp by produceState<android.graphics.Bitmap?>(null, i, pw, zoom > 1.5f) { value = doc.render(i, (pw * if (zoom > 1.5f) 2 else 1)) }
                            Box(Modifier.fillMaxWidth().aspectRatio(sz.width / sz.height).shadow(1.dp).background(Color.White)) {
                                bmp?.let { Image(it.asImageBitmap(), "Page ${i + 1}", Modifier.fillMaxSize()) }
                            }
                        }
                    }
                }
            }
        }
    }
}
