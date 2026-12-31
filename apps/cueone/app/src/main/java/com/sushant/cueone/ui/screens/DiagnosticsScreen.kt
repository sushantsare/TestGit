@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.sushant.cueone.ui.screens

import android.content.ClipData
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sushant.cueone.BuildConfig
import com.sushant.cueone.R
import com.sushant.cueone.data.BugReport
import com.sushant.cueone.data.Diagnostics
import com.sushant.cueone.ui.AppVm
import com.sushant.cueone.ui.LocalNav
import com.sushant.cueone.ui.LocalSnack
import com.sushant.cueone.ui.components.GroupItem
import com.sushant.cueone.ui.components.ScreenScaffold
import com.sushant.cueone.ui.components.SectionLabel
import com.sushant.cueone.ui.theme.LocalSpacing
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREVIEW_CHARS = 1_500

/** Hidden screen (5 taps on the About version). "Export bug report" makes one small .txt Sushant can send to Claude. */
@Composable
fun DiagnosticsScreen(vm: AppVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsStateWithLifecycle()
    val size = LocalWindowInfo.current.containerDpSize
    val fontScale = LocalDensity.current.fontScale
    var refresh by remember { mutableIntStateOf(0) }
    val crashLog = remember(refresh) { Diagnostics.crashLog(ctx) }
    val counters = remember(refresh) { Diagnostics.counters(ctx) }
    val cleared = stringResource(R.string.diag_cleared)
    val shareTitle = stringResource(R.string.diag_share_title)
    val appName = stringResource(R.string.app_name)
    ScreenScaffold(stringResource(R.string.diag_title), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            SectionLabel(stringResource(R.string.diag_device))
            GroupItem(0, 1) {
                Text(
                    "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                        "${Build.MANUFACTURER} ${Build.MODEL} · ${size.width.value.toInt()}×${size.height.value.toInt()} dp · font ×$fontScale",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(sp.l),
                )
            }
            SectionLabel(stringResource(R.string.diag_counters))
            GroupItem(0, 1) {
                val lines = if (counters.isEmpty()) stringResource(R.string.diag_none) else counters.toSortedMap().entries.joinToString("\n") { "${it.key} = ${it.value}" }
                Text(lines, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(sp.l))
            }
            SectionLabel(stringResource(R.string.diag_crashes, Diagnostics.crashCount(ctx)))
            GroupItem(0, 1) {
                Text(
                    crashLog.takeLast(PREVIEW_CHARS).ifBlank { stringResource(R.string.diag_no_crash) },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.padding(sp.l).testTag("diag_crash_log"),
                )
            }
            Spacer(Modifier.height(sp.l))
            FlowRow {
                Button(onClick = {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            val text = BugReport.build(
                                BugReport.Facts(
                                    app = appName, versionName = BuildConfig.VERSION_NAME, versionCode = BuildConfig.VERSION_CODE,
                                    android = Build.VERSION.RELEASE, api = Build.VERSION.SDK_INT, device = "${Build.MANUFACTURER} ${Build.MODEL}",
                                    fontScale = fontScale, widthDp = size.width.value.toInt(), heightDp = size.height.value.toInt(),
                                    theme = s.theme.name, pureBlack = s.pureBlack, counters = Diagnostics.counters(ctx),
                                    crashLog = Diagnostics.crashLog(ctx), recentLog = Diagnostics.recentLog(), time = Diagnostics.stamp(),
                                ),
                            )
                            File(ctx.cacheDir, "share").apply { mkdirs() }.resolve("bug-report.txt").apply { writeText(text) }
                        }
                        val uri = shareUri(ctx, file)
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        send.clipData = ClipData.newRawUri(file.name, uri)
                        ctx.startActivity(Intent.createChooser(send, shareTitle))
                    }
                }, modifier = Modifier.testTag("diag_export")) {
                    Icon(painterResource(R.drawable.ic_bug_report), null)
                    Spacer(Modifier.width(sp.s))
                    Text(stringResource(R.string.diag_export))
                }
                Spacer(Modifier.width(sp.s))
                OutlinedButton(onClick = {
                    Diagnostics.clear(ctx)
                    refresh++
                    snack.show(cleared)
                }, modifier = Modifier.testTag("diag_clear")) {
                    Text(stringResource(R.string.diag_clear))
                }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}
