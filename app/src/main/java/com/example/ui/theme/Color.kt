package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Theme Tokens — Focused Academic Precision
val TealPrimaryLight = Color(0xFF0F766E)
val TealOnPrimaryLight = Color(0xFFFFFFFF)
val TealPrimaryContainerLight = Color(0xFFCCFBF1)
val TealOnPrimaryContainerLight = Color(0xFF115E59)

val CobaltSecondaryLight = Color(0xFF1D4ED8)
val CobaltOnSecondaryLight = Color(0xFFFFFFFF)
val CobaltSecondaryContainerLight = Color(0xFFDBEAFE)
val CobaltOnSecondaryContainerLight = Color(0xFF1E3A8A)

val AmberTertiaryLight = Color(0xFFB45309)
val AmberOnTertiaryLight = Color(0xFFFFFFFF)
val AmberTertiaryContainerLight = Color(0xFFFEF3C7)
val AmberOnTertiaryContainerLight = Color(0xFF78350F)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF991B1B)

val BackgroundLight = Color(0xFFF6F8FA)
val OnBackgroundLight = Color(0xFF0F172A)
val SurfaceLight = Color(0xFFFFFFFF)
val OnSurfaceLight = Color(0xFF0F172A)
val SurfaceVariantLight = Color(0xFFEEF2F6)
val OnSurfaceVariantLight = Color(0xFF475569)
val OutlineLight = Color(0xFFCBD5E1)
val OutlineVariantLight = Color(0xFFE2E8F0)

// Dark Theme Tokens — Midnight Slate & Crisp Teal
val TealPrimaryDark = Color(0xFF2DD4BF)
val TealOnPrimaryDark = Color(0xFF042F2E)
val TealPrimaryContainerDark = Color(0xFF134E4A)
val TealOnPrimaryContainerDark = Color(0xFF99F6E4)

val CobaltSecondaryDark = Color(0xFF60A5FA)
val CobaltOnSecondaryDark = Color(0xFF0F172A)
val CobaltSecondaryContainerDark = Color(0xFF1E3A8A)
val CobaltOnSecondaryContainerDark = Color(0xFFDBEAFE)

val AmberTertiaryDark = Color(0xFFFBBF24)
val AmberOnTertiaryDark = Color(0xFF451A03)
val AmberTertiaryContainerDark = Color(0xFF78350F)
val AmberOnTertiaryContainerDark = Color(0xFFFEF3C7)

val ErrorDark = Color(0xFFF87171)
val OnErrorDark = Color(0xFF450A0A)
val ErrorContainerDark = Color(0xFF7F1D1D)
val OnErrorContainerDark = Color(0xFFFEE2E2)

val BackgroundDark = Color(0xFF0B1120)
val OnBackgroundDark = Color(0xFFF1F5F9)
val SurfaceDark = Color(0xFF131C2E)
val OnSurfaceDark = Color(0xFFF1F5F9)
val SurfaceVariantDark = Color(0xFF1B263B)
val OnSurfaceVariantDark = Color(0xFF94A3B8)
val OutlineDark = Color(0xFF334155)
val OutlineVariantDark = Color(0xFF1E293B)

data class SubjectAccentOption(
    val key: String,
    val label: String,
    val lightColor: Color,
    val darkColor: Color
)

object SubjectAccents {
    val options = listOf(
        SubjectAccentOption("blue", "Blue", Color(0xFF2563EB), Color(0xFF60A5FA)),
        SubjectAccentOption("emerald", "Emerald", Color(0xFF059669), Color(0xFF34D399)),
        SubjectAccentOption("indigo", "Indigo", Color(0xFF4F46E5), Color(0xFF818CF8)),
        SubjectAccentOption("amber", "Amber", Color(0xFFD97706), Color(0xFFFBBF24)),
        SubjectAccentOption("teal", "Teal", Color(0xFF0F766E), Color(0xFF2DD4BF)),
        SubjectAccentOption("rose", "Rose", Color(0xFFE11D48), Color(0xFFFB7185))
    )

    fun colorFor(key: String, isDark: Boolean): Color {
        val found = options.firstOrNull { it.key == key } ?: options.first()
        return if (isDark) found.darkColor else found.lightColor
    }
}
