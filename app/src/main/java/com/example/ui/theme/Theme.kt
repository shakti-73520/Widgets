package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AtelierColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = ObsidianDeep,
    primaryContainer = ChampagneGoldMuted,
    onPrimaryContainer = ParchmentInk,
    secondary = EmberAccent,
    onSecondary = ParchmentInk,
    secondaryContainer = ObsidianCardElevated,
    onSecondaryContainer = ChampagneGoldBright,
    tertiary = EmeraldSignal,
    onTertiary = ObsidianDeep,
    background = ObsidianDeep,
    onBackground = ParchmentInk,
    surface = ObsidianSurface,
    onSurface = ParchmentInk,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SlateInk,
    outline = ObsidianStroke,
    outlineVariant = ObsidianCardElevated
)

@Composable
fun AtelierWidgetsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AtelierColorScheme,
        typography = Typography,
        content = content
    )
}
