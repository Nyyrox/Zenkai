package com.nyyrox.aniverse.ui2.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.components.ZenkaiChip
import com.nyyrox.aniverse.ui2.home.HomeConfig
import com.nyyrox.aniverse.ui2.home.Media
import com.nyyrox.aniverse.ui2.home.Section
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsHomeScreen(
    config: HomeConfig,
    onToggleMedia: (Media) -> Unit,
    onToggleSection: (String, Boolean) -> Unit,
    onReorderSections: (Int, Int) -> Unit,
    hasMiniPlayer: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val listState = rememberLazyListState()
    val headerItemsCount = 3 // "What you follow" label + chips + "Sections" label

    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIdx = from.index - headerItemsCount
        val toIdx = to.index - headerItemsCount
        if (fromIdx in config.sections.indices && toIdx in config.sections.indices) {
            haptics?.play(HapticCue.TICK)
            onReorderSections(fromIdx, toIdx)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
        contentPadding = PaddingValues(
            top = 8.dp,
            bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 16.dp,
        ),
    ) {
        item(key = "follow_label") {
            SettingsGroupLabel("What you follow")
        }
        item(key = "follow_chips") {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Media.entries.forEach { media ->
                    ZenkaiChip(
                        label = media.label,
                        selected = media in config.media,
                        onClick = { onToggleMedia(media) },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        item(key = "sections_label") {
            SettingsGroupLabel("Sections, drag to reorder")
        }

        items(config.sections, key = { it.id }) { section ->
            val mediaEnabled = section.media == null || section.media in config.media
            ReorderableItem(reorderState, key = section.id) { isDragging ->
                HomeSectionOrderRow(
                    section = section,
                    mediaEnabled = mediaEnabled,
                    isDragging = isDragging,
                    dragHandleModifier = Modifier.draggableHandle(),
                    onToggle = { enabled ->
                        haptics?.play(if (enabled) HapticCue.TOGGLE_ON else HapticCue.TOGGLE_OFF)
                        onToggleSection(section.id, enabled)
                    },
                )
            }
        }
    }
}

@Composable
private fun HomeSectionOrderRow(
    section: Section,
    mediaEnabled: Boolean,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .heightIn(min = ZenkaiTokens.RowHeight)
            .clip(RoundedCornerShape(ZenkaiTokens.HomeRowCornerRadius))
            .background(if (isDragging) ZenkaiTokens.PressHighlight else Color.Transparent)
            .alpha(if (mediaEnabled) 1f else 0.35f)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = "Reorder ${section.displayTitle()}",
            tint = ZenkaiTokens.TextIconMuted,
            modifier = dragHandleModifier.size(22.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = section.displayTitle(),
                color = ZenkaiTokens.TextPrimaryCard,
                fontFamily = ZenkaiInterFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.03).em,
            )
            if (!mediaEnabled) {
                Text(
                    text = "${section.media?.label.orEmpty()} hidden in What you follow",
                    color = ZenkaiTokens.TextSubtitle,
                    fontFamily = ZenkaiInterFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = section.on,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Color.White,
                checkedBorderColor = Color.White,
                uncheckedThumbColor = ZenkaiTokens.TextIconMuted,
                uncheckedTrackColor = ZenkaiTokens.SurfaceVariant,
                uncheckedBorderColor = ZenkaiTokens.OverlayFillMedium,
            ),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SettingsHomeScreenPreview() {
    ZenkaiTheme {
        val sample = HomeConfig.default().copy(
            media = listOf(Media.ANIME, Media.MOVIES, Media.MUSIC),
        )
        SettingsHomeScreen(
            config = sample,
            onToggleMedia = {},
            onToggleSection = { _, _ -> },
            onReorderSections = { _, _ -> },
        )
    }
}
