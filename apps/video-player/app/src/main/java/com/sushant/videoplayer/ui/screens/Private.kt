package com.sushant.videoplayer.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.videoplayer.R
import com.sushant.videoplayer.data.*
import com.sushant.videoplayer.playback.PlayItem
import com.sushant.videoplayer.ui.*
import com.sushant.videoplayer.ui.components.*
import com.sushant.videoplayer.ui.theme.Dimens
import com.sushant.videoplayer.ui.theme.LocalVp
import com.sushant.videoplayer.ui.theme.Space
import kotlinx.coroutines.delay

/** Blocks screenshots and the Recents preview while a private screen is visible. */
@Composable
fun SecureWindow() {
    val activity = androidx.activity.compose.LocalActivity.current
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@UnstableApi
@Composable
fun PrivateGate(vm: MainVm, asTab: Boolean) {
    SecureWindow()
    val unlocked by vm.privateUnlocked.collectAsStateWithLifecycle()
    var hasPin by remember { mutableStateOf(vm.app.pin.hasPin) }
    val body: @Composable (PaddingValues) -> Unit = { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when {
                !hasPin -> SetPin(onDone = { pin -> vm.app.pin.setPin(pin); hasPin = true; vm.privateUnlocked.value = true; vm.say("PIN set. Your private videos are locked.") })
                !unlocked -> PinPad(vm) { vm.privateUnlocked.value = true }
                else -> PrivateList(vm)
            }
        }
    }
    if (asTab) {
        TabScaffold(vm, "privatetab", topBar = { TabTopBar(stringResource(R.string.private_folder)) }, content = body)
    } else {
        InnerScaffold(stringResource(R.string.private_folder), actions = {
            if (unlocked) IconButton(onClick = { vm.privateUnlocked.value = false }) { Icon(Icons.Outlined.Lock, stringResource(R.string.lock_now)) }
        }, content = body)
    }
}

@Composable
private fun PinDots(n: Int, total: Int, error: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.iconSmall), modifier = Modifier.semantics { contentDescription = "$n of $total digits entered" }) {
        repeat(total) { i ->
            val c = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            Box(Modifier.size(Space.l).clip(CircleShape).then(if (i < n) Modifier.background(c) else Modifier.border(Space.xxs, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)))
        }
    }
}

@Composable
private fun Keypad(onDigit: (Char) -> Unit, onBack: () -> Unit, onBio: (() -> Unit)?) {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "x", "0", "<")
    Column(verticalArrangement = Arrangement.spacedBy((Space.xs + Space.xxs))) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
                row.forEach { k ->
                    Box(Modifier.size(Dimens.playerBigPlay, Space.huge).clip(RoundedCornerShape(Space.xxl)).clickable(enabled = k != "x" || onBio != null) {
                        when (k) { "<" -> onBack(); "x" -> onBio?.invoke(); else -> onDigit(k[0]) }
                    }.testTag("key:$k"), contentAlignment = Alignment.Center) {
                        when (k) {
                            "<" -> Icon(Icons.AutoMirrored.Outlined.Backspace, stringResource(R.string.delete_digit), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            "x" -> if (onBio != null) Icon(Icons.Outlined.Fingerprint, stringResource(R.string.use_fingerprint), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size((Space.xl + Space.xs + Space.xxs)))
                            else -> Text(k, style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockHeader(title: String, sub: String) {
    val vp = LocalVp.current
    Box(Modifier.size(Dimens.ring).clip(RoundedCornerShape(Space.xl)).background(vp.info), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Lock, null, tint = vp.onInfo, modifier = Modifier.size(Dimens.chipHeight)) }
    Spacer(Modifier.height(Dimens.iconSmall))
    Text(title, style = MaterialTheme.typography.titleLarge)
    Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = Space.xxl))
    Spacer(Modifier.height(Dimens.iconMedium))
}

@Composable
private fun SetPin(onDone: (String) -> Unit) {
    var first by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var mismatch by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(top = Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        LockHeader(stringResource(if (confirming) R.string.confirm_pin else R.string.create_pin), stringResource(if (mismatch) R.string.pin_mismatch else R.string.create_pin_b))
        PinDots(pin.length, 4, mismatch)
        Spacer(Modifier.height(Dimens.iconMedium))
        Keypad({ d ->
            mismatch = false
            if (pin.length < 4) pin += d
            if (pin.length == 4) {
                if (!confirming) { first = pin; pin = ""; confirming = true } else if (pin == first) {
                    onDone(pin)
                } else { mismatch = true; pin = ""; first = ""; confirming = false }
            }
        }, { pin = pin.dropLast(1) }, null)
    }
}

@UnstableApi
@Composable
private fun PinPad(vm: MainVm, onUnlock: () -> Unit) {
    val ctx = LocalContext.current
    var pin by rememberSaveable { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var tries by rememberSaveable { mutableStateOf(0) }
    var forgot by remember { mutableStateOf(false) }
    val bioOk = remember { vm.app.pin.biometric && BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS }
    val title = stringResource(R.string.private_folder)
    val usePin = stringResource(R.string.use_pin)
    fun bio() {
        val act = ctx as? FragmentActivity ?: return
        val prompt = BiometricPrompt(act, ContextCompat.getMainExecutor(ctx), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onUnlock() }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(title).setNegativeButtonText(usePin)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build())
    }
    LaunchedEffect(Unit) { if (bioOk) bio() }
    LaunchedEffect(wrong) { if (wrong) { delay(700); wrong = false; pin = "" } }
    Column(Modifier.fillMaxSize().padding(top = Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        LockHeader(title, stringResource(if (tries >= 3) {
            R.string.pin_wrong_many
        } else if (bioOk) {
            R.string.enter_pin_or_bio
        } else {
            R.string.enter_pin
        }))
        PinDots(pin.length, 4, wrong)
        Spacer(Modifier.height(Dimens.iconMedium))
        Keypad({ d ->
            if (pin.length < 4 && !wrong) pin += d
            if (pin.length == 4) { if (vm.app.pin.check(pin)) { tries = 0; onUnlock() } else { tries++; wrong = true } }
        }, { pin = pin.dropLast(1) }, if (bioOk) { { bio() } } else null)
        TextButton(onClick = { forgot = true }, modifier = Modifier.padding(top = Space.m)) { Text(stringResource(R.string.forgot_pin)) }
    }
    if (forgot) {
        AlertDialog(onDismissRequest = { forgot = false }, title = { Text(stringResource(R.string.forgot_pin)) }, text = { Text(stringResource(R.string.forgot_pin_b)) },
            confirmButton = { TextButton(onClick = { forgot = false }) { Text(stringResource(R.string.ok)) } })
    }
}

@UnstableApi
@Composable
private fun PrivateList(vm: MainVm) {
    val ctx = LocalContext.current
    val items by vm.privateItems.collectAsStateWithLifecycle()
    var menuFor by remember { mutableStateOf<PrivateItemEntity?>(null) }
    var deleting by remember { mutableStateOf<PrivateItemEntity?>(null) }
    val vp = LocalVp.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris -> if (uris.isNotEmpty()) vm.hideUris(uris) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Dimens.illustrationCleared)) {
            item {
                Surface(color = vp.info, contentColor = vp.onInfo, shape = RoundedCornerShape(Space.m), modifier = Modifier.padding(Space.l, Space.xs).fillMaxWidth()) {
                    Row(Modifier.padding(Space.m), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.VisibilityOff, null); Spacer(Modifier.width((Space.s + Space.xxs)))
                        Text(stringResource(R.string.private_note), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (items.isEmpty()) {
                item { EmptyState(Icons.Outlined.Lock, stringResource(R.string.private_empty_t), stringResource(R.string.private_empty_b), Modifier.padding(top = Space.xl), tint = vp.info to vp.onInfo) }
            } else {
                item { SectionLabel(pluralStringResourceSafe(R.plurals.videos_count, items.size)) }
            }
            items(items, key = { it.privatePath }) { p ->
                val v = Video(VideoEntity(p.privatePath, android.net.Uri.fromFile(java.io.File(p.privatePath)).toString(), "", p.title, p.title, p.durationMs, p.size, 0, 0, p.addedAt, 0), null)
                VideoRow(v, onClick = {
                    val all = items.map { PlayItem(it.privatePath, android.net.Uri.fromFile(java.io.File(it.privatePath)).toString(), it.title) }
                    vm.playItems(ctx, all, items.indexOf(p))
                }, onMenu = { menuFor = p }, sub = if (p.originalPath.isNotEmpty()) stringResource(R.string.from_x, Fmt.folderName(java.io.File(p.originalPath).parent ?: "")) else Fmt.size(p.size))
            }
        }
        ExtendedFloatingActionButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
            containerColor = vp.saffron, contentColor = vp.onSaffron, modifier = Modifier.align(Alignment.BottomEnd).padding(Space.l).testTag("addPrivate")) {
            Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(Space.s)); Text(stringResource(R.string.add_videos))
        }
    }
    menuFor?.let { p ->
        AlertDialog(onDismissRequest = { menuFor = null }, title = { Text(p.title, maxLines = 2, overflow = TextOverflow.Ellipsis) }, text = {
            Column {
                SheetItem(Icons.Outlined.LockOpen, stringResource(R.string.move_back)) { vm.unhide(p); menuFor = null }
                SheetItem(Icons.Outlined.Delete, stringResource(R.string.delete_forever), danger = true) { deleting = p; menuFor = null }
            }
        }, confirmButton = { TextButton(onClick = { menuFor = null }) { Text(stringResource(R.string.close)) } })
    }
    deleting?.let { p -> ConfirmDialog(stringResource(R.string.delete_q), stringResource(R.string.delete_private_b), stringResource(R.string.delete), onDismiss = { deleting = null }) { vm.deletePrivate(p); deleting = null } }
}
