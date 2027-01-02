package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.components.winter.WinterSnowfall
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nyyrox.aniverse.data.community.HubMoment
import com.nyyrox.aniverse.data.community.HubRepository
import com.nyyrox.aniverse.viewmodel.MainViewModel
import com.nyyrox.aniverse.util.UserPreferences

private const val PAGE = 30

/** A person's moments as a reel grid; tapping a tile opens the reel viewer at that clip. */
@Composable
fun ProfileMomentsScreen(
    vm: MainViewModel,
    userId: String,
    currentUserId: String?,
    onClose: () -> Unit,
    onAnimeClick: ((Int) -> Unit)? = null,
    onOpenUserProfile: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var moments by remember(userId) { mutableStateOf<List<HubMoment>>(emptyList()) }
    var loading by remember(userId) { mutableStateOf(true) }
    var error by remember(userId) { mutableStateOf<String?>(null) }
    var hasMore by remember(userId) { mutableStateOf(true) }
    var offset by remember(userId) { mutableIntStateOf(0) }
    var page by remember(userId) { mutableIntStateOf(0) }
    var reload by remember(userId) { mutableIntStateOf(0) }
    var openId by remember(userId) { mutableStateOf<Long?>(null) }

    LaunchedEffect(userId, page, reload) {
        loading = true
        error = null
        val token = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
        val res = HubRepository.fetchMoments(
            sort = "latest",
            limit = PAGE,
            offset = offset,
            uid = userId,
            nsfw = UserPreferences.canViewNsfwCached(context),
            token = token
        )
        if (res.error != null) {
            error = res.error
        } else {
            moments = (moments + res.moments.filter { it.uid == userId }).distinctBy { it.id }
            offset += res.moments.size
            hasMore = res.moments.size >= PAGE
        }
        loading = false
    }

    BackHandler { if (openId != null) openId = null else onClose() }

    // Swallow taps so they do not reach the profile underneath.
    Box(modifier.background(Color.Black).pointerInput(Unit) { detectTapGestures {} }) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(Modifier.width(4.dp))
                Text("Moments", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            when {
                moments.isEmpty() && loading -> Centered {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                }
                moments.isEmpty() && error != null -> Centered {
                    TextButton(onClick = { reload++ }) { Text("Could not load. Tap to retry", color = Color.White) }
                }
                moments.isEmpty() -> Centered {
                    Text("No moments yet", color = Color(0xFFA1A1AA))
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(moments, key = { it.id }) { m ->
                        // Ask for the next page as the end comes into view.
                        if (m.id == moments.last().id && hasMore && !loading && error == null) {
                            LaunchedEffect(m.id) { page++ }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(9f / 16f)
                                .background(Color(0xFF15151A))
                                .clickable { openId = m.id }
                        ) {
                            AsyncImage(
                                model = m.animeCover,
                                contentDescription = m.animeTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Column(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                                    .padding(6.dp)
                            ) {
                                Text("Ep ${m.episode}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("${m.views} views", color = Color(0xFFD4D4D8), fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        if (openId == null) {
            WinterSnowfall(Modifier.matchParentSize(), flakes = 14, strength = 0.4f)
        }

        openId?.let { id ->
            ZenkaiMomentsPager(
                vm = vm,
                currentUserId = currentUserId,
                onAnimeClick = onAnimeClick,
                onOpenUserProfile = onOpenUserProfile,
                initialMoments = moments,
                initialMomentId = id,
                onClose = { openId = null },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
