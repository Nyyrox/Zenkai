package com.lagradost.cloudstream3.metaproviders

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.ProviderType
import com.lagradost.cloudstream3.TvType

/**
 * Base metadata provider classes inherited by plugins such as StreamPlay, StremioX, SuperStream, and TorraStream.
 */
open class TmdbProvider : MainAPI() {
    override var name: String = "TMDB"
    override var mainUrl: String = "https://www.themoviedb.org"
    override val providerType: ProviderType = ProviderType.MetaProvider
    override val supportedTypes: Set<TvType> = setOf(TvType.Movie, TvType.TvSeries, TvType.Anime)
}

open class TraktProvider : MainAPI() {
    override var name: String = "Trakt"
    override var mainUrl: String = "https://trakt.tv"
    override val providerType: ProviderType = ProviderType.MetaProvider
    override val supportedTypes: Set<TvType> = setOf(TvType.Movie, TvType.TvSeries, TvType.Anime)
}
