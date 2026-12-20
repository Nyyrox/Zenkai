package com.nyyrox.aniverse.ui2.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

/**
 * Group label for flat Settings lists: 14sp Bold, white alpha 0.55.
 */
@Composable
fun SettingsGroupLabel(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        color = ZenkaiTokens.TextIconMuted,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 10.dp),
    )
}

/**
 * Flat Settings row on black: 64dp min height, no card background,
 * only white 10% press highlight at 14dp corner radius.
 */
@Composable
fun SettingsRow(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    icon: ImageVector? = null,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val highlight by animateColorAsState(
        targetValue = if (pressed && enabled) ZenkaiTokens.PressHighlight else Color.Transparent,
        animationSpec = tween(ZenkaiMotion.DurationMicroFast, easing = ZenkaiMotion.FastOutSlowIn),
        label = "settings_row_press",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .heightIn(min = ZenkaiTokens.RowHeight)
            .clip(RoundedCornerShape(ZenkaiTokens.HomeRowCornerRadius))
            .background(highlight)
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = {
                    haptics?.play(HapticCue.TAP)
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = ZenkaiTokens.TextPrimaryCard,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = ZenkaiTokens.TextSubtitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        } else if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Flat Settings switch row on black: 64dp min height, no card background,
 * white 10% press highlight at 14dp corner radius.
 */
@Composable
fun SettingsSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val toggle: (Boolean) -> Unit = { next ->
        haptics?.play(if (next) HapticCue.TOGGLE_ON else HapticCue.TOGGLE_OFF)
        onCheckedChange(next)
    }

    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        showChevron = false,
        enabled = enabled,
        onClick = { toggle(!checked) },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = toggle,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = Color.White,
                    uncheckedThumbColor = ZenkaiTokens.TextIconMuted,
                    uncheckedTrackColor = ZenkaiTokens.SurfaceVariant,
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        },
        modifier = modifier,
    )
}

@Composable
fun CategoryBubble(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ZenkaiTokens.RowHeight)
            .clip(RoundedCornerShape(ZenkaiTokens.SettingsBubbleCornerRadius))
            .background(if (selected) ZenkaiTokens.SettingsSelectedBubbleColor else ZenkaiTokens.SettingsBubbleColor)
            .clickable {
                haptics?.play(HapticCue.TAP)
                onClick()
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ZenkaiTokens.SettingsIconBgColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                letterSpacing = (-0.03).em,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsComponentsPreview() {
    ZenkaiTheme {
        var checked by remember { mutableStateOf(true) }
        Column(
            Modifier
                .background(ZenkaiTokens.Background)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CategoryBubble(
                title = "Appearance",
                icon = Icons.Outlined.Palette,
                onClick = {},
            )
            SettingsGroupLabel(title = "Personalise")
            SettingsRow(
                title = "Appearance",
                subtitle = "Haptics, reduce motion",
                icon = Icons.Outlined.Palette,
                onClick = {},
            )
            SettingsSwitch(
                title = "Reduce motion",
                subtitle = "Replace springs with 120ms fades",
                icon = Icons.Outlined.Tune,
                checked = checked,
                onCheckedChange = { checked = it },
            )
        }
    }
}
