package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HECoreDarkColorScheme = darkColorScheme(
    primary = SafetyOrange,
    onPrimary = TextOnOrange,
    primaryContainer = OrangeContainer,
    onPrimaryContainer = SafetyOrangeBright,
    secondary = SafetyOrangeBright,
    onSecondary = TextOnOrange,
    secondaryContainer = SlateSurfaceVariant,
    onSecondaryContainer = TextPrimary,
    tertiary = StockGoodGreen,
    onTertiary = TextOnOrange,
    tertiaryContainer = StockGoodContainer,
    onTertiaryContainer = StockGoodGreen,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = SlateSurfaceVariant,
    surfaceContainerHigh = GraphiteSurfaceHigh,
    surfaceContainerHighest = StrongBorder,
    outline = HairlineBorder,
    outlineVariant = StrongBorder,
    error = ErrorRed,
    onError = TextPrimary,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorRed,
)

private val HECoreShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

@Composable
fun HECoreTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = HECoreDarkColorScheme,
        typography = HECoreTypography,
        shapes = HECoreShapes,
        content = content,
    )
}
