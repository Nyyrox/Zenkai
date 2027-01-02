package com.nyyrox.aniverse.data.economy

import android.content.Context
import com.nyyrox.aniverse.data.supabase.SupabaseManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class EconomyConfig(
    val rewardedAdAmount: Int = 20,
    val dailyAdLimit: Int = 10,
    val adCooldownSeconds: Int = 30,
    val rewardedAdsEnabled: Boolean = true,
    val todayAdClaims: Int = 0
)

data class WalletTransaction(
    val id: String,
    val transactionType: String,
    val amount: Int,
    val balanceBefore: Int,
    val balanceAfter: Int,
    val source: String,
    val referenceId: String? = null,
    val description: String,
    val createdAt: String
)

data class WalletSummary(
    val balance: Int = 0,
    val updatedAt: String? = null,
    val config: EconomyConfig = EconomyConfig(),
    val transactions: List<WalletTransaction> = emptyList()
)

data class PurchaseResult(
    val balance: Int,
    val cosmeticId: String,
    val transactionId: String
)

data class AdRewardClaimResult(
    val credited: Boolean,
    val pendingSsv: Boolean,
    val duplicate: Boolean,
    val balance: Int,
    val rewardAmount: Int
)

data class RedeemCodeResult(
    val redeemed: Boolean,
    val code: String,
    val coinAmount: Int,
    val cosmeticId: String? = null,
    val cosmeticName: String? = null,
    val balance: Int = 0
)

object WalletRepository {
    private val SB_URL get() = SupabaseManager.SUPABASE_URL.trimEnd('/')
    private val SB_ANON get() = SupabaseManager.ANON_KEY
    private const val PREFS_NAME = "zenkai_wallet_cache"

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedSummary: WalletSummary? = null

    fun getCachedBalance(context: Context): Int {
        cachedSummary?.let { return it.balance }
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt("balance", 0)
    }

    fun clearCache(context: Context) {
        cachedSummary = null
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun saveCachedBalance(context: Context, balance: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("balance", balance)
            .apply()
    }

    suspend fun fetchWalletSummary(
        context: Context,
        token: String,
        userId: String,
        limit: Int = 25,
        offset: Int = 0
    ): Result<WalletSummary> = withContext(Dispatchers.IO) {
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to view your Zenkai Wallet"))
        }
        try {
            val payload = JSONObject()
                .put("p_user_id", userId)
                .put("p_limit", limit)
                .put("p_offset", offset)
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/rpc/get_wallet_summary")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .post(payload)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(msg ?: "Failed to load wallet (${resp.code})"))
                }
                val root = JSONObject(raw)
                val cfgObj = root.optJSONObject("config")
                val config = EconomyConfig(
                    rewardedAdAmount = cfgObj?.optInt("rewarded_ad_amount", 20) ?: 20,
                    dailyAdLimit = cfgObj?.optInt("daily_ad_limit", 10) ?: 10,
                    adCooldownSeconds = cfgObj?.optInt("ad_cooldown_seconds", 30) ?: 30,
                    rewardedAdsEnabled = cfgObj?.optBoolean("rewarded_ads_enabled", true) ?: true,
                    todayAdClaims = cfgObj?.optInt("today_ad_claims", 0) ?: 0
                )
                val txArr = root.optJSONArray("transactions") ?: JSONArray()
                val txs = buildList {
                    for (i in 0 until txArr.length()) {
                        txArr.optJSONObject(i)?.let { t ->
                            add(
                                WalletTransaction(
                                    id = t.optString("id"),
                                    transactionType = t.optString("transaction_type"),
                                    amount = t.optInt("amount", 0),
                                    balanceBefore = t.optInt("balance_before", 0),
                                    balanceAfter = t.optInt("balance_after", 0),
                                    source = t.optString("source"),
                                    referenceId = t.optString("reference_id").takeIf { it.isNotBlank() && it != "null" },
                                    description = t.optString("description"),
                                    createdAt = t.optString("created_at")
                                )
                            )
                        }
                    }
                }
                val bal = root.optInt("balance", 0)
                val summary = WalletSummary(
                    balance = bal,
                    updatedAt = root.optString("updated_at").takeIf { it.isNotBlank() && it != "null" },
                    config = config,
                    transactions = txs
                )
                if (offset == 0) {
                    cachedSummary = summary
                    saveCachedBalance(context, bal)
                }
                Result.success(summary)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun purchaseCosmetic(
        context: Context,
        token: String,
        userId: String,
        cosmeticId: String
    ): Result<PurchaseResult> = withContext(Dispatchers.IO) {
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to purchase cosmetics"))
        }
        try {
            val payload = JSONObject()
                .put("p_user_id", userId)
                .put("p_cosmetic_id", cosmeticId)
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/rpc/purchase_cosmetic")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .post(payload)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(msg ?: "Purchase failed (${resp.code})"))
                }
                val root = JSONObject(raw)
                val bal = root.optInt("balance", 0)
                saveCachedBalance(context, bal)
                cachedSummary = cachedSummary?.copy(balance = bal)
                Result.success(
                    PurchaseResult(
                        balance = bal,
                        cosmeticId = root.optString("cosmetic_id", cosmeticId),
                        transactionId = root.optString("transaction_id")
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun claimRewardedAd(
        context: Context,
        token: String,
        provider: String,
        rewardId: String
    ): Result<AdRewardClaimResult> = withContext(Dispatchers.IO) {
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to claim ad rewards"))
        }
        try {
            val payload = JSONObject()
                .put("p_provider", provider)
                .put("p_provider_reward_id", rewardId)
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/rpc/claim_rewarded_ad")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .post(payload)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(msg ?: "Reward claim failed (${resp.code})"))
                }
                val root = JSONObject(raw)
                val bal = root.optInt("balance", getCachedBalance(context))
                val credited = root.optBoolean("credited", false)
                if (credited) {
                    saveCachedBalance(context, bal)
                    cachedSummary = cachedSummary?.copy(balance = bal)
                }
                Result.success(
                    AdRewardClaimResult(
                        credited = credited,
                        pendingSsv = root.optBoolean("pending_ssv", false),
                        duplicate = root.optBoolean("duplicate", false),
                        balance = bal,
                        rewardAmount = root.optInt("reward_amount", 20)
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun buyCoinEffect(
        context: Context,
        token: String,
        userId: String,
        effectId: String,
        coinPrice: Int
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to buy shaders"))
        }
        try {
            val payload = JSONObject()
                .put("p_effect", effectId)
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/rpc/buy_effect")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .post(payload)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (resp.isSuccessful) {
                    val root = JSONObject(raw)
                    val bal = root.optInt("balance", (getCachedBalance(context) - coinPrice).coerceAtLeast(0))
                    saveCachedBalance(context, bal)
                    cachedSummary = cachedSummary?.copy(balance = bal)
                    markOwnedEffectLocal(context, effectId)
                    return@withContext Result.success(bal)
                }
                if (resp.code == 404) {
                    val fallback = purchaseCosmetic(context, token, userId, effectId)
                    return@withContext fallback.map {
                        markOwnedEffectLocal(context, effectId)
                        it.balance
                    }
                }
                val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()?.ifBlank { null }
                Result.failure(IllegalStateException(msg ?: "Purchase failed (${resp.code})"))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun fetchOwnedEffects(context: Context, token: String, userId: String): Set<String> = withContext(Dispatchers.IO) {
        val local = getCachedOwnedEffects(context)
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank() || userId.isBlank()) return@withContext local
        try {
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/user_effects?select=effect_id&user_id=eq.${java.net.URLEncoder.encode(userId, "UTF-8")}")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "[]"
                if (!resp.isSuccessful || !raw.startsWith("[")) return@withContext local
                val arr = org.json.JSONArray(raw)
                val remote = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val eid = arr.getJSONObject(i).optString("effect_id")
                    if (eid.isNotBlank()) remote.add(eid)
                }
                val merged = local + remote
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putStringSet("owned_coin_effects", merged)
                    .apply()
                merged
            }
        } catch (_: Throwable) {
            local
        }
    }

    fun getCachedOwnedEffects(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet("owned_coin_effects", emptySet())
            ?.toSet() ?: emptySet()

    private fun markOwnedEffectLocal(context: Context, effectId: String) {
        val next = getCachedOwnedEffects(context) + effectId
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet("owned_coin_effects", next)
            .apply()
    }

    suspend fun redeemCode(
        context: Context,
        token: String,
        code: String
    ): Result<RedeemCodeResult> = withContext(Dispatchers.IO) {
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to redeem codes"))
        }
        val clean = code.trim()
        if (clean.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a redeem code"))
        }
        try {
            val payload = JSONObject()
                .put("p_code", clean)
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/rpc/redeem_code")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .post(payload)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val rawMsg = runCatching { JSONObject(raw).optString("message") }.getOrNull()?.ifBlank { null }
                    val msg = if (rawMsg != null && (rawMsg.contains("PGRST202") || rawMsg.contains("Could not find the function", ignoreCase = true))) {
                        "Redeem codes are not available right now."
                    } else {
                        rawMsg
                    }
                    return@withContext Result.failure(IllegalStateException(msg ?: "Redeem failed (${resp.code})"))
                }
                val root = JSONObject(raw)
                val bal = root.optInt("balance", getCachedBalance(context))
                val coinAmount = root.optInt("coin_amount", 0)
                if (coinAmount > 0) {
                    saveCachedBalance(context, bal)
                    cachedSummary = cachedSummary?.copy(balance = bal)
                }
                Result.success(
                    RedeemCodeResult(
                        redeemed = root.optBoolean("redeemed", true),
                        code = root.optString("code", clean.uppercase()),
                        coinAmount = coinAmount,
                        cosmeticId = root.optString("cosmetic_id").takeIf { it.isNotBlank() && it != "null" },
                        cosmeticName = root.optString("cosmetic_name").takeIf { it.isNotBlank() && it != "null" },
                        balance = bal
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
