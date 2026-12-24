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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = LuminousTeal,
    onPrimary = OnLuminousTeal,
    primaryContainer = LuminousTealContainer,
    onPrimaryContainer = LuminousTeal,
    secondary = ElectricSky,
    onSecondary = OnElectricSky,
    secondaryContainer = ElectricSkyContainer,
    onSecondaryContainer = ElectricSky,
    tertiary = WarmAmber,
    onTertiary = Color(0xFF281A00),
    tertiaryContainer = WarmAmberContainer,
    onTertiaryContainer = WarmAmber,
    background = ObsidianCanvas,
    onBackground = DarkInk,
    surface = ObsidianSurface,
    onSurface = DarkInk,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF263649),
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1A2635),
    error = CoralError,
    onError = Color(0xFF32050F),
    errorContainer = CoralErrorContainer,
    onErrorContainer = CoralError,
)

private val LightColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = DeepTealContainer,
    onPrimaryContainer = OnDeepTealContainer,
    secondary = OceanBlue,
    onSecondary = Color.White,
    secondaryContainer = OceanBlueContainer,
    onSecondaryContainer = OnOceanBlueContainer,
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = PorcelainCanvas,
    onBackground = LightInk,
    surface = PorcelainSurface,
    onSurface = LightInk,
    surfaceVariant = PorcelainSurfaceHigh,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PorcelainCanvas,
    surfaceContainer = PorcelainSurfaceHigh,
    surfaceContainerHigh = PorcelainSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD3DFEA),
    outline = PorcelainBorder,
    outlineVariant = Color(0xFFE1E9F0),
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D),
)

val SmartBotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SmartBotTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SmartBotTypography,
        shapes = SmartBotShapes,
        content = content,
    )
}
