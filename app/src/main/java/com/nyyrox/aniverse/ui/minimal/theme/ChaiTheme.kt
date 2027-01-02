package com.nyyrox.aniverse.ui.minimal.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * "Dark chai-stall minimal" Palette
 * Restrained warm monochrome with Sindoor Red branding accent.
 * No blurs, no gradients, no glows. Depth via surface tones and 1dp borders.
 */
object ChaiColors {
    // Dark Theme (Default)
    val DarkBackground = Color(0xFF0C0C0C)
    val DarkSurface = Color(0xFF151515)
    val DarkSurfaceElevated = Color(0xFF1E1E1E)
    val DarkBorder = Color(0xFF2A2A2A)
    val DarkTextPrimary = Color(0xFFF4F1EA)
    val DarkTextMuted = Color(0xFF8B8880)

    // Light Theme (Warm Paper)
    val LightBackground = Color(0xFFFAF8F3)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceElevated = Color(0xFFF0ECE1)
    val LightBorder = Color(0xFFE6E2D9)
    val LightTextPrimary = Color(0xFF111111)
    val LightTextMuted = Color(0xFF747068)

    // Sindoor Red — strictly for logo, primary Play button, progress, active-tab dot
    val SindoorRed = Color(0xFFD62828)

    // TV Focus Token (Never red on TV)
    val TvFocusBorder = Color(0xFFFFFFFF)
}

data class ChaiThemeColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val brandRed: Color,
    val tvFocusBorder: Color,
    val isDark: Boolean
)

val LocalChaiColors = staticCompositionLocalOf {
    ChaiThemeColors(
        background = ChaiColors.DarkBackground,
        surface = ChaiColors.DarkSurface,
        surfaceElevated = ChaiColors.DarkSurfaceElevated,
        border = ChaiColors.DarkBorder,
        textPrimary = ChaiColors.DarkTextPrimary,
        textMuted = ChaiColors.DarkTextMuted,
        brandRed = ChaiColors.SindoorRed,
        tvFocusBorder = ChaiColors.TvFocusBorder,
        isDark = true
    )
}

// 12dp card radius, pill buttons (50dp / full)
val ChaiCardShape = RoundedCornerShape(12.dp)
val ChaiPillShape = RoundedCornerShape(50)
val ChaiDialogShape = RoundedCornerShape(16.dp)

@Composable
fun ZenkaiChaiTheme(
    isDark: Boolean = true,
    content: @Composable () -> Unit
) {
    val colors = if (isDark) {
        ChaiThemeColors(
            background = ChaiColors.DarkBackground,
            surface = ChaiColors.DarkSurface,
            surfaceElevated = ChaiColors.DarkSurfaceElevated,
            border = ChaiColors.DarkBorder,
            textPrimary = ChaiColors.DarkTextPrimary,
            textMuted = ChaiColors.DarkTextMuted,
            brandRed = ChaiColors.SindoorRed,
            tvFocusBorder = ChaiColors.TvFocusBorder,
            isDark = true
        )
    } else {
        ChaiThemeColors(
            background = ChaiColors.LightBackground,
            surface = ChaiColors.LightSurface,
            surfaceElevated = ChaiColors.LightSurfaceElevated,
            border = ChaiColors.LightBorder,
            textPrimary = ChaiColors.LightTextPrimary,
            textMuted = ChaiColors.LightTextMuted,
            brandRed = ChaiColors.SindoorRed,
            tvFocusBorder = ChaiColors.TvFocusBorder,
            isDark = false
        )
    }

    val materialColors: ColorScheme = if (isDark) {
        darkColorScheme(
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceElevated,
            onSurfaceVariant = colors.textMuted,
            outline = colors.border,
            primary = colors.brandRed,
            onPrimary = Color.White
        )
    } else {
        lightColorScheme(
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceElevated,
            onSurfaceVariant = colors.textMuted,
            outline = colors.border,
            primary = colors.brandRed,
            onPrimary = Color.White
        )
    }

    CompositionLocalProvider(LocalChaiColors provides colors) {
        MaterialTheme(
            colorScheme = materialColors,
            content = content
        )
    }
}
