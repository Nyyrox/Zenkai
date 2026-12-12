package com.nyyrox.aniverse.data.community

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class D1Comment(
    val id: Long,
    val targetId: String,
    val targetType: String,
    val targetTitle: String?,
    val targetPoster: String?,
    val parentId: Long?,
    val uid: String,
    val uname: String?,
    val dname: String?,
    val avatar: String?,
    val frame: String?,
    val level: Int,
    val isVerified: Boolean,
    val body: String,
    val likes: Int,
    val ts: Long
) {
    val authorName: String
        get() = dname?.takeIf { it.isNotBlank() && it != "null" }
            ?: uname?.takeIf { it.isNotBlank() && it != "null" }
            ?: "Otaku"
}

data class D1CommentReaction(
    val emoji: String,
    val count: Int,
    val mine: Boolean
)

data class D1CommentReply(
    val id: Long,
    val targetId: String,
    val targetType: String,
    val targetTitle: String?,
    val targetPoster: String?,
    val parentId: Long,
    val uid: String,
    val uname: String?,
    val dname: String?,
    val avatar: String?,
    val body: String,
    val parentBody: String?,
    val ts: Long
) {
    val authorName: String
        get() = dname?.takeIf { it.isNotBlank() && it != "null" }
            ?: uname?.takeIf { it.isNotBlank() && it != "null" }
            ?: "Otaku"
}

data class CommentsFetchResult(
    val comments: List<D1Comment>,
    val likedIds: Set<Long>,
    val reactions: Map<Long, List<D1CommentReaction>> = emptyMap()
)

object CommentsRepository {
    private const val BASE_URL = "https://zenkai-chat-worker.alammahfooz9276.workers.dev"
    private const val CACHE_TTL_MS = 45_000L

    @Volatile
    private var cachedApkSha: String? = null

    @Suppress("DEPRECATION")
    fun getApkSha256Hex(): String {
        cachedApkSha?.let { return it }
        val computed = try {
            val ctx = com.lagradost.cloudstream3.CloudStreamApp.appContext ?: return ""
            val pm = ctx.packageManager
            val sigBytes = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return ""
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(sigBytes)
            digest.joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) {
            ""
        }
        if (computed.isNotBlank()) cachedApkSha = computed
        return computed
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val sha = getApkSha256Hex()
            val req = chain.request().newBuilder()
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .apply { if (sha.isNotBlank()) header("X-Zenkai-Apk-Sha", sha) }
                .build()
            chain.proceed(req)
        }
        .build()

    private data class CacheEntry(
        val atMs: Long,
        val result: CommentsFetchResult
    )

    private val targetCache = ConcurrentHashMap<String, CacheEntry>()
    private val feedCache = ConcurrentHashMap<String, Pair<Long, List<D1Comment>>>()
    private val repliesCache = ConcurrentHashMap<String, Pair<Long, List<D1CommentReply>>>()
    private const val REPLIES_TTL_MS = 24 * 60 * 60 * 1000L
    private const val FEED_TTL_MS = 24 * 60 * 60 * 1000L

    private fun parseComment(o: JSONObject): D1Comment {
        val parentRaw = o.opt("parent_id")
        val parentId = if (parentRaw == null || parentRaw == JSONObject.NULL) null else o.optLong("parent_id", 0L).takeIf { it > 0L }
        return D1Comment(
            id = o.optLong("id", 0L),
            targetId = o.optString("target_id"),
            targetType = o.optString("target_type", "anime").ifBlank { "anime" },
            targetTitle = o.optString("target_title").takeIf { it.isNotBlank() && it != "null" },
            targetPoster = o.optString("target_poster").takeIf { it.isNotBlank() && it != "null" },
            parentId = parentId,
            uid = o.optString("uid"),
            uname = o.optString("uname").takeIf { it.isNotBlank() && it != "null" },
            dname = o.optString("dname").takeIf { it.isNotBlank() && it != "null" },
            avatar = o.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
            frame = o.optString("frame").takeIf { it.isNotBlank() && it != "null" },
            level = o.optInt("lvl", 1),
            isVerified = o.optInt("verified", 0) == 1 || o.optBoolean("verified", false),
            body = o.optString("body"),
            likes = o.optInt("likes", 0),
            ts = o.optLong("ts", System.currentTimeMillis())
        )
    }

    suspend fun fetchComments(
        targetId: String,
        sort: String = "top",
        token: String? = null,
        force: Boolean = false
    ): CommentsFetchResult = withContext(Dispatchers.IO) {
        val key = "$targetId:$sort"
        val cached = targetCache[key]
        if (!force && cached != null && System.currentTimeMillis() - cached.atMs < CACHE_TTL_MS) {
            return@withContext cached.result
        }
        try {
            val reqBuilder = Request.Builder()
                .url("$BASE_URL/api/comments?target=${Uri.encode(targetId)}&sort=$sort&limit=100")
            if (!token.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
            http.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || raw.isBlank()) {
                    return@withContext cached?.result ?: CommentsFetchResult(emptyList(), emptySet())
                }
                val json = JSONObject(raw)
                val arr = json.optJSONArray("comments") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parseComment(it)) }
                    }
                }
                val likedArr = json.optJSONArray("liked_ids") ?: JSONArray()
                val likedSet = buildSet {
                    for (i in 0 until likedArr.length()) {
                        add(likedArr.optLong(i))
                    }
                }
                val rxObj = json.optJSONObject("reactions")
                val rxMap = buildMap<Long, List<D1CommentReaction>> {
                    if (rxObj != null) {
                        val keys = rxObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val cid = k.toLongOrNull() ?: continue
                            val rArr = rxObj.optJSONArray(k) ?: continue
                            val rList = buildList {
                                for (j in 0 until rArr.length()) {
                                    val ro = rArr.optJSONObject(j) ?: continue
                                    val em = ro.optString("emoji").trim()
                                    if (em.isNotBlank()) {
                                        add(D1CommentReaction(em, ro.optInt("count", 1), ro.optBoolean("mine", false)))
                                    }
                                }
                            }
                            if (rList.isNotEmpty()) put(cid, rList)
                        }
                    }
                }
                val result = CommentsFetchResult(list, likedSet, rxMap)
                targetCache[key] = CacheEntry(System.currentTimeMillis(), result)
                result
            }
        } catch (_: Exception) {
            cached?.result ?: CommentsFetchResult(emptyList(), emptySet())
        }
    }

    fun peekTopFeedComments(
        context: Context,
        sort: String = "top",
        limit: Int = 14
    ): Pair<List<D1Comment>, Boolean> {
        val key = "$sort:$limit"
        val now = System.currentTimeMillis()
        feedCache[key]?.let { (at, list) ->
            return list to (now - at < FEED_TTL_MS)
        }
        return try {
            val prefs = context.getSharedPreferences("zenkai_top_comments_cache", Context.MODE_PRIVATE)
            val at = prefs.getLong("${key}_ts", 0L)
            val raw = prefs.getString("${key}_json", null)
            if (at > 0L && !raw.isNullOrBlank()) {
                val arr = JSONObject(raw).optJSONArray("comments") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parseComment(it)) }
                    }
                }
                if (list.isNotEmpty()) {
                    feedCache[key] = at to list
                    return list to (now - at < FEED_TTL_MS)
                }
            }
            emptyList<D1Comment>() to false
        } catch (_: Exception) {
            emptyList<D1Comment>() to false
        }
    }

    suspend fun fetchTopFeedComments(
        sort: String = "top",
        limit: Int = 14,
        force: Boolean = false,
        context: Context? = null
    ): List<D1Comment> = withContext(Dispatchers.IO) {
        val key = "$sort:$limit"
        if (!force && context != null) {
            val (diskList, fresh) = peekTopFeedComments(context, sort, limit)
            if (fresh && diskList.isNotEmpty()) return@withContext diskList
        }
        val cached = feedCache[key]
        if (!force && cached != null && System.currentTimeMillis() - cached.first < FEED_TTL_MS) {
            return@withContext cached.second
        }
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/comments/top?sort=$sort&limit=$limit")
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || raw.isBlank()) {
                    return@withContext cached?.second ?: emptyList()
                }
                val arr = JSONObject(raw).optJSONArray("comments") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parseComment(it)) }
                    }
                }
                val now = System.currentTimeMillis()
                feedCache[key] = now to list
                if (context != null && list.isNotEmpty()) {
                    runCatching {
                        context.getSharedPreferences("zenkai_top_comments_cache", Context.MODE_PRIVATE)
                            .edit()
                            .putLong("${key}_ts", now)
                            .putString("${key}_json", raw)
                            .apply()
                    }
                }
                list
            }
        } catch (_: Exception) {
            cached?.second ?: emptyList()
        }
    }

    suspend fun fetchUserComments(uidOrUname: String, limit: Int = 30): List<D1Comment> =
        withContext(Dispatchers.IO) {
            val clean = uidOrUname.trim()
            if (clean.isBlank()) return@withContext emptyList()
            val isUuid = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE).matches(clean)
            val qs = if (isUuid) "uid=${Uri.encode(clean)}" else "uname=${Uri.encode(clean)}"
            try {
                val req = Request.Builder()
                    .url("$BASE_URL/api/comments/user?$qs&limit=$limit")
                    .build()
                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful || raw.isBlank()) return@withContext emptyList()
                    val arr = JSONObject(raw).optJSONArray("comments") ?: JSONArray()
                    buildList {
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { add(parseComment(it)) }
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

    suspend fun postComment(
        token: String,
        targetId: String,
        targetType: String,
        targetTitle: String?,
        targetPoster: String?,
        parentId: Long?,
        body: String
    ): D1Comment? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("target_id", targetId)
                put("target_type", targetType)
                if (!targetTitle.isNullOrBlank()) put("target_title", targetTitle)
                if (!targetPoster.isNullOrBlank()) put("target_poster", targetPoster)
                if (parentId != null) put("parent_id", parentId)
                put("body", body)
            }
            val req = Request.Builder()
                .url("$BASE_URL/api/comments")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string().orEmpty()
                val obj = JSONObject(raw).optJSONObject("comment") ?: return@withContext null
                targetCache.clear()
                feedCache.clear()
                parseComment(obj)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun toggleLike(token: String, commentId: Long): Boolean? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/comments/$commentId/like")
                .post("{}".toRequestBody("application/json".toMediaTypeOrNull()))
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                targetCache.clear()
                feedCache.clear()
                JSONObject(resp.body?.string().orEmpty()).optBoolean("liked", false)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun reactToComment(token: String, commentId: Long, emoji: String): Boolean? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply { put("emoji", emoji) }.toString()
            val req = Request.Builder()
                .url("$BASE_URL/api/comments/$commentId/react")
                .post(payload.toRequestBody("application/json".toMediaTypeOrNull()))
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                targetCache.clear()
                feedCache.clear()
                JSONObject(resp.body?.string().orEmpty()).optBoolean("reacted", false)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchCommentReplies(userId: String, force: Boolean = false): List<D1CommentReply> = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext emptyList()
        val cached = repliesCache[userId]
        if (!force && cached != null && System.currentTimeMillis() - cached.first < REPLIES_TTL_MS) {
            return@withContext cached.second
        }
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/comments/replies?uid=${Uri.encode(userId)}&limit=25")
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || raw.isBlank()) return@withContext cached?.second ?: emptyList()
                val arr = JSONObject(raw).optJSONArray("replies") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            D1CommentReply(
                                id = o.optLong("id", 0L),
                                targetId = o.optString("target_id"),
                                targetType = o.optString("target_type", "anime").ifBlank { "anime" },
                                targetTitle = o.optString("target_title").takeIf { it.isNotBlank() && it != "null" },
                                targetPoster = o.optString("target_poster").takeIf { it.isNotBlank() && it != "null" },
                                parentId = o.optLong("parent_id", 0L),
                                uid = o.optString("uid"),
                                uname = o.optString("uname").takeIf { it.isNotBlank() && it != "null" },
                                dname = o.optString("dname").takeIf { it.isNotBlank() && it != "null" },
                                avatar = o.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
                                body = o.optString("body"),
                                parentBody = o.optString("parent_body").takeIf { it.isNotBlank() && it != "null" },
                                ts = o.optLong("ts", System.currentTimeMillis())
                            )
                        )
                    }
                }
                repliesCache[userId] = System.currentTimeMillis() to list
                list
            }
        } catch (_: Exception) {
            cached?.second ?: emptyList()
        }
    }

    suspend fun deleteComment(token: String, commentId: Long): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/comments/$commentId")
                .delete()
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    targetCache.clear()
                    feedCache.clear()
                }
                resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun editComment(token: String, commentId: Long, body: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("body", body)
            val req = Request.Builder()
                .url("$BASE_URL/api/comments/$commentId")
                .patch(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .header("Authorization", "Bearer $token")
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    targetCache.clear()
                    feedCache.clear()
                }
                resp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }
}
