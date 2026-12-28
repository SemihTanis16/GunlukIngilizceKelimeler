package com.oxford3000.daily.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Editorial warm paper & deep teal language-learning palette
val TealPrimaryLight = Color(0xFF0F766E)
val TealContainerLight = Color(0xFFE6F4F1)
val PaperBgLight = Color(0xFFFAF8F4)
val CardSurfaceLight = Color(0xFFFFFFFF)
val SubtleSurfaceLight = Color(0xFFF3EFE6)
val InkTextLight = Color(0xFF1C1917)
val MutedTextLight = Color(0xFF57534E)
val WarmBorderLight = Color(0xFFE4DDD0)

val TealPrimaryDark = Color(0xFF2DD4BF)
val TealContainerDark = Color(0xFF153835)
val PaperBgDark = Color(0xFF141413)
val CardSurfaceDark = Color(0xFF1E1D1B)
val SubtleSurfaceDark = Color(0xFF272522)
val InkTextDark = Color(0xFFF5F3EE)
val MutedTextDark = Color(0xFFA8A29E)
val WarmBorderDark = Color(0xFF35322C)

val SuccessGreenLight = Color(0xFF15803D)
val SuccessGreenSoftLight = Color(0xFFE8F6ED)
val SuccessGreenDark = Color(0xFF4ADE80)
val SuccessGreenSoftDark = Color(0xFF173123)

val WarningAmberLight = Color(0xFFB45309)
val WarningAmberSoftLight = Color(0xFFFEF3C7)
val WarningAmberDark = Color(0xFFFBBF24)
val WarningAmberSoftDark = Color(0xFF382C13)

val ErrorRedLight = Color(0xFFB91C1C)
val ErrorRedSoftLight = Color(0xFFFEE2E2)
val ErrorRedDark = Color(0xFFF87171)
val ErrorRedSoftDark = Color(0xFF3A1B1B)

private val LightColors = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = TealPrimaryLight,
    secondary = Color(0xFF44403C),
    onSecondary = Color.White,
    secondaryContainer = SubtleSurfaceLight,
    onSecondaryContainer = InkTextLight,
    background = PaperBgLight,
    onBackground = InkTextLight,
    surface = CardSurfaceLight,
    onSurface = InkTextLight,
    surfaceVariant = SubtleSurfaceLight,
    onSurfaceVariant = MutedTextLight,
    outline = WarmBorderLight,
    outlineVariant = WarmBorderLight,
    error = ErrorRedLight,
    errorContainer = ErrorRedSoftLight
)

private val DarkColors = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = Color(0xFF0A2421),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = TealPrimaryDark,
    secondary = Color(0xFFD6D3D1),
    onSecondary = Color(0xFF1C1917),
    secondaryContainer = SubtleSurfaceDark,
    onSecondaryContainer = InkTextDark,
    background = PaperBgDark,
    onBackground = InkTextDark,
    surface = CardSurfaceDark,
    onSurface = InkTextDark,
    surfaceVariant = SubtleSurfaceDark,
    onSurfaceVariant = MutedTextDark,
    outline = WarmBorderDark,
    outlineVariant = WarmBorderDark,
    error = ErrorRedDark,
    errorContainer = ErrorRedSoftDark
)

@Composable
fun Oxford3000Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
