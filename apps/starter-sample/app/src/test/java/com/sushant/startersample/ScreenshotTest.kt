package com.sushant.startersample

import androidx.compose.foundation.layout.PaddingValues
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
import com.sushant.startersample.data.Item
import com.sushant.startersample.data.ThemeMode
import com.sushant.startersample.ui.components.SegmentRow
import com.sushant.startersample.ui.screens.ItemsContent
import com.sushant.startersample.ui.theme.AppTheme
import com.sushant.startersample.ui.theme.LocalSpacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Audit T16 (Roborazzi, JVM, no emulator). CI runs recordRoborazziDebug once (baselines committed after the
 * visual review), then verifyRoborazziDebug on every build: an unexplained diff is a FAIL.
 * Phone 360 dp and tablet 1280 dp, light / dark / pure black, font 1.0 / 1.4 / 2.0.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val sample = listOf(
        Item(1, "Milk and bread", "From the corner shop"),
        Item(2, "दवाई लेनी है", ""),
        Item(3, "A very long title that has to ellipsize instead of pushing the delete button off", "Two lines of note text at most, then it is cut with an ellipsis so rows keep their size"),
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

    @Test fun itemsLight() = shot("items_light", ThemeMode.LIGHT) { ItemsContent(sample, PaddingValues(), {}, {}) }

    @Test fun itemsDark() = shot("items_dark", ThemeMode.DARK) { ItemsContent(sample, PaddingValues(), {}, {}) }

    @Test fun itemsPureBlack() = shot("items_black", ThemeMode.DARK, black = true) { ItemsContent(sample, PaddingValues(), {}, {}) }

    @Test fun itemsEmpty() = shot("items_empty_light", ThemeMode.LIGHT) { ItemsContent(emptyList(), PaddingValues(), {}, {}) }

    @Test fun itemsFont2x() = shot("items_font200", ThemeMode.LIGHT, fontScale = 2f) { ItemsContent(sample, PaddingValues(), {}, {}) }

    // VIS8: the longest label selected and not selected, at 1.4x and 2.0x — equal side space in both states
    @Test fun segmentsSelectedFont14() = segments("segments_sel_f140", 1.4f, 0)

    @Test fun segmentsUnselectedFont14() = segments("segments_unsel_f140", 1.4f, 1)

    @Test fun segmentsSelectedFont20() = segments("segments_sel_f200", 2f, 0)

    @Test fun segmentsUnselectedFont20() = segments("segments_unsel_f200", 2f, 1)

    private fun segments(name: String, scale: Float, selected: Int) = shot(name, ThemeMode.LIGHT, fontScale = scale) {
        SegmentRow(listOf("Follow phone", "Light", "Dark"), selected, "t", Modifier.padding(LocalSpacing.current.l)) {}
    }

    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    @Test
    fun itemsTablet() = shot("items_tablet", ThemeMode.LIGHT) { ItemsContent(sample, PaddingValues(), {}, {}) }
}
