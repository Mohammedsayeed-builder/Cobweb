package com.cobweb.browser.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalCobwebColors = staticCompositionLocalOf { cobwebColors(false) }
val LocalReducedMotion = staticCompositionLocalOf { false }

val cobwebPalette: CobwebColors
    @Composable @ReadOnlyComposable get() = LocalCobwebColors.current

/** True when the user prefers minimal motion, either in Cobweb or at system level. */
val cobwebReducedMotion: Boolean
    @Composable @ReadOnlyComposable get() = LocalReducedMotion.current

@Composable
fun CobwebTheme(
    themeMode: String = "system",
    private: Boolean = false,
    dynamicColor: Boolean = false,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    // Material You is opt-in, normal tabs only, Android 12+.
    val dynamicScheme = if (dynamicColor && !private && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null
    val colors = if (dynamicScheme != null) dynamicCobwebColors(dark, dynamicScheme) else cobwebColors(dark, private)
    val scheme = dynamicScheme ?: buildScheme(colors)
    val systemMotionOff = remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    CompositionLocalProvider(
        LocalCobwebColors provides colors,
        LocalReducedMotion provides (reduceMotion || systemMotionOff)
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = CobwebTypography,
            shapes = CobwebShapes,
            content = content
        )
    }
}

private fun buildScheme(colors: CobwebColors): ColorScheme =
    if (colors.isDark) darkColorScheme(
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

/** Maps Material You roles onto Cobweb's semantic palette with >=4.5:1 text contrast. */
private fun dynamicCobwebColors(dark: Boolean, scheme: ColorScheme): CobwebColors {
    val baseDark = cobwebColors(true)
    val baseLight = cobwebColors(false)
    return CobwebColors(
        canvas = scheme.surface,
        surface = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
        surfaceElevated = scheme.surfaceContainerHigh,
        hairline = scheme.outlineVariant,
        textPrimary = scheme.onSurface,
        textSecondary = scheme.onSurfaceVariant,
        textMuted = scheme.onSurfaceVariant,
        accent = scheme.primary,
        danger = scheme.error,
        success = if (dark) baseDark.success else baseLight.success,
        privateBg = baseDark.privateBg,
        privateAccent = baseDark.privateAccent,
        isDark = dark,
        onAccentOverride = scheme.onPrimary
    )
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
