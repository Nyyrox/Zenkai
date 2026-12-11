package com.nyyrox.aniverse.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class OnlineEmote(
    val id: String,
    val name: String,
    val animated: Boolean,
    val url: String
)

/**
 * Provides real Google Noto Color Animated Emojis (default) plus searchable
 * 7TV online anime/meme emotes (no API key required).
 */
object SevenTvEmoteRepository {
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val cache = ConcurrentHashMap<String, List<OnlineEmote>>()

    private fun noto(code: String, name: String) = OnlineEmote(
        id = "noto_$code",
        name = name,
        animated = true,
        url = "https://fonts.gstatic.com/s/e/notoemoji/latest/$code/512.gif"
    )

    val ANIMATED_EMOJIS: List<OnlineEmote> = listOf(
        noto("1f602", "joy laugh tears"),
        noto("1f923", "rofl lmao laugh"),
        noto("1f480", "skull dead"),
        noto("1f62d", "sob cry crying"),
        noto("1f525", "fire lit flame"),
        noto("2764_fe0f", "heart love red"),
        noto("1f60d", "heart_eyes love"),
        noto("1f97a", "pleading cute puppy"),
        noto("1f979", "holding_back_tears happy cry"),
        noto("1f92f", "mind_blown exploding"),
        noto("1fae1", "salute respect"),
        noto("1fae0", "melting melt"),
        noto("1f60e", "sunglasses cool"),
        noto("1f921", "clown"),
        noto("1f608", "smiling_imp devil"),
        noto("1f973", "party celebrate"),
        noto("1f440", "eyes look"),
        noto("1f64f", "pray please"),
        noto("1f44d", "thumbsup like"),
        noto("1f44e", "thumbsdown dislike"),
        noto("1f494", "broken_heart sad"),
        noto("1f389", "tada party confetti"),
        noto("2728", "sparkles"),
        noto("1f4af", "100 hundred"),
        noto("1f914", "thinking hmm"),
        noto("1f631", "scream shocked"),
        noto("1f624", "triumph angry"),
        noto("1f621", "rage mad"),
        noto("1f634", "sleeping sleep"),
        noto("1f91d", "handshake deal"),
        noto("1faf6", "heart_hands love"),
        noto("1f37f", "popcorn"),
        noto("1f451", "crown king"),
        noto("1f47b", "ghost"),
        noto("1f4a9", "poop"),
        noto("1f917", "hug"),
        noto("1f92b", "shush quiet"),
        noto("1f928", "raised_eyebrow sus"),
        noto("1f60f", "smirk"),
        noto("1f644", "rolling_eyes"),
        noto("1f62c", "grimace"),
        noto("1f922", "nauseated sick"),
        noto("1f976", "cold_face freezing"),
        noto("1f975", "hot_face"),
        noto("1f927", "sneeze"),
        noto("1f920", "cowboy"),
        noto("1f913", "nerd"),
        noto("1f978", "disguised"),
        noto("1f31f", "glowing_star star"),
        noto("26a1", "zap lightning"),
        noto("1f600", "grinning"),
        noto("1f603", "smiley"),
        noto("1f604", "smile"),
        noto("1f601", "grin"),
        noto("1f606", "laughing"),
        noto("1f605", "sweat_smile"),
        noto("1f642", "slightly_smiling"),
        noto("1f609", "wink"),
        noto("1f60a", "blush"),
        noto("1f607", "innocent halo"),
        noto("1f970", "smiling_hearts"),
        noto("1f929", "star_struck"),
        noto("1f618", "kissing_heart"),
        noto("1f60b", "yum"),
        noto("1f61c", "wink_tongue"),
        noto("1f92a", "zany"),
        noto("1f911", "money_mouth"),
        noto("1f92d", "giggle"),
        noto("1f910", "zipper_mouth"),
        noto("1f610", "neutral"),
        noto("1f611", "expressionless"),
        noto("1f636", "no_mouth"),
        noto("1f612", "unamused"),
        noto("1f925", "lying pinocchio"),
        noto("1f60c", "relieved"),
        noto("1f614", "pensive"),
        noto("1f62a", "sleepy"),
        noto("1f924", "drooling"),
        noto("1f637", "mask"),
        noto("1f912", "thermometer sick"),
        noto("1f915", "head_bandage"),
        noto("1f92e", "vomiting"),
        noto("1f974", "woozy drunk"),
        noto("1f635", "dizzy"),
        noto("1f9d0", "monocle"),
        noto("1f615", "confused"),
        noto("1f61f", "worried"),
        noto("1f641", "frowning"),
        noto("1f62e", "open_mouth"),
        noto("1f62f", "hushed"),
        noto("1f632", "astonished"),
        noto("1f633", "flushed"),
        noto("1f626", "frowning_open"),
        noto("1f627", "anguished"),
        noto("1f628", "fearful"),
        noto("1f630", "cold_sweat"),
        noto("1f625", "disappointed_relieved"),
        noto("1f622", "cry"),
        noto("1f616", "confounded"),
        noto("1f623", "persevere"),
        noto("1f61e", "disappointed"),
        noto("1f613", "sweat"),
        noto("1f629", "weary"),
        noto("1f62b", "tired"),
        noto("1f971", "yawn"),
        noto("1f620", "angry"),
        noto("1f92c", "cursing symbols"),
        noto("1f47f", "imp devil"),
        noto("1f5ff", "moai"),
        noto("1f47d", "alien"),
        noto("1f916", "robot"),
        noto("1f44f", "clap"),
        noto("1f4aa", "muscle flex"),
        noto("1f3b6", "notes music")
    )

    suspend fun searchEmotes(query: String = "emojis", limit: Int = 60): List<OnlineEmote> =
        withContext(Dispatchers.IO) {
            val cleanQ = query.trim().lowercase()
            if (cleanQ.isBlank() || cleanQ == "emojis" || cleanQ == "emoji") {
                val homeCacheKey = "home_mix_$limit"
                cache[homeCacheKey]?.let { if (it.isNotEmpty()) return@withContext it }
                val animePicks = fetchSevenTv("pepe", 24) + fetchSevenTv("anime", 24)
                val combined = (ANIMATED_EMOJIS + animePicks).distinctBy { it.id }
                if (animePicks.isNotEmpty()) {
                    cache[homeCacheKey] = combined
                }
                return@withContext combined
            }

            val matchingNoto = ANIMATED_EMOJIS.filter {
                it.name.contains(cleanQ, ignoreCase = true)
            }

            val cacheKey = "${cleanQ}_$limit"
            val remote = cache[cacheKey] ?: fetchSevenTv(cleanQ, limit).also {
                if (it.isNotEmpty()) cache[cacheKey] = it
            }

            (matchingNoto + remote).distinctBy { it.id }
        }

    private fun fetchSevenTv(cleanQ: String, limit: Int): List<OnlineEmote> {
        return try {
            val safeQ = cleanQ.replace("\\", "\\\\").replace("\"", "\\\"")
            val gql = """
                query {
                  emotes(query: "$safeQ", limit: $limit, page: 1, sort: { value: "popularity", order: DESCENDING }) {
                    items {
                      id
                      name
                      animated
                    }
                  }
                }
            """.trimIndent()
            val body = JSONObject().put("query", gql).toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("https://7tv.io/v3/gql")
                .post(body)
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) emptyList()
                else {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val items = json.optJSONObject("data")
                        ?.optJSONObject("emotes")
                        ?.optJSONArray("items")
                    if (items == null) emptyList()
                    else buildList {
                        for (i in 0 until items.length()) {
                            val obj = items.optJSONObject(i) ?: continue
                            val id = obj.optString("id")
                            val name = obj.optString("name")
                            val animated = obj.optBoolean("animated", false)
                            if (id.isNotBlank() && name.isNotBlank()) {
                                val ext = if (animated) "2x.gif" else "2x.webp"
                                add(
                                    OnlineEmote(
                                        id = id,
                                        name = name,
                                        animated = animated,
                                        url = "https://cdn.7tv.app/emote/$id/$ext"
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
