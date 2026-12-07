package com.nyyrox.aniverse.data.supabase

import android.content.Context
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SupabaseManager {
    val SUPABASE_URL: String
        get() = com.nyyrox.aniverse.BuildConfig.SUPABASE_URL.ifBlank { "https://placeholder.supabase.co" }
    val ANON_KEY: String
        get() = com.nyyrox.aniverse.BuildConfig.SUPABASE_ANON_KEY.ifBlank { "placeholder-anon-key" }

    @Volatile
    var appContext: Context? = null

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
        prettyPrint = false
    }

    class AndroidSessionManager : SessionManager {
        private var inMemorySession: UserSession? = null

        override suspend fun saveSession(session: UserSession) {
            inMemorySession = session
            val ctx = appContext
            if (ctx != null) {
                try {
                    val prefs = ctx.getSharedPreferences("aniverse_storage", Context.MODE_PRIVATE)
                    prefs.edit().putString("supabase_auth_session", json.encodeToString(session)).apply()
                } catch (e: Exception) {
                    android.util.Log.e("SupabaseManager", "saveSession error", e)
                }
            }
        }

        override suspend fun loadSession(): UserSession? {
            if (inMemorySession != null) return inMemorySession
            val ctx = appContext ?: return null
            return try {
                val prefs = ctx.getSharedPreferences("aniverse_storage", Context.MODE_PRIVATE)
                val raw = prefs.getString("supabase_auth_session", null) ?: return null
                val session = json.decodeFromString<UserSession>(raw)
                inMemorySession = session
                session
            } catch (e: Exception) {
                android.util.Log.e("SupabaseManager", "loadSession error", e)
                null
            }
        }

        override suspend fun deleteSession() {
            inMemorySession = null
            val ctx = appContext
            if (ctx != null) {
                try {
                    val prefs = ctx.getSharedPreferences("aniverse_storage", Context.MODE_PRIVATE)
                    prefs.edit().remove("supabase_auth_session").apply()
                } catch (e: Exception) {
                    android.util.Log.e("SupabaseManager", "deleteSession error", e)
                }
            }
        }
    }

    val client = createSupabaseClient(
        supabaseUrl = SUPABASE_URL,
        supabaseKey = ANON_KEY
    ) {
        defaultSerializer = KotlinXSerializer(json)
        install(Auth) {
            flowType = FlowType.PKCE
            scheme = "aniverse"
            host = "login-callback"
            sessionManager = AndroidSessionManager()
        }
        install(Postgrest)
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        SupabaseLocalCache.init(context)
    }
}
