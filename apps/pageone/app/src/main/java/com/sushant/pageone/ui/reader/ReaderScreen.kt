@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.reader

import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import com.sushant.pageone.ui.theme.Ic

import android.app.Activity
import android.app.Application
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.sushant.pageone.KeyBus
import com.sushant.pageone.data.DocRef
import com.sushant.pageone.data.Format
import com.sushant.pageone.data.Outputs
import com.sushant.pageone.data.PageMode
import com.sushant.pageone.pdf.Annot
import com.sushant.pageone.ui.MainVm
import com.sushant.pageone.ui.Routes
import com.sushant.pageone.ui.components.EmptyState
import com.sushant.pageone.ui.components.EmptyType
import com.sushant.pageone.ui.components.ExpressiveKind
import com.sushant.pageone.ui.screens.ExpressiveSpinner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

/** Which reader currently owns the window settings (screen on, rotation lock, full screen, volume keys). */
object ReaderWindow { @Volatile var owner: Any? = null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(main: MainVm, nav: NavHostController, ref: DocRef, startPage: Int = -1, startFind: String = "") {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val vm: ReaderVm = viewModel(key = "reader:" + ref.uri, initializer = { ReaderVm(app, ref, startPage, startFind) })
    val s by main.settings.collectAsState()
    val stars by main.lib.stars.collectAsState()
    val findAnchor = remember { com.sushant.pageone.ui.components.SearchAnchor() }
    vm.onBookmarkRemoved = { p -> val l = vm.bookmarkLabels[p]; main.message("Bookmark removed", "Undo") { vm.addBookmark(p, l) } }
    val history by remember(vm.fingerprint) { main.lib.findHistory(vm.fingerprint) }.collectAsState(emptyList())
    // live search: a moment after typing stops
    LaunchedEffect(vm.query, vm.mode) { if (vm.mode == Mode.FIND) { delay(300); vm.searchIfChanged() } }
    val bookmarks by vm.bookmarks.collectAsState()
    val scope = rememberCoroutineScope()
    val doc = vm.doc
    val title = vm.ref.name.removeSuffix(".pdf").ifEmpty { "PDF" }
    val pages = doc?.pageCount ?: 0
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }

    // keep screen on, lock rotation, volume keys.
    // 2.0.2: when a second reader opens (a PDF from WhatsApp while reading, after saving), the old reader is removed
    // after the new one has set these up — so a reader only undoes them if it is still the reader in charge.
    val view = LocalView.current
    val me = remember { Any() }
    DisposableEffect(Unit) { ReaderWindow.owner = me; KeyBus.listening = true
        onDispose { if (ReaderWindow.owner === me) { ReaderWindow.owner = null; KeyBus.listening = false; view.keepScreenOn = false
            (context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            (context as? Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view).show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) } } } }
    LaunchedEffect(s.keepScreenOn) { if (ReaderWindow.owner === me) view.keepScreenOn = s.keepScreenOn }
    LaunchedEffect(vm.lockRotation) {
        if (ReaderWindow.owner === me) (context as? Activity)?.requestedOrientation = if (vm.lockRotation) ActivityInfo.SCREEN_ORIENTATION_LOCKED else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    // Full screen while reading: with the controls hidden, the status and navigation bars hide too.
    // A swipe from the edge peeks at them; leaving the reader always brings them back.
    val immersive = s.fullScreen && vm.mode == Mode.READ && !vm.chrome && vm.status == Status.Ready && vm.sheet == Sheet.NONE
    LaunchedEffect(immersive) {
        if (ReaderWindow.owner !== me) return@LaunchedEffect
        val win = (context as? Activity)?.window
        val ctl = win?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        ctl?.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersive) ctl?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars()) else ctl?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
    }

    // Opened from another app and not saved on the phone yet: say where it came from, offer Save to phone
    val source = if (vm.ref.path == null) main.sources[vm.ref.uri] else null
    // 2.0.2: what the folder picker was opened for, kept across Android closing the screen while the picker is open
    var pickPurpose by rememberSaveable { mutableStateOf("") }        // "plain" | "edits" | "stamp"
    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    val reply: (String, String?) -> Unit = { msg, folder -> if (folder != null) main.message(msg, "Show") { nav.navigate(Routes.folder(folder)) } else main.message(msg) }
    val saveTo = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf")) { u ->
        val purpose = pickPurpose; pickPurpose = ""
        if (u == null) return@rememberLauncherForActivityResult
        when (purpose) {
            "edits" -> vm.save(SaveMode.TO_URI, u, done = reply)
            "stamp" -> vm.pendingStamp?.let { vm.applyStamp(it, SaveMode.TO_URI, u, reply) }
            else -> vm.saveToPhone(vm.suggestedName(), false, u, reply)
        }
    }
    fun pickFolder(purpose: String, suffix: String = "") { pickPurpose = purpose; saveTo.launch(com.sushant.pageone.data.Format.fileName(vm.suggestedName() + suffix)) }
    /** Save to phone / Save a copy to… — never blocked: a copy already on the phone is only mentioned. */
    fun startSave(toFolder: Boolean) {
        val dup = vm.alreadyOnPhone()
        if (toFolder) {
            if (dup != null && !vm.isFileRef) main.message("A copy is already in ${com.sushant.pageone.data.Format.folderName(dup.folder)}")
            pickFolder("plain")
        } else if (dup != null) {
            main.message("Already in ${com.sushant.pageone.data.Format.folderName(dup.folder)}", "Save anyway") { showSaveDialog = true }
        } else showSaveDialog = true
    }
    LaunchedEffect(vm.status, source) {
        if (vm.status == Status.Ready && source != null && !vm.sourceHintShown) {
            vm.sourceHintShown = true
            main.message("Opened from ${if (source == "Another app") "another app" else source}", "Save to phone") { startSave(false) }
        }
    }
    LaunchedEffect(vm.speechMessage) { vm.speechMessage?.let { main.message(it); vm.speechMessage = null } }
    // read aloud: notification controls need this permission on Android 13+; asked once, the first time you start it
    val notifAsk = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(vm.speech.active) {
        if (!vm.speech.active || android.os.Build.VERSION.SDK_INT < 33) return@LaunchedEffect
        val sp = context.getSharedPreferences("pageone_local", android.content.Context.MODE_PRIVATE)
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted && !sp.getBoolean("askedNotif", false)) {
            sp.edit().putBoolean("askedNotif", true).apply()
            main.message("Allow notifications to pause or stop reading from the notification", "Allow") { notifAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    LaunchedEffect(vm.speech.failedHindi) {
        if (vm.speech.failedHindi) { main.message("This phone has no Hindi voice, so it reads in English. Add one in the phone’s Text-to-speech settings."); vm.speech.failedHindi = false }
    }

    BackHandler {
        when {
            vm.sheet != Sheet.NONE -> vm.sheet = Sheet.NONE
            vm.selection != null -> vm.selection = null
            vm.mode == Mode.FIND -> vm.closeFind()
            vm.mode == Mode.ANNOTATE -> if (vm.hasUnsaved) vm.showSave = true else vm.mode = Mode.READ
            vm.hasUnsaved -> vm.showSave = true
            else -> nav.popBackStack()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh).testTag("reader")) {
        when (val st = vm.status) {
            Status.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ExpressiveSpinner() }
            is Status.Failed -> EmptyState(EmptyType.FIRST_TIME, "Can’t open this PDF", "The file looks damaged or isn’t a real PDF. Try downloading it again.",
                Modifier.align(Alignment.Center), icon = Ic.ErrorOutline, kind = ExpressiveKind.FLOWER,
                container = MaterialTheme.colorScheme.errorContainer, content = MaterialTheme.colorScheme.onErrorContainer,
                actionLabel = "Go back", onAction = { nav.popBackStack() }, secondLabel = "Open with…", onSecond = { runCatching { Outputs.openWith(context, vm.ref) } })
            is Status.NeedPassword -> PasswordDialog(st.wrong, vm.ref.name, onOpen = { vm.open(it) }, onCancel = { nav.popBackStack() })
            Status.Ready -> if (doc != null) Body(vm, main, doc, s.pageMode, s.cropMargins, s.pageByPage, s.twoPages)
        }

        // ---------- top
        // the find button stretches out into the find bar (container transform) and shrinks back into it
        com.sushant.pageone.ui.components.SearchReveal(vm.mode == Mode.FIND, findAnchor, onClose = { vm.closeFind() },
            background = androidx.compose.ui.graphics.Color.Transparent, from = floatColor, fullScreen = false) { FindBar(vm, history) }
        AnimatedVisibility(vm.scanCard, modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 76.dp, start = 12.dp, end = 12.dp).widthIn(max = 560.dp),
            enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut()) {
            ScanCard(onRead = { vm.readText() }, onNotNow = { vm.notNowScan() })
        }
        val ocrRun by vm.ocrRun.collectAsState()
        ocrRun?.takeIf { it.fingerprint == vm.fingerprint }?.let { run ->
            ReadingPill(run, onStop = { vm.stopReadingText() },
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = if (vm.mode == Mode.READ && vm.chrome) 108.dp else 24.dp))
        }
        AnimatedVisibility(vm.mode == Mode.ANNOTATE, enter = fadeIn(), exit = fadeOut()) {
            ReaderTop(title, "Editing · page ${vm.page + 1} of $pages", onBack = { if (vm.hasUnsaved) vm.showSave = true else vm.mode = Mode.READ }) {
                UndoRedoPill(vm)
            }
        }
        val ms = MaterialTheme.motionScheme
        AnimatedVisibility(vm.mode == Mode.READ && (vm.chrome || vm.status !is Status.Ready),
            enter = fadeIn(ms.defaultEffectsSpec()) + slideInVertically(ms.defaultSpatialSpec()) { -it / 4 },
            exit = fadeOut(ms.fastEffectsSpec()) + slideOutVertically(ms.fastSpatialSpec()) { -it / 4 }) {
            val scanned = vm.indexState?.let { st -> st.scanPages.isNotEmpty() && st.scanPages.count { it == ',' } + 1 >= st.pages * 3 / 10 } == true
            val sub = if (pages > 0) (if (source != null) "$source · ${vm.page + 1} of $pages" else if (scanned) "Scanned · page ${vm.page + 1} of $pages" else "Page ${vm.page + 1} of $pages") else ""
            ReaderTop(title, sub, onBack = { if (vm.hasUnsaved) vm.showSave = true else nav.popBackStack() }) {
                if (doc != null) SplitPill(onSearch = { vm.mode = Mode.FIND; vm.selection = null }, anchor = findAnchor) { open, close ->
                    ReaderMenu(open, close, vm, main, nav, starred = stars.any { it.fingerprint == vm.fingerprint },
                        onRename = { renaming = true }, onDetails = { details = true }, onDelete = { confirmDelete = true },
                        onSaveToPhone = { startSave(false) }, onSaveTo = { startSave(true) })
                }
            }
        }

        // ---------- bottom
        AnimatedVisibility(vm.mode == Mode.FIND && vm.query.isNotBlank(), modifier = Modifier.align(Alignment.BottomCenter).imePadding().navigationBarsPadding().padding(bottom = 16.dp),
            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + slideInVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 2 },
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())) { FindPill(vm, Modifier) }
        val bottomMod = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
        if (doc != null && vm.status == Status.Ready) {
            when {
                vm.mode == Mode.ANNOTATE -> AnnotateBar(vm, bottomMod.fillMaxWidth()) { if (vm.hasUnsaved) vm.showSave = true else vm.mode = Mode.READ }
                vm.speech.active -> ReadAloudCard(vm, bottomMod, onMessage = { main.message(it) }) { p ->
                    if (p in 0 until doc.pageCount) { vm.goTo?.invoke(p); vm.speakFrom(p) }
                }
                vm.mode == Mode.READ && vm.autoScroll -> AutoScrollBar(vm, bottomMod)
                vm.mode == Mode.READ && vm.practice -> PracticeBar(vm, bottomMod)
                vm.mode == Mode.READ -> AnimatedVisibility(vm.chrome, modifier = bottomMod,
                    enter = fadeIn(ms.defaultEffectsSpec()) + slideInVertically(ms.defaultSpatialSpec()) { it / 3 },
                    exit = fadeOut(ms.fastEffectsSpec()) + slideOutVertically(ms.fastSpatialSpec()) { it / 3 }) {
                    ReaderToolbar(Modifier, s.pageMode == PageMode.NIGHT, vm.page in bookmarks,
                        onPages = { vm.sheet = Sheet.PAGES },
                        onNight = { main.update { it.copy(pageMode = if (it.pageMode == PageMode.NIGHT) PageMode.NORMAL else PageMode.NIGHT) } },
                        onBookmark = { val p = vm.page; val had = p in bookmarks; vm.toggleBookmark()
                            val label = vm.bookmarkLabels[p]
                            if (had) main.message("Bookmark removed", "Undo") { vm.addBookmark(p, label) } else main.message("Page ${p + 1} bookmarked", "Name it") { vm.naming = p } },
                        onPen = { if (vm.rotation != 0) main.message("Turn pages upright to edit") else { vm.mode = Mode.ANNOTATE; vm.selection = null; vm.chrome = true } })
                }
            }
        }
    }

    vm.versions?.let { list ->
        AlertDialog(onDismissRequest = { vm.versions = null }, icon = { Icon(Ic.History, null) }, title = { Text("Earlier versions") },
            text = {
                Column {
                    Text("Kept for 30 days after you save over this PDF. Putting one back replaces the PDF as it is now.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    list.forEachIndexed { i, v ->
                        ListItem({ Text(java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.ENGLISH).format(java.util.Date(v.at))) },
                            supportingContent = { Text(com.sushant.pageone.data.Format.size(v.file.length())) },
                            trailingContent = { TextButton({ vm.versions = null; vm.restoreVersion(v) { main.message(it) } }, modifier = Modifier.testTag("version_restore_$i"), shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Text("Put back") } })
                    }
                }
            }, confirmButton = { TextButton({ vm.versions = null }, shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Text("Close") } })
    }
    vm.naming?.let { p -> BookmarkNameDialog(p, vm.bookmarkName(p), onSave = { n -> vm.nameBookmark(p, n); vm.naming = null; main.message(if (n.isBlank()) "Bookmark name removed" else "Bookmark named") }, onDismiss = { vm.naming = null }) }
    if (showSaveDialog) SaveToPhoneDialog(vm, onCancel = { showSaveDialog = false }) { name, withEdits ->
        showSaveDialog = false
        vm.saveToPhone(name, withEdits, null, reply)
    }

    // watermark, page numbers, password
    vm.stampSheet?.let { kind ->
        if (doc != null) ModalBottomSheet(onDismissRequest = { vm.stampSheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                when (kind) {
                    StampKind.WATERMARK -> com.sushant.pageone.ui.tools.WatermarkPanel(com.sushant.pageone.pdf.WatermarkSpec(), doc.pageCount, vm.page, preview = { doc },
                        removable = vm.hasOurWatermark, onRemoveOurs = { vm.stampSheet = null; vm.pendingStamp = StampJob(removeWatermark = true) }) { vm.stampSheet = null; vm.pendingStamp = StampJob(watermark = it) }
                    StampKind.NUMBERS -> com.sushant.pageone.ui.tools.NumbersPanel(doc.pageCount) { vm.stampSheet = null; vm.pendingStamp = StampJob(numbers = it) }
                    StampKind.PASSWORD -> com.sushant.pageone.ui.tools.PasswordPanel(vm.isProtected) { vm.stampSheet = null; vm.pendingStamp = StampJob(lock = it) }
                }
            }
        }
    }
    vm.pendingStamp?.let { job ->
        val onPhone = vm.isFileRef
        com.sushant.pageone.ui.tools.SaveChoiceDialog(
            title = when (job.suffix) { "watermarked" -> if (job.removeWatermark) "Remove the watermark?" else "Add the watermark?"; "numbered" -> "Add page numbers?"; "locked" -> "Lock this PDF?"; "unlocked" -> "Remove the password?"; else -> "Save?" },
            text = if (onPhone) "Save changes this PDF; the old version is kept for 30 days. Save as copy leaves it as it is." else "This PDF came from another app, so it is saved into Download › PageOne.",
            saveLabel = if (onPhone) "Save" else "Save to phone",
            onDismiss = { vm.pendingStamp = null },
            onSave = { vm.applyStamp(job, if (onPhone) SaveMode.REPLACE else SaveMode.TO_PHONE, null, reply) },
            onCopy = { pickFolder("stamp", " (${job.suffix})") },
            saveTag = "stamp_save", copyTag = "stamp_copy")
    }

    // ---------- sheets
    if (vm.sheet != Sheet.NONE && doc != null) {
        ModalBottomSheet(onDismissRequest = { vm.sheet = Sheet.NONE }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            when (vm.sheet) {
                Sheet.PAGES, Sheet.CONTENTS, Sheet.BOOKMARKS -> PagesSheet(vm, doc, bookmarks) { p -> vm.sheet = Sheet.NONE; vm.goTo?.invoke(p) }
                Sheet.OPTIONS -> OptionsSheet(vm, s, { main.update(it) }, doc)
                Sheet.MARKS -> MarksSheet(vm) { p -> vm.sheet = Sheet.NONE; vm.goTo?.invoke(p) }
                Sheet.TRANSLATE -> TranslateSheet(vm)
                Sheet.SIDE -> SidePickSheet(vm, main, nav)
                Sheet.RESULTS -> ResultsSheet(vm) { i -> vm.hitIndex = i; vm.sheet = Sheet.NONE; vm.saveFind() }
                Sheet.NONE -> {}
            }
        }
    }

    // ---------- dialogs
    // 2.0.2: one rule — a PDF on the phone: Save replaces it (old version kept 30 days); a PDF from another app:
    // Save puts it in Download › PageOne. Save as copy always asks where. Buttons stack when they don't fit.
    if (vm.showSave) AlertDialog(
        onDismissRequest = { if (!vm.saving) vm.showSave = false },
        icon = { Icon(Ic.Save, null) },
        title = { Text("Save your changes?") },
        text = { Text("You added ${if (vm.history.all.isEmpty()) "form entries" else vm.history.summary()} to ${vm.ref.name}." +
            if (vm.isFileRef) "" else " It came from another app, so Save puts it in Download › PageOne.") },
        confirmButton = {
            com.sushant.pageone.ui.components.DialogActions(listOf(
                Triple(if (vm.isFileRef) "Save" else "Save to phone", "save_save") { if (vm.isFileRef) vm.save(SaveMode.REPLACE, done = reply) else vm.save(SaveMode.TO_PHONE, done = reply) },
                Triple("Save as copy", "save_copy") { pickFolder("edits", " (edited)") },
                Triple("Discard", "save_discard") { vm.discard() },
            ), busy = vm.saving)
        },
    )
    vm.noteAt?.let { (p, at) ->
        AlertDialog(
            onDismissRequest = { vm.noteAt = null },
            title = { Text("Add a note") },
            text = { OutlinedTextField(noteText, { noteText = it }, minLines = 3, modifier = Modifier.fillMaxWidth().testTag("note_field")) },
            confirmButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { if (noteText.isNotBlank()) vm.addAnnot(Annot.Note(p, at, noteText.trim())); noteText = ""; vm.noteAt = null },
                modifier = Modifier.testTag("note_add")) { Text("Add") } },
            dismissButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { noteText = ""; vm.noteAt = null }) { Text("Cancel") } },
        )
    }
    if (renaming) {
        var name by remember { mutableStateOf(vm.ref.name.removeSuffix(".pdf")) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename") },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, suffix = { Text(".pdf") }, modifier = Modifier.testTag("rename_field")) },
            confirmButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = {
                val path = vm.ref.path ?: return@TextButton
                val old = File(path); val target = File(old.parentFile, Format.fileName(name))
                renaming = false
                if (target.exists() && target != old) main.message("A file with that name already exists")
                else if (old.renameTo(target)) {
                    android.media.MediaScannerConnection.scanFile(context, arrayOf(old.path, target.path), null, null)
                    vm.renamed(target.path); main.lib.scan(force = true); main.message("Renamed")
                } else main.message("Couldn’t rename this file")
            }, enabled = name.isNotBlank(), modifier = Modifier.testTag("rename_ok")) { Text("Rename") } },
            dismissButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
    if (details && doc != null) AlertDialog(
        onDismissRequest = { details = false },
        title = { Text("Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val f = vm.ref.path?.let { File(it) }
                Detail("Name", vm.ref.name)
                Detail("Pages", "${doc.pageCount}")
                Detail("Size", Format.size(f?.length() ?: doc.sourceFile.length()))
                Detail("Location", f?.parent ?: "Shared from another app")
                if (f != null) Detail("Modified", Format.shortDate(f.lastModified()) + ", " + Format.time(f.lastModified()))
                Detail("Protected", if (doc.password != null) "Yes, password" else "No")
            }
        },
        confirmButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { details = false }) { Text("Close") } },
    )
    // 2.0.2: delete moves the PDF to PageOne's trash; the snackbar has Undo
    if (confirmDelete) LaunchedEffect(Unit) {
        confirmDelete = false
        val path = vm.ref.path ?: return@LaunchedEffect
        val name = vm.ref.name
        nav.popBackStack()
        main.a.appScope.launch { com.sushant.pageone.ui.screens.trashFiles(main, listOf(path), "Deleted $name") }
    }
}

@Composable
private fun Detail(k: String, v: String) {
    Column { Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(v, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun ReaderMenu(open: Boolean, close: () -> Unit, vm: ReaderVm, main: MainVm, nav: NavHostController, starred: Boolean,
                       onRename: () -> Unit, onDetails: () -> Unit, onDelete: () -> Unit, onSaveToPhone: () -> Unit, onSaveTo: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val doc = vm.doc ?: return
    val isFile = vm.ref.path != null
    // grouped menu: Reading · This PDF · Tools · File — M3 Expressive rounded groups (2.0.2)
    com.sushant.pageone.ui.components.ExpressiveMenu(open, close, Modifier.testTag("reader_menu_list")) {
        @Composable fun item(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tag: String, strong: Boolean = false, action: () -> Unit) =
            com.sushant.pageone.ui.components.MenuItem(icon, label, tag, { close(); action() }, strong)
        com.sushant.pageone.ui.components.MenuGroup("Reading", first = true) {
            item(Ic.AutoStories, "Reading options", "m_options") { vm.sheet = Sheet.OPTIONS }
            item(Ic.RecordVoiceOver, "Read aloud", "m_read_aloud") { vm.speakFrom(vm.page) }
            item(Ic.School, if (vm.practice) "End practice" else "Practice mode", "m_practice") { if (vm.practice) vm.endPractice() else vm.startPractice() }
            item(Ic.Notes, "My marks", "m_marks") { vm.sheet = Sheet.MARKS }
            item(Ic.Straighten, if (vm.ruler) "Hide reading ruler" else "Reading ruler", "m_ruler") { vm.ruler = !vm.ruler }
            item(Ic.KeyboardDoubleArrowDown, if (vm.autoScroll) "Stop auto-scroll" else "Auto-scroll", "m_autoscroll") { if (vm.autoScroll) { vm.autoScroll = false; vm.autoPlaying = false } else vm.startAutoScroll() }
            item(Ic.VerticalSplit, "Side by side", "m_side") { vm.sheet = Sheet.SIDE }
        }
        com.sushant.pageone.ui.components.MenuGroup("This PDF") {
            if (!isFile) item(Ic.Download, "Save to phone", "m_save_phone", strong = true) { onSaveToPhone() }
            item(Ic.SaveToFolder, if (isFile) "Save a copy to…" else "Save to…", "m_save_to") { onSaveTo() }
            item(if (starred) Ic.StarFilled else Ic.StarOutlined, if (starred) "Remove star" else "Star", "m_star") { main.toggleStar(vm.ref, vm.fingerprint, doc.pageCount) }
            item(Ic.Share, "Share", "m_share") { Outputs.share(context, vm.ref) }
            item(Ic.OpenInNew, "Open with", "m_open_with") { runCatching { Outputs.openWith(context, vm.ref) } }
            item(Ic.Print, "Print", "m_print") { printFile(context, vm.ref.name, doc.sourceFile, doc.pageCount) }
            item(Ic.Image, "Save page as image", "m_save_image") {
                scope.launch {
                    val bmp = doc.render(vm.page, 2000)
                    if (bmp == null) { main.message("Couldn’t save the page"); return@launch }
                    runCatching { Outputs.saveImage(context, bmp, vm.ref.name.removeSuffix(".pdf") + " p${vm.page + 1}.png") }
                        .onSuccess { main.message("Page ${vm.page + 1} saved to Pictures/PageOne") }.onFailure { main.message("Couldn’t save the page") }
                }
            }
        }
        com.sushant.pageone.ui.components.MenuGroup("Tools") {
            val seed = vm.ref.path ?: vm.ref.uri
            item(Ic.BrandingWatermark, "Add watermark", "m_watermark") { vm.openStamp(StampKind.WATERMARK) }
            item(Ic.FormatListNumbered, "Page numbers", "m_numbers") { vm.openStamp(StampKind.NUMBERS) }
            item(if (vm.isProtected) Ic.LockOpen else Ic.Lock, if (vm.isProtected) "Password · remove or change" else "Password", "m_password") { vm.openStamp(StampKind.PASSWORD) }
            item(Ic.GridView, "Organise pages", "m_organise") { if (vm.hasUnsaved) vm.showSave = true else { com.sushant.pageone.ui.screens.OrganiseSession.password = vm.toolPassword(); nav.navigate(Routes.organise(if (isFile) seed else vm.ref.uri)) } }
            item(Ic.MergeType, "Merge with PDFs & images…", "m_merge") { nav.navigate(Routes.merge(seed)) }
            item(Ic.ContentCut, "Split or extract pages", "m_split") { nav.navigate(Routes.split(if (isFile) seed else vm.ref.uri)) }
            item(Ic.Compress, "Compress", "m_compress") { nav.navigate(Routes.compress(if (isFile) seed else vm.ref.uri)) }
        }
        com.sushant.pageone.ui.components.MenuGroup("File", last = true) {
            if (isFile) item(Ic.Edit, "Rename", "m_rename") { onRename() }
            val versions = remember(vm.ref.path, open) { vm.ref.path?.let { com.sushant.pageone.data.Backups.versionsOf(context, it) }.orEmpty() }
            if (versions.isNotEmpty()) item(Ic.History, "Earlier versions", "m_versions") { vm.versions = versions }
            item(Ic.Info, "Details", "m_details") { onDetails() }
            if (isFile) item(Ic.Delete, "Delete", "m_delete") { onDelete() }
        }
    }
}

/** Save to phone: name (from the PDF's own title when the file name is a messenger code) and, if edited, with or without edits. */
@Composable
private fun SaveToPhoneDialog(vm: ReaderVm, onCancel: () -> Unit, onSave: (String, Boolean) -> Unit) {
    var name by remember { mutableStateOf(vm.suggestedName()) }
    var withEdits by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(Ic.Download, null) },
        title = { Text("Save to phone") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("save_name"))
                if (vm.hasUnsaved) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().clickable { withEdits = true }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(withEdits, { withEdits = true }); Text("With my highlights and notes")
                    }
                    Row(Modifier.fillMaxWidth().clickable { withEdits = false }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(!withEdits, { withEdits = false }); Text("Original only")
                    }
                }
                Text("Download › PageOne", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
            }
        },
        confirmButton = { com.sushant.pageone.ui.components.DialogActions(listOf(
            Triple("Save", "save_phone_go") { onSave(name.ifBlank { vm.suggestedName() }, withEdits) },
            Triple("Cancel", "save_phone_cancel", onCancel)), busy = vm.saving) },
    )
}

/** The page area: scroll or page-by-page, pinch zoom, reflow, fast-scroll handle. */
@Composable
private fun BoxScope.Body(vm: ReaderVm, main: MainVm, doc: com.sushant.pageone.pdf.PdfDoc, pageMode: PageMode, crop: Boolean, paged: Boolean, twoPages: Boolean) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var view by remember { mutableStateOf(IntOffset(1, 1)) }
    var boxInRoot by remember { mutableStateOf(Offset.Zero) }
    val list = rememberLazyListState()
    val pager = rememberPagerState { doc.pageCount }
    val wide = with(density) { view.x.toDp() } >= 840.dp && view.x > view.y
    val perRow = if (twoPages && wide && !paged) 2 else 1      // one page per screen unless asked for
    val gap = with(density) { 10.dp.roundToPx() }
    // sideways (and, page by page, up/down) position of zoomed pages
    var ox by remember { mutableFloatStateOf(0f) }
    var oy by remember { mutableFloatStateOf(0f) }
    var zoomAnim by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var applyZoomRef by remember { mutableStateOf<((Float, Offset, Offset) -> Unit)?>(null) }
    var zoomPill by remember { mutableStateOf(false) }

    fun maxOx(z: Float = vm.zoom) = (view.x * z - view.x).coerceAtLeast(0f)
    /** The zoom has stopped moving: draw the pages sharp at it and remember it. */
    fun settle() {
        // near fit-width settles exactly on it, so it's easy to get back to 100%
        if (vm.zoom in 0.92f..1.08f && vm.zoom != 1f) { val from = Offset(view.x / 2f, view.y / 2f); applyZoomRef?.invoke(1f, from, from) }
        vm.renderZoom = vm.zoom
        vm.savePosition(if (paged) pager.currentPage else vm.page)
    }

    /**
     * Zoom to [target] keeping the bit of page that was under [from] under [to] (both in this box).
     * Pages are laid out for real at the new size in the same frame, so nothing jumps when the fingers lift.
     */
    fun applyZoom(target: Float, from: Offset, to: Offset) {
        val old = vm.zoom
        val nz = target.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (paged) {
            val i = pager.currentPage
            val g0 = pagedGeo(doc, vm, i, view.x, view.y, old, ox, oy)
            val fx = (from.x - g0.x) / g0.w; val fy = (from.y - g0.y) / g0.h
            val g1 = pagedGeo(doc, vm, i, view.x, view.y, nz, 0f, 0f)
            ox = (fx * g1.w - to.x).coerceIn(0f, (g1.w - view.x).coerceAtLeast(0f))
            oy = (fy * g1.h - to.y).coerceIn(0f, (g1.h - view.y).coerceAtLeast(0f))
            vm.zoom = nz
            return
        }
        val k = nz / old
        ox = if (nz <= 1f) 0f else ((ox + from.x) * k - to.x).coerceIn(0f, maxOx(nz))
        val info = list.layoutInfo
        val items = info.visibleItemsInfo
        if (items.isNotEmpty()) {
            val base = -info.viewportStartOffset                     // screen y of an item = offset + base
            val it = items.firstOrNull { from.y >= it.offset + base && from.y < it.offset + base + it.size }
                ?: items.minBy { kotlin.math.abs(it.offset + base + it.size / 2f - from.y) }
            val rows = (0 until doc.pageCount).chunked(perRow)
            fun rowH(r: Int, z: Float) = rowHeightPx(doc, vm, rows[r], view.x, z, gap)
            val frac = (from.y - (it.offset + base)) / it.size
            val newSize = it.size * rowH(it.index, nz) / rowH(it.index, old)
            val newTop = to.y - frac * newSize
            // scroll offset 0 puts the first visible item where it sits now minus its current offset
            val first = items.firstOrNull { i -> i.index == list.firstVisibleItemIndex } ?: items.first()
            val c = first.offset + base + (if (first.index == list.firstVisibleItemIndex) list.firstVisibleItemScrollOffset else 0)
            var idx = it.index
            var off = c - newTop
            while (off < 0 && idx > 0) { idx--; off += rowH(idx, nz) + gap }
            list.requestScrollToItem(idx, off.coerceAtLeast(0f).roundToInt())
        }
        vm.zoom = nz
    }

    SideEffect { applyZoomRef = { t, f, to -> applyZoom(t, f, to) } }
    // a new screen size (turning the phone, a dialog or the keyboard closing): pages re-centre and never leave a black gap
    LaunchedEffect(view) { ox = if (vm.zoom <= 1f) 0f else ox.coerceIn(0f, maxOx()); oy = 0f }
    fun go(p: Int) = scope.launch {
        if (paged) { ox = 0f; oy = 0f; pager.scrollToPage(p) } else list.scrollToItem(p / perRow)
        vm.savePosition(p)
    }
    SideEffect { vm.goTo = { p -> go(p) } }

    // restore where you stopped
    LaunchedEffect(vm.restore, view.x > 1) {
        val r = vm.restore ?: return@LaunchedEffect
        if (view.x <= 1) return@LaunchedEffect
        vm.zoom = r.second; vm.renderZoom = r.second; ox = 0f; oy = 0f
        delay(30)
        if (paged) pager.scrollToPage(r.first) else list.scrollToItem(r.first / perRow)
        vm.restore = null
    }
    // a new page in page-by-page mode starts at its top-left
    LaunchedEffect(paged) { if (paged) snapshotFlow { pager.currentPage }.distinctUntilChanged().collect { ox = 0f; oy = 0f } }
    // remember the page as you read
    LaunchedEffect(paged, perRow) {
        if (paged) snapshotFlow { pager.currentPage }.distinctUntilChanged().collectLatest { delay(400); vm.savePosition(it) }
        else snapshotFlow {
            val info = list.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            if (first == null) list.firstVisibleItemIndex * perRow
            else {
                val mid = info.viewportEndOffset / 3
                val item = info.visibleItemsInfo.firstOrNull { it.offset + it.size > mid } ?: first
                item.index * perRow
            }
        }.distinctUntilChanged().collectLatest { p -> vm.page = p.coerceIn(0, doc.pageCount - 1); delay(400); vm.savePosition(vm.page) }
    }
    // jump to the current search match
    LaunchedEffect(vm.hitIndex) { vm.hits.getOrNull(vm.hitIndex)?.let { if (it.page != vm.page) go(it.page) } }
    // volume keys
    LaunchedEffect(Unit) { KeyBus.events.collect { d -> go((vm.page + d).coerceIn(0, doc.pageCount - 1)) } }
    // read aloud follows the pages
    SideEffect {
        vm.speech.onPageDone = {
            val next = vm.speech.page + 1
            if (next < doc.pageCount) { go(next); vm.speakFrom(next) } else vm.speech.stop()
        }
    }
    // double-tap (2.0.2): at fit-width → 250 %, at any other zoom → back to fit-width, around the tapped spot
    vm.doubleTap = { root ->
        val p = root - boxInRoot
        val target = if (kotlin.math.abs(vm.zoom - 1f) < 0.02f) 2.5f else 1f
        zoomAnim?.cancel()
        zoomAnim = scope.launch {
            val start = vm.zoom
            androidx.compose.animation.core.animate(0f, 1f, animationSpec = androidx.compose.animation.core.tween(260)) { t, _ ->
                applyZoom(start + (target - start) * t, p, p)
            }
            settle()
        }
    }

    Box(
        Modifier.fillMaxSize().testTag("reader_area")
            .onSizeChanged { view = IntOffset(it.width, it.height) }
            .onGloballyPositioned { boxInRoot = it.positionInRoot() }
            .zoomGestures(vm,
                onZoom = { z, from, to -> zoomAnim?.cancel(); zoomPill = true; applyZoom(vm.zoom * z, from, to) },
                onEnd = { settle(); scope.launch { delay(900); zoomPill = false } })
            // one finger moves zoomed pages sideways (scroll mode) — up/down stays with the page list and its fling
            .scrollable(
                rememberScrollableState { d -> val o = ox; ox = (ox - d).coerceIn(0f, maxOx()); o - ox },
                Orientation.Horizontal,
                enabled = !paged && vm.zoom > 1.01f && vm.mode != Mode.ANNOTATE,
            )
            // page by page, a zoomed page pans freely
            .pointerInput(paged, vm.zoom > 1.01f, vm.mode) {
                if (paged && vm.zoom > 1.01f && vm.mode != Mode.ANNOTATE) detectDragGestures { ch, d ->
                    ch.consume()
                    val g = pagedGeo(doc, vm, pager.currentPage, view.x, view.y, vm.zoom, 0f, 0f)
                    ox = (ox - d.x).coerceIn(0f, (g.w - view.x).coerceAtLeast(0f))
                    oy = (oy - d.y).coerceIn(0f, (g.h - view.y).coerceAtLeast(0f))
                }
            },
    ) {
        when {
            vm.reflow -> Reflow(vm, doc, pageMode)
            paged -> PagedPages(vm, doc, pager, view.x, view.y, ox, oy, pageMode, crop)
            else -> ScrollPages(vm, doc, list, ox, view.x, pageMode, crop, spread = perRow == 2)
        }
    }
    if (!paged && !vm.reflow && doc.pageCount > 3) FastScroll(vm, doc.pageCount, list, perRow)
    // zoom level while pinching, e.g. "40%" or "250%"
    AnimatedVisibility(zoomPill, modifier = Modifier.align(Alignment.TopCenter).padding(top = 120.dp),
        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()), exit = fadeOut(MaterialTheme.motionScheme.slowEffectsSpec())) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.testTag("zoom_pill")) {
            Text("${(vm.zoom * 100).roundToInt()}%", style = MaterialTheme.typography.labelLargeEmphasized, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
        }
    }
    AutoScrollEffect(vm, list, pager, paged)
    if (vm.ruler && !vm.reflow) ReadingRuler(vm)
}

/**
 * Scrollbar on the right edge with the page pill beside it — like Google's PDF viewer, both show only while the
 * pages move (or the handle is dragged) and fade ~1.5 s after scrolling stops. Starting to scroll hides the controls.
 */
@Composable
private fun BoxScope.FastScroll(vm: ReaderVm, count: Int, list: androidx.compose.foundation.lazy.LazyListState, perRow: Int) {
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var trackH by remember { mutableIntStateOf(1) }
    var linger by remember { mutableStateOf(false) }
    val moving = dragging || list.isScrollInProgress
    LaunchedEffect(moving) {
        if (moving) { linger = true; if (!dragging && vm.mode == Mode.READ) vm.chrome = false }
        else { delay(com.sushant.pageone.ui.theme.AppMotion.SCROLLER_LINGER_MS.toLong()); linger = false }
    }
    // Smooth: the thumb follows the real scroll position pixel by pixel (not page by page), and it is moved in the
    // layout phase only, so scrolling never recomposes the scrollbar.
    fun scrollable(): Triple<Float, Float, Float> {   // (avg row height incl. spacing, total scrollable px, scrolled px)
        val info = list.layoutInfo
        val vis = info.visibleItemsInfo
        if (vis.isEmpty()) return Triple(1f, 1f, 0f)
        val avg = vis.sumOf { it.size + info.mainAxisItemSpacing }.toFloat() / vis.size
        val viewport = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
        val total = (avg * info.totalItemsCount + info.beforeContentPadding + info.afterContentPadding - viewport).coerceAtLeast(1f)
        val scrolled = list.firstVisibleItemIndex * avg + list.firstVisibleItemScrollOffset
        return Triple(avg, total, scrolled)
    }
    val frac = remember(list) { derivedStateOf { if (!list.canScrollForward) 1f else scrollable().let { (_, t, sc) -> (sc / t).coerceIn(0f, 1f) } } }
    val thumbPx = with(LocalDensity.current) { 56.dp.toPx() }
    val ms = MaterialTheme.motionScheme
    AnimatedVisibility(moving || linger, modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(top = 120.dp, bottom = 130.dp),
        enter = fadeIn(ms.fastEffectsSpec()), exit = fadeOut(ms.slowEffectsSpec())) {
        Box(Modifier.fillMaxHeight().width(44.dp).onSizeChanged { trackH = it.height }.testTag("fast_scroll")
            .pointerInput(count) {
                detectVerticalDragGestures(onDragStart = { dragging = true }, onDragEnd = { dragging = false }, onDragCancel = { dragging = false }) { ch, _ ->
                    ch.consume()
                    // drag maps to an exact scroll position (row + offset), so the pages glide instead of jumping a page at a time
                    val f = ((ch.position.y - thumbPx / 2) / (trackH - thumbPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val (avg, total, _) = scrollable()
                    val target = f * total
                    val row = (target / avg).toInt().coerceIn(0, (list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                    val off = (target - row * avg).roundToInt().coerceAtLeast(0)
                    vm.page = (row * perRow).coerceIn(0, count - 1)
                    scope.launch { list.scrollToItem(row, off) }
                }
            }) {
            Box(Modifier.align(Alignment.TopEnd)
                .offset { IntOffset(0, ((trackH - thumbPx) * frac.value).roundToInt()) }
                .padding(end = 6.dp).size(if (dragging) 10.dp else 6.dp, 56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
    }
    // page pill next to the scrollbar, riding with the thumb
    AnimatedVisibility(moving || linger, modifier = Modifier.align(Alignment.TopEnd).padding(top = 120.dp, end = 22.dp),
        enter = fadeIn(ms.fastEffectsSpec()), exit = fadeOut(ms.slowEffectsSpec())) {
        val gap = with(LocalDensity.current) { 12.dp.roundToPx() }
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier.offset { IntOffset(0, ((trackH - thumbPx) * frac.value).roundToInt() + gap) }.testTag("page_pill")) {
            Text("${vm.page + 1} / $count", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

/** Reflow: the page text re-flowed to fit the phone. Scanned pages have no text. */
@Composable
private fun Reflow(vm: ReaderVm, doc: com.sushant.pageone.pdf.PdfDoc, pageMode: PageMode) {
    val bg = when (pageMode) { PageMode.NIGHT -> androidx.compose.ui.graphics.Color(0xFF121212); PageMode.SEPIA -> androidx.compose.ui.graphics.Color(0xFFF6ECD6); else -> androidx.compose.ui.graphics.Color.White }
    val fg = if (pageMode == PageMode.NIGHT) androidx.compose.ui.graphics.Color(0xFFE6E6E6) else androidx.compose.ui.graphics.Color(0xFF1F1F1F)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = vm.page)
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().background(bg).testTag("reflow"), contentPadding = PaddingValues(top = 110.dp, bottom = 120.dp, start = 22.dp, end = 22.dp)) {
        items(doc.pageCount) { i ->
            val text by produceState<String?>(null, doc, i) { value = doc.pageText(i) }
            Column(Modifier.padding(bottom = 22.dp)) {
                Text("Page ${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(text?.ifBlank { "No text on this page (it may be a scanned image)." } ?: "…", style = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.15f), color = fg)
            }
        }
    }
}
