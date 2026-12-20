package com.nyyrox.aniverse.ui2.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.motion.pressBounce
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

/**
 * Pill CTA button: translucent grey fill (white ~16%), white text, trailing arrow, fully round.
 * Reference: mochy-ui-ux/references/components.md (Buttons).
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    trailingIcon: ImageVector? = Icons.AutoMirrored.Filled.ArrowForward,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val interaction = remember { MutableInteractionSource() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(36.dp)
            .press3D(maxTilt = 4f, pressedScale = 0.97f)
            .clip(RoundedCornerShape(50))
            .background(ZenkaiTokens.OverlayFillButton)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics?.play(HapticCue.TAP)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Round translucent icon button (~40dp circle, white ~16% fill, white icon).
 * Reference: mochy-ui-ux/references/components.md (Buttons).
 */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val interaction = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(ZenkaiTokens.RoundIconButtonSize)
            .pressBounce(interaction, pressedScale = 0.85f)
            .clip(CircleShape)
            .background(ZenkaiTokens.OverlayFillButton)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptics?.play(HapticCue.TAP)
                    onClick()
                },
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PillAndRoundButtonPreview() {
    ZenkaiTheme {
        Row(
            modifier = Modifier
                .background(ZenkaiTokens.Background)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton(text = "View", onClick = {})
            RoundIconButton(icon = Icons.Default.FavoriteBorder, contentDescription = "Like", onClick = {})
        }
    }
}
