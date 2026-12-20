package com.nyyrox.aniverse.data.music

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.pages.BrowsePage
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SearchPage
import com.metrolist.innertubex.pages.charts
import com.metrolist.innertubex.pages.home
import com.metrolist.innertubex.pages.searchPage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MusicRepository {
    private val ktorClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 20_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 20_000
            }
        }
    }

    private val innerTube: InnerTube by lazy {
        InnerTube(httpClient = ktorClient)
    }

    suspend fun getHome(params: String? = null): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.home(params) } }

    suspend fun getCharts(params: String? = null): Result<BrowsePage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.charts(params) } }

    suspend fun search(query: String, filter: SearchFilter? = null): Result<SearchPage> =
        withContext(Dispatchers.IO) { runCatching { innerTube.searchPage(query, filter) } }
}
