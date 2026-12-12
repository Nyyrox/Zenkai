package com.nyyrox.aniverse.data.community

import android.content.Context
import com.nyyrox.aniverse.data.supabase.SupabaseManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ZenkaiBadge(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val rarity: String,
    val iconKey: String,
    val colorHex: String,
    val isSelectable: Boolean = false,
    val isStaffOnly: Boolean = false,
    val firstMonthOnly: Boolean = false,
    val owned: Boolean = false,
    val eligible: Boolean = true,
    val isEquipped: Boolean = false,
    val equipOrder: Int = 0,
    val unlockedAt: String? = null
)

data class ZenkaiAchievement(
    val id: String,
    val title: String,
    val description: String,
    val howToUnlock: String,
    val category: String,
    val rarity: String,
    val iconKey: String,
    val colorHex: String,
    val targetValue: Int,
    val unitLabel: String,
    val rewardBadgeId: String,
    val status: String, // "locked" | "claimable" | "claimed"
    val progressValue: Int,
    val completedAt: String? = null,
    val claimedAt: String? = null
) {
    val progressFraction: Float
        get() = if (targetValue <= 0) 0f else (progressValue.toFloat() / targetValue.toFloat()).coerceIn(0f, 1f)

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

data class PublicProfileBadges(
    val officialBadges: List<ZenkaiBadge> = emptyList(),
    val equippedBadges: List<ZenkaiBadge> = emptyList()
)

data class BadgeCollectionResult(
    val badges: List<ZenkaiBadge> = emptyList(),
    val achievements: List<ZenkaiAchievement> = emptyList(),
    val publicBadges: PublicProfileBadges = PublicProfileBadges()
)

object BadgeAndAchievementRepository {
    const val MAX_EQUIPPED_BADGES = 5
    private const val WORKER_BASE_URL = "https://zenkai-chat-worker.alammahfooz9276.workers.dev"
    private const val PREFS_NAME = "zenkai_badges_cache_v1"
    private const val FIRST_MONTH_CUTOFF_ISO = "2026-12-03T00:00:00Z"

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    // ── Pure domain rules (also covered by unit tests) ──

    fun canEquipMore(currentlyEquippedNonStaff: Int): Boolean =
        currentlyEquippedNonStaff < MAX_EQUIPPED_BADGES

    fun isEligibleForFirstMonthOg(createdAtIso: String?): Boolean {
        val clean = createdAtIso?.trim()?.take(19) ?: return false
        if (clean.length < 10) return false
        return clean <= FIRST_MONTH_CUTOFF_ISO.take(clean.length)
    }

    fun filterPublicDisplayBadges(badges: List<ZenkaiBadge>): PublicProfileBadges {
        val official = badges.filter { it.isStaffOnly && it.owned }
        val equipped = badges
            .filter { !it.isStaffOnly && it.isEquipped && it.owned }
            .sortedWith(compareBy<ZenkaiBadge> { it.equipOrder }.thenBy { it.name })
            .take(MAX_EQUIPPED_BADGES)
        return PublicProfileBadges(officialBadges = official, equippedBadges = equipped)
    }

    // ── Parsing ──

    internal fun parseBadge(o: JSONObject): ZenkaiBadge {
        return ZenkaiBadge(
            id = o.optString("id"),
            name = o.optString("name"),
            description = o.optString("description"),
            category = o.optString("category", "decorative"),
            rarity = o.optString("rarity", "Common"),
            iconKey = o.optString("icon_key", "sparkles"),
            colorHex = o.optString("color_hex", "#FFFFFF"),
            isSelectable = o.optBoolean("is_selectable", false),
            isStaffOnly = o.optBoolean("is_staff_only", false),
            firstMonthOnly = o.optBoolean("first_month_only", false),
            owned = o.optBoolean("owned", o.optBoolean("is_equipped", false)),
            eligible = o.optBoolean("eligible", true),
            isEquipped = o.optBoolean("is_equipped", false),
            equipOrder = o.optInt("equip_order", 0),
            unlockedAt = o.optString("unlocked_at").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    internal fun parsePublicBadges(jsonStr: String): PublicProfileBadges {
        val obj = JSONObject(jsonStr)
        val officialArr = obj.optJSONArray("official_badges") ?: JSONArray()
        val equippedArr = obj.optJSONArray("equipped_badges") ?: JSONArray()
        val official = (0 until officialArr.length()).map { parseBadge(officialArr.getJSONObject(it)).copy(owned = true, isEquipped = true) }
        val equipped = (0 until equippedArr.length()).map { parseBadge(equippedArr.getJSONObject(it)).copy(owned = true, isEquipped = true) }
            .take(MAX_EQUIPPED_BADGES)
        return PublicProfileBadges(officialBadges = official, equippedBadges = equipped)
    }

    internal fun parseAchievement(o: JSONObject): ZenkaiAchievement {
        return ZenkaiAchievement(
            id = o.optString("id"),
            title = o.optString("title"),
            description = o.optString("description"),
            howToUnlock = o.optString("how_to_unlock"),
            category = o.optString("category", "Activity Achievement"),
            rarity = o.optString("rarity", "Common"),
            iconKey = o.optString("icon_key", "trophy"),
            colorHex = o.optString("color_hex", "#F43F5E"),
            targetValue = o.optInt("target_value", 1).coerceAtLeast(1),
            unitLabel = o.optString("unit_label", "progress"),
            rewardBadgeId = o.optString("reward_badge_id"),
            status = o.optString("status", "locked"),
            progressValue = o.optInt("progress_value", 0).coerceAtLeast(0),
            completedAt = o.optString("completed_at").takeIf { it.isNotBlank() && it != "null" },
            claimedAt = o.optString("claimed_at").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    internal fun parseCollection(jsonStr: String): BadgeCollectionResult {
        val obj = JSONObject(jsonStr)
        val bArr = obj.optJSONArray("badges") ?: JSONArray()
        val aArr = obj.optJSONArray("achievements") ?: JSONArray()
        val badges = (0 until bArr.length()).map { parseBadge(bArr.getJSONObject(it)) }
        val achievements = (0 until aArr.length()).map { parseAchievement(aArr.getJSONObject(it)) }
        val pubObj = obj.optJSONObject("public_badges")
        val publicBadges = if (pubObj != null) parsePublicBadges(pubObj.toString()) else filterPublicDisplayBadges(badges)
        return BadgeCollectionResult(badges = badges, achievements = achievements, publicBadges = publicBadges)
    }

    // ── Local Disk Cache (for offline profile loading & instant render) ──

    fun getCachedPublicBadges(context: Context, userId: String): PublicProfileBadges? {
        if (userId.isBlank()) return null
        return runCatching {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("pub_$userId", null) ?: return null
            parsePublicBadges(raw)
        }.getOrNull()
    }

    private fun saveCachedPublicBadges(context: Context, userId: String, json: String) {
        if (userId.isBlank()) return
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("pub_$userId", json)
                .apply()
        }
    }

    fun invalidatePublicCache(context: Context, userId: String) {
        if (userId.isBlank()) return
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("pub_$userId")
                .apply()
        }
    }

    // ── Network Calls (Cloudflare Worker D1 Cache -> Supabase RPC fallback) ──

    suspend fun fetchPublicBadges(
        context: Context,
        userId: String,
        forceRefresh: Boolean = false
    ): PublicProfileBadges = withContext(Dispatchers.IO) {
        if (userId.isBlank() || userId == "local" || userId == "guest") return@withContext PublicProfileBadges()
        val cached = if (!forceRefresh) getCachedPublicBadges(context, userId) else null

        // 1. Try Cloudflare Worker edge-cached endpoint first (minimizes Supabase edge requests)
        val workerUrl = "$WORKER_BASE_URL/api/badges/public?uid=$userId" + if (forceRefresh) "&refresh=1" else ""
        val workerJson = runCatching {
            val req = Request.Builder().url(workerUrl).get().build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()

        if (!workerJson.isNullOrBlank()) {
            runCatching {
                val parsed = parsePublicBadges(workerJson)
                saveCachedPublicBadges(context, userId, workerJson)
                return@withContext parsed
            }
        }

        // 2. Fallback directly to Supabase RPC if Worker not deployed yet
        val sbJson = runCatching {
            val body = JSONObject().put("p_user_id", userId).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url("${SupabaseManager.SUPABASE_URL}/rest/v1/rpc/get_public_profile_badges")
                .post(body)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()

        if (!sbJson.isNullOrBlank()) {
            runCatching {
                val parsed = parsePublicBadges(sbJson)
                saveCachedPublicBadges(context, userId, sbJson)
                return@withContext parsed
            }
        }

        cached ?: PublicProfileBadges()
    }

    suspend fun fetchCollectionAndAchievements(
        context: Context,
        token: String,
        userId: String
    ): BadgeCollectionResult? = withContext(Dispatchers.IO) {
        if (token.isBlank() || userId.isBlank()) return@withContext null

        val workerJson = runCatching {
            val req = Request.Builder()
                .url("$WORKER_BASE_URL/api/badges/collection")
                .get()
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()

        val raw = workerJson ?: runCatching {
            val body = JSONObject().put("p_user_id", userId).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url("${SupabaseManager.SUPABASE_URL}/rest/v1/rpc/sync_and_evaluate_achievements")
                .post(body)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull() ?: return@withContext null

        runCatching {
            val result = parseCollection(raw)
            val pubObj = JSONObject(raw).optJSONObject("public_badges")
            if (pubObj != null) saveCachedPublicBadges(context, userId, pubObj.toString())
            result
        }.getOrNull()
    }

    suspend fun equipBadge(
        context: Context,
        token: String,
        userId: String,
        badgeId: String,
        equip: Boolean
    ): Result<PublicProfileBadges> = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext Result.failure(IllegalStateException("Sign in required"))

        // Try Worker first
        val workerPayload = JSONObject().put("badge_id", badgeId).put("equip", equip).toString().toRequestBody(JSON_MEDIA)
        val workerAttempt = runCatching {
            val req = Request.Builder()
                .url("$WORKER_BASE_URL/api/badges/equip")
                .post(workerPayload)
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                val txt = resp.body?.string().orEmpty()
                resp.code to txt
            }
        }.getOrNull()

        val (code, txt) = if (workerAttempt != null && workerAttempt.first in 200..299) {
            workerAttempt
        } else {
            val sbPayload = JSONObject().put("p_badge_id", badgeId).put("p_equip", equip).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url("${SupabaseManager.SUPABASE_URL}/rest/v1/rpc/equip_user_badge")
                .post(sbPayload)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }
        }

        if (code in 200..299) {
            runCatching {
                val parsed = parsePublicBadges(txt)
                saveCachedPublicBadges(context, userId, txt)
                Result.success(parsed)
            }.getOrElse { Result.failure(it) }
        } else {
            val msg = runCatching {
                val o = JSONObject(txt)
                o.optString("message").ifBlank { o.optString("error", "Failed to update badge ($code)") }
            }.getOrElse { "Failed to update badge ($code)" }
            Result.failure(IllegalStateException(msg))
        }
    }

    suspend fun fetchBadgeStats(badgeId: String): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        if (badgeId.isBlank()) return@withContext null
        runCatching {
            val sbPayload = JSONObject().put("p_badge_id", badgeId).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url("${SupabaseManager.SUPABASE_URL}/rest/v1/rpc/get_badge_stats")
                .post(sbPayload)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val o = JSONObject(resp.body?.string().orEmpty())
                o.optInt("holders_count", 0) to o.optInt("equipped_count", 0)
            }
        }.getOrNull()
    }

    suspend fun claimAchievement(
        context: Context,
        token: String,
        userId: String,
        achievementId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext Result.failure(IllegalStateException("Sign in required"))

        val workerPayload = JSONObject().put("achievement_id", achievementId).toString().toRequestBody(JSON_MEDIA)
        val workerAttempt = runCatching {
            val req = Request.Builder()
                .url("$WORKER_BASE_URL/api/achievements/claim")
                .post(workerPayload)
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }
        }.getOrNull()

        val (code, txt) = if (workerAttempt != null && workerAttempt.first in 200..299) {
            workerAttempt
        } else {
            val sbPayload = JSONObject().put("p_achievement_id", achievementId).toString().toRequestBody(JSON_MEDIA)
            val req = Request.Builder()
                .url("${SupabaseManager.SUPABASE_URL}/rest/v1/rpc/claim_achievement")
                .post(sbPayload)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                resp.code to resp.body?.string().orEmpty()
            }
        }

        if (code in 200..299) {
            invalidatePublicCache(context, userId)
            val rewardId = runCatching { JSONObject(txt).optString("reward_badge_id") }.getOrDefault("")
            Result.success(rewardId)
        } else {
            val msg = runCatching {
                val o = JSONObject(txt)
                o.optString("message").ifBlank { o.optString("error", "Cannot claim achievement ($code)") }
            }.getOrElse { "Cannot claim achievement ($code)" }
            Result.failure(IllegalStateException(msg))
        }
    }
}
