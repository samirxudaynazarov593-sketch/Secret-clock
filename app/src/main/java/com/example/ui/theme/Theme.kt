package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = OnChampagneGold,
    primaryContainer = ChampagneGoldContainer,
    onPrimaryContainer = ChampagneGold,
    secondary = SlateTeal,
    onSecondary = OnSlateTeal,
    secondaryContainer = SlateTealContainer,
    onSecondaryContainer = SlateTeal,
    tertiary = SlateTeal,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    error = CrimsonAlert,
    errorContainer = CrimsonAlertContainer,
    onErrorContainer = IvoryText
)

private val LightColorScheme = lightColorScheme(
    primary = DeepBronze,
    onPrimary = PearlSurface,
    primaryContainer = DeepBronzeContainer,
    onPrimaryContainer = DeepInk,
    secondary = DeepTeal,
    onSecondary = PearlSurface,
    background = PearlBg,
    onBackground = DeepInk,
    surface = PearlSurface,
    onSurface = DeepInk,
    surfaceVariant = PearlSurfaceHigh,
    onSurfaceVariant = MutedInk,
    error = CrimsonAlert
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SecretClockTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
