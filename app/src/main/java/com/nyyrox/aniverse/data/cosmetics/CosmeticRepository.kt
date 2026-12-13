package com.nyyrox.aniverse.data.cosmetics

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
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class CosmeticCategory(val key: String, val label: String) {
    PROFILE_FRAME("profile_frame", "Profile Frames"),
    AVATAR_FRAME("avatar_frame", "Avatar Rings"),
    PROFILE_BACKGROUND("profile_background", "Backgrounds"),
    NAMEPLATE("nameplate", "Nameplates"),
    THREAD_FRAME("thread_frame", "Thread Frames");

    companion object {
        fun fromKey(k: String?): CosmeticCategory? = entries.firstOrNull { it.key == k?.lowercase() }
    }
}

data class CosmeticItem(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val rarity: String,
    val assetKey: String,
    val unlockType: String,
    val unlockRequirement: Int = 0,
    val price: Int = 0,
    val isAvailable: Boolean = true
) {
    fun unlockLabel(): String = when (unlockType.lowercase()) {
        "free" -> "Starter"
        "purchase" -> if (price > 0) "$price ZC" else "Marketplace"
        "level" -> "Reach Level $unlockRequirement"
        "streak" -> "${unlockRequirement}-day Streak"
        "verified" -> "Verified Account"
        "staff" -> "Staff / Owner"
        "achievement" -> "Achievement"
        else -> "Special"
    }
}

data class UserCustomization(
    val userId: String = "",
    val profileFrameId: String? = null,
    val avatarFrameId: String? = null,
    val profileBackgroundId: String? = null,
    val nameplateId: String? = null,
    val defaultThreadFrameId: String? = null
) {
    fun equippedFor(category: String): String? = when (category) {
        CosmeticCategory.PROFILE_FRAME.key -> profileFrameId
        CosmeticCategory.AVATAR_FRAME.key -> avatarFrameId
        CosmeticCategory.PROFILE_BACKGROUND.key -> profileBackgroundId
        CosmeticCategory.NAMEPLATE.key -> nameplateId
        CosmeticCategory.THREAD_FRAME.key -> defaultThreadFrameId
        else -> null
    }
}

data class CosmeticBundle(
    val items: List<CosmeticItem> = emptyList(),
    val ownedIds: Set<String> = emptySet(),
    val unlockedAtById: Map<String, String> = emptyMap(),
    val customization: UserCustomization = UserCustomization()
)

object CosmeticRepository {
    private val SB_URL get() = SupabaseManager.SUPABASE_URL.trimEnd('/')
    private val SB_ANON get() = SupabaseManager.ANON_KEY

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val PREFS_NAME = "zenkai_cosmetics_cache"
    private var cachedBundle: CosmeticBundle? = null
    private val publicCustomizationCache = ConcurrentHashMap<String, UserCustomization>()

    private fun parseItem(o: JSONObject): CosmeticItem = CosmeticItem(
        id = o.optString("id"),
        name = o.optString("name"),
        description = o.optString("description"),
        category = o.optString("category"),
        rarity = o.optString("rarity", "Common"),
        assetKey = o.optString("asset_key", o.optString("id")),
        unlockType = o.optString("unlock_type", "free"),
        unlockRequirement = o.optInt("unlock_requirement", 0),
        price = o.optInt("price", 0),
        isAvailable = o.optBoolean("is_available", true)
    )

    private fun parseCustomization(o: JSONObject?, fallbackUid: String = ""): UserCustomization {
        if (o == null) return UserCustomization(userId = fallbackUid)
        fun optClean(k: String): String? = o.optString(k).takeIf { it.isNotBlank() && it != "null" }
        return UserCustomization(
            userId = optClean("user_id") ?: fallbackUid,
            profileFrameId = optClean("profile_frame_id"),
            avatarFrameId = optClean("avatar_frame_id"),
            profileBackgroundId = optClean("profile_background_id"),
            nameplateId = optClean("nameplate_id"),
            defaultThreadFrameId = optClean("default_thread_frame_id")
        )
    }

    fun getCachedBundle(context: Context): CosmeticBundle? {
        cachedBundle?.let { return it }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("bundle_json", null) ?: return null
        return runCatching { parseBundleJson(JSONObject(raw)) }.getOrNull()?.also {
            cachedBundle = it
        }
    }

    private fun saveCachedBundle(context: Context, rawJson: String, uid: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("bundle_json", rawJson)
            .putString("bundle_uid", uid)
            .apply()
    }

    fun clearCache(context: Context) {
        cachedBundle = null
        publicCustomizationCache.clear()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun parseBundleJson(root: JSONObject, fallbackUid: String = ""): CosmeticBundle {
        val itemsArr = root.optJSONArray("items") ?: JSONArray()
        val items = buildList {
            for (i in 0 until itemsArr.length()) {
                itemsArr.optJSONObject(i)?.let { add(parseItem(it)) }
            }
        }
        val invArr = root.optJSONArray("inventory") ?: JSONArray()
        val owned = mutableSetOf<String>()
        val unlockedAt = mutableMapOf<String, String>()
        for (i in 0 until invArr.length()) {
            invArr.optJSONObject(i)?.let { row ->
                val cid = row.optString("cosmetic_id")
                if (cid.isNotBlank()) {
                    owned.add(cid)
                    val at = row.optString("unlocked_at")
                    if (at.isNotBlank() && at != "null") unlockedAt[cid] = at
                }
            }
        }
        val custom = parseCustomization(root.optJSONObject("customization"), fallbackUid)
        return CosmeticBundle(items, owned, unlockedAt, custom)
    }

    suspend fun fetchPublicCatalog(): Result<List<CosmeticItem>> = withContext(Dispatchers.IO) {
        if (SB_URL.isBlank() || SB_ANON.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Catalog unavailable"))
        }
        try {
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/cosmetic_items?is_available=eq.true&order=category.asc,unlock_requirement.asc,name.asc")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $SB_ANON")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Could not load catalog (${resp.code})"))
                }
                val arr = JSONArray(resp.body?.string() ?: "[]")
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parseItem(it)) }
                    }
                }
                Result.success(list)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun syncAndFetch(
        context: Context,
        token: String,
        userId: String
    ): Result<CosmeticBundle> = withContext(Dispatchers.IO) {
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to access customization inventory"))
        }
        try {
            val body = JSONObject().put("p_user_id", userId).toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/rpc/sync_and_get_cosmetics")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(msg ?: "Failed to load cosmetics (${resp.code})"))
                }
                val parsed = parseBundleJson(JSONObject(raw), userId)
                cachedBundle = parsed
                publicCustomizationCache[userId] = parsed.customization
                saveCachedBundle(context, raw, userId)
                Result.success(parsed)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun equipCosmetic(
        context: Context,
        token: String,
        userId: String,
        category: String,
        cosmeticId: String?
    ): Result<UserCustomization> = withContext(Dispatchers.IO) {
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to equip cosmetics"))
        }
        try {
            val payload = JSONObject()
                .put("p_user_id", userId)
                .put("p_category", category)
                .put("p_cosmetic_id", cosmeticId ?: "")
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/rpc/equip_cosmetic")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .post(payload)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(msg ?: "Cannot equip cosmetic (${resp.code})"))
                }
                val custom = parseCustomization(JSONObject(raw), userId)
                publicCustomizationCache[userId] = custom
                cachedBundle = cachedBundle?.copy(customization = custom)
                Result.success(custom)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun fetchPublicCustomization(userId: String): UserCustomization = withContext(Dispatchers.IO) {
        if (userId.isBlank() || SB_URL.isBlank() || SB_ANON.isBlank()) return@withContext UserCustomization()
        publicCustomizationCache[userId]?.let { return@withContext it }
        try {
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/user_customization?user_id=eq.${URLEncoder.encode(userId, "UTF-8")}&select=*")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $SB_ANON")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext UserCustomization(userId = userId)
                val arr = JSONArray(resp.body?.string() ?: "[]")
                val row = if (arr.length() > 0) arr.optJSONObject(0) else null
                parseCustomization(row, userId).also { publicCustomizationCache[userId] = it }
            }
        } catch (_: Throwable) {
            UserCustomization(userId = userId)
        }
    }
}
