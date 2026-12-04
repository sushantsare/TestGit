@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.sushant.vidone.ui

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.sushant.vidone.ui.theme.FolderMotion
import com.sushant.vidone.ui.theme.rememberReducedMotion

/** The NavHost's shared-element scope and the current screen's animation scope (null outside the NavHost). */
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalScreenScope = compositionLocalOf<AnimatedContentScope?> { null }

/**
 * Poweramp-style folder move: the folder's name in a Library / Courses row and the folder screen's title share one
 * key, so opening a folder grows the name into the title and Back (button, arrow or a held swipe, which scrubs it)
 * shrinks it back into its row. Everything else on both screens keeps the app's normal fade.
 * Off when the phone's animations are off.
 */
@Composable
fun Modifier.folderTitle(path: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val screen = LocalScreenScope.current ?: return this
    if (rememberReducedMotion()) return this
    return with(shared) {
        this@folderTitle.sharedBounds(
            rememberSharedContentState("folder-title:$path"), screen,
            boundsTransform = { _, _ -> FolderMotion.bounds() },
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
        )
    }
}
