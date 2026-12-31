package com.nyyrox.aniverse.data.manga

import com.nyyrox.aniverse.data.MediaRelation

enum class MangaSource(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val badge: String? = null
) {
    WEEBCENTRAL("weebcentral", "WeebCentral", "https://weebcentral.com", "Classic"),
    DEMONIC_SCANS("demonicscans", "Demonic Scans", "https://demonicscans.org", "Action / Manhwa"),
    COMICK("comick", "ComicK", "https://comick.art", "Manhwa & Manga"),
    MANHUA("manhua", "Manhua", "https://comick.art", "Cultivation & Action"),
    ASURA("asura", "Asura Scans", "https://asuracomic.net", "Action / Regression"),
    MANGAFIRE("mangafire", "MangaFire", "https://mangafire.to", "Multi-Language"),
    MANGADEX("mangadex", "MangaDex", "https://mangadex.org", "Multilingual");

    companion object {
        fun fromId(id: String?): MangaSource {
            if (id.isNullOrBlank()) return WEEBCENTRAL
            if (id.equals("wc", ignoreCase = true) || id.equals("weeb", ignoreCase = true) || id.equals("webtoon", ignoreCase = true)) return WEEBCENTRAL
            if (id.equals("ds", ignoreCase = true) || id.equals("demonic", ignoreCase = true) || id.equals("demonicscans", ignoreCase = true)) return DEMONIC_SCANS
            if (id.equals("mh", ignoreCase = true)) return MANHUA
            if (id.equals("mf", ignoreCase = true) || id.equals("mangafire", ignoreCase = true)) return MANGAFIRE
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: WEEBCENTRAL
        }
    }
}

data class MangaCard(
    val id: String,
    val title: String,
    val poster: String? = null,
    val type: String? = "Manga",
    val chapter: String? = null,
    val updated: String? = null,
    val source: String = "anilist",
    val banner: String? = null,
    val rating: String? = null,
    val score: Double? = null,
    val genres: List<String> = emptyList(),
    val description: String? = null,
    val anilistId: Int? = null,
    val format: String? = null
)

data class MangaCharacter(
    val name: String,
    val role: String? = null,
    val image: String? = null
)

data class MatchedEdition(
    val id: String,
    val title: String,
    val chapterCount: Int? = null,
    val latestChapter: String? = null,
    val poster: String? = null
)

data class ServerShowItem(
    val id: String,
    val title: String,
    val poster: String?,
    val source: MangaSource,
    val score: Float = 1.0f,
    val chapterCount: Int? = null,
    val latestChapter: String? = null,
    val caption: String? = null,
    val rating: String? = null
)

data class AvailableSourceInfo(
    val source: MangaSource,
    val matchedId: String,
    val matchedTitle: String,
    val chapterCount: Int? = null,
    val latestChapter: String? = null,
    val editions: List<MatchedEdition> = emptyList()
)

data class MangaInfo(
    val id: String,
    val title: String,
    val altTitle: String? = null,
    val poster: String? = null,
    val description: String = "",
    val type: String? = "Manga",
    val status: String? = null,
    val rating: String? = null,
    val score: Double? = null,
    val genres: List<String> = emptyList(),
    val source: String = "anilist",
    val banner: String? = null,
    val anilistId: Int? = null,
    val totalChapters: Int? = null,
    val authors: List<String> = emptyList(),
    val characters: List<MangaCharacter> = emptyList(),
    val relatedAnimeId: Int? = null,
    val relatedAnimeTitle: String? = null,
    val relatedAnimeNextAiringEpisode: Int? = null,
    val relatedAnimeNextAiringTime: Long? = null,
    val availableSources: List<AvailableSourceInfo> = emptyList(),
    val relations: List<MediaRelation> = emptyList()
)

data class MangaChapter(
    val number: String,
    val title: String? = null,
    val chapterId: String,
    val releaseDate: String? = null,
    val url: String = "",
    val group: String? = null,
    val volume: String? = null,
    val source: String = "weebcentral"
)

data class MangaHome(
    val trending: List<MangaCard> = emptyList(),
    val popular: List<MangaCard> = emptyList(),
    val topRated: List<MangaCard> = emptyList(),
    val manhwa: List<MangaCard> = emptyList(),
    val latest: List<MangaCard> = emptyList(),
    val newRelease: List<MangaCard> = emptyList(),
    val genres: Map<String, List<MangaCard>> = emptyMap()
)

enum class MangaBookmarkType {
    SERIES,
    CHAPTER,
    PAGE
}

data class MangaBookmarkItem(
    val mangaId: String,
    val title: String,
    val poster: String? = null,
    val type: String? = "Manga",
    val bookmarkType: MangaBookmarkType = MangaBookmarkType.SERIES,
    val chapterId: String? = null,
    val chapterNumber: String? = null,
    val pageIndex: Int = 0,
    val pageCount: Int = 0,
    val latestChapter: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

data class MangaHistoryItem(
    val mangaId: String,
    val title: String,
    val poster: String? = null,
    val type: String? = "Manga",
    val chapterId: String,
    val chapterNumber: String,
    val chapterTitle: String? = null,
    val pageIndex: Int = 0,
    val pageCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class MangaReaderMode {
    VERTICAL_WEBTOON,
    HORIZONTAL_RTL,
    HORIZONTAL_LTR,
    HORIZONTAL_PAGED;

    val isPaged: Boolean get() = this == HORIZONTAL_RTL || this == HORIZONTAL_LTR || this == HORIZONTAL_PAGED
    val isRtl: Boolean get() = this == HORIZONTAL_RTL || this == HORIZONTAL_PAGED
}
