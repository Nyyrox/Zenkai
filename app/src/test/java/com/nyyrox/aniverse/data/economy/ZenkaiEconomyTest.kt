package com.nyyrox.aniverse.data.economy

import com.nyyrox.aniverse.data.cosmetics.CosmeticItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenkaiEconomyTest {

    @Test
    fun defaultEconomyConfig_rewards20ZenkaiCoinsPerAd() {
        val cfg = EconomyConfig()
        assertEquals(20, cfg.rewardedAdAmount)
        assertTrue(cfg.dailyAdLimit > 0)
        assertTrue(cfg.rewardedAdsEnabled)
    }

    @Test
    fun unconfiguredAdProvider_neverSimulatesFakeReward() = runBlocking {
        val result = UnconfiguredRewardedAdProvider.show(null, "user-123")
        assertTrue(result is RewardedAdShowResult.Failed)
    }

    @Test
    fun cosmeticItem_purchaseUnlockLabel_displaysPriceInZc() {
        val item = CosmeticItem(
            id = "tf_silver_edge",
            name = "Silver Edge",
            description = "Clean silver frame",
            category = "thread_frame",
            rarity = "Common",
            assetKey = "tf_silver_edge",
            unlockType = "purchase",
            unlockRequirement = 0,
            price = 100
        )
        assertEquals("100 ZC", item.unlockLabel())
    }
}
