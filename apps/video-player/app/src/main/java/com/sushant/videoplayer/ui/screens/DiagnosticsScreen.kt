package com.sushant.videoplayer.ui.screens

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.sushant.videoplayer.BuildConfig
import com.sushant.videoplayer.R
import com.sushant.videoplayer.data.BugReport
import com.sushant.videoplayer.data.Diagnostics
import com.sushant.videoplayer.playback.VpRenderersFactory
import com.sushant.videoplayer.ui.LocalNav
import com.sushant.videoplayer.ui.LocalSnack
import com.sushant.videoplayer.ui.MainVm
import com.sushant.videoplayer.ui.components.AppCard
import com.sushant.videoplayer.ui.components.ScreenScaffold
import com.sushant.videoplayer.ui.components.SectionHeader
import com.sushant.videoplayer.ui.theme.LocalSpacing
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREVIEW_CHARS = 1_500

/** Hidden screen (5 taps on the About version). "Export bug report" makes one small .txt Sushant can send to Claude. */
@Composable
@UnstableApi
fun DiagnosticsScreen(vm: MainVm) {
    val nav = LocalNav.current
    val snack = LocalSnack.current
    val ctx = LocalContext.current
    val sp = LocalSpacing.current
    val scope = rememberCoroutineScope()
    val s by vm.settings.collectAsStateWithLifecycle()
    val conf = LocalConfiguration.current
    val fontScale = LocalDensity.current.fontScale
    var refresh by remember { mutableIntStateOf(0) }
    val crashLog = remember(refresh) { Diagnostics.crashLog(ctx) }
    val counters = remember(refresh) { Diagnostics.counters(ctx) }
    val cleared = stringResource(R.string.diag_cleared)
    val shareTitle = stringResource(R.string.diag_share_title)
    val appName = stringResource(R.string.app_name)
    ScreenScaffold(stringResource(R.string.diag_title), onBack = { nav.popBackStack() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = sp.screen)) {
            SectionHeader(stringResource(R.string.diag_device))
            AppCard(Modifier.fillMaxWidth()) {
                Text(
                    "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                        "${Build.MANUFACTURER} ${Build.MODEL} · ${conf.screenWidthDp}×${conf.screenHeightDp} dp · font ×$fontScale\n" +
                        stringResource(if (VpRenderersFactory.ffmpegAvailable()) R.string.ffmpeg_on else R.string.ffmpeg_off),
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(sp.l),
                )
            }
            SectionHeader(stringResource(R.string.diag_counters))
            AppCard(Modifier.fillMaxWidth()) {
                val lines = if (counters.isEmpty()) stringResource(R.string.diag_none) else counters.toSortedMap().entries.joinToString("\n") { "${it.key} = ${it.value}" }
                Text(lines, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(sp.l))
            }
            SectionHeader(stringResource(R.string.diag_crashes, Diagnostics.crashCount(ctx)))
            AppCard(Modifier.fillMaxWidth()) {
                Text(
                    crashLog.takeLast(PREVIEW_CHARS).ifBlank { stringResource(R.string.diag_no_crash) },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.padding(sp.l).testTag("diag_crash_log"),
                )
            }
            Spacer(Modifier.height(sp.l))
            Row {
                Button(onClick = {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            val text = BugReport.build(
                                BugReport.Facts(
                                    app = appName, versionName = BuildConfig.VERSION_NAME, versionCode = BuildConfig.VERSION_CODE,
                                    android = Build.VERSION.RELEASE, api = Build.VERSION.SDK_INT, device = "${Build.MANUFACTURER} ${Build.MODEL}",
                                    fontScale = fontScale, widthDp = conf.screenWidthDp, heightDp = conf.screenHeightDp,
                                    theme = s.theme.name, pureBlack = s.pureBlack, counters = Diagnostics.counters(ctx),
                                    crashLog = Diagnostics.crashLog(ctx), recentLog = Diagnostics.recentLog(), time = Diagnostics.stamp(),
                                ),
                            )
                            File(ctx.cacheDir, "share").apply { mkdirs() }.resolve("bug-report.txt").apply { writeText(text) }
                        }
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(Intent.createChooser(send, shareTitle))
                    }
                }, modifier = Modifier.testTag("diag_export")) {
                    Icon(Icons.Outlined.BugReport, null)
                    Spacer(Modifier.width(sp.s))
                    Text(stringResource(R.string.diag_export))
                }
                Spacer(Modifier.width(sp.s))
                OutlinedButton(onClick = { Diagnostics.clear(ctx); refresh++; snack.show(cleared) }, modifier = Modifier.testTag("diag_clear")) {
                    Text(stringResource(R.string.diag_clear))
                }
            }
            Spacer(Modifier.height(sp.xl))
        }
    }
}
