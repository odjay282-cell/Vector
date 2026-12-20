package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorTokenDivider = androidx.compose.ui.graphics.Color(0xFF1F2B42)

private val ApexDarkColorScheme = darkColorScheme(
    primary = ApexCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ApexCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = RacingRed,
    onSecondary = TextPrimary,
    secondaryContainer = SlateCardHigh,
    onSecondaryContainer = TextPrimary,
    tertiary = PodiumAmber,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardHigh,
    outline = HairlineBorder,
    outlineVariant = ColorTokenDivider,
    error = RacingRed,
    onError = TextPrimary
)

private val ApexShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ApexDriveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = ApexTypography,
        shapes = ApexShapes,
        content = content
    )
}
