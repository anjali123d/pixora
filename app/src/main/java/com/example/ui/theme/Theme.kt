package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val PixoraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun pixoraLightScheme(accent: StudioAccent): ColorScheme = lightColorScheme(
    primary = accent.primaryLight,
    onPrimary = Color.White,
    primaryContainer = accent.primaryContainerLight,
    onPrimaryContainer = accent.onPrimaryContainerLight,
    secondary = accent.secondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEDD2),
    onSecondaryContainer = Color(0xFF472800),
    tertiary = Color(0xFF0E7490),
    onTertiary = Color.White,
    background = AlabasterBg,
    onBackground = ObsidianInk,
    surface = IvorySurface,
    onSurface = ObsidianInk,
    surfaceVariant = StoneSurfaceContainer,
    onSurfaceVariant = SlateInk,
    surfaceContainerLowest = IvorySurface,
    surfaceContainerLow = StoneSurfaceLow,
    surfaceContainer = StoneSurfaceContainer,
    surfaceContainerHigh = StoneSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD6CFC0),
    outline = MutedStone,
    outlineVariant = HairlineLight,
    error = StudioErrorLight,
    onError = Color.White
)

fun pixoraDarkScheme(accent: StudioAccent): ColorScheme = darkColorScheme(
    primary = accent.primaryDark,
    onPrimary = Color(0xFF0A1224),
    primaryContainer = accent.primaryContainerDark,
    onPrimaryContainer = accent.onPrimaryContainerDark,
    secondary = Color(0xFFF6B756),
    onSecondary = Color(0xFF2B1800),
    secondaryContainer = Color(0xFF4D3106),
    onSecondaryContainer = Color(0xFFFFE5BD),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    background = CharcoalBg,
    onBackground = WarmPaperInk,
    surface = GraphiteSurface,
    onSurface = WarmPaperInk,
    surfaceVariant = SlateSurfaceContainer,
    onSurfaceVariant = SilverInk,
    surfaceContainerLowest = Color(0xFF090A0D),
    surfaceContainerLow = SlateSurfaceLow,
    surfaceContainer = SlateSurfaceContainer,
    surfaceContainerHigh = SlateSurfaceHigh,
    surfaceContainerHighest = Color(0xFF353B4C),
    outline = DimSlate,
    outlineVariant = HairlineDark,
    error = StudioErrorDark,
    onError = Color(0xFF690005)
)

@Composable
fun PixoraTheme(
    themeMode: String = "system",
    accentKey: String = StudioAccent.COBALT.key,
    fontKey: String = UiFontPreference.STUDIO.key,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when {
        forceDark -> true
        themeMode == "dark" -> true
        themeMode == "light" -> false
        else -> isSystemInDarkTheme()
    }
    val accent = StudioAccent.fromKey(accentKey)
    val scheme = if (isDark) pixoraDarkScheme(accent) else pixoraLightScheme(accent)
    val typography = buildPixoraTypography(UiFontPreference.fromKey(fontKey))

    MaterialTheme(
        colorScheme = scheme,
        typography = typography,
        shapes = PixoraShapes,
        content = content
    )
}
