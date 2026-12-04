package com.sushant.videoplayer

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Swipe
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
import com.sushant.videoplayer.data.Folder
import com.sushant.videoplayer.data.ThemeMode
import com.sushant.videoplayer.ui.components.ConnectedChoice
import com.sushant.videoplayer.ui.components.EmptyState
import com.sushant.videoplayer.ui.components.GroupTitle
import com.sushant.videoplayer.ui.components.Headline
import com.sushant.videoplayer.ui.components.ProgressRing
import com.sushant.videoplayer.ui.components.SegmentRow
import com.sushant.videoplayer.ui.components.SettingRow
import com.sushant.videoplayer.ui.components.SettingsGroup
import com.sushant.videoplayer.ui.screens.CourseHeader
import com.sushant.videoplayer.ui.theme.LocalSpacing
import com.sushant.videoplayer.ui.theme.VpTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Audit T16 (Roborazzi, JVM, no emulator): the Expressive building blocks of Video Player in light / dark /
 * pure black and at font 1.0 / 1.4 / 2.0, plus the VIS8 selected-state symmetry shots.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(name: String, mode: ThemeMode, black: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                VpTheme(mode, black) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Composable
    private fun SettingsSample() {
        Column {
            Headline("Settings")
            GroupTitle("Appearance")
            ConnectedChoice(listOf("Follow phone", "Light", "Dark"), 1, "t") {}
            SettingsGroup(rows = listOf(
                { SettingRow(Icons.Outlined.Contrast, "Pure black", "Darker dark mode for OLED screens", checked = true) {} },
                { SettingRow(Icons.Outlined.Swipe, "Gestures", "Brightness, volume, seek, zoom", chevron = true) {} },
                { SettingRow(Icons.Outlined.Speed, "Default speed", value = "1.25×") {} },
            ))
        }
    }

    @Test fun settingsLight() = shot("settings_light", ThemeMode.LIGHT) { SettingsSample() }

    @Test fun settingsDark() = shot("settings_dark", ThemeMode.DARK) { SettingsSample() }

    @Test fun settingsPureBlack() = shot("settings_black", ThemeMode.DARK, black = true) { SettingsSample() }

    @Test fun settingsFont2x() = shot("settings_font200", ThemeMode.LIGHT, fontScale = 2f) { SettingsSample() }

    @Test fun courseHeader() = shot("course_header", ThemeMode.LIGHT) {
        CourseHeader(Folder("/sdcard/STET English Lectures", "STET English Lectures", emptyList(), isCourse = true, speed = 1.5f)) {}
    }

    @Test fun progressRingDark() = shot("ring_dark", ThemeMode.DARK) { ProgressRing(63) }

    @Test fun emptyState() = shot("empty_light", ThemeMode.LIGHT) {
        EmptyState(Icons.Outlined.FolderOff, "No hidden folders", "Folders you hide from the Library show up here.", action = "Rescan", onAction = {})
    }

    // VIS8: the longest label selected and not selected, at 1.4x and 2.0x — equal side space in both states
    @Test fun groupSelectedFont14() = group("group_sel_f140", 1.4f, 0)

    @Test fun groupUnselectedFont14() = group("group_unsel_f140", 1.4f, 1)

    @Test fun groupSelectedFont20() = group("group_sel_f200", 2f, 0)

    @Test fun groupUnselectedFont20() = group("group_unsel_f200", 2f, 1)

    private fun group(name: String, scale: Float, selected: Int) = shot(name, ThemeMode.LIGHT, fontScale = scale) {
        Column {
            ConnectedChoice(listOf("All videos", "Folders", "Recent"), selected, "g") {}
            SegmentRow(listOf("Follow phone", "Light", "Dark"), selected, "t", Modifier.padding(LocalSpacing.current.l)) {}
        }
    }

    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    @Test
    fun settingsTablet() = shot("settings_tablet", ThemeMode.LIGHT) { SettingsSample() }
}
