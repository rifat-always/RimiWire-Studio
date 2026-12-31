package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class StudioSemanticColors(
    val live: Color,
    val liveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val cyan: Color,
    val cyanContainer: Color,
    val border: Color,
    val strongBorder: Color,
    val surfaceDeep: Color,
    val textTertiary: Color,
)

private val DarkStudioSemantics = StudioSemanticColors(
    live = StatusLiveGreen,
    liveContainer = StatusLiveContainer,
    warning = StatusWarningAmber,
    warningContainer = StatusWarningContainer,
    danger = StatusDangerRed,
    dangerContainer = StatusDangerContainer,
    cyan = AccentCyan,
    cyanContainer = AccentCyanContainer,
    border = SubtleBorder,
    strongBorder = StrongBorder,
    surfaceDeep = ObsidianBackground,
    textTertiary = TextTertiary,
)

private val LightStudioSemantics = StudioSemanticColors(
    live = Color(0xFF15803D),
    liveContainer = Color(0xFFDCFCE7),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF3C7),
    danger = Color(0xFFB91C1C),
    dangerContainer = Color(0xFFFEE2E2),
    cyan = Color(0xFF0284C7),
    cyanContainer = Color(0xFFE0F2FE),
    border = LightBorder,
    strongBorder = Color(0xFFB8C0D0),
    surfaceDeep = LightBackground,
    textTertiary = Color(0xFF6B7280),
)

val LocalStudioColors = staticCompositionLocalOf { DarkStudioSemantics }

private val CueCastDarkScheme = darkColorScheme(
    primary = BrandViolet,
    onPrimary = OnBrandViolet,
    primaryContainer = BrandVioletContainer,
    onPrimaryContainer = TextPrimary,
    secondary = AccentCyan,
    onSecondary = ObsidianBackground,
    secondaryContainer = AccentCyanContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusLiveGreen,
    onTertiary = ObsidianBackground,
    tertiaryContainer = StatusLiveContainer,
    onTertiaryContainer = TextPrimary,
    error = StatusDangerRed,
    onError = Color.White,
    errorContainer = StatusDangerContainer,
    onErrorContainer = TextPrimary,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = StudioSlate,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedControl,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioSlate,
    surfaceContainerLow = StudioSlate,
    surfaceContainer = CardGraphite,
    surfaceContainerHigh = ElevatedControl,
    surfaceContainerHighest = ElevatedControl,
    outline = StrongBorder,
    outlineVariant = SubtleBorder,
)

private val CueCastLightScheme = lightColorScheme(
    primary = Color(0xFF6242E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E4FF),
    onPrimaryContainer = Color(0xFF1F1254),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF052E16),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHigh,
    outline = Color(0xFF94A3B8),
    outlineVariant = LightBorder,
)

enum class AppThemeMode(val label: String) {
    DARK("Dark (Studio)"),
    SYSTEM("System"),
    LIGHT("Light"),
}

@Composable
fun CueCastTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) CueCastDarkScheme else CueCastLightScheme
    val semantics = if (darkTheme) DarkStudioSemantics else LightStudioSemantics

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalStudioColors provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CueCastTypography,
            shapes = CueCastShapes,
            content = content,
        )
    }
}

val MaterialTheme.studioColors: StudioSemanticColors
    @Composable get() = LocalStudioColors.current
