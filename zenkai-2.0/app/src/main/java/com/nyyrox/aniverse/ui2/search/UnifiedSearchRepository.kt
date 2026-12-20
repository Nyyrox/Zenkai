package com.nyyrox.aniverse.ui2.search

import com.nyyrox.aniverse.ui2.home.Media
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class UnifiedSearchRepository(
    private val providers: List<SearchProvider> = SearchProviders.all,
) {
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    fun observeSearch(
        queryFlow: Flow<String>,
        selectedChipFlow: Flow<Media?>,
    ): Flow<Map<Media, SourceState>> =
        combine(
            queryFlow.debounce(DEBOUNCE_MS).distinctUntilChanged(),
            selectedChipFlow.distinctUntilChanged(),
        ) { raw, chip -> raw.trim() to chip }
            .flatMapLatest { (q, chip) ->
                if (q.length < MIN_QUERY_LENGTH) {
                    flowOf(emptyMap())
                } else {
                    val activeProviders = if (chip == null) {
                        providers
                    } else {
                        providers.filter { it.media == chip }
                    }
                    searchParallel(q, activeProviders)
                }
            }

    private fun searchParallel(
        query: String,
        activeProviders: List<SearchProvider>,
    ): Flow<Map<Media, SourceState>> = channelFlow {
        val state: MutableMap<Media, SourceState> =
            activeProviders.associateTo(mutableMapOf()) { it.media to SourceState.Loading }
        val mutex = Mutex()
        send(state.toMap())

        coroutineScope {
            activeProviders.forEach { provider ->
                launch {
                    val result = try {
                        SourceState.Data(provider.search(query))
                    } catch (_: Throwable) {
                        SourceState.Error
                    }
                    mutex.withLock {
                        state[provider.media] = result
                        send(state.toMap())
                    }
                }
            }
        }
    }

    suspend fun retry(media: Media, query: String): SourceState {
        val q = query.trim()
        if (q.length < MIN_QUERY_LENGTH) return SourceState.Data(emptyList())
        val provider = providers.firstOrNull { it.media == media } ?: return SourceState.Data(emptyList())
        return try {
            coroutineScope {
                async { SourceState.Data(provider.search(q)) }.await()
            }
        } catch (_: Throwable) {
            SourceState.Error
        }
    }

    companion object {
        const val DEBOUNCE_MS = 300L
        const val MIN_QUERY_LENGTH = 2
    }
}
