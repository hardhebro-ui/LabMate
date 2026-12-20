package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class LabSemanticColors(
    val timerActive: Color,
    val timerStop: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val cardBorder: Color,
    val subtleDivider: Color,
    val successBadgeBg: Color,
    val successBadgeFg: Color,
    val isDark: Boolean,
)

private val LightLabSemanticColors = LabSemanticColors(
    timerActive = TimerRunningLight,
    timerStop = TimerStopLight,
    heroGradientStart = TimerGlowStartLight,
    heroGradientEnd = TimerGlowEndLight,
    cardBorder = LabLightOutlineVariant,
    subtleDivider = LabLightOutlineVariant,
    successBadgeBg = LabTealSecondaryContainer,
    successBadgeFg = LabTealOnSecondaryContainer,
    isDark = false,
)

private val DarkLabSemanticColors = LabSemanticColors(
    timerActive = TimerRunningDark,
    timerStop = TimerStopDark,
    heroGradientStart = TimerGlowStartDark,
    heroGradientEnd = TimerGlowEndDark,
    cardBorder = LabDarkOutlineVariant,
    subtleDivider = LabDarkOutlineVariant,
    successBadgeBg = LabDarkSecondaryContainer,
    successBadgeFg = LabDarkOnSecondaryContainer,
    isDark = true,
)

val LocalLabColors = staticCompositionLocalOf { LightLabSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = LabDarkPrimary,
    onPrimary = LabDarkOnPrimary,
    primaryContainer = LabDarkPrimaryContainer,
    onPrimaryContainer = LabDarkOnPrimaryContainer,
    secondary = LabDarkSecondary,
    onSecondary = LabDarkOnSecondary,
    secondaryContainer = LabDarkSecondaryContainer,
    onSecondaryContainer = LabDarkOnSecondaryContainer,
    tertiary = LabDarkTertiary,
    onTertiary = LabDarkOnTertiary,
    tertiaryContainer = LabDarkTertiaryContainer,
    onTertiaryContainer = LabDarkOnTertiaryContainer,
    error = LabDarkError,
    onError = LabDarkOnError,
    errorContainer = LabDarkErrorContainer,
    onErrorContainer = LabDarkOnErrorContainer,
    background = LabDarkBackground,
    onBackground = LabDarkOnBackground,
    surface = LabDarkSurface,
    onSurface = LabDarkOnSurface,
    surfaceVariant = LabDarkSurfaceVariant,
    onSurfaceVariant = LabDarkOnSurfaceVariant,
    surfaceContainerLowest = LabDarkSurfaceContainerLowest,
    surfaceContainerLow = LabDarkSurfaceContainerLow,
    surfaceContainer = LabDarkSurfaceContainer,
    surfaceContainerHigh = LabDarkSurfaceContainerHigh,
    outline = LabDarkOutline,
    outlineVariant = LabDarkOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = LabBluePrimary,
    onPrimary = LabBlueOnPrimary,
    primaryContainer = LabBluePrimaryContainer,
    onPrimaryContainer = LabBlueOnPrimaryContainer,
    secondary = LabTealSecondary,
    onSecondary = LabTealOnSecondary,
    secondaryContainer = LabTealSecondaryContainer,
    onSecondaryContainer = LabTealOnSecondaryContainer,
    tertiary = LabSkyTertiary,
    onTertiary = LabSkyOnTertiary,
    tertiaryContainer = LabSkyTertiaryContainer,
    onTertiaryContainer = LabSkyOnTertiaryContainer,
    error = LabError,
    onError = LabOnError,
    errorContainer = LabErrorContainer,
    onErrorContainer = LabOnErrorContainer,
    background = LabLightBackground,
    onBackground = LabLightOnBackground,
    surface = LabLightSurface,
    onSurface = LabLightOnSurface,
    surfaceVariant = LabLightSurfaceVariant,
    onSurfaceVariant = LabLightOnSurfaceVariant,
    surfaceContainerLowest = LabLightSurfaceContainerLowest,
    surfaceContainerLow = LabLightSurfaceContainerLow,
    surfaceContainer = LabLightSurfaceContainer,
    surfaceContainerHigh = LabLightSurfaceContainerHigh,
    outline = LabLightOutline,
    outlineVariant = LabLightOutlineVariant,
)

val LabShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LabMetricTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val labColors = if (darkTheme) DarkLabSemanticColors else LightLabSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalLabColors provides labColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = LabShapes,
            content = content,
        )
    }
}
