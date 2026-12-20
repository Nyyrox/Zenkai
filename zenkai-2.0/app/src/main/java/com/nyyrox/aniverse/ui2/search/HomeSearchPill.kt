package com.nyyrox.aniverse.ui2.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

/**
 * Tappable 52dp search pill placed at the top of Home.
 * Navigates to the Search tab and focuses the search field.
 */
@Composable
fun HomeSearchPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ZenkaiTokens.SearchBarHeight)
            .clip(RoundedCornerShape(50))
            .background(ZenkaiTokens.SurfaceVariant)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptics?.play(HapticCue.TAP)
                onClick()
            }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = ZenkaiTokens.TextTertiary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "Search anime, manga, movies, music...",
            color = ZenkaiTokens.TextTertiary,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            letterSpacing = (-0.03).em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun HomeSearchPillPreview() {
    ZenkaiTheme {
        Box(
            modifier = Modifier
                .background(ZenkaiTokens.Background)
                .padding(24.dp),
        ) {
            HomeSearchPill(onClick = {})
        }
    }
}
