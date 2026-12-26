package com.nyyrox.aniverse.data.ascension

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.nyyrox.aniverse.ui.theme.BangersFontFamily
import com.nyyrox.aniverse.ui.theme.BebasNeueFontFamily
import com.nyyrox.aniverse.ui.theme.CaveatFontFamily
import com.nyyrox.aniverse.ui.theme.ChakraPetchFontFamily
import com.nyyrox.aniverse.ui.theme.CinzelFontFamily
import com.nyyrox.aniverse.ui.theme.DelaGothicFontFamily
import com.nyyrox.aniverse.ui.theme.JetBrainsMonoFontFamily
import com.nyyrox.aniverse.ui.theme.KaushanFontFamily
import com.nyyrox.aniverse.ui.theme.LacquerFontFamily
import com.nyyrox.aniverse.ui.theme.MainAppFontFamily
import com.nyyrox.aniverse.ui.theme.NosiferFontFamily
import com.nyyrox.aniverse.ui.theme.OrbitronFontFamily
import com.nyyrox.aniverse.ui.theme.OutfitFontFamily
import com.nyyrox.aniverse.ui.theme.PermanentMarkerFontFamily
import com.nyyrox.aniverse.ui.theme.PlayfairFontFamily
import com.nyyrox.aniverse.ui.theme.PressStartFontFamily
import com.nyyrox.aniverse.ui.theme.RampartOneFontFamily
import com.nyyrox.aniverse.ui.theme.ReggaeOneFontFamily
import com.nyyrox.aniverse.ui.theme.RighteousFontFamily
import com.nyyrox.aniverse.ui.theme.RubikGlitchFontFamily
import com.nyyrox.aniverse.ui.theme.RussoOneFontFamily
import com.nyyrox.aniverse.ui.theme.ShojumaruFontFamily
import com.nyyrox.aniverse.ui.theme.SilkscreenFontFamily
import com.nyyrox.aniverse.ui.theme.SyneFontFamily
import com.nyyrox.aniverse.ui.theme.UnboundedFontFamily

// ============================================================================
// HUNTER RANKS & PROGRESSION
// ============================================================================

enum class HunterRankTier { E, D, C, B, A, S, SS }

data class RankInfo(
    val tier: HunterRankTier,
    val name: String,
    val title: String,
    val minLevel: Int,
    val maxLevel: Int,
    val color: Color,
    val glowColor: Color,
    val borderColor: Color,
    val badgeIcon: String,
    val description: String
)

val HUNTER_RANKS: Map<HunterRankTier, RankInfo> = mapOf(
    HunterRankTier.E to RankInfo(
        tier = HunterRankTier.E,
        name = "E-Rank",
        title = "Otaku",
        minLevel = 1,
        maxLevel = 4,
        color = Color(0xFF94A3B8),
        glowColor = Color(0x6694A3B8),
        borderColor = Color(0xFF475569),
        badgeIcon = "🗡️",
        description = "Awakened with latent energy. Embarking on the Hunter journey."
    ),
    HunterRankTier.D to RankInfo(
        tier = HunterRankTier.D,
        name = "D-Rank",
        title = "Novice Otaku",
        minLevel = 5,
        maxLevel = 9,
        color = Color(0xFF38BDF8),
        glowColor = Color(0x8038BDF8),
        borderColor = Color(0xFF0284C7),
        badgeIcon = "⚡",
        description = "Surpassed basic human limits. Capable of clearing low-rank dungeons."
    ),
    HunterRankTier.C to RankInfo(
        tier = HunterRankTier.C,
        name = "C-Rank",
        title = "Experienced Hunter",
        minLevel = 10,
        maxLevel = 19,
        color = Color(0xFF4ADE80),
        glowColor = Color(0x804ADE80),
        borderColor = Color(0xFF16A34A),
        badgeIcon = "⚔️",
        description = "Battlefield seasoned. Trusted with hazardous raid operations."
    ),
    HunterRankTier.B to RankInfo(
        tier = HunterRankTier.B,
        name = "B-Rank",
        title = "Elite Hunter",
        minLevel = 20,
        maxLevel = 29,
        color = Color(0xFFA855F7),
        glowColor = Color(0x99A855F7),
        borderColor = Color(0xFF7E22CE),
        badgeIcon = "🔮",
        description = "Formidable strike squad commander with immense mana density."
    ),
    HunterRankTier.A to RankInfo(
        tier = HunterRankTier.A,
        name = "A-Rank",
        title = "Advanced Hunter",
        minLevel = 30,
        maxLevel = 39,
        color = Color(0xFFF59E0B),
        glowColor = Color(0x99F59E0B),
        borderColor = Color(0xFFD97706),
        badgeIcon = "🔥",
        description = "National-level talent. Capable of soloing Red Gates."
    ),
    HunterRankTier.S to RankInfo(
        tier = HunterRankTier.S,
        name = "S-Rank",
        title = "Master Hunter",
        minLevel = 40,
        maxLevel = 49,
        color = Color(0xFFEF4444),
        glowColor = Color(0xB3EF4444),
        borderColor = Color(0xFFB91C1C),
        badgeIcon = "👑",
        description = "Living natural calamity. Supreme guild leader status."
    ),
    HunterRankTier.SS to RankInfo(
        tier = HunterRankTier.SS,
        name = "SS-Rank",
        title = "Shadow Monarch",
        minLevel = 50,
        maxLevel = 999,
        color = Color(0xFF00F0FF),
        glowColor = Color(0xD900F0FF),
        borderColor = Color(0xFF0891B2),
        badgeIcon = "🌌",
        description = "Transcended mortality. Ruler of the Shadow Realm and Sovereign of Souls."
    )
)

fun getHunterRank(level: Int): RankInfo {
    return when {
        level >= 50 -> HUNTER_RANKS.getValue(HunterRankTier.SS)
        level >= 40 -> HUNTER_RANKS.getValue(HunterRankTier.S)
        level >= 30 -> HUNTER_RANKS.getValue(HunterRankTier.A)
        level >= 20 -> HUNTER_RANKS.getValue(HunterRankTier.B)
        level >= 10 -> HUNTER_RANKS.getValue(HunterRankTier.C)
        level >= 5 -> HUNTER_RANKS.getValue(HunterRankTier.D)
        else -> HUNTER_RANKS.getValue(HunterRankTier.E)
    }
}

// ============================================================================
// LEVELING MATHEMATICS
// ============================================================================

fun xpNeededForNextLevel(level: Int): Long {
    if (level <= 0) return 100L
    val base = 100L + 50L * (level - 1)
    val mid = if (level > 10) 15L * (level - 10).toLong() * (level - 10).toLong() else 0L
    val high = if (level > 30) 35L * (level - 30).toLong() * (level - 30).toLong() else 0L
    val end = if (level > 60) 80L * (level - 60).toLong() * (level - 60).toLong() else 0L
    return base + mid + high + end
}

fun totalXpForLevel(targetLevel: Int): Long {
    if (targetLevel <= 1) return 0L
    var total = 0L
    for (l in 1 until targetLevel) {
        total += xpNeededForNextLevel(l)
    }
    return total
}

fun calculateLevelFromXp(totalXp: Long): Int {
    if (totalXp <= 0L) return 1
    var level = 1
    var accumulated = 0L
    while (true) {
        val needed = xpNeededForNextLevel(level)
        if (accumulated + needed > totalXp) break
        accumulated += needed
        level++
    }
    return level
}

data class LevelProgress(
    val level: Int,
    val totalXp: Long,
    val currentLevelBaseXp: Long,
    val nextLevelBaseXp: Long,
    val xpIntoCurrentLevel: Long,
    val xpNeededForThisLevel: Long,
    val percent: Int
) {
    val xpRemaining: Long
        get() = (xpNeededForThisLevel - xpIntoCurrentLevel).coerceAtLeast(0L)
}

fun getLevelProgress(totalXp: Long): LevelProgress {
    val level = calculateLevelFromXp(totalXp)
    val currentLevelBaseXp = totalXpForLevel(level)
    val nextLevelBaseXp = totalXpForLevel(level + 1)
    val xpIntoCurrentLevel = (totalXp - currentLevelBaseXp).coerceAtLeast(0L)
    val xpNeededForThisLevel = nextLevelBaseXp - currentLevelBaseXp
    val percent = if (xpNeededForThisLevel > 0) {
        ((xpIntoCurrentLevel.toFloat() / xpNeededForThisLevel.toFloat()) * 100f).toInt().coerceIn(0, 100)
    } else 0

    return LevelProgress(
        level = level,
        totalXp = totalXp,
        currentLevelBaseXp = currentLevelBaseXp,
        nextLevelBaseXp = nextLevelBaseXp,
        xpIntoCurrentLevel = xpIntoCurrentLevel,
        xpNeededForThisLevel = xpNeededForThisLevel,
        percent = percent
    )
}

// ============================================================================
// TYPOGRAPHY FONT STYLES
// ============================================================================

data class FontStyleDef(
    val id: String,
    val name: String,
    val minLevel: Int,
    val fontFamily: FontFamily,
    val description: String,
    val previewText: String = "Zenkai",
    val letterSpacing: TextUnit = 0.01.em
)

val FONT_STYLES: List<FontStyleDef> = listOf(
    FontStyleDef("default", "Outfit (Modern Zenkai)", 1, OutfitFontFamily, "Crisp contemporary sans-serif with ultra-clean obsidian geometry", "Zenkai", 0.01.em),
    FontStyleDef("unbounded", "Unbounded (Wide Futurist)", 1, UnboundedFontFamily, "Wide, high-impact display face with modern feel", "UNBOUNDED", 0.02.em),
    FontStyleDef("bricolage", "Bricolage (Quirky Editorial)", 1, MainAppFontFamily, "Characterful ink-trap grotesque with an editorial edge", "Bricolage", 0.em),
    FontStyleDef("fraunces", "Fraunces (Soft Wonk Serif)", 1, PlayfairFontFamily, "Chunky, soft-edged old-style serif with warm personality", "Fraunces", 0.em),
    FontStyleDef("spacegrotesk", "Space Grotesk (Cosmic)", 1, OrbitronFontFamily, "Geometric sans with quirky techno proportions and sharp details", "COSMOS", 0.01.em),
    FontStyleDef("zenantique", "Zen Antique (Japanese Mincho)", 1, PlayfairFontFamily, "Elegant calligraphic Mincho serif inspired by classic Japanese print", "Zenkai", 0.03.em),
    FontStyleDef("bebas", "Bebas Neue (Anime Shonen)", 3, BebasNeueFontFamily, "Tall, condensed, all-caps anime title card typography", "SHONEN", 0.08.em),
    FontStyleDef("chakra", "Chakra Petch (Mecha Tactical)", 7, ChakraPetchFontFamily, "Squared-off mecha combat HUD interface and tactical typography", "TACTICAL", 0.04.em),
    FontStyleDef("jetbrains", "JetBrains Mono (Cyber Matrix)", 10, JetBrainsMonoFontFamily, "High-tech developer monospaced font with cyber matrix feel", "[01_CYBER]", (-0.02).em),
    FontStyleDef("nosifer", "Nosifer (Dripping Meltdown)", 12, NosiferFontFamily, "Authentic dripping liquid and bleeding typography", "DRIP", 0.05.em),
    FontStyleDef("orbitron", "Orbitron (Cyberpunk 2077 HUD)", 14, OrbitronFontFamily, "Angular sci-fi spaceframe HUD typography with futuristic cuts", "CYBERPUNK", 0.06.em),
    FontStyleDef("silkscreen", "Silkscreen (Arcade 8-Bit Pixel)", 18, SilkscreenFontFamily, "Crisp retro 8-bit / 16-bit JRPG arcade pixel gamer typography", "ARCADE", 0.02.em),
    FontStyleDef("marker", "Permanent Marker (Manga Ink)", 22, PermanentMarkerFontFamily, "Dynamic raw ink street brush strokes with action energy", "SLASH!", 0.03.em),
    FontStyleDef("lacquer", "Lacquer (Wet Enamel Drip)", 24, LacquerFontFamily, "Raw wet paint-pen display font with organic dripping enamel accents", "LIQUID", 0.04.em),
    FontStyleDef("reggae", "Reggae One (Shonen Jump Slash)", 26, ReggaeOneFontFamily, "Sharpened dynamic blade terminals inspired by Japanese boys manga", "ZENKAI", 0.03.em),
    FontStyleDef("syne", "Syne (Avant-Garde Cyber)", 30, SyneFontFamily, "Ultra-wide dramatic high-fashion futuristic anime branding font", "AVANT", 0.06.em),
    FontStyleDef("cinzel", "Cinzel Sovereign (Shadow Monarch)", 35, CinzelFontFamily, "Imperial regal fantasy serif with sharp sovereign flourishes", "SOVEREIGN", 0.04.em),
    FontStyleDef("rampart", "Rampart One (3D Anime Pop)", 40, RampartOneFontFamily, "Playful 3D stacked block outline font with high-energy pop rhythm", "LEVELING", 0.05.em),
    FontStyleDef("shojumaru", "Shojumaru (Demon Slayer Folklore)", 44, ShojumaruFontFamily, "Martial arts demon hunter brush typography with feudal mystique", "DEMON", 0.03.em),
    FontStyleDef("glitch_font", "Rubik Glitch (Signal Breach)", 47, RubikGlitchFontFamily, "Raw signal disruption and corrupted digital glitch typeface", "CORRUPTED", 0.02.em),
    FontStyleDef("dela", "Dela Gothic (Manga Titan)", 50, DelaGothicFontFamily, "Legendary ultra-heavy Japanese anime/manga poster block gothic", "TITAN", 0.04.em)
)

fun resolveFontFamily(fontId: String?): FontFamily {
    if (fontId.isNullOrBlank() || fontId == "default") return OutfitFontFamily
    val match = FONT_STYLES.find { it.id.equals(fontId, ignoreCase = true) }
    return match?.fontFamily ?: when (fontId.lowercase()) {
        "jetbrains" -> JetBrainsMonoFontFamily
        "chakra" -> ChakraPetchFontFamily
        "orbitron", "cyber", "spacegrotesk" -> OrbitronFontFamily
        "gothic", "cinzel" -> CinzelFontFamily
        "manga", "shonen", "bangers" -> BangersFontFamily
        "reggae" -> ReggaeOneFontFamily
        "shojumaru" -> ShojumaruFontFamily
        "brush", "kaushan" -> KaushanFontFamily
        "nosifer" -> NosiferFontFamily
        "lacquer" -> LacquerFontFamily
        "neon", "syne" -> SyneFontFamily
        "righteous" -> RighteousFontFamily
        "unbounded" -> UnboundedFontFamily
        "aesthetic", "playfair", "fraunces", "zenantique" -> PlayfairFontFamily
        "retro", "pressstart" -> PressStartFontFamily
        "silkscreen" -> SilkscreenFontFamily
        "glitch_font" -> RubikGlitchFontFamily
        "marker" -> PermanentMarkerFontFamily
        "cursive", "caveat" -> CaveatFontFamily
        "rampart" -> RampartOneFontFamily
        "dela" -> DelaGothicFontFamily
        "bebas" -> BebasNeueFontFamily
        "russo" -> RussoOneFontFamily
        else -> OutfitFontFamily
    }
}

fun resolveFontLetterSpacing(fontId: String?): TextUnit {
    if (fontId.isNullOrBlank() || fontId == "default") return 0.01.em
    val match = FONT_STYLES.find { it.id.equals(fontId, ignoreCase = true) }
    return match?.letterSpacing ?: when (fontId.lowercase()) {
        "bebas" -> 0.08.em
        "orbitron", "syne" -> 0.06.em
        "nosifer", "rampart" -> 0.05.em
        "chakra", "lacquer", "cinzel", "dela" -> 0.04.em
        "zenantique", "marker", "reggae", "shojumaru" -> 0.03.em
        "unbounded", "silkscreen", "glitch_font" -> 0.02.em
        "default", "spacegrotesk" -> 0.01.em
        "jetbrains" -> (-0.02).em
        else -> 0.01.em
    }
}

fun isFontUnlocked(fontId: String, level: Int): Boolean {
    val f = FONT_STYLES.find { it.id.equals(fontId, ignoreCase = true) } ?: return true
    return level >= f.minLevel
}

fun resolveFontUppercase(fontId: String?): Boolean {
    if (fontId.isNullOrBlank()) return false
    return when (fontId.lowercase()) {
        "bebas", "dela", "shojumaru", "rampart", "silkscreen", "cinzel",
        "rubik_glitch", "glitch_font", "orbitron", "syne", "chakra" -> true
        else -> false
    }
}

// ============================================================================
// NAME COLORS & GRADIENTS
// ============================================================================

data class NameColorDef(
    val id: String,
    val name: String,
    val minLevel: Int,
    val color: Color,
    val isGradient: Boolean = false,
    val gradientColors: List<Color> = emptyList(),
    val description: String = ""
)

val NAME_COLORS: List<NameColorDef> = listOf(
    NameColorDef("default", "Default", 1, Color.White, description = "Default crisp white text"),
    NameColorDef("crimson", "Crimson Monarch", 5, Color(0xFFEF4444), description = "Fierce crimson warrior red"),
    NameColorDef("cyan", "Cyber Cyan", 8, Color(0xFF00F0FF), description = "Electric high-tech neon cyan"),
    NameColorDef("emerald", "Emerald Jade", 12, Color(0xFF10B981), description = "Verdant radiant spirit jade"),
    NameColorDef("amber", "Solar Amber", 15, Color(0xFFF59E0B), description = "Radiant celestial gold"),
    NameColorDef("purple", "Astral Violet", 18, Color(0xFFA855F7), description = "Deep ethereal mana violet"),
    NameColorDef("rose", "Sakura Rose", 22, Color(0xFFF43F5E), description = "Soft blooming cherry blossom"),
    NameColorDef("glacial", "Glacial Sky", 25, Color(0xFF38BDF8), description = "Crystalline arctic glacier"),
    NameColorDef(
        id = "grad_cyber",
        name = "Gradient: Cyberpunk",
        minLevel = 30,
        color = Color(0xFF00F0FF),
        isGradient = true,
        gradientColors = listOf(Color(0xFF00F0FF), Color(0xFFD946EF)),
        description = "Dual-tone cyber neon blend"
    ),
    NameColorDef(
        id = "grad_blaze",
        name = "Gradient: Blood Blaze",
        minLevel = 35,
        color = Color(0xFFEF4444),
        isGradient = true,
        gradientColors = listOf(Color(0xFFF43F5E), Color(0xFFF59E0B)),
        description = "Flaming embers gradient"
    ),
    NameColorDef(
        id = "grad_galaxy",
        name = "Gradient: Cosmic Void",
        minLevel = 40,
        color = Color(0xFFA855F7),
        isGradient = true,
        gradientColors = listOf(Color(0xFFC084FC), Color(0xFFF472B6), Color(0xFF38BDF8)),
        description = "Tri-color cosmic starlight"
    ),
    NameColorDef(
        id = "grad_sovereign",
        name = "Gradient: Sovereign Monarch",
        minLevel = 50,
        color = Color(0xFFFFD700),
        isGradient = true,
        gradientColors = listOf(Color(0xFFFDE047), Color(0xFFF59E0B), Color(0xFFD97706)),
        description = "Supreme imperial sovereign gold"
    )
)

fun resolveNameColorBrush(colorId: String?): Brush? {
    if (colorId.isNullOrBlank() || colorId == "default") return null
    val match = NAME_COLORS.find { it.id.equals(colorId, ignoreCase = true) } ?: return null
    return if (match.isGradient && match.gradientColors.isNotEmpty()) {
        Brush.horizontalGradient(match.gradientColors)
    } else {
        Brush.horizontalGradient(listOf(match.color, match.color))
    }
}

fun resolveNameColor(colorId: String?): Color {
    if (colorId.isNullOrBlank() || colorId == "default") return Color.White
    val match = NAME_COLORS.find { it.id.equals(colorId, ignoreCase = true) }
    return match?.color ?: Color.White
}

fun isNameColorUnlocked(colorId: String, level: Int): Boolean {
    val col = NAME_COLORS.find { it.id.equals(colorId, ignoreCase = true) } ?: return true
    return level >= col.minLevel
}

// ============================================================================
// NAME TEXT EFFECTS
// ============================================================================

data class TextEffectDef(
    val id: String,
    val name: String,
    val minLevel: Int,
    val description: String,
    val glowColor: Color
)

val TEXT_EFFECTS: List<TextEffectDef> = listOf(
    TextEffectDef("none", "Clean Solid", 1, "Crisp, unadorned typography", Color.Transparent),
    TextEffectDef("prism", "Prism Shift", 1, "Rainbow spectrum cycling through hues", Color(0xFFA77BFF)),
    TextEffectDef("cyberwave", "Cyber Wave", 4, "Cyan-to-magenta data wave with neon glint", Color(0xFF22D3EE)),
    TextEffectDef("blossomstorm", "Sakura Storm", 38, "Pink silk lettering with cherry blossom petals", Color(0xFFFF8FB8)),
    TextEffectDef("mistveil", "Mist Veil", 42, "Pale moonlit lettering wrapped in rolling fog", Color(0xFFCBD5E1)),
    TextEffectDef("eclipse", "Black Sun Eclipse", 46, "Void-black sun ringed by breathing golden corona", Color(0xFFFBBF24)),
    TextEffectDef("starfall", "Starfall Veil", 48, "Deep night-sky gradient with twinkling stars", Color(0xFF818CF8)),
    TextEffectDef("aurora", "Aurora Drift", 1, "Slow-flowing northern-lights gradient", Color(0xFF2DD4BF)),
    TextEffectDef("sunset", "Neo-Tokyo Sunset", 1, "Warm dusk gradient into deep violet", Color(0xFFFB7185)),
    TextEffectDef("frost", "Frostglass", 1, "Icy glass sheen with moving glint", Color(0xFF7DD3FC)),
    TextEffectDef("halo", "Soft Halo", 1, "Clean text wrapped in breathing moonlight glow", Color(0xFFE0E7FF)),
    TextEffectDef("sakurafree", "Cherry Blossom Fade", 1, "Delicate pink petal gradient drifting", Color(0xFFF9A8D4)),
    TextEffectDef("pulse", "Astral Monarch Domain", 3, "Sovereign dark-matter plasma aura flares", Color(0xFF00F0FF)),
    TextEffectDef("chrome", "Liquid Mercury Chrome", 5, "Molten liquid chrome with mirror reflection", Color(0xFFE2E8F0)),
    TextEffectDef("gold", "Imperial 24K Gold", 8, "24-karat solid bullion gold luster", Color(0xFFF59E0B)),
    TextEffectDef("melt", "Viscous Blood Meltdown", 10, "Liquefied displacement wave with liquid gloss", Color(0xFFE11D48)),
    TextEffectDef("acid", "Biohazard Toxic Slime", 12, "Radioactive lime acid melt with toxic glow", Color(0xFF84CC16)),
    TextEffectDef("holographic", "Prismatic Foil", 15, "Continuous diffraction grating rainbow pastel", Color(0xFFC084FC)),
    TextEffectDef("tokyo", "Tokyo Cyberpunk 2077", 18, "Dual-gas tube with white core & magenta glow", Color(0xFFFF007F)),
    TextEffectDef("inferno", "Combustion Flame Inferno", 21, "Multi-stage fire combustion with crimson flames", Color(0xFFFF3F00)),
    TextEffectDef("electric", "100,000V High Surge", 24, "Blinding electric blue-white plasma discharge", Color(0xFF00F0FF)),
    TextEffectDef("frostbite", "Glacial Cryo", 27, "Sub-zero crystalline ice diamond gradient", Color(0xFF38BDF8)),
    TextEffectDef("shimmer", "Diamond Shimmer", 30, "Razor-sharp diagonal beam of white diamond light", Color(0xFFFFFFFF)),
    TextEffectDef("matrix", "Matrix Overclock CRT", 33, "Green phosphor cathode-ray tube terminal glow", Color(0xFF22C55E)),
    TextEffectDef("synthwave", "Miami Outrun Synthwave", 36, "Chrome reflection with Miami pink & cyan sunset", Color(0xFFFF1177)),
    TextEffectDef("sakura", "Imperial Kyoto Sakura", 40, "Pearlescent rose luster and gentle blushing", Color(0xFFF472B6)),
    TextEffectDef("fog", "Spectral Phantom Mist", 43, "Cursed domain mist rolling through ghost-silver", Color(0xFF94A3B8)),
    TextEffectDef("glitch", "RGB Cyber Glitch (APK Max)", 46, "Real red/cyan chromatic aberration & scanlines", Color(0xFFFF0055)),
    TextEffectDef("supernova", "Cosmic God Supernova", 50, "Ultraviolet, solar gold, and cyan stellar plasma", Color(0xFFFFD700))
)

fun isEffectUnlocked(effectId: String, level: Int): Boolean {
    val eff = TEXT_EFFECTS.find { it.id.equals(effectId, ignoreCase = true) } ?: return true
    return level >= eff.minLevel
}

// ============================================================================
// HUNTER TITLES
// ============================================================================

data class HunterTitleDef(
    val title: String,
    val minLevel: Int,
    val description: String,
    val badgeIcon: String
)

val HUNTER_TITLES: List<HunterTitleDef> = listOf(
    HunterTitleDef("Otaku", 1, "Awakened with latent energy.", "🗡️"),
    HunterTitleDef("Dungeon Scout", 5, "Cleared low-level dungeon anomalies.", "⚡"),
    HunterTitleDef("Gate Raider", 10, "Seasoned battlefield operative.", "⚔️"),
    HunterTitleDef("Anime Veteran", 15, "Watched dozens of worlds unfold.", "📺"),
    HunterTitleDef("Elite Vanguard", 20, "Strike squad commander status.", "🔮"),
    HunterTitleDef("Manga Connoisseur", 25, "Devourer of scrolls and pages.", "📖"),
    HunterTitleDef("Red Gate Survivor", 30, "Soloed dangerous closed dimension gates.", "🔥"),
    HunterTitleDef("Supreme Raid Master", 40, "Living national-level calamity.", "👑"),
    HunterTitleDef("Shadow Monarch", 50, "Ruler of the Shadow Realm and Sovereign of Souls.", "🌌")
)

fun isTitleUnlocked(title: String, level: Int): Boolean {
    val item = HUNTER_TITLES.find { it.title.equals(title, ignoreCase = true) } ?: return true
    return level >= item.minLevel
}

// ============================================================================
// FRAME UNLOCK LEVEL MAP
// ============================================================================

val FRAME_LEVEL_REQUIREMENTS: Map<String, Int> = mapOf(
    "1-angry" to 1,
    "1-dismay" to 1,
    "1-sweat-drops" to 1,
    "1-shocked" to 1,
    "1-in-tears" to 1,
    "1-starry-eyed" to 1,

    "1-cat-ears" to 5,
    "1-heartbloom" to 5,
    "1-in-love" to 5,
    "1-soul-leaving-body" to 5,
    "6-air" to 5,
    "6-water" to 5,
    "6-earth" to 5,
    "7-cozy-cat" to 5,
    "7-cozy-headphones" to 5,
    "9-butterflies" to 5,

    "1-rage" to 10,
    "1-radiating-energy" to 10,
    "2-cybernetic" to 10,
    "2-glitch" to 10,
    "2-implant" to 10,
    "4-defensive-shield" to 10,
    "4-magical-potion" to 10,
    "4-glowing-runes" to 10,
    "5-koi-pond" to 10,
    "5-firecrackers" to 10,
    "5-lunar-lanterns" to 10,
    "6-fire" to 10,
    "7-chromawave" to 10,
    "7-rainy-mood" to 10,
    "9-the-petal-pack" to 10,

    "1-ki-energy" to 20,
    "2-digital-sunrise" to 20,
    "3-disxcore-headset" to 20,
    "3-futuristic-ui" to 20,
    "3-smoke" to 20,
    "4-flaming-sword" to 20,
    "4-wizard-s-staff" to 20,
    "4-skull-medallion" to 20,
    "4-treasure-and-key" to 20,
    "6-lightning" to 20,
    "8-blade-storm" to 20,
    "8-omens-cowl" to 20,
    "10-astronaut-helmet" to 20,
    "10-constellations" to 20,
    "10-stardust" to 20,

    "5-dragon-s-smile" to 35,
    "6-balance" to 35,
    "8-reynas-leer" to 35,
    "10-solar-orbit" to 35,
    "10-ufo" to 35,

    "10-black-hole" to 50
)

fun getRequiredLevelForFrame(frameId: String): Int {
    return FRAME_LEVEL_REQUIREMENTS[frameId] ?: 1
}

fun isFrameUnlocked(frameId: String, level: Int): Boolean {
    return level >= getRequiredLevelForFrame(frameId)
}

fun canUploadCustomAvatar(level: Int): Boolean = level >= 5
fun canUploadCustomBanner(level: Int): Boolean = level >= 10
