package com.zenkai.v2.data

import android.content.Context

/**
 * Open-source build: built-in third-party WebView extractors are excluded.
 */
object CinejoyWebViewExtractor {
    suspend fun resolve(
        context: Context,
        serverId: String,
        tmdbId: Int,
        isTv: Boolean,
        season: Int = 1,
        episode: Int = 1
    ): ResolvedStream? = null
}
