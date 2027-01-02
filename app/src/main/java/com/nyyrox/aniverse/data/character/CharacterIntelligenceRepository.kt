package com.nyyrox.aniverse.data.character

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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

object CharacterIntelligenceRepository {
    private const val ANILIST_URL = "https://graphql.anilist.co"
    private const val JIKAN_URL = "https://api.jikan.moe/v4"
    private const val AI_CHAT_URL = "https://zenkai-chat-worker.alammahfooz9276.workers.dev/api/ai/chat"
    private const val PREFS_NAME = "zenkai_character_intel_v1"
    private const val KEY_FAVORITES = "fav_chars_v1"
    private const val KEY_SPOILER_SHIELD = "spoiler_shield_v1"
    private const val KEY_COMPARE_A = "compare_a"
    private const val KEY_COMPARE_B = "compare_b"
    private const val KEY_QUIZ_BEST = "quiz_best_v1"

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(65, TimeUnit.SECONDS)
        .build()

    fun getQuickSummary(id: Int): CharacterSummary? {
        dossierCache[id]?.let {
            return CharacterSummary(it.id, it.malId, it.name, it.nativeName, it.imageUrl, it.favourites, it.gender, it.appearances.firstOrNull()?.title)
        }
        if (_compareSlotA.value?.id == id) return _compareSlotA.value
        if (_compareSlotB.value?.id == id) return _compareSlotB.value
        return _favorites.value.firstOrNull { it.id == id }
    }

    private val dossierCache = ConcurrentHashMap<Int, CharacterDossier>()

    private val _favorites = MutableStateFlow<List<CharacterSummary>>(emptyList())
    val favorites = _favorites.asStateFlow()

    private val _spoilerShield = MutableStateFlow(true)
    val spoilerShield = _spoilerShield.asStateFlow()

    private val _compareSlotA = MutableStateFlow<CharacterSummary?>(null)
    val compareSlotA = _compareSlotA.asStateFlow()

    private val _compareSlotB = MutableStateFlow<CharacterSummary?>(null)
    val compareSlotB = _compareSlotB.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    private const val ENRICH_PREFS = "zenkai_char_enrich_v1"

    fun init(ctx: Context) {
        appContext = ctx.applicationContext
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _spoilerShield.value = prefs.getBoolean(KEY_SPOILER_SHIELD, true)
        _favorites.value = parseSummaryList(prefs.getString(KEY_FAVORITES, null))
        _compareSlotA.value = parseSummaryObj(prefs.getString(KEY_COMPARE_A, null))
        _compareSlotB.value = parseSummaryObj(prefs.getString(KEY_COMPARE_B, null))
    }

    fun setSpoilerShield(ctx: Context, enabled: Boolean) {
        _spoilerShield.value = enabled
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SPOILER_SHIELD, enabled).apply()
    }

    fun isFavorite(id: Int): Boolean = _favorites.value.any { it.id == id }

    fun toggleFavorite(ctx: Context, item: CharacterSummary) {
        val current = _favorites.value.toMutableList()
        val idx = current.indexOfFirst { it.id == item.id }
        if (idx >= 0) current.removeAt(idx) else current.add(0, item)
        _favorites.value = current
        val arr = JSONArray().apply { current.forEach { put(summaryToJson(it)) } }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_FAVORITES, arr.toString()).apply()
    }

    fun setCompareSlot(ctx: Context, slot: Int, item: CharacterSummary?) {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (slot == 0) {
            _compareSlotA.value = item
            prefs.edit().putString(KEY_COMPARE_A, item?.let { summaryToJson(it).toString() }).apply()
        } else {
            _compareSlotB.value = item
            prefs.edit().putString(KEY_COMPARE_B, item?.let { summaryToJson(it).toString() }).apply()
        }
    }

    fun getQuizBest(ctx: Context, charId: Int): Int =
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt("${KEY_QUIZ_BEST}_$charId", 0)

    fun saveQuizBest(ctx: Context, charId: Int, score: Int) {
        val prev = getQuizBest(ctx, charId)
        if (score > prev) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putInt("${KEY_QUIZ_BEST}_$charId", score).apply()
        }
    }

    data class AnimeShowOption(
        val id: Int,
        val title: String,
        val coverUrl: String?,
        val year: Int?
    )

    suspend fun searchAnimeShows(query: String): List<AnimeShowOption> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()
        val gql = """
            query (${'$'}search: String) {
              Page(page: 1, perPage: 12) {
                media(search: ${'$'}search, type: ANIME, sort: POPULARITY_DESC, isAdult: false) {
                  id
                  seasonYear
                  coverImage { medium large }
                  title { english romaji }
                }
              }
            }
        """.trimIndent()
        val raw = postAniList(gql, JSONObject().put("search", q)) ?: return@withContext emptyList()
        val arr = raw.optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val t = m.optJSONObject("title")?.let {
                    it.optString("english").takeIf { s -> s.isNotBlank() && s != "null" }
                        ?: it.optString("romaji").takeIf { s -> s.isNotBlank() && s != "null" }
                } ?: continue
                add(
                    AnimeShowOption(
                        id = m.optInt("id"),
                        title = t,
                        coverUrl = m.optJSONObject("coverImage")?.let {
                            it.optString("large").takeIf { u -> u.startsWith("http") }
                                ?: it.optString("medium").takeIf { u -> u.startsWith("http") }
                        },
                        year = m.optInt("seasonYear", 0).takeIf { it > 0 }
                    )
                )
            }
        }
    }

    suspend fun loadAnimeCharacters(mediaId: Int): List<CharacterSummary> = withContext(Dispatchers.IO) {
        if (mediaId <= 0) return@withContext emptyList()
        val gql = """
            query (${'$'}id: Int) {
              Media(id: ${'$'}id) {
                title { english romaji }
                characters(sort: [ROLE, FAVOURITES_DESC], page: 1, perPage: 30) {
                  edges {
                    characterRole
                    node {
                      id
                      name { full native }
                      image { large medium }
                      favourites
                      gender
                    }
                  }
                }
              }
            }
        """.trimIndent()
        val raw = postAniList(gql, JSONObject().put("id", mediaId)) ?: return@withContext emptyList()
        val media = raw.optJSONObject("data")?.optJSONObject("Media") ?: return@withContext emptyList()
        val showTitle = media.optJSONObject("title")?.let {
            it.optString("english").takeIf { s -> s.isNotBlank() && s != "null" }
                ?: it.optString("romaji").takeIf { s -> s.isNotBlank() && s != "null" }
        }
        val edges = media.optJSONObject("characters")?.optJSONArray("edges") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until edges.length()) {
                val e = edges.optJSONObject(i) ?: continue
                val n = e.optJSONObject("node") ?: continue
                val cid = n.optInt("id")
                if (cid <= 0) continue
                add(
                    CharacterSummary(
                        id = cid,
                        name = n.optJSONObject("name")?.optString("full").orEmpty(),
                        nativeName = n.optJSONObject("name")?.optString("native")?.takeIf { it.isNotBlank() && it != "null" },
                        imageUrl = n.optJSONObject("image")?.let {
                            it.optString("large").takeIf { u -> u.startsWith("http") }
                                ?: it.optString("medium").takeIf { u -> u.startsWith("http") }
                        },
                        favourites = n.optInt("favourites", 0),
                        gender = n.optString("gender").takeIf { it.isNotBlank() && it != "null" },
                        primaryAnime = showTitle,
                        primaryAnimeId = mediaId,
                        primaryMediaType = "ANIME",
                        role = e.optString("characterRole")?.takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun searchCharacters(
        query: String = "",
        page: Int = 1,
        perPage: Int = 24,
        sort: String = "FAVOURITES_DESC",
        genderFilter: String? = null
    ): List<CharacterSummary> = withContext(Dispatchers.IO) {
        val cleanQ = query.trim()
        val gql = if (cleanQ.isNotEmpty()) {
            """
            query (${'$'}search: String, ${'$'}page: Int, ${'$'}perPage: Int, ${'$'}sort: [CharacterSort]) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                characters(search: ${'$'}search, sort: ${'$'}sort) {
                  id
                  name { full native }
                  image { large medium }
                  favourites
                  gender
                  media(sort: POPULARITY_DESC, page: 1, perPage: 1) {
                    edges { characterRole node { id type title { english romaji } } }
                  }
                }
              }
            }
            """.trimIndent()
        } else {
            """
            query (${'$'}page: Int, ${'$'}perPage: Int, ${'$'}sort: [CharacterSort]) {
              Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                characters(sort: ${'$'}sort) {
                  id
                  name { full native }
                  image { large medium }
                  favourites
                  gender
                  media(sort: POPULARITY_DESC, page: 1, perPage: 1) {
                    edges { characterRole node { id type title { english romaji } } }
                  }
                }
              }
            }
            """.trimIndent()
        }
        val vars = JSONObject().put("page", page).put("perPage", perPage).put("sort", JSONArray().put(sort))
        if (cleanQ.isNotEmpty()) vars.put("search", cleanQ)

        val raw = postAniList(gql, vars)
        val arr = raw?.optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("characters")
        val aniResults = if (arr != null && arr.length() > 0) {
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val g = o.optString("gender").takeIf { it.isNotBlank() && it != "null" }
                    if (!genderFilter.isNullOrBlank() && !genderFilter.equals("All", true)) {
                        if (!g.equals(genderFilter, true)) continue
                    }
                    val mEdge = o.optJSONObject("media")?.optJSONArray("edges")?.optJSONObject(0)
                    val mNode = mEdge?.optJSONObject("node")
                    val mTitle = mNode?.optJSONObject("title")?.let {
                        it.optString("english").takeIf { s -> s.isNotBlank() && s != "null" }
                            ?: it.optString("romaji").takeIf { s -> s.isNotBlank() && s != "null" }
                    }
                    add(
                        CharacterSummary(
                            id = o.optInt("id"),
                            name = o.optJSONObject("name")?.optString("full").orEmpty(),
                            nativeName = o.optJSONObject("name")?.optString("native")?.takeIf { it.isNotBlank() && it != "null" },
                            imageUrl = o.optJSONObject("image")?.let {
                                it.optString("large").takeIf { u -> u.startsWith("http") }
                                    ?: it.optString("medium").takeIf { u -> u.startsWith("http") }
                            },
                            favourites = o.optInt("favourites", 0),
                            gender = g,
                            primaryAnime = mTitle,
                            primaryAnimeId = mNode?.optInt("id")?.takeIf { it > 0 },
                            primaryMediaType = mNode?.optString("type")?.takeIf { it.isNotBlank() && it != "null" },
                            role = mEdge?.optString("characterRole")?.takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }
        } else emptyList()

        if (aniResults.isNotEmpty() || cleanQ.isBlank()) return@withContext aniResults

        // Web/Jikan fallback when AniList returns no data or is rate-limited
        runCatching {
            val enc = URLEncoder.encode(cleanQ, "UTF-8")
            val req = Request.Builder().url("$JIKAN_URL/characters?q=$enc&limit=${perPage.coerceAtMost(20)}").get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val jArr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("data") ?: return@use emptyList()
                buildList {
                    for (i in 0 until jArr.length()) {
                        val c = jArr.optJSONObject(i) ?: continue
                        val malId = c.optInt("mal_id")
                        if (malId <= 0) continue
                        add(
                            CharacterSummary(
                                id = -malId,
                                malId = malId,
                                name = c.optString("name").orEmpty(),
                                nativeName = c.optString("name_kanji").takeIf { it.isNotBlank() && it != "null" },
                                imageUrl = c.optJSONObject("images")?.optJSONObject("jpg")?.optString("image_url")?.takeIf { it.startsWith("http") },
                                favourites = c.optInt("favorites", 0)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun loadCharacterDossierWithWebFallback(
        ctx: Context,
        characterId: Int,
        hint: CharacterSummary? = null
    ): CharacterDossier? = withContext(Dispatchers.IO) {
        if (characterId > 0) {
            loadCharacterDossier(characterId)?.let { return@withContext it }
        }
        val queryName = hint?.name?.takeIf { it.isNotBlank() } ?: return@withContext null
        val jikanChar = runCatching {
            val url = if (characterId < 0) "$JIKAN_URL/characters/${-characterId}/full"
            else "$JIKAN_URL/characters?q=${URLEncoder.encode(queryName, "UTF-8")}&limit=1"
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null
                else {
                    val data = JSONObject(resp.body?.string() ?: "{}").opt("data")
                    when (data) {
                        is JSONObject -> data
                        is JSONArray -> data.optJSONObject(0)
                        else -> null
                    }
                }
            }
        }.getOrNull()

        val googleCtx = runCatching {
            com.nyyrox.aniverse.data.ai.ZenkaiWebExtractors.searchGoogle(
                ctx,
                listOfNotNull(queryName, hint.primaryAnime, "anime character wiki").joinToString(" ")
            )
        }.getOrNull()
        val googleSnippet = googleCtx?.optString("aiOverview")?.takeIf { it.isNotBlank() }
            ?: googleCtx?.optJSONArray("snippets")?.optString(0)?.takeIf { it.isNotBlank() }

        val jikanAbout = jikanChar?.optString("about")?.takeIf { it.isNotBlank() && it != "null" }
        val bioText = listOfNotNull(jikanAbout, googleSnippet).joinToString("\n\n").ifBlank {
            "${queryName}${hint.primaryAnime?.let { " from $it" } ?: ""}."
        }
        val img = jikanChar?.optJSONObject("images")?.optJSONObject("jpg")?.optString("image_url")?.takeIf { it.startsWith("http") }
            ?: hint.imageUrl
        val appearances = listOfNotNull(
            hint.primaryAnime?.let {
                AppearanceRecord(
                    mediaId = hint.primaryAnimeId ?: 0,
                    title = it,
                    type = hint.primaryMediaType ?: "ANIME",
                    format = null,
                    role = hint.role,
                    coverUrl = null,
                    year = null,
                    score = null,
                    episodesOrChapters = null
                )
            }
        )
        val dossier = CharacterDossier(
            id = characterId,
            malId = jikanChar?.optInt("mal_id")?.takeIf { it > 0 } ?: hint.malId,
            name = jikanChar?.optString("name")?.takeIf { it.isNotBlank() } ?: queryName,
            nativeName = jikanChar?.optString("name_kanji")?.takeIf { it.isNotBlank() && it != "null" } ?: hint.nativeName,
            imageUrl = img,
            favourites = jikanChar?.optInt("favorites", hint.favourites) ?: hint.favourites,
            gender = hint.gender,
            bioSegments = listOf(BioSegment(bioText, isSpoiler = false)),
            appearances = appearances,
            sourceReferences = listOfNotNull(
                if (jikanChar != null) "MyAnimeList (Jikan)" else null,
                if (googleSnippet != null) "Google Web Search" else null
            ).ifEmpty { listOf("Web Fallback") },
            galleryUrls = listOfNotNull(img)
        )
        val hydrated = ctx.getSharedPreferences(ENRICH_PREFS, Context.MODE_PRIVATE)
            .getString("char_$characterId", null)
            ?.let(::extractJsonObject)
            ?.let { applyEnrichJson(dossier, it) } ?: dossier
        dossierCache[characterId] = hydrated
        hydrated
    }

    suspend fun loadCharacterDossier(characterId: Int, forceRefresh: Boolean = false): CharacterDossier? =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) dossierCache[characterId]?.let { return@withContext it }

            val gql = """
                query (${'$'}id: Int) {
                  Character(id: ${'$'}id) {
                    id
                    name { full native alternative alternativeSpoiler }
                    image { large medium }
                    description(asHtml: false)
                    gender
                    dateOfBirth { year month day }
                    age
                    bloodType
                    favourites
                    siteUrl
                    media(sort: POPULARITY_DESC, page: 1, perPage: 50) {
                      pageInfo { total hasNextPage }
                      edges {
                        characterRole
                        voiceActors(sort: FAVOURITES_DESC) {
                          id
                          name { full }
                          languageV2
                          image { large medium }
                          siteUrl
                        }
                        node {
                          id
                          idMal
                          type
                          format
                          seasonYear
                          meanScore
                          episodes
                          chapters
                          bannerImage
                          coverImage { large medium }
                          title { english romaji }
                        }
                      }
                    }
                  }
                }
            """.trimIndent()

            val root = postAniList(gql, JSONObject().put("id", characterId)) ?: return@withContext null
            val ch = root.optJSONObject("data")?.optJSONObject("Character") ?: return@withContext null

            val nameObj = ch.optJSONObject("name")
            val fullName = nameObj?.optString("full").orEmpty().ifBlank { return@withContext null }
            val nativeName = nameObj?.optString("native")?.takeIf { it.isNotBlank() && it != "null" }
            val alts = jsonStringList(nameObj?.optJSONArray("alternative"))
            val spoilerAlts = jsonStringList(nameObj?.optJSONArray("alternativeSpoiler"))
            val imageUrl = ch.optJSONObject("image")?.let {
                it.optString("large").takeIf { u -> u.startsWith("http") }
                    ?: it.optString("medium").takeIf { u -> u.startsWith("http") }
            }
            val dob = ch.optJSONObject("dateOfBirth")?.let { d ->
                val m = d.optInt("month", 0)
                val day = d.optInt("day", 0)
                val y = d.optInt("year", 0)
                when {
                    m > 0 && day > 0 && y > 0 -> "$y-$m-$day"
                    m > 0 && day > 0 -> "$m/$day"
                    else -> null
                }
            }

            val rawDesc = ch.optString("description").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            val bioSegments = parseAniListDescription(rawDesc)

            val mediaObj = ch.optJSONObject("media")
            val pageInfo = mediaObj?.optJSONObject("pageInfo")
            val totalAppearances = pageInfo?.optInt("total", 0) ?: 0
            val hasNextAppearances = pageInfo?.optBoolean("hasNextPage", false) ?: false
            val mediaEdges = mediaObj?.optJSONArray("edges") ?: JSONArray()
            val appearances = mutableListOf<AppearanceRecord>()
            val vaMap = LinkedHashMap<Int, VoiceActorEntry>()
            var bannerUrl: String? = null
            var primaryMediaId: Int? = null

            fun consumeEdges(edgesArr: JSONArray) {
                for (i in 0 until edgesArr.length()) {
                    val edge = edgesArr.optJSONObject(i) ?: continue
                    val node = edge.optJSONObject("node") ?: continue
                    val mId = node.optInt("id")
                    if (primaryMediaId == null && node.optString("type") == "ANIME") primaryMediaId = mId
                    if (bannerUrl == null) {
                        bannerUrl = node.optString("bannerImage").takeIf { it.startsWith("http") }
                            ?: node.optJSONObject("coverImage")?.optString("large")?.takeIf { it.startsWith("http") }
                    }
                    val title = node.optJSONObject("title")?.let {
                        it.optString("english").takeIf { s -> s.isNotBlank() && s != "null" }
                            ?: it.optString("romaji").takeIf { s -> s.isNotBlank() && s != "null" }
                    } ?: "Unknown Title"
                    val type = node.optString("type", "ANIME")
                    appearances += AppearanceRecord(
                        mediaId = mId,
                        title = title,
                        type = type,
                        format = node.optString("format").takeIf { it.isNotBlank() && it != "null" },
                        role = edge.optString("characterRole").takeIf { it.isNotBlank() && it != "null" },
                        coverUrl = node.optJSONObject("coverImage")?.let {
                            it.optString("large").takeIf { u -> u.startsWith("http") }
                                ?: it.optString("medium").takeIf { u -> u.startsWith("http") }
                        },
                        year = node.optInt("seasonYear", 0).takeIf { it > 0 },
                        score = node.optInt("meanScore", 0).takeIf { it > 0 },
                        episodesOrChapters = (if (type == "MANGA") node.optInt("chapters", 0) else node.optInt("episodes", 0)).takeIf { it > 0 }
                    )

                    val vas = edge.optJSONArray("voiceActors") ?: JSONArray()
                    for (vIdx in 0 until vas.length()) {
                        val va = vas.optJSONObject(vIdx) ?: continue
                        val staffId = va.optInt("id")
                        if (staffId > 0 && !vaMap.containsKey(staffId)) {
                            vaMap[staffId] = VoiceActorEntry(
                                staffId = staffId,
                                name = va.optJSONObject("name")?.optString("full").orEmpty(),
                                language = va.optString("languageV2").takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                                imageUrl = va.optJSONObject("image")?.let {
                                    it.optString("large").takeIf { u -> u.startsWith("http") }
                                        ?: it.optString("medium").takeIf { u -> u.startsWith("http") }
                                },
                                siteUrl = va.optString("siteUrl").takeIf { it.startsWith("http") }
                            )
                        }
                    }
                }
            }
            consumeEdges(mediaEdges)

            if (hasNextAppearances) {
                val page2Gql = """
                    query (${'$'}id: Int) {
                      Character(id: ${'$'}id) {
                        media(sort: POPULARITY_DESC, page: 2, perPage: 50) {
                          edges {
                            characterRole
                            node {
                              id idMal type format seasonYear meanScore episodes chapters bannerImage
                              coverImage { large medium }
                              title { english romaji }
                            }
                          }
                        }
                      }
                    }
                """.trimIndent()
                val p2Root = postAniList(page2Gql, JSONObject().put("id", characterId))
                val p2Edges = p2Root?.optJSONObject("data")?.optJSONObject("Character")
                    ?.optJSONObject("media")?.optJSONArray("edges")
                if (p2Edges != null) consumeEdges(p2Edges)
            }
            if (primaryMediaId == null) primaryMediaId = appearances.firstOrNull()?.mediaId

            // Fetch Jikan gallery/malId & primary media co-characters/universe in parallel
            val (jikanPair, universePair) = coroutineScope {
                val jDeferred = async { fetchJikanPicturesAndId(fullName) }
                val uDeferred = async { primaryMediaId?.let { fetchMediaNetwork(it, characterId) } ?: Pair(emptyList(), emptyList()) }
                Pair(jDeferred.await(), uDeferred.await())
            }

            val (malId, jikanGallery) = jikanPair
            val (coChars, universeConns) = universePair
            val allGallery = (listOfNotNull(imageUrl) + jikanGallery).distinct().take(16)

            val peers = coChars.mapNotNull { r ->
                r.characterId?.let { cid ->
                    CharacterSummary(
                        id = cid,
                        name = r.name,
                        imageUrl = r.imageUrl,
                        primaryAnime = appearances.firstOrNull()?.title,
                        role = r.relationType
                    )
                }
            }

            val baseFacts = buildCanonHiddenFacts(
                name = fullName,
                favourites = ch.optInt("favourites", 0),
                alternatives = alts,
                spoilerAlternatives = spoilerAlts,
                appearances = appearances,
                voiceActors = vaMap.values.toList()
            )
            val baseQuiz = buildCanonQuiz(
                name = fullName,
                gender = ch.optString("gender").takeIf { it.isNotBlank() && it != "null" },
                appearances = appearances,
                voiceActors = vaMap.values.toList()
            )

            val dossier = CharacterDossier(
                id = characterId,
                malId = malId,
                name = fullName,
                nativeName = nativeName,
                alternatives = alts,
                spoilerAlternatives = spoilerAlts,
                imageUrl = imageUrl,
                bannerUrl = bannerUrl,
                gender = ch.optString("gender").takeIf { it.isNotBlank() && it != "null" },
                age = ch.optString("age").takeIf { it.isNotBlank() && it != "null" },
                dateOfBirth = dob,
                bloodType = ch.optString("bloodType").takeIf { it.isNotBlank() && it != "null" },
                favourites = ch.optInt("favourites", 0),
                siteUrl = ch.optString("siteUrl").takeIf { it.startsWith("http") },
                bioSegments = bioSegments,
                sourceReferences = buildList {
                    add("AniList GraphQL (ID: $characterId)")
                    if (malId != null) add("MyAnimeList / Jikan v4 (ID: $malId)")
                },
                appearances = appearances,
                voiceActors = vaMap.values.toList(),
                galleryUrls = allGallery,
                coCharacters = coChars,
                universeConnections = universeConns,
                relationships = coChars,
                hiddenFacts = baseFacts,
                quiz = baseQuiz,
                recommendedPeers = peers,
                totalAppearancesCount = totalAppearances.coerceAtLeast(appearances.size)
            )
            val hydrated = appContext?.let { ctx ->
                val raw = ctx.getSharedPreferences(ENRICH_PREFS, Context.MODE_PRIVATE).getString("char_$characterId", null)
                raw?.let(::extractJsonObject)?.let { applyEnrichJson(dossier, it) }
            } ?: dossier
            dossierCache[characterId] = hydrated
            hydrated
        }

    suspend fun enrichWithZenkaAi(token: String, dossier: CharacterDossier): CharacterDossier =
        withContext(Dispatchers.IO) {
            if (token.isBlank()) return@withContext dossier
            val primaryTitle = dossier.appearances.firstOrNull()?.title ?: "Anime/Manga"
            val bioPreview = dossier.bioSegments.filter { !it.isSpoiler }.joinToString(" ") { it.text }.take(700)
            val prompt = """
                Analyze anime/manga character "${dossier.name}" from "$primaryTitle".
                Canon bio snippet: $bioPreview
                Return ONLY a valid JSON object (no markdown fences) with these exact keys:
                {
                  "powerStats": {
                    "tierLabel": "string (or Unknown)",
                    "overallScore": 0-100,
                    "axes": [
                      {"key":"str","label":"Strength","value":0-100,"origin":"AI_ANALYZED","note":"short"},
                      {"key":"spd","label":"Speed","value":0-100,"origin":"AI_ANALYZED","note":"short"},
                      {"key":"dur","label":"Durability","value":0-100,"origin":"AI_ANALYZED","note":"short"},
                      {"key":"int","label":"Intelligence","value":0-100,"origin":"AI_ANALYZED","note":"short"},
                      {"key":"nrg","label":"Energy/Hax","value":0-100,"origin":"AI_ANALYZED","note":"short"},
                      {"key":"cmb","label":"Combat Skill","value":0-100,"origin":"AI_ANALYZED","note":"short"}
                    ]
                  },
                  "transformations": [{"name":"","description":"","debut":"","tier":"","isSpoiler":false,"origin":"CANON"}],
                  "abilities": [{"name":"","category":"Offensive|Defensive|Support|Hax|Passive","description":"","isSpoiler":false,"origin":"CANON"}],
                  "psychology": {"archetype":"","mbti":"","alignment":"","coreMotivation":"","strengths":[""],"flaws":[""],"summary":""},
                  "relationships": [{"name":"","relationType":"Family|Ally|Rival|Mentor|Enemy|Organization","organization":"","note":"","isSpoiler":false,"origin":"CANON"}],
                  "timeline": [{"era":"","title":"","summary":"","isSpoiler":false,"origin":"CANON"}],
                  "animeVsManga": [{"topic":"","anime":"","manga":"","isSpoiler":false}],
                  "quotes": [{"quote":"","context":""}],
                  "hiddenFacts": [{"title":"","detail":"","isSpoiler":false,"origin":"CANON"}]
                }
                Strict rule: Never invent canon biography; if a field is unknown use "Unknown" or empty list.
            """.trimIndent()

            val rawReply = callAiRaw(token, prompt) ?: return@withContext dossier
            val json = extractJsonObject(rawReply) ?: return@withContext dossier
            appContext?.getSharedPreferences(ENRICH_PREFS, Context.MODE_PRIVATE)
                ?.edit()?.putString("char_${dossier.id}", json.toString())?.apply()
            val updated = applyEnrichJson(dossier, json)
            dossierCache[dossier.id] = updated
            updated
        }

    private fun applyEnrichJson(dossier: CharacterDossier, json: JSONObject): CharacterDossier {
            val psObj = json.optJSONObject("powerStats")
            val parsedPower = if (psObj != null) {
                val axesArr = psObj.optJSONArray("axes") ?: JSONArray()
                val axes = buildList {
                    for (i in 0 until axesArr.length()) {
                        val a = axesArr.optJSONObject(i) ?: continue
                        add(
                            PowerStatAxis(
                                key = a.optString("key", "stat_$i"),
                                label = a.optString("label", "Stat"),
                                value = a.optInt("value", -1).takeIf { it in 0..100 },
                                origin = parseOrigin(a.optString("origin"), InfoOriginTag.AI_ANALYZED),
                                note = a.optString("note")
                            )
                        )
                    }
                }
                PowerStatsProfile(
                    tierLabel = psObj.optString("tierLabel", "Unknown").ifBlank { "Unknown" },
                    overallScore = psObj.optInt("overallScore", -1).takeIf { it in 0..100 },
                    axes = axes,
                    origin = InfoOriginTag.AI_ANALYZED
                )
            } else dossier.powerStats

            val transforms = parseList(json.optJSONArray("transformations")) { o ->
                TransformationStage(
                    name = o.optString("name"),
                    description = o.optString("description"),
                    debut = o.optString("debut").takeIf { it.isNotBlank() && it != "null" },
                    multiplierOrTier = o.optString("tier").takeIf { it.isNotBlank() && it != "null" },
                    origin = parseOrigin(o.optString("origin"), InfoOriginTag.CANON),
                    isSpoiler = o.optBoolean("isSpoiler", false)
                )
            }.filter { it.name.isNotBlank() }

            val abilities = parseList(json.optJSONArray("abilities")) { o ->
                AbilityEntry(
                    name = o.optString("name"),
                    category = o.optString("category", "Ability").ifBlank { "Ability" },
                    description = o.optString("description"),
                    origin = parseOrigin(o.optString("origin"), InfoOriginTag.CANON),
                    isSpoiler = o.optBoolean("isSpoiler", false)
                )
            }.filter { it.name.isNotBlank() }

            val psyObj = json.optJSONObject("psychology")
            val psychology = if (psyObj != null) {
                PsychologyProfile(
                    archetype = psyObj.optString("archetype", "Unknown").ifBlank { "Unknown" },
                    mbti = psyObj.optString("mbti", "Unknown").ifBlank { "Unknown" },
                    alignment = psyObj.optString("alignment", "Unknown").ifBlank { "Unknown" },
                    coreMotivation = psyObj.optString("coreMotivation", "Unknown").ifBlank { "Unknown" },
                    strengths = jsonStringList(psyObj.optJSONArray("strengths")),
                    flaws = jsonStringList(psyObj.optJSONArray("flaws")),
                    analysisSummary = psyObj.optString("summary"),
                    origin = InfoOriginTag.AI_ANALYZED
                )
            } else dossier.psychology

            val aiRels = parseList(json.optJSONArray("relationships")) { o ->
                val n = o.optString("name")
                val existing = dossier.coCharacters.firstOrNull { it.name.equals(n, true) }
                RelationshipNode(
                    characterId = existing?.characterId,
                    name = n,
                    imageUrl = existing?.imageUrl,
                    relationType = o.optString("relationType", "Ally"),
                    organization = o.optString("organization").takeIf { it.isNotBlank() && it != "null" },
                    note = o.optString("note"),
                    origin = parseOrigin(o.optString("origin"), InfoOriginTag.CANON),
                    isSpoiler = o.optBoolean("isSpoiler", false)
                )
            }.filter { it.name.isNotBlank() }

            val timeline = parseList(json.optJSONArray("timeline")) { o ->
                TimelineEvent(
                    eraOrArc = o.optString("era", "Arc"),
                    title = o.optString("title"),
                    summary = o.optString("summary"),
                    isSpoiler = o.optBoolean("isSpoiler", false),
                    origin = parseOrigin(o.optString("origin"), InfoOriginTag.CANON)
                )
            }.filter { it.title.isNotBlank() }

            val diffs = parseList(json.optJSONArray("animeVsManga")) { o ->
                AnimeVsMangaDiff(
                    topic = o.optString("topic"),
                    animeVersion = o.optString("anime"),
                    mangaVersion = o.optString("manga"),
                    isSpoiler = o.optBoolean("isSpoiler", false)
                )
            }.filter { it.topic.isNotBlank() }

            val quotes = parseList(json.optJSONArray("quotes")) { o ->
                QuoteEntry(
                    quote = o.optString("quote"),
                    context = o.optString("context").takeIf { it.isNotBlank() && it != "null" }
                )
            }.filter { it.quote.isNotBlank() }

            val aiFacts = parseList(json.optJSONArray("hiddenFacts")) { o ->
                SecretFact(
                    title = o.optString("title"),
                    detail = o.optString("detail"),
                    sourceRef = "Zenka AI / Canon Lore",
                    isSpoiler = o.optBoolean("isSpoiler", false),
                    origin = parseOrigin(o.optString("origin"), InfoOriginTag.CANON)
                )
            }.filter { it.title.isNotBlank() }

            val mergedRels = (aiRels + dossier.coCharacters).distinctBy { it.name.lowercase() }
            return dossier.copy(
                powerStats = parsedPower,
                transformations = transforms,
                abilities = abilities,
                psychology = psychology,
                relationships = mergedRels,
                timeline = timeline,
                animeVsMangaDiffs = diffs,
                quotes = quotes,
                hiddenFacts = (dossier.hiddenFacts + aiFacts).distinctBy { it.title },
                sourceReferences = (dossier.sourceReferences + "Zenka AI Intelligence").distinct(),
                aiEnriched = true
            )
    }

    suspend fun askCharacterAssistant(token: String, dossier: CharacterDossier, question: String): String =
        withContext(Dispatchers.IO) {
            if (token.isBlank()) return@withContext "Sign in to ask Zenka AI about ${dossier.name}."
            val primary = dossier.appearances.firstOrNull()?.title ?: "Unknown"
            val prompt = """
                You are the Zenkai Character Intelligence Assistant for "${dossier.name}" ($primary).
                Canon facts: gender=${dossier.gender ?: "Unknown"}, age=${dossier.age ?: "Unknown"}, favourites=${dossier.favourites}, appearances=${dossier.appearances.take(5).joinToString { it.title }}.
                Answer the user's question in clean, readable Markdown (NO JSON, NO code blocks). Clearly separate **Canon Facts** from **Analysis**, and warn before spoilers.
                Question: $question
            """.trimIndent()
            val raw = callAiConversational(token, prompt) ?: return@withContext "Could not reach Zenka AI right now."
            formatAssistantReply(raw)
        }

    private fun extractStatMap(dossier: CharacterDossier): Map<String, Int> {
        val out = linkedMapOf<String, Int>()
        for (ax in dossier.powerStats.axes) {
            val v = ax.value ?: continue
            val k = when {
                ax.key.equals("str", true) || ax.label.contains("strength", true) -> "STR"
                ax.key.equals("spd", true) || ax.label.contains("speed", true) -> "SPD"
                ax.key.equals("dur", true) || ax.label.contains("durability", true) -> "DUR"
                ax.key.equals("int", true) || ax.label.contains("intelligence", true) -> "INT"
                ax.key.equals("nrg", true) || ax.label.contains("energy", true) || ax.label.contains("hax", true) -> "NRG"
                ax.key.equals("cmb", true) || ax.label.contains("combat", true) || ax.label.contains("skill", true) -> "CMB"
                else -> null
            } ?: continue
            out[k] = v.coerceIn(0, 100)
        }
        return out
    }

    private fun computeWeightedBaseScore(stats: Map<String, Int>): Float {
        // Weights: SPD 20, STR 15, DUR 15, NRG 15, CMB 15, INT 10 (max 90.0)
        return stats.getOrDefault("SPD", 0) * 0.20f +
            stats.getOrDefault("STR", 0) * 0.15f +
            stats.getOrDefault("DUR", 0) * 0.15f +
            stats.getOrDefault("NRG", 0) * 0.15f +
            stats.getOrDefault("CMB", 0) * 0.15f +
            stats.getOrDefault("INT", 0) * 0.10f
    }

    suspend fun simulateBattle(token: String, charA: CharacterDossier, charB: CharacterDossier): BattleSimulationResult =
        withContext(Dispatchers.IO) {
            val statsA = extractStatMap(charA)
            val statsB = extractStatMap(charB)
            val hasStatsA = statsA.size >= 4
            val hasStatsB = statsB.size >= 4

            android.util.Log.d(
                "BattleScore",
                "Inputs: A=${charA.name} (enriched=${charA.aiEnriched}, stats=$statsA) vs B=${charB.name} (enriched=${charB.aiEnriched}, stats=$statsB)"
            )

            if (!hasStatsA || !hasStatsB) {
                android.util.Log.d("BattleScore", "Missing stats: hasStatsA=$hasStatsA hasStatsB=$hasStatsB -> returning no winner")
                return@withContext BattleSimulationResult(
                    hasStats = false,
                    winnerSlot = null,
                    winnerName = "",
                    winProbabilityA = null,
                    summary = "Run AI Enrich on both fighters to generate verified 0–100 combat stats (STR, SPD, DUR, INT, NRG, CMB), abilities, and round-by-round simulation.",
                    keyFactors = emptyList(),
                    sources = (charA.sourceReferences + charB.sourceReferences).distinct(),
                    origin = InfoOriginTag.AI_ANALYZED
                )
            }

            val baseA = computeWeightedBaseScore(statsA)
            val baseB = computeWeightedBaseScore(statsB)

            var counterBonusA = 0f
            var counterBonusB = 0f
            var aiCounters = emptyList<String>()
            var aiRounds = emptyList<BattleRound>()
            var aiSummary = ""
            var aiFactors = emptyList<String>()
            var aiHowLoserCouldWin = ""
            var aiSources = emptyList<String>()

            if (token.isNotBlank()) {
                val prompt = """
                    Analyze anime matchup: "${charA.name}" (${charA.appearances.firstOrNull()?.title ?: ""}) [Stats: $statsA, Abilities: ${charA.abilities.take(5).joinToString { it.name }}]
                    vs "${charB.name}" (${charB.appearances.firstOrNull()?.title ?: ""}) [Stats: $statsB, Abilities: ${charB.abilities.take(5).joinToString { it.name }}].
                    Return ONLY valid JSON (no markdown):
                    {
                      "counterBonusA": 0-10,
                      "counterBonusB": 0-10,
                      "counters": ["short counter interaction 1", "short counter interaction 2"],
                      "summary": "2 sentence tactical overview",
                      "decidingFactors": ["factor 1", "factor 2", "factor 3"],
                      "howLoserCouldWin": "1-2 sentences on upset condition",
                      "sources": ["AniList", "Canon Manga/Anime", "AI Combat Analysis"],
                      "rounds": [
                        {"round":1,"attacker":"A","attackName":"Signature Move","damageA":0,"damageB":18,"hpAfterA":100,"hpAfterB":82,"note":"short"}
                      ]
                    }
                    Provide 5 rounds ending near K.O. (or tie if close).
                """.trimIndent()
                val raw = callAiRaw(token, prompt)
                val j = raw?.let(::extractJsonObject)
                if (j != null) {
                    counterBonusA = j.optDouble("counterBonusA", 0.0).toFloat().coerceIn(0f, 10f)
                    counterBonusB = j.optDouble("counterBonusB", 0.0).toFloat().coerceIn(0f, 10f)
                    aiCounters = jsonStringList(j.optJSONArray("counters"))
                    aiSummary = j.optString("summary")
                    aiFactors = jsonStringList(j.optJSONArray("decidingFactors")).take(3)
                    aiHowLoserCouldWin = j.optString("howLoserCouldWin")
                    aiSources = jsonStringList(j.optJSONArray("sources"))
                    aiRounds = parseList(j.optJSONArray("rounds")) { r ->
                        BattleRound(
                            roundNumber = r.optInt("round", 1),
                            attackerSlot = if (r.optString("attacker").equals("B", true)) "B" else "A",
                            attackName = r.optString("attackName", "Strike").ifBlank { "Strike" },
                            damageA = r.optInt("damageA", 0).coerceIn(0, 100),
                            damageB = r.optInt("damageB", 0).coerceIn(0, 100),
                            hpAfterA = r.optInt("hpAfterA", 100).coerceIn(0, 100),
                            hpAfterB = r.optInt("hpAfterB", 100).coerceIn(0, 100),
                            note = r.optString("note")
                        )
                    }
                }
            }

            // Deterministic counter fallback if AI didn't supply counter bonuses
            if (counterBonusA == 0f && counterBonusB == 0f) {
                val haxA = charA.abilities.count { it.category.equals("Hax", true) }
                val haxB = charB.abilities.count { it.category.equals("Hax", true) }
                counterBonusA = (haxA * 2.5f).coerceIn(0f, 7.5f)
                counterBonusB = (haxB * 2.5f).coerceIn(0f, 7.5f)
            }

            val totalA = (baseA + counterBonusA).coerceIn(0f, 100f)
            val totalB = (baseB + counterBonusB).coerceIn(0f, 100f)
            val diff = totalA - totalB
            val absDiff = kotlin.math.abs(diff)
            val isTooClose = absDiff <= 5f

            val winnerSlot = when {
                isTooClose -> "DRAW"
                diff > 0f -> "A"
                else -> "B"
            }
            val winnerName = when (winnerSlot) {
                "A" -> charA.name
                "B" -> charB.name
                else -> "Too close to call"
            }
            val probA = when (winnerSlot) {
                "A" -> (50 + (diff * 1.4f)).toInt().coerceIn(55, 95)
                "B" -> (50 + (diff * 1.4f)).toInt().coerceIn(5, 45)
                else -> (50 + (diff * 0.8f)).toInt().coerceIn(46, 54)
            }
            val difficulty = when {
                isTooClose -> "Too close to call"
                absDiff < 12f -> "Close"
                absDiff < 24f -> "Clear"
                else -> "Decisive"
            }

            android.util.Log.d(
                "BattleScore",
                "Outputs: baseA=$baseA + bonusA=$counterBonusA = $totalA | baseB=$baseB + bonusB=$counterBonusB = $totalB | diff=$diff -> winner=$winnerName ($probA%)"
            )

            val rounds = if (aiRounds.size >= 3) aiRounds else buildDeterministicRounds(charA, charB, winnerSlot, statsA, statsB)
            val hasEstimated = charA.powerStats.axes.any { it.origin != InfoOriginTag.CANON } ||
                charB.powerStats.axes.any { it.origin != InfoOriginTag.CANON }

            val defaultFactors = listOf(
                "Speed (20%): ${charA.name} ${statsA["SPD"] ?: 0} vs ${charB.name} ${statsB["SPD"] ?: 0}",
                "Combat & Energy (30%): ${charA.name} ${(statsA["CMB"] ?: 0) + (statsA["NRG"] ?: 0)} vs ${charB.name} ${(statsB["CMB"] ?: 0) + (statsB["NRG"] ?: 0)}",
                "Strength & Durability (30%): ${charA.name} ${(statsA["STR"] ?: 0) + (statsA["DUR"] ?: 0)} vs ${charB.name} ${(statsB["STR"] ?: 0) + (statsB["DUR"] ?: 0)}"
            )

            BattleSimulationResult(
                hasStats = true,
                winnerSlot = winnerSlot,
                winnerName = winnerName,
                winProbabilityA = probA,
                scoreA = totalA,
                scoreB = totalB,
                isTooCloseToCall = isTooClose,
                difficulty = difficulty,
                summary = aiSummary.ifBlank {
                    if (isTooClose) "${charA.name} and ${charB.name} are evenly matched (${totalA.toInt()} vs ${totalB.toInt()} weighted score). Victory depends on terrain and opening initiative."
                    else "$winnerName holds a $difficulty edge (${totalA.toInt()} vs ${totalB.toInt()} weighted combat score)."
                },
                keyFactors = aiFactors.ifEmpty { defaultFactors },
                howLoserCouldWin = aiHowLoserCouldWin.ifBlank {
                    if (winnerSlot == "A") "${charB.name} could turn the tide by exploiting speed or landing an unguarded hax/finisher early."
                    else "${charA.name} could upset by forcing close-quarters pressure before ${charB.name} sets up."
                },
                counters = aiCounters,
                rounds = rounds,
                sources = (aiSources + charA.sourceReferences + charB.sourceReferences).distinct(),
                hasEstimatedStats = hasEstimated,
                origin = InfoOriginTag.AI_ANALYZED
            )
        }

    private fun buildDeterministicRounds(
        charA: CharacterDossier,
        charB: CharacterDossier,
        winnerSlot: String,
        statsA: Map<String, Int>,
        statsB: Map<String, Int>
    ): List<BattleRound> {
        val movesA = charA.abilities.map { it.name }.ifEmpty { listOf("Opening Rush", "Power Surge", "Finishing Strike") }
        val movesB = charB.abilities.map { it.name }.ifEmpty { listOf("Counter Slash", "Energy Burst", "Final Technique") }
        val targetA = if (winnerSlot == "B") 0 else if (winnerSlot == "DRAW") 18 else 34
        val targetB = if (winnerSlot == "A") 0 else if (winnerSlot == "DRAW") 18 else 34
        val stepA = (100 - targetA) / 3
        val stepB = (100 - targetB) / 3
        return listOf(
            BattleRound(1, if ((statsA["SPD"] ?: 50) >= (statsB["SPD"] ?: 50)) "A" else "B", movesA[0], 0, stepB, 100, (100 - stepB).coerceAtLeast(10), "Opening clash"),
            BattleRound(2, "B", movesB[0], stepA, 0, (100 - stepA).coerceAtLeast(10), (100 - stepB).coerceAtLeast(10), "Counterattack"),
            BattleRound(3, "A", movesA.getOrElse(1) { movesA[0] }, 0, stepB, (100 - stepA).coerceAtLeast(10), (100 - stepB * 2).coerceAtLeast(8), "Momentum shift"),
            BattleRound(4, "B", movesB.getOrElse(1) { movesB[0] }, stepA, 0, (100 - stepA * 2).coerceAtLeast(8), (100 - stepB * 2).coerceAtLeast(8), "Heavy exchange"),
            BattleRound(5, if (winnerSlot == "B") "B" else "A", if (winnerSlot == "B") movesB.last() else movesA.last(), if (winnerSlot == "B") 100 else 0, if (winnerSlot == "A") 100 else 0, targetA, targetB, if (winnerSlot == "DRAW") "Double knockdown — Draw" else "Decisive finish")
        )
    }

    private suspend fun fetchJikanPicturesAndId(name: String): Pair<Int?, List<String>> =
        runCatching {
            val q = URLEncoder.encode(name, "UTF-8")
            val sReq = Request.Builder().url("$JIKAN_URL/characters?q=$q&limit=1").get().build()
            val malId = http.newCall(sReq).execute().use { resp ->
                if (!resp.isSuccessful) null
                else JSONObject(resp.body?.string() ?: "{}").optJSONArray("data")?.optJSONObject(0)?.optInt("mal_id")
            } ?: return@runCatching Pair(null, emptyList())

            val pReq = Request.Builder().url("$JIKAN_URL/characters/$malId/pictures").get().build()
            val pics = http.newCall(pReq).execute().use { resp ->
                if (!resp.isSuccessful) emptyList()
                else {
                    val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("data") ?: JSONArray()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val u = arr.optJSONObject(i)?.optJSONObject("jpg")?.optString("image_url")
                            if (!u.isNullOrBlank() && u.startsWith("http")) add(u)
                        }
                    }
                }
            }
            Pair(malId, pics)
        }.getOrDefault(Pair(null, emptyList()))

    private suspend fun fetchMediaNetwork(mediaId: Int, excludeCharId: Int): Pair<List<RelationshipNode>, List<UniverseConnection>> =
        runCatching {
            val gql = """
                query (${'$'}id: Int) {
                  Media(id: ${'$'}id) {
                    characters(sort: [ROLE, FAVOURITES_DESC], page: 1, perPage: 14) {
                      edges {
                        role
                        node { id name { full } image { medium large } }
                      }
                    }
                    relations {
                      edges {
                        relationType
                        node { id format coverImage { medium large } title { english romaji } }
                      }
                    }
                  }
                }
            """.trimIndent()
            val root = postAniList(gql, JSONObject().put("id", mediaId)) ?: return@runCatching Pair(emptyList(), emptyList())
            val media = root.optJSONObject("data")?.optJSONObject("Media") ?: return@runCatching Pair(emptyList(), emptyList())
            val cEdges = media.optJSONObject("characters")?.optJSONArray("edges") ?: JSONArray()
            val coChars = buildList {
                for (i in 0 until cEdges.length()) {
                    val e = cEdges.optJSONObject(i) ?: continue
                    val n = e.optJSONObject("node") ?: continue
                    val cid = n.optInt("id")
                    if (cid == excludeCharId || cid <= 0) continue
                    add(
                        RelationshipNode(
                            characterId = cid,
                            name = n.optJSONObject("name")?.optString("full").orEmpty(),
                            imageUrl = n.optJSONObject("image")?.let {
                                it.optString("large").takeIf { u -> u.startsWith("http") }
                                    ?: it.optString("medium").takeIf { u -> u.startsWith("http") }
                            },
                            relationType = e.optString("role", "Co-Star").lowercase().replaceFirstChar { it.uppercase() },
                            note = "Appears in same primary series",
                            origin = InfoOriginTag.CANON
                        )
                    )
                }
            }
            val rEdges = media.optJSONObject("relations")?.optJSONArray("edges") ?: JSONArray()
            val universe = buildList {
                for (i in 0 until minOf(rEdges.length(), 12)) {
                    val e = rEdges.optJSONObject(i) ?: continue
                    val n = e.optJSONObject("node") ?: continue
                    val t = n.optJSONObject("title")?.let {
                        it.optString("english").takeIf { s -> s.isNotBlank() && s != "null" }
                            ?: it.optString("romaji").takeIf { s -> s.isNotBlank() && s != "null" }
                    } ?: continue
                    add(
                        UniverseConnection(
                            mediaId = n.optInt("id"),
                            title = t,
                            relationType = e.optString("relationType", "RELATED").replace('_', ' '),
                            format = n.optString("format").takeIf { it.isNotBlank() && it != "null" },
                            coverUrl = n.optJSONObject("coverImage")?.let {
                                it.optString("large").takeIf { u -> u.startsWith("http") }
                                    ?: it.optString("medium").takeIf { u -> u.startsWith("http") }
                            }
                        )
                    )
                }
            }
            Pair(coChars, universe)
        }.getOrDefault(Pair(emptyList(), emptyList()))

    private fun postAniList(query: String, variables: JSONObject): JSONObject? = runCatching {
        val body = JSONObject().put("query", query).put("variables", variables).toString()
            .toRequestBody("application/json".toMediaTypeOrNull())
        val req = Request.Builder().url(ANILIST_URL).post(body).build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else JSONObject(resp.body?.string() ?: "{}")
        }
    }.getOrNull()

    private fun formatAssistantReply(raw: String): String {
        val j = extractJsonObject(raw) ?: return raw.trim()
        val sb = StringBuilder()
        val resp = j.optString("response").ifBlank { j.optString("answer") }.trim()
        if (resp.isNotBlank()) sb.appendLine(resp)
        val facts = jsonStringList(j.optJSONArray("canon_facts"))
        if (facts.isNotEmpty()) {
            sb.appendLine("\nCanon Facts:")
            facts.forEach { sb.appendLine("• $it") }
        }
        val analysis = j.optString("fan_analysis").trim()
        if (analysis.isNotBlank()) sb.appendLine("\nAnalysis:\n$analysis")
        val warn = j.optString("spoiler_warning").trim()
        if (warn.isNotBlank()) sb.appendLine("\nSpoiler Note: $warn")
        return sb.toString().trim().ifBlank { raw.trim() }
    }

    private fun callAiConversational(token: String, prompt: String): String? = runCatching {
        val settings = JSONObject()
            .put("aiName", "Zenkai Analyst")
            .put("replyStyle", "concise")
            .put("roleplayIntensity", 0)
            .put("roleplayActions", false)
            .put("customPrompt", "Answer in clean natural prose with bullet points. NEVER return JSON.")
        val body = JSONObject()
            .put("message", prompt)
            .put("history", JSONArray())
            .put("localContext", JSONObject().put("responseStyle", "concise_structured_summary"))
            .put("aiSettings", settings)
            .put("stream", false)
            .toString()
            .toRequestBody("application/json".toMediaTypeOrNull())
        val sha = com.nyyrox.aniverse.data.community.CommentsRepository.getApkSha256Hex()
        val req = Request.Builder()
            .url(AI_CHAT_URL)
            .header("User-Agent", "ZenkaiAndroid/1.0")
            .header("Authorization", "Bearer $token")
            .apply { if (sha.isNotBlank()) header("X-Zenkai-Apk-Sha", sha) }
            .post(body)
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) null
            else JSONObject(raw).optString("reply").takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun callAiRaw(token: String, prompt: String): String? = runCatching {
        val strictSettings = JSONObject()
            .put("aiName", "Zenkai Analyst")
            .put("replyStyle", "concise")
            .put("roleplayIntensity", 0)
            .put("roleplayActions", false)
            .put("customPrompt", "STRICT JSON API MODE: Output ONLY a single valid JSON object matching the requested schema. No greetings, no roleplay, no markdown fences, no extra prose.")
        val body = JSONObject()
            .put("message", prompt)
            .put("history", JSONArray())
            .put("localContext", JSONObject().put("responseStyle", "strict_json"))
            .put("aiSettings", strictSettings)
            .put("stream", false)
            .toString()
            .toRequestBody("application/json".toMediaTypeOrNull())
        val sha = com.nyyrox.aniverse.data.community.CommentsRepository.getApkSha256Hex()
        val req = Request.Builder()
            .url(AI_CHAT_URL)
            .header("User-Agent", "ZenkaiAndroid/1.0")
            .header("Authorization", "Bearer $token")
            .apply { if (sha.isNotBlank()) header("X-Zenkai-Apk-Sha", sha) }
            .post(body)
            .build()
        http.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            android.util.Log.d("CharacterEnrich", "callAiRaw HTTP ${resp.code}, len=${raw.length}")
            if (!resp.isSuccessful) {
                android.util.Log.w("CharacterEnrich", "callAiRaw error: ${raw.take(200)}")
                null
            } else {
                JSONObject(raw.ifBlank { "{}" }).optString("reply").takeIf { it.isNotBlank() }
            }
        }
    }.onFailure {
        android.util.Log.w("CharacterEnrich", "callAiRaw exception: ${it.message}")
    }.getOrNull()

    private fun parseAniListDescription(raw: String): List<BioSegment> {
        if (raw.isBlank()) return emptyList()
        val regex = Regex("~!([\\s\\S]*?)!~")
        val out = mutableListOf<BioSegment>()
        var last = 0
        for (m in regex.findAll(raw)) {
            if (m.range.first > last) {
                val plain = raw.substring(last, m.range.first).trim()
                if (plain.isNotBlank()) out += BioSegment(plain, isSpoiler = false)
            }
            val sp = m.groupValues[1].trim()
            if (sp.isNotBlank()) out += BioSegment(sp, isSpoiler = true)
            last = m.range.last + 1
        }
        if (last < raw.length) {
            val tail = raw.substring(last).trim()
            if (tail.isNotBlank()) out += BioSegment(tail, isSpoiler = false)
        }
        return out
    }

    private fun buildCanonHiddenFacts(
        name: String,
        favourites: Int,
        alternatives: List<String>,
        spoilerAlternatives: List<String>,
        appearances: List<AppearanceRecord>,
        voiceActors: List<VoiceActorEntry>
    ): List<SecretFact> = buildList {
        if (favourites > 0) {
            add(SecretFact("Community Popularity", "$name holds $favourites favorites on AniList.", "AniList", false, InfoOriginTag.CANON))
        }
        if (alternatives.isNotEmpty()) {
            add(SecretFact("Known Aliases", alternatives.joinToString(", "), "AniList", false, InfoOriginTag.CANON))
        }
        if (spoilerAlternatives.isNotEmpty()) {
            add(SecretFact("Spoiler Identities / Titles", spoilerAlternatives.joinToString(", "), "AniList", true, InfoOriginTag.CANON))
        }
        if (appearances.isNotEmpty()) {
            val mainCount = appearances.count { it.role.equals("MAIN", true) }
            add(SecretFact("Franchise Footprint", "Appears across ${appearances.size} AniList entries ($mainCount as Main).", "AniList", false, InfoOriginTag.CANON))
        }
        if (voiceActors.isNotEmpty()) {
            add(SecretFact("Voice Cast Reach", "Voiced by ${voiceActors.size} documented voice actor(s) across ${voiceActors.map { it.language }.distinct().joinToString(", ")}.", "AniList", false, InfoOriginTag.CANON))
        }
    }

    private fun buildCanonQuiz(
        name: String,
        gender: String?,
        appearances: List<AppearanceRecord>,
        voiceActors: List<VoiceActorEntry>
    ): List<TriviaQuestion> = buildList {
        val primary = appearances.firstOrNull()
        if (primary != null) {
            add(
                TriviaQuestion(
                    question = "Which title is $name's primary/most popular appearance?",
                    options = listOf(primary.title, "One Piece", "Attack on Titan", "Death Note").distinct().take(4),
                    correctIndex = 0,
                    explanation = "$name appears in ${primary.title} (${primary.type})."
                )
            )
        }
        val jpVa = voiceActors.firstOrNull { it.language.equals("Japanese", true) } ?: voiceActors.firstOrNull()
        if (jpVa != null) {
            add(
                TriviaQuestion(
                    question = "Who voices $name (${jpVa.language})?",
                    options = listOf(jpVa.name, "Kenjiro Tsuda", "Kana Hanazawa", "Mamoru Miyano").distinct().take(4),
                    correctIndex = 0,
                    explanation = "${jpVa.name} is credited for $name (${jpVa.language})."
                )
            )
        }
        if (!gender.isNullOrBlank()) {
            add(
                TriviaQuestion(
                    question = "What is $name's documented gender on AniList?",
                    options = listOf(gender, "Non-binary", "Unknown").distinct(),
                    correctIndex = 0,
                    explanation = "AniList lists $name as $gender."
                )
            )
        }
    }

    private fun extractJsonObject(raw: String): JSONObject? {
        val cleaned = raw.replace(Regex("```json\\s*|```", RegexOption.IGNORE_CASE), "").trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val slice = cleaned.substring(start, end + 1)
        return runCatching { JSONObject(slice) }.getOrNull()
    }

    private fun parseOrigin(s: String?, fallback: InfoOriginTag): InfoOriginTag = when (s?.uppercase()) {
        "CANON" -> InfoOriginTag.CANON
        "AI_ANALYZED", "AI-ESTIMATED" -> InfoOriginTag.AI_ANALYZED
        "FAN_INTERPRETATION", "FAN" -> InfoOriginTag.FAN_INTERPRETATION
        "DISPUTED", "UNKNOWN" -> InfoOriginTag.DISPUTED
        else -> fallback
    }

    private fun <T> parseList(arr: JSONArray?, mapper: (JSONObject) -> T): List<T> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(mapper(it)) }
            }
        }
    }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotBlank() && it != "null" }?.let(::add)
            }
        }
    }

    private fun summaryToJson(s: CharacterSummary): JSONObject = JSONObject()
        .put("id", s.id)
        .put("malId", s.malId)
        .put("name", s.name)
        .put("nativeName", s.nativeName)
        .put("imageUrl", s.imageUrl)
        .put("favourites", s.favourites)
        .put("gender", s.gender)
        .put("primaryAnime", s.primaryAnime)
        .put("primaryAnimeId", s.primaryAnimeId)
        .put("primaryMediaType", s.primaryMediaType)
        .put("role", s.role)

    private fun parseSummaryList(raw: String?): List<CharacterSummary> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { parseSummaryFromJson(it) }?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseSummaryObj(raw: String?): CharacterSummary? {
        if (raw.isNullOrBlank()) return null
        return runCatching { parseSummaryFromJson(JSONObject(raw)) }.getOrNull()
    }

    private fun parseSummaryFromJson(o: JSONObject): CharacterSummary = CharacterSummary(
        id = o.optInt("id"),
        malId = o.optInt("malId", 0).takeIf { it > 0 },
        name = o.optString("name"),
        nativeName = o.optString("nativeName").takeIf { it.isNotBlank() && it != "null" },
        imageUrl = o.optString("imageUrl").takeIf { it.startsWith("http") },
        favourites = o.optInt("favourites", 0),
        gender = o.optString("gender").takeIf { it.isNotBlank() && it != "null" },
        primaryAnime = o.optString("primaryAnime").takeIf { it.isNotBlank() && it != "null" },
        primaryAnimeId = o.optInt("primaryAnimeId", 0).takeIf { it > 0 },
        primaryMediaType = o.optString("primaryMediaType").takeIf { it.isNotBlank() && it != "null" },
        role = o.optString("role").takeIf { it.isNotBlank() && it != "null" }
    )
}
