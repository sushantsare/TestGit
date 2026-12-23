package com.sushant.omr.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.sushant.omr.BuildConfig
import com.sushant.omr.R
import com.sushant.omr.ui.LocalNav
import com.sushant.omr.ui.LocalSnack
import com.sushant.omr.ui.components.GroupRow
import com.sushant.omr.ui.components.QuietButton
import com.sushant.omr.ui.components.ScreenScaffold
import com.sushant.omr.ui.go
import com.sushant.omr.ui.theme.Dimens
import com.sushant.omr.ui.theme.LocalSpacing

private const val DIAG_TAPS = 5

/** The adaptive icon's layers are 108 units wide; a launcher shows the middle 72 of them. */
private const val ICON_LAYER = 1.5f

/** Icon, version, developer name and email, licences. Five taps on the version open the hidden Diagnostics. */
@Composable
fun AboutScreen() {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    var taps by remember { mutableIntStateOf(0) }
    var licences by rememberSaveable { mutableStateOf(false) }
    val noMailApp = stringResource(R.string.no_mail_app)
    val email = stringResource(R.string.developer_email)
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    ScreenScaffold(stringResource(R.string.about_title), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(sp.xxl))
            AppIcon()
            Spacer(Modifier.height(sp.l))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyLarge, color = soft,
                modifier = Modifier.clickable(remember { MutableInteractionSource() }, indication = null) {
                    taps++
                    if (taps >= DIAG_TAPS) {
                        taps = 0
                        nav.go("diagnostics")
                    }
                }.padding(horizontal = sp.xl, vertical = sp.m).testTag("about_version"),
            )
            Spacer(Modifier.height(sp.xl))
            GroupRow(0, 2, stringResource(R.string.developer_name), subtitle = email, tag = "about_email", onClick = {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_SENDTO, "mailto:$email".toUri()))
                } catch (_: ActivityNotFoundException) {
                    snack.show(noMailApp)
                }
            }) { Icon(painterResource(R.drawable.ic_mail), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = sp.l)) }
            GroupRow(1, 2, stringResource(R.string.licences), tag = "about_licences", onClick = { licences = true })
            Spacer(Modifier.height(sp.xl))
        }
    }
    if (licences) {
        AlertDialog(
            onDismissRequest = { licences = false },
            title = { Text(stringResource(R.string.licences)) },
            text = { Text(stringResource(R.string.licences_body)) },
            confirmButton = { QuietButton(stringResource(R.string.close), "licences_close") { licences = false } },
        )
    }
}

@Composable
fun AppIcon(modifier: Modifier = Modifier) {
    Box(modifier.size(Dimens.appIcon).clip(MaterialTheme.shapes.extraLarge).background(colorResource(R.color.launcher_bg)), contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(Dimens.appIcon * ICON_LAYER))
    }
}
