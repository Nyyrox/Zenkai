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
    val equippedTitle: String? = null
)

object RankingRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private const val TTL_MS = 5 * 60 * 1000L // 5 minutes
    private var cachedRows: List<RankedUser>? = null
    private var lastFetchTime: Long = 0L

    suspend fun fetchLeaderboard(forceRefresh: Boolean = false): List<RankedUser> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedRows != null && (now - lastFetchTime) < TTL_MS) {
            return@withContext cachedRows!!
        }

        try {
            // First attempt: query by total_xp desc
            val urlPrimary = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?select=id,username,display_name,avatar_url,frame,level,total_xp,name_color,equipped_text_effect,equipped_font_style,equipped_title&username=not.is.null&total_xp=gt.0&order=total_xp.desc&limit=50"
            val req1 = Request.Builder()
                .url(urlPrimary)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .header("Accept", "application/json")
                .build()

            val resp1 = httpClient.newCall(req1).execute()
            val body1 = resp1.body?.string() ?: ""

            var list = parseRankedUsers(body1)

            // If empty (e.g. if database has exp instead of total_xp), fallback to level.desc
            if (list.isEmpty()) {
                val urlFallback = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?select=id,username,display_name,avatar_url,frame,level,total_xp,exp,name_color,equipped_text_effect,equipped_font_style,equipped_title&username=not.is.null&order=level.desc&limit=50"
                val req2 = Request.Builder()
                    .url(urlFallback)
                    .header("apikey", SupabaseManager.ANON_KEY)
                    .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                    .header("Accept", "application/json")
                    .build()
                val resp2 = httpClient.newCall(req2).execute()
                val body2 = resp2.body?.string() ?: ""
                list = parseRankedUsers(body2)
            }

            if (list.isNotEmpty()) {
                cachedRows = list
                lastFetchTime = now
            }
            list
        } catch (_: Exception) {
            cachedRows ?: emptyList()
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
                val level = minOf(obj.optInt("level", 1), 30).coerceAtLeast(1)
                val totalXp = obj.optLong("total_xp", 0L).let {
                    if (it <= 0L) obj.optLong("exp", 0L) else it
                }
                val nameColor = obj.optString("name_color").takeIf { it.isNotBlank() && it != "null" && it != "default" }
                val equippedTextEffect = obj.optString("equipped_text_effect").takeIf { it.isNotBlank() && it != "null" && it != "none" }
                val equippedFontStyle = obj.optString("equipped_font_style").takeIf { it.isNotBlank() && it != "null" && it != "default" }
                val equippedTitle = obj.optString("equipped_title").takeIf { it.isNotBlank() && it != "null" && it != "Otaku" }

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
                        equippedTitle = equippedTitle
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
