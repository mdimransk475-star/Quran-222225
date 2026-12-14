package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.SakinahThemeMode

private fun colorSchemeFor(palette: SakinahPalette): ColorScheme {
    return if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = if (palette.isSmokedGlass) SmokedGlassPill else palette.accent.copy(alpha = 0.22f),
            onPrimaryContainer = palette.accent,
            secondary = palette.accentSecondary,
            onSecondary = palette.onAccent,
            secondaryContainer = if (palette.isSmokedGlass) Color(0x1AFFFFFF) else palette.accentSecondary.copy(alpha = 0.18f),
            onSecondaryContainer = palette.accentSecondary,
            tertiary = if (palette.isSmokedGlass) palette.accentSecondary else SakinahIndigo,
            onTertiary = palette.textPrimary,
            background = palette.bgTop,
            onBackground = palette.textPrimary,
            surface = palette.bgBottom,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glassSurfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.glassBorder,
            outlineVariant = palette.glassBorder,
            error = palette.danger,
            onError = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accent.copy(alpha = 0.14f),
            onPrimaryContainer = palette.accent,
            secondary = palette.accentSecondary,
            onSecondary = palette.onAccent,
            secondaryContainer = palette.accentSecondary.copy(alpha = 0.14f),
            onSecondaryContainer = palette.accentSecondary,
            tertiary = SakinahIndigo,
            onTertiary = palette.onAccent,
            background = palette.bgTop,
            onBackground = palette.textPrimary,
            surface = palette.glassSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glassSurfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.glassBorder,
            outlineVariant = palette.glassBorder,
            error = palette.danger,
            onError = palette.onAccent
        )
    }
}

val SakinahShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun SakinahTheme(
    themeMode: SakinahThemeMode = SakinahThemeMode.MACOS_SMOKED_GLASS,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themeMode)
    val strings = stringsFor(language)
    val scheme = colorSchemeFor(palette)
    CompositionLocalProvider(
        LocalSakinahPalette provides palette,
        LocalSakinahStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = SakinahTypography,
            shapes = SakinahShapes,
            content = content
        )
    }
}
