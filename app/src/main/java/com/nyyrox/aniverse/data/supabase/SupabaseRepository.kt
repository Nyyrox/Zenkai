package com.nyyrox.aniverse.data.supabase

import io.github.jan.supabase.auth.auth

import io.github.jan.supabase.auth.providers.Google

import io.github.jan.supabase.auth.providers.builtin.Email

import io.github.jan.supabase.postgrest.postgrest

import io.github.jan.supabase.postgrest.from

import io.github.jan.supabase.postgrest.query.Order

import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.launch

import kotlinx.coroutines.withContext

import kotlinx.serialization.SerialName

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

import kotlinx.serialization.json.buildJsonObject

import kotlinx.serialization.json.buildJsonArray

import kotlinx.serialization.json.add

import kotlinx.serialization.json.put

import okhttp3.MediaType.Companion.toMediaTypeOrNull

import okhttp3.OkHttpClient

import okhttp3.Request

import okhttp3.RequestBody.Companion.toRequestBody

import com.nyyrox.aniverse.data.Provider

@Serializable

data class CloudProfile(

    val id: String = "",

    @SerialName("display_name") val displayName: String? = null,

    val username: String? = null,

    val bio: String? = null,

    @SerialName("bio_font") val bioFont: String? = null,

    @SerialName("avatar_url") val avatarUrl: String? = null,

    @SerialName("banner_url") val bannerUrl: String? = null,

    @SerialName("favorite_anime") val favoriteAnime: String? = null,

    @SerialName("otaku_rank") val otakuRank: String? = "Genin",

    @SerialName("avatar_decoration") val avatarDecoration: String? = null,

    @SerialName("avatar_frame") val avatarFrame: String? = null,

    val frame: String? = null,

    @SerialName("text_effect") val textEffect: String? = null,

    @SerialName("profile_effect") val profileEffect: String? = null,

    @SerialName("banner_theme") val bannerTheme: String? = null,

    @SerialName("nameplate") val nameplate: String? = null,

    @SerialName("nameplate_emoji") val nameplateEmoji: String? = null,

    @SerialName("is_admin") val isAdmin: Boolean? = false,

    val role: String? = null,

    val roles: List<String>? = emptyList(),

    @SerialName("custom_tag") val customTag: String? = null,

    @SerialName("exp") val exp: Long? = 0L,

    @SerialName("level") val level: Int? = 1,

    @SerialName("streak_count") val streakCount: Int? = 1,

    @SerialName("longest_streak") val longestStreak: Int? = 1,

    @SerialName("last_active_date") val lastActiveDate: String? = null,

    @SerialName("banner_effect") val bannerEffect: String? = null,

    @SerialName("anilist_sync") val aniListSync: String? = null,

    @SerialName("mal_sync") val malSync: String? = null,

    @SerialName("time_spent_anime") val timeSpentAnime: Long? = 0L,

    @SerialName("time_spent_manga") val timeSpentManga: Long? = 0L,

    @SerialName("time_spent_novel") val timeSpentNovel: Long? = 0L,

    @SerialName("time_spent_app") val timeSpentApp: Long? = 0L,

    @SerialName("time_spent_total") val timeSpentTotal: Long? = 0L,

    @SerialName("weekly_time_spent") val weeklyTimeSpent: Long? = 0L,

    @SerialName("daily_time_spent") val dailyTimeSpent: Long? = 0L,

    @SerialName("manga_history_json") val mangaHistoryJson: String? = null,

    @SerialName("novel_history_json") val novelHistoryJson: String? = null,

    @SerialName("manga_bookmarks_json") val mangaBookmarksJson: String? = null,

    @SerialName("current_activity") val currentActivity: String? = null,

    @SerialName("current_activity_type") val currentActivityType: String? = null,

    @SerialName("current_activity_target_id") val currentActivityTargetId: String? = null,

    @SerialName("last_seen_at") val lastSeenAt: String? = null,

    @SerialName("is_online") val isOnline: Boolean? = false,

    @SerialName("is_watchlist_private") val isWatchlistPrivate: Boolean? = false,

    @SerialName("watchlist_private") val watchlistPrivate: Boolean? = null,

    @SerialName("is_history_private") val isHistoryPrivate: Boolean? = false,

    @SerialName("is_manga_private") val isMangaPrivate: Boolean? = false,

    @SerialName("is_novel_private") val isNovelPrivate: Boolean? = false,

    @SerialName("created_at") val createdAt: String? = null,

    @SerialName("updated_at") val updatedAt: String? = null,

    @SerialName("total_xp") val totalXp: Long? = 0L,

    @SerialName("name_color") val nameColor: String? = null,

    @SerialName("equipped_text_effect") val equippedTextEffect: String? = null,

    @SerialName("equipped_font_style") val equippedFontStyle: String? = null,

    @SerialName("equipped_title") val equippedTitle: String? = null,

    @SerialName("is_verified") val isVerified: Boolean? = false

)

@Serializable

data class CloudWatchlistItem(

    val id: Long = 0,

    @SerialName("user_id") val userId: String = "",

    @SerialName("anime_id") val animeId: Int = 0,

    val title: String = "",

    val cover: String = "",

    val banner: String? = null,

    val score: Int? = null,

    val genres: List<String>? = emptyList(),

    val episodes: Int? = null,

    val status: String? = "plan_to_watch",

    @SerialName("progress_episode") val progressEpisode: Int? = 0,

    @SerialName("release_year") val releaseYear: String? = null,

    @SerialName("custom_tags") val customTags: List<String>? = emptyList(),

    @SerialName("added_at") val addedAt: String? = null,

    @SerialName("updated_at") val updatedAt: String? = null

)

@Serializable

data class CloudHistoryItem(

    val id: Long = 0,

    @SerialName("user_id") val userId: String = "",

    @SerialName("anime_id") val animeId: Int = 0,

    val title: String = "",

    val cover: String = "",

    val banner: String? = null,

    @SerialName("last_episode") val lastEpisode: Int = 1,

    @SerialName("total_episodes") val totalEpisodes: Int? = null,

    @SerialName("position_ms") val positionMs: Long? = 0L,

    @SerialName("duration_ms") val durationMs: Long? = 0L,

    @SerialName("watched_at") val watchedAt: String? = null

)

@Serializable

data class CloudHistoryUpsertDto(

    @SerialName("user_id") val userId: String,

    @SerialName("anime_id") val animeId: Int,

    val title: String,

    val cover: String,

    val banner: String? = null,

    @SerialName("last_episode") val lastEpisode: Int = 1,

    @SerialName("total_episodes") val totalEpisodes: Int? = null,

    @SerialName("position_ms") val positionMs: Long? = 0L,

    @SerialName("duration_ms") val durationMs: Long? = 0L

)

@Serializable

data class UserSyncProfile(

    val name: String? = null,

    val avatar: String? = null,

    val banner: String? = null,

    val frame: String? = null,

    val bio: String? = null

)

@Serializable

data class WebHistoryItem(

    val id: Int,

    val ep: Int = 1,

    val dur: Long = 0L,

    val pos: Long = 0L,

    val image: String? = null,

    val title: String = "",

    val banner: String? = null,

    val t: Long = 0L,

    val score: Int? = null,

    val episodes: Int? = null,

    val audio: String = "sub",

    val color: String? = null,

    val server: String? = null,

    val year: Int? = null,

    val format: String? = null

)

@Serializable

data class WebWatchlistItem(

    val id: Int,

    val title: String = "",

    val image: String = "",

    val banner: String? = null,

    val status: String = "plan_to_watch",

    val progress: Int = 0,

    val score: Int? = null,

    val episodes: Int? = null,

    val addedAt: Long = 0L,

    val updatedAt: Long = 0L,

    val color: String? = null,

    val year: Int? = null,

    val format: String? = null

)

@Serializable

data class WebReadingItem(

    val id: String = "",

    val title: String = "",

    val cover: String = "",

    val kind: String = "manga",

    val label: String = "",

    val resume: String = "",

    val href: String = "",

    val progress: Int = 0,

    val t: Long = 0L

)

@Serializable
data class UserSyncRow(
    @SerialName("user_id") val userId: String = "",
    val username: String? = null,
    val profile: UserSyncProfile? = null,
    val history: List<WebHistoryItem>? = null,
    val watchlist: List<WebWatchlistItem>? = null,
    val reading: List<WebReadingItem>? = null,
    val prefs: JsonElement? = null,
    @SerialName("custom_lists") val customLists: JsonElement? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

data class CloudWatchlistUpsertDto(

    @SerialName("user_id") val userId: String,

    @SerialName("anime_id") val animeId: Int,

    val title: String,

    val cover: String,

    val banner: String? = null,

    val score: Int? = null,

    val genres: List<String>? = emptyList(),

    val episodes: Int? = null,

    val status: String? = "plan_to_watch",

    @SerialName("progress_episode") val progressEpisode: Int? = 0,

    @SerialName("release_year") val releaseYear: String? = null,

    @SerialName("custom_tags") val customTags: List<String>? = emptyList()

)

@Serializable
data class CommunityPostItem(
    val id: String = "",
    @SerialName("user_id") val userId: String? = null,
    val username: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val frame: String? = null,
    val title: String = "",
    val content: String = "",
    val category: String = "General",
    @SerialName("anime_title") val animeTitle: String? = null,
    @SerialName("anime_id") val animeId: String? = null,
    @SerialName("anime_image") val animeImage: String? = null,
    val likes: Int = 0,
    val pinned: Boolean = false,
    val edited: Boolean? = false,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable

data class CommunityMessage(

    val id: String = "",

    @SerialName("user_id") val userId: String = "",

    val channel: String = "general",

    val message: String = "",

    @SerialName("display_name") val displayName: String? = null,

    val username: String? = null,

    @SerialName("avatar_url") val avatarUrl: String? = null,

    val role: String? = "USER",

    val roles: List<String>? = emptyList(),

    @SerialName("custom_tag") val customTag: String? = null,

    @SerialName("avatar_decoration") val avatarDecoration: String? = null,

    @SerialName("avatar_frame") val avatarFrame: String? = null,

    @SerialName("text_effect") val textEffect: String? = null,

    @SerialName("streak_count") val streakCount: Int? = null,

    @SerialName("reactions") val reactions: Map<String, Int>? = emptyMap(),

    @SerialName("reply_to_id") val replyToId: String? = null,

    @SerialName("reply_to_username") val replyToUsername: String? = null,

    @SerialName("reply_to_text") val replyToText: String? = null,

    @SerialName("reply_to_user_id") val replyToUserId: String? = null,

    @SerialName("is_mention") val isMention: Boolean? = false,

    @SerialName("created_at") val createdAt: String? = null,

    val isPending: Boolean = false

)

@Serializable

data class AppNotification(

    val id: String = "",

    @SerialName("user_id") val userId: String? = null, // null = global

    @SerialName("sender_id") val senderId: String? = null,

    @SerialName("sender_name") val senderName: String? = null,

    @SerialName("sender_avatar") val senderAvatar: String? = null,

    @SerialName("sender_decoration") val senderDecoration: String? = null,

    @SerialName("sender_frame") val senderFrame: String? = null,

    val title: String = "",

    val message: String = "",

    val type: String = "mention", // mention, reply, global, admin, system, reward, alert, announcement, update

    val channel: String? = null,

    @SerialName("target_id") val targetId: String? = null,

    @SerialName("image_url") val imageUrl: String? = null,

    @SerialName("action_url") val actionUrl: String? = null,

    @SerialName("action_label") val actionLabel: String? = null,

    @SerialName("is_claimed") val isClaimed: Boolean = false,

    @SerialName("is_read") val isRead: Boolean = false,

    @SerialName("created_at") val createdAt: String? = null

)

@Serializable

data class AdminUserSearchResult(

    val id: String = "",

    @SerialName("display_name") val displayName: String? = null,

    val username: String? = null,

    @SerialName("avatar_url") val avatarUrl: String? = null,

    val role: String? = "USER",

    val roles: List<String>? = emptyList(),

    val email: String? = null,

    @SerialName("created_at") val createdAt: String? = null

)

@Serializable

data class UserReactionItem(

    @SerialName("message_id") val messageId: String = "",

    val emoji: String = ""

)

@Serializable

data class UserNotificationState(

    @SerialName("notification_id") val notificationId: String = "",

    @SerialName("is_read") val isRead: Boolean = false,

    @SerialName("is_claimed") val isClaimed: Boolean = false

)

@Serializable

data class WelcomeTemplateDto(

    val id: String = "default",

    val title: String = "Welcome to Zenkai",

    val message: String = "Welcome to Zenkai\nWatch Read Explore\nHave a happy journey",

    @SerialName("image_url") val imageUrl: String? = null,

    @SerialName("action_label") val actionLabel: String? = null,

    @SerialName("action_url") val actionUrl: String? = null,

    @SerialName("exp_reward") val expReward: Long? = 100L

)

@Serializable

data class CloudStreamingServer(

    val id: String = "",

    val name: String = "",

    val pattern: String = "",

    @SerialName("server_badge") val serverBadge: String = "HD",

    @SerialName("is_direct_stream") val isDirectStream: Boolean = false,

    @SerialName("is_embed_only") val isEmbedOnly: Boolean = false,

    @SerialName("is_multi_audio") val isMultiAudio: Boolean = false,

    @SerialName("is_active") val isActive: Boolean = true,

    @SerialName("sort_order") val sortOrder: Int = 0

)

@Serializable

data class CloudWorkerConfig(

    val key: String = "",

    val value: String = "",

    val description: String? = null,

    @SerialName("is_active") val isActive: Boolean = true

)

class SupabaseRepository {

    companion object {
        private const val COMPACT_PROFILE_SELECT =
            "id,username,display_name,avatar_url,frame,equipped_frame,level,total_xp,login_streak,last_login_date,equipped_title,equipped_text_effect,equipped_font_style,name_color,watchlist_private,is_verified,created_at,updated_at"

        private val sharedHttp = OkHttpClient.Builder()
            .connectTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    private val client = SupabaseManager.client

    suspend fun signUpWithEmail(email: String, password: String, displayName: String = "", birthYear: Int? = null): Result<String> {

        return try {

            client.auth.signUpWith(Email) {

                this.email = email

                this.password = password

                if (displayName.isNotBlank() || birthYear != null) {

                    this.data = buildJsonObject {

                        if (displayName.isNotBlank()) put("display_name", displayName)
                        if (birthYear != null) put("birth_year", birthYear)

                    }

                }

            }

            // Auto sign in to guarantee an active authenticated session

            try {

                client.auth.signInWith(Email) {

                    this.email = email

                    this.password = password

                }

            } catch (_: Exception) { }

            val userId = client.auth.currentUserOrNull()?.id ?: ""

            Result.success(userId)

        } catch (e: Exception) {

            Result.failure(e)

        }

    }

    fun getBirthYearFromMetadata(): Int? {
        return try {
            val raw = client.auth.currentUserOrNull()?.userMetadata?.get("birth_year")?.toString()
            raw?.replace("\"", "")?.toIntOrNull()?.takeIf { it >= 1900 }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun updateBirthYear(year: Int): Result<Unit> {
        return try {
            client.auth.updateUser {
                data = buildJsonObject {
                    put("birth_year", year)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<String> {

        return try {

            client.auth.signInWith(Email) {

                this.email = email

                this.password = password

            }

            Result.success(client.auth.currentUserOrNull()?.id ?: "")

        } catch (e: Exception) {

            Result.failure(e)

        }

    }

    suspend fun signInWithGoogle() {

        try {

            client.auth.signInWith(Google)

        } catch (e: Exception) {

            e.printStackTrace()

        }

    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<String> {

        return try {

            client.auth.signInWith(io.github.jan.supabase.auth.providers.builtin.IDToken) {

                provider = Google

                this.idToken = idToken

            }

            Result.success(client.auth.currentUserOrNull()?.id ?: "")

        } catch (e: Exception) {

            Result.failure(e)

        }

    }

    suspend fun signOut() {
        try {
            SupabaseLocalCache.clearAllUserCaches()
            client.auth.signOut()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getCurrentUserId(): String? {

        return client.auth.currentUserOrNull()?.id

    }

    fun getCurrentUserEmail(): String? {

        return client.auth.currentUserOrNull()?.email

    }

    fun getAuthState(): AuthState {

        val user = client.auth.currentUserOrNull()

        return if (user != null) {

            AuthState.LoggedIn(user.id, user.email)

        } else {

            AuthState.LoggedOut

        }

    }

    suspend fun refreshSession() {

        try {

            client.auth.refreshCurrentSession()

        } catch (e: Exception) {

            e.printStackTrace()

        }

    }

    suspend fun getProfile(userId: String, forceRefresh: Boolean = false): CloudProfile? {
        if (!forceRefresh) {
            SupabaseLocalCache.getProfile(userId, SupabaseLocalCache.TTL_PROFILE_SELF_MS)?.let { return it }
        }
        return try {
            val res = client.postgrest.from("profiles")
                .select { filter { eq("id", userId) } }
                .decodeSingleOrNull<CloudProfile>()
            if (res != null) SupabaseLocalCache.putProfile(res)
            res
        } catch (e: Exception) {
            e.printStackTrace()
            SupabaseLocalCache.getProfile(userId, Long.MAX_VALUE / 2)
        }
    }

    private fun cleanJsonString(obj: org.json.JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val s = obj.optString(key).trim()
        return if (s.isBlank() || s.equals("null", true) || s.equals("undefined", true)) null else s
    }

    fun parseCloudProfileFromJson(obj: org.json.JSONObject): CloudProfile {
        val id = obj.optString("id").ifBlank { obj.optString("user_id", "") }
        val username = cleanJsonString(obj, "username")
        val displayName = cleanJsonString(obj, "display_name") ?: username ?: "Otaku"
        val avatarUrl = cleanJsonString(obj, "avatar_url")
        val bannerUrl = cleanJsonString(obj, "banner_url")
        val frame = cleanJsonString(obj, "frame") ?: cleanJsonString(obj, "equipped_frame") ?: cleanJsonString(obj, "avatar_frame")
        val bio = cleanJsonString(obj, "bio")
        val totalXp = obj.optLong("total_xp", obj.optLong("exp", 0L))
        val level = obj.optInt("level", 1)
        val streakCount = obj.optInt("login_streak", obj.optInt("streak_count", 1)).coerceAtLeast(1)
        val lastActiveDate = cleanJsonString(obj, "last_login_date") ?: cleanJsonString(obj, "last_active_date")
        val equippedTitle = cleanJsonString(obj, "equipped_title")
        val equippedTextEffect = cleanJsonString(obj, "equipped_text_effect") ?: cleanJsonString(obj, "text_effect")
        val equippedFontStyle = cleanJsonString(obj, "equipped_font_style")
        val nameColor = cleanJsonString(obj, "name_color")
        val isWatchlistPrivate = obj.optBoolean("watchlist_private", obj.optBoolean("is_watchlist_private", false))
        val isVerified = obj.optBoolean("is_verified", false)
        val createdAt = cleanJsonString(obj, "created_at")
        val updatedAt = cleanJsonString(obj, "updated_at")

        return CloudProfile(
            id = id,
            displayName = displayName,
            username = username,
            bio = bio,
            avatarUrl = avatarUrl,
            bannerUrl = bannerUrl,
            avatarFrame = frame,
            frame = frame,
            totalXp = totalXp,
            level = level,
            streakCount = streakCount,
            lastActiveDate = lastActiveDate,
            equippedTitle = equippedTitle,
            equippedTextEffect = equippedTextEffect,
            equippedFontStyle = equippedFontStyle,
            nameColor = nameColor,
            isWatchlistPrivate = isWatchlistPrivate,
            isVerified = isVerified,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    suspend fun getPublicProfile(userId: String, forceRefresh: Boolean = false): CloudProfile? = withContext(Dispatchers.IO) {
        val raw = userId.trim()
        val match = Regex("""^(.*?)\s*\(@([^)]+)\)$""").find(raw)
        val extractedName = match?.groupValues?.get(1)?.trim()
        val extractedHandle = match?.groupValues?.get(2)?.trim()
        val clean = (extractedHandle ?: raw).removePrefix("@").trim()
        if (clean.isBlank()) return@withContext null

        if (!forceRefresh) {
            SupabaseLocalCache.getProfile(clean, SupabaseLocalCache.TTL_PROFILE_PUBLIC_MS)?.let {
                return@withContext it
            }
        }

        try {
            val isUuid = clean.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))

            // 1. Direct OkHttp query on profiles
            val queryUrl = if (isUuid) {
                "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?id=eq.$clean&select=*&limit=1"
            } else if (!extractedName.isNullOrBlank() && extractedName != clean) {
                "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?or=(username.ilike.${android.net.Uri.encode(clean)},display_name.ilike.${android.net.Uri.encode(clean)},display_name.ilike.${android.net.Uri.encode(extractedName)},username.ilike.${android.net.Uri.encode(extractedName)})&select=*&limit=1"
            } else {
                "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?or=(username.ilike.${android.net.Uri.encode(clean)},display_name.ilike.${android.net.Uri.encode(clean)})&select=*&limit=1"
            }
            val req = okhttp3.Request.Builder()
                .url(queryUrl)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .build()
            sharedHttp.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: ""
                if (resp.isSuccessful && body.isNotBlank()) {
                    val arr = org.json.JSONArray(body)
                    if (arr.length() > 0) {
                        val parsed = parseCloudProfileFromJson(arr.getJSONObject(0))
                        SupabaseLocalCache.putProfile(parsed)
                        return@withContext parsed
                    }
                }
            }

            // Fallback to user_sync — select ONLY profile columns (never 1MB+ watchlist/history blobs!)
            val syncUrl = if (isUuid) {
                "${SupabaseManager.SUPABASE_URL}/rest/v1/user_sync?user_id=eq.$clean&select=user_id,username,profile&limit=1"
            } else {
                "${SupabaseManager.SUPABASE_URL}/rest/v1/user_sync?username=ilike.${android.net.Uri.encode(clean)}&select=user_id,username,profile&limit=1"
            }
            val syncReq = okhttp3.Request.Builder()
                .url(syncUrl)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .build()
            sharedHttp.newCall(syncReq).execute().use { syncResp ->
                val syncBody = syncResp.body?.string() ?: ""
                if (syncResp.isSuccessful && syncBody.isNotBlank()) {
                    val syncArr = org.json.JSONArray(syncBody)
                    if (syncArr.length() > 0) {
                        val syncObj = syncArr.getJSONObject(0)
                        val profObj = syncObj.optJSONObject("profile")
                        if (profObj != null) {
                            val parsed = parseCloudProfileFromJson(profObj).copy(
                                id = syncObj.optString("user_id", clean),
                                username = cleanJsonString(syncObj, "username") ?: clean
                            )
                            SupabaseLocalCache.putProfile(parsed)
                            return@withContext parsed
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        SupabaseLocalCache.getProfile(clean, Long.MAX_VALUE / 2)
    }

    suspend fun isUsernameAvailable(username: String, currentUserId: String? = null): Boolean = withContext(Dispatchers.IO) {

        val clean = username.trim().lowercase().removePrefix("@")

        if (clean.isBlank()) return@withContext false

        try {

            val list = client.postgrest.from("profiles")

                .select {

                    filter {

                        ilike("username", clean)

                    }

                }

                .decodeList<CloudProfile>()

            if (currentUserId != null) {

                list.none { it.id != currentUserId }

            } else {

                list.isEmpty()

            }

        } catch (e: Exception) {

            true

        }

    }

    suspend fun getProfilesByIds(userIds: List<String>): Map<String, CloudProfile> = withContext(Dispatchers.IO) {
        val cleanIds = userIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return@withContext emptyMap()
        val result = mutableMapOf<String, CloudProfile>()
        val missingIds = mutableListOf<String>()

        for (id in cleanIds) {
            val cached = SupabaseLocalCache.getProfile(id, SupabaseLocalCache.TTL_PROFILE_PUBLIC_MS)
            if (cached != null) {
                result[cached.id] = cached
                cached.username?.takeIf { it.isNotBlank() }?.let { u ->
                    result[u.lowercase().removePrefix("@")] = cached
                }
            } else {
                missingIds.add(id)
            }
        }
        if (missingIds.isEmpty()) return@withContext result

        try {
            val url = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?id=in.(${missingIds.joinToString(",")})&select=$COMPACT_PROFILE_SELECT"
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .build()
            sharedHttp.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: ""
                if (resp.isSuccessful && body.isNotBlank()) {
                    val arr = org.json.JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val p = parseCloudProfileFromJson(arr.getJSONObject(i))
                        SupabaseLocalCache.putProfile(p)
                        result[p.id] = p
                        p.username?.takeIf { it.isNotBlank() }?.let { u ->
                            result[u.lowercase().removePrefix("@")] = p
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        result
    }

    suspend fun getProfilesByUsernames(usernames: List<String>): Map<String, CloudProfile> = withContext(Dispatchers.IO) {
        val cleanUsernames = usernames.map { it.trim().lowercase().removePrefix("@") }.filter { it.isNotBlank() }.distinct()
        if (cleanUsernames.isEmpty()) return@withContext emptyMap()
        val result = mutableMapOf<String, CloudProfile>()
        val missingHandles = mutableListOf<String>()

        for (u in cleanUsernames) {
            val cached = SupabaseLocalCache.getProfile(u, SupabaseLocalCache.TTL_PROFILE_PUBLIC_MS)
            if (cached != null) {
                result[cached.id] = cached
                result[u] = cached
            } else {
                missingHandles.add(u)
            }
        }
        if (missingHandles.isEmpty()) return@withContext result

        try {
            val url = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?username=in.(${missingHandles.joinToString(",")})&select=$COMPACT_PROFILE_SELECT"
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .build()
            sharedHttp.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: ""
                if (resp.isSuccessful && body.isNotBlank()) {
                    val arr = org.json.JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val p = parseCloudProfileFromJson(arr.getJSONObject(i))
                        SupabaseLocalCache.putProfile(p)
                        result[p.id] = p
                        p.username?.takeIf { it.isNotBlank() }?.let { u ->
                            result[u.lowercase().removePrefix("@")] = p
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        result
    }

    fun getAuthToken(): String? {
        return client.auth.currentSessionOrNull()?.accessToken
    }

    suspend fun getValidAuthToken(forceRefresh: Boolean = false): String? {
        val session = client.auth.currentSessionOrNull()
        val expMs = session?.expiresAt?.toEpochMilliseconds() ?: 0L
        val isExpiring = session == null || expMs <= System.currentTimeMillis() + 60_000L
        if (forceRefresh || isExpiring) {
            runCatching { client.auth.refreshCurrentSession() }
        }
        return client.auth.currentSessionOrNull()?.accessToken
    }

    suspend fun updateProfile(

        userId: String,

        displayName: String? = null,

        username: String? = null,

        bio: String? = null,

        bioFont: String? = null,

        avatarUrl: String? = null,

        bannerUrl: String? = null,

        favoriteAnime: String? = null,

        otakuRank: String? = null,

        customTag: String? = null,

        roles: List<String>? = null,

        avatarDecoration: String? = null,

        profileEffect: String? = null,

        bannerTheme: String? = null,

        nameplate: String? = null,

        bannerEffect: String? = null,

        exp: Long? = null,

        level: Int? = null,

        streakCount: Int? = null,

        longestStreak: Int? = null,

        lastActiveDate: String? = null,

        aniListSync: String? = null,

        malSync: String? = null,

        timeSpentAnime: Long? = null,

        timeSpentManga: Long? = null,

        timeSpentNovel: Long? = null,

        timeSpentApp: Long? = null,

        timeSpentTotal: Long? = null,

        weeklyTimeSpent: Long? = null,

        dailyTimeSpent: Long? = null,

        mangaHistoryJson: String? = null,

        novelHistoryJson: String? = null,

        mangaBookmarksJson: String? = null,

        currentActivity: String? = null,

        currentActivityType: String? = null,

        currentActivityTargetId: String? = null,

        lastSeenAt: String? = null,

        isOnline: Boolean? = null,

        isWatchlistPrivate: Boolean? = null,

        isHistoryPrivate: Boolean? = null,

        isMangaPrivate: Boolean? = null,

        isNovelPrivate: Boolean? = null,

        nameColor: String? = null,

        equippedTextEffect: String? = null,

        equippedFontStyle: String? = null,

        equippedTitle: String? = null,

        totalXp: Long? = null

    ) {

        try {

            val nowIso = java.time.Instant.now().toString()

            val effFrame = avatarDecoration

            val effectiveXp = totalXp ?: exp
            val mapOfChanges = buildJsonObject {
                displayName?.let { put("display_name", it) }
                username?.let { put("username", it.trim().lowercase().removePrefix("@")) }
                bio?.let { put("bio", it) }
                avatarUrl?.let { put("avatar_url", it) }
                bannerUrl?.let { put("banner_url", it) }
                effFrame?.let {
                    put("frame", it)
                    put("equipped_frame", it)
                }
                nameColor?.let { put("name_color", if (it == "default") kotlinx.serialization.json.JsonNull else kotlinx.serialization.json.JsonPrimitive(it)) }
                equippedTextEffect?.let {
                    put("equipped_text_effect", if (it == "none") kotlinx.serialization.json.JsonNull else kotlinx.serialization.json.JsonPrimitive(it))
                }
                equippedFontStyle?.let { put("equipped_font_style", if (it == "default") kotlinx.serialization.json.JsonNull else kotlinx.serialization.json.JsonPrimitive(it)) }
                equippedTitle?.let { put("equipped_title", if (it == "Otaku") kotlinx.serialization.json.JsonNull else kotlinx.serialization.json.JsonPrimitive(it)) }
                effectiveXp?.let {
                    put("total_xp", it)
                    val lvl = level ?: com.nyyrox.aniverse.data.ascension.calculateLevelFromXp(it)
                    put("level", lvl)
                } ?: level?.let {
                    put("level", it)
                }
                streakCount?.let { put("login_streak", it) }
                lastActiveDate?.let { put("last_login_date", it) }
                isWatchlistPrivate?.let {
                    put("watchlist_private", it)
                }
                put("updated_at", nowIso)
            }

            // Skip empty PATCHes where only updated_at was added (prevents no-op write loops!)
            if (mapOfChanges.size > 1) {
                val token = getValidAuthToken() ?: client.auth.currentSessionOrNull()?.accessToken ?: SupabaseManager.ANON_KEY

                // 1. Primary: Direct OkHttp PATCH to Supabase REST endpoint with User Bearer JWT
                try {
                    val mediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
                    val reqBuilder = okhttp3.Request.Builder()
                        .url("${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?id=eq.$userId")
                        .patch(mapOfChanges.toString().toRequestBody(mediaType))
                        .header("apikey", SupabaseManager.ANON_KEY)
                        .header("Prefer", "return=minimal")
                        .header("Authorization", "Bearer $token")
                    sharedHttp.newCall(reqBuilder.build()).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw java.io.IOException("PATCH profiles failed: ${resp.code}")
                        }
                    }
                } catch (e: Exception) {
                    // Fallback to client.postgrest
                    try {
                        client.postgrest.from("profiles")
                            .update(mapOfChanges) { filter { eq("id", userId) } }
                    } catch (_: Exception) {}
                }

                // 2. Only update user_sync when actual profile-card or username fields changed
                //    (Never hit user_sync with empty `{}` on pure XP/level/streak updates!)
                val syncProfile = buildJsonObject {
                    displayName?.let { put("name", it) }
                    avatarUrl?.let { put("avatar", it) }
                    bannerUrl?.let { put("banner", it) }
                    effFrame?.let { put("frame", it) }
                    bio?.let { put("bio", it) }
                    nameColor?.let { put("nameColor", it) }
                    equippedTextEffect?.let { put("textEffect", it) }
                    equippedFontStyle?.let { put("fontStyle", it) }
                    equippedTitle?.let { put("equippedTitle", it) }
                }

                if (syncProfile.isNotEmpty() || username != null) {
                    try {
                        client.postgrest.from("user_sync").update(buildJsonObject {
                            if (syncProfile.isNotEmpty()) put("profile", syncProfile)
                            username?.let { put("username", it.trim().lowercase().removePrefix("@")) }
                            put("updated_at", nowIso)
                        }) { filter { eq("user_id", userId) } }
                    } catch (_: Exception) {}
                }
                SupabaseLocalCache.invalidateProfile(userId, username)
            }

        } catch (e: Exception) {

            e.printStackTrace()

        }

    }

    data class DailyStreakRpcResult(
        val success: Boolean,
        val streak: Int,
        val xpAwarded: Int,
        val newTotalXp: Long?,
        val newLevel: Int?,
        val lastLoginDate: String?
    )

    suspend fun checkDailyLoginStreak(clientDate: String): DailyStreakRpcResult? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val uid = getCurrentUserId() ?: return@withContext null
            val token = getValidAuthToken()
                ?: client.auth.currentSessionOrNull()?.accessToken
                ?: return@withContext null
            try {
                val mediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
                val bodyJson = org.json.JSONObject()
                    .put("p_client_date", clientDate)
                    .toString()
                val req = okhttp3.Request.Builder()
                    .url("${SupabaseManager.SUPABASE_URL}/rest/v1/rpc/check_daily_login_streak")
                    .post(bodyJson.toRequestBody(mediaType))
                    .header("apikey", SupabaseManager.ANON_KEY)
                    .header("Authorization", "Bearer $token")
                    .build()
                sharedHttp.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful || raw.isBlank()) return@withContext null
                    val obj = org.json.JSONObject(raw)
                    val ok = obj.optBoolean("success", false)
                    if (!ok) return@withContext null
                    val streak = obj.optInt("streak", 1).coerceAtLeast(1)
                    val xpAwarded = obj.optInt("xp_awarded", 0)
                    val newXp = if (obj.has("new_total_xp") && !obj.isNull("new_total_xp")) obj.optLong("new_total_xp") else null
                    val newLvl = if (obj.has("new_level") && !obj.isNull("new_level")) obj.optInt("new_level") else null
                    val lastDate = cleanJsonString(obj, "last_login_date") ?: clientDate
                    if (xpAwarded > 0) {
                        SupabaseLocalCache.invalidateProfile(uid, null)
                    }
                    DailyStreakRpcResult(
                        success = true,
                        streak = streak,
                        xpAwarded = xpAwarded,
                        newTotalXp = newXp,
                        newLevel = newLvl,
                        lastLoginDate = lastDate
                    )
                }
            } catch (_: Throwable) {
                null
            }
        }

    suspend fun updateDecorations(

        userId: String,

        avatarDecoration: String?,

        avatarFrame: String? = null,

        textEffect: String? = null,

        profileEffect: String? = null,

        bannerTheme: String? = null,

        nameplate: String? = null,

        nameplateEmoji: String? = null,

        bannerEffect: String? = null

    ) {

        try {

            val effFrame = avatarDecoration

            val nowIso = java.time.Instant.now().toString()

            val mapOfChanges = buildJsonObject {

                effFrame?.let { put("frame", it) }

                put("updated_at", nowIso)

            }

            client.postgrest.from("profiles")

                .update(mapOfChanges) { filter { eq("id", userId) } }

            try {

                val syncProf = buildJsonObject {

                    effFrame?.let { put("frame", it) }

                }

                client.postgrest.from("user_sync").update(buildJsonObject {

                    put("profile", syncProf)

                    put("updated_at", nowIso)

                }) { filter { eq("user_id", userId) } }

            } catch (_: Exception) {}

        } catch (e: Exception) {

            e.printStackTrace()

        }

    }

    suspend fun pushUserSync(

        userId: String,

        username: String? = null,

        profile: UserSyncProfile,

        history: List<WebHistoryItem>,

        watchlist: List<WebWatchlistItem>,

        reading: List<WebReadingItem>,

        syncPrefs: JsonElement? = null

    ): Boolean = withContext(Dispatchers.IO) {

        try {

            val nowIso = java.time.Instant.now().toString()

            val existingPrefs = syncPrefs ?: SupabaseLocalCache.getAnyUserSync(userId)?.prefs

            val syncDto = UserSyncRow(

                userId = userId,

                username = username,

                profile = profile,

                history = history,

                watchlist = watchlist,

                reading = reading,

                prefs = existingPrefs,

                updatedAt = nowIso

            )

            client.postgrest.from("user_sync").upsert(syncDto) {

                onConflict = "user_id"

            }

            SupabaseLocalCache.putUserSync(userId, syncDto)

            // Also keep public.profiles in sync

            val profilePayload = buildJsonObject {

                put("id", userId)

                username?.let { put("username", it) }

                profile.name?.let { put("display_name", it) }

                profile.avatar?.let { put("avatar_url", it) }

                profile.banner?.let { put("banner_url", it) }

                profile.frame?.let { put("frame", it) }

                profile.bio?.let { put("bio", it) }

                put("updated_at", nowIso)

            }

            client.postgrest.from("profiles").upsert(profilePayload) {

                onConflict = "id"

            }

            true

        } catch (e: Exception) {

            e.printStackTrace()

            false

        }

    }

    suspend fun fetchUserSync(userId: String, forceRefresh: Boolean = false): UserSyncRow? = withContext(Dispatchers.IO) {
        val cleanId = userId.trim()
        if (cleanId.isBlank() || cleanId == "guest") return@withContext null

        if (!forceRefresh) {
            SupabaseLocalCache.getFreshUserSync(cleanId)?.let { return@withContext it }
        }

        // Tiny ~45-byte updated_at probe before downloading up to 1.2 MB user_sync JSON
        val cachedUpdatedAt = SupabaseLocalCache.getUserSyncUpdatedAt(cleanId)
        val cachedFull = SupabaseLocalCache.getAnyUserSync(cleanId)
        if (!forceRefresh && !cachedUpdatedAt.isNullOrBlank() && cachedFull != null) {
            try {
                val token = client.auth.currentSessionOrNull()?.accessToken ?: SupabaseManager.ANON_KEY
                val probeUrl = "${SupabaseManager.SUPABASE_URL}/rest/v1/user_sync?user_id=eq.$cleanId&select=updated_at&limit=1"
                val probeReq = okhttp3.Request.Builder()
                    .url(probeUrl)
                    .header("apikey", SupabaseManager.ANON_KEY)
                    .header("Authorization", "Bearer $token")
                    .build()
                sharedHttp.newCall(probeReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && body.startsWith("[")) {
                        val arr = org.json.JSONArray(body)
                        if (arr.length() > 0) {
                            val remoteUpdated = arr.getJSONObject(0).optString("updated_at", "")
                            if (remoteUpdated.isNotBlank() && remoteUpdated == cachedUpdatedAt) {
                                SupabaseLocalCache.touchUserSyncTimestamp(cleanId)
                                return@withContext cachedFull
                            }
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val postgrestResult = client.postgrest.from("user_sync")
                .select { filter { eq("user_id", cleanId) } }
            val decoded = try {
                postgrestResult.decodeSingleOrNull<UserSyncRow>()
            } catch (e: Exception) {
                val raw = postgrestResult.data
                val jsonParser = SupabaseManager.json
                val list = jsonParser.decodeFromString<List<UserSyncRow>>(raw)
                list.firstOrNull()
            }
            if (decoded != null) {
                SupabaseLocalCache.putUserSync(cleanId, decoded)
            }
            decoded ?: cachedFull
        } catch (e: Exception) {
            android.util.Log.e("SupabaseRepo", "fetchUserSync failed for $cleanId", e)
            cachedFull
        }
    }

    suspend fun fetchWatchlist(userId: String): List<CloudWatchlistItem> = withContext(Dispatchers.IO) {
        val raw = userId.trim()
        val match = Regex("""^(.*?)\s*\(@([^)]+)\)$""").find(raw)
        val extractedHandle = match?.groupValues?.get(2)?.trim()
        val cleanId = (extractedHandle ?: raw).removePrefix("@").trim()
        if (cleanId.isBlank() || cleanId == "guest") return@withContext emptyList()
        try {
            val currentUserId = SupabaseManager.client.auth.currentSessionOrNull()?.user?.id
            val isUuid = cleanId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))
            val targetProfile = getPublicProfile(cleanId)
            val resolvedUid = if (isUuid) cleanId else targetProfile?.id?.takeIf { it.isNotBlank() }

            if (!resolvedUid.isNullOrBlank()) {
                val isSelf = currentUserId != null && currentUserId == resolvedUid
                val isPrivate = targetProfile?.isWatchlistPrivate == true

                // Strictly enforce privacy: if another user's watchlist is private, NEVER query or return watchlist data
                if (!isSelf && isPrivate) {
                    return@withContext emptyList()
                }

                val okClient = okhttp3.OkHttpClient()

                // 1. Primary: Web app public_watchlists table (JSON array in 'watchlist' column)
                try {
                    val pwUrl = "${SupabaseManager.SUPABASE_URL}/rest/v1/public_watchlists?user_id=eq.$resolvedUid&select=watchlist,is_private,custom_lists"
                    val req = okhttp3.Request.Builder()
                        .url(pwUrl)
                        .header("apikey", SupabaseManager.ANON_KEY)
                        .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                        .build()
                    val resp = okClient.newCall(req).execute()
                    val body = resp.body?.string() ?: ""
                    if (resp.isSuccessful && body.isNotBlank()) {
                        val arr = org.json.JSONArray(body)
                        if (arr.length() > 0) {
                            val row = arr.getJSONObject(0)
                            val rowIsPrivate = row.optBoolean("is_private", false)
                            if (!isSelf && rowIsPrivate) {
                                return@withContext emptyList()
                            }
                            val wlArr = row.optJSONArray("watchlist")
                            if (wlArr != null && wlArr.length() > 0) {
                                val list = mutableListOf<CloudWatchlistItem>()
                                for (i in 0 until wlArr.length()) {
                                    val item = wlArr.getJSONObject(i)
                                    val animeId = item.optInt("id", item.optInt("animeId", 0))
                                    if (animeId > 0) {
                                        list.add(
                                            CloudWatchlistItem(
                                                id = animeId.toLong(),
                                                userId = resolvedUid,
                                                animeId = animeId,
                                                title = item.optString("title", ""),
                                                cover = item.optString("image", item.optString("cover", "")),
                                                banner = cleanJsonString(item, "banner"),
                                                score = if (item.has("score") && !item.isNull("score")) item.optInt("score") else null,
                                                episodes = if (item.has("episodes") && !item.isNull("episodes")) item.optInt("episodes") else null,
                                                status = cleanJsonString(item, "status") ?: "plan_to_watch",
                                                progressEpisode = if (item.has("progress") && !item.isNull("progress")) item.optInt("progress") else null,
                                                addedAt = cleanJsonString(item, "addedAt") ?: System.currentTimeMillis().toString(),
                                                updatedAt = cleanJsonString(item, "updatedAt") ?: System.currentTimeMillis().toString()
                                            )
                                        )
                                    }
                                }
                                if (list.isNotEmpty()) return@withContext list
                            }
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SupabaseRepo", "public_watchlists fetch error", e)
                }

                // 2. Fallback: user_sync table with resolved UUID (ONLY accessible by authenticated account owner)
                if (isSelf) {
                    try {
                        val sync = fetchUserSync(resolvedUid)
                        if (sync?.watchlist != null && sync.watchlist.isNotEmpty()) {
                            return@withContext sync.watchlist.map { item ->
                                CloudWatchlistItem(
                                    userId = resolvedUid,
                                    animeId = item.id,
                                    title = item.title,
                                    cover = item.image,
                                    banner = item.banner,
                                    score = item.score,
                                    genres = emptyList(),
                                    episodes = item.episodes,
                                    status = item.status,
                                    progressEpisode = item.progress,
                                    addedAt = item.addedAt.toString(),
                                    updatedAt = item.updatedAt.toString()
                                )
                            }
                        }
                    } catch (_: Exception) {}
                }

                // 3. Fallback: individual rows in public.watchlist table (ONLY accessible by authenticated account owner)
                if (isSelf) {
                    try {
                    val url = "${SupabaseManager.SUPABASE_URL}/rest/v1/watchlist?user_id=eq.$resolvedUid&select=*&order=updated_at.desc&limit=250"
                    val req = okhttp3.Request.Builder()
                        .url(url)
                        .header("apikey", SupabaseManager.ANON_KEY)
                        .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                        .build()
                    val resp = okClient.newCall(req).execute()
                    val body = resp.body?.string() ?: ""
                    if (resp.isSuccessful && body.isNotBlank()) {
                        val arr = org.json.JSONArray(body)
                        val list = mutableListOf<CloudWatchlistItem>()
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            list.add(
                                CloudWatchlistItem(
                                    id = o.optLong("id", 0L),
                                    userId = o.optString("user_id", resolvedUid),
                                    animeId = o.optInt("anime_id", 0),
                                    title = o.optString("title", ""),
                                    cover = o.optString("cover", ""),
                                    banner = cleanJsonString(o, "banner"),
                                    score = if (o.has("score") && !o.isNull("score")) o.optInt("score") else null,
                                    episodes = if (o.has("episodes") && !o.isNull("episodes")) o.optInt("episodes") else null,
                                    status = cleanJsonString(o, "status"),
                                    progressEpisode = if (o.has("progress_episode") && !o.isNull("progress_episode")) o.optInt("progress_episode") else null,
                                    addedAt = cleanJsonString(o, "added_at"),
                                    updatedAt = cleanJsonString(o, "updated_at")
                                )
                            )
                        }
                        if (list.isNotEmpty()) return@withContext list
                    }
                } catch (_: Exception) {}
            }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        emptyList()
    }

    suspend fun upsertWatchlistItem(userId: String, item: CloudWatchlistItem) {

        // user_sync handles watchlist storage

    }

    suspend fun deleteWatchlistItem(userId: String, animeId: Int) = withContext(Dispatchers.IO) {
        val cleanId = userId.trim()
        if (cleanId.isBlank() || cleanId == "guest") return@withContext
        try {
            try {
                client.postgrest.from("watchlist").delete {
                    filter {
                        eq("user_id", cleanId)
                        eq("anime_id", animeId)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("SupabaseRepo", "Failed to delete from watchlist table", e)
            }

            val currentSync = fetchUserSync(cleanId)
            if (currentSync != null && currentSync.watchlist != null) {
                val updatedWatchlist = currentSync.watchlist.filterNot { it.id == animeId }
                val nowIso = java.time.Instant.now().toString()
                client.postgrest.from("user_sync").update(buildJsonObject {
                    put("watchlist", SupabaseManager.json.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(WebWatchlistItem.serializer()), updatedWatchlist))
                    put("updated_at", nowIso)
                }) {
                    filter { eq("user_id", cleanId) }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("SupabaseRepo", "Failed to deleteWatchlistItem for $cleanId, animeId=$animeId", e)
        }
    }

    suspend fun syncWatchlist(userId: String, localItems: List<CloudWatchlistItem>) {

        // user_sync handles watchlist storage

    }

    suspend fun fetchWatchHistory(userId: String): List<CloudHistoryItem> {

        return try {

            val sync = fetchUserSync(userId)

            sync?.history?.map { item ->

                CloudHistoryItem(

                    userId = userId,

                    animeId = item.id,

                    title = item.title,

                    cover = item.image ?: "",

                    banner = item.banner,

                    lastEpisode = item.ep,

                    totalEpisodes = item.episodes,

                    positionMs = item.pos * 1000L,

                    durationMs = item.dur * 1000L,

                    watchedAt = item.t.toString()

                )

            } ?: emptyList()

        } catch (e: Exception) {

            e.printStackTrace()

            emptyList()

        }

    }

    suspend fun upsertWatchHistory(userId: String, item: CloudHistoryItem) {

        // user_sync handles watch history storage

    }

    suspend fun deleteWatchHistory(userId: String, animeId: Int) = withContext(Dispatchers.IO) {
        val cleanId = userId.trim()
        if (cleanId.isBlank() || cleanId == "guest") return@withContext
        try {
            try {
                client.postgrest.from("watch_history").delete {
                    filter {
                        eq("user_id", cleanId)
                        eq("anime_id", animeId)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("SupabaseRepo", "Failed to delete from watch_history table", e)
            }

            val currentSync = fetchUserSync(cleanId)
            if (currentSync != null && currentSync.history != null) {
                val updatedHistory = currentSync.history.filterNot { it.id == animeId }
                val nowIso = java.time.Instant.now().toString()
                client.postgrest.from("user_sync").update(buildJsonObject {
                    put("history", SupabaseManager.json.encodeToJsonElement(kotlinx.serialization.builtins.ListSerializer(WebHistoryItem.serializer()), updatedHistory))
                    put("updated_at", nowIso)
                }) {
                    filter { eq("user_id", cleanId) }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("SupabaseRepo", "Failed to deleteWatchHistory for $cleanId, animeId=$animeId", e)
        }
    }

    suspend fun syncWatchHistory(userId: String, localItems: List<CloudHistoryItem>) {

        // user_sync handles watch history storage

    }

    suspend fun uploadImage(userId: String, bytes: ByteArray, mimeType: String = "image/jpeg", prefix: String = "avatar"): Result<String> {

        return withContext(Dispatchers.IO) {

            try {

                // 1. Max 30 MB limit check

                val maxBytes = 30L * 1024 * 1024 // 31,457,280 bytes

                if (bytes.size > maxBytes) {

                    val mb = String.format("%.2f", bytes.size / (1024.0 * 1024.0))

                    return@withContext Result.failure(Exception("File size exceeds 30MB limit (${mb}MB)"))

                }

                val effectiveUserId = if (userId.isNotBlank()) userId else "local_user"
                val token = client.auth.currentSessionOrNull()?.accessToken ?: SupabaseManager.ANON_KEY

                val ext = when {
                    mimeType.contains("gif", ignoreCase = true) -> "gif"
                    mimeType.contains("png", ignoreCase = true) -> "png"
                    mimeType.contains("webp", ignoreCase = true) -> "webp"
                    else -> "jpg"
                }

                val fileName = "${effectiveUserId}_${prefix}_${System.currentTimeMillis()}.$ext"
                val mediaType = mimeType.toMediaTypeOrNull()
                val targets = listOf(
                    "user_uploads/$fileName",
                    "share-cards/user_uploads/$fileName"
                )
                var lastErr = "Unknown error"
                for (objectPath in targets) {
                    val uploadUrl = "${SupabaseManager.SUPABASE_URL}/storage/v1/object/$objectPath"
                    val uploadRequest = Request.Builder()
                        .url(uploadUrl)
                        .addHeader("apikey", SupabaseManager.ANON_KEY)
                        .addHeader("Authorization", "Bearer $token")
                        .addHeader("x-upsert", "true")
                        .addHeader("Content-Type", mimeType)
                        .post(bytes.toRequestBody(mediaType))
                        .build()

                    sharedHttp.newCall(uploadRequest).execute().use { response ->
                        if (response.isSuccessful) {
                            val publicUrl = "${SupabaseManager.SUPABASE_URL}/storage/v1/object/public/$objectPath"
                            return@withContext Result.success(publicUrl)
                        } else {
                            lastErr = response.body?.string() ?: "HTTP ${response.code}"
                        }
                    }
                }
                Result.failure(Exception("Upload failed ($lastErr)"))

            } catch (e: Exception) {

                Result.failure(e)

            }

        }

    }

    fun channelToCategory(channel: String): String = when (channel.lowercase().trim()) {
        "general" -> "General"
        "episode-talk", "episodetalk" -> "Episode Talk"
        "recommendations" -> "Recommendations"
        "theories" -> "Theories"
        else -> channel.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    suspend fun fetchCommunityMessages(channel: String = "general", limitCount: Long = 80): List<CommunityMessage> {
        val cat = channelToCategory(channel)
        // 1. First try web-aligned community_posts table
        try {
            val posts = client.postgrest.from("community_posts")
                .select {
                    filter { eq("category", cat) }
                    order("created_at", Order.DESCENDING)
                    limit(limitCount)
                }
                .decodeList<CommunityPostItem>()

            if (posts.isNotEmpty()) {
                return posts.reversed().map { p ->
                    CommunityMessage(
                        id = p.id,
                        userId = p.userId ?: "",
                        channel = channel,
                        message = p.content,
                        displayName = p.username,
                        username = p.username,
                        avatarUrl = p.avatarUrl,
                        avatarDecoration = p.frame,
                        avatarFrame = p.frame,
                        reactions = if (p.likes > 0) mapOf("❤️" to p.likes) else emptyMap(),
                        createdAt = p.createdAt
                    )
                }
            }
        } catch (_: Exception) {
            // Fallback to legacy community_messages below
        }

        // 2. Fallback to community_messages only if table isn't known missing (prevents 404 spam)
        if (SupabaseLocalCache.isNegativeCached("community_messages")) {
            return emptyList()
        }
        return try {
            val msgs = client.postgrest.from("community_messages")
                .select {
                    filter { eq("channel", channel) }
                    order("created_at", Order.DESCENDING)
                    limit(limitCount)
                }
                .decodeList<CommunityMessage>()

            msgs.reversed()
        } catch (e: Exception) {
            SupabaseLocalCache.markNegativeCached("community_messages")
            emptyList()
        }
    }

    private fun isValidUuid(str: String?): Boolean {

        if (str.isNullOrBlank()) return false

        return try {

            java.util.UUID.fromString(str.trim())

            true

        } catch (_: Exception) {

            false

        }

    }

    suspend fun sendCommunityMessage(

        channel: String = "general",

        messageText: String,

        profile: com.nyyrox.aniverse.data.UserProfile,

        replyToId: String? = null,

        replyToUsername: String? = null,

        replyToText: String? = null,

        replyToUserId: String? = null,

        isMention: Boolean = false

    ): Result<Unit> {

        return try {

            val authId = client.auth.currentUserOrNull()?.id

            val profileId = profile.id?.takeIf { it.isNotBlank() }

            val currentUserId = when {

                isValidUuid(authId) -> authId!!

                isValidUuid(profileId) -> profileId!!

                !profileId.isNullOrBlank() -> java.util.UUID.nameUUIDFromBytes(profileId.toByteArray()).toString()

                else -> java.util.UUID.randomUUID().toString()

            }

            try {

                val payload = buildJsonObject {

                    put("user_id", currentUserId)

                    put("channel", channel)

                    put("message", messageText.trim())

                    put("display_name", profile.displayName.ifBlank { "Otaku" })

                    put("username", profile.username ?: "")

                    put("avatar_url", profile.avatarUrl ?: "")

                    put("role", profile.role ?: "USER")

                    if (profile.roles.isNotEmpty()) {

                        put("roles", buildJsonArray { profile.roles.forEach { add(it) } })

                    }

                    profile.customTag?.let { put("custom_tag", it) }

                    profile.avatarDecorationId?.let { put("avatar_decoration", it) }

                    profile.avatarFrameId?.let { put("avatar_frame", it) }

                    profile.textEffectId?.let { put("text_effect", it) }

                    if (profile.streakCount > 0) put("streak_count", profile.streakCount)

                    if (!replyToId.isNullOrBlank() && isValidUuid(replyToId)) {

                        put("reply_to_id", replyToId.trim())

                        put("reply_to_username", replyToUsername ?: "")

                        put("reply_to_text", replyToText ?: "")

                        if (!replyToUserId.isNullOrBlank() && isValidUuid(replyToUserId)) {

                            put("reply_to_user_id", replyToUserId.trim())

                        }

                        put("is_mention", isMention)

                    }

                }

                client.postgrest.from("community_messages").insert(payload)

            } catch (inner: Exception) {

                // Fallback to essential columns in case custom columns are missing in PostgREST schema cache

                val basicPayload = buildJsonObject {

                    put("user_id", currentUserId)

                    put("channel", channel)

                    put("message", messageText.trim())

                    put("display_name", profile.displayName.ifBlank { "Otaku" })

                    put("username", profile.username ?: "")

                    put("avatar_url", profile.avatarUrl ?: "")

                    put("role", profile.role ?: "USER")

                    if (!replyToId.isNullOrBlank() && isValidUuid(replyToId)) {

                        put("reply_to_id", replyToId.trim())

                        put("reply_to_username", replyToUsername ?: "")

                        put("reply_to_text", replyToText ?: "")

                    }

                }

                client.postgrest.from("community_messages").insert(basicPayload)

            }

            // Also mirror post to web-aligned community_posts table so web users see it immediately
            try {
                val postPayload = buildJsonObject {
                    put("user_id", currentUserId)
                    put("title", "Chat")
                    put("content", messageText.trim())
                    val formattedAuthor = if (!profile.username.isNullOrBlank()) {
                        "${profile.displayName.ifBlank { "Otaku" }} (@${profile.username.removePrefix("@")})"
                    } else {
                        profile.displayName.ifBlank { "Otaku" }
                    }
                    put("username", formattedAuthor)
                    profile.avatarUrl?.let { put("avatar_url", it) }
                    (profile.avatarDecorationId ?: profile.avatarFrameId)?.let { put("frame", it) }
                    put("category", channelToCategory(channel))
                    put("likes", 0)
                    put("pinned", false)
                    put("edited", false)
                }
                client.postgrest.from("community_posts").insert(postPayload)
            } catch (_: Exception) {
                // Ignore if community_posts table has RLS policy restriction or schema mismatch
            }

            // If mention is enabled, dispatch in-app/push notification to the mentioned user

            if (isMention && !replyToUserId.isNullOrBlank() && isValidUuid(replyToUserId) && replyToUserId != currentUserId) {

                try {

                    val notifPreview = formatNotificationPreview(messageText.trim())

                    val notifPayload = buildJsonObject {

                        put("user_id", replyToUserId.trim())

                        put("sender_id", currentUserId)

                        put("sender_name", profile.displayName.ifBlank { profile.username ?: "Otaku" })

                        put("sender_avatar", profile.avatarUrl ?: "")

                        profile.avatarDecorationId?.let { put("sender_decoration", it) }

                        profile.avatarFrameId?.let { put("sender_frame", it) }

                        put("title", "Mentioned you in #$channel")

                        put("message", notifPreview)

                        put("type", "mention")

                        put("channel", channel)

                        if (!replyToId.isNullOrBlank() && isValidUuid(replyToId)) {

                            put("target_id", replyToId.trim())

                        }

                        put("is_read", false)

                    }

                    client.postgrest.from("notifications").insert(notifPayload)

                } catch (ne: Exception) {

                    ne.printStackTrace()

                }

            }

            Result.success(Unit)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun editCommunityMessage(

        messageId: String,

        newMessageText: String

    ): Result<Unit> {

        return try {

            val currentUserId = client.auth.currentUserOrNull()?.id

                ?: return Result.failure(IllegalStateException("Please sign in to edit messages"))

            client.postgrest.from("community_messages")

                .update(mapOf("message" to newMessageText.trim())) {

                    filter {

                        eq("id", messageId)

                    }

                }

            Result.success(Unit)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun deleteCommunityMessage(

        messageId: String

    ): Result<Unit> {

        return try {

            val currentUserId = client.auth.currentUserOrNull()?.id

                ?: return Result.failure(IllegalStateException("Please sign in to delete messages"))

            client.postgrest.from("community_messages")

                .delete {

                    filter {

                        eq("id", messageId)

                    }

                }

            Result.success(Unit)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun toggleCommunityReaction(

        messageId: String,

        emoji: String

    ): Result<Unit> {

        return try {

            val currentUserId = client.auth.currentUserOrNull()?.id

                ?: return Result.failure(IllegalStateException("Please sign in to react"))

            client.postgrest.rpc(

                "toggle_community_reaction",

                buildJsonObject {

                    put("p_message_id", messageId)

                    put("p_emoji", emoji)

                }

            )

            Result.success(Unit)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun fetchUserReactions(messageIds: List<String>): Map<String, Set<String>> {

        if (messageIds.isEmpty()) return emptyMap()

        return try {

            val response = client.postgrest.rpc(

                "get_user_community_reactions",

                buildJsonObject {

                    put("p_message_ids", buildJsonArray { messageIds.forEach { add(it) } })

                }

            ).decodeList<UserReactionItem>()

            val map = mutableMapOf<String, MutableSet<String>>()

            response.forEach { item ->

                map.getOrPut(item.messageId) { mutableSetOf() }.add(item.emoji)

            }

            map

        } catch (e: Exception) {

            e.printStackTrace()

            emptyMap()

        }

    }

    // ── Notifications System Methods ──────────────────────────────

    suspend fun fetchNotifications(userId: String?, forceRefresh: Boolean = false): List<AppNotification> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val cacheUid = userId?.takeIf { it.isNotBlank() } ?: "anon"
        if (!forceRefresh) {
            SupabaseLocalCache.getNotifications(cacheUid, SupabaseLocalCache.TTL_NOTIFICATIONS_MS)?.let {
                return@withContext it
            }
        }

        return@withContext try {
            val url = buildString {
                append("${SupabaseManager.SUPABASE_URL}/rest/v1/notifications?")
                if (!userId.isNullOrBlank()) {
                    append("or=(user_id.is.null,user_id.eq.$userId)&")
                } else {
                    append("user_id=is.null&")
                }
                append("order=created_at.desc&limit=25")
            }
            val token = client.auth.currentSessionOrNull()?.accessToken ?: SupabaseManager.ANON_KEY
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer $token")
                .build()
            val rawNotifs = sharedHttp.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful && body.startsWith("[")) {
                    SupabaseManager.json.decodeFromString(
                        kotlinx.serialization.builtins.ListSerializer(AppNotification.serializer()),
                        body
                    )
                } else {
                    emptyList()
                }
            }

            val notifs = rawNotifs.filter { notif ->
                notif.userId.isNullOrBlank() || (!userId.isNullOrBlank() && notif.userId == userId)
            }

            val finalNotifs = if (!userId.isNullOrBlank() && notifs.isNotEmpty()) {
                val states = try {
                    client.postgrest.from("user_notification_states")
                        .select {
                            filter {
                                eq("user_id", userId)
                            }
                        }
                        .decodeList<UserNotificationState>()
                } catch (_: Exception) {
                    emptyList()
                }

                if (states.isNotEmpty()) {
                    val stateMap = states.associateBy { it.notificationId }
                    notifs.map { notif ->
                        val userState = stateMap[notif.id]
                        if (userState != null) {
                            notif.copy(
                                isRead = notif.isRead || userState.isRead,
                                isClaimed = notif.isClaimed || userState.isClaimed
                            )
                        } else {
                            notif
                        }
                    }
                } else {
                    notifs
                }
            } else {
                notifs
            }

            SupabaseLocalCache.putNotifications(cacheUid, finalNotifs)
            finalNotifs
        } catch (e: Exception) {
            e.printStackTrace()
            SupabaseLocalCache.getNotifications(cacheUid, Long.MAX_VALUE / 2) ?: emptyList()
        }
    }

    suspend fun markNotificationAsRead(id: String, userId: String? = null): Result<Unit> {

        return try {

            client.postgrest.rpc(

                "mark_notification_read",

                buildJsonObject {

                    put("p_notification_id", id)

                }

            )

            if (!userId.isNullOrBlank()) {

                try {

                    client.postgrest.from("user_notification_states").upsert(

                        mapOf(

                            "user_id" to userId,

                            "notification_id" to id,

                            "is_read" to true

                        )

                    )

                } catch (_: Exception) {}

            }

            Result.success(Unit)

        } catch (e: Exception) {

            try {

                client.postgrest.from("notifications")

                    .update(mapOf("is_read" to true)) {

                        filter { eq("id", id) }

                    }

                if (!userId.isNullOrBlank()) {

                    try {

                        client.postgrest.from("user_notification_states").upsert(

                            mapOf(

                                "user_id" to userId,

                                "notification_id" to id,

                                "is_read" to true

                            )

                        )

                    } catch (_: Exception) {}

                }

                Result.success(Unit)

            } catch (e2: Exception) {

                e2.printStackTrace()

                Result.failure(e2)

            }

        }

    }

    suspend fun markAllNotificationsAsRead(userId: String, notifIds: List<String> = emptyList()): Result<Unit> {

        return try {

            client.postgrest.rpc("mark_all_notifications_read")

            if (notifIds.isNotEmpty()) {

                try {

                    val statesToInsert = notifIds.map { notifId ->

                        mapOf(

                            "user_id" to userId,

                            "notification_id" to notifId,

                            "is_read" to true

                        )

                    }

                    client.postgrest.from("user_notification_states").upsert(statesToInsert)

                } catch (_: Exception) {}

            }

            Result.success(Unit)

        } catch (e: Exception) {

            try {

                client.postgrest.from("notifications")

                    .update(mapOf("is_read" to true)) {

                        filter {

                            eq("user_id", userId)

                            eq("is_read", false)

                        }

                    }

                if (notifIds.isNotEmpty()) {

                    try {

                        val statesToInsert = notifIds.map { notifId ->

                            mapOf(

                                "user_id" to userId,

                                "notification_id" to notifId,

                                "is_read" to true

                            )

                        }

                        client.postgrest.from("user_notification_states").upsert(statesToInsert)

                    } catch (_: Exception) {}

                }

                Result.success(Unit)

            } catch (e2: Exception) {

                e2.printStackTrace()

                Result.failure(e2)

            }

        }

    }

    suspend fun deleteNotification(id: String, userId: String? = null): Result<Unit> {

        return try {

            client.postgrest.from("notifications")

                .delete {

                    filter { eq("id", id) }

                }

            if (!userId.isNullOrBlank()) {

                try {

                    client.postgrest.from("user_notification_states").upsert(

                        mapOf(

                            "user_id" to userId,

                            "notification_id" to id,

                            "is_read" to true

                        )

                    )

                } catch (_: Exception) {}

            }

            Result.success(Unit)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun adminSearchUsers(queryText: String): List<AdminUserSearchResult> {

        if (queryText.isBlank()) return emptyList()

        return try {

            client.postgrest.rpc(

                "admin_search_users",

                buildJsonObject {

                    put("p_query", queryText.trim())

                }

            ).decodeList<AdminUserSearchResult>()

        } catch (e: Exception) {

            e.printStackTrace()

            emptyList()

        }

    }

    suspend fun markNotificationClaimed(id: String): Result<Unit> {

        return try {

            client.postgrest.rpc(

                "claim_notification_reward",

                buildJsonObject {

                    put("p_notification_id", id)

                }

            )

            Result.success(Unit)

        } catch (e: Exception) {

            try {

                client.postgrest.from("notifications")

                    .update(mapOf("is_claimed" to true, "is_read" to true)) {

                        filter { eq("id", id) }

                    }

                Result.success(Unit)

            } catch (e2: Exception) {

                e2.printStackTrace()

                Result.failure(e2)

            }

        }

    }

    suspend fun sendAdminBroadcast(

        title: String,

        message: String,

        type: String = "global",

        imageUrl: String? = null,

        actionUrl: String? = null,

        actionLabel: String? = null,

        senderProfile: com.nyyrox.aniverse.data.UserProfile

    ): Result<Unit> {

        return try {

            val currentUserId = client.auth.currentUserOrNull()?.id

            val payload = buildJsonObject {

                put("user_id", null as String?)

                if (currentUserId != null) put("sender_id", currentUserId)

                put("sender_name", senderProfile.displayName.ifBlank { "ZENKAI Staff" })

                put("sender_avatar", senderProfile.avatarUrl)

                senderProfile.avatarDecorationId?.let { put("sender_decoration", it) }

                senderProfile.avatarFrameId?.let { put("sender_frame", it) }

                put("title", title.trim())

                put("message", message.trim())

                put("type", type)

                if (!imageUrl.isNullOrBlank()) put("image_url", imageUrl.trim())

                if (!actionUrl.isNullOrBlank()) put("action_url", actionUrl.trim())

                if (!actionLabel.isNullOrBlank()) put("action_label", actionLabel.trim())

                put("is_claimed", false)

                put("is_read", false)

            }

            client.postgrest.from("notifications").insert(payload)

            Result.success(Unit)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun sendAdminDirectNotification(

        targetUserId: String,

        title: String,

        message: String,

        type: String = "admin",

        imageUrl: String? = null,

        actionUrl: String? = null,

        actionLabel: String? = null,

        senderProfile: com.nyyrox.aniverse.data.UserProfile

    ): Result<Unit> {

        return try {

            val currentUserId = client.auth.currentUserOrNull()?.id

            val payload = buildJsonObject {

                put("user_id", targetUserId)

                if (currentUserId != null) put("sender_id", currentUserId)

                put("sender_name", senderProfile.displayName.ifBlank { "ZENKAI Staff" })

                put("sender_avatar", senderProfile.avatarUrl)

                senderProfile.avatarDecorationId?.let { put("sender_decoration", it) }

                senderProfile.avatarFrameId?.let { put("sender_frame", it) }

                put("title", title.trim())

                put("message", message.trim())

                put("type", type)

                if (!imageUrl.isNullOrBlank()) put("image_url", imageUrl.trim())

                if (!actionUrl.isNullOrBlank()) put("action_url", actionUrl.trim())

                if (!actionLabel.isNullOrBlank()) put("action_label", actionLabel.trim())

                put("is_claimed", false)

                put("is_read", false)

            }

            client.postgrest.from("notifications").insert(payload)

            Result.success(Unit)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun updateUserRolesAndAdmin(

        userId: String,

        isAdmin: Boolean,

        roles: List<String>,

        primaryRole: String? = null

    ): Boolean {

        return try {

            val calculatedRole = primaryRole ?: when {

                roles.contains("OWNER") -> "OWNER"

                isAdmin || roles.contains("ADMIN") -> "ADMIN"

                roles.contains("MODERATOR") -> "MODERATOR"

                roles.contains("VIP") -> "VIP"

                else -> "MEMBER"

            }

            val changes = buildJsonObject {

                put("is_admin", isAdmin)

                put("role", calculatedRole)

                put("roles", buildJsonArray { roles.forEach { add(it) } })

            }

            client.postgrest.from("profiles")

                .update(changes) { filter { eq("id", userId) } }

            true

        } catch (e: Exception) {

            e.printStackTrace()

            false

        }

    }

    suspend fun fetchWelcomeTemplate(): com.nyyrox.aniverse.data.WelcomeNotificationConfig? {
        if (SupabaseLocalCache.isNegativeCached("welcome_template")) {
            return null
        }
        SupabaseLocalCache.getRawJson("welcome_template", SupabaseLocalCache.TTL_CONFIG_MS)?.let { cachedJson ->
            try {
                val item = SupabaseManager.json.decodeFromString<WelcomeTemplateDto>(cachedJson)
                return com.nyyrox.aniverse.data.WelcomeNotificationConfig(
                    title = item.title.ifBlank { "Welcome to Zenkai" },
                    message = item.message.ifBlank { "Welcome to Zenkai\nWatch Read Explore\nHave a happy journey" },
                    imageUrl = item.imageUrl.orEmpty(),
                    actionLabel = item.actionLabel ?: "Claim +100 Starter EXP",
                    actionUrl = item.actionUrl ?: "zenkai://rewards/welcome"
                )
            } catch (_: Exception) {}
        }

        return try {
            val list = client.postgrest.from("welcome_template")
                .select {
                    filter { eq("id", "default") }
                    limit(1)
                }.decodeList<WelcomeTemplateDto>()

            val item = list.firstOrNull()
            if (item == null) {
                SupabaseLocalCache.markNegativeCached("welcome_template")
                return null
            }
            try {
                SupabaseLocalCache.putRawJson(
                    "welcome_template",
                    SupabaseManager.json.encodeToString(WelcomeTemplateDto.serializer(), item)
                )
            } catch (_: Exception) {}

            com.nyyrox.aniverse.data.WelcomeNotificationConfig(
                title = item.title.ifBlank { "Welcome to Zenkai" },
                message = item.message.ifBlank { "Welcome to Zenkai\nWatch Read Explore\nHave a happy journey" },
                imageUrl = item.imageUrl.orEmpty(),
                actionLabel = item.actionLabel ?: "Claim +100 Starter EXP",
                actionUrl = item.actionUrl ?: "zenkai://rewards/welcome"
            )
        } catch (e: Exception) {
            SupabaseLocalCache.markNegativeCached("welcome_template")
            null
        }
    }

    suspend fun saveWelcomeTemplate(config: com.nyyrox.aniverse.data.WelcomeNotificationConfig): Boolean {

        return try {

            val payload = buildJsonObject {

                put("id", "default")

                put("title", config.title.trim().ifBlank { "Welcome to Zenkai" })

                put("message", config.message.trim().ifBlank { "Welcome to Zenkai\nWatch Read Explore\nHave a happy journey" })

                put("image_url", config.imageUrl.trim())

                put("action_label", config.actionLabel.trim().ifBlank { "Claim +100 Starter EXP" })

                put("action_url", config.actionUrl.trim().ifBlank { "zenkai://rewards/welcome" })

                put("updated_at", com.nyyrox.aniverse.util.DateTimeUtils.getCurrentIsoUtc())

            }

            client.postgrest.from("welcome_template").upsert(payload)

            true

        } catch (e: Exception) {

            e.printStackTrace()

            false

        }

    }

    // ── Social, Presence & Direct Messaging ──────────────────────────────

    fun getDmChannelId(userA: String, userB: String): String {

        return if (userA < userB) "dm_${userA}_$userB" else "dm_${userB}_$userA"

    }

    suspend fun updateUserActivity(

        userId: String,

        activity: String?,

        activityType: String? = null,

        targetId: String? = null,

        isOnline: Boolean = true

    ) {

        // Disabled: Activity status tracking removed per user request to conserve Supabase quota/cache

        return

    }

    suspend fun searchUsers(query: String, limit: Int = 30): List<CloudProfile> {

        val q = query.trim()

        if (q.isBlank()) return emptyList()

        return try {

            client.postgrest.from("profiles")

                .select {

                    filter {

                        or {

                            ilike("username", "%$q%")

                            ilike("display_name", "%$q%")

                        }

                    }

                    limit(limit.toLong())

                }

                .decodeList<CloudProfile>()

        } catch (e: Exception) {

            e.printStackTrace()

            emptyList()

        }

    }

    suspend fun fetchActiveUsers(limit: Int = 40): List<CloudProfile> {

        return try {

            client.postgrest.from("profiles")

                .select {

                    order("last_seen_at", Order.DESCENDING)

                    limit(limit.toLong())

                }

                .decodeList<CloudProfile>()

        } catch (e: Exception) {

            e.printStackTrace()

            emptyList()

        }

    }

    suspend fun fetchWatchTimeRankings(timeframe: String = "weekly", limit: Int = 100): List<CloudProfile> = withContext(Dispatchers.IO) {
        val column = when (timeframe.lowercase()) {
            "day", "daily" -> "daily_time_spent"
            "week", "weekly" -> "weekly_time_spent"
            else -> "time_spent_total"
        }
        val cacheKey = "watch_${column}_$limit"
        SupabaseLocalCache.getLeaderboard(cacheKey)?.let { return@withContext it }

        try {
            val url = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?select=$COMPACT_PROFILE_SELECT&username=not.is.null&total_xp=gt.0&order=total_xp.desc&limit=$limit"
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .build()
            sharedHttp.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful && body.startsWith("[")) {
                    val arr = org.json.JSONArray(body)
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            add(parseCloudProfileFromJson(arr.getJSONObject(i)))
                        }
                    }.sortedByDescending { it.totalXp ?: it.exp ?: 0L }.take(limit)
                    if (list.isNotEmpty()) {
                        SupabaseLocalCache.putLeaderboard(cacheKey, list)
                    }
                    return@withContext list
                }
            }
            emptyList()
        } catch (e: Exception) {
            e.printStackTrace()
            SupabaseLocalCache.getLeaderboard(cacheKey, Long.MAX_VALUE / 2) ?: emptyList()
        }
    }

    suspend fun fetchXpLeaderboard(limit: Int = 100): List<CloudProfile> = withContext(Dispatchers.IO) {
        val cacheKey = "xp_$limit"
        SupabaseLocalCache.getLeaderboard(cacheKey)?.let { return@withContext it }

        try {
            val url = "${SupabaseManager.SUPABASE_URL}/rest/v1/profiles?select=$COMPACT_PROFILE_SELECT&username=not.is.null&total_xp=gt.0&order=total_xp.desc&limit=$limit"
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${SupabaseManager.ANON_KEY}")
                .build()
            sharedHttp.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful && body.startsWith("[")) {
                    val arr = org.json.JSONArray(body)
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val p = parseCloudProfileFromJson(arr.getJSONObject(i))
                            if (!p.username.isNullOrBlank() && (p.totalXp ?: p.exp ?: 0L) > 0L) add(p)
                        }
                    }.sortedByDescending { it.totalXp ?: it.exp ?: 0L }.take(limit)
                    if (list.isNotEmpty()) {
                        SupabaseLocalCache.putLeaderboard(cacheKey, list)
                    }
                    return@withContext list
                }
            }
            emptyList()
        } catch (e: Exception) {
            e.printStackTrace()
            SupabaseLocalCache.getLeaderboard(cacheKey, Long.MAX_VALUE / 2) ?: emptyList()
        }
    }

    suspend fun loadDirectMessages(dmChannel: String, limit: Int = 100): List<CommunityMessage> {
        return try {
            val msgs = client.postgrest.from("community_messages")
                .select {
                    filter {
                        eq("channel", dmChannel)
                    }
                    order("created_at", Order.DESCENDING)
                    limit(limit.toLong())
                }
                .decodeList<CommunityMessage>()
            msgs.reversed()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun loadDirectMessagesForUsers(myUserId: String, partnerUserId: String, limit: Int = 100): List<CommunityMessage> = withContext(Dispatchers.IO) {
        val resolvedPartnerUid = if (partnerUserId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))) {
            partnerUserId
        } else {
            getPublicProfile(partnerUserId)?.id ?: partnerUserId
        }

        val dmChannel = getDmChannelId(myUserId, resolvedPartnerUid)
        val cachedMsgs = SupabaseLocalCache.getDirectMessages(dmChannel).orEmpty()
        val lastCachedCreatedAt = cachedMsgs.lastOrNull { !it.isPending }?.createdAt?.takeIf { it.isNotBlank() }

        val deltaList = mutableListOf<CommunityMessage>()
        var fetchedOk = false

        // 1. Primary: direct_messages table (delta fetch when cache has messages!)
        try {
            val token = client.auth.currentSessionOrNull()?.accessToken ?: SupabaseManager.ANON_KEY
            val pairFilter = "or=(and(sender_id.eq.$myUserId,receiver_id.eq.$resolvedPartnerUid),and(sender_id.eq.$resolvedPartnerUid,receiver_id.eq.$myUserId))"
            val sinceParam = if (lastCachedCreatedAt != null) "&created_at=gt.${android.net.Uri.encode(lastCachedCreatedAt)}" else ""
            val url = "${SupabaseManager.SUPABASE_URL}/rest/v1/direct_messages?$pairFilter$sinceParam&select=id,sender_id,content,created_at&order=created_at.asc&limit=$limit"
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer $token")
                .build()
            sharedHttp.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: ""
                if (resp.isSuccessful && body.isNotBlank()) {
                    fetchedOk = true
                    val arr = org.json.JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val sId = o.optString("sender_id")
                        deltaList.add(
                            CommunityMessage(
                                id = o.optString("id", o.optLong("id", 0L).toString()),
                                userId = sId,
                                channel = "dm",
                                message = o.optString("content", ""),
                                createdAt = cleanJsonString(o, "created_at")
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val combined = if (lastCachedCreatedAt != null && fetchedOk) {
            if (deltaList.isEmpty()) {
                cachedMsgs
            } else {
                val existingIds = cachedMsgs.map { it.id }.toSet()
                val merged = (cachedMsgs + deltaList.filter { it.id !in existingIds }).sortedBy { it.createdAt ?: "" }
                SupabaseLocalCache.putDirectMessages(dmChannel, merged)
                merged
            }
        } else if (fetchedOk) {
            // Only hit legacy community_messages if direct_messages had zero results AND table isn't negative-cached
            if (deltaList.isEmpty() && !SupabaseLocalCache.isNegativeCached("community_messages")) {
                try {
                    val legacy = loadDirectMessages(dmChannel, limit)
                    if (legacy.isNotEmpty()) {
                        SupabaseLocalCache.putDirectMessages(dmChannel, legacy)
                        return@withContext legacy
                    }
                } catch (_: Exception) {
                    SupabaseLocalCache.markNegativeCached("community_messages")
                }
            }
            SupabaseLocalCache.putDirectMessages(dmChannel, deltaList)
            deltaList
        } else {
            cachedMsgs
        }
        combined
    }

    private fun formatNotificationPreview(text: String): String {

        val clean = text.trim()

        if (clean.contains("[GIF|")) {

            val payload = clean.substringAfter("[GIF|").substringBefore("]")

            val parts = payload.split("|")

            val title = parts.getOrNull(1)?.trim()

            val comment = clean.replace("\\[GIF\\|.*?\\]".toRegex(), "").trim()

            return when {

                !title.isNullOrBlank() && comment.isNotBlank() -> "🎬 GIF: $title • $comment"

                !title.isNullOrBlank() -> "🎬 GIF: $title"

                comment.isNotBlank() -> "🎬 GIF: $comment"

                else -> "🎬 GIF"

            }

        }

        if (clean.contains("[IMG|") || clean.contains("[IMAGE|")) {

            val comment = clean.replace("\\[(IMG|IMAGE)\\|.*?\\]".toRegex(), "").trim()

            return if (comment.isNotBlank()) "🖼️ Image: $comment" else "🖼️ Image"

        }

        if (clean.contains(".gif", true) || clean.contains("tenor.com", true) || clean.contains("giphy.com", true)) {

            val words = clean.split("\\s+".toRegex())

            val comment = words.filter { !it.contains(".gif", true) && !it.contains("tenor.com", true) && !it.contains("giphy.com", true) }.joinToString(" ").trim()

            return if (comment.isNotBlank()) "🎬 GIF: $comment" else "🎬 GIF"

        }

        if (clean.endsWith(".png", true) || clean.endsWith(".jpg", true) || clean.endsWith(".jpeg", true) || clean.endsWith(".webp", true)) {

            val words = clean.split("\\s+".toRegex())

            val comment = words.filter { !it.startsWith("http") }.joinToString(" ").trim()

            return if (comment.isNotBlank()) "🖼️ Image: $comment" else "🖼️ Image"

        }

        return clean.take(120)

    }

    suspend fun sendDirectMessage(
        targetUserId: String,
        text: String,
        replyToId: String? = null,
        replyToUsername: String? = null,
        replyToText: String? = null,
        senderProfile: com.nyyrox.aniverse.data.UserProfile
    ): Result<Unit> = withContext(Dispatchers.IO) {
        return@withContext try {
            val currentUserId = client.auth.currentUserOrNull()?.id
                ?: senderProfile.id?.takeIf { it.isNotBlank() && it != "guest" }
                ?: return@withContext Result.failure(IllegalStateException("Please sign in to send direct messages"))

            val resolvedTargetId = if (targetUserId.matches(Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"))) {
                targetUserId
            } else {
                getPublicProfile(targetUserId)?.id ?: targetUserId
            }

            val cleanText = text.trim()
            if (cleanText.isBlank()) return@withContext Result.failure(IllegalArgumentException("Message cannot be empty"))

            val token = client.auth.currentSessionOrNull()?.accessToken ?: SupabaseManager.ANON_KEY
            var dmInserted = false

            // 1. Primary: send via direct_messages table (Web app standard)
            try {
                val payloadObj = org.json.JSONObject().apply {
                    put("sender_id", currentUserId)
                    put("receiver_id", resolvedTargetId)
                    put("content", cleanText)
                    put("read", false)
                }
                val body = payloadObj.toString().toRequestBody("application/json".toMediaTypeOrNull())
                val req = okhttp3.Request.Builder()
                    .url("${SupabaseManager.SUPABASE_URL}/rest/v1/direct_messages")
                    .header("apikey", SupabaseManager.ANON_KEY)
                    .header("Authorization", "Bearer $token")
                    .header("Content-Type", "application/json")
                    .header("Prefer", "return=minimal")
                    .post(body)
                    .build()
                sharedHttp.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        dmInserted = true
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("SupabaseRepo", "send direct_messages error", e)
            }

            // 2. Only fall back to legacy community_messages if primary failed AND table not negative-cached
            val dmChannel = getDmChannelId(currentUserId, resolvedTargetId)
            if (!dmInserted && !SupabaseLocalCache.isNegativeCached("community_messages")) {
                try {
                    val msgPayload = buildJsonObject {
                        put("user_id", currentUserId)
                        put("channel", dmChannel)
                        put("message", cleanText)
                        put("display_name", senderProfile.displayName.ifBlank { "Otaku" })
                        if (senderProfile.username.isNotBlank()) put("username", senderProfile.username)
                        if (senderProfile.avatarUrl.isNotBlank()) put("avatar_url", senderProfile.avatarUrl)
                        senderProfile.role?.let { put("role", it) }
                        senderProfile.customTag?.let { put("custom_tag", it) }
                        senderProfile.avatarDecorationId?.let { put("avatar_decoration", it) }
                        senderProfile.avatarFrameId?.let { put("avatar_frame", it) }
                        senderProfile.textEffectId?.let { put("text_effect", it) }
                        put("streak_count", senderProfile.streakCount)
                        if (!replyToId.isNullOrBlank()) {
                            put("reply_to_id", replyToId)
                            put("reply_to_username", replyToUsername ?: "")
                            put("reply_to_text", replyToText ?: "")
                            put("reply_to_user_id", resolvedTargetId)
                            put("is_mention", true)
                        }
                    }
                    client.postgrest.from("community_messages").insert(msgPayload)
                } catch (e: Exception) {
                    SupabaseLocalCache.markNegativeCached("community_messages")
                    return@withContext Result.failure(e)
                }
            } else if (!dmInserted) {
                return@withContext Result.failure(IllegalStateException("Failed to send message"))
            }

            // Real-time notification dispatch
            try {
                val notifMsg = formatNotificationPreview(cleanText)
                val notifPayload = buildJsonObject {
                    put("user_id", resolvedTargetId)
                    put("sender_id", currentUserId)
                    put("sender_name", senderProfile.displayName.ifBlank { "Otaku" })
                    put("sender_avatar", senderProfile.avatarUrl)
                    senderProfile.avatarDecorationId?.let { put("sender_decoration", it) }
                    senderProfile.avatarFrameId?.let { put("sender_frame", it) }
                    put("title", "💬 Direct Message from ${senderProfile.displayName.ifBlank { "Otaku" }}")
                    put("message", notifMsg)
                    put("type", "dm")
                    put("channel", dmChannel)
                    put("target_id", currentUserId)
                    put("is_read", false)
                    put("is_claimed", false)
                }
                client.postgrest.from("notifications").insert(notifPayload)
            } catch (_: Exception) {}

            Result.success(Unit)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    suspend fun fetchRecentDmPartners(currentUserId: String, forceRefresh: Boolean = false): List<CloudProfile> = withContext(Dispatchers.IO) {
        if (currentUserId.isBlank() || currentUserId == "guest") return@withContext emptyList()
        if (!forceRefresh) {
            SupabaseLocalCache.getDmPartners(currentUserId)?.let { return@withContext it }
        }
        val partnerIds = mutableSetOf<String>()

        // 1. Direct OkHttp query on direct_messages (Web app standard table)
        try {
            val token = client.auth.currentSessionOrNull()?.accessToken ?: SupabaseManager.ANON_KEY
            val url = "${SupabaseManager.SUPABASE_URL}/rest/v1/direct_messages?or=(sender_id.eq.$currentUserId,receiver_id.eq.$currentUserId)&select=sender_id,receiver_id,created_at&order=created_at.desc&limit=100"
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("apikey", SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer $token")
                .build()
            sharedHttp.newCall(req).execute().use { resp ->
                val body = resp.body?.string() ?: ""
                if (resp.isSuccessful && body.isNotBlank()) {
                    val arr = org.json.JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val row = arr.getJSONObject(i)
                        val s = row.optString("sender_id")
                        val r = row.optString("receiver_id")
                        val partner = if (s == currentUserId) r else s
                        if (partner.isNotBlank() && partner != currentUserId && partner != "null") {
                            partnerIds.add(partner)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("SupabaseRepo", "fetchRecentDmPartners direct_messages error", e)
        }

        // 2. Skip legacy community_messages table if known missing (prevents 404 spam)
        if (partnerIds.isEmpty() && !SupabaseLocalCache.isNegativeCached("community_messages")) {
            try {
                val recentMessages = client.postgrest.from("community_messages")
                    .select {
                        filter {
                            ilike("channel", "%dm_%$currentUserId%")
                        }
                        order("created_at", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
                        limit(50)
                    }
                    .decodeList<CommunityMessage>()

                recentMessages.forEach { msg ->
                    val parts = msg.channel.removePrefix("dm_").split("_")
                    parts.firstOrNull { it != currentUserId && it.isNotBlank() && it != "null" }?.let {
                        partnerIds.add(it)
                    }
                }
            } catch (_: Exception) {
                SupabaseLocalCache.markNegativeCached("community_messages")
            }
        }

        if (partnerIds.isEmpty()) return@withContext emptyList()

        // 3. Resolve profiles (cached!)
        try {
            val byIds = getProfilesByIds(partnerIds.toList())
            val list = mutableListOf<CloudProfile>()
            for (pid in partnerIds) {
                val prof = byIds[pid] ?: getPublicProfile(pid)
                if (prof != null) {
                    list.add(prof)
                }
            }
            SupabaseLocalCache.putDmPartners(currentUserId, list)
            list
        } catch (e: Exception) {
            e.printStackTrace()
            SupabaseLocalCache.getDmPartners(currentUserId, Long.MAX_VALUE / 2) ?: emptyList()
        }
    }

    // ── Watch Together Real-time Synchronization Engine ───────────────────

    private val localWatchRoomsCache = java.util.concurrent.ConcurrentHashMap<String, WatchTogetherRoom>()

    suspend fun createWatchTogetherRoom(

        name: String,

        hostProfile: com.nyyrox.aniverse.data.UserProfile,

        animeId: Int,

        animeTitle: String,

        animeCover: String,

        idMal: Int? = null,

        episode: Int = 1,

        providerId: String = "reanime-sub",

        isPrivate: Boolean = false

    ): Result<WatchTogetherRoom> {

        return try {

            val roomId = "room_${System.currentTimeMillis().toString().takeLast(6)}_${(1000..9999).random()}"

            val roomCode = ((100000..999999).random()).toString()

            val hostMember = WatchTogetherMember(

                userId = hostProfile.id ?: "host_${System.currentTimeMillis()}",

                username = hostProfile.username.ifBlank { "Otaku" },

                displayName = hostProfile.displayName.ifBlank { "Host" },

                avatarUrl = hostProfile.avatarUrl,

                isHost = true

            )

            val room = WatchTogetherRoom(

                id = roomId,

                name = name.ifBlank { "$animeTitle Watch Party" },

                hostId = hostMember.userId,

                hostName = hostMember.displayName,

                hostAvatar = hostMember.avatarUrl,

                animeId = animeId,

                animeTitle = animeTitle,

                animeCover = animeCover,

                idMal = idMal,

                episode = episode,

                providerId = providerId,

                isPlaying = true,

                positionMs = 0L,

                updatedAt = System.currentTimeMillis(),

                createdAt = System.currentTimeMillis(),

                members = listOf(hostMember),

                isPrivate = isPrivate,

                roomCode = roomCode

            )

            localWatchRoomsCache[roomId] = room

            localWatchRoomsCache[roomCode] = room

            try {

                val payload = buildJsonObject {

                    put("id", roomId)

                    put("name", room.name)

                    put("host_id", room.hostId)

                    put("host_name", room.hostName)

                    put("host_avatar", room.hostAvatar)

                    put("anime_id", room.animeId)

                    put("anime_title", room.animeTitle)

                    put("anime_cover", room.animeCover)

                    if (idMal != null) put("id_mal", idMal)

                    put("episode", room.episode)

                    put("provider_id", room.providerId)

                    put("is_playing", room.isPlaying)

                    put("position_ms", room.positionMs)

                    put("updated_at", room.updatedAt)

                    put("is_private", room.isPrivate)

                    put("room_code", room.roomCode)

                }

                client.postgrest.from("watch_parties").insert(payload)

            } catch (_: Exception) {}

            Result.success(room)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun fetchWatchTogetherRoom(roomIdOrCode: String): WatchTogetherRoom? {

        return try {

            val cached = localWatchRoomsCache[roomIdOrCode]

            try {

                val remoteRoom = client.postgrest.from("watch_parties")

                    .select {

                        filter {

                            or {

                                eq("id", roomIdOrCode)

                                eq("room_code", roomIdOrCode)

                            }

                        }

                        limit(1)

                    }

                    .decodeSingleOrNull<WatchTogetherRoom>()

                if (remoteRoom != null) {

                    localWatchRoomsCache[remoteRoom.id] = remoteRoom

                    localWatchRoomsCache[remoteRoom.roomCode] = remoteRoom

                    return remoteRoom

                }

            } catch (_: Exception) {}

            cached

        } catch (e: Exception) {

            e.printStackTrace()

            localWatchRoomsCache[roomIdOrCode]

        }

    }

    suspend fun deleteWatchTogetherRoom(roomId: String): Boolean {

        return try {

            val room = localWatchRoomsCache.remove(roomId)

            if (room != null) {

                localWatchRoomsCache.remove(room.roomCode)

            }

            try {

                client.postgrest.from("watch_parties").delete {

                    filter { eq("id", roomId) }

                }

            } catch (_: Exception) {}

            true

        } catch (e: Exception) {

            e.printStackTrace()

            false

        }

    }

    suspend fun pingHostActivity(roomId: String): Boolean {

        return try {

            val current = localWatchRoomsCache[roomId] ?: fetchWatchTogetherRoom(roomId)

            if (current != null) {

                val updated = current.copy(

                    hostLastActive = System.currentTimeMillis(),

                    isActive = true

                )

                localWatchRoomsCache[roomId] = updated

                localWatchRoomsCache[updated.roomCode] = updated

                try {

                    val payload = buildJsonObject {

                        put("host_last_active", updated.hostLastActive)

                        put("is_active", true)

                    }

                    client.postgrest.from("watch_parties").update(payload) {

                        filter { eq("id", roomId) }

                    }

                } catch (_: Exception) {}

            }

            true

        } catch (e: Exception) {

            e.printStackTrace()

            false

        }

    }

    suspend fun fetchActiveWatchTogetherRooms(): List<WatchTogetherRoom> {

        return try {

            val now = System.currentTimeMillis()

            val fiveMinutesMs = 5 * 60 * 1000L

            // Clean up locally expired rooms

            val expiredKeys = localWatchRoomsCache.entries

                .filter { now - it.value.hostLastActive > fiveMinutesMs || !it.value.isActive }

                .map { it.key }

            expiredKeys.forEach { localWatchRoomsCache.remove(it) }

            val remoteList = try {

                client.postgrest.from("watch_parties")

                    .select {

                        filter { eq("is_private", false) }

                        order("updated_at", Order.DESCENDING)

                        limit(30)

                    }

                    .decodeList<WatchTogetherRoom>()

            } catch (_: Exception) {

                emptyList()

            }

            // Filter out inactive rooms (host disconnected > 5 mins)

            val validRemote = remoteList.filter { room ->

                room.isActive && (now - room.hostLastActive <= fiveMinutesMs)

            }

            // Fire and forget cleanup for stale remote rooms

            val staleRemote = remoteList.filter { room ->

                !room.isActive || (now - room.hostLastActive > fiveMinutesMs)

            }

            if (staleRemote.isNotEmpty()) {

                kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {

                    staleRemote.forEach { stale ->

                        try {

                            client.postgrest.from("watch_parties").delete {

                                filter { eq("id", stale.id) }

                            }

                        } catch (_: Exception) {}

                    }

                }

            }

            (validRemote + localWatchRoomsCache.values.filter { !it.isPrivate && it.isActive && (now - it.hostLastActive <= fiveMinutesMs) }).distinctBy { it.id }

        } catch (e: Exception) {

            e.printStackTrace()

            val now = System.currentTimeMillis()

            localWatchRoomsCache.values.filter { !it.isPrivate && it.isActive && (now - it.hostLastActive <= 300_000L) }.toList()

        }

    }

    suspend fun updateWatchTogetherPlayback(

        roomId: String,

        episode: Int? = null,

        providerId: String? = null,

        isPlaying: Boolean? = null,

        positionMs: Long? = null

    ): Result<WatchTogetherRoom> {

        return try {

            val current = fetchWatchTogetherRoom(roomId)

                ?: return Result.failure(IllegalStateException("Room not found"))

            val updated = current.copy(

                episode = episode ?: current.episode,

                providerId = providerId ?: current.providerId,

                isPlaying = isPlaying ?: current.isPlaying,

                positionMs = positionMs ?: current.positionMs,

                updatedAt = System.currentTimeMillis(),

                hostLastActive = System.currentTimeMillis(),

                isActive = true

            )

            localWatchRoomsCache[roomId] = updated

            localWatchRoomsCache[updated.roomCode] = updated

            try {

                val payload = buildJsonObject {

                    put("episode", updated.episode)

                    put("provider_id", updated.providerId)

                    put("is_playing", updated.isPlaying)

                    put("position_ms", updated.positionMs)

                    put("updated_at", updated.updatedAt)

                    put("host_last_active", updated.hostLastActive)

                    put("is_active", true)

                }

                client.postgrest.from("watch_parties").update(payload) {

                    filter { eq("id", roomId) }

                }

            } catch (_: Exception) {}

            Result.success(updated)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun joinWatchTogetherRoom(

        roomIdOrCode: String,

        profile: com.nyyrox.aniverse.data.UserProfile

    ): Result<WatchTogetherRoom> {

        return try {

            val room = fetchWatchTogetherRoom(roomIdOrCode)

                ?: return Result.failure(IllegalStateException("Party room not found"))

            val userId = profile.id ?: "member_${System.currentTimeMillis()}"

            val existing = room.members.find { it.userId == userId }

            val newMembers = if (existing != null) {

                room.members

            } else {

                room.members + WatchTogetherMember(

                    userId = userId,

                    username = profile.username.ifBlank { "Otaku" },

                    displayName = profile.displayName.ifBlank { "Otaku" },

                    avatarUrl = profile.avatarUrl,

                    isHost = (userId == room.hostId)

                )

            }

            val updated = room.copy(members = newMembers)

            localWatchRoomsCache[room.id] = updated

            localWatchRoomsCache[room.roomCode] = updated

            Result.success(updated)

        } catch (e: Exception) {

            e.printStackTrace()

            Result.failure(e)

        }

    }

    suspend fun fetchStreamingServers(): List<Provider> = withContext(Dispatchers.IO) {
        if (SupabaseLocalCache.isNegativeCached("streaming_servers")) {
            return@withContext emptyList()
        }
        SupabaseLocalCache.getRawJson("streaming_servers", SupabaseLocalCache.TTL_CONFIG_MS)?.let { cachedJson ->
            try {
                val list = SupabaseManager.json.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(CloudStreamingServer.serializer()),
                    cachedJson
                )
                return@withContext list.map {
                    Provider(
                        id = it.id,
                        name = it.name,
                        pattern = it.pattern,
                        serverBadge = it.serverBadge,
                        isDirectStream = it.isDirectStream,
                        isEmbedOnly = it.isEmbedOnly,
                        isMultiAudio = it.isMultiAudio
                    )
                }
            } catch (_: Exception) {}
        }

        try {
            val list = client.postgrest.from("streaming_servers")
                .select {
                    filter { eq("is_active", true) }
                    order("sort_order", Order.ASCENDING)
                }
                .decodeList<CloudStreamingServer>()

            if (list.isNotEmpty()) {
                try {
                    SupabaseLocalCache.putRawJson(
                        "streaming_servers",
                        SupabaseManager.json.encodeToString(
                            kotlinx.serialization.builtins.ListSerializer(CloudStreamingServer.serializer()),
                            list
                        )
                    )
                } catch (_: Exception) {}
                list.map {
                    Provider(
                        id = it.id,
                        name = it.name,
                        pattern = it.pattern,
                        serverBadge = it.serverBadge,
                        isDirectStream = it.isDirectStream,
                        isEmbedOnly = it.isEmbedOnly,
                        isMultiAudio = it.isMultiAudio
                    )
                }
            } else {
                SupabaseLocalCache.markNegativeCached("streaming_servers")
                emptyList()
            }
        } catch (e: Exception) {
            SupabaseLocalCache.markNegativeCached("streaming_servers")
            emptyList()
        }
    }

    suspend fun fetchWorkerConfigs(): Map<String, String> = withContext(Dispatchers.IO) {
        if (SupabaseLocalCache.isNegativeCached("worker_configs")) {
            return@withContext emptyMap()
        }
        SupabaseLocalCache.getRawJson("worker_configs", SupabaseLocalCache.TTL_CONFIG_MS)?.let { cachedJson ->
            try {
                val list = SupabaseManager.json.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(CloudWorkerConfig.serializer()),
                    cachedJson
                )
                return@withContext list.associate { it.key to it.value }
            } catch (_: Exception) {}
        }

        try {
            val list = client.postgrest.from("worker_configs")
                .select {
                    filter { eq("is_active", true) }
                }
                .decodeList<CloudWorkerConfig>()

            if (list.isNotEmpty()) {
                try {
                    SupabaseLocalCache.putRawJson(
                        "worker_configs",
                        SupabaseManager.json.encodeToString(
                            kotlinx.serialization.builtins.ListSerializer(CloudWorkerConfig.serializer()),
                            list
                        )
                    )
                } catch (_: Exception) {}
                list.associate { it.key to it.value }
            } else {
                SupabaseLocalCache.markNegativeCached("worker_configs")
                emptyMap()
            }
        } catch (e: Exception) {
            SupabaseLocalCache.markNegativeCached("worker_configs")
            emptyMap()
        }
    }

}

@Serializable

data class WatchTogetherMember(

    @SerialName("user_id") val userId: String = "",

    @SerialName("username") val username: String = "Otaku",

    @SerialName("display_name") val displayName: String = "Otaku",

    @SerialName("avatar_url") val avatarUrl: String = "",

    @SerialName("is_host") val isHost: Boolean = false,

    @SerialName("joined_at") val joinedAt: Long = System.currentTimeMillis()

)

@Serializable

data class WatchTogetherRoom(

    val id: String = "",

    val name: String = "Anime Watch Party",

    @SerialName("host_id") val hostId: String = "",

    @SerialName("host_name") val hostName: String = "Otaku",

    @SerialName("host_avatar") val hostAvatar: String = "",

    @SerialName("anime_id") val animeId: Int = 0,

    @SerialName("anime_title") val animeTitle: String = "",

    @SerialName("anime_cover") val animeCover: String = "",

    @SerialName("id_mal") val idMal: Int? = null,

    val episode: Int = 1,

    @SerialName("provider_id") val providerId: String = "reanime-sub",

    @SerialName("is_playing") val isPlaying: Boolean = true,

    @SerialName("position_ms") val positionMs: Long = 0L,

    @SerialName("updated_at") val updatedAt: Long = System.currentTimeMillis(),

    @SerialName("created_at") val createdAt: Long = System.currentTimeMillis(),

    val members: List<WatchTogetherMember> = emptyList(),

    @SerialName("is_private") val isPrivate: Boolean = false,

    @SerialName("room_code") val roomCode: String = "",

    @SerialName("host_last_active") val hostLastActive: Long = System.currentTimeMillis(),

    @SerialName("is_active") val isActive: Boolean = true

)

