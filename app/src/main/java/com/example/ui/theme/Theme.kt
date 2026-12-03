package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.local.ThemeMode

private val SeptisDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = IvoryWhite,
    primaryContainer = ElevatedNavy,
    onPrimaryContainer = CyberCyan,
    secondary = CyberCyan,
    onSecondary = ObsidianBlack,
    secondaryContainer = Color(0xFF0E2A47),
    onSecondaryContainer = CyberCyan,
    tertiary = RoyalGold,
    onTertiary = ObsidianBlack,
    tertiaryContainer = Color(0xFF2B230B),
    onTertiaryContainer = LuminousGold,
    background = DeepRoyalNavy,
    onBackground = IvoryWhite,
    surface = MidnightNavy,
    onSurface = IvoryWhite,
    surfaceVariant = ElevatedNavy,
    onSurfaceVariant = SlateSilver,
    outline = NavyOutline,
    error = CrimsonAlert,
    onError = IvoryWhite
)

private val SeptisLightColorScheme = lightColorScheme(
    primary = LightBluePrimary,
    onPrimary = FrostSurface,
    primaryContainer = SoftIceContainer,
    onPrimaryContainer = LightNavyInk,
    secondary = LightCyanSecondary,
    onSecondary = FrostSurface,
    secondaryContainer = Color(0xFFD9F3F8),
    onSecondaryContainer = Color(0xFF064E63),
    tertiary = LightGoldAccent,
    onTertiary = FrostSurface,
    tertiaryContainer = Color(0xFFFAF0D1),
    onTertiaryContainer = Color(0xFF5C4308),
    background = PearlBackground,
    onBackground = LightNavyInk,
    surface = FrostSurface,
    onSurface = LightNavyInk,
    surfaceVariant = SoftIceContainer,
    onSurfaceVariant = LightMutedInk,
    outline = Color(0xFFC5D2EA),
    error = CrimsonAlert,
    onError = FrostSurface
)

private val SeptisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SeptisTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (isDark) SeptisDarkColorScheme else SeptisLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SeptisTypography,
        shapes = SeptisShapes,
        content = content
    )
}
