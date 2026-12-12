package com.sushant.vocabone.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.sushant.vocabone.BuildConfig
import com.sushant.vocabone.R
import com.sushant.vocabone.ui.LocalNav
import com.sushant.vocabone.ui.LocalSnack
import com.sushant.vocabone.ui.components.AppCard
import com.sushant.vocabone.ui.components.NavRow
import com.sushant.vocabone.ui.components.ScreenScaffold
import com.sushant.vocabone.ui.go
import com.sushant.vocabone.ui.theme.Dimens
import com.sushant.vocabone.ui.theme.LocalSpacing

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
    ScreenScaffold(stringResource(R.string.about_title), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(sp.xl))
            Box(Modifier.size(Dimens.appIcon).clip(MaterialTheme.shapes.extraLarge).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.primary))), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(Dimens.appIcon * 1.5f))
            }
            Spacer(Modifier.height(sp.l))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.heightIn(min = Dimens.touchTarget).clickable {
                    taps++
                    if (taps >= DIAG_TAPS) { taps = 0
                        nav.go("diagnostics") }
                }.padding(sp.m).testTag("about_version"),
            )
            Text(
                stringResource(R.string.about_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = sp.l),
            )
            Spacer(Modifier.height(sp.l))
            AppCard(Modifier.fillMaxWidth()) {
                NavRow(Icons.Outlined.Person, stringResource(R.string.developed_by), stringResource(R.string.developer_name), tag = "about_dev") { }
                NavRow(Icons.Outlined.Email, email, tag = "about_email") {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
                    } catch (e: ActivityNotFoundException) {
                        snack.show(noMailApp)
                    }
                }
                NavRow(Icons.Outlined.Description, stringResource(R.string.licences), tag = "about_licences") { licences = true }
            }
            Spacer(Modifier.height(sp.m))
            AppCard(Modifier.fillMaxWidth()) {
                NavRow(Icons.Outlined.CloudDownload, stringResource(R.string.sources), stringResource(R.string.sources_sub), tag = "about_sources") { }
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
