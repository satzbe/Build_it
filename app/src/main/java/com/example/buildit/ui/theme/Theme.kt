package com.example.buildit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Every role is set. Any role left out falls back to Material's own purple.
private val LightColorScheme = lightColorScheme(
    primary = BrickRed,
    onPrimary = RiceWhite,
    primaryContainer = Color(0xFFFFE7B0),
    onPrimaryContainer = DarkBrown,
    inversePrimary = BrickRedLight,
    secondary = Turmeric,
    onSecondary = DarkBrown,
    secondaryContainer = Color(0xFFFFDC8A),
    onSecondaryContainer = DarkBrown,
    tertiary = DarkBrown,
    onTertiary = RiceWhite,
    tertiaryContainer = Clay,
    onTertiaryContainer = DarkBrown,
    background = RiceWhite,
    onBackground = DarkBrown,
    surface = RiceSurface,
    onSurface = DarkBrown,
    surfaceVariant = Color(0xFFF0E4D3),
    onSurfaceVariant = Color(0xFF5A4036),
    surfaceTint = BrickRed,
    inverseSurface = DarkBrown,
    inverseOnSurface = RiceWhite,
    outline = Color(0xFF8A7064),
    outlineVariant = Clay,
    surfaceBright = RiceSurface,
    surfaceDim = Clay,
    surfaceContainerLowest = RiceSurface,
    surfaceContainerLow = RiceSurface,
    surfaceContainer = Color(0xFFF3EADB),
    surfaceContainerHigh = Color(0xFFF0E4D3),
    surfaceContainerHighest = Color(0xFFEBDCC8)
)

private val DarkColorScheme = darkColorScheme(
    primary = BrickRedLight,
    onPrimary = DeepBrown,
    primaryContainer = Color(0xFF5A2A1C),
    onPrimaryContainer = RiceWhite,
    inversePrimary = BrickRed,
    secondary = Turmeric,
    onSecondary = DarkBrown,
    secondaryContainer = Color(0xFF6B4A12),
    onSecondaryContainer = RiceWhite,
    tertiary = Clay,
    onTertiary = DarkBrown,
    tertiaryContainer = Color(0xFF4A342A),
    onTertiaryContainer = RiceWhite,
    background = DeepBrown,
    onBackground = RiceWhite,
    surface = Color(0xFF24110B),
    onSurface = RiceWhite,
    surfaceVariant = Color(0xFF3A2219),
    onSurfaceVariant = Color(0xFFD9C5B5),
    surfaceTint = BrickRedLight,
    inverseSurface = RiceWhite,
    inverseOnSurface = DarkBrown,
    outline = Color(0xFFA58A7C),
    outlineVariant = Color(0xFF4A342A),
    surfaceBright = Color(0xFF3A2219),
    surfaceDim = DeepBrown,
    surfaceContainerLowest = DeepBrown,
    surfaceContainerLow = Color(0xFF24110B),
    surfaceContainer = Color(0xFF2E1810),
    surfaceContainerHigh = Color(0xFF3A2219),
    surfaceContainerHighest = Color(0xFF452A20)
)

@Composable
fun BuildItTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
