package com.nyyrox.aniverse.data.decorations

import androidx.compose.ui.graphics.Color

enum class DecorationType {
    AVATAR_FRAME,   // Circular 3D Avatar Frames (20 items)
    AVATAR_OVERLAY, // Animated 60fps Overlays (65 items)
    TEXT_EFFECT     // Username Text Effects (16 items)
}

enum class DecorationRarity(
    val label: String,
    val color: Color,
    val badgeHex: Long
) {
    COMMON("Common", Color(0xFF94A3B8), 0xFF94A3B8),
    RARE("Rare", Color(0xFF3B82F6), 0xFF3B82F6),
    EPIC("Epic", Color(0xFF8B5CF6), 0xFF8B5CF6),
    LEGENDARY("Legendary", Color(0xFFF59E0B), 0xFFF59E0B),
    ZENKAI_MAX("Zenkai Mythic", Color(0xFFE11D48), 0xFFE11D48)
}

data class AvatarFrameTheme(
    val outerGlowColor: Color,
    val rimColors: List<Color>,
    val innerBevelColor: Color,
    val specularHighlight: Color,
    val crestEmoji: String,
    val accentColor: Color,
    val borderThicknessDp: Float = 4.5f
)

enum class TextEffectStyle {
    RGB_GLITCH,
    SHIMMER,
    BOUNCE,
    PULSE,
    HEARTBEAT,
    FROSTBITE,
    MOLTEN,
    NEON_PRISM,
    FLICKER,
    FLOW,
    PHANTOM,
    ELECTRIC,
    THUNDERSTORM,
    STARFALL,
    AURORA,
    SUPERNOVA,
    ECLIPSE,
    // New effects matching web
    SAKURA,          // Imperial Kyoto Sakura Sheen - cherry blossom silk (fast specular sweep)
    BLOSSOM_STORM,   // Sakura Storm - pink silk + drifting petals overlay
    FOG,             // Spectral Phantom Mist - rolling ghost mist (vertical gradient + drift)
    MIST_VEIL,       // Mist Veil - moonlit fog oscillation
    CHROME,          // Liquid Mercury Chrome - dark-to-white-to-dark specular
    GOLD,            // Imperial 24K Sovereign Gold - dark brown to white hot streak
    HOLOGRAPHIC,     // Prismatic Secret Rare Foil - hue-shift rainbow
    INFERNO,         // Combustion Flame Inferno - white-hot core + upward flame glow
    ACID,            // Biohazard Toxic Slime
    MELT,            // Viscous Blood Meltdown
    SYNTHWAVE,       // 80s Miami Outrun Synthwave - vertical chrome with italic
    MATRIX,          // Matrix Overclock CRT - vertical green phosphor scroll
    CYBERWAVE,       // Cyber Wave - glint stripe over cyan-magenta base + drop shadow
    PRISM,           // Prism Shift - hue-rotate oscillating drift (no glow)
    FROST,           // Frostglass - light blue icy white shimmer (no glow)
    HALO,            // Soft Halo - white text + breathing indigo glow only (no gradient fill)
    SAKURA_FREE,     // Cherry Blossom Fade - pink petal gradient slow drift
    SUNSET,          // Neo-Tokyo Sunset - amber/pink/magenta/violet drift
    TOKYO,           // Tokyo Cyberpunk 2077 Neon - white text + magenta glow only
    ASTRAL_MONARCH,  // Astral Monarch Domain - sky-blue text + cyan-violet breathing glow
    ELECTRIC_SURGE   // 100kV High Voltage Surge - white text + electric-blue flicker glow
}

data class TextEffectTheme(
    val effectStyle: TextEffectStyle,
    val primaryColors: List<Color>,
    val glowColor: Color,
    val glowRadius: Float = 14f,
    val animationDurationMs: Int = 2200,
    val sampleSubtitle: String = ""
)

// Kept for backward compatibility
data class NameplateTheme(
    val bgStart: Color = Color(0xFF141721),
    val bgEnd: Color = Color(0xFF090A0F),
    val borderColor: Color = Color(0xFF3B82F6),
    val glowColor: Color = Color(0xFF3B82F6),
    val crest: String = "✨",
    val textColor: Color = Color.White
)

data class DecorationItem(
    val id: String,
    val name: String,
    val description: String,
    val type: DecorationType,
    val rarity: DecorationRarity,
    val category: String = "Game Tier",
    val isAnimated: Boolean = true,
    val assetFileName: String? = null,
    val frameTheme: AvatarFrameTheme? = null,
    val textEffectTheme: TextEffectTheme? = null,
    val nameplateTheme: NameplateTheme? = null
)

data class FrameItem(val id: String, val name: String, val file: String) {
    val url: String get() = "https://cdn.jsdelivr.net/gh/Nyyrox/SillyTavern-AvatarDecorations-CSS@c63faa39f5c863da5bfaa9a642720b50283de090/dc-decorations/" + file.replace(" ", "%20") + ".png"
}

val PRESET_FRAMES = listOf(
    FrameItem("1-angry", "Angry", "1_Angry"),
    FrameItem("1-cat-ears", "Cat Ears", "1_cat-ears"),
    FrameItem("1-dismay", "Dismay", "1_dismay"),
    FrameItem("1-heartbloom", "Heartbloom", "1_heartbloom"),
    FrameItem("1-in-love", "In Love", "1_In-Love"),
    FrameItem("1-in-tears", "In Tears", "1_in-tears"),
    FrameItem("1-ki-energy", "Ki Energy", "1_ki-energy"),
    FrameItem("1-radiating-energy", "Radiating Energy", "1_Radiating-Energy"),
    FrameItem("1-rage", "Rage", "1_rage"),
    FrameItem("1-shocked", "Shocked", "1_Shocked"),
    FrameItem("1-soul-leaving-body", "Soul Leaving Body", "1_Soul-Leaving-Body"),
    FrameItem("1-starry-eyed", "Starry Eyed", "1_Starry-Eyed"),
    FrameItem("1-sweat-drops", "Sweat Drops", "1_Sweat-Drops"),
    FrameItem("2-cybernetic", "Cybernetic", "2_Cybernetic"),
    FrameItem("2-digital-sunrise", "Digital Sunrise", "2_Digital Sunrise"),
    FrameItem("2-glitch", "Glitch", "2_Glitch"),
    FrameItem("2-implant", "Implant", "2_Implant"),
    FrameItem("3-disxcore-headset", "DISXCORE Headset", "3_DISXCORE Headset"),
    FrameItem("3-futuristic-ui", "Futuristic UI", "3_Futuristic UI"),
    FrameItem("3-smoke", "Smoke", "3_Smoke"),
    FrameItem("4-defensive-shield", "Defensive Shield", "4_Defensive Shield"),
    FrameItem("4-flaming-sword", "Flaming Sword", "4_Flaming Sword"),
    FrameItem("4-glowing-runes", "Glowing Runes", "4_GLowing Runes"),
    FrameItem("4-magical-potion", "Magical Potion", "4_Magical Potion"),
    FrameItem("4-skull-medallion", "Skull Medallion", "4_Skull Medallion"),
    FrameItem("4-treasure-and-key", "Treasure & Key", "4_Treasure and Key"),
    FrameItem("4-wizard-s-staff", "Wizard's Staff", "4_Wizard's Staff"),
    FrameItem("5-dragon-s-smile", "Dragon's Smile", "5_Dragon's Smile"),
    FrameItem("5-fan-fluorish", "Fan Fluorish", "5_Fan Fluorish"),
    FrameItem("5-firecrackers", "Firecrackers", "5_Firecrackers"),
    FrameItem("5-koi-pond", "Koi Pond", "5_Koi Pond"),
    FrameItem("5-lucky-envelopes", "Lucky Envelopes", "5_Lucky Envelopes"),
    FrameItem("5-lunar-lanterns", "Lunar Lanterns", "5_Lunar Lanterns"),
    FrameItem("6-air", "Air", "6_Air"),
    FrameItem("6-balance", "Balance", "6_Balance"),
    FrameItem("6-earth", "Earth", "6_Earth"),
    FrameItem("6-fire", "Fire", "6_Fire"),
    FrameItem("6-lightning", "Lightning", "6_Lightning"),
    FrameItem("6-water", "Water", "6_Water"),
    FrameItem("7-chromawave", "Chromawave", "7_Chromawave"),
    FrameItem("7-cozy-cat", "Cozy Cat", "7_Cozy-Cat"),
    FrameItem("7-cozy-headphones", "Cozy Headphones", "7_Cozy-Headphones"),
    FrameItem("7-oasis", "Oasis", "7_Oasis"),
    FrameItem("7-rainy-mood", "Rainy Mood", "7_Rainy-Mood"),
    FrameItem("8-blade-storm", "Blade Storm", "8_blade-storm"),
    FrameItem("8-omens-cowl", "Omens Cowl", "8_omens-cowl"),
    FrameItem("8-reynas-leer", "Reynas Leer", "8_reynas-leer"),
    FrameItem("9-butterflies", "Butterflies", "9_butterflies"),
    FrameItem("9-honeyblossom", "Honeyblossom", "9_honeyblossom"),
    FrameItem("10-astronaut-helmet", "Astronaut Helmet", "10_Astronaut-Helmet"),
    FrameItem("10-black-hole", "Black Hole", "10_Black-Hole"),
    FrameItem("10-constellations", "Constellations", "10_Constellations"),
    FrameItem("10-solar-orbit", "Solar Orbit", "10_Solar-Orbit"),
    FrameItem("10-stardust", "Stardust", "10_Stardust"),
    FrameItem("10-ufo", "UFO", "10_UFO")
)

object ZenkaiDecorationCatalog {

    // 3D Circular Frames removed as requested - backward compatibility alias
    val CIRCULAR_FRAMES: List<DecorationItem> = emptyList()

    // ── 1. Avatar Overlays (65 Animated APNG Overlays loaded directly from GitHub repo) ──
    val AVATAR_OVERLAYS = listOf(
        // Cosmic & Space
        DecorationItem("ao_astronaut_helmet", "Astronaut Helmet", "Space explorer helmet visor", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Cosmic", true, "10_Astronaut-Helmet.png"),
        DecorationItem("ao_black_hole", "Black Hole", "Gravitational accretion singularity", DecorationType.AVATAR_OVERLAY, DecorationRarity.ZENKAI_MAX, "Cosmic", true, "10_Black-Hole.png"),
        DecorationItem("ao_constellations", "Constellations", "Glowing celestial star chart", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Cosmic", true, "10_Constellations.png"),
        DecorationItem("ao_solar_orbit", "Solar Orbit", "Orbital solar ring with planetary bodies", DecorationType.AVATAR_OVERLAY, DecorationRarity.LEGENDARY, "Cosmic", true, "10_Solar-Orbit.png"),
        DecorationItem("ao_stardust", "Stardust", "Glittering nebula cosmic stardust", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Cosmic", true, "10_Stardust.png"),
        DecorationItem("ao_ufo", "UFO Beam", "Alien beam emitter", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Cosmic", true, "10_UFO.png"),

        // Gyoko Neon
        DecorationItem("ao_gyoko_green", "Gyoko Green", "Electric lime cyberpunk visor", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Cyber", true, "11_Gyoko-Green.png"),
        DecorationItem("ao_gyoko_pink", "Gyoko Pink", "Hot magenta neon frame", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Cyber", true, "11_Gyoko-Pink.png"),

        // Anime Emotions
        DecorationItem("ao_angry", "Angry Mark", "Burning anger cross mark effect", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Emotes", true, "1_Angry.png"),
        DecorationItem("ao_cat_ears", "Cat Ears", "Cute animated neko ears", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Emotes", true, "1_cat-ears.png"),
        DecorationItem("ao_dismay", "Dismay", "Shocked blue lines of dismay", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Emotes", true, "1_dismay.png"),
        DecorationItem("ao_heartbloom", "Heartbloom", "Radiant pink blooming love aura", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Emotes", true, "1_heartbloom.png"),
        DecorationItem("ao_in_love", "In Love", "Floating love hearts and sparkles", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Emotes", true, "1_In-Love.png"),
        DecorationItem("ao_in_tears", "In Tears", "Streaming waterfalls of anime tears", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Emotes", true, "1_in-tears.png"),
        DecorationItem("ao_ki_energy", "Ki Energy", "Super Saiyan golden ki flame aura", DecorationType.AVATAR_OVERLAY, DecorationRarity.LEGENDARY, "Emotes", true, "1_ki-energy.png"),
        DecorationItem("ao_radiating_energy", "Radiating Energy", "Intense pulsing shockwave rings", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Emotes", true, "1_Radiating-Energy.png"),
        DecorationItem("ao_rage", "Full Rage", "Blazing demonic rage flames", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Emotes", true, "1_rage.png"),
        DecorationItem("ao_shocked", "Shocked Eyes", "Electric yellow shock sparks", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Emotes", true, "1_Shocked.png"),
        DecorationItem("ao_soul_leaving", "Soul Leaving Body", "Ghostly soul floating away", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Emotes", true, "1_Soul-Leaving-Body.png"),
        DecorationItem("ao_starry_eyed", "Starry Eyed", "Glittering golden anime eye stars", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Emotes", true, "1_Starry-Eyed.png"),
        DecorationItem("ao_sweat_drops", "Sweat Drops", "Nervous blue anime sweat beads", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Emotes", true, "1_Sweat-Drops.png"),

        // Cyberpunk
        DecorationItem("ao_cybernetic", "Cybernetic Core", "High-tech robotic chassis plating", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Cyber", true, "2_Cybernetic.png"),
        DecorationItem("ao_digital_sunrise", "Digital Sunrise", "Synthwave 80s neon grid skyline", DecorationType.AVATAR_OVERLAY, DecorationRarity.LEGENDARY, "Cyber", true, "2_Digital Sunrise.png"),
        DecorationItem("ao_glitch", "Cyber Glitch", "RGB chromatic aberration matrix", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Cyber", true, "2_Glitch.png"),
        DecorationItem("ao_implant", "Neural Implant", "Futuristic brain interface diodes", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Cyber", true, "2_Implant.png"),
        DecorationItem("ao_disxcore", "DISXCORE Headset", "Cyber sound producer headphones", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Cyber", true, "3_DISXCORE Headset.png"),
        DecorationItem("ao_futuristic_ui", "Futuristic HUD", "Tactical holographic target ring", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Cyber", true, "3_Futuristic UI.png"),
        DecorationItem("ao_smoke", "Cyber Smoke", "Violet holographic vapor stream", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Cyber", true, "3_Smoke.png"),

        // Fantasy RPG
        DecorationItem("ao_defensive_shield", "Aegis Shield", "Luminous blue knight barrier", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "RPG", true, "4_Defensive Shield.png"),
        DecorationItem("ao_fairy_sprites", "Fairy Sprites", "Dancing enchanted forest wisps", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "RPG", true, "4_Fairy Sprites.png"),
        DecorationItem("ao_flaming_sword", "Flaming Sword", "Blazing runic knight broadsword", DecorationType.AVATAR_OVERLAY, DecorationRarity.LEGENDARY, "RPG", true, "4_Flaming Sword.png"),
        DecorationItem("ao_glowing_runes", "Glowing Runes", "Ancient mystic arcane runes", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "RPG", true, "4_GLowing Runes.png"),
        DecorationItem("ao_magical_potion", "Magical Potion", "Bubbling mana elixir flask", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "RPG", true, "4_Magical Potion.png"),
        DecorationItem("ao_skull_medallion", "Skull Medallion", "Cursed necromancer skull sigil", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "RPG", true, "4_Skull Medallion.png"),
        DecorationItem("ao_treasure_key", "Treasure & Key", "Royal chest with skeleton key", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "RPG", true, "4_Treasure and Key.png"),
        DecorationItem("ao_wizards_staff", "Wizard's Staff", "Archmage crystal casting staff", DecorationType.AVATAR_OVERLAY, DecorationRarity.LEGENDARY, "RPG", true, "4_Wizard's Staff.png"),

        // Eastern / Lunar
        DecorationItem("ao_dragons_smile", "Dragon's Smile", "Imperial azure serpentine dragon", DecorationType.AVATAR_OVERLAY, DecorationRarity.ZENKAI_MAX, "Eastern", true, "5_Dragon's Smile.png"),
        DecorationItem("ao_fan_flourish", "Fan Flourish", "Traditional gold embroidered silk fan", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Eastern", true, "5_Fan Fluorish.png"),
        DecorationItem("ao_firecrackers", "Firecrackers", "Festive exploding festival sparks", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Eastern", true, "5_Firecrackers.png"),
        DecorationItem("ao_koi_pond", "Koi Pond", "Golden twin koi swimming in harmony", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Eastern", true, "5_Koi Pond.png"),
        DecorationItem("ao_lucky_envelopes", "Lucky Envelopes", "Red gold celebration envelopes", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Eastern", true, "5_Lucky Envelopes.png"),
        DecorationItem("ao_lunar_lanterns", "Lunar Lanterns", "Glowing red floating paper lanterns", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Eastern", true, "5_Lunar Lanterns.png"),

        // Elements
        DecorationItem("ao_air", "Air Element", "Whirling emerald breeze current", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Elements", true, "6_Air.png"),
        DecorationItem("ao_balance", "Yin Yang Balance", "Harmonious light and dark equilibrium", DecorationType.AVATAR_OVERLAY, DecorationRarity.ZENKAI_MAX, "Elements", true, "6_Balance.png"),
        DecorationItem("ao_earth", "Earth Element", "Shattered runic stone fragments", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Elements", true, "6_Earth.png"),
        DecorationItem("ao_fire", "Fire Element", "Roaring crimson blaze flames", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Elements", true, "6_Fire.png"),
        DecorationItem("ao_lightning", "Lightning Element", "Crackling high-voltage plasma bolts", DecorationType.AVATAR_OVERLAY, DecorationRarity.LEGENDARY, "Elements", true, "6_Lightning.png"),
        DecorationItem("ao_water", "Water Element", "Swirling deep ocean whirlpool", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Elements", true, "6_Water.png"),

        // Cozy & Lifestyle
        DecorationItem("ao_chromawave", "Chromawave", "Rainbow gradient audio frequency wave", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Cozy", true, "7_Chromawave.png"),
        DecorationItem("ao_cozy_cat", "Cozy Cat", "Sleeping kitten with snuggle hearts", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Cozy", true, "7_Cozy-Cat.png"),
        DecorationItem("ao_cozy_headphones", "Cozy Headphones", "Pastel headphones with soundwaves", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Cozy", true, "7_Cozy-Headphones.png"),
        DecorationItem("ao_doodling", "Doodling Stars", "Whimsical sketched notebook doodles", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Cozy", true, "7_Doodling.png"),
        DecorationItem("ao_oasis", "Desert Oasis", "Lush tropical palm tree mirage", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Cozy", true, "7_Oasis.png"),
        DecorationItem("ao_rainy_mood", "Rainy Mood", "Soothing rainfall with rainy clouds", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Cozy", true, "7_Rainy-Mood.png"),

        // Tactical & Agents
        DecorationItem("ao_clove", "A Hint of Clove", "Smoky ethereal butterfly mist", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Tactical", true, "8_a-hint-of-clove.png"),
        DecorationItem("ao_blade_storm", "Blade Storm", "Orbiting throwing daggers vortex", DecorationType.AVATAR_OVERLAY, DecorationRarity.LEGENDARY, "Tactical", true, "8_blade-storm.png"),
        DecorationItem("ao_frag_out", "Frag Out", "Tactical grenade explosion flash", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Tactical", true, "8_frag-out.png"),
        DecorationItem("ao_omens_cowl", "Omen's Cowl", "Dark shadow shroud wraith hood", DecorationType.AVATAR_OVERLAY, DecorationRarity.LEGENDARY, "Tactical", true, "8_omens-cowl.png"),
        DecorationItem("ao_reynas_leer", "Reyna's Leer", "All-seeing purple void eye", DecorationType.AVATAR_OVERLAY, DecorationRarity.ZENKAI_MAX, "Tactical", true, "8_reynas-leer.png"),

        // Nature & Floral
        DecorationItem("ao_butterflies", "Butterflies", "Fluttering golden monarch butterflies", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Floral", true, "9_butterflies.png"),
        DecorationItem("ao_dandelion_duo", "Dandelion Duo", "Blowing dandelion seeds in the wind", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Floral", true, "9_dandelion-duo.png"),
        DecorationItem("ao_honeyblossom", "Honeyblossom", "Sweet blooming meadow honey flowers", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Floral", true, "9_honeyblossom.png"),
        DecorationItem("ao_hug_rainbow", "Hug the Rainbow", "Radiant pastel sky rainbow arch", DecorationType.AVATAR_OVERLAY, DecorationRarity.RARE, "Floral", true, "9_hug-the-rainbow.png"),
        DecorationItem("ao_strawberry_vine", "Strawberry Vine", "Sweet strawberry garden vines", DecorationType.AVATAR_OVERLAY, DecorationRarity.COMMON, "Floral", true, "9_strawberry-vine.png"),
        DecorationItem("ao_the_petal_pack", "Petal Pack", "Whirling sakura blossom petal storm", DecorationType.AVATAR_OVERLAY, DecorationRarity.EPIC, "Floral", true, "9_the-petal-pack.png")
    )

    // ── 3. Username Text Effects (16 Masterpiece 60fps Kinetic & Shader Text Effects) ──
    val TEXT_EFFECTS = listOf(
        DecorationItem(
            id = "te_rgb_glitch",
            name = "RGB Glitch (Smooth Flow)",
            description = "Chromatic aberration with dynamic red & cyan micro-jitter with smooth digital wave flow",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.ZENKAI_MAX,
            category = "Cyber",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.RGB_GLITCH,
                primaryColors = listOf(Color(0xFFFF0055), Color(0xFF00F0FF), Color.White),
                glowColor = Color(0xFFFF0055),
                glowRadius = 16f,
                animationDurationMs = 1200,
                sampleSubtitle = "Chromatic Signal Distortion"
            )
        ),
        DecorationItem(
            id = "te_shimmer",
            name = "Diamond Shimmer",
            description = "High-contrast diamond luster sweeping continuously across letters with sparkling sheen",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.EPIC,
            category = "Celestial",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.SHIMMER,
                // Web: #64748b → #94a3b8 → #fff → #38bdf8 → #fff → #cbd5e1 → #475569 (110°, platinum with diamond glint)
                primaryColors = listOf(Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFFFFFFFF), Color(0xFF38BDF8), Color(0xFFFFFFFF), Color(0xFFCBD5E1), Color(0xFF475569)),
                glowColor = Color(0xFF38BDF8),
                glowRadius = 14f,
                animationDurationMs = 1800,
                sampleSubtitle = "Polished Diamond Gleam"
            )
        ),
        DecorationItem(
            id = "te_bounce",
            name = "Kinetic Bounce",
            description = "Playful rhythmic spring-wave vertical bounce with responsive floating amplitude",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.RARE,
            category = "Kinetic",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.BOUNCE,
                primaryColors = listOf(Color(0xFFF43F5E), Color(0xFFFB7185)),
                glowColor = Color(0xFFF43F5E),
                glowRadius = 12f,
                animationDurationMs = 700,
                sampleSubtitle = "Spring Amplitude Wave"
            )
        ),
        DecorationItem(
            id = "te_pulse",
            name = "Astral Monarch Domain",
            description = "Solo Leveling Sovereign near-white text with undulating cyan-violet coronal glow",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.RARE,
            category = "Astral",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.ASTRAL_MONARCH,
                primaryColors = listOf(Color(0xFFF5F3FF)),
                glowColor = Color(0xFF00F0FF),
                glowRadius = 12f,
                animationDurationMs = 2400,
                sampleSubtitle = "Harmonic Breathing Glow"
            )
        ),
        DecorationItem(
            id = "te_heartbeat",
            name = "Zenkai Heartbeat",
            description = "Cardiovascular double-thump scale spike surging with crimson bloodline energy",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.LEGENDARY,
            category = "Imperial",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.HEARTBEAT,
                primaryColors = listOf(Color(0xFFE11D48), Color(0xFFFF4D6D)),
                glowColor = Color(0xFFE11D48),
                glowRadius = 18f,
                animationDurationMs = 1500,
                sampleSubtitle = "Bloodline Pulse Spike"
            )
        ),
        DecorationItem(
            id = "te_frostbite",
            name = "Glacial Frostbite",
            description = "Sub-zero crystalline arctic frost with shimmering diamond dust and icy blue aura",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.EPIC,
            category = "Elemental",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.FROSTBITE,
                // Web: #0369a1 → #0284c7 → #bae6fd → #fff → #38bdf8 → #7dd3fc → #075985 (110° dark-to-light-to-dark ice)
                primaryColors = listOf(Color(0xFF0369A1), Color(0xFF0284C7), Color(0xFFBAE6FD), Color(0xFFFFFFFF), Color(0xFF38BDF8), Color(0xFF7DD3FC), Color(0xFF075985)),
                glowColor = Color(0xFF0284C7),
                glowRadius = 15f,
                animationDurationMs = 2400,
                sampleSubtitle = "Absolute Zero Crystal"
            )
        ),
        DecorationItem(
            id = "te_molten",
            name = "Molten Magma",
            description = "Searing volcanic lava sweep with molten heatwave embers and incandescent yellow core",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.LEGENDARY,
            category = "Elemental",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.MOLTEN,
                primaryColors = listOf(Color(0xFFFF4500), Color(0xFFFFB703), Color(0xFFDC2626), Color(0xFFFFEE00)),
                glowColor = Color(0xFFFF4500),
                glowRadius = 18f,
                animationDurationMs = 2000,
                sampleSubtitle = "Erupting Volcanic Heat"
            )
        ),
        DecorationItem(
            id = "te_neon_prism",
            name = "Neon Prism",
            description = "Full-spectrum rainbow prism cycling continuously through blinding hyper-neon hues",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.ZENKAI_MAX,
            category = "Cyber",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.NEON_PRISM,
                primaryColors = listOf(Color(0xFFFF007F), Color(0xFF00F0FF), Color(0xFFFFE600), Color(0xFF7000FF)),
                glowColor = Color(0xFF00F0FF),
                glowRadius = 20f,
                animationDurationMs = 2500,
                sampleSubtitle = "Hyper-Spectrum Bloom"
            )
        ),
        DecorationItem(
            id = "te_flicker",
            name = "Cyber Strobe",
            description = "Faulty retro-futuristic cyberpunk neon sign with organic voltage stutters and flickers",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.RARE,
            category = "Cyber",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.FLICKER,
                primaryColors = listOf(Color(0xFF38BDF8), Color(0xFF818CF8)),
                glowColor = Color(0xFF38BDF8),
                glowRadius = 14f,
                animationDurationMs = 1400,
                sampleSubtitle = "Voltage Arc Instability"
            )
        ),
        DecorationItem(
            id = "te_cyber_flow",
            name = "Liquid Cyber Flow",
            description = "Silky fluid stream gliding through neon violet, hot magenta, and electric turquoise",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.EPIC,
            category = "Cyber",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.FLOW,
                primaryColors = listOf(Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFF8B5CF6)),
                glowColor = Color(0xFF8B5CF6),
                glowRadius = 16f,
                animationDurationMs = 3000,
                sampleSubtitle = "Liquid Gradient Current"
            )
        ),
        DecorationItem(
            id = "te_phantom",
            name = "Ethereal Phantom",
            description = "Ghostly spirit mist with smoky shadow drift and translucent lavender vapor glow",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.EPIC,
            category = "Gothic",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.PHANTOM,
                primaryColors = listOf(Color(0xFFDDD6FE), Color(0xFFA78BFA), Color(0xFF7C3AED)),
                glowColor = Color(0xFFA78BFA),
                glowRadius = 16f,
                animationDurationMs = 2800,
                sampleSubtitle = "Specter Mist Drift"
            )
        ),
        DecorationItem(
            id = "te_electric",
            name = "Plasma Electric",
            description = "High-voltage erratic micro-jitter with electric blue plasma arcs and sudden lightning discharges",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.LEGENDARY,
            category = "Cyber",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.ELECTRIC,
                primaryColors = listOf(Color(0xFF0284C7), Color(0xFF38BDF8), Color(0xFF67E8F9)),
                glowColor = Color(0xFF38BDF8),
                glowRadius = 18f,
                animationDurationMs = 1400,
                sampleSubtitle = "Arc Discharge Surge"
            )
        ),
        DecorationItem(
            id = "te_thunderstorm",
            name = "Electric Raijin",
            description = "High-voltage lightning arcs crackling across letters with sudden flash discharges",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.LEGENDARY,
            category = "Elemental",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.THUNDERSTORM,
                primaryColors = listOf(Color(0xFFFDE047), Color(0xFF60A5FA), Color(0xFFFFFFFF)),
                glowColor = Color(0xFFFBBF24),
                glowRadius = 18f,
                animationDurationMs = 1600,
                sampleSubtitle = "Arc Lightning Discharge"
            )
        ),
        DecorationItem(
            id = "te_starfall",
            name = "Cosmic Starfall",
            description = "Deep stellar galaxy nebula with glistening stars drifting across text geometry",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.LEGENDARY,
            category = "Astral",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.STARFALL,
                primaryColors = listOf(Color(0xFF818CF8), Color(0xFFC084FC), Color(0xFFF472B6)),
                glowColor = Color(0xFF818CF8),
                glowRadius = 16f,
                animationDurationMs = 3200,
                sampleSubtitle = "Astral Constellation Sweep"
            )
        ),
        DecorationItem(
            id = "te_aurora",
            name = "Northern Aurora",
            description = "Undulating polar aurora borealis ribbons of emerald green, celestial cyan, and violet",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.ZENKAI_MAX,
            category = "Astral",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.AURORA,
                // Web: #2dd4bf → #60a5fa → #a78bfa → #f472b6 → #2dd4bf  NO glow (transparent)
                primaryColors = listOf(Color(0xFF2DD4BF), Color(0xFF60A5FA), Color(0xFFA78BFA), Color(0xFFF472B6), Color(0xFF2DD4BF)),
                glowColor = Color(0x00000000), // no glow — web aurora has none
                glowRadius = 0f,
                animationDurationMs = 7000,
                sampleSubtitle = "Solar Wind Curtains"
            )
        ),
        DecorationItem(
            id = "te_supernova",
            name = "Stellar Supernova",
            description = "Cataclysmic cosmic starburst core radiating blinding golden-white nuclear brilliance",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.ZENKAI_MAX,
            category = "Celestial",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.SUPERNOVA,
                // Web: hue-shifting #00f0ff → #c084fc → #ffd700 → #f43f5e → #00f0ff (cyan/purple/gold/red — no scale pulse)
                primaryColors = listOf(Color(0xFF00F0FF), Color(0xFFC084FC), Color(0xFFFFD700), Color(0xFFF43F5E), Color(0xFF00F0FF)),
                glowColor = Color(0xFFFFD700),
                glowRadius = 22f,
                animationDurationMs = 3500,
                sampleSubtitle = "Cosmic Core Detonation"
            )
        ),
        DecorationItem(
            id = "te_eclipse",
            name = "Corona Eclipse",
            description = "Void obsidian core framed by a searing radiant solar corona amber rim fire",
            type = DecorationType.TEXT_EFFECT,
            rarity = DecorationRarity.LEGENDARY,
            category = "Celestial",
            isAnimated = true,
            textEffectTheme = TextEffectTheme(
                effectStyle = TextEffectStyle.ECLIPSE,
                primaryColors = listOf(Color(0xFF0F172A), Color(0xFFF59E0B), Color(0xFFD97706)),
                glowColor = Color(0xFFF59E0B),
                glowRadius = 16f,
                animationDurationMs = 2800,
                sampleSubtitle = "Solar Corona Halo"
            )
        ),

        // ── New effects matching web ──

        DecorationItem(
            id = "te_sakura", name = "Imperial Kyoto Sakura Sheen",
            description = "Cherry blossom silk with floating petal particles",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.LEGENDARY, category = "Nature", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.SAKURA,
                // Web: #9f1239 → #f43f5e → #fbcfe8 → #fff → #f472b6 → #fb7185 → #881337 fast specular sweep
                primaryColors = listOf(Color(0xFF9F1239), Color(0xFFF43F5E), Color(0xFFFBCFE8), Color(0xFFFFFFFF), Color(0xFFF472B6), Color(0xFFFB7185), Color(0xFF881337)),
                glowColor = Color(0xFFF472B6), glowRadius = 14f, animationDurationMs = 2400, sampleSubtitle = "🌸 Cherry Blossom Silk")
        ),
        DecorationItem(
            id = "te_blossom_storm", name = "Sakura Storm",
            description = "Pink silk with cherry petal storm",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.EPIC, category = "Nature", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.BLOSSOM_STORM,
                // Web: #ffe4ef → #ffb7d1 → #ff8fb8 → #ffd1e3 → #ffe4ef drift + pseudo petal particles (no glow per web)
                primaryColors = listOf(Color(0xFFFFE4EF), Color(0xFFFFB7D1), Color(0xFFFF8FB8), Color(0xFFFFD1E3), Color(0xFFFFE4EF)),
                glowColor = Color(0x00000000), // no glow — web blossomstorm uses drop-shadow only
                glowRadius = 0f, animationDurationMs = 8000, sampleSubtitle = "🌸 Petal Storm")
        ),
        DecorationItem(
            id = "te_fog", name = "Spectral Phantom Mist",
            description = "Rolling ghost mist with ethereal fog tendrils",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.EPIC, category = "Ethereal", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.FOG,
                // Web: #ffffff → #cbd5e1 → #64748b → #334155 (white at top to dark-slate at bottom) + oscillating opacity
                primaryColors = listOf(Color(0xFFFFFFFF), Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF334155)),
                glowColor = Color(0xFF94A3B8), glowRadius = 14f, animationDurationMs = 2200, sampleSubtitle = "👻 Ghost Mist")
        ),
        DecorationItem(
            id = "te_mist_veil", name = "Mist Veil",
            description = "Moonlit fog with silver threads",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.RARE, category = "Ethereal", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.MIST_VEIL,
                primaryColors = listOf(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFFF8FAFC)),
                glowColor = Color(0xFFCBD5E1), glowRadius = 16f, animationDurationMs = 3500, sampleSubtitle = "🌫️ Moonlit Fog")
        ),
        DecorationItem(
            id = "te_chrome", name = "Liquid Mercury Chrome",
            description = "Mirror-finish liquid chrome with specular sweep",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.RARE, category = "Metallic", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.CHROME,
                // Web: dark-slate → silver → pure-white → mid-grey → pure-white → slate → pure-white
                primaryColors = listOf(Color(0xFF0F172A), Color(0xFF94A3B8), Color(0xFFFFFFFF), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF64748B), Color(0xFFFFFFFF)),
                glowColor = Color(0xFFE2E8F0), glowRadius = 10f, animationDurationMs = 3600, sampleSubtitle = "🪞 Mirror Chrome")
        ),
        DecorationItem(
            id = "te_gold", name = "Imperial 24K Sovereign Gold",
            description = "Gold luster with gleaming specular highlight",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.LEGENDARY, category = "Metallic", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.GOLD,
                // Web: dark-brown → amber → bright yellow → pure-white hot-core → gold → dark-amber → deep-brown
                primaryColors = listOf(Color(0xFF451A03), Color(0xFFB45309), Color(0xFFFEF08A), Color(0xFFFFFFFF), Color(0xFFFDE047), Color(0xFFD97706), Color(0xFF78350F)),
                glowColor = Color(0xFFF59E0B), glowRadius = 12f, animationDurationMs = 3000, sampleSubtitle = "👑 24K Gold")
        ),
        DecorationItem(
            id = "te_holographic", name = "Prismatic Secret Rare Foil",
            description = "Rainbow metallic holographic foil",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.LEGENDARY, category = "Metallic", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.HOLOGRAPHIC,
                // Web: #ff7675 → #ffeaa7 → #55efc4 → #74b9ff → #a29bfe → #ff7675  (hue-shift pastel foil)
                primaryColors = listOf(Color(0xFFFF7675), Color(0xFFFFEAA7), Color(0xFF55EFC4), Color(0xFF74B9FF), Color(0xFFA29BFE), Color(0xFFFF7675)),
                glowColor = Color(0xFFC084FC), glowRadius = 14f, animationDurationMs = 4500, sampleSubtitle = "🌈 Holo Foil")
        ),
        DecorationItem(
            id = "te_inferno", name = "Combustion Flame Inferno",
            description = "Multi-stage fire combustion with ember particles",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.EPIC, category = "Elemental", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.INFERNO,
                primaryColors = listOf(Color(0xFFFDE68A), Color(0xFFF97316), Color(0xFFEF4444), Color(0xFFDC2626)),
                glowColor = Color(0xFFF97316), glowRadius = 16f, animationDurationMs = 1800, sampleSubtitle = "🔥 Inferno")
        ),
        DecorationItem(
            id = "te_acid", name = "Biohazard Toxic Slime",
            description = "Toxic lime green dripping slime displacement",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.EPIC, category = "Elemental", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.ACID,
                primaryColors = listOf(Color(0xFF4ADE80), Color(0xFF22C55E), Color(0xFFA3E635)),
                glowColor = Color(0xFF4ADE80), glowRadius = 14f, animationDurationMs = 2200, sampleSubtitle = "☢️ Toxic Slime")
        ),
        DecorationItem(
            id = "te_melt", name = "Viscous Blood Meltdown",
            description = "Red viscous melting warp displacement",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.EPIC, category = "Elemental", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.MELT,
                primaryColors = listOf(Color(0xFFFCA5A5), Color(0xFFEF4444), Color(0xFFDC2626)),
                glowColor = Color(0xFFEF4444), glowRadius = 14f, animationDurationMs = 2400, sampleSubtitle = "🩸 Blood Melt")
        ),
        DecorationItem(
            id = "te_synthwave", name = "80s Miami Outrun Synthwave",
            description = "Chrome + Miami pink retrowave grid",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.EPIC, category = "Retro", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.SYNTHWAVE,
                // Web: white→light-pink→hot-magenta→dark-indigo→violet→cyan — VERTICAL gradient, italic
                primaryColors = listOf(Color(0xFFFFFFFF), Color(0xFFFBCFE8), Color(0xFFFF1177), Color(0xFF1E1B4B), Color(0xFF8B5CF6), Color(0xFF00F0FF)),
                glowColor = Color(0xFFFF1177), glowRadius = 14f, animationDurationMs = 2000, sampleSubtitle = "🌴 Synthwave")
        ),
        DecorationItem(
            id = "te_matrix", name = "Matrix Overclock CRT",
            description = "Green phosphor CRT matrix rain",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.EPIC, category = "Cyber", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.MATRIX,
                // Web: VERTICAL scroll green phosphor: #15803d → #22c55e → #bbf7d0 → #fff → #4ade80 → #16a34a → #14532d
                primaryColors = listOf(Color(0xFF15803D), Color(0xFF22C55E), Color(0xFFBBF7D0), Color(0xFFFFFFFF), Color(0xFF4ADE80), Color(0xFF16A34A), Color(0xFF14532D)),
                glowColor = Color(0xFF22C55E), glowRadius = 14f, animationDurationMs = 1600, sampleSubtitle = "💻 Matrix CRT")
        ),
        DecorationItem(
            id = "te_cyberwave", name = "Cyber Wave",
            description = "Cyan-magenta neon glint wave",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.RARE, category = "Cyber", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.CYBERWAVE,
                // Web: dual-layer: glint-stripe (transparent→white→transparent) over cyan→indigo→magenta base + drop-shadow
                // We store the base colors here; renderer handles glint-stripe logic
                primaryColors = listOf(Color(0xFF22D3EE), Color(0xFF6366F1), Color(0xFFE879F9), Color(0xFF22D3EE)),
                glowColor = Color(0xFF22D3EE), glowRadius = 12f, animationDurationMs = 3200, sampleSubtitle = "🌊 Cyber Wave")
        ),
        DecorationItem(
            id = "te_prism", name = "Prism Shift",
            description = "Smooth rainbow spectrum cycle",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.COMMON, category = "Spectrum", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.PRISM,
                // Web: #ff5f6d → #ffc371 → #47e891 → #3ac7ff → #a77bff → #ff5f6d + hue-rotate, slow oscillating drift (no glow)
                primaryColors = listOf(Color(0xFFFF5F6D), Color(0xFFFFC371), Color(0xFF47E891), Color(0xFF3AC7FF), Color(0xFFA77BFF), Color(0xFFFF5F6D)),
                glowColor = Color(0x00FFFFFF), // transparent - web prism has NO glow
                glowRadius = 0f, animationDurationMs = 6000, sampleSubtitle = "🌈 Rainbow Cycle")
        ),
        DecorationItem(
            id = "te_frost", name = "Frostglass",
            description = "Icy white-cyan frosted glass shimmer",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.COMMON, category = "Elemental", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.FROST,
                // Web: #e0f2fe → #7dd3fc → #ffffff → #38bdf8 → #e0f2fe  (light icy blue, no glow)
                primaryColors = listOf(Color(0xFFE0F2FE), Color(0xFF7DD3FC), Color(0xFFFFFFFF), Color(0xFF38BDF8), Color(0xFFE0F2FE)),
                glowColor = Color(0x00FFFFFF), // transparent - web frost has NO glow
                glowRadius = 0f, animationDurationMs = 5000, sampleSubtitle = "❄️ Frost Glass")
        ),
        DecorationItem(
            id = "te_halo", name = "Soft Halo",
            description = "Moonlight glow soft luminescence",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.COMMON, category = "Ethereal", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.HALO,
                // Web: white text #f5f7ff with breathing indigo glow only — NO gradient fill
                primaryColors = listOf(Color(0xFFF5F7FF)),  // solid white-lavender text color
                glowColor = Color(0xFF818CF8), // indigo breathing glow
                glowRadius = 20f, animationDurationMs = 3200, sampleSubtitle = "🌙 Moonlight Halo")
        ),
        DecorationItem(
            id = "te_sakura_free", name = "Cherry Blossom Fade",
            description = "Pink petal gradient fade",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.COMMON, category = "Nature", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.SAKURA_FREE,
                // Web: #fbcfe8 → #f9a8d4 → #ffffff → #f472b6 → #fbcfe8  slow 9s drift
                primaryColors = listOf(Color(0xFFFBCFE8), Color(0xFFF9A8D4), Color(0xFFFFFFFF), Color(0xFFF472B6), Color(0xFFFBCFE8)),
                glowColor = Color(0xFFF9A8D4), glowRadius = 10f, animationDurationMs = 9000, sampleSubtitle = "🌸 Blossom Fade")
        ),
        DecorationItem(
            id = "te_sunset", name = "Neo-Tokyo Sunset",
            description = "Warm dusk gradient with amber-to-violet sweep",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.COMMON, category = "Atmospheric", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.SUNSET,
                // Web: #fbbf24 → #fb7185 → #c026d3 → #6d28d9 → #fb7185  (amber-pink-magenta-deep-violet drift)
                primaryColors = listOf(Color(0xFFFBBF24), Color(0xFFFB7185), Color(0xFFC026D3), Color(0xFF6D28D9), Color(0xFFFB7185)),
                glowColor = Color(0xFFFB7185), glowRadius = 12f, animationDurationMs = 7000, sampleSubtitle = "🌅 Neo-Tokyo Dusk")
        ),
        DecorationItem(
            id = "te_tokyo", name = "Tokyo Cyberpunk 2077 Neon",
            description = "Magenta/cyan neon cyberpunk glow",
            type = DecorationType.TEXT_EFFECT, rarity = DecorationRarity.EPIC, category = "Cyber", isAnimated = true,
            textEffectTheme = TextEffectTheme(effectStyle = TextEffectStyle.TOKYO,
                // Web: white text #fff1f2 + magenta/pink pulsing text-shadow only (no gradient fill)
                primaryColors = listOf(Color(0xFFFFF1F2)),
                glowColor = Color(0xFFFF007F), glowRadius = 14f, animationDurationMs = 2200, sampleSubtitle = "🏙️ Cyberpunk Neon")
        )
    )

    // Backward compatibility alias for any legacy call
    val NAMEPLATES: List<DecorationItem> get() = TEXT_EFFECTS

    // Total: 65 Overlays + 16 Text Effects = 81 items
    val ALL_ITEMS = AVATAR_OVERLAYS + TEXT_EFFECTS

    fun findById(id: String): DecorationItem? {
        val exact = ALL_ITEMS.find { it.id == id }
        if (exact != null) return exact
        val clean = id.removePrefix("te_").lowercase()
        return when (clean) {
            "glitch" -> TEXT_EFFECTS.find { it.id == "te_rgb_glitch" }
            "shimmer" -> TEXT_EFFECTS.find { it.id == "te_shimmer" }
            "bounce" -> TEXT_EFFECTS.find { it.id == "te_bounce" }
            "pulse" -> TEXT_EFFECTS.find { it.id == "te_pulse" }
            "heartbeat" -> TEXT_EFFECTS.find { it.id == "te_heartbeat" }
            "frostbite" -> TEXT_EFFECTS.find { it.id == "te_frostbite" }
            "molten" -> TEXT_EFFECTS.find { it.id == "te_molten" }
            "neon_prism" -> TEXT_EFFECTS.find { it.id == "te_neon_prism" }
            "flicker" -> TEXT_EFFECTS.find { it.id == "te_flicker" }
            "flow" -> TEXT_EFFECTS.find { it.id == "te_flow" }
            "phantom" -> TEXT_EFFECTS.find { it.id == "te_phantom" }
            "electric" -> TEXT_EFFECTS.find { it.id == "te_electric" }
            "thunderstorm" -> TEXT_EFFECTS.find { it.id == "te_thunderstorm" }
            "starfall" -> TEXT_EFFECTS.find { it.id == "te_starfall" }
            "aurora" -> TEXT_EFFECTS.find { it.id == "te_aurora" }
            "supernova" -> TEXT_EFFECTS.find { it.id == "te_supernova" }
            "eclipse" -> TEXT_EFFECTS.find { it.id == "te_eclipse" }
            // New web effect IDs → dedicated APK entries
            "sakura" -> TEXT_EFFECTS.find { it.id == "te_sakura" }
            "blossomstorm", "blossom_storm" -> TEXT_EFFECTS.find { it.id == "te_blossom_storm" }
            "fog" -> TEXT_EFFECTS.find { it.id == "te_fog" }
            "mistveil", "mist_veil" -> TEXT_EFFECTS.find { it.id == "te_mist_veil" }
            "chrome" -> TEXT_EFFECTS.find { it.id == "te_chrome" }
            "gold" -> TEXT_EFFECTS.find { it.id == "te_gold" }
            "holographic" -> TEXT_EFFECTS.find { it.id == "te_holographic" }
            "inferno" -> TEXT_EFFECTS.find { it.id == "te_inferno" }
            "acid" -> TEXT_EFFECTS.find { it.id == "te_acid" }
            "melt" -> TEXT_EFFECTS.find { it.id == "te_melt" }
            "synthwave" -> TEXT_EFFECTS.find { it.id == "te_synthwave" }
            "matrix" -> TEXT_EFFECTS.find { it.id == "te_matrix" }
            "cyberwave" -> TEXT_EFFECTS.find { it.id == "te_cyberwave" }
            "prism" -> TEXT_EFFECTS.find { it.id == "te_prism" }
            "frost" -> TEXT_EFFECTS.find { it.id == "te_frost" }
            "halo" -> TEXT_EFFECTS.find { it.id == "te_halo" }
            "sakurafree", "sakura_free" -> TEXT_EFFECTS.find { it.id == "te_sakura_free" }
            "sunset" -> TEXT_EFFECTS.find { it.id == "te_sunset" }
            "tokyo" -> TEXT_EFFECTS.find { it.id == "te_tokyo" }
            "neon" -> TEXT_EFFECTS.find { it.id == "te_neon_prism" }
            else -> ALL_ITEMS.find { it.id.equals(id, ignoreCase = true) }
        }
    }
}
