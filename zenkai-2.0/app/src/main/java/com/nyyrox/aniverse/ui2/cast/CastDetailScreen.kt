package com.nyyrox.aniverse.ui2.cast

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.ui2.components.CollapsingTopBarDefaults
import com.nyyrox.aniverse.ui2.components.SettingsGroupLabel
import com.nyyrox.aniverse.ui2.detail.CardTransitionKind
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.motion.press3D
import com.nyyrox.aniverse.ui2.search.SearchItem
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

@Composable
fun CastDetailScreen(
    state: CastDetailUiState,
    onBack: () -> Unit,
    onSelectWork: (SearchItem, CardTransitionKind, Rect?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val listState = rememberLazyListState()
    val localHazeState = remember { HazeState() }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val scrollProgress by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZenkaiTokens.Background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(localHazeState),
        ) {
            // Subtle blurred portrait wash matching MediaDetailScreen
        if (!state.photoUrl.isNullOrBlank()) {
            val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(40.dp)
            } else {
                Modifier
            }
            AsyncImage(
                model = state.photoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.16f)
                    .then(blurMod),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to state.washDominant.copy(alpha = 0.34f * (1f - scrollProgress).coerceAtLeast(0.35f)),
                        0.45f to state.washTop.copy(alpha = 0.24f),
                        0.85f to ZenkaiTokens.Background.copy(alpha = 0.94f),
                        1f to ZenkaiTokens.Background,
                    ),
                ),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusBarTop + 64.dp,
                bottom = 48.dp,
            ),
        ) {
            item(key = "cast_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 112.dp, height = 152.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(ZenkaiTokens.SurfaceVariant),
                    ) {
                        if (!state.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = state.photoUrl,
                                contentDescription = state.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.name,
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            letterSpacing = (-0.05).em,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!state.nativeName.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = state.nativeName,
                                color = ZenkaiTokens.TextSubtitle,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!state.roleLine.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = state.roleLine,
                                color = ZenkaiTokens.TextPrimaryCard,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (state.metaLine.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = state.metaLine,
                                color = ZenkaiTokens.TextSubtitle,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
            }

            if (state.isLoading) {
                item(key = "cast_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            } else if (!state.error.isNullOrBlank()) {
                item(key = "cast_error") {
                    Text(
                        text = state.error,
                        color = ZenkaiTokens.TextIconMuted,
                        fontFamily = ZenkaiInterFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 20.dp),
                    )
                }
            }

            if (state.bio.isNotBlank()) {
                item(key = "cast_bio") {
                    var expanded by remember(state.item.id) { mutableStateOf(false) }
                    var canExpand by remember(state.item.id) { mutableStateOf(false) }
                    Spacer(Modifier.height(8.dp))
                    SettingsGroupLabel("About")
                    Text(
                        text = state.bio,
                        color = ZenkaiTokens.TextPrimaryCard,
                        fontFamily = ZenkaiInterFontFamily,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        maxLines = if (expanded) Int.MAX_VALUE else 5,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { res ->
                            if (!expanded && res.hasVisualOverflow) {
                                canExpand = true
                            }
                        },
                        modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp),
                    )
                    if (canExpand || expanded) {
                        Text(
                            text = if (expanded) "Show less" else "Show more",
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptics?.play(HapticCue.TAP)
                                    expanded = !expanded
                                }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                        )
                    }
                }
            }

            state.voiceActor?.let { va ->
                item(key = "cast_va") {
                    Spacer(Modifier.height(10.dp))
                    SettingsGroupLabel("Voice Actor")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(ZenkaiTokens.SurfaceVariant),
                        ) {
                            if (!va.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = va.imageUrl,
                                    contentDescription = va.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = va.title,
                                color = Color.White,
                                fontFamily = ZenkaiInterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                            )
                            Text(
                                text = va.subtitle,
                                color = ZenkaiTokens.TextSubtitle,
                                fontFamily = ZenkaiInterFontFamily,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }

            if (state.works.isNotEmpty()) {
                item(key = "cast_works_hdr") {
                    Spacer(Modifier.height(12.dp))
                    SettingsGroupLabel("${state.worksLabel} (${state.works.size})")
                }
                val rows = state.works.chunked(3)
                items(rows.size, key = { "work_row_$it" }) { rowIdx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rows[rowIdx].forEach { work ->
                            var cardBounds by remember { mutableStateOf<Rect?>(null) }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { cardBounds = it.boundsInRoot() }
                                    .press3D(maxTilt = 4f, pressedScale = 0.96f)
                                    .clickable {
                                        haptics?.play(HapticCue.TAP)
                                        onSelectWork(work, CardTransitionKind.MEDIA_CARD, cardBounds)
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(148.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(ZenkaiTokens.SurfaceVariant),
                                ) {
                                    if (!work.imageUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = work.imageUrl,
                                            contentDescription = work.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = work.title,
                                    color = ZenkaiTokens.TextPrimaryCard,
                                    fontFamily = ZenkaiInterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    letterSpacing = (-0.02).em,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (work.subtitle.isNotBlank()) {
                                    Text(
                                        text = work.subtitle,
                                        color = ZenkaiTokens.TextSubtitle,
                                        fontFamily = ZenkaiInterFontFamily,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        repeat(3 - rows[rowIdx].size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        }

        // Cast-specific compact blur: DstIn alpha mask forces 0% before the bottom pixel (zero line)
        if (scrollProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarTop + 44.dp)
                    .zIndex(1f)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        alpha = scrollProgress
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black,
                                0.30f to Color.Black,
                                0.82f to Color.Transparent,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    .hazeEffect(
                        state = localHazeState,
                        style = HazeStyle(
                            backgroundColor = Color.Transparent,
                            tint = HazeTint(Color.Black.copy(alpha = 0.05f)),
                            blurRadius = CollapsingTopBarDefaults.HazeProgressiveBlurRadius,
                        ),
                    ) {
                        progressive = HazeProgressive.verticalGradient(
                            startIntensity = 0.68f,
                            endIntensity = 0f,
                        )
                    }
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.28f),
                            0.45f to Color.Black.copy(alpha = 0.10f),
                            0.85f to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }

        // Top-left back button with readable frosted dark fill
        Box(
            modifier = Modifier
                .zIndex(2f)
                .statusBarsPadding()
                .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 12.dp)
                .size(ZenkaiTokens.RoundIconButtonSize)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable {
                    haptics?.play(HapticCue.TAP)
                    onBack()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
