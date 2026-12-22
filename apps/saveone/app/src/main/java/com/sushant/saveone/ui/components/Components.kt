@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.saveone.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.sushant.saveone.R
import com.sushant.saveone.data.Formats
import com.sushant.saveone.data.MediaKind
import com.sushant.saveone.data.Source
import com.sushant.saveone.ui.Media
import com.sushant.saveone.ui.theme.AppMotion
import com.sushant.saveone.ui.theme.GroupInner
import com.sushant.saveone.ui.theme.GroupOuter
import com.sushant.saveone.ui.theme.LocalSaveOne
import com.sushant.saveone.ui.theme.TileShape
import kotlinx.coroutines.launch

enum class SaveState { IDLE, SAVING, SAVED }

@Composable
fun MediaImage(
    uri: Uri, kind: MediaKind, modifier: Modifier = Modifier, sizePx: Int? = null, contentScale: ContentScale = ContentScale.Crop,
    crossfade: Boolean = true, placeholderSizePx: Int? = null, blurred: Boolean = false,
) {
    val ctx = LocalContext.current
    val req = remember(uri, kind, sizePx, placeholderSizePx, blurred) {
        ImageRequest.Builder(ctx).data(uri).apply {
            if (sizePx != null) size(sizePx)
            if (kind == MediaKind.VIDEO) { decoderFactory(VideoFrameDecoder.Factory()); videoFrameMillis(1000) }
            crossfade(crossfade)
            memoryCacheKey(uri.toString() + "@" + (sizePx ?: 0) + if (blurred) "b" else "")
            if (blurred) transformations(BlurTransformation())
            // Show the already-decoded grid thumbnail instantly while the big image loads (no blank frame on swipe)
            if (placeholderSizePx != null) placeholderMemoryCacheKey(MemoryCache.Key(uri.toString() + "@" + placeholderSizePx))
        }.build()
    }
    AsyncImage(model = req, contentDescription = null, modifier = modifier, contentScale = contentScale)
}

/** 48dp touch target around a smaller visual button that sits on a photo. */
@Composable
private fun OnImageButton(desc: String, stateText: String?, role: Role, enabled: Boolean, onClick: () -> Unit, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.size(52.dp)
            .semantics { contentDescription = desc; this.role = role; if (stateText != null) stateDescription = stateText }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center, content = content,
    )
}

/**
 * Statuses tile button: white circle with an orange download arrow → Expressive loading indicator → the circle
 * morphs into a green scalloped "cookie" with a tick (saved).
 */
@Composable
fun SaveButton(state: SaveState, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val ex = LocalSaveOne.current
    val desc = stringResource(when (state) { SaveState.IDLE -> R.string.cd_save; SaveState.SAVING -> R.string.cd_saving; SaveState.SAVED -> R.string.cd_saved })
    val shape = rememberMorphingShape(if (state == SaveState.SAVED) MaterialShapes.Cookie9Sided else MaterialShapes.Circle)
    val pop by animateFloatAsState(if (state == SaveState.SAVED) 1f else 0.96f, AppMotion.pop(), label = "pop")
    OnImageButton(desc, null, Role.Button, state == SaveState.IDLE, onClick, modifier) {
        Box(
            Modifier.size(size).scale(pop).shadow(4.dp, shape).clip(shape)
                .background(if (state == SaveState.SAVED) ex.savedOnImage else ex.chipOnImage),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(state, transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith fadeOut() }, label = "save") { s ->
                when (s) {
                    SaveState.IDLE -> Icon(Icons.Rounded.Download, null, tint = ex.brandOnImage, modifier = Modifier.size(size * 0.55f))
                    SaveState.SAVING -> LoadingIndicator(Modifier.size(size * 0.8f), color = ex.brandOnImage)
                    SaveState.SAVED -> Icon(Icons.Rounded.Check, null, tint = ex.onImage, modifier = Modifier.size(size * 0.55f))
                }
            }
        }
    }
}

/** Saved tile: soft white circle with a crossed eye = only in SaveOne; orange cookie with an open eye = in Gallery. */
@Composable
fun EyeButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val ex = LocalSaveOne.current
    val desc = stringResource(if (visible) R.string.cd_eye_hide else R.string.cd_eye_show)
    val stateText = stringResource(if (visible) R.string.saveo_on else R.string.saveo_off)
    val shape = rememberMorphingShape(if (visible) MaterialShapes.Cookie9Sided else MaterialShapes.Circle)
    OnImageButton(desc, stateText, Role.Switch, true, onClick, modifier) {
        Box(
            Modifier.size(size).shadow(3.dp, shape).clip(shape).background(if (visible) ex.activeOnImage else ex.chipOnImageSoft),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(visible, transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith fadeOut() }, label = "eye") { v ->
                Icon(if (v) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, null, tint = if (v) ex.onImage else ex.iconOnChip, modifier = Modifier.size(size * 0.5f))
            }
        }
    }
}

/** "▶ 0:15" pill on video thumbnails. */
@Composable
fun DurationBadge(text: String, modifier: Modifier = Modifier) {
    val ex = LocalSaveOne.current
    Row(
        modifier.clip(CircleShape).background(ex.durationBg).padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.PlayArrow, null, tint = ex.onImage, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(2.dp))
        Text(text, color = ex.onImage, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** "Saving…" pill on a status WhatsApp is still writing (never hidden, never skipped). */
@Composable
fun SavingBadge(modifier: Modifier = Modifier) {
    val ex = LocalSaveOne.current
    Row(
        modifier.clip(CircleShape).background(ex.durationBg).padding(start = 4.dp, end = 10.dp, top = 2.dp, bottom = 2.dp).testTag("saving_badge"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LoadingIndicator(Modifier.size(20.dp), color = ex.onImage)
        Spacer(Modifier.width(2.dp))
        Text(stringResource(R.string.saving_badge), color = ex.onImage, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
fun SourceBadge(source: Source, modifier: Modifier = Modifier) {
    val ex = LocalSaveOne.current
    val label = source.shortBadge ?: return
    Box(modifier.size(26.dp).clip(RoundedCornerShape(8.dp)).background(ex.chipOnImage), contentAlignment = Alignment.Center) {
        Text(label, color = ex.businessBadge, style = MaterialTheme.typography.labelLarge)
    }
}

/** Small history chip: this is SaveOne's kept copy (WhatsApp already deleted the original). */
@Composable
fun KeptBadge(modifier: Modifier = Modifier) {
    val ex = LocalSaveOne.current
    val desc = stringResource(R.string.cd_kept)
    Box(modifier.size(26.dp).clip(CircleShape).background(ex.durationBg).semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.History, null, tint = ex.onImage, modifier = Modifier.size(16.dp))
    }
}

/**
 * Grid tile used on both tabs: 28dp corners, portrait. Selecting shrinks the picked tiles inside an orange ring
 * (Expressive selection); [current] outlines the item open in the tablet preview.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaTile(
    media: Media,
    saveState: SaveState?,
    selecting: Boolean,
    selected: Boolean,
    durationOf: suspend (Uri) -> Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    sizePx: Int = 360,
    galleryVisible: Boolean? = null,
    onEye: () -> Unit = {},
    current: Boolean = false,
) {
    val known = media.saved?.durationMs?.takeIf { it > 0 }
    var duration by remember(media.uri) { mutableLongStateOf(known ?: -1L) }
    val pending = media.status?.pending == true
    LaunchedEffect(media.uri, pending) { if (media.kind == MediaKind.VIDEO && known == null && !pending) duration = durationOf(media.uri) }
    val durText = if (media.kind == MediaKind.VIDEO && duration > 0) Formats.duration(duration) else null
    val desc = if (media.kind == MediaKind.VIDEO) stringResource(R.string.cd_video_status, durText ?: "") else stringResource(R.string.cd_photo_status)
    val selDesc = if (selecting) stringResource(if (selected) R.string.cd_selected else R.string.cd_not_selected) else null
    val savedDesc = if (saveState == SaveState.SAVED) stringResource(R.string.cd_saved) else null
    val pendingDesc = if (pending) stringResource(R.string.saving_badge) else null
    val cs = MaterialTheme.colorScheme
    val ex = LocalSaveOne.current
    val inset by animateDpAsState(if (selected) 8.dp else 0.dp, AppMotion.select(), label = "inset")
    val corner by animateDpAsState(if (selected) 36.dp else 28.dp, AppMotion.select(), label = "corner")
    val ring = selected || current
    Box(
        modifier
            .aspectRatio(0.8f)
            .then(if (ring) Modifier.border(3.dp, cs.primary, RoundedCornerShape(corner + 6.dp)) else Modifier)
            .padding(inset.coerceAtLeast(0.dp)) // the bouncy select spring overshoots below 0
            .clip(RoundedCornerShape(corner))
            .background(cs.surfaceContainerHigh)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics(mergeDescendants = false) {
                contentDescription = listOfNotNull(desc, savedDesc, pendingDesc).joinToString(", ")
                if (selDesc != null) stateDescription = selDesc
            },
    ) {
        if (pending) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(if (media.kind == MediaKind.VIDEO) Icons.Rounded.PlayArrow else Icons.Rounded.Image, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(40.dp))
            }
        } else MediaImage(media.uri, media.kind, Modifier.fillMaxSize(), sizePx = sizePx)
        Row(Modifier.align(Alignment.TopStart).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape)
                        .background(if (selected) cs.primary else ex.selectRing)
                        .border(2.5.dp, if (selected) cs.primary else ex.onImage, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { if (selected) Icon(Icons.Rounded.Check, null, tint = cs.onPrimary, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(6.dp))
            }
            when {
                pending -> SavingBadge()
                durText != null -> DurationBadge(durText)
            }
        }
        Row(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (media.status?.kept == true && !selecting) KeptBadge()
            if (media.saved == null) SourceBadge(media.source)
        }
        if (saveState != null && !selecting && !pending) SaveButton(saveState, onSave, Modifier.align(Alignment.BottomEnd).padding(2.dp))
        if (galleryVisible != null && !selecting) EyeButton(galleryVisible, onEye, Modifier.align(Alignment.BottomEnd).padding(2.dp).testTag("eye"))
    }
}

/** The one filled primary button of a screen (Expressive: shape squishes on press). */
@Composable
fun GlossyButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, large: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, shapes = ButtonDefaults.shapes(),
        modifier = modifier.heightIn(min = if (large) 56.dp else 40.dp),
        contentPadding = PaddingValues(horizontal = if (large) 28.dp else 18.dp),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(if (large) 22.dp else 18.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Secondary (tonal) button. */
@Composable
fun TonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, large: Boolean = false, enabled: Boolean = true) {
    FilledTonalButton(
        onClick = onClick, enabled = enabled, shapes = ButtonDefaults.shapes(),
        modifier = modifier.heightIn(min = if (large) 56.dp else 40.dp),
        contentPadding = PaddingValues(horizontal = if (large) 24.dp else 16.dp),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** SaveOne app icon (cream tile, photo + orange video card + save badge). */
@Composable
fun AppIcon(size: Dp, modifier: Modifier = Modifier) {
    val corner = size * 0.3f
    Box(modifier.size(size).clip(RoundedCornerShape(corner)), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.size(size * 1.5f))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(size * 1.5f))
    }
}

/**
 * Large flexible top bar (Expressive): big emphasized title with an optional line under it,
 * optional leading app icon and actions on the right.
 */
@Composable
fun ScreenTitle(
    title: String, modifier: Modifier = Modifier, subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null, actions: @Composable () -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) { leading(); Spacer(Modifier.width(12.dp)) }
            Text(
                title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).widthIn(min = 72.dp).semantics { heading() },
            )
            actions()
        }
        if (subtitle != null) Text(
            subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 6.dp).testTag("screen_subtitle"),
        )
    }
}

/** Empty / not-set-up states: an Expressive shape composition, a title, one line, and an action. */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, illustration: Boolean = true, icon: ImageVector = Icons.Rounded.Image, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (illustration) { ShapeIllustration(icon); Spacer(Modifier.height(20.dp)) }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 300.dp))
        if (action != null) { Spacer(Modifier.height(24.dp)); action() }
    }
}

@Composable
fun ShapeIllustration(icon: ImageVector, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.size(width = 200.dp, height = 170.dp)) {
        Box(Modifier.offset(10.dp, 18.dp).size(120.dp).clip(MaterialShapes.Cookie12Sided.toShape()).background(cs.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(44.dp))
        }
        Box(Modifier.align(Alignment.BottomEnd).offset((-6).dp, (-8).dp).size(104.dp).clip(MaterialShapes.Clover4Leaf.toShape()).background(cs.tertiaryContainer), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, null, tint = cs.onTertiaryContainer, modifier = Modifier.size(44.dp))
        }
    }
}

/** Section title above a group (Android 16 Settings style: small, primary colour). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier.padding(start = 28.dp, end = 20.dp, top = 22.dp, bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

/**
 * Segmented list group (Android 16 Settings style): rows 2dp apart, big outer corners, small inner corners.
 * Rows use surfaceContainer, the card colour, in every mode.
 */
@Composable
fun Group(modifier: Modifier = Modifier, vararg rows: @Composable () -> Unit) {
    val ex = LocalSaveOne.current
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { i, row ->
            val top = if (i == 0) GroupOuter else GroupInner
            val bottom = if (i == rows.lastIndex) GroupOuter else GroupInner
            val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
            Surface(
                shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth(),
                border = if (ex.isAmoled) androidx.compose.foundation.BorderStroke(1.dp, ex.cardBorder) else null,
            ) { row() }
        }
    }
}

/** Kept for older call sites: one group with the given content in a single card. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) = Group(modifier, { Column { content() } })

/** Leading row icon in a tinted circle. */
@Composable
fun ColorIcon(icon: ImageVector, @Suppress("UNUSED_PARAMETER") bg: Color = Color.Unspecified, modifier: Modifier = Modifier, tint: Color = Color.Unspecified) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.size(40.dp).clip(CircleShape).background(cs.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (tint == Color.Unspecified) cs.onSecondaryContainer else tint, modifier = Modifier.size(22.dp))
    }
}

/** Expressive switch: a tick inside the thumb when on. */
@Composable
fun AppSwitch(checked: Boolean, enabled: Boolean = true) {
    Switch(
        checked = checked, onCheckedChange = null, enabled = enabled,
        thumbContent = if (checked) ({ Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }) else null,
    )
}

@Composable
fun SettingRow(
    icon: ImageVector, iconBg: Color, title: String, subtitle: String? = null,
    checked: Boolean? = null, enabled: Boolean = true, subtitleColor: Color? = null, modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    val stateText = when (checked) { true -> stringResource(R.string.saveo_on); false -> stringResource(R.string.saveo_off); null -> null }
    val haptics = rememberHaptics()
    Row(
        modifier.fillMaxWidth().heightIn(min = 72.dp)
            .clickable(enabled = enabled, role = if (checked != null) Role.Switch else Role.Button) { if (checked != null) haptics.tick(); onClick() }
            .semantics(mergeDescendants = true) { if (stateText != null) stateDescription = stateText }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColorIcon(icon, iconBg)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f))
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = subtitleColor ?: MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        when {
            trailing != null -> trailing()
            checked != null -> AppSwitch(checked, enabled)
            else -> Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ListDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 72.dp, end = 16.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/**
 * Connected button group (G2.3; segmented buttons are deprecated in M3 Expressive). Selecting changes colour and
 * shape only, no checkmark, so every label keeps equal space on both sides. [fill] = equal widths across the row.
 */
@Composable
fun ConnectedGroup(
    options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier,
    icons: List<ImageVector>? = null, tagPrefix: String = "opt", fill: Boolean = false,
) {
    val haptics = rememberHaptics()
    Row(
        modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, label ->
            val shapes = when {
                options.size == 1 -> SoloToggleShapes
                i == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                i == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = i == selected,
                onCheckedChange = { if (i != selected) { haptics.tick(); onSelect(i) } },
                shapes = shapes,
                contentPadding = PaddingValues(horizontal = 16.dp),
                modifier = (if (fill) Modifier.weight(1f) else Modifier).heightIn(min = 48.dp)
                    .semantics { role = Role.RadioButton }.testTag("${tagPrefix}_$i"),
            ) {
                icons?.getOrNull(i)?.let { Icon(it, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A standalone toggle next to a group (e.g. "In gallery"). */
/** Standalone toggle: pill at rest, squarer while pressed / checked (Expressive shape change). */
private val SoloToggleShapes = androidx.compose.material3.ToggleButtonShapes(
    shape = CircleShape, pressedShape = RoundedCornerShape(12.dp), checkedShape = RoundedCornerShape(16.dp),
)

@Composable
fun SoloToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    ToggleButton(
        checked = checked, onCheckedChange = { haptics.tick(); onChange(it) }, shapes = SoloToggleShapes,
        contentPadding = PaddingValues(horizontal = 16.dp), modifier = modifier.heightIn(min = 48.dp),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Every snackbar can be swiped away sideways (house rule); a swipe dismisses it without running its action. */
@Composable
fun SwipeableSnackbar(data: SnackbarData) {
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.currentValue) { if (state.currentValue != SwipeToDismissBoxValue.Settled) data.dismiss() }
    SwipeToDismissBox(state, backgroundContent = {}, modifier = Modifier.testTag("snackbar_swipe")) {
        Snackbar(data, shape = MaterialTheme.shapes.large, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

/**
 * Pull down to refresh (G3.1/G3.7): the contained Expressive loading indicator grows as you pull, a haptic tick
 * at the release point, stays at least a moment so it never flickers, and stays silent when nothing new comes in.
 */
@Composable
fun RefreshBox(onRefresh: suspend () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val state = rememberPullToRefreshState()
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    LaunchedEffect(state) {
        var armed = false
        snapshotFlow { state.distanceFraction >= 1f }.collect { past ->
            if (past && !armed && !refreshing) haptics.threshold()
            armed = past
        }
    }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            refreshing = true
            scope.launch {
                val started = System.currentTimeMillis()
                runCatching { onRefresh() }
                val left = AppMotion.REFRESH_MIN_MS - (System.currentTimeMillis() - started)
                if (left > 0) kotlinx.coroutines.delay(left)
                refreshing = false
            }
        },
        state = state, modifier = modifier.testTag("refresh"),
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(state = state, isRefreshing = refreshing, modifier = Modifier.align(Alignment.TopCenter))
        },
        content = content,
    )
}

/** Converts dp to px for image request sizes. */
@Composable
fun dpToPx(dp: Dp): Int = with(LocalDensity.current) { dp.roundToPx() }

/** Applies a layer alpha without recomposition. */
fun Modifier.fade(alpha: () -> Float): Modifier = graphicsLayer { this.alpha = alpha() }

/** Cheap 3-pass box blur on a tiny bitmap (used for the viewer background). */
class BlurTransformation(private val radius: Int = 3) : coil.transform.Transformation {
    override val cacheKey: String = "box-blur-$radius"
    override suspend fun transform(input: android.graphics.Bitmap, size: coil.size.Size): android.graphics.Bitmap {
        val w = input.width; val h = input.height
        val src = input.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        repeat(3) {
            boxPass(px, tmp, w, h, radius, horizontal = true)
            boxPass(tmp, px, w, h, radius, horizontal = false)
        }
        src.setPixels(px, 0, w, 0, 0, w, h)
        return src
    }

    private fun boxPass(inp: IntArray, out: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        for (l in 0 until lines) {
            for (i in 0 until len) {
                var a = 0; var rr = 0; var g = 0; var b = 0; var n = 0
                for (k in -r..r) {
                    val j = (i + k).coerceIn(0, len - 1)
                    val p = if (horizontal) inp[l * w + j] else inp[j * w + l]
                    a += p ushr 24; rr += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF; n++
                }
                val v = ((a / n) shl 24) or ((rr / n) shl 16) or ((g / n) shl 8) or (b / n)
                if (horizontal) out[l * w + i] = v else out[i * w + l] = v
            }
        }
    }
}
