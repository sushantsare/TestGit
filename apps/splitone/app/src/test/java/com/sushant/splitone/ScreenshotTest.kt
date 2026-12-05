package com.sushant.splitone

import androidx.compose.foundation.layout.Arrangement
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
import com.sushant.splitone.data.Part
import com.sushant.splitone.data.PostTarget
import com.sushant.splitone.data.Split
import com.sushant.splitone.data.SplitState
import com.sushant.splitone.data.SplitWithParts
import com.sushant.splitone.data.ThemeMode
import com.sushant.splitone.ui.components.SegmentRow
import com.sushant.splitone.ui.components.SplitCard
import com.sushant.splitone.ui.components.UpNextCard
import com.sushant.splitone.ui.theme.AppTheme
import com.sushant.splitone.ui.theme.LocalSpacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Audit T16 (Roborazzi, JVM, no emulator). CI records baselines once (committed after the visual review), then
 * verifies every build: an unexplained diff is a FAIL. Phone 360 dp and tablet 1280 dp, light / dark / pure black,
 * font 1.0 / 1.4 / 2.0. The Home cards are tested through their stateless composables.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun split(id: Long, name: String, total: Int, posted: Int, state: SplitState, progress: Float = 1f): SplitWithParts {
        val sp = Split(id, name, "content://x", total * 90_000L - 18_000, 1L, 90, false, PostTarget.WHATSAPP.name, state.name, progress = progress)
        val parts = (1..total).map { k ->
            Part(id * 100 + k, id, k, (k - 1) * 90_000_000L, if (k == total) total * 90_000_000L - 18_000_000 else k * 90_000_000L, "/none", "/none",
                bytes = 30L * 1024 * 1024, done = state != SplitState.SPLITTING || k < total / 2, posted = k <= posted)
        }
        return SplitWithParts(sp, parts)
    }

    private val upNext = split(1, "Diwali at home", 6, 3, SplitState.READY)
    private val cards = listOf(
        split(2, "STET English lecture – Unit 1", 34, 0, SplitState.SPLITTING, 0.64f),
        split(3, "Rahul's wedding dance", 4, 4, SplitState.READY),
        split(4, "A very long video name that has to ellipsize instead of pushing the button off", 12, 1, SplitState.READY),
        split(5, "Chhath ghat evening", 3, 0, SplitState.FAILED),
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

    @Composable
    private fun HomeCards(tabletSelected: Boolean = false) {
        Column(Modifier.padding(LocalSpacing.current.l), verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
            UpNextCard(upNext, {}, {}, selected = tabletSelected, showPost = !tabletSelected)
            cards.forEach { SplitCard(it, {}, {}, {}, {}) }
        }
    }

    @Test fun homeLight() = shot("home_cards_light", ThemeMode.LIGHT) { HomeCards() }

    @Test fun homeDark() = shot("home_cards_dark", ThemeMode.DARK) { HomeCards() }

    @Test fun homePureBlack() = shot("home_cards_black", ThemeMode.DARK, black = true) { HomeCards() }

    @Test fun homeFont14() = shot("home_cards_font140", ThemeMode.LIGHT, fontScale = 1.4f) { HomeCards() }

    @Test fun homeFont2x() = shot("home_cards_font200", ThemeMode.LIGHT, fontScale = 2f) { HomeCards() }

    // VIS8: the longest label selected and not selected, at 1.4x and 2.0x — equal side space in both states
    @Test fun segmentsSelectedFont14() = segments("segments_sel_f140", 1.4f, 0)

    @Test fun segmentsUnselectedFont14() = segments("segments_unsel_f140", 1.4f, 1)

    @Test fun segmentsSelectedFont20() = segments("segments_sel_f200", 2f, 0)

    @Test fun segmentsUnselectedFont20() = segments("segments_unsel_f200", 2f, 1)

    private fun segments(name: String, scale: Float, selected: Int) = shot(name, ThemeMode.LIGHT, fontScale = scale) {
        SegmentRow(listOf("System", "Light", "Dark"), selected, "t", Modifier.padding(LocalSpacing.current.l)) {}
    }

    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    @Test
    fun homeTablet() = shot("home_cards_tablet", ThemeMode.LIGHT) { HomeCards(tabletSelected = true) }
}
