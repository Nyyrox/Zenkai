package com.nyyrox.aniverse.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

val OttCardShape = RoundedCornerShape(16.dp)
val OttDialogShape = RoundedCornerShape(22.dp)
val OttPillShape = RoundedCornerShape(28.dp)
val OttButtonShape = RoundedCornerShape(14.dp)

// ---- Legacy dark-only constants: migrate screens to LocalAppColors, then delete. ----
@Deprecated("Use LocalAppColors.current.bg") val OttBg = Color(0xFF040406)
@Deprecated("Use LocalAppColors.current.glass.tint") val OttSurface = Color(0x12FFFFFF)
@Deprecated("Use LocalAppColors.current.surfaceElevated") val OttSurfaceElevated = Color(0x1EFFFFFF)
@Deprecated("Use LocalAppColors.current.glass.border") val OttSurfaceBorder = Color(0x24FFFFFF)
@Deprecated("Use Modifier.aniGlass()") val OttCardGlass = Color(0x14FFFFFF)
@Deprecated("Use LocalAppColors.current.accent") val OttPrimary = Color(0xFFFFFFFF)
@Deprecated("Use LocalAppColors.current.accent") val OttAccentRed = Color(0xFFFFFFFF) // red is brand-only now
@Deprecated("Use StarGold") val OttAccentGold = StarGold
@Deprecated("Use LocalAppColors.current.textPrimary") val OttTextPrimary = Color(0xFFFFFFFF)
@Deprecated("Use LocalAppColors.current.textSecondary") val OttTextSecondary = Color(0xFFA0A4B2)
@Deprecated("Use LocalAppColors.current.textMuted") val OttTextMuted = Color(0xFF6B6E7E)
@Deprecated("Use LocalAppColors.current.skeleton") val OttSkeletonDark = Color(0x10FFFFFF)
@Deprecated("Use LocalAppColors.current.skeletonHighlight") val OttSkeletonHighlight = Color(0x26FFFFFF)
@Deprecated("Use LocalAppColors.current.textSecondary") val OttSecondary = Color(0xFFD0D4E0)
@Deprecated("Use LocalAppColors.current.accent") val OttPrimaryGlow = Color(0xFFE2E4EB)
@Deprecated("Use LocalAppColors.current.surface") val OttDarkPill = Color(0xFF101116)
@Deprecated("Use Modifier.aniGlass()") val OttGlassIconBg = Color(0x1EFFFFFF)
@Deprecated("Use LocalAppColors.current.glass.border") val OttGlassIconBorder = Color(0x33FFFFFF)
@Deprecated("Use LocalAppColors.current.accent") val OttWhiteGradient = Brush.horizontalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFD4D8E2)))
@Deprecated("Use LocalAppColors.current.accent") val OttLiquidPillGradient = Brush.horizontalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE8EAF0)))
@Deprecated("Use Modifier.aniGlass()") val OttGlassGradient = Brush.verticalGradient(listOf(Color(0x20FFFFFF), Color(0x0AFFFFFF)))
@Deprecated("Use LocalAppColors.current.heroGradient")
val OttHeroGradient = Brush.verticalGradient(
    0.0f to Color.Transparent, 0.4f to Color(0x40040406), 0.8f to Color(0xDD040406), 1.0f to Color(0xFF040406)
)
@Deprecated("Use LocalAppColors.current.cardBottomGradient")
val OttCardBottomGradient = Brush.verticalGradient(
    0.0f to Color.Transparent, 0.5f to Color(0x80040406), 1.0f to Color(0xF5040406)
)

// ---- Old "blood" names kept for unmigrated screens (BrowseScreen etc.), now greyscale. ----
@Deprecated("Use LocalAppColors.current.brand") val OttBloodPrimary = Color(0xFF6E6E73)
@Deprecated("Use LocalAppColors.current.brand") val OttBloodDark = Color(0xFF2C2C2E)   
@Deprecated("Use LocalAppColors.current.bg") val OttBloodBg = Color(0xFF000000)        
@Deprecated("Use LocalAppColors.current.surface") val OttBloodSurface = Color(0xFF101010)
@Deprecated("Use LocalAppColors.current.glass.border") val OttBloodBorder = Color(0x506E6E73)
@Deprecated("Use LocalAppColors.current.brand")
val OttBloodGradient = Brush.horizontalGradient(listOf(Color(0xFF2C2C2E), Color(0xFF6E6E73), Color(0xFF48484A)))
@Deprecated("Use LocalAppColors.current.brand")
val OttBloodFlowGradient = Brush.linearGradient(
    listOf(
        Color(0xFF2C2C2E), Color(0xFF6E6E73), Color(0xFF48484A),
        Color(0xFF1C1C1E), Color(0xFF7C7C80), Color(0xFF2C2C2E)
    )
)

@Composable
private fun materialScheme(): ColorScheme {
    val c = LocalAppColors.current
    return if (LocalIsDark.current) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent,
        secondary = c.textSecondary, onSecondary = c.onAccent,
        background = c.bg, onBackground = c.textPrimary,
        surface = c.surface, onSurface = c.textPrimary,
        surfaceVariant = c.surfaceElevated, onSurfaceVariant = c.textSecondary,
        outline = c.glass.border, error = c.error
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent,
        secondary = c.textSecondary, onSecondary = c.onAccent,
        background = c.bg, onBackground = c.textPrimary,
        surface = c.surface, onSurface = c.textPrimary,
        surfaceVariant = c.surfaceElevated, onSurfaceVariant = c.textSecondary,
        outline = c.glass.border, error = c.error
    )
}

@Composable
fun AniverseTheme(
    settings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit
) {
    val configuration = LocalConfiguration.current
    val currentDensity = LocalDensity.current

    // Baseline 390dp on compact phones; keep 1:1 native density on Tablets & Android TV so grids fit more columns cleanly.
    val screenWidth = configuration.screenWidthDp.toFloat()
    val densityMultiplier = when {
        screenWidth <= 0f -> 1.0f
        screenWidth >= 600f -> 1.0f
        else -> (screenWidth / 390f).coerceIn(0.85f, 1.08f)
    }
    val normalizedDensity = Density(density = currentDensity.density * densityMultiplier, fontScale = 1.0f)

    CompositionLocalProvider(LocalDensity provides normalizedDensity) {
        ThemeEngineProvider(settings) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val haptics = androidx.compose.runtime.remember(context) { ZenkaiHaptics.create(context) }
            CompositionLocalProvider(androidx.compose.ui.platform.LocalHapticFeedback provides haptics) {
                MaterialTheme(colorScheme = materialScheme(), typography = ZenkaiAppTypography, content = content)
            }
        }
    }
}
