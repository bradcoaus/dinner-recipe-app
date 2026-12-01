// Compose theme for the Dinner Recipes app
package com.dinnerrecipes.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Warm, inviting color palette for a cozy dinner app feel
private val Primary = Color(0xFFFF6B35) // Vibrant orange - warm and appetizing
private val OnPrimary = Color(0xFFFFFFFF)

private val Secondary = Color(0xFFE74C3C) // Reddish-orange accent
private val Tertiary = Color(0xFF2ECC71) // Fresh green for freshness

// Softer, warmer background tones that feel like a cozy kitchen
private val Background = Color(0xFFF8F5F0) // Warm cream - like parchment paper
private val OnBackground = Color(0xFF3D2B1A) // Deep warm brown
private val Surface = Color(0xFFFFFFFF)
private val OnSurface = Color(0xFF2C1810)

// Additional colors for a richer palette
private val CardBackground = Color(0xFFFFF9F5) // Slightly warmer card background
private val Divider = Color(0xFFE6E0D4) // Soft warm gray divider
private val Error = Color(0xFFB33939) // Warm red for errors

private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    secondary = Secondary,
    tertiary = Tertiary,
    background = Background,
    onBackground = OnBackground,
    surface = Surface,
    onSurface = OnSurface,
)

private val DarkColors = darkColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    secondary = Secondary,
    tertiary = Tertiary,
    background = Color(0xFF1A120B), // Deep warm brown for dark mode
    onBackground = Color(0xFFFFD4A3), // Warm cream text
    surface = Color(0xFF261C15),
    onSurface = Color(0xFFF8F5F0),
)

@Composable
fun DinnerRecipesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
