package com.nyyrox.aniverse.data.ai

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import com.nyyrox.aniverse.data.community.CommentsRepository
import com.nyyrox.aniverse.data.cosmetics.CosmeticRepository
import com.nyyrox.aniverse.data.economy.WalletRepository
import com.nyyrox.aniverse.data.supabase.SupabaseManager
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UserAiSettings(
    val aiName: String = "Haru",
    val gender: String = "male", // "male", "female", "neutral"
    val personalityPreset: String = "calm_companion",
    val purpose: String = "Anime & chill companion",
    val replyStyle: String = "casual_natural",
    val charm: Int = 70,
    val attraction: Int = 40,
    val affection: Int = 65,
    val humor: Int = 65,
    val sarcasm: Int = 35,
    val independence: Int = 70,
    val emotionalIntelligence: Int = 75,
    val initiative: Int = 60,
    val roleplayIntensity: Int = 30,
    val roleplayActions: Boolean = true,
    val customPrompt: String = "",
    val memories: List<String> = emptyList(),
    val avatarUrl: String? = null,
    val bannerUrl: String? = null
) {
    fun toJson(): JSONObject = JSONObject()
        .put("aiName", aiName)
        .put("gender", gender)
        .put("personalityPreset", personalityPreset)
        .put("purpose", purpose)
        .put("replyStyle", replyStyle)
        .put("charm", charm)
        .put("attraction", attraction)
        .put("affection", affection)
        .put("humor", humor)
        .put("sarcasm", sarcasm)
        .put("independence", independence)
        .put("emotionalIntelligence", emotionalIntelligence)
        .put("initiative", initiative)
        .put("roleplayIntensity", roleplayIntensity)
        .put("roleplayActions", roleplayIntensity >= 25)
        .put("customPrompt", customPrompt)
        .put("memories", JSONArray(memories))
        .put("avatarUrl", avatarUrl)
        .put("bannerUrl", bannerUrl)

    companion object {
        fun fromJson(o: JSONObject): UserAiSettings {
            val memArr = o.optJSONArray("memories")
            val memList = buildList {
                if (memArr != null) {
                    for (i in 0 until memArr.length()) {
                        memArr.optString(i).takeIf { it.isNotBlank() && it != "null" }?.let(::add)
                    }
                }
            }
            return UserAiSettings(
                aiName = o.optString("aiName", o.optString("ai_name", "Haru")).ifBlank { "Haru" },
                gender = o.optString("gender", "male").ifBlank { "male" },
                personalityPreset = o.optString("personalityPreset", o.optString("personality_preset", "calm_companion")).ifBlank { "calm_companion" },
                purpose = o.optString("purpose", "Anime & chill companion").takeIf { it.isNotBlank() && it != "null" } ?: "Anime & chill companion",
                replyStyle = o.optString("replyStyle", o.optString("reply_style", "casual_natural")).ifBlank { "casual_natural" },
                charm = o.optInt("charm", 70).coerceIn(0, 100),
                attraction = o.optInt("attraction", 40).coerceIn(0, 100),
                affection = o.optInt("affection", 65).coerceIn(0, 100),
                humor = o.optInt("humor", 65).coerceIn(0, 100),
                sarcasm = o.optInt("sarcasm", 35).coerceIn(0, 100),
                independence = o.optInt("independence", 70).coerceIn(0, 100),
                emotionalIntelligence = o.optInt("emotionalIntelligence", o.optInt("emotional_intelligence", 75)).coerceIn(0, 100),
                initiative = o.optInt("initiative", 60).coerceIn(0, 100),
                roleplayIntensity = o.optInt("roleplayIntensity", o.optInt("roleplay_intensity", 30)).coerceIn(0, 100),
                roleplayActions = if (o.has("roleplayActions")) o.optBoolean("roleplayActions", true) else o.optBoolean("roleplay_actions", true),
                customPrompt = o.optString("customPrompt", o.optString("custom_prompt", "")).takeIf { it != "null" }.orEmpty(),
                memories = memList,
                avatarUrl = o.optString("avatarUrl", o.optString("avatar_url", "")).takeIf { it.isNotBlank() && it != "null" },
                bannerUrl = o.optString("bannerUrl", o.optString("banner_url", "")).takeIf { it.isNotBlank() && it != "null" }
            )
        }
    }
}

data class AiAnimeCard(
    val id: Int,
    val malId: Int? = null,
    val title: String,
    val cover: String? = null,
    val episodes: Int? = null,
    val latestEpisode: Int? = null,
    val score: Double? = null,
    val format: String? = null,
    val status: String? = null,
    val year: Int? = null,
    val genres: List<String> = emptyList(),
    val source: String = "anilist"
)

data class AiImageResult(
    val url: String,
    val caption: String? = null,
    val source: String? = null
)

data class AiVideoResult(
    val videoId: String,
    val title: String,
    val thumbnailUrl: String,
    val streamUrl: String? = null,
    val isHls: Boolean = false,
    val userAgent: String? = null,
    val duration: String? = null,
    val source: String = "YouTube"
)

data class AiVsComparisonData(
    val nameA: String,
    val imageA: String?,
    val nameB: String,
    val imageB: String?,
    val winProbA: Int,
    val winnerName: String,
    val statsA: Map<String, Int>,
    val statsB: Map<String, Int>,
    val summary: String = ""
)

data class AiCastMember(
    val name: String,
    val role: String? = null,
    val photo: String
)

data class AiChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val role: String, // "user" or "assistant"
    val content: String,
    val animeCards: List<AiAnimeCard> = emptyList(),
    val images: List<AiImageResult> = emptyList(),
    val videos: List<AiVideoResult> = emptyList(),
    val cast: List<AiCastMember> = emptyList(),
    val vsComparison: AiVsComparisonData? = null,
    val provider: String? = null,
    val ts: Long = System.currentTimeMillis()
)

data class AiChatResponse(
    val reply: String,
    val provider: String,
    val model: String,
    val remainingToday: Int,
    val dailyLimit: Int,
    val animeCards: List<AiAnimeCard>,
    val images: List<AiImageResult> = emptyList(),
    val videos: List<AiVideoResult> = emptyList(),
    val vsComparison: AiVsComparisonData? = null,
    val cast: List<AiCastMember> = emptyList()
)

object ZenkaAiRepository {
    private const val BASE_URL = "https://zenkai-chat-worker.alammahfooz9276.workers.dev"
    private const val PREFS_NAME = "zenkai_ai_chat_cache"
    private const val KEY_MESSAGES = "messages_v1"
    private const val KEY_SETTINGS = "ai_settings_v1"

    private val publicHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    /** Downloads candidate web/API images to app cache, verifies HTTP 200 + image bytes, and returns local file:// URIs. */
    private suspend fun downloadAndVerifyImages(
        ctx: Context,
        candidates: List<AiImageResult>
    ): List<AiImageResult> = withContext(Dispatchers.IO) {
        if (candidates.isEmpty()) return@withContext emptyList()
        val dir = java.io.File(ctx.cacheDir, "zenkai_ai_imgs").apply { mkdirs() }
        val out = mutableListOf<AiImageResult>()
        for (item in candidates.take(6)) {
            if (item.url.startsWith("file://") || item.url.startsWith("data:")) {
                out += item
                continue
            }
            val tryUrls = buildList {
                val httpsUrl = item.url.replaceFirst("http://", "https://")
                if (httpsUrl.contains("i.pinimg.com/originals/", ignoreCase = true)) {
                    add(httpsUrl.replace("/originals/", "/736x/", ignoreCase = true))
                }
                add(httpsUrl)
            }.distinct()
            val savedUri = tryUrls.firstNotNullOfOrNull { candidateUrl ->
                runCatching {
                    val req = Request.Builder()
                        .url(candidateUrl)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                        .get()
                        .build()
                    publicHttp.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val ct = (resp.header("Content-Type") ?: "").lowercase()
                        if (ct.isNotBlank() && !ct.startsWith("image/")) return@use null
                        val bytes = resp.body?.bytes() ?: return@use null
                        if (bytes.size < 1024) return@use null
                        val ext = when {
                            ct.contains("png") -> "png"
                            ct.contains("webp") -> "webp"
                            else -> "jpg"
                        }
                        val file = java.io.File(dir, "img_${candidateUrl.hashCode().toUInt()}.$ext")
                        file.writeBytes(bytes)
                        "file://${file.absolutePath}"
                    }
                }.getOrNull()
            }
            if (savedUri != null) {
                out += item.copy(url = savedUri)
            }
        }
        out
    }

    private val seenPinterestByTopic = mutableMapOf<String, MutableSet<String>>()
    private val topicBatchCount = mutableMapOf<String, Int>()

    private fun inferConversationSubject(
        prompt: String,
        cards: List<AiAnimeCard>,
        history: List<AiChatMessage>
    ): String {
        val stripStopWords = { s: String ->
            s.replace(
                Regex("\\b(tell me|about|who's|whos|who is|what's|whats|what is|show me|give me|send me|send|search for|search|find|suggest|some|more|the|images?|pics?|pictures?|photos?|artwork|wallpapers?|gallery|pinterest|google|youtube|yt|instagram|insta|reels?|edits?|amv|twixtor|velocity|pg|4k|hd|videos?|clips?|trailers?|scenes?|og|him|her|his|their|them|this|that|it|its|he|she|they|show|anime|series|movie|character|of|for|please|pls|cast|info|explain|okay|ok|any|me)\\b", RegexOption.IGNORE_CASE),
                ""
            ).replace(Regex("[?.,!]+"), " ").replace(Regex("\\s+"), " ").trim()
        }
        val isPronounFollowUp = Regex("\\b(him|her|his|their|them|it|its|he|she|they|more|another)\\b", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        if (isPronounFollowUp) {
            for (msg in history.asReversed().take(6)) {
                if (msg.role == "assistant") {
                    msg.animeCards.firstOrNull()?.title?.takeIf { it.isNotBlank() }?.let { return it }
                    msg.images.firstOrNull()?.caption?.substringBefore("·")?.trim()?.takeIf { it.length >= 2 }?.let { return it }
                    val bold = Regex("\\*\\*([A-Z][A-Za-z0-9:.'&\\- ]{2,36})\\*\\*").find(msg.content)?.groupValues?.getOrNull(1)?.trim()
                    if (!bold.isNullOrBlank()) return bold
                    val skip = setOf("That", "Here", "Which", "What", "Yes", "Yeah", "Sure", "Okay", "Pinterest", "Google", "YouTube", "Produced", "My", "The", "This", "When", "Even", "Wait", "Actually")
                    val cap = Regex("\\b([A-Z][a-z]{2,}(?:\\s+[A-Z][a-z]{2,})*)\\b").findAll(msg.content)
                        .map { it.groupValues[1].trim() }
                        .firstOrNull { cand -> cand.length >= 3 && cand.split(" ").first() !in skip }
                    if (!cap.isNullOrBlank()) return cap
                }
            }
        }
        val promptTopic = stripStopWords(prompt)
        if (promptTopic.length >= 2) return promptTopic
        cards.firstOrNull()?.title?.takeIf { it.isNotBlank() }?.let { return it }
        for (msg in history.asReversed().take(8)) {
            msg.animeCards.firstOrNull()?.title?.takeIf { it.isNotBlank() }?.let { return it }
            msg.images.firstOrNull()?.caption?.substringBefore("·")?.trim()?.takeIf { it.length >= 2 }?.let { return it }
            if (msg.role == "user") {
                val t = stripStopWords(msg.content)
                if (t.length >= 2) return t
            }
        }
        for (msg in history.asReversed().take(6)) {
            val cap = Regex("\\b([A-Z][a-z]{2,}(?:\\s+[A-Z][a-z]{2,})?)\\b").find(msg.content)?.groupValues?.getOrNull(1)
            if (!cap.isNullOrBlank() && cap !in setOf("Here", "Which", "What", "Yes", "Yeah", "Sure", "Okay", "Pinterest", "Google", "YouTube", "Produced")) {
                return cap
            }
        }
        return ""
    }

    private val AI_LABEL_STOPWORDS = setOf(
        "role", "the vibe", "vibe", "protagonist", "overview", "summary", "verdict", "bottom line",
        "stats", "powers", "abilities", "personality", "appearance", "backstory", "note", "bonus",
        "tip", "why", "watch order", "genres", "rating", "cast", "synopsis", "key traits", "fun fact"
    )

    fun refineQueryFromAiReply(
        prompt: String,
        reply: String,
        cards: List<AiAnimeCard>,
        history: List<AiChatMessage>
    ): String {
        val base = inferConversationSubject(prompt, cards, history)
        val quoted = Regex("\"([A-Za-z0-9:.'&\\- ]{4,48})\"").findAll(reply)
            .map { it.groupValues[1].trim() }
            .firstOrNull { !it.contains("image", true) && it.lowercase() !in AI_LABEL_STOPWORDS && !it.contains("mastermind", true) }
        val boldEntity = Regex("\\*\\*([A-Z][A-Za-z0-9:.'&\\- ]{2,36})\\*\\*").findAll(reply)
            .map { it.groupValues[1].trim().trimEnd(':') }
            .firstOrNull { it.lowercase() !in AI_LABEL_STOPWORDS && !it.endsWith(":") }
        val cardTitle = cards.firstOrNull()?.title?.takeIf { it.isNotBlank() }
        return when {
            base.length >= 2 && !cardTitle.isNullOrBlank() && !base.contains(cardTitle, true) -> "$cardTitle $base".trim()
            base.length >= 2 -> base
            !boldEntity.isNullOrBlank() && !cardTitle.isNullOrBlank() && !boldEntity.equals(cardTitle, true) -> "$boldEntity $cardTitle"
            !cardTitle.isNullOrBlank() -> cardTitle
            !boldEntity.isNullOrBlank() -> boldEntity
            !quoted.isNullOrBlank() -> quoted
            else -> ""
        }
    }

    /**
     * On-device image extractor: pulls Pinterest artwork first, AniList character portraits,
     * and MyAnimeList pictures using the AI-refined subject/query.
     */
    private suspend fun extractImagesOnDevice(
        ctx: Context,
        prompt: String,
        reply: String,
        cards: List<AiAnimeCard>,
        history: List<AiChatMessage> = emptyList()
    ): List<AiImageResult> = withContext(Dispatchers.IO) {
        val wantsImages = Regex(
            "\\b(image|images|pic|pics|picture|pictures|photo|photos|artwork|wallpaper|still|stills|ep|episode|gallery|pinterest|more|another|next)\\b",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(prompt)
        val isInfoRequest = Regex(
            "\\b(tell me|about|who's|whos|who is|what's|whats|what is|explain|character|anime|movie|series|show)\\b",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(prompt)
        if (!wantsImages && !isInfoRequest) return@withContext emptyList()

        val out = mutableListOf<AiImageResult>()
        val topCard = cards.firstOrNull() ?: history.asReversed().firstNotNullOfOrNull { it.animeCards.firstOrNull() }
        val subjectQuery = refineQueryFromAiReply(prompt, reply, cards, history)

        // 1. TMDB Episode Still if episode number is mentioned
        val epMatch = Regex("\\b(?:ep(?:isode)?\\.?\\s*#?\\s*|#\\s*)(\\d{1,4})\\b", RegexOption.IGNORE_CASE).find(prompt)
        val epNum = epMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (epNum != null && epNum > 0 && topCard != null) {
            runCatching {
                val ep = EpisodeRepository.getEpisode(
                    animeId = topCard.id,
                    episodeNumber = epNum,
                    titleHint = topCard.title,
                    malIdHint = topCard.malId
                )
                ep.stillUrl?.let { u ->
                    out += AiImageResult(
                        url = u,
                        caption = "${ep.animeTitle} Ep $epNum${ep.title?.let { t -> " — $t" } ?: ""}",
                        source = "TMDB Episode Still"
                    )
                }
            }
        }

        // 2. AniList Character Images (ONLY when anime/manga context AND returned name actually matches query)
        val isAnimeContext = cards.isNotEmpty() || Regex(
            "\\b(anime|manga|anilist|myanimelist|episode|chapter|shonen|seinen|isekai|ninja|shinobi|pirate|sorcerer|slime|hokage|bankai)\\b",
            RegexOption.IGNORE_CASE
        ).containsMatchIn("$prompt $reply")

        var matchedMediaTitle: String? = null
        var matchedMalId: Int? = null
        if (isAnimeContext && subjectQuery.length >= 2) {
            runCatching {
                val gql = """
                    query (${'$'}search: String) {
                      Character(search: ${'$'}search) {
                        name { full }
                        image { large medium }
                        media(sort: POPULARITY_DESC, page: 1, perPage: 1) {
                          nodes { id idMal title { english romaji } }
                        }
                      }
                    }
                """.trimIndent()
                val body = JSONObject().put("query", gql).put("variables", JSONObject().put("search", subjectQuery)).toString()
                    .toRequestBody("application/json".toMediaTypeOrNull())
                val req = Request.Builder().url("https://graphql.anilist.co").post(body).build()
                publicHttp.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val ch = JSONObject(resp.body?.string() ?: "{}")
                            .optJSONObject("data")?.optJSONObject("Character")
                        if (ch != null) {
                            val chName = ch.optJSONObject("name")?.optString("full").orEmpty()
                            val imgUrl = ch.optJSONObject("image")?.optString("large")?.takeIf { it.startsWith("http") }
                                ?: ch.optJSONObject("image")?.optString("medium")?.takeIf { it.startsWith("http") }
                            val mediaNode = ch.optJSONObject("media")?.optJSONArray("nodes")?.optJSONObject(0)
                            val mediaTitle = mediaNode?.optJSONObject("title")?.let { t ->
                                t.optString("english").takeIf { it.isNotBlank() && it != "null" }
                                    ?: t.optString("romaji").takeIf { it.isNotBlank() && it != "null" }
                            }
                            if (!mediaTitle.isNullOrBlank()) matchedMediaTitle = mediaTitle
                            mediaNode?.optInt("idMal")?.takeIf { it > 0 }?.let { matchedMalId = it }
                            val nameMatchesQuery = chName.contains(subjectQuery, ignoreCase = true) ||
                                subjectQuery.split(" ").any { w -> w.length >= 3 && chName.contains(w, ignoreCase = true) }
                            if (imgUrl != null && nameMatchesQuery && (reply.contains(chName.split(" ").first(), ignoreCase = true) || prompt.contains(subjectQuery, ignoreCase = true) || wantsImages)) {
                                out += AiImageResult(
                                    url = imgUrl,
                                    caption = listOfNotNull(chName.takeIf { it.isNotBlank() }, mediaTitle).joinToString(" · "),
                                    source = "AniList"
                                )
                            }
                        }
                    }
                }
            }
        }

        val isMoreRequest = Regex("\\b(more|another|next|other)\\b", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        val replyEntities = if (!isAnimeContext) {
            Regex("\\b([A-Z][a-z]{2,}(?:\\s+[A-Z][a-z]{2,}){1,2})\\b").findAll(reply)
                .map { it.groupValues[1].trim() }
                .filter { it !in setOf("Ah", "The", "This", "That", "Here", "Plus") }
                .distinct()
                .take(2)
                .joinToString(" ")
        } else ""
        val pinterestQuery = listOfNotNull(
            subjectQuery.takeIf { it.length >= 2 },
            replyEntities.takeIf { it.isNotBlank() && !subjectQuery.contains(it, true) },
            matchedMediaTitle?.takeIf { isAnimeContext && it.isNotBlank() && !subjectQuery.contains(it, true) }
        ).joinToString(" ").trim()
        if (pinterestQuery.length >= 2) {
            val topicKey = pinterestQuery.lowercase()
            val batch = if (isMoreRequest) (topicBatchCount[topicKey] ?: 0) + 1 else (topicBatchCount[topicKey] ?: 0)
            topicBatchCount[topicKey] = batch
            val seenSet = seenPinterestByTopic.getOrPut(topicKey) { mutableSetOf() }
            val pinResults = runCatching {
                ZenkaiWebExtractors.searchPinterestImages(ctx, pinterestQuery, batch, seenSet)
            }.getOrDefault(emptyList())
            pinResults.forEach { seenSet.add(it.url) }
            if (isMoreRequest && pinResults.isNotEmpty()) {
                return@withContext pinResults.distinctBy { it.url }.take(6)
            }
            if (pinResults.isNotEmpty()) {
                out.addAll(0, pinResults.take(5))
            }
        }

        // 4. AniList / MyAnimeList official artwork fallback (anime/manga only)
        val malId = topCard?.malId ?: matchedMalId
        if (isAnimeContext && malId != null && malId > 0 && out.size < 6) {
            runCatching {
                val req = Request.Builder().url("https://api.jikan.moe/v4/anime/$malId/pictures").get().build()
                publicHttp.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("data") ?: JSONArray()
                        for (i in 0 until minOf(arr.length(), 3)) {
                            val jpg = arr.optJSONObject(i)?.optJSONObject("jpg") ?: continue
                            val u = jpg.optString("large_image_url").takeIf { it.startsWith("http") }
                                ?: jpg.optString("image_url").takeIf { it.startsWith("http") }
                                ?: continue
                            out += AiImageResult(u, "${topCard?.title ?: matchedMediaTitle ?: subjectQuery} · Official Art", "MyAnimeList")
                        }
                    }
                }
            }
        }
        out.distinctBy { it.url }.take(6)
    }

    private fun detectVsPair(prompt: String): Pair<String, String>? {
        val clean = prompt
            .replace(Regex("\\b(who would win|who wins|compare|between|fight|battle|matchup)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[?.,!]+"), " ")
            .trim()
        val m = Regex("""^(.{2,30}?)\s+(?:vs\.?|versus|and|or)\s+(.{2,30})$""", RegexOption.IGNORE_CASE).find(clean)
            ?: return null
        val a = m.groupValues[1].trim()
        val b = m.groupValues[2].trim()
        return if (a.length >= 2 && b.length >= 2) a to b else null
    }

    private suspend fun buildVsComparison(
        ctx: Context,
        token: String,
        nameA: String,
        nameB: String
    ): AiVsComparisonData? = withContext(Dispatchers.IO) {
        runCatching {
            val repo = com.nyyrox.aniverse.data.character.CharacterIntelligenceRepository
            repo.init(ctx)
            val sA = repo.searchCharacters(query = nameA, perPage = 1).firstOrNull() ?: return@runCatching null
            val sB = repo.searchCharacters(query = nameB, perPage = 1).firstOrNull() ?: return@runCatching null
            var dA = repo.loadCharacterDossier(sA.id) ?: return@runCatching null
            var dB = repo.loadCharacterDossier(sB.id) ?: return@runCatching null
            if (token.isNotBlank()) {
                if (!dA.aiEnriched) dA = repo.enrichWithZenkaAi(token, dA)
                if (!dB.aiEnriched) dB = repo.enrichWithZenkaAi(token, dB)
            }
            val sim = repo.simulateBattle(token, dA, dB)
            if (!sim.hasStats) return@runCatching null
            fun axesToMap(axes: List<com.nyyrox.aniverse.data.character.PowerStatAxis>): Map<String, Int> =
                axes.mapNotNull { ax -> ax.value?.let { ax.key.uppercase() to it } }.toMap()
            AiVsComparisonData(
                nameA = dA.name,
                imageA = dA.imageUrl,
                nameB = dB.name,
                imageB = dB.imageUrl,
                winProbA = sim.winProbabilityA ?: 50,
                winnerName = sim.winnerName,
                statsA = axesToMap(dA.powerStats.axes),
                statsB = axesToMap(dB.powerStats.axes),
                summary = sim.summary
            )
        }.getOrNull()
    }

    /** Searches YouTube for character edits, AMVs, or show trailers/clips and attaches playable stream metadata. */
    private suspend fun extractVideosOnDevice(
        ctx: Context,
        prompt: String,
        reply: String,
        cards: List<AiAnimeCard>,
        history: List<AiChatMessage>
    ): List<AiVideoResult> = withContext(Dispatchers.IO) {
        val vsPair = detectVsPair(prompt)
        val wantsEdit = vsPair != null || Regex("\\b(edit|edits|amv|twixtor|velocity|reels?|instagram|insta)\\b", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        val isInfoRequest = Regex("\\b(tell me|about|who's|whos|who is|what's|whats|what is|explain|show)\\b", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        val wantsVideo = wantsEdit || isInfoRequest || Regex("\\b(video|videos|clip|clips|trailer|trailers|scene|scenes|watch)\\b", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        if (!wantsVideo) return@withContext emptyList()

        val topic = if (vsPair != null) "${vsPair.first} vs ${vsPair.second}" else refineQueryFromAiReply(prompt, reply, cards, history)
        if (topic.length < 2) return@withContext emptyList()

        val ytQuery = if (vsPair != null) "$topic fight scene edit" else if (wantsEdit) "$topic edit" else topic
        val ytResults = runCatching {
            com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.searchYouTube(ytQuery, limit = 5)
                .take(3)
                .map { h ->
                    val extracted = runCatching {
                        com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.extract(h.videoId)
                    }.getOrNull()
                    val bestUrl = extracted?.hlsUrl ?: extracted?.progressiveFallback?.streamUrl ?: extracted?.streamUrl ?: extracted?.mpdUrl
                    AiVideoResult(
                        videoId = h.videoId,
                        title = h.title,
                        thumbnailUrl = h.thumbnailUrl,
                        streamUrl = bestUrl,
                        isHls = extracted?.hlsUrl != null,
                        userAgent = extracted?.userAgent,
                        duration = h.durationText,
                        source = if (h.durationText == "Short" || wantsEdit) "YouTube Shorts" else "YouTube"
                    )
                }
        }.getOrDefault(emptyList())

        val igResults = runCatching {
            ZenkaiWebExtractors.searchInstagramReels(ctx, topic, limit = 3).mapNotNull { p ->
                if (p.directVideoUrl.isNullOrBlank() && p.imageUrl.isNullOrBlank()) return@mapNotNull null
                val code = Regex("instagram\\.com/reels?/([A-Za-z0-9_-]+)").find(p.url)?.groupValues?.get(1)
                    ?: return@mapNotNull null
                AiVideoResult(
                    videoId = "ig_$code",
                    title = p.title,
                    thumbnailUrl = p.imageUrl ?: "",
                    streamUrl = p.directVideoUrl,
                    isHls = false,
                    duration = "Reel",
                    source = "Instagram"
                )
            }
        }.getOrDefault(emptyList())

        val pinResults = runCatching {
            val qEnc = java.net.URLEncoder.encode("site:pinterest.com/pin $topic anime video", "UTF-8")
            val req = Request.Builder()
                .url("https://html.duckduckgo.com/html/?q=$qEnc")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .get()
                .build()
            val pinUrls = publicHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) emptyList()
                else Regex("""https?://(?:www\.)?pinterest\.com/pin/\d+/?""").findAll(resp.body?.string().orEmpty())
                    .map { it.value }.distinct().take(3).toList()
            }
            pinUrls.mapNotNull { pUrl ->
                val prev = ZenkaiWebExtractors.extractSocialLinkPreview(ctx, pUrl) ?: return@mapNotNull null
                val vUrl = prev.directVideoUrl?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
                AiVideoResult(
                    videoId = "pin_${pUrl.hashCode()}",
                    title = prev.title,
                    thumbnailUrl = prev.imageUrl ?: "",
                    streamUrl = vUrl,
                    isHls = vUrl.contains(".m3u8"),
                    duration = "Pin Video",
                    source = "Pinterest"
                )
            }
        }.getOrDefault(emptyList())

        (ytResults + igResults + pinResults).distinctBy { it.videoId }.take(6)
    }

    /**
     * Verifies backend-returned cast against the AI reply so mismatched TMDB/AniList hits
     * (e.g. picking a Japanese show named "Retro" for a 2025 Tamil film) are replaced or dropped.
     */
    private suspend fun verifyOrFixCast(
        prompt: String,
        reply: String,
        rawCast: List<AiCastMember>,
        animeCards: List<AiAnimeCard>,
        history: List<AiChatMessage>
    ): List<AiCastMember> = withContext(Dispatchers.IO) {
        if (rawCast.isEmpty() && !Regex("\\b(cast|actors?|starring|stars|voice)\\b", RegexOption.IGNORE_CASE).containsMatchIn("$prompt $reply")) {
            return@withContext rawCast
        }
        val replyLow = reply.lowercase()
        val anyCastInReply = rawCast.any { m ->
            val n = m.name.trim().lowercase()
            n.length >= 4 && replyLow.contains(n)
        }
        val hasSuspiciousRole = rawCast.any { (it.role ?: "").contains("Self - Host", ignoreCase = true) }
        val mentionsCastInReply = Regex("\\b(starring|stars|played by|cast:|cast\\b|directed by)\\b", RegexOption.IGNORE_CASE).containsMatchIn(reply)

        if (rawCast.isNotEmpty() && anyCastInReply && !hasSuspiciousRole) {
            return@withContext rawCast
        }
        if (rawCast.isNotEmpty() && !mentionsCastInReply && !hasSuspiciousRole && animeCards.isEmpty()) {
            return@withContext rawCast
        }

        // Try AniList cast if an anime card is attached
        val topAnime = animeCards.firstOrNull()
        if (topAnime != null && topAnime.id > 0) {
            val alCast = runCatching {
                val gql = """
                    query (${'$'}id: Int) {
                      Media(id: ${'$'}id) {
                        characters(sort: [ROLE, FAVOURITES_DESC], page: 1, perPage: 8) {
                          edges {
                            role
                            node { name { full } image { medium large } }
                            voiceActors(language: JAPANESE, sort: FAVOURITES_DESC) { name { full } image { medium large } }
                          }
                        }
                      }
                    }
                """.trimIndent()
                val body = JSONObject().put("query", gql).put("variables", JSONObject().put("id", topAnime.id)).toString()
                    .toRequestBody("application/json".toMediaTypeOrNull())
                val req = Request.Builder().url("https://graphql.anilist.co").post(body).build()
                publicHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val edges = JSONObject(resp.body?.string() ?: "{}")
                        .optJSONObject("data")?.optJSONObject("Media")
                        ?.optJSONObject("characters")?.optJSONArray("edges") ?: return@use emptyList()
                    buildList {
                        for (i in 0 until edges.length()) {
                            val e = edges.optJSONObject(i) ?: continue
                            val chName = e.optJSONObject("node")?.optJSONObject("name")?.optString("full").orEmpty()
                            val va = e.optJSONArray("voiceActors")?.optJSONObject(0)
                            val vaName = va?.optJSONObject("name")?.optString("full").orEmpty()
                            val photo = va?.optJSONObject("image")?.optString("medium")
                                ?: e.optJSONObject("node")?.optJSONObject("image")?.optString("medium").orEmpty()
                            if (photo.startsWith("http") && (vaName.isNotBlank() || chName.isNotBlank())) {
                                add(AiCastMember(name = vaName.ifBlank { chName }, role = chName.ifBlank { null }, photo = photo))
                            }
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (alCast.isNotEmpty()) return@withContext alCast
        }

        // Try TMDB multi-search via zenkai.cfd using title/year/actor hints from the reply or recent user prompt
        val yearHint = Regex("\\b(19\\d{2}|20\\d{2})\\b").find(reply)?.groupValues?.getOrNull(1)
        val queryCandidates = buildList {
            Regex("(?:^|\\s)([A-Z][A-Za-z0-9:.'&-]{2,40})\\s+is\\s+(?:actually\\s+)?(?:a|an)\\b").find(reply)?.groupValues?.getOrNull(1)?.let(::add)
            Regex("\"([^\"]{2,40})\"").findAll(reply).map { it.groupValues[1] }.forEach(::add)
            val recentUser = (listOf(prompt) + history.filter { it.role == "user" }.takeLast(3).reversed().map { it.content })
                .firstOrNull { !Regex("^(casts?|more info|tell me more|details)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.trim()) }
            if (!recentUser.isNullOrBlank()) {
                add(recentUser.replace(Regex("\\b(tell me|about|cast|casts|more info|movie|series|film)\\b", RegexOption.IGNORE_CASE), "").trim())
            }
        }.map { it.trim() }.filter { it.length >= 2 }.distinct().take(3)

        for (q in queryCandidates) {
            val fixed = runCatching {
                val results = com.nyyrox.aniverse.data.movie.MovieRepository.search(q, "multi")
                if (results.isEmpty()) return@runCatching emptyList()

                var bestItem: com.nyyrox.aniverse.data.movie.MovieItem? = null
                var bestScore = -1
                for (item in results.take(8)) {
                    if (item.type != "movie" && item.type != "tv") continue
                    var score = 0
                    if (yearHint != null && (item.year ?: "").startsWith(yearHint)) score += 5
                    if (item.title.equals(q, ignoreCase = true)) score += 3
                    if (replyLow.contains("tamil") && item.overview.contains("Tamil", true)) score += 4
                    if (replyLow.contains("hindi") && item.overview.contains("Hindi", true)) score += 4
                    if (replyLow.contains("malayalam") && item.overview.contains("Malayalam", true)) score += 4
                    if (replyLow.contains("telugu") && item.overview.contains("Telugu", true)) score += 4
                    if (score > bestScore) {
                        bestScore = score
                        bestItem = item
                    }
                }
                val chosen = bestItem ?: return@runCatching emptyList()
                if (bestScore <= 0) return@runCatching emptyList()

                val details = com.nyyrox.aniverse.data.movie.MovieRepository.getDetails(chosen.id, chosen.type)
                    ?: return@runCatching emptyList()
                details.cast.take(8).mapNotNull { c ->
                    val photo = c.photoUrl?.takeIf { it.startsWith("http") } ?: return@mapNotNull null
                    AiCastMember(name = c.name, role = c.character.takeIf { it.isNotBlank() }, photo = photo)
                }
            }.getOrDefault(emptyList())
            if (fixed.isNotEmpty()) return@withContext fixed
        }

        // If backend cast clearly contradicts the reply (named actors missing + suspicious role), hide wrong cast
        if (mentionsCastInReply && !anyCastInReply) emptyList() else rawCast
    }

    /** Browser-style image search inside the APK: a hidden WebView loads Bing Images (device IP, no API key) and reads the result tiles. */
    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun webViewImageSearch(ctx: Context, query: String): List<AiImageResult> =
        withTimeoutOrNull(9000) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<List<AiImageResult>> { cont ->
                    val wv = WebView(ctx)
                    var fired = false
                    fun finish(list: List<AiImageResult>) {
                        if (cont.isActive) cont.resume(list)
                        wv.post { wv.destroy() }
                    }
                    wv.settings.javaScriptEnabled = true
                    wv.settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(v: WebView, url: String?) {
                            if (fired) return
                            fired = true
                            v.postDelayed({
                                v.evaluateJavascript(
                                    "JSON.stringify([...document.querySelectorAll('a.iusc')].slice(0,10).map(a=>{try{const m=JSON.parse(a.getAttribute('m'));return{u:m.turl||m.murl,n:m.t,h:new URL(m.purl).hostname.replace('www.','')}}catch(e){return null}}).filter(Boolean))"
                                ) { raw ->
                                    val list = runCatching {
                                        val arr = JSONArray(org.json.JSONTokener(raw).nextValue() as String)
                                        (0 until arr.length()).mapNotNull { i ->
                                            val o = arr.getJSONObject(i)
                                            o.optString("u").takeIf { it.startsWith("http") }?.let {
                                                AiImageResult(it, o.optString("n").take(80).ifBlank { null }, o.optString("h").ifBlank { "Web" })
                                            }
                                        }
                                    }.getOrDefault(emptyList())
                                    finish(list)
                                }
                            }, 900)
                        }
                    }
                    cont.invokeOnCancellation { wv.post { wv.destroy() } }
                    wv.loadUrl("https://www.bing.com/images/search?q=${java.net.URLEncoder.encode(query, "UTF-8")}&adlt=strict&form=HDRSC2")
                }
            }
        } ?: emptyList()

    /** In-app URL & HTML metadata fetcher so the APK can open/read public web links directly. */
    private suspend fun fetchUrlMetadataOnDevice(rawUrl: String): JSONObject? = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml,application/json;q=0.9")
                .get()
                .build()
            publicHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string()?.take(60_000).orEmpty()
                val title = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)
                    ?: Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)
                val desc = Regex("""<meta[^>]+property=["']og:description["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)
                    ?: Regex("""<meta[^>]+name=["']description["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)
                val ogImg = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(raw)?.groupValues?.getOrNull(1)
                val text = raw
                    .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(2500)
                JSONObject()
                    .put("url", url)
                    .put("title", title?.trim())
                    .put("description", desc?.trim())
                    .put("ogImage", ogImg?.takeIf { it.startsWith("http") })
                    .put("content", text)
            }
        }.getOrNull()
    }

    private data class OnDeviceContext(
        val cards: List<AiAnimeCard> = emptyList(),
        val summary: JSONObject? = null,
        val fallbackReply: String? = null
    )

    private suspend fun fetchOnDeviceContext(
        prompt: String,
        vm: MainViewModel,
        onStatus: (String) -> Unit
    ): OnDeviceContext = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        val isGreeting = Regex("^(hi+|hie+|hey+|hello+|yo+|sup+|hola|ok+|okay+|hm+|\\?+|bruh+)$", RegexOption.IGNORE_CASE).matches(cleanPrompt)
        val isFollowUp = Regex("^(why|how come|really|which|explain|tell me more|what do you mean|are you sure|good for me|why do you)\\b", RegexOption.IGNORE_CASE).containsMatchIn(cleanPrompt)
        if (isGreeting || isFollowUp || Regex("\\b(streak|coin|coins|zc|xp|level|balance|wallet)\\b", RegexOption.IGNORE_CASE).containsMatchIn(cleanPrompt)) {
            return@withContext OnDeviceContext()
        }

        val watchedIds = (vm.watchlist.map { it.animeId } + vm.history.map { it.animeId }).toSet()
        val isRec = Regex("\\b(suggest\\w*|rec+om+end\\w*|what should i watch|bored|random|pick|anything to watch|anything else|what else|more picks|another|else)\\b", RegexOption.IGNORE_CASE).containsMatchIn(cleanPrompt)

        fun mapMedia(m: JSONObject): AiAnimeCard {
            val tObj = m.optJSONObject("title")
            val title = tObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                ?: tObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                ?: tObj?.optString("native")?.takeIf { it.isNotBlank() && it != "null" }
                ?: "Unknown"
            val cover = m.optJSONObject("coverImage")?.optString("large")?.takeIf { it.isNotBlank() && it != "null" }
            val nextEp = m.optJSONObject("nextAiringEpisode")?.optInt("episode", -1)?.takeIf { it > 1 }?.let { it - 1 }
            val score = if (m.has("averageScore") && !m.isNull("averageScore")) (m.optInt("averageScore") / 10.0) else null
            val gArr = m.optJSONArray("genres")
            val genres = buildList {
                if (gArr != null) for (i in 0 until minOf(3, gArr.length())) add(gArr.optString(i))
            }
            return AiAnimeCard(
                id = m.optInt("id"),
                malId = if (m.has("idMal") && !m.isNull("idMal")) m.optInt("idMal") else null,
                title = title,
                cover = cover,
                episodes = if (m.has("episodes") && !m.isNull("episodes")) m.optInt("episodes") else null,
                latestEpisode = nextEp,
                score = score,
                format = m.optString("format").takeIf { it.isNotBlank() && it != "null" },
                status = m.optString("status").takeIf { it.isNotBlank() && it != "null" },
                year = if (m.has("seasonYear") && !m.isNull("seasonYear")) m.optInt("seasonYear") else null,
                genres = genres,
                source = "anilist"
            )
        }

        if (isRec) {
            val genreMatch = Regex("\\b(Action|Adventure|Comedy|Drama|Fantasy|Horror|Mystery|Psychological|Romance|Sci-Fi|Slice of Life|Sports|Supernatural|Thriller)\\b", RegexOption.IGNORE_CASE)
                .find(cleanPrompt)?.value
            withContext(Dispatchers.Main) { onStatus(if (genreMatch != null) "Searching $genreMatch on AniList..." else "Searching AniList...") }
            runCatching {
                val gql = if (genreMatch != null) {
                    "query (\$genre: String) { Page(page: 1, perPage: 10) { media(type: ANIME, genre_in: [\$genre], sort: SCORE_DESC, isAdult: false) { id idMal title { english romaji native } coverImage { large } episodes averageScore format status seasonYear genres nextAiringEpisode { episode airingAt } } } }"
                } else {
                    "query { Page(page: 1, perPage: 10) { media(type: ANIME, sort: POPULARITY_DESC, isAdult: false) { id idMal title { english romaji native } coverImage { large } episodes averageScore format status seasonYear genres nextAiringEpisode { episode airingAt } } } }"
                }
                val body = JSONObject().put("query", gql).apply {
                    if (genreMatch != null) put("variables", JSONObject().put("genre", genreMatch))
                }.toString().toRequestBody("application/json".toMediaTypeOrNull())
                val req = Request.Builder().url("https://graphql.anilist.co").post(body).build()
                publicHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val media = JSONObject(resp.body?.string() ?: "{}").optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") ?: return@use
                    val cards = buildList {
                        for (i in 0 until media.length()) {
                            val m = media.optJSONObject(i) ?: continue
                            if (!watchedIds.contains(m.optInt("id"))) {
                                add(mapMedia(m))
                                if (size >= 3) break
                            }
                        }
                    }
                    if (cards.isNotEmpty()) {
                        val itemsArr = JSONArray().apply {
                            cards.forEach { c ->
                                put(JSONObject().put("id", c.id).put("title", c.title).put("episodes", c.episodes).put("score", c.score).put("format", c.format).put("status", c.status).put("cover", c.cover).put("genres", JSONArray(c.genres)))
                            }
                        }
                        val summary = JSONObject().put("mode", "recommendations").put("topGenre", genreMatch).put("items", itemsArr)
                        val lines = cards.mapIndexed { idx, c ->
                            val meta = listOfNotNull(c.format, c.episodes?.let { "$it ep" }, c.score?.let { "★ $it" }).joinToString(" · ")
                            "${idx + 1}. **${c.title}**${if (meta.isNotBlank()) " ($meta)" else ""}"
                        }.joinToString("\n")
                        val reply = "Here are top picks${if (genreMatch != null) " for **$genreMatch**" else ""}:\n\n$lines"
                        return@withContext OnDeviceContext(cards, summary, reply)
                    }
                }
            }
            return@withContext OnDeviceContext()
        }

        val looksLikeLookup = Regex("\\b(ep|eps|episode|episodes|latest|last|newest|airing|schedule|release|released|anime|manga|show|series|movie|info|details|about|anilist|mal|jikan|web|search|check|exist|exists|reached)\\b", RegexOption.IGNORE_CASE).containsMatchIn(cleanPrompt)
        if (!looksLikeLookup) return@withContext OnDeviceContext()

        val cleanShow = cleanPrompt
            .replace(Regex("\\b(whats|what's|what is|whtas|tell me|the|latest|last|newest|current|ep|eps|episode|episodes|of|on|for|about|when|does|is|airing|release|date|info|details|please|dude|bro|man|yo|show|get|some|web|search|check|anilist|or|mal|jikan|it|exists|exist|better|to)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("[?!.]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleanShow.length >= 2 && cleanShow.split(" ").size <= 6) {
            withContext(Dispatchers.Main) { onStatus("Searching AniList...") }
            runCatching {
                val gql = "query (\$search: String) { Page(page: 1, perPage: 4) { media(search: \$search, type: ANIME, sort: POPULARITY_DESC, isAdult: false) { id idMal title { english romaji native } coverImage { large } episodes averageScore format status seasonYear genres nextAiringEpisode { episode airingAt } } } }"
                val body = JSONObject().put("query", gql).put("variables", JSONObject().put("search", cleanShow)).toString().toRequestBody("application/json".toMediaTypeOrNull())
                val req = Request.Builder().url("https://graphql.anilist.co").post(body).build()
                publicHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val media = JSONObject(resp.body?.string() ?: "{}").optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") ?: return@use
                    val cards = buildList {
                        for (i in 0 until minOf(2, media.length())) {
                            media.optJSONObject(i)?.let { add(mapMedia(it)) }
                        }
                    }
                    if (cards.isNotEmpty()) {
                        val first = cards[0]
                        val itemsArr = JSONArray().apply {
                            for (i in 0 until minOf(2, media.length())) {
                                val m = media.optJSONObject(i) ?: continue
                                val nextObj = m.optJSONObject("nextAiringEpisode")
                                put(JSONObject()
                                    .put("title", cards.getOrNull(i)?.title)
                                    .put("episodes", cards.getOrNull(i)?.episodes)
                                    .put("latestAiredEpisode", cards.getOrNull(i)?.latestEpisode)
                                    .put("nextEpisode", nextObj?.optInt("episode"))
                                    .put("status", cards.getOrNull(i)?.status)
                                    .put("score", cards.getOrNull(i)?.score)
                                )
                            }
                        }
                        val epLine = first.latestEpisode?.let { "Latest aired: **Episode $it**" }
                            ?: first.episodes?.let { "Total: **$it episodes**" }
                            ?: "Ongoing"
                        val reply = "**${first.title}** (${listOfNotNull(first.status, first.score?.let { "★ $it" }).joinToString(" · ")})\n$epLine"
                        return@withContext OnDeviceContext(cards, JSONObject().put("mode", "lookup").put("query", cleanShow).put("items", itemsArr), reply)
                    }
                }
            }
        }

        if (Regex("\\b(web|search|check|info|who is|what is|tell me about|explain)\\b", RegexOption.IGNORE_CASE).containsMatchIn(cleanPrompt)) {
            withContext(Dispatchers.Main) { onStatus("Searching the web...") }
            runCatching {
                val qEnc = java.net.URLEncoder.encode(cleanShow.ifBlank { cleanPrompt }, "UTF-8")
                val req = Request.Builder().url("https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$qEnc&format=json&srlimit=3").header("User-Agent", "ZenkaiAndroid/1.0").build()
                publicHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val arr = JSONObject(resp.body?.string() ?: "{}").optJSONObject("query")?.optJSONArray("search") ?: return@use
                    if (arr.length() > 0) {
                        val first = arr.getJSONObject(0)
                        val title = first.optString("title")
                        var extract = first.optString("snippet").replace(Regex("<[^>]+>"), "")
                        runCatching {
                            val tEnc = java.net.URLEncoder.encode(title, "UTF-8")
                            val exReq = Request.Builder().url("https://en.wikipedia.org/w/api.php?action=query&prop=extracts&exintro=1&explaintext=1&exchars=1200&titles=$tEnc&format=json").header("User-Agent", "ZenkaiAndroid/1.0").build()
                            publicHttp.newCall(exReq).execute().use { exResp ->
                                if (exResp.isSuccessful) {
                                    val pages = JSONObject(exResp.body?.string() ?: "{}").optJSONObject("query")?.optJSONObject("pages")
                                    val firstKey = pages?.keys()?.asSequence()?.firstOrNull()
                                    val fullText = firstKey?.let { pages.optJSONObject(it)?.optString("extract") }?.trim()
                                    if (!fullText.isNullOrBlank()) extract = fullText
                                }
                            }
                        }
                        val url = "https://en.wikipedia.org/wiki/${title.replace(" ", "_")}"
                        val summary = JSONObject().put("mode", "web").put("title", title).put("extract", extract).put("url", url)
                        return@withContext OnDeviceContext(emptyList(), summary, "**$title**\n$extract\n$url")
                    }
                }
            }
        }
        OnDeviceContext()
    }

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isSending = MutableStateFlow(false)
    val isSendingFlow = _isSending.asStateFlow()

    private val _thinkingStatus = MutableStateFlow("Typing...")
    val thinkingStatusFlow = _thinkingStatus.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReplyFlow = _streamingReply.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messagesFlow = _messages.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastErrorFlow = _lastError.asStateFlow()

    fun ensureMessagesLoaded(context: Context): List<AiChatMessage> {
        if (_messages.value.isEmpty() && !_isSending.value) {
            _messages.value = loadLocalHistory(context)
        }
        return _messages.value
    }

    fun clearChatHistory(context: Context) {
        _messages.value = emptyList()
        _streamingReply.value = ""
        clearLocalHistory(context)
    }

    fun clearLastError() {
        _lastError.value = null
    }

    fun sendInBackground(
        context: Context,
        vm: MainViewModel,
        message: String,
        settings: UserAiSettings,
        imageDataUrl: String? = null
    ) {
        val clean = message.trim().ifBlank { if (!imageDataUrl.isNullOrBlank()) "Analyze this image" else "" }
        if (clean.isEmpty() || _isSending.value) return
        val appCtx = context.applicationContext
        val priorHistory = ensureMessagesLoaded(appCtx)
        val userImgs = if (!imageDataUrl.isNullOrBlank()) listOf(AiImageResult(url = imageDataUrl, caption = "Uploaded image", source = "Device")) else emptyList()
        val userMsg = AiChatMessage(role = "user", content = clean, images = userImgs)
        _messages.value = (priorHistory + userMsg).takeLast(40)
        saveLocalHistory(appCtx, _messages.value)

        _isSending.value = true
        _thinkingStatus.value = if (!imageDataUrl.isNullOrBlank()) "Inspecting image..." else "Typing..."
        _streamingReply.value = ""
        _lastError.value = null

        repoScope.launch {
            val token = vm.supabaseRepo.getValidAuthToken()
                ?: vm.supabaseRepo.getAuthToken().orEmpty()
            val localSnap = buildLocalContextSnapshot(appCtx, vm).apply {
                put("responseStyle", "concise_structured_summary")
            }
            val urlRegex = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
            val matchedUrl = urlRegex.find(clean)?.value ?: if (Regex("\\b(there|that|this|link|url|page|episode|number)\\b", RegexOption.IGNORE_CASE).containsMatchIn(clean)) {
                priorHistory.takeLast(3).asReversed().firstNotNullOfOrNull { urlRegex.find(it.content)?.value }
            } else null
            if (matchedUrl != null) {
                _thinkingStatus.value = "Reading webpage..."
                fetchUrlMetadataOnDevice(matchedUrl)?.let { fetched ->
                    localSnap.put("fetchedUrlContext", fetched)
                }
            }
            val res = sendMessage(
                context = appCtx,
                token = token,
                message = clean,
                history = priorHistory,
                localContext = localSnap,
                aiSettings = settings,
                imageDataUrl = imageDataUrl,
                onStatus = { lbl -> _thinkingStatus.value = lbl },
                onDelta = { chunk ->
                    _thinkingStatus.value = "Typing..."
                    _streamingReply.value += chunk
                }
            )
            res.onSuccess { r ->
                val vsPair = if (r.vsComparison == null) detectVsPair(clean) else null
                var fallbackVs = if (r.vsComparison != null) {
                    r.vsComparison
                } else if (vsPair != null) {
                    _thinkingStatus.value = "Comparing ${vsPair.first} vs ${vsPair.second}..."
                    buildVsComparison(appCtx, token, vsPair.first, vsPair.second)
                } else null

                if (fallbackVs != null && (fallbackVs.imageA.isNullOrBlank() || fallbackVs.imageB.isNullOrBlank())) {
                    val imgA = fallbackVs.imageA ?: runCatching {
                        ZenkaiWebExtractors.searchPinterestImages(appCtx, "${fallbackVs.nameA} anime", 0, emptySet()).firstOrNull()?.url
                    }.getOrNull()
                    val imgB = fallbackVs.imageB ?: runCatching {
                        ZenkaiWebExtractors.searchPinterestImages(appCtx, "${fallbackVs.nameB} anime", 0, emptySet()).firstOrNull()?.url
                    }.getOrNull()
                    fallbackVs = fallbackVs.copy(imageA = imgA, imageB = imgB)
                }

                val finalImages = if (r.images.isNotEmpty()) {
                    r.images.distinctBy { it.url }.take(6)
                } else if (fallbackVs != null) {
                    val pA = runCatching { ZenkaiWebExtractors.searchPinterestImages(appCtx, "${fallbackVs.nameA} peak art", 0, emptySet()) }.getOrDefault(emptyList()).take(2)
                    val pB = runCatching { ZenkaiWebExtractors.searchPinterestImages(appCtx, "${fallbackVs.nameB} peak art", 0, emptySet()) }.getOrDefault(emptyList()).take(2)
                    (pA + pB).distinctBy { it.url }.take(6)
                } else {
                    val extracted = runCatching {
                        extractImagesOnDevice(appCtx, clean, r.reply, r.animeCards, priorHistory)
                    }.getOrDefault(emptyList())
                    extracted.distinctBy { it.url }.take(6)
                }

                val baseVideos = if (r.videos.isNotEmpty()) {
                    // Server searches are often blocked by Instagram; the phone's own IP usually does better
                    val wantsReels = Regex("\\b(edits?|amv|reels?|insta|instagram)\\b|\\bvs\\b", RegexOption.IGNORE_CASE).containsMatchIn(clean)
                    val reels = if (wantsReels && r.videos.none { it.videoId.startsWith("ig_") }) {
                        runCatching {
                            extractVideosOnDevice(appCtx, clean, r.reply, r.animeCards, priorHistory)
                                .filter { it.videoId.startsWith("ig_") }
                        }.getOrDefault(emptyList())
                    } else emptyList()
                    reels + r.videos
                } else {
                    runCatching {
                        extractVideosOnDevice(appCtx, clean, r.reply, r.animeCards, priorHistory)
                    }.getOrDefault(emptyList())
                }

                val resolvedVideos = if (baseVideos.isNotEmpty()) {
                    _thinkingStatus.value = "Preparing videos..."
                    baseVideos.map { v ->
                        if (v.videoId.startsWith("ig_") && v.streamUrl.isNullOrBlank()) {
                            val preview = runCatching { ZenkaiWebExtractors.extractSocialLinkPreview(appCtx, "https://www.instagram.com/reel/${v.videoId.removePrefix("ig_")}/") }.getOrNull()
                            v.copy(
                                streamUrl = preview?.directVideoUrl ?: v.streamUrl,
                                thumbnailUrl = preview?.imageUrl ?: v.thumbnailUrl
                            )
                        } else if (v.streamUrl.isNullOrBlank()) {
                            val ext = runCatching { com.nyyrox.aniverse.data.extractor.YouTubeTrailerExtractor.extract(v.videoId) }.getOrNull()
                            val bestUrl = ext?.hlsUrl ?: ext?.progressiveFallback?.streamUrl ?: ext?.streamUrl ?: ext?.mpdUrl
                            v.copy(
                                streamUrl = bestUrl,
                                isHls = ext?.hlsUrl != null,
                                userAgent = ext?.userAgent
                            )
                        } else v
                    }
                } else emptyList()

                val verifiedCast = runCatching {
                    verifyOrFixCast(clean, r.reply, r.cast, r.animeCards, priorHistory)
                }.getOrDefault(r.cast)
                _isSending.value = false
                _thinkingStatus.value = "Typing..."
                _streamingReply.value = ""
                val cleanedReply = if (finalImages.isNotEmpty() || resolvedVideos.isNotEmpty()) {
                    r.reply
                        .replace(Regex("(?im)^.*?(?:can't (?:browse Pinterest|pull up images|generate or pull direct video)|image search (?:didn't|isn't)[^.\\n]*|pulling anything up)[^\\n]*\\n*"), "")
                        .trim()
                        .ifBlank { "Here you go:" }
                } else r.reply.trim()
                val aiMsg = AiChatMessage(
                    role = "assistant",
                    content = cleanedReply,
                    animeCards = r.animeCards,
                    images = finalImages,
                    videos = resolvedVideos,
                    cast = verifiedCast,
                    vsComparison = fallbackVs,
                    provider = r.provider
                )
                _messages.value = (_messages.value + aiMsg).takeLast(40)
                saveLocalHistory(appCtx, _messages.value)
            }.onFailure { err ->
                _isSending.value = false
                _thinkingStatus.value = "Typing..."
                _streamingReply.value = ""
                _lastError.value = err.message ?: "Companion unavailable"
            }
        }
    }

    private val SB_URL get() = SupabaseManager.SUPABASE_URL.trimEnd('/')
    private val SB_ANON get() = SupabaseManager.ANON_KEY

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val sha = CommentsRepository.getApkSha256Hex()
            val req = chain.request().newBuilder()
                .header("User-Agent", "ZenkaiAndroid/1.0")
                .apply { if (sha.isNotBlank()) header("X-Zenkai-Apk-Sha", sha) }
                .build()
            chain.proceed(req)
        }
        .build()

    fun getCachedSettings(context: Context): UserAiSettings {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SETTINGS, null) ?: return UserAiSettings()
        return runCatching { UserAiSettings.fromJson(JSONObject(raw)) }.getOrDefault(UserAiSettings())
    }

    fun saveCachedSettings(context: Context, settings: UserAiSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SETTINGS, settings.toJson().toString())
            .apply()
    }

    suspend fun fetchAiSettings(context: Context, token: String, userId: String): Result<UserAiSettings> =
        withContext(Dispatchers.IO) {
            if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank() || userId.isBlank()) {
                return@withContext Result.success(getCachedSettings(context))
            }
            try {
                val req = Request.Builder()
                    .url("$SB_URL/rest/v1/user_ai_settings?user_id=eq.$userId&select=*")
                    .header("apikey", SB_ANON)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.success(getCachedSettings(context))
                    }
                    val arr = JSONArray(resp.body?.string() ?: "[]")
                    val row = arr.optJSONObject(0)
                    val settings = if (row != null) UserAiSettings.fromJson(row) else getCachedSettings(context)
                    saveCachedSettings(context, settings)
                    Result.success(settings)
                }
            } catch (t: Throwable) {
                Result.success(getCachedSettings(context))
            }
        }

    suspend fun saveAiSettings(
        context: Context,
        token: String,
        userId: String,
        settings: UserAiSettings
    ): Result<UserAiSettings> = withContext(Dispatchers.IO) {
        saveCachedSettings(context, settings)
        if (SB_URL.isBlank() || SB_ANON.isBlank() || token.isBlank() || userId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to sync AI settings to cloud"))
        }
        try {
            val payload = JSONObject()
                .put("user_id", userId)
                .put("ai_name", settings.aiName.trim().ifBlank { "Haru" }.take(40))
                .put("gender", settings.gender)
                .put("personality_preset", settings.personalityPreset)
                .put("purpose", settings.purpose.trim().ifBlank { "Anime & chill companion" }.take(120))
                .put("reply_style", settings.replyStyle)
                .put("charm", settings.charm.coerceIn(0, 100))
                .put("attraction", settings.attraction.coerceIn(0, 100))
                .put("affection", settings.affection.coerceIn(0, 100))
                .put("humor", settings.humor.coerceIn(0, 100))
                .put("sarcasm", settings.sarcasm.coerceIn(0, 100))
                .put("independence", settings.independence.coerceIn(0, 100))
                .put("emotional_intelligence", settings.emotionalIntelligence.coerceIn(0, 100))
                .put("initiative", settings.initiative.coerceIn(0, 100))
                .put("roleplay_intensity", settings.roleplayIntensity.coerceIn(0, 100))
                .put("roleplay_actions", settings.roleplayIntensity >= 25)
                .put("custom_prompt", settings.customPrompt.trim().take(500))
                .put("memories", JSONArray(settings.memories))
                .put("avatar_url", settings.avatarUrl ?: JSONObject.NULL)
                .put("banner_url", settings.bannerUrl ?: JSONObject.NULL)
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())
            val req = Request.Builder()
                .url("$SB_URL/rest/v1/user_ai_settings?on_conflict=user_id")
                .header("apikey", SB_ANON)
                .header("Authorization", "Bearer $token")
                .header("Prefer", "resolution=merge-duplicates,return=representation")
                .post(payload)
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val raw = resp.body?.string() ?: "{}"
                    val msg = runCatching { JSONObject(raw).optString("message") }.getOrNull()?.ifBlank { null }
                    return@withContext Result.failure(IllegalStateException(msg ?: "Failed to save AI settings (${resp.code})"))
                }
                val arr = JSONArray(resp.body?.string() ?: "[]")
                val saved = arr.optJSONObject(0)?.let { UserAiSettings.fromJson(it) } ?: settings
                saveCachedSettings(context, saved)
                Result.success(saved)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun loadLocalHistory(context: Context): List<AiChatMessage> {
        return runCatching {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_MESSAGES, null) ?: return emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cardsArr = o.optJSONArray("animeCards")
                    val cards = buildList {
                        if (cardsArr != null) {
                            for (j in 0 until cardsArr.length()) {
                                val c = cardsArr.optJSONObject(j) ?: continue
                                val genresArr = c.optJSONArray("genres")
                                val genres = buildList {
                                    if (genresArr != null) {
                                        for (g in 0 until genresArr.length()) {
                                            genresArr.optString(g).takeIf { it.isNotBlank() }?.let(::add)
                                        }
                                    }
                                }
                                add(
                                    AiAnimeCard(
                                        id = c.optInt("id"),
                                        malId = if (c.has("malId") && !c.isNull("malId")) c.optInt("malId") else null,
                                        title = c.optString("title"),
                                        cover = c.optString("cover").takeIf { it.isNotBlank() && it != "null" },
                                        episodes = if (c.has("episodes") && !c.isNull("episodes")) c.optInt("episodes") else null,
                                        latestEpisode = if (c.has("latestEpisode") && !c.isNull("latestEpisode")) c.optInt("latestEpisode") else null,
                                        score = if (c.has("score") && !c.isNull("score")) c.optDouble("score") else null,
                                        format = c.optString("format").takeIf { it.isNotBlank() && it != "null" },
                                        status = c.optString("status").takeIf { it.isNotBlank() && it != "null" },
                                        year = if (c.has("year") && !c.isNull("year")) c.optInt("year") else null,
                                        genres = genres,
                                        source = c.optString("source", "anilist")
                                    )
                                )
                            }
                        }
                    }
                    add(
                        AiChatMessage(
                            id = o.optString("id", java.util.UUID.randomUUID().toString()),
                            role = o.optString("role", "user"),
                            content = o.optString("content", ""),
                            animeCards = cards,
                            images = parseImages(o.optJSONArray("images")),
                            videos = parseVideos(o.optJSONArray("videos")),
                            cast = parseCast(o.optJSONArray("cast")),
                            vsComparison = parseVsComparison(o.optJSONObject("vsComparison")),
                            provider = o.optString("provider").takeIf { it.isNotBlank() && it != "null" },
                            ts = o.optLong("ts", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveLocalHistory(context: Context, messages: List<AiChatMessage>) {
        runCatching {
            val trimmed = messages.takeLast(40)
            val arr = JSONArray()
            trimmed.forEach { m ->
                val cardsArr = JSONArray()
                m.animeCards.forEach { c ->
                    cardsArr.put(
                        JSONObject()
                            .put("id", c.id)
                            .put("malId", c.malId)
                            .put("title", c.title)
                            .put("cover", c.cover)
                            .put("episodes", c.episodes)
                            .put("latestEpisode", c.latestEpisode)
                            .put("score", c.score)
                            .put("format", c.format)
                            .put("status", c.status)
                            .put("year", c.year)
                            .put("genres", JSONArray(c.genres))
                            .put("source", c.source)
                    )
                }
                val imgsArr = JSONArray()
                m.images.forEach { img ->
                    imgsArr.put(
                        JSONObject()
                            .put("url", img.url)
                            .put("caption", img.caption)
                            .put("source", img.source)
                    )
                }
                val vidsArr = JSONArray()
                m.videos.forEach { v ->
                    vidsArr.put(
                        JSONObject()
                            .put("videoId", v.videoId)
                            .put("title", v.title)
                            .put("thumbnailUrl", v.thumbnailUrl)
                            .put("duration", v.duration)
                            .put("source", v.source)
                    )
                }
                val vsObj = m.vsComparison?.let { vs ->
                    JSONObject()
                        .put("nameA", vs.nameA)
                        .put("imageA", vs.imageA)
                        .put("nameB", vs.nameB)
                        .put("imageB", vs.imageB)
                        .put("winProbA", vs.winProbA)
                        .put("winnerName", vs.winnerName)
                        .put("statsA", JSONObject(vs.statsA))
                        .put("statsB", JSONObject(vs.statsB))
                        .put("summary", vs.summary)
                }
                arr.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("role", m.role)
                        .put("content", m.content)
                        .put("animeCards", cardsArr)
                        .put("images", imgsArr)
                        .put("videos", vidsArr)
                        .put("vsComparison", vsObj)
                        .put("cast", JSONArray().also { ca -> m.cast.forEach { c -> ca.put(JSONObject().put("name", c.name).put("role", c.role).put("photo", c.photo)) } })
                        .put("provider", m.provider)
                        .put("ts", m.ts)
                )
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_MESSAGES, arr.toString())
                .apply()
        }
    }

    fun clearLocalHistory(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_MESSAGES)
            .apply()
    }

    fun buildLocalContextSnapshot(context: Context, vm: MainViewModel): JSONObject {
        val prof = vm.userProfile
        val watchlistArr = JSONArray()
        vm.watchlist.take(25).forEach { w ->
            watchlistArr.put(
                JSONObject()
                    .put("id", w.animeId)
                    .put("title", w.title)
                    .put("status", w.status)
                    .put("progress", w.progressEpisode)
            )
        }
        val historyArr = JSONArray()
        vm.history.take(15).forEach { h ->
            historyArr.put(
                JSONObject()
                    .put("id", h.animeId)
                    .put("title", h.title)
                    .put("episode", h.lastEpisode)
            )
        }
        val cosmetics = CosmeticRepository.getCachedBundle(context)
        val watchingTitles = JSONArray()
        val completedTitles = JSONArray()
        vm.watchlist.forEach { w ->
            val st = w.status.lowercase()
            if ((st == "watching" || st == "current") && watchingTitles.length() < 8) watchingTitles.put(w.title)
            else if ((st == "completed" || st == "finished") && completedTitles.length() < 8) completedTitles.put(w.title)
        }
        return JSONObject()
            .put("displayName", prof.displayName)
            .put("username", prof.username)
            .put("level", prof.level)
            .put("exp", prof.exp)
            .put("streakCount", prof.streakCount)
            .put("longestStreak", prof.longestStreak)
            .put("zenkaiCoinsCached", WalletRepository.getCachedBalance(context))
            .put("aniListUsername", vm.aniListAccount?.username)
            .put("malUsername", vm.malAccount?.username)
            .put("equippedThreadFrame", cosmetics?.customization?.defaultThreadFrameId)
            .put("ownedCosmeticsCount", cosmetics?.ownedIds?.size ?: 0)
            .put("watchingTitles", watchingTitles)
            .put("completedTitles", completedTitles)
            .put("localWatchlist", watchlistArr)
            .put("localRecentHistory", historyArr)
    }

    private fun parseAnimeCards(cardsArr: JSONArray?): List<AiAnimeCard> = buildList {
        if (cardsArr != null) {
            for (i in 0 until cardsArr.length()) {
                val c = cardsArr.optJSONObject(i) ?: continue
                val genresArr = c.optJSONArray("genres")
                val genres = buildList {
                    if (genresArr != null) {
                        for (g in 0 until genresArr.length()) {
                            genresArr.optString(g).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                add(
                    AiAnimeCard(
                        id = c.optInt("id"),
                        malId = if (c.has("malId") && !c.isNull("malId")) c.optInt("malId") else null,
                        title = c.optString("title"),
                        cover = c.optString("cover").takeIf { it.isNotBlank() && it != "null" },
                        episodes = if (c.has("episodes") && !c.isNull("episodes")) c.optInt("episodes") else null,
                        latestEpisode = if (c.has("latestEpisode") && !c.isNull("latestEpisode")) c.optInt("latestEpisode") else null,
                        score = if (c.has("score") && !c.isNull("score")) c.optDouble("score") else null,
                        format = c.optString("format").takeIf { it.isNotBlank() && it != "null" },
                        status = c.optString("status").takeIf { it.isNotBlank() && it != "null" },
                        year = if (c.has("year") && !c.isNull("year")) c.optInt("year") else null,
                        genres = genres,
                        source = c.optString("source", "anilist")
                    )
                )
            }
        }
    }

    private fun parseCast(arr: JSONArray?): List<AiCastMember> = buildList {
        if (arr == null) return@buildList
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val photo = o.optString("photo").takeIf { it.startsWith("http") } ?: continue
            add(AiCastMember(o.optString("name"), o.optString("role").takeIf { it.isNotBlank() && it != "null" }, photo))
        }
    }

    private fun parseVideos(arr: JSONArray?): List<AiVideoResult> = buildList {
        if (arr == null) return@buildList
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val vid = o.optString("videoId").takeIf { it.isNotBlank() && it != "null" } ?: continue
            val title = o.optString("title", "Video")
            val thumb = o.optString("thumbnailUrl").takeIf { it.startsWith("http") }
                ?: if (!vid.startsWith("ig_")) "https://i.ytimg.com/vi/$vid/hqdefault.jpg" else ""
            add(
                AiVideoResult(
                    videoId = vid,
                    title = title,
                    thumbnailUrl = thumb,
                    duration = o.optString("duration").takeIf { it.isNotBlank() && it != "null" },
                    source = o.optString("source", "YouTube").ifBlank { "YouTube" }
                )
            )
        }
    }

    private fun parseVsComparison(o: JSONObject?): AiVsComparisonData? {
        if (o == null) return null
        val nameA = o.optString("nameA").takeIf { it.isNotBlank() } ?: return null
        val nameB = o.optString("nameB").takeIf { it.isNotBlank() } ?: return null
        fun readStats(obj: JSONObject?): Map<String, Int> {
            if (obj == null) return emptyMap()
            val m = linkedMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                m[k] = obj.optInt(k, 75)
            }
            return m
        }
        return AiVsComparisonData(
            nameA = nameA,
            imageA = o.optString("imageA").takeIf { it.startsWith("http") },
            nameB = nameB,
            imageB = o.optString("imageB").takeIf { it.startsWith("http") },
            winProbA = o.optInt("winProbA", 50).coerceIn(1, 99),
            winnerName = o.optString("winnerName", nameA),
            statsA = readStats(o.optJSONObject("statsA")),
            statsB = readStats(o.optJSONObject("statsB")),
            summary = o.optString("summary", "")
        )
    }

    private fun parseImages(imgsArr: JSONArray?): List<AiImageResult> = buildList {
        if (imgsArr != null) {
            for (i in 0 until imgsArr.length()) {
                val o = imgsArr.optJSONObject(i) ?: continue
                val url = o.optString("url").takeIf { it.startsWith("http") } ?: continue
                add(
                    AiImageResult(
                        url = url,
                        caption = o.optString("caption").takeIf { it.isNotBlank() && it != "null" },
                        source = o.optString("source").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun sendMessage(
        context: Context,
        token: String,
        message: String,
        history: List<AiChatMessage>,
        localContext: JSONObject,
        aiSettings: UserAiSettings? = null,
        imageDataUrl: String? = null,
        onStatus: ((String) -> Unit)? = null,
        onDelta: ((String) -> Unit)? = null
    ): Result<AiChatResponse> = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sign in to chat with Zenka AI."))
        }
        try {
            val histArr = JSONArray()
            history.takeLast(8).forEach { m ->
                histArr.put(
                    JSONObject()
                        .put("role", if (m.role == "assistant") "assistant" else "user")
                        .put("content", m.content.take(800))
                )
            }
            val useStream = onStatus != null || onDelta != null
            val bodyJson = JSONObject()
                .put("message", message.trim())
                .put("history", histArr)
                .put("localContext", localContext)
                .put("stream", useStream)
                .apply {
                    if (aiSettings != null) put("aiSettings", aiSettings.toJson())
                    if (!imageDataUrl.isNullOrBlank()) {
                        put("image", imageDataUrl)
                        put("images", JSONArray().put(imageDataUrl))
                    }
                }
                .toString()
                .toRequestBody("application/json".toMediaTypeOrNull())

            val req = Request.Builder()
                .url("$BASE_URL/api/ai/chat")
                .header("Authorization", "Bearer $token")
                .post(bodyJson)
                .build()

            val streamClient = http.newBuilder()
                .callTimeout(90, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(90, java.util.concurrent.TimeUnit.SECONDS)
                .build()

            streamClient.newCall(req).execute().use { resp ->
                val ct = (resp.header("Content-Type") ?: "").lowercase()
                if (useStream && ct.contains("text/event-stream") && resp.body != null) {
                    val source = resp.body!!.source()
                    var doneRoot: JSONObject? = null
                    while (!source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("data:")) continue
                        val rawJson = trimmed.removePrefix("data:").trim()
                        if (rawJson.isEmpty()) continue
                        val ev = runCatching { JSONObject(rawJson) }.getOrNull() ?: continue
                        when (ev.optString("type")) {
                            "status" -> ev.optString("label").takeIf { it.isNotBlank() }?.let { lbl ->
                                withContext(Dispatchers.Main) { onStatus?.invoke(lbl) }
                            }
                            "delta" -> ev.optString("chunk").takeIf { it.isNotEmpty() }?.let { chunk ->
                                withContext(Dispatchers.Main) { onDelta?.invoke(chunk) }
                            }
                            "done" -> doneRoot = ev.optJSONObject("result")
                            "error" -> {
                                val err = ev.optString("error").ifBlank { "AI request failed" }
                                return@withContext Result.failure(IllegalStateException(err))
                            }
                        }
                    }
                    val root = doneRoot ?: return@withContext Result.failure(IllegalStateException("No response from Zenka AI"))
                    return@withContext Result.success(
                        AiChatResponse(
                            reply = root.optString("reply", ""),
                            provider = root.optString("provider", "groq"),
                            model = root.optString("model", ""),
                            remainingToday = root.optInt("remainingToday", -1),
                            dailyLimit = root.optInt("dailyLimit", -1),
                            animeCards = parseAnimeCards(root.optJSONArray("animeCards")),
                            images = parseImages(root.optJSONArray("images")),
                            videos = parseVideos(root.optJSONArray("videos")),
                            vsComparison = parseVsComparison(root.optJSONObject("vsComparison")),
                            cast = parseCast(root.optJSONArray("cast"))
                        )
                    )
                }

                val raw = resp.body?.string() ?: "{}"
                val root = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
                if (!resp.isSuccessful) {
                    val err = root.optString("error").ifBlank { "AI request failed (${resp.code})" }
                    return@withContext Result.failure(IllegalStateException(err))
                }
                Result.success(
                    AiChatResponse(
                        reply = root.optString("reply", ""),
                        provider = root.optString("provider", "groq"),
                        model = root.optString("model", ""),
                        remainingToday = root.optInt("remainingToday", -1),
                        dailyLimit = root.optInt("dailyLimit", -1),
                        animeCards = parseAnimeCards(root.optJSONArray("animeCards")),
                        images = parseImages(root.optJSONArray("images")),
                        videos = parseVideos(root.optJSONArray("videos")),
                        vsComparison = parseVsComparison(root.optJSONObject("vsComparison")),
                        cast = parseCast(root.optJSONArray("cast"))
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
