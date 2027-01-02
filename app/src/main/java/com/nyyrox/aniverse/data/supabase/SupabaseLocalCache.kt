package com.nyyrox.aniverse.data.supabase

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Two-tier (L1 in-memory + L2 persistent disk) APK cache for Supabase responses.
 * Eliminates redundant REST polling, oversized `user_sync` / `profiles` re-downloads,
 * and repeated 404 requests for unconfigured optional tables.
 */
object SupabaseLocalCache {

    private const val PREFS_NAME = "zk_supabase_meta"
    private const val CACHE_DIR_NAME = "zk_sb_cache"

    const val TTL_PROFILE_SELF_MS = 15 * 60 * 1000L
    const val TTL_PROFILE_PUBLIC_MS = 60 * 60 * 1000L
    const val TTL_USER_SYNC_COOLDOWN_MS = 10 * 60 * 1000L
    const val TTL_NOTIFICATIONS_MS = 24 * 60 * 60 * 1000L
    const val TTL_LEADERBOARD_MS = 30 * 60 * 1000L
    const val TTL_DM_PARTNERS_MS = 10 * 60 * 1000L
    const val TTL_CONFIG_MS = 24 * 60 * 60 * 1000L
    const val TTL_MISSING_TABLE_MS = 24 * 60 * 60 * 1000L

    private data class MemEntry<T>(val value: T, val savedAtMs: Long)

    @Volatile
    private var appCtx: Context? = null
    private var metaPrefs: SharedPreferences? = null
    private var cacheDir: File? = null

    private val profilesMem = ConcurrentHashMap<String, MemEntry<CloudProfile>>()
    private val userSyncMem = ConcurrentHashMap<String, MemEntry<UserSyncRow>>()
    private val notifsMem = ConcurrentHashMap<String, MemEntry<List<AppNotification>>>()
    private val leaderboardMem = ConcurrentHashMap<String, MemEntry<List<CloudProfile>>>()
    private val dmPartnersMem = ConcurrentHashMap<String, MemEntry<List<CloudProfile>>>()
    private val dmMessagesMem = ConcurrentHashMap<String, MemEntry<List<CommunityMessage>>>()

    @Synchronized
    fun init(context: Context) {
        if (appCtx != null) return
        val ctx = context.applicationContext
        appCtx = ctx
        metaPrefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        cacheDir = File(ctx.filesDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun safeKey(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9._-]"), "_").take(120)

    private fun readDiskString(fileKey: String, maxAgeMs: Long): String? {
        val dir = cacheDir ?: return null
        val prefs = metaPrefs ?: return null
        val savedAt = prefs.getLong("ts_$fileKey", 0L)
        if (savedAt <= 0L || (System.currentTimeMillis() - savedAt) > maxAgeMs) return null
        val f = File(dir, "$fileKey.json")
        if (!f.exists()) return null
        return try {
            f.readText(Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun writeDiskString(fileKey: String, content: String) {
        val dir = cacheDir ?: return
        val prefs = metaPrefs ?: return
        try {
            File(dir, "$fileKey.json").writeText(content, Charsets.UTF_8)
            prefs.edit().putLong("ts_$fileKey", System.currentTimeMillis()).apply()
        } catch (_: Exception) {}
    }

    // ── Missing / 404 table negative cache ──

    fun isNegativeCached(tableKey: String, ttlMs: Long = TTL_MISSING_TABLE_MS): Boolean {
        val prefs = metaPrefs ?: return false
        val ts = prefs.getLong("neg_$tableKey", 0L)
        return ts > 0L && (System.currentTimeMillis() - ts) < ttlMs
    }

    fun markNegativeCached(tableKey: String) {
        metaPrefs?.edit()?.putLong("neg_$tableKey", System.currentTimeMillis())?.apply()
    }

    fun clearNegativeCache(tableKey: String) {
        metaPrefs?.edit()?.remove("neg_$tableKey")?.apply()
    }

    // ── Profile Cache ──

    fun getProfile(idOrHandle: String, maxAgeMs: Long = TTL_PROFILE_PUBLIC_MS): CloudProfile? {
        val key = safeKey(idOrHandle.trim().removePrefix("@"))
        if (key.isBlank()) return null
        val now = System.currentTimeMillis()
        profilesMem[key]?.let { entry ->
            if ((now - entry.savedAtMs) < maxAgeMs) return entry.value
        }
        val raw = readDiskString("prof_$key", maxAgeMs) ?: return null
        return try {
            val decoded = SupabaseManager.json.decodeFromString<CloudProfile>(raw)
            profilesMem[key] = MemEntry(decoded, now)
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun putProfile(profile: CloudProfile) {
        val now = System.currentTimeMillis()
        val idKey = profile.id.trim().takeIf { it.isNotBlank() }?.let { safeKey(it) }
        val handleKey = profile.username?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }?.let { safeKey(it) }
        val encoded = try {
            SupabaseManager.json.encodeToString(profile)
        } catch (_: Exception) {
            null
        }
        if (idKey != null) {
            profilesMem[idKey] = MemEntry(profile, now)
            if (encoded != null) writeDiskString("prof_$idKey", encoded)
        }
        if (handleKey != null) {
            profilesMem[handleKey] = MemEntry(profile, now)
            if (encoded != null) writeDiskString("prof_$handleKey", encoded)
        }
    }

    fun putProfiles(profiles: Collection<CloudProfile>) {
        profiles.forEach { putProfile(it) }
    }

    fun invalidateProfile(userId: String, username: String? = null) {
        val idKey = safeKey(userId)
        profilesMem.remove(idKey)
        metaPrefs?.edit()?.remove("ts_prof_$idKey")?.apply()
        username?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }?.let {
            val hk = safeKey(it)
            profilesMem.remove(hk)
            metaPrefs?.edit()?.remove("ts_prof_$hk")?.apply()
        }
    }

    // ── UserSync Cache (saves up to ~1.2 MB per skipped download) ──

    fun getFreshUserSync(userId: String, cooldownMs: Long = TTL_USER_SYNC_COOLDOWN_MS): UserSyncRow? {
        val key = safeKey(userId)
        if (key.isBlank()) return null
        val now = System.currentTimeMillis()
        userSyncMem[key]?.let { entry ->
            if ((now - entry.savedAtMs) < cooldownMs) return entry.value
        }
        val raw = readDiskString("usync_$key", cooldownMs) ?: return null
        return try {
            val decoded = SupabaseManager.json.decodeFromString<UserSyncRow>(raw)
            userSyncMem[key] = MemEntry(decoded, now)
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun getAnyUserSync(userId: String): UserSyncRow? {
        val key = safeKey(userId)
        if (key.isBlank()) return null
        userSyncMem[key]?.value?.let { return it }
        val raw = readDiskString("usync_$key", Long.MAX_VALUE / 2) ?: return null
        return try {
            val decoded = SupabaseManager.json.decodeFromString<UserSyncRow>(raw)
            userSyncMem[key] = MemEntry(decoded, System.currentTimeMillis())
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun getUserSyncUpdatedAt(userId: String): String? =
        metaPrefs?.getString("usync_upd_${safeKey(userId)}", null)

    fun touchUserSyncTimestamp(userId: String) {
        val key = safeKey(userId)
        userSyncMem[key]?.let { userSyncMem[key] = it.copy(savedAtMs = System.currentTimeMillis()) }
        metaPrefs?.edit()?.putLong("ts_usync_$key", System.currentTimeMillis())?.apply()
    }

    fun putUserSync(userId: String, row: UserSyncRow) {
        val key = safeKey(userId)
        if (key.isBlank()) return
        val now = System.currentTimeMillis()
        userSyncMem[key] = MemEntry(row, now)
        try {
            val encoded = SupabaseManager.json.encodeToString(row)
            writeDiskString("usync_$key", encoded)
            metaPrefs?.edit()?.apply {
                if (!row.updatedAt.isNullOrBlank()) {
                    putString("usync_upd_$key", row.updatedAt)
                }
            }?.apply()
        } catch (_: Exception) {}
    }

    fun invalidateUserSync(userId: String) {
        val key = safeKey(userId)
        userSyncMem.remove(key)
        metaPrefs?.edit()
            ?.remove("ts_usync_$key")
            ?.remove("usync_upd_$key")
            ?.apply()
    }

    // ── Notifications Cache ──

    fun getNotifications(userId: String, maxAgeMs: Long = TTL_NOTIFICATIONS_MS): List<AppNotification>? {
        val key = safeKey(userId)
        val now = System.currentTimeMillis()
        notifsMem[key]?.let { if ((now - it.savedAtMs) < maxAgeMs) return it.value }
        val raw = readDiskString("notifs_$key", maxAgeMs) ?: return null
        return try {
            val decoded = SupabaseManager.json.decodeFromString(ListSerializer(AppNotification.serializer()), raw)
            notifsMem[key] = MemEntry(decoded, now)
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun putNotifications(userId: String, list: List<AppNotification>) {
        val key = safeKey(userId)
        val now = System.currentTimeMillis()
        notifsMem[key] = MemEntry(list, now)
        try {
            writeDiskString("notifs_$key", SupabaseManager.json.encodeToString(ListSerializer(AppNotification.serializer()), list))
        } catch (_: Exception) {}
    }

    fun invalidateNotifications(userId: String) {
        val key = safeKey(userId)
        notifsMem.remove(key)
        metaPrefs?.edit()?.remove("ts_notifs_$key")?.apply()
    }

    // ── Leaderboard Cache ──

    fun getLeaderboard(cacheKey: String, maxAgeMs: Long = TTL_LEADERBOARD_MS): List<CloudProfile>? {
        val key = safeKey(cacheKey)
        val now = System.currentTimeMillis()
        leaderboardMem[key]?.let { if ((now - it.savedAtMs) < maxAgeMs) return it.value }
        val raw = readDiskString("lb_$key", maxAgeMs) ?: return null
        return try {
            val decoded = SupabaseManager.json.decodeFromString(ListSerializer(CloudProfile.serializer()), raw)
            leaderboardMem[key] = MemEntry(decoded, now)
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun putLeaderboard(cacheKey: String, list: List<CloudProfile>) {
        val key = safeKey(cacheKey)
        val now = System.currentTimeMillis()
        leaderboardMem[key] = MemEntry(list, now)
        try {
            writeDiskString("lb_$key", SupabaseManager.json.encodeToString(ListSerializer(CloudProfile.serializer()), list))
        } catch (_: Exception) {}
    }

    // ── Direct Messages & Partners Cache ──

    fun getDmPartners(userId: String, maxAgeMs: Long = TTL_DM_PARTNERS_MS): List<CloudProfile>? {
        val key = safeKey(userId)
        val now = System.currentTimeMillis()
        dmPartnersMem[key]?.let { if ((now - it.savedAtMs) < maxAgeMs) return it.value }
        return null
    }

    fun putDmPartners(userId: String, partners: List<CloudProfile>) {
        dmPartnersMem[safeKey(userId)] = MemEntry(partners, System.currentTimeMillis())
        putProfiles(partners)
    }

    fun getDirectMessages(convKey: String, maxAgeMs: Long = 30 * 60 * 1000L): List<CommunityMessage>? {
        val key = safeKey(convKey)
        val now = System.currentTimeMillis()
        dmMessagesMem[key]?.let { if ((now - it.savedAtMs) < maxAgeMs) return it.value }
        val raw = readDiskString("dm_$key", maxAgeMs) ?: return null
        return try {
            val decoded = SupabaseManager.json.decodeFromString(ListSerializer(CommunityMessage.serializer()), raw)
            dmMessagesMem[key] = MemEntry(decoded, now)
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun putDirectMessages(convKey: String, msgs: List<CommunityMessage>) {
        val key = safeKey(convKey)
        val trimmed = msgs.takeLast(120)
        dmMessagesMem[key] = MemEntry(trimmed, System.currentTimeMillis())
        try {
            writeDiskString("dm_$key", SupabaseManager.json.encodeToString(ListSerializer(CommunityMessage.serializer()), trimmed))
        } catch (_: Exception) {}
    }

    // ── Generic Raw JSON Cache (Community posts, Ranking JSON, etc.) ──

    fun getRawJson(key: String, maxAgeMs: Long): String? = readDiskString("raw_${safeKey(key)}", maxAgeMs)

    fun putRawJson(key: String, json: String) = writeDiskString("raw_${safeKey(key)}", json)

    fun clearAllUserCaches() {
        profilesMem.clear()
        userSyncMem.clear()
        notifsMem.clear()
        leaderboardMem.clear()
        dmPartnersMem.clear()
        dmMessagesMem.clear()
        val userPrefixes = listOf("profile_", "usersync_", "notifs_", "dmpartners_", "dm_")
        cacheDir?.listFiles()?.forEach { f ->
            if (userPrefixes.any { f.name.startsWith(it) }) {
                runCatching { f.delete() }
            }
        }
        metaPrefs?.let { prefs ->
            val ed = prefs.edit()
            prefs.all.keys.filter { k ->
                k.startsWith("ts_") && userPrefixes.any { k.removePrefix("ts_").startsWith(it) }
            }.forEach { ed.remove(it) }
            ed.apply()
        }
    }
}
