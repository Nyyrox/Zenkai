package com.nyyrox.aniverse.data.economy

import android.app.Activity
import android.content.Context
import android.util.Log
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.ads.metadata.PlayerMetaData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.resume

/**
 * Unity Ads RewardedAdProvider implementation.
 * Game ID: 800527608 | Placement: BP_Rewarded_Android
 * Never credits coins client-side — relies on server S2S callback (/api/ads/unity-ssv).
 */
class UnityRewardedAdProvider private constructor(
    private val appContext: Context,
    private val gameId: String = UNITY_GAME_ID,
    private val placementId: String = UNITY_PLACEMENT_ID
) : RewardedAdProvider {

    override val providerKey: String = "unity_ads"

    private val _loadState = MutableStateFlow<RewardedAdLoadState>(RewardedAdLoadState.Idle)
    override val loadState: StateFlow<RewardedAdLoadState> = _loadState

    @Volatile
    private var isInitializing = false

    @Volatile
    private var initStartedAtMs = 0L

    override fun preload(userId: String) {
        if (userId.isBlank()) return
        if (UnityAds.isInitialized) {
            isInitializing = false
            loadPlacement()
            return
        }
        val now = System.currentTimeMillis()
        if (isInitializing && now - initStartedAtMs < 12_000L) return
        isInitializing = true
        initStartedAtMs = now
        _loadState.value = RewardedAdLoadState.Loading
        Log.d(TAG, "Initializing UnityAds gameId=$gameId")
        UnityAds.initialize(
            appContext,
            gameId,
            false,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {
                    Log.d(TAG, "UnityAds init complete")
                    isInitializing = false
                    loadPlacement()
                }

                override fun onInitializationFailed(error: UnityAds.UnityAdsInitializationError?, message: String?) {
                    Log.e(TAG, "UnityAds init failed: $error $message")
                    isInitializing = false
                    _loadState.value = RewardedAdLoadState.Unavailable(
                        message?.takeIf { it.isNotBlank() } ?: "Ad SDK init failed (${error?.name ?: "UNKNOWN"})"
                    )
                }
            }
        )
    }

    private suspend fun ensureInitializedAndLoaded(): Boolean {
        if (!UnityAds.isInitialized) {
            val initOk = withTimeoutOrNull(10_000L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    isInitializing = true
                    initStartedAtMs = System.currentTimeMillis()
                    _loadState.value = RewardedAdLoadState.Loading
                    UnityAds.initialize(
                        appContext,
                        gameId,
                        false,
                        object : IUnityAdsInitializationListener {
                            override fun onInitializationComplete() {
                                isInitializing = false
                                if (cont.isActive) cont.resume(true)
                            }

                            override fun onInitializationFailed(error: UnityAds.UnityAdsInitializationError?, message: String?) {
                                isInitializing = false
                                _loadState.value = RewardedAdLoadState.Unavailable(
                                    message?.takeIf { it.isNotBlank() } ?: "Ad SDK init failed (${error?.name ?: "UNKNOWN"})"
                                )
                                if (cont.isActive) cont.resume(false)
                            }
                        }
                    )
                }
            } ?: false
            if (!initOk) {
                isInitializing = false
                if (_loadState.value is RewardedAdLoadState.Loading) {
                    _loadState.value = RewardedAdLoadState.Unavailable("Ad network initialization timed out")
                }
                return false
            }
        }

        if (_loadState.value is RewardedAdLoadState.Ready) return true

        return withTimeoutOrNull(10_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                _loadState.value = RewardedAdLoadState.Loading
                UnityAds.load(
                    placementId,
                    object : IUnityAdsLoadListener {
                        override fun onUnityAdsAdLoaded(pid: String?) {
                            Log.d(TAG, "UnityAds loaded placement=$pid")
                            _loadState.value = RewardedAdLoadState.Ready
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onUnityAdsFailedToLoad(
                            pid: String?,
                            error: UnityAds.UnityAdsLoadError?,
                            message: String?
                        ) {
                            Log.e(TAG, "UnityAds load failed: $error $message")
                            _loadState.value = RewardedAdLoadState.Unavailable(
                                message?.takeIf { it.isNotBlank() } ?: "No ad available (${error?.name ?: "NO_FILL"})"
                            )
                            if (cont.isActive) cont.resume(false)
                        }
                    }
                )
            }
        } ?: false
    }

    private fun loadPlacement() {
        _loadState.value = RewardedAdLoadState.Loading
        UnityAds.load(
            placementId,
            object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(pid: String?) {
                    Log.d(TAG, "UnityAds preloaded placement=$pid")
                    _loadState.value = RewardedAdLoadState.Ready
                }

                override fun onUnityAdsFailedToLoad(
                    pid: String?,
                    error: UnityAds.UnityAdsLoadError?,
                    message: String?
                ) {
                    Log.e(TAG, "UnityAds preload failed: $error $message")
                    _loadState.value = RewardedAdLoadState.Unavailable(
                        message?.takeIf { it.isNotBlank() } ?: "No ad available (${error?.name ?: "LOAD_ERR"})"
                    )
                }
            }
        )
    }

    override suspend fun show(activity: Activity?, userId: String): RewardedAdShowResult {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return RewardedAdShowResult.Failed("No active screen to display advertisement.")
        }
        if (userId.isBlank()) {
            return RewardedAdShowResult.Failed("Sign in to watch rewarded advertisements.")
        }

        val ready = ensureInitializedAndLoaded()
        if (!ready) {
            val reason = (_loadState.value as? RewardedAdLoadState.Unavailable)?.reason
                ?: "Advertisement unavailable right now. Please try again."
            return RewardedAdShowResult.Failed(reason)
        }

        val rewardId = UUID.randomUUID().toString()
        runCatching {
            PlayerMetaData(appContext).apply {
                setServerId(userId)
                commit()
            }
        }
        val showOptions = UnityAdsShowOptions().apply {
            set("objectId", rewardId)
        }

        return suspendCancellableCoroutine { cont ->
            UnityAds.show(
                activity,
                placementId,
                showOptions,
                object : IUnityAdsShowListener {
                    override fun onUnityAdsShowFailure(
                        pid: String?,
                        error: UnityAds.UnityAdsShowError?,
                        message: String?
                    ) {
                        Log.e(TAG, "UnityAds show failed: $error $message")
                        loadPlacement()
                        if (cont.isActive) {
                            cont.resume(
                                RewardedAdShowResult.Failed(
                                    message?.takeIf { it.isNotBlank() } ?: "Ad failed to show (${error?.name ?: "ERROR"})"
                                )
                            )
                        }
                    }

                    override fun onUnityAdsShowStart(pid: String?) {}
                    override fun onUnityAdsShowClick(pid: String?) {}

                    override fun onUnityAdsShowComplete(
                        pid: String?,
                        state: UnityAds.UnityAdsShowCompletionState?
                    ) {
                        loadPlacement()
                        if (!cont.isActive) return
                        when (state) {
                            UnityAds.UnityAdsShowCompletionState.COMPLETED -> {
                                cont.resume(RewardedAdShowResult.VerifiedCallbackPending(providerKey, rewardId))
                            }
                            else -> {
                                cont.resume(RewardedAdShowResult.DismissedBeforeReward)
                            }
                        }
                    }
                }
            )
        }
    }

    companion object {
        private const val TAG = "ZenkaiUnityAds"
        const val UNITY_GAME_ID = "800527608"
        const val UNITY_PLACEMENT_ID = "BP_Rewarded_Android"

        @Volatile
        private var instance: UnityRewardedAdProvider? = null

        fun getInstance(context: Context): UnityRewardedAdProvider {
            return instance ?: synchronized(this) {
                instance ?: UnityRewardedAdProvider(context.applicationContext).also { instance = it }
            }
        }
    }
}
