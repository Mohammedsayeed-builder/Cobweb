package com.cobweb.browser.ui.theme

import androidx.compose.ui.graphics.Color

// Semantic light/dark pairs from docs/design.md
val CanvasLight = Color(0xFFFAFAFA)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceElevatedLight = Color(0xFFF2F2F5)
val HairlineLight = Color(0xFFE4E4E8)
val TextPrimaryLight = Color(0xFF141417)
val TextSecondaryLight = Color(0xFF63636B)
val TextDisabledLight = Color(0xFFA0A0AA)
val DangerLight = Color(0xFFD93025)
val PrivateBgLight = Color(0xFF1E1B29)
val PrivateAccentLight = Color(0xFFA78BFA)

val CanvasDark = Color(0xFF111113)
val SurfaceDark = Color(0xFF1B1B1F)
val SurfaceElevatedDark = Color(0xFF25252B)
val HairlineDark = Color(0xFF2E2E36)
val TextPrimaryDark = Color(0xFFF4F4F6)
val TextSecondaryDark = Color(0xFF9E9EA8)
val TextDisabledDark = Color(0xFF5F5F69)
val DangerDark = Color(0xFFFF6B63)
val PrivateBgDark = Color(0xFF12101A)
val PrivateAccentDark = Color(0xFFC4B5FD)

data class CobwebColors(
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val danger: Color,
    val privateBg: Color,
    val privateAccent: Color,
    val isDark: Boolean
)

fun cobwebColors(darkTheme: Boolean, private: Boolean = false): CobwebColors = if (darkTheme) {
    CobwebColors(
        canvas = if (private) PrivateBgDark else CanvasDark,
        surface = SurfaceDark,
        surfaceElevated = SurfaceElevatedDark,
        hairline = HairlineDark,
        textPrimary = TextPrimaryDark,
        textSecondary = TextSecondaryDark,
        textDisabled = TextDisabledDark,
        danger = DangerDark,
        privateBg = PrivateBgDark,
        privateAccent = PrivateAccentDark,
        isDark = true
    )
} else {
    CobwebColors(
        canvas = if (private) PrivateBgLight else CanvasLight,
        surface = SurfaceLight,
        surfaceElevated = SurfaceElevatedLight,
        hairline = HairlineLight,
        textPrimary = TextPrimaryLight,
        textSecondary = TextSecondaryLight,
        textDisabled = TextDisabledLight,
        danger = DangerLight,
        privateBg = PrivateBgLight,
        privateAccent = PrivateAccentLight,
        isDark = false
    )
}

/** Muted, refined Space accent palette from docs/design.md. */
object SpaceAccents {
    const val SLATE = "#64748B"
    const val OCEAN = "#3B82F6"
    const val SAGE = "#10B981"
    const val AMBER = "#D97706"
    const val ROSE = "#E11D48"
    const val INDIGO = "#6366F1"
    const val STONE = "#78716C"

    val entries = listOf(
        "Slate" to SLATE,
        "Ocean" to OCEAN,
        "Sage" to SAGE,
        "Amber" to AMBER,
        "Rose" to ROSE,
        "Indigo" to INDIGO,
        "Stone" to STONE
    )

    fun color(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(Color(android.graphics.Color.parseColor(SLATE)))
}
