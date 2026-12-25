package com.nyyrox.aniverse.ui.screens

import com.nyyrox.aniverse.ui.theme.mochyPress
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nyyrox.aniverse.R
import com.nyyrox.aniverse.data.ALL_PROVIDERS
import com.nyyrox.aniverse.data.DEFAULT_STATIC_PROVIDERS
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.data.config.CommunityDirectoryRepo
import com.nyyrox.aniverse.data.config.ExtensionKind
import com.nyyrox.aniverse.data.config.ZenkaiPluginManager
import com.nyyrox.aniverse.data.manga.MangaSource
import com.nyyrox.aniverse.data.movie.MovieRepository
import com.nyyrox.aniverse.data.novel.NovelSource
import com.nyyrox.aniverse.ui.adaptive.zenkaiFocus
import com.nyyrox.aniverse.ui.components.ZenkaCharacterPortrait
import com.nyyrox.aniverse.ui.components.ZenkaExpression
import com.nyyrox.aniverse.ui.components.ZenkaiThemeColorPicker
import com.nyyrox.aniverse.ui.components.contrastOnAccent
import com.nyyrox.aniverse.ui.theme.AnimeTheme
import com.nyyrox.aniverse.ui.theme.LocalAppColors
import com.nyyrox.aniverse.ui.theme.LocalIsDark
import com.nyyrox.aniverse.ui.theme.ThemeMode
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class CountryChoice(val code: String, val name: String, val flag: String, val defaultLang: String)
private data class LanguageChoice(val code: String, val label: String, val nativeHint: String)
private data class InterestChoice(val id: String, val label: String, val desc: String, val icon: ImageVector)

private val SETUP_COUNTRIES = listOf(
    CountryChoice("IN", "India", "\uD83C\uDDEE\uD83C\uDDF3", "hi"),
    CountryChoice("US", "United States", "\uD83C\uDDFA\uD83C\uDDF8", "en"),
    CountryChoice("JP", "Japan", "\uD83C\uDDEF\uD83C\uDDF5", "ja"),
    CountryChoice("GB", "United Kingdom", "\uD83C\uDDEC\uD83C\uDDE7", "en"),
    CountryChoice("ID", "Indonesia", "\uD83C\uDDEE\uD83C\uDDE9", "id"),
    CountryChoice("PH", "Philippines", "\uD83C\uDDF5\uD83C\uDDED", "tl"),
    CountryChoice("DE", "Germany", "\uD83C\uDDE9\uD83C\uDDEA", "de"),
    CountryChoice("FR", "France", "\uD83C\uDDEB\uD83C\uDDF7", "fr"),
    CountryChoice("ES", "Spain", "\uD83C\uDDEA\uD83C\uDDF8", "es"),
    CountryChoice("BR", "Brazil", "\uD83C\uDDE7\uD83C\uDDF7", "pt"),
    CountryChoice("MX", "Mexico", "\uD83C\uDDF2\uD83C\uDDFD", "es"),
    CountryChoice("KR", "South Korea", "\uD83C\uDDF0\uD83C\uDDF7", "ko"),
    CountryChoice("SA", "Saudi Arabia", "\uD83C\uDDF8\uD83C\uDDE6", "ar"),
    CountryChoice("CA", "Canada", "\uD83C\uDDE8\uD83C\uDDE6", "en"),
    CountryChoice("AU", "Australia", "\uD83C\uDDE6\uD83C\uDDFA", "en"),
    CountryChoice("PK", "Pakistan", "\uD83C\uDDF5\uD83C\uDDF0", "hi"),
    CountryChoice("BD", "Bangladesh", "\uD83C\uDDE7\uD83C\uDDE9", "bn"),
    CountryChoice("TR", "Turkey", "\uD83C\uDDF9\uD83C\uDDF7", "tr"),
    CountryChoice("GLOBAL", "Global / Other", "\uD83C\uDF10", "en")
)

private val SETUP_LANGUAGES = listOf(
    LanguageChoice("en", "English", "Global & Dual Audio"),
    LanguageChoice("hi", "Hindi", "हिन्दी / Bollywood & Dubs"),
    LanguageChoice("ja", "Japanese", "日本語 / Original Sub"),
    LanguageChoice("id", "Indonesian", "Bahasa Indonesia"),
    LanguageChoice("es", "Spanish", "Español / Latino"),
    LanguageChoice("ar", "Arabic", "العربية"),
    LanguageChoice("pt", "Portuguese", "Português"),
    LanguageChoice("fr", "French", "Français"),
    LanguageChoice("de", "German", "Deutsch"),
    LanguageChoice("ko", "Korean", "한국어 / K-Drama"),
    LanguageChoice("tl", "Tagalog", "Filipino"),
    LanguageChoice("bn", "Bengali", "বাংলা"),
    LanguageChoice("tr", "Turkish", "Türkçe")
)

private val SETUP_INTERESTS = listOf(
    InterestChoice("Anime", "Anime", "Seasonal, Donghua, OVA & Simulcasts", Icons.Default.AutoAwesome),
    InterestChoice("Movies", "Movies", "4K HDR Cinema & Bollywood/Hollywood", Icons.Default.Movie),
    InterestChoice("TV Series", "TV Series", "Shows, K-Drama & Global Series", Icons.Default.Tv),
    InterestChoice("Live TV", "Live TV", "IPTV, Sports & Live Channels", Icons.Default.LiveTv),
    InterestChoice("Manga", "Manga", "Manga, Manhwa & Manhua Readers", Icons.AutoMirrored.Filled.MenuBook),
    InterestChoice("Novels", "Novels", "Light Novels & Web Novels + TTS", Icons.AutoMirrored.Filled.MenuBook),
    InterestChoice("Torrents", "Torrents", "Torrentio / P2P / Debrid Streams", Icons.Default.FolderZip)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZenkaiOnboardingOverlay(
    vm: MainViewModel,
    onOpenFullPluginsSheet: () -> Unit,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalAppColors.current
    val isDark = LocalIsDark.current
    val accent by animateColorAsState(
        targetValue = vm.themeSettings.activePrimary,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "onboarding_accent"
    )
    val accentSecondary by animateColorAsState(
        targetValue = vm.themeSettings.activeSecondary,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "onboarding_accent_secondary"
    )
    val onAccent = contrastOnAccent(accent)

    // Step state (0..5)
    var step by remember { mutableIntStateOf(0) }
    var previousStep by remember { mutableIntStateOf(0) }

    // Step 1: Identity & Country (works cleanly for Guest & Signed-in users)
    var displayName by remember {
        mutableStateOf(vm.userProfile.displayName.takeIf { it.isNotBlank() } ?: "Guest")
    }
    val deviceCountry = remember {
        val iso = Locale.getDefault().country.uppercase()
        SETUP_COUNTRIES.find { it.code == iso } ?: CountryChoice(
            code = iso.ifBlank { "US" },
            name = Locale("", iso.ifBlank { "US" }).displayCountry.ifBlank { "Global" },
            flag = "\uD83C\uDF10",
            defaultLang = Locale.getDefault().language.lowercase().ifBlank { "en" }
        )
    }
    var countryCode by remember {
        mutableStateOf(vm.userCountryCode.ifBlank { deviceCountry.code })
    }
    var countryName by remember {
        mutableStateOf(vm.userCountryName.ifBlank { deviceCountry.name })
    }
    var countryQuery by remember { mutableStateOf("") }

    // Step 2: Languages & Needs
    var primaryLang by remember {
        mutableStateOf(vm.primaryLanguage.ifBlank { Locale.getDefault().language.lowercase().ifBlank { "en" } })
    }
    var secondaryLang by remember {
        mutableStateOf(vm.secondaryLanguage)
    }
    var selectedInterests by remember {
        mutableStateOf(
            vm.userInterests.ifEmpty { setOf("Anime", "Movies", "TV Series", "Manga") }
        )
    }
    var audioMode by remember {
        mutableStateOf(
            context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                .getString("pref_audio", "sub") ?: "sub"
        )
    }
    var animeOnlyMode by remember { mutableStateOf(vm.isAnimeOnlyMode) }

    // Step 4: Servers
    val storageHelper = remember { StorageManager(context) }
    var selectedAnimeServer by remember {
        mutableStateOf(vm.preferredServerId?.takeIf { it.isNotBlank() } ?: "megaplay-direct-sub")
    }
    var selectedMovieServer by remember {
        mutableStateOf(vm.preferredMovieServerId?.takeIf { it.isNotBlank() } ?: "moviebox")
    }
    var selectedMangaSource by remember { mutableStateOf(vm.activeMangaSource.id) }
    var selectedNovelSource by remember { mutableStateOf(vm.activeNovelSource.id) }
    var autoServerEnabled by remember {
        mutableStateOf(storageHelper.isAutoServerEnabled())
    }
    var serverCategoryTab by remember { mutableIntStateOf(0) }

    // Step 5: Repositories & Suggested Extensions
    LaunchedEffect(Unit) { ZenkaiPluginManager.init(context) }
    val syncedRepos by ZenkaiPluginManager.repos.collectAsState()
    val installedExtensions by ZenkaiPluginManager.installedExtensions.collectAsState()
    val externalEntries by ZenkaiPluginManager.externalEntries.collectAsState()
    val isSyncingRepos by ZenkaiPluginManager.isSyncing.collectAsState()

    var repoStatusMsg by remember { mutableStateOf<String?>(null) }
    var busyRepoUrl by remember { mutableStateOf<String?>(null) }
    var busyExtensionKey by remember { mutableStateOf<String?>(null) }
    var customRepoInput by remember { mutableStateOf("") }

    var showDirectorySearch by remember { mutableStateOf(false) }
    var directoryQuery by remember { mutableStateOf("") }
    var directoryLoading by remember { mutableStateOf(false) }
    var directoryResults by remember { mutableStateOf<List<CommunityDirectoryRepo>>(emptyList()) }

    val recommendedRepos = remember(primaryLang, secondaryLang, countryCode, selectedInterests, syncedRepos) {
        ZenkaiPluginManager.getRecommendedRepos(
            primaryLang = primaryLang,
            secondaryLang = secondaryLang,
            countryCode = countryCode,
            interests = selectedInterests
        )
    }
    val suggestedExtensions = remember(primaryLang, secondaryLang, selectedInterests, externalEntries) {
        ZenkaiPluginManager.getSuggestedExtensions(
            primaryLang = primaryLang,
            secondaryLang = secondaryLang,
            interests = selectedInterests,
            limit = 14
        )
    }

    // Dynamic reaction expression override when user interacts with controls
    var reactionOverride by remember { mutableStateOf<ZenkaExpression?>(null) }
    LaunchedEffect(reactionOverride) {
        if (reactionOverride != null) {
            delay(2200)
            reactionOverride = null
        }
    }

    val activeExpression = reactionOverride ?: when (step) {
        0 -> ZenkaExpression.WELCOME
        1 -> ZenkaExpression.CURIOUS
        2 -> ZenkaExpression.EXCITED
        3 -> ZenkaExpression.THINKING
        4 -> ZenkaExpression.GUIDE
        else -> ZenkaExpression.EXCITED
    }

    val safeName = displayName.trim().ifBlank { "Friend" }
    val zenkaSpeech = when (step) {
        0 -> "Hiii $safeName! I'm Zenka, your guide. Tell me what you'd like to be called & where you're tuning in from!"
        1 -> "Ooh, what languages & shows do you love? I'll rank extensions and pick repos specifically for $primaryLang & $countryCode!"
        2 -> "Let's make Zenkai feel yours! Pick Dark or Light, choose your anime palette, and preview it live right here."
        3 -> "Let's explore built-in servers! Pick your favorites across Anime, 4K Movies, Manga & Novels — with smart failover."
        4 -> "Extensions unlock CS3 providers, Stremio addons, Live TV & Torrents! Add top repos for your needs with one tap."
        else -> "You're all set, $safeName! Here's how to search everything across Zenkai & find more repos anytime."
    }

    fun goToStep(next: Int) {
        val clamped = next.coerceIn(0, 5)
        if (step == 0) {
            vm.saveOnboardingIdentity(displayName, countryCode, countryName)
        } else if (step == 1) {
            vm.saveOnboardingLanguagesAndNeeds(
                context = context,
                primaryLang = primaryLang,
                secondaryLang = secondaryLang,
                interests = selectedInterests,
                audioMode = audioMode,
                animeOnly = animeOnlyMode
            )
        } else if (step == 3) {
            vm.saveOnboardingServers(
                context = context,
                animeServerId = selectedAnimeServer,
                movieServerId = selectedMovieServer,
                mangaSourceId = selectedMangaSource,
                novelSourceId = selectedNovelSource,
                autoServer = autoServerEnabled
            )
        }
        previousStep = step
        step = clamped
    }

    fun finishAll() {
        vm.saveOnboardingIdentity(displayName, countryCode, countryName)
        vm.saveOnboardingLanguagesAndNeeds(
            context = context,
            primaryLang = primaryLang,
            secondaryLang = secondaryLang,
            interests = selectedInterests,
            audioMode = audioMode,
            animeOnly = animeOnlyMode
        )
        vm.saveOnboardingServers(
            context = context,
            animeServerId = selectedAnimeServer,
            movieServerId = selectedMovieServer,
            mangaSourceId = selectedMangaSource,
            novelSourceId = selectedNovelSource,
            autoServer = autoServerEnabled
        )
        vm.completeFirstTimeSetup()
        onFinished()
    }

    BackHandler(enabled = true) {
        if (step > 0) goToStep(step - 1) else {
            vm.skipFirstTimeSetup()
            onFinished()
        }
    }

    val baseOpaqueBg = if (isDark) Color(0xFF07080D) else Color(0xFFF4F6FB)
    val surfaceCardColor = if (isDark) Color(0xFF12151F) else Color(0xFFFFFFFF)
    val subtleSurface = if (isDark) Color(0xFF191D2B) else Color(0xFFE9ECF5)
    val borderStrokeColor = if (isDark) Color(0x28FFFFFF) else Color(0x18000000)

    var stageEntered by remember { mutableStateOf(false) }
    var bodyEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        stageEntered = true
        delay(95)
        bodyEntered = true
    }

    val stageNames = remember {
        listOf(
            "IDENTITY",
            "LANGUAGES",
            "THEME & LOOK",
            "SERVERS",
            "EXTENSIONS",
            "EXPLORE ZENKAI"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseOpaqueBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        // Atmospheric theme aura over the opaque canvas (never transparent bleed-through)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.20f else 0.11f),
                            accentSecondary.copy(alpha = if (isDark) 0.08f else 0.04f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp)
        ) {
            // ── TOP BAR: Welcome to Zenkai Setup + Skip setup ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome to Zenkai Setup",
                        color = colors.textPrimary,
                        fontSize = 18.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Step ${step + 1} of 6 • ${stageNames.getOrElse(step) { "" }}",
                        color = accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }

                Text(
                    text = "Skip setup",
                    color = colors.textPrimary.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(subtleSurface)
                        .border(1.dp, borderStrokeColor, RoundedCornerShape(999.dp))
                        .zenkaiFocus(shape = RoundedCornerShape(999.dp))
                        .mochyPress {
                            vm.skipFirstTimeSetup()
                            onFinished()
                        }
                        .padding(horizontal = 15.dp, vertical = 7.dp)
                )
            }

            // ── KEYFRAME ANIMATED STEP INDICATOR ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(6) { idx ->
                    val isCurrent = idx == step
                    val isCompleted = idx < step
                    val barWeight by animateFloatAsState(
                        targetValue = if (isCurrent) 2.4f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "step_weight_$idx"
                    )
                    val barColor by animateColorAsState(
                        targetValue = when {
                            isCurrent -> accent
                            isCompleted -> accent.copy(alpha = 0.65f)
                            else -> borderStrokeColor
                        },
                        animationSpec = tween(320),
                        label = "step_color_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .weight(barWeight)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(barColor)
                            .clickable { goToStep(idx) }
                    )
                }
            }

            // ── CHOREOGRAPHED ZENKA HERO STAGE & DIALOGUE CALLOUT ──
            AnimatedVisibility(
                visible = stageEntered,
                enter = scaleIn(
                    initialScale = 0.88f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(tween(280))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenkaCharacterPortrait(
                        expression = activeExpression,
                        accentColor = accent,
                        size = 112.dp,
                        seamlessEdge = true,
                        showcaseRing = true
                    )

                    // Pointed speech tail connecting Zenka -> dialogue card
                    Canvas(
                        modifier = Modifier
                            .width(10.dp)
                            .height(22.dp)
                    ) {
                        val tailPath = Path().apply {
                            moveTo(size.width, 0f)
                            lineTo(0f, size.height / 2f)
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(path = tailPath, color = surfaceCardColor)
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(surfaceCardColor)
                            .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(20.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(82.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(accent, accentSecondary.takeIf { it != Color.Transparent } ?: accent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 13.dp, vertical = 11.dp)
                        ) {
                            AnimatedContent(
                                targetState = zenkaSpeech,
                                transitionSpec = {
                                    (fadeIn(tween(260)) +
                                        slideInVertically(tween(260)) { it / 6 } +
                                        scaleIn(
                                            initialScale = 0.96f,
                                            animationSpec = keyframes {
                                                durationMillis = 300
                                                0.96f at 0
                                                1.02f at 190
                                                1.0f at 300
                                            }
                                        )).togetherWith(fadeOut(tween(150)))
                                },
                                label = "zenka_dialogue"
                            ) { msg ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "ZENKA • GUIDE",
                                        color = accent,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.1.sp
                                    )
                                    Text(
                                        text = msg,
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── STEP BODY WITH DIRECTIONAL DEPTH & KEYFRAME ANIMATION ──
            AnimatedVisibility(
                visible = bodyEntered,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                enter = slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it / 8 } + fadeIn(tween(300))
            ) {
            AnimatedContent(
                targetState = step,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val forward = targetState >= initialState
                    (fadeIn(tween(280)) +
                        scaleIn(
                            initialScale = 0.95f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) +
                        slideInHorizontally(
                            animationSpec = tween(340, easing = FastOutSlowInEasing)
                        ) { width -> if (forward) width / 4 else -width / 4 })
                        .togetherWith(
                            fadeOut(tween(170)) +
                                scaleOut(targetScale = 0.96f, animationSpec = tween(170)) +
                                slideOutHorizontally(
                                    animationSpec = tween(220)
                                ) { width -> if (forward) -width / 5 else width / 5 }
                        )
                },
                label = "onboarding_step_content"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 6.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        // ═══════════════════════════════════════════════════
                        // STEP 1: IDENTITY & COUNTRY (EVEN FOR GUESTS)
                        // ═══════════════════════════════════════════════════
                        0 -> {
                            SetupSectionHeader(
                                icon = Icons.Default.Person,
                                title = "Choose Your Name",
                                subtitle = "Works even if you browse as a Guest — you can sign in anytime later.",
                                accent = accent
                            )
                            SetupInputBox(
                                value = displayName,
                                onValueChange = { displayName = it },
                                placeholder = "Enter your name or nickname...",
                                leadingIcon = Icons.Default.Person,
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor
                            )

                            SetupSectionHeader(
                                icon = Icons.Default.Public,
                                title = "Select Your Country / Region",
                                subtitle = "Used for language suggestions, regional repositories & release formats.",
                                accent = accent
                            )
                            SetupInputBox(
                                value = countryQuery,
                                onValueChange = { countryQuery = it },
                                placeholder = "Search countries (e.g., India, Japan, USA)...",
                                leadingIcon = Icons.Default.Search,
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor
                            )

                            val filteredCountries = remember(countryQuery) {
                                val q = countryQuery.trim().lowercase()
                                if (q.isBlank()) SETUP_COUNTRIES
                                else SETUP_COUNTRIES.filter {
                                    it.name.lowercase().contains(q) || it.code.lowercase().contains(q)
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                filteredCountries.forEach { cItem ->
                                    val selected = countryCode.equals(cItem.code, ignoreCase = true)
                                    SetupChoiceChip(
                                        selected = selected,
                                        accent = accent,
                                        label = "${cItem.flag}  ${cItem.name}",
                                        onClick = {
                                            countryCode = cItem.code
                                            countryName = cItem.name
                                            if (primaryLang == "en" && cItem.defaultLang != "en") {
                                                primaryLang = cItem.defaultLang
                                                secondaryLang = "en"
                                            }
                                            reactionOverride = ZenkaExpression.EXCITED
                                        }
                                    )
                                }
                            }
                        }

                        // ═══════════════════════════════════════════════════
                        // STEP 2: PRIMARY/SECONDARY LANGUAGES & NEEDS
                        // ═══════════════════════════════════════════════════
                        1 -> {
                            SetupSectionHeader(
                                icon = Icons.Default.Translate,
                                title = "Primary Language",
                                subtitle = "Prioritizes matching extensions, audio tracks & subtitles first.",
                                accent = accent
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SETUP_LANGUAGES.forEach { lang ->
                                    SetupChoiceChip(
                                        selected = primaryLang == lang.code,
                                        accent = accent,
                                        label = lang.label,
                                        subLabel = lang.nativeHint,
                                        onClick = {
                                            primaryLang = lang.code
                                            if (secondaryLang == lang.code) secondaryLang = ""
                                            reactionOverride = ZenkaExpression.EXCITED
                                        }
                                    )
                                }
                            }

                            SetupSectionHeader(
                                icon = Icons.Default.Language,
                                title = "Secondary Language (Optional)",
                                subtitle = "Great for bilingual libraries (e.g. English + Hindi or English + Japanese).",
                                accent = accent
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SetupChoiceChip(
                                    selected = secondaryLang.isBlank(),
                                    accent = accent,
                                    label = "None",
                                    onClick = { secondaryLang = "" }
                                )
                                SETUP_LANGUAGES.filter { it.code != primaryLang }.forEach { lang ->
                                    SetupChoiceChip(
                                        selected = secondaryLang == lang.code,
                                        accent = accent,
                                        label = lang.label,
                                        onClick = { secondaryLang = lang.code }
                                    )
                                }
                            }

                            SetupSectionHeader(
                                icon = Icons.Default.Explore,
                                title = "What Are You Looking For?",
                                subtitle = "Pick everything you enjoy — Zenka tailors repo & extension suggestions to these needs.",
                                accent = accent
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SETUP_INTERESTS.forEach { item ->
                                    val checked = item.id in selectedInterests
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (checked) accent.copy(alpha = 0.14f) else surfaceCardColor)
                                            .border(
                                                1.dp,
                                                if (checked) accent.copy(alpha = 0.65f) else borderStrokeColor,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .zenkaiFocus(shape = RoundedCornerShape(14.dp))
                                            .mochyPress {
                                                selectedInterests = if (checked && selectedInterests.size > 1) {
                                                    selectedInterests - item.id
                                                } else {
                                                    selectedInterests + item.id
                                                }
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = if (checked) accent else colors.textSecondary,
                                            modifier = Modifier.size(21.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.label,
                                                color = colors.textPrimary,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = item.desc,
                                                color = colors.textSecondary,
                                                fontSize = 12.sp
                                            )
                                        }
                                        if (checked) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Selected",
                                                tint = accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            SetupSectionHeader(
                                icon = Icons.Default.Subtitles,
                                title = "Default Audio & Mode",
                                subtitle = "Switchable anytime in player or Profile -> Settings.",
                                accent = accent
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SetupChoiceChip(
                                    selected = audioMode == "sub",
                                    accent = accent,
                                    label = "Subbed (SUB)",
                                    onClick = { audioMode = "sub" }
                                )
                                SetupChoiceChip(
                                    selected = audioMode == "dub",
                                    accent = accent,
                                    label = "Dubbed (DUB)",
                                    onClick = { audioMode = "dub" }
                                )
                            }
                            SetupToggleRow(
                                icon = Icons.Default.AutoAwesome,
                                title = "Anime-Only Focused Mode",
                                subtitle = "Hides non-anime clutter across home & search hubs.",
                                checked = animeOnlyMode,
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor,
                                onCheckedChange = { animeOnlyMode = it }
                            )
                        }

                        // ═══════════════════════════════════════════════════
                        // STEP 3: THEME & APP CUSTOMIZATION
                        // ═══════════════════════════════════════════════════
                        2 -> {
                            SetupSectionHeader(
                                icon = Icons.Default.Palette,
                                title = "Appearance Mode",
                                subtitle = "Watch Zenkai's interface update live as you tap.",
                                accent = accent
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val modes = listOf(
                                    Triple(ThemeMode.DARK, "Dark", Icons.Default.DarkMode),
                                    Triple(ThemeMode.LIGHT, "Light", Icons.Default.LightMode),
                                    Triple(ThemeMode.SYSTEM, "System", Icons.Default.PhoneAndroid)
                                )
                                modes.forEach { (mode, label, icon) ->
                                    val selected = vm.themeSettings.mode == mode
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) accent.copy(alpha = 0.16f) else surfaceCardColor)
                                            .border(
                                                1.dp,
                                                if (selected) accent else borderStrokeColor,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable {
                                                vm.setThemeMode(mode)
                                                reactionOverride = ZenkaExpression.EXCITED
                                            }
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) accent else colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            color = colors.textPrimary,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            SetupSectionHeader(
                                icon = Icons.Default.AutoAwesome,
                                title = "Theme Color & Custom Combinations",
                                subtitle = "Pick an anime preset or craft your own primary + secondary color combo.",
                                accent = accent
                            )
                            ZenkaiThemeColorPicker(
                                settings = vm.themeSettings,
                                onSelectPreset = { themeOption ->
                                    vm.setTheme(themeOption)
                                    reactionOverride = ZenkaExpression.EXCITED
                                },
                                onSelectCustomColors = { primary, secondary ->
                                    vm.setCustomThemeColors(primary, secondary)
                                    reactionOverride = ZenkaExpression.EXCITED
                                }
                            )

                            SetupSectionHeader(
                                icon = Icons.Default.Settings,
                                title = "Display & Playback Comfort",
                                subtitle = "Fine-tune glass surfaces, refresh rate & binge automation.",
                                accent = accent
                            )
                            SetupToggleRow(
                                icon = Icons.Default.AutoAwesome,
                                title = "Glassmorphism Surfaces",
                                subtitle = "Translucent frosted cards & backdrop blurs.",
                                checked = vm.themeSettings.isGlassmorphismEnabled,
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor,
                                onCheckedChange = { vm.setGlassmorphism(it) }
                            )
                            SetupToggleRow(
                                icon = Icons.Default.PlayArrow,
                                title = "Auto-Play Next Episode",
                                subtitle = "Seamlessly queue up the next episode.",
                                checked = vm.isAutoPlayNext,
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor,
                                onCheckedChange = { vm.setAutoPlayNext(it) }
                            )
                            SetupToggleRow(
                                icon = Icons.Default.Bolt,
                                title = "Auto-Skip Intros & Outros",
                                subtitle = "Jump straight into the episode action automatically.",
                                checked = vm.isAutoSkipIntroOutro,
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor,
                                onCheckedChange = { vm.setAutoSkipIntroOutro(it) }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Speed,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Refresh Rate",
                                        color = colors.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(60, 90, 120).forEach { hz ->
                                        SetupChoiceChip(
                                            selected = vm.themeSettings.preferredRefreshRate == hz,
                                            accent = accent,
                                            label = "${hz}Hz",
                                            onClick = { vm.setPreferredRefreshRate(hz) }
                                        )
                                    }
                                }
                            }
                        }

                        // ═══════════════════════════════════════════════════
                        // STEP 4: EXPLORE & SELECT PREFERRED SERVERS
                        // ═══════════════════════════════════════════════════
                        3 -> {
                            SetupSectionHeader(
                                icon = Icons.Default.Dns,
                                title = "Explore & Choose Preferred Servers",
                                subtitle = "Browse Zenkai's built-in servers and pick your go-to defaults.",
                                accent = accent
                            )

                            val serverTabs = listOf("Anime", "Movies & 4K", "Manga", "Novels")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                serverTabs.forEachIndexed { idx, label ->
                                    SetupChoiceChip(
                                        selected = serverCategoryTab == idx,
                                        accent = accent,
                                        label = label,
                                        onClick = { serverCategoryTab = idx }
                                    )
                                }
                            }

                            SetupToggleRow(
                                icon = Icons.Default.Bolt,
                                title = "Smart Auto-Server Failover",
                                subtitle = "Automatically switches to the fastest backup if a server stalls.",
                                checked = autoServerEnabled,
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor,
                                onCheckedChange = { autoServerEnabled = it }
                            )

                            when (serverCategoryTab) {
                                0 -> {
                                    val animeServers = remember {
                                        ALL_PROVIDERS.ifEmpty { DEFAULT_STATIC_PROVIDERS }.distinctBy { it.name }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        animeServers.forEach { srv ->
                                            val chosen = selectedAnimeServer.equals(srv.id, ignoreCase = true) ||
                                                (selectedAnimeServer.contains(srv.name, ignoreCase = true))
                                            ServerExploreCard(
                                                title = srv.name,
                                                subtitle = srv.pattern.removePrefix("https://").substringBefore("/"),
                                                tags = buildList {
                                                    add(srv.serverBadge)
                                                    if (srv.isMultiAudio) add("Multi-Audio")
                                                    if (srv.isDirectStream) add("Direct HLS")
                                                },
                                                selected = chosen,
                                                accent = accent,
                                                cardColor = surfaceCardColor,
                                                borderColor = borderStrokeColor,
                                                onClick = {
                                                    selectedAnimeServer = srv.id
                                                    reactionOverride = ZenkaExpression.EXCITED
                                                }
                                            )
                                        }
                                    }
                                }

                                1 -> {
                                    val movieServers = remember {
                                        MovieRepository.getMovieServers(
                                            id = 0,
                                            type = "movie",
                                            includeExtensions = false
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        movieServers.forEach { srv ->
                                            val chosen = selectedMovieServer.equals(srv.id, ignoreCase = true)
                                            ServerExploreCard(
                                                title = srv.label,
                                                subtitle = if (srv.isDirect) "Direct High-Speed Extractor" else "Adaptive Multi-Source Embed",
                                                tags = srv.tags,
                                                selected = chosen,
                                                accent = accent,
                                                cardColor = surfaceCardColor,
                                                borderColor = borderStrokeColor,
                                                onClick = {
                                                    selectedMovieServer = srv.id
                                                    reactionOverride = ZenkaExpression.EXCITED
                                                }
                                            )
                                        }
                                    }
                                }

                                2 -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MangaSource.entries.forEach { src ->
                                            ServerExploreCard(
                                                title = src.displayName,
                                                subtitle = src.baseUrl.removePrefix("https://"),
                                                tags = listOfNotNull(src.badge, "Built-in"),
                                                selected = selectedMangaSource == src.id,
                                                accent = accent,
                                                cardColor = surfaceCardColor,
                                                borderColor = borderStrokeColor,
                                                onClick = {
                                                    selectedMangaSource = src.id
                                                    reactionOverride = ZenkaExpression.EXCITED
                                                }
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NovelSource.entries.forEach { src ->
                                            ServerExploreCard(
                                                title = src.displayName,
                                                subtitle = src.baseUrl.removePrefix("https://"),
                                                tags = buildList {
                                                    src.badge?.let { add(it) }
                                                    if (src.isLightNovelFocused) add("Light Novels")
                                                },
                                                selected = selectedNovelSource == src.id,
                                                accent = accent,
                                                cardColor = surfaceCardColor,
                                                borderColor = borderStrokeColor,
                                                onClick = {
                                                    selectedNovelSource = src.id
                                                    reactionOverride = ZenkaExpression.EXCITED
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // ═══════════════════════════════════════════════════
                        // STEP 5: EXTENSIONS, TOP REPOS & REPO FINDER
                        // ═══════════════════════════════════════════════════
                        4 -> {
                            SetupSectionHeader(
                                icon = Icons.Default.Extension,
                                title = "Meet Extensions & Repositories",
                                subtitle = "Extensions add new catalogs & streams (CloudStream .cs3, Stremio addons, Live TV, Torrents & .js sources). Repositories bundle many extensions cleanly.",
                                accent = accent
                            )

                            AnimatedVisibility(visible = repoStatusMsg != null) {
                                repoStatusMsg?.let { status ->
                                    Text(
                                        text = status,
                                        color = accent,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(accent.copy(alpha = 0.12f))
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Text(
                                text = "TOP RECOMMENDED REPOS FOR YOUR PROFILE",
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                recommendedRepos.take(6).forEach { repo ->
                                    val alreadyAdded = syncedRepos.any {
                                        it.url.equals(repo.url, ignoreCase = true) ||
                                            it.name.equals(repo.name, ignoreCase = true)
                                    }
                                    val syncedMatch = syncedRepos.find { it.url.equals(repo.url, ignoreCase = true) }
                                    val isAddingThis = busyRepoUrl == repo.url

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(surfaceCardColor)
                                            .border(
                                                1.dp,
                                                if (alreadyAdded) accent.copy(alpha = 0.55f) else borderStrokeColor,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = repo.name,
                                                    color = colors.textPrimary,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Text(
                                                    text = repo.badge,
                                                    color = accent,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = repo.description,
                                                color = colors.textSecondary,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp
                                            )
                                            val metaLine = buildString {
                                                if (repo.shortcode.isNotBlank()) append("Shortcode: ${repo.shortcode}")
                                                if (syncedMatch != null && syncedMatch.discoveredCount > 0) {
                                                    if (isNotEmpty()) append(" • ")
                                                    append("${syncedMatch.discoveredCount} extensions")
                                                }
                                            }
                                            if (metaLine.isNotBlank()) {
                                                Spacer(Modifier.height(3.dp))
                                                Text(metaLine, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (alreadyAdded) accent.copy(alpha = 0.16f) else accent)
                                                .border(
                                                    1.dp,
                                                    if (alreadyAdded) accent.copy(alpha = 0.48f) else Color.Transparent,
                                                    RoundedCornerShape(999.dp)
                                                )
                                                .clickable(enabled = !isAddingThis) {
                                                    scope.launch {
                                                        busyRepoUrl = repo.url
                                                        val res = ZenkaiPluginManager.addAndSyncRepository(context, repo.url, repo.name)
                                                        busyRepoUrl = null
                                                        repoStatusMsg = res.fold(
                                                            onSuccess = {
                                                                reactionOverride = ZenkaExpression.EXCITED
                                                                "Synced ${repo.name} (${it.discoveredCount} extensions ready)"
                                                            },
                                                            onFailure = { "Could not sync ${repo.name}: ${it.message}" }
                                                        )
                                                    }
                                                }
                                                .padding(horizontal = 13.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            if (isAddingThis) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp,
                                                    color = onAccent
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (alreadyAdded) Icons.Default.Check else Icons.Default.Add,
                                                    contentDescription = null,
                                                    tint = if (alreadyAdded) accent else onAccent,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            Text(
                                                text = if (isAddingThis) "Syncing" else if (alreadyAdded) "Added" else "Add",
                                                color = if (alreadyAdded) accent else onAccent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            // Suggested extensions extracted from synced repos, ranked to user's needs
                            if (suggestedExtensions.isNotEmpty()) {
                                Text(
                                    text = "SUGGESTED EXTENSIONS TO INSTALL (${suggestedExtensions.size})",
                                    color = accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    suggestedExtensions.take(8).forEach { ext ->
                                        val isInstalled = installedExtensions.any {
                                            it.name.equals(ext.name, ignoreCase = true) ||
                                                it.id.contains(ext.internalName, ignoreCase = true)
                                        }
                                        val isBusy = busyExtensionKey == ext.internalName
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(surfaceCardColor)
                                                .border(1.dp, borderStrokeColor, RoundedCornerShape(14.dp))
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Extension,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = ext.name,
                                                    color = colors.textPrimary,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val meta = listOfNotNull(
                                                    ext.lang.takeIf { it.isNotBlank() }?.uppercase(),
                                                    ext.repoName.takeIf { it.isNotBlank() },
                                                    ext.tvTypes.take(2).joinToString(", ").takeIf { it.isNotBlank() }
                                                ).joinToString(" • ")
                                                if (meta.isNotBlank()) {
                                                    Text(meta, color = colors.textSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(if (isInstalled) accent.copy(alpha = 0.16f) else subtleSurface)
                                                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                                    .clickable(enabled = !isBusy && !isInstalled) {
                                                        scope.launch {
                                                            busyExtensionKey = ext.internalName
                                                            val res = ZenkaiPluginManager.installCatalogEntry(context, ext)
                                                            busyExtensionKey = null
                                                            repoStatusMsg = res.fold(
                                                                onSuccess = { "Installed ${ext.name}!" },
                                                                onFailure = { "Install failed: ${it.message}" }
                                                            )
                                                        }
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isBusy) {
                                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = accent)
                                                } else {
                                                    Icon(
                                                        imageVector = if (isInstalled) Icons.Default.Check else Icons.Default.Download,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                Text(
                                                    text = if (isInstalled) "Installed" else if (isBusy) "..." else "Install",
                                                    color = accent,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Add custom Repo URL / Shortcode + Search Community Directory
                            SetupSectionHeader(
                                icon = Icons.Default.Search,
                                title = "Add Any Repo or Explore Community Directory",
                                subtitle = "Paste a repo URL, Stremio manifest, or shortcode (phisher, csx, megarepo, torrentio) — or search the live community directory.",
                                accent = accent
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SetupInputBox(
                                        value = customRepoInput,
                                        onValueChange = { customRepoInput = it },
                                        placeholder = "Shortcode or https://.../repo.json",
                                        leadingIcon = Icons.Default.Search,
                                        accent = accent,
                                        cardColor = surfaceCardColor,
                                        borderColor = borderStrokeColor
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(accent)
                                        .clickable(enabled = customRepoInput.isNotBlank() && !isSyncingRepos) {
                                            val target = customRepoInput.trim()
                                            scope.launch {
                                                repoStatusMsg = "Adding & syncing $target..."
                                                val res = ZenkaiPluginManager.addAndSyncRepository(context, target)
                                                repoStatusMsg = res.fold(
                                                    onSuccess = {
                                                        customRepoInput = ""
                                                        "Added ${it.name} (${it.discoveredCount} extensions)!"
                                                    },
                                                    onFailure = { "Failed: ${it.message}" }
                                                )
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Add", color = onAccent, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(subtleSurface)
                                    .border(1.dp, borderStrokeColor, RoundedCornerShape(14.dp))
                                    .clickable {
                                        showDirectorySearch = !showDirectorySearch
                                        if (showDirectorySearch && directoryResults.isEmpty()) {
                                            scope.launch {
                                                directoryLoading = true
                                                directoryResults = ZenkaiPluginManager.searchCommunityReposDirectory(directoryQuery)
                                                directoryLoading = false
                                            }
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Public,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (showDirectorySearch) "Hide Community Repo Directory" else "Browse Community Repos (cs-repos)",
                                        color = colors.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    imageVector = if (showDirectorySearch) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            AnimatedVisibility(
                                visible = showDirectorySearch,
                                enter = expandVertically(tween(260)) + fadeIn(),
                                exit = shrinkVertically(tween(200)) + fadeOut()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SetupInputBox(
                                        value = directoryQuery,
                                        onValueChange = { q ->
                                            directoryQuery = q
                                            scope.launch {
                                                directoryLoading = true
                                                directoryResults = ZenkaiPluginManager.searchCommunityReposDirectory(q)
                                                directoryLoading = false
                                            }
                                        },
                                        placeholder = "Filter community repos by name or language...",
                                        leadingIcon = Icons.Default.Search,
                                        accent = accent,
                                        cardColor = surfaceCardColor,
                                        borderColor = borderStrokeColor
                                    )
                                    if (directoryLoading) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Loading community repos...", color = colors.textSecondary, fontSize = 12.5.sp)
                                        }
                                    } else {
                                        directoryResults.take(12).forEach { dirRepo ->
                                            val added = syncedRepos.any { it.url.equals(dirRepo.url, ignoreCase = true) }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(surfaceCardColor)
                                                    .border(1.dp, borderStrokeColor, RoundedCornerShape(14.dp))
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                        Text(dirRepo.name, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        if (dirRepo.verified) {
                                                            Icon(Icons.Default.Verified, contentDescription = "Verified", tint = accent, modifier = Modifier.size(14.dp))
                                                        }
                                                    }
                                                    Text(dirRepo.url, color = colors.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                Text(
                                                    text = if (added) "Added" else "Add",
                                                    color = if (added) colors.textSecondary else accent,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .clickable(enabled = !added) {
                                                            scope.launch {
                                                                val res = ZenkaiPluginManager.addAndSyncRepository(context, dirRepo.url, dirRepo.name)
                                                                repoStatusMsg = res.fold(
                                                                    onSuccess = { "Synced ${dirRepo.name} (${it.discoveredCount} items)" },
                                                                    onFailure = { "Sync failed: ${it.message}" }
                                                                )
                                                            }
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ═══════════════════════════════════════════════════
                        // STEP 6: WHERE TO SEARCH ALL & QUICK APP TOUR
                        // ═══════════════════════════════════════════════════
                        else -> {
                            Image(
                                painter = painterResource(id = R.drawable.zenka_banner_cat),
                                contentDescription = "Zenka and Z-Cat ready to explore",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(126.dp)
                                    .clip(RoundedCornerShape(20.dp))
                            )

                            TourTipCard(
                                icon = Icons.Default.Search,
                                title = "Where to Search Everything",
                                description = "Use the Search / Discover tab to search Anime, Movies, Series, Manga & Novels together — or open Browse -> Extensions to search across every installed extension catalog at once!",
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor
                            )

                            TourTipCard(
                                icon = Icons.Default.Extension,
                                title = "How to Find & Add Repositories Anytime",
                                description = "Go to Profile -> Plugins & Extensions (or tap the Extensions pill inside Browse). Enter shortcodes like 'phisher', 'csx', 'megarepo', 'torrentio', or open 'Browse Community Repos'.",
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor,
                                actionLabel = "Open Full Extensions Hub",
                                onActionClick = {
                                    finishAll()
                                    onOpenFullPluginsSheet()
                                }
                            )

                            TourTipCard(
                                icon = Icons.Default.Dns,
                                title = "Instant Multi-Server & Offline Downloads",
                                description = "If a stream buffers, tap Servers right inside the player to switch mirrors instantly or cast. Save Anime, Movies, Manga & Novels offline under Downloads!",
                                accent = accent,
                                cardColor = surfaceCardColor,
                                borderColor = borderStrokeColor
                            )
                        }
                    }
                }
            }
            } // end AnimatedVisibility(bodyEntered)

            // ── BOTTOM NAVIGATION BAR ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(subtleSurface)
                            .border(1.dp, borderStrokeColor, RoundedCornerShape(999.dp))
                            .zenkaiFocus(shape = RoundedCornerShape(999.dp))
                            .mochyPress { goToStep(step - 1) }
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Back",
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.horizontalGradient(listOf(accent, accentSecondary.takeIf { it != Color.Transparent } ?: accent)))
                        .zenkaiFocus(shape = RoundedCornerShape(999.dp))
                        .mochyPress {
                            if (step < 5) goToStep(step + 1) else finishAll()
                        }
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (step < 5) "Continue" else "Start Exploring Zenkai",
                        color = onAccent,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = if (step < 5) Icons.AutoMirrored.Filled.ArrowForward else Icons.Default.Check,
                        contentDescription = null,
                        tint = onAccent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color
) {
    val colors = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Clean bare tinted icon without unnecessary box wrapper
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 12.5.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun SetupInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    accent: Color,
    cardColor: Color,
    borderColor: Color
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .border(1.dp, if (value.isNotBlank()) accent.copy(alpha = 0.5f) else borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = colors.textMuted,
                    fontSize = 14.sp
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = colors.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Clear",
                tint = colors.textMuted,
                modifier = Modifier
                    .size(17.dp)
                    .clickable { onValueChange("") }
            )
        }
    }
}

@Composable
private fun SetupChoiceChip(
    selected: Boolean,
    accent: Color,
    label: String,
    subLabel: String? = null,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val isDark = LocalIsDark.current
    val bg = if (selected) accent.copy(alpha = 0.16f) else if (isDark) Color(0xFF10121A) else Color.White
    val stroke = if (selected) accent else if (isDark) Color(0x20FFFFFF) else Color(0x16000000)

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, stroke, RoundedCornerShape(14.dp))
            .zenkaiFocus(shape = RoundedCornerShape(14.dp))
            .mochyPress(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) accent else colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
        if (!subLabel.isNullOrBlank()) {
            Text(
                text = subLabel,
                color = colors.textSecondary,
                fontSize = 10.5.sp
            )
        }
    }
}

@Composable
private fun SetupToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    cardColor: Color,
    borderColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) accent else colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = contrastOnAccent(accent),
                checkedTrackColor = accent
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServerExploreCard(
    title: String,
    subtitle: String,
    tags: List<String>,
    selected: Boolean,
    accent: Color,
    cardColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else cardColor)
            .border(1.dp, if (selected) accent else borderColor, RoundedCornerShape(14.dp))
            .zenkaiFocus(shape = RoundedCornerShape(14.dp))
            .mochyPress(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Dns,
            contentDescription = null,
            tint = if (selected) accent else colors.textSecondary,
            modifier = Modifier.size(19.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 11.5.sp
            )
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tags.forEach { tag ->
                        Text(
                            text = tag,
                            color = if (selected) accent else colors.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) accent.copy(alpha = 0.16f) else Color(0x14FFFFFF))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected server",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TourTipCard(
    icon: ImageVector,
    title: String,
    description: String,
    accent: Color,
    cardColor: Color,
    borderColor: Color,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = description,
            color = colors.textSecondary,
            fontSize = 12.5.sp,
            lineHeight = 18.sp
        )
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                color = accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clickable(onClick = onActionClick)
            )
        }
    }
}
