package com.nyyrox.aniverse.data.ranking

import com.nyyrox.aniverse.data.supabase.SupabaseManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

data class RankedUser(
    val id: String,
    val username: String,
    val name: String,
    val avatarUrl: String?,
    val frame: String?,
    val level: Int,
    val totalXp: Long,
    val nameColor: String? = null,
    val equippedTextEffect: String? = null,
    val equippedFontStyle: String? = null,
    val equippedTitle: String? = null,
    val profileEffect: String? = null
)

object RankingRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private const val TTL_MS = 10 * 60 * 1000L // 10 minutes
    private const val DISK_CACHE_KEY = "ranking_leaderboard_v1"
    private var cachedRows: List<RankedUser>? = null
    private var lastFetchTime: Long = 0L

    suspend fun fetchLeaderboard(forceRefresh: Boolean = false): List<RankedUser> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedRows != null && (now - lastFetchTime) < TTL_MS) {
            return@withContext cachedRows!!
        }
        if (!forceRefresh) {
            com.nyyrox.aniverse.data.supabase.SupabaseLocalCache.getRawJson(DISK_CACHE_KEY, TTL_MS)?.let { diskJson ->
                val diskList = parseRankedUsers(diskJson)
                if (diskList.isNotEmpty()) {
                    cachedRows = diskList
                    lastFetchTime = now
                    return@withContext diskList
                }
            }
        }

        try {
            // First attempt: query by total_xp desc
            val urlPrimary = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?select=id,username,display_name,avatar_url,frame,equipped_frame,level,total_xp,name_color,equipped_text_effect,equipped_font_style,equipped_title&username=not.is.null&total_xp=gt.0&order=total_xp.desc&limit=50"
            val req1 = Request.Builder()
                .url(urlPrimary)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .header("Accept", "application/json")
                .build()

            var rawSaved = ""
            var list = httpClient.newCall(req1).execute().use { resp1 ->
                val body1 = resp1.body?.string() ?: ""
                rawSaved = body1
                parseRankedUsers(body1)
            }

            // If empty, fallback to level.desc
            if (list.isEmpty()) {
                val urlFallback = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?select=id,username,display_name,avatar_url,frame,equipped_frame,level,total_xp,name_color,equipped_text_effect,equipped_font_style,equipped_title&username=not.is.null&order=level.desc&limit=50"
                val req2 = Request.Builder()
                    .url(urlFallback)
                    .header("apikey", SupabaseManager.ANON_KEY)
                    .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                    .header("Accept", "application/json")
                    .build()
                list = httpClient.newCall(req2).execute().use { resp2 ->
                    val body2 = resp2.body?.string() ?: ""
                    rawSaved = body2
                    parseRankedUsers(body2)
                }
            }

            if (list.isNotEmpty()) {
                cachedRows = list
                lastFetchTime = now
                if (rawSaved.startsWith("[")) {
                    com.nyyrox.aniverse.data.supabase.SupabaseLocalCache.putRawJson(DISK_CACHE_KEY, rawSaved)
                }
            }
            list
        } catch (_: Exception) {
            cachedRows ?: com.nyyrox.aniverse.data.supabase.SupabaseLocalCache
                .getRawJson(DISK_CACHE_KEY, Long.MAX_VALUE / 2)
                ?.let { parseRankedUsers(it) }
                ?: emptyList()
        }
    }

    suspend fun fetchMyRank(userId: String, currentTopList: List<RankedUser>? = null): Pair<RankedUser, Int>? = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext null
        val topList = currentTopList ?: cachedRows
        if (topList != null) {
            val idx = topList.indexOfFirst { it.id == userId }
            if (idx >= 0) return@withContext topList[idx] to (idx + 1)
        }
        try {
            val profileUrl = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?select=id,username,display_name,avatar_url,frame,equipped_frame,level,total_xp,name_color,equipped_text_effect,equipped_font_style,equipped_title&id=eq.${java.net.URLEncoder.encode(userId, "UTF-8")}&limit=1"
            val req = Request.Builder()
                .url(profileUrl)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .header("Accept", "application/json")
                .build()
            val me = httpClient.newCall(req).execute().use { resp ->
                parseRankedUsers(resp.body?.string() ?: "").firstOrNull()
            } ?: return@withContext null

            val countUrl = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?select=id&username=not.is.null&total_xp=gt.${me.totalXp}&limit=1"
            val countReq = Request.Builder()
                .url(countUrl)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .header("Prefer", "count=exact")
                .header("Range-Unit", "items")
                .header("Range", "0-0")
                .build()
            val higherCount = httpClient.newCall(countReq).execute().use { resp ->
                val range = resp.header("Content-Range") ?: ""
                range.substringAfter("/", "").toIntOrNull() ?: 0
            }
            me to (higherCount + 1)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseRankedUsers(jsonStr: String): List<RankedUser> {
        if (jsonStr.isBlank() || !jsonStr.startsWith("[")) return emptyList()
        return try {
            val arr = JSONArray(jsonStr)
            val result = mutableListOf<RankedUser>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optString("id", "")
                val username = obj.optString("username", "")
                if (id.isBlank() || username.isBlank()) continue

                val displayName = obj.optString("display_name", "")
                val name = displayName.ifBlank { username }
                val avatarUrl = obj.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" }
                val frame = obj.optString("frame").takeIf { it.isNotBlank() && it != "null" }
                    ?: obj.optString("avatar_decoration").takeIf { it.isNotBlank() && it != "null" }
                    ?: obj.optString("avatar_frame").takeIf { it.isNotBlank() && it != "null" }
                val totalXp = obj.optLong("total_xp", 0L).let {
                    if (it <= 0L) obj.optLong("exp", 0L) else it
                }
                val level = if (totalXp > 0L) {
                    com.nyyrox.aniverse.data.ascension.calculateLevelFromXp(totalXp)
                } else {
                    obj.optInt("level", 1).coerceAtLeast(1)
                }
                val nameColor = obj.optString("name_color").takeIf { it.isNotBlank() && it != "null" && it != "default" }
                val equippedTextEffect = obj.optString("equipped_text_effect").takeIf { it.isNotBlank() && it != "null" && it != "none" }
                    ?: obj.optString("text_effect").takeIf { it.isNotBlank() && it != "null" && it != "none" }
                val equippedFontStyle = obj.optString("equipped_font_style").takeIf { it.isNotBlank() && it != "null" && it != "default" }
                val equippedTitle = obj.optString("equipped_title").takeIf { it.isNotBlank() && it != "null" && it != "Otaku" }
                val profileEffect = obj.optString("profile_effect").takeIf { it.isNotBlank() && it != "null" && it != "none" }

                result.add(
                    RankedUser(
                        id = id,
                        username = username,
                        name = name,
                        avatarUrl = avatarUrl,
                        frame = frame,
                        level = level,
                        totalXp = totalXp,
                        nameColor = nameColor,
                        equippedTextEffect = equippedTextEffect,
                        equippedFontStyle = equippedFontStyle,
                        equippedTitle = equippedTitle,
                        profileEffect = profileEffect
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
