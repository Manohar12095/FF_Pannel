package com.dripclient.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// TODO(phase 1): replace with Orbitron / Rajdhani once the TTFs are in res/font/ (see docs/DESIGN_SYSTEM.md).
val DripDisplayFont: FontFamily = FontFamily.SansSerif
val DripBodyFont: FontFamily = FontFamily.SansSerif

val DripTypography = Typography(
    titleMedium = TextStyle(fontFamily = DripDisplayFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp),
    labelLarge = TextStyle(fontFamily = DripBodyFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    bodyMedium = TextStyle(fontFamily = DripBodyFont, fontWeight = FontWeight.Medium, fontSize = 13.sp),
    bodySmall = TextStyle(fontFamily = DripBodyFont, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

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
fun DripTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DripScheme, typography = DripTypography, content = content)
}
