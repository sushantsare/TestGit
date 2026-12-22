package com.sushant.chatone.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.sushant.chatone.R
import com.sushant.chatone.data.UserEntity
import com.sushant.chatone.ui.AppVm
import com.sushant.chatone.ui.LocalNav
import com.sushant.chatone.ui.LocalSnack
import com.sushant.chatone.ui.components.Avatar
import com.sushant.chatone.ui.components.EmptyState
import com.sushant.chatone.ui.components.EmptyType
import com.sushant.chatone.ui.components.NavRow
import com.sushant.chatone.ui.components.ScreenScaffold
import com.sushant.chatone.ui.go
import com.sushant.chatone.ui.problemTexts
import com.sushant.chatone.ui.theme.Dimens
import com.sushant.chatone.ui.theme.LocalSpacing
import kotlinx.coroutines.delay

/** New chat: search by @username, scan a QR code, show my QR, or start a group. */
@Composable
fun FindScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val sp = LocalSpacing.current
    val context = LocalContext.current
    val texts = problemTexts()
    var q by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<UserEntity>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val badQr = stringResource(R.string.qr_not_chatone)

    LaunchedEffect(q) {
        val t = q.trim().removePrefix("@")
        if (t.length < 2) { results = null; searching = false; return@LaunchedEffect }
        searching = true
        delay(SEARCH_DELAY_MS)
        vm.act(onError = { searching = false; snack.show(texts(it)) }) {
            results = vm.repo.search(t); searching = false
        }
    }

    fun open(u: UserEntity) {
        if (opening) return
        opening = true
        vm.act(onError = { opening = false; snack.show(texts(it)) }) {
            val id = vm.repo.openDirect(u.id)
            opening = false
            nav.navigate("chat/$id") { popUpTo("find") { inclusive = true } }
        }
    }

    ScreenScaffold(title = stringResource(R.string.new_chat), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                q, { q = it.take(MAX_QUERY) },
                Modifier.fillMaxWidth().padding(horizontal = sp.l).focusRequester(focus).testTag("find_input"),
                placeholder = { Text(stringResource(R.string.find_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = { if (searching || opening) CircularProgressIndicator(Modifier.size(Dimens.progressSmall)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Search),
            )
            val list = results
            if (list == null) {
                Spacer(Modifier.padding(top = sp.s))
                NavRow(Icons.Outlined.QrCodeScanner, stringResource(R.string.scan_qr), stringResource(R.string.scan_qr_sub), "scan_qr") {
                    val opts = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
                    GmsBarcodeScanning.getClient(context, opts).startScan()
                        .addOnSuccessListener { code ->
                            val route = inviteRoute(code.rawValue.orEmpty())
                            if (route != null) nav.go(route) else snack.show(badQr)
                        }
                }
                NavRow(Icons.Outlined.QrCode2, stringResource(R.string.my_qr), stringResource(R.string.my_qr_sub), "find_myqr") { nav.go("myqr") }
                NavRow(Icons.Outlined.GroupAdd, stringResource(R.string.new_group), stringResource(R.string.new_group_sub), "find_new_group") { nav.go("newgroup") }
            } else if (list.isEmpty() && !searching) {
                EmptyState(EmptyType.NO_RESULTS, stringResource(R.string.find_none_title), stringResource(R.string.find_none_body))
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.id }) { u -> PersonRow(u) { open(u) } }
                }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
fun PersonRow(u: UserEntity, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    val sp = LocalSpacing.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = sp.l, vertical = sp.m).testTag("person_${u.username}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start,
    ) {
        Avatar(u.displayName, u.id, Dimens.avatarList)
        Spacer(Modifier.width(sp.l))
        Column(Modifier.weight(1f)) {
            Text(u.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("@${u.username}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        trailing()
    }
}

/** chatone://u/<username> → profile, chatone://g/<code> → join request; anything else is not ours. */
fun inviteRoute(raw: String): String? {
    val u = Regex("^chatone://u/([a-z0-9_.]{3,24})$").find(raw.trim())?.groupValues?.get(1)
    if (u != null) return "user/$u"
    val g = Regex("^chatone://g/([a-f0-9]{8,64})$").find(raw.trim())?.groupValues?.get(1)
    return g?.let { "join/$it" }
}

private const val SEARCH_DELAY_MS = 350L
private const val MAX_QUERY = 30
