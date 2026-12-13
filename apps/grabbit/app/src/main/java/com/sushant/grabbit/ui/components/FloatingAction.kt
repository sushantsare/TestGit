package com.sushant.grabbit.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

/**
 * The Download button floats at the bottom of the Grab screen (above the navigation bar), so it stays
 * on screen however long a card is (playlists, big photo posts). Cards hand their button to
 * [FloatingAction]; the screen draws it. Where no screen provides a holder (the share sheet), the button
 * stays in place inside the card.
 */
class BottomActionHolder {
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
}

val LocalBottomAction = compositionLocalOf<BottomActionHolder?> { null }

@Composable
fun FloatingAction(content: @Composable () -> Unit) {
    val holder = LocalBottomAction.current
    if (holder == null) { content(); return }
    val latest by rememberUpdatedState(content)
    DisposableEffect(holder) {
        val mine: @Composable () -> Unit = { latest() }
        holder.content = mine
        // Only clear it if another card hasn't already put its own button there
        onDispose { if (holder.content === mine) holder.content = null }
    }
}
