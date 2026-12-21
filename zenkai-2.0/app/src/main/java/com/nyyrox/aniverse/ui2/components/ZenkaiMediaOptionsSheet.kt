package com.nyyrox.aniverse.ui2.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens

/**
 * Mochy-inspired pure monochrome options sheet for any song, episode, anime, movie, or series.
 * Matches the clean header + 2-up action cards + stacked rounded pill rows layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenkaiMediaOptionsSheet(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    isSaved: Boolean = false,
    onDismiss: () -> Unit,
    onToggleSave: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onPlayNow: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToLibrary: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onPinToLibrary: (() -> Unit)? = null,
) {
    val haptics = LocalZenkaiHaptics.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF101012),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
        ) {
            // Header row: artwork + title/subtitle + heart/bookmark
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1C1C1F)),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        color = ZenkaiTokens.TextSubtitle,
                        fontFamily = ZenkaiInterFontFamily,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onToggleSave != null) {
                    IconButton(
                        onClick = {
                            haptics?.play(HapticCue.CONFIRM)
                            onToggleSave()
                        },
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isSaved) "Saved" else "Save",
                            tint = Color.White,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 2-up quick cards (Download / Play next)
            if (onDownload != null || onPlayNext != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (onDownload != null) {
                        OptionQuickCard(
                            label = "Download",
                            icon = Icons.Outlined.Download,
                            onClick = { haptics?.play(HapticCue.TAP); onDismiss(); onDownload() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (onPlayNext != null) {
                        OptionQuickCard(
                            label = "Play next",
                            icon = Icons.Outlined.QueueMusic,
                            onClick = { haptics?.play(HapticCue.CONFIRM); onDismiss(); onPlayNext() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Stacked rounded rows
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                onPlayNow?.let {
                    OptionPillRow("Play", Icons.Outlined.PlayArrow) { haptics?.play(HapticCue.PLAY); onDismiss(); it() }
                }
                onAddToLibrary?.let {
                    OptionPillRow(if (isSaved) "Saved in Library" else "Add to Library", Icons.Outlined.PlaylistAdd) {
                        haptics?.play(HapticCue.CONFIRM); onDismiss(); it()
                    }
                }
                onAddToQueue?.let {
                    OptionPillRow("Add to queue", Icons.Outlined.QueueMusic) { haptics?.play(HapticCue.CONFIRM); onDismiss(); it() }
                }
                onStartRadio?.let {
                    OptionPillRow("Start radio", Icons.Outlined.Radio) { haptics?.play(HapticCue.TAP); onDismiss(); it() }
                }
                onPinToLibrary?.let {
                    OptionPillRow("Pin to library", Icons.Outlined.PushPin) { haptics?.play(HapticCue.CONFIRM); onDismiss(); it() }
                }
                onShare?.let {
                    OptionPillRow("Share", Icons.Outlined.Share) { haptics?.play(HapticCue.TAP); onDismiss(); it() }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun OptionQuickCard(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1A1C))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(21.dp))
        Text(
            text = label,
            color = Color.White,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun OptionPillRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1A1A1C))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            color = Color.White,
            fontFamily = ZenkaiInterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
    }
}
