package com.wavepulse.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.wavepulse.music.model.DynamicThemeColors

@Composable
fun WavePulseTheme(
    dynamicColors: DynamicThemeColors = DynamicThemeColors(),
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = Color.White,
        onPrimary = dynamicColors.backgroundBottom,
        secondary = dynamicColors.primary,
        onSecondary = Color.White,
        tertiary = dynamicColors.tertiary,
        background = dynamicColors.backgroundBottom,
        onBackground = Color.White,
        surface = dynamicColors.backgroundMid,
        onSurface = Color.White,
        surfaceVariant = Color.White.copy(alpha = 0.12f),
        onSurfaceVariant = Color.White.copy(alpha = 0.78f)
    )

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
