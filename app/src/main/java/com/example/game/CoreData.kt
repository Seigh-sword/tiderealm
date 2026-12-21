package com.example.game

import android.graphics.Color
import kotlin.math.floor

data class MaterialDef(val id: String, val name: String, val tier: Int, val value: Int, val sprite: String = "gem")
data class EquipSlotDef(val id: String, val name: String, val sprite: String, val desc: String)
data class EnemyDef(val name: String, val hp: Float, val dmg: Float, val spd: Float, val ranged: Boolean = false, val spritePlan: String = "blob", val pal: Map<Char, Int>? = null, val scale: Float = 1f)
data class BiomeWeights(val tree: Float, val rock: Float, val ore: Float, val crystal: Float, val berry: Float, val pond: Float, val dig: Float)
data class BiomeDef(
    val id: String,
    val name: String,
    val ground: Int,
    val ground2: Int,
    val decor: String,
    val water: Boolean = false,
    val treeSprite: String = "pine",
    val treePal: Map<Char, Int>? = null,
    val weights: BiomeWeights,
    val enemies: List<EnemyDef>
)
data class BossRosterDef(
    val name: String,
    val title: String,
    val sprIdx: Int,
    val pal: Map<Char, Int>,
    val hpMul: Float,
    val dmgMul: Float,
    val spdMul: Float
)
data class RodDef(val id: String, val grade: Int, val name: String, val bite: Float, val rare: Float, val desc: String)
data class FishDef(val id: String, val name: String, val rare: Boolean = false, val valGold: Int = 25)
data class CropDef(val id: String, val name: String, val fam: String, val speed: Float, val color: Int, val tall: Boolean = false, val ing: String? = null, val amt: Int = 2, val xp: Int = 6, val season: Int = 0)
data class DishDef(val id: String, val name: String, val hunger: Float, val heal: Float, val thirst: Float, val buff: String, val secs: Float, val value: Int)
data class CraftCost(val gold: Long = 0, val mats: Map<String, Int> = emptyMap(), val items: Map<String, Int> = emptyMap())
data class CraftDef(val id: String, val name: String, val desc: String, val rodGrade: Int = -1, val unique: Boolean = false, val cost: CraftCost, val category: String = "gear")
data class CookDef(val id: String, val name: String, val need: Map<String, Int>, val yieldAmt: Int = 1, val dishId: String? = null, val desc: String = "")
data class SkillDef(val id: String, val tree: String, val name: String, val desc: String, val max: Int = 3)
data class EchoRelicDef(val id: String, val name: String, val desc: String, val cost: Int, val max: Int = 5)
data class GearSetDef(val id: String, val name: String, val desc: String)
data class GearTraitDef(val id: String, val label: String)
data class QuestlineStage(val title: String, val desc: String, val lore: String, val progText: (GameState) -> String, val check: (GameState) -> Boolean)
data class NpcDef(val id: String, val name: String, val x: Float, val y: Float, val seed: Float, val color: Int, val pal: Map<Char, Int>, val role: String, val pitch: Float, val rate: Float)
data class ForgeEntry(val id: String, val cat: String, val name: String, val desc: String, val slot: String = "", val tier: Int = 0, val charm: String = "", val block: String = "", val struct: String = "", val supply: String = "", val trait: String = "")
data class StoryChoice(val label: String, val setFlags: Map<String, String> = emptyMap(), val log: String? = null, val gold: Long = 0, val gems: Int = 0, val reply: List<StoryPanel> = emptyList())
data class StoryPanel(val sp: String, val text: String, val who: String? = null, val spr: String? = null, val boss: Int = 0, val cond: ((Map<String, String>) -> Boolean)? = null, val choices: List<StoryChoice>? = null)
data class StoryScene(val id: String, val title: String, val panels: List<StoryPanel>)

object CoreData {
    private val EYE = Color.parseColor("#1D2126")
    private val WHITE = Color.WHITE

    private fun pal(b: String, d: String, l: String, a: String, e: Int = EYE, w: Int = WHITE): Map<Char, Int> = mapOf(
        'B' to Color.parseColor(b),
        'D' to Color.parseColor(d),
        'L' to Color.parseColor(l),
        'A' to Color.parseColor(a),
        'E' to e,
        'W' to w
    )

    val TIER_COLORS: List<Triple<Int, Int, Int>> = listOf(
        Triple(0xFF57A85E.toInt(), 0xFF2C6E35.toInt(), 0xFFB7E8B0.toInt()),
        Triple(0xFF9AA3AD.toInt(), 0xFF5F6873.toInt(), 0xFFEEF2F6.toInt()),
        Triple(0xFFE07B39.toInt(), 0xFF9A4A15.toInt(), 0xFFFFB27A.toInt()),
        Triple(0xFFCFD6DD.toInt(), 0xFF8A97A8.toInt(), 0xFFFFFFFF.toInt()),
        Triple(0xFFF2C531.toInt(), 0xFFB97E14.toInt(), 0xFFFFE9A8.toInt()),
        Triple(0xFF3FD2E6.toInt(), 0xFF1F7D8F.toInt(), 0xFFC9F5FF.toInt()),
        Triple(0xFF5B8DEF.toInt(), 0xFF2B4FA3.toInt(), 0xFFA8C8FF.toInt()),
        Triple(0xFFF08A2E.toInt(), 0xFF9A4A12.toInt(), 0xFFFFB27A.toInt()),
        Triple(0xFFA06EE8.toInt(), 0xFF5F3AA8.toInt(), 0xFFC9A8FF.toInt()),
        Triple(0xFFFFD94D.toInt(), 0xFFD9A41F.toInt(), 0xFFFFF3C4.toInt()),
        Triple(0xFFFFFFFF.toInt(), 0xFF3FD2E6.toInt(), 0xFFFFE9F5.toInt())
    )

    fun gemPalForTier(tier: Int): Map<Char, Int> {
        val c = TIER_COLORS[tier.coerceIn(0, TIER_COLORS.lastIndex)]
        return mapOf('C' to c.first, 'c' to c.second, 'W' to c.third)
    }

    val MATERIALS: List<MaterialDef> = listOf(
        MaterialDef("wood", "Wood", 0, 1, "log"),
        MaterialDef("stone", "Stone", 1, 2, "rock"),
        MaterialDef("copper", "Copper", 2, 4),
        MaterialDef("iron", "Iron", 3, 8),
        MaterialDef("gold", "Gold Ore", 4, 16),
        MaterialDef("crystal", "Crystal", 5, 32),
        MaterialDef("mythril", "Mythril", 6, 60),
        MaterialDef("dragonite", "Dragonite", 7, 110),
        MaterialDef("voidstone", "Voidstone", 8, 190),
        MaterialDef("starsteel", "Starsteel", 9, 320),
        MaterialDef("infinity", "Infinity Shard", 10, 550),
        MaterialDef("cloth", "Cloth", 11, 20, "cloth"),
        MaterialDef("starshard", "Starshard", 12, 260, "star")
    )
    val MAT_BY_ID = MATERIALS.associateBy { it.id }

    val EQUIP_SLOTS = listOf(
        EquipSlotDef("weapon", "Weapon", "sword", "Attack damage"),
        EquipSlotDef("pick", "Pickaxe", "pick", "Mining power"),
        EquipSlotDef("armor", "Armor", "shield", "Max HP + defense"),
        EquipSlotDef("boots", "Boots", "boots", "Move speed + dash"),
        EquipSlotDef("amulet", "Amulet", "amulet", "Damage %, HP, crit")
    )

    val OUTFIT_COLORS = listOf(
        "AZURE" to Color.parseColor("#3F6FD8"),
        "CRIMSON" to Color.parseColor("#D83A4A"),
        "EMERALD" to Color.parseColor("#3AA85E"),
        "GOLD" to Color.parseColor("#E8B83A"),
        "VIOLET" to Color.parseColor("#8A5FD8"),
        "ROSE" to Color.parseColor("#E878A8"),
        "MIDNIGHT" to Color.parseColor("#3A3A5E")
    )
    val SKIN_TONES = listOf(
        "PALE" to Color.parseColor("#F8DCC0"),
        "TAN" to Color.parseColor("#F7B27A"),
        "BRONZE" to Color.parseColor("#C98A54"),
        "DEEP" to Color.parseColor("#8A5A34")
    )
    val HAT_STYLES = listOf("NONE", "CAP", "HOOD", "CROWN", "LEAF", "FLOWER", "WIZARD", "HORNS", "HALO", "BANDANA")
    val CAPE_STYLES = listOf("NONE", "SHORT", "LONG", "ROYAL", "TATTERED", "WINGS", "SCARF")
    val AURA_STYLES = listOf("NONE", "EMBER", "FROST", "GOLD", "SHADOW", "SPARK", "NATURE")
    val WEAPON_GLOWS = listOf(
        "NONE" to 0,
        "ICE" to Color.parseColor("#67E8F9"),
        "FIRE" to Color.parseColor("#FF6B35"),
        "HOLY" to Color.parseColor("#FFD94D"),
        "VOID" to Color.parseColor("#C084FC"),
        "TOXIC" to Color.parseColor("#4ADE80")
    )
    val HERO_TITLES = listOf("", "TIDE WALKER", "KNIGHT", "MAGE", "RANGER", "SLAYER", "FARMER", "CHAMPION", "GHOST")
    val CUSTOM_SWATCHES = listOf(
        Color.parseColor("#F8FAFC"), Color.parseColor("#93A7C4"), Color.parseColor("#475569"), Color.parseColor("#1D2126"),
        Color.parseColor("#E23B3B"), Color.parseColor("#FF6B35"), Color.parseColor("#F2B234"), Color.parseColor("#FFE980"),
        Color.parseColor("#4ADE80"), Color.parseColor("#2A9D8F"), Color.parseColor("#67E8F9"), Color.parseColor("#3F6FD8"),
        Color.parseColor("#6366F1"), Color.parseColor("#A855F7"), Color.parseColor("#EC4899"), Color.parseColor("#8A5A34"),
        Color.parseColor("#F8DCC0"), Color.parseColor("#F7B27A"), Color.parseColor("#C98A54"), Color.parseColor("#5B3A29")
    )
    val HERO_PRESETS = listOf(
        "KNIGHT" to Appearance(
            outfit = 0, skin = 1, hat = 0, title = "KNIGHT",
            outfitColor = Color.parseColor("#3F6FD8"), hairColor = Color.parseColor("#93A7C4"),
            accentColor = Color.parseColor("#E23B3B"), trimColor = Color.parseColor("#F2B234"),
            bootColor = Color.parseColor("#4A2F18"), capeStyle = 2, capeColor = Color.parseColor("#B91C1C"),
            auraStyle = 0, weaponGlow = 3, heightScale = 1.04f, widthScale = 1.08f
        ),
        "MAGE" to Appearance(
            outfit = 4, skin = 0, hat = 6, title = "MAGE",
            outfitColor = Color.parseColor("#6D28D9"), hairColor = Color.parseColor("#E2E8F0"),
            accentColor = Color.parseColor("#67E8F9"), trimColor = Color.parseColor("#FDE047"),
            eyeColor = Color.parseColor("#67E8F9"), hatColor = Color.parseColor("#4C1D95"),
            capeStyle = 2, capeColor = Color.parseColor("#3B0764"),
            auraStyle = 2, weaponGlow = 1, heightScale = 1.0f, widthScale = 0.94f
        ),
        "RANGER" to Appearance(
            outfit = 2, skin = 2, hat = 2, title = "RANGER",
            outfitColor = Color.parseColor("#2F855A"), hairColor = Color.parseColor("#78350F"),
            accentColor = Color.parseColor("#A3E635"), trimColor = Color.parseColor("#B45309"),
            hatColor = Color.parseColor("#1E4E34"), capeStyle = 1, capeColor = Color.parseColor("#276749"),
            auraStyle = 6, weaponGlow = 5, heightScale = 1.02f, widthScale = 0.96f
        ),
        "ROYAL" to Appearance(
            outfit = 3, skin = 1, hat = 3, title = "CHAMPION",
            outfitColor = Color.parseColor("#E8B83A"), hairColor = Color.parseColor("#F8FAFC"),
            accentColor = Color.parseColor("#EC4899"), trimColor = Color.parseColor("#FFFFFF"),
            hatColor = Color.parseColor("#FFD94D"), capeStyle = 3, capeColor = Color.parseColor("#9D174D"),
            auraStyle = 3, weaponGlow = 3, heightScale = 1.06f, widthScale = 1.02f
        ),
        "DEMON" to Appearance(
            outfit = 1, skin = 3, hat = 7, title = "SLAYER",
            outfitColor = Color.parseColor("#7F1D1D"), hairColor = Color.parseColor("#18181B"),
            accentColor = Color.parseColor("#FF6B35"), trimColor = Color.parseColor("#F97316"),
            eyeColor = Color.parseColor("#FF3B3B"), hatColor = Color.parseColor("#1E1B24"),
            capeStyle = 5, capeColor = Color.parseColor("#450A0A"),
            auraStyle = 1, weaponGlow = 2, heightScale = 1.1f, widthScale = 1.1f
        ),
        "ANGEL" to Appearance(
            outfit = 0, skin = 0, hat = 8, title = "TIDE WALKER",
            outfitColor = Color.parseColor("#E2E8F0"), hairColor = Color.parseColor("#FDE68A"),
            accentColor = Color.parseColor("#38BDF8"), trimColor = Color.parseColor("#FFD94D"),
            eyeColor = Color.parseColor("#38BDF8"), hatColor = Color.parseColor("#FFD94D"),
            capeStyle = 5, capeColor = Color.parseColor("#F8FAFC"),
            auraStyle = 3, weaponGlow = 3, heightScale = 1.0f, widthScale = 0.96f
        )
    )

    val ENEMY_SPRITES: MutableMap<String, EnemyDef> = mutableMapOf(
        "Wolf" to EnemyDef("Wolf", 26f, 6f, 95f, false, "quad", pal("#8D7B64", "#5D4F3D", "#B7A68B", "#2B2620")),
        "Boar" to EnemyDef("Boar", 34f, 7f, 80f, false, "quad", pal("#6E4F35", "#453222", "#96795A", "#E8DCC3")),
        "Slime" to EnemyDef("Slime", 20f, 5f, 62f, false, "blob", pal("#58B368", "#2F7D43", "#9FE8AE", "#14532D")),
        "Bear" to EnemyDef("Bear", 44f, 9f, 74f, false, "quad", pal("#7A5636", "#4C3520", "#A37C52", "#3A2A1A"), 1.25f),
        "Fox" to EnemyDef("Fox", 26f, 7f, 108f, false, "quad", pal("#E07B39", "#A64F1D", "#FFB27A", "#5B3312")),
        "Widow" to EnemyDef("Widow", 24f, 8f, 92f, false, "bug", pal("#2E2430", "#171119", "#57455F", "#E23B3B")),
        "Scorpion" to EnemyDef("Scorpion", 28f, 9f, 88f, false, "bug", pal("#D99A2B", "#9A6A15", "#F2C56B", "#7C4A12")),
        "Sand Viper" to EnemyDef("Sand Viper", 24f, 8f, 96f, true, "serpent", pal("#CBB83F", "#8F7F22", "#EEE08A", "#7C2D12")),
        "Beetle" to EnemyDef("Beetle", 40f, 7f, 66f, false, "bug", pal("#2F6F6A", "#1B4442", "#5DA89F", "#D9F2EC")),
        "Polar Bear" to EnemyDef("Polar Bear", 50f, 11f, 78f, false, "quad", pal("#EEF3F7", "#B9C7D4", "#FFFFFF", "#33505F"), 1.25f),
        "Frost Seal" to EnemyDef("Frost Seal", 30f, 7f, 70f, false, "blob", pal("#BFE3EA", "#7FB3C4", "#FFFFFF", "#2B6B7D")),
        "Tundra Wolf" to EnemyDef("Tundra Wolf", 30f, 9f, 104f, false, "quad", pal("#DFE7EE", "#9FB0C0", "#FFFFFF", "#41586B")),
        "Bog Toad" to EnemyDef("Bog Toad", 32f, 8f, 72f, false, "blob", pal("#7DA85A", "#4C6B34", "#B7D68F", "#5B3A16"), 1.15f),
        "Blood Swarm" to EnemyDef("Blood Swarm", 18f, 6f, 118f, false, "flyer", pal("#C23B4E", "#7D1F31", "#F08A9A", "#410D18"), 0.8f),
        "Swamp Gator" to EnemyDef("Swamp Gator", 52f, 12f, 76f, false, "quad", pal("#5D7D4A", "#3A522C", "#8FAE76", "#24351A"), 1.2f),
        "Jungle Ape" to EnemyDef("Jungle Ape", 36f, 9f, 98f, false, "humanoid", pal("#8A5A35", "#5B3A20", "#B3805A", "#3A2413")),
        "Panther" to EnemyDef("Panther", 30f, 11f, 116f, false, "quad", pal("#3A3348", "#211C2E", "#5D5475", "#E8E2FF")),
        "Venom Parrot" to EnemyDef("Venom Parrot", 22f, 8f, 102f, true, "flyer", pal("#5DB85D", "#2F7D3A", "#A5E8A5", "#E23B3B")),
        "Imp" to EnemyDef("Imp", 30f, 10f, 92f, true, "humanoid", pal("#E0653A", "#9C3D1C", "#FFB27A", "#FFD94D")),
        "Magma Lizard" to EnemyDef("Magma Lizard", 42f, 11f, 84f, false, "serpent", pal("#D95F2E", "#8F3413", "#FF9A5C", "#FFD94D")),
        "Fire Elemental" to EnemyDef("Fire Elemental", 38f, 12f, 74f, false, "blob", pal("#F2762E", "#B33A12", "#FFC46B", "#FFE9A8")),
        "Crystalimp" to EnemyDef("Crystalimp", 34f, 10f, 88f, true, "humanoid", pal("#9A6EE8", "#5F3AA8", "#C9A8FF", "#67E8F9")),
        "Bone Horror" to EnemyDef("Bone Horror", 46f, 12f, 78f, false, "humanoid", pal("#E8E4D8", "#A89F8A", "#FFFFFF", "#3A362C")),
        "Zombie" to EnemyDef("Zombie", 38f, 9f, 66f, false, "humanoid", pal("#6F9A52", "#3F6128", "#A8D88A", "#20301A"), 1.05f),
        "Skeleton" to EnemyDef("Skeleton", 28f, 10f, 84f, true, "humanoid", pal("#E8E8E0", "#A8A898", "#FFFFFF", "#4A4A42")),
        "Echo Bat" to EnemyDef("Echo Bat", 24f, 9f, 122f, false, "flyer", pal("#6B5CA8", "#40336E", "#9A8AD4", "#FFD0DA")),
        "Void Stalker" to EnemyDef("Void Stalker", 40f, 13f, 96f, true, "humanoid", pal("#4A4468", "#2A2440", "#7D76A8", "#A3E635")),
        "Wraith" to EnemyDef("Wraith", 36f, 12f, 90f, false, "ghost", pal("#CFE8F2", "#8AB6C9", "#FFFFFF", "#1D4B5F")),
        "Void Wisp" to EnemyDef("Void Wisp", 28f, 11f, 110f, true, "ghost", pal("#9A6EE8", "#5F3AA8", "#C9A8FF", "#FFE9A8")),
        "Sky Hawk" to EnemyDef("Sky Hawk", 30f, 11f, 122f, false, "flyer", pal("#A8875E", "#6E5638", "#D9C39A", "#2B2118")),
        "Wyrmling" to EnemyDef("Wyrmling", 48f, 13f, 86f, true, "dragon", pal("#4FAE8A", "#2C6E54", "#8FD4B5", "#FFD94D")),
        "Storm Pixie" to EnemyDef("Storm Pixie", 24f, 10f, 106f, true, "flyer", pal("#7AD7E8", "#3F9DB8", "#C9F5FF", "#FFD94D"), 0.8f),
        "Reef Snapper" to EnemyDef("Reef Snapper", 36f, 10f, 104f, false, "serpent", pal("#2FB8A8", "#177A6E", "#8AE8D8", "#FFD94D")),
        "Deep Lurker" to EnemyDef("Deep Lurker", 44f, 12f, 88f, true, "ghost", pal("#2B6B7D", "#123442", "#7AD7E8", "#FFD94D")),
        "Tide Horror" to EnemyDef("Tide Horror", 52f, 13f, 76f, false, "humanoid", pal("#3A5F7D", "#1A2E44", "#8AD7E8", "#FF7878")),
        "Lake Toad" to EnemyDef("Lake Toad", 30f, 8f, 84f, false, "blob", pal("#5DA89F", "#2F6E6A", "#9FE8DE", "#24351A")),
        "Mirror Duck" to EnemyDef("Mirror Duck", 24f, 7f, 98f, false, "flyer", pal("#E8F2F8", "#9FB0C0", "#FFFFFF", "#F2B234"), 0.8f),
        "Lake Serpent" to EnemyDef("Lake Serpent", 42f, 11f, 92f, true, "serpent", pal("#3F9DB8", "#1F5F73", "#8AD7E8", "#FFE9A8"))
    )

    val ZOMBIE_DEF: EnemyDef get() = ENEMY_SPRITES["Zombie"]!!
    val SKELETON_DEF: EnemyDef get() = ENEMY_SPRITES["Skeleton"]!!

    val GENERATED_MOBS: List<EnemyDef> = run {
        val cores = listOf(
            "Hound" to "quad", "Raptor" to "quad", "Beetle" to "bug", "Serpent" to "serpent", "Wisp" to "ghost",
            "Golem" to "humanoid", "Stalker" to "quad", "Crawler" to "bug", "Horror" to "humanoid", "Snapper" to "serpent",
            "Leech" to "serpent", "Roc" to "flyer", "Imp" to "humanoid", "Brute" to "humanoid", "Spinner" to "bug",
            "Burrower" to "quad", "Glider" to "flyer", "Maw" to "blob", "Sentinel" to "humanoid", "Reaver" to "quad",
            "Husk" to "ghost", "Drake" to "dragon", "Mite" to "bug", "Lurker" to "blob", "Tyrant" to "dragon"
        )
        val prefixes = listOf(
            "Ashen", "Void", "Iron", "Storm", "Thorn", "Grave", "Ember", "Frost", "Night", "Bone",
            "Crystal", "Silent", "Gilded", "Rotting", "Starless", "Crimson", "Pale", "Ancient", "Howling", "Sunken",
            "Umbral", "Electric", "Mossy", "Golden", "Hollow", "Scarlet", "Lunar", "Solar", "Broken", "Eternal"
        )
        val list = ArrayList<EnemyDef>(150)
        val used = HashSet(ENEMY_SPRITES.keys)
        for (i in 0 until 150) {
            val core = cores[i % cores.size]
            val pre = prefixes[(i / cores.size) % prefixes.size]
            var nm = "$pre ${core.first}"
            if (!used.add(nm)) nm = "$nm MK$i"
            val plan = core.second
            val hue = ((i * 97 + 40) % 360).toFloat()
            val p = mapOf(
                'B' to GameMath.hslColor(hue, 50f, 45f),
                'D' to GameMath.hslColor(hue, 55f, 28f),
                'L' to GameMath.hslColor(hue, 65f, 68f),
                'A' to GameMath.hslColor((hue + 140f) % 360f, 80f, 75f),
                'E' to WHITE, 'W' to WHITE
            )
            val baseStats = when (plan) {
                "blob" -> Triple(22f, 5f, 62f)
                "quad" -> Triple(30f, 7f, 95f)
                "bug" -> Triple(26f, 8f, 90f)
                "serpent" -> Triple(24f, 8f, 92f)
                "flyer" -> Triple(22f, 7f, 110f)
                "humanoid" -> Triple(34f, 9f, 80f)
                "ghost" -> Triple(26f, 9f, 95f)
                else -> Triple(48f, 12f, 85f)
            }
            val ranged = (plan == "serpent" && i % 3 == 0) || (plan == "ghost" && i % 4 == 0) || plan == "dragon"
            val def = EnemyDef(nm, baseStats.first + (i % 7), baseStats.second, baseStats.third, ranged, plan, p)
            ENEMY_SPRITES[nm] = def
            list.add(def)
        }
        list
    }

    val PASSIVE_SPRITES: Map<String, Pair<String, Map<Char, Int>>> = mapOf(
        "sheep" to ("quad" to pal("#EEF2F6", "#B9C7D4", "#FFFFFF", "#5F6873")),
        "cow" to ("quad" to pal("#A8764A", "#6E4520", "#E8D5B8", "#F28AA0")),
        "chicken" to ("flyer" to pal("#F4F1E6", "#C9C2B2", "#FFFFFF", "#E23B3B")),
        "horse" to ("quad" to pal("#9A6A45", "#5F3D20", "#C48A5A", "#2B2118")),
        "camel" to ("quad" to pal("#D9B06B", "#A97C3D", "#F2D9A8", "#8A5A33")),
        "penguin" to ("flyer" to pal("#2B3440", "#171E28", "#FFFFFF", "#F2762E")),
        "pig" to ("quad" to pal("#F2A0B5", "#C96E87", "#FFD0DD", "#A34A63")),
        "rabbit" to ("quad" to pal("#B8B0A4", "#7D7568", "#E8E2D4", "#E23B5A")),
        "duck" to ("flyer" to pal("#F4F1E6", "#C9C2B2", "#FFFFFF", "#F2B234")),
        "goat" to ("quad" to pal("#E8E0CC", "#A89A7D", "#FFF6E0", "#5F4A2B")),
        "deer" to ("quad" to pal("#A8764A", "#6E4520", "#D9B06B", "#FFFFFF")),
        "turtle" to ("blob" to pal("#5DA85A", "#2F6E35", "#9FE8AE", "#8A6A4A")),
        "llama" to ("quad" to pal("#F0E8DA", "#C0B096", "#FFFFFF", "#8A5A33")),
        "donkey" to ("quad" to pal("#8A8A94", "#55555F", "#C0C0C8", "#2B2118"))
    )

    val BOSS_SPRITE_PLANS = listOf("demon", "dragon", "skullKing", "robot")
    val BOSS_CYCLE_WORDS = listOf("Ascended", "Eternal", "Ancient", "Undying", "Godlike", "Infinite")

    val BOSS_ROSTER: List<BossRosterDef> = run {
        val first50 = mutableListOf(
            "Zarathok", "Morgath", "Vexilla", "Korgh", "Thalassa", "Urzul", "Mephith", "Orvand", "Sylthara", "Grumbach",
            "Nyxara", "Vorath", "Helka", "Draumund", "Iskara", "Fenrisul", "Moltress", "Kaelthar", "Ymirath", "Zexul",
            "Ashkar", "Belmoira", "Cinderax", "Dreadmoth", "Emberlyn", "Frostmaw", "Gloomspire", "Hollowrex", "Ironveil", "Jormunde",
            "Kaazul", "Lilithra", "Morvain", "Nythara", "Obsidrax", "Pyralis", "Quorath", "Rimefang", "Sylvaris", "Threnos",
            "Umbralith", "Vexmore", "Wraithon", "Xylathar", "Ysolde", "Zephyrax", "Avarice", "Brakkoth", "Chernova", "Duskmaul"
        )
        val titles50 = mutableListOf(
            "the Shatterer", "Devourer of Dawn", "the Thousand Screams", "Breaker of Chains", "the Last Shadow",
            "Eater of Stars", "the Grave King", "Mother of Ruin", "the Mountain That Walks", "Bane of Heroes",
            "the Hollow Crown", "Wrath of the Deep", "the Endless Winter", "Singer of Doom", "the Skin-Taker",
            "Lord of Cinders", "the Unblinking", "Queen of Teeth", "the World-Ender", "He Who Hungers",
            "the Ember Crown", "Herald of Ashes", "the Iron Widow", "Breaker of Oaths", "the Pale Rider",
            "Voice of the Void", "the Corpse Emperor", "Bringer of Rust", "the Howling Deep", "Sister of Thorns",
            "the Glass Tyrant", "Feast of Crows", "the Storm Architect", "Keeper of Teeth", "the Rotting Sun",
            "Warden of the Deep", "the Mirror Fiend", "Bane of Kings", "the Hollow Star", "Mother of Graves",
            "the Ashen Bride", "Lord of Mites", "the Ninth Gate", "Devourer of Names", "the Silent Forge",
            "Queen of Embers", "the Bone Cartographer", "Wrath Incarnate", "the Last Bell", "Eater of Worlds"
        )
        val pre = listOf("Ash", "Void", "Iron", "Storm", "Thorn", "Grave", "Ember", "Frost", "Night", "Bone", "Crystal", "Silent", "Gilded", "Rotting", "Starless", "Crimson", "Pale", "Ancient", "Howling", "Umbral", "Solar", "Lunar", "Golden", "Hollow", "Velvet", "Scarlet", "Obsidian")
        val core = listOf("kar", "moth", "vex", "gor", "thal", "urz", "phith", "vand", "thara", "xara", "rath", "mund", "risul", "tress", "drax", "maw", "spire", "rex", "veil", "vain", "ralis", "fang", "varis", "lith", "more", "nova", "maul")
        val t1 = listOf("the Shatterer", "Devourer of Dawn", "the Last Shadow", "Breaker of Chains", "Eater of Stars", "the Grave King", "Mother of Ruin", "the Sea-Eater", "the Tide Tyrant", "Breaker of Bells", "Warden of the Deep", "the Storm Bride", "Eater of Moons", "the Iron Saint")
        val t2 = listOf("of the Deep", "of Ashes", "of Stars", "of the Void", "of Embers", "of Bells", "of the Tide", "of Winter", "of Chains", "of Screams")
        val used = HashSet(first50)
        for (i in 50 until 150) {
            var nm = (pre[(i * 7) % pre.size] + core[(i * 11) % core.size]).replaceFirstChar { it.uppercase() }
            if (!used.add(nm)) nm += " $i"
            first50.add(nm)
            titles50.add("${t1[(i * 3) % t1.size]} ${t2[(i * 5) % t2.size]}")
        }
        List(150) { i ->
            val hue = ((i * 137 + 20) % 360).toFloat()
            val p = mapOf(
                'B' to GameMath.hslColor(hue, 55f, 42f),
                'D' to GameMath.hslColor(hue, 60f, 24f),
                'L' to GameMath.hslColor(hue, 75f, 68f),
                'A' to Color.parseColor("#FFD94D"),
                'E' to Color.parseColor("#FFD94D"),
                'W' to WHITE
            )
            BossRosterDef(
                name = first50[i],
                title = titles50[(i * 7) % 150],
                sprIdx = i % 4,
                pal = p,
                hpMul = 0.85f + ((i * 37) % 10) * 0.05f,
                dmgMul = 0.9f + ((i * 29) % 8) * 0.05f,
                spdMul = 0.9f + ((i * 13) % 5) * 0.08f
            )
        }
    }

    fun bossRosterFor(n: Int): Pair<BossRosterDef, Int> {
        val safe = (n - 1).coerceAtLeast(0)
        return BOSS_ROSTER[safe % 150] to (safe / 150)
    }

    fun bossNameFor(n: Int): String {
        val (r, cycle) = bossRosterFor(n)
        val cw = if (cycle == 0) "" else "${BOSS_CYCLE_WORDS[(cycle - 1) % BOSS_CYCLE_WORDS.size]} "
        return "$cw${r.name} ${r.title}"
    }

    val BIOMES: List<BiomeDef> = run {
        val base = mutableListOf(
            BiomeDef("plains", "Emerald Plains", Color.parseColor("#437C3A"), Color.parseColor("#4C8A41"), "grass", false, "pine", null,
                BiomeWeights(3f, 2f, 2f, 0.4f, 2f, 0.9f, 0.3f), listOf(ENEMY_SPRITES["Wolf"]!!, ENEMY_SPRITES["Boar"]!!, ENEMY_SPRITES["Slime"]!!, ZOMBIE_DEF)),
            BiomeDef("fertile", "Fertile Loam", Color.parseColor("#2E6B34"), Color.parseColor("#255A2B"), "grass", false, "round", null,
                BiomeWeights(4f, 1f, 1f, 0.3f, 4.5f, 1.2f, 0.5f), listOf(ENEMY_SPRITES["Wolf"]!!, ENEMY_SPRITES["Slime"]!!, ZOMBIE_DEF)),
            BiomeDef("forest", "Whisperwood", Color.parseColor("#2E5D33"), Color.parseColor("#35693A"), "leaf", false, "round", null,
                BiomeWeights(6f, 1.5f, 1.5f, 0.5f, 2.5f, 0.7f, 0.3f), listOf(ENEMY_SPRITES["Bear"]!!, ENEMY_SPRITES["Fox"]!!, ENEMY_SPRITES["Widow"]!!, ZOMBIE_DEF)),
            BiomeDef("desert", "Sunken Dunes", Color.parseColor("#C2A356"), Color.parseColor("#CDB066"), "sand", false, "cactus", null,
                BiomeWeights(0.7f, 3f, 3.5f, 0.8f, 0.8f, 0.5f, 1.3f), listOf(ENEMY_SPRITES["Scorpion"]!!, ENEMY_SPRITES["Sand Viper"]!!, ENEMY_SPRITES["Beetle"]!!, ZOMBIE_DEF)),
            BiomeDef("snow", "Frostbite Tundra", Color.parseColor("#B9C9D8"), Color.parseColor("#C6D5E2"), "snow", false, "pine",
                mapOf('B' to Color.parseColor("#6E4F35"), 'D' to Color.parseColor("#3D7285"), 'M' to Color.parseColor("#5F9DB0"), 'L' to WHITE),
                BiomeWeights(2f, 3f, 3f, 1f, 0.6f, 0.4f, 0.5f), listOf(ENEMY_SPRITES["Polar Bear"]!!, ENEMY_SPRITES["Frost Seal"]!!, ENEMY_SPRITES["Tundra Wolf"]!!, ZOMBIE_DEF)),
            BiomeDef("swamp", "Murkfen Bog", Color.parseColor("#4A6440"), Color.parseColor("#526F47"), "swamp", false, "palm", null,
                BiomeWeights(3f, 1.5f, 2f, 0.7f, 3.5f, 2.2f, 0.4f), listOf(ENEMY_SPRITES["Bog Toad"]!!, ENEMY_SPRITES["Blood Swarm"]!!, ENEMY_SPRITES["Swamp Gator"]!!, ZOMBIE_DEF, SKELETON_DEF)),
            BiomeDef("jungle", "Verdant Jungle", Color.parseColor("#2F7038"), Color.parseColor("#387D40"), "leaf", false, "palm", null,
                BiomeWeights(6f, 1.5f, 2.5f, 1f, 3f, 1.6f, 0.4f), listOf(ENEMY_SPRITES["Jungle Ape"]!!, ENEMY_SPRITES["Panther"]!!, ENEMY_SPRITES["Venom Parrot"]!!, ZOMBIE_DEF)),
            BiomeDef("volcano", "Ashen Caldera", Color.parseColor("#5A3D35"), Color.parseColor("#63463D"), "lava", false, "dead", null,
                BiomeWeights(0.5f, 4f, 5f, 1.5f, 0.3f, 0.2f, 0.9f), listOf(ENEMY_SPRITES["Imp"]!!, ENEMY_SPRITES["Magma Lizard"]!!, ENEMY_SPRITES["Fire Elemental"]!!, ZOMBIE_DEF)),
            BiomeDef("crystal", "Glimmerdeep Caverns", Color.parseColor("#4A4266"), Color.parseColor("#524A71"), "crystal", false, "crystalTree", null,
                BiomeWeights(0.4f, 3f, 3f, 5.5f, 0.5f, 0.3f, 0.8f), listOf(ENEMY_SPRITES["Crystalimp"]!!, ENEMY_SPRITES["Bone Horror"]!!, ENEMY_SPRITES["Echo Bat"]!!, SKELETON_DEF)),
            BiomeDef("void", "Umbral Voidlands", Color.parseColor("#2C2745"), Color.parseColor("#332D50"), "void", false, "dead",
                mapOf('B' to Color.parseColor("#4A3F6E"), 'D' to Color.parseColor("#2C2547"), 'L' to Color.parseColor("#8A76C9")),
                BiomeWeights(0.6f, 3f, 3.5f, 4f, 0.4f, 0.4f, 0.6f), listOf(ENEMY_SPRITES["Void Stalker"]!!, ENEMY_SPRITES["Wraith"]!!, ENEMY_SPRITES["Void Wisp"]!!, SKELETON_DEF)),
            BiomeDef("sky", "Skywater Shallows", Color.parseColor("#2B7FC4"), Color.parseColor("#3B93D9"), "cloud", true, "pine", null,
                BiomeWeights(0f, 0f, 0f, 0f, 0f, 0f, 0f), listOf(ENEMY_SPRITES["Sky Hawk"]!!, ENEMY_SPRITES["Wyrmling"]!!, ENEMY_SPRITES["Storm Pixie"]!!)),
            BiomeDef("ocean", "Azure Ocean", Color.parseColor("#1C63AD"), Color.parseColor("#2B7FC4"), "water", true, "pine", null,
                BiomeWeights(0f, 0f, 0f, 0f, 0f, 0f, 0f), listOf(ENEMY_SPRITES["Reef Snapper"]!!, ENEMY_SPRITES["Deep Lurker"]!!, ENEMY_SPRITES["Tide Horror"]!!)),
            BiomeDef("lake", "Mirror Lake", Color.parseColor("#2F9FD8"), Color.parseColor("#45B3E8"), "water", true, "pine", null,
                BiomeWeights(0f, 0f, 0f, 0f, 0f, 0f, 0f), listOf(ENEMY_SPRITES["Lake Toad"]!!, ENEMY_SPRITES["Mirror Duck"]!!, ENEMY_SPRITES["Lake Serpent"]!!))
        )
        val adjs = listOf("Ember", "Frost", "Gloom", "Radiant", "Thorn", "Velvet", "Crimson", "Azure", "Amber", "Obsidian", "Mossy", "Stormy", "Silent", "Burning", "Frozen", "Golden", "Hollow", "Misty", "Scarlet", "Verdant", "Ashen", "Lunar", "Solar", "Umbral", "Electric")
        val nouns = listOf("Fields", "Wastes", "Hollows", "Reaches", "Marshes", "Isles", "Caverns", "Wilds", "Dunes", "Thickets", "Shores", "Peaks", "Depths", "Gardens", "Ruins", "Flats", "Groves", "Barrens", "Cliffs", "Basins", "Terraces", "Harbors", "Steppes", "Tundra", "Badlands")
        val decors = listOf("grass", "leaf", "sand", "snow", "swamp", "lava", "crystal", "void", "cloud", "mush", "ash", "gold", "ice", "coral", "bone", "bloom", "rust", "shadow")
        val trees = listOf("pine", "round", "palm", "cactus", "dead", "crystalTree", "shroom")
        val mobs = GENERATED_MOBS
        for (gi in 0 until 110) {
            var hue = ((gi * 47 + 120) % 360).toFloat()
            val sat = (42 + (gi % 4) * 10).toFloat()
            var lig = (30 + (gi % 5) * 5).toFloat()
            val decor = decors[gi % decors.size]
            if (decor != "cloud" && hue in 180f..268f) {
                hue = (86 + (gi * 29) % 52).toFloat()
                lig = (lig - 9f).coerceAtLeast(15f)
            }
            val treeName = trees[gi % trees.size]
            val isWater = decor == "cloud"
            val treePal = if (decor == "snow" || decor == "ice") mapOf(
                'B' to Color.parseColor("#6E4F35"), 'D' to Color.parseColor("#3D7285"),
                'M' to Color.parseColor("#5F9DB0"), 'L' to WHITE
            ) else null
            val g1 = if (isWater) Color.parseColor("#2168AD") else GameMath.hslColor(hue, sat, lig)
            val g2 = if (isWater) Color.parseColor("#2F7FC4") else GameMath.hslColor(hue + 14f, (sat - 6f).coerceAtLeast(15f), lig + 5f)
            val eList = listOf(mobs[(gi * 3) % mobs.size], mobs[(gi * 3 + 7) % mobs.size], mobs[(gi * 3 + 17) % mobs.size], ZOMBIE_DEF)
            val weights = if (isWater) BiomeWeights(0f, 0f, 0f, 0f, 0f, 0f, 0f) else when (decor) {
                "sand", "coral" -> BiomeWeights(0.8f, 3f, 4f, 1.2f, 0.7f, 0.6f, 1.3f)
                "snow", "ice" -> BiomeWeights(1.8f, 3.2f, 3.2f, 1.6f, 0.4f, 0.5f, 0.6f)
                "lava", "ash", "rust" -> BiomeWeights(0.5f, 4f, 5f, 1.5f, 0.3f, 0.2f, 0.9f)
                "crystal", "void", "shadow" -> BiomeWeights(0.6f, 3f, 3.5f, 4.8f, 0.5f, 0.3f, 0.7f)
                else -> BiomeWeights(4f, 2f, 2.5f, 0.9f, 2.4f, 0.9f, 0.4f)
            }
            base.add(
                BiomeDef(
                    id = "gen$gi",
                    name = "${adjs[gi % adjs.size]} ${nouns[(gi / 25) % nouns.size]}",
                    ground = g1, ground2 = g2, decor = decor, water = isWater,
                    treeSprite = treeName, treePal = treePal, weights = weights, enemies = eList
                )
            )
        }
        base
    }

    val RODS = listOf(
        RodDef("rod", 0, "BAMBOO ROD", 1.0f, 0.04f, "Common fish at ponds or seas."),
        RodDef("rod1", 1, "OAK ROD", 0.85f, 0.09f, "Quicker bites, better catch."),
        RodDef("rod2", 2, "IRON ROD", 0.70f, 0.16f, "Fast bites, rare golden fish."),
        RodDef("rod3", 3, "CRYSTAL ROD", 0.55f, 0.26f, "Very fast bites, high rare rate."),
        RodDef("rod4", 4, "VOID ROD", 0.42f, 0.40f, "Blazing bites, frequent rares."),
        RodDef("rod5", 5, "INFINITY ROD", 0.30f, 0.62f, "Near-instant casts, star-grade rares.")
    )

    val FISH = listOf(
        FishDef("minnow", "MINNOW", false, 16),
        FishDef("perch", "PERCH", false, 20),
        FishDef("trout", "TROUT", false, 26),
        FishDef("bass", "BASS", false, 30),
        FishDef("carp", "CARP", false, 24),
        FishDef("salmon", "SALMON", false, 36),
        FishDef("catfish", "CATFISH", false, 34),
        FishDef("moonfish", "MOONFISH", true, 95),
        FishDef("embertrout", "EMBER TROUT", true, 120),
        FishDef("goldenkoi", "GOLDEN KOI", true, 180),
        FishDef("voideel", "VOID EEL", true, 160),
        FishDef("skycarp", "SKY CARP", true, 145)
    )

    val CROPS: List<CropDef> = listOf(
        CropDef("wheat", "Wheat", "grain", 1.7f, Color.parseColor("#F2D98A"), false, "wheat", 2, 6, 0),
        CropDef("berry", "Berry Bush", "fruit", 1.0f, Color.parseColor("#E23B5A"), false, null, 2, 5, 1),
        CropDef("herb", "Herb Patch", "herb", 0.85f, Color.parseColor("#7AD7A8"), false, "herb", 3, 5, 1),
        CropDef("pumpkin", "Pumpkin", "veg", 0.55f, Color.parseColor("#F2762E"), false, "pumpkin", 1, 8, 2),
        CropDef("melon", "Melon", "fruit", 1.15f, Color.parseColor("#F2B234"), false, "melon", 2, 6, 1),
        CropDef("root", "Root Veg", "veg", 1.2f, Color.parseColor("#E0A83A"), false, "root", 2, 5, 3),
        CropDef("sugarcane", "Sugarcane", "sweet", 1.15f, Color.parseColor("#BFE8A8"), true, "sugarcane", 2, 6, 1),
        CropDef("corn", "Corn", "grain", 0.95f, Color.parseColor("#FFD23E"), true, "corn", 2, 6, 0),
        CropDef("chilli", "Chilli", "spice", 1.1f, Color.parseColor("#E83A2E"), false, "chilli", 3, 7, 2),
        CropDef("pepper", "Pepper", "spice", 1.05f, Color.parseColor("#3A3A44"), false, "pepper", 2, 7, 2),
        CropDef("moonpetal", "Moonpetal", "weird", 1.3f, Color.parseColor("#C9A8FF"), false, "moonpetal", 2, 9, 3),
        CropDef("starfruit", "Starfruit", "fruit", 1.2f, Color.parseColor("#FFD94D"), false, "starfruit", 2, 10, 1),
        CropDef("goldenkelp", "Golden Kelp", "weird", 0.95f, Color.parseColor("#E8C832"), true, "goldenkelp", 3, 8, 3),
        CropDef("bellbloom", "Bellbloom", "sweet", 1.1f, Color.parseColor("#7AD7E8"), false, "bellbloom", 2, 9, 1)
    )
    val CROP_BY_ID = CROPS.associateBy { it.id }

    val DISHES = listOf(
        DishDef("dish_sugarTart", "SUGAR BERRY TART", 82f, 0.30f, 12f, "a", 150f, 70),
        DishDef("dish_spicyRoast", "SPICY ROAST", 92f, 0.40f, 0f, "w", 180f, 120),
        DishDef("dish_emberStew", "EMBER PEPPER STEW", 98f, 0.45f, 10f, "w", 180f, 130),
        DishDef("dish_chilliFish", "CHILLI GRILLED FISH", 84f, 0.32f, 6f, "w", 120f, 100),
        DishDef("dish_melonSalad", "HONEY MELON SALAD", 70f, 0.25f, 45f, "b", 150f, 65)
    )

    val CRAFTS = listOf(
        CraftDef("rod", "BAMBOO ROD", "Fish at ponds or blue seas", 0, false, CraftCost(mats = mapOf("wood" to 6)), "tools"),
        CraftDef("rod1", "OAK ROD", "Faster bites & better fish", 1, false, CraftCost(mats = mapOf("wood" to 10, "cloth" to 2)), "tools"),
        CraftDef("rod2", "IRON ROD", "Rare fish worth gold", 2, false, CraftCost(gold = 80, mats = mapOf("iron" to 3, "wood" to 5)), "tools"),
        CraftDef("rod3", "CRYSTAL ROD", "Very fast rare casts", 3, false, CraftCost(gold = 250, mats = mapOf("crystal" to 3, "iron" to 2)), "tools"),
        CraftDef("rod4", "VOID ROD", "Frequent deep rares", 4, false, CraftCost(gold = 700, mats = mapOf("voidstone" to 3, "crystal" to 3)), "tools"),
        CraftDef("rod5", "INFINITY ROD", "Instant casts, star catches", 5, false, CraftCost(gold = 2000, mats = mapOf("infinity" to 3, "voidstone" to 3)), "tools"),
        CraftDef("bedroll", "BEDROLL", "Sleep anywhere, anytime", -1, true, CraftCost(mats = mapOf("wood" to 4, "cloth" to 3)), "tools"),
        CraftDef("waterskin", "WATERSKIN", "Carries 5 drinks, refill at water", -1, true, CraftCost(mats = mapOf("cloth" to 3)), "tools"),
        CraftDef("backpack", "BACKPACK", "+25 max HP & +speed", -1, true, CraftCost(gold = 60, mats = mapOf("wood" to 3, "cloth" to 5)), "tools"),
        CraftDef("lantern", "LANTERN", "Brighter night light radius", -1, true, CraftCost(gold = 120, mats = mapOf("iron" to 2)), "tools"),
        CraftDef("hoe", "HOE TOOL", "Till crops for +30% growth", -1, true, CraftCost(mats = mapOf("wood" to 4, "stone" to 3, "iron" to 1)), "tools"),
        CraftDef("wateringCan", "WATERING CAN", "Water dry crops (+55% growth)", -1, true, CraftCost(mats = mapOf("wood" to 3, "iron" to 2, "cloth" to 1)), "tools"),
        CraftDef("homeCharm", "HOMEWARD CHARM", "Warp home to camp anytime", -1, true, CraftCost(gold = 120, mats = mapOf("crystal" to 2)), "tools"),
        CraftDef("campfire", "CAMPFIRE", "Placeable warm light & kitchen", -1, false, CraftCost(mats = mapOf("wood" to 5, "stone" to 5)), "build"),
        CraftDef("tent", "TENT", "Placeable camp rest spot", -1, false, CraftCost(mats = mapOf("wood" to 8, "cloth" to 4)), "build"),
        CraftDef("torch", "TORCH", "Placeable night light", -1, false, CraftCost(mats = mapOf("wood" to 2, "cloth" to 1)), "build"),
        CraftDef("fence", "FENCE", "Build your perimeter", -1, false, CraftCost(mats = mapOf("wood" to 3)), "build"),
        CraftDef("wall", "STONE WALL", "Solid defensive wall", -1, false, CraftCost(mats = mapOf("stone" to 6)), "build"),
        CraftDef("scarecrow", "SCARECROW", "Nearby crops grow +35% faster", -1, false, CraftCost(mats = mapOf("wood" to 8, "cloth" to 2)), "build"),
        CraftDef("sprinkler", "SPRINKLER", "Keeps nearby crops watered", -1, false, CraftCost(gold = 80, mats = mapOf("iron" to 3, "wood" to 4)), "build"),
        CraftDef("house", "HOUSE (+3 Kingdom)", "A home for your settlement", -1, false, CraftCost(gold = 150, mats = mapOf("wood" to 14, "stone" to 8)), "kingdom"),
        CraftDef("barn", "BARN (+2 Kingdom)", "Store harvests & house pets", -1, false, CraftCost(gold = 100, mats = mapOf("wood" to 12, "cloth" to 3)), "kingdom"),
        CraftDef("windmill", "WINDMILL (+3 Kingdom)", "Crops grow +30% faster", -1, false, CraftCost(gold = 250, mats = mapOf("wood" to 12, "stone" to 6, "cloth" to 4)), "kingdom"),
        CraftDef("market", "MARKET STALL (+4 Kingdom)", "Your town starts trading", -1, false, CraftCost(gold = 300, mats = mapOf("wood" to 10, "gold" to 6, "cloth" to 4)), "kingdom"),
        CraftDef("tower", "CASTLE TOWER (+5 Kingdom)", "Raise your colors high", -1, false, CraftCost(gold = 500, mats = mapOf("stone" to 18, "crystal" to 4)), "kingdom"),
        CraftDef("bellshrine", "BELL SHRINE", "Ascend here at Level 12+ for Echoes", -1, false, CraftCost(gold = 300, mats = mapOf("crystal" to 3, "starshard" to 2, "stone" to 8)), "kingdom"),
        CraftDef("cauldron", "ALCHEMY CAULDRON", "Brew strong timed tonics", -1, false, CraftCost(gold = 250, mats = mapOf("iron" to 4, "crystal" to 2)), "build"),
        CraftDef("crate", "STORAGE CRATE", "Stash mats & pantry goods", -1, false, CraftCost(gold = 100, mats = mapOf("wood" to 10, "iron" to 2)), "build"),
        CraftDef("blockWood", "WOOD BLOCK", "Grid block placed with HAND", -1, false, CraftCost(mats = mapOf("wood" to 3)), "build"),
        CraftDef("blockStone", "STONE BLOCK", "Grid block placed with HAND", -1, false, CraftCost(mats = mapOf("stone" to 3)), "build"),
        CraftDef("blockIron", "IRON BLOCK", "Grid block placed with HAND", -1, false, CraftCost(mats = mapOf("iron" to 2, "stone" to 1)), "build"),
        CraftDef("blockGold", "GOLD BLOCK", "Grid block placed with HAND", -1, false, CraftCost(mats = mapOf("gold" to 2)), "build"),
        CraftDef("blockCrystal", "CRYSTAL BLOCK", "Grid block placed with HAND", -1, false, CraftCost(mats = mapOf("crystal" to 2)), "build"),
        CraftDef("blockVoid", "VOID BLOCK", "Grid block placed with HAND", -1, false, CraftCost(mats = mapOf("voidstone" to 2)), "build")
    )

    val BLOCK_TYPES = listOf("blockWood", "blockStone", "blockIron", "blockGold", "blockCrystal", "blockVoid")
    val BLOCK_COLORS = mapOf(
        "blockWood" to Color.parseColor("#9A6A3D"),
        "blockStone" to Color.parseColor("#8A97A8"),
        "blockIron" to Color.parseColor("#B8C4D4"),
        "blockGold" to Color.parseColor("#F2B234"),
        "blockCrystal" to Color.parseColor("#67E8F9"),
        "blockVoid" to Color.parseColor("#7C5CD6")
    )

    val COOKS = listOf(
        CookDef("mealMeat", "ROASTED MEAT MEAL", mapOf("meat" to 2), 1, null, "Restores fullness + heals"),
        CookDef("mealFish", "GRILLED FISH MEAL", mapOf("fish" to 2), 1, null, "Restores fullness + heals"),
        CookDef("mealTart", "BERRY TART MEAL", mapOf("food" to 2), 1, null, "Sweet trail ration"),
        CookDef("mealStew", "HEARTY STEW x2", mapOf("meat" to 1, "fish" to 1, "food" to 1), 2, null, "Two hearty meals"),
        CookDef("cookSugarTart", "SUGAR BERRY TART", mapOf("food" to 2, "sugar" to 1), 1, "dish_sugarTart", "+Armor buff 2.5m"),
        CookDef("cookSpicyRoast", "SPICY ROAST", mapOf("meat" to 2, "chilli" to 1, "pepper" to 1), 1, "dish_spicyRoast", "+Damage buff 3m"),
        CookDef("cookChilliFish", "CHILLI GRILLED FISH", mapOf("fish" to 2, "chilli" to 1), 1, "dish_chilliFish", "+Damage buff 2m")
    )

    val SKILL_DEFS = listOf(
        SkillDef("might", "WARRIOR", "MIGHT", "+6% damage per rank"),
        SkillDef("fury", "WARRIOR", "FURY", "+3% crit chance per rank"),
        SkillDef("bulwark", "WARRIOR", "BULWARK", "+12 max HP & armor per rank"),
        SkillDef("greed", "WARRIOR", "GREED", "+8% gold per rank"),
        SkillDef("swiftness", "ROAMER", "SWIFTNESS", "+run speed per rank"),
        SkillDef("lucky", "ROAMER", "LUCKY", "Monsters drop gems per rank"),
        SkillDef("prospector", "ROAMER", "PROSPECTOR", "+pick power & bonus ore"),
        SkillDef("nightwalker", "ROAMER", "NIGHTWALKER", "+sword damage at night"),
        SkillDef("deepdiver", "ROAMER", "DEEPDIVER", "-25% freezing-sea damage"),
        SkillDef("greenthumb", "HOMESTEADER", "GREEN THUMB", "+crop growth per rank"),
        SkillDef("animalfriend", "HOMESTEADER", "ANIMAL FRIEND", "+pet damage per rank"),
        SkillDef("forager", "HOMESTEADER", "FORAGER", "Bonus harvest yield chance")
    )

    val ECHO_RELICS = listOf(
        EchoRelicDef("might", "MIGHT ECHO", "+5% damage per level", 2),
        EchoRelicDef("vitality", "VITALITY ECHO", "+10 max HP per level", 2),
        EchoRelicDef("greed", "GREED ECHO", "+6% gold per level", 2),
        EchoRelicDef("scholar", "SCHOLAR ECHO", "+6% XP per level", 2),
        EchoRelicDef("swift", "SWIFT ECHO", "+4 run speed per level", 2),
        EchoRelicDef("lifesteal", "LIFESTEAL ECHO", "Kill heals 1% HP per level", 4)
    )

    val GEAR_SETS = listOf(
        GearSetDef("tide", "TIDEBORN", "2pc: +12% dmg, +15% gold"),
        GearSetDef("ember", "EMBER COURT", "2pc: burning strikes"),
        GearSetDef("bloom", "BLOOMWARDEN", "2pc: +30 HP"),
        GearSetDef("storm", "STORMCALLER", "2pc: +6% crit"),
        GearSetDef("void", "VOIDBOUND", "2pc: +3% lifesteal")
    )

    val GEAR_TRAITS = listOf(
        GearTraitDef("burning", "BURNING - hits ignite foes"),
        GearTraitDef("frost", "FROST - hits slow foes"),
        GearTraitDef("vampiric", "VAMPIRIC - heal on hit"),
        GearTraitDef("greedy", "GREEDY - +25% gold"),
        GearTraitDef("lucky", "LUCKY - +8% crit"),
        GearTraitDef("swift", "SWIFT - +speed"),
        GearTraitDef("mighty", "MIGHTY - +15% damage"),
        GearTraitDef("scholar", "SCHOLAR - +20% XP"),
        GearTraitDef("miner", "MINERS - +15% mining")
    )

    val GEAR_CORES = mapOf(
        "weapon" to listOf("Sword", "Blade", "Saber", "Katana", "Mace", "Axe", "Spear", "Cutlass"),
        "pick" to listOf("Pickaxe", "Drill", "Mattock", "Prospector", "Shardpick"),
        "armor" to listOf("Plate", "Mail", "Aegis", "Bulwark", "Carapace"),
        "boots" to listOf("Boots", "Treads", "Greaves", "Runners", "Striders"),
        "amulet" to listOf("Amulet", "Charm", "Pendant", "Sigil", "Relic")
    )

    val GEAR_PRE = listOf("Ember", "Frost", "Void", "Storm", "Thorn", "Grave", "Iron", "Crystal", "Gilded", "Silent", "Ancient", "Crimson", "Umbral", "Solar", "Lunar", "Golden", "Obsidian", "Verdant")
    val GEAR_SUFFIX = listOf("the Undying", "of the Deep", "Whisperer", "of Embers", "the Patient", "of Teeth", "the Starless")
    val GEAR_RARITY = listOf("Common", "Rare", "Epic", "Legendary")

    val PAGE_TEXTS = listOf(
        "PAGE I - I did not build the bell. I found it where the sea is deepest and the water forgets the sun. It was already ringing.",
        "PAGE II - Nine hundred years the Drowned Dark has pressed against the sound. Nine hundred years I kept my hand upon the rope.",
        "PAGE III - The crack came not from a blow but from silence. One year no new hero came to take the watch.",
        "PAGE IV - I broke it myself before the end. Two fragments. Eight pages. That is the whole of the key.",
        "PAGE V - Bosses keep what the sea casts up. It is their nature, and their doom.",
        "PAGE VI - My pages ride the foam into chest and claw. Elites carry them like seeds.",
        "PAGE VII - When the bell rings sound again, the cold middle will warm and new heroes will dream of a shore never drowned.",
        "PAGE VIII - Ring two fragments and one willing heart. Then sail further. - A., Tidekeeper"
    )

    val QUESTLINE_STAGES = listOf(
        QuestlineStage("SALT IN THE AIR", "Swim in cold sea water for 3s", "The sea keeps its cold heart still.", { "Cold time: ${it.stats.coldSwims.toInt()}/3s" }, { it.stats.coldSwims >= 3f }),
        QuestlineStage("PAGES OF THE TIDE", "Find 3 Tidekeeper journal pages", "Elites carry the pages like seeds.", { "Pages: ${it.tidePages}/3" }, { it.tidePages >= 3 }),
        QuestlineStage("THE DROWNED GARDEN", "Harvest 5 crops", "The drowned beds still feed anyone who tends them.", { "Harvests: ${it.stats.harvested}/5" }, { it.stats.harvested >= 5 }),
        QuestlineStage("A FRAGMENT OF THE BELL", "Defeat bosses until a fragment drops", "Break one. Take one.", { "Fragments: ${it.stats.bellFragments}/1" }, { it.stats.bellFragments >= 1 }),
        QuestlineStage("LANTERN NIGHT", "Defeat 5 night creatures", "Hold the lantern high after dark.", { "Night kills: ${it.stats.nightKills}/5" }, { it.stats.nightKills >= 5 }),
        QuestlineStage("HEART OF THE SEA", "Catch a deep-sea fish", "Glass-cold water holds golden scales.", { if (it.stats.deepFish >= 1) "Caught!" else "Fish the cold sea" }, { it.stats.deepFish >= 1 }),
        QuestlineStage("THE SECOND FRAGMENT", "Collect the 2nd bell fragment", "Two fragments harmonise.", { "Fragments: ${it.stats.bellFragments}/2" }, { it.stats.bellFragments >= 2 }),
        QuestlineStage("RING THE NINTH BELL", "Defeat 3+ bosses & survive 15s cold sea", "The Dark listens for the old sound.", { "Cold ${it.stats.coldSwims.toInt()}/15s · Bosses ${it.defeatedBosses}/3" }, { it.stats.coldSwims >= 15f && it.defeatedBosses >= 3 })
    )

    val KINGDOM_LEVELS = listOf(
        0 to "CAMP",
        3 to "HAMLET",
        7 to "VILLAGE",
        12 to "TOWN",
        20 to "KINGDOM",
        32 to "CAPITAL"
    )

    val NPCS = listOf(
        NpcDef("merchant", "MIRA", -85f, -35f, 1.7f, Color.parseColor("#C9A8FF"),
            pal("#7D5AA8", "#4A3573", "#A98AD4", "#FFD94D"), "Harbor Merchant", 1.12f, 1.04f),
        NpcDef("farmer", "TILLER", 85f, -55f, 4.2f, Color.parseColor("#9FE8AE"),
            pal("#5F8A4A", "#33512A", "#9FD48A", "#FFD94D"), "Seed Tender", 0.86f, 0.92f),
        NpcDef("keeper", "WREN", 45f, 85f, 8.9f, Color.parseColor("#7AD7E8"),
            pal("#2B7D8F", "#1A4C5F", "#7AD7E8", "#F2762E"), "Bell Keeper", 0.98f, 0.96f)
    )

    fun speakerVoiceProfile(speaker: String): Pair<Float, Float> {
        val s = speaker.uppercase()
        return when {
            s.contains("MIRA") -> 1.15f to 1.06f
            s.contains("TILLER") -> 0.84f to 0.90f
            s.contains("WREN") -> 0.98f to 0.95f
            s.contains("HERO") -> 1.02f to 1.02f
            s.contains("BOSS") || s.contains("ZARATHOK") -> 0.72f to 0.82f
            s.contains("REALM") -> 0.80f to 0.86f
            s.contains("SOLACE") -> 1.08f to 0.98f
            else -> 1.0f to 1.0f
        }
    }

    val FORGE_CATALOG: List<ForgeEntry> = run {
        val out = mutableListOf<ForgeEntry>()
        for (slot in listOf("weapon", "pick", "armor", "boots", "amulet")) {
            val cores = GEAR_CORES[slot] ?: emptyList()
            for (tier in 0..8 step 2) {
                val m = MATERIALS[tier]
                val core = cores.first()
                out.add(ForgeEntry("g_${slot}_$tier", "gear", "${m.name} $core", "Forged $slot from ${m.name}", slot = slot, tier = tier))
            }
        }
        for (bt in BLOCK_TYPES) {
            out.add(ForgeEntry("b_$bt", "building", bt.removePrefix("block").uppercase() + " BLOCK", "Placeable solid grid block", block = bt))
        }
        out.add(ForgeEntry("sup_potion", "supplies", "POTIONS x3", "Heal 55% HP each", supply = "potion"))
        out.add(ForgeEntry("sup_food", "supplies", "TRAIL RATIONS x4", "Fill hunger & heal 30%", supply = "food"))
        for (tr in GEAR_TRAITS.take(6)) {
            out.add(ForgeEntry("e_${tr.id}", "stones", "${tr.id.uppercase()} STONE", tr.label, trait = tr.id))
        }
        out
    }

    /** Branching NPC conversation trees with friendship & item rewards */
    fun buildNpcDialogue(npcId: String, state: GameState): StoryScene {
        val npc = NPCS.first { it.id == npcId }
        val flags = state.storyFlags
        return when (npcId) {
            "keeper" -> StoryScene(
                id = "npc_keeper",
                title = "WREN · BELL KEEPER",
                panels = listOf(
                    StoryPanel(
                        sp = "WREN", who = "keeper",
                        text = if (flags["spared1"] == "true")
                            "I hear a gentle hum in the harbor breeze today. That spared spirit of Zarathok watches over Camp."
                        else
                            "The Ninth Bell lies cracked beneath the cold middle of the sea. What weighs on your mind, hero?",
                        choices = listOf(
                            StoryChoice(
                                label = "Ask about the Ninth Bell & Aelith",
                                setFlags = mapOf("askedBell" to "true"),
                                log = "Wren spoke of Aelith's Ninth Bell.",
                                reply = listOf(
                                    StoryPanel("WREN", "Aelith rang it to hold back the Drowned Dark. Gather eight journal pages from elites and bosses — then sail into the cold water.", who = "keeper"),
                                    StoryPanel("HERO", "I will bring back the sound.", spr = "player")
                                )
                            ),
                            StoryChoice(
                                label = "Ask how to tame wild companions",
                                reply = listOf(
                                    StoryPanel("WREN", "Keep meat or kindness ready. When animals graze near camp, tap them with HAND to befriend one as a loyal pet.", who = "keeper"),
                                    StoryPanel("WREN", "Take this little charm for the trail — may the night shift leave you breathing.", who = "keeper")
                                ),
                                gold = 25
                            ),
                            StoryChoice(
                                label = "Ask what you heard of my path",
                                reply = listOf(
                                    StoryPanel(
                                        "WREN",
                                        when (flags["path"]) {
                                            "warrior" -> "The bosses sharpen their teeth at your name. Keep your blade forged."
                                            "builder" -> "Every house and windmill pushes back the silence. Your kingdom grows proud."
                                            "sailor" -> "The cold middle pays triple for brave anglers. Mind your warmth."
                                            else -> "You walk unclaimed by any single vow. Sometimes freedom cuts sharpest."
                                        },
                                        who = "keeper"
                                    )
                                )
                            )
                        )
                    )
                )
            )
            "merchant" -> StoryScene(
                id = "npc_merchant",
                title = "MIRA · HARBOR MERCHANT",
                panels = listOf(
                    StoryPanel(
                        sp = "MIRA", who = "merchant",
                        text = "Fine goods, honest prices! The tides brought weird cargo this morning. What are you looking for?",
                        choices = listOf(
                            StoryChoice(
                                label = "Trade rumors of rare loot",
                                reply = listOf(
                                    StoryPanel("MIRA", "Deep-sea fish pay triple gold in the freezing middle! And crystal veins glow brighter past Depth 2.", who = "merchant"),
                                    StoryPanel("MIRA", "Here — a lucky coin for good business.", who = "merchant")
                                ),
                                gold = 30
                            ),
                            StoryChoice(
                                label = "Ask about the other dimensions",
                                setFlags = mapOf("askedRifts" to "true"),
                                reply = listOf(
                                    StoryPanel("MIRA", "Beat bosses to tear open The Deep, Skyward Reaches, and the Umbral Void. Each world keeps its own base safe!", who = "merchant")
                                )
                            ),
                            StoryChoice(
                                label = "Just passing by, Mira",
                                reply = listOf(
                                    StoryPanel("MIRA", "Open LIFE anytime to sell spare ores or grab potions. Walk safe, hero.", who = "merchant")
                                )
                            )
                        )
                    )
                )
            )
            else -> StoryScene(
                id = "npc_farmer",
                title = "TILLER · SEED TENDER",
                panels = listOf(
                    StoryPanel(
                        sp = "TILLER", who = "farmer",
                        text = "Look at that soil! Dark grass means fertile loam — crops grow a quarter faster there. What'll it be?",
                        choices = listOf(
                            StoryChoice(
                                label = "Ask for farming secrets",
                                reply = listOf(
                                    StoryPanel("TILLER", "Plant in the LIFE tab, water dry soil with your watering can, and till with a HOE for +30% speed and bonus harvests!", who = "farmer"),
                                    StoryPanel("TILLER", "A sprinkler keeps beds wet even when the sun burns hot.", who = "farmer")
                                ),
                                gold = 20
                            ),
                            StoryChoice(
                                label = "Ask about seasoned cooking",
                                reply = listOf(
                                    StoryPanel("TILLER", "Sugarcane mills into sugar. Chilli and pepper turn simple roasts into buffing feasts that last minutes!", who = "farmer")
                                )
                            ),
                            StoryChoice(
                                label = "Thank Tiller for tending Camp",
                                setFlags = mapOf("thankedTiller" to "true"),
                                log = "You thanked Tiller for keeping Camp fed.",
                                reply = listOf(
                                    StoryPanel("TILLER", "Kind words grow crops quicker than rain. Take a blessing on your boots, friend.", who = "farmer")
                                )
                            )
                        )
                    )
                )
            )
        }
    }

    val STORY_SCENES: List<StoryScene> = listOf(
        StoryScene(
            id = "intro", title = "THE HERO WHO WOKE UP",
            panels = listOf(
                StoryPanel("THE REALM", "There is no edge to this world. There is no last boss. There is only farther.", spr = "player"),
                StoryPanel("WREN", "Easy now. You washed up at Camp like every hero before you — no memory, just a sword that fits your hand.", who = "keeper"),
                StoryPanel("MIRA", "I sell ropes, hero. Gold becomes gear, gear becomes deeper ore, deeper ore becomes more gold.", who = "merchant"),
                StoryPanel("TILLER", "And when you are tired of fighting, grow something. The realm feeds whoever plants a seed.", who = "farmer"),
                StoryPanel(
                    "WREN", "Before you walk — choose what this story will be ABOUT. The realm listens and remembers choices.", who = "keeper",
                    choices = listOf(
                        StoryChoice(
                            label = "I WILL FIGHT FOR EVERY NAME",
                            setFlags = mapOf("path" to "warrior"),
                            log = "You chose the path of the warrior.",
                            reply = listOf(StoryPanel("WREN", "Then let the bosses fear your footsteps. The realm loves a fighter.", who = "keeper"))
                        ),
                        StoryChoice(
                            label = "I WILL BUILD AND GROW A KINGDOM",
                            setFlags = mapOf("path" to "builder"),
                            log = "You chose the path of the builder.",
                            reply = listOf(StoryPanel("TILLER", "A kingdom! Plant deep and build tall, future founder.", who = "farmer"))
                        ),
                        StoryChoice(
                            label = "I WILL SAIL THE COLD SEAS",
                            setFlags = mapOf("path" to "sailor"),
                            log = "You chose the path of the sailor.",
                            reply = listOf(StoryPanel("MIRA", "Mind the cold middle of the great water — dark, freezing, and full of golden fish.", who = "merchant"))
                        )
                    )
                )
            )
        ),
        StoryScene(
            id = "depth2", title = "PAST THE GREEN",
            panels = listOf(
                StoryPanel("MIRA", "Depth 2 already. See the new colours in the ore? Every depth pays richer.", who = "merchant"),
                StoryPanel("WREN", "The blue water is honest water. Swim it, drink from it, fish it.", who = "keeper"),
                StoryPanel("HERO", "The realm gets stranger the farther I walk.", spr = "player")
            )
        ),
        StoryScene(
            id = "boss1", title = "THE FIRST NAME FALLS",
            panels = listOf(
                StoryPanel("HERO", "Zarathok. The first name on the list. You walked like a mountain and fell like one.", spr = "player"),
                StoryPanel(
                    "WREN", "One hundred forty-nine names remain. What do you do with a fallen name?", who = "keeper",
                    choices = listOf(
                        StoryChoice(
                            label = "SPARE ITS SPIRIT - LET IT DRIFT FREE",
                            setFlags = mapOf("spared1" to "true"),
                            log = "You spared the spirit of the first boss.",
                            gems = 2,
                            reply = listOf(
                                StoryPanel("THE REALM", "MERCY. A rare currency here. (+2 GEMS)", spr = "player"),
                                StoryPanel("WREN", "You will be surprised where mercy shows up again, hero.", who = "keeper")
                            )
                        ),
                        StoryChoice(
                            label = "TAKE ITS CROWN - CLAIM THE SPOILS",
                            setFlags = mapOf("crown1" to "true"),
                            log = "You took the crown of the first boss.",
                            gold = 250,
                            reply = listOf(StoryPanel("MIRA", "Now THAT is a trophy! (+250 GOLD)", who = "merchant"))
                        )
                    )
                )
            )
        ),
        StoryScene(
            id = "tame", title = "A FRIEND AMONG THE WILD",
            panels = listOf(
                StoryPanel("WREN", "Look at that. It chose you back. A pet never leaves — except to chase butterflies.", who = "keeper"),
                StoryPanel("HERO", "Then we walk together. Farther is less lonely now.", spr = "player")
            )
        ),
        StoryScene(
            id = "boss10", title = "THE GRAND GATE",
            panels = listOf(
                StoryPanel("HERO", "Every tenth boss is Grand. Bigger, prouder, and now quieter.", spr = "player"),
                StoryPanel("MIRA", "Ten names down! My shop has never been busier.", who = "merchant")
            )
        ),
        StoryScene(
            id = "depth5", title = "THE DEEP REMEMBERS",
            panels = listOf(
                StoryPanel("TILLER", "Depth 5. Even the ground forgets what it used to be out here.", who = "farmer"),
                StoryPanel("WREN", "Every biome was once every other biome. Keep walking.", who = "keeper")
            )
        ),
        StoryScene(
            id = "boss25", title = "THE LONG COUNT",
            panels = listOf(
                StoryPanel("HERO", "Twenty-five names down. One hundred twenty-five still wait ahead.", spr = "player"),
                StoryPanel("WREN", "That spared spirit of Zarathok drifts quietly above us.", who = "keeper", cond = { it["spared1"] == "true" }),
                StoryPanel("WREN", "Rest when you must. The Last Bell can wait.", who = "keeper", cond = { it["spared1"] != "true" })
            )
        ),
        StoryScene(
            id = "deepsea", title = "THE COLD MIDDLE",
            panels = listOf(
                StoryPanel("WREN", "You swam into the freezing middle. Feel that? The sea goes cold — and the fish go gold.", who = "keeper"),
                StoryPanel("MIRA", "Deep-sea fish pay triple, hero! Freeze a little, earn a lot.", who = "merchant")
            )
        ),
        StoryScene(
            id = "kingdom", title = "FOUNDER",
            panels = listOf(
                StoryPanel("TILLER", "Look at this place! This is not a camp anymore — it is a settlement with your name on it.", who = "farmer"),
                StoryPanel("WREN", "Keep founding, hero. Raise a capital the realm cannot ignore.", who = "keeper")
            )
        ),
        StoryScene(
            id = "dimensions", title = "THROUGH THE RIFT",
            panels = listOf(
                StoryPanel("WREN", "The Deep below, the Skyward Reaches above, the Umbral Void beyond. Stranger skies await.", who = "keeper"),
                StoryPanel("MIRA", "Each dimension keeps its own buildings and farms safe!", who = "merchant")
            )
        ),
        StoryScene(
            id = "boss50go", title = "THE LAST BELL DOES NOT RING YET",
            panels = listOf(
                StoryPanel("HERO", "Duskmaul! Fifty down... and one hundred more names still wait beyond him.", spr = "player"),
                StoryPanel("WREN", "The roster runs to 150 now. Keep walking.", who = "keeper")
            )
        ),
        StoryScene(
            id = "boss75", title = "HALFWAY TO THE LAST BELL",
            panels = listOf(
                StoryPanel("HERO", "Seventy-five names. Half the long count behind me.", spr = "player"),
                StoryPanel("WREN", "The realm tells other heroes about mercy now.", who = "keeper", cond = { it["spared1"] == "true" }),
                StoryPanel("WREN", "Halfway, hero. Even the realm is impressed.", who = "keeper", cond = { it["spared1"] != "true" })
            )
        ),
        StoryScene(
            id = "finale", title = "THE LAST NAME",
            panels = listOf(
                StoryPanel("HERO", "One hundred and fifty names. The last name on the list.", spr = "player"),
                StoryPanel("BOSS #150", "LITTLE WALKER. WHAT NAME WILL YOU GIVE ME?", boss = 150),
                StoryPanel("HERO", "None you can keep. This one is mine.", spr = "player"),
                StoryPanel("WREN", "You chose to build and grow at that first campfire — and look what grew.", who = "keeper", cond = { it["path"] == "builder" }),
                StoryPanel("WREN", "You chose the cold seas — and swam where golden fish hide.", who = "keeper", cond = { it["path"] == "sailor" }),
                StoryPanel("WREN", "Every name from Zarathok to this last one, answered your way.", who = "keeper", cond = { it["path"] != "builder" && it["path"] != "sailor" }),
                StoryPanel("THE REALM", "CHAMPION. FROM NOW ON, YOU ARE THE ONE TELLING THE STORY.", spr = "player")
            )
        )
    )
    val STORY_BY_ID = STORY_SCENES.associateBy { it.id }

    fun storyPanelTextForTts(panel: StoryPanel): String = panel.text
}
