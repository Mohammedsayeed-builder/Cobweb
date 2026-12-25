package com.cobweb.browser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalCobwebColors = staticCompositionLocalOf { cobwebColors(false) }

val cobwebPalette: CobwebColors
    @Composable @ReadOnlyComposable get() = LocalCobwebColors.current

@Composable
fun CobwebTheme(
    themeMode: String = "system",
    private: Boolean = false,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colors = cobwebColors(dark, private)
    val scheme = if (colors.isDark) darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        secondary = colors.textSecondary,
        background = colors.canvas,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        outline = colors.hairline,
        error = colors.danger
    ) else lightColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        secondary = colors.textSecondary,
        background = colors.canvas,
        onBackground = colors.textPrimary,
        surface = colors.surface,
        onSurface = colors.textPrimary,
        surfaceVariant = colors.surfaceElevated,
        onSurfaceVariant = colors.textSecondary,
        outline = colors.hairline,
        error = colors.danger
    )

    CompositionLocalProvider(LocalCobwebColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = CobwebTypography,
            shapes = CobwebShapes,
            content = content
        )
    }
}

/** Blend a hex accent at a low alpha over a surface for subtle Space tints. */
fun tintAccent(hex: String, alpha: Float, base: Color): Color {
    val accent = SpaceAccents.color(hex)
    return Color(
        red = accent.red * alpha + base.red * (1f - alpha),
        green = accent.green * alpha + base.green * (1f - alpha),
        blue = accent.blue * alpha + base.blue * (1f - alpha),
        alpha = 1f
    )
}

/** Clamp alpha for frosted chrome surfaces. */
fun frosted(color: Color, alpha: Float = 0.88f): Color = color.copy(alpha = alpha)
