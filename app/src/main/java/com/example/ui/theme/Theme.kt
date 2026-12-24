package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CmStudioDarkScheme = darkColorScheme(
    primary = ElectricAmber,
    onPrimary = OnAmber,
    primaryContainer = ElectricAmberDim,
    onPrimaryContainer = TextPrimary,
    secondary = StudioTeal,
    onSecondary = OnTeal,
    secondaryContainer = StudioTealDim,
    onSecondaryContainer = TextPrimary,
    tertiary = LogDrumViolet,
    onTertiary = TextPrimary,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioPanel,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioPanel,
    surfaceContainerHigh = StudioElevated,
    surfaceContainerHighest = StudioBorder,
    outline = StudioBorder,
    outlineVariant = StudioBorderLight,
    error = RecordRed,
    onError = TextPrimary
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun CmStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CmStudioDarkScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
