package com.cobweb.browser.ui.theme

import androidx.compose.ui.graphics.Color

// Exact semantic tokens from docs/requirements/Design.md
val CanvasLight = Color(0xFFFAFAFB)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceElevatedLight = Color(0xFFF2F2F5)
val HairlineLight = Color(0xFFE4E4E8)
val TextPrimaryLight = Color(0xFF141417)
val TextSecondaryLight = Color(0xFF63636B)
val TextMutedLight = Color(0xFF8E8E98)
val AccentLight = Color(0xFF18181B)
val DangerLight = Color(0xFFDC2626)
val SuccessLight = Color(0xFF16A34A)
val PrivateCanvasLight = Color(0xFF141219)
val PrivateSurfaceLight = Color(0xFF1D1926)
val PrivateElevatedLight = Color(0xFF262033)
val PrivateHairlineLight = Color(0xFF352D46)
val PrivateTextLight = Color(0xFFF5F2FA)
val PrivateSecondaryLight = Color(0xFFA99FBD)
val PrivateMutedLight = Color(0xFF7A7090)
val PrivateAccentLight = Color(0xFFA78BFA)
val PrivateDangerLight = Color(0xFFF87171)
val PrivateSuccessLight = Color(0xFF4ADE80)

val CanvasDark = Color(0xFF111113)
val SurfaceDark = Color(0xFF1A1A1E)
val SurfaceElevatedDark = Color(0xFF232329)
val HairlineDark = Color(0xFF2A2A32)
val TextPrimaryDark = Color(0xFFF4F4F6)
val TextSecondaryDark = Color(0xFF9E9EA8)
val TextMutedDark = Color(0xFF6E6E78)
val AccentDark = Color(0xFFF4F4F6)
val DangerDark = Color(0xFFF87171)
val SuccessDark = Color(0xFF4ADE80)

data class CobwebColors(
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val danger: Color,
    val success: Color,
    val privateBg: Color,
    val privateAccent: Color,
    val isDark: Boolean,
    val onAccentOverride: Color? = null
) {
    val onAccent: Color get() = onAccentOverride ?: if (isDark) Color(0xFF141417) else Color(0xFFFFFFFF)
    val textDisabled: Color get() = textMuted
}

fun cobwebColors(darkTheme: Boolean, private: Boolean = false): CobwebColors {
    if (private) {
        return CobwebColors(
            canvas = PrivateCanvasLight,
            surface = PrivateSurfaceLight,
            surfaceElevated = PrivateElevatedLight,
            hairline = PrivateHairlineLight,
            textPrimary = PrivateTextLight,
            textSecondary = PrivateSecondaryLight,
            textMuted = PrivateMutedLight,
            accent = PrivateAccentLight,
            danger = PrivateDangerLight,
            success = PrivateSuccessLight,
            privateBg = PrivateSurfaceLight,
            privateAccent = PrivateAccentLight,
            isDark = true
        )
    }
    return if (darkTheme) {
        CobwebColors(
            canvas = CanvasDark,
            surface = SurfaceDark,
            surfaceElevated = SurfaceElevatedDark,
            hairline = HairlineDark,
            textPrimary = TextPrimaryDark,
            textSecondary = TextSecondaryDark,
            textMuted = TextMutedDark,
            accent = AccentDark,
            danger = DangerDark,
            success = SuccessDark,
            privateBg = PrivateSurfaceLight,
            privateAccent = PrivateAccentLight,
            isDark = true
        )
    } else {
        CobwebColors(
            canvas = CanvasLight,
            surface = SurfaceLight,
            surfaceElevated = SurfaceElevatedLight,
            hairline = HairlineLight,
            textPrimary = TextPrimaryLight,
            textSecondary = TextSecondaryLight,
            textMuted = TextMutedLight,
            accent = AccentLight,
            danger = DangerLight,
            success = SuccessLight,
            privateBg = PrivateSurfaceLight,
            privateAccent = PrivateAccentLight,
            isDark = false
        )
    }
}

/** Muted, refined Space accent palette from the Design specification. */
object SpaceAccents {
    const val GRAPHITE = "#52525B"
    const val INDIGO = "#6366F1"
    const val COBALT = "#2563EB"
    const val TEAL = "#0D9488"
    const val SAGE = "#16A34A"
    const val AMBER = "#D97706"
    const val CORAL = "#E11D48"
    const val PLUM = "#7C3AED"

    const val SLATE = GRAPHITE
    const val OCEAN = COBALT

    val entries = listOf(
        "Graphite" to GRAPHITE,
        "Indigo" to INDIGO,
        "Cobalt" to COBALT,
        "Teal" to TEAL,
        "Sage" to SAGE,
        "Amber" to AMBER,
        "Coral" to CORAL,
        "Plum" to PLUM
    )

    fun color(hex: String): Color = runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(Color(android.graphics.Color.parseColor(GRAPHITE)))
}
