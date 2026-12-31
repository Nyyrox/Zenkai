package com.nyyrox.aniverse.data.character

enum class InfoOriginTag(val label: String) {
    CANON("Canon"),
    AI_ANALYZED("AI-Estimated"),
    FAN_INTERPRETATION("Fan / Theory"),
    DISPUTED("Disputed / Unknown")
}

data class BioSegment(
    val text: String,
    val isSpoiler: Boolean = false
)

data class CharacterSummary(
    val id: Int,
    val malId: Int? = null,
    val name: String,
    val nativeName: String? = null,
    val imageUrl: String?,
    val favourites: Int = 0,
    val gender: String? = null,
    val primaryAnime: String? = null,
    val primaryAnimeId: Int? = null,
    val primaryMediaType: String? = null,
    val role: String? = null
)

data class PowerStatAxis(
    val key: String,
    val label: String,
    val value: Int?, // 0..100, null = Unknown
    val origin: InfoOriginTag = InfoOriginTag.AI_ANALYZED,
    val note: String = ""
)

data class PowerStatsProfile(
    val tierLabel: String = "Unknown",
    val overallScore: Int? = null,
    val axes: List<PowerStatAxis> = emptyList(),
    val origin: InfoOriginTag = InfoOriginTag.AI_ANALYZED,
    val disclaimer: String = "Power metrics are AI-analyzed estimates unless explicitly stated in official databooks."
)

data class TransformationStage(
    val name: String,
    val description: String,
    val debut: String? = null,
    val multiplierOrTier: String? = null,
    val origin: InfoOriginTag = InfoOriginTag.CANON,
    val isSpoiler: Boolean = false
)

data class AbilityEntry(
    val name: String,
    val category: String, // Offensive, Defensive, Support, Hax, Passive
    val description: String,
    val origin: InfoOriginTag = InfoOriginTag.CANON,
    val isSpoiler: Boolean = false
)

data class PsychologyProfile(
    val archetype: String = "Unknown",
    val mbti: String = "Unknown",
    val alignment: String = "Unknown",
    val coreMotivation: String = "Unknown",
    val strengths: List<String> = emptyList(),
    val flaws: List<String> = emptyList(),
    val analysisSummary: String = "",
    val origin: InfoOriginTag = InfoOriginTag.AI_ANALYZED
)

data class RelationshipNode(
    val characterId: Int? = null,
    val name: String,
    val imageUrl: String? = null,
    val relationType: String, // Family, Ally, Rival, Mentor, Enemy, Organization
    val organization: String? = null,
    val note: String = "",
    val origin: InfoOriginTag = InfoOriginTag.CANON,
    val isSpoiler: Boolean = false
)

data class TimelineEvent(
    val eraOrArc: String,
    val title: String,
    val summary: String,
    val mediaRef: String? = null,
    val isSpoiler: Boolean = false,
    val origin: InfoOriginTag = InfoOriginTag.CANON
)

data class AppearanceRecord(
    val mediaId: Int,
    val title: String,
    val type: String, // ANIME / MANGA
    val format: String?,
    val role: String?, // MAIN / SUPPORTING / BACKGROUND
    val coverUrl: String?,
    val year: Int?,
    val score: Int?,
    val episodesOrChapters: Int?
)

data class AnimeVsMangaDiff(
    val topic: String,
    val animeVersion: String,
    val mangaVersion: String,
    val isSpoiler: Boolean = false,
    val origin: InfoOriginTag = InfoOriginTag.CANON
)

data class VoiceActorEntry(
    val staffId: Int,
    val name: String,
    val language: String,
    val imageUrl: String?,
    val siteUrl: String? = null
)

data class QuoteEntry(
    val quote: String,
    val context: String? = null,
    val origin: InfoOriginTag = InfoOriginTag.CANON
)

data class SecretFact(
    val title: String,
    val detail: String,
    val sourceRef: String = "AniList / MAL",
    val isSpoiler: Boolean = false,
    val origin: InfoOriginTag = InfoOriginTag.CANON
)

data class TriviaQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class UniverseConnection(
    val mediaId: Int,
    val title: String,
    val relationType: String,
    val format: String?,
    val coverUrl: String?
)

data class CharacterDossier(
    val id: Int,
    val malId: Int? = null,
    val name: String,
    val nativeName: String? = null,
    val alternatives: List<String> = emptyList(),
    val spoilerAlternatives: List<String> = emptyList(),
    val imageUrl: String?,
    val bannerUrl: String? = null,
    val gender: String? = null,
    val age: String? = null,
    val dateOfBirth: String? = null,
    val bloodType: String? = null,
    val favourites: Int = 0,
    val siteUrl: String? = null,
    val bioSegments: List<BioSegment> = emptyList(),
    val sourceReferences: List<String> = emptyList(),
    val appearances: List<AppearanceRecord> = emptyList(),
    val voiceActors: List<VoiceActorEntry> = emptyList(),
    val galleryUrls: List<String> = emptyList(),
    val coCharacters: List<RelationshipNode> = emptyList(),
    val universeConnections: List<UniverseConnection> = emptyList(),
    val powerStats: PowerStatsProfile = PowerStatsProfile(),
    val transformations: List<TransformationStage> = emptyList(),
    val abilities: List<AbilityEntry> = emptyList(),
    val psychology: PsychologyProfile = PsychologyProfile(),
    val relationships: List<RelationshipNode> = emptyList(),
    val timeline: List<TimelineEvent> = emptyList(),
    val animeVsMangaDiffs: List<AnimeVsMangaDiff> = emptyList(),
    val quotes: List<QuoteEntry> = emptyList(),
    val hiddenFacts: List<SecretFact> = emptyList(),
    val quiz: List<TriviaQuestion> = emptyList(),
    val recommendedPeers: List<CharacterSummary> = emptyList(),
    val totalAppearancesCount: Int = 0,
    val aiEnriched: Boolean = false
)

data class BattleRound(
    val roundNumber: Int,
    val attackerSlot: String, // "A" or "B"
    val attackName: String,
    val damageA: Int,
    val damageB: Int,
    val hpAfterA: Int,
    val hpAfterB: Int,
    val note: String = ""
)

data class BattleSimulationResult(
    val hasStats: Boolean = true,
    val winnerSlot: String? = null, // "A", "B", "DRAW", or null
    val winnerName: String = "",
    val winProbabilityA: Int? = null, // null when !hasStats
    val scoreA: Float? = null,
    val scoreB: Float? = null,
    val isTooCloseToCall: Boolean = false,
    val difficulty: String = "Clear",
    val summary: String = "",
    val keyFactors: List<String> = emptyList(),
    val howLoserCouldWin: String = "",
    val counters: List<String> = emptyList(),
    val rounds: List<BattleRound> = emptyList(),
    val sources: List<String> = emptyList(),
    val hasEstimatedStats: Boolean = false,
    val origin: InfoOriginTag = InfoOriginTag.AI_ANALYZED
)
