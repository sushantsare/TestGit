package com.sushant.vocabone.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import com.sushant.vocabone.ui.theme.Dimens
import com.sushant.vocabone.ui.theme.LocalSpacing

enum class EmptyType { FIRST_TIME, CLEARED, NO_RESULTS }

/** The three empty states (android-ui-designer §15.2). Every screen uses this, never its own. */
@Composable
fun EmptyState(
    type: EmptyType,
    title: String,
    body: String,
    icon: ImageVector? = null,
    illustration: (@Composable () -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val sp = LocalSpacing.current
    Column(
        modifier.fillMaxSize().padding(horizontal = sp.xl).testTag("empty_${type.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        Spacer(Modifier.fillMaxHeight(0.18f))
        if (illustration != null && type != EmptyType.NO_RESULTS) { illustration()
            Spacer(Modifier.height(sp.xl)) }
        if (icon != null && type != EmptyType.NO_RESULTS) {
            Icon(
                icon, contentDescription = null,
                modifier = Modifier.size(if (type == EmptyType.FIRST_TIME) Dimens.heroIcon else Dimens.illustrationCleared),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(sp.xl))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Spacer(Modifier.height(sp.s))
        Text(
            body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = Dimens.bodyMaxWidth),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(sp.xl))
            if (type == EmptyType.FIRST_TIME) {
                Button(onClick = onAction, modifier = Modifier.testTag("empty_action")) { Text(actionLabel) }
            } else {
                TextButton(onClick = onAction, modifier = Modifier.testTag("empty_action")) { Text(actionLabel) }
            }
        }
    }
}
