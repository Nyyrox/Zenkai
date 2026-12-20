package com.nyyrox.aniverse.ui2.settings

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nyyrox.aniverse.ui2.motion.HapticStrength
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class AppearanceState(
    val hapticStrength: HapticStrength = HapticStrength.GENTLE,
    val reduceMotion: Boolean = false,
)

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(name = "zenkai_appearance_prefs")

class AppearanceStore(private val context: Context) {
    private val hapticKey = stringPreferencesKey("haptic_strength_v1")
    private val reduceMotionKey = booleanPreferencesKey("reduce_motion_v1")

    val state: Flow<AppearanceState> = context.appearanceDataStore.data.map { prefs ->
        val haptic = prefs[hapticKey]?.let { name ->
            runCatching { HapticStrength.valueOf(name) }.getOrNull()
        } ?: HapticStrength.GENTLE
        val reduceMotion = prefs[reduceMotionKey] ?: false
        AppearanceState(hapticStrength = haptic, reduceMotion = reduceMotion)
    }

    suspend fun setHapticStrength(strength: HapticStrength) {
        context.appearanceDataStore.edit { it[hapticKey] = strength.name }
    }

    suspend fun setReduceMotion(enabled: Boolean) {
        context.appearanceDataStore.edit { it[reduceMotionKey] = enabled }
    }
}

class AppearanceViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AppearanceStore(application.applicationContext)

    val state: StateFlow<AppearanceState> = store.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppearanceState(),
    )

    fun setHapticStrength(strength: HapticStrength) {
        viewModelScope.launch { store.setHapticStrength(strength) }
    }

    fun setReduceMotion(enabled: Boolean) {
        viewModelScope.launch { store.setReduceMotion(enabled) }
    }
}
