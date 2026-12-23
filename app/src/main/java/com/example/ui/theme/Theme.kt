package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AgriLightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = Color.White,
    primaryContainer = ForestContainer,
    onPrimaryContainer = OnForestContainer,
    secondary = HarvestGold,
    onSecondary = Color.White,
    secondaryContainer = HarvestGoldContainer,
    onSecondaryContainer = OnHarvestGoldContainer,
    tertiary = TerracottaRisk,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = CanvasIvory,
    onBackground = InkDark,
    surface = SurfaceWhite,
    onSurface = InkDark,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkMuted,
    outline = SurfaceCardBorder,
    outlineVariant = Color(0xFFE7ECE2),
    error = NegativeCrimson,
    onError = Color.White,
    errorContainer = TerracottaContainer,
    onErrorContainer = OnTerracottaContainer
)

private val AgriDarkColorScheme = darkColorScheme(
    primary = DarkForestPrimary,
    onPrimary = DarkOnForest,
    primaryContainer = DarkForestContainer,
    onPrimaryContainer = Color(0xFFCCF5DF),
    secondary = DarkHarvestGold,
    onSecondary = Color(0xFF2B1C00),
    secondaryContainer = DarkHarvestContainer,
    onSecondaryContainer = Color(0xFFFFE4A3),
    tertiary = DarkTerracotta,
    onTertiary = Color(0xFF420D05),
    tertiaryContainer = DarkTerracottaContainer,
    onTertiaryContainer = Color(0xFFFFDAD2),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkBorder,
    outlineVariant = Color(0xFF1E3026),
    error = DarkTerracotta,
    onError = Color(0xFF420D05),
    errorContainer = DarkTerracottaContainer,
    onErrorContainer = Color(0xFFFFDAD2)
)

val AgriShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AgriMarketTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AgriDarkColorScheme else AgriLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AgriTypography,
        shapes = AgriShapes,
        content = content
    )
}
