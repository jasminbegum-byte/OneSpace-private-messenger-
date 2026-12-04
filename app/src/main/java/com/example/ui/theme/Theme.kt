package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OneSpaceDarkColorScheme = darkColorScheme(
    primary = OneSpaceSkyBlue,
    onPrimary = OneSpaceNavyDeep,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = OneSpaceSkyVibrant,
    onSecondary = OneSpaceNavyDeep,
    secondaryContainer = OneSpaceNavyElevated,
    onSecondaryContainer = OneSpaceWhite,
    tertiary = StatusApproved,
    onTertiary = OneSpaceWhite,
    background = DarkBackground,
    onBackground = OneSpaceWhite,
    surface = DarkSurface,
    onSurface = OneSpaceWhite,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline,
    error = StatusRejected,
    onError = OneSpaceWhite
)

private val OneSpaceLightColorScheme = lightColorScheme(
    primary = OneSpaceNavy,
    onPrimary = OneSpaceWhite,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = OneSpaceSkyBlue,
    onSecondary = OneSpaceNavy,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = OneSpaceNavy,
    tertiary = StatusApproved,
    onTertiary = OneSpaceWhite,
    background = LightBackground,
    onBackground = OneSpaceNavy,
    surface = LightSurface,
    onSurface = OneSpaceNavy,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightOutline,
    error = StatusRejected,
    onError = OneSpaceWhite
)

val OneSpaceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OneSpaceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) OneSpaceDarkColorScheme else OneSpaceLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = OneSpaceTypography,
        shapes = OneSpaceShapes,
        content = content
    )
}
