package com.nyyrox.aniverse.data.economy

import android.app.Activity
import android.content.Context
import android.util.Log
import com.unity3d.mediation.LevelPlay
import com.unity3d.mediation.LevelPlayAdError
import com.unity3d.mediation.LevelPlayAdInfo
import com.unity3d.mediation.LevelPlayConfiguration
import com.unity3d.mediation.LevelPlayInitError
import com.unity3d.mediation.LevelPlayInitListener
import com.unity3d.mediation.LevelPlayInitRequest
import com.unity3d.mediation.rewarded.LevelPlayReward
import com.unity3d.mediation.rewarded.LevelPlayRewardedAd
import com.unity3d.mediation.rewarded.LevelPlayRewardedAdListener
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
 * Unity LevelPlay RewardedAdProvider implementation.
 * App Key: 2a839e13d | Rewarded Ad Unit ID: 2wxbeytq4ct3exsq
 */
class UnityRewardedAdProvider private constructor(
    private val appContext: Context,
    private val appKey: String = LEVELPLAY_APP_KEY,
    private val adUnitId: String = REWARDED_AD_UNIT_ID
) : RewardedAdProvider {

    override val providerKey: String = "unity_levelplay"

    private val _loadState = MutableStateFlow<RewardedAdLoadState>(RewardedAdLoadState.Idle)
    override val loadState: StateFlow<RewardedAdLoadState> = _loadState

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var isInitialized = false

    @Volatile
    private var isInitializing = false

    @Volatile
    private var initStartedAtMs = 0L

    @Volatile
    private var rewardedAd: LevelPlayRewardedAd? = null

    @Volatile
    private var activeShowListener: ActiveShowCallback? = null

    private interface ActiveShowCallback {
        fun onDisplayed()
        fun onRewarded()
        fun onDisplayFailed(message: String)
        fun onClosed()
    }

    override fun preload(userId: String) {
        if (userId.isBlank()) return
        scope.launch {
            if (isInitialized) {
                loadAdInternal()
                return@launch
            }
            val now = System.currentTimeMillis()
            if (isInitializing && now - initStartedAtMs < 12_000L) return@launch
            initLevelPlay(userId) { ok ->
                if (ok) loadAdInternal()
            }
        }
    }

    private fun initLevelPlay(userId: String, onDone: (Boolean) -> Unit) {
        isInitializing = true
        initStartedAtMs = System.currentTimeMillis()
        _loadState.value = RewardedAdLoadState.Loading
        Log.d(TAG, "Initializing LevelPlay appKey=$appKey")
        val initRequest = LevelPlayInitRequest.Builder(appKey)
            .apply { if (userId.isNotBlank()) withUserId(userId) }
            .build()
        LevelPlay.init(
            appContext,
            initRequest,
            object : LevelPlayInitListener {
                override fun onInitSuccess(configuration: LevelPlayConfiguration) {
                    Log.d(TAG, "LevelPlay init success")
                    isInitializing = false
                    isInitialized = true
                    ensureAdObject()
                    onDone(true)
                }

                override fun onInitFailed(error: LevelPlayInitError) {
                    Log.e(TAG, "LevelPlay init failed: ${error.errorCode} ${error.errorMessage}")
                    isInitializing = false
                    isInitialized = false
                    _loadState.value = RewardedAdLoadState.Unavailable(
                        error.errorMessage.takeIf { it.isNotBlank() }
                            ?: "Ad SDK init failed (${error.errorCode})"
                    )
                    onDone(false)
                }
            }
        )
    }

    private fun ensureAdObject(): LevelPlayRewardedAd {
        rewardedAd?.let { return it }
        return LevelPlayRewardedAd(adUnitId).also { ad ->
            ad.setListener(object : LevelPlayRewardedAdListener {
                override fun onAdLoaded(adInfo: LevelPlayAdInfo) {
                    Log.d(TAG, "LevelPlay ad loaded (${adInfo.adNetwork})")
                    _loadState.value = RewardedAdLoadState.Ready
                    pendingLoadWaiter?.let { waiter ->
                        pendingLoadWaiter = null
                        waiter(true)
                    }
                }

                override fun onAdLoadFailed(error: LevelPlayAdError) {
                    Log.e(TAG, "LevelPlay load failed: ${error.errorCode} ${error.errorMessage}")
                    _loadState.value = RewardedAdLoadState.Unavailable(
                        error.errorMessage.takeIf { it.isNotBlank() }
                            ?: "No ad available (${error.errorCode})"
                    )
                    pendingLoadWaiter?.let { waiter ->
                        pendingLoadWaiter = null
                        waiter(false)
                    }
                }

                override fun onAdDisplayed(adInfo: LevelPlayAdInfo) {
                    activeShowListener?.onDisplayed()
                }

                override fun onAdDisplayFailed(error: LevelPlayAdError, adInfo: LevelPlayAdInfo) {
                    Log.e(TAG, "LevelPlay display failed: ${error.errorCode} ${error.errorMessage}")
                    val cb = activeShowListener
                    activeShowListener = null
                    cb?.onDisplayFailed(
                        error.errorMessage.takeIf { it.isNotBlank() }
                            ?: "Ad failed to show (${error.errorCode})"
                    )
                    loadAdInternal()
                }

                override fun onAdClicked(adInfo: LevelPlayAdInfo) {}

                override fun onAdRewarded(reward: LevelPlayReward, adInfo: LevelPlayAdInfo) {
                    Log.d(TAG, "LevelPlay rewarded: ${reward.amount} ${reward.name}")
                    activeShowListener?.onRewarded()
                }

                override fun onAdClosed(adInfo: LevelPlayAdInfo) {
                    val cb = activeShowListener
                    activeShowListener = null
                    cb?.onClosed()
                    loadAdInternal()
                }
            })
            rewardedAd = ad
        }
    }

    @Volatile
    private var pendingLoadWaiter: ((Boolean) -> Unit)? = null

    private fun loadAdInternal() {
        val ad = ensureAdObject()
        if (ad.isAdReady()) {
            _loadState.value = RewardedAdLoadState.Ready
            pendingLoadWaiter?.let { waiter ->
                pendingLoadWaiter = null
                waiter(true)
            }
            return
        }
        _loadState.value = RewardedAdLoadState.Loading
        ad.loadAd()
    }

    private suspend fun ensureInitializedAndLoaded(userId: String): Boolean = withContext(Dispatchers.Main) {
        if (!isInitialized) {
            val initOk = withTimeoutOrNull(12_000L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    initLevelPlay(userId) { ok ->
                        if (cont.isActive) cont.resume(ok)
                    }
                }
            } ?: false
            if (!initOk) {
                isInitializing = false
                if (_loadState.value is RewardedAdLoadState.Loading) {
                    _loadState.value = RewardedAdLoadState.Unavailable("Ad network initialization timed out")
                }
                return@withContext false
            }
        }

        val ad = ensureAdObject()
        if (ad.isAdReady()) {
            _loadState.value = RewardedAdLoadState.Ready
            return@withContext true
        }

        withTimeoutOrNull(12_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                pendingLoadWaiter = { loaded ->
                    if (cont.isActive) cont.resume(loaded)
                }
                _loadState.value = RewardedAdLoadState.Loading
                ad.loadAd()
            }
        } ?: false
    }

    override suspend fun show(activity: Activity?, userId: String): RewardedAdShowResult {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return RewardedAdShowResult.Failed("No active screen to display advertisement.")
        }
        if (userId.isBlank()) {
            return RewardedAdShowResult.Failed("Sign in to watch rewarded advertisements.")
        }

        val ready = ensureInitializedAndLoaded(userId)
        if (!ready) {
            val reason = (_loadState.value as? RewardedAdLoadState.Unavailable)?.reason
                ?: "Advertisement unavailable right now. Please try again."
            return RewardedAdShowResult.Failed(reason)
        }

        val rewardId = UUID.randomUUID().toString()
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var rewarded = false
                activeShowListener = object : ActiveShowCallback {
                    override fun onDisplayed() {}
                    override fun onRewarded() {
                        rewarded = true
                    }

                    override fun onDisplayFailed(message: String) {
                        if (cont.isActive) cont.resume(RewardedAdShowResult.Failed(message))
                    }

                    override fun onClosed() {
                        if (!cont.isActive) return
                        if (rewarded) {
                            cont.resume(RewardedAdShowResult.VerifiedCallbackPending(providerKey, rewardId))
                        } else {
                            cont.resume(RewardedAdShowResult.DismissedBeforeReward)
                        }
                    }
                }
                val ad = ensureAdObject()
                if (!ad.isAdReady()) {
                    activeShowListener = null
                    loadAdInternal()
                    if (cont.isActive) {
                        cont.resume(RewardedAdShowResult.Failed("Ad is no longer ready. Please try again."))
                    }
                    return@suspendCancellableCoroutine
                }
                ad.showAd(activity)
            }
        }
    }

    companion object {
        private const val TAG = "ZenkaiLevelPlayAds"
        const val LEVELPLAY_APP_KEY = "2a839e13d"
        const val REWARDED_AD_UNIT_ID = "2wxbeytq4ct3exsq"

        @Volatile
        private var instance: UnityRewardedAdProvider? = null

        fun getInstance(context: Context): UnityRewardedAdProvider {
            return instance ?: synchronized(this) {
                instance ?: UnityRewardedAdProvider(context.applicationContext).also { instance = it }
            }
        }
    }
}
