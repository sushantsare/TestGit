@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.ui.text.ExperimentalTextApi::class)

package com.sushant.vidonevision.vision

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sushant.vidonevision.R

// Google Sans: body, labels, titles and all Hindi (has Devanagari). designer §43.2
private fun sans(w: Int) = Font(
    R.font.google_sans,
    weight = FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

val GoogleSans = FontFamily(sans(400), sans(500), sans(600), sans(700))

// Google Sans Flex: display and headline (Latin only).
private fun flex(w: Int, rond: Float) = Font(
    R.font.google_sans_flex,
    weight = FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.Setting("ROND", rond)),
)

val GoogleSansFlex = FontFamily(flex(400, 0f), flex(500, 0f), flex(600, 0f), flex(700, 0f))

// The one hero element per screen: Flex with full roundness.
val GoogleSansFlexRound = FontFamily(flex(400, 100f), flex(500, 100f), flex(600, 100f), flex(700, 100f))

val VType: Typography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = GoogleSansFlex),
        displayMedium = t.displayMedium.copy(fontFamily = GoogleSansFlex),
        displaySmall = t.displaySmall.copy(fontFamily = GoogleSansFlex),
        headlineLarge = t.headlineLarge.copy(fontFamily = GoogleSansFlex),
        headlineMedium = t.headlineMedium.copy(fontFamily = GoogleSansFlex),
        headlineSmall = t.headlineSmall.copy(fontFamily = GoogleSansFlex),
        titleLarge = t.titleLarge.copy(fontFamily = GoogleSans),
        titleMedium = t.titleMedium.copy(fontFamily = GoogleSans),
        titleSmall = t.titleSmall.copy(fontFamily = GoogleSans),
        bodyLarge = t.bodyLarge.copy(fontFamily = GoogleSans),
        bodyMedium = t.bodyMedium.copy(fontFamily = GoogleSans),
        bodySmall = t.bodySmall.copy(fontFamily = GoogleSans),
        labelLarge = t.labelLarge.copy(fontFamily = GoogleSans),
        labelMedium = t.labelMedium.copy(fontFamily = GoogleSans),
        labelSmall = t.labelSmall.copy(fontFamily = GoogleSans),
        displayLargeEmphasized = t.displayLargeEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.Bold),
        displayMediumEmphasized = t.displayMediumEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.Bold),
        displaySmallEmphasized = t.displaySmallEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.Bold),
        headlineLargeEmphasized = t.headlineLargeEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.SemiBold),
        headlineMediumEmphasized = t.headlineMediumEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.SemiBold),
        headlineSmallEmphasized = t.headlineSmallEmphasized.copy(fontFamily = GoogleSansFlexRound, fontWeight = FontWeight.SemiBold),
        titleLargeEmphasized = t.titleLargeEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        titleMediumEmphasized = t.titleMediumEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        titleSmallEmphasized = t.titleSmallEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        bodyLargeEmphasized = t.bodyLargeEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.Medium),
        bodyMediumEmphasized = t.bodyMediumEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.Medium),
        bodySmallEmphasized = t.bodySmallEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.Medium),
        labelLargeEmphasized = t.labelLargeEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        labelMediumEmphasized = t.labelMediumEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
        labelSmallEmphasized = t.labelSmallEmphasized.copy(fontFamily = GoogleSans, fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun VisionTheme(variant: Variant = Variant.TONAL_SPOT, dark: Boolean = false, black: Boolean = false, content: @Composable () -> Unit) {
    val base = schemeFor(variant, dark)
    val scheme = if (dark && black) base.pureBlack() else base
    MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), typography = VType) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}

// ---- Device frame for mockups: real status bar height on top, gesture pill at the bottom (designer §35) ----
val StatusH = 32.dp
val GestureH = 24.dp
val TopInsets = WindowInsets(top = StatusH)
val BottomInsets = WindowInsets(bottom = GestureH)
val BothInsets = WindowInsets(top = StatusH, bottom = GestureH)

@Composable
fun Phone(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        content()
        StatusBar(Modifier.align(Alignment.TopCenter))
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).width(108.dp).height(4.dp)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f), CircleShape),
        )
    }
}

@Composable
fun StatusBar(modifier: Modifier = Modifier, onColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        modifier.fillMaxWidth().height(StatusH).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("10:24", style = MaterialTheme.typography.labelLarge, color = onColor)
        Spacer(Modifier.weight(1f))
        listOf(R.drawable.ic_signal_cellular_alt, R.drawable.ic_wifi, R.drawable.ic_battery_full).forEach {
            Icon(painterResource(it), null, Modifier.size(16.dp), tint = onColor)
        }
    }
}
