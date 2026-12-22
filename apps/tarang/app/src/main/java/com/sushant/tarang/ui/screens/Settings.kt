@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.sushant.tarang.BuildConfig
import com.sushant.tarang.Diagnostics
import com.sushant.tarang.TarangApp
import com.sushant.tarang.data.*
import com.sushant.tarang.ui.LocalDockPadding
import com.sushant.tarang.ui.LocalNav
import com.sushant.tarang.ui.LocalVm
import com.sushant.tarang.ui.R0
import com.sushant.tarang.ui.components.*
import com.sushant.tarang.ui.theme.LocalIsDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val lib by vm.library.collectAsState()
    val scanning by vm.scanning.collectAsState()
    var dialog by remember { mutableStateOf("") }
    val dark = LocalIsDark.current
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            vm.setSettings { it.copy(lyricsTree = uri.toString()) }; vm.snack.tryEmit("Lyrics folder set")
        }
    }
    val fmt = SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH)

    // this week's listening for the Stats card at the top
    val period0 = remember { vm.repo.statsPeriod(0) }
    val rows by remember { vm.repo.dao.playsSince(minOf(period0.prevFrom, System.currentTimeMillis() - 400L * 86_400_000L)) }.collectAsState(null)
    val week = remember(rows, lib) { rows?.let { buildStats(it, period0, 0, lib.byId, System.currentTimeMillis()) } }
    val cs = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().testTag("settings")) {
        InnerTopBar("Settings", nav::back)          // stays in place while the page scrolls
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = LocalDockPadding.current)) {
            // ---- Stats card (Stats lives here now)
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(32.dp)).background(cs.primaryContainer)
                .clickable(onClickLabel = "Open stats") { nav.go(R0.STATS) }.padding(horizontal = 20.dp, vertical = 18.dp).testTag("set_stats"),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Insights, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                        Text("Your stats", style = MaterialTheme.typography.titleSmall, color = cs.onPrimaryContainer)
                    }
                    Text(week?.let { formatListen(it.totalMs) } ?: "…", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = cs.onPrimaryContainer)
                    Text("listened this week" + (week?.streak?.takeIf { it > 1 }?.let { " · $it-day streak" } ?: ""), style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer)
                }
                week?.bars?.takeIf { it.isNotEmpty() }?.let { b -> Box(Modifier.width(96.dp)) { Bars(b, cs.primary, cs.onPrimaryContainer, height = 56.dp, labels = false) } }
                Icon(Icons.Rounded.ChevronRight, null, tint = cs.onPrimaryContainer, modifier = Modifier.padding(start = 8.dp))
            }

            // ---- Appearance first: Theme as three connected buttons, wallpaper colours, Pure black (only in dark: it
            // folds away in Light and the card above takes the group's round bottom corners), the moving background,
            // and Cover swipe
            SectionLabel("Appearance")
            SettingsGroup {
                GroupChoice("Theme", Icons.Rounded.Contrast, Tone.PINK, ThemeMode.entries.map { it.label }, ThemeMode.entries.indexOf(s.themeMode), "set_theme",
                    tags = listOf("system", "light", "dark")) { i -> vm.setSettings { it.copy(themeMode = ThemeMode.entries[i]) } }
                if (Build.VERSION.SDK_INT >= 31) GroupSwitch("Use wallpaper colours", "The app takes its colours from your wallpaper", s.wallpaperColors, "set_wallpaper", Icons.Rounded.Palette, Tone.PINK) { v -> vm.setSettings { it.copy(wallpaperColors = v) } }
                androidx.compose.animation.AnimatedVisibility(dark, enter = androidx.compose.animation.expandVertically(spring(dampingRatio = 0.9f, stiffness = 500f)) + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 500f)) + androidx.compose.animation.fadeOut()) {
                    GroupSwitch("Pure black", "Darker dark mode for OLED screens", s.pureBlack, "set_pure_black", Icons.Rounded.DarkMode, Tone.PINK) { v -> vm.setSettings { it.copy(pureBlack = v) } }
                }
                // the full player's background drifts in the song's colours while it plays
                GroupSlider("Moving background", BG_MOTION_LABELS, s.bgMotion, "set_bg_motion", Icons.Rounded.BlurOn, Tone.PINK) { v -> vm.setSettings { it.copy(bgMotion = v) } }
                GroupChoice("Cover swipe", Icons.Rounded.ViewCarousel, Tone.PINK, listOf("No peek", "One peek"), if (s.carouselPeek) 1 else 0, "set_carousel",
                    tags = listOf("no_peek", "one_peek")) { i -> vm.setSettings { it.copy(carouselPeek = i == 1) } }
            }

            SectionLabel("Playback")
            SettingsGroup {
                GroupSwitch("Gapless playback", "No silence between songs of the same album", s.gapless, "set_gapless", Icons.Rounded.LinearScale, Tone.BLUE) { v -> vm.setSettings { it.copy(gapless = v, crossfadeSec = if (v) 0 else it.crossfadeSec) } }
                GroupSlider("Crossfade", listOf("Off", "2 s", "4 s", "6 s", "8 s", "10 s"), s.crossfadeSec / 2, "set_crossfade", Icons.Rounded.Gradient, Tone.BLUE) { v ->
                    vm.setSettings { it.copy(crossfadeSec = v * 2, gapless = if (v > 0) false else it.gapless) } }
                GroupSwitch("Fade on pause and resume", "Music fades out when you pause and rises again when you resume", s.fadePause, "set_fade_pause", Icons.AutoMirrored.Rounded.VolumeDown, Tone.BLUE) { v -> vm.setSettings { it.copy(fadePause = v) } }
                GroupSwitch("Resume on headphones", "Start playing when headphones or Bluetooth connect", s.resumeOnConnect, "set_resume", Icons.Rounded.Headphones, Tone.BLUE) { v -> vm.setSettings { it.copy(resumeOnConnect = v) } }
                GroupSwitch("Keep shuffle on", "Shuffle stays on for new lists and after closing the app", s.persistentShuffle, "set_persistent_shuffle", Icons.Rounded.Shuffle, Tone.BLUE) { v -> vm.setSettings { it.copy(persistentShuffle = v) } }
                GroupSwitch("Even out loud and quiet songs", "Songs play at about the same loudness", s.volumeLevelling, "set_levelling", Icons.Rounded.Equalizer, Tone.BLUE) { v -> vm.setSettings { it.copy(volumeLevelling = v) } }
                GroupSwitch("Swipe down to clear queue", "Swipe the mini player down to stop the music and clear the queue", s.swipeToStop, "set_swipe_stop", Icons.Rounded.SwipeDown, Tone.BLUE) { v -> vm.setSettings { it.copy(swipeToStop = v) } }
            }

            SectionLabel("Lyrics")
            SettingsGroup {
                GroupSwitch("Always save lyrics into the song file", "Lyrics you add are written into the song, so other players show them too", s.alwaysSaveLyrics, "set_always_save_lyrics", Icons.Rounded.Save, Tone.PURPLE) { v -> vm.setSettings { it.copy(alwaysSaveLyrics = v) } }
                GroupRow("Lyrics folder", if (s.lyricsTree == null) "Pick the folder where your .lrc files are" else Uri.parse(s.lyricsTree).lastPathSegment?.substringAfter(':')?.ifBlank { "Phone storage" } ?: "Set",
                    Icons.AutoMirrored.Rounded.Notes, Tone.PURPLE, "set_lyrics_folder",
                    trailing = if (s.lyricsTree != null) { { IconButton(onClick = { vm.setSettings { it.copy(lyricsTree = null) } }) { Icon(Icons.Rounded.Close, "Forget lyrics folder") } } } else null) { treePicker.launch(null) }
            }

            SectionLabel("Library & folders")
            SettingsGroup {
                GroupRow("Customise Library", s.libTabs.joinToString(" · ") { LibraryLayout.TABS.getValue(it) }, Icons.Rounded.DashboardCustomize, Tone.GREEN, "set_library") { dialog = "library" }
                GroupRow("Folders to scan", "${plural(lib.folders.size, "folder")} shown", Icons.Rounded.FolderOpen, Tone.GREEN, "set_folders") { nav.go(R0.SCAN_FOLDERS) }
                GroupRow("Skip short audio", if (s.skipShortSec == 0) "Show every file" else "Hide files shorter than ${s.skipShortSec} s", Icons.Rounded.ContentCut, Tone.GREEN, "set_short") { dialog = "short" }
                GroupRow("Rescan now", if (scanning) "Scanning…" else vm.prefs.lastScanAt.takeIf { it > 0 }?.let { "Last scan ${fmt.format(Date(it))} · ${plural(lib.songs.size, "song")}" } ?: "Look for new songs",
                    Icons.Rounded.Refresh, Tone.GREEN, "set_rescan", enabled = !scanning) { vm.rescan() }
            }

            SectionLabel("Notification")
            SettingsGroup {
                GroupRow("Extra buttons", s.notifButtons.joinToString(" · ") { it.label }, Icons.Rounded.Notifications, Tone.AMBER, "set_buttons") { dialog = "buttons" }
                GroupSwitch("Cover on lock screen", "Show the song's cover on the lock screen", s.lockCover, "set_lock_cover", Icons.Rounded.Lock, Tone.AMBER) { v -> vm.setSettings { it.copy(lockCover = v) } }
            }

            SectionLabel("Feel")
            SettingsGroup {
                GroupSwitch("Haptics", "Small taps when you press buttons and change songs", s.haptics, "set_haptics", Icons.Rounded.Vibration, Tone.GREY) { v -> vm.setSettings { it.copy(haptics = v) } }
            }

            SectionLabel("Stats")
            SettingsGroup {
                GroupRow("When a play counts", "After 30 seconds of real listening", Icons.Rounded.Timer, Tone.GREY, "set_count_info", onClick = null)
                GroupRow("Reset stats", "Clear all listening history", Icons.Rounded.RestartAlt, Tone.GREY, "set_reset") { dialog = "reset" }
            }

            Spacer(Modifier.height(16.dp))
            SettingsGroup {
                GroupRow("About", "Version, developer", Icons.Rounded.Info, Tone.GREY, "set_about") { nav.go(R0.ABOUT) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    when (dialog) {
        "library" -> CustomiseLibrarySheet { dialog = "" }
        "short" -> PickerSheet("Skip short audio", listOf(0, 10, 30, 60), s.skipShortSec, { if (it == 0) "Show all" else "$it s" }, "short_sheet", { dialog = "" }, perRow = 4) { v -> vm.setSettings { it.copy(skipShortSec = v) }; dialog = "" }
        "reset" -> ConfirmDialog("Reset stats?", "All listening history, play counts and streaks are cleared. Your songs and playlists stay.", "Reset", { dialog = "" }, { dialog = ""; vm.resetStats() })
        "buttons" -> ExtraButtonsSheet(s.notifButtons, { dialog = "" }) { picked -> vm.setSettings { it.copy(notifButtons = picked) }; dialog = "" }
    }
}

@Composable
fun DiagnosticsScreen() {
    val vm = LocalVm.current
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val lib by vm.library.collectAsState()
    var crashes by remember { mutableStateOf(Diagnostics.crashes(TarangApp.instance)) }
    var clear by remember { mutableStateOf(false) }
    val fmt = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.ENGLISH)
    val info = listOf(
        "App" to "Tarang ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "Phone" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Songs" to "${lib.songs.size} shown · ${lib.all.size} found",
        "Last scan" to (vm.prefs.lastScanAt.takeIf { it > 0 }?.let { "${fmt.format(Date(it))} · took ${vm.prefs.lastScanMs} ms" } ?: "Never"),
    )
    Column(Modifier.fillMaxSize().testTag("diagnostics")) {
        InnerTopBar("Diagnostics", nav::back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = LocalDockPadding.current)) {
            info.forEach { (k, v) -> ListItemRow(k, v) }
            SectionLabel("Crash reports")
            if (crashes.isEmpty()) Text("No crashes recorded", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            crashes.reversed().take(5).forEach { c ->
                Text(c.take(1200), fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp))
            }
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = {
                    val text = info.joinToString("\n") { "${it.first}: ${it.second}" } + "\n\n" + crashes.takeLast(3).joinToString("\n")
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "Tarang diagnostics").putExtra(Intent.EXTRA_TEXT, text), "Share report"))
                }, Modifier.testTag("share_report")) { Icon(Icons.Rounded.Share, null); Spacer(Modifier.width(8.dp)); Text("Share report") }
                if (crashes.isNotEmpty()) OutlinedButton(onClick = { clear = true }) { Text("Clear reports") }
            }
        }
    }
    if (clear) ConfirmDialog("Clear crash reports?", "The saved crash details are deleted from this phone.", "Clear", { clear = false }, {
        clear = false; Diagnostics.file(TarangApp.instance).delete(); crashes = emptyList()
    })
}

@Composable
fun AboutScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().testTag("about")) {
        InnerTopBar("About", nav::back)
        // no page padding on the sides: the cards keep the same 14dp edges as on every other page
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp, bottom = 24.dp).padding(bottom = LocalDockPadding.current), horizontalAlignment = Alignment.CenterHorizontally) {
            AppIcon(112.dp)
            Spacer(Modifier.height(16.dp))
            Text("Tarang", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(28.dp))
            // tapping Version 5 times opens Diagnostics (not mentioned anywhere in the app)
            var taps by remember { mutableIntStateOf(0) }
            var lastTap by remember { mutableLongStateOf(0L) }
            SettingsGroup(Modifier.testTag("about_cards")) {
                GroupRow("Version", "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", Icons.Rounded.Tag, Tone.GREY, "about_version") {
                    val now = System.currentTimeMillis()
                    taps = if (now - lastTap < 1500) taps + 1 else 1
                    lastTap = now
                    if (taps >= 5) { taps = 0; nav.go(R0.DIAGNOSTICS) }
                }
                GroupRow("Developed by", "Sushant Kumar", Icons.Rounded.Person, Tone.GREY, "about_dev", onClick = null)
                GroupRow("Email", "sushant.sare@gmail.com", Icons.Rounded.Email, Tone.GREY, "about_email") {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:sushant.sare@gmail.com")).putExtra(Intent.EXTRA_SUBJECT, "Tarang")) }
                }
            }
        }
    }
}

/** Colour pairs for the round icons in Settings (Android 16 style). */
enum class Tone { BLUE, PURPLE, PINK, GREEN, AMBER, GREY }

@Composable
private fun toneColors(t: Tone): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    val dark = LocalIsDark.current
    fun c(v: Long) = androidx.compose.ui.graphics.Color(v)
    return when (t) {
        Tone.BLUE -> if (dark) c(0xFF1F3A5C) to c(0xFFB9D7FF) else c(0xFFCDE6FF) to c(0xFF0A4A7A)
        Tone.PURPLE -> if (dark) c(0xFF3D2A55) to c(0xFFE6C9FF) else c(0xFFF3D9FF) to c(0xFF5A2A7A)
        Tone.PINK -> if (dark) c(0xFF55283A) to c(0xFFFFC9DC) else c(0xFFFFD8E4) to c(0xFF7A1E3E)
        Tone.GREEN -> if (dark) c(0xFF1F4430) to c(0xFFB5EDC6) else c(0xFFD2E8D4) to c(0xFF1F4A2F)
        Tone.AMBER -> if (dark) c(0xFF4A3414) to c(0xFFFFD9A8) else c(0xFFFFDDB0) to c(0xFF7A3E00)
        Tone.GREY -> if (dark) c(0xFF2E3030) to c(0xFFDADADA) else c(0xFFE3E3E3) to c(0xFF333333)
    }
}

/** A group of settings rows: big rounded outer corners, tight inner ones, small gaps (Android 16 style). */
@Composable
fun SettingsGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(26.dp)), verticalArrangement = Arrangement.spacedBy(3.dp), content = content)
}

@Composable
private fun GroupRow(title: String, sub: String?, icon: androidx.compose.ui.graphics.vector.ImageVector, tone: Tone, tag: String, enabled: Boolean = true,
                     trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)?) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = toneColors(tone)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(cs.surfaceContainer)
        .let { if (onClick != null) it.clickable(enabled = enabled, onClick = onClick) else it }
        .heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.4f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = cs.onSurface)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        if (trailing != null) { Spacer(Modifier.width(8.dp)); trailing() }
    }
}

val BG_MOTION_LABELS = listOf("Off", "Slow", "Calm", "Medium", "Lively")

/** A settings card whose choices sit right in the card as a connected pill group (no pop-up). */
@Composable
private fun GroupChoice(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tone: Tone, options: List<String>, selected: Int, tag: String,
                        tags: List<String>, onPick: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = toneColors(tone)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(cs.surfaceContainer).padding(top = 12.dp, bottom = 14.dp).testTag(tag)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(16.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(10.dp))
        SegmentedRow(options, selected, { if (it != selected) onPick(it) }, tagPrefix = "${tag}_", tags = tags)
    }
}

/** Notification extra buttons: a small bottom sheet; pick exactly 2, then Save. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExtraButtonsSheet(current: List<NotifButton>, onDismiss: () -> Unit, onSave: (List<NotifButton>) -> Unit) {
    val state = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    var pick by remember { mutableStateOf(current.toSet()) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, modifier = Modifier.testTag("buttons_sheet")) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 20.dp)) {
            Text("Extra buttons", style = MaterialTheme.typography.titleLarge)
            Text("Choose 2 buttons to show next to play, previous and next.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            NotifButton.entries.forEachIndexed { i, b ->
                val on = b in pick
                val c = groupCorners(i, NotifButton.entries.size, big = 22.dp)
                Row(Modifier.fillMaxWidth().padding(bottom = 3.dp).clip(RoundedCornerShape(c[0], c[1], c[3], c[2])).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(enabled = on || pick.size < 2) { pick = if (on) pick - b else pick + b }
                    .padding(vertical = 4.dp).testTag("button_${b.name.lowercase()}"), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(on, { pick = if (on) pick - b else pick + b }, enabled = on || pick.size < 2)
                    Text(b.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = { onSave(NotifButton.entries.filter { it in pick }) }, enabled = pick.size == 2,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("buttons_save")) { Text("Save") }
        }
    }
}

/** A settings card with a stepped slider; the current step's name shows on the right. */
@Composable
private fun GroupSlider(title: String, labels: List<String>, value: Int, tag: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tone: Tone, onChange: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = toneColors(tone)
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(cs.surfaceContainer).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp).testTag(tag)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) { Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(16.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(labels[v.roundToInt().coerceIn(0, labels.lastIndex)], style = MaterialTheme.typography.labelLarge, color = cs.primary, modifier = Modifier.testTag("${tag}_value"))
        }
        Slider(v, { v = it; onChange(it.roundToInt()) }, valueRange = 0f..labels.lastIndex.toFloat(), steps = labels.size - 2,
            modifier = Modifier.padding(start = 56.dp).semantics { stateDescription = labels[v.roundToInt().coerceIn(0, labels.lastIndex)] }.testTag("${tag}_slider"))
    }
}

@Composable
private fun GroupSwitch(title: String, sub: String?, on: Boolean, tag: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tone: Tone, onChange: (Boolean) -> Unit) =
    GroupRow(title, sub, icon, tone, tag, trailing = { Switch(on, onChange) }) { onChange(!on) }
