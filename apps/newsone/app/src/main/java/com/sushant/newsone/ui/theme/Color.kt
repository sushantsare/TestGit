package com.sushant.newsone.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** NewsOne · Material 3 Expressive · seed #2457B8 (blue), tertiary orange. Card contrast = his approved "halfway" level (Dec 2026). */
val LightColors = lightColorScheme(
    primary = Color(0xFF2457B8), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCD9FF), onPrimaryContainer = Color(0xFF00194A),
    inversePrimary = Color(0xFFADC6FF),
    secondary = Color(0xFF565E71), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE2F9), onSecondaryContainer = Color(0xFF141B2C),
    tertiary = Color(0xFF8A5100), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCC2), onTertiaryContainer = Color(0xFF2E1500),
    background = Color(0xFFF9F9FF), onBackground = Color(0xFF191C22),
    surface = Color(0xFFF9F9FF), onSurface = Color(0xFF191C22),
    surfaceVariant = Color(0xFFD7DDED), onSurfaceVariant = Color(0xFF434751),
    surfaceTint = Color(0xFF2457B8),
    inverseSurface = Color(0xFF2E3036), inverseOnSurface = Color(0xFFEFF0F7),
    error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF737782), outlineVariant = Color(0xFFC3C6D2), scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF9F9FF), surfaceDim = Color(0xFFD9D9E0),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF0F2FB),
    surfaceContainer = Color(0xFFE9ECF7),          // rows, cards, boxes
    surfaceContainerHigh = Color(0xFFE6E9F4),      // nav bar, sheets
    surfaceContainerHighest = Color(0xFFD7DDED),   // chips, secondary buttons, tracks
)

val DarkColors = darkColorScheme(
    primary = Color(0xFFADC6FF), onPrimary = Color(0xFF002E6A),
    primaryContainer = Color(0xFF0B4396), onPrimaryContainer = Color(0xFFD8E2FF),
    inversePrimary = Color(0xFF2457B8),
    secondary = Color(0xFFBFC6DC), onSecondary = Color(0xFF293041),
    secondaryContainer = Color(0xFF3E4759), onSecondaryContainer = Color(0xFFDCE2F9),
    tertiary = Color(0xFFFFB77A), onTertiary = Color(0xFF4B2800),
    tertiaryContainer = Color(0xFF6B3C00), onTertiaryContainer = Color(0xFFFFDCC2),
    background = Color(0xFF101216), onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF101216), onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF2A2D34), onSurfaceVariant = Color(0xFFC4C6D2),
    surfaceTint = Color(0xFFADC6FF),
    inverseSurface = Color(0xFFE2E2E9), inverseOnSurface = Color(0xFF2E3036),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8E909C), outlineVariant = Color(0xFF44474F), scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF36393F), surfaceDim = Color(0xFF101216),
    surfaceContainerLowest = Color(0xFF0B0D10), surfaceContainerLow = Color(0xFF16181D),
    surfaceContainer = Color(0xFF1C2026),
    surfaceContainerHigh = Color(0xFF1C1F25),
    surfaceContainerHighest = Color(0xFF2A2D34),
)

/** Quiz right/wrong, streak, and topic dots. Topic dots are always paired with the topic name in the reader and in TalkBack, so colour is never the only cue. */
@Immutable
data class SemanticColors(
    val correctContainer: Color, val onCorrectContainer: Color, val correct: Color,
    val streak: Color, val failure: Color, val ok: Color,
    val topic: Map<String, Color>,
)
private val LightTopics = mapOf(
    "Economy" to Color(0xFF2457B8), "Banking" to Color(0xFF00639B), "Bihar" to Color(0xFFB65A00), "Appointments" to Color(0xFF6B5CA5),
    "Schemes" to Color(0xFF1F7A45), "Sports" to Color(0xFFB3261E), "Reports" to Color(0xFF00677F), "National" to Color(0xFF3F5F90),
    "International" to Color(0xFF7A4F9E), "Polity" to Color(0xFF8C4A60), "Awards" to Color(0xFFA06A00), "Important Days" to Color(0xFF55624C),
    "Science & Tech" to Color(0xFF006A60), "Defence" to Color(0xFF4F5B2E), "Environment" to Color(0xFF2E6B1F),
)
private val DarkTopics = LightTopics.mapValues { (_, c) -> c.copy(red = (c.red + 1f) / 2f, green = (c.green + 1f) / 2f, blue = (c.blue + 1f) / 2f) }
val LightSemantic = SemanticColors(Color(0xFFCDEFD6), Color(0xFF0B3A1C), Color(0xFF1F7A45), Color(0xFFB65A00), Color(0xFFBA1A1A), Color(0xFF1F7A45), LightTopics)
val DarkSemantic = SemanticColors(Color(0xFF1E4A2D), Color(0xFFC9F2D5), Color(0xFF7DD9A0), Color(0xFFFFB77A), Color(0xFFFFB4AB), Color(0xFF7DD9A0), DarkTopics)
val AmoledSemantic = DarkSemantic
val LocalSemanticColors = staticCompositionLocalOf { LightSemantic }

/** Pure black (AMOLED), Dec 2026 ladder: every surface role; cards #1A1A1A and raised controls #262626 stay visible on #000000. */
fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color(0xFF000000), surface = Color(0xFF000000), surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000), surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF1A1A1A), surfaceContainerHigh = Color(0xFF262626),
    surfaceVariant = Color(0xFF262626), surfaceContainerHighest = Color(0xFF262626),
    surfaceBright = Color(0xFF333333), outlineVariant = Color(0xFF333333),
)

/** Template roles kept for shared components (M3E: no card borders; card = surfaceContainer). */
@Immutable
data class AppColors(
    val card: Color, val cardBorder: Color,
    val accent: Color, val onAccent: Color,
    val success: Color, val successContainer: Color,
)

val LightAppColors = AppColors(Color(0xFFE9ECF7), Color(0x00000000), Color(0xFF2457B8), Color(0xFFFFFFFF), Color(0xFF1F7A45), Color(0xFFCDEFD6))
val DarkAppColors = AppColors(Color(0xFF1C2026), Color(0x00000000), Color(0xFFADC6FF), Color(0xFF002E6A), Color(0xFF7DD9A0), Color(0xFF1E4A2D))
val BlackAppColors = DarkAppColors.copy(card = Color(0xFF1A1A1A), cardBorder = Color(0x00000000))

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
