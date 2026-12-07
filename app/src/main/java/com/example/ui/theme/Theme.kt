package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkBlueColors = darkColorScheme(
    primary = AzurePrimary,
    onPrimary = Color(0xFF03172E),
    primaryContainer = AzurePrimaryContainer,
    onPrimaryContainer = IceBlueInk,
    secondary = SapphireAccent,
    onSecondary = Color(0xFF031B2E),
    secondaryContainer = SapphireContainer,
    onSecondaryContainer = SapphireContent,
    tertiary = OliveSage,
    onTertiary = Color(0xFF06241B),
    tertiaryContainer = OliveSageContainer,
    onTertiaryContainer = OliveSageContent,
    error = TerracottaRose,
    onError = Color(0xFF38090C),
    errorContainer = TerracottaContainer,
    onErrorContainer = TerracottaContent,
    background = MidnightNavy,
    onBackground = IceBlueInk,
    surface = DeepNavySurface,
    onSurface = IceBlueInk,
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = MutedBlueInk,
    outline = NavyOutline,
    outlineVariant = Color(0xFF1F385C)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RedEvangelismoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkBlueColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
