package com.sushant.vocabone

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
import com.sushant.vocabone.data.Meaning
import com.sushant.vocabone.data.MeaningWithTerms
import com.sushant.vocabone.data.RelationTerm
import com.sushant.vocabone.data.Word
import com.sushant.vocabone.data.WordFull
import com.sushant.vocabone.data.normalize
import com.sushant.vocabone.data.ThemeMode
import com.sushant.vocabone.ui.components.SegmentRow
import com.sushant.vocabone.ui.screens.WordsContent
import com.sushant.vocabone.ui.theme.AppTheme
import com.sushant.vocabone.ui.theme.LocalSpacing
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

    private fun w(id: Long, text: String, pos: String, def: String, syn: List<String>, ant: List<String>, pending: Boolean = false): WordFull {
        val terms = syn.mapIndexed { i, t -> RelationTerm(meaningId = id, type = "SYN", term = t, termNorm = normalize(t), position = i) } +
            ant.mapIndexed { i, t -> RelationTerm(meaningId = id, type = "ANT", term = t, termNorm = normalize(t), position = i) }
        return WordFull(Word(id, text, normalize(text), pendingAutofill = pending), listOf(MeaningWithTerms(Meaning(id, id, pos, def), terms)))
    }

    private val sample = listOf(
        w(1, "Abundant", "adjective", "Existing in large quantities; more than enough", listOf("plentiful", "ample", "copious"), listOf("scarce", "sparse")),
        w(2, "Adversity", "noun", "A difficult or unpleasant situation", listOf("hardship", "misfortune"), listOf("prosperity")),
        w(3, "Alleviate", "verb", "To make pain or a problem less severe", listOf("ease", "relieve"), listOf("aggravate")),
        w(4, "Antidisestablishmentarianism", "noun", "A very long word with a very long meaning that has to ellipsize on one line", listOf("extraordinarily-long-synonym", "another"), listOf("short")),
        w(5, "Benevolent", "adjective", "Well-meaning and kindly", listOf("kind", "generous"), listOf("malevolent")),
        w(6, "Brevity", "", "", emptyList(), emptyList(), pending = true),
    )

    @Composable private fun Words(list: List<WordFull>) = WordsContent(list, {}, {}, {}, {}, {})

    private fun shot(name: String, mode: ThemeMode, black: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                AppTheme(mode, black) { Surface(color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test fun wordsLight() = shot("words_light", ThemeMode.LIGHT) { Words(sample) }

    @Test fun wordsDark() = shot("words_dark", ThemeMode.DARK) { Words(sample) }

    @Test fun wordsPureBlack() = shot("words_black", ThemeMode.DARK, black = true) { Words(sample) }

    @Test fun wordsEmpty() = shot("words_empty_light", ThemeMode.LIGHT) { Words(emptyList()) }

    @Test fun wordsFont2x() = shot("words_font200", ThemeMode.LIGHT, fontScale = 2f) { Words(sample) }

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
    fun wordsTablet() = shot("words_tablet", ThemeMode.LIGHT) { Words(sample) }
}
