package com.sushant.vidonevision

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.sushant.vidonevision.vision.CoursesScreen
import com.sushant.vidonevision.vision.FolderScreen
import com.sushant.vidonevision.vision.LibraryScreen
import com.sushant.vidonevision.vision.LibraryScrolledScreen
import com.sushant.vidonevision.vision.NetworkScreen
import com.sushant.vidonevision.vision.PlayerScreen
import com.sushant.vidonevision.vision.PlaylistsScreen
import com.sushant.vidonevision.vision.SettingsScreen
import com.sushant.vidonevision.vision.TabletLibraryScreen
import com.sushant.vidonevision.vision.Variant
import com.sushant.vidonevision.vision.VisionTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Component-true mockups (designer §43.6): the real Material 3 Expressive components, rendered by Roborazzi. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class VisionShots {
    @get:Rule val compose = createComposeRule()

    private fun shot(
        name: String,
        dark: Boolean = false,
        black: Boolean = false,
        variant: Variant = Variant.TONAL_SPOT,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                VisionTheme(variant, dark, black) { content() }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test fun lib01Light() = shot("01_library_light") { LibraryScreen() }

    @Test fun lib02Dark() = shot("02_library_dark", dark = true) { LibraryScreen() }

    @Test fun lib03Black() = shot("03_library_black", dark = true, black = true) { LibraryScreen() }

    @Test fun lib04Scrolled() = shot("04_library_scrolled_light") { LibraryScrolledScreen() }

    @Test fun lib05Font14() = shot("05_library_font140", fontScale = 1.4f) { LibraryScreen() }

    @Test fun var1Tonal() = shot("v1_colour_tonal_spot") { LibraryScreen() }

    @Test fun var2Expressive() = shot("v2_colour_expressive", variant = Variant.EXPRESSIVE) { LibraryScreen() }

    @Test fun var3Fidelity() = shot("v3_colour_fidelity", variant = Variant.FIDELITY) { LibraryScreen() }

    @Test fun folder06Light() = shot("06_folder_light") { FolderScreen() }

    @Test fun folder07Dark() = shot("07_folder_dark", dark = true) { FolderScreen() }

    @Test fun settings08Light() = shot("08_settings_light") { SettingsScreen() }

    @Test fun settings09Black() = shot("09_settings_black", dark = true, black = true) { SettingsScreen() }

    @Test fun courses10Light() = shot("10_courses_light") { CoursesScreen() }

    @Test fun courses11Dark() = shot("11_courses_dark", dark = true) { CoursesScreen() }

    @Test fun network12Light() = shot("12_network_light") { NetworkScreen() }

    @Test fun playlists13Light() = shot("13_playlists_light") { PlaylistsScreen() }

    @Config(qualifiers = "w800dp-h360dp-xxhdpi")
    @Test
    fun player14() = shot("14_player_landscape", dark = true) { PlayerScreen() }

    @Config(qualifiers = "w800dp-h360dp-xxhdpi")
    @Test
    fun player14Tools() = shot("14b_player_tools", dark = true) { PlayerScreen(tools = true) }

    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    @Test
    fun tablet15Light() = shot("15_tablet_light") { TabletLibraryScreen() }

    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    @Test
    fun tablet16Dark() = shot("16_tablet_dark", dark = true) { TabletLibraryScreen() }
}
