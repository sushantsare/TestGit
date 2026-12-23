@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sushant.saveone

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.sushant.saveone.data.Repository
import com.sushant.saveone.data.Source
import com.sushant.saveone.ui.components.GlossyButton
import com.sushant.saveone.ui.theme.Dimens
import com.sushant.saveone.ui.theme.LocalSpacing
import com.sushant.saveone.ui.theme.SaveOneTheme
import kotlinx.coroutines.launch
import org.json.JSONArray

/**
 * Receives the one-tap move from the old Saveo app (Saveo 2.1+, Settings › Move everything to SaveOne).
 * Only Saveo may start it: it is launched for a result, so the caller's package is known and checked.
 * Every save is copied into SaveOne's private vault (duplicates skipped) while this screen shows progress.
 */
class ImportSaveoActivity : ComponentActivity() {
    private val app get() = application as SaveOneApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val caller = callingActivity?.packageName
        if (caller != SAVEO_PKG || intent?.action != ACTION) { setResult(RESULT_CANCELED); finish(); return }
        enableEdgeToEdge()
        val sources = parse(intent)
        if (savedInstanceState == null) app.appScope.launch {
            // app scope: a rotation mid-copy doesn't restart or cancel it (the read grant lives as long as this task)
            app.prefs.awaitReady()
            app.repository.importItems(sources)
            app.prefs.importDone = true
        }
        lifecycleScope.launch {
            app.repository.import.collect { p -> if (p.finished) setResult(RESULT_OK, Intent().putExtra("count", p.added)) }
        }
        setContent {
            val s by app.prefs.settings.collectAsStateWithLifecycle()
            SaveOneTheme(s.theme, s.dynamicColor, s.pureBlack) {
                Content(
                    onOpen = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            .putExtra(MainActivity.EXTRA_OPEN_SAVED, true))
                        finish()
                    },
                    onBack = { finish() },
                )
            }
        }
    }

    private fun parse(i: Intent): List<Repository.ImportSource> {
        val clip = i.clipData ?: return emptyList()
        val meta = runCatching { JSONArray(i.getStringExtra(EXTRA_ITEMS) ?: "[]") }.getOrDefault(JSONArray())
        return (0 until clip.itemCount).mapNotNull { k ->
            val uri: Uri = clip.getItemAt(k).uri ?: return@mapNotNull null
            if (uri.authority != "$SAVEO_PKG.transfer") return@mapNotNull null
            val m = meta.optJSONObject(k)
            Repository.ImportSource(
                uri = uri,
                name = m?.optString("name").orEmpty().ifBlank { "Saveo-$k" },
                mime = m?.optString("mime")?.takeIf { it.isNotBlank() },
                savedAt = m?.optLong("savedAt") ?: 0L,
                statusTime = m?.optLong("statusTime") ?: 0L,
                source = runCatching { Source.valueOf(m?.optString("source") ?: "") }.getOrDefault(Source.WHATSAPP),
                durationMs = m?.optLong("durationMs", -1L) ?: -1L,
            )
        }
    }

    @androidx.compose.runtime.Composable
    private fun Content(onOpen: () -> Unit, onBack: () -> Unit) {
        val p by app.repository.import.collectAsStateWithLifecycle()
        // stay open until every file is copied: Saveo's read access ends when this screen closes
        androidx.activity.compose.BackHandler(enabled = !p.finished) {}
        val cs = MaterialTheme.colorScheme
        val sp = LocalSpacing.current
        Surface(Modifier.fillMaxSize(), color = cs.surface) {
            Box(Modifier.fillMaxSize().padding(sp.xl), contentAlignment = Alignment.Center) {
                Column(Modifier.widthIn(max = Dimens.maxSheet).testTag("saveo_import"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(Dimens.bigShape * 0.7f).clip((if (p.finished) MaterialShapes.SoftBurst else MaterialShapes.Cookie9Sided).toShape())
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (p.finished) Icons.Rounded.Check else Icons.Rounded.DriveFileMove, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(Dimens.lockIcon))
                    }
                    Spacer(Modifier.height(sp.xl))
                    Text(
                        if (p.finished) pluralStringResource(R.plurals.import_added, p.added, p.added) else stringResource(R.string.move_receiving),
                        style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(sp.s))
                    Text(
                        if (p.finished) stringResource(R.string.move_received_body) else stringResource(R.string.import_running, p.done, p.total),
                        style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(sp.xl))
                    if (!p.finished) {
                        LinearWavyProgressIndicator(
                            progress = { if (p.total == 0) 0f else p.done / p.total.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(Dimens.progressHeight).testTag("saveo_import_progress"),
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(sp.m), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = onBack) { Text(stringResource(R.string.move_back)) }
                            GlossyButton(stringResource(R.string.move_open), onOpen, modifier = Modifier.testTag("saveo_import_open"))
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val SAVEO_PKG = "com.sushant.saveo"
        const val ACTION = "com.sushant.saveone.action.IMPORT_SAVEO"
        const val EXTRA_ITEMS = "com.sushant.saveone.extra.ITEMS"
    }
}
