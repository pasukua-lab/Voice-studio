package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioTeal,
    onPrimary = StudioOnTeal,
    primaryContainer = StudioTealContainer,
    onPrimaryContainer = StudioOnTealContainer,
    secondary = StudioAmber,
    onSecondary = StudioOnAmber,
    secondaryContainer = StudioAmberContainer,
    onSecondaryContainer = StudioOnAmberContainer,
    tertiary = StudioSky,
    onTertiary = StudioOnSky,
    tertiaryContainer = StudioSkyContainer,
    onTertiaryContainer = StudioOnSkyContainer,
    background = StudioObsidian,
    onBackground = StudioInkLight,
    surface = StudioSlate,
    onSurface = StudioInkLight,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = StudioInkMuted,
    surfaceContainerLow = StudioSlate,
    surfaceContainer = StudioSurfaceHigh,
    surfaceContainerHigh = StudioSurfaceHighest,
    outline = StudioOutline,
    outlineVariant = StudioOutlineVariant,
    error = StudioErrorDark,
    onError = StudioOnErrorDark,
    errorContainer = StudioErrorContainerDark,
    onErrorContainer = StudioOnErrorContainerDark,
)

private val StudioLightColorScheme = lightColorScheme(
    primary = DaylightTeal,
    onPrimary = DaylightOnTeal,
    primaryContainer = DaylightTealContainer,
    onPrimaryContainer = DaylightOnTealContainer,
    secondary = DaylightAmber,
    onSecondary = DaylightOnAmber,
    secondaryContainer = DaylightAmberContainer,
    onSecondaryContainer = DaylightOnAmberContainer,
    tertiary = DaylightSky,
    onTertiary = DaylightOnSky,
    tertiaryContainer = DaylightSkyContainer,
    onTertiaryContainer = DaylightOnSkyContainer,
    background = DaylightBg,
    onBackground = DaylightInk,
    surface = DaylightSurface,
    onSurface = DaylightInk,
    surfaceVariant = DaylightSurfaceHigh,
    onSurfaceVariant = DaylightInkMuted,
    surfaceContainerLow = DaylightSurface,
    surfaceContainer = DaylightSurfaceHigh,
    surfaceContainerHigh = DaylightSurfaceHighest,
    outline = DaylightOutline,
    outlineVariant = DaylightOutlineVariant,
    error = DaylightError,
    onError = DaylightOnError,
    errorContainer = DaylightErrorContainer,
    onErrorContainer = DaylightOnErrorContainer,
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun VoiceStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content,
    )
}
