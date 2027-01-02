@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.sushant.pageone.ui.reader

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.sushant.pageone.data.OcrRun
import com.sushant.pageone.ui.theme.Ic

/** "This PDF is a scan" — shown only when you search or select in a scan nobody has read yet. */
@Composable
fun ScanCard(onRead: () -> Unit, onNotNow: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth().testTag("scan_card"), shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 6.dp) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Ic.DocumentScanner, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("This PDF is a scan", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Read its text so you can search, select and listen. Takes about a minute.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onNotNow, modifier = Modifier.testTag("scan_not_now"), shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Text("Not now") }
                Spacer(Modifier.width(8.dp))
                Button(onRead, modifier = Modifier.testTag("scan_read"), shapes = androidx.compose.material3.ButtonDefaults.shapes()) { Text("Read text") }
            }
        }
    }
}

/** "Reading text · page 12 of 57" with a wavy bar and ×. */
@Composable
fun ReadingPill(run: OcrRun, onStop: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("ocr_pill"), shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 4.dp) {
        Row(Modifier.padding(start = 20.dp, end = 6.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (run.done >= run.total) "Text ready · search and select now work" else "Reading text · page ${run.page + 1} · ${run.done + 1} of ${run.total}",
                    style = MaterialTheme.typography.labelLarge, maxLines = 1)
                Spacer(Modifier.height(8.dp))
                LinearWavyProgressIndicator(progress = { if (run.total == 0) 0f else run.done.toFloat() / run.total }, modifier = Modifier.fillMaxWidth())
            }
            IconButton(onStop, modifier = Modifier.testTag("ocr_stop"), shapes = androidx.compose.material3.IconButtonDefaults.shapes()) { Icon(Ic.Close, "Stop reading text") }
        }
    }
}
