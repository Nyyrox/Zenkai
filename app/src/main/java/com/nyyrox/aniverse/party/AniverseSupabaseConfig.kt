package com.nyyrox.aniverse.party

import com.nyyrox.aniverse.data.supabase.SupabaseManager
import io.github.jan.supabase.auth.auth

object AniverseSupabaseConfig : SupabaseConfig {
    override val url: String get() = SupabaseManager.SUPABASE_URL
    override val anonKey: String get() = SupabaseManager.ANON_KEY
    override fun accessToken(): String? = try {
        SupabaseManager.client.auth.currentSessionOrNull()?.accessToken
    } catch (_: Exception) {
        null
    }
}
