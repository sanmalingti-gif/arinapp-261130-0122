package com.arin.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightScheme = lightColorScheme(
    primary = InkBlue,
    onPrimary = SurfaceLight,
    secondary = Clay,
    background = Sand,
    onBackground = InkBlue,
    surface = SurfaceLight,
    onSurface = InkBlue,
    error = Danger
)

private val DarkScheme = darkColorScheme(
    primary = InkBlueLight,
    onPrimary = SurfaceDark,
    secondary = Clay,
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    error = Danger
)

@Composable
fun ArinTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = ArinTypography,
        content = content
    )
}
