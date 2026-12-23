package com.sushant.newsone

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
import com.sushant.newsone.data.Item
import com.sushant.newsone.data.ThemeMode
import com.sushant.newsone.data.Topics
import com.sushant.newsone.ui.components.Bullets
import com.sushant.newsone.ui.components.DayHeader
import com.sushant.newsone.ui.components.InfoBox
import com.sushant.newsone.ui.components.OneLinerCard
import com.sushant.newsone.ui.components.SegmentRow
import com.sushant.newsone.ui.theme.AppTheme
import com.sushant.newsone.ui.theme.LocalSpacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Audit T16 (Roborazzi, JVM, no emulator). CI records baselines once (committed after the visual review), then
 * verifies on every build. Phone 360 dp and tablet 1280 dp, light / dark / pure black, font 1.0 / 1.4 / 2.0.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun i(id: Long, topic: String, text: String, read: Boolean = false, bm: Boolean = false) =
        Item(id = id, sourceId = "pib", url = "u$id", title = text, oneLiner = text, topics = topic, day = 20_000, read = read, bookmarked = bm)

    private val sample = listOf(
        i(1, Topics.ECONOMY, "RBI keeps the repo rate unchanged at 5.25% in its December policy; GDP growth forecast kept at 7.0%"),
        i(2, Topics.BIHAR, "Bihar cabinet approves 1,200 new primary health sub-centres across 38 districts", bm = true),
        i(3, Topics.APPOINTMENTS, "New Chief of Naval Staff takes charge in New Delhi"),
        i(4, Topics.SCHEMES, "PM-KUSUM scheme extended to March 2028 with a higher solar pump subsidy", read = true),
        i(5, Topics.SPORTS, "India win the Hockey Junior World Cup, beating Germany 3–1 in the final", read = true),
    )

    @Composable private fun Home() = Column(Modifier.padding(LocalSpacing.current.l)) {
        DayHeader(20_000, 20_000, sample.size)
        OneLinerCard(sample, {})
        InfoBox(R.drawable.ic_format_list_bulleted, "Key facts") { Bullets(listOf("Repo rate: 5.25% (unchanged)", "Stance: neutral")) }
    }

    private fun shot(name: String, mode: ThemeMode, black: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                AppTheme(mode, black) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test fun homeLight() = shot("home_light", ThemeMode.LIGHT) { Home() }

    @Test fun homeDark() = shot("home_dark", ThemeMode.DARK) { Home() }

    @Test fun homePureBlack() = shot("home_black", ThemeMode.DARK, black = true) { Home() }

    @Test fun homeFont14() = shot("home_font140", ThemeMode.LIGHT, fontScale = 1.4f) { Home() }

    @Test fun homeFont2x() = shot("home_font200", ThemeMode.LIGHT, fontScale = 2f) { Home() }

    // VIS8: the longest label selected and not selected, at 1.4x and 2.0x — equal side space in both states
    @Test fun segmentsSelectedFont14() = segments("segments_sel_f140", 1.4f, 1)

    @Test fun segmentsUnselectedFont14() = segments("segments_unsel_f140", 1.4f, 0)

    @Test fun segmentsSelectedFont20() = segments("segments_sel_f200", 2f, 1)

    @Test fun segmentsUnselectedFont20() = segments("segments_unsel_f200", 2f, 0)

    private fun segments(name: String, scale: Float, selected: Int) = shot(name, ThemeMode.LIGHT, fontScale = scale) {
        SegmentRow(listOf("Instant check", "Full test"), selected, "t", Modifier.padding(LocalSpacing.current.l)) {}
    }

    @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    @Test
    fun homeTablet() = shot("home_tablet", ThemeMode.LIGHT) { Home() }
}
