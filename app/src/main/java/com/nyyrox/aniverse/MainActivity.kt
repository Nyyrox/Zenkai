package com.nyyrox.aniverse

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.min
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.player.PlayerGesturePlugin
import com.nyyrox.aniverse.util.DisplayRefreshRateManager
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.auth
import com.nyyrox.aniverse.data.supabase.SupabaseManager

import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.nyyrox.aniverse.notifications.ZenkaiNotificationHelper
import android.app.PictureInPictureParams
import android.util.Rational
import android.content.res.Configuration
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.nyyrox.aniverse.data.discord.DiscordAccountManager

class MainActivity : androidx.fragment.app.FragmentActivity() {
    companion object {
        /**
         * The UI is laid out as if the phone's shorter screen side were exactly this many dp wide, on every device.
         * Every dp / sp value then takes the same share of the screen everywhere (phones, tablets, big or small
         * "Display size"), and the system "Font size" setting no longer resizes text.
         * Bigger number = everything smaller. 411 matches a standard Pixel-class phone.
         */
        const val DESIGN_SHORT_SIDE_DP = 411f

        val isInPipMode = mutableStateOf(false)
        var isPlayerActive: Boolean = false

        fun enterPip(activity: ComponentActivity, rational: Rational = Rational(16, 9)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    val builder = PictureInPictureParams.Builder()
                        .setAspectRatio(clampRational(rational))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        builder.setAutoEnterEnabled(isPlayerActive)
                        builder.setSeamlessResizeEnabled(true)
                    }
                    activity.enterPictureInPictureMode(builder.build())
                } catch (_: Exception) {}
            }
        }

        fun updatePipParams(activity: ComponentActivity, isPlaying: Boolean, rational: Rational = Rational(16, 9)) {
            isPlayerActive = isPlaying
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try {
                    val params = PictureInPictureParams.Builder()
                        .setAutoEnterEnabled(isPlaying)
                        .setAspectRatio(clampRational(rational))
                        .setSeamlessResizeEnabled(true)
                        .build()
                    activity.setPictureInPictureParams(params)
                } catch (_: Exception) {}
            }
        }

        fun clampRational(r: Rational): Rational {
            val f = r.toFloat()
            return when {
                f < 0.41841f -> Rational(100, 239)
                f > 2.39f -> Rational(239, 100)
                else -> r
            }
        }
    }

    private val deepLinkUriState = mutableStateOf<String?>(null)

    private val powerSaveReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (PowerManager.ACTION_POWER_SAVE_MODE_CHANGED == intent?.action) {
                applyConfiguredRefreshRate()
            }
        }
    }

    private fun applyConfiguredRefreshRate() {
        try {
            val settings = StorageManager(this).getThemeSettings()
            DisplayRefreshRateManager.applyRefreshRate(
                this,
                settings.preferredRefreshRate,
                settings.isPowerSavingEnabled
            )
        } catch (_: Throwable) {}
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.nyyrox.aniverse.util.ZenkaiLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        try {
            System.setProperty("java.net.preferIPv4Stack", "true")
            System.setProperty("java.net.preferIPv6Addresses", "false")
        } catch (_: Throwable) {}
    // Install splash screen before super.onCreate per Android docs
    val splashScreen = installSplashScreen()
    var keepSplash = true
    splashScreen.setKeepOnScreenCondition { keepSplash }
    super.onCreate(savedInstanceState)
    com.nyyrox.aniverse.util.ZenkaiLocaleManager.init(this)
    com.lagradost.cloudstream3.CommonActivity.setActivity(this)
    com.lagradost.cloudstream3.initClient(applicationContext)
    com.nyyrox.aniverse.data.supabase.SupabaseManager.init(this)
    com.nyyrox.aniverse.party.WatchRoomRepository.init(this, com.nyyrox.aniverse.party.AniverseSupabaseConfig)
    window.decorView.postDelayed({ keepSplash = false }, 250)
    enableEdgeToEdge()
    WindowCompat.setDecorFitsSystemWindows(window, false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }
    applyConfiguredRefreshRate()

    if (com.styropyr0.prismal.isAGSLShaderSupported()) {
        com.styropyr0.prismal.internal.PrismalAgslAssets.bind(applicationContext.assets)
    }

    // Initialize notification channel and request POST_NOTIFICATIONS on Android 13+
    ZenkaiNotificationHelper.createNotificationChannel(this)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }

        try {
            registerReceiver(
                powerSaveReceiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            )
        } catch (_: Throwable) {}

        // Attach context & start in-app Wi-Fi / LAN & Chromecast HTTP stream proxy server
        com.nyyrox.aniverse.player.StreamProxyServer.attachContext(applicationContext)
        com.nyyrox.aniverse.player.StreamProxyServer.start()

        // Initialize AniBridge v3 Mapping Engine
        com.nyyrox.aniverse.data.mapping.AniBridgeResolver.init(this)



        // Initialize Anime Mapping from Zenkai Web GitHub

        com.nyyrox.aniverse.data.mapping.AnimeMappingRepository.init(this)

        // Initialize Discord Integration & Credentials
        com.nyyrox.aniverse.data.discord.DiscordAccountManager.init(this)
        val discordStorage = StorageManager(this)
        val currentSecret = discordStorage.getDiscordClientSecret()
        if (currentSecret == "NG0kTg9VtNGR1eshydrVRdynBvxO_hv0" || currentSecret.isBlank()) {
            discordStorage.saveDiscordClientSecret(com.nyyrox.aniverse.data.discord.DiscordConfig.CLIENT_SECRET)
        }
        com.nyyrox.aniverse.data.discord.DiscordConfig.CLIENT_ID = discordStorage.getDiscordClientId()
        com.nyyrox.aniverse.data.discord.DiscordConfig.CLIENT_SECRET = discordStorage.getDiscordClientSecret()

        handleDiscordDeepLink(intent?.data)

        try {
            val imageOkHttpClient = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    val requestBuilder = request.newBuilder()
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                    val host = request.url.host.lowercase()
                    when {
                        host.contains("mangadex") -> {
                            requestBuilder.header("Referer", "https://mangadex.org/")
                            requestBuilder.header("Origin", "https://mangadex.org")
                            requestBuilder.header("Sec-Fetch-Dest", "image")
                            requestBuilder.header("Sec-Fetch-Mode", "no-cors")
                            requestBuilder.header("Sec-Fetch-Site", "cross-site")
                        }
                        host.contains("comick") || host.contains("meo") -> {
                            requestBuilder.header("Referer", "https://comick.art/")
                            requestBuilder.header("Origin", "https://comick.art")
                        }
                        host.contains("asura") -> {
                            requestBuilder.header("Referer", "https://asuracomic.net/")
                            requestBuilder.header("Origin", "https://asuracomic.net")
                        }
                        host.contains("weebcentral") || host.contains("compsci88") -> {
                            requestBuilder.header("Referer", "https://weebcentral.com/")
                            requestBuilder.header("Origin", "https://weebcentral.com")
                        }
                        host.contains("mfcdn") || host.contains("mangafire") -> {
                            requestBuilder.header("Referer", "https://mangafire.to/")
                            requestBuilder.header("Origin", "https://mangafire.to")
                        }
                    }
                    chain.proceed(requestBuilder.build())
                }
                .build()

            SingletonImageLoader.setSafe { context ->
                ImageLoader.Builder(context)
                    .components {
                        add(OkHttpNetworkFetcherFactory(callFactory = { imageOkHttpClient }))
                        if (Build.VERSION.SDK_INT >= 28) {
                            add(coil3.gif.AnimatedImageDecoder.Factory())
                        } else {
                            add(coil3.gif.GifDecoder.Factory())
                        }
                    }
                    .build()
            }
        } catch (_: Exception) {
            // Safe fallback if already initialized
        }

        val initialAction = intent?.getStringExtra("action")
        val initialAnimeId = intent?.getIntExtra("anime_id", -1) ?: -1
        val initialEpisode = intent?.getIntExtra("episode", -1) ?: -1
        val initialActionUrl = intent?.getStringExtra("action_url")
        val initialRouteExtra = intent?.getStringExtra("route")
        val initialPartnerId = intent?.getStringExtra("partner_user_id") ?: intent?.getStringExtra("target_id")

        // Check if we should launch ProfileActivity (React WebView)
        val shouldLaunchProfile = when {
            initialRouteExtra == "profile" -> true
            intent?.dataString?.startsWith("zenkai://profile") == true -> true
            intent?.dataString?.startsWith("aniverse://profile") == true -> true
            else -> false
        }

        if (shouldLaunchProfile) {
            launchProfileActivity(intent!!)
            return
        }

        deepLinkUriState.value = if (initialAction == "PLAY_OFFLINE" && initialAnimeId > 0 && initialEpisode > 0) {
            "player:$initialAnimeId:$initialEpisode:"
        } else if (!initialActionUrl.isNullOrBlank()) {
            initialActionUrl
        } else if (!initialRouteExtra.isNullOrBlank()) {
            if ((initialRouteExtra == "direct_chat" || initialRouteExtra == "dm") && !initialPartnerId.isNullOrBlank()) {
                "zenkai://direct_chat/$initialPartnerId"
            } else if (initialRouteExtra == "notifications" && !intent?.getStringExtra("notification_id").isNullOrBlank()) {
                "zenkai://notifications:${intent?.getStringExtra("notification_id")}"
            } else {
                "zenkai://$initialRouteExtra"
            }
        } else intent?.dataString
        try {
            intent?.let { SupabaseManager.client.handleDeeplinks(it) }
        } catch (_: Throwable) {}

        setContent {
            val systemDensity = LocalDensity.current
            val config = LocalConfiguration.current
            val inPip = isInPipMode.value
            val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
            val isTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
            val isTablet = config.screenWidthDp >= 600

            val fixedDensity = remember(systemDensity.density, config.screenWidthDp, config.screenHeightDp, inPip, isTv, isTablet) {
                if (inPip || isTv || isTablet) {
                    systemDensity
                } else {
                    // Shorter side stays the same when rotating on phones
                    val shortPx = min(config.screenWidthDp, config.screenHeightDp) * systemDensity.density
                    Density(density = shortPx / DESIGN_SHORT_SIDE_DP, fontScale = 1f)
                }
            }
            CompositionLocalProvider(LocalDensity provides fixedDensity) {
                val showNewYearSplash = androidx.compose.runtime.saveable.rememberSaveable {
                    mutableStateOf(true)
                }
                Box(Modifier.fillMaxSize()) {
                    App(deepLinkUri = deepLinkUriState.value)
                    com.nyyrox.aniverse.player.MiniPlayerHost()
                    if (showNewYearSplash.value) {
                        com.nyyrox.aniverse.ui.components.NewYearSplash {
                            showNewYearSplash.value = false
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        val action = intent.getStringExtra("action")
        val animeId = intent.getIntExtra("anime_id", -1)
        val episode = intent.getIntExtra("episode", -1)
        val actionUrlExtra = intent.getStringExtra("action_url")
        val routeExtra = intent.getStringExtra("route")
        val partnerId = intent.getStringExtra("partner_user_id") ?: intent.getStringExtra("target_id")

        // Check if we should launch ProfileActivity (React WebView)
        val shouldLaunchProfile = when {
            routeExtra == "profile" -> true
            intent.dataString?.startsWith("zenkai://profile") == true -> true
            intent.dataString?.startsWith("aniverse://profile") == true -> true
            else -> false
        }

        if (shouldLaunchProfile) {
            launchProfileActivity(intent)
            return
        }

        deepLinkUriState.value = if (action == "PLAY_OFFLINE" && animeId > 0 && episode > 0) {
            "player:$animeId:$episode:"
        } else if (!actionUrlExtra.isNullOrBlank()) {
            actionUrlExtra
        } else if (!routeExtra.isNullOrBlank()) {
            if ((routeExtra == "direct_chat" || routeExtra == "dm") && !partnerId.isNullOrBlank()) {
                "zenkai://direct_chat/$partnerId"
            } else if (routeExtra == "notifications" && !intent.getStringExtra("notification_id").isNullOrBlank()) {
                "zenkai://notifications:${intent.getStringExtra("notification_id")}"
            } else {
                "zenkai://$routeExtra"
            }
        } else intent.dataString
        try {
            SupabaseManager.client.handleDeeplinks(intent)
        } catch (_: Throwable) {}

        handleDiscordDeepLink(intent.data)
    }

    private fun launchProfileActivity(intent: Intent) {
        val profileIntent = Intent(this, ProfileActivity::class.java)

        // Get current Supabase session tokens
        val session = SupabaseManager.client.auth.currentSessionOrNull()
        if (session != null) {
            profileIntent.putExtra(ProfileActivity.EXTRA_ACCESS_TOKEN, session.accessToken)
            profileIntent.putExtra(ProfileActivity.EXTRA_REFRESH_TOKEN, session.refreshToken)
            val expiresAtMs = (session.expiresAt as? Long)?.times(1000L) ?: 0L
            profileIntent.putExtra(ProfileActivity.EXTRA_EXPIRES_AT, expiresAtMs) // Convert to milliseconds
            Log.d("MainActivity", "Passing Supabase tokens to ProfileActivity")
        } else {
            Log.w("MainActivity", "No Supabase session available for ProfileActivity")
        }

        // Pass any additional route info
        intent.dataString?.let { profileIntent.data = android.net.Uri.parse(it) }
        intent.getStringExtra("route")?.let { profileIntent.putExtra("route", it) }

        profileIntent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(profileIntent)
        overridePendingTransition(0, 0) // No animation for seamless transition
    }

    private fun handleDiscordDeepLink(data: android.net.Uri?) {
        if (data == null) return
        val scheme = data.scheme.orEmpty()
        val host = data.host.orEmpty()
        if ((scheme == "zenkai" || scheme == "aniverse") && (host == "discord" || host == "login-callback")) {
            val code = data.getQueryParameter("code")
            val fragment = data.fragment.orEmpty()
            val fragmentParams = fragment.split("&").associate {
                val parts = it.split("=")
                parts.getOrElse(0) { "" } to parts.getOrElse(1) { "" }
            }
            val token = data.getQueryParameter("provider_token")
                ?: fragmentParams["provider_token"]
                ?: data.getQueryParameter("access_token")
                ?: fragmentParams["access_token"]

            lifecycleScope.launch {
                if (!token.isNullOrBlank()) {
                    DiscordAccountManager.fetchProfileWithToken(token)
                } else if (!code.isNullOrBlank()) {
                    DiscordAccountManager.exchangeCodeForToken(code)
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Only enter PiP when actively inside the full video player — never on Home or other screens
        if (isPlayerActive && PlayerGesturePlugin.VolumeNotifier.isPlayerActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val vs = com.nyyrox.aniverse.service.ActivePlayerHolder.player?.videoSize
                if (vs != null && vs.width > 0 && vs.height > 0) enterPip(this, Rational(vs.width, vs.height))
                else enterPip(this)
            } catch (_: Exception) {}
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode.value = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            if (!isPlayerActive) {
                updatePipParams(this, false)
            }
            // When exiting PiP mode: if activity is finishing (user dismissed PiP window), pause playback
            if (isFinishing) {
                com.nyyrox.aniverse.service.ActivePlayerHolder.player?.pause()
            } else {
                // Expanding back to full screen: ensure playback stays active seamlessly
                val p = com.nyyrox.aniverse.service.ActivePlayerHolder.player
                if (p != null && isPlayerActive) {
                    p.playWhenReady = true
                }
            }
        } else {
            // Entering PiP mode: ensure playback continues uninterrupted
            val p = com.nyyrox.aniverse.service.ActivePlayerHolder.player
            if (p != null && isPlayerActive) {
                p.playWhenReady = true
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val inPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            isInPictureInPictureMode
        } else false
        if (!inPip && !com.nyyrox.aniverse.service.ActivePlayerHolder.isMusicPlayback) {
            com.nyyrox.aniverse.service.ActivePlayerHolder.player?.pause()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (PlayerGesturePlugin.VolumeNotifier.isPlayerActive) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                val newVol = PlayerGesturePlugin.adjustVolumeByStep(this, 1)
                PlayerGesturePlugin.VolumeNotifier.onVolumeChanged?.invoke(newVol)
                return true
            } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                val newVol = PlayerGesturePlugin.adjustVolumeByStep(this, -1)
                PlayerGesturePlugin.VolumeNotifier.onVolumeChanged?.invoke(newVol)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        com.lagradost.cloudstream3.CommonActivity.setActivity(this)
        applyConfiguredRefreshRate()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (com.lagradost.cloudstream3.CommonActivity.getActivity() === this) {
            com.lagradost.cloudstream3.CommonActivity.setActivity(null)
        }
        try {
            unregisterReceiver(powerSaveReceiver)
        } catch (_: Throwable) {}
        com.nyyrox.aniverse.data.discord.DiscordRpcService.clearPresence()
        if (isFinishing) com.nyyrox.aniverse.player.MiniPlayerManager.release(this)
    }
}
