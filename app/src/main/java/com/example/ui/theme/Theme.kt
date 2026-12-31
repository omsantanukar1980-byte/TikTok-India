package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val PulseDarkColorScheme = darkColorScheme(
    primary = PulseCoral,
    onPrimary = Color.White,
    primaryContainer = PulseCoralContainer,
    onPrimaryContainer = PulseOnCoralContainer,
    secondary = PulseCyan,
    onSecondary = PulseVoidBlack,
    secondaryContainer = PulseCyanContainer,
    onSecondaryContainer = PulseOnCyanContainer,
    tertiary = PulseAmber,
    onTertiary = PulseVoidBlack,
    tertiaryContainer = PulseAmberContainer,
    onTertiaryContainer = Color(0xFFFFE4B5),
    background = PulseVoidBlack,
    onBackground = PulseTextPrimary,
    surface = PulseSurfaceDark,
    onSurface = PulseTextPrimary,
    surfaceVariant = PulseSurfaceElevated,
    onSurfaceVariant = PulseTextSecondary,
    surfaceContainerLowest = PulseVoidBlack,
    surfaceContainerLow = PulseSurfaceDark,
    surfaceContainer = PulseSurfaceElevated,
    surfaceContainerHigh = PulseSurfaceHighest,
    outline = PulseOutline,
    outlineVariant = PulseOutlineVariant,
    error = PulseError,
    onError = Color.White,
    errorContainer = PulseErrorContainer,
    onErrorContainer = Color(0xFFFFD6DB)
)

private val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulseReelTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PulseDarkColorScheme,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content
    )
}
