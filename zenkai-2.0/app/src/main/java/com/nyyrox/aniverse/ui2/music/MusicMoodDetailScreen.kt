package com.nyyrox.aniverse.ui2.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.innertubex.pages.PlaylistItem
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.nyyrox.aniverse.data.music.MusicRepository
import com.nyyrox.aniverse.ui2.motion.HapticCue
import com.nyyrox.aniverse.ui2.motion.LocalZenkaiHaptics
import com.nyyrox.aniverse.ui2.theme.ZenkaiInterFontFamily
import com.nyyrox.aniverse.ui2.theme.ZenkaiTokens
import java.util.concurrent.ConcurrentHashMap

data class MoodDetailSection(
    val title: String,
    val playlists: List<MusicCollectionRequest>,
)

object MusicExploreCache {
    val tileCovers = ConcurrentHashMap<String, Pair<String?, String?>>()
    val moodSections = ConcurrentHashMap<String, List<MoodDetailSection>>()
}

private val MoodDescriptions = mapOf(
    "Chill" to "Low-tempo, low-pressure listening — downtempo electronica, soft indie, quiet soul and lo-fi beats for unhurried moments.",
    "Focus" to "Music engineered to stay in the background: ambient, modern classical, instrumental hip-hop and minimal electronica.",
    "Workout" to "High-energy beats and driving hooks built to keep your pace steady from warm-up to the final rep.",
    "Party" to "Dancefloor favorites, club anthems and crowd-pleasers made to keep the night moving.",
    "Romance" to "Warm vocals, timeless ballads and slow grooves set for late nights and quiet moments.",
    "Sad" to "Honest lyrics and stripped-back arrangements for reflective days when you just want to feel the music.",
    "Sleep" to "Gentle ambient textures, soft piano and calming soundscapes designed to help you wind down.",
    "Energize" to "Bright synths, punchy drums and feel-good anthems to lift the mood instantly.",
    "Feel good" to "Sunny hooks and upbeat favorites curated to put a smile on your face.",
    "Commute" to "Easygoing playlists and sing-along classics built for the road or train.",
    "Gaming" to "Adrenaline-charged phonk, synthwave and electronic cuts for deep gaming sessions.",
)

/**
 * Mochy-inspired Mood / Genre Explore Detail screen.
 * Features collapsing top bar, tinted gradient wash, editorial description,
 * smooth fade-in rows, cached playlists, and animated three-dot loading indicator.
 */
@Composable
fun MusicMoodDetailScreen(
    title: String,
    baseQuery: String,
    tint: Color,
    hasMiniPlayer: Boolean = false,
    onBack: () -> Unit,
    onOpenCollection: (MusicCollectionRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalZenkaiHaptics.current
    val listState = rememberLazyListState()
    val showCompactTitle by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140 }
    }

    val sections = remember(title) { mutableStateListOf<MoodDetailSection>() }
    var isLoading by remember(title) { mutableStateOf(true) }

    val description = MoodDescriptions[title]
        ?: "Curated playlists, community mixes and standout selections inspired by $title."

    LaunchedEffect(title) {
        val cached = MusicExploreCache.moodSections[title]
        if (!cached.isNullOrEmpty()) {
            sections.clear()
            sections.addAll(cached)
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        sections.clear()
        val queries = listOf(
            "Featured $title" to "$title playlist",
            "From the community" to "$baseQuery",
            "Top $title vibes" to "best $title music mix",
        )
        val collected = mutableListOf<MoodDetailSection>()
        for ((rowTitle, q) in queries) {
            val items = MusicRepository.search(q, SearchFilter.COMMUNITY_PLAYLISTS)
                .getOrNull()?.items.orEmpty()
                .filterIsInstance<PlaylistItem>()
                .take(12)
                .map { pl ->
                    MusicCollectionRequest(
                        id = pl.playlistId.ifBlank { pl.id },
                        title = pl.title,
                        subtitle = pl.author?.name ?: "YouTube Music",
                        imageUrl = upgradeMusicArtUrl(pl.thumbnail, 600),
                        kind = MusicCollectionKind.PLAYLIST,
                    )
                }
            if (items.isNotEmpty()) {
                val sec = MoodDetailSection(rowTitle, items)
                collected.add(sec)
                sections.add(sec)
            }
        }
        if (collected.isNotEmpty()) {
            MusicExploreCache.moodSections[title] = collected
        }
        isLoading = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to tint.copy(alpha = 0.65f),
                    0.34f to tint.copy(alpha = 0.16f),
                    0.62f to ZenkaiTokens.Background,
                    1.0f to ZenkaiTokens.Background,
                ),
            ),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 64.dp,
                bottom = ZenkaiTokens.bottomChromeHeight(hasMiniPlayer) + 28.dp,
            ),
        ) {
            item(key = "header_block") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 14.dp),
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontFamily = ZenkaiInterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        letterSpacing = (-0.05).em,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = description,
                        color = ZenkaiTokens.TextSubtitle,
                        fontFamily = ZenkaiInterFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }

            items(sections, key = { it.title }) { sec ->
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(340)),
                ) {
                    Column(modifier = Modifier.padding(bottom = 22.dp)) {
                        Text(
                            text = sec.title,
                            color = Color.White,
                            fontFamily = ZenkaiInterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.03).em,
                            modifier = Modifier.padding(horizontal = ZenkaiTokens.ScreenSidePadding, vertical = 8.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(sec.playlists, key = { "${sec.title}_${it.id}" }) { pl ->
                                Column(
                                    modifier = Modifier
                                        .width(138.dp)
                                        .clickable {
                                            haptics?.play(HapticCue.TAP)
                                            onOpenCollection(pl)
                                        },
                                ) {
                                    AsyncImage(
                                        model = pl.imageUrl,
                                        contentDescription = pl.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(138.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF18181A)),
                                    )
                                    Spacer(Modifier.height(7.dp))
                                    Text(
                                        text = pl.title,
                                        color = ZenkaiTokens.TextPrimaryCard,
                                        fontFamily = ZenkaiInterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = pl.subtitle,
                                        color = ZenkaiTokens.TextSubtitle,
                                        fontFamily = ZenkaiInterFontFamily,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                item(key = "dots_loader") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ThreeDotPulseLoader()
                    }
                }
            }
        }

        // Fixed top back button + collapsing compact title
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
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
            AnimatedVisibility(visible = showCompactTitle, enter = fadeIn(tween(180))) {
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = ZenkaiInterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    letterSpacing = (-0.03).em,
                )
            }
        }
    }
}

@Composable
fun ThreeDotPulseLoader(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "dots")
    val p1 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600, 0, LinearEasing), RepeatMode.Reverse), label = "d1")
    val p2 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600, 180, LinearEasing), RepeatMode.Reverse), label = "d2")
    val p3 by inf.animateFloat(0.25f, 1f, infiniteRepeatable(tween(600, 360, LinearEasing), RepeatMode.Reverse), label = "d3")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(p1, p2, p3).forEach { a ->
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(a)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}
