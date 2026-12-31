package com.nyyrox.aniverse.ui.screens
import com.nyyrox.aniverse.ui.theme.mochyPress
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.snapshotFlow
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.text.font.FontFamily
import com.nyyrox.aniverse.ui.components.decorations.ApngDecorationImage
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.nyyrox.aniverse.data.ascension.*
import com.nyyrox.aniverse.ui.components.decorations.TextEffectRenderer
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.requiredSize
import com.nyyrox.aniverse.data.decorations.FrameItem
import com.nyyrox.aniverse.data.decorations.PRESET_FRAMES
import com.nyyrox.aniverse.data.getAllTimeStats
import com.nyyrox.aniverse.data.getDailyStats
import com.nyyrox.aniverse.data.getWeeklyStats
import com.nyyrox.aniverse.ui.adaptive.LocalZenkaiDeviceProfile
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.nyyrox.aniverse.ui.components.ShimmerBox
import com.nyyrox.aniverse.data.supabase.AuthState
import com.nyyrox.aniverse.data.UserProfile
import com.nyyrox.aniverse.ui.components.DownloadSettingsSheet
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.ThemeMode
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
enum class CustomizeTab(val label: String) {
    IDENTITY("Identity"), AVATAR("Avatar"), FRAME("Frame"), BANNER("Banner"),
    NAME("Name"), FONT("Font"), EFFECT("Shader"), BADGE("Badge"), THREADS("Threads");

    companion object {
        const val BADGE_ID = 7
        /** Old int ids still work: 4 was Ascension, 5 Threads, 6 Appearance (gone). */
        fun from(i: Int) = when (i) {
            1 -> AVATAR; 2 -> FRAME; 3 -> BANNER; 4 -> NAME; 5 -> THREADS
            7 -> BADGE; 8 -> FONT; 9 -> EFFECT; else -> IDENTITY
        }
    }
}

@Composable
fun ProfileCustomizeScreen(
    vm: MainViewModel,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onNavigate: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalAppColors.current
    val isDark = LocalIsDark.current
    val userProfile = vm.userProfile
    val pageBg = colors.bg
    val textPrimary = colors.textPrimary
    val textSecondary = colors.textSecondary
    val textMuted = colors.textMuted
    val borderColor = colors.glass.border
    val cardElevated = colors.surfaceElevated
    val effectiveXp = maxOf(userProfile.totalXp, userProfile.exp)
    val progress = remember(effectiveXp) { getLevelProgress(effectiveXp) }
    val initialEditTab = initialTab
    val blockSheetScroll = remember { object : NestedScrollConnection {} }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .statusBarsPadding()
    ) {
                var editTab by remember { mutableStateOf(CustomizeTab.from(initialEditTab)) }
                var editName by remember { mutableStateOf(userProfile.displayName) }
                var editBio by remember { mutableStateOf(userProfile.bio) }
                var editUsername by remember { mutableStateOf(userProfile.username) }
                var editAvatarUrl by remember { mutableStateOf(userProfile.avatarUrl) }
                var editBannerUrl by remember { mutableStateOf(userProfile.bannerUrl) }
                var editFrameId by remember { mutableStateOf(userProfile.avatarDecorationId ?: userProfile.avatarFrameId ?: "none") }

                var editColorId by remember { mutableStateOf(userProfile.nameColor ?: "default") }
                var editFontId by remember { mutableStateOf(userProfile.equippedFontStyle ?: "default") }
                var editEffectId by remember { mutableStateOf(userProfile.textEffectId ?: "none") }
                var editTitle by remember { mutableStateOf(userProfile.equippedTitle ?: "Otaku") }
                var previewThreadFrameId by remember {
                    mutableStateOf(
                        com.nyyrox.aniverse.data.cosmetics.CosmeticRepository
                            .getCachedBundle(context)?.customization?.defaultThreadFrameId
                    )
                }

                val sheetEffectiveLevel = progress.level

                var isUploadingAvatar by remember { mutableStateOf(false) }
                var isUploadingBanner by remember { mutableStateOf(false) }
                var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
                var pendingCropIsBanner by remember { mutableStateOf(false) }

                pendingCropUri?.let { cropUri ->
                    com.nyyrox.aniverse.ui.components.ImageCropDialog(
                        imageUri = cropUri,
                        isBanner = pendingCropIsBanner,
                        onDismiss = { pendingCropUri = null },
                        onCropped = { bytes ->
                            val isBan = pendingCropIsBanner
                            pendingCropUri = null
                            if (isBan) {
                                isUploadingBanner = true
                                Toast.makeText(context, "Uploading banner...", Toast.LENGTH_SHORT).show()
                                vm.uploadBannerBytes(bytes, "image/jpeg") { success, err ->
                                    isUploadingBanner = false
                                    if (success) {
                                        val uploadedUrl = vm.userProfile.bannerUrl
                                        if (uploadedUrl.isNotBlank()) editBannerUrl = uploadedUrl
                                        Toast.makeText(context, "Banner uploaded & saved", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, err ?: "Banner upload failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } else {
                                isUploadingAvatar = true
                                Toast.makeText(context, "Uploading avatar...", Toast.LENGTH_SHORT).show()
                                vm.uploadAvatarBytes(bytes, "image/jpeg") { success, err ->
                                    isUploadingAvatar = false
                                    if (success) {
                                        val uploadedUrl = vm.userProfile.avatarUrl
                                        if (uploadedUrl.isNotBlank()) editAvatarUrl = uploadedUrl
                                        Toast.makeText(context, "Avatar uploaded & saved", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, err ?: "Avatar upload failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    )
                }

                val avatarPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
                ) { uri: Uri? ->
                    uri?.let { picked ->
                        val mime = context.contentResolver.getType(picked).orEmpty()
                        if (mime.contains("gif", ignoreCase = true)) {
                            isUploadingAvatar = true
                            Toast.makeText(context, "Uploading avatar...", Toast.LENGTH_SHORT).show()
                            vm.uploadAvatar(context, picked) { success, err ->
                                isUploadingAvatar = false
                                if (success) {
                                    val uploadedUrl = vm.userProfile.avatarUrl
                                    if (uploadedUrl.isNotBlank()) editAvatarUrl = uploadedUrl
                                    Toast.makeText(context, "Avatar uploaded & saved", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, err ?: "Avatar upload failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            pendingCropIsBanner = false
                            pendingCropUri = picked
                        }
                    }
                }

                val bannerPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
                ) { uri: Uri? ->
                    uri?.let { picked ->
                        val mime = context.contentResolver.getType(picked).orEmpty()
                        if (mime.contains("gif", ignoreCase = true)) {
                            isUploadingBanner = true
                            Toast.makeText(context, "Uploading banner...", Toast.LENGTH_SHORT).show()
                            vm.uploadBanner(context, picked) { success, err ->
                                isUploadingBanner = false
                                if (success) {
                                    val uploadedUrl = vm.userProfile.bannerUrl
                                    if (uploadedUrl.isNotBlank()) editBannerUrl = uploadedUrl
                                    Toast.makeText(context, "Banner uploaded & saved", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, err ?: "Banner upload failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            pendingCropIsBanner = true
                            pendingCropUri = picked
                        }
                    }
                }

                var avatarList by remember { mutableStateOf(ANILIST_TMDB_AVATARS) }
                var avatarPage by remember { mutableIntStateOf(1) }
                var isLoadingMoreAvatars by remember { mutableStateOf(false) }
                val avatarGridState = rememberLazyGridState()

                var bannerList by remember { mutableStateOf(ANILIST_TMDB_BANNERS) }
                var bannerPage by remember { mutableIntStateOf(1) }
                var isLoadingMoreBanners by remember { mutableStateOf(false) }
                val bannerGridState = rememberLazyGridState()

                // Endless / Unlimited Avatar Pagination
                LaunchedEffect(avatarGridState) {
                    snapshotFlow { avatarGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
                        .collect { lastIdx ->
                            if (lastIdx != null && lastIdx >= avatarList.size - 8 && !isLoadingMoreAvatars) {
                                isLoadingMoreAvatars = true
                                val nextPage = avatarPage + 1
                                val more = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    AniListCatalog.fetchMoreAvatars(nextPage)
                                }
                                if (more.isNotEmpty()) {
                                    avatarList = (avatarList + more).distinct()
                                    avatarPage = nextPage
                                }
                                isLoadingMoreAvatars = false
                            }
                        }
                }

                // Endless / Unlimited Banner Pagination
                LaunchedEffect(bannerGridState) {
                    snapshotFlow { bannerGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
                        .collect { lastIdx ->
                            if (lastIdx != null && lastIdx >= bannerList.size - 6 && !isLoadingMoreBanners) {
                                isLoadingMoreBanners = true
                                val nextPage = bannerPage + 1
                                val more = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    AniListCatalog.fetchMoreBanners(nextPage)
                                }
                                if (more.isNotEmpty()) {
                                    bannerList = (bannerList + more).distinct()
                                    bannerPage = nextPage
                                }
                                isLoadingMoreBanners = false
                            }
                        }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(cardElevated)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = textPrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Text(
                                text = "Customize Profile",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                        }
                        Button(
                            onClick = {
                                val updated = userProfile.copy(
                                    displayName = editName.trim(),
                                    bio = editBio.trim(),
                                    username = editUsername.trim().lowercase().removePrefix("@"),
                                    avatarUrl = editAvatarUrl.trim(),
                                    bannerUrl = editBannerUrl.trim(),
                                    avatarDecorationId = if (editFrameId == "none") null else editFrameId,
                                    avatarFrameId = if (editFrameId == "none") null else editFrameId,
                                    nameColor = if (editColorId == "default") null else editColorId,
                                    equippedFontStyle = editFontId,
                                    textEffectId = if (editEffectId == "none") null else editEffectId,
                                    equippedTitle = editTitle
                                )
                                vm.saveProfileCustomization(updated)
                                onBack()
                                Toast.makeText(context, "Profile updated & synced", Toast.LENGTH_SHORT).show()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                        ) {
                            Text("Save", color = colors.onAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Live Real-Time Preview Card (Thread Frame preview on Threads tab, Profile preview otherwise)
                    if (editTab == CustomizeTab.THREADS) {
                        com.nyyrox.aniverse.ui.components.decorations.ThreadFrameContainer(
                            decorationId = previewThreadFrameId,
                            baseBackground = Color(0xFF0D0D11),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF1B1B22)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (editAvatarUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = editAvatarUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(34.dp).clip(CircleShape)
                                            )
                                        } else {
                                            Text(
                                                text = editName.take(1).ifBlank { "Z" }.uppercase(),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = editName.ifBlank { editUsername.ifBlank { "Zenkai Hunter" } },
                                            color = Color.White,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (previewThreadFrameId != null) "Thread Frame Preview" else "Default Hub Card",
                                            color = Color(0xFF9CA3AF),
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Text(
                                    text = "This is how your Hub posts will look in the feed with the selected frame.",
                                    color = Color(0xFFD4D4D8),
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardElevated)
                            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Mini Banner Preview (only while editing the banner)
                            if (editTab == CustomizeTab.BANNER) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(76.dp)
                                    .background(Color(0xFF141416))
                            ) {
                                if (editBannerUrl.isNotBlank()) {
                                    SubcomposeAsyncImage(
                                        model = editBannerUrl,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        loading = {
                                            ShimmerBox(
                                                modifier = Modifier.fillMaxSize(),
                                                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                                            )
                                        }
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color(0xAA000000))
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "LIVE PREVIEW",
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            }

                            // Mini Identity Info
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(54.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SubcomposeAsyncImage(
                                        model = editAvatarUrl.ifBlank { ANILIST_TMDB_AVATARS[0] },
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop,
                                        loading = {
                                            ShimmerBox(
                                                modifier = Modifier.size(42.dp),
                                                shape = CircleShape
                                            )
                                        }
                                    )
                                    val resolvedFrame = getResolvedFrameUrl(editFrameId)
                                    if (resolvedFrame != null) {
                                        ApngDecorationImage(
                                            url = resolvedFrame,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .wrapContentSize(align = Alignment.Center, unbounded = true)
                                                .requiredSize(56.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    TextEffectRenderer(
                                        effectId = editEffectId,
                                        text = editName.ifBlank { "Your Name" },
                                        fontId = editFontId,
                                        colorId = editColorId,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "@${editUsername.ifBlank { "username" }}",
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = textMuted
                                        )
                                        Text(
                                            text = "•",
                                            fontSize = 9.sp,
                                            color = textMuted
                                        )
                                        Text(
                                            text = "${getHunterRank(sheetEffectiveLevel).name} · $editTitle",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = getHunterRank(sheetEffectiveLevel).color
                                        )
                                    }
                                    if (editBio.isNotBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = editBio,
                                            fontSize = 12.sp,
                                            color = textSecondary,
                                            lineHeight = 16.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Customizer Tab Row (profile look only; app theme lives in Settings)
                                        ScrollableTabRow(
                        selectedTabIndex = editTab.ordinal,
                        containerColor = Color.Transparent,
                        contentColor = textPrimary,
                        edgePadding = 0.dp,
                        divider = {},
                        indicator = { tabPositions ->
                            if (editTab.ordinal < tabPositions.size) {
                                TabRowDefaults.SecondaryIndicator(
                                    Modifier.tabIndicatorOffset(tabPositions[editTab.ordinal]),
                                    color = colors.accent
                                )
                            }
                        }
                    ) {
                        CustomizeTab.values().forEach { tab ->
                            Tab(
                                selected = editTab == tab,
                                onClick = { editTab = tab },
                                text = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (editTab == tab) FontWeight.Bold else FontWeight.Normal,
                                        color = if (editTab == tab) colors.accent else textMuted
                                    )
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Tab content fills full remaining height; preview + tabs stay pinned above it.
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (editTab) {
                        // 0: Identity
                        CustomizeTab.IDENTITY -> {
                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = textPrimary,
                                unfocusedTextColor = textPrimary,
                                focusedContainerColor = if (isDark) Color(0xFF141419) else Color(0xFFF3F4F6),
                                unfocusedContainerColor = if (isDark) Color(0xFF101014) else Color(0xFFF9FAFB),
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = borderColor,
                                focusedLabelColor = textPrimary,
                                unfocusedLabelColor = textMuted,
                                cursorColor = textPrimary,
                                focusedPlaceholderColor = textMuted,
                                unfocusedPlaceholderColor = textMuted
                            )
                            val inputStyle = androidx.compose.ui.text.TextStyle(
                                color = textPrimary,
                                fontSize = 14.sp
                            )

                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = editName,
                                    onValueChange = { if (it.length <= 24) editName = it },
                                    label = { Text("Display Name") },
                                    textStyle = inputStyle,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(14.dp),
                                    singleLine = true
                                )

                                OutlinedTextField(
                                    value = editUsername,
                                    onValueChange = { editUsername = it.lowercase().replace(" ", "_") },
                                    label = { Text("Username (@handle)") },
                                    textStyle = inputStyle,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(14.dp),
                                    singleLine = true
                                )

                                // Dedicated Bio Editor
                                OutlinedTextField(
                                    value = editBio,
                                    onValueChange = { if (it.length <= 180) editBio = it },
                                    label = { Text("Bio / Anime Quote") },
                                    placeholder = { Text("Tell other otakus what you're watching...", color = Color(0xFF64748B)) },
                                    textStyle = inputStyle.copy(lineHeight = 20.sp),
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(14.dp),
                                    minLines = 3,
                                    maxLines = 4
                                )

                                // Character Counter
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        text = "${editBio.length} / 180",
                                        fontSize = 11.sp,
                                        color = if (editBio.length > 170) Color(0xFFEF4444) else Color(0xFF94A3B8)
                                    )
                                }

                                // Quick Anime Quotes Preset Chips
                                Text(
                                    text = "Quick anime quote ideas (tap to use):",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF888892)
                                )

                                val quotePresets = listOf(
                                    "Watching the best seasonal anime",
                                    "Shonen fan forever",
                                    "Binge watching is my cardio",
                                    "Living in my own anime universe",
                                    "Top tier anime lists & chill",
                                    "Domain Expansion."
                                )

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(quotePresets) { quote ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0))
                                                .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(8.dp))
                                                .clickable { editBio = quote }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = quote,
                                                fontSize = 11.sp,
                                                color = textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 1: Avatar
                        CustomizeTab.AVATAR -> {
                            val canAvatar = canUploadCustomAvatar(sheetEffectiveLevel)

                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Action row: Upload Custom + Remove
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (canAvatar) colors.accent else Color(0x28FFFFFF))
                                            .clickable {
                                                if (canAvatar) {
                                                    avatarPickerLauncher.launch("image/*")
                                                } else {
                                                    Toast.makeText(context, "Custom Avatar upload unlocks at Level 5 (D-Rank Hunter)!", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            if (canAvatar) Icons.Default.Image else Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = if (canAvatar) colors.onAccent else Color(0xFFF59E0B),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = when {
                                                isUploadingAvatar -> "Uploading..."
                                                canAvatar -> "Upload custom photo"
                                                else -> "Upload photo (Lv 5)"
                                            },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (canAvatar) colors.onAccent else Color.White
                                        )
                                    }

                                    if (editAvatarUrl.isNotBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0x20EF4444))
                                                .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f), CircleShape)
                                            .clickable {
                                                editAvatarUrl = ""
                                                Toast.makeText(context, "Avatar removed", Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = Color(0xFFEF4444),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Remove",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFEF4444)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Or choose from popular anime presets:",
                                    fontSize = 11.sp,
                                    color = textMuted
                                )

                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 58.dp),
                                    state = avatarGridState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(300.dp)
                                        .nestedScroll(blockSheetScroll),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(avatarList) { url ->
                                        val isSelected = editAvatarUrl == url
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(cardElevated)
                                                .border(
                                                    if (isSelected) 2.5.dp else 1.dp,
                                                    if (isSelected) colors.accent else borderColor,
                                                    CircleShape
                                                )
                                                .zenkaiFocus(CircleShape)
                                                .mochyPress { editAvatarUrl = url },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            SubcomposeAsyncImage(
                                                model = url,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop,
                                                loading = {
                                                    ShimmerBox(
                                                        modifier = Modifier.fillMaxSize(),
                                                        shape = CircleShape
                                                    )
                                                }
                                            )
                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.accent),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = colors.onAccent,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (isLoadingMoreAvatars) {
                                        items(5) {
                                            ShimmerBox(
                                                modifier = Modifier.size(56.dp),
                                                shape = CircleShape
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 2: Avatar Frame (with Level Gating)
                        CustomizeTab.FRAME -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 72.dp),
                                    modifier = Modifier
                                        .fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 28.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // "None" option
                                    item {
                                        val isNone = editFrameId == "none" || editFrameId.isBlank()
                                        Column(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isNone) Color(0xFF24242A) else Color.Transparent)
                                                .border(1.dp, if (isNone) colors.accent else Color(0x26FFFFFF), RoundedCornerShape(14.dp))
                                                .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                                .mochyPress { editFrameId = "none" }
                                                .padding(6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier.size(46.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("None", fontSize = 11.sp, color = textMuted)
                                            }
                                            Text("None", fontSize = 10.sp, color = textMuted)
                                        }
                                    }

                                    items(PRESET_FRAMES) { frame ->
                                        val isSelected = editFrameId == frame.id
                                        val isUnlocked = isFrameUnlocked(frame.id, sheetEffectiveLevel)
                                        val reqLvl = getRequiredLevelForFrame(frame.id)

                                        Column(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isSelected) Color(0xFF24242A) else Color.Transparent)
                                                .border(
                                                    1.dp,
                                                    if (isSelected) colors.accent else if (!isUnlocked) Color(0x18FFFFFF) else Color(0x26FFFFFF),
                                                    RoundedCornerShape(14.dp)
                                                )
                                                .clickable {
                                                    if (!isUnlocked) {
                                                        Toast.makeText(context, "Requires Hunter Level $reqLvl to unlock!", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        editFrameId = frame.id
                                                    }
                                                }
                                                .padding(6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(
                                                modifier = Modifier.size(46.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                SubcomposeAsyncImage(
                                                    model = editAvatarUrl.ifBlank { ANILIST_TMDB_AVATARS[0] },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(36.dp).clip(CircleShape),
                                                    contentScale = ContentScale.Crop
                                                )
                                                ApngDecorationImage(
                                                    url = frame.url,
                                                    contentDescription = frame.name,
                                                    modifier = Modifier
                                                        .wrapContentSize(align = Alignment.Center, unbounded = true)
                                                        .requiredSize(48.dp)
                                                )
                                                if (!isUnlocked) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(Color.Black.copy(alpha = 0.65f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Icon(
                                                                Icons.Default.Lock,
                                                                contentDescription = null,
                                                                tint = Color(0xFFF59E0B),
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                            Text(
                                                                text = "Lv $reqLvl",
                                                                fontSize = 8.5.sp,
                                                                fontFamily = FontFamily.Monospace,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color(0xFFF59E0B)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = frame.name,
                                                fontSize = 9.sp,
                                                color = if (isSelected) Color.White else textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3: Banner
                        CustomizeTab.BANNER -> {
                            val canBanner = canUploadCustomBanner(sheetEffectiveLevel)

                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Action row: Upload Custom + Remove
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (canBanner) colors.accent else Color(0x28FFFFFF))
                                            .clickable {
                                                if (canBanner) {
                                                    bannerPickerLauncher.launch("image/*")
                                                } else {
                                                    Toast.makeText(context, "Custom Banner upload unlocks at Level 10 (C-Rank Hunter)!", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            if (canBanner) Icons.Default.Image else Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = if (canBanner) colors.onAccent else Color(0xFFF59E0B),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = when {
                                                isUploadingBanner -> "Uploading..."
                                                canBanner -> "Upload banner"
                                                else -> "Upload banner (Lv 10)"
                                            },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (canBanner) colors.onAccent else Color.White
                                        )
                                    }

                                    if (editBannerUrl.isNotBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0x20EF4444))
                                                .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f), CircleShape)
                                                .clickable {
                                                    editBannerUrl = ""
                                                    Toast.makeText(context, "Banner removed", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = Color(0xFFEF4444),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Remove",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFEF4444)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Or choose from high-res anime banners:",
                                    fontSize = 11.sp,
                                    color = textMuted
                                )

                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 148.dp),
                                    state = bannerGridState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(300.dp)
                                        .nestedScroll(blockSheetScroll),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(bannerList) { url ->
                                        val isSelected = editBannerUrl == url
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(68.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(cardElevated)
                                                .border(
                                                    if (isSelected) 2.dp else 1.dp,
                                                    if (isSelected) colors.accent else borderColor,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .zenkaiFocus(shape = RoundedCornerShape(8.dp))
                                                .mochyPress { editBannerUrl = url }
                                        ) {
                                            SubcomposeAsyncImage(
                                                model = url,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop,
                                                loading = {
                                                    ShimmerBox(
                                                        modifier = Modifier.fillMaxSize(),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                }
                                            )
                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(4.dp)
                                                        .size(18.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.accent),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = colors.onAccent,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (isLoadingMoreBanners) {
                                        items(2) {
                                            ShimmerBox(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(68.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        CustomizeTab.NAME -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 148.dp),
                            modifier = Modifier.fillMaxSize().nestedScroll(blockSheetScroll),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(NAME_COLORS) { col ->
                                val unlocked = isNameColorUnlocked(col.id, sheetEffectiveLevel)
                                val isEquipped = editColorId == col.id

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isEquipped) colors.accent.copy(alpha = 0.15f) else Color(0x12FFFFFF))
                                        .border(
                                            1.dp,
                                            if (isEquipped) colors.accent else Color(0x24FFFFFF),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                        .mochyPress {
                                            if (!unlocked) {
                                                Toast.makeText(context, "Requires Hunter Level ${col.minLevel}!", Toast.LENGTH_SHORT).show()
                                            } else {
                                                editColorId = col.id
                                            }
                                        }
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (col.isGradient && col.gradientColors.isNotEmpty()) {
                                                            Brush.horizontalGradient(col.gradientColors)
                                                        } else {
                                                            Brush.horizontalGradient(listOf(col.color, col.color))
                                                        }
                                                    )
                                            )
                                            Text(
                                                text = col.name,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (col.minLevel > 1) "Lv ${col.minLevel}" else "Free",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = if (unlocked) Color(0xFF38BDF8) else Color(0xFFF59E0B)
                                            )
                                            if (isEquipped) {
                                                Text("ACTIVE", fontSize = 9.sp, fontWeight = FontWeight.Black, color = colors.accent)
                                            } else if (!unlocked) {
                                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }

                        CustomizeTab.FONT -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().nestedScroll(blockSheetScroll),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(FONT_STYLES) { f ->
                                val unlocked = isFontUnlocked(f.id, sheetEffectiveLevel)
                                val isEquipped = editFontId == f.id

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isEquipped) colors.accent.copy(alpha = 0.15f) else Color(0x10FFFFFF))
                                        .border(1.dp, if (isEquipped) colors.accent else Color(0x20FFFFFF), RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (!unlocked) {
                                                Toast.makeText(context, "Requires Hunter Level ${f.minLevel}!", Toast.LENGTH_SHORT).show()
                                            } else {
                                                editFontId = f.id
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = f.name,
                                            fontSize = 15.sp,
                                            fontFamily = f.fontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isEquipped) colors.accent else textPrimary
                                        )
                                        Text(
                                            text = f.description,
                                            fontSize = 10.5.sp,
                                            color = textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    if (isEquipped) {
                                        Text("ACTIVE", fontSize = 10.sp, fontWeight = FontWeight.Black, color = colors.accent)
                                    } else if (!unlocked) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                            Text("Lv ${f.minLevel}", fontSize = 10.sp, color = Color(0xFFF59E0B))
                                        }
                                    } else {
                                        Text("Free", fontSize = 10.sp, color = textMuted)
                                    }
                                }
                            }
                        }
                        }

                        CustomizeTab.EFFECT -> {
                        val effectScope = rememberCoroutineScope()
                        var ownedCoinEffects by remember {
                            mutableStateOf(com.nyyrox.aniverse.data.economy.WalletRepository.getCachedOwnedEffects(context))
                        }
                        var buyingEffectId by remember { mutableStateOf<String?>(null) }
                        var pendingBuyEffect by remember { mutableStateOf<TextEffectDef?>(null) }
                        LaunchedEffect(Unit) {
                            val tok = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
                            val uid = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId()
                            if (!tok.isNullOrBlank() && !uid.isNullOrBlank()) {
                                ownedCoinEffects = com.nyyrox.aniverse.data.economy.WalletRepository.fetchOwnedEffects(context, tok, uid)
                            }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 148.dp),
                            modifier = Modifier.fillMaxSize().nestedScroll(blockSheetScroll),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(TEXT_EFFECTS) { eff ->
                                val unlocked = isEffectUnlocked(eff.id, sheetEffectiveLevel, ownedCoinEffects)
                                val isEquipped = editEffectId == eff.id
                                val isCoinShop = eff.coinPrice > 0
                                val isBuying = buyingEffectId == eff.id

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (isEquipped) Color(0x1EFFFFFF) else Color(0xFF101014))
                                        .border(1.dp, if (isEquipped) Color(0xCCFFFFFF) else Color(0x1FFFFFFF), RoundedCornerShape(16.dp))
                                        .zenkaiFocus(shape = RoundedCornerShape(16.dp))
                                        .mochyPress {
                                            if (isBuying) return@mochyPress
                                            if (!unlocked) {
                                                if (isCoinShop) {
                                                    pendingBuyEffect = eff
                                                } else {
                                                    Toast.makeText(context, "Requires Hunter Level ${eff.minLevel}!", Toast.LENGTH_SHORT).show()
                                                }
                                            } else {
                                                editEffectId = eff.id
                                            }
                                        }
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = eff.name,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isEquipped) {
                                                Text("ACTIVE", fontSize = 8.5.sp, fontWeight = FontWeight.Black, color = Color.White)
                                            } else if (!unlocked && isCoinShop) {
                                                Text(
                                                    text = if (isBuying) "..." else "${eff.coinPrice} ZC",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFFBBF24)
                                                )
                                            } else if (!unlocked) {
                                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                            } else if (isCoinShop) {
                                                Text("OWNED", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        // Live Shader Preview of user name
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            TextEffectRenderer(
                                                effectId = eff.id,
                                                text = editName.ifBlank { "Zenkai" },
                                                fontId = editFontId,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        pendingBuyEffect?.let { targetEff ->
                            val currentBalance = com.nyyrox.aniverse.data.economy.WalletRepository.getCachedBalance(context)
                            AlertDialog(
                                onDismissRequest = { if (buyingEffectId == null) pendingBuyEffect = null },
                                containerColor = Color(0xFF101014),
                                titleContentColor = Color.White,
                                textContentColor = Color(0xCCFFFFFF),
                                title = {
                                    Text(
                                        text = "Unlock \"${targetEff.name}\"?",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "This will deduct ${targetEff.coinPrice} Zenkai Coins from your wallet. Current balance: $currentBalance ZC.",
                                            fontSize = 13.sp,
                                            color = Color(0xB3FFFFFF)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF08080A))
                                                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                                                .padding(vertical = 12.dp, horizontal = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            TextEffectRenderer(
                                                text = editName.ifBlank { "Zenkai User" },
                                                effectId = targetEff.id,
                                                fontId = editFontId,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            if (buyingEffectId != null) return@Button
                                            effectScope.launch {
                                                val tok = vm.supabaseRepo.getValidAuthToken() ?: vm.supabaseRepo.getAuthToken()
                                                val uid = (vm.authState as? AuthState.LoggedIn)?.userId ?: vm.supabaseRepo.getCurrentUserId()
                                                if (tok.isNullOrBlank() || uid.isNullOrBlank()) {
                                                    Toast.makeText(context, "Sign in to buy shaders with Zenkai Coins", Toast.LENGTH_SHORT).show()
                                                    pendingBuyEffect = null
                                                    return@launch
                                                }
                                                buyingEffectId = targetEff.id
                                                val res = com.nyyrox.aniverse.data.economy.WalletRepository.buyCoinEffect(
                                                    context = context,
                                                    token = tok,
                                                    userId = uid,
                                                    effectId = targetEff.id,
                                                    coinPrice = targetEff.coinPrice
                                                )
                                                buyingEffectId = null
                                                pendingBuyEffect = null
                                                res.onSuccess { newBal ->
                                                    ownedCoinEffects = ownedCoinEffects + targetEff.id
                                                    editEffectId = targetEff.id
                                                    Toast.makeText(context, "Unlocked ${targetEff.name}! Balance: $newBal ZC", Toast.LENGTH_SHORT).show()
                                                }.onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Not enough Zenkai Coins (${targetEff.coinPrice} ZC)", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        enabled = buyingEffectId == null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = if (buyingEffectId == targetEff.id) "Buying..." else "Buy (${targetEff.coinPrice} ZC)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = { if (buyingEffectId == null) pendingBuyEffect = null },
                                        enabled = buyingEffectId == null
                                    ) {
                                        Text("Cancel", color = Color(0xAAFFFFFF), fontSize = 12.sp)
                                    }
                                }
                            )
                        }
                        }

                        CustomizeTab.BADGE -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 148.dp),
                            modifier = Modifier.fillMaxSize().nestedScroll(blockSheetScroll),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(HUNTER_TITLES) { t ->
                                val unlocked = isTitleUnlocked(t.title, sheetEffectiveLevel)
                                val isEquipped = editTitle == t.title

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isEquipped) colors.accent.copy(alpha = 0.15f) else Color(0x12FFFFFF))
                                        .border(1.dp, if (isEquipped) colors.accent else Color(0x24FFFFFF), RoundedCornerShape(14.dp))
                                        .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                        .mochyPress {
                                            if (!unlocked) {
                                                Toast.makeText(context, "Requires Hunter Level ${t.minLevel}!", Toast.LENGTH_SHORT).show()
                                            } else {
                                                editTitle = t.title
                                            }
                                        }
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${t.title}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isEquipped) {
                                                Text("ACTIVE", fontSize = 8.5.sp, fontWeight = FontWeight.Black, color = colors.accent)
                                            } else if (!unlocked) {
                                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = t.description,
                                            fontSize = 10.sp,
                                            color = textMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        }

                        // Thread Frames & Marketplace
                        CustomizeTab.THREADS -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                com.nyyrox.aniverse.ui.components.CosmeticInventoryPanel(
                                    vm = vm,
                                    initialCategory = com.nyyrox.aniverse.data.cosmetics.CosmeticCategory.THREAD_FRAME,
                                    lockCategory = true,
                                    showThreadPreview = false,
                                    onPreviewThreadFrame = { previewThreadFrameId = it },
                                    onOpenWallet = { onNavigate?.invoke("wallet") }
                                )
                                Spacer(Modifier.height(24.dp))
                            }
                        }
                    }
                    }
                }
    }
}
