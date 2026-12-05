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

private val LightColorScheme = lightColorScheme(
    primary = EspressoDark,
    onPrimary = LatteSurface,
    primaryContainer = CremaContainer,
    onPrimaryContainer = EspressoDark,
    secondary = CremaGold,
    onSecondary = Color.White,
    secondaryContainer = LatteSurfaceVariant,
    onSecondaryContainer = EspressoDark,
    tertiary = SageGreen,
    onTertiary = Color.White,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = Color(0xFF0E3D27),
    background = LatteBackground,
    onBackground = EspressoInk,
    surface = LatteSurface,
    onSurface = EspressoInk,
    surfaceVariant = LatteSurfaceVariant,
    onSurfaceVariant = EspressoMuted,
    outline = WarmOutline,
    outlineVariant = Color(0xFFE6DACF),
    error = TerracottaRed,
    onError = Color.White,
    errorContainer = TerracottaContainer,
    onErrorContainer = Color(0xFF5D130E)
)

private val DarkColorScheme = darkColorScheme(
    primary = CremaLight,
    onPrimary = EspressoDark,
    primaryContainer = EspressoMedium,
    onPrimaryContainer = DarkCremaInk,
    secondary = CremaGold,
    onSecondary = EspressoDark,
    secondaryContainer = DarkRoastSurfaceVariant,
    onSecondaryContainer = DarkCremaInk,
    tertiary = SageDark,
    onTertiary = Color(0xFF092A1B),
    tertiaryContainer = SageDarkContainer,
    onTertiaryContainer = Color(0xFFBFF0D8),
    background = DarkRoastBackground,
    onBackground = DarkCremaInk,
    surface = DarkRoastSurface,
    onSurface = DarkCremaInk,
    surfaceVariant = DarkRoastSurfaceVariant,
    onSurfaceVariant = DarkMutedInk,
    outline = DarkOutline,
    outlineVariant = Color(0xFF3A2A21),
    error = TerracottaDark,
    onError = Color(0xFF470C08),
    errorContainer = TerracottaDarkContainer,
    onErrorContainer = Color(0xFFFCD8D5)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CappuccinoClockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
