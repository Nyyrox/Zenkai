package com.nyyrox.aniverse.data.community

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class HubPost(
    val id: Long,
    val uid: String,
    val uname: String?,
    val dname: String?,
    val avatar: String?,
    val frame: String?,
    val level: Int,
    val isVerified: Boolean,
    val tag: String,
    val title: String,
    val body: String,
    val mediaUrls: List<String>,
    val animeTitle: String?,
    val score: Int,
    val views: Int,
    val commentsCount: Int,
    val ts: Long,
    val isPinned: Boolean = false,
    val animeEpisode: Int? = null,
    val isNsfw: Boolean = false,
    val decorationId: String? = null
) {
    val authorName: String
        get() = dname?.takeIf { it.isNotBlank() && it != "null" }
            ?: uname?.takeIf { it.isNotBlank() && it != "null" }
            ?: "Otaku"
}

data class HubFeedResult(
    val posts: List<HubPost>,
    val myVotes: Map<Long, Int>,
    val myBookmarks: Set<Long>,
    val followingUids: Set<String> = emptySet(),
    val error: String? = null
)

data class HubFollowStatus(
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val following: Boolean = false,
    val followsMe: Boolean = false
)

data class HubBattlePoll(
    val counts: Map<Int, Int> = emptyMap(),
    val myVote: Int? = null
)

data class HubAuthorStats(
    val postsCount: Int = 0,
    val totalLikes: Int = 0,
    val totalViews: Int = 0
)

data class HubPostLiker(
    val uid: String,
    val uname: String?,
    val dname: String,
    val avatar: String?,
    val level: Int,
    val isVerified: Boolean,
    val ts: Long
)

data class HubUserLikeEntry(
    val uid: String,
    val uname: String?,
    val dname: String,
    val avatar: String?,
    val level: Int,
    val isVerified: Boolean,
    val postId: Long,
    val postTitle: String,
    val ts: Long
)

data class HubMoment(
    val id: Long,
    val uid: String,
    val uname: String?,
    val dname: String?,
    val avatar: String?,
    val frame: String?,
    val level: Int,
    val isVerified: Boolean,
    val animeId: String,
    val animeTitle: String,
    val animeCover: String?,
    val episode: Int,
    val serverId: String,
    val audio: String,
    val startMs: Long,
    val endMs: Long,
    val caption: String,
    val isNsfw: Boolean,
    val score: Int,
    val views: Int,
    val ts: Long
) {
    val authorName: String
        get() = dname?.takeIf { it.isNotBlank() && it != "null" }
            ?: uname?.takeIf { it.isNotBlank() && it != "null" }
            ?: "Otaku"
}

data class HubMomentsResult(
    val moments: List<HubMoment>,
    val myVotes: Map<Long, Int>,
    val error: String? = null
)

object HubRepository {
    private const val BASE_URL = "https://zenkai-chat-worker.alammahfooz9276.workers.dev"

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val sha = CommentsRepository.getApkSha256Hex()
            val req = chain.request().newBuilder()
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .apply { if (sha.isNotBlank()) header("X-Zenkai-Apk-Sha", sha) }
                .build()
            chain.proceed(req)
        }
        .build()

    private fun parseMediaJson(raw: String?): List<String> {
        if (raw.isNullOrBlank() || raw == "null") return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val u = arr.optString(i)
                    if (u.startsWith("http")) add(u)
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun parsePost(o: JSONObject): HubPost = HubPost(
        id = o.optLong("id", 0L),
        uid = o.optString("uid"),
        uname = o.optString("uname").takeIf { it.isNotBlank() && it != "null" },
        dname = o.optString("dname").takeIf { it.isNotBlank() && it != "null" },
        avatar = o.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
        frame = o.optString("frame").takeIf { it.isNotBlank() && it != "null" },
        level = o.optInt("lvl", 1),
        isVerified = o.optInt("verified", 0) == 1 || o.optBoolean("verified", false),
        tag = o.optString("tag", "#Discussion"),
        title = o.optString("title"),
        body = o.optString("body"),
        mediaUrls = parseMediaJson(o.optString("media_json")),
        animeTitle = o.optString("anime_title").takeIf { it.isNotBlank() && it != "null" },
        score = o.optInt("score", 0),
        views = o.optInt("views", 0),
        commentsCount = o.optInt("comments_count", 0),
        ts = o.optLong("ts", System.currentTimeMillis()),
        isPinned = o.optInt("is_pinned", 0) == 1 || o.optBoolean("is_pinned", false),
        animeEpisode = o.optInt("anime_episode", 0).takeIf { it > 0 },
        isNsfw = o.optInt("is_nsfw", 0) == 1 || o.optBoolean("is_nsfw", false),
        decorationId = o.optString("decoration_id").takeIf { it.isNotBlank() && it != "null" }
    )

    private fun parseMoment(o: JSONObject): HubMoment = HubMoment(
        id = o.optLong("id", 0L),
        uid = o.optString("uid"),
        uname = o.optString("uname").takeIf { it.isNotBlank() && it != "null" },
        dname = o.optString("dname").takeIf { it.isNotBlank() && it != "null" },
        avatar = o.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
        frame = o.optString("frame").takeIf { it.isNotBlank() && it != "null" },
        level = o.optInt("lvl", 1).coerceAtLeast(1),
        isVerified = o.optInt("verified", 0) == 1 || o.optBoolean("verified", false),
        animeId = o.optString("anime_id"),
        animeTitle = o.optString("anime_title"),
        animeCover = o.optString("anime_cover").takeIf { it.isNotBlank() && it != "null" },
        episode = o.optInt("episode", 1).coerceAtLeast(1),
        serverId = o.optString("server_id"),
        audio = o.optString("audio", "sub").lowercase().let { if (it == "dub") "dub" else "sub" },
        startMs = o.optLong("start_ms", 0L).coerceAtLeast(0L),
        endMs = o.optLong("end_ms", 15000L),
        caption = o.optString("caption"),
        isNsfw = o.optInt("is_nsfw", 0) == 1 || o.optBoolean("is_nsfw", false),
        score = o.optInt("score", 0),
        views = o.optInt("views", 0),
        ts = o.optLong("ts", System.currentTimeMillis())
    )

    private const val HOME_FEED_TTL_MS = 24 * 60 * 60 * 1000L
    private val homeFeedCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<HubPost>>>()

    fun peekHomeFeedCache(
        context: Context,
        sort: String = "hot",
        limit: Int = 12
    ): Pair<List<HubPost>, Boolean> {
        val key = "$sort:$limit"
        val now = System.currentTimeMillis()
        homeFeedCache[key]?.let { (at, list) ->
            return list to (now - at < HOME_FEED_TTL_MS)
        }
        return try {
            val prefs = context.getSharedPreferences("zenkai_hub_home_cache", Context.MODE_PRIVATE)
            val at = prefs.getLong("${key}_ts", 0L)
            val raw = prefs.getString("${key}_json", null)
            if (at > 0L && !raw.isNullOrBlank()) {
                val arr = JSONObject(raw).optJSONArray("posts") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parsePost(it)) }
                    }
                }
                if (list.isNotEmpty()) {
                    homeFeedCache[key] = at to list
                    return list to (now - at < HOME_FEED_TTL_MS)
                }
            }
            emptyList<HubPost>() to false
        } catch (_: Throwable) {
            emptyList<HubPost>() to false
        }
    }

    suspend fun fetchHomeFeedCached(
        context: Context,
        sort: String = "hot",
        limit: Int = 12,
        force: Boolean = false,
        token: String? = null
    ): List<HubPost> = withContext(Dispatchers.IO) {
        val key = "$sort:$limit"
        if (!force) {
            val (cached, fresh) = peekHomeFeedCache(context, sort, limit)
            if (fresh && cached.isNotEmpty()) return@withContext cached
        }
        try {
            val params = "sort=${URLEncoder.encode(sort, "UTF-8")}&limit=$limit"
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/feed?$params")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext homeFeedCache[key]?.second ?: emptyList()
                val raw = resp.body?.string() ?: "{}"
                val arr = JSONObject(raw).optJSONArray("posts") ?: JSONArray()
                val posts = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parsePost(it)) }
                    }
                }
                val now = System.currentTimeMillis()
                homeFeedCache[key] = now to posts
                if (posts.isNotEmpty()) {
                    runCatching {
                        context.getSharedPreferences("zenkai_hub_home_cache", Context.MODE_PRIVATE)
                            .edit()
                            .putLong("${key}_ts", now)
                            .putString("${key}_json", raw)
                            .apply()
                    }
                }
                posts
            }
        } catch (_: Throwable) {
            homeFeedCache[key]?.second ?: emptyList()
        }
    }

    suspend fun fetchFeed(
        sort: String = "hot",
        tag: String? = null,
        query: String? = null,
        uid: String? = null,
        token: String? = null,
        offset: Int = 0,
        limit: Int = 25,
        nsfw: Boolean = false
    ): HubFeedResult = withContext(Dispatchers.IO) {
        try {
            val params = buildList {
                add("sort=${URLEncoder.encode(sort, "UTF-8")}")
                if (!tag.isNullOrBlank() && !tag.equals("All", true)) {
                    add("tag=${URLEncoder.encode(tag, "UTF-8")}")
                }
                if (!query.isNullOrBlank()) {
                    add("q=${URLEncoder.encode(query.trim(), "UTF-8")}")
                }
                if (!uid.isNullOrBlank()) {
                    add("uid=${URLEncoder.encode(uid, "UTF-8")}")
                }
                if (offset > 0) add("offset=$offset")
                add("limit=$limit")
                if (nsfw) add("nsfw=1")
            }.joinToString("&")

            val req = Request.Builder()
                .url("$BASE_URL/api/hub/feed?$params")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .get()
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext HubFeedResult(emptyList(), emptyMap(), emptySet(), error = "Server error (${resp.code})")
                val root = JSONObject(resp.body?.string() ?: "{}")
                val arr = root.optJSONArray("posts") ?: JSONArray()
                val posts = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parsePost(it)) }
                    }
                }
                val votesMap = mutableMapOf<Long, Int>()
                root.optJSONObject("my_votes")?.let { vo ->
                    val keys = vo.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        k.toLongOrNull()?.let { pid -> votesMap[pid] = vo.optInt(k, 0) }
                    }
                }
                val bookmarks = mutableSetOf<Long>()
                root.optJSONArray("my_bookmarks")?.let { ba ->
                    for (i in 0 until ba.length()) {
                        val id = ba.optLong(i, 0L)
                        if (id > 0L) bookmarks.add(id)
                    }
                }
                val followingUids = mutableSetOf<String>()
                root.optJSONArray("following_uids")?.let { fa ->
                    for (i in 0 until fa.length()) {
                        val u = fa.optString(i)
                        if (u.isNotBlank()) followingUids.add(u)
                    }
                }
                HubFeedResult(posts, votesMap, bookmarks, followingUids)
            }
        } catch (t: Throwable) {
            HubFeedResult(emptyList(), emptyMap(), emptySet(), error = t.localizedMessage ?: "Network error")
        }
    }

    suspend fun fetchBookmarks(token: String): HubFeedResult = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext HubFeedResult(emptyList(), emptyMap(), emptySet())
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/bookmarks")
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext HubFeedResult(emptyList(), emptyMap(), emptySet(), error = "Server error (${resp.code})")
                val root = JSONObject(resp.body?.string() ?: "{}")
                val arr = root.optJSONArray("posts") ?: JSONArray()
                val posts = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(parsePost(it)) }
                    }
                }
                val bookmarks = posts.map { it.id }.toSet()
                val votesMap = mutableMapOf<Long, Int>()
                root.optJSONObject("my_votes")?.let { vo ->
                    val keys = vo.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        k.toLongOrNull()?.let { pid -> votesMap[pid] = vo.optInt(k, 0) }
                    }
                }
                HubFeedResult(posts, votesMap, bookmarks)
            }
        } catch (t: Throwable) {
            HubFeedResult(emptyList(), emptyMap(), emptySet(), error = t.localizedMessage ?: "Network error")
        }
    }

    suspend fun fetchPostById(postId: Long, token: String? = null): HubPost? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts/$postId")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val postObj = JSONObject(resp.body?.string() ?: "{}").optJSONObject("post") ?: return@withContext null
                parsePost(postObj)
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun uploadMedia(context: Context, uri: Uri, token: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val rawMime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Could not read image"))

            val (bytes, mime) = if (rawMime.equals("image/gif", true)) {
                if (rawBytes.size > 2.4 * 1024 * 1024) {
                    return@withContext Result.failure(IllegalStateException("GIF exceeds 2.4 MB limit"))
                }
                rawBytes to "image/gif"
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                var sample = 1
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxSide / sample > 1600) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                if (bmp != null) {
                    val scale = 1600f / maxOf(bmp.width, bmp.height).coerceAtLeast(1)
                    val scaled = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            bmp,
                            (bmp.width * scale).toInt().coerceAtLeast(1),
                            (bmp.height * scale).toInt().coerceAtLeast(1),
                            true
                        ).also { if (it !== bmp) bmp.recycle() }
                    } else bmp
                    val out = ByteArrayOutputStream()
                    @Suppress("DEPRECATION")
                    val fmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        Bitmap.CompressFormat.WEBP
                    }
                    scaled.compress(fmt, 82, out)
                    scaled.recycle()
                    out.toByteArray() to "image/webp"
                } else {
                    rawBytes to rawMime
                }
            }

            if (bytes.size > 2.5 * 1024 * 1024) {
                return@withContext Result.failure(IllegalStateException("Image must be under 2.5 MB"))
            }
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/upload")
                .header("Authorization", "Bearer $token")
                .header("Content-Type", mime)
                .post(bytes.toRequestBody(mime.toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull()
                    return@withContext Result.failure(IllegalStateException(err?.ifBlank { null } ?: "Upload failed (${resp.code})"))
                }
                val url = JSONObject(raw).optString("url")
                if (url.startsWith("http")) Result.success(url)
                else Result.failure(IllegalStateException("Invalid upload response"))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun createPost(
        token: String,
        tag: String,
        title: String,
        body: String,
        mediaUrls: List<String> = emptyList(),
        animeTitle: String? = null,
        animeEpisode: Int? = null,
        isNsfw: Boolean = false
    ): HubPost? = createPostWithResult(token, tag, title, body, mediaUrls, animeTitle, animeEpisode, isNsfw).getOrNull()

    suspend fun createPostWithResult(
        token: String,
        tag: String,
        title: String,
        body: String,
        mediaUrls: List<String> = emptyList(),
        animeTitle: String? = null,
        animeEpisode: Int? = null,
        isNsfw: Boolean = false,
        decorationId: String? = null
    ): Result<HubPost> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("tag", tag)
                put("title", title)
                put("body", body)
                put("media", JSONArray(mediaUrls))
                if (!animeTitle.isNullOrBlank()) put("anime_title", animeTitle)
                if (animeEpisode != null && animeEpisode > 0) put("anime_episode", animeEpisode)
                if (isNsfw) put("is_nsfw", true)
                if (!decorationId.isNullOrBlank()) put("decoration_id", decorationId)
            }
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(err ?: "Could not publish (${resp.code})"))
                }
                val postObj = JSONObject(raw).optJSONObject("post")
                    ?: return@withContext Result.failure(IllegalStateException("Invalid response"))
                Result.success(parsePost(postObj))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun votePost(token: String, postId: Long, dir: Int): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("val", dir).put("dir", dir)
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts/$postId/vote")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val o = JSONObject(resp.body?.string() ?: "{}")
                val score = o.optInt("score", -1)
                val myVote = if (o.has("my_vote")) o.optInt("my_vote", dir) else o.optInt("val", dir)
                score to myVote
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun fetchPostLikes(postId: Long): List<HubPostLiker> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts/$postId/likes")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("likes") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val uid = o.optString("uid")
                        if (uid.isBlank()) continue
                        add(
                            HubPostLiker(
                                uid = uid,
                                uname = o.optString("uname").takeIf { it.isNotBlank() && it != "null" },
                                dname = o.optString("dname").takeIf { it.isNotBlank() && it != "null" } ?: "Otaku",
                                avatar = o.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
                                level = o.optInt("lvl", 1).coerceAtLeast(1),
                                isVerified = o.optBoolean("verified", false),
                                ts = o.optLong("ts", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun fetchFollowList(uid: String, type: String): List<HubPostLiker> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/follow/${URLEncoder.encode(uid, "UTF-8")}/list?type=${URLEncoder.encode(type, "UTF-8")}")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("users") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("uid")
                        if (id.isBlank()) continue
                        add(
                            HubPostLiker(
                                uid = id,
                                uname = o.optString("uname").takeIf { it.isNotBlank() && it != "null" },
                                dname = o.optString("dname").takeIf { it.isNotBlank() && it != "null" } ?: "Otaku",
                                avatar = o.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
                                level = o.optInt("lvl", 1).coerceAtLeast(1),
                                isVerified = o.optBoolean("verified", false),
                                ts = o.optLong("ts", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun fetchUserLikes(uid: String): List<HubUserLikeEntry> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/user/${URLEncoder.encode(uid, "UTF-8")}/likes")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("likes") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("uid")
                        if (id.isBlank()) continue
                        add(
                            HubUserLikeEntry(
                                uid = id,
                                uname = o.optString("uname").takeIf { it.isNotBlank() && it != "null" },
                                dname = o.optString("dname").takeIf { it.isNotBlank() && it != "null" } ?: "Otaku",
                                avatar = o.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
                                level = o.optInt("lvl", 1).coerceAtLeast(1),
                                isVerified = o.optBoolean("verified", false),
                                postId = o.optLong("post_id", 0L),
                                postTitle = o.optString("post_title", ""),
                                ts = o.optLong("ts", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun searchMentionUsers(query: String): List<HubPostLiker> = withContext(Dispatchers.IO) {
        val clean = query.trim().removePrefix("@").replace(Regex("""[^A-Za-z0-9_]"""), "")
        if (clean.isEmpty()) return@withContext emptyList()
        val zenkaMatch = if ("zenka".startsWith(clean.lowercase()) || "ai".startsWith(clean.lowercase())) {
            listOf(
                HubPostLiker(
                    uid = "zenka-ai",
                    uname = "zenka",
                    dname = "Zenka AI",
                    avatar = "https://zenkai.cfd/zenka-avatar.jpg",
                    level = 99,
                    isVerified = true,
                    ts = 0L
                )
            )
        } else {
            emptyList()
        }
        if (clean.length < 2) return@withContext zenkaMatch
        try {
            val url = "${com.nyyrox.aniverse.data.supabase.SupabaseManager.SUPABASE_URL}/rest/v1/profiles" +
                "?select=id,username,display_name,avatar_url,level,verified" +
                "&username=not.is.null" +
                "&or=(username.ilike.*$clean*,display_name.ilike.*$clean*)" +
                "&limit=6"
            val req = Request.Builder()
                .url(url)
                .header("apikey", com.nyyrox.aniverse.data.supabase.SupabaseManager.ANON_KEY)
                .header("Authorization", "Bearer ${com.nyyrox.aniverse.data.supabase.SupabaseManager.ANON_KEY}")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext zenkaMatch
                val arr = JSONArray(resp.body?.string() ?: "[]")
                zenkaMatch + buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id")
                        val uname = o.optString("username").takeIf { it.isNotBlank() && it != "null" } ?: continue
                        add(
                            HubPostLiker(
                                uid = id,
                                uname = uname,
                                dname = o.optString("display_name").takeIf { it.isNotBlank() && it != "null" } ?: uname,
                                avatar = o.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                                level = o.optInt("level", 1).coerceAtLeast(1),
                                isVerified = o.optBoolean("verified", false),
                                ts = 0L
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            zenkaMatch
        }
    }

    suspend fun toggleBookmark(token: String, postId: Long): Boolean? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts/$postId/bookmark")
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val o = JSONObject(resp.body?.string() ?: "{}")
                if (o.has("saved")) o.optBoolean("saved", false) else o.optBoolean("bookmarked", false)
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun deletePost(token: String, postId: Long): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts/$postId")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun togglePinPost(token: String, postId: Long): Boolean? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts/$postId/pin")
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                JSONObject(resp.body?.string() ?: "{}").optBoolean("is_pinned", false)
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun recordViews(postIds: List<Long>) = withContext(Dispatchers.IO) {
        if (postIds.isEmpty()) return@withContext
        try {
            val payload = JSONObject().put("ids", JSONArray(postIds.take(25)))
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts/views")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().close()
        } catch (_: Throwable) {
        }
    }

    suspend fun fetchAuthorStats(uid: String): HubAuthorStats = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/stats?uid=${URLEncoder.encode(uid, "UTF-8")}")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext HubAuthorStats()
                val o = JSONObject(resp.body?.string() ?: "{}")
                HubAuthorStats(
                    postsCount = o.optInt("posts_count", 0),
                    totalLikes = o.optInt("total_likes", 0),
                    totalViews = o.optInt("total_views", 0)
                )
            }
        } catch (_: Throwable) {
            HubAuthorStats()
        }
    }

    suspend fun fetchFollowStatus(uid: String, token: String? = null): HubFollowStatus = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/follow/${URLEncoder.encode(uid, "UTF-8")}")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext HubFollowStatus()
                val o = JSONObject(resp.body?.string() ?: "{}")
                HubFollowStatus(
                    followersCount = o.optInt("followers_count", 0),
                    followingCount = o.optInt("following_count", 0),
                    following = o.optBoolean("following", false),
                    followsMe = o.optBoolean("follows_me", false)
                )
            }
        } catch (_: Throwable) {
            HubFollowStatus()
        }
    }

    suspend fun fetchFollowerNotifications(uid: String): List<HubPostLiker> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/follow/notifications?uid=${URLEncoder.encode(uid, "UTF-8")}")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("followers") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("uid")
                        if (id.isBlank()) continue
                        add(
                            HubPostLiker(
                                uid = id,
                                uname = o.optString("uname").takeIf { it.isNotBlank() && it != "null" },
                                dname = o.optString("dname").takeIf { it.isNotBlank() && it != "null" } ?: "Otaku",
                                avatar = o.optString("avatar").takeIf { it.isNotBlank() && it != "null" },
                                level = o.optInt("lvl", 1).coerceAtLeast(1),
                                isVerified = o.optBoolean("verified", false),
                                ts = o.optLong("ts", 0L)
                            )
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    suspend fun toggleFollow(token: String, targetUid: String): Pair<Boolean, Int>? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/follow/${URLEncoder.encode(targetUid, "UTF-8")}")
                .header("Authorization", "Bearer $token")
                .post("{}".toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val o = JSONObject(resp.body?.string() ?: "{}")
                o.optBoolean("following", false) to o.optInt("followers_count", 0)
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun fetchMoments(
        sort: String = "hot",
        limit: Int = 20,
        offset: Int = 0,
        uid: String? = null,
        nsfw: Boolean = false,
        token: String? = null
    ): HubMomentsResult = withContext(Dispatchers.IO) {
        var lastError: String? = null
        repeat(2) { attempt ->
            try {
                val qs = buildList {
                    add("sort=${URLEncoder.encode(sort, "UTF-8")}")
                    add("limit=$limit")
                    if (offset > 0) add("offset=$offset")
                    if (!uid.isNullOrBlank()) add("uid=${URLEncoder.encode(uid, "UTF-8")}")
                    if (nsfw) add("nsfw=1")
                }.joinToString("&")
                val req = Request.Builder()
                    .url("$BASE_URL/api/hub/moments?$qs")
                    .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                    .get()
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "Server error (${resp.code})"
                        if (attempt == 0 && resp.code >= 500) return@repeat
                        return@withContext HubMomentsResult(emptyList(), emptyMap(), error = lastError)
                    }
                    val root = JSONObject(resp.body?.string() ?: "{}")
                    val arr = root.optJSONArray("moments") ?: JSONArray()
                    val moments = buildList {
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let { add(parseMoment(it)) }
                        }
                    }
                    val votes = mutableMapOf<Long, Int>()
                    root.optJSONObject("my_votes")?.let { vo ->
                        val keys = vo.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            k.toLongOrNull()?.let { mid -> votes[mid] = vo.optInt(k, 0) }
                        }
                    }
                    return@withContext HubMomentsResult(moments, votes)
                }
            } catch (t: Throwable) {
                lastError = t.localizedMessage ?: "Network error"
            }
        }
        HubMomentsResult(emptyList(), emptyMap(), error = lastError ?: "Failed to load moments")
    }

    suspend fun createMoment(
        token: String,
        animeId: String,
        animeTitle: String,
        animeCover: String?,
        episode: Int,
        serverId: String,
        audio: String,
        startMs: Long,
        endMs: Long,
        caption: String,
        isNsfw: Boolean
    ): Result<HubMoment> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("anime_id", animeId)
                put("anime_title", animeTitle)
                if (!animeCover.isNullOrBlank()) put("anime_cover", animeCover)
                put("episode", episode)
                put("server_id", serverId)
                put("audio", audio)
                put("start_ms", startMs)
                put("end_ms", endMs)
                put("caption", caption)
                if (isNsfw) put("is_nsfw", true)
            }
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/moments")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(err ?: "Could not share moment (${resp.code})"))
                }
                val obj = JSONObject(raw).optJSONObject("moment")
                    ?: return@withContext Result.failure(IllegalStateException("Invalid response"))
                Result.success(parseMoment(obj))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun voteMoment(token: String, momentId: Long, dir: Int): Int? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("val", dir)
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/moments/$momentId/vote")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                JSONObject(resp.body?.string() ?: "{}").optInt("score", 0)
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun recordMomentViews(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        try {
            val payload = JSONObject().put("ids", JSONArray(ids))
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/moments/views")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().close()
        } catch (_: Throwable) {
        }
    }

    suspend fun updateMoment(
        token: String,
        momentId: Long,
        caption: String,
        isNsfw: Boolean,
        audio: String? = null,
        startMs: Long? = null,
        endMs: Long? = null
    ): Result<HubMoment> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("caption", caption)
                put("is_nsfw", isNsfw)
                if (!audio.isNullOrBlank()) put("audio", audio)
                if (startMs != null) put("start_ms", startMs)
                if (endMs != null) put("end_ms", endMs)
            }
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/moments/$momentId")
                .header("Authorization", "Bearer $token")
                .patch(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(err ?: "Could not update moment (${resp.code})"))
                }
                val obj = JSONObject(raw).optJSONObject("moment")
                    ?: return@withContext Result.failure(IllegalStateException("Invalid response"))
                Result.success(parseMoment(obj))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun deleteMoment(token: String, momentId: Long): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/moments/$momentId")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun updatePost(token: String, postId: Long, title: String, body: String): HubPost? = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("title", title).put("body", body)
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/posts/$postId")
                .header("Authorization", "Bearer $token")
                .patch(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val obj = JSONObject(resp.body?.string() ?: "{}").optJSONObject("post") ?: return@withContext null
                parsePost(obj)
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun reportTarget(
        token: String,
        targetType: String,
        targetId: Long,
        reason: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject()
                .put("target_type", targetType)
                .put("target_id", targetId)
                .put("reason", reason)
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/report")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun fetchBattlePoll(postId: Long, token: String? = null): HubBattlePoll = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/poll/$postId")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use HubBattlePoll()
                val j = JSONObject(resp.body?.string() ?: "{}")
                val cObj = j.optJSONObject("counts") ?: JSONObject()
                val map = mutableMapOf<Int, Int>()
                cObj.keys().forEach { k -> k.toIntOrNull()?.let { idx -> map[idx] = cObj.optInt(k, 0) } }
                val myVote = if (j.has("myVote") && !j.isNull("myVote")) j.optInt("myVote", -1).takeIf { it >= 0 } else null
                HubBattlePoll(counts = map, myVote = myVote)
            }
        } catch (_: Throwable) {
            HubBattlePoll()
        }
    }

    suspend fun voteBattlePoll(postId: Long, optionIdx: Int, token: String): HubBattlePoll? = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext null
        try {
            val payload = JSONObject().put("post_id", postId).put("option_idx", optionIdx)
            val req = Request.Builder()
                .url("$BASE_URL/api/hub/poll/vote")
                .header("Authorization", "Bearer $token")
                .post(payload.toString().toRequestBody("application/json".toMediaTypeOrNull()))
                .build()
            http.newCall(req).execute().use { resp ->
                val j = JSONObject(resp.body?.string() ?: "{}")
                val cObj = j.optJSONObject("counts") ?: JSONObject()
                val map = mutableMapOf<Int, Int>()
                cObj.keys().forEach { k -> k.toIntOrNull()?.let { idx -> map[idx] = cObj.optInt(k, 0) } }
                val myVote = if (j.has("myVote") && !j.isNull("myVote")) j.optInt("myVote", -1).takeIf { it >= 0 } else null
                HubBattlePoll(counts = map, myVote = myVote)
            }
        } catch (_: Throwable) {
            null
        }
    }
}
