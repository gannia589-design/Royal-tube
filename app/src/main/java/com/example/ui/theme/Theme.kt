package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val RoyalDarkColorScheme = darkColorScheme(
    primary = RoyalGold,
    onPrimary = OnRoyalGold,
    primaryContainer = RoyalGoldContainer,
    onPrimaryContainer = RoyalGoldBright,
    secondary = RoyalCrimson,
    onSecondary = Color.White,
    secondaryContainer = RoyalCrimsonContainer,
    onSecondaryContainer = RoyalCrimsonBright,
    tertiary = RoyalEmerald,
    onTertiary = Color.Black,
    background = ObsidianVoid,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = IvoryMuted,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = Color(0xFF2D2D3F),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF222230),
    error = RoyalCrimsonBright,
    onError = Color.Black
)

private val RoyalLightColorScheme = lightColorScheme(
    primary = LightGoldPrimary,
    onPrimary = Color.White,
    primaryContainer = LightGoldContainer,
    onPrimaryContainer = Color(0xFF332600),
    secondary = RoyalCrimson,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCE5),
    onSecondaryContainer = Color(0xFF4A071A),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightCard,
    onSurfaceVariant = LightMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightCanvas,
    surfaceContainer = LightCard,
    surfaceContainerHigh = LightCardHigh,
    surfaceContainerHighest = Color(0xFFDDD7C8),
    outline = LightOutline,
    outlineVariant = Color(0xFFE7E2D7),
    error = Color(0xFFBA1A1A),
    onError = Color.White
)

val RoyalTubeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RoyalTubeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RoyalDarkColorScheme else RoyalLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RoyalTubeTypography,
        shapes = RoyalTubeShapes,
        content = content
    )
}
