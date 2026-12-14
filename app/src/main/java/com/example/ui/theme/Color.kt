package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.SakinahThemeMode

// Core Midnight Obsidian Palette (#060913 to #0F172A) — kept as top-level exports
val ObsidianVoid = Color(0xFF060913)
val MidnightDeep = Color(0xFF0B1120)
val MidnightSlate = Color(0xFF0F172A)
val MidnightElevated = Color(0xFF162036)

// Frosted Glass & Borders
val GlassSurface = Color(0xB30F172A)        // 70% MidnightSlate
val GlassSurfaceLight = Color(0xCC1E293B)   // 80% Elevated Slate
val GlassBorder = Color(0x24FFFFFF)         // Subtle 14% white translucent border
val GlassBorderAccent = Color(0x4D2DD4BF)   // Subtle teal accent border

// Brand Accents (Luminous Teal & Champagne Gold)
val SakinahTeal = Color(0xFF2DD4BF)
val SakinahTealDim = Color(0xFF0D9488)
val SakinahGold = Color(0xFFE5B96B)
val SakinahIndigo = Color(0xFF6366F1)
val SakinahRose = Color(0xFFF43F5E)

// Typography Colors
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

// macOS Smoked Glass tokens (clean translucent charcoal-black, hairline borders, monochrome white)
val SmokedGlassVoid = Color(0xFF060608)
val SmokedGlassDeep = Color(0xFF0B0B0D)
val SmokedGlassSlate = Color(0xFF121214)
val SmokedGlassSurface = Color(0xAD121214)       // rgba(18, 18, 20, 0.68)
val SmokedGlassSurfaceLight = Color(0xC71C1C20)  // rgba(28, 28, 32, 0.78)
val SmokedGlassBorder = Color(0x1FFFFFFF)        // rgba(255, 255, 255, 0.12)
val SmokedGlassPill = Color(0x24FFFFFF)          // rgba(255, 255, 255, 0.14)
val SmokedTextPrimary = Color(0xFFF5F5F7)
val SmokedTextSecondary = Color(0xFF98989D)

@Immutable
data class SakinahPalette(
    val mode: SakinahThemeMode,
    val isDark: Boolean,
    val isSmokedGlass: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val glassBorderAccent: Color,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val danger: Color,
    val navBarSurface: Color
)

val MidnightObsidianPalette = SakinahPalette(
    mode = SakinahThemeMode.MIDNIGHT_OBSIDIAN,
    isDark = true,
    isSmokedGlass = false,
    bgTop = ObsidianVoid,
    bgMid = MidnightDeep,
    bgBottom = MidnightSlate,
    glowPrimary = SakinahTeal.copy(alpha = 0.08f),
    glowSecondary = SakinahIndigo.copy(alpha = 0.07f),
    glassSurface = GlassSurface,
    glassSurfaceElevated = GlassSurfaceLight,
    glassBorder = GlassBorder,
    glassBorderAccent = GlassBorderAccent,
    accent = SakinahTeal,
    accentSecondary = SakinahGold,
    onAccent = ObsidianVoid,
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textMuted = TextMuted,
    danger = SakinahRose,
    navBarSurface = Color(0xEB080C17)
)

val MacOsSmokedGlassPalette = SakinahPalette(
    mode = SakinahThemeMode.MACOS_SMOKED_GLASS,
    isDark = true,
    isSmokedGlass = true,
    bgTop = SmokedGlassVoid,
    bgMid = SmokedGlassDeep,
    bgBottom = SmokedGlassSlate,
    glowPrimary = Color.White.copy(alpha = 0.045f),
    glowSecondary = Color(0xFFA1A1AA).copy(alpha = 0.035f),
    glassSurface = SmokedGlassSurface,
    glassSurfaceElevated = SmokedGlassSurfaceLight,
    glassBorder = SmokedGlassBorder,
    glassBorderAccent = Color(0x38FFFFFF),
    accent = SmokedTextPrimary,
    accentSecondary = Color(0xFFC7C7CC),
    onAccent = SmokedGlassVoid,
    textPrimary = SmokedTextPrimary,
    textSecondary = SmokedTextSecondary,
    textMuted = Color(0xFF6E6E73),
    danger = Color(0xFFFF453A),
    navBarSurface = Color(0xD9121214)            // rgba(18, 18, 20, 0.85)
)

val ClassicDarkPalette = SakinahPalette(
    mode = SakinahThemeMode.CLASSIC_DARK,
    isDark = true,
    isSmokedGlass = false,
    bgTop = Color(0xFF0A0D12),
    bgMid = Color(0xFF10151D),
    bgBottom = Color(0xFF161C26),
    glowPrimary = Color(0xFF38BDF8).copy(alpha = 0.06f),
    glowSecondary = Color(0xFF64748B).copy(alpha = 0.05f),
    glassSurface = Color(0xC2131922),
    glassSurfaceElevated = Color(0xD91D2532),
    glassBorder = Color(0x22FFFFFF),
    glassBorderAccent = Color(0x4D38BDF8),
    accent = Color(0xFF38BDF8),
    accentSecondary = Color(0xFFFBBF24),
    onAccent = Color(0xFF080B10),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    danger = SakinahRose,
    navBarSurface = Color(0xEB0E131B)
)

val DaylightPalette = SakinahPalette(
    mode = SakinahThemeMode.DAYLIGHT,
    isDark = false,
    isSmokedGlass = false,
    bgTop = Color(0xFFF6F7FB),
    bgMid = Color(0xFFEDF1F7),
    bgBottom = Color(0xFFE5EAF2),
    glowPrimary = Color(0xFF0D9488).copy(alpha = 0.07f),
    glowSecondary = Color(0xFFB45309).copy(alpha = 0.05f),
    glassSurface = Color(0xE6FFFFFF),
    glassSurfaceElevated = Color(0xFFF1F5F9),
    glassBorder = Color(0x1F0F172A),
    glassBorderAccent = Color(0x4D0D9488),
    accent = Color(0xFF0D9488),
    accentSecondary = Color(0xFFB45309),
    onAccent = Color.White,
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    danger = Color(0xFFDC2626),
    navBarSurface = Color(0xF5FFFFFF)
)

fun paletteFor(mode: SakinahThemeMode): SakinahPalette = when (mode) {
    SakinahThemeMode.MACOS_SMOKED_GLASS -> MacOsSmokedGlassPalette
    SakinahThemeMode.MIDNIGHT_OBSIDIAN -> MidnightObsidianPalette
    SakinahThemeMode.CLASSIC_DARK -> ClassicDarkPalette
    SakinahThemeMode.DAYLIGHT -> DaylightPalette
}

val LocalSakinahPalette = staticCompositionLocalOf { MacOsSmokedGlassPalette }
