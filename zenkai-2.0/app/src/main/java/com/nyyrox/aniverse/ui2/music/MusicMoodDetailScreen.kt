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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
    val playlistCollageCovers = ConcurrentHashMap<String, Pair<List<String>, Int>>()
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

private val MoodSubQueries: Map<String, List<Pair<String, String>>> = mapOf(
    "Focus" to listOf(
        "Flow state" to "lofi flow state focus",
        "From the community" to "deep focus study playlist",
        "Classical focus" to "classical focus piano",
        "Quiet songs" to "quiet acoustic easy songs",
        "Intense + invigorating" to "classic rock electronic focus instrumentals",
        "Jazz focus" to "jazz focus jazzhop studies",
        "Ambient + atmospheric" to "ambient minimum deep focus",
        "Reading" to "classical reading chamber music",
        "Genre instrumentals" to "downtempo instrumental covers",
    ),
    "Chill" to listOf(
        "Coffee shop blends" to "coffee shop chill blend",
        "From the community" to "chill vibes community playlist",
        "Chill pop" to "chill pop unwind",
        "Relaxing R&B & soul" to "chill rnb soothing soul",
        "Mellow indie & alt" to "mellow indie yoga chill",
        "Peaceful bedtime" to "classical sleeping relaxing evening",
        "Laidback + acoustic" to "classic easy rock acoustic covers",
        "Unwind + explore" to "soft rock ballads smooth jazz",
        "Mindfulness & meditation" to "zen meditation tranquil spa",
    ),
    "Workout" to listOf(
        "High energy" to "workout gym hype playlist",
        "From the community" to "gym workout best mix",
        "Cardio & running" to "running cardio bpm music",
        "Strength & lifting" to "heavy lifting rap rock gym",
        "Warm-up" to "upbeat warmup pop dance",
        "Cool-down" to "post workout chill stretch",
    ),
    "Party" to listOf(
        "Dancefloor hits" to "party dancefloor hits",
        "From the community" to "weekend party playlist mix",
        "Club anthems" to "club edm house anthems",
        "Hip-hop party" to "hip hop turn up party",
        "Throwback party" to "2000s throwback party hits",
        "Late night grooves" to "late night dance groove",
    ),
    "Romance" to listOf(
        "Late night slow jams" to "romantic slow jams rnb",
        "From the community" to "love songs romantic playlist",
        "Acoustic love" to "acoustic love ballads",
        "Timeless classics" to "classic romantic love songs",
        "Soft pop romance" to "romantic pop duets",
        "Candlelight instrumental" to "romantic piano instrumental",
    ),
    "Sad" to listOf(
        "Late night feels" to "sad late night songs",
        "From the community" to "sad emotional heartbreak playlist",
        "Acoustic melancholy" to "sad acoustic indie",
        "Rainy day" to "rainy day mellow songs",
        "Piano & strings" to "sad piano instrumental",
        "Quiet reflection" to "emotional ballads playlist",
    ),
    "Sleep" to listOf(
        "Deep sleep" to "deep sleep ambient music",
        "From the community" to "sleep calm relaxing playlist",
        "Soft piano" to "soft piano sleep",
        "Nature & rain" to "rain sounds sleep calm",
        "Ambient drift" to "ambient drone sleep",
        "Bedtime classical" to "bedtime classical lullaby",
    ),
)

/**
 * Mochy-inspired Mood / Genre Explore Detail screen.
 * Features collapsing top bar, soft gradient scrim, rich sub-category rows,
 * large tilted-cover "From the community" collage cards, fade-in rows, and caching.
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
    val collapseFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 190f).coerceIn(0f, 1f)
        }
    }
    val showCompactTitle = collapseFraction > 0.25f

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
        val queries = MoodSubQueries[title] ?: listOf(
            "Featured $title" to "$title playlist",
            "From the community" to baseQuery,
            "Essential $title" to "best $title music mix",
            "Chill $title" to "chill $title vibes",
            "Upbeat $title" to "upbeat $title hits",
            "Late night $title" to "late night $title",
            "Top $title classics" to "classic $title songs",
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
                        .graphicsLayer {
                            alpha = (1f - collapseFraction * 1.35f).coerceIn(0f, 1f)
                            translationY = -collapseFraction * 18f
                        }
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
                        val isCommunity = sec.title.equals("From the community", ignoreCase = true)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ZenkaiTokens.ScreenSidePadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(sec.playlists, key = { "${sec.title}_${it.id}" }) { pl ->
                                if (isCommunity) {
                                    CommunityCollageCard(pl) {
                                        haptics?.play(HapticCue.TAP)
                                        onOpenCollection(pl)
                                    }
                                } else {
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

        // Soft top feathered fade + blur scrim behind fixed back button + compact title
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = (0.28f + 0.66f * collapseFraction).coerceIn(0f, 0.94f)),
                        0.55f to Color.Black.copy(alpha = (0.12f + 0.58f * collapseFraction).coerceIn(0f, 0.72f)),
                        1.0f to Color.Transparent,
                    ),
                ),
        )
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
            Text(
                text = title,
                color = Color.White,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                letterSpacing = (-0.03).em,
                modifier = Modifier.graphicsLayer {
                    val t = ((collapseFraction - 0.30f) / 0.55f).coerceIn(0f, 1f)
                    alpha = t
                    translationY = (1f - t) * -14f
                },
            )
        }
    }
}

@Composable
private fun CommunityCollageCard(
    item: MusicCollectionRequest,
    onClick: () -> Unit,
) {
    val cached = MusicExploreCache.playlistCollageCovers[item.id]
    var covers by remember(item.id) { mutableStateOf(cached?.first.orEmpty()) }
    var songCount by remember(item.id) { mutableStateOf(cached?.second ?: 0) }

    LaunchedEffect(item.id) {
        if (cached != null && cached.first.isNotEmpty()) return@LaunchedEffect
        val page = MusicRepository.getPlaylist(item.id).getOrNull()
        val songs = page?.items?.items?.filterIsInstance<SongItem>().orEmpty()
        val urls = songs.mapNotNull { it.thumbnail?.takeIf { u -> u.isNotBlank() }?.let { u -> upgradeMusicArtUrl(u, 360) } }
            .distinct()
            .take(5)
        if (urls.isNotEmpty()) {
            MusicExploreCache.playlistCollageCovers[item.id] = urls to songs.size
            covers = urls
            songCount = songs.size
        }
    }

    val tileUrls = if (covers.isNotEmpty()) covers else listOfNotNull(item.imageUrl)
    fun urlAt(i: Int): String? = tileUrls.getOrNull(i % tileUrls.size.coerceAtLeast(1))

    Box(
        modifier = Modifier
            .width(248.dp)
            .height(252.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF111113))
            .clickable(onClick = onClick),
    ) {
        // Diagonal 5-image tilted mosaic grid (distinct songs from the playlist)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .padding(horizontal = 8.dp)
                .alpha(0.95f)
                .graphicsLayer {
                    rotationZ = 24f
                    scaleX = 1.24f
                    scaleY = 1.24f
                    translationY = -18f
                },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CollageTile(urlAt(0), 86.dp)
                CollageTile(urlAt(1), 86.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CollageTile(urlAt(2), 86.dp)
                CollageTile(urlAt(3), 86.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CollageTile(urlAt(4), 86.dp)
                CollageTile(urlAt(0), 86.dp)
            }
        }

        // Smooth dark bottom gradient behind title & song count
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to Color(0xFF0C0C0E).copy(alpha = 0.55f),
                        0.72f to Color(0xFF0C0C0E).copy(alpha = 0.94f),
                        1.0f to Color(0xFF0C0C0E),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = item.title,
                color = Color.White,
                fontFamily = ZenkaiInterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                letterSpacing = (-0.03).em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (songCount > 0) "$songCount songs" else item.subtitle,
                color = ZenkaiTokens.TextSubtitle,
                fontFamily = ZenkaiInterFontFamily,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CollageTile(url: String?, sizeDp: androidx.compose.ui.unit.Dp) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1D1D20)),
    )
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
