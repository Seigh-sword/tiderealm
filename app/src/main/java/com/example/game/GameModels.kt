package com.example.game

import android.graphics.Color
import java.util.UUID
import kotlin.math.floor
import kotlin.math.pow

enum class ToolMode(val id: String, val label: String, val sprite: String) {
    SWORD("sword", "SWORD", "sword"),
    PICK("pick", "PICK", "pick"),
    HAND("hand", "HAND", "hand"),
    HOE("hoe", "HOE", "hoe");

    companion object {
        fun fromId(id: String): ToolMode = entries.firstOrNull { it.id == id } ?: SWORD
    }
}

enum class DimensionId(val id: String, val label: String, val tint: Int, val unlockBosses: Int, val unlockDepth: Int, val desc: String) {
    OVERWORLD("overworld", "OVERWORLD", 0x00000000, 0, 1, "Your home realm of seas, biomes, and camp."),
    DEEP("deep", "THE DEEP", 0x33140A2E, 1, 2, "Rich crystal veins & subterranean dread."),
    SKYWARD("skyward", "SKYWARD", 0x26A8E4FF, 3, 3, "Wind-swept reaches above the drifting clouds."),
    UMBRAL("umbral", "UMBRAL VOID", 0x47120422, 6, 4, "Shadow-touched horizon of rare infinity shards.");

    companion object {
        fun fromId(id: String): DimensionId = entries.firstOrNull { it.id == id } ?: OVERWORLD
    }
}

enum class AppThemeId(val id: String, val label: String, val desc: String) {
    TIDE_DUSK("tide_dusk", "Tide Dusk", "Deep harbor indigo & golden bell accents"),
    SUNLIT_HARBOR("sunlit_harbor", "Sunlit Harbor", "Warm parchment sea glass & crisp cobalt"),
    EMBER_FORGE("ember_forge", "Ember Forge", "Volcanic charcoal & molten amber brass"),
    OLED_ABYSS("oled_abyss", "OLED Abyss", "Pure battery-saving black & bioluminescent cyan");

    companion object {
        fun fromId(id: String): AppThemeId = entries.firstOrNull { it.id == id } ?: TIDE_DUSK
    }
}

enum class FpsMode(val id: String, val label: String, val targetFps: Int) {
    SMOOTH_60("60", "60 FPS", 60),
    ADAPTIVE("adaptive", "Adaptive", 45),
    BATTERY_30("30", "30 FPS Saver", 30);

    companion object {
        fun fromId(id: String): FpsMode = entries.firstOrNull { it.id == id } ?: SMOOTH_60
    }
}

enum class QualityLevel(val id: String, val label: String) {
    LOW("low", "Low"), MEDIUM("medium", "Medium"), HIGH("high", "High");
    companion object { fun fromId(id: String): QualityLevel = entries.firstOrNull { it.id == id } ?: HIGH }
}

enum class DayLength(val id: String, val label: String, val seconds: Float) {
    FAST("fast", "Fast", 140f),
    NORMAL("normal", "Normal", 260f),
    LONG("long", "Long", 420f);
    companion object { fun fromId(id: String): DayLength = entries.firstOrNull { it.id == id } ?: NORMAL }
}

data class SettingsState(
    val sound: Boolean = true,
    val music: Boolean = true,
    val sfxVolume: Float = 0.75f,
    val musicVolume: Float = 0.45f,
    val shake: Boolean = true,
    val shakeAmount: Float = 1f,
    val hurtFlash: Boolean = true,
    val reduceMotion: Boolean = false,
    val reduceFlash: Boolean = false,
    val showTemp: Boolean = true,
    val showFps: Boolean = false,
    val autoDefault: Boolean = false,
    val peacefulDefault: Boolean = false,
    val autoFight: Boolean = true,
    val autoMine: Boolean = true,
    val autoEat: Boolean = true,
    val autoDrink: Boolean = true,
    val fpsMode: FpsMode = FpsMode.SMOOTH_60,
    val quality: QualityLevel = QualityLevel.HIGH,
    val particles: QualityLevel = QualityLevel.HIGH,
    val dayLength: DayLength = DayLength.NORMAL,
    val theme: AppThemeId = AppThemeId.TIDE_DUSK,
    // STRICTLY OFF BY DEFAULT at launch per user requirement
    val ttsEnabled: Boolean = false,
    val ttsOfflineOnly: Boolean = true,
    val ttsRate: Float = 1.0f,
    val ttsPitchOffset: Float = 0.0f
)

data class Appearance(
    val outfit: Int = 0,
    val skin: Int = 1,
    val hat: Int = 0,
    val heroName: String = "",
    val title: String = "",
    val outfitColor: Int = 0,
    val skinColor: Int = 0,
    val hairColor: Int = 0,
    val accentColor: Int = 0,
    val trimColor: Int = 0,
    val bootColor: Int = 0,
    val eyeColor: Int = 0,
    val hatColor: Int = 0,
    val capeStyle: Int = 0,
    val capeColor: Int = 0,
    val auraStyle: Int = 0,
    val weaponGlow: Int = 0,
    val heightScale: Float = 1.0f,
    val widthScale: Float = 1.0f
) {
    fun effectiveOutfitColor(): Int =
        if (outfitColor != 0) outfitColor else CoreData.OUTFIT_COLORS[outfit.coerceIn(0, CoreData.OUTFIT_COLORS.lastIndex)].second

    fun effectiveSkinColor(): Int =
        if (skinColor != 0) skinColor else CoreData.SKIN_TONES[skin.coerceIn(0, CoreData.SKIN_TONES.lastIndex)].second

    fun effectiveHairColor(): Int = if (hairColor != 0) hairColor else 0xFF93A7C4.toInt()
    fun effectiveAccentColor(): Int = if (accentColor != 0) accentColor else 0xFFE23B3B.toInt()
    fun effectiveTrimColor(): Int = if (trimColor != 0) trimColor else 0xFFF2B234.toInt()
    fun effectiveBootColor(): Int = if (bootColor != 0) bootColor else 0xFF6B4A2B.toInt()
    fun effectiveEyeColor(): Int = if (eyeColor != 0) eyeColor else 0xFF1D2126.toInt()
    fun effectiveHatColor(): Int = if (hatColor != 0) hatColor else effectiveOutfitColor()
    fun effectiveCapeColor(): Int = if (capeColor != 0) capeColor else effectiveAccentColor()

    fun toSpritePalette(): Map<Char, Int> {
        val oc = effectiveOutfitColor()
        val sc = effectiveSkinColor()
        val hc = effectiveHairColor()
        val ac = effectiveAccentColor()
        val tc = effectiveTrimColor()
        val bc = effectiveBootColor()
        val ec = effectiveEyeColor()
        return mapOf(
            'R' to ac,
            'H' to hc,
            'h' to GameMath.blendColor(hc, android.graphics.Color.BLACK, 0.36f),
            'S' to sc,
            'm' to GameMath.blendColor(sc, android.graphics.Color.BLACK, 0.42f),
            'A' to oc,
            'a' to GameMath.blendColor(oc, android.graphics.Color.BLACK, 0.36f),
            'G' to tc,
            'D' to GameMath.blendColor(tc, android.graphics.Color.BLACK, 0.36f),
            'B' to bc,
            'b' to GameMath.blendColor(bc, android.graphics.Color.BLACK, 0.32f),
            'E' to ec
        )
    }
}

data class GearItem(
    val slot: String,
    val name: String,
    val tier: Int,
    val rarity: Int,
    val trait: String = "none",
    val setId: String = "",
    val pow: Int = 10,
    val dmgMul: Float = 0f,
    val pickMul: Float = 0f,
    val hpBonus: Int = 0,
    val defBonus: Float = 0f,
    val spdBonus: Int = 0,
    val critBonus: Float = 0f,
    val ench: String = "",
    val enchLvl: Int = 0
)

data class Quest(
    val kind: String,
    val label: String,
    val target: Int,
    val progress: Int = 0,
    val base: Int = 0,
    val matTier: Int = -1,
    val rewardGold: Int = 100,
    val rewardMat: Int = -1,
    val rewardMatAmt: Int = 0,
    val rewardPotions: Int = 0,
    val done: Boolean = false
)

data class DailyJob(
    val kind: String,
    val label: String,
    val amt: Int,
    val base: Int = 0,
    val tier: Int = 0,
    val gold: Int = 160,
    val claimed: Boolean = false
)

data class StructureEntity(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: String,
    val x: Float,
    val y: Float,
    val dim: String = "overworld",
    var stored: Int = 0,
    var signIdx: Int = 0
)

data class CropEntity(
    val id: String = UUID.randomUUID().toString().take(8),
    val kind: String,
    val x: Float,
    val y: Float,
    val dim: String = "overworld",
    var growth: Float = 0f,
    var moisture: Float = 70f,
    var hoed: Boolean = false
)

data class PetEntity(
    val id: String = UUID.randomUUID().toString().take(8),
    val kind: String,
    var name: String,
    var x: Float,
    var y: Float,
    var lvl: Int = 1,
    var xp: Int = 0,
    var mode: String = "follow" // follow / stay / guard
)

data class BossLogEntry(
    val num: Int,
    val name: String,
    val sprIdx: Int
)

data class HuntState(
    val species: String,
    val base: Int,
    val need: Int
)

data class GameStats(
    var kills: Int = 0,
    var mined: Int = 0,
    var goldEarned: Long = 0,
    var playTime: Double = 0.0,
    var fishCaught: Int = 0,
    var deepFish: Int = 0,
    var shinyCaught: Int = 0,
    var cooked: Int = 0,
    var harvested: Int = 0,
    var darkHarvests: Int = 0,
    var built: Int = 0,
    var forged: Int = 0,
    var tamed: Int = 0,
    var nightKills: Int = 0,
    var coldSwims: Float = 0f,
    var bellFragments: Int = 0,
    var pagesFound: Int = 0,
    var jobsDone: Int = 0,
    var huntsDone: Int = 0,
    var tonicsBrewed: Int = 0,
    var questsDone: Int = 0,
    var deaths: Int = 0,
    var chestsOpened: Int = 0,
    var gearFound: Int = 0,
    var gemsEarned: Int = 0,
    var goldenKills: Int = 0,
    var spicedCooked: Int = 0,
    var milled: Int = 0,
    var watered: Int = 0,
    var slept: Int = 0,
    var rides: Int = 0,
    var musicPlayed: Int = 0,
    var photos: Int = 0,
    var danced: Int = 0,
    var meteorsMined: Int = 0,
    var enchanted: Int = 0,
    var planted: Int = 0
)

data class WorldMeta(
    val id: String,
    val name: String,
    val seed: Int,
    val level: Int = 1,
    val depth: Int = 1,
    val bosses: Int = 0,
    val gold: Long = 0,
    val playSeconds: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

data class GameState(
    var worldId: String = "default",
    var worldName: String = "Verdant Home",
    var seed: Int = 42197,
    var x: Float = 0f,
    var y: Float = 72f,
    var face: Float = 0f,
    var dim: String = "overworld",
    var level: Int = 1,
    var xp: Long = 0,
    var points: Int = 0,
    var str: Int = 0,
    var vit: Int = 0,
    var agi: Int = 0,
    var hp: Float = 120f,
    var hunger: Float = 100f,
    var thirst: Float = 100f,
    var gold: Long = 45,
    var gems: Int = 1,
    var keys: Int = 0,
    var potions: Int = 3,
    var food: Int = 4,
    var meals: Int = 0,
    var meat: Int = 2,
    var fish: Int = 0,
    var seeds: Int = 4,
    var waterskinCharges: Int = 5,
    var canCharges: Int = 6,
    var toolMode: String = "sword",
    var selBlock: String = "blockWood",
    var auto: Boolean = false,
    var noAutoBoss: Boolean = false,
    var appearance: Appearance = Appearance(),
    val equip: MutableMap<String, Int> = mutableMapOf(
        "weapon" to 1, "pick" to 1, "armor" to 1, "boots" to 1, "amulet" to 1
    ),
    val inv: MutableMap<String, Int> = mutableMapOf("wood" to 8, "stone" to 6, "cloth" to 2),
    val items: MutableMap<String, Int> = mutableMapOf("herb" to 2),
    val pantry: MutableMap<String, Int> = mutableMapOf(),
    val stock: MutableMap<String, Int> = mutableMapOf("blockWood" to 2, "torch" to 1),
    val enchStones: MutableMap<String, Int> = mutableMapOf(),
    val skills: MutableMap<String, Int> = mutableMapOf(),
    val owned: MutableMap<String, Boolean> = mutableMapOf(),
    val charmLvl: MutableMap<String, Int> = mutableMapOf(),
    val relics: MutableMap<String, Int> = mutableMapOf(),
    val friendship: MutableMap<String, Int> = mutableMapOf("merchant" to 10, "farmer" to 10, "keeper" to 10),
    val buffs: MutableMap<String, Float> = mutableMapOf("w" to 0f, "a" to 0f, "b" to 0f),
    val gear: MutableList<GearItem> = mutableListOf(),
    val gearEq: MutableMap<String, Int> = mutableMapOf(
        "weapon" to -1, "pick" to -1, "armor" to -1, "boots" to -1, "amulet" to -1
    ),
    val quests: MutableList<Quest> = mutableListOf(),
    val structures: MutableList<StructureEntity> = mutableListOf(),
    val crops: MutableList<CropEntity> = mutableListOf(),
    val pets: MutableList<PetEntity> = mutableListOf(),
    val bossLog: MutableList<BossLogEntry> = mutableListOf(),
    val seenBiomes: MutableSet<String> = mutableSetOf("plains"),
    val seenMobs: MutableSet<String> = mutableSetOf(),
    val dexFish: MutableSet<String> = mutableSetOf(),
    val dexCrops: MutableSet<String> = mutableSetOf(),
    val dimsVisited: MutableSet<String> = mutableSetOf("overworld"),
    val storySeen: MutableSet<String> = mutableSetOf(),
    val storyFlags: MutableMap<String, String> = mutableMapOf(),
    val storyLog: MutableList<String> = mutableListOf(),
    val pagesRead: MutableSet<Int> = mutableSetOf(),
    val storageMats: MutableMap<String, Int> = mutableMapOf(),
    val storagePantry: MutableMap<String, Int> = mutableMapOf(),
    val parts: MutableMap<String, Int> = mutableMapOf(),
    val seenChunks: MutableSet<String> = mutableSetOf(),
    val shinyFish: MutableSet<String> = mutableSetOf(),
    val trialMedals: MutableSet<String> = mutableSetOf(),
    val dexMile: MutableSet<String> = mutableSetOf(),
    val achievements: MutableSet<String> = mutableSetOf(),
    var books: Int = 0,
    var maps: Int = 0,
    var hasTreasure: Boolean = false,
    var treasureX: Float = 0f,
    var treasureY: Float = 0f,
    var homeCharmCd: Float = 0f,
    var lastWorkoutDay: Int = 0,
    var selCrop: String = "wheat",
    var rankShown: Int = 0,
    var guideDone: Boolean = false,
    var bountyDay: Int = 0,
    var bountyBase: Int = 0,
    var bountyTarget: Int = 10,
    var bountyClaimed: Boolean = false,
    var rodGrade: Int = -1,
    var bossNum: Int = 1,
    var defeatedBosses: Int = 0,
    var nextBossAt: Float = 1350f,
    var ascensions: Int = 0,
    var echoes: Int = 0,
    var ngPlus: Int = 0,
    var townRep: Int = 0,
    var tidePages: Int = 0,
    var questlineStage: Int = 0,
    var questlineDone: Boolean = false,
    var delveBest: Int = 0,
    var rushBest: Int = 0,
    var bellTrialBest: Int = 0,
    var dayCount: Int = 1,
    var timeOfDay: Float = 0.25f, // 0..1 (0.25 morning, 0.5 noon, 0.78 dusk, 0.95 midnight)
    var weather: String = "clear", // clear, rain, storm, heatwave, snow
    var dailyGiftDay: Int = 0,
    var streakLastDay: String = "",
    var streakCount: Int = 0,
    var streakBest: Int = 0,
    var jobsDay: Int = 0,
    val jobs: MutableList<DailyJob> = mutableListOf(),
    var hunt: HuntState? = null,
    var guideStep: Int = 0,
    val stats: GameStats = GameStats()
)

data class PlayerStats(
    val maxHp: Float = 120f,
    val dmg: Float = 14f,
    val pickPower: Float = 12f,
    val def: Float = 2f,
    val speed: Float = 190f,
    val crit: Float = 0.08f,
    val goldMul: Float = 1f,
    val xpMul: Float = 1f,
    val lifesteal: Float = 0f,
    val burnFrac: Float = 0f,
    val frostSlow: Boolean = false
)

/* --- Runtime-only world entities --- */

data class ResourceNode(
    val id: Int,
    val kind: String, // tree, rock, ore, crystal, berry, pond, dig, chest, meteor
    val x: Float,
    val y: Float,
    val tier: Int = 0,
    var hp: Float = 30f,
    val maxHp: Float = 30f,
    var deadUntil: Float = 0f,
    val treeSprite: String = "pine",
    val treePal: Map<Char, Int>? = null,
    var hitShake: Float = 0f
)

data class EnemyEntity(
    val id: Int,
    val def: EnemyDef,
    var x: Float,
    var y: Float,
    val lvl: Int,
    val elite: Boolean = false,
    val golden: Boolean = false,
    val nightSpawn: Boolean = false,
    var hp: Float,
    val maxHp: Float,
    val dmg: Float,
    val spd: Float,
    var atkCd: Float = 0f,
    var shootCd: Float = 2f,
    var wanderT: Float = 0f,
    var wx: Float = x,
    var wy: Float = y,
    var flash: Float = 0f,
    var wob: Float = 0f,
    var burnT: Float = 0f,
    var burnDps: Float = 0f,
    var slowT: Float = 0f,
    var dead: Boolean = false
)

data class PassiveEntity(
    val id: Int,
    val kind: String,
    var x: Float,
    var y: Float,
    var wanderT: Float = 0f,
    var wx: Float = x,
    var wy: Float = y,
    var wob: Float = 0f,
    var prodReady: Boolean = true,
    var dead: Boolean = false
)

data class BossEntity(
    val bossNum: Int,
    val name: String,
    val sprIdx: Int,
    val pal: Map<Char, Int>,
    val lvl: Int,
    var x: Float,
    var y: Float,
    var hp: Float,
    val maxHp: Float,
    val dmg: Float,
    val spd: Float,
    val modifier: String = "",
    var atkCd: Float = 0f,
    var shootT: Float = 3.5f,
    var summonT: Float = 8f,
    var flash: Float = 0f,
    var wob: Float = 0f,
    var burnT: Float = 0f,
    var burnDps: Float = 0f,
    var dead: Boolean = false
)

data class Projectile(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    var life: Float,
    val dmg: Float,
    val r: Float,
    val color: Int,
    val hostile: Boolean = true
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val color: Int
)

data class Floater(
    var x: Float,
    var y: Float,
    val text: String,
    val color: Int,
    val size: Float,
    var life: Float = 0f,
    val maxLife: Float = 1.0f
)

data class WanderingMerchant(
    var x: Float = 260f,
    var y: Float = 180f,
    var active: Boolean = false,
    var timer: Float = 0f
)

data class PeerAvatar(
    val name: String,
    val x: Float,
    val y: Float,
    val face: Float,
    val level: Int,
    val outfit: Int,
    val skin: Int = 0,
    val hat: Int = 0,
    val dim: String,
    val hpFrac: Float,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val swinging: Boolean = false,
    val downed: Boolean = false,
    val emoteText: String = "",
    val emoteUntilMs: Long = 0L,
    val hurtFlashUntilMs: Long = 0L,
    val customAppearance: Appearance? = null,
    val lastSeenMs: Long
)

data class ActiveDialog(
    val sceneId: String,
    val title: String,
    val panels: MutableList<StoryPanel>,
    var idx: Int = 0,
    var replay: Boolean = false,
    val npcId: String? = null
)

data class WorldChunk(
    val cx: Int,
    val cy: Int,
    val nodes: MutableList<ResourceNode> = mutableListOf(),
    val enemies: MutableList<EnemyEntity> = mutableListOf(),
    val passives: MutableList<PassiveEntity> = mutableListOf(),
    var lastUsed: Float = 0f
)

object GameMath {
    const val CHUNK = 360f
    const val REGION = 1440f
    const val DIST_SCALE = 12f
    const val DEPTH_DIST = 1800f

    fun clamp(v: Float, a: Float, b: Float): Float = if (v < a) a else if (v > b) b else v
    fun clampD(v: Double, a: Double, b: Double): Double = if (v < a) a else if (v > b) b else v
    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    fun dist2(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = ax - bx
        val dy = ay - by
        return dx * dx + dy * dy
    }

    fun fmt(n: Number): String {
        val v = n.toLong()
        return when {
            v >= 1_000_000_000L -> String.format("%.2fB", v / 1_000_000_000.0)
            v >= 1_000_000L -> String.format("%.2fM", v / 1_000_000.0)
            v >= 10_000L -> String.format("%.1fk", v / 1_000.0)
            else -> v.toString()
        }
    }

    fun hash2(x: Int, y: Int, s: Int): Double {
        var h = x * 374761393 + y * 668265263 + s * 974634211
        h = (h xor (h ushr 13)) * 1274126177
        val u = (h xor (h ushr 16)).toLong() and 0xFFFFFFFFL
        return u.toDouble() / 4294967296.0
    }

    fun mulberry32(seed: Int): () -> Double {
        var a = seed
        return {
            a += 0x6D2B79F5
            var t = (a xor (a ushr 15)) * (1 or a)
            t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
            val u = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
            u.toDouble() / 4294967296.0
        }
    }

    fun hslColor(hDeg: Float, satPct: Float, ligPct: Float): Int {
        val h = ((hDeg % 360f) + 360f) % 360f
        val s = (satPct / 100f).coerceIn(0f, 1f)
        val l = (ligPct / 100f).coerceIn(0f, 1f)
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val x = c * (1f - kotlin.math.abs(((h / 60f) % 2f) - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color.argb(
            255,
            ((r + m) * 255f).toInt().coerceIn(0, 255),
            ((g + m) * 255f).toInt().coerceIn(0, 255),
            ((b + m) * 255f).toInt().coerceIn(0, 255)
        )
    }

    fun blendColor(c1: Int, c2: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val r = (Color.red(c1) * (1f - f) + Color.red(c2) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * (1f - f) + Color.green(c2) * f).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * (1f - f) + Color.blue(c2) * f).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }

    fun levelScale(lvl: Int, ngPlus: Int = 0): Double {
        val l = (lvl - 1).coerceAtLeast(0).toDouble()
        return (1.0 + l * 0.62 + l.pow(1.55) * 0.045) * (1.0 + ngPlus * 0.5)
    }

    fun xpNextFor(level: Int): Long = Math.round(35.0 * level.toDouble().pow(1.32) + 20.0)
    fun depthAt(x: Float, y: Float): Int = floor(kotlin.math.hypot(x.toDouble(), y.toDouble()) / DEPTH_DIST).toInt() + 1
    fun worldAt(x: Float, y: Float): Int = ((depthAt(x, y) - 1) / 4) + 1
    fun metersAt(x: Float, y: Float): Int = floor(kotlin.math.hypot(x.toDouble(), y.toDouble()) / DIST_SCALE).toInt()
    fun oreCapTier(depth: Int): Int = (2 + depth / 2).coerceIn(2, 10)
    fun highestTierAtDepth(depth: Int): Int = (1 + (depth - 1) / 2 + if (depth >= 3) 1 else 0).coerceIn(1, 10)
}
