package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CosmicDarkColorScheme = darkColorScheme(
    primary = TmRoyalBlue,
    onPrimary = Color.White,
    primaryContainer = TmDeepBlue,
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = InfinityViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1F5E),
    onSecondaryContainer = Color(0xFFE9DDFF),
    tertiary = ChampionGold,
    onTertiary = Color(0xFF1A1200),
    tertiaryContainer = Color(0xFF3E2A04),
    onTertiaryContainer = Color(0xFFFFE6A8),
    background = CosmicVoid,
    onBackground = TextPrimary,
    surface = CosmicNavy,
    onSurface = TextPrimary,
    surfaceVariant = CosmicSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = CosmicVoid,
    surfaceContainerLow = CosmicNavy,
    surfaceContainer = CosmicSurface,
    surfaceContainerHigh = CosmicSurfaceHigh,
    surfaceContainerHighest = Color(0xFF232E54),
    outline = CosmicBorder,
    outlineVariant = Color(0xFF1E284A),
    error = AlertCrimson,
    onError = Color.White,
    errorContainer = Color(0xFF4C1118),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TmProClubsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CosmicDarkColorScheme,
        typography = Typography,
        shapes = AppShapes
    ) {
        ProvideTextStyle(value = Typography.bodyLarge, content = content)
    }
}
