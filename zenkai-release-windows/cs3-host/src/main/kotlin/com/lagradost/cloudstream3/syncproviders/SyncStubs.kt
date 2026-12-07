@file:Suppress("unused")

package com.lagradost.cloudstream3.syncproviders

import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.syncproviders.providers.AniListApi
import com.lagradost.cloudstream3.syncproviders.providers.MALApi
import com.lagradost.cloudstream3.syncproviders.providers.SimklApi
import com.lagradost.cloudstream3.utils.UiText

enum class SyncIdName {
    Anilist,
    MyAnimeList,
    Tmdb,
    Imdb,
    Kitsu,
    Trakt,
    Simkl,
    LocalList
}

data class AuthUser(
    val name: String? = null,
    val profilePicture: String? = null,
    val id: Int? = null
)

abstract class SyncAPI {
    open var name: String = "Sync"
    open val syncIdName: SyncIdName = SyncIdName.Anilist
    open val mainUrl: String = "https://localhost"
    open val requiresLogin: Boolean = false

    data class SyncSearchResult(
        val name: String,
        val apiName: String,
        val syncId: String,
        val url: String,
        val posterUrl: String? = null
    )

    data class SyncResult(
        val id: String,
        val totalEpisodes: Int? = null,
        val title: String? = null,
        val synopsis: String? = null,
        val actors: List<Any>? = null,
        val publicScore: Int? = null
    )

    data class LibraryList(
        val name: UiText,
        val items: List<SearchResponse> = emptyList()
    )

    data class LibraryMetadata(
        val allLibraryLists: List<LibraryList> = emptyList(),
        val supportedSyncNames: Set<SyncIdName> = emptySet()
    )

    open fun loginInfo(): AuthUser? = null

    open suspend fun search(name: String): List<SyncSearchResult>? = emptyList()

    open suspend fun getResult(id: String): SyncResult? = null

    open suspend fun library(): LibraryMetadata? = LibraryMetadata()
}

open class SyncRepo(val api: SyncAPI) {
    val name: String get() = api.name
    val idPrefix: String get() = api.syncIdName.name
    val mainUrl: String get() = api.mainUrl

    fun authUser(): AuthUser? = api.loginInfo()

    suspend fun search(query: String): List<SyncAPI.SyncSearchResult>? = api.search(query)

    suspend fun getResult(id: String): SyncAPI.SyncResult? = api.getResult(id)

    suspend fun library(): Result<SyncAPI.LibraryMetadata> {
        return runCatching { api.library() ?: SyncAPI.LibraryMetadata() }
    }
}

class AccountManager {
    companion object {
        val simklApi: SimklApi = SimklApi()
        val aniListApi: AniListApi = AniListApi()
        val malApi: MALApi = MALApi()
        val syncApis: List<SyncAPI> = listOf(simklApi, aniListApi, malApi)
    }
}
