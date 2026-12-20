package com.nyyrox.aniverse.ui2.settings

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Immutable
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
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
    val animationSpeed: Float = 1f,
    val appLanguageTag: String = "",
    val updateNoticesEnabled: Boolean = true,
    val nsfwEnabled: Boolean = false,
)

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(name = "zenkai_appearance_prefs")

class AppearanceStore(private val context: Context) {
    private val hapticKey = stringPreferencesKey("haptic_strength_v1")
    private val reduceMotionKey = booleanPreferencesKey("reduce_motion_v1")
    private val animationSpeedKey = floatPreferencesKey("animationSpeed")
    private val appLanguageKey = stringPreferencesKey("app_language_v1")
    private val updateNoticesKey = booleanPreferencesKey("update_notices_v1")
    private val nsfwKey = booleanPreferencesKey("nsfw_enabled_v1")

    val state: Flow<AppearanceState> = context.appearanceDataStore.data.map { prefs ->
        val haptic = prefs[hapticKey]?.let { name ->
            runCatching { HapticStrength.valueOf(name) }.getOrNull()
        } ?: HapticStrength.GENTLE
        AppearanceState(
            hapticStrength = haptic,
            reduceMotion = prefs[reduceMotionKey] ?: false,
            animationSpeed = prefs[animationSpeedKey] ?: 1f,
            appLanguageTag = prefs[appLanguageKey] ?: "",
            updateNoticesEnabled = prefs[updateNoticesKey] ?: true,
            nsfwEnabled = prefs[nsfwKey] ?: false,
        )
    }

    suspend fun setHapticStrength(strength: HapticStrength) {
        context.appearanceDataStore.edit { it[hapticKey] = strength.name }
    }

    suspend fun setReduceMotion(enabled: Boolean) {
        context.appearanceDataStore.edit { it[reduceMotionKey] = enabled }
    }

    suspend fun setAnimationSpeed(speed: Float) {
        context.appearanceDataStore.edit { it[animationSpeedKey] = speed }
    }

    suspend fun setAppLanguageTag(tag: String) {
        context.appearanceDataStore.edit { it[appLanguageKey] = tag }
    }

    suspend fun setUpdateNoticesEnabled(enabled: Boolean) {
        context.appearanceDataStore.edit { it[updateNoticesKey] = enabled }
    }

    suspend fun setNsfwEnabled(enabled: Boolean) {
        context.appearanceDataStore.edit { it[nsfwKey] = enabled }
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

    fun setAnimationSpeed(speed: Float) {
        viewModelScope.launch { store.setAnimationSpeed(speed) }
    }

    fun setAppLanguageTag(tag: String) {
        viewModelScope.launch {
            store.setAppLanguageTag(tag)
            val locales = if (tag.isBlank()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun setUpdateNoticesEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setUpdateNoticesEnabled(enabled) }
    }

    fun setNsfwEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setNsfwEnabled(enabled) }
    }
}
