package com.sushant.chatone

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.sushant.chatone.data.ChatListItem
import com.sushant.chatone.data.ThemeMode
import com.sushant.chatone.ui.components.SegmentRow
import com.sushant.chatone.ui.screens.ChatRow
import com.sushant.chatone.ui.screens.OfflineBanner
import com.sushant.chatone.ui.theme.AppTheme
import com.sushant.chatone.ui.theme.LocalSpacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Audit T16 (Roborazzi, JVM, no emulator): the chat list rows (unread, pinned, muted, long names), the offline
 * banner and the selected-state segment shots, in light / dark / pure black and at large fonts.
 * A plain Application is used so no network client starts in the JVM test.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi", application = Application::class)
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_766_400_000_000L
    private val rows = listOf(
        ChatListItem("1", "direct", "Aarav Singh", null, "a", now, "See you at the library at 5?", "a", 2, pinned = true, archived = false, muted = false, myState = "accepted"),
        ChatListItem("2", "group", "STET 2026 study group", null, null, now - 3_600_000, "Paper 2 answer key is out", "b", 0, pinned = false, archived = false, muted = false, myState = "accepted"),
        ChatListItem("3", "direct", "A very long display name that must ellipsize nicely", null, "c", now - 90_000_000, "Thanks! This preview is long enough to need cutting at the end of the line", "me", 120, pinned = false, archived = false, muted = true, myState = "accepted"),
    )

    private fun shot(name: String, mode: ThemeMode, black: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                AppTheme(mode, black) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private val list: @Composable () -> Unit = {
        Column {
            OfflineBanner()
            rows.forEach { ChatRow(it, "me", onClick = {}, onLongClick = {}) }
        }
    }

    @Test fun chatsLight() = shot("chats_light", ThemeMode.LIGHT, content = list)

    @Test fun chatsDark() = shot("chats_dark", ThemeMode.DARK, content = list)

    @Test fun chatsPureBlack() = shot("chats_black", ThemeMode.DARK, black = true, content = list)

    @Test fun chatsFont2x() = shot("chats_font200", ThemeMode.LIGHT, fontScale = 2f, content = list)

    // VIS8: the longest label selected and not selected, at 1.4x and 2.0x — equal side space in both states
    @Test fun segmentsSelectedFont14() = segments("segments_sel_f140", 1.4f, 0)

    @Test fun segmentsUnselectedFont14() = segments("segments_unsel_f140", 1.4f, 1)

    @Test fun segmentsSelectedFont20() = segments("segments_sel_f200", 2f, 0)

    @Test fun segmentsUnselectedFont20() = segments("segments_unsel_f200", 2f, 1)

    @Test fun authModeSelectedFont20() = shot("auth_mode_f200", ThemeMode.LIGHT, fontScale = 2f) {
        SegmentRow(listOf("Sign in", "Create account"), 1, "a", Modifier.padding(LocalSpacing.current.l)) {}
    }

    private fun segments(name: String, scale: Float, selected: Int) = shot(name, ThemeMode.LIGHT, fontScale = scale) {
        SegmentRow(listOf("System", "Light", "Dark"), selected, "t", Modifier.padding(LocalSpacing.current.l)) {}
    }

    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    @Test
    fun chatsTablet() = shot("chats_tablet", ThemeMode.LIGHT, content = list)
}
