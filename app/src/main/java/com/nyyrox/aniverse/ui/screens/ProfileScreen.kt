package com.nyyrox.aniverse.ui.screens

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

private data class ProfileFeatureEntry(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val route: String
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
    onBrowseExtension: ((com.nyyrox.aniverse.data.config.InstalledExtensionPlugin) -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val colors = LocalAppColors.current

    val userProfile = vm.userProfile
    val authState = vm.authState
    val isLoggedIn = authState is AuthState.LoggedIn

    val prefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    val storage = remember { com.nyyrox.aniverse.data.StorageManager(context) }
    var currentAudio by remember { mutableStateOf(prefs.getString("pref_audio", "sub") ?: "sub") }
    var currentQuality by remember { mutableStateOf(prefs.getString("pref_quality", "") ?: "") }
    var autoPlayNext by remember { mutableStateOf(prefs.getBoolean("auto_play_next", true)) }
    var nextEpisodePreview by remember { mutableStateOf(storage.isNextEpisodePreviewEnabled()) }
    var autoSkipIntro by remember { mutableStateOf(prefs.getBoolean("auto_skip_intro_outro", true)) }
    var skipFiller by remember { mutableStateOf(prefs.getBoolean("pref_skip_filler", false)) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditSheet by remember { mutableStateOf(false) }
    var initialEditTab by remember { mutableIntStateOf(0) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showDiscordSheet by remember { mutableStateOf(false) }
    var showAniListSheet by remember { mutableStateOf(false) }
    var showServersSheet by remember { mutableStateOf(false) }
    var showPluginsSheet by remember { mutableStateOf(false) }
    var showWifiProxySheet by remember { mutableStateOf(false) }
    var showChangelogsOverlay by remember { mutableStateOf(false) }
    var betaUpdatesEnabled by remember {
        mutableStateOf(com.nyyrox.aniverse.data.StorageManager(context).isBetaUpdatesEnabled())
    }
    var isCheckingAppUpdate by remember { mutableStateOf(false) }
    val updateScope = androidx.compose.runtime.rememberCoroutineScope()
    var checkedUpdateRelease by remember { mutableStateOf<com.nyyrox.aniverse.ui.screens.ZenkaiRelease?>(null) }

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
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = if (profile.usesRail) 28.dp else 110.dp)
        ) {
            // Full-Bleed Profile Hero Header Banner with Cinematic Blend (matching Web ProfileHero)
            item(key = "profile_hero_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .background(Color(0xFF141416))
                ) {
                    if (bannerUrl != null) {
                        SubcomposeAsyncImage(
                            model = bannerUrl,
                            contentDescription = "Profile Banner",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            loading = {
                                ShimmerBox(
                                    modifier = Modifier.fillMaxSize(),
                                    shape = androidx.compose.ui.graphics.RectangleShape
                                )
                            }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0x33E50914), Color(0xFF141416), pageBg)
                                    )
                                )
                        )
                    }

                    // Top status bar scrim
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xCC000000), Color.Transparent)
                                )
                            )
                    )

                    // Cinematic Bottom Gradient (Melts into page background as in Web)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        pageBg.copy(alpha = 0.50f),
                                        pageBg.copy(alpha = 0.85f),
                                        pageBg
                                    )
                                )
                            )
                    )

                    // Top Bar: Back button on left, Log In on right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0x80000000) else Color(0xCCFFFFFF))
                                    .border(1.dp, borderColor, CircleShape)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Spacer(Modifier.size(38.dp))
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { onNavigate?.invoke("messages") },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0x80000000) else Color(0xCCFFFFFF))
                                    .border(1.dp, borderColor, CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Email,
                                    contentDescription = "Messages",
                                    tint = textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (!isLoggedIn) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (isDark) Color(0xB310141D) else Color(0xCCFFFFFF))
                                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                                        .clickable { onLogin?.invoke() }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudUpload,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Log In",
                                        color = Color(0xFF38BDF8),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Continuous Profile Identity Section (Direct page content, matching Webapp ProfileHero)
            item(key = "profile_identity_section") {
                val completedCount = remember(vm.watchlist) { vm.watchlist.count { it.status.equals("completed", true) } }
                val watchingCount = remember(vm.watchlist) { vm.watchlist.count { it.status.equals("watching", true) } }
                val planningCount = remember(vm.watchlist) { vm.watchlist.count { it.status.equals("planning", true) } }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    // Avatar Row overlapping bottom edge of banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = (-36).dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Avatar with animated APNG frame & Overlapping Level badge
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clickable {
                                    initialEditTab = 1
                                    showEditSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            SubcomposeAsyncImage(
                                model = avatarUrl,
                                contentDescription = "Avatar",
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .border(3.dp, pageBg, CircleShape),
                                contentScale = ContentScale.Crop,
                                loading = {
                                    ShimmerBox(
                                        modifier = Modifier.size(92.dp),
                                        shape = CircleShape
                                    )
                                }
                            )
                            if (frameUrl != null) {
                                ApngDecorationImage(
                                    url = frameUrl,
                                    contentDescription = "Avatar Frame",
                                    modifier = Modifier
                                        .wrapContentSize(align = Alignment.Center, unbounded = true)
                                        .requiredSize(116.dp)
                                )
                            }
                            // Small compact horizontal level badge
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0B0C0F))
                                    .border(1.dp, Color(0xFF2E3340), CircleShape)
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

                            // Edit Avatar Pencil Button at top-right
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.75f))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                    .clickable {
                                        initialEditTab = 1
                                        showEditSheet = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit Avatar",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    // Clean spacing below avatar and level badge before display name (badge has y=8.dp offset)
                    Spacer(Modifier.height(16.dp))

                    // Display Name (Rendered with custom text effect, font, and color)
                    TextEffectRenderer(
                        effectId = userProfile.textEffectId,
                        text = if (!isLoggedIn && userProfile.displayName.isBlank()) "Guest User" else userProfile.displayName.ifBlank { "Zenkai User" },
                        fontId = userProfile.equippedFontStyle,
                        colorId = userProfile.nameColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black
                    )

                    if (!isLoggedIn) {
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF59E0B))
                            )
                            Text(
                                text = "Guest Mode • Not synced to cloud",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = textMuted
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // Cloud Sync Login Banner
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isDark) Color(0x1F38BDF8) else Color(0x140284C7))
                                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .clickable { onLogin?.invoke() }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF38BDF8).copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudUpload,
                                        contentDescription = null,
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Log In for Cloud Sync",
                                        color = textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Sync anime watch progress, history & preferences",
                                        color = textSecondary,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Log in",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else if (userProfile.username.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "@${userProfile.username.removePrefix("@")}",
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = textMuted
                        )
                    }

                    // Direct Bio Section
                    if (userProfile.bio.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = userProfile.bio,
                            fontSize = 13.sp,
                            color = textSecondary,
                            lineHeight = 19.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    initialEditTab = 0
                                    showEditSheet = true
                                }
                        )
                    } else {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "+ Add your anime quote or bio...",
                            fontSize = 12.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = colors.accent,
                            modifier = Modifier
                                .clickable {
                                    initialEditTab = 0
                                    showEditSheet = true
                                }
                                .padding(vertical = 3.dp)
                        )
                    }

                    // Metadata Row: Joined date + Streak + Hunter/Otaku
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Joined 2026",
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = textMuted
                        )
                        Text(text = "•", fontSize = 10.sp, color = textMuted)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Default.Whatshot,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${userProfile.streakCount}d streak",
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF59E0B)
                            )
                        }
                        Text(text = "•", fontSize = 10.sp, color = textMuted)
                        Text(
                            text = "${rank.name} (${rank.title})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = rank.color
                        )
                    }

                    // LEVEL Progress Bar HUD
                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardElevated)
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .clickable { onNavigate?.invoke("ascension") }
                            .padding(10.dp)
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
                                fontWeight = FontWeight.Black,
                                color = textPrimary,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "${progress.xpIntoCurrentLevel} / ${progress.xpNeededForThisLevel} XP",
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = textMuted
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(Color(0x22FFFFFF))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress.percent / 100f)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(colors.accent, Color(0xFFF43F5E), Color(0xFFF59E0B))
                                        )
                                    )
                            )
                        }
                    }

                    // 3 Stats Numbers Row (COMPLETED, WATCHING, PLANNING)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardElevated)
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$completedCount",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = textPrimary
                            )
                            Text(
                                text = "COMPLETED",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = textMuted,
                                letterSpacing = 1.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(borderColor)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$watchingCount",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = textPrimary
                            )
                            Text(
                                text = "WATCHING",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = textMuted,
                                letterSpacing = 1.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(borderColor)
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$planningCount",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = textPrimary
                            )
                            Text(
                                text = "PLANNING",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = textMuted,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    // Web App Parity: Action buttons below stats (matching ProfileHero)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                initialEditTab = 0
                                showEditSheet = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDark) Color.White else Color(0xFF111318),
                                contentColor = if (isDark) Color.Black else Color.White
                            ),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = null,
                                tint = if (isDark) Color.Black else Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Customize",
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color.Black else Color.White,
                                fontSize = 13.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                initialEditTab = 3
                                showEditSheet = true
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, borderColor),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = cardElevated),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = textPrimary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit banner", fontWeight = FontWeight.SemiBold, color = textPrimary, fontSize = 13.sp)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                }
            }

            // Watch Time & Activity Section (Seamless, Flat Minimalist UI - NO clunky cards)
            item(key = "profile_watchtime_section") {
                val timeRecord = vm.timeSpentRecord
                var timeFilterIndex by remember { mutableIntStateOf(0) } // 0: All Time, 1: Today, 2: This Week
                val stats = when (timeFilterIndex) {
                    1 -> timeRecord.getDailyStats()
                    2 -> timeRecord.getWeeklyStats()
                    else -> timeRecord.getAllTimeStats()
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WATCH TIME & ACTIVITY",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textMuted,
                            letterSpacing = 1.sp
                        )

                        // Clean Minimalist Period Switcher
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("All Time", "Today", "Week").forEachIndexed { idx, label ->
                                val isSelected = timeFilterIndex == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) (if (isDark) Color(0x22FFFFFF) else Color(0x12000000)) else Color.Transparent)
                                        .clickable { timeFilterIndex = idx }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) textPrimary else textMuted
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Horizontal Metric Counters with sleek dividers & color indicators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Anime Watch Time
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = stats.formattedAnime.ifBlank { "0m" },
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Black,
                                color = textPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF6366F1))
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "ANIME",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(borderColor)
                        )

                        // Manga Reading Time
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = stats.formattedManga.ifBlank { "0m" },
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Black,
                                color = textPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981))
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "MANGA",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(borderColor)
                        )

                        // Novel Reading Time
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = stats.formattedNovel.ifBlank { "0m" },
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Black,
                                color = textPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFF59E0B))
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "NOVELS",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(borderColor)
                        )

                        // Total Activity Time
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = stats.formattedTotal.ifBlank { "0m" },
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7))
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "TOTAL",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = textMuted,
                                    letterSpacing = 0.8.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = borderColor.copy(alpha = 0.4f), thickness = 0.8.dp)
                }
            }

            // Explore & Features Section (Flat, clean, NO card styles)
            item(key = "profile_features_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "EXPLORE & FEATURES",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMuted,
                        letterSpacing = 1.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    val featureList = listOf(
                        ProfileFeatureEntry("Watch Together", "Watch anime in sync with friends & live chat", Icons.Default.Groups, "party"),
                        ProfileFeatureEntry("Zenkai Lounge", "Global chats, theories & episode reactions", Icons.Default.Forum, "community"),
                        ProfileFeatureEntry("Ascension & Quests", "Level up, daily quests & hunter rank", Icons.Default.Star, "ascension"),
                        ProfileFeatureEntry("Messages", "Direct messages & conversations", Icons.Default.Email, "messages"),
                        ProfileFeatureEntry("Airing & Schedule", "Release calendar & episode countdowns", Icons.Default.Schedule, "airing"),
                        ProfileFeatureEntry("Saved Library", "Your watchlist, bookmarks & history", Icons.Default.Bookmark, "library"),
                        ProfileFeatureEntry("Discord Rich Presence", "Live watch activity & profile status", Icons.Default.PlayArrow, "discord_rpc"),
                        ProfileFeatureEntry("Wi-Fi Proxy & Cast", "Share streams on Wi-Fi LAN & Chromecast", Icons.Default.Cast, "wifi_proxy"),
                        ProfileFeatureEntry("Servers", if (hasServerUpdates) "Update available" else "Source extensions", Icons.Default.Dns, "servers"),
                        ProfileFeatureEntry(
                            "Plugins",
                            "$enabledPluginsCount active · hot-swap rules, repos & tokens",
                            Icons.Default.Build,
                            "plugins"
                        ),
                        ProfileFeatureEntry(
                            "Zenka Setup & Tour",
                            "Name, country, languages, theme, servers & recommended repos",
                            Icons.Default.AutoAwesome,
                            "zenka_setup"
                        ),
                        ProfileFeatureEntry("Downloads", "Manage offline anime and downloaded episodes", Icons.Default.Download, "downloads")
                    )

                    Column(modifier = Modifier.fillMaxWidth()) {
                        featureList.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        when (item.route) {
                                            "downloads" -> onNavigate?.invoke("downloads")
                                            "library" -> onSeeAllWatchlist?.invoke() ?: onNavigate?.invoke("library")
                                            "discord_rpc" -> showDiscordSheet = true
                                            "wifi_proxy" -> showWifiProxySheet = true
                                            "servers" -> showServersSheet = true
                                            "plugins" -> showPluginsSheet = true
                                            "zenka_setup" -> vm.openOnboardingSetup()
                                            else -> onNavigate?.invoke(item.route)
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isDark) Color(0x18FFFFFF) else Color(0x0C000000)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        tint = textPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary
                                        )
                                        if (item.route == "servers" && hasServerUpdates) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.accent.copy(alpha = 0.16f))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "Update available",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.accent
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.subtitle,
                                        fontSize = 12.sp,
                                        color = if (item.route == "servers" && hasServerUpdates) colors.accent else textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (index < featureList.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 50.dp),
                                    color = borderColor.copy(alpha = 0.4f),
                                    thickness = 0.8.dp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }

            // Seamless Page Tabs (Scrollable so tabs never wrap text)
            item(key = "profile_tabs_header") {
                val pageTabs = listOf("Preferences", "Cloud & Sync", "AniList", "About")
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 20.dp,
                    containerColor = Color.Transparent,
                    contentColor = textPrimary,
                    divider = { HorizontalDivider(color = borderColor, thickness = 1.dp) },
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = textPrimary
                            )
                        }
                    }
                ) {
                    pageTabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = title,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selectedTab == index) textPrimary else textMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }
            }

            // Tab 0: Preferences
            if (selectedTab == 0) {
                item(key = "tab_preferences") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Theme Mode with Custom Dropdown (Dark, Light, System default)
                        SettingRow(title = "Theme", hint = "Dark, light, or system default appearance") {
                            val currentMode = vm.themeSettings.mode
                            var themeMenuExpanded by remember { mutableStateOf(false) }
                            val modeLabel = when (currentMode) {
                                ThemeMode.DARK -> "Dark"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.SYSTEM -> "System default"
                            }

                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0))
                                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                        .clickable { themeMenuExpanded = true }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = modeLabel,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = null,
                                        tint = textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = themeMenuExpanded,
                                    onDismissRequest = { themeMenuExpanded = false },
                                    modifier = Modifier
                                        .background(cardElevated)
                                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                ) {
                                    listOf(
                                        ThemeMode.DARK to "Dark",
                                        ThemeMode.LIGHT to "Light",
                                        ThemeMode.SYSTEM to "System default"
                                    ).forEach { (m, label) ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = label,
                                                    fontSize = 13.sp,
                                                    fontWeight = if (currentMode == m) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (currentMode == m) colors.accent else textPrimary
                                                )
                                            },
                                            onClick = {
                                                vm.setThemeMode(m)
                                                themeMenuExpanded = false
                                                Toast.makeText(context, "Theme set to $label", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Theme Color Presets & Custom Color Combinations
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Theme Color & Custom Combos",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = "Applies across Player controls, Zenkai Lounge, Ascension, Extensions & UI highlights",
                                    fontSize = 12.sp,
                                    color = textMuted
                                )
                            }
                            com.nyyrox.aniverse.ui.components.ZenkaiThemeColorPicker(
                                settings = vm.themeSettings,
                                onSelectPreset = { themeOption ->
                                    vm.setTheme(themeOption)
                                },
                                onSelectCustomColors = { primary, secondary ->
                                    vm.setCustomThemeColors(primary, secondary)
                                }
                            )
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Anime Mode (for pure Anime, Manga & Light Novel fans)
                        SettingRow(
                            title = "Anime Mode",
                            hint = "Hide Movies & TV Series — show only Anime, Manga & Light Novels"
                        ) {
                            Switch(
                                checked = vm.isAnimeOnlyMode,
                                onCheckedChange = { enabled ->
                                    vm.updateAnimeOnlyMode(enabled)
                                    Toast.makeText(
                                        context,
                                        if (enabled) "Anime Mode on — Anime, Manga & Novels only"
                                        else "Anime Mode off — All categories visible",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = pageBg,
                                    checkedTrackColor = textPrimary,
                                    uncheckedThumbColor = textMuted,
                                    uncheckedTrackColor = if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0),
                                    uncheckedBorderColor = borderColor
                                )
                            )
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Watchlist Visibility (Public / Private)
                        SettingRow(
                            title = "Watchlist visibility",
                            hint = if (userProfile.isWatchlistPrivate)
                                "Private — others cannot view your watchlist on your profile"
                            else
                                "Public — anyone can view your public watchlist"
                        ) {
                            val isPriv = userProfile.isWatchlistPrivate
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0))
                                    .border(1.dp, borderColor, CircleShape)
                                    .padding(3.dp)
                            ) {
                                listOf("Public" to false, "Private" to true).forEach { (label, priv) ->
                                    val selected = isPriv == priv
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) textPrimary else Color.Transparent)
                                            .zenkaiFocus(CircleShape)
                                            .clickable {
                                                val updated = userProfile.copy(isWatchlistPrivate = priv)
                                                vm.saveProfileCustomization(updated)
                                                Toast.makeText(context, if (priv) "Watchlist is now private" else "Watchlist is now public", Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) pageBg else textMuted
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Default Audio (Sub / Dub)
                        SettingRow(title = "Default audio", hint = "Sub or dub for multi-audio streams") {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0))
                                    .border(1.dp, borderColor, CircleShape)
                                    .padding(3.dp)
                            ) {
                                listOf("sub", "dub").forEach { opt ->
                                    val selected = currentAudio.equals(opt, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) textPrimary else Color.Transparent)
                                            .zenkaiFocus(CircleShape)
                                            .clickable {
                                                currentAudio = opt
                                                prefs.edit().putString("pref_audio", opt).apply()
                                                Toast.makeText(context, "Default audio: ${opt.uppercase()}", Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = opt.uppercase(),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) pageBg else textMuted
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Preferred Server
                        SettingRow(title = "Preferred server", hint = "Default playback source") {
                            val serverList = listOf("megaplay" to "MegaPlay", "acdn" to "ACDN", "direct" to "Direct", "animesalt" to "AnimeSalt")
                            val currentServer = vm.preferredServerId?.ifBlank { "megaplay" } ?: "megaplay"
                            var expanded by remember { mutableStateOf(false) }

                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0))
                                        .border(1.dp, borderColor, CircleShape)
                                        .zenkaiFocus(CircleShape)
                                        .clickable { expanded = !expanded }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = serverList.firstOrNull { it.first == currentServer }?.second ?: currentServer,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = textMuted, modifier = Modifier.size(14.dp))
                                }

                                androidx.compose.material3.DropdownMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false },
                                    modifier = Modifier.background(cardElevated)
                                ) {
                                    serverList.forEach { (id, name) ->
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text(name, color = textPrimary, fontSize = 13.sp) },
                                            onClick = {
                                                vm.setPreferredServer(id)
                                                expanded = false
                                                Toast.makeText(context, "Server: $name", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Preferred Quality
                        SettingRow(title = "Preferred quality", hint = "Video resolution preference") {
                            val qualityList = listOf("" to "Auto", "1080" to "1080p", "720" to "720p", "480" to "480p", "360" to "360p")
                            var expandedQ by remember { mutableStateOf(false) }

                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0))
                                        .border(1.dp, borderColor, CircleShape)
                                        .zenkaiFocus(CircleShape)
                                        .clickable { expandedQ = !expandedQ }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = qualityList.firstOrNull { it.first == currentQuality }?.second ?: "Auto",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = textMuted, modifier = Modifier.size(14.dp))
                                }

                                androidx.compose.material3.DropdownMenu(
                                    expanded = expandedQ,
                                    onDismissRequest = { expandedQ = false },
                                    modifier = Modifier.background(cardElevated)
                                ) {
                                    qualityList.forEach { (id, name) ->
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text(name, color = textPrimary, fontSize = 13.sp) },
                                            onClick = {
                                                currentQuality = id
                                                prefs.edit().putString("pref_quality", id).apply()
                                                expandedQ = false
                                                Toast.makeText(context, "Quality: $name", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Autoplay next episode
                        SettingRow(title = "Autoplay next episode", hint = "Plays next episode when current ends") {
                            Switch(
                                checked = autoPlayNext,
                                onCheckedChange = {
                                    autoPlayNext = it
                                    prefs.edit().putBoolean("auto_play_next", it).apply()
                                    Toast.makeText(context, "Autoplay ${if (it) "on" else "off"}", Toast.LENGTH_SHORT).show()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = pageBg,
                                    checkedTrackColor = textPrimary,
                                    uncheckedThumbColor = textMuted,
                                    uncheckedTrackColor = if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0),
                                    uncheckedBorderColor = borderColor
                                )
                            )
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Next Episode Preview
                        SettingRow(title = "Next Episode Preview", hint = "Show compact popup 11s before episode ends") {
                            Switch(
                                checked = nextEpisodePreview,
                                onCheckedChange = {
                                    nextEpisodePreview = it
                                    storage.setNextEpisodePreviewEnabled(it)
                                    Toast.makeText(context, "Next Episode Preview ${if (it) "on" else "off"}", Toast.LENGTH_SHORT).show()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = pageBg,
                                    checkedTrackColor = textPrimary,
                                    uncheckedThumbColor = textMuted,
                                    uncheckedTrackColor = if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0),
                                    uncheckedBorderColor = borderColor
                                )
                            )
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Auto-skip intro & outro
                        SettingRow(title = "Auto-skip intro & outro", hint = "Automatically skips opening & ending") {
                            Switch(
                                checked = autoSkipIntro,
                                onCheckedChange = {
                                    autoSkipIntro = it
                                    prefs.edit().putBoolean("auto_skip_intro_outro", it).apply()
                                    Toast.makeText(context, "Auto-skip ${if (it) "on" else "off"}", Toast.LENGTH_SHORT).show()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = pageBg,
                                    checkedTrackColor = textPrimary,
                                    uncheckedThumbColor = textMuted,
                                    uncheckedTrackColor = if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0),
                                    uncheckedBorderColor = borderColor
                                )
                            )
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Skip filler episodes
                        SettingRow(title = "Skip filler episodes", hint = "Jumps over non-canon and filler episodes") {
                            Switch(
                                checked = skipFiller,
                                onCheckedChange = {
                                    skipFiller = it
                                    prefs.edit().putBoolean("pref_skip_filler", it).apply()
                                    Toast.makeText(context, "Skip filler ${if (it) "on" else "off"}", Toast.LENGTH_SHORT).show()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = pageBg,
                                    checkedTrackColor = textPrimary,
                                    uncheckedThumbColor = textMuted,
                                    uncheckedTrackColor = if (isDark) Color(0xFF1E1E24) else Color(0xFFE2E8F0),
                                    uncheckedBorderColor = borderColor
                                )
                            )
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Downloads configuration
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                .clickable { showDownloadSheet = true }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Offline Downloads Settings",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Storage location, quality and Wi-Fi rules",
                                    fontSize = 12.sp,
                                    color = textMuted
                                )
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = textMuted, modifier = Modifier.size(18.dp))
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        // Discord Rich Presence configuration
                        val discordAccount by com.nyyrox.aniverse.data.discord.DiscordAccountManager.accountState.collectAsState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                .clickable { showDiscordSheet = true }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Discord Rich Presence",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    if (discordAccount != null) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF5865F2).copy(alpha = 0.2f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (discordAccount?.isRpcEnabled == true) "Active" else "Connected",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF5865F2)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (discordAccount != null) "Logged in as @${discordAccount?.username}" else "Broadcast currently watching anime and episode to Discord",
                                    fontSize = 12.sp,
                                    color = textMuted
                                )
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = textMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Tab 1: Cloud & Sync
            if (selectedTab == 1) {
                item(key = "tab_cloud_sync") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (!isLoggedIn) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardElevated)
                                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                                    .clickable { onLogin?.invoke() }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sign in to Cloud Sync",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "Back up watch history, bookmarks & continue watching across any device.",
                                        fontSize = 12.sp,
                                        color = textMuted
                                    )
                                }
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else {
                            val loggedInState = authState as AuthState.LoggedIn
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Connected Account",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = loggedInState.email ?: userProfile.username.ifBlank { "Cloud Connected" },
                                        fontSize = 13.sp,
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Last synced: ${formatLastSync(vm.lastCloudSyncTime)}",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF38BDF8)
                                    )
                                }

                                if (vm.isCloudSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = textPrimary,
                                        strokeWidth = 2.dp
                                    )
                                }
                            }

                            HorizontalDivider(color = borderColor, thickness = 1.dp)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Push to Cloud
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(cardElevated)
                                        .border(1.dp, borderColor, CircleShape)
                                        .clickable(enabled = !vm.isCloudSyncing) {
                                            vm.pushToCloud { success ->
                                                Toast.makeText(
                                                    context,
                                                    if (success) "Synced to Cloud successfully" else "Sync failed",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.CloudUpload,
                                        contentDescription = null,
                                        tint = textPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Push",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                }

                                // Pull from Cloud
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(cardElevated)
                                        .border(1.dp, borderColor, CircleShape)
                                        .clickable(enabled = !vm.isCloudSyncing) {
                                            vm.pullFromCloud { success ->
                                                Toast.makeText(
                                                    context,
                                                    if (success) "Restored from Cloud" else "Cloud sync failed",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        tint = textPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Pull",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                }

                                // Sign Out
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF2A1517) else Color(0xFFFEE2E2))
                                        .border(1.dp, Color(0x44EF4444), CircleShape)
                                        .clickable {
                                            vm.signOut()
                                            Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Sign out",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFEF4444)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tab 2: AniList
            if (selectedTab == 2) {
                item(key = "tab_anilist") {
                    val aniList = vm.aniListAccount
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "AniList Tracker",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (aniList != null) "Connected as ${aniList.username}" else "Sync watch progress automatically with AniList",
                                    fontSize = 12.sp,
                                    color = textMuted
                                )
                            }

                            if (aniList != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(cardElevated)
                                            .border(1.dp, borderColor, CircleShape)
                                            .zenkaiFocus(CircleShape)
                                            .clickable {
                                                vm.syncTrackers { res ->
                                                    Toast.makeText(context, "AniList synced (${res.totalPulled} items)", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Sync,
                                            contentDescription = null,
                                            tint = textPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Sync Now",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(cardElevated)
                                            .border(1.dp, borderColor, CircleShape)
                                            .zenkaiFocus(CircleShape)
                                            .clickable { showAniListSheet = true }
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Manage",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textMuted
                                        )
                                    }
                                }
                            } else {
                                Button(
                                    onClick = {
                                        showAniListSheet = true
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.zenkaiFocus(CircleShape),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = textPrimary,
                                        contentColor = pageBg
                                    )
                                ) {
                                    Text("Connect", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (aniList != null) {
                            HorizontalDivider(color = borderColor, thickness = 1.dp)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardElevated)
                                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                                    .zenkaiFocus(shape = RoundedCornerShape(12.dp))
                                    .clickable { showAniListSheet = true }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!aniList.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = aniList.avatarUrl,
                                        contentDescription = aniList.username,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = aniList.username,
                                        color = textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = if (aniList.accessToken.isNotBlank()) "Linked (Full Two-Way Sync)" else "Linked (Public Sync)",
                                        color = Color(0xFF02A9FF),
                                        fontSize = 12.sp
                                    )
                                    if (aniList.lastSyncedAt > 0) {
                                        Text(
                                            text = "Last synced: ${formatLastSync(aniList.lastSyncedAt)}",
                                            color = textMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Tab 3: About
            if (selectedTab == 3) {
                item(key = "tab_about") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Disclaimer",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "Zenkai does not host, upload or store any video, novel text or manga images. Streams, chapters and pages are provided by third-party services. All titles, artwork and trademarks belong to their respective owners.",
                                fontSize = 12.sp,
                                color = textMuted,
                                lineHeight = 17.sp
                            )
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Data & credits",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "Anime data from AniList & MyAnimeList (via Jikan); filler information from AnimeFillerList; artwork and episode details from TMDB. Avatar frames from SillyTavern-AvatarDecorations collection.",
                                fontSize = 12.sp,
                                color = textMuted,
                                lineHeight = 17.sp
                            )
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Updates & Beta Release Notes",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            SettingRow(
                                title = "Beta release channel",
                                hint = "Receive beta pre-releases & view beta release notes"
                            ) {
                                Switch(
                                    checked = betaUpdatesEnabled,
                                    onCheckedChange = { checked ->
                                        betaUpdatesEnabled = checked
                                        com.nyyrox.aniverse.data.StorageManager(context).setBetaUpdatesEnabled(checked)
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cardElevated)
                                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                        .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                        .clickable { showChangelogsOverlay = true }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Release Notes",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.accent.copy(alpha = 0.14f))
                                        .border(1.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                        .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                                        .clickable(enabled = !isCheckingAppUpdate) {
                                            isCheckingAppUpdate = true
                                            updateScope.launch {
                                                val rel = com.nyyrox.aniverse.data.update.GithubReleaseExtractor.fetchLatestRelease(
                                                    context = context,
                                                    forceRefresh = true,
                                                    includeBeta = betaUpdatesEnabled
                                                )
                                                isCheckingAppUpdate = false
                                                val cur = com.nyyrox.aniverse.BuildConfig.VERSION_NAME
                                                if (rel != null && com.nyyrox.aniverse.ui.screens.isNewerVersion(rel.tag, cur)) {
                                                    checkedUpdateRelease = rel
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        "Zenkai v$cur is up to date",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isCheckingAppUpdate) "Checking..." else "Check for Update",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accent
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = borderColor, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(cardElevated)
                                .border(1.dp, borderColor, CircleShape)
                                .zenkaiFocus(CircleShape)
                                .clickable {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.gg/ndKGCks6v"))
                                    context.startActivity(intent)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = textPrimary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Support Discord Server", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                        }

                        Text(
                            text = "Zenkai v${com.nyyrox.aniverse.BuildConfig.VERSION_NAME} (Build ${com.nyyrox.aniverse.BuildConfig.VERSION_CODE}) • Android Native",
                            fontSize = 11.sp,
                            color = textMuted
                        )
                    }
                }
            }

            // Dedicated bottom section for Discord & Telegram links
            item(key = "profile_community_links_bottom") {
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = "OFFICIAL COMMUNITY",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textMuted,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                            .clickable {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.gg/ndKGCks6v"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: Exception) {}
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF5865F2).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = Color(0xFF5865F2),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Discord Community",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                            Text(
                                text = "Join official chat, voice parties & support",
                                fontSize = 12.sp,
                                color = textMuted
                            )
                        }
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 50.dp),
                        color = borderColor.copy(alpha = 0.4f),
                        thickness = 0.8.dp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .zenkaiFocus(shape = RoundedCornerShape(10.dp))
                            .clickable {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/StreamverseOfc"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: Exception) {}
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF229ED9).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = Color(0xFF229ED9),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Telegram Channel",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                            Text(
                                text = "Official announcements & release updates",
                                fontSize = 12.sp,
                                color = textMuted
                            )
                        }
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        // Profile Customizer Bottom Sheet (Supports swipe-up to fullscreen, isolated content scrolling)
        if (showEditSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val blockSheetScroll = remember {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset = available

                    override suspend fun onPostFling(
                        consumed: Velocity,
                        available: Velocity
                    ): Velocity = available
                }
            }

            ModalBottomSheet(
                onDismissRequest = { showEditSheet = false },
                sheetState = sheetState,
                containerColor = if (isDark) Color(0xFF101012) else Color(0xFFFFFFFF),
                dragHandle = null
            ) {
                var editTab by remember { mutableIntStateOf(initialEditTab) }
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

                var ascensionSubTab by remember { mutableIntStateOf(0) }
                val sheetEffectiveLevel = progress.level

                val avatarPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
                ) { uri: Uri? ->
                    uri?.let { editAvatarUrl = it.toString() }
                }

                val bannerPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
                ) { uri: Uri? ->
                    uri?.let { editBannerUrl = it.toString() }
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
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .nestedScroll(blockSheetScroll)
                ) {
                    // Sheet Top Bar: Drag indicator & Save/Cancel buttons
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color(0x40FFFFFF))
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Customize Profile",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showEditSheet = false },
                                shape = CircleShape
                            ) {
                                Text("Cancel", color = textMuted, fontSize = 12.sp)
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
                                    showEditSheet = false
                                    Toast.makeText(context, "Profile updated & synced", Toast.LENGTH_SHORT).show()
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                            ) {
                                Text("Done", color = colors.onAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Live Real-Time Profile Preview Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardElevated)
                            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Mini Banner Preview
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

                    Spacer(Modifier.height(14.dp))

                    // Customizer 5-Tab Row
                    val customizerTabs = listOf("Identity", "Avatar", "Frame", "Banner", "Ascension")
                    ScrollableTabRow(
                        selectedTabIndex = editTab,
                        containerColor = Color.Transparent,
                        contentColor = textPrimary,
                        edgePadding = 0.dp,
                        divider = {},
                        indicator = { tabPositions ->
                            if (editTab < tabPositions.size) {
                                TabRowDefaults.SecondaryIndicator(
                                    Modifier.tabIndicatorOffset(tabPositions[editTab]),
                                    color = colors.accent
                                )
                            }
                        }
                    ) {
                        customizerTabs.forEachIndexed { index, title ->
                            Tab(
                                selected = editTab == index,
                                onClick = { editTab = index },
                                text = {
                                    Text(
                                        text = title,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (editTab == index) FontWeight.Bold else FontWeight.Normal,
                                        color = if (editTab == index) colors.accent else textMuted
                                    )
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    when (editTab) {
                        // 0: Identity
                        0 -> {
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
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = editName,
                                    onValueChange = { if (it.length <= 24) editName = it },
                                    label = { Text("Display Name") },
                                    textStyle = inputStyle,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )

                                OutlinedTextField(
                                    value = editUsername,
                                    onValueChange = { editUsername = it.lowercase().replace(" ", "_") },
                                    label = { Text("Username (@handle)") },
                                    textStyle = inputStyle,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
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
                                    shape = RoundedCornerShape(12.dp),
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
                                    "Watching the best seasonal anime 🍿",
                                    "Shonen fan forever ⚔️",
                                    "Binge watching is my cardio ⚡",
                                    "Living in my own anime universe 🌸",
                                    "Top tier anime lists & chill 🎌",
                                    "Domain Expansion. 🤞"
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
                        1 -> {
                            val canAvatar = canUploadCustomAvatar(sheetEffectiveLevel)

                            Column(
                                modifier = Modifier.fillMaxWidth(),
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
                                                    Toast.makeText(context, "🔒 Custom Avatar upload unlocks at Level 5 (D-Rank Hunter)!", Toast.LENGTH_SHORT).show()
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
                                            text = if (canAvatar) "Upload custom photo" else "Upload photo (🔒 Lv 5)",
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
                                                .clickable { editAvatarUrl = url },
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
                        2 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 72.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(340.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // "None" option
                                    item {
                                        val isNone = editFrameId == "none" || editFrameId.isBlank()
                                        Column(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isNone) Color(0xFF24242A) else Color.Transparent)
                                                .border(1.dp, if (isNone) colors.accent else Color(0x26FFFFFF), RoundedCornerShape(12.dp))
                                                .zenkaiFocus(shape = RoundedCornerShape(12.dp))
                                                .clickable { editFrameId = "none" }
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
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isSelected) Color(0xFF24242A) else Color.Transparent)
                                                .border(
                                                    1.dp,
                                                    if (isSelected) colors.accent else if (!isUnlocked) Color(0x18FFFFFF) else Color(0x26FFFFFF),
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .clickable {
                                                    if (!isUnlocked) {
                                                        Toast.makeText(context, "🔒 Requires Hunter Level $reqLvl to unlock!", Toast.LENGTH_SHORT).show()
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
                        3 -> {
                            val canBanner = canUploadCustomBanner(sheetEffectiveLevel)

                            Column(
                                modifier = Modifier.fillMaxWidth(),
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
                                                    Toast.makeText(context, "🔒 Custom Banner upload unlocks at Level 10 (C-Rank Hunter)!", Toast.LENGTH_SHORT).show()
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
                                            text = if (canBanner) "Upload banner" else "Upload banner (🔒 Lv 10)",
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
                                                .clickable { editBannerUrl = url }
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

                        // 4: Ascension Armory (Name Colors, Fonts, Text Effects, Titles)
                        4 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(380.dp)
                                    .nestedScroll(blockSheetScroll)
                            ) {
                                // Ascension Armory Header matching Web
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.ArrowUpward,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Ascension Armory // Level $sheetEffectiveLevel",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = textPrimary
                                            )
                                        }
                                        Text(
                                            text = "Equip text effects, titles, and colors unlocked by leveling up.",
                                            fontSize = 11.sp,
                                            color = textMuted
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            showEditSheet = false
                                            onNavigate?.invoke("ascension")
                                        },
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, borderColor),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Full Hunter System ➔", fontSize = 10.5.sp, color = textPrimary, fontWeight = FontWeight.Bold)
                                    }
                                }

                                // Armory Sub-tabs
                                val armoryTabs = listOf("Colors", "Fonts", "Effects", "Titles")
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                ) {
                                    itemsIndexed(armoryTabs) { idx, tabTitle ->
                                        val on = ascensionSubTab == idx
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (on) colors.accent.copy(alpha = 0.2f) else Color(0x18FFFFFF))
                                                .border(1.dp, if (on) colors.accent else Color(0x28FFFFFF), CircleShape)
                                                .clickable { ascensionSubTab = idx }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = tabTitle,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                                color = if (on) colors.accent else textPrimary
                                            )
                                        }
                                    }
                                }

                                when (ascensionSubTab) {
                                    // Sub-tab 0: Name Colors & Gradients
                                    0 -> {
                                        LazyVerticalGrid(
                                            columns = GridCells.Adaptive(minSize = 148.dp),
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(NAME_COLORS) { col ->
                                                val unlocked = isNameColorUnlocked(col.id, sheetEffectiveLevel)
                                                val isEquipped = editColorId == col.id

                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (isEquipped) colors.accent.copy(alpha = 0.15f) else Color(0x12FFFFFF))
                                                        .border(
                                                            1.dp,
                                                            if (isEquipped) colors.accent else Color(0x24FFFFFF),
                                                            RoundedCornerShape(12.dp)
                                                        )
                                                        .zenkaiFocus(shape = RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            if (!unlocked) {
                                                                Toast.makeText(context, "🔒 Requires Hunter Level ${col.minLevel}!", Toast.LENGTH_SHORT).show()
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

                                    // Sub-tab 1: Typography Font Styles
                                    1 -> {
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            items(FONT_STYLES) { f ->
                                                val unlocked = isFontUnlocked(f.id, sheetEffectiveLevel)
                                                val isEquipped = editFontId == f.id

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(if (isEquipped) colors.accent.copy(alpha = 0.15f) else Color(0x10FFFFFF))
                                                        .border(1.dp, if (isEquipped) colors.accent else Color(0x20FFFFFF), RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            if (!unlocked) {
                                                                Toast.makeText(context, "🔒 Requires Hunter Level ${f.minLevel}!", Toast.LENGTH_SHORT).show()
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

                                    // Sub-tab 2: Name Text Effects
                                    2 -> {
                                        LazyVerticalGrid(
                                            columns = GridCells.Adaptive(minSize = 148.dp),
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(TEXT_EFFECTS) { eff ->
                                                val unlocked = isEffectUnlocked(eff.id, sheetEffectiveLevel)
                                                val isEquipped = editEffectId == eff.id

                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (isEquipped) colors.accent.copy(alpha = 0.15f) else Color(0x12FFFFFF))
                                                        .border(1.dp, if (isEquipped) colors.accent else Color(0x24FFFFFF), RoundedCornerShape(12.dp))
                                                        .zenkaiFocus(shape = RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            if (!unlocked) {
                                                                Toast.makeText(context, "🔒 Requires Hunter Level ${eff.minLevel}!", Toast.LENGTH_SHORT).show()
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
                                                                Text("ACTIVE", fontSize = 8.5.sp, fontWeight = FontWeight.Black, color = colors.accent)
                                                            } else if (!unlocked) {
                                                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(11.dp))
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
                                    }

                                    // Sub-tab 3: Hunter Titles
                                    3 -> {
                                        LazyVerticalGrid(
                                            columns = GridCells.Adaptive(minSize = 148.dp),
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            items(HUNTER_TITLES) { t ->
                                                val unlocked = isTitleUnlocked(t.title, sheetEffectiveLevel)
                                                val isEquipped = editTitle == t.title

                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(if (isEquipped) colors.accent.copy(alpha = 0.15f) else Color(0x12FFFFFF))
                                                        .border(1.dp, if (isEquipped) colors.accent else Color(0x24FFFFFF), RoundedCornerShape(12.dp))
                                                        .zenkaiFocus(shape = RoundedCornerShape(12.dp))
                                                        .clickable {
                                                            if (!unlocked) {
                                                                Toast.makeText(context, "🔒 Requires Hunter Level ${t.minLevel}!", Toast.LENGTH_SHORT).show()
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
                                                                text = "${t.badgeIcon} ${t.title}",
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
                                }
                            }
                        }
                    }
                }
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
