package com.sushant.omr

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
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
import com.sushant.omr.data.Draft
import com.sushant.omr.data.Sheet
import com.sushant.omr.data.TestRow
import com.sushant.omr.data.ThemeMode
import com.sushant.omr.ui.components.SegmentRow
import com.sushant.omr.ui.screens.FinishedContent
import com.sushant.omr.ui.screens.HomeActions
import com.sushant.omr.ui.screens.HomeContent
import com.sushant.omr.ui.screens.PausedContent
import com.sushant.omr.ui.screens.SheetActions
import com.sushant.omr.ui.screens.SheetContent
import com.sushant.omr.ui.theme.AppTheme
import com.sushant.omr.ui.theme.LocalSpacing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Audit T16 (Roborazzi, JVM): an unexplained difference from the committed pictures is a FAIL. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE, application = android.app.Application::class)
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val row = TestRow(
        id = 1_766_400_000_000, name = "TRE 4.0 Mock 7", paperSet = "B", subject = "English", questions = 150, options = 5, durationMs = 9_000_000,
        startedAt = 1_766_400_000_000, remainingMs = 4_360_000, cursor = 43,
    )

    private fun sheet(options: Int = 5) =
        Sheet(row.copy(options = options), (1..42).filter { it % 11 != 0 }.associateWith { (it * 7) % options }, setOf(12, 41))

    private fun done() = sheet().let { it.copy(test = it.test.copy(submittedAt = 1_766_408_040_000, pauses = 1, remainingMs = 960_000)) }

    private fun past() = List(4) { n -> row.copy(id = row.id + n, name = "TRE 4.0 Mock ${6 - n}", submittedAt = row.id) }

    private fun shot(name: String, mode: ThemeMode = ThemeMode.LIGHT, black: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                AppTheme(mode, black) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Composable private fun Fill(options: Int = 5, one: Boolean = false) = SheetContent(sheet(options), one, { 4_360_000 }, SheetActions())

    @Composable private fun Home(paused: Boolean = false, first: Boolean = false) = HomeContent(
        paused = if (paused) row.copy(paused = true) else null, ready = true, past = if (first) emptyList() else past(),
        draft = Draft("TRE 4.0 Mock 7", "B", "English"), name = TextFieldState(if (first) "" else "TRE 4.0 Mock 7"),
        subject = TextFieldState(if (first) "" else "English"), nameHint = "Mock test 1", actions = HomeActions(),
    )

    @Test fun rowsLight() = shot("rows_light") { Fill() }

    @Test fun rowsDark() = shot("rows_dark", ThemeMode.DARK) { Fill() }

    @Test fun rowsBlack() = shot("rows_black", ThemeMode.DARK, black = true) { Fill() }

    @Test fun rowsFont14() = shot("rows_f140", fontScale = 1.4f) { Fill() }

    @Test fun rowsFont20() = shot("rows_f200", fontScale = 2f) { Fill() }

    @Test fun rowsSixOptions() = shot("rows_six") { Fill(6) }

    @Test fun rowsFourOptions() = shot("rows_four") { Fill(4) }

    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    @Test
    fun rowsTinyPhone() = shot("rows_320dp") { Fill() }

    @Test fun oneLight() = shot("one_light") { Fill(one = true) }

    @Test fun oneBlackFont20() = shot("one_black_f200", ThemeMode.DARK, black = true, fontScale = 2f) { Fill(one = true) }

    @Config(qualifiers = LAND)
    @Test
    fun rowsSideways() = shot("rows_sideways") { Fill() }

    @Config(qualifiers = LAND)
    @Test
    fun oneSideways() = shot("one_sideways") { Fill(one = true) }

    @Config(qualifiers = TABLET)
    @Test
    fun rowsTablet() = shot("rows_tablet") { Fill() }

    @Config(qualifiers = TABLET)
    @Test
    fun oneTablet() = shot("one_tablet") { Fill(one = true) }

    @Test fun homeLight() = shot("home_light") { Home() }

    @Test fun homeBlack() = shot("home_black", ThemeMode.DARK, black = true) { Home() }

    @Test fun homeFirst() = shot("home_first") { Home(first = true) }

    @Test fun homePaused() = shot("home_paused") { Home(paused = true) }

    @Test fun homeFont20() = shot("home_f200", fontScale = 2f) { Home() }

    @Config(qualifiers = TABLET)
    @Test
    fun homeTablet() = shot("home_tablet") { Home() }

    @Test fun pausedLight() = shot("paused_light") { PausedContent(4_360_000) {} }

    @Config(qualifiers = LAND)
    @Test
    fun pausedSideways() = shot("paused_sideways") { PausedContent(4_360_000) {} }

    @Test fun finishedLight() = shot("finished_light") { FinishedContent(done(), false, {}, {}) }

    @Config(qualifiers = TABLET)
    @Test
    fun finishedTablet() = shot("finished_tablet") { FinishedContent(done(), false, {}, {}) }

    // VIS8: each label selected and not selected, at 1.4x and 2.0x — equal side space in both states
    @Test fun segments() = shot("segments_all", fontScale = 1f) {
        val d = LocalDensity.current
        Column(Modifier.padding(LocalSpacing.current.l)) {
            listOf(1f, 1.4f, 2f).forEach { f ->
                CompositionLocalProvider(LocalDensity provides Density(d.density, f)) {
                    repeat(3) { SegmentRow(listOf("System", "Light", "Dark"), it, "t$it$f") {} }
                    SegmentRow(listOf("50", "100", "120", "150"), 3, "q$f") {}
                }
            }
        }
    }
}

private const val PHONE = "w360dp-h800dp-xxhdpi"
private const val LAND = "w800dp-h360dp-land-xhdpi"
private const val TABLET = "w1280dp-h800dp-land-xhdpi"
