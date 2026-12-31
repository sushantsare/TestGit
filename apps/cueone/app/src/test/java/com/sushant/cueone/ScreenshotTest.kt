package com.sushant.cueone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.sushant.cueone.camera.CamInfo
import com.sushant.cueone.camera.Phase
import com.sushant.cueone.data.CamSettings
import com.sushant.cueone.data.KeyAction
import com.sushant.cueone.data.ScriptLook
import com.sushant.cueone.data.ScriptRow
import com.sushant.cueone.data.Settings
import com.sushant.cueone.data.ThemeMode
import com.sushant.cueone.ui.components.ScriptPane
import com.sushant.cueone.ui.components.SegmentRow
import com.sushant.cueone.ui.screens.CamActions
import com.sushant.cueone.ui.screens.CamUi
import com.sushant.cueone.ui.screens.CameraContent
import com.sushant.cueone.ui.screens.ChoiceList
import com.sushant.cueone.ui.screens.ColoursContent
import com.sushant.cueone.ui.screens.EditContent
import com.sushant.cueone.ui.screens.GuideActions
import com.sushant.cueone.ui.screens.GuideContent
import com.sushant.cueone.ui.screens.KeysContent
import com.sushant.cueone.ui.screens.OptionActions
import com.sushant.cueone.ui.screens.OptionsContent
import com.sushant.cueone.ui.screens.ScriptLookContent
import com.sushant.cueone.ui.screens.ScriptsActions
import com.sushant.cueone.ui.screens.ScriptsContent
import com.sushant.cueone.ui.screens.SettingsActions
import com.sushant.cueone.ui.screens.SettingsContent
import com.sushant.cueone.ui.screens.VideoContent
import com.sushant.cueone.ui.theme.AppTheme
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Audit T16 (Roborazzi, JVM): every screen and state as a picture; phone and tablet, light / dark / pure black, big fonts. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_798_700_000_000L
    private val texts = MainActivity.samples(5, now)
    private val rows = texts.mapIndexed { i, s -> ScriptRow(i + 1L, if (i == 4) "" else s.title, s.body.take(80), s.words, s.updatedAt) }
    private val thumb: Bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { Canvas(it).drawColor(0xFF8A7358.toInt()) }

    private fun shot(name: String, mode: ThemeMode = ThemeMode.LIGHT, black: Boolean = false, font: Float = 1f, before: () -> Unit = {}, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, font)) {
                AppTheme(mode, black) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        before()
        compose.mainClock.advanceTimeBy(1_500)
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    // ---------- scripts and editor
    @Test fun scriptsLight() = shot("scripts_light") { ScriptsContent(rows, ScriptsActions(), now) }

    @Test fun scriptsDark() = shot("scripts_dark", ThemeMode.DARK) { ScriptsContent(rows, ScriptsActions(), now) }

    @Test fun scriptsBlack() = shot("scripts_black", ThemeMode.DARK, black = true) { ScriptsContent(rows, ScriptsActions(), now) }

    @Test fun scriptsFont2x() = shot("scripts_font200", font = 2f) { ScriptsContent(rows, ScriptsActions(), now) }

    @Test fun scriptsAdd() = shot("scripts_add", before = { compose.onNodeWithTag("add").performClick() }) { ScriptsContent(rows, ScriptsActions(), now) }

    @Test fun scriptsEmpty() = shot("scripts_empty") { ScriptsContent(emptyList(), ScriptsActions(), now) }

    @Test fun scriptsEmptyFont2x() = shot("scripts_empty_font200", font = 2f) { ScriptsContent(emptyList(), ScriptsActions(), now) }

    @Test fun edit() = shot("edit_light") { EditContent(TextFieldState(texts[0].title), TextFieldState(texts[0].body), false, {}, {}) }

    @Test fun editNew() = shot("edit_new_black", ThemeMode.DARK, black = true) { EditContent(TextFieldState(), TextFieldState(), true, {}, {}) }

    @Test fun editFont2x() = shot("edit_font200", font = 2f) { EditContent(TextFieldState(texts[2].title), TextFieldState(texts[2].body), false, {}, {}) }

    // ---------- camera
    private val able = CamInfo(ready = true, steady = true, zoomMax = 8f)

    @Composable
    private fun Cam(ui: CamUi, cam: CamSettings = CamSettings(), look: ScriptLook = ScriptLook(), level: Float = 0.12f) = AppTheme(ThemeMode.DARK) {
        CameraContent(ui, look, cam, { level }, CamActions(), script = { ScriptPane(texts[0].body, look, false, 0, emptyFlow(), it) }) {
            Box(it.background(Brush.verticalGradient(listOf(Color(0xFFC9B9A4), Color(0xFF2F5D6E)))))
        }
    }

    private val idle = CamUi(info = able, hasLast = true, thumb = thumb)

    @Test fun camera() = shot("camera_ready") { Cam(idle) }

    @Test fun cameraSwapped() = shot("camera_swapped_white") { Cam(idle, CamSettings(swapV = true, grid = true), ScriptLook(back = -1, text = -0x1000000)) }

    @Test fun cameraWhiteTop() = shot("camera_white_top") { Cam(idle, look = ScriptLook(back = -1, text = -0x1000000)) }

    @Test fun cameraWide() = shot("camera_3x4") { Cam(idle.copy(locked = true, zoom = 2f), CamSettings(wide = true)) }

    @Test fun cameraCounting() = shot("camera_counting") { Cam(idle.copy(phase = Phase.Counting(3))) }

    @Test fun cameraRecording() = shot("camera_recording") { Cam(idle.copy(phase = Phase.Recording, seconds = 12)) }

    @Test fun cameraLongRecording() = shot("camera_recording_hour") { Cam(idle.copy(phase = Phase.Recording, seconds = 3_725)) }

    @Test fun cameraFirst() = shot("camera_first_time") { Cam(CamUi(info = able.copy(hasBack = false))) }

    @Test fun cameraDenied() = shot("camera_denied") { Cam(CamUi(cameraAllowed = false, micAllowed = false)) }

    @Test fun cameraNoMic() = shot("camera_no_mic") { Cam(idle.copy(micAllowed = false)) }

    @Test fun cameraBroken() = shot("camera_broken") { Cam(CamUi(info = CamInfo(failed = true))) }

    @Test fun cameraBigScript() = shot("camera_script_large") { Cam(idle, CamSettings(split = 0.65f), ScriptLook(size = 44, widthPercent = 80)) }

    @Test fun cameraFont2x() = shot("camera_font200", font = 2f) { Cam(idle.copy(phase = Phase.Recording, seconds = 725)) }

    @Config(qualifiers = "w800dp-h360dp-xhdpi")
    @Test
    fun cameraSide() = shot("camera_side_ready") { Cam(idle, CamSettings(horizontal = true)) }

    @Config(qualifiers = "w800dp-h360dp-xhdpi")
    @Test
    fun cameraSideRecording() = shot("camera_side_recording") { Cam(idle.copy(phase = Phase.Recording, seconds = 12), CamSettings(horizontal = true, swapH = true)) }

    @Config(qualifiers = "w800dp-h360dp-xhdpi")
    @Test
    fun cameraSideWide() = shot("camera_side_4x3") { Cam(idle, CamSettings(horizontal = true, wide = true)) }

    @Config(qualifiers = "w800dp-h360dp-xhdpi")
    @Test
    fun cameraSideCounting() = shot("camera_side_counting") { Cam(idle.copy(phase = Phase.Counting(2)), CamSettings(horizontal = true)) }

    @Test fun options() = shot("options", ThemeMode.DARK) { OptionsContent(CamSettings(grid = true), able, false, OptionActions()) }

    @Test fun optionsFont2x() = shot("options_font200", ThemeMode.DARK, font = 2f) { OptionsContent(CamSettings(grid = true), able, false, OptionActions()) }

    @Test fun video() = shot("video") { AppTheme(ThemeMode.DARK, true) { VideoContent("Today · 1:52", true, false, {}, {}, {}, {}) { Box(it.background(Color(0xFF2F5D6E))) } } }

    // ---------- settings
    private val set = Settings(keys = Settings.DEFAULT_KEYS + mapOf(10_024 to KeyAction.RECORD, 10_066 to KeyAction.BACK_LINE), pureBlack = true, theme = ThemeMode.DARK)

    @Test fun settingsLight() = shot("settings_light") { SettingsContent(set, "Plugged-in microphone · IC100", true, SettingsActions()) }

    @Test fun settingsNoSilence() = shot("settings_black_no_silence", ThemeMode.DARK, black = true) { SettingsContent(set, "Phone microphone", false, SettingsActions()) }

    @Test fun settingsFont2x() = shot("settings_font200", font = 2f) { SettingsContent(set, "Phone microphone", false, SettingsActions()) }

    @Test fun look() = shot("look_light") { ScriptLookContent(ScriptLook(), {}, {}) {} }

    @Test fun lookManual() = shot("look_manual_dark", ThemeMode.DARK) { ScriptLookContent(ScriptLook(auto = false, back = -1, text = -0x1000000), {}, {}) {} }

    @Test fun lookFont2x() = shot("look_font200", font = 2f) { ScriptLookContent(ScriptLook(), {}, {}) {} }

    @Test fun colours() = shot("colours_light") { ColoursContent(ScriptLook(back = 0xFF12281F.toInt(), text = 0xFFFFE9A8.toInt()), {}) {} }

    @Test fun coloursHard() = shot("colours_hard_black", ThemeMode.DARK, black = true) { ColoursContent(ScriptLook(back = 0xFF10233A.toInt(), text = 0xFF3A1420.toInt()), {}) {} }

    @Test fun keys() = shot("keys_light") { KeysContent(set.keys, {}, {}, {}) }

    @Test fun choices() = shot("choices_dark", ThemeMode.DARK) { ChoiceList("Resolution", listOf("720" to "720p", "1080" to "1080p", "2160" to "4K"), "1080") {} }

    // ---------- guide
    private fun guide(step: Int, name: String, mode: ThemeMode = ThemeMode.LIGHT, font: Float = 1f, allowed: Boolean = false, asked: Boolean = false) =
        shot(name, mode, font = font) { GuideContent(step, true, Settings(), allowed, asked, GuideActions()) }

    @Test fun guide1() = guide(1, "guide_1")

    @Test fun guide2() = guide(2, "guide_2")

    @Test fun guide2Denied() = guide(2, "guide_2_denied", asked = true)

    @Test fun guide2Allowed() = guide(2, "guide_2_allowed", ThemeMode.DARK, allowed = true)

    @Test fun guide3() = guide(3, "guide_3")

    @Test fun guide4() = guide(4, "guide_4")

    @Test fun guide5() = guide(5, "guide_5")

    @Test fun guide5Font2x() = guide(5, "guide_5_font200", font = 2f)

    // ---------- VIS8: both states of the tight control
    private fun seg(name: String, font: Float, on: Int) = shot(name, font = font) { SegmentRow(listOf("Auto", "Manual"), on, "t") {} }

    @Test fun seg14a() = seg("segments_sel_f140", 1.4f, 1)

    @Test fun seg14b() = seg("segments_unsel_f140", 1.4f, 0)

    @Test fun seg20a() = seg("segments_sel_f200", 2f, 1)

    @Test fun seg20b() = seg("segments_unsel_f200", 2f, 0)

    // ---------- tablet
    @Config(qualifiers = "w1280dp-h800dp-mdpi")
    @Test
    fun cameraTablet() = shot("tablet_camera") { Cam(idle) }

    @Config(qualifiers = "w800dp-h1280dp-mdpi")
    @Test
    fun cameraTabletTall() = shot("tablet_camera_tall") { Cam(idle) }

    @Config(qualifiers = "w1280dp-h800dp-mdpi")
    @Test
    fun scriptsTablet() = shot("tablet_scripts") { ScriptsContent(rows, ScriptsActions(), now) }
}
