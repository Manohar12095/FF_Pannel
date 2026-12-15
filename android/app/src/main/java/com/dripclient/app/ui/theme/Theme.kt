package com.dripclient.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

// SansSerif until the Orbitron / Rajdhani TTFs are dropped into res/font/ (see docs/DECISIONS.md).
val DripDisplayFont: FontFamily = FontFamily.SansSerif
val DripBodyFont: FontFamily = FontFamily.SansSerif

val DripTypography = Typography(
    titleLarge = TextStyle(fontFamily = DripDisplayFont, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 0.5.sp),
    titleMedium = TextStyle(fontFamily = DripDisplayFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp),
    headlineSmall = TextStyle(fontFamily = DripDisplayFont, fontWeight = FontWeight.Bold, fontSize = 16.sp),
    labelLarge = TextStyle(fontFamily = DripBodyFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    bodyLarge = TextStyle(fontFamily = DripBodyFont, fontWeight = FontWeight.Medium, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = DripBodyFont, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    bodySmall = TextStyle(fontFamily = DripBodyFont, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

/** Accent selected in Display Customization; every component reads it from here. */
val LocalDripAccent = staticCompositionLocalOf { DripColors.NeonPurple }

/** Reduce motion: pulses off, animations 0 ms (docs/PRODUCT_SPEC.md 5.6). */
val LocalReduceMotion = staticCompositionLocalOf { false }

private val DripScheme = darkColorScheme(
    primary = DripColors.NeonPurple,
    onPrimary = DripColors.Black,
    background = DripColors.Black,
    onBackground = DripColors.TextPrimary,
    surface = DripColors.Surface,
    onSurface = DripColors.TextPrimary,
    surfaceVariant = DripColors.SurfaceRaised,
    onSurfaceVariant = DripColors.TextDim,
    outline = DripColors.Border,
    error = DripColors.Danger,
)

@Composable
fun DripTheme(
    accent: Color = DripColors.NeonPurple,
    reduceMotion: Boolean = false,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val baseDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDripAccent provides accent,
        LocalReduceMotion provides reduceMotion,
        LocalDensity provides Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * fontScale.coerceIn(0.85f, 1.3f),
        ),
    ) {
        MaterialTheme(
            colorScheme = DripScheme.copy(primary = accent, outline = DripColors.Border),
            typography = DripTypography,
            content = content,
        )
    }
}
