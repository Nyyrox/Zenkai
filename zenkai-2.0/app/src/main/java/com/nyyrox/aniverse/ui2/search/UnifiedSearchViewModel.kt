package com.nyyrox.aniverse.ui2.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nyyrox.aniverse.ui2.home.Media
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class UnifiedSearchViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = SearchPrefsStore(application.applicationContext)
    private val repository = UnifiedSearchRepository()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val selectedChip: StateFlow<Media?> = prefs.selectedChip.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
    )

    val recentQueries: StateFlow<List<String>> = prefs.recentQueries.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
    )

    private val _sourceStates = MutableStateFlow<Map<Media, SourceState>>(emptyMap())
    val sourceStates: StateFlow<Map<Media, SourceState>> = _sourceStates.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeSearch(_query, selectedChip).collectLatest { states ->
                _sourceStates.value = states
            }
        }
    }

    fun onQueryChange(next: String) {
        _query.value = next
    }

    fun clearQuery() {
        _query.value = ""
    }

    fun selectChip(media: Media?) {
        viewModelScope.launch {
            prefs.saveSelectedChip(media)
        }
    }

    fun onRecentClicked(recentQuery: String) {
        _query.value = recentQuery
    }

    fun onResultOpened(item: SearchItem) {
        val current = _query.value
        viewModelScope.launch {
            prefs.recordRecentQuery(current)
        }
    }

    fun clearRecent() {
        viewModelScope.launch {
            prefs.clearRecentQueries()
        }
    }

    fun retrySource(media: Media) {
        val q = _query.value
        viewModelScope.launch {
            _sourceStates.value = _sourceStates.value + (media to SourceState.Loading)
            val updated = repository.retry(media, q)
            if (_query.value == q) {
                _sourceStates.value = _sourceStates.value + (media to updated)
            }
        }
    }
}
