package com.nyyrox.aniverse.data.economy

import android.app.Activity
import android.content.Context
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.ads.metadata.PlayerMetaData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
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
    private var isInitialized = false

    @Volatile
    private var isInitializing = false

    override fun preload(userId: String) {
        if (userId.isBlank()) return
        if (UnityAds.isInitialized) {
            isInitialized = true
            loadPlacement()
            return
        }
        if (isInitializing) return
        isInitializing = true
        _loadState.value = RewardedAdLoadState.Loading
        UnityAds.initialize(
            appContext,
            gameId,
            false,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {
                    isInitialized = true
                    isInitializing = false
                    loadPlacement()
                }

                override fun onInitializationFailed(error: UnityAds.UnityAdsInitializationError?, message: String?) {
                    isInitializing = false
                    _loadState.value = RewardedAdLoadState.Unavailable(
                        message?.takeIf { it.isNotBlank() } ?: "Ad SDK init failed (${error?.name ?: "UNKNOWN"})"
                    )
                }
            }
        )
    }

    private fun loadPlacement() {
        _loadState.value = RewardedAdLoadState.Loading
        UnityAds.load(
            placementId,
            object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(pid: String?) {
                    _loadState.value = RewardedAdLoadState.Ready
                }

                override fun onUnityAdsFailedToLoad(
                    pid: String?,
                    error: UnityAds.UnityAdsLoadError?,
                    message: String?
                ) {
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
        if (!UnityAds.isInitialized) {
            preload(userId)
            return RewardedAdShowResult.Failed("Advertisement is still initializing. Please try again in a moment.")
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
