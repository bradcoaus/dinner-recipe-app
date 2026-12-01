// Warm, clean Compose theme for the Dinner Recipes app
package com.dinnerrecipes.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dinnerrecipes.R

// ---- Warm palette ----
private val Primary = Color(0xFFD9542B)        // terracotta / paprika
private val OnPrimary = Color(0xFFFFFFFF)
private val PrimaryContainer = Color(0xFFFBE3D6)
private val OnPrimaryContainer = Color(0xFF7A2E12)

private val Secondary = Color(0xFF4F6B4A)      // sage / olive
private val OnSecondary = Color(0xFFFFFFFF)
private val SecondaryContainer = Color(0xFFE3EBDD)
private val OnSecondaryContainer = Color(0xFF2F4030)

private val Tertiary = Color(0xFFE8A33D)       // golden
private val OnTertiary = Color(0xFF3A2A00)

private val Background = Color(0xFFFBF6EF)     // warm cream
private val OnBackground = Color(0xFF2E211A)   // espresso
private val Surface = Color(0xFFFFFFFF)
private val OnSurface = Color(0xFF2E211A)
private val SurfaceVariant = Color(0xFFF1E9DE)
private val OnSurfaceVariant = Color(0xFF6B5B4E)
private val Outline = Color(0xFFD8CCBE)

private val Error = Color(0xFFB3261E)
private val ErrorContainer = Color(0xFFF9DEDC)
private val OnErrorContainer = Color(0xFF410E0B)

private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    background = Background,
    onBackground = OnBackground,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = OnSurfaceVariant,
    outline = Outline,
    error = Error,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF08A63),
    onPrimary = Color(0xFF4A1B08),
    primaryContainer = Color(0xFF5C2A14),
    onPrimaryContainer = Color(0xFFFBE3D6),
    secondary = Color(0xFFAFC5A6),
    onSecondary = Color(0xFF1B2A18),
    secondaryContainer = Color(0xFF33402E),
    onSecondaryContainer = Color(0xFFE3EBDD),
    tertiary = Color(0xFFF0C070),
    onTertiary = Color(0xFF3A2A00),
    background = Color(0xFF17110D),
    onBackground = Color(0xFFF1E6DC),
    surface = Color(0xFF211A15),
    onSurface = Color(0xFFF1E6DC),
    surfaceVariant = Color(0xFF352B24),
    onSurfaceVariant = Color(0xFFD8CCBE),
    outline = Color(0xFF5A4C42),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

// Editorial serif for headings, clean sans for body
private val Serif = FontFamily.Serif
private val Sans = FontFamily.SansSerif

private val AppTypography = Typography(
    displaySmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp),
    headlineSmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 29.sp),
    titleLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp),
)

// Rounded, friendly font for the Today page (bold for readability)
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private val Nunito = FontFamily(
    Font(
        R.font.nunito,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        R.font.nunito,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        R.font.nunito,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

private fun Typography.rounded(family: FontFamily): Typography = copy(
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
)

val RoundedTypography: Typography = AppTypography.rounded(Nunito)

@Composable
fun DinnerRecipesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}