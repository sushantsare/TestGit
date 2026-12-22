package com.sushant.gymone.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.sushant.gymone.BuildConfig
import com.sushant.gymone.R
import com.sushant.gymone.ui.LocalNav
import com.sushant.gymone.ui.LocalSnack
import com.sushant.gymone.ui.components.GroupColumn
import com.sushant.gymone.ui.components.GroupRow
import com.sushant.gymone.ui.components.ScreenScaffold
import com.sushant.gymone.ui.components.rememberFlower
import com.sushant.gymone.ui.go
import com.sushant.gymone.ui.theme.Dimens
import com.sushant.gymone.ui.theme.LocalAppColors
import com.sushant.gymone.ui.theme.LocalSpacing


private const val DIAG_TAPS = 5

/** Icon, version, developer name + email only, credits. Five taps on the version open the hidden Diagnostics. */
@Composable
fun AboutScreen() {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val c = LocalAppColors.current
    var taps by remember { mutableIntStateOf(0) }
    var licences by rememberSaveable { mutableStateOf(false) }
    val email = stringResource(R.string.developer_email)
    val flower = rememberFlower(8)
    ScreenScaffold("About", { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(sp.xl))
            Box(Modifier.size(Dimens.aboutIcon).clip(flower).background(c.hero), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_barbell), null, Modifier.size(Dimens.aboutIcon * 0.62f), tint = c.ice) }
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = sp.m))
            Text(
                "Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clip(CircleShape).clickable(remember { MutableInteractionSource() }, null) { taps++; if (taps >= DIAG_TAPS) { taps = 0; nav.go("diagnostics") } }.padding(sp.m).testTag("about_version"),
            )
            Spacer(Modifier.height(sp.m))
            GroupColumn {
                GroupRow(0, 4, "Developer", stringResource(R.string.developer_name))
                GroupRow(1, 4, "Email", email, Modifier.testTag("about_email"), onClick = {
                    try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:$email"))) } catch (e: android.content.ActivityNotFoundException) { snack.show("No email app found") }
                })
                GroupRow(2, 4, "3D body model", "MakeHuman, public domain")
                GroupRow(3, 4, "Open source licences", modifier = Modifier.testTag("about_licences"), onClick = { licences = true })
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
    if (licences) {
        AlertDialog(
            onDismissRequest = { licences = false }, title = { Text("Open source licences") },
            text = { Text(stringResource(R.string.licences_body), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ licences = false }) { Text("Close") } },
        )
    }
}
