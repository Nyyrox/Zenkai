package com.nyyrox.aniverse.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.getAllTimeStats
import com.nyyrox.aniverse.data.getDailyStats
import com.nyyrox.aniverse.data.getWeeklyStats
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.ui.components.*
import com.nyyrox.aniverse.ui.components.decorations.ApngDecorationImage
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import com.nyyrox.aniverse.viewmodel.MainViewModel
import com.nyyrox.aniverse.data.ascension.*

/** Profile card, progress and watch time shown above the settings groups. */
@Composable
internal fun ZenkaiProfileHeader(vm: MainViewModel, avatarUrl: String, actions: ZenkaiSettingsActions) {
    val c = zkColors
    val user = vm.userProfile
    val loggedIn = vm.authState is AuthState.LoggedIn
    val progress = getLevelProgress(maxOf(user.totalXp, user.exp))
    val rank = getHunterRank(progress.level)

    Column(Modifier.fillMaxWidth().zkEnter(0).clip(RoundedCornerShape(25.dp)).background(c.card)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                user.equippedTitle?.takeIf { it.isNotBlank() } ?: "Choose a badge", color = c.ink, fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .zkPressable { actions.customize(CustomizeTab.BADGE_ID) }
                    .clip(CircleShape).background(c.cardHigh).padding(horizontal = 12.dp, vertical = 5.dp),
            )
            if (user.bio.isNotBlank()) {
                Text(
                    user.bio, color = c.muted, fontSize = 13.sp, textAlign = TextAlign.Center,
                    maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp),
                )
            }

            Column(Modifier.fillMaxWidth().padding(top = 16.dp).zkPressable { actions.navigate("ascension") }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Level ${progress.level}, ${rank.name}", color = c.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Text("${progress.xpIntoCurrentLevel} / ${progress.xpNeededForThisLevel} XP", color = c.muted, fontSize = 12.sp)
                }
                Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(10.dp).clip(CircleShape).background(c.cardHigh)) {
                    Box(Modifier.fillMaxWidth((progress.percent / 100f).coerceIn(0f, 1f)).fillMaxHeight().background(c.ink))
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                ProfileStat(vm.watchlist.count { it.status.equals("completed", true) }, "Completed")
                ProfileStat(vm.watchlist.count { it.status.equals("watching", true) }, "Watching")
                ProfileStat(vm.watchlist.count { it.status.equals("planning", true) }, "Planning")
                ProfileStat(user.streakCount, "Day streak")
            }
        }
    }

    var period by rememberSaveable { mutableStateOf(0) }
    val time = vm.timeSpentRecord
    val stats = when (period) {
        1 -> time.getDailyStats()
        2 -> time.getWeeklyStats()
        else -> time.getAllTimeStats()
    }

    ZkGroup(Modifier.zkEnter(1)) {
        ZkRow(Icons.Default.Edit, "Edit profile", "Name, bio, avatar and banner", onClick = { actions.customize(0) })
        if (!loggedIn) ZkRow(Icons.Default.CloudUpload, "Sign in", "Sync your history and library", onClick = actions.login)
        ZkChoiceRow(
            Icons.Default.Schedule, "Watch time: ${stats.formattedTotal.ifBlank { "0m" }}",
            "Anime ${stats.formattedAnime.ifBlank { "0m" }}, movies and TV ${stats.formattedMovies.ifBlank { "0m" }}, " +
                "manga ${stats.formattedManga.ifBlank { "0m" }}, novels ${stats.formattedNovel.ifBlank { "0m" }}",
            listOf(0 to "All time", 1 to "Today", 2 to "Week"), period,
        ) { period = it }
    }
}

@Composable
private fun RowScope.ProfileStat(value: Int, label: String) {
    Column(Modifier.weight(1f).padding(horizontal = 3.dp).clip(RoundedCornerShape(14.dp)).background(zkColors.cardHigh).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", color = zkColors.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = zkColors.muted, fontSize = 11.5.sp)
    }
}

/**
 * Profile page shell: full-width banner with parallax, blur on scroll and stretch on pull,
 * plus a frosted bar that picks up the avatar and name once the banner has gone.
 */
@Composable
internal fun ZkProfileScaffold(
    vm: MainViewModel,
    avatarUrl: String,
    showHero: Boolean,
    onBack: (() -> Unit)?,
    bottomPadding: Dp,
    actions: ZenkaiSettingsActions,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = zkColors
    val user = vm.userProfile
    val loggedIn = vm.authState is AuthState.LoggedIn
    val name = user.displayName.ifBlank { if (loggedIn) "Zenkai User" else "Guest" }
    val frame = getResolvedFrameUrl(user.avatarDecorationId ?: user.avatarFrameId)
    val scroll = rememberScrollState()
    val backdrop = rememberGraphicsLayer()
    val haptics = rememberZkHaptics()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val range = with(LocalDensity.current) { 180.dp.toPx() }
    val progress = { if (showHero) (scroll.value / range).coerceIn(0f, 1f) else 1f }
    val docked by remember(showHero) { derivedStateOf { !showHero || scroll.value > range * 0.85f } }
    LaunchedEffect(docked) { if (showHero && scroll.value > 0) haptics.tick() }

    var pull by remember { mutableFloatStateOf(0f) }
    val stretch = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pull <= 0f || available.y >= 0f) return Offset.Zero
                val used = maxOf(available.y, -pull)
                pull += used
                return Offset(0f, used)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f || source != NestedScrollSource.Drag) return Offset.Zero
                pull = (pull + available.y * 0.4f).coerceAtMost(range)
                return Offset(0f, available.y)
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull <= 0f) return Velocity.Zero
                animate(pull, 0f, animationSpec = spring(dampingRatio = 0.6f)) { v, _ -> pull = v }
                return available
            }
        }
    }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .zkBackdropSource(backdrop)
                .background(c.bg)
                .nestedScroll(stretch)
                .verticalScroll(scroll),
        ) {
            if (showHero) {
                val extra = with(LocalDensity.current) { pull.coerceAtLeast(0f).toDp() }
                Box(Modifier.fillMaxWidth().height(300.dp + statusTop + extra)) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationY = scroll.value * 0.5f
                                val zoom = 1f + pull / range * 0.25f
                                scaleX = zoom
                                scaleY = zoom
                                if (Build.VERSION.SDK_INT >= 31) {
                                    val r = progress() * 24.dp.toPx()
                                    renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Clamp) else null
                                }
                            }
                            .background(c.cardHigh)
                            .zkPressable(pressedScale = 1.06f) { actions.customize(3) }
                    ) {
                        if (user.bannerUrl.isNotBlank()) {
                            AsyncImage(user.bannerUrl, "Edit banner", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    // fade the banner into the page; no pointer input, so taps reach the banner
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0f to c.bg.copy(alpha = 0.45f), 0.3f to Color.Transparent,
                                0.55f to c.bg.copy(alpha = 0.3f), 1f to c.bg,
                            )
                        )
                    )
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .graphicsLayer {
                                val p = progress()
                                alpha = 1f - p
                                scaleX = 1f - p * 0.2f
                                scaleY = 1f - p * 0.2f
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(116.dp).zkPressable(pressedScale = 0.9f) { actions.customize(1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                avatarUrl, "Edit avatar", Modifier.size(108.dp).clip(CircleShape).background(c.cardHigh),
                                contentScale = ContentScale.Crop,
                            )
                            if (frame != null) {
                                ApngDecorationImage(
                                    url = frame, contentDescription = null,
                                    modifier = Modifier.wrapContentSize(Alignment.Center, unbounded = true).requiredSize(136.dp),
                                )
                            }
                        }
                        Row(
                            Modifier.padding(top = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TextEffectRenderer(
                                effectId = user.textEffectId, text = name,
                                fontId = user.equippedFontStyle, colorId = user.nameColor,
                                fontSize = 28.sp, fontWeight = FontWeight.Bold,
                            )
                            if (loggedIn && vm.cloudProfile?.isVerified == true) AnimatedVerifiedBadge(size = 20.dp)
                        }
                        if (user.username.isNotBlank()) {
                            Text("@${user.username.removePrefix("@")}", color = c.muted, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(statusTop + 68.dp))
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
                Spacer(Modifier.height(bottomPadding))
            }
        }

        ZkTopBlur(
            source = backdrop,
            height = statusTop + 80.dp,
            tint = c.bg,
            modifier = Modifier.graphicsLayer { alpha = progress() },
            redrawKey = { scroll.value },
        )

        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = statusTop + 10.dp).height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Box(
                    Modifier.size(44.dp).zkPressable(pressedScale = 0.88f, onClick = onBack)
                        .clip(CircleShape).background(c.cardHigh),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = c.ink, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(12.dp))
            }
            AnimatedVisibility(
                visible = docked,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        avatarUrl, null, Modifier.size(34.dp).clip(CircleShape).background(c.cardHigh),
                        contentScale = ContentScale.Crop,
                    )
                    Text(
                        name, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
        }
    }
}
