package com.nyyrox.aniverse.data.music

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.pages.AlbumPage
import com.metrolist.innertubex.pages.ArtistPage
import com.metrolist.innertubex.pages.BrowsePage
import com.metrolist.innertubex.pages.PlaylistPage
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SearchPage
import com.metrolist.innertubex.pages.albumPage
import com.metrolist.innertubex.pages.artistPage
import com.metrolist.innertubex.pages.browsePage
import com.metrolist.innertubex.pages.charts
import com.metrolist.innertubex.pages.home
import com.metrolist.innertubex.pages.playlistPage
import com.metrolist.innertubex.pages.searchPage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object MusicRepository {
    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val ktorClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine {
                preconfigured = okHttpClient
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 20_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 20_000
            }
        }
    }

    val innerTube: InnerTube by lazy {
        InnerTube(httpClient = ktorClient)
    }

    val cipherService: YouTubeCipherService by lazy {
        YouTubeCipherService(httpClient = ktorClient)
    }

    private val configParser: YtConfigParserImpl by lazy {
        YtConfigParserImpl(
            httpClient = ktorClient,
            innerTube = innerTube,
            cipherService = cipherService,
        )
    }

    val innerTubeExtractor: InnerTubeExtractor by lazy {
        InnerTubeExtractor(
            configParser = configParser,
            cipherService = cipherService,
            innerTube = innerTube,
        )
    }

    suspend fun getHome(params: String? = null): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.home(params) } }

    suspend fun getCharts(params: String? = null): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.charts(params) } }

    suspend fun search(query: String, filter: SearchFilter? = null): Result<SearchPage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.searchPage(query, filter) } }

    suspend fun browse(browseId: String, params: String? = null): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.browsePage(browseId, params) } }

    suspend fun getAlbum(browseId: String): Result<AlbumPage?> =
        withContext(Dispatchers.IO) { runCatching { innerTube.albumPage(browseId) } }

    suspend fun getPlaylist(playlistId: String): Result<PlaylistPage?> =
        withContext(Dispatchers.IO) { runCatching { innerTube.playlistPage(playlistId) } }

    suspend fun getArtist(browseId: String): Result<ArtistPage?> =
        withContext(Dispatchers.IO) { runCatching { innerTube.artistPage(browseId) } }
}
