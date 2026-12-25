package com.example.game

import kotlinx.serialization.Serializable

enum class GamePhase {
    START,
    PLAYING,
    PAUSED,
    GAMEOVER
}

enum class TileKind {
    INK,
    SHAMSA,
    JADE,
    CRIMSON
}

data class TrailSample(
    val x: Float,
    val y: Float,
    val blaze: Boolean
)

data class NuqtaOrb(
    val id: Int,
    val isMaster: Boolean,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    var angle: Float,
    var spin: Float,
    var docked: Boolean,
    var cradledTimer: Float,
    var blazeCharges: Int,
    var blazeGlow: Float,
    var squashX: Float,
    var squashY: Float,
    var squashAngle: Float,
    var airChain: Int,
    var invulnTileId: Int,
    var invulnTimer: Float,
    var lastCatchCooldown: Float,
    val trail: MutableList<TrailSample> = mutableListOf()
)

data class CrescentVessel(
    var x: Float,
    var vx: Float,
    var y: Float,
    var tilt: Float,
    var squash: Float,
    var snapTimer: Float,
    var snapActiveWindow: Float,
    var snapBufferTimer: Float,
    var snapCooldown: Float,
    var flash: Float,
    var vesselCharge: Float,
    var vesselDisplay: Float,
    var vesselWavePhase: Float,
    var readyPulse: Float,
    var parryProximity: Float,
    var hurtFlash: Float,
    var lungeBoost: Float,
    var startBlend: Float
)

data class Tile(
    val id: Int,
    val kind: TileKind,
    var baseX: Float,
    var x: Float,
    var y: Float,
    val radius: Float,
    var hp: Int,
    val maxHp: Int,
    var angle: Float,
    val spinSpeed: Float,
    val bobPhase: Float,
    val bobAmp: Float,
    var hitFlash: Float,
    var scale: Float,
    var spawnDelay: Float,
    var dripTimer: Float,
    var telegraph: Float,
    val crackSeed: Float,
    var enteringOffset: Float
)

data class InkDrop(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    var life: Float,
    val shimmerPhase: Float,
    val value: Int
)

data class CinderDrip(
    var x: Float,
    var y: Float,
    val vy: Float,
    val radius: Float,
    val phase: Float
)

data class CounterSpark(
    var x: Float,
    var y: Float,
    val vy: Float,
    val radius: Float,
    val trail: MutableList<Pair<Float, Float>> = mutableListOf()
)

enum class ParticleShape {
    CIRCLE,
    DIAMOND,
    SHARD,
    PETAL,
    RINGDOT,
    SPARK
}

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val size: Float,
    val endSize: Float,
    val colorInt: Int,
    val alpha: Float,
    var life: Float,
    val maxLife: Float,
    val drag: Float,
    val gravity: Float,
    var angle: Float,
    val spin: Float,
    val shape: ParticleShape
)

data class InkStainLobe(
    val ox: Float,
    val oy: Float,
    val r: Float
)

data class InkStain(
    val x: Float,
    val y: Float,
    val colorInt: Int,
    val alpha: Float,
    var life: Float,
    val maxLife: Float,
    val lobes: List<InkStainLobe>
)

data class ShockwaveRing(
    val x: Float,
    val y: Float,
    val radius: Float,
    val maxRadius: Float,
    val colorInt: Int,
    val lineWidth: Float,
    var life: Float,
    val maxLife: Float,
    val ornate: Boolean
)

data class BrushSlash(
    val x: Float,
    val y: Float,
    val tilt: Float,
    val width: Float,
    var life: Float,
    val maxLife: Float,
    val perfect: Boolean
)

data class FloatingCallout(
    var x: Float,
    var y: Float,
    var vy: Float,
    val text: String,
    val subtext: String?,
    val colorInt: Int,
    val size: Float,
    var life: Float,
    val maxLife: Float
)

data class AmbientMote(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val alpha: Float,
    val phase: Float
)

@Serializable
data class HighScoreEntry(
    val id: String,
    val name: String,
    val score: Int,
    val wave: Int,
    val maxCombo: Int,
    val perfects: Int,
    val rankTitle: String,
    val createdAt: Long
)

enum class ShopCategory {
    STONE,
    CRESCENT,
    BACKGROUND
}

@Serializable
enum class StoneId {
    NUQTA_GOLD,
    RUBY_HEART,
    EMERALD_STAR,
    SAPPHIRE_MOON,
    OBSIDIAN_EYE,
    PEARL_LOTUS,
    AMBER_SUN,
    AMETHYST_HEX,
    FROST_FLAKE,
    MAGMA_CORE,
    JADE_SEAL,
    TURKISH_EYE,
    NEON_CYBER,
    CELESTIAL_CROWN,
    PHOENIX_SOLAR,
    PHARAOH_ANKH,
    VOID_SINGULARITY,
    LIGHTNING_STORM,
    QALAM_DIVINE
}

@Serializable
enum class BowSkillType {
    BLAZE_BOOST,
    GOLD_MAGNET,
    WIDE_ARC,
    CRIMSON_SLASH,
    EMERALD_HEAL,
    LUNAR_ECHO,
    MOLTEN_SPLASH,
    FROST_SLOW,
    AMETHYST_SPLIT,
    SANDSTORM_PUSH,
    ASTRO_LOCK,
    CYBER_CHAIN,
    JADE_SHIELD,
    BLOOD_FRENZY,
    NEBULA_GRAVITY,
    ABYSS_PULL,
    PHOENIX_REBIRTH,
    PHARAOH_MIDAS,
    VOID_PIERCE,
    TEMPEST_LIGHTNING,
    PRISM_SUPER,
    HALO_AEGIS,
    CHRONO_FREEZE
}

data class BowStats(
    val powerRating: Int,
    val powerStars: Int,
    val damage: Int,
    val catchWidthScale: Float,
    val parryWindowScale: Float,
    val orbSpeedScale: Float,
    val goldBonusPct: Int,
    val chargeGainScale: Float,
    val skillType: BowSkillType,
    val skillNameAr: String,
    val skillNameEn: String,
    val skillDescAr: String,
    val skillDescEn: String,
    val skillCooldownSec: Float
)

@Serializable
enum class CrescentId {
    LAPIS_CLASSIC,
    BURNISHED_GOLD,
    IVORY_MARBLE,
    CRIMSON_VELVET,
    EMERALD_DOMES,
    SCIMITAR_SILVER,
    OBSIDIAN_FLAME,
    FROST_CRYSTAL,
    AMETHYST_ROYAL,
    DESERT_SANDSTORM,
    ROSE_COPPER,
    NEON_PULSE,
    JADE_DRAGON,
    BLOOD_MOON,
    AURORA_DIVINE,
    ABYSSAL_LEVIATHAN,
    SOLAR_PHOENIX,
    PHARAOH_ROYAL,
    VOID_ECLIPSE,
    TEMPEST_THUNDER,
    SOVEREIGN_PRISM,
    CELESTIAL_HALO,
    CHRONO_ASTROLABE
}

@Serializable
enum class BackgroundId {
    VELLUM_CLASSIC,
    MIDNIGHT_LAPIS,
    SAHARA_DUNES,
    EMERALD_COURTYARD,
    OBSIDIAN_EMBER,
    ROSE_PALACE,
    ARCTIC_MOON,
    IMPERIAL_PLUM,
    JADE_SANCTUARY,
    SUNSET_MIHRAB,
    CYBER_GRID,
    GALAXY_INFINITY,
    PHOENIX_SOLAR_TEMPLE,
    PHARAOH_PYRAMID,
    VOID_ECLIPSE_REALM,
    TEMPEST_CITADEL,
    PARADISE_ROYAL_PALACE
}

@Serializable
data class EquippedCosmetics(
    val stone: StoneId = StoneId.NUQTA_GOLD,
    val crescent: CrescentId = CrescentId.LAPIS_CLASSIC,
    val background: BackgroundId = BackgroundId.VELLUM_CLASSIC
)

@Serializable
data class PlayerShopStats(
    val runsPlayed: Int = 0,
    val wavesClearedTotal: Int = 0,
    val perfectsTotal: Int = 0,
    val bestRunScore: Int = 0,
    val prefersDarkBackground: Boolean = false
)

@Serializable
data class ShopState(
    val points: Int = 0,
    val unlimitedPoints: Boolean = false,
    val ownedStones: List<StoneId> = listOf(StoneId.NUQTA_GOLD),
    val ownedCrescents: List<CrescentId> = listOf(CrescentId.LAPIS_CLASSIC),
    val ownedBackgrounds: List<BackgroundId> = listOf(BackgroundId.VELLUM_CLASSIC),
    val equipped: EquippedCosmetics = EquippedCosmetics(),
    val eventTokens: Int = 0,
    val wishlistIds: List<String> = emptyList(),
    val ownedBundles: List<String> = emptyList(),
    val lastDailyGiftDayKey: String = "",
    val dailyStreak: Int = 0,
    val loyaltyXp: Int = 0,
    val claimedLoyaltyLevels: List<Int> = emptyList(),
    val seasonXp: Int = 0,
    val seasonPassPremium: Boolean = false,
    val claimedFreePassTiers: List<Int> = emptyList(),
    val claimedPremiumPassTiers: List<Int> = emptyList(),
    val dailyQuestDayKey: String = "",
    val weeklyQuestWeekKey: String = "",
    val dailyQuestProgress: Map<String, Int> = emptyMap(),
    val weeklyQuestProgress: Map<String, Int> = emptyMap(),
    val claimedDailyQuests: List<String> = emptyList(),
    val claimedWeeklyQuests: List<String> = emptyList(),
    val chestPityCounter: Int = 0,
    val chestsOpened: Int = 0,
    val giftDayKey: String = "",
    val giftsSentToday: Int = 0,
    val purchaseHistoryKeys: List<String> = emptyList(),
    val stats: PlayerShopStats = PlayerShopStats()
)

data class RunSummary(
    val score: Int,
    val wave: Int,
    val stagesCleared: Int,
    val pointsEarned: Int,
    val maxCombo: Int,
    val perfects: Int,
    val rankTitle: String,
    val isNewBest: Boolean,
    val entryId: String?
)

data class HudSnapshot(
    val phase: GamePhase = GamePhase.START,
    val score: Int = 0,
    val bestScore: Int = 0,
    val wave: Int = 1,
    val lives: Int = GameConstants.MAX_LIVES,
    val maxLives: Int = GameConstants.MAX_LIVES,
    val combo: Int = 1,
    val maxCombo: Int = 1,
    val vesselCharge: Float = 0f,
    val vesselReady: Boolean = false,
    val faydRatio: Float = 0f,
    val isDocked: Boolean = true,
    val hasBlaze: Boolean = false,
    val dangerLevel: Float = 0f,
    val muted: Boolean = false,
    val isTouch: Boolean = true,
    val walletPoints: Int = 0,
    val unlimitedPoints: Boolean = false,
    val runPointsEarned: Int = 0,
    val bgIsDark: Boolean = false,
    val lastSummary: RunSummary? = null,
    val bowNameAr: String = "قلم اللازورد",
    val bowPower: Int = 20,
    val bowDamage: Int = 1,
    val bowSkillNameAr: String = "نبضة الحبر",
    val bowSkillCooldownRatio: Float = 0f,
    val bowSkillReady: Boolean = true,
    val bowSkillActiveRatio: Float = 0f,
    val bowShieldCharges: Int = 0
)

data class ViewportMetrics(
    val viewW: Float,
    val viewH: Float,
    val folioX: Float,
    val folioY: Float,
    val folioW: Float,
    val folioH: Float,
    val scale: Float
)
