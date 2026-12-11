@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.reader

import com.sushant.pageone.ui.components.searchAnchor
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.contentDescription
import kotlin.math.roundToInt
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.sushant.pageone.ui.theme.Ic

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sushant.pageone.data.PageMode
import com.sushant.pageone.data.Settings
import com.sushant.pageone.pdf.PdfDoc
import com.sushant.pageone.pdf.Tool
import com.sushant.pageone.ui.components.ConnectedButtons
import com.sushant.pageone.ui.components.Group
import com.sushant.pageone.ui.components.SettingNav
import com.sushant.pageone.ui.components.SettingSwitch
import com.sushant.pageone.ui.theme.PageOneCorners
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

internal val floatColor @Composable get() = MaterialTheme.colorScheme.surfaceContainerHighest

/** Floating back button in its own circle. */
@Composable
fun CircleButton(icon: ImageVector, description: String, onClick: () -> Unit, tag: String) {
    Surface(onClick = onClick, shape = CircleShape, color = floatColor, shadowElevation = 3.dp, modifier = Modifier.size(52.dp).testTag(tag)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description) }
    }
}

/** Reader top: back circle · plain title and page · split pill (search | ⋮). */
@Composable
fun ReaderTop(title: String, subtitle: String, onBack: () -> Unit, right: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to c.surfaceContainerHigh, 0.55f to c.surfaceContainerHigh.copy(alpha = 0.92f), 1f to Color.Transparent))
        .statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircleButton(Ic.ArrowBack, "Back", onBack, "reader_back")
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("reader_title"))
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, modifier = Modifier.testTag("reader_page"))
            }
            right()
        }
    }
}

@Composable
fun SplitPill(onSearch: () -> Unit, anchor: com.sushant.pageone.ui.components.SearchAnchor? = null, menu: @Composable (Boolean, () -> Unit) -> Unit) {
    // Search | ⋮ — the same connected button group (G2.3) as Home and folders
    var open by remember { mutableStateOf(false) }
    com.sushant.pageone.ui.components.ActionGroup(listOf(
        com.sushant.pageone.ui.components.GroupAction(Ic.Search, "Find in PDF", "reader_find",
            modifier = if (anchor != null) Modifier.searchAnchor(anchor) else Modifier) { onSearch() },
        com.sushant.pageone.ui.components.GroupAction(Ic.MoreVert, "More options", "reader_menu", anchored = { menu(open) { open = false } }) { open = true },
    ), container = floatColor, elevation = 3.dp, size = 52.dp)
}

/** Highlighter colours (opaque; blended with Multiply so the text shows through) and pen inks. */
val HIGHLIGHTS = listOf(0xFFF6D23C.toInt(), 0xFF8EE08A.toInt(), 0xFF7FD3F7.toInt(), 0xFFF7A1C4.toInt(), 0xFFFFB066.toInt(), 0xFFC4B5FD.toInt())
val INKS = listOf(0xFF1F1F1F.toInt(), 0xFF1F4FBF.toInt(), 0xFFC62828.toInt(), 0xFF2E7D32.toInt(), 0xFF6A1B9A.toInt(), 0xFFEF6C00.toInt())

/** Editing: Undo and Redo together as one connected group (G2.3); each is greyed out when there's nothing to do. */
@Composable
fun UndoRedoPill(vm: ReaderVm) {
    @Suppress("UNUSED_VARIABLE") val v = vm.annotVersion
    com.sushant.pageone.ui.components.ActionGroup(listOf(
        com.sushant.pageone.ui.components.GroupAction(Ic.Undo, "Undo", "tool_undo", enabled = vm.canUndo()) { vm.undo() },
        com.sushant.pageone.ui.components.GroupAction(Ic.Redo, "Redo", "tool_redo", enabled = vm.canRedo()) { vm.redo() },
    ), container = floatColor, elevation = 3.dp, size = 52.dp)
}

@Composable
fun ReaderToolbar(modifier: Modifier, night: Boolean, bookmarked: Boolean, onPages: () -> Unit, onNight: () -> Unit, onBookmark: () -> Unit, onPen: () -> Unit) {
    androidx.compose.material3.HorizontalFloatingToolbar(
        expanded = true,
        floatingActionButton = {
            androidx.compose.material3.FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = onPen, modifier = Modifier.testTag("pen_fab")) {
                Icon(Ic.Edit, "Edit and annotate")
            }
        },
        modifier = modifier.testTag("floating_toolbar"),
    ) {
        ToolIcon(Ic.GridView, "Pages, contents and bookmarks", false, onPages, "tb_pages")
        ToolIcon(if (night) Ic.LightMode else Ic.DarkMode, if (night) "Normal pages" else "Night mode", night, onNight, "tb_night")
        ToolIcon(if (bookmarked) Ic.BookmarkFilled else Ic.BookmarkAdd, if (bookmarked) "Remove bookmark" else "Bookmark this page", bookmarked, onBookmark, "tb_bookmark")
    }
}

@Composable
fun ToolIcon(icon: ImageVector, description: String, on: Boolean, onClick: () -> Unit, tag: String) {
    IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = onClick, modifier = Modifier.testTag(tag), colors = if (on) IconButtonDefaults.filledTonalIconButtonColors() else IconButtonDefaults.iconButtonColors()) {
        Icon(icon, description)
    }
}

@Composable
fun AnnotateBar(vm: ReaderVm, modifier: Modifier, onDone: () -> Unit) {
    val hl = vm.tool == Tool.HIGHLIGHT || vm.tool == Tool.UNDERLINE
    fun pick(t: Tool) {
        val same = (t == Tool.HIGHLIGHT && hl) || t == vm.tool
        if (same) vm.toolOptions = !vm.toolOptions
        else { vm.tool = if (t == Tool.HIGHLIGHT && vm.underlineStyle) Tool.UNDERLINE else t; vm.toolOptions = false }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(vm.toolOptions && (hl || vm.tool == Tool.PEN),
            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) + expandVertically(MaterialTheme.motionScheme.fastSpatialSpec(), expandFrom = Alignment.Bottom),
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec(), shrinkTowards = Alignment.Bottom)) {
            ToolOptions(vm, pen = vm.tool == Tool.PEN)
        }
        androidx.compose.material3.HorizontalFloatingToolbar(
            expanded = true,
            floatingActionButton = {
                androidx.compose.material3.FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = onDone, modifier = Modifier.testTag("annotate_done")) {
                    Icon(Ic.Check, "Done")
                }
            },
            modifier = Modifier.testTag("annotate_bar"),
        ) {
            ToolButton(Ic.Highlighter, Ic.HighlighterFilled, "Highlighter", hl, vm.color, "tool_highlight") { pick(Tool.HIGHLIGHT) }
            ToolButton(Ic.Edit, Ic.EditFilled, "Pen", vm.tool == Tool.PEN, vm.penColor, "tool_pen") { pick(Tool.PEN) }
            ToolButton(Ic.Eraser, Ic.EraserFilled, "Eraser", vm.tool == Tool.ERASER, null, "tool_eraser") { pick(Tool.ERASER) }
            ToolButton(Ic.StickyNote, Ic.StickyNoteFilled, "Note", vm.tool == Tool.NOTE, null, "tool_note") { pick(Tool.NOTE) }
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, iconOn: ImageVector, label: String, on: Boolean, dot: Int?, tag: String, onClick: () -> Unit) {
    androidx.compose.material3.FilledTonalIconToggleButton(checked = on, onCheckedChange = { onClick() },
        shapes = androidx.compose.material3.IconButtonDefaults.toggleableShapes(),
        colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconToggleButtonColors(containerColor = Color.Transparent),
        modifier = Modifier.size(52.dp, 48.dp).testTag(tag)) {
        Box {
            Icon(if (on) iconOn else icon, label)
            if (dot != null) Box(Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(10.dp).clip(CircleShape)
                .background(Color(dot).copy(alpha = 1f)).border(2.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape))
        }
    }
}

/** The options panel: style (highlighter only), colours and a size slider with a live preview dot. */
@Composable
private fun ToolOptions(vm: ReaderVm, pen: Boolean) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth().testTag("tool_options")) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            if (pen) Text("Pen", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 10.dp))
            else com.sushant.pageone.ui.components.ConnectedButtons(listOf("Highlight", "Underline"), if (vm.underlineStyle) 1 else 0,
                { i -> vm.underlineStyle = i == 1; vm.tool = if (i == 1) Tool.UNDERLINE else Tool.HIGHLIGHT },
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp), tagPrefix = "hl_style", fill = true)
            val colors = if (pen) INKS else HIGHLIGHTS
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                colors.forEachIndexed { i, c ->
                    val sel = if (pen) vm.penColor == c else vm.color == c
                    Box(Modifier.size(40.dp).clip(CircleShape).clickable { if (pen) vm.penColor = c else vm.color = c }.testTag("color_$i"),
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.size(if (sel) 28.dp else 34.dp).clip(CircleShape).background(Color(c))
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                        if (sel) Box(Modifier.matchParentSize().border(3.dp, MaterialTheme.colorScheme.primary, CircleShape))
                    }
                }
            }
            val range = if (pen) 0.8f..6f else 6f..24f
            val value = if (pen) vm.penWidth else vm.hlWidth
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    val d = (4f + (value - range.start) / (range.endInclusive - range.start) * 20f).dp
                    Box(Modifier.size(d).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface))
                }
                androidx.compose.material3.Slider(value = value, onValueChange = { if (pen) vm.penWidth = it else vm.hlWidth = it }, valueRange = range,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp).testTag("tool_size"))
                Text(value.roundToInt().toString(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(28.dp))
            }
        }
    }
}

@Composable
fun SelectionPopup(vm: ReaderVm, modifier: Modifier) {
    val context = LocalContext.current
    var more by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(24.dp), color = floatColor, shadowElevation = 6.dp, modifier = modifier.height(48.dp).testTag("selection_popup")) {
        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            PopupItem("Copy", "sel_copy") {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("PDF text", vm.selection?.text ?: ""))
                vm.selection = null
            }
            PopupItem("Highlight", "sel_highlight") { vm.markSelection(false) }
            PopupItem("Underline", "sel_underline") { vm.markSelection(true) }
            PopupItem("Share", "sel_share") { com.sushant.pageone.data.Outputs.shareText(context, vm.selection?.text ?: ""); vm.selection = null }
            Box {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { more = true }, modifier = Modifier.size(40.dp)) { Icon(Ic.MoreVert, "More") }
                DropdownMenu(more, { more = false }) {
                    DropdownMenuItem({ Text("Read aloud from here") }, {
                        more = false
                        val s = vm.selection ?: return@DropdownMenuItem
                        vm.speakFrom(s.page, s.text)
                        vm.selection = null
                    }, leadingIcon = { Icon(Ic.RecordVoiceOver, null) })
                    DropdownMenuItem({ Text("Edit") }, { more = false; vm.selection = null; vm.editFromSelection?.invoke() }, leadingIcon = { Icon(Ic.Edit, null) }, modifier = Modifier.testTag("sel_edit"))
                    DropdownMenuItem({ Text("Translate") }, { more = false; vm.translateSelection() }, leadingIcon = { Icon(Ic.Translate, null) }, modifier = Modifier.testTag("sel_translate"))
                    DropdownMenuItem({ Text("Look up meaning") }, {
                        more = false; val t = vm.selection?.text.orEmpty(); vm.selection = null
                        lookUp(context, t, inHindi = !Translate.isHindi(t))
                    }, leadingIcon = { Icon(Ic.Search, null) }, modifier = Modifier.testTag("sel_lookup"))
                }
            }
        }
    }
}

@Composable
private fun PopupItem(label: String, tag: String, onClick: () -> Unit) {
    TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onClick, modifier = Modifier.testTag(tag), contentPadding = PaddingValues(horizontal = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Find bar: field with "3 of 12", next/previous, and options. */
/**
 * Find in this PDF: one slim bar (back | words | clear | Aa). Aa opens Whole word and Match case and stays tinted while
 * either is on. With the box empty, this PDF's recent searches show underneath (each with × to remove).
 */
@Composable
fun FindBar(vm: ReaderVm, history: List<String>) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    var options by remember { mutableStateOf(false) }
    val optionsOn = vm.wholeWord || vm.matchCase
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).testTag("find_bar")) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = floatColor, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Row(Modifier.padding(start = 4.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { vm.closeFind() }, modifier = Modifier.testTag("find_close")) { Icon(Ic.ArrowBack, "Close find") }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (vm.query.isEmpty()) Text("Find in this PDF", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    BasicTextField(vm.query, { vm.query = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { vm.runSearch(save = true) }), modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("find_field"))
                }
                if (vm.query.isNotEmpty()) IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { vm.query = "" },
                    modifier = Modifier.testTag("find_clear")) { Icon(Ic.Close, "Clear") }
                Box {
                    androidx.compose.material3.IconToggleButton(checked = optionsOn, onCheckedChange = { options = true },
                        shapes = androidx.compose.material3.IconButtonDefaults.toggleableShapes(),
                        colors = androidx.compose.material3.IconButtonDefaults.iconToggleButtonColors(
                            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer, checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                        modifier = Modifier.size(48.dp, 40.dp).testTag("find_options").semantics { contentDescription = "Search options" }) {
                        Text("Aa", style = MaterialTheme.typography.titleSmall)
                    }
                    // each option has its own icon; when on, its row is tinted and ticked on the right (nothing shifts)
                    DropdownMenu(options, { options = false }, shape = MaterialTheme.shapes.large, modifier = Modifier.padding(horizontal = 6.dp)) {
                        FindOption(Ic.MatchWord, "Whole word", vm.wholeWord, "find_whole") { options = false; vm.wholeWord = !vm.wholeWord; vm.runSearch(save = false) }
                        FindOption(Ic.MatchCase, "Match case", vm.matchCase, "find_case") { options = false; vm.matchCase = !vm.matchCase; vm.runSearch(save = false) }
                    }
                }
            }
        }
        // recent searches for this PDF, only while the box is empty
        AnimatedVisibility(vm.query.isEmpty() && history.isNotEmpty(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = floatColor, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("find_recent")) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text("Recent in this PDF", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 4.dp))
                    history.take(5).forEachIndexed { i, h ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.query = h; vm.runSearch(save = true) }
                            .padding(start = 20.dp, end = 4.dp).testTag("find_recent_$i"), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Ic.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("find_recent_icon_$i"))
                            Text(h, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 16.dp).testTag("find_recent_text_$i"))
                            IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { vm.removeFind(h) },
                                modifier = Modifier.testTag("find_recent_remove_$i")) { Icon(Ic.Close, "Remove $h", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FindOption(icon: ImageVector, label: String, on: Boolean, tag: String, onClick: () -> Unit) {
    val bg = if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val fg = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = bg, contentColor = fg,
        modifier = Modifier.padding(vertical = 2.dp).widthIn(min = 200.dp).height(48.dp).testTag(tag).semantics { stateDescription = if (on) "On" else "Off" }) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 12.dp, end = 12.dp))
            Icon(Ic.Check, null, modifier = Modifier.graphicsLayer { alpha = if (on) 1f else 0f })
        }
    }
}

/** Match pill above the keyboard (G2.3 connected group): "3 of 18" | previous | next | all results. */
@Composable
fun FindPill(vm: ReaderVm, modifier: Modifier) {
    val has = vm.hits.isNotEmpty()
    val label = when {
        has -> "${vm.hitIndex + 1} of ${vm.hits.size}${if (vm.searching) "+" else ""}"
        vm.searching -> "Searching…"
        vm.searchDone -> "No matches"
        else -> "…"
    }
    val count = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(modifier.testTag("find_pill"), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 8.dp, bottomEnd = 8.dp), color = floatColor, shadowElevation = 3.dp,
            modifier = Modifier.height(52.dp).testTag("find_count")) {
            Box(Modifier.padding(start = 20.dp, end = 18.dp), contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
        }
        com.sushant.pageone.ui.components.ActionGroup(listOf(
            com.sushant.pageone.ui.components.GroupAction(Ic.KeyboardArrowUp, "Previous match", "find_prev", enabled = has) { vm.nextHit(-1) },
            com.sushant.pageone.ui.components.GroupAction(Ic.KeyboardArrowDown, "Next match", "find_next", enabled = has) { vm.nextHit(1) },
            com.sushant.pageone.ui.components.GroupAction(Ic.List, "All results", "find_all", enabled = has) { vm.sheet = Sheet.RESULTS },
        ), container = floatColor, elevation = 3.dp, size = 52.dp, joinStart = true)
    }
}

/** Sheet with segmented Pages | Contents | Bookmarks. */
@Composable
fun PagesSheet(vm: ReaderVm, doc: PdfDoc, bookmarks: List<Int>, onGo: (Int) -> Unit) {
    val tab = when (vm.sheet) { Sheet.CONTENTS -> 1; Sheet.BOOKMARKS -> 2; else -> 0 }
    Column(Modifier.fillMaxWidth().heightIn(min = 420.dp).padding(bottom = 16.dp)) {
        ConnectedButtons(listOf("Pages", "Contents", "Bookmarks"), tab, { vm.sheet = listOf(Sheet.PAGES, Sheet.CONTENTS, Sheet.BOOKMARKS)[it] },
            Modifier.padding(horizontal = 24.dp).fillMaxWidth(), height = 40.dp, fill = true, tagPrefix = "sheet_tab")
        Spacer(Modifier.height(14.dp))
        when (tab) {
            0 -> {
                var goto by remember { mutableStateOf("") }
                val n = goto.toIntOrNull()
                Row(Modifier.padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(goto, { goto = it.filter { c -> c.isDigit() }.take(5) }, singleLine = true, placeholder = { Text("Go to page (1–${doc.pageCount})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { if (n != null && n in 1..doc.pageCount) onGo(n - 1) }),
                        isError = goto.isNotEmpty() && (n == null || n !in 1..doc.pageCount), modifier = Modifier.weight(1f).testTag("goto_field"))
                    Button(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { if (n != null && n in 1..doc.pageCount) onGo(n - 1) }, enabled = n != null && n in 1..doc.pageCount, modifier = Modifier.height(52.dp).testTag("goto_go")) { Text("Go") }
                }
                Spacer(Modifier.height(14.dp))
                LazyVerticalGrid(GridCells.Adaptive(100.dp), Modifier.heightIn(max = 520.dp).padding(horizontal = 20.dp).testTag("thumb_grid"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items((0 until doc.pageCount).toList(), key = { it }) { i -> Thumb(doc, i, i == vm.page) { onGo(i) } }
                }
            }
            1 -> {
                val o = vm.outline
                when {
                    o == null -> Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.testTag("contents_loading")) }
                    o.isEmpty() -> Text("This PDF has no table of contents.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp))
                    else -> {
                        val currentIdx = o.indexOfLast { it.page in 0..vm.page }
                        LazyColumn(Modifier.heightIn(max = 520.dp).testTag("toc")) {
                            itemsIndexed(o) { i, it ->
                                val on = i == currentIdx
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(MaterialTheme.shapes.extraLarge)
                                    .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                    .clickable(enabled = it.page >= 0) { onGo(it.page) }.padding(start = 12.dp + 16.dp * it.level, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
                                    Text(it.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        color = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface)
                                    if (it.page >= 0) Text("${it.page + 1}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (bookmarks.isEmpty()) Text("No bookmarks yet. Tap the bookmark button in the toolbar to save a page.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                else LazyColumn(Modifier.heightIn(max = 520.dp).testTag("bookmark_list")) {
                    itemsIndexed(bookmarks) { i, p ->
                        val name = vm.bookmarkName(p)
                        Row(Modifier.fillMaxWidth().clickable { onGo(p) }.padding(start = 24.dp, end = 8.dp, top = 6.dp, bottom = 6.dp).heightIn(min = 52.dp).testTag("bm_row_$i"), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Ic.Bookmark, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name ?: "Page ${p + 1}", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (name != null) Text("Page ${p + 1}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { vm.naming = p }, modifier = Modifier.testTag("bm_rename_$i")) { Icon(Ic.Edit, "Name bookmark") }
                            IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { vm.removeBookmark(p); vm.onBookmarkRemoved?.invoke(p) }) { Icon(Ic.Close, "Remove bookmark") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Thumb(doc: PdfDoc, i: Int, current: Boolean, onClick: () -> Unit) {
    val bmp by produceState<android.graphics.Bitmap?>(null, i) { value = doc.render(i, 220) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick).testTag("thumb_$i")) {
        val sz = doc.sizes[i]
        Box(Modifier.fillMaxWidth().aspectRatio(sz.width / sz.height).shadow(1.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(Color.White)
            .then(if (current) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier)) {
            bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
        }
        Text("${i + 1}", style = MaterialTheme.typography.bodySmall, fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 5.dp))
    }
}

@Composable
fun ResultsSheet(vm: ReaderVm, onGo: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(if (vm.hits.size == 1) "1 result for “${vm.query.trim()}”" else "${vm.hits.size} results for “${vm.query.trim()}”", style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        LazyColumn(Modifier.heightIn(max = 520.dp).testTag("results_list")) {
            itemsIndexed(vm.hits) { i, h ->
                Row(Modifier.fillMaxWidth().clickable { onGo(i) }.padding(horizontal = 24.dp, vertical = 10.dp)) {
                    Text("p.${h.page + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(52.dp))
                    Text(com.sushant.pageone.ui.screens.highlight(h.snippet.ifEmpty { "Page ${h.page + 1}" }, vm.query.trim()), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun OptionsSheet(vm: ReaderVm, s: Settings, update: ((Settings) -> Settings) -> Unit, doc: PdfDoc) {
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Text("Reading options", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Triple(PageMode.NORMAL, Ic.LightMode, "Normal"), Triple(PageMode.NIGHT, Ic.DarkMode, "Night"), Triple(PageMode.SEPIA, Ic.Coffee, "Sepia"))
                .forEach { (m, ic, l) ->
                    val on = s.pageMode == m
                    Surface(onClick = { update { it.copy(pageMode = m) } }, shape = RoundedCornerShape(20.dp),
                        color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.weight(1f).testTag("mode_${m.name.lowercase()}")) {
                        Column(Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(ic, null); Spacer(Modifier.height(6.dp)); Text(l, style = MaterialTheme.typography.labelMedium) }
                    }
                }
        }
        Spacer(Modifier.height(14.dp))
        ConnectedButtons(listOf("Scroll", "Page by page"), if (s.pageByPage) 1 else 0, { i -> update { it.copy(pageByPage = i == 1) } },
            Modifier.padding(horizontal = 24.dp).fillMaxWidth(), height = 40.dp, fill = true, tagPrefix = "scroll_mode")
        Spacer(Modifier.height(14.dp))
        val wideScreen = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840
        val n = if (wideScreen) 8 else 7
        Group {
            SettingSwitch(Ic.Article, "Reflow text", if (doc.hasRichText) "Fit text to the screen" else "Fit text to the screen (text PDFs)", vm.reflow, { vm.reflow = it }, 0, n, "opt_reflow")
            SettingSwitch(Ic.Crop, "Crop white margins", null, s.cropMargins, { v -> update { it.copy(cropMargins = v) } }, 1, n, "opt_crop")
            if (wideScreen) SettingSwitch(Ic.AutoStories, "Two pages side by side", "When the screen is wide", s.twoPages, { v -> update { it.copy(twoPages = v) } }, 2, n, "opt_two_pages")
            val o = if (wideScreen) 1 else 0
            SettingNav(Ic.Rotate90DegreesCw, "Rotate pages", if (vm.rotation == 0) "Upright" else "${vm.rotation}°", { vm.rotation = (vm.rotation + 90) % 360; vm.selection = null }, 2 + o, n, "opt_rotate", chevron = false)
            SettingSwitch(Ic.ScreenLockRotation, "Lock rotation", null, vm.lockRotation, { vm.lockRotation = it }, 3 + o, n, "opt_lock_rotation")
            SettingSwitch(Ic.LightMode, "Keep screen on", null, s.keepScreenOn, { v -> update { it.copy(keepScreenOn = v) } }, 4 + o, n, "opt_screen_on")
            SettingSwitch(Ic.VolumeUp, "Volume keys turn pages", null, s.volumeKeys, { v -> update { it.copy(volumeKeys = v) } }, 5 + o, n, "opt_volume")
            SettingSwitch(Ic.Fullscreen, "Full screen while reading", "Hide the status and navigation bars with the controls", s.fullScreen, { v -> update { it.copy(fullScreen = v) } }, 6 + o, n, "opt_fullscreen")
        }
    }
}

@Composable
fun ReadAloudCard(vm: ReaderVm, modifier: Modifier, onMessage: (String) -> Unit, onPage: (Int) -> Unit) {
    val sp = vm.speech
    Surface(shape = MaterialTheme.shapes.extraLarge, color = floatColor, shadowElevation = 6.dp, modifier = modifier.fillMaxWidth().testTag("read_aloud")) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.RecordVoiceOver, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Reading aloud · page ${sp.page + 1}", style = MaterialTheme.typography.titleSmall)
                    Text("${sp.voiceName} · ${sp.rate}×", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { sp.stop() }, modifier = Modifier.testTag("speak_close")) { Icon(Ic.Close, "Stop reading") }
            }
            // speed: one connected button group
            val rates = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
            com.sushant.pageone.ui.components.ConnectedButtons(listOf("0.75×", "1×", "1.25×", "1.5×", "2×"), rates.indexOf(sp.rate).coerceAtLeast(0),
                { i -> sp.changeRate(rates[i]) }, Modifier.fillMaxWidth().padding(top = 8.dp), height = 36.dp, fill = true, tagPrefix = "speak_rate")
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { onPage(sp.page - 1) }, enabled = sp.page > 0) { Icon(Ic.SkipPrevious, "Previous page") }
                FilledIconButton(onClick = { sp.toggle() }, shapes = androidx.compose.material3.IconButtonDefaults.shapes(), modifier = Modifier.size(64.dp).testTag("speak_toggle")) {
                    Icon(if (sp.playing) Ic.PauseFilled else Ic.PlayArrowFilled, if (sp.playing) "Pause" else "Play", Modifier.size(30.dp))
                }
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { onPage(sp.page + 1) }) { Icon(Ic.SkipNext, "Next page") }
                IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { onMessage(sp.cycleSleep()) }) { Icon(if (sp.sleepAt != null) Ic.TimerOff else Ic.Timer, "Sleep timer") }
            }
        }
    }
}

@Composable
fun PasswordDialog(wrong: Boolean, name: String, onOpen: (String) -> Unit, onCancel: () -> Unit) {
    var pw by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(Ic.Lock, null) },
        title = { Text("This PDF is protected") },
        text = {
            Column(Modifier.semantics { testTagsAsResourceId = true }) {
                Text("Enter the password to open $name.")
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(pw, { pw = it }, singleLine = true, label = { Text("Password") }, isError = wrong,
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (pw.isNotEmpty()) onOpen(pw) }),
                    trailingIcon = { IconButton(shapes = androidx.compose.material3.IconButtonDefaults.shapes(), onClick = { show = !show }) { Icon(if (show) Ic.VisibilityOff else Ic.Visibility, if (show) "Hide password" else "Show password") } },
                    supportingText = { Text(if (wrong) "Password incorrect. Try again." else "The password is not saved") },
                    modifier = Modifier.fillMaxWidth().testTag("password_field"))
            }
        },
        confirmButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = { onOpen(pw) }, enabled = pw.isNotEmpty(), modifier = Modifier.semantics { testTagsAsResourceId = true }.testTag("password_open")) { Text("Open") } },
        dismissButton = { TextButton(shapes = androidx.compose.material3.ButtonDefaults.shapes(), onClick = onCancel) { Text("Cancel") } },
    )
}

/** Hands the file to Android's print service (no Cloud Print). */
fun printFile(context: Context, name: String, file: File, pages: Int) {
    val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    pm.print(name, object : PrintDocumentAdapter() {
        override fun onLayout(old: PrintAttributes?, new: PrintAttributes?, cancel: CancellationSignal?, cb: LayoutResultCallback, extras: Bundle?) {
            if (cancel?.isCanceled == true) { cb.onLayoutCancelled(); return }
            cb.onLayoutFinished(PrintDocumentInfo.Builder(name).setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(pages).build(), true)
        }
        override fun onWrite(range: Array<out PageRange>?, dest: ParcelFileDescriptor, cancel: CancellationSignal?, cb: WriteResultCallback) {
            runCatching {
                FileInputStream(file).use { i -> FileOutputStream(dest.fileDescriptor).use { o -> i.copyTo(o) } }
                cb.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            }.onFailure { cb.onWriteFailed(it.message) }
        }
    }, null)
}
