package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.tuneatlas.domain.model.ThemeMode

private val TuneAtlasDarkColorScheme = darkColorScheme(
    primary = StudioGold,
    onPrimary = StudioOnGold,
    primaryContainer = StudioGoldContainer,
    onPrimaryContainer = StudioOnGoldContainer,
    secondary = StudioTeal,
    onSecondary = StudioOnTeal,
    secondaryContainer = StudioTealContainer,
    onSecondaryContainer = StudioOnTealContainer,
    tertiary = StudioTerracotta,
    background = StudioDarkBg,
    onBackground = StudioDarkText,
    surface = StudioDarkSurface,
    onSurface = StudioDarkText,
    surfaceVariant = StudioDarkSurfaceVar,
    onSurfaceVariant = StudioDarkTextMuted,
    outline = StudioDarkOutline,
    error = HealthAlert
)

private val TuneAtlasLightColorScheme = lightColorScheme(
    primary = ArchivalCopper,
    onPrimary = ArchivalOnCopper,
    primaryContainer = ArchivalCopperContainer,
    onPrimaryContainer = ArchivalOnCopperContainer,
    secondary = ArchivalTeal,
    onSecondary = ArchivalOnTeal,
    secondaryContainer = ArchivalTealContainer,
    onSecondaryContainer = ArchivalOnTealContainer,
    background = ArchivalLightBg,
    onBackground = ArchivalLightText,
    surface = ArchivalLightSurface,
    onSurface = ArchivalLightText,
    surfaceVariant = ArchivalLightSurfaceVar,
    onSurfaceVariant = ArchivalLightTextMuted,
    outline = ArchivalLightOutline,
    error = HealthAlert
)

val TuneAtlasShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun TuneAtlasTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    usePersianTypography: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (isDark) TuneAtlasDarkColorScheme else TuneAtlasLightColorScheme,
        typography = createTuneAtlasTypography(usePersianTypography),
        shapes = TuneAtlasShapes,
        content = content
    )
}
