@file:Suppress("unused", "DEPRECATION")

package eu.kanade.tachiyomi.animesource.online

import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.generateSourceId
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.asObservableSuccess
import eu.kanade.tachiyomi.util.asJsoup
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import rx.Observable
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.get
import java.net.URI

abstract class AnimeHttpSource : AnimeCatalogueSource {
    protected open val network: NetworkHelper by lazy { Injekt.get() }

    abstract val baseUrl: String
    open val versionId: Int = 1

    override val id: Long by lazy { generateSourceId(name, lang, versionId) }

    open val headers: Headers by lazy { headersBuilder().build() }

    open val client: OkHttpClient
        get() = network.client

    protected open fun headersBuilder(): Headers.Builder = Headers.Builder().apply {
        add("User-Agent", network.defaultUserAgentProvider())
    }

    override fun fetchPopularAnime(page: Int): Observable<AnimesPage> {
        return client.newCall(popularAnimeRequest(page))
            .asObservableSuccess()
            .map { response -> popularAnimeParse(response) }
    }

    protected open fun popularAnimeRequest(page: Int): Request = throw UnsupportedOperationException()
    protected open fun popularAnimeParse(response: Response): AnimesPage = throw UnsupportedOperationException()

    override fun fetchSearchAnime(page: Int, query: String, filters: AnimeFilterList): Observable<AnimesPage> {
        return Observable.defer {
            try {
                client.newCall(searchAnimeRequest(page, query, filters)).asObservableSuccess()
            } catch (e: Exception) {
                Observable.error(e)
            }
        }.map { response -> searchAnimeParse(response) }
    }

    protected open fun searchAnimeRequest(page: Int, query: String, filters: AnimeFilterList): Request =
        throw UnsupportedOperationException()

    protected open fun searchAnimeParse(response: Response): AnimesPage =
        throw UnsupportedOperationException()

    override fun fetchLatestUpdates(page: Int): Observable<AnimesPage> {
        return client.newCall(latestUpdatesRequest(page))
            .asObservableSuccess()
            .map { response -> latestUpdatesParse(response) }
    }

    protected open fun latestUpdatesRequest(page: Int): Request = throw UnsupportedOperationException()
    protected open fun latestUpdatesParse(response: Response): AnimesPage = throw UnsupportedOperationException()

    override fun fetchAnimeDetails(anime: SAnime): Observable<SAnime> {
        return client.newCall(animeDetailsRequest(anime))
            .asObservableSuccess()
            .map { response ->
                animeDetailsParse(response).apply { initialized = true }
            }
    }

    private fun joinBaseAndPath(base: String, path: String): String {
        if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
            return path
        }
        if (path.isBlank()) return base
        val cleanBase = base.trimEnd('/')
        val cleanPath = if (path.startsWith("/") || path.startsWith("?") || path.startsWith("#")) path else "/$path"
        return cleanBase + cleanPath
    }

    open fun animeDetailsRequest(anime: SAnime): Request = GET(joinBaseAndPath(baseUrl, anime.url), headers)
    protected open fun animeDetailsParse(response: Response): SAnime = throw UnsupportedOperationException()

    override fun fetchEpisodeList(anime: SAnime): Observable<List<SEpisode>> {
        return if (anime.status != SAnime.LICENSED) {
            client.newCall(episodeListRequest(anime))
                .asObservableSuccess()
                .map { response -> episodeListParse(response) }
        } else {
            Observable.error(Exception("Licensed - No episodes to show"))
        }
    }

    protected open fun episodeListRequest(anime: SAnime): Request = GET(joinBaseAndPath(baseUrl, anime.url), headers)
    protected open fun episodeListParse(response: Response): List<SEpisode> = throw UnsupportedOperationException()

    override fun fetchVideoList(episode: SEpisode): Observable<List<Video>> {
        return client.newCall(videoListRequest(episode))
            .asObservableSuccess()
            .map { response -> videoListParse(response) }
    }

    protected open fun videoListRequest(episode: SEpisode): Request = GET(joinBaseAndPath(baseUrl, episode.url), headers)
    protected open fun videoListParse(response: Response): List<Video> = throw UnsupportedOperationException()

    protected open fun videoUrlRequest(video: Video): Request = GET(video.url, headers)
    protected open fun videoUrlParse(response: Response): String = throw UnsupportedOperationException()

    open fun resolveLazyVideoUrl(video: Video): String? {
        return client.newCall(videoUrlRequest(video)).execute().use { resp ->
            if (resp.isSuccessful) videoUrlParse(resp).takeIf { it.isNotBlank() } else null
        }
    }

    open fun seasonListRequest(anime: SAnime): Request = GET(joinBaseAndPath(baseUrl, anime.url), headers)
    open fun seasonListParse(response: Response): List<SAnime> = emptyList()
    override suspend fun getSeasonList(anime: SAnime): List<SAnime> {
        return runCatching {
            val resp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                client.newCall(seasonListRequest(anime)).execute()
            }
            resp.use {
                if (!it.isSuccessful) emptyList() else seasonListParse(it)
            }
        }.getOrDefault(emptyList())
    }

    open fun hosterListRequest(episode: SEpisode): Request = GET(joinBaseAndPath(baseUrl, episode.url), headers)
    open fun hosterListParse(response: Response): List<eu.kanade.tachiyomi.animesource.model.Hoster> = emptyList()
    override suspend fun getHosterList(episode: SEpisode): List<eu.kanade.tachiyomi.animesource.model.Hoster> {
        val parsed = runCatching {
            val resp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                client.newCall(hosterListRequest(episode)).execute()
            }
            resp.use {
                if (!it.isSuccessful) emptyList() else hosterListParse(it)
            }
        }.getOrDefault(emptyList())
        if (parsed.isNotEmpty()) return parsed
        return super.getHosterList(episode)
    }

    fun SAnime.setUrlWithoutDomain(url: String) {
        this.url = getUrlWithoutDomain(url)
    }

    fun SEpisode.setUrlWithoutDomain(url: String) {
        this.url = getUrlWithoutDomain(url)
    }

    private fun getUrlWithoutDomain(orig: String): String {
        return try {
            val uri = URI(orig.replace(" ", "%20"))
            var out = uri.rawPath ?: ""
            if (uri.rawQuery != null) out += "?${uri.rawQuery}"
            if (uri.rawFragment != null) out += "#${uri.rawFragment}"
            out
        } catch (_: Exception) {
            orig
        }
    }

    open fun getAnimeUrl(anime: SAnime): String = animeDetailsRequest(anime).url.toString()
    open fun getEpisodeUrl(episode: SEpisode): String = episodeListRequestUrl(episode)
    private fun episodeListRequestUrl(episode: SEpisode): String =
        joinBaseAndPath(baseUrl, episode.url)

    open fun List<Video>.sort(): List<Video> = this
}

abstract class ParsedAnimeHttpSource : AnimeHttpSource() {

    override fun popularAnimeParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(popularAnimeSelector()).map { popularAnimeFromElement(it) }
        val hasNextPage = popularAnimeNextPageSelector()?.let { document.select(it).first() != null } ?: false
        return AnimesPage(animes, hasNextPage)
    }

    protected abstract fun popularAnimeSelector(): String
    protected abstract fun popularAnimeFromElement(element: Element): SAnime
    protected abstract fun popularAnimeNextPageSelector(): String?

    override fun searchAnimeParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(searchAnimeSelector()).map { searchAnimeFromElement(it) }
        val hasNextPage = searchAnimeNextPageSelector()?.let { document.select(it).first() != null } ?: false
        return AnimesPage(animes, hasNextPage)
    }

    protected abstract fun searchAnimeSelector(): String
    protected abstract fun searchAnimeFromElement(element: Element): SAnime
    protected abstract fun searchAnimeNextPageSelector(): String?

    override fun latestUpdatesParse(response: Response): AnimesPage {
        val document = response.asJsoup()
        val animes = document.select(latestUpdatesSelector()).map { latestUpdatesFromElement(it) }
        val hasNextPage = latestUpdatesNextPageSelector()?.let { document.select(it).first() != null } ?: false
        return AnimesPage(animes, hasNextPage)
    }

    protected abstract fun latestUpdatesSelector(): String
    protected abstract fun latestUpdatesFromElement(element: Element): SAnime
    protected abstract fun latestUpdatesNextPageSelector(): String?

    override fun animeDetailsParse(response: Response): SAnime = animeDetailsParse(response.asJsoup())
    protected abstract fun animeDetailsParse(document: Document): SAnime

    override fun episodeListParse(response: Response): List<SEpisode> {
        val document = response.asJsoup()
        return document.select(episodeListSelector()).map { episodeFromElement(it) }
    }

    protected abstract fun episodeListSelector(): String
    protected abstract fun episodeFromElement(element: Element): SEpisode

    override fun videoListParse(response: Response): List<Video> {
        val document = response.asJsoup()
        return document.select(videoListSelector()).map { videoFromElement(it) }
    }

    protected abstract fun videoListSelector(): String
    protected abstract fun videoFromElement(element: Element): Video
    protected abstract fun videoUrlParse(document: Document): String
}
