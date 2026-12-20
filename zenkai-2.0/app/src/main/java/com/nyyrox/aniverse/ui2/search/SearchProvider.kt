package com.nyyrox.aniverse.ui2.search

import androidx.compose.runtime.Immutable
import com.nyyrox.aniverse.ui2.home.Media

@Immutable
data class SearchItem(
    val id: String,
    val media: Media,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val sourceKey: String = "",
)

interface SearchProvider {
    val media: Media
    suspend fun search(q: String): List<SearchItem>
}

sealed interface SourceState {
    data object Loading : SourceState
    data class Data(val items: List<SearchItem>) : SourceState
    data object Error : SourceState
}
