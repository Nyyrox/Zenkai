package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import com.nyyrox.aniverse.ui.components.winter.winterSnowCap
import com.nyyrox.aniverse.ui.components.winter.WinterSnowfall
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.nyyrox.aniverse.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.nyyrox.aniverse.data.community.HubPost
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.nyyrox.aniverse.data.community.HubPostLiker
import com.nyyrox.aniverse.data.community.HubRepository
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.data.supabase.CloudProfile
import com.nyyrox.aniverse.ui.components.ZenkaiCommentsSection
import com.nyyrox.aniverse.ui.components.decorations.ApngDecorationImage
import com.nyyrox.aniverse.viewmodel.MainViewModel
import com.styropyr0.prismal.LocalPrismalBackdrop
import com.styropyr0.prismal.PrismalGlass
import com.styropyr0.prismal.components.LocalPrismalBottomTabHighlightedIndex
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.styropyr0.prismal.sources.emptyGlassSource
import com.styropyr0.prismal.specular.PrismalSpecular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val OledBlack = Color(0xFF000000)
private val OledCard = Color(0xFF0D0D10)
private val OledSurface = Color(0xFF15151A)
private val OledPill = Color(0xFF1E1E24)
private val MonoWhite = Color(0xFFFFFFFF)
private val MonoSecondary = Color(0xFFA1A1AA)
private val MonoMuted = Color(0xFF6B6B73)

private val POST_TAGS = listOf("#Art", "#Memes", "#Theories", "#Reviews", "#Discussion")
private val HUB_SORTS = listOf("hot" to "Hot", "following" to "Following", "latest" to "Latest", "top" to "Top")

private fun hubAgo(ts: Long): String {
    val sec = ((System.currentTimeMillis() - ts) / 1000L).coerceAtLeast(1L)
    if (sec < 60) return "${sec}s"
    val min = sec / 60
    if (min < 60) return "${min}m"
    val hr = min / 60
    if (hr < 24) return "${hr}h"
    return "${hr / 24}d"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenkaiHubScreen(
    vm: MainViewModel,
    initialTab: Int = 0,
    initialHubTab: Int = 0,
    focusPostId: Long? = null,
    onBack: () -> Unit,
    onAnimeClick: ((Int) -> Unit)? = null,
    onOpenUserProfile: ((String) -> Unit)? = null,
    onOpenAscension: (() -> Unit)? = null,
    onOpenCustomize: (() -> Unit)? = null,
    onNavigate: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSection by remember { mutableIntStateOf(initialTab) }
    if (activeSection == 1) {
        Box(modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
            CommunityScreen(
                vm = vm,
                onBack = { activeSection = 0 },
                onAnimeClick = onAnimeClick,
                onOpenUserProfile = onOpenUserProfile,
                onOpenAscension = onOpenAscension,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val currentUserId = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId()
    var hubTab by remember { mutableIntStateOf(initialHubTab) } // 0 = Feed, 1 = Saved, 2 = Profile, 3 = Moments
    BackHandler(enabled = hubTab != 0 && hubTab != initialHubTab) {
        hubTab = 0
    }
    var sort by remember { mutableStateOf("hot") }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var posts by remember { mutableStateOf<List<HubPost>>(emptyList()) }
    val authorProfiles = remember { mutableStateMapOf<String, com.nyyrox.aniverse.data.supabase.CloudProfile>() }
    val myVotes = remember { mutableStateMapOf<Long, Int>() }
    val myBookmarks = remember { mutableStateListOf<Long>() }
    val followingUids = remember { mutableStateListOf<String>() }
    var userResults by remember { mutableStateOf<List<CloudProfile>>(emptyList()) }
    val viewedIds = remember { mutableSetOf<Long>() }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var feedRequest by remember { mutableIntStateOf(0) }
    var loadedTab by remember { mutableIntStateOf(initialHubTab) }
    var lastSearch by remember { mutableStateOf("") }
    var showMyMoments by remember { mutableStateOf(false) }

    var showComposer by remember { mutableStateOf(false) }
    var showPostChoice by remember { mutableStateOf(false) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var pendingDeletePost by remember { mutableStateOf<HubPost?>(null) }
    var pendingEditPost by remember { mutableStateOf<HubPost?>(null) }
    var pendingReportPost by remember { mutableStateOf<HubPost?>(null) }
    var likesModalPostId by remember { mutableStateOf<Long?>(null) }
    var postLikers by remember { mutableStateOf<List<HubPostLiker>>(emptyList()) }
    var likesLoading by remember { mutableStateOf(false) }

    fun openLikesList(postId: Long) {
        likesModalPostId = postId
        postLikers = emptyList()
        likesLoading = true
        scope.launch {
            postLikers = HubRepository.fetchPostLikes(postId)
            likesLoading = false
        }
    }

    suspend fun loadFeed(silent: Boolean = false) {
        if (hubTab == 2 || hubTab == 3 || hubTab == 4 || hubTab == 5) return
        val request = ++feedRequest
        // Do not show Saved posts under Feed (or the reverse) while loading.
        if (loadedTab != hubTab) {
            posts = emptyList()
            loadedTab = hubTab
        }
        loadError = null
        if (!silent) isLoading = true
        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
        val res = if (hubTab == 1) {
            if (token.isNullOrBlank()) com.nyyrox.aniverse.data.community.HubFeedResult(emptyList(), emptyMap(), emptySet())
            else HubRepository.fetchBookmarks(token)
        } else {
            HubRepository.fetchFeed(
                sort = sort,
                query = searchQuery.takeIf { it.isNotBlank() },
                token = token,
                nsfw = com.nyyrox.aniverse.util.UserPreferences.canViewNsfwCached(context)
            )
        }
        if (request != feedRequest) return // a newer request owns the screen
        if (res.error != null) {
            loadError = res.error
            isLoading = false
            isRefreshing = false
            return
        }
        var list = res.posts
        if (hubTab == 0 && focusPostId != null && focusPostId > 0L) {
            val found = list.firstOrNull { it.id == focusPostId }
            if (found != null) {
                list = listOf(found) + list.filterNot { it.id == focusPostId }
            } else {
                HubRepository.fetchPostById(focusPostId, token)?.let { single ->
                    list = listOf(single) + list
                }
            }
        }
        if (request != feedRequest) return
        posts = list
        val missingUids = list.map { it.uid }.distinct().filter { it.isNotBlank() && !authorProfiles.containsKey(it) }
        if (missingUids.isNotEmpty()) {
            scope.launch {
                val fetched = runCatching { vm.supabaseRepo.getProfilesByIds(missingUids) }.getOrNull().orEmpty()
                if (fetched.isNotEmpty()) authorProfiles.putAll(fetched)
            }
        }
        myVotes.clear()
        myVotes.putAll(res.myVotes)
        myBookmarks.clear()
        myBookmarks.addAll(res.myBookmarks)
        followingUids.clear()
        followingUids.addAll(res.followingUids)
        isLoading = false
        isRefreshing = false

        val freshViews = res.posts.map { it.id }.filter { viewedIds.add(it) }
        if (freshViews.isNotEmpty()) {
            HubRepository.recordViews(freshViews)
        }
    }

    LaunchedEffect(sort, hubTab) {
        if (hubTab != 2) loadFeed(silent = false)
    }

    LaunchedEffect(searchQuery) {
        if (hubTab == 0 && searchQuery != lastSearch) {
            delay(280)
            lastSearch = searchQuery
            loadFeed(silent = true)
            val q = searchQuery.trim().removePrefix("@")
            userResults = if (q.length >= 2) vm.supabaseRepo.searchUsers(q, limit = 8) else emptyList()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
    ) {
        if (hubTab == 3) {
            ZenkaiMomentsPager(
                vm = vm,
                currentUserId = currentUserId,
                onAnimeClick = onAnimeClick,
                onOpenUserProfile = onOpenUserProfile,
                modifier = Modifier.fillMaxSize()
            )
        } else if (hubTab == 2) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 66.dp, bottom = 84.dp)
            ) {
                if (currentUserId.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Sign in to view your profile", color = MonoWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("Log in to customize your profile and see your Hub posts.", color = MonoSecondary, fontSize = 13.sp)
                    }
                } else {
                    PublicProfileScreen(
                        userId = currentUserId,
                        vm = vm,
                        onBack = { hubTab = 0 },
                        onAnimeClick = { animeId -> onAnimeClick?.invoke(animeId) },
                        onOpenHubPost = { _ -> hubTab = 0 },
                        showBackButton = false,
                        onCustomizeClick = onOpenCustomize,
                        onOpenMoments = { showMyMoments = true }
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 72.dp)
                    .background(OledBlack)
                    .statusBarsPadding()
            ) {
        // Reserve vertical space for the persistent Feed | Chats | Ranks capsule + sub-pills (drawn on top of all tabs)
        Spacer(Modifier.height(112.dp))

        Spacer(Modifier.height(10.dp))

        // Search Bar + Single Clean Filter Dropdown
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(OledSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MonoMuted,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search posts, users...",
                            color = MonoMuted,
                            fontSize = 13.sp
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = MonoWhite, fontSize = 13.sp),
                        cursorBrush = SolidColor(MonoWhite),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = MonoMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            }

            Box {
                val activeLabel = HUB_SORTS.firstOrNull { it.first == sort }?.second ?: "Hot"
                Row(
                    modifier = Modifier
                        .mochyPress { filterMenuOpen = true }
                        .clip(RoundedCornerShape(20.dp))
                        .background(OledSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeLabel,
                        color = MonoWhite,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Filter",
                        tint = MonoSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = filterMenuOpen,
                    onDismissRequest = { filterMenuOpen = false },
                    modifier = Modifier.background(OledCard)
                ) {
                    HUB_SORTS.forEach { (key, label) ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    color = if (sort == key) MonoWhite else MonoSecondary,
                                    fontWeight = if (sort == key) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                sort = key
                                filterMenuOpen = false
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Feed List
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                scope.launch { loadFeed(silent = true) }
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isLoading && posts.isEmpty() -> {
                    Box(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp)) {
                        com.nyyrox.aniverse.ui.theme.MochyListRowSkeleton(count = 6)
                    }
                }
                loadError != null && posts.isEmpty() && userResults.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Could not load posts", color = MonoWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(loadError.orEmpty(), color = MonoMuted, fontSize = 13.sp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Try again",
                            color = OledBlack,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MonoWhite)
                                .clickable { scope.launch { loadFeed() } }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
                posts.isEmpty() && userResults.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No posts yet",
                                color = MonoWhite,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Be the first to share art, theories, or reviews.",
                                color = MonoMuted,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (userResults.isNotEmpty()) {
                            item(key = "user_search_results") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(OledCard)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Users",
                                        color = MonoMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    userResults.forEach { u ->
                                        val handle = u.username?.takeIf { it.isNotBlank() } ?: u.id
                                        val dName = u.displayName?.takeIf { it.isNotBlank() } ?: handle
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .mochyPress { onOpenUserProfile?.invoke(handle) }
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(OledSurface)
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val uFrameUrl = remember(u.avatarDecoration, u.avatarFrame, u.frame) {
                                                getResolvedFrameUrl(u.avatarDecoration ?: u.avatarFrame ?: u.frame)
                                            }
                                            Box(
                                                modifier = Modifier.size(40.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(OledPill),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (!u.avatarUrl.isNullOrBlank()) {
                                                        AsyncImage(
                                                            model = u.avatarUrl,
                                                            contentDescription = dName,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Text(
                                                            text = dName.take(1).uppercase(),
                                                            color = MonoWhite,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                                if (uFrameUrl != null) {
                                                    ApngDecorationImage(
                                                        url = uFrameUrl,
                                                        contentDescription = "Avatar Frame",
                                                        modifier = Modifier
                                                            .wrapContentSize(align = Alignment.Center, unbounded = true)
                                                            .requiredSize(44.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                                                        effectId = u.equippedTextEffect ?: u.textEffect,
                                                        text = dName,
                                                        fontId = u.equippedFontStyle,
                                                        colorId = u.nameColor,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (u.isVerified == true) {
                                                        Spacer(Modifier.width(4.dp))
                                                        com.nyyrox.aniverse.ui.components.VerifiedTickWithBubble(
                                                            size = 13.dp,
                                                            tint = MonoWhite
                                                        )
                                                    }
                                                }
                                                if (!u.username.isNullOrBlank()) {
                                                    Text(
                                                        text = "@${u.username} · Lv ${u.level}",
                                                        color = MonoMuted,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        items(posts, key = { it.id }) { post ->
                            val vote = myVotes[post.id] ?: 0
                            val saved = myBookmarks.contains(post.id)
                            OledHubPostCard(
                                post = post,
                                authorProfile = authorProfiles[post.uid],
                                myVote = vote,
                                isSaved = saved,
                                isOwner = currentUserId != null && currentUserId == post.uid,
                                isFollowing = followingUids.contains(post.uid),
                                currentUserId = currentUserId,
                                tokenProvider = { vm.supabaseRepo.getAuthToken() },
                                onOpenProfile = {
                                    val target = post.uname?.takeIf { it.isNotBlank() } ?: post.uid
                                    onOpenUserProfile?.invoke(target)
                                },
                                onFollow = {
                                    if (currentUserId.isNullOrBlank()) {
                                        Toast.makeText(context, "Sign in to follow users", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val was = followingUids.contains(post.uid)
                                        if (was) followingUids.remove(post.uid) else followingUids.add(post.uid)
                                        scope.launch {
                                            val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                            val res = HubRepository.toggleFollow(tok, post.uid)
                                            if (res == null) {
                                                if (was) followingUids.add(post.uid) else followingUids.remove(post.uid)
                                            }
                                        }
                                    }
                                },
                                onVote = { dir ->
                                    if (currentUserId.isNullOrBlank()) {
                                        Toast.makeText(context, "Sign in to vote", Toast.LENGTH_SHORT).show()
                                    } else {
                                        com.nyyrox.aniverse.util.AppHaptics.tick(context)
                                        val prevVote = myVotes[post.id] ?: 0
                                        val nextVote = if (prevVote == dir) 0 else dir
                                        val delta = nextVote - prevVote
                                        myVotes[post.id] = nextVote
                                        posts = posts.map { if (it.id == post.id) it.copy(score = (it.score + delta).coerceAtLeast(0)) else it }
                                        scope.launch {
                                            val tok = vm.supabaseRepo.getValidAuthToken()
                                            val res = if (!tok.isNullOrBlank()) HubRepository.votePost(tok, post.id, nextVote) else null
                                            if (res != null) {
                                                if (res.first >= 0) {
                                                    posts = posts.map { if (it.id == post.id) it.copy(score = res.first) else it }
                                                }
                                                myVotes[post.id] = res.second
                                            } else {
                                                myVotes[post.id] = prevVote
                                                posts = posts.map { if (it.id == post.id) it.copy(score = (it.score - delta).coerceAtLeast(0)) else it }
                                            }
                                        }
                                    }
                                },
                                onBookmark = {
                                    if (currentUserId.isNullOrBlank()) {
                                        Toast.makeText(context, "Sign in to save posts", Toast.LENGTH_SHORT).show()
                                    } else {
                                        scope.launch {
                                            val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                            val res = HubRepository.toggleBookmark(tok, post.id)
                                            if (res != null) {
                                                if (res && !myBookmarks.contains(post.id)) myBookmarks.add(post.id)
                                                else if (!res) myBookmarks.remove(post.id)
                                            }
                                        }
                                    }
                                },
                                onDelete = {
                                    pendingDeletePost = post
                                },
                                canPin = vm.cloudProfile?.isVerified == true,
                                onPin = {
                                    scope.launch {
                                        val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                        val pinned = HubRepository.togglePinPost(tok, post.id)
                                        if (pinned != null) {
                                            posts = posts.map { if (it.id == post.id) it.copy(isPinned = pinned) else it }
                                            Toast.makeText(context, if (pinned) "Post pinned" else "Post unpinned", Toast.LENGTH_SHORT).show()
                                            loadFeed()
                                        }
                                    }
                                },
                                onShare = {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "${post.title}\nhttps://zenkai.cfd/hub?post=${post.id}")
                                    }
                                    context.startActivity(Intent.createChooser(send, "Share post"))
                                },
                                onImageClick = { url -> previewImageUrl = url },
                                onOpenUserProfile = onOpenUserProfile,
                                onShowLikes = { openLikesList(post.id) },
                                onEdit = { pendingEditPost = post },
                                onReport = { pendingReportPost = post }
                            )
                        }
                    }
                }
            }
        }
        }
        }

        val topSectionIndex = when (hubTab) {
            4 -> 1 // Chats -> Community Chat + Zenka AI pinned + DMs
            5 -> 2 // Ranks -> standalone Mochy leaderboard
            2 -> 3 // Profile -> user profile inside Hub
            else -> 0 // Feed (includes Moments & Saved pills)
        }

        // Chats tab: Mochy surface tokens (#000 / #141416 / #1C1C1F, no borders, no all-caps eyebrows)
        if (hubTab == 4) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .padding(top = 74.dp, start = 18.dp, end = 18.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Highlighted Zenka AI row (22dp radius, #1C1C1F raised surface)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .mochyPress { onNavigate?.invoke("zenka_ai") }
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1C1C1F))
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0x1AFFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_robot_chatbot),
                            contentDescription = "Zenka AI",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Zenka AI",
                            color = Color(0xEBFFFFFF),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.45).sp
                        )
                        Text(
                            "Pinned · Anime recommendations & help",
                            color = Color(0xFF9A9AA0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }

                // Community Chat (primary) & Watch Party rooms
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF141416))
                            .clickable {
                                if (onNavigate != null) onNavigate("community_chat")
                                else activeSection = 1
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            "Community Chat",
                            color = Color(0xEBFFFFFF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.4).sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Join live chat",
                            color = Color(0xFF9A9AA0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .mochyPress { onNavigate?.invoke("party") }
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF141416))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            "Watch Rooms",
                            color = Color(0xEBFFFFFF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.4).sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Sync playback",
                            color = Color(0xFF9A9AA0),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Direct Messages grouped card (#141416, 28dp radius, no border)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(25.dp))
                        .background(Color(0xFF141416))
                ) {
                    MessagesInboxScreen(
                        vm = vm,
                        showHeader = false,
                        onBack = { hubTab = 0 },
                        onOpenChat = { partnerId -> onNavigate?.invoke("direct_chat:$partnerId") },
                        onOpenUserProfile = { uname -> onOpenUserProfile?.invoke(uname) }
                    )
                }
            }
        }

        // Ranks tab — real Hall of Hunters leaderboard in exact Mochy dark tokens
        if (hubTab == 5) {
            var rankedUsers by remember { mutableStateOf<List<com.nyyrox.aniverse.data.ranking.RankedUser>>(emptyList()) }
            var myRankEntry by remember { mutableStateOf<Pair<com.nyyrox.aniverse.data.ranking.RankedUser, Int>?>(null) }
            var ranksLoading by remember { mutableStateOf(true) }
            val currentUid = remember(vm.cloudProfile?.id) { vm.cloudProfile?.id }
            LaunchedEffect(currentUid) {
                ranksLoading = true
                rankedUsers = runCatching {
                    com.nyyrox.aniverse.data.ranking.RankingRepository.fetchLeaderboard(forceRefresh = false)
                }.getOrDefault(emptyList())
                myRankEntry = if (!currentUid.isNullOrBlank() && rankedUsers.none { it.id == currentUid }) {
                    runCatching {
                        com.nyyrox.aniverse.data.ranking.RankingRepository.fetchMyRank(currentUid, rankedUsers)
                    }.getOrNull()
                } else null
                ranksLoading = false
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .padding(top = 74.dp, start = 18.dp, end = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Ranks",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.44).sp
                    )
                    Text(
                        text = "Hall of Hunters leaderboard",
                        color = Color(0xFF9A9AA0),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (ranksLoading && rankedUsers.isEmpty()) {
                    com.nyyrox.aniverse.ui.theme.MochyListRowSkeleton(count = 7)
                } else if (rankedUsers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(25.dp))
                            .background(Color(0xFF141416))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No leaderboard entries yet",
                            color = Color(0xFF9A9AA0),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 112.dp)
                    ) {
                        items(rankedUsers.size, key = { rankedUsers[it].id }) { idx ->
                            val user = rankedUsers[idx]
                            val pos = idx + 1
                            val rowBg = if (pos <= 3) Color(0xFF1C1C1F) else Color(0xFF141416)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .mochyPress { onOpenUserProfile?.invoke(user.username) }
                                    .clip(RoundedCornerShape(if (pos <= 3) 20.dp else 14.dp))
                                    .background(rowBg)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$pos",
                                    color = if (pos <= 3) Color.White else Color(0xFF9A9AA0),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-1.3).sp,
                                    modifier = Modifier.width(34.dp)
                                )
                                AsyncImage(
                                    model = user.avatarUrl,
                                    contentDescription = user.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF232326))
                                )
                                Spacer(Modifier.width(12.dp))
                                val displayLevel = if (user.totalXp > 0L) com.nyyrox.aniverse.data.ascension.calculateLevelFromXp(user.totalXp) else user.level
                                Column(Modifier.weight(1f)) {
                                    com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                                        effectId = user.equippedTextEffect,
                                        text = user.name.ifBlank { user.username },
                                        fontId = user.equippedFontStyle,
                                        colorId = user.nameColor,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${user.username} · Lv $displayLevel",
                                        color = Color(0xFF9A9AA0),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${user.totalXp} XP",
                                    color = if (pos <= 3) Color.White else Color(0xFF9A9AA0),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        myRankEntry?.let { (me, myPos) ->
                            item(key = "hub-my-rank") {
                                val myLevel = if (me.totalXp > 0L) com.nyyrox.aniverse.data.ascension.calculateLevelFromXp(me.totalXp) else me.level
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF1C1C1F))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "YOUR RANK",
                                        color = Color(0xFF9A9AA0),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$myPos",
                                            color = Color.White,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(end = 10.dp)
                                        )
                                        AsyncImage(
                                            model = me.avatarUrl,
                                            contentDescription = me.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF232326))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                                                effectId = me.equippedTextEffect,
                                                text = me.name.ifBlank { me.username },
                                                fontId = me.equippedFontStyle,
                                                colorId = me.nameColor,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "@${me.username} · Lv $myLevel",
                                                color = Color(0xFF9A9AA0),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "${me.totalXp} XP",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Persistent Mochy top capsule drawn LAST so it stays visible above Feed, Chats, and Ranks.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0.0f to Color.Black,
                        0.82f to Color.Black.copy(alpha = 0.94f),
                        1.0f to Color.Transparent
                    )
                )
                .statusBarsPadding()
                .padding(top = 12.dp, start = 18.dp, end = 18.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF141416))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Feed", "Chats", "Ranks", "Profile").forEachIndexed { idx, label ->
                    val selected = topSectionIndex == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color(0x1AFFFFFF) else Color.Transparent)
                            .clickable { hubTab = when (idx) { 1 -> 4; 2 -> 5; 3 -> 2; else -> 0 } },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else Color(0xFF9A9AA0),
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            letterSpacing = (-0.4).sp,
                            maxLines = 1
                        )
                    }
                }
            }
            if (topSectionIndex == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(0 to "All", 3 to "Moments", 1 to "Saved").forEach { (t, lbl) ->
                        val active = hubTab == t
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .mochyPress { hubTab = t }
                                .clip(CircleShape)
                                .background(if (active) Color(0xFFFFFFFF) else Color(0xFF141416))
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lbl,
                                color = if (active) Color.Black else Color(0xFF9A9AA0),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.25).sp
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable {
                                if (currentUserId.isNullOrBlank()) {
                                    Toast.makeText(context, "Sign in to publish a post", Toast.LENGTH_SHORT).show()
                                } else {
                                    showPostChoice = true
                                }
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New post", tint = Color.Black, modifier = Modifier.size(16.dp))
                        Text("Post", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp)
                    }
                }
            }
        }
    }

    if (showPostChoice) {
        val choiceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPostChoice = false },
            sheetState = choiceSheetState,
            containerColor = Color(0xFF141416),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Create in Community Hub",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp))
                        .clickable {
                            showPostChoice = false
                            showComposer = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("New Thread", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Post a discussion, theory, review, or media", color = Color(0xFF9A9AA0), fontSize = 12.sp)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .clickable {
                            showPostChoice = false
                            onNavigate?.invoke("anime_battle")
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8B5CF6).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Whatshot, contentDescription = null, tint = Color(0xFFC4B5FD), modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Anime Battle", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Battle 2–4 characters or anime shows with a 1-vote poll", color = Color(0xFF9A9AA0), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        HubComposerSheet(
            vm = vm,
            sheetState = sheetState,
            onDismiss = { showComposer = false },
            onPublish = { tag, title, body, animeTitle, animeEpisode, isNsfw, decorationId, uris, done ->
                scope.launch {
                    val tok = vm.supabaseRepo.getValidAuthToken()
                    if (tok.isNullOrBlank()) {
                        Toast.makeText(context, "Session expired. Please sign in again.", Toast.LENGTH_SHORT).show()
                        done(false)
                        return@launch
                    }
                    val uploaded = mutableListOf<String>()
                    for (u in uris.take(4)) {
                        val up = HubRepository.uploadMedia(context, u, tok)
                        if (up.isFailure) {
                            Toast.makeText(context, up.exceptionOrNull()?.message ?: "Upload failed", Toast.LENGTH_SHORT).show()
                            done(false)
                            return@launch
                        }
                        up.getOrNull()?.let { uploaded.add(it) }
                    }
                    val createdRes = HubRepository.createPostWithResult(tok, tag, title, body, uploaded, animeTitle, animeEpisode, isNsfw, decorationId)
                    val created = createdRes.getOrNull()
                    if (created != null) {
                        vm.addExp(15L, "Zenkai Hub post")
                        posts = listOf(created) + posts
                        showComposer = false
                        done(true)
                        Toast.makeText(context, "Published (+15 XP)", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, createdRes.exceptionOrNull()?.message ?: "Could not publish post", Toast.LENGTH_SHORT).show()
                        done(false)
                    }
                }
            }
        )
    }

    if (previewImageUrl != null) {
        Dialog(
            onDismissRequest = { previewImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OledBlack)
                    .clickable { previewImageUrl = null },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = previewImageUrl,
                    contentDescription = "Media preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    if (likesModalPostId != null) {
        Dialog(onDismissRequest = { likesModalPostId = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(OledCard)
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Liked by",
                        color = MonoWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = MonoMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { likesModalPostId = null }
                    )
                }
                Spacer(Modifier.height(12.dp))
                when {
                    likesLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MonoWhite, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                        }
                    }
                    postLikers.isEmpty() -> {
                        Text(
                            text = "No likes recorded yet.",
                            color = MonoMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 18.dp)
                        )
                    }
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            postLikers.forEach { liker ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            likesModalPostId = null
                                            onOpenUserProfile?.invoke(liker.uname?.takeIf { it.isNotBlank() } ?: liker.uid)
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(OledPill),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!liker.avatar.isNullOrBlank()) {
                                            AsyncImage(
                                                model = liker.avatar,
                                                contentDescription = liker.dname,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = liker.dname.take(1).uppercase(),
                                                color = MonoWhite,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = liker.dname,
                                                color = MonoWhite,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (liker.isVerified) {
                                                Spacer(Modifier.width(4.dp))
                                                com.nyyrox.aniverse.ui.components.VerifiedTickWithBubble(
                                                    size = 13.dp,
                                                    tint = Color(0xFF38BDF8)
                                                )
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Lv ${liker.level}",
                                                color = MonoSecondary,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        if (!liker.uname.isNullOrBlank()) {
                                            Text(
                                                text = "@${liker.uname}",
                                                color = MonoMuted,
                                                fontSize = 11.sp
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

    if (pendingEditPost != null) {
        val target = pendingEditPost!!
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editBody by remember(target.id) { mutableStateOf(target.body) }
        var editBusy by remember(target.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!editBusy) pendingEditPost = null },
            containerColor = Color(0xFF141418),
            title = { Text("Edit post", color = MonoWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OledField(
                        value = editTitle,
                        onValueChange = { editTitle = it.take(140) },
                        placeholder = "Post title...",
                        singleLine = true
                    )
                    OledField(
                        value = editBody,
                        onValueChange = { editBody = it.take(2000) },
                        placeholder = "Write caption...",
                        singleLine = false,
                        minHeight = 90
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editTitle.isNotBlank() && !editBusy,
                    onClick = {
                        editBusy = true
                        scope.launch {
                            val tok = vm.supabaseRepo.getValidAuthToken() ?: ""
                            val updated = if (tok.isNotBlank()) HubRepository.updatePost(tok, target.id, editTitle.trim(), editBody.trim()) else null
                            editBusy = false
                            if (updated != null) {
                                posts = posts.map { if (it.id == target.id) it.copy(title = updated.title, body = updated.body) else it }
                                pendingEditPost = null
                                Toast.makeText(context, "Post updated", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Failed to update post", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text(if (editBusy) "Saving..." else "Save", color = MonoWhite, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!editBusy) pendingEditPost = null }) {
                    Text("Cancel", color = MonoSecondary)
                }
            }
        )
    }

    if (pendingReportPost != null) {
        val target = pendingReportPost!!
        AlertDialog(
            onDismissRequest = { pendingReportPost = null },
            containerColor = Color(0xFF141418),
            title = { Text("Report post", color = MonoWhite, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Unmarked NSFW", "Spam", "Broken Stream").forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(OledSurface)
                                .clickable {
                                    pendingReportPost = null
                                    scope.launch {
                                        val tok = vm.supabaseRepo.getValidAuthToken()
                                        if (tok.isNullOrBlank()) {
                                            Toast.makeText(context, "Sign in to report", Toast.LENGTH_SHORT).show()
                                            return@launch
                                        }
                                        if (HubRepository.reportTarget(tok, "post", target.id, reason)) {
                                            posts = posts.filterNot { it.id == target.id }
                                            Toast.makeText(context, "Report submitted", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(reason, color = MonoWhite, fontSize = 14.sp)
                            Icon(Icons.Default.Flag, contentDescription = null, tint = MonoMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingReportPost = null }) {
                    Text("Cancel", color = MonoSecondary)
                }
            }
        )
    }

    if (pendingDeletePost != null) {
        val target = pendingDeletePost!!
        Dialog(onDismissRequest = { pendingDeletePost = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(OledCard)
                    .padding(20.dp)
            ) {
                Text(
                    text = "Delete post?",
                    color = MonoWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "This post and its comments will be permanently removed.",
                    color = MonoSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                ) {
                    Box(
                        modifier = Modifier
                            .mochyPress { pendingDeletePost = null }
                            .clip(CircleShape)
                            .background(OledSurface)
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text("Cancel", color = MonoWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFF43F5E))
                            .clickable {
                                pendingDeletePost = null
                                scope.launch {
                                    val tok = vm.supabaseRepo.getValidAuthToken() ?: return@launch
                                    if (HubRepository.deletePost(tok, target.id)) {
                                        posts = posts.filterNot { it.id == target.id }
                                        Toast.makeText(context, "Post deleted", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text("Delete", color = MonoWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (showMyMoments && !currentUserId.isNullOrBlank()) {
            ProfileMomentsScreen(
                vm = vm,
                userId = currentUserId,
                currentUserId = currentUserId,
                onClose = { showMyMoments = false },
                onAnimeClick = onAnimeClick,
                onOpenUserProfile = onOpenUserProfile,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
internal fun OledHubPostCard(
    post: HubPost,
    authorProfile: com.nyyrox.aniverse.data.supabase.CloudProfile? = null,
    myVote: Int,
    isSaved: Boolean,
    isOwner: Boolean,
    isFollowing: Boolean,
    currentUserId: String?,
    tokenProvider: () -> String?,
    onOpenProfile: () -> Unit,
    onFollow: () -> Unit,
    onVote: (Int) -> Unit,
    onBookmark: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onImageClick: (String) -> Unit,
    onOpenUserProfile: ((String) -> Unit)?,
    onShowLikes: () -> Unit,
    canPin: Boolean = false,
    onPin: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showHeartBurst by remember { mutableStateOf(false) }
    var commentsOpenTrigger by remember { mutableIntStateOf(0) }

    com.nyyrox.aniverse.ui.components.decorations.ThreadFrameContainer(
        decorationId = post.decorationId,
        baseBackground = OledCard,
        shape = RoundedCornerShape(20.dp),
        showImageLayers = post.mediaUrls.isEmpty(),
        modifier = Modifier
            .fillMaxWidth()
            // Cards with their own thread theme keep their design.
            .then(
                if (post.decorationId.isNullOrBlank() || post.decorationId == "none") {
                    Modifier.winterSnowCap(20.dp)
                } else Modifier
            )
            .pointerInput(post.id, myVote) {
                detectTapGestures(
                    onDoubleTap = {
                        com.nyyrox.aniverse.util.AppHaptics.tick(context)
                        if (myVote != 1) onVote(1)
                        showHeartBurst = true
                        scope.launch {
                            delay(650)
                            showHeartBurst = false
                        }
                    }
                )
            }
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp)
    ) {
        // Author Header (clicking opens Profile directly)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenProfile),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val effectiveFrame = authorProfile?.avatarDecoration?.takeIf { it.isNotBlank() }
                    ?: authorProfile?.avatarFrame?.takeIf { it.isNotBlank() }
                    ?: authorProfile?.frame?.takeIf { it.isNotBlank() }
                    ?: post.frame?.takeIf { it.isNotBlank() && it != "null" }
                val effectiveAvatar = authorProfile?.avatarUrl?.takeIf { it.isNotBlank() } ?: post.avatar
                val effectiveAuthorName = authorProfile?.displayName?.takeIf { it.isNotBlank() }
                    ?: authorProfile?.username?.takeIf { it.isNotBlank() }
                    ?: post.authorName
                val effectiveVerified = authorProfile?.isVerified ?: post.isVerified
                val effectiveLevel = authorProfile?.let {
                    val xp = it.totalXp ?: 0L
                    if (xp > 0L) com.nyyrox.aniverse.data.LevelAndStreakSystem.calculateLevel(xp) else it.level
                } ?: post.level
                val effectiveUname = authorProfile?.username?.takeIf { it.isNotBlank() } ?: post.uname
                val resolvedFrameUrl = remember(effectiveFrame) { getResolvedFrameUrl(effectiveFrame) }
                Box(
                    modifier = Modifier.size(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(OledPill),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!effectiveAvatar.isNullOrBlank()) {
                            AsyncImage(
                                model = effectiveAvatar,
                                contentDescription = effectiveAuthorName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = effectiveAuthorName.take(1).uppercase(),
                                color = MonoWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (resolvedFrameUrl != null) {
                        ApngDecorationImage(
                            url = resolvedFrameUrl,
                            contentDescription = "Avatar Frame",
                            modifier = Modifier
                                .wrapContentSize(align = Alignment.Center, unbounded = true)
                                .requiredSize(48.dp)
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                            effectId = authorProfile?.equippedTextEffect ?: authorProfile?.textEffect,
                            text = effectiveAuthorName,
                            fontId = authorProfile?.equippedFontStyle,
                            colorId = authorProfile?.nameColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (effectiveVerified) {
                            Spacer(Modifier.width(4.dp))
                            com.nyyrox.aniverse.ui.components.VerifiedTickWithBubble(
                                size = 14.dp,
                                tint = MonoWhite
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(OledPill)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Lv $effectiveLevel",
                                color = MonoSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            if (!effectiveUname.isNullOrBlank()) append("@$effectiveUname · ")
                            append(hubAgo(post.ts))
                        },
                        color = MonoMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            if (!isOwner) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isFollowing) OledPill else MonoWhite)
                        .clickable(onClick = onFollow)
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (isFollowing) "Following" else "Follow",
                        color = if (isFollowing) MonoSecondary else OledBlack,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (canPin && onPin != null) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = if (post.isPinned) "Unpin post" else "Pin post",
                    tint = if (post.isPinned) MonoWhite else MonoMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onPin)
                )
            }

            if (isOwner) {
                if (onEdit != null) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit post",
                        tint = MonoMuted,
                        modifier = Modifier
                            .size(17.dp)
                            .clickable(onClick = onEdit)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete post",
                    tint = MonoMuted,
                    modifier = Modifier
                        .size(19.dp)
                        .clickable(onClick = onDelete)
                )
            } else if (onReport != null) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Flag,
                    contentDescription = "Report post",
                    tint = MonoMuted,
                    modifier = Modifier
                        .size(17.dp)
                        .clickable(onClick = onReport)
                )
            }
        }

        if (post.isPinned || post.isNsfw) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (post.isPinned) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(OledPill)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = MonoWhite,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "Pinned",
                            color = MonoWhite,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (post.isNsfw) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x33F43F5E))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "18+ NSFW",
                            color = Color(0xFFF87171),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = post.title,
            color = MonoWhite,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 20.sp
        )

        val isBattlePoll = remember(post.body) { post.body.trim().startsWith("[BATTLE_POLL:") }
        if (post.body.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            val pollMatch = Regex("""^\[BATTLE_POLL:(\[.*?\])]\s*([\s\S]*)$""").find(post.body.trim())
            if (pollMatch != null) {
                val pollJson = pollMatch.groupValues[1]
                val restBody = pollMatch.groupValues[2].trim()
                if (restBody.isNotBlank()) {
                    HubPostBodyText(text = restBody)
                    Spacer(Modifier.height(8.dp))
                }
                HubBattlePollCard(postId = post.id, pollJson = pollJson)
            } else {
                HubPostBodyText(text = post.body)
            }
        }

        if (!post.animeTitle.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(OledSurface)
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = MonoWhite,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = post.animeTitle,
                    color = MonoWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!isBattlePoll && post.mediaUrls.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            if (post.mediaUrls.size == 1) {
                AsyncImage(
                    model = post.mediaUrls.first(),
                    contentDescription = post.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(OledSurface)
                        .clickable { onImageClick(post.mediaUrls.first()) }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    post.mediaUrls.take(2).forEach { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = post.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(OledSurface)
                                .clickable { onImageClick(url) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Action Row (Compact animated monochrome pills, zero colored borders)
        val isLiked = myVote == 1
        val saveBg by animateColorAsState(
            targetValue = if (isSaved) MonoWhite else OledSurface,
            animationSpec = tween(180),
            label = "saveBg"
        )
        val saveFg by animateColorAsState(
            targetValue = if (isSaved) OledBlack else MonoSecondary,
            animationSpec = tween(180),
            label = "saveFg"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.nyyrox.aniverse.ui.components.MochyLikeButton(
                    liked = isLiked,
                    count = post.score,
                    onClick = { onVote(1) },
                    onCountClick = if (post.score > 0) onShowLikes else null,
                    size = 18.dp
                )

                Spacer(Modifier.width(8.dp))

                Row(
                    modifier = Modifier
                        .mochyPress { commentsOpenTrigger++ }
                        .clip(CircleShape)
                        .background(OledSurface)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = MonoSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${post.commentsCount}",
                        color = MonoSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Views",
                        tint = MonoMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${post.views}",
                        color = MonoMuted,
                        fontSize = 11.5.sp
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(saveBg)
                        .clickable(onClick = onBookmark)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Save",
                        tint = saveFg,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isSaved) "Saved" else "Save",
                        color = saveFg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.width(6.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OledSurface)
                        .clickable(onClick = onShare)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share",
                        tint = MonoSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Share",
                        color = MonoSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        ZenkaiCommentsSection(
            targetId = "hub:${post.id}",
            targetType = "hub",
            targetTitle = post.title,
            targetPoster = post.mediaUrls.firstOrNull(),
            currentUserId = currentUserId,
            tokenProvider = tokenProvider,
            onOpenUserProfile = onOpenUserProfile,
            openTrigger = commentsOpenTrigger,
            hidePreviewCard = true
        )
    }

    val burstRingScale by animateFloatAsState(
        targetValue = if (showHeartBurst) 1.75f else 0.4f,
        animationSpec = tween(520),
        label = "burstRingScale"
    )
    val burstRingAlpha by animateFloatAsState(
        targetValue = if (showHeartBurst) 0f else 0.55f,
        animationSpec = tween(520),
        label = "burstRingAlpha"
    )
    val burstFloatY by animateFloatAsState(
        targetValue = if (showHeartBurst) -26f else 10f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "burstFloatY"
    )

    if (showHeartBurst) {
        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .graphicsLayer {
                        scaleX = burstRingScale
                        scaleY = burstRingScale
                        alpha = burstRingAlpha
                    }
                    .clip(CircleShape)
                    .background(Color(0xFFF43F5E).copy(alpha = 0.25f))
            )
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = Color(0xFFFB7185),
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        translationX = -14.dp.toPx()
                        translationY = (burstFloatY - 22f).dp.toPx() / 2.75f
                        rotationZ = -18f
                    }
            )
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = Color(0xFFFB7185),
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer {
                        translationX = 15.dp.toPx()
                        translationY = (burstFloatY - 28f).dp.toPx() / 2.75f
                        rotationZ = 16f
                    }
            )
        }
    }

    AnimatedVisibility(
        visible = showHeartBurst,
        enter = scaleIn(
            initialScale = 0.2f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
        ) + fadeIn(tween(100)),
        exit = scaleOut(targetScale = 1.45f, animationSpec = tween(220)) + fadeOut(tween(220)),
        modifier = Modifier.align(Alignment.Center)
    ) {
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = null,
            tint = Color(0xFFF43F5E),
            modifier = Modifier
                .size(76.dp)
                .graphicsLayer { translationY = burstFloatY.dp.toPx() * 0.13f }
        )
    }
    }
}

@Composable
private fun HubPostBodyText(text: String) {
    val spoilerRegex = remember { Regex("""\|\|(.+?)\|\|""", RegexOption.DOT_MATCHES_ALL) }
    val matches = remember(text) { spoilerRegex.findAll(text).toList() }
    if (matches.isEmpty()) {
        Text(
            text = text,
            color = MonoSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        return
    }
    var revealed by remember(text) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var cursor = 0
        matches.forEach { m ->
            val before = text.substring(cursor, m.range.first).trim()
            if (before.isNotEmpty()) {
                Text(text = before, color = MonoSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            }
            val secret = m.groupValues[1]
            Box(
                modifier = Modifier
                    .mochyPress { revealed = !revealed }
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (revealed) OledSurface else Color(0xFF1F2128))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (revealed) secret else "Spoiler · Tap to reveal",
                    color = if (revealed) MonoWhite else MonoSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (revealed) FontWeight.Normal else FontWeight.SemiBold,
                    lineHeight = 18.sp
                )
            }
            cursor = m.range.last + 1
        }
        if (cursor < text.length) {
            val after = text.substring(cursor).trim()
            if (after.isNotEmpty()) {
                Text(text = after, color = MonoSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HubComposerSheet(
    vm: MainViewModel,
    sheetState: androidx.compose.material3.SheetState,
    onDismiss: () -> Unit,
    onPublish: (tag: String, title: String, body: String, animeTitle: String?, animeEpisode: Int?, isNsfw: Boolean, decorationId: String?, uris: List<Uri>, done: (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val isAdult = remember { com.nyyrox.aniverse.util.UserPreferences.isAdultCached(context) }
    var tag by remember { mutableStateOf("#Art") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var animeTitle by remember { mutableStateOf("") }
    var animeEpisode by remember { mutableStateOf("") }
    var isNsfw by remember { mutableStateOf(false) }
    val selectedUris = remember { mutableStateListOf<Uri>() }
    var submitting by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        selectedUris.clear()
        selectedUris.addAll(uris.take(4))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OledCard,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Create Hub Post",
                    color = MonoWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = MonoSecondary, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            OledField(
                value = title,
                onValueChange = { title = it.take(140) },
                placeholder = "Post title...",
                singleLine = true
            )

            Spacer(Modifier.height(10.dp))

            OledField(
                value = body,
                onValueChange = { body = it.take(2000) },
                placeholder = "Write caption, theory, or ||spoiler||...",
                singleLine = false,
                minHeight = 96
            )

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    OledField(
                        value = animeTitle,
                        onValueChange = { animeTitle = it.take(140) },
                        placeholder = "Tag Anime / Movie (optional)...",
                        singleLine = true
                    )
                }
                Box(modifier = Modifier.width(84.dp)) {
                    OledField(
                        value = animeEpisode,
                        onValueChange = { s -> animeEpisode = s.filter { it.isDigit() }.take(4) },
                        placeholder = "Ep #",
                        singleLine = true
                    )
                }
            }
            if (isAdult) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .mochyPress { isNsfw = !isNsfw }
                        .clip(CircleShape)
                        .background(if (isNsfw) Color(0x33F43F5E) else OledSurface)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (isNsfw) "18+ NSFW: ON" else "18+ NSFW: OFF",
                        color = if (isNsfw) Color(0xFFF87171) else MonoSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (selectedUris.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    selectedUris.forEach { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Selected image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(OledSurface)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .mochyPress { picker.launch("image/*") }
                        .clip(CircleShape)
                        .background(OledSurface)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = MonoWhite, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Images (${selectedUris.size}/4)",
                        color = MonoWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val canSend = title.isNotBlank() && !submitting
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (canSend) MonoWhite else OledPill)
                        .clickable(enabled = canSend) {
                            submitting = true
                            onPublish(
                                tag,
                                title.trim(),
                                body.trim(),
                                animeTitle.trim().ifBlank { null },
                                animeEpisode.toIntOrNull(),
                                isAdult && isNsfw,
                                "default",
                                selectedUris.toList()
                            ) {
                                submitting = false
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (submitting) "Publishing..." else "Publish",
                        color = if (canSend) OledBlack else MonoMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun OledField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    minHeight: Int = 44
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OledSurface)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = MonoMuted, fontSize = 13.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(color = MonoWhite, fontSize = 13.sp, lineHeight = 19.sp),
            cursorBrush = SolidColor(MonoWhite),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (!singleLine) Modifier.height(minHeight.dp) else Modifier)
        )
    }
}

@Composable
internal fun HubPostFullscreenDialog(
    initialPost: HubPost,
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onOpenUserProfile: ((String) -> Unit)? = null,
    onDeleted: ((Long) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myUid = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId()

    var post by remember(initialPost.id) { mutableStateOf(initialPost) }
    var authorProfile by remember(initialPost.uid) { mutableStateOf<com.nyyrox.aniverse.data.supabase.CloudProfile?>(null) }
    LaunchedEffect(initialPost.uid) {
        if (initialPost.uid.isNotBlank()) {
            authorProfile = runCatching { vm.supabaseRepo.getProfilesByIds(listOf(initialPost.uid))[initialPost.uid] }.getOrNull()
        }
    }
    var myVote by remember(initialPost.id) { mutableIntStateOf(0) }
    var isSaved by remember(initialPost.id) { mutableStateOf(false) }
    var isFollowing by remember(initialPost.id) { mutableStateOf(false) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var likesDialogPostId by remember { mutableStateOf<Long?>(null) }
    var likesLoading by remember { mutableStateOf(false) }
    var likesUsers by remember { mutableStateOf<List<com.nyyrox.aniverse.data.community.HubPostLiker>>(emptyList()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(initialPost.id) {
        val tok = vm.supabaseRepo.getAuthToken()
        HubRepository.recordViews(listOf(initialPost.id))
        HubRepository.fetchPostById(initialPost.id, tok)?.let { fresh ->
            post = fresh
        }
        if (!tok.isNullOrBlank()) {
            val status = HubRepository.fetchFollowStatus(initialPost.uid, tok)
            isFollowing = status.following
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OledBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MonoWhite
                        )
                    }
                    Text(
                        text = "Post",
                        color = MonoWhite,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    OledHubPostCard(
                        post = post,
                        authorProfile = authorProfile,
                        myVote = myVote,
                        isSaved = isSaved,
                        isOwner = !myUid.isNullOrBlank() && myUid == post.uid,
                        isFollowing = isFollowing,
                        currentUserId = myUid,
                        tokenProvider = { vm.supabaseRepo.getAuthToken() },
                        onOpenProfile = {
                            onDismiss()
                            onOpenUserProfile?.invoke(post.uid)
                        },
                        onFollow = {
                            val t = vm.supabaseRepo.getAuthToken() ?: run {
                                Toast.makeText(context, "Sign in to follow users", Toast.LENGTH_SHORT).show()
                                return@OledHubPostCard
                            }
                            val nextFollow = !isFollowing
                            isFollowing = nextFollow
                            scope.launch {
                                val res = HubRepository.toggleFollow(t, post.uid)
                                if (res != null) isFollowing = res.first
                            }
                        },
                        onVote = { dir ->
                            val t = vm.supabaseRepo.getAuthToken() ?: run {
                                Toast.makeText(context, "Sign in to like posts", Toast.LENGTH_SHORT).show()
                                return@OledHubPostCard
                            }
                            val targetDir = if (myVote == dir) 0 else dir
                            val delta = targetDir - myVote
                            myVote = targetDir
                            post = post.copy(score = (post.score + delta).coerceAtLeast(0))
                            scope.launch {
                                val res = HubRepository.votePost(t, post.id, targetDir)
                                if (res != null) {
                                    post = post.copy(score = res.first)
                                    myVote = res.second
                                }
                            }
                        },
                        onBookmark = {
                            val t = vm.supabaseRepo.getAuthToken() ?: run {
                                Toast.makeText(context, "Sign in to save posts", Toast.LENGTH_SHORT).show()
                                return@OledHubPostCard
                            }
                            isSaved = !isSaved
                            scope.launch {
                                val res = HubRepository.toggleBookmark(t, post.id)
                                if (res != null) isSaved = res
                            }
                        },
                        onDelete = { showDeleteConfirm = true },
                        canPin = vm.cloudProfile?.isVerified == true,
                        onPin = {
                            val t = vm.supabaseRepo.getAuthToken() ?: return@OledHubPostCard
                            scope.launch {
                                val pinned = HubRepository.togglePinPost(t, post.id)
                                if (pinned != null) {
                                    post = post.copy(isPinned = pinned)
                                    Toast.makeText(context, if (pinned) "Post pinned" else "Post unpinned", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onShare = {
                            val shareUrl = "https://zenkai.cfd/hub?post=${post.id}"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, post.title)
                                putExtra(Intent.EXTRA_TEXT, "${post.title}\n$shareUrl")
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Hub Post"))
                        },
                        onImageClick = { url -> previewImageUrl = url },
                        onOpenUserProfile = onOpenUserProfile,
                        onShowLikes = {
                            likesDialogPostId = post.id
                            likesLoading = true
                            likesUsers = emptyList()
                            scope.launch {
                                likesUsers = HubRepository.fetchPostLikes(post.id)
                                likesLoading = false
                            }
                        }
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }

            if (previewImageUrl != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.94f))
                        .clickable { previewImageUrl = null },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = previewImageUrl,
                        contentDescription = "Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                }
            }

            if (likesDialogPostId != null) {
                androidx.compose.ui.window.Dialog(onDismissRequest = { likesDialogPostId = null }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(OledCard)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Liked by", color = MonoWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        if (likesLoading) {
                            Text("Loading...", color = MonoSecondary, fontSize = 12.5.sp)
                        } else if (likesUsers.isEmpty()) {
                            Text("No likes yet.", color = MonoSecondary, fontSize = 12.5.sp)
                        } else {
                            likesUsers.take(30).forEach { liker ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            likesDialogPostId = null
                                            onDismiss()
                                            onOpenUserProfile?.invoke(liker.uid)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AsyncImage(
                                        model = liker.avatar ?: "https://s4.anilist.co/file/anilistcdn/user/avatar/large/default.png",
                                        contentDescription = liker.dname,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                    )
                                    Text(
                                        text = liker.dname,
                                        color = MonoWhite,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showDeleteConfirm) {
                androidx.compose.ui.window.Dialog(onDismissRequest = { showDeleteConfirm = false }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(OledCard)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Delete post?", color = MonoWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("This action cannot be undone.", color = MonoSecondary, fontSize = 13.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "Cancel",
                                color = MonoSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .mochyPress { showDeleteConfirm = false }
                                    .clip(RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Delete",
                                color = Color(0xFFF43F5E),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        showDeleteConfirm = false
                                        val t = vm.supabaseRepo.getAuthToken() ?: return@clickable
                                        scope.launch {
                                            if (HubRepository.deletePost(t, post.id)) {
                                                onDeleted?.invoke(post.id)
                                                onDismiss()
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TopHubPostsHomeRow(
    vm: MainViewModel,
    onOpenPost: (HubPost) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onSeeAll: () -> Unit
) {
    val colors = com.nyyrox.aniverse.ui.theme.LocalAppColors.current
    val context = LocalContext.current
    var sort by remember { mutableStateOf("hot") }
    var userSwitched by remember { mutableStateOf(false) }
    val initialCached = remember(sort) { HubRepository.peekHomeFeedCache(context, sort = sort, limit = 12) }
    var posts by remember { mutableStateOf(initialCached.first) }
    var loading by remember { mutableStateOf(initialCached.first.isEmpty()) }

    LaunchedEffect(sort) {
        val (cachedList, isFresh) = HubRepository.peekHomeFeedCache(context, sort = sort, limit = 12)
        if (cachedList.isNotEmpty()) {
            posts = cachedList
            loading = false
        }
        if (userSwitched || !isFresh || cachedList.isEmpty()) {
            loading = posts.isEmpty()
            val fresh = HubRepository.fetchHomeFeedCached(
                context = context,
                sort = sort,
                limit = 12,
                force = userSwitched,
                token = vm.supabaseRepo.getAuthToken()
            )
            if (fresh.isNotEmpty()) posts = fresh
            loading = false
            userSwitched = false
        }
    }

    if (!loading && posts.isEmpty()) return

    var homeAuthorProfiles by remember { mutableStateOf<Map<String, com.nyyrox.aniverse.data.supabase.CloudProfile>>(emptyMap()) }
    LaunchedEffect(posts) {
        val ids = posts.map { it.uid }.filter { it.isNotBlank() }.distinct()
        if (ids.isNotEmpty()) {
            val map = runCatching { vm.supabaseRepo.getProfilesByIds(ids) }.getOrDefault(emptyMap())
            if (map.isNotEmpty()) homeAuthorProfiles = homeAuthorProfiles + map
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Whatshot,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Trending in Hub",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("hot" to "Hot", "top" to "Top").forEach { (key, label) ->
                    val active = sort == key
                    val activeTextColor = if (colors.accent.luminance() > 0.55f) Color.Black else Color.White
                    val pillBg by animateColorAsState(
                        targetValue = if (active) colors.accent else Color.White.copy(alpha = 0.08f),
                        animationSpec = tween(220),
                        label = "hubHomePillBg"
                    )
                    val pillFg by animateColorAsState(
                        targetValue = if (active) activeTextColor else colors.textSecondary,
                        animationSpec = tween(220),
                        label = "hubHomePillFg"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBg)
                            .clickable {
                                if (sort != key) {
                                    userSwitched = true
                                    sort = key
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillFg
                        )
                    }
                }
                Text(
                    text = "See all",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onSeeAll)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        if (loading && posts.isEmpty()) {
            val shimmerTransition = rememberInfiniteTransition(label = "hubHomeShimmer")
            val shift by shimmerTransition.animateFloat(
                initialValue = 0f,
                targetValue = 600f,
                animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
                label = "hubShimmerShift"
            )
            val shimmerBrush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.04f),
                    Color.White.copy(alpha = 0.11f),
                    Color.White.copy(alpha = 0.04f)
                ),
                start = androidx.compose.ui.geometry.Offset(shift - 300f, 0f),
                end = androidx.compose.ui.geometry.Offset(shift, 120f)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(3) {
                    Box(
                        modifier = Modifier
                            .width(284.dp)
                            .height(138.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(shimmerBrush)
                    )
                }
            }
        } else {
            val rowState = rememberLazyListState()
            val snapFling = rememberSnapFlingBehavior(lazyListState = rowState)
            AnimatedContent(
                targetState = posts,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "hubHomePosts"
            ) { list ->
                LazyRow(
                    state = rowState,
                    flingBehavior = snapFling,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(list, key = { it.id }) { p ->
                        Column(
                            modifier = Modifier
                                .width(284.dp)
                                .height(150.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                                .clickable { onOpenPost(p) }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenUserProfile(p.uid) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val authorProf = homeAuthorProfiles[p.uid]
                                val trendAvatar = authorProf?.avatarUrl?.takeIf { it.isNotBlank() } ?: p.avatar
                                val trendName = authorProf?.displayName?.takeIf { it.isNotBlank() }
                                    ?: authorProf?.username?.takeIf { it.isNotBlank() }
                                    ?: p.authorName
                                val trendVerified = authorProf?.isVerified ?: p.isVerified
                                val trendLevel = authorProf?.let {
                                    val xp = it.totalXp ?: 0L
                                    if (xp > 0L) com.nyyrox.aniverse.data.LevelAndStreakSystem.calculateLevel(xp) else it.level
                                } ?: p.level
                                AsyncImage(
                                    model = trendAvatar ?: "https://s4.anilist.co/file/anilistcdn/user/avatar/large/default.png",
                                    contentDescription = trendName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                )
                                Box(modifier = Modifier.weight(1f, fill = false)) {
                                    com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer(
                                        effectId = authorProf?.equippedTextEffect ?: authorProf?.textEffect,
                                        text = trendName,
                                        fontId = authorProf?.equippedFontStyle,
                                        colorId = authorProf?.nameColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (trendVerified) {
                                    com.nyyrox.aniverse.ui.components.VerifiedTickWithBubble(
                                        size = 13.dp,
                                        tint = Color(0xFF38BDF8)
                                    )
                                }
                                Text(
                                    text = "Lv $trendLevel",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = p.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 18.sp
                                    )
                                    if (p.body.isNotBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = p.body,
                                            fontSize = 11.5.sp,
                                            color = colors.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                                if (p.mediaUrls.isNotEmpty()) {
                                    AsyncImage(
                                        model = p.mediaUrls.first(),
                                        contentDescription = p.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF141418))
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFFF43F5E),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("${p.score}", fontSize = 11.sp, color = colors.textSecondary)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("${p.commentsCount}", fontSize = 11.sp, color = colors.textSecondary)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text("${p.views}", fontSize = 11.sp, color = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


private data class BattlePollFighterOption(
    val name: String,
    val anime: String?,
    val image: String?
)

@Composable
private fun HubBattlePollCard(postId: Long, pollJson: String) {
    val ctx = LocalContext.current
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var token by remember(ctx) { mutableStateOf("") }
    val options = remember(pollJson) {
        runCatching {
            val arr = org.json.JSONArray(pollJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name").trim()
                    if (name.isNotBlank()) {
                        add(
                            BattlePollFighterOption(
                                name = name,
                                anime = o.optString("anime").takeIf { it.isNotBlank() && it != "null" },
                                image = o.optString("image").takeIf { it.startsWith("http") }
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
    var poll by remember(postId) { mutableStateOf(com.nyyrox.aniverse.data.community.HubBattlePoll()) }
    var voting by remember(postId) { mutableStateOf(false) }

    LaunchedEffect(postId) {
        val repo = com.nyyrox.aniverse.data.supabase.SupabaseRepository()
        val tok = repo.getValidAuthToken() ?: repo.getAuthToken().orEmpty()
        token = tok
        poll = HubRepository.fetchBattlePoll(postId, tok)
    }

    val total = poll.counts.values.sum()

    fun castVote(idx: Int) {
        if (poll.myVote != null || voting) return
        if (token.isBlank()) {
            Toast.makeText(ctx, "Sign in to vote", Toast.LENGTH_SHORT).show()
            return
        }
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        val previous = poll
        // Optimistic update
        val nextCounts = poll.counts.toMutableMap()
        nextCounts[idx] = (nextCounts[idx] ?: 0) + 1
        poll = poll.copy(counts = nextCounts, myVote = idx)
        voting = true
        scope.launch {
            val res = HubRepository.voteBattlePoll(postId, idx, token)
            voting = false
            if (res != null) {
                poll = res
            } else {
                // Roll back UI on failure
                poll = previous
                Toast.makeText(ctx, "Vote failed — rolled back", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (options.size) {
            2 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BattlePollFighterCard(options[0], 0, poll, total, Modifier.weight(1f)) { castVote(0) }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE11D48).copy(alpha = 0.2f))
                            .border(1.dp, Color(0xFFE11D48).copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("VS", color = Color(0xFFFF6B8B), fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    BattlePollFighterCard(options[1], 1, poll, total, Modifier.weight(1f)) { castVote(1) }
                }
            }
            3 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEachIndexed { idx, opt ->
                        BattlePollFighterCard(opt, idx, poll, total, Modifier.weight(1f)) { castVote(idx) }
                    }
                }
            }
            else -> {
                // 4 as 2x2 grid (or rows of 2)
                options.chunked(2).forEachIndexed { rowIdx, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pair.forEachIndexed { colIdx, opt ->
                            val idx = rowIdx * 2 + colIdx
                            BattlePollFighterCard(opt, idx, poll, total, Modifier.weight(1f)) { castVote(idx) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Text(
            text = "$total ${if (total == 1) "vote" else "votes"}" + if (poll.myVote != null) " · You voted" else " · Tap a fighter to vote",
            color = Color(0xFF9A9AA0),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun BattlePollFighterCard(
    opt: BattlePollFighterOption,
    idx: Int,
    poll: com.nyyrox.aniverse.data.community.HubBattlePoll,
    total: Int,
    modifier: Modifier,
    onVote: () -> Unit
) {
    val votes = poll.counts[idx] ?: 0
    val pct = if (total > 0) (votes * 100 / total) else 0
    val votedThis = poll.myVote == idx
    val hasVoted = poll.myVote != null
    val animPct by animateFloatAsState(
        targetValue = if (hasVoted) pct / 100f else 0f,
        animationSpec = tween(520),
        label = "pollPct$idx"
    )
    val animVotes by androidx.compose.animation.core.animateIntAsState(
        targetValue = votes,
        animationSpec = tween(520),
        label = "pollVotes$idx"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (votedThis) Color(0xFFE11D48).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
            .border(1.dp, if (votedThis) Color(0xFFE11D48) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .mochyPress { if (!hasVoted) onVote() }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (opt.image != null) {
            AsyncImage(
                model = opt.image,
                contentDescription = opt.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.5.dp, if (votedThis) Color(0xFFE11D48) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            )
        }
        Text(
            text = opt.name,
            color = MonoWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!opt.anime.isNullOrBlank()) {
            Text(
                text = opt.anime,
                color = Color(0xFF9A9AA0),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (hasVoted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animPct.coerceIn(0f, 1f))
                        .background(if (votedThis) Color(0xFFE11D48) else Color.White.copy(alpha = 0.55f))
                )
            }
            Text(
                text = "$pct% ($animVotes)",
                color = if (votedThis) Color(0xFFFF6B8B) else Color(0xFF9A9AA0),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            Text(
                text = "Vote",
                color = Color(0xFF9A9AA0),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
