package com.nyyrox.aniverse.ui2.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.ZenkaiMotion
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

/**
 * Filter chip matching reference/app/src/main/kotlin/com/mochyy/mochymusic/ui/component/ChipsRow.kt:83-120
 * Corner radius animates 8.dp (unselected) -> 20.dp (selected) with MediumBouncy / StiffnessMedium.
 */
@Composable
fun ZenkaiChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) ZenkaiTokens.ChipSelectedCorner else ZenkaiTokens.ChipUnselectedCorner,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "chip_corner",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) ZenkaiTokens.PrimaryContainer else ZenkaiTokens.SurfaceVariant,
        animationSpec = tween(ZenkaiMotion.DurationState, easing = ZenkaiMotion.FastOutSlowIn),
        label = "chip_bg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else ZenkaiTokens.TextIconMuted,
        animationSpec = tween(ZenkaiMotion.DurationState, easing = ZenkaiMotion.FastOutSlowIn),
        label = "chip_text",
    )

    val shape = RoundedCornerShape(cornerRadius)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(bgColor)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptics?.play(HapticCue.TAP)
                    onClick()
                },
            )
            .padding(horizontal = 14.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Done,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun <T> ZenkaiChipsRow(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = ZenkaiTokens.ScreenSidePadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (value, label) ->
            ZenkaiChip(
                label = label,
                selected = value == selected,
                onClick = { onSelect(value) },
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ZenkaiChipsPreview() {
    ZenkaiTheme {
        var picked by remember { mutableStateOf("All") }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(ZenkaiTokens.Background)
                .padding(vertical = 16.dp),
        ) {
            ZenkaiChipsRow(
                items = listOf("All" to "All", "Anime" to "Anime", "Movies" to "Movies", "Music" to "Music"),
                selected = picked,
                onSelect = { picked = it },
            )
        }
    }
}
