package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.nyyrox.aniverse.data.ascension.getHunterRank
import com.nyyrox.aniverse.data.ascension.getLevelProgress
import com.nyyrox.aniverse.data.community.HubAuthorStats
import com.nyyrox.aniverse.data.community.HubFollowStatus
import com.nyyrox.aniverse.data.community.HubPost
import com.nyyrox.aniverse.data.community.HubRepository
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.data.supabase.CloudProfile
import com.nyyrox.aniverse.data.supabase.CloudWatchlistItem
import com.nyyrox.aniverse.ui.components.decorations.ApngDecorationImage
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PublicProfileScreen(
    userId: String,
    vm: MainViewModel,
    onBack: () -> Unit,
    onAnimeClick: ((Int) -> Unit)? = null,
    onMangaClick: ((String) -> Unit)? = null,
    onNovelClick: ((String) -> Unit)? = null,
    onDirectChatClick: ((String) -> Unit)? = null,
    onOpenHubPost: ((Long) -> Unit)? = null,
    showBackButton: Boolean = true,
    onCustomizeClick: (() -> Unit)? = null,
    onOpenMoments: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalAppColors.current
    val isDark = LocalIsDark.current

    val pageBg = colors.bg
    val cardElevated = colors.surfaceElevated
    val borderColor = colors.glass.border
    val textPrimary = colors.textPrimary
    val textSecondary = colors.textSecondary
    val textMuted = colors.textMuted
    val accent = colors.accent

    val (cleanTarget, nameHint) = remember(userId) {
        val trimmed = userId.trim()
        val match = Regex("""^(.*?)\s*\(@([^)]+)\)$""").find(trimmed)
        if (match != null) {
            val name = match.groupValues[1].trim()
            val handle = match.groupValues[2].trim()
            Pair(handle, name.ifBlank { handle })
        } else {
            val atMatch = Regex("""@(\w+)""").find(trimmed)
            if (atMatch != null) {
                Pair(atMatch.groupValues[1].trim(), trimmed.removePrefix("@"))
            } else {
                Pair(trimmed.removePrefix("@"), null)
            }
        }
    }

    val myUserId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId() ?: vm.userProfile.id
    val isSelf = cleanTarget.equals(vm.userProfile.username.removePrefix("@"), ignoreCase = true) ||
            cleanTarget.equals(vm.userProfile.displayName, ignoreCase = true) ||
            (!myUserId.isNullOrBlank() && cleanTarget.equals(myUserId, ignoreCase = true)) ||
            (nameHint != null && nameHint.equals(vm.userProfile.displayName, ignoreCase = true)) ||
            (nameHint != null && nameHint.equals(vm.userProfile.username.removePrefix("@"), ignoreCase = true)) ||
            cleanTarget.equals("self", ignoreCase = true) ||
            cleanTarget.equals("me", ignoreCase = true)

    var cloudProfile by remember { mutableStateOf<CloudProfile?>(null) }
    var publicWatchlist by remember { mutableStateOf<List<CloudWatchlistItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isWatchlistLoading by remember { mutableStateOf(true) }
    var isActivityLoading by remember(userId) { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var userComments by remember(userId) { mutableStateOf<List<com.nyyrox.aniverse.data.community.D1Comment>>(emptyList()) }
    var userPosts by remember(userId) { mutableStateOf<List<HubPost>>(emptyList()) }
    var userMoments by remember(userId) { mutableStateOf<List<com.nyyrox.aniverse.data.community.HubMoment>>(emptyList()) }
    var hubSubTab by remember(userId) { mutableIntStateOf(0) } // 0: Threads, 1: Moments
    var userPostVotes by remember(userId) { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var userPostBookmarks by remember(userId) { mutableStateOf<Set<Long>>(emptySet()) }
    var authorStats by remember(userId) { mutableStateOf(HubAuthorStats()) }
    var followStatus by remember(userId) { mutableStateOf(HubFollowStatus()) }
    var socialModalKind by remember { mutableStateOf<String?>(null) }
    var socialLoading by remember { mutableStateOf(false) }
    var followUsers by remember { mutableStateOf<List<com.nyyrox.aniverse.data.community.HubPostLiker>>(emptyList()) }
    var userLikesList by remember { mutableStateOf<List<com.nyyrox.aniverse.data.community.HubUserLikeEntry>>(emptyList()) }
    var openedHubPost by remember { mutableStateOf<HubPost?>(null) }
    var showInsightsDialog by remember { mutableStateOf(false) }
    var publicBadges by remember { mutableStateOf(com.nyyrox.aniverse.data.community.PublicProfileBadges()) }
    var selectedBadgeInfo by remember { mutableStateOf<com.nyyrox.aniverse.data.community.ZenkaiBadge?>(null) }
    var showCollectionDialog by remember { mutableStateOf(false) }
    var profileSectionTab by remember { mutableIntStateOf(0) } // 0: Posts & Comments, 1: Watchlist & Watching
    var editingMoment by remember { mutableStateOf<com.nyyrox.aniverse.data.community.HubMoment?>(null) }
    var isSavingMomentEdit by remember { mutableStateOf(false) }
    var deletingMomentId by remember { mutableStateOf<Long?>(null) }
    var activeReelsStartId by remember(userId) { mutableStateOf<Long?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0: All, 1: Watching, 2: Completed, 3: Planning
    val refreshScope = rememberCoroutineScope()

    fun openSocialList(kind: String) {
        val target = cloudProfile?.id ?: cleanTarget
        if (target.isBlank()) return
        socialModalKind = kind
        socialLoading = true
        followUsers = emptyList()
        userLikesList = emptyList()
        refreshScope.launch {
            if (kind == "likes") {
                userLikesList = HubRepository.fetchUserLikes(target)
            } else {
                followUsers = HubRepository.fetchFollowList(target, kind)
            }
            socialLoading = false
        }
    }

    fun loadAll(force: Boolean) {
        if (isSelf) {
            val effXp = maxOf(vm.userProfile.totalXp, vm.userProfile.exp)
            val effLvl = getLevelProgress(effXp).level
            cloudProfile = CloudProfile(
                id = myUserId ?: "local",
                displayName = vm.userProfile.displayName,
                username = vm.userProfile.username.removePrefix("@"),
                avatarUrl = vm.userProfile.avatarUrl,
                bannerUrl = vm.userProfile.bannerUrl,
                frame = vm.userProfile.avatarDecorationId ?: vm.userProfile.avatarFrameId,
                bio = vm.userProfile.bio,
                totalXp = effXp,
                level = if (effXp > 0L) effLvl else vm.userProfile.level,
                streakCount = vm.userProfile.streakCount,
                equippedTitle = vm.userProfile.equippedTitle,
                equippedTextEffect = vm.userProfile.textEffectId,
                equippedFontStyle = vm.userProfile.equippedFontStyle,
                nameColor = vm.userProfile.nameColor,
                isWatchlistPrivate = vm.userProfile.isWatchlistPrivate,
                isVerified = vm.cloudProfile?.isVerified ?: false
            )
            publicWatchlist = vm.watchlist.map { item ->
                CloudWatchlistItem(
                    id = item.animeId.toLong(),
                    userId = myUserId ?: "",
                    animeId = item.animeId,
                    title = item.title,
                    cover = item.cover,
                    banner = item.banner,
                    score = item.score,
                    episodes = item.episodes,
                    status = item.status,
                    progressEpisode = item.progressEpisode,
                    addedAt = item.addedAt.toString(),
                    updatedAt = item.updatedAt.toString()
                )
            }
            isLoading = false
            isWatchlistLoading = vm.watchlist.isEmpty() && !myUserId.isNullOrBlank()
            if (vm.watchlist.isEmpty() && !myUserId.isNullOrBlank()) {
                vm.fetchPublicWatchlist(myUserId) { list ->
                    if (list.isNotEmpty()) publicWatchlist = list
                    isWatchlistLoading = false
                }
            }
            if (force) {
                refreshScope.launch {
                    val target = myUserId ?: cleanTarget
                    if (target.isNotBlank()) {
                        userComments = com.nyyrox.aniverse.data.community.CommentsRepository.fetchUserComments(target)
                    }
                    if (!myUserId.isNullOrBlank()) {
                        vm.fetchPublicWatchlist(myUserId) { list ->
                            if (list.isNotEmpty()) publicWatchlist = list
                        }
                    }
                    isRefreshing = false
                }
            }
        } else {
            if (!force) {
                isLoading = true
                isWatchlistLoading = true
            }
            vm.fetchPublicProfile(cleanTarget, forceRefresh = true) { profile ->
                cloudProfile = profile
                isLoading = false
                val resolvedId = profile?.id?.takeIf { it.isNotBlank() } ?: cleanTarget
                vm.fetchPublicWatchlist(resolvedId) { list ->
                    publicWatchlist = list
                    isWatchlistLoading = false
                    isRefreshing = false
                }
                refreshScope.launch {
                    if (resolvedId.isNotBlank()) {
                        userComments = com.nyyrox.aniverse.data.community.CommentsRepository.fetchUserComments(resolvedId)
                    }
                }
            }
        }
    }

    LaunchedEffect(cleanTarget, isSelf) {
        loadAll(force = false)
    }

    LaunchedEffect(cloudProfile?.id, cleanTarget, isLoading) {
        val target = cloudProfile?.id?.takeIf { it.isNotBlank() }
        if (target == null) {
            if (!isLoading && cleanTarget.isBlank()) isActivityLoading = false
            return@LaunchedEffect
        }
        isActivityLoading = userPosts.isEmpty() && userMoments.isEmpty() && userComments.isEmpty()
        com.nyyrox.aniverse.data.community.BadgeAndAchievementRepository.getCachedPublicBadges(context, target)?.let {
            publicBadges = it
        }
        try {
            publicBadges = com.nyyrox.aniverse.data.community.BadgeAndAchievementRepository.fetchPublicBadges(context, target)
            userComments = com.nyyrox.aniverse.data.community.CommentsRepository.fetchUserComments(target)
            if (target != "local") {
                val tok = vm.supabaseRepo.getAuthToken()
                val feedRes = HubRepository.fetchFeed(uid = target, sort = "latest", token = tok, limit = 30)
                val momRes = HubRepository.fetchMoments(uid = target, sort = "latest", limit = 30, token = tok)
                userPosts = feedRes.posts
                userMoments = momRes.moments
                userPostVotes = feedRes.myVotes
                userPostBookmarks = feedRes.myBookmarks
                authorStats = HubRepository.fetchAuthorStats(target)
                followStatus = HubRepository.fetchFollowStatus(target, tok)
            }
        } finally {
            isActivityLoading = false
        }
    }

    // Resolved profile attributes matching Web PublicProfileCard
    val profile = cloudProfile
    val rawDisplayName = if (isSelf) {
        vm.userProfile.displayName.ifBlank { vm.userProfile.username.ifBlank { "Otaku" } }
    } else {
        profile?.displayName?.ifBlank { profile.username ?: nameHint ?: cleanTarget } ?: (nameHint ?: cleanTarget)
    }
    val displayName = remember(rawDisplayName) {
        val m = Regex("""^(.*?)\s*\(@([^)]+)\)$""").find(rawDisplayName)
        m?.groupValues?.get(1)?.trim()?.ifBlank { rawDisplayName } ?: rawDisplayName
    }

    val rawUsername = if (isSelf) {
        vm.userProfile.username.removePrefix("@").ifBlank { "otaku" }
    } else {
        profile?.username?.removePrefix("@")?.ifBlank { cleanTarget } ?: cleanTarget
    }
    val username = remember(rawUsername) {
        val m = Regex("""^(.*?)\s*\(@([^)]+)\)$""").find(rawUsername)
        val extracted = m?.groupValues?.get(2)?.trim() ?: rawUsername
        extracted.removePrefix("@").trim()
    }

    val bannerUrl = if (isSelf) vm.userProfile.bannerUrl else profile?.bannerUrl
    val avatarUrl = if (isSelf) {
        vm.userProfile.avatarUrl.takeIf { it.isNotBlank() } ?: ANILIST_TMDB_AVATARS[0]
    } else {
        profile?.avatarUrl?.takeIf { it.isNotBlank() } ?: ANILIST_TMDB_AVATARS[0]
    }

    val avatarFrame = if (isSelf) {
        vm.userProfile.avatarDecorationId ?: vm.userProfile.avatarFrameId
    } else {
        profile?.frame ?: profile?.avatarFrame ?: profile?.avatarDecoration
    }

    val textEffect = if (isSelf) vm.userProfile.textEffectId else (profile?.equippedTextEffect ?: profile?.textEffect)
    val fontStyle = if (isSelf) vm.userProfile.equippedFontStyle else profile?.equippedFontStyle
    val nameColor = if (isSelf) vm.userProfile.nameColor else profile?.nameColor

    val effectiveXp = if (isSelf) {
        maxOf(vm.userProfile.totalXp, vm.userProfile.exp)
    } else {
        maxOf(profile?.totalXp ?: 0L, profile?.exp ?: 0L)
    }

    val progress = remember(effectiveXp) { getLevelProgress(effectiveXp) }
    val effectiveLevel = if (effectiveXp > 0L) progress.level else (profile?.level ?: 1)
    val hunterRank = remember(effectiveLevel) { getHunterRank(effectiveLevel) }
    val equippedTitle = if (isSelf) {
        vm.userProfile.equippedTitle?.ifBlank { "Otaku" } ?: "Otaku"
    } else {
        profile?.equippedTitle?.ifBlank { "Otaku" } ?: "Otaku"
    }

    val streak = if (isSelf) {
        maxOf(vm.userProfile.streakCount, 1)
    } else {
        maxOf(profile?.streakCount ?: 1, 1)
    }

    val bio = if (isSelf) vm.userProfile.bio else profile?.bio
    val isWatchlistPrivate = if (isSelf) false else (profile?.isWatchlistPrivate == true)

    val completedCount = remember(publicWatchlist) {
        publicWatchlist.count { it.status.equals("completed", true) }
    }
    val watchingCount = remember(publicWatchlist) {
        publicWatchlist.count { it.status.equals("watching", true) || it.status.equals("current", true) }
    }
    val planningCount = remember(publicWatchlist) {
        publicWatchlist.count { it.status.equals("planning", true) || it.status.equals("plan_to_watch", true) }
    }

    val filteredList = remember(publicWatchlist, selectedTab) {
        when (selectedTab) {
            1 -> publicWatchlist.filter { it.status.equals("watching", true) || it.status.equals("current", true) }
            2 -> publicWatchlist.filter { it.status.equals("completed", true) }
            3 -> publicWatchlist.filter { it.status.equals("planning", true) || it.status.equals("plan_to_watch", true) }
            else -> publicWatchlist
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        if (isLoading && cloudProfile == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp)
            }
        } else {
            val deviceProfile = LocalZenkaiDeviceProfile.current
            @OptIn(ExperimentalMaterial3Api::class)
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    isRefreshing = true
                    loadAll(force = true)
                },
                modifier = Modifier.fillMaxSize()
            ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(deviceProfile.adaptiveColumns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = if (deviceProfile.usesRail) 28.dp else 90.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ── 1. HERO BANNER + CINEMATIC FADE ──
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .background(Color.Black)
                    ) {
                        if (!bannerUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = bannerUrl,
                                contentDescription = "Banner",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0x14FFFFFF), Color(0xFF0A0A0C), pageBg)
                                        )
                                    )
                            )
                        }

                        // Cinematic smooth vertical fade into page background
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.35f),
                                            Color.Transparent,
                                            pageBg.copy(alpha = 0.8f),
                                            pageBg
                                        )
                                    )
                                )
                        )

                        // Floating Top Bar: Back & Customize / Share
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showBackButton) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.5f))
                                        .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Spacer(Modifier.size(38.dp))
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSelf && onCustomizeClick != null) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.6f))
                                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                            .clickable { onCustomizeClick() }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Palette,
                                            contentDescription = "Customize",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Customize",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("Zenkai Profile", "https://zenkai.cfd/u/$username")
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "Profile link copied to clipboard", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.5f))
                                        .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // ── 2. AVATAR + IDENTITY + LEVEL PROGRESS (Web Layout) ──
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .offset(y = (-52).dp)
                    ) {
                        // Avatar Row with Overlapping Level Badge matching Web
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier.size(96.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                SubcomposeAsyncImage(
                                    model = avatarUrl,
                                    contentDescription = displayName,
                                    modifier = Modifier
                                        .size(86.dp)
                                        .clip(CircleShape)
                                        .border(4.dp, Color.Black, CircleShape),
                                    contentScale = ContentScale.Crop
                                )

                                val resolvedFrame = com.nyyrox.aniverse.ui.components.decorations.resolveAvatarOverlayUrl(avatarFrame)
                                if (resolvedFrame != null) {
                                    ApngDecorationImage(
                                        url = resolvedFrame,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .wrapContentSize(align = Alignment.Center, unbounded = true)
                                            .requiredSize(110.dp)
                                    )
                                }

                                // Small compact horizontal level badge
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .offset(y = 6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF141416))
                                        .border(1.dp, Color(0x24FFFFFF), CircleShape)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "LV",
                                            fontSize = 7.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFF9298A4),
                                            letterSpacing = 0.5.sp
                                        )
                                        Text(
                                            text = "$effectiveLevel",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            // Action buttons right aligned with avatar row
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isSelf) {
                                    Button(
                                        onClick = { (onCustomizeClick ?: onBack).invoke() },
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Palette,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Customize", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        // User Display Name with Shader Effect & Font Style + Verified Badge + Official/Equipped Badge Icons
                        FlowRow(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            TextEffectRenderer(
                                effectId = textEffect,
                                text = displayName,
                                fontId = fontStyle,
                                colorId = nameColor,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black
                            )
                            if (profile?.isVerified == true || (isSelf && vm.cloudProfile?.isVerified == true)) {
                                Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                                    com.nyyrox.aniverse.ui.components.AnimatedVerifiedBadge(size = 20.dp)
                                }
                            }
                            Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                                com.nyyrox.aniverse.ui.components.ProfileBadgesInlineRow(
                                    publicBadges = publicBadges,
                                    onBadgeClick = { selectedBadgeInfo = it }
                                )
                            }
                        }

                        // Handle (@username) + inline Followers / Following
                        Row(
                            modifier = Modifier.padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "@$username",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                                color = textMuted
                            )
                            Text(
                                text = "${followStatus.followersCount} Followers",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary,
                                modifier = Modifier.clickable { openSocialList("followers") }
                            )
                            Text(
                                text = "${followStatus.followingCount} Following",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary,
                                modifier = Modifier.clickable { openSocialList("following") }
                            )
                        }

                        // Bio text (clean, no container box)
                        if (!bio.isNullOrBlank()) {
                            Text(
                                text = bio,
                                fontSize = 13.sp,
                                color = textSecondary,
                                modifier = Modifier.padding(top = 8.dp),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else if (isSelf) {
                            Text(
                                text = "+ Add your anime quote or bio...",
                                fontSize = 12.sp,
                                fontStyle = FontStyle.Italic,
                                color = textMuted,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        } else {
                            Text(
                                text = "This otaku hasn't written a bio yet.",
                                fontSize = 12.sp,
                                fontStyle = FontStyle.Italic,
                                color = textMuted.copy(alpha = 0.7f),
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }

                        // Metadata Badges: Joined, Streak, Rank & Title
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(
                                    Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text("Joined October 3, 2026", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = textMuted)
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(
                                    Icons.Default.Whatshot,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text("${streak}d streak", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFFF59E0B))
                            }

                            Text("•", fontSize = 11.sp, color = textMuted)

                            Text(
                                text = "${hunterRank.name} ($equippedTitle)",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = hunterRank.color,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Level Progress HUD Bar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LEVEL $effectiveLevel",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    letterSpacing = 1.sp
                                )
                                val format = NumberFormat.getNumberInstance(Locale.US)
                                Text(
                                    text = "${format.format(progress.xpIntoCurrentLevel)} / ${format.format(progress.xpNeededForThisLevel)} XP",
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = textMuted
                                )
                            }

                            Spacer(Modifier.height(5.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.1f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction = (progress.percent / 100f).coerceIn(0.02f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFFF43F5E), Color(0xFFF59E0B))
                                            )
                                        )
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))
                    }
                }

                // ── 3B. COMPACT HUB INSIGHTS & TWO-SIDED PROFILE TABS ──
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Single-row profile actions below level grid (View Insights + My Badges for self, Follow + Message for others)
                        if (isSelf) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .mochyPress { showInsightsDialog = true }
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF141416))
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "View Insights",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .mochyPress { showCollectionDialog = true }
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF141416))
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "My Badges",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        } else if (profile?.id?.isNotBlank() == true && profile.id != "local") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (followStatus.following) Color(0xFF1C1C1F) else Color.White)
                                        .clickable {
                                            val targetUid = profile.id
                                            val prev = followStatus
                                            followStatus = prev.copy(
                                                following = !prev.following,
                                                followersCount = (prev.followersCount + if (prev.following) -1 else 1).coerceAtLeast(0)
                                            )
                                            refreshScope.launch {
                                                val tok = vm.supabaseRepo.getValidAuthToken()
                                                if (tok.isNullOrBlank()) {
                                                    followStatus = prev
                                                    Toast.makeText(context, "Sign in to follow users", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    val res = HubRepository.toggleFollow(tok, targetUid)
                                                    if (res == null) followStatus = prev
                                                    else followStatus = followStatus.copy(following = res.first, followersCount = res.second)
                                                }
                                            }
                                        }
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when {
                                            followStatus.following -> "Following"
                                            followStatus.followsMe -> "Follow Back"
                                            else -> "Follow"
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (followStatus.following) Color(0xFFA1A1AA) else Color.Black
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF141416))
                                        .clickable {
                                            val resolved = profile ?: cloudProfile
                                            if (resolved != null) {
                                                vm.activeDmPartnerProfile = resolved
                                                vm.cacheProfile(resolved)
                                            }
                                            val partnerId = resolved?.id ?: cleanTarget
                                            onDirectChatClick?.invoke(partnerId)
                                        }
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Message",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Two-sided Switcher: Posts & Comments | Watchlist & Watching
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF141418))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val actSelected = profileSectionTab == 0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .mochyPress { profileSectionTab = 0 }
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (actSelected) Color.White else Color.Transparent)
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Posts & Comments (${userPosts.size + userComments.size})",
                                    fontSize = 11.5.sp,
                                    fontWeight = if (actSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (actSelected) Color.Black else textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val wlSelected = profileSectionTab == 1
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .mochyPress { profileSectionTab = 1 }
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (wlSelected) Color.White else Color.Transparent)
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Watchlist (${if (isWatchlistPrivate) "Private" else publicWatchlist.size})",
                                    fontSize = 11.5.sp,
                                    fontWeight = if (wlSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (wlSelected) Color.Black else textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (isSelf) {
                            val isPrivateNow = vm.userProfile.isWatchlistPrivate
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFF141418))
                                    .clickable {
                                        vm.updatePrivacySettings(isWatchlistPrivate = !isPrivateNow)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isPrivateNow) "Watchlist Visibility: Private (Tap to make Public)" else "Watchlist Visibility: Public (Tap to make Private)",
                                    fontSize = 11.sp,
                                    color = textSecondary
                                )
                            }
                        }
                    }
                }

                // ── 4. WATCHLIST SECTION (Matching Web Public Profile Watchlist Panel) ──
                if (profileSectionTab == 1) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF141416))
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isWatchlistPrivate) "—" else "$completedCount",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = textPrimary
                                )
                                Text(
                                    text = "COMPLETED",
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    letterSpacing = 1.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isWatchlistPrivate) "—" else "$watchingCount",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = textPrimary
                                )
                                Text(
                                    text = "WATCHING",
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    letterSpacing = 1.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isWatchlistPrivate) "—" else "$planningCount",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = textPrimary
                                )
                                Text(
                                    text = "PLANNING",
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Bookmark,
                                    contentDescription = null,
                                    tint = textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Watchlist",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                            }

                            Text(
                                text = if (isWatchlistPrivate) "Private" else "${publicWatchlist.size} anime",
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = textMuted
                            )
                        }

                        if (isWatchlistPrivate) {
                            // Private Watchlist State matching Web
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                                    .padding(vertical = 36.dp, horizontal = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = textMuted,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "This watchlist is private",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "@$username chose to keep their list to themselves.",
                                        fontSize = 11.5.sp,
                                        color = textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            // Watchlist Tabs: All, Watching, Completed, Planning
                            val tabs = listOf("All", "Watching", "Completed", "Planning")
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(tabs.indices.toList()) { index ->
                                    val isSelected = selectedTab == index
                                    val bg by animateColorAsState(if (isSelected) (if (isDark) Color.White else Color.Black) else cardElevated, label = "tabBg")
                                    val textCol by animateColorAsState(if (isSelected) (if (isDark) Color.Black else Color.White) else textMuted, label = "tabText")

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(bg)
                                            .border(1.dp, if (isSelected) accent else borderColor, RoundedCornerShape(999.dp))
                                            .zenkaiFocus(shape = RoundedCornerShape(999.dp))
                                            .mochyPress { selectedTab = index }
                                            .padding(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = tabs[index],
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = textCol
                                        )
                                    }
                                }
                            }

                            if (isWatchlistLoading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                                }
                            } else if (filteredList.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(cardElevated)
                                        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "@$username has no anime in this list.",
                                        fontSize = 12.sp,
                                        color = textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                // ── 5. WATCHLIST POSTER GRID ITEMS ──
                if (profileSectionTab == 1 && !isWatchlistPrivate && !isWatchlistLoading) {
                    items(filteredList, key = { "${it.animeId}-${it.id}" }) { item ->
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .offset(y = (-36).dp)
                                .clip(RoundedCornerShape(14.dp))
                                .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                .mochyPress {
                                    onAnimeClick?.invoke(item.animeId)
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.7f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardElevated)
                            ) {
                                AsyncImage(
                                    model = item.cover,
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )

                                if (item.score != null && item.score > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.75f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Icon(
                                                Icons.Default.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFFFD700),
                                                modifier = Modifier.size(10.dp)
                                            )
                                            Text(
                                                text = "${item.score}",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                val statusPill = when {
                                    item.status.equals("completed", true) -> "Completed"
                                    item.progressEpisode != null && item.progressEpisode > 0 -> "Ep ${item.progressEpisode}"
                                    item.status.equals("watching", true) -> "Watching"
                                    else -> null
                                }

                                if (statusPill != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.Black.copy(alpha = 0.8f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = statusPill,
                                            fontSize = 8.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            Text(
                                text = item.title,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                }
                // ── 6. USER HUB POSTS & COMMENTS SECTION ──
                if (profileSectionTab == 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Hub",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf("Threads (${userPosts.size})" to 0, "Moments (${userMoments.size})" to 1).forEach { (label, idx) ->
                                    val sel = hubSubTab == idx
                                    Box(
                                        modifier = Modifier
                                            .mochyPress { hubSubTab = idx }
                                            .clip(CircleShape)
                                            .background(if (sel) accent else Color(0xFF141418))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (sel) Color.Black else textMuted
                                        )
                                    }
                                }
                            }
                        }
                        if (isActivityLoading && userPosts.isEmpty() && userMoments.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = accent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else if (hubSubTab == 1) {
                            if (userMoments.isEmpty()) {
                                Text(
                                    text = "No Moments shared yet.",
                                    fontSize = 12.5.sp,
                                    color = textMuted,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            } else {
                                userMoments.forEach { m ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 5.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF141416))
                                            .clickable {
                                                activeReelsStartId = m.id
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (!m.animeCover.isNullOrBlank()) {
                                            AsyncImage(
                                                model = m.animeCover,
                                                contentDescription = m.animeTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(width = 40.dp, height = 54.dp).clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.animeTitle, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (m.caption.isNotBlank()) {
                                                Text(m.caption, color = textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Text("Ep ${m.episode} · ${m.audio.uppercase()} · ${m.score} likes · ${m.views} views", color = textMuted, fontSize = 11.sp)
                                        }
                                        if (isSelf || (!myUserId.isNullOrBlank() && myUserId == m.uid)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                IconButton(
                                                    onClick = { editingMoment = m },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Edit,
                                                        contentDescription = "Edit Moment",
                                                        tint = textPrimary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { deletingMomentId = m.id },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Delete Moment",
                                                        tint = Color(0xFFF87171),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (userPosts.isEmpty()) {
                            Text(
                                text = "No Hub posts yet.",
                                fontSize = 12.5.sp,
                                color = textMuted,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        } else {
                            userPosts.forEach { p ->
                                var postVote by remember(p.id, userPostVotes) { mutableIntStateOf(userPostVotes[p.id] ?: 0) }
                                var postSaved by remember(p.id, userPostBookmarks) { mutableStateOf(userPostBookmarks.contains(p.id)) }
                                var postScore by remember(p.id, p.score) { mutableIntStateOf(p.score) }
                                var postPinned by remember(p.id, p.isPinned) { mutableStateOf(p.isPinned) }
                                OledHubPostCard(
                                    post = p.copy(score = postScore, isPinned = postPinned),
                                    authorProfile = profile,
                                    myVote = postVote,
                                    isSaved = postSaved,
                                    isOwner = !myUserId.isNullOrBlank() && myUserId == p.uid,
                                    isFollowing = followStatus.following,
                                    currentUserId = myUserId,
                                    tokenProvider = { vm.supabaseRepo.getAuthToken() },
                                    onOpenProfile = {},
                                    onFollow = {
                                        val targetUid = p.uid
                                        refreshScope.launch {
                                            val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                            val res = HubRepository.toggleFollow(tok, targetUid)
                                            if (res != null) followStatus = followStatus.copy(following = res.first, followersCount = res.second)
                                        }
                                    },
                                    onVote = { dir ->
                                        refreshScope.launch {
                                            val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                            val targetDir = if (postVote == dir) 0 else dir
                                            val delta = targetDir - postVote
                                            postVote = targetDir
                                            postScore = (postScore + delta).coerceAtLeast(0)
                                            val res = HubRepository.votePost(tok, p.id, targetDir)
                                            if (res != null) {
                                                postScore = res.first
                                                postVote = res.second
                                            }
                                        }
                                    },
                                    onBookmark = {
                                        refreshScope.launch {
                                            val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                            postSaved = !postSaved
                                            val res = HubRepository.toggleBookmark(tok, p.id)
                                            if (res != null) postSaved = res
                                        }
                                    },
                                    onDelete = {
                                        refreshScope.launch {
                                            val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                            if (HubRepository.deletePost(tok, p.id)) {
                                                userPosts = userPosts.filterNot { it.id == p.id }
                                            }
                                        }
                                    },
                                    canPin = vm.cloudProfile?.isVerified == true,
                                    onPin = {
                                        refreshScope.launch {
                                            val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                            val pinned = HubRepository.togglePinPost(tok, p.id)
                                            if (pinned != null) postPinned = pinned
                                        }
                                    },
                                    onShare = {
                                        val shareUrl = "https://zenkai.cfd/hub?post=${p.id}"
                                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(android.content.Intent.EXTRA_SUBJECT, p.title)
                                            putExtra(android.content.Intent.EXTRA_TEXT, "${p.title}\n$shareUrl")
                                        }
                                        context.startActivity(android.content.Intent.createChooser(send, "Share Hub Post"))
                                    },
                                    onImageClick = { openedHubPost = p },
                                    onOpenUserProfile = { uid -> if (uid != cloudProfile?.id) vm.openPublicProfile(uid) },
                                    onShowLikes = { openedHubPost = p }
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Comments",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "${userComments.size}",
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = textMuted
                            )
                        }
                        if (isActivityLoading && userComments.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = accent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else if (userComments.isEmpty()) {
                            Text(
                                text = "No comments yet.",
                                fontSize = 12.5.sp,
                                color = textMuted,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            userComments.forEach { c ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            val rawPart = c.targetId.split(":").lastOrNull()?.trim() ?: return@clickable
                                            val numId = rawPart.toIntOrNull()
                                            when {
                                                c.targetId.startsWith("hub:") || c.targetType.equals("hub", true) -> {
                                                    val pid = rawPart.toLongOrNull() ?: return@clickable
                                                    val local = userPosts.firstOrNull { it.id == pid }
                                                    if (local != null) {
                                                        openedHubPost = local
                                                    } else {
                                                        refreshScope.launch {
                                                            HubRepository.fetchPostById(pid, vm.supabaseRepo.getAuthToken())?.let {
                                                                openedHubPost = it
                                                            }
                                                        }
                                                    }
                                                }
                                                c.targetId.startsWith("movie:") || c.targetType.contains("movie", true) -> {
                                                    if (numId != null) vm.openMovieDetail(numId, "movie")
                                                }
                                                c.targetId.startsWith("tv:") || c.targetId.startsWith("series:") ||
                                                    c.targetType.equals("tv", true) || c.targetType.contains("series", true) -> {
                                                    if (numId != null) vm.openMovieDetail(numId, "tv")
                                                }
                                                c.targetId.startsWith("manga:") || c.targetType.equals("manga", true) -> {
                                                    onMangaClick?.invoke(rawPart)
                                                }
                                                c.targetId.startsWith("novel:") || c.targetType.equals("novel", true) -> {
                                                    onNovelClick?.invoke(rawPart)
                                                }
                                                else -> {
                                                    if (numId != null) onAnimeClick?.invoke(numId)
                                                }
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    if (!c.targetPoster.isNullOrBlank()) {
                                        AsyncImage(
                                            model = c.targetPoster,
                                            contentDescription = c.targetTitle,
                                            modifier = Modifier
                                                .width(42.dp)
                                                .height(60.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        val wherePrefix = when {
                                            c.targetId.startsWith("hub:") || c.targetType == "hub" -> "Hub Post"
                                            c.targetType == "movie" -> "Movie"
                                            c.targetType == "tv" -> "Series"
                                            else -> "Anime"
                                        }
                                        val cleanTitle = c.targetTitle?.takeIf { it.isNotBlank() && it != "null" }
                                        val whereLabel = if (cleanTitle != null) "$wherePrefix · $cleanTitle" else wherePrefix
                                        Text(
                                            text = whereLabel,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        com.nyyrox.aniverse.ui.components.ZenkaiCommentBody(
                                            body = c.body,
                                            compact = true,
                                            maxLines = 3,
                                            fontSize = 13.sp,
                                            color = textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
            }
        }

        if (socialModalKind != null) {
            val modalTitle = when (socialModalKind) {
                "followers" -> "Followers"
                "following" -> "Following"
                else -> "Likes received"
            }
            androidx.compose.ui.window.Dialog(onDismissRequest = { socialModalKind = null }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0D0E13))
                        .padding(18.dp)
                ) {
                    Text(modalTitle, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    when {
                        socialLoading -> {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                            }
                        }
                        socialModalKind == "likes" -> {
                            if (userLikesList.isEmpty()) {
                                Text("No likes yet.", color = textMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 18.dp))
                            } else {
                                androidx.compose.foundation.lazy.LazyColumn(
                                    modifier = Modifier.fillMaxWidth().height(260.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(userLikesList) { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    socialModalKind = null
                                                    vm.openPublicProfile(item.uname?.takeIf { it.isNotBlank() } ?: item.uid)
                                                }
                                                .padding(vertical = 4.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SubcomposeAsyncImage(
                                                model = item.avatar ?: ANILIST_TMDB_AVATARS[0],
                                                contentDescription = item.dname,
                                                modifier = Modifier.size(32.dp).clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.dname, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("liked \"${item.postTitle}\"", color = textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (item.postId > 0L) {
                                                Text(
                                                    text = "View",
                                                    color = accent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clickable {
                                                            socialModalKind = null
                                                            val local = userPosts.firstOrNull { it.id == item.postId }
                                                            if (local != null) {
                                                                openedHubPost = local
                                                            } else {
                                                                refreshScope.launch {
                                                                    HubRepository.fetchPostById(item.postId, vm.supabaseRepo.getAuthToken())?.let {
                                                                        openedHubPost = it
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            if (followUsers.isEmpty()) {
                                Text("Nobody here yet.", color = textMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 18.dp))
                            } else {
                                androidx.compose.foundation.lazy.LazyColumn(
                                    modifier = Modifier.fillMaxWidth().height(260.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(followUsers) { u ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    socialModalKind = null
                                                    vm.openPublicProfile(u.uname?.takeIf { it.isNotBlank() } ?: u.uid)
                                                }
                                                .padding(vertical = 4.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SubcomposeAsyncImage(
                                                model = u.avatar ?: ANILIST_TMDB_AVATARS[0],
                                                contentDescription = u.dname,
                                                modifier = Modifier.size(32.dp).clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(u.dname, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                if (!u.uname.isNullOrBlank()) {
                                                    Text("@${u.uname} · Lv ${u.level}", color = textMuted, fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showInsightsDialog && isSelf) {
            androidx.compose.ui.window.Dialog(onDismissRequest = { showInsightsDialog = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0E0E12))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Your Hub Insights",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${authorStats.postsCount}", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White)
                            Text("Posts", fontSize = 11.sp, color = textMuted)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showInsightsDialog = false
                                    openSocialList("likes")
                                }
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text("${authorStats.totalLikes}", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White)
                            Text("Likes (Tap)", fontSize = 11.sp, color = accent)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${authorStats.totalViews}", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White)
                            Text("Views", fontSize = 11.sp, color = textMuted)
                        }
                    }
                }
            }
        }
        openedHubPost?.let { post ->
            HubPostFullscreenDialog(
                initialPost = post,
                vm = vm,
                onDismiss = { openedHubPost = null },
                onOpenUserProfile = { uid ->
                    openedHubPost = null
                    if (uid != cloudProfile?.id) {
                        vm.openPublicProfile(uid)
                    }
                },
                onDeleted = { deletedId ->
                    userPosts = userPosts.filterNot { it.id == deletedId }
                }
            )
        }

        selectedBadgeInfo?.let { badge ->
            com.nyyrox.aniverse.ui.components.BadgeInfoDialog(
                badge = badge,
                onDismiss = { selectedBadgeInfo = null }
            )
        }

        if (showCollectionDialog && isSelf) {
            val uid = myUserId ?: cloudProfile?.id.orEmpty()
            if (uid.isNotBlank() && uid != "local") {
                com.nyyrox.aniverse.ui.components.MyCollectionDialog(
                    vm = vm,
                    userId = uid,
                    onDismiss = { showCollectionDialog = false },
                    onPublicBadgesChanged = { updated -> publicBadges = updated }
                )
            }
        }

        editingMoment?.let { target ->
            com.nyyrox.aniverse.ui.components.MomentStudioEditDialog(
                moment = target,
                isSaving = isSavingMomentEdit,
                onDismiss = { editingMoment = null },
                onSave = { newCaption, newNsfw, newAudio ->
                    isSavingMomentEdit = true
                    refreshScope.launch {
                        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
                        if (token.isNullOrBlank()) {
                            isSavingMomentEdit = false
                            Toast.makeText(context, "Sign in to edit moments", Toast.LENGTH_SHORT).show()
                            return@launch
                        }
                        val res = HubRepository.updateMoment(token, target.id, newCaption, newNsfw, audio = newAudio)
                        isSavingMomentEdit = false
                        res.onSuccess { updated ->
                            userMoments = userMoments.map { if (it.id == updated.id) updated else it }
                            editingMoment = null
                            Toast.makeText(context, "Moment updated", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Failed to update moment", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }

        deletingMomentId?.let { delId ->
            AlertDialog(
                onDismissRequest = { deletingMomentId = null },
                containerColor = Color(0xFF141418),
                title = { Text("Delete moment?", color = Color.White, fontWeight = FontWeight.Bold) },
                text = { Text("This removes your anime moment from Zenkai Hub permanently.", color = Color(0xFFA1A1AA), fontSize = 13.sp) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deletingMomentId = null
                            refreshScope.launch {
                                val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken() ?: return@launch
                                if (HubRepository.deleteMoment(token, delId)) {
                                    userMoments = userMoments.filterNot { it.id == delId }
                                    Toast.makeText(context, "Moment deleted", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) {
                        Text("Delete", color = Color(0xFFF43F5E), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { deletingMomentId = null }) {
                        Text("Cancel", color = Color(0xFF9CA3AF))
                    }
                }
            )
        }

        if (activeReelsStartId != null && userMoments.isNotEmpty()) {
            androidx.activity.compose.BackHandler { activeReelsStartId = null }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                ZenkaiMomentsPager(
                    vm = vm,
                    currentUserId = myUserId,
                    initialMoments = userMoments,
                    initialMomentId = activeReelsStartId,
                    onClose = { activeReelsStartId = null },
                    onAnimeClick = { animeId ->
                        activeReelsStartId = null
                        onAnimeClick?.invoke(animeId)
                    },
                    onOpenUserProfile = { _ ->
                        activeReelsStartId = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
