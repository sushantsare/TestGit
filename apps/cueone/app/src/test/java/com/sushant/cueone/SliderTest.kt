package com.sushant.cueone

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.data.ThemeMode
import com.sushant.cueone.ui.screens.ScriptLookContent
import com.sushant.cueone.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The sliders follow the finger from anywhere, also from both ends, and save when it lifts. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class SliderTest {
    @get:Rule val compose = createComposeRule()

    @Test fun sizeSliderSavesFromEveryStart() {
        var look by mutableStateOf(ScriptLook())
        compose.setContent { AppTheme(ThemeMode.LIGHT, false) { ScriptLookContent(look, {}, {}) { look = it } } }
        compose.onNodeWithTag("slider_size").performScrollTo()
        // Google's slider reports 10 dp more on each side than it can be touched, so start 5% in
        for ((from, a, b, end) in listOf(Case(18, 0.05f, 1f, 48), Case(28, 0.3f, 1f, 48), Case(48, 0.95f, 0f, 18))) {
            look = ScriptLook(size = from)
            compose.waitForIdle()
            compose.onNodeWithTag("slider_size").performTouchInput { swipe(center.copy(x = width * a), center.copy(x = (width - 1) * b), 300) }
            compose.waitForIdle()
            assertEquals("from $from", end, look.size)
        }
    }

    private data class Case(val from: Int, val a: Float, val b: Float, val end: Int)
}
