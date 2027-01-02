@file:Suppress("unused", "DEPRECATION")

package eu.kanade.tachiyomi.animesource

import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimeRelation
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import rx.Observable
import java.security.MessageDigest

interface AnimeSource {
    val id: Long
    val name: String
    val lang: String get() = ""

    fun fetchAnimeDetails(anime: SAnime): Observable<SAnime> =
        Observable.empty()

    fun fetchEpisodeList(anime: SAnime): Observable<List<SEpisode>> =
        Observable.empty()

    fun fetchVideoList(episode: SEpisode): Observable<List<Video>> =
        Observable.empty()

    suspend fun getAnimeDetails(anime: SAnime): SAnime =
        fetchAnimeDetails(anime).toBlocking().first()

    suspend fun getEpisodeList(anime: SAnime): List<SEpisode> =
        fetchEpisodeList(anime).toBlocking().first()

    suspend fun getVideoList(episode: SEpisode): List<Video> =
        fetchVideoList(episode).toBlocking().first()

    suspend fun getSeasonList(anime: SAnime): List<SAnime> = emptyList()

    suspend fun getRelatedAnimeList(anime: SAnime): List<AnimeRelation> = emptyList()

    suspend fun getHosterList(episode: SEpisode): List<Hoster> =
        with(Hoster) { getVideoList(episode).toHosterList() }

    suspend fun getVideoList(hoster: Hoster): List<Video> =
        hoster.videoList ?: emptyList()
}

interface ConfigurableAnimeSource : AnimeSource {
    fun setupPreferenceScreen(screen: androidx.preference.PreferenceScreen)
}

interface AnimeCatalogueSource : AnimeSource {
    override val lang: String
    val supportsLatest: Boolean

    fun fetchPopularAnime(page: Int): Observable<AnimesPage> =
        Observable.empty()

    fun fetchSearchAnime(page: Int, query: String, filters: AnimeFilterList): Observable<AnimesPage> =
        Observable.empty()

    fun fetchLatestUpdates(page: Int): Observable<AnimesPage> =
        Observable.empty()

    suspend fun getPopularAnime(page: Int): AnimesPage =
        fetchPopularAnime(page).toBlocking().first()

    suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage =
        fetchSearchAnime(page, query, filters).toBlocking().first()

    suspend fun getLatestUpdates(page: Int): AnimesPage =
        fetchLatestUpdates(page).toBlocking().first()

    fun getFilterList(): AnimeFilterList = AnimeFilterList()
}

interface AnimeSourceFactory {
    fun createSources(): List<AnimeSource>
}

fun generateSourceId(name: String, lang: String, versionId: Int = 1): Long {
    val key = "${name.lowercase()}/$lang/$versionId"
    val bytes = MessageDigest.getInstance("MD5").digest(key.toByteArray())
    return (0..7).map { bytes[it].toLong() and 0xff shl 8 * (7 - it) }.reduce(Long::or) and Long.MAX_VALUE
}
