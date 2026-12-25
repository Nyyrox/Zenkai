package com.nyyrox.aniverse.ui.screens

import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.graphics.graphicsLayer
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.nyyrox.aniverse.ui.components.ZkTopBlur
import com.nyyrox.aniverse.ui.components.zkBackdropSource
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun getResolvedFrameUrl(id: String?): String? {
    return com.nyyrox.aniverse.ui.components.decorations.resolveAvatarOverlayUrl(id)
}

// Rich AniList and TMDB Anime Banners (High-res, NO labels, clean art)
val ANILIST_TMDB_BANNERS = listOf(
    "https://image.tmdb.org/t/p/w1280/2rmK7mnchw9Xr3XdiTFSxTTLXqv.jpg",
    "https://image.tmdb.org/t/p/w1280/nTvM4mhqNlHIvUkI1gVnW6XP7GG.jpg",
    "https://image.tmdb.org/t/p/w1280/3US5UXJSStOVozc6EwhGSMDguol.jpg",
    "https://image.tmdb.org/t/p/w1280/rqbCbjB19amtOtFQbb3K2lgm2zv.jpg",
    "https://image.tmdb.org/t/p/w1280/3ILMlmC30QUnYkY3XEBOyJ82Dqu.jpg",
    "https://image.tmdb.org/t/p/w1280/5cvnxEHT3e39DvT6ARw4GNCFrB0.jpg",
    "https://image.tmdb.org/t/p/w1280/xMNH87maNLt9n2bMDYeI6db5VFm.jpg",
    "https://image.tmdb.org/t/p/w1280/rBOnrVlck7BIlGeWVlzYiZeg4l2.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/16498-8jpFCOcDmneX.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/101922-33MtJGsUSxga.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/113415-jQBSkxWAAk83.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/1535.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21459-yeVkolGKdGUV.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/11061-8WkkTZ6duKpq.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21087-sHb9zUZFsHe1.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21-wf37VakJmZqs.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/20605-RCJ7M71zLmrh.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/20958-Y7eQdz9VENBD.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/5114-q0V5URebphSG.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/20-HHxhPj5JD13a.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/11757-TlEEV9weG4Ag.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/20954-f30bHMXa5Qoe.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21519-1ayMXgNlmByb.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/99147-HACsFVrynFf5.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21856-wtSHgeHFmzdG.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/110277-iuGn6F5bK1U1.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/127230-o8IRwCGVr9KW.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/101759-MhlCoeqnODso.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/20755-D4ipww9U8YkC.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21507-Qx8bGsLXUgLo.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21355-f9SjOfEJMk5P.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/20665-j4kSsfhfkM24.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/104578-z7SadpYEuAsy.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/1735.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21234-7lfSSPoMmwr2.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/100166-k7RXwN5vZg0r.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/n9253-JIhmKgBKsWUN.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/97940-1URQdQ4U1a0b.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/20464-PpYjO9cPN1gs.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/n101291-fqIUvQ6apEtD.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/140960-Z7xSvkRxHKfj.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/101921-GgvvFhlNhzlF.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/105333-KWKGvBM8Hyga.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/101348-pivKKffCAwAY.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/21827-ROucgYiiiSpR.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/124080-ARyLAHHgikRq.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/4224-iPUOHdMde27j.jpg",
    "https://s4.anilist.co/file/anilistcdn/media/anime/banner/19815-BqbuD0wyBS3P.jpg"
)

// Rich Anime Character Avatars from AniList (High-res, NO source labels, clean art)

object AniListCatalog {
    fun fetchMoreAvatars(page: Int): List<String> {
        return try {
            val query = "query (\$page: Int) { Page(page: \$page, perPage: 40) { characters(sort: FAVOURITES_DESC) { image { large } } } }"
            val payload = org.json.JSONObject().apply {
                put("query", query)
                put("variables", org.json.JSONObject().put("page", page))
            }.toString()

            val url = java.net.URL("https://graphql.anilist.co")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "Zenkai-Android/1.0")
            conn.doOutput = true
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
            }
            if (conn.responseCode == 200) {
                val json = conn.inputStream.bufferedReader().use { it.readText() }
                val data = org.json.JSONObject(json).optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("characters")
                val list = mutableListOf<String>()
                if (data != null) {
                    for (i in 0 until data.length()) {
                        val img = data.optJSONObject(i)?.optJSONObject("image")?.optString("large")
                        if (!img.isNullOrBlank() && !img.contains("default")) {
                            list.add(img)
                        }
                    }
                }
                list
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun fetchMoreBanners(page: Int): List<String> {
        return try {
            val query = "query (\$page: Int) { Page(page: \$page, perPage: 40) { media(type: ANIME, sort: POPULARITY_DESC) { bannerImage } } }"
            val payload = org.json.JSONObject().apply {
                put("query", query)
                put("variables", org.json.JSONObject().put("page", page))
            }.toString()

            val url = java.net.URL("https://graphql.anilist.co")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "Zenkai-Android/1.0")
            conn.doOutput = true
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
            }
            if (conn.responseCode == 200) {
                val json = conn.inputStream.bufferedReader().use { it.readText() }
                val data = org.json.JSONObject(json).optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media")
                val list = mutableListOf<String>()
                if (data != null) {
                    for (i in 0 until data.length()) {
                        val banner = data.optJSONObject(i)?.optString("bannerImage")
                        if (!banner.isNullOrBlank()) {
                            list.add(banner)
                        }
                    }
                }
                list
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

val ANILIST_TMDB_AVATARS = listOf(
    "https://s4.anilist.co/file/anilistcdn/character/large/b127691-9zqh1xpIubn7.png", // Gojo Satoru
    "https://s4.anilist.co/file/anilistcdn/character/large/b45627-CR68RyZmddGG.png", // Levi
    "https://s4.anilist.co/file/anilistcdn/character/large/b40-MNypXsxSRb1R.png", // Luffy
    "https://s4.anilist.co/file/anilistcdn/character/large/b27-Z5O02kQUydpT.jpg", // Killua
    "https://s4.anilist.co/file/anilistcdn/character/large/b40882-dsj7IP943WFF.jpg", // Eren
    "https://s4.anilist.co/file/anilistcdn/character/large/b62-S7oAeA9WInjV.png", // Zoro
    "https://s4.anilist.co/file/anilistcdn/character/large/b417-gVLmIJu9phcK.png", // Lelouch
    "https://s4.anilist.co/file/anilistcdn/character/large/b88572-IzTwXEHSobRs.jpg", // Emilia
    "https://s4.anilist.co/file/anilistcdn/character/large/b71-1W4panC53vfs.png", // L
    "https://s4.anilist.co/file/anilistcdn/character/large/b87275-mb13EWZBdbh3.png", // Kaneki
    "https://s4.anilist.co/file/anilistcdn/character/large/b40881-F3gr1PkreDvj.png", // Mikasa
    "https://s4.anilist.co/file/anilistcdn/character/large/b89334-OPj1hCzvrt7X.png", // Rem
    "https://s4.anilist.co/file/anilistcdn/character/large/b422-XTaiTuvRohsV.png", // C.C.
    "https://s4.anilist.co/file/anilistcdn/character/large/b126824-MqsCncTO1qpv.png", // Megumin
    "https://s4.anilist.co/file/anilistcdn/character/large/b176754-PCnpqIOkjhFk.png", // Frieren
    "https://s4.anilist.co/file/anilistcdn/character/large/b34470-Jw2LXZBL5R8i.png", // Kurisu
    "https://s4.anilist.co/file/anilistcdn/character/large/b10138-zOPrka0ddZOR.png", // Holo
    "https://s4.anilist.co/file/anilistcdn/character/large/b137080-UHcynYNjb5ZU.png", // Power
    "https://s4.anilist.co/file/anilistcdn/character/large/b14-9Kb1E5oel1ke.png", // Kakashi
    "https://s4.anilist.co/file/anilistcdn/character/large/b85-mkVBh2yjxjmx.png", // Edward Elric
    "https://s4.anilist.co/file/anilistcdn/character/large/b35252-DY9TW6pusqeh.png", // Rintarou Okabe
    "https://s4.anilist.co/file/anilistcdn/character/large/b127212-FVm2tD0erQ5B.png", // Mai Sakurajima
    "https://s4.anilist.co/file/anilistcdn/character/large/b127222-Jh5hhP7vZ7s1.png", // Sukuna
    "https://s4.anilist.co/file/anilistcdn/character/large/b130102-FO1VHNnEnLlB.png", // Denji
    "https://s4.anilist.co/file/anilistcdn/character/large/b28-ivA7UGnfE40a.png", // Hisoka
    "https://s4.anilist.co/file/anilistcdn/character/large/b80-26EhwSsSqQ50.png", // Light Yagami
    "https://s4.anilist.co/file/anilistcdn/character/large/b89616-dXmdOc7L6SDi.png", // Violet Evergarden
    "https://s4.anilist.co/file/anilistcdn/character/large/b137079-6yLEUYR3bmpr.png", // Makima
    "https://s4.anilist.co/file/anilistcdn/character/large/b90169-4wr1Zehnsac8.png", // Aqua
    "https://s4.anilist.co/file/anilistcdn/character/large/b120649-NPaWaIpWy60E.png", // Marin Kitagawa
    "https://s4.anilist.co/file/anilistcdn/character/large/b11-TA5Nuk7EDUZG.jpg", // Spike Spiegel
    "https://s4.anilist.co/file/anilistcdn/character/large/b17-phjcWCkRuIhu.png", // Naruto
    "https://s4.anilist.co/file/anilistcdn/character/large/b126071-BTNEc1nRIv68.png", // Tanjiro
    "https://s4.anilist.co/file/anilistcdn/character/large/b500-NQrLbnBr1sDv.png", // Guts
    "https://s4.anilist.co/file/anilistcdn/character/large/b126635-L0y3I92JSUkN.png", // Shinobu Kocho
    "https://s4.anilist.co/file/anilistcdn/character/large/b133676-kV2czE3C8Qls.png", // Anya Forger
    "https://s4.anilist.co/file/anilistcdn/character/large/b6356-RImEfUfHpC58.png", // Asuka Langley
    "https://s4.anilist.co/file/anilistcdn/character/large/b89220-KNBwaVFAR8FD.png", // Kazuma Satou
    "https://s4.anilist.co/file/anilistcdn/character/large/b13020-ZdiYlNmpRUNS.png", // Roy Mustang
    "https://s4.anilist.co/file/anilistcdn/character/large/b89361-tq8PQQ4MmF0M.png"  // Megumi Fushiguro
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    vm: MainViewModel,
    onAnimeClick: ((Int) -> Unit)? = null,
    onPlayEpisode: ((Int, Int) -> Unit)? = null,
    onMangaClick: ((String) -> Unit)? = null,
    onOpenSavedManga: (() -> Unit)? = null,
    onOpenNovelHistory: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onSeeAllWatchlist: (() -> Unit)? = null,
    onLogin: (() -> Unit)? = null,
    onAvatarPicker: (() -> Unit)? = null,
    onBannerPicker: (() -> Unit)? = null,
    onOpenDecorations: (() -> Unit)? = null,
    onOpenNotifications: (() -> Unit)? = null,
    onOpenRankings: (() -> Unit)? = null,
    onOpenUserProfile: ((String) -> Unit)? = null,
    onNavigate: ((String) -> Unit)? = null,
    onBrowseExtension: ((com.nyyrox.aniverse.data.config.InstalledExtensionPlugin) -> Unit)? = null,
    onOpenCustomize: ((Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val colors = LocalAppColors.current

    val userProfile = vm.userProfile
    val authState = vm.authState
    val isLoggedIn = authState is AuthState.LoggedIn

    var showEditSheet by remember { mutableStateOf(false) }
    var initialEditTab by remember { mutableIntStateOf(0) }
    val openCustomize: (Int) -> Unit = { tab ->
        if (onOpenCustomize != null) onOpenCustomize(tab) else { initialEditTab = tab; showEditSheet = true }
    }
    var checkedUpdateRelease by remember { mutableStateOf<com.nyyrox.aniverse.ui.screens.ZenkaiRelease?>(null) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showDiscordSheet by remember { mutableStateOf(false) }
    var showAniListSheet by remember { mutableStateOf(false) }
    var showServersSheet by remember { mutableStateOf(false) }
    var showPluginsSheet by remember { mutableStateOf(false) }
    var showWifiProxySheet by remember { mutableStateOf(false) }
    var showChangelogsOverlay by remember { mutableStateOf(false) }
    var birthYearPromptOpen by remember { mutableStateOf(false) }
    var birthYearInput by remember { mutableStateOf("") }
    var isAdult by remember { mutableStateOf(com.nyyrox.aniverse.util.UserPreferences.isAdultCached(context)) }
    var nsfwEnabled by remember { mutableStateOf(com.nyyrox.aniverse.util.UserPreferences.canViewNsfwCached(context)) }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn && com.nyyrox.aniverse.util.UserPreferences.getBirthYearCached(context) == null) {
            val metaYear = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.nyyrox.aniverse.data.supabase.SupabaseRepository().getBirthYearFromMetadata()
            }
            if (metaYear != null) {
                com.nyyrox.aniverse.util.UserPreferences.saveBirthYearSync(context, metaYear)
                isAdult = com.nyyrox.aniverse.util.UserPreferences.isAdultCached(context)
                nsfwEnabled = com.nyyrox.aniverse.util.UserPreferences.canViewNsfwCached(context)
            } else {
                birthYearPromptOpen = true
            }
        }
    }

    if (birthYearPromptOpen) {
        val nowYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        AlertDialog(
            onDismissRequest = {},
            containerColor = Color(0xFF141418),
            title = { Text("Confirm your birth year", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Zenkai uses your birth year to keep 18+ content and NSFW extensions locked for younger users.",
                        color = Color(0xFF9CA3AF),
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = birthYearInput,
                        onValueChange = { s -> birthYearInput = s.filter { it.isDigit() }.take(4) },
                        label = { Text("Birth Year (e.g. 2004)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val y = birthYearInput.toIntOrNull()
                        if (y == null || y < 1920 || y > nowYear - 5) {
                            Toast.makeText(context, "Enter a valid birth year", Toast.LENGTH_SHORT).show()
                        } else {
                            com.nyyrox.aniverse.util.UserPreferences.saveBirthYearSync(context, y)
                            isAdult = com.nyyrox.aniverse.util.UserPreferences.isAdultCached(context)
                            nsfwEnabled = com.nyyrox.aniverse.util.UserPreferences.canViewNsfwCached(context)
                            birthYearPromptOpen = false
                            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                com.nyyrox.aniverse.data.supabase.SupabaseRepository().updateBirthYear(y)
                            }
                            Toast.makeText(context, "Age preference saved", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Continue", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
    val serverExtensionItems by com.nyyrox.aniverse.data.config.ServerExtensionManager.items.collectAsState()
    val showServerUpdatesOption by com.nyyrox.aniverse.data.config.ServerExtensionManager.showUpdatesOption.collectAsState()
    val hasServerUpdates = showServerUpdatesOption && serverExtensionItems.any { it.hasUpdate }
    val pluginStates by com.nyyrox.aniverse.data.config.ZenkaiPluginManager.plugins.collectAsState()
    val enabledPluginsCount = pluginStates.count { it.enabled }

    LaunchedEffect(Unit) {
        vm.refreshCloudProfile()
        com.nyyrox.aniverse.data.config.ServerExtensionManager.init(context)
        com.nyyrox.aniverse.data.config.ZenkaiPluginManager.init(context)
        if (com.nyyrox.aniverse.data.config.ServerExtensionManager.showUpdatesOption.value) {
            com.nyyrox.aniverse.data.config.ServerExtensionManager.checkForUpdates(context) {
                vm.refreshRemoteConfigNow()
            }
        }
    }

    val formatLastSync: (Long?) -> String = { timestamp ->
        if (timestamp == null || timestamp == 0L) {
            "Never synced"
        } else {
            val diff = System.currentTimeMillis() - timestamp
            when {
                diff < 60_000 -> "Just now"
                diff < 3600_000 -> "${diff / 60_000}m ago"
                diff < 24 * 3600_000 -> {
                    val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
                    "Today at ${sdf.format(Date(timestamp))}"
                }
                else -> {
                    val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                    sdf.format(Date(timestamp))
                }
            }
        }
    }

    val isDark = LocalIsDark.current
    val pageBg = colors.bg
    val cardBg = colors.surface
    val cardElevated = colors.surfaceElevated
    val textPrimary = colors.textPrimary
    val textSecondary = colors.textSecondary
    val textMuted = colors.textMuted
    val borderColor = colors.glass.border

    val bannerUrl = userProfile.bannerUrl.takeIf { it.isNotBlank() }
    val avatarUrl = userProfile.avatarUrl.takeIf { it.isNotBlank() } ?: ANILIST_TMDB_AVATARS[0]
    val frameUrl = getResolvedFrameUrl(userProfile.avatarDecorationId ?: userProfile.avatarFrameId)

    val effectiveXp = maxOf(userProfile.totalXp, userProfile.exp)
    val progress = remember(effectiveXp) { getLevelProgress(effectiveXp) }
    val effectiveLevel = progress.level
    val rank = remember(effectiveLevel) { getHunterRank(effectiveLevel) }

    val profile = LocalZenkaiDeviceProfile.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        val bottomSpace = if (profile.usesRail) 28.dp else 110.dp
        ZenkaiSettingsScreen(
            vm = vm,
            isAdult = isAdult,
            nsfwEnabled = nsfwEnabled,
            onNsfwChange = { enable ->
                if (isAdult) {
                    com.nyyrox.aniverse.util.UserPreferences.saveNsfwEnabledSync(context, enable)
                    nsfwEnabled = com.nyyrox.aniverse.util.UserPreferences.canViewNsfwCached(context)
                }
            },
            hasServerUpdates = hasServerUpdates,
            enabledPlugins = enabledPluginsCount,
            avatarUrl = avatarUrl,
            formatLastSync = formatLastSync,
            bottomPadding = bottomSpace,
            onBack = onBack,
            actions = ZenkaiSettingsActions(
                login = { onLogin?.invoke() },
                navigate = { route ->
                    if (route == "library" && onSeeAllWatchlist != null) onSeeAllWatchlist()
                    else onNavigate?.invoke(route)
                },
                customize = openCustomize,
                downloads = { showDownloadSheet = true },
                discord = { showDiscordSheet = true },
                aniList = { showAniListSheet = true },
                servers = { showServersSheet = true },
                plugins = { showPluginsSheet = true },
                wifiProxy = { showWifiProxySheet = true },
                setup = { vm.openOnboardingSetup() },
                changelogs = { showChangelogsOverlay = true },
                updateFound = { checkedUpdateRelease = it }
            )
        )
        if (showEditSheet) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showEditSheet = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
            ) {
                ProfileCustomizeScreen(vm = vm, initialTab = initialEditTab, onBack = { showEditSheet = false })
            }
        }

        // Offline Downloads Sheet
        if (showDownloadSheet) {
            DownloadSettingsSheet(onDismiss = { showDownloadSheet = false })
        }

        // Discord Rich Presence & Integration Sheet
        if (showDiscordSheet) {
            com.nyyrox.aniverse.ui.components.DiscordIntegrationSheet(
                onDismiss = { showDiscordSheet = false }
            )
        }

        // AniList Sync Sheet
        if (showAniListSheet) {
            com.nyyrox.aniverse.ui.components.AniListSyncModalSheet(
                vm = vm,
                account = vm.aniListAccount,
                onDismiss = { showAniListSheet = false }
            )
        }

        // Source Extensions / Servers Sheet
        if (showServersSheet) {
            com.nyyrox.aniverse.ui.components.ServersSheet(
                onRefreshRemoteConfig = { vm.refreshRemoteConfigNow() },
                onDismiss = { showServersSheet = false }
            )
        }

        // In-App Hot-Swappable Plugin & CloudStream Repo Manager Sheet
        if (showPluginsSheet) {
            com.nyyrox.aniverse.ui.components.PluginsSheet(
                onDismiss = { showPluginsSheet = false },
                onBrowseExtension = onBrowseExtension?.let { cb ->
                    { ext ->
                        showPluginsSheet = false
                        cb(ext)
                    }
                }
            )
        }

        // In-App Wi-Fi Proxy & Chromecast Sheet
        if (showWifiProxySheet) {
            com.nyyrox.aniverse.ui.components.CastAndProxySheet(
                onDismiss = { showWifiProxySheet = false }
            )
        }

        if (showChangelogsOverlay) {
            com.nyyrox.aniverse.ui.screens.ZenkaiChangelogsOverlay(
                onDismiss = { showChangelogsOverlay = false }
            )
        }

        checkedUpdateRelease?.let { rel ->
            com.nyyrox.aniverse.ui.screens.ZenkaiUpdateDialog(
                release = rel,
                onDismiss = { checkedUpdateRelease = null }
            )
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    hint: String? = null,
    content: @Composable () -> Unit
) {
    val colors = LocalAppColors.current
    val textPrimary = colors.textPrimary
    val textMuted = colors.textMuted

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = textPrimary
            )
            if (!hint.isNullOrBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = hint,
                    fontSize = 12.sp,
                    color = textMuted,
                    lineHeight = 16.sp
                )
            }
        }
        content()
    }
}
