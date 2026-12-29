package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = StrikeGreen,
    onPrimary = TacticalObsidian,
    primaryContainer = StrikeGreenDark,
    onPrimaryContainer = TextPrimary,
    secondary = CoinGold,
    onSecondary = TacticalObsidian,
    secondaryContainer = TacticalSurfaceVariant,
    onSecondaryContainer = TextPrimary,
    tertiary = TacticalCyan,
    onTertiary = TacticalObsidian,
    background = TacticalObsidian,
    onBackground = TextPrimary,
    surface = TacticalSlate,
    onSurface = TextPrimary,
    surfaceVariant = TacticalSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    error = TacticalRed,
    onError = TextPrimary,
    outline = TacticalBorder
)

val StrikeCamShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun StrikeCamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = StrikeCamTypography,
        shapes = StrikeCamShapes,
        content = content
    )
}
