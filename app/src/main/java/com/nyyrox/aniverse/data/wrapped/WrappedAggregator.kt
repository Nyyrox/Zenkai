package com.nyyrox.aniverse.data.wrapped

import android.content.Context
import com.nyyrox.aniverse.data.LevelAndStreakSystem
import com.nyyrox.aniverse.data.StorageManager
import com.nyyrox.aniverse.data.community.BadgeAndAchievementRepository
import com.nyyrox.aniverse.data.economy.WalletRepository
import com.nyyrox.aniverse.data.movie.MovieBoxResolver
import com.nyyrox.aniverse.data.ranking.RankingRepository
import com.nyyrox.aniverse.data.supabase.SupabaseRepository
import com.nyyrox.aniverse.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object WrappedAggregator {

    private const val MUSIC_PREFS = "zenkai_music_prefs"

    suspend fun buildSnapshot(
        context: Context,
        vm: MainViewModel
    ): WrappedSnapshot = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val profile = vm.userProfile
        val userId = profile.id?.takeIf { it.isNotBlank() }
        val isGuest = userId == null

        // Load Shorts history if not yet loaded
        val shortsList = runCatching { MovieBoxResolver.loadShortsHistory(appCtx) }
            .getOrDefault(MovieBoxResolver.shortsHistory)

        // Fetch server data in parallel with graceful timeouts
        val (cloudProfile, leaderboard, badgeCol) = coroutineScope {
            val profDef = async {
                if (userId != null) withTimeoutOrNull(4000L) {
                    runCatching { SupabaseRepository().getProfile(userId, forceRefresh = false) }.getOrNull()
                } else null
            }
            val lbDef = async {
                withTimeoutOrNull(4000L) {
                    runCatching { RankingRepository.fetchLeaderboard(forceRefresh = false) }.getOrNull()
                }
            }
            val badgeDef = async {
                if (userId != null) withTimeoutOrNull(4000L) {
                    runCatching {
                        val token = SupabaseRepository().getValidAuthToken(false).orEmpty()
                        if (token.isNotBlank()) {
                            BadgeAndAchievementRepository.fetchCollectionAndAchievements(appCtx, token, userId)
                        } else null
                    }.getOrNull()
                } else null
            }
            Triple(profDef.await(), lbDef.await(), badgeDef.await())
        }

        // Profile identity
        val displayName = cloudProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: profile.displayName.ifBlank { "Guest" }
        val username = cloudProfile?.username?.takeIf { it.isNotBlank() }
            ?: profile.username.ifBlank { displayName.lowercase(Locale.US).replace(" ", "") }
        val avatarUrl = cloudProfile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: profile.avatarUrl
        val createdIso = cloudProfile?.createdAt
        val memberSinceLabel = formatMemberSince(createdIso)
        val isOg = BadgeAndAchievementRepository.isEligibleForFirstMonthOg(createdIso)

        // Time spent
        val allTime = vm.timeSpentRecord.allTime
        val totalSec = allTime.totalSeconds
        val mediumPairs = listOf(
            "Anime" to allTime.animeSeconds,
            "Movies & TV" to allTime.moviesSeconds,
            "Manga" to allTime.mangaSeconds,
            "Novels" to allTime.novelSeconds,
            "Exploring" to allTime.appSeconds
        ).filter { it.second > 0L }.sortedByDescending { it.second }

        val denom = totalSec.coerceAtLeast(1L).toFloat()
        val shares = mediumPairs.map { (label, sec) ->
            WrappedMediumShare(label, sec, (sec.toFloat() / denom).coerceIn(0f, 1f))
        }
        val mediaOnlyPairs = listOf(
            "Anime" to allTime.animeSeconds,
            "Movies & TV" to allTime.moviesSeconds,
            "Manga" to allTime.mangaSeconds,
            "Novels" to allTime.novelSeconds
        ).filter { it.second > 0L }.sortedByDescending { it.second }
        val mediaTotal = mediaOnlyPairs.sumOf { it.second }.coerceAtLeast(1L).toFloat()
        val mediaOnlyShares = mediaOnlyPairs.map { (label, sec) ->
            WrappedMediumShare(label, sec, (sec.toFloat() / mediaTotal).coerceIn(0f, 1f))
        }
        val primaryMedium = mediaOnlyShares.firstOrNull()?.label
            ?: shares.firstOrNull()?.label
            ?: "Anime"
        val primaryMediumTitle = when (primaryMedium) {
            "Anime" -> "Anime Purist"
            "Movies & TV" -> "Cinema Director"
            "Manga" -> "Panel Collector"
            "Novels" -> "Midnight Reader"
            "Exploring" -> "Multiverse Explorer"
            else -> "Multiverse Explorer"
        }
        val totalHours = totalSec / 3600.0
        val movieEq = (totalHours / 2.0).toInt()
        val timeComparison = when {
            totalHours >= 24 -> "Equal to ${"%.1f".format(totalHours / 24.0)} full days non-stop"
            movieEq >= 2 -> "Equal to roughly $movieEq full-length films"
            totalHours >= 1 -> "That's ${(totalSec / 60L)} focused minutes in Zenkai"
            else -> "Just getting started — keep exploring"
        }

        // Anime
        val history = vm.history
        val watchlist = vm.watchlist
        val episodesSum = history.sumOf { it.lastEpisode.coerceAtLeast(0) }
        val completedCount = watchlist.count { it.status.equals("completed", true) }
        val watchingCount = watchlist.count { it.status.equals("watching", true) }
        val planningCount = watchlist.count { it.status.equals("plan_to_watch", true) || it.status.equals("planning", true) }
        val topAnime = history.maxByOrNull { it.lastEpisode }
            ?: watchlist.firstOrNull()?.let { null }
        val topAnimeTitle = topAnime?.displayTitle
            ?: profile.favoriteAnime.takeIf { it.isNotBlank() }
            ?: watchlist.firstOrNull()?.title.orEmpty()
        val topAnimeCover = topAnime?.cover?.ifBlank { topAnime.banner.orEmpty() }
            ?: watchlist.firstOrNull()?.cover.orEmpty()
        val topAnimeEps = topAnime?.lastEpisode ?: 0

        // Genre DNA (watchlist + shorts + user interests)
        val genreCounts = linkedMapOf<String, Int>()
        watchlist.forEach { w ->
            val boost = if (w.status.equals("completed", true) || w.status.equals("watching", true)) 2 else 1
            w.genres.forEach { g ->
                val clean = g.trim()
                if (clean.isNotBlank()) genreCounts[clean] = (genreCounts[clean] ?: 0) + boost
            }
        }
        shortsList.forEach { s ->
            s.genre.split(",").forEach { g ->
                val clean = g.trim()
                if (clean.isNotBlank()) genreCounts[clean] = (genreCounts[clean] ?: 0) + 1
            }
        }
        if (genreCounts.isEmpty()) {
            StorageManager(appCtx).getUserInterests().forEach { g ->
                val clean = g.trim()
                if (clean.isNotBlank()) genreCounts[clean] = 1
            }
        }
        val topGenreEntries = genreCounts.entries.sortedByDescending { it.value }.take(5)
        val gTotal = topGenreEntries.sumOf { it.value }.coerceAtLeast(1)
        val topGenres = topGenreEntries.map { (name, w) ->
            WrappedGenreItem(name, w, ((w.toFloat() / gTotal.toFloat()) * 100f).toInt().coerceAtLeast(1))
        }

        // Movies, Series & Shorts
        val movieHist = vm.movieHistory
        val moviesOnly = movieHist.filter { it.type.equals("movie", true) }
        val seriesOnly = movieHist.filter { !it.type.equals("movie", true) }
        val topMovie = movieHist.maxByOrNull { it.timestamp }
        val topShort = shortsList.maxByOrNull { it.episodeNumber }
        val shortsEpsSum = shortsList.sumOf { it.episodeNumber.coerceAtLeast(0) }

        // Reading
        val mangaHist = vm.mangaHistory
        val mangaBm = vm.mangaBookmarks
        val novelHist = vm.novelHistoryList
        val topManga = mangaHist.firstOrNull()
        val topNovel = novelHist.firstOrNull()

        // Music from zenkai_music_prefs
        val musicSummary = readMusicSummary(appCtx)

        // Level & Streak
        val totalXp = maxOf(cloudProfile?.totalXp ?: 0L, profile.exp)
        val level = LevelAndStreakSystem.calculateLevel(totalXp)
        val rankTitle = LevelAndStreakSystem.getDefaultOtakuRank(level)
        val curStreak = maxOf(cloudProfile?.streakCount ?: 0, profile.streakCount)
        val longStreak = maxOf(cloudProfile?.longestStreak ?: 0, profile.longestStreak, curStreak)
        val unlockedTags = LevelAndStreakSystem.getUnlockedTags(level, longStreak)
        val highestTag = unlockedTags.lastOrNull()?.title ?: "Novice Otaku"

        // Leaderboard rank
        var lbRank: Int? = null
        val lbSize = leaderboard?.size ?: 0
        if (userId != null && !leaderboard.isNullOrEmpty()) {
            val idx = leaderboard.indexOfFirst { it.id == userId }
            if (idx >= 0) lbRank = idx + 1
        }

        // Badges & Achievements
        val ownedBadges = badgeCol?.badges?.filter { it.owned }.orEmpty()
        val rarityOrder = mapOf("mythic" to 5, "legendary" to 4, "epic" to 3, "rare" to 2, "common" to 1)
        val rarestBadge = ownedBadges.maxByOrNull { rarityOrder[it.rarity.lowercase(Locale.US)] ?: 0 }?.name.orEmpty()
        val achievements = badgeCol?.achievements.orEmpty()
        val claimedAch = achievements.count { it.status.equals("claimed", true) }

        // Wallet
        val coins = runCatching { WalletRepository.getCachedBalance(appCtx) }.getOrDefault(0)

        // Persona
        val topGenreName = topGenres.firstOrNull()?.name ?: "Action"
        val (personaTitle, personaSub) = computePersona(
            primaryMedium = primaryMedium,
            topGenre = topGenreName,
            longestStreak = longStreak,
            isOg = isOg,
            musicFavorites = musicSummary.favoritesCount,
            completedCount = completedCount,
            topAnime = topAnimeTitle
        )

        WrappedSnapshot(
            year = year,
            displayName = displayName,
            username = username,
            avatarUrl = avatarUrl,
            memberSinceLabel = memberSinceLabel,
            isOgMember = isOg,
            isGuest = isGuest,
            totalSeconds = totalSec,
            animeSeconds = allTime.animeSeconds,
            moviesSeconds = allTime.moviesSeconds,
            mangaSeconds = allTime.mangaSeconds,
            novelSeconds = allTime.novelSeconds,
            appSeconds = allTime.appSeconds,
            mediumShares = shares,
            mediaOnlyShares = mediaOnlyShares,
            primaryMedium = primaryMedium,
            primaryMediumTitle = primaryMediumTitle,
            timeComparison = timeComparison,
            animeTitlesWatched = history.size,
            animeEpisodesWatched = episodesSum,
            watchlistTotal = watchlist.size,
            watchlistCompleted = completedCount,
            watchlistWatching = watchingCount,
            watchlistPlanning = planningCount,
            topAnimeTitle = topAnimeTitle,
            topAnimeCover = topAnimeCover,
            topAnimeEpisodes = topAnimeEps,
            topGenres = topGenres,
            moviesWatchedCount = moviesOnly.size,
            seriesWatchedCount = seriesOnly.size,
            topMovieTitle = topMovie?.title.orEmpty(),
            topMoviePoster = topMovie?.posterUrl.orEmpty(),
            shortsStartedCount = shortsList.size,
            shortsTopTitle = topShort?.title.orEmpty(),
            shortsTopPoster = topShort?.posterUrl.orEmpty(),
            shortsEpisodesSum = shortsEpsSum,
            mangaReadCount = mangaHist.size,
            mangaBookmarksCount = mangaBm.size,
            novelReadCount = novelHist.size,
            topMangaTitle = topManga?.title.orEmpty(),
            topMangaCover = topManga?.poster.orEmpty(),
            topNovelTitle = topNovel?.title.orEmpty(),
            topNovelCover = topNovel?.cover.orEmpty(),
            music = musicSummary,
            level = level,
            totalXp = totalXp,
            rankTitle = rankTitle,
            currentStreak = curStreak,
            longestStreak = longStreak,
            unlockedTagCount = unlockedTags.size,
            highestTagTitle = highestTag,
            leaderboardRank = lbRank,
            leaderboardSize = lbSize,
            ownedBadgesCount = ownedBadges.size,
            claimedAchievementsCount = claimedAch,
            totalAchievementsCount = achievements.size,
            rarestBadgeName = rarestBadge,
            coinBalance = coins,
            personaTitle = personaTitle,
            personaSubtitle = personaSub
        )
    }

    fun buildSlides(s: WrappedSnapshot): List<WrappedSlideType> {
        val slides = mutableListOf(WrappedSlideType.INTRO)
        if (s.totalSeconds > 0L) slides.add(WrappedSlideType.TOTAL_TIME)
        if (s.mediaOnlyShares.isNotEmpty() || s.totalSeconds > 0L) slides.add(WrappedSlideType.TOP_MEDIUM)
        if (s.animeTitlesWatched > 0 || s.watchlistTotal > 0 || s.topAnimeTitle.isNotBlank()) {
            slides.add(WrappedSlideType.ANIME)
        }
        if (s.topGenres.size >= 2) slides.add(WrappedSlideType.GENRES)
        if (s.moviesWatchedCount > 0 || s.seriesWatchedCount > 0 || s.shortsStartedCount > 0) {
            slides.add(WrappedSlideType.MOVIES_SHORTS)
        }
        if ((s.mangaSeconds + s.novelSeconds) > 0L) {
            slides.add(WrappedSlideType.READING)
        }
        if (s.music.hasData) slides.add(WrappedSlideType.MUSIC)
        slides.add(WrappedSlideType.ASCENSION)
        if (s.leaderboardRank != null || s.ownedBadgesCount > 0 || s.coinBalance > 0) {
            slides.add(WrappedSlideType.COMMUNITY)
        }
        slides.add(WrappedSlideType.PERSONA)
        slides.add(WrappedSlideType.SUMMARY)
        return slides
    }

    private fun readMusicSummary(context: Context): WrappedMusicSummary {
        val prefs = context.getSharedPreferences(MUSIC_PREFS, Context.MODE_PRIVATE)
        val quality = prefs.getString("audio_quality", "AUTO").orEmpty().ifBlank { "AUTO" }
        var topArtist = ""
        var topCount = 0
        var totalPlays = 0
        runCatching {
            val raw = prefs.getString("artist_counts_json", null)
            if (!raw.isNullOrBlank()) {
                val obj = JSONObject(raw)
                for (k in obj.keys()) {
                    val c = obj.optInt(k, 0)
                    totalPlays += c
                    if (c > topCount) {
                        topCount = c
                        topArtist = k
                    }
                }
            }
        }
        val favArr = runCatching { JSONArray(prefs.getString("favorite_songs_json", "[]") ?: "[]") }.getOrNull()
        val recArr = runCatching { JSONArray(prefs.getString("recent_songs_json", "[]") ?: "[]") }.getOrNull()
        val plArr = runCatching { JSONArray(prefs.getString("playlists_json", "[]") ?: "[]") }.getOrNull()
        val titles = mutableListOf<String>()
        val arts = mutableListOf<String>()
        val src = if ((favArr?.length() ?: 0) > 0) favArr else recArr
        if (src != null) {
            for (i in 0 until minOf(3, src.length())) {
                val o = src.optJSONObject(i) ?: continue
                val t = o.optString("title")
                val a = o.optString("thumbnail")
                if (t.isNotBlank()) titles.add(t)
                if (a.isNotBlank()) arts.add(a)
            }
        }
        val songsPlayed = if (totalPlays > 0) totalPlays else (recArr?.length() ?: 0)
        return WrappedMusicSummary(
            topArtist = topArtist,
            topArtistPlays = topCount,
            totalPlaysLogged = songsPlayed,
            favoritesCount = favArr?.length() ?: 0,
            playlistsCount = plArr?.length() ?: 0,
            recentCount = recArr?.length() ?: 0,
            preferredQuality = quality.replace("_", " "),
            topTrackTitles = titles,
            topTrackArtUrls = arts
        )
    }

    private fun computePersona(
        primaryMedium: String,
        topGenre: String,
        longestStreak: Int,
        isOg: Boolean,
        musicFavorites: Int,
        completedCount: Int,
        topAnime: String
    ): Pair<String, String> {
        val title = when {
            isOg && longestStreak >= 7 -> "Day-One Legend"
            longestStreak >= 30 -> "Inferno Streaker"
            primaryMedium == "Anime" && topAnime.isNotBlank() -> "Main Character"
            primaryMedium == "Movies & TV" -> "Cinema Director"
            primaryMedium == "Manga" || primaryMedium == "Novels" -> "Quiet Archivist"
            musicFavorites >= 15 -> "OST Connoisseur"
            completedCount >= 10 -> "Series Completionist"
            else -> "$topGenre Tactician"
        }
        val anchor = if (topAnime.isNotBlank()) "$topAnime and $topGenre" else topGenre
        val sub = "Defined by $anchor, a ${longestStreak.coerceAtLeast(1)}-day streak, and relentless curiosity."
        return title to sub
    }

    private fun formatMemberSince(iso: String?): String {
        val clean = iso?.trim()?.take(10) ?: return "Zenkai Member"
        return runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(clean) ?: return "Zenkai Member"
            "Since " + SimpleDateFormat("MMM yyyy", Locale.US).format(parsed)
        }.getOrDefault("Zenkai Member")
    }
}
