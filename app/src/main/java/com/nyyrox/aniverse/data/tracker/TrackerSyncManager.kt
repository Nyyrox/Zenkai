package com.nyyrox.aniverse.data.tracker

import android.util.Log
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.data.WatchlistItem
import com.nyyrox.aniverse.data.manga.MangaBookmarkItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object TrackerSyncManager {
    private const val TAG = "TrackerSyncManager"

    suspend fun pullFromTrackers(storage: StorageManager): TrackerSyncResult = withContext(Dispatchers.IO) {
        val aniListAcc = storage.getAniListAccount()
        val malAcc = storage.getMalAccount()

        var totalPulled = 0
        var updatedCount = 0
        val errors = mutableListOf<String>()

        val remoteItems = mutableListOf<WatchlistItem>()
        val remoteMangaItems = mutableListOf<MangaBookmarkItem>()

        // 1. Pull AniList (Anime + Manga)
        if (aniListAcc != null && (aniListAcc.accessToken.isNotBlank() || aniListAcc.userId > 0)) {
            try {
                val token = aniListAcc.accessToken.takeIf { it.isNotBlank() }
                val aniListItems = AniListTrackerClient.fetchUserAnimeList(aniListAcc.userId, token)
                remoteItems.addAll(aniListItems)
                totalPulled += aniListItems.size

                val aniListManga = runCatching {
                    AniListTrackerClient.fetchUserMangaList(aniListAcc.userId, token)
                }.getOrDefault(emptyList())
                remoteMangaItems.addAll(aniListManga)
                totalPulled += aniListManga.size

                storage.saveAniListAccount(aniListAcc.copy(lastSyncedAt = System.currentTimeMillis()))
            } catch (e: Exception) {
                Log.e(TAG, "Error pulling from AniList", e)
                errors.add("AniList: ${e.message ?: "Sync error"}")
            }
        }

        // 2. Pull MyAnimeList (Anime + Manga)
        if (malAcc != null && (malAcc.accessToken.isNotBlank() || malAcc.username.isNotBlank())) {
            try {
                val malItems = if (malAcc.accessToken.isNotBlank()) {
                    MalTrackerClient.fetchUserAnimeList(malAcc.accessToken)
                } else {
                    MalTrackerClient.fetchUserAnimeListByUsername(malAcc.username)
                }
                remoteItems.addAll(malItems)
                totalPulled += malItems.size

                val malManga = runCatching {
                    if (malAcc.accessToken.isNotBlank()) {
                        MalTrackerClient.fetchUserMangaList(malAcc.accessToken)
                    } else {
                        MalTrackerClient.fetchUserMangaListByUsername(malAcc.username)
                    }
                }.getOrDefault(emptyList())
                remoteMangaItems.addAll(malManga)
                totalPulled += malManga.size

                storage.saveMalAccount(malAcc.copy(lastSyncedAt = System.currentTimeMillis()))
            } catch (e: Exception) {
                Log.e(TAG, "Error pulling from MAL", e)
                errors.add("MAL: ${e.message ?: "Sync error"}")
            }
        }

        if (remoteItems.isEmpty() && remoteMangaItems.isEmpty()) {
            return@withContext TrackerSyncResult(totalPulled, updatedCount, errors)
        }

        // 3. Merge into local watchlist
        val localList = storage.getWatchlist().toMutableList()
        val localMap = localList.associateBy { it.animeId }.toMutableMap()

        for (remote in remoteItems) {
            val existing = localMap[remote.animeId]
            if (existing == null) {
                localMap[remote.animeId] = remote
                updatedCount++
            } else {
                val mergedProgress = maxOf(existing.progressEpisode, remote.progressEpisode)
                val mergedStatus = if (remote.updatedAt >= existing.updatedAt) remote.status else existing.status
                val mergedScore = remote.score ?: existing.score
                val mergedItem = existing.copy(
                    status = mergedStatus,
                    progressEpisode = mergedProgress,
                    score = mergedScore,
                    updatedAt = maxOf(existing.updatedAt, remote.updatedAt)
                )
                localMap[remote.animeId] = mergedItem
                if (mergedItem != existing) {
                    updatedCount++
                }
            }
        }

        val finalWatchlist = localMap.values.sortedByDescending { it.updatedAt }
        storage.saveWatchlist(finalWatchlist)

        // 4. Merge & deduplicate Manga bookmarks into local storage
        if (remoteMangaItems.isNotEmpty()) {
            val beforeCount = storage.getMangaBookmarks().size
            storage.mergeMangaBookmarksFromCloud(remoteMangaItems)
            val afterCount = storage.getMangaBookmarks().size
            updatedCount += (afterCount - beforeCount).coerceAtLeast(0)
        }

        storage.saveTrackerSettings(storage.getTrackerSettings().copy(lastFullSyncTimestamp = System.currentTimeMillis()))

        TrackerSyncResult(totalPulled, updatedCount, errors)
    }

    suspend fun pushWatchlistUpdate(
        storage: StorageManager,
        animeId: Int,
        malId: Int? = null,
        status: String,
        progress: Int,
        score: Double? = null
    ) = withContext(Dispatchers.IO) {
        val settings = storage.getTrackerSettings()
        if (!settings.isAutoSyncEnabled) return@withContext

        val aniListAcc = storage.getAniListAccount()
        if (aniListAcc != null && aniListAcc.accessToken.isNotBlank()) {
            try {
                AniListTrackerClient.saveMediaEntry(
                    mediaId = animeId,
                    status = status,
                    progress = progress,
                    score = score,
                    token = aniListAcc.accessToken
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed auto-push to AniList for anime $animeId", e)
            }
        }

        val malAcc = storage.getMalAccount()
        val targetMalId = malId ?: animeId
        if (malAcc != null && malAcc.accessToken.isNotBlank() && targetMalId > 0) {
            try {
                val scoreTen = score?.let { (it / 10.0).toInt().coerceIn(0, 10) }
                MalTrackerClient.updateAnimeStatus(
                    malId = targetMalId,
                    status = status,
                    progress = progress,
                    scoreTenScale = scoreTen,
                    accessToken = malAcc.accessToken
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed auto-push to MAL for anime $targetMalId", e)
            }
        }
    }

    suspend fun pushWatchlistDelete(
        storage: StorageManager,
        animeId: Int,
        malId: Int? = null
    ) = withContext(Dispatchers.IO) {
        val settings = storage.getTrackerSettings()
        if (!settings.isAutoSyncEnabled) return@withContext

        val aniListAcc = storage.getAniListAccount()
        if (aniListAcc != null && aniListAcc.accessToken.isNotBlank()) {
            try {
                AniListTrackerClient.deleteMediaEntry(animeId, aniListAcc.accessToken)
            } catch (e: Exception) {
                Log.e(TAG, "Failed delete from AniList for anime $animeId", e)
            }
        }

        val malAcc = storage.getMalAccount()
        val targetMalId = malId ?: animeId
        if (malAcc != null && malAcc.accessToken.isNotBlank() && targetMalId > 0) {
            try {
                MalTrackerClient.deleteAnimeStatus(targetMalId, malAcc.accessToken)
            } catch (e: Exception) {
                Log.e(TAG, "Failed delete from MAL for anime $targetMalId", e)
            }
        }
    }

    suspend fun pushMangaProgress(
        storage: StorageManager,
        mangaId: String,
        title: String,
        chaptersRead: Int,
        anilistId: Int? = null,
        status: String = "CURRENT"
    ) = withContext(Dispatchers.IO) {
        if (chaptersRead < 0) return@withContext
        val settings = storage.getTrackerSettings()
        if (!settings.isAutoSyncEnabled) return@withContext

        val malAcc = storage.getMalAccount()
        if (malAcc != null && malAcc.accessToken.isNotBlank()) {
            try {
                val parsedMalId = mangaId.removePrefix("mal_").toIntOrNull()?.takeIf { mangaId.startsWith("mal_") }
                    ?: title.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                        ?.let { MalTrackerClient.searchMangaId(it, malAcc.accessToken) }
                if (parsedMalId != null && parsedMalId > 0) {
                    MalTrackerClient.updateMangaStatus(
                        malId = parsedMalId,
                        status = status,
                        chaptersRead = chaptersRead,
                        accessToken = malAcc.accessToken
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed auto-push manga progress to MAL for $title ($mangaId)", e)
            }
        }

        val aniListAcc = storage.getAniListAccount()
        val targetAlId = anilistId
            ?: mangaId.removePrefix("al_").toIntOrNull()?.takeIf { mangaId.startsWith("al_") || mangaId.all { c -> c.isDigit() } }
        if (aniListAcc != null && aniListAcc.accessToken.isNotBlank() && targetAlId != null && targetAlId > 0) {
            try {
                AniListTrackerClient.saveMediaEntry(
                    mediaId = targetAlId,
                    status = status,
                    progress = chaptersRead,
                    token = aniListAcc.accessToken
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed auto-push manga progress to AniList for $targetAlId", e)
            }
        }
    }
}
