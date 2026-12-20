package com.nyyrox.aniverse.ui2.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeConfigViewModel(application: Application) : AndroidViewModel(application) {

    private val store = HomeConfigStore(application.applicationContext)

    val config: StateFlow<HomeConfig> = store.config.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeConfig.default(),
    )

    fun toggleMedia(target: Media) {
        val current = config.value
        val nextMedia = if (target in current.media) {
            current.media - target
        } else {
            Media.entries.filter { it == target || it in current.media }
        }
        persist(current.copy(media = nextMedia))
    }

    fun setSectionEnabled(sectionId: String, on: Boolean) {
        val current = config.value
        val nextSections = current.sections.map { section ->
            if (section.id == sectionId) section.copy(on = on) else section
        }
        persist(current.copy(sections = nextSections))
    }

    fun reorderSections(fromIndex: Int, toIndex: Int) {
        val current = config.value
        if (fromIndex == toIndex) return
        if (fromIndex !in current.sections.indices || toIndex !in current.sections.indices) return
        val mutable = current.sections.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        persist(current.copy(sections = mutable))
    }

    fun resetDefaults() {
        persist(HomeConfig.default())
    }

    private fun persist(next: HomeConfig) {
        viewModelScope.launch {
            store.save(next)
        }
    }
}
