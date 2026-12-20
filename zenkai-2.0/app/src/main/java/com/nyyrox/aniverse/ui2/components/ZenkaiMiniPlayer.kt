package com.nyyrox.aniverse.ui2.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.theme.ZenkaiTheme
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeState

/**
 * Floating stadium frosted-glass MiniPlayer.
 * Reference: Dimensions.kt:22 (64dp), BottomSheet.kt:116 (48dp swipe), components.md.
 */
@Composable
fun ZenkaiMiniPlayer(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onExpand: () -> Unit,
    onDismiss: () -> Unit = {},
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val density = LocalDensity.current
    val swipeCommitPx = with(density) { 48.dp.toPx() } // BottomSheet.kt:116

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ZenkaiTokens.NavBarMarginH)
            .padding(bottom = ZenkaiTokens.MiniPlayerBottomSpacing),
    ) {
        FrostedChromeGlass(
            hazeState = hazeState,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .height(ZenkaiTokens.MiniPlayerHeight)
                .press3D(maxTilt = 4f, pressedScale = 0.985f)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragX = 0f },
                        onDragEnd = {
                            if (dragX < -swipeCommitPx) {
                                haptics?.play(HapticCue.SKIP)
                                onNext()
                            } else if (dragX > swipeCommitPx) {
                                haptics?.play(HapticCue.SKIP)
                                onPrev()
                            }
                            dragX = 0f
                        },
                        onDragCancel = { dragX = 0f },
                    ) { _, dx -> dragX += dx }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { dragY = 0f },
                        onDragEnd = {
                            if (dragY < -swipeCommitPx) {
                                haptics?.play(HapticCue.SHEET_OPEN)
                                onExpand()
                            } else if (dragY > swipeCommitPx) {
                                haptics?.play(HapticCue.SHEET_CLOSE)
                                onDismiss()
                            }
                            dragY = 0f
                        },
                        onDragCancel = { dragY = 0f },
                    ) { _, dy -> dragY += dy }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        haptics?.play(HapticCue.SHEET_OPEN)
                        onExpand()
                    },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(ZenkaiTokens.GridThumbnailCornerRadius))
                        .background(ZenkaiTokens.SurfaceVariant),
                )
                Spacer(Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        color = ZenkaiTokens.TextIconMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = {
                        haptics?.play(if (isPlaying) HapticCue.PAUSE else HapticCue.PLAY)
                        onTogglePlayPause()
                    },
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
                IconButton(
                    onClick = {
                        haptics?.play(HapticCue.SKIP)
                        onNext()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ZenkaiMiniPlayerPreview() {
    ZenkaiTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(ZenkaiTokens.Background)
                .padding(vertical = 16.dp),
        ) {
            ZenkaiMiniPlayer(
                title = "Sample Track",
                subtitle = "Artist Name",
                artworkUrl = null,
                isPlaying = true,
                onTogglePlayPause = {},
                onNext = {},
                onPrev = {},
                onExpand = {},
            )
        }
    }
}
