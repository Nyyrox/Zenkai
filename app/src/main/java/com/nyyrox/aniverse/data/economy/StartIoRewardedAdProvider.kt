package com.nyyrox.aniverse.data.economy

import android.app.Activity
import android.content.Context
import android.util.Log
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdDisplayListener
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Start.io (StartApp) RewardedAdProvider implementation.
 * App ID: 211903922
 */
class StartIoRewardedAdProvider private constructor(
    private val appContext: Context,
    private val appId: String = STARTIO_APP_ID
) : RewardedAdProvider {

    override val providerKey: String = "startio"

    private val _loadState = MutableStateFlow<RewardedAdLoadState>(RewardedAdLoadState.Idle)
    override val loadState: StateFlow<RewardedAdLoadState> = _loadState

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var sdkInitialized = false

    @Volatile
    private var loadedAd: StartAppAd? = null

    @Volatile
    private var loadedMode: StartAppAd.AdMode = StartAppAd.AdMode.REWARDED_VIDEO

    @Volatile
    private var isLoadingAd = false

    private val pendingWaiters = mutableListOf<(Boolean) -> Unit>()

    private fun ensureSdkInit() {
        if (sdkInitialized) return
        synchronized(this) {
            if (sdkInitialized) return
            Log.d(TAG, "Initializing Start.io SDK appId=$appId (testMode=true)")
            StartAppSDK.init(appContext, appId, false)
            StartAppSDK.setTestAdsEnabled(true)
            StartAppAd.disableSplash()
            sdkInitialized = true
        }
    }

    override fun preload(userId: String) {
        if (userId.isBlank()) return
        scope.launch {
            ensureSdkInit()
            loadInternal()
        }
    }

    private fun formatError(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        return when {
            clean.isBlank() ||
                clean.contains("204") ||
                clean.contains("startappservice.com", ignoreCase = true) ||
                clean.contains("no fill", ignoreCase = true) ->
                "No ads available right now. Please try again in a moment."
            else -> clean
        }
    }

    private fun loadInternal(modeIndex: Int = 0) {
        val current = loadedAd
        if (current != null && current.isReady) {
            _loadState.value = RewardedAdLoadState.Ready
            notifyWaiters(true)
            return
        }
        val modes = listOf(
            StartAppAd.AdMode.REWARDED_VIDEO,
            StartAppAd.AdMode.VIDEO,
            StartAppAd.AdMode.FULLPAGE
        )
        if (modeIndex == 0 && isLoadingAd) return
        isLoadingAd = true
        _loadState.value = RewardedAdLoadState.Loading

        val mode = modes.getOrElse(modeIndex) { StartAppAd.AdMode.FULLPAGE }
        val ad = StartAppAd(appContext)
        ad.loadAd(
            mode,
            object : AdEventListener {
                override fun onReceiveAd(received: Ad) {
                    Log.d(TAG, "Start.io ad loaded (mode=$mode)")
                    isLoadingAd = false
                    loadedAd = ad
                    loadedMode = mode
                    _loadState.value = RewardedAdLoadState.Ready
                    notifyWaiters(true)
                }

                override fun onFailedToReceiveAd(failed: Ad?) {
                    val rawErr = failed?.errorMessage
                    Log.w(TAG, "Start.io ad load failed (mode=$mode): $rawErr")
                    if (modeIndex + 1 < modes.size) {
                        loadInternal(modeIndex + 1)
                        return
                    }
                    isLoadingAd = false
                    loadedAd = null
                    _loadState.value = RewardedAdLoadState.Unavailable(formatError(rawErr))
                    notifyWaiters(false)
                }
            }
        )
    }

    private fun notifyWaiters(success: Boolean) {
        val copy = pendingWaiters.toList()
        pendingWaiters.clear()
        copy.forEach { it(success) }
    }

    private suspend fun ensureLoaded(): Boolean = withContext(Dispatchers.Main) {
        ensureSdkInit()
        val current = loadedAd
        if (current != null && current.isReady) {
            _loadState.value = RewardedAdLoadState.Ready
            return@withContext true
        }
        withTimeoutOrNull(18_000L) {
            suspendCancellableCoroutine { cont ->
                pendingWaiters.add { ok ->
                    if (cont.isActive) cont.resume(ok)
                }
                loadInternal(0)
            }
        } ?: run {
            isLoadingAd = false
            if (_loadState.value is RewardedAdLoadState.Loading) {
                _loadState.value = RewardedAdLoadState.Unavailable("Ad request timed out. Please try again.")
            }
            false
        }
    }

    override suspend fun show(activity: Activity?, userId: String): RewardedAdShowResult {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return RewardedAdShowResult.Failed("No active screen to display advertisement.")
        }
        if (userId.isBlank()) {
            return RewardedAdShowResult.Failed("Sign in to watch rewarded advertisements.")
        }

        val ready = ensureLoaded()
        if (!ready) {
            val reason = (_loadState.value as? RewardedAdLoadState.Unavailable)?.reason
                ?: "Advertisement unavailable right now. Please try again."
            return RewardedAdShowResult.Failed(reason)
        }

        val (adToShow, activeMode) = withContext(Dispatchers.Main) {
            val ad = loadedAd
            val mode = loadedMode
            loadedAd = null
            ad to mode
        }
        if (adToShow == null || !adToShow.isReady) {
            preload(userId)
            return RewardedAdShowResult.Failed("Ad is no longer ready. Please try again.")
        }

        val rewardId = UUID.randomUUID().toString()
        val isVideoMode = activeMode == StartAppAd.AdMode.REWARDED_VIDEO || activeMode == StartAppAd.AdMode.VIDEO
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var videoCompleted = false
                var displayedAtMs = 0L
                if (isVideoMode) {
                    adToShow.setVideoListener {
                        Log.d(TAG, "Start.io video completed")
                        videoCompleted = true
                    }
                }
                val started = adToShow.showAd(object : AdDisplayListener {
                    override fun adHidden(ad: Ad?) {
                        loadInternal(0)
                        if (!cont.isActive) return
                        val elapsedMs = if (displayedAtMs > 0L) System.currentTimeMillis() - displayedAtMs else 0L
                        val earned = if (isVideoMode) videoCompleted else (displayedAtMs > 0L && elapsedMs >= 4_000L)
                        if (earned) {
                            cont.resume(RewardedAdShowResult.VerifiedCallbackPending(providerKey, rewardId))
                        } else {
                            cont.resume(RewardedAdShowResult.DismissedBeforeReward)
                        }
                    }

                    override fun adDisplayed(ad: Ad?) {
                        displayedAtMs = System.currentTimeMillis()
                    }

                    override fun adClicked(ad: Ad?) {}

                    override fun adNotDisplayed(ad: Ad?) {
                        val err = formatError(ad?.errorMessage)
                        Log.e(TAG, "Start.io ad not displayed: ${ad?.errorMessage}")
                        loadInternal(0)
                        if (cont.isActive) {
                            cont.resume(RewardedAdShowResult.Failed(err))
                        }
                    }
                })
                if (!started && cont.isActive) {
                    loadInternal(0)
                    cont.resume(RewardedAdShowResult.Failed("Could not open advertisement. Please try again."))
                }
            }
        }
    }

    companion object {
        private const val TAG = "ZenkaiStartIoAds"
        const val STARTIO_APP_ID = "211903922"

        @Volatile
        private var instance: StartIoRewardedAdProvider? = null

        fun getInstance(context: Context): StartIoRewardedAdProvider {
            return instance ?: synchronized(this) {
                instance ?: StartIoRewardedAdProvider(context.applicationContext).also { instance = it }
            }
        }
    }
}
