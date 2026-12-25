package com.nyyrox.aniverse.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.theme.AnimeTheme
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import com.nyyrox.aniverse.ui.theme.ThemeSettings

private data class CustomComboPreset(
    val name: String,
    val primary: Color,
    val secondary: Color
)

private val CURATED_CUSTOM_COMBOS = listOf(
    CustomComboPreset("Sakura & Cyan", Color(0xFFF472B6), Color(0xFF06B6D4)),
    CustomComboPreset("Abyss Mint", Color(0xFF6366F1), Color(0xFF10B981)),
    CustomComboPreset("Sunset Blaze", Color(0xFFFF5E62), Color(0xFFF59E0B)),
    CustomComboPreset("Electric Rose", Color(0xFF3B82F6), Color(0xFFEC4899)),
    CustomComboPreset("Cyber Mint", Color(0xFF14B8A6), Color(0xFF38BDF8))
)

private val SPECTRUM_SWATCHES = listOf(
    Color(0xFFEF4444),
    Color(0xFFF97316),
    Color(0xFFF59E0B),
    Color(0xFFFACC15),
    Color(0xFF22C55E),
    Color(0xFF10B981),
    Color(0xFF14B8A6),
    Color(0xFF06B6D4),
    Color(0xFF38BDF8),
    Color(0xFF3B82F6),
    Color(0xFF6366F1),
    Color(0xFF8B5CF6),
    Color(0xFFA855F7),
    Color(0xFFEC4899),
    Color(0xFFE2E8F0)
)

/**
 * Reusable AnimeTheme preset grid + Custom Dual-Color Combination studio
 * shared between Profile Settings and Welcome Setup.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZenkaiThemeColorPicker(
    settings: ThemeSettings,
    onSelectPreset: (AnimeTheme) -> Unit,
    onSelectCustomColors: (primary: Color, secondary: Color) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalAppColors.current
    val isDark = LocalIsDark.current
    val cardBg = if (isDark) Color(0xFF12151F) else Color(0xFFFFFFFF)
    val subSurface = if (isDark) Color(0xFF191D2B) else Color(0xFFE9ECF5)
    val borderColor = if (isDark) Color(0x28FFFFFF) else Color(0x18000000)

    val activePrimary by animateColorAsState(settings.activePrimary, tween(300), label = "picker_p")
    val activeSecondary by animateColorAsState(settings.activeSecondary, tween(300), label = "picker_s")
    val onActive = contrastOnAccent(activePrimary)

    var showCustomStudio by remember(settings.useCustomColors) {
        mutableStateOf(settings.useCustomColors)
    }
    var customPrimary by remember(settings.customPrimaryArgb) {
        mutableStateOf(Color(settings.customPrimaryArgb))
    }
    var customSecondary by remember(settings.customSecondaryArgb) {
        mutableStateOf(Color(settings.customSecondaryArgb))
    }
    var editingChannel by remember { mutableIntStateOf(0) } // 0 = Primary, 1 = Secondary

    fun colorToHsl(col: Color): FloatArray {
        val r = col.red
        val g = col.green
        val b = col.blue
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        var h = 0f
        val l = (max + min) / 2f
        val d = max - min
        val s = if (d == 0f) 0f else d / (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(0.0001f)
        if (d != 0f) {
            h = when (max) {
                r -> ((g - b) / d) % 6f
                g -> (b - r) / d + 2f
                else -> (r - g) / d + 4f
            } * 60f
            if (h < 0f) h += 360f
        }
        return floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), l.coerceIn(0.18f, 0.88f))
    }

    val targetColor = if (editingChannel == 0) customPrimary else customSecondary
    val targetHsl = remember(targetColor, editingChannel) { colorToHsl(targetColor) }
    var hue by remember(editingChannel, customPrimary, customSecondary) { mutableFloatStateOf(targetHsl[0]) }
    var sat by remember(editingChannel, customPrimary, customSecondary) { mutableFloatStateOf(targetHsl[1]) }
    var lit by remember(editingChannel, customPrimary, customSecondary) { mutableFloatStateOf(targetHsl[2]) }

    fun applyHslChange(newH: Float, newS: Float, newL: Float) {
        val next = Color.hsl(newH.coerceIn(0f, 360f), newS.coerceIn(0f, 1f), newL.coerceIn(0.18f, 0.88f))
        if (editingChannel == 0) {
            customPrimary = next
            onSelectCustomColors(next, customSecondary)
        } else {
            customSecondary = next
            onSelectCustomColors(customPrimary, next)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. AnimeTheme Presets Grid
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimeTheme.entries.filter { it != AnimeTheme.ZENKAI_CRIMSON }.forEach { preset ->
                val current = if (settings.theme == AnimeTheme.ZENKAI_CRIMSON) AnimeTheme.OLED_STEALTH else settings.theme
                val selected = !settings.useCustomColors && current == preset
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (selected) preset.previewPrimary.copy(alpha = 0.16f) else cardBg)
                        .border(
                            1.dp,
                            if (selected) preset.previewPrimary else borderColor,
                            RoundedCornerShape(13.dp)
                        )
                        .zenkaiFocus(shape = RoundedCornerShape(13.dp))
                        .clickable {
                            showCustomStudio = false
                            onSelectPreset(preset)
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(preset.previewPrimary, preset.previewSecondary)
                                )
                            )
                    )
                    Text(
                        text = preset.title,
                        color = if (selected) c.textPrimary else c.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = preset.previewPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Custom Color Combination Toggle Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (settings.useCustomColors || showCustomStudio) activePrimary.copy(alpha = 0.16f) else cardBg)
                    .border(
                        1.dp,
                        if (settings.useCustomColors || showCustomStudio) activePrimary else borderColor,
                        RoundedCornerShape(13.dp)
                    )
                    .zenkaiFocus(shape = RoundedCornerShape(13.dp))
                    .clickable {
                        showCustomStudio = !showCustomStudio
                        if (showCustomStudio && !settings.useCustomColors) {
                            onSelectCustomColors(customPrimary, customSecondary)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = if (settings.useCustomColors) activePrimary else c.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Custom Combo",
                    color = if (settings.useCustomColors) c.textPrimary else c.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 2. Expandable Custom Dual-Color Combination Studio
        AnimatedVisibility(
            visible = showCustomStudio,
            enter = expandVertically(tween(260)) + fadeIn(),
            exit = shrinkVertically(tween(200)) + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, activePrimary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = activePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Custom Color Combination",
                            color = c.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Live dual-color preview badge
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.horizontalGradient(listOf(activePrimary, activeSecondary)))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (settings.useCustomColors) "ACTIVE COMBO" else "PREVIEW",
                            color = onActive,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Ready-to-pick Custom Combos
                Text(
                    text = "QUICK COMBINATIONS",
                    color = c.textMuted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    CURATED_CUSTOM_COMBOS.forEach { combo ->
                        val isMatch = settings.useCustomColors &&
                            customPrimary == combo.primary &&
                            customSecondary == combo.secondary
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isMatch) combo.primary.copy(alpha = 0.18f) else subSurface)
                                .border(
                                    1.dp,
                                    if (isMatch) combo.primary else borderColor,
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable {
                                    customPrimary = combo.primary
                                    customSecondary = combo.secondary
                                    onSelectCustomColors(combo.primary, combo.secondary)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(combo.primary, combo.secondary)))
                            )
                            Text(
                                text = combo.name,
                                color = c.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = if (isMatch) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Target channel switch: Primary vs Secondary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Primary Accent", 1 to "Secondary Accent").forEach { (idx, label) ->
                        val selected = editingChannel == idx
                        val chColor = if (idx == 0) customPrimary else customSecondary
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (selected) chColor.copy(alpha = 0.16f) else subSurface)
                                .border(1.dp, if (selected) chColor else borderColor, RoundedCornerShape(11.dp))
                                .clickable { editingChannel = idx }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(chColor)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = label,
                                color = c.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Quick Swatch Palette for selected channel
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SPECTRUM_SWATCHES.forEach { swatch ->
                        val cur = if (editingChannel == 0) customPrimary else customSecondary
                        val selected = cur == swatch
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) c.textPrimary else Color(0x30FFFFFF),
                                    shape = CircleShape
                                )
                                .clickable {
                                    if (editingChannel == 0) {
                                        customPrimary = swatch
                                        onSelectCustomColors(swatch, customSecondary)
                                    } else {
                                        customSecondary = swatch
                                        onSelectCustomColors(customPrimary, swatch)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = contrastOnAccent(swatch),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Precision Hue & Lightness sliders for unlimited combinations
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (editingChannel == 0) "Primary Hue & Brightness" else "Secondary Hue & Brightness",
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = hue,
                        onValueChange = {
                            hue = it
                            applyHslChange(it, sat, lit)
                        },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = targetColor,
                            activeTrackColor = targetColor
                        )
                    )
                    Slider(
                        value = lit,
                        onValueChange = {
                            lit = it
                            applyHslChange(hue, sat, it)
                        },
                        valueRange = 0.22f..0.85f,
                        colors = SliderDefaults.colors(
                            thumbColor = targetColor,
                            activeTrackColor = targetColor
                        )
                    )
                }
            }
        }
    }
}
