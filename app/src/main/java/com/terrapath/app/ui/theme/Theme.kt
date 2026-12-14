package com.terrapath.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TerraPathAmoledColorScheme = darkColorScheme(
    primary = TopoEmerald,
    onPrimary = AmoledBlack,
    primaryContainer = TopoEmeraldDark,
    onPrimaryContainer = TextPrimary,
    secondary = TrailAmber,
    onSecondary = AmoledBlack,
    tertiary = SkyWaterBlue,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianBorder,
    error = AlertCrimson,
    onError = AmoledBlack
)

@Composable
fun TerraPathTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TerraPathAmoledColorScheme,
        typography = TerraPathTypography,
        content = content
    )
}
