package com.nyyrox.aniverse.data.economy

import android.app.Activity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface RewardedAdLoadState {
    data object Idle : RewardedAdLoadState
    data object Loading : RewardedAdLoadState
    data object Ready : RewardedAdLoadState
    data class Unavailable(val reason: String) : RewardedAdLoadState
}

sealed interface RewardedAdShowResult {
    data class VerifiedCallbackPending(val provider: String, val rewardId: String) : RewardedAdShowResult
    data object DismissedBeforeReward : RewardedAdShowResult
    data class Failed(val message: String) : RewardedAdShowResult
}

/**
 * Modular rewarded-advertisement provider interface.
 * Swap in AdMob / AppLovin / Unity Ads without modifying Wallet or Economy logic.
 */
interface RewardedAdProvider {
    val providerKey: String
    val loadState: StateFlow<RewardedAdLoadState>
    fun preload(userId: String)
    suspend fun show(activity: Activity?, userId: String): RewardedAdShowResult
}

/**
 * Honest default provider when no ad network SDK is linked in this build.
 * Never simulates fake ad completions or awards unverified coins.
 */
object UnconfiguredRewardedAdProvider : RewardedAdProvider {
    override val providerKey: String = "unconfigured"
    private val _loadState = MutableStateFlow<RewardedAdLoadState>(
        RewardedAdLoadState.Unavailable("No rewarded ad network SDK is configured in this build yet.")
    )
    override val loadState: StateFlow<RewardedAdLoadState> = _loadState

    override fun preload(userId: String) {
        _loadState.value = RewardedAdLoadState.Unavailable(
            "No rewarded ad network SDK is configured in this build yet."
        )
    }

    override suspend fun show(activity: Activity?, userId: String): RewardedAdShowResult {
        return RewardedAdShowResult.Failed(
            "Rewarded ads are currently unavailable (no ad provider SDK linked)."
        )
    }
}
