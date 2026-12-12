package com.sushant.vocabone.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sushant.vocabone.ui.theme.LocalSpacing

enum class EmptyType { FIRST_TIME, CLEARED, NO_RESULTS }

/** FIRST_TIME on Words uses the book_5 icon inside a MaterialShapes.Cookie9Sided badge (primaryContainer, 120dp). */
@Composable
fun EmptyState(
    type: EmptyType, title: String, body: String,
    illustration: (@Composable () -> Unit)? = null,
    actionLabel: String? = null, actionIcon: ImageVector? = null, onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val sp = LocalSpacing.current
    Column(modifier.fillMaxSize().padding(horizontal = sp.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.fillMaxHeight(0.18f))
        if (illustration != null && type != EmptyType.NO_RESULTS) { illustration(); Spacer(Modifier.height(sp.xl)) }
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.s))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 280.dp))
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(sp.xl))
            if (type == EmptyType.FIRST_TIME) Button(onClick = onAction) {
                if (actionIcon != null) { Icon(actionIcon, null); Spacer(Modifier.width(sp.s)) }
                Text(actionLabel)
            } else TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
