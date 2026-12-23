@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.vidone.ui.screens

import androidx.core.net.toUri

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.sushant.vidone.BuildConfig
import com.sushant.vidone.R
import com.sushant.vidone.ui.InnerScaffold
import com.sushant.vidone.ui.LocalNav
import com.sushant.vidone.ui.LocalSnack
import com.sushant.vidone.ui.components.AppCard
import com.sushant.vidone.ui.components.NavRow
import com.sushant.vidone.ui.components.segColors
import com.sushant.vidone.ui.go
import com.sushant.vidone.ui.theme.Dimens
import com.sushant.vidone.ui.theme.LocalSpacing
import com.sushant.vidone.ui.theme.Sym

private const val DIAG_TAPS = 5

/**
 * House About page: icon, name, version, developer name + email only (no phone, no WhatsApp), licences.
 * No privacy/offline tagline. Tapping the version 5 times opens the hidden Diagnostics screen; nothing hints at it.
 */
@Composable
fun AboutScreen() {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    var taps by remember { mutableIntStateOf(0) }
    var licences by remember { mutableStateOf(false) }
    val noMailApp = stringResource(R.string.no_mail_app)
    val email = stringResource(R.string.developer_email)
    InnerScaffold(stringResource(R.string.about_title)) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(sp.xl))
            Image(painterResource(R.drawable.about_icon), null, Modifier.size(Dimens.appIcon))
            Spacer(Modifier.height(sp.l))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable {
                    taps++
                    if (taps >= DIAG_TAPS) { taps = 0; nav.go("diagnostics") }
                }.padding(sp.m).testTag("about_version"),
            )
            Spacer(Modifier.height(sp.l))
            // name + email only (house rule); the name row is information, not a button
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                SegmentedListItem(shapes = ListItemDefaults.segmentedShapes(0, 3), colors = segColors(), modifier = Modifier.testTag("about_dev"),
                    leadingContent = { Icon(Sym.Person, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    supportingContent = { Text(stringResource(R.string.developer_name)) }) { Text(stringResource(R.string.developed_by)) }
                SegmentedListItem(onClick = {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_SENDTO, ("mailto:$email").toUri()))
                    } catch (e: ActivityNotFoundException) {
                        snack.show(noMailApp)
                    }
                }, shapes = ListItemDefaults.segmentedShapes(1, 3), colors = segColors(), modifier = Modifier.testTag("about_email"),
                    leadingContent = { Icon(Sym.Email, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }) { Text(email) }
                SegmentedListItem(onClick = { licences = true }, shapes = ListItemDefaults.segmentedShapes(2, 3), colors = segColors(), modifier = Modifier.testTag("about_licences"),
                    leadingContent = { Icon(Sym.Description, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    trailingContent = { Icon(Sym.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }) { Text(stringResource(R.string.licences)) }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
    if (licences) {
        AlertDialog(
            onDismissRequest = { licences = false },
            title = { Text(stringResource(R.string.licences)) },
            text = { Text(stringResource(R.string.licences_body)) },
            confirmButton = { TextButton(onClick = { licences = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}
