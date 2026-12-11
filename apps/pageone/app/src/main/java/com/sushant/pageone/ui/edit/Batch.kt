package com.sushant.pageone.ui.edit

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.sushant.pageone.data.Backups
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Outputs
import com.sushant.pageone.pdf.PdfDoc
import com.sushant.pageone.pdf.PdfTools
import com.sushant.pageone.pdf.edit.EditSet
import com.sushant.pageone.pdf.edit.EditWriter
import com.sushant.pageone.pdf.edit.WatermarkSpec
import com.sushant.pageone.ui.MainVm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Watermark many PDFs at once (Home → select PDFs → Watermark). */
object Batch {
    val progress = MutableStateFlow<Triple<String, Int, Int>?>(null)

    fun run(vm: MainVm, paths: List<String>, spec: WatermarkSpec, label: String, asCopies: Boolean) {
        val app = vm.a
        app.appScope.launch(Dispatchers.IO) {
            var done = 0; var failed = 0
            for ((i, path) in paths.withIndex()) {
                progress.value = Triple(label, i, paths.size)
                val src = File(path)
                val r = runCatching {
                    val write: (java.io.OutputStream) -> Unit = { out ->
                        val d = PdfTools.load(src, null)
                        try { EditWriter.apply(d, EditSet(watermark = spec)); d.save(out) } finally { d.close(); EditWriter.closeLater() }
                    }
                    if (!asCopies && src.canWrite()) {
                        val tmp = File(app.cacheDir, "wm_batch.pdf"); tmp.outputStream().use(write)
                        Backups.keep(app, src); tmp.copyTo(src, overwrite = true); tmp.delete(); app.library.afterFileChanged(path)
                    } else {
                        val parent = src.parentFile?.takeIf { it.canWrite() }
                        if (parent != null) { val f = Outputs.unique(parent, src.name.removeSuffix(".pdf") + " (watermarked).pdf"); f.outputStream().use(write); app.library.afterFileChanged(f.path) }
                        else Outputs.create(app, src.name.removeSuffix(".pdf") + " (watermarked)", write = write).path?.let { app.library.afterFileChanged(it) }
                    }
                }
                if (r.isSuccess) done++ else failed++
            }
            progress.value = null
            vm.message(if (failed == 0) "Watermark added to $done PDF${if (done == 1) "" else "s"}" else "Watermark added to $done · $failed couldn’t be changed (protected?)")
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
    val assets = remember { File(ctx.filesDir, "edit_assets").apply { mkdirs() } }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            WatermarkPanel(WatermarkSpec(), doc?.pageCount ?: 1, 0, preview = { doc }, logoOf = { p -> p?.let { android.graphics.BitmapFactory.decodeFile(it) } },
                copyIn = { u -> runCatching { File(assets, "logo_${System.nanoTime()}.png").also { f -> ctx.contentResolver.openInputStream(u)?.use { i -> f.outputStream().use { i.copyTo(it) } } }.path }.getOrNull() },
                actionLabel = "Add to ${paths.size} PDF${if (paths.size == 1) "" else "s"}") { spec = it }
        }
    }
    spec?.let { s ->
        AlertDialog(onDismissRequest = { spec = null }, title = { Text("Save the watermarked PDFs?") },
            text = { Text("Saving over the originals keeps the old versions for 30 days.") },
            confirmButton = { TextButton({ spec = null; onClose(); Batch.run(vm, paths, s, EditStore.presets(ctx).firstOrNull { it.second.text == s.text && it.second.logo == s.logo }?.first ?: "Watermark", false) }, Modifier.testTag("batch_save")) { Text("Save") } },
            dismissButton = { TextButton({ spec = null; onClose(); Batch.run(vm, paths, s, "Watermark", true) }, Modifier.testTag("batch_copies")) { Text("Save as copies") } })
    }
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
