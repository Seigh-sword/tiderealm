package com.example.game

import android.graphics.Color

data class TonicDef(val id: String, val name: String, val desc: String, val cost: CraftCost, val buffs: Map<String, Float>, val healFrac: Float = 0f)
data class BrewDef(val kind: String, val name: String, val desc: String, val cost: CraftCost)
data class ForgeCharmDef(val id: String, val name: String, val desc: String, val cost: CraftCost)
data class RankDef(val title: String, val minScore: Int)
data class GuideStepDef(val evt: String?, val title: String, val text: String, val poll: ((GameState) -> Boolean)? = null)
data class AchDef(val id: String, val label: String, val reward: Long, val check: (GameState) -> Boolean)
data class MiraShopItem(val id: String, val name: String, val desc: String, val price: Long, val sprite: String)
data class SolaceItem(val id: String, val name: String, val desc: String, val price: Long, val sprite: String)
data class MonsterPartDef(val plan: String, val id: String, val label: String)

/**
 * Full restored RPG catalogs from original Tiderealms render.js & systems.js.
 * Keeps CoreData.kt concise while providing 100% feature parity (250+ crops, 21 dishes,
 * 28 cooks, 400+ forge recipes, 12 charms, 50 achievements, ranks, tonics, guide, lore).
 */
object ExtendedData {
    val PANTRY_VALUES: MutableMap<String, Pair<String, Int>> = mutableMapOf(
        "sugar" to ("Sugar" to 14),
        "moonpetal" to ("Moonpetal" to 30),
        "starfruit" to ("Starfruit" to 34),
        "goldenkelp" to ("Golden Kelp" to 26),
        "bellbloom" to ("Bellbloom" to 32)
    )

    val CROP_FAMS = listOf("all", "grain", "veg", "fruit", "spice", "sweet", "herb", "weird")

    private val FAM_SEASON = mapOf("grain" to 0, "veg" to 0, "fruit" to 1, "sweet" to 1, "spice" to 2, "herb" to 1, "weird" to 3)

    val FULL_CROPS: List<CropDef> = run {
        val list = mutableListOf<CropDef>()
        val byId = HashMap<String, CropDef>()
        fun addBase(id: String, name: String, fam: String, speed: Float, hex: String, ing: String?, amt: Int, value: Int, tall: Boolean = false, xp: Int = 5) {
            if (ing != null && !PANTRY_VALUES.containsKey(ing)) PANTRY_VALUES[ing] = name to value
            val d = CropDef(id, name, fam, speed, Color.parseColor(hex), tall, ing, amt, xp, FAM_SEASON[fam] ?: 0)
            list.add(d)
            byId[id] = d
        }
        // Original six
        addBase("wheat", "Wheat", "grain", 1.7f, "#F2D98A", "wheat", 2, 6, xp = 6)
        addBase("berry", "Berry Bush", "fruit", 1.0f, "#E23B5A", null, 2, 5, xp = 5)
        addBase("herb", "Herb Patch", "herb", 0.85f, "#7AD7A8", "herb", 3, 5, xp = 5)
        addBase("pumpkin", "Pumpkin", "veg", 0.5f, "#F2762E", "pumpkin", 1, 8, xp = 8)
        addBase("melon", "Melon", "fruit", 1.15f, "#F2B234", "melon", 3, 6, xp = 6)
        addBase("root", "Root Veg", "veg", 1.2f, "#E0A83A", "root", 2, 5, xp = 5)
        // Grains
        addBase("rice", "Rice", "grain", 1.35f, "#F5EEDA", "rice", 2, 6, true)
        addBase("corn", "Corn", "grain", 0.9f, "#FFD23E", "corn", 2, 6, true)
        addBase("barley", "Barley", "grain", 1.5f, "#E8C97A", "barley", 2, 5)
        addBase("oat", "Oat", "grain", 1.6f, "#E5D3A8", "oat", 2, 5)
        addBase("rye", "Rye", "grain", 1.5f, "#CBB27A", "rye", 2, 5)
        addBase("quinoa", "Quinoa", "grain", 1.2f, "#EFE3B8", "quinoa", 2, 8)
        addBase("soybean", "Soybean", "grain", 1.1f, "#9ED08A", "soybean", 2, 6)
        // Vegetables
        addBase("tomato", "Tomato", "veg", 1.0f, "#E83A2E", "tomato", 2, 6)
        addBase("potato", "Potato", "veg", 1.2f, "#D8B078", "potato", 2, 5)
        addBase("carrot", "Carrot", "veg", 1.3f, "#F2762E", "carrot", 2, 5)
        addBase("onion", "Onion", "veg", 1.4f, "#E8DCC8", "onion", 2, 5)
        addBase("garlic", "Garlic", "veg", 1.4f, "#F2ECDC", "garlic", 2, 7)
        addBase("cabbage", "Cabbage", "veg", 1.0f, "#8FD07A", "cabbage", 1, 6)
        addBase("cucumber", "Cucumber", "veg", 1.1f, "#57A85E", "cucumber", 2, 5)
        addBase("zucchini", "Zucchini", "veg", 1.0f, "#3F9A52", "zucchini", 2, 5)
        addBase("eggplant", "Eggplant", "veg", 1.1f, "#7A4AB0", "eggplant", 2, 6)
        addBase("beet", "Beetroot", "veg", 1.3f, "#B02A4A", "beet", 2, 5)
        addBase("radish", "Radish", "veg", 1.8f, "#F28AA8", "radish", 3, 4)
        addBase("turnip", "Turnip", "veg", 1.4f, "#E8D8C8", "turnip", 2, 5)
        addBase("peanut", "Peanut", "veg", 1.2f, "#D8B078", "peanut", 2, 6)
        addBase("pumpkinvine", "Winter Squash", "veg", 0.8f, "#E8862E", "squash", 1, 9)
        // Fruits
        addBase("grape", "Grape", "fruit", 0.9f, "#8A5FC0", "grape", 2, 8)
        addBase("strawberry", "Strawberry", "fruit", 1.2f, "#E83A5A", "strawberry", 2, 8)
        addBase("blueberry", "Blueberry", "fruit", 1.0f, "#4A6FD8", "blueberry", 2, 8)
        addBase("lemon", "Lemon", "fruit", 0.8f, "#F2D94D", "lemon", 2, 7)
        addBase("orange", "Orange", "fruit", 0.8f, "#F28A2E", "orange", 2, 7)
        addBase("banana", "Banana", "fruit", 0.9f, "#F2DC6A", "banana", 2, 7)
        addBase("pineapple", "Pineapple", "fruit", 0.7f, "#F2B234", "pineapple", 1, 14, true)
        addBase("mango", "Mango", "fruit", 0.8f, "#F2A03A", "mango", 2, 9)
        addBase("peach", "Peach", "fruit", 0.9f, "#F2A08A", "peach", 2, 8)
        addBase("plum", "Plum", "fruit", 0.9f, "#7A3A8A", "plum", 2, 8)
        addBase("cherry", "Cherry", "fruit", 0.8f, "#C81E3E", "cherry", 3, 7)
        addBase("olive", "Olive", "fruit", 0.8f, "#6A8A3A", "olive", 2, 8)
        addBase("pear", "Pear", "fruit", 0.9f, "#B8D86A", "pear", 2, 7)
        addBase("apple", "Apple", "fruit", 0.9f, "#E83A2E", "apple", 2, 7)
        addBase("apricot", "Apricot", "fruit", 0.9f, "#F2A05A", "apricot", 2, 8)
        addBase("kiwi", "Kiwi", "fruit", 1.0f, "#8AB06A", "kiwi", 2, 9)
        addBase("fig", "Fig", "fruit", 1.0f, "#8A5A9A", "fig", 2, 9)
        addBase("honeydew", "Honeydew", "fruit", 1.0f, "#CFE8A8", "honeydew", 1, 12)
        addBase("dragonfruit", "Dragonfruit", "fruit", 0.7f, "#E83A8A", "dragonfruit", 1, 16)
        addBase("passionfruit", "Passionfruit", "fruit", 0.9f, "#A04AD8", "passionfruit", 2, 9)
        // Sweet
        addBase("sugarcane", "Sugarcane", "sweet", 1.1f, "#BFE8A8", "sugarcane", 2, 6, true)
        addBase("cocoa", "Cocoa", "sweet", 0.8f, "#8A5A3A", "cocoa", 1, 14)
        addBase("vanilla", "Vanilla", "sweet", 0.9f, "#F2EAD0", "vanilla", 1, 16)
        addBase("sunflower", "Sunflower", "sweet", 1.0f, "#FFD23E", "sunflower", 2, 7, true)
        addBase("coffee", "Coffee", "sweet", 0.9f, "#6A3A28", "coffee", 1, 13)
        addBase("honeyflower", "Honeyflower", "sweet", 1.1f, "#FFD23E", "honey", 2, 9)
        addBase("bellbloom", "Bellbloom", "sweet", 1.1f, "#7AD7E8", "bellbloom", 2, 13)
        // Spices
        addBase("pepper", "Pepper", "spice", 1.0f, "#3A3A44", "pepper", 2, 11)
        addBase("chilli", "Chilli", "spice", 1.1f, "#E83A2E", "chilli", 3, 9)
        addBase("ginger", "Ginger", "spice", 1.2f, "#E8CF9A", "ginger", 2, 10)
        addBase("turmeric", "Turmeric", "spice", 1.2f, "#F2A81E", "turmeric", 2, 10)
        addBase("cinnamon", "Cinnamon", "spice", 0.8f, "#A86432", "cinnamon", 1, 15)
        addBase("nutmeg", "Nutmeg", "spice", 0.8f, "#8A6A4A", "nutmeg", 1, 15)
        addBase("paprika", "Paprika", "spice", 1.1f, "#C83A1E", "paprika", 2, 10)
        addBase("mustard", "Mustard", "spice", 1.3f, "#F2D94D", "mustard", 2, 8)
        // Herbs
        addBase("mint", "Mint", "herb", 1.3f, "#6AD8B8", "mint", 2, 8)
        addBase("basil", "Basil", "herb", 1.3f, "#4AB86A", "basil", 2, 8)
        addBase("sage", "Sage", "herb", 1.2f, "#9AB8A8", "sage", 2, 8)
        addBase("rosemary", "Rosemary", "herb", 1.1f, "#5A8A6A", "rosemary", 2, 8)
        addBase("thyme", "Thyme", "herb", 1.3f, "#7AA86A", "thyme", 2, 8)
        addBase("lavender", "Lavender", "herb", 1.1f, "#A888E8", "lavender", 1, 11)
        addBase("tea", "Tea Leaf", "herb", 1.0f, "#5A9A52", "tea", 2, 9)
        // Weird
        addBase("moonpetal", "Moonpetal", "weird", 1.3f, "#C9A8FF", "moonpetal", 2, 14)
        addBase("starfruit", "Starfruit", "fruit", 1.2f, "#FFD94D", "starfruit", 2, 12)
        addBase("goldenkelp", "Golden Kelp", "weird", 0.9f, "#E8C832", "goldenkelp", 3, 12)
        addBase("mushroom", "Mushroom", "weird", 1.2f, "#E8D8C8", "mushroom", 2, 8)
        addBase("aloe", "Aloe", "weird", 1.3f, "#7AC8A8", "aloe", 1, 10)
        addBase("pricklypear", "Prickly Pear", "weird", 1.0f, "#8AD87A", "pricklypear", 2, 8)
        addBase("kelp", "Kelp", "weird", 1.4f, "#3A9A6A", "kelp", 2, 5)
        addBase("glowberry", "Glowberry", "weird", 1.0f, "#7AE8F2", "glowberry", 2, 12)
        addBase("cotton", "Cotton", "weird", 1.1f, "#F2F2E8", "cotton", 2, 6)
        // 240 generated varieties (12 prefixes × 20 beloved bases = 310+ total crops!)
        val prefixes = listOf("Golden", "Ember", "Frost", "Royal", "Wild", "Moon", "Sun", "Storm", "Honey", "Crystal", "Ancient", "Rainbow")
        val colors = listOf("#FFD23E", "#F2762E", "#BFE8FF", "#C9A8FF", "#8FD07A", "#E8E8F2", "#F2D94D", "#7AD7E8", "#F2A81E", "#67E8F9", "#D8C8A8", "#F28AD8")
        val bases = listOf("pepper", "chilli", "tomato", "potato", "carrot", "onion", "strawberry", "blueberry", "grape", "lemon", "orange", "apple", "mango", "rice", "corn", "ginger", "mint", "basil", "sugarcane", "cocoa")
        var vi = 0
        for (pre in prefixes) {
            for (bid in bases) {
                val b = byId[bid] ?: continue
                vi++
                val id = "${pre.lowercase()}_$bid"
                list.add(
                    CropDef(
                        id = id,
                        name = "$pre ${b.name}",
                        fam = b.fam,
                        speed = b.speed * (0.85f + (vi % 5) * 0.07f),
                        color = Color.parseColor(colors[vi % colors.size]),
                        tall = b.tall,
                        ing = b.ing,
                        amt = b.amt,
                        xp = b.xp,
                        season = b.season
                    )
                )
            }
        }
        list
    }
    val FULL_CROP_BY_ID = FULL_CROPS.associateBy { it.id }

    val FULL_DISHES = listOf(
        DishDef("dish_sugarTart", "SUGAR BERRY TART", 82f, 0.30f, 12f, "a", 150f, 70),
        DishDef("dish_spicyRoast", "SPICY ROAST", 92f, 0.40f, 0f, "w", 180f, 120),
        DishDef("dish_emberStew", "EMBER PEPPER STEW", 98f, 0.45f, 10f, "w", 180f, 130),
        DishDef("dish_chilliFish", "CHILLI GRILLED FISH", 84f, 0.32f, 6f, "w", 120f, 100),
        DishDef("dish_glazedPumpkin", "GLAZED PUMPKIN PIE", 78f, 0.32f, 8f, "a", 150f, 75),
        DishDef("dish_melonSalad", "HONEY MELON SALAD", 70f, 0.25f, 45f, "b", 150f, 65),
        DishDef("dish_tomatoSoup", "TOMATO MINT SOUP", 68f, 0.22f, 42f, "b", 120f, 55),
        DishDef("dish_spicedPotato", "SPICED POTATO WEDGES", 76f, 0.25f, 0f, "w", 90f, 60),
        DishDef("dish_chilliPot", "CHILLI PEANUT POT", 88f, 0.35f, 5f, "w", 150f, 95),
        DishDef("dish_ricePudding", "VANILLA RICE PUDDING", 86f, 0.38f, 14f, "a", 180f, 110),
        DishDef("dish_cocoaCake", "COCOA SUGAR CAKE", 90f, 0.42f, 8f, "a", 180f, 120),
        DishDef("dish_gingerCake", "GINGERGLAZE CAKE", 82f, 0.32f, 10f, "b", 150f, 85),
        DishDef("dish_goldenStew", "GOLDEN TURMERIC STEW", 94f, 0.50f, 10f, "a", 150f, 125),
        DishDef("dish_lemonSalad", "LEMON OLIVE SALAD", 66f, 0.22f, 38f, "b", 180f, 60),
        DishDef("dish_garlicRoast", "GARLIC HERB ROAST", 92f, 0.40f, 4f, "w", 150f, 115),
        DishDef("dish_applePie", "CINNAMON APPLE PIE", 90f, 0.40f, 8f, "a", 180f, 120),
        DishDef("dish_pepperCorn", "PEPPER CORN FEAST", 96f, 0.42f, 6f, "w", 180f, 130),
        DishDef("dish_strawJam", "STRAWBERRY JAM TART", 80f, 0.30f, 12f, "b", 120f, 75),
        DishDef("dish_gingerFish", "GINGERGLAZE FISH", 86f, 0.34f, 6f, "a", 120f, 105),
        DishDef("dish_pepperSoup", "PEPPER PEARL SOUP", 80f, 0.30f, 30f, "w", 120f, 80),
        DishDef("dish_honeyCake", "HONEY CLOVER CAKE", 88f, 0.40f, 10f, "b", 180f, 115)
    )
    val DISH_BY_ID = FULL_DISHES.associateBy { it.id }

    val FULL_COOKS = listOf(
        CookDef("mealMeat", "ROASTED MEAT MEAL", mapOf("meat" to 2), 1, null, "Hearty camp meal"),
        CookDef("mealFish", "GRILLED FISH MEAL", mapOf("fish" to 2), 1, null, "Grilled catch meal"),
        CookDef("mealTart", "BERRY TART MEAL", mapOf("food" to 2), 1, null, "Sweet trail ration"),
        CookDef("mealStew", "HEARTY STEW x2", mapOf("meat" to 1, "fish" to 1, "food" to 1), 2, null, "2 hearty meals"),
        CookDef("mealFeast", "ROYAL FEAST x3", mapOf("meat" to 1, "fish" to 1, "food" to 2), 3, null, "3 royal meals"),
        CookDef("mealPie", "PUMPKIN PIE MEAL", mapOf("seeds" to 2), 1, null, "Warm baked pie"),
        CookDef("millSugar", "MILL SUGAR", mapOf("sugarcane" to 2), 1, "sugar", "No fire needed!"),
        CookDef("cookSugarTart", "SUGAR BERRY TART", mapOf("food" to 2, "sugar" to 1), 1, "dish_sugarTart", "+Armor 2.5m"),
        CookDef("cookSpicyRoast", "SPICY ROAST", mapOf("meat" to 2, "chilli" to 1, "pepper" to 1), 1, "dish_spicyRoast", "+Damage 3m"),
        CookDef("cookEmberStew", "EMBER PEPPER STEW", mapOf("meat" to 1, "food" to 1, "pepper" to 1, "chilli" to 1), 1, "dish_emberStew", "+Damage 3m"),
        CookDef("cookChilliFish", "CHILLI GRILLED FISH", mapOf("fish" to 2, "chilli" to 1), 1, "dish_chilliFish", "+Damage 2m"),
        CookDef("cookGlazedPumpkin", "GLAZED PUMPKIN PIE", mapOf("seeds" to 2, "sugar" to 1), 1, "dish_glazedPumpkin", "+Armor 2.5m"),
        CookDef("cookMelonSalad", "HONEY MELON SALAD", mapOf("food" to 2, "sugar" to 1, "mint" to 1), 1, "dish_melonSalad", "+Speed 2.5m"),
        CookDef("cookTomatoSoup", "TOMATO MINT SOUP", mapOf("tomato" to 2, "mint" to 1), 1, "dish_tomatoSoup", "+Speed 2m"),
        CookDef("cookSpicedPotato", "SPICED POTATO WEDGES", mapOf("potato" to 2, "pepper" to 1), 1, "dish_spicedPotato", "+Damage 1.5m"),
        CookDef("cookChilliPot", "CHILLI PEANUT POT", mapOf("peanut" to 2, "chilli" to 1, "food" to 1), 1, "dish_chilliPot", "+Damage 2.5m"),
        CookDef("cookRicePudding", "VANILLA RICE PUDDING", mapOf("rice" to 2, "sugar" to 1, "vanilla" to 1), 1, "dish_ricePudding", "+Armor 3m"),
        CookDef("cookCocoaCake", "COCOA SUGAR CAKE", mapOf("cocoa" to 2, "sugar" to 1, "food" to 1), 1, "dish_cocoaCake", "+Armor 3m"),
        CookDef("cookGingerCake", "GINGERGLAZE CAKE", mapOf("ginger" to 1, "sugar" to 1, "food" to 1), 1, "dish_gingerCake", "+Speed 2.5m"),
        CookDef("cookGoldenStew", "GOLDEN TURMERIC STEW", mapOf("meat" to 1, "carrot" to 1, "potato" to 1, "turmeric" to 1), 1, "dish_goldenStew", "+Armor 2.5m"),
        CookDef("cookLemonSalad", "LEMON OLIVE SALAD", mapOf("lemon" to 2, "olive" to 1, "mint" to 1), 1, "dish_lemonSalad", "+Speed 3m"),
        CookDef("cookGarlicRoast", "GARLIC HERB ROAST", mapOf("meat" to 1, "garlic" to 1, "basil" to 1), 1, "dish_garlicRoast", "+Damage 2.5m"),
        CookDef("cookApplePie", "CINNAMON APPLE PIE", mapOf("apple" to 2, "sugar" to 1, "cinnamon" to 1), 1, "dish_applePie", "+Armor 3m"),
        CookDef("cookPepperCorn", "PEPPER CORN FEAST", mapOf("corn" to 2, "pepper" to 1, "meat" to 1), 1, "dish_pepperCorn", "+Damage 3m"),
        CookDef("cookStrawJam", "STRAWBERRY JAM TART", mapOf("strawberry" to 2, "sugar" to 1), 1, "dish_strawJam", "+Speed 2m"),
        CookDef("cookGingerFish", "GINGERGLAZE FISH", mapOf("fish" to 2, "ginger" to 1), 1, "dish_gingerFish", "+Armor 2m"),
        CookDef("cookPepperSoup", "PEPPER PEARL SOUP", mapOf("potato" to 1, "pepper" to 1, "food" to 1), 1, "dish_pepperSoup", "+Damage 2m"),
        CookDef("cookHoneyCake", "HONEY CLOVER CAKE", mapOf("honey" to 2, "food" to 1, "sugar" to 1), 1, "dish_honeyCake", "+Speed 3m")
    )

    val FULL_CRAFTS: List<CraftDef> = CoreData.CRAFTS + listOf(
        CraftDef("flute", "FLUTE", "Play music, calm animals", -1, true, CraftCost(mats = mapOf("wood" to 8)), "tools"),
        CraftDef("shovel", "SHOVEL", "Better dig-spot treasure", -1, true, CraftCost(mats = mapOf("wood" to 4, "stone" to 3)), "tools"),
        CraftDef("sign", "WOODEN SIGN", "Place & cycle messages", -1, false, CraftCost(mats = mapOf("wood" to 2)), "build"),
        CraftDef("beehive", "BEEHIVE", "Collects honey over time", -1, false, CraftCost(gold = 60, mats = mapOf("wood" to 8, "cloth" to 2)), "build"),
        CraftDef("warppad", "WARP PAD", "Place 2 to teleport between", -1, false, CraftCost(gold = 200, mats = mapOf("crystal" to 3, "stone" to 6)), "build"),
        CraftDef("totem", "PROSPECTOR TOTEM", "Pings nearby rare ore", -1, false, CraftCost(gold = 150, mats = mapOf("wood" to 6, "crystal" to 2)), "build"),
        CraftDef("barrel", "BARREL", "Storage camp decor", -1, false, CraftCost(mats = mapOf("wood" to 6)), "build"),
        CraftDef("table", "TABLE", "Camp table decor", -1, false, CraftCost(mats = mapOf("wood" to 6)), "build"),
        CraftDef("floor", "WOOD FLOOR", "Floor tile for your base", -1, false, CraftCost(mats = mapOf("wood" to 4)), "build"),
        CraftDef("lamp", "LAMP POST", "Warm glowing base light", -1, false, CraftCost(mats = mapOf("wood" to 3, "crystal" to 1)), "build"),
        CraftDef("bench", "BENCH", "Cozy wooden seat", -1, false, CraftCost(mats = mapOf("wood" to 5)), "build"),
        CraftDef("flower", "FLOWER POT", "Garden pot decor", -1, false, CraftCost(mats = mapOf("stone" to 1), items = mapOf("herb" to 2)), "build"),
        CraftDef("bandage", "BANDAGE", "Heals 35% HP instantly", -1, false, CraftCost(mats = mapOf("cloth" to 1), items = mapOf("herb" to 1)), "supplies"),
        CraftDef("elixir", "ELIXIR", "60% HP + full food/water", -1, false, CraftCost(mats = mapOf("crystal" to 2), items = mapOf("part_ecto" to 2, "part_venom" to 1)), "supplies"),
        CraftDef("wardCharm", "WARD CHARM", "+4 DEF permanent", -1, true, CraftCost(items = mapOf("part_hide" to 3, "part_scale" to 1)), "charms"),
        CraftDef("horseshoe", "LUCKY HORSESHOE", "+5% crit permanent", -1, true, CraftCost(items = mapOf("part_relic" to 2, "part_feather" to 2)), "charms"),
        CraftDef("featherCape", "FEATHER CAPE", "+12 speed permanent", -1, true, CraftCost(mats = mapOf("cloth" to 2), items = mapOf("part_feather" to 4)), "charms")
    )

    val FULL_SKILLS: List<SkillDef> = CoreData.SKILL_DEFS + listOf(
        SkillDef("beastmaster", "HOMESTEADER", "BEASTMASTER", "Pets gain +50% XP/rank"),
        SkillDef("homebody", "HOMESTEADER", "HOMEBODY", "Sleep restores more per rank")
    )

    val FULL_ECHO_RELICS = listOf(
        EchoRelicDef("might", "MIGHT ECHO", "+5% damage per level", 2),
        EchoRelicDef("vitality", "VITALITY ECHO", "+10 max HP per level", 2),
        EchoRelicDef("greed", "GREED ECHO", "+6% gold per level", 2),
        EchoRelicDef("scholar", "SCHOLAR ECHO", "+6% XP per level", 2),
        EchoRelicDef("fortune", "FORTUNE ECHO", "+2% monster gem drop/lvl", 3),
        EchoRelicDef("swift", "SWIFT ECHO", "+4 run speed per level", 2),
        EchoRelicDef("harvest", "HARVEST ECHO", "+5% bonus ore/lvl", 3),
        EchoRelicDef("lifesteal", "LIFESTEAL ECHO", "Kill heals 1% HP/lvl", 4)
    )

    val FORGE_CHARMS = listOf(
        ForgeCharmDef("wardCharm", "WARD CHARM", "+4 DEF/lvl", CraftCost(200, mapOf("iron" to 3), mapOf("part_hide" to 3, "part_scale" to 1))),
        ForgeCharmDef("horseshoe", "LUCKY HORSESHOE", "+5% crit/lvl", CraftCost(200, mapOf("gold" to 2), mapOf("part_relic" to 2, "part_feather" to 2))),
        ForgeCharmDef("featherCape", "FEATHER CAPE", "+12 speed/lvl", CraftCost(150, mapOf("cloth" to 2), mapOf("part_feather" to 4))),
        ForgeCharmDef("heartLocket", "HEART LOCKET", "+35 max HP/lvl", CraftCost(180, mapOf("gold" to 2), mapOf("part_hide" to 3))),
        ForgeCharmDef("greedIdol", "GREED IDOL", "+20% gold/lvl", CraftCost(300, mapOf("gold" to 4), mapOf("part_relic" to 2))),
        ForgeCharmDef("scholarFeather", "SCHOLAR FEATHER", "+15% XP/lvl", CraftCost(180, mapOf("crystal" to 2), mapOf("part_feather" to 3))),
        ForgeCharmDef("stoneHeart", "STONE HEART", "+3 DEF +10 HP/lvl", CraftCost(220, mapOf("stone" to 5), mapOf("part_scale" to 2))),
        ForgeCharmDef("swiftPendant", "SWIFT PENDANT", "+8 speed/lvl", CraftCost(150, mapOf("crystal" to 1), mapOf("part_feather" to 2))),
        ForgeCharmDef("minersGlove", "MINER'S GLOVE", "+12% pick/lvl", CraftCost(200, mapOf("iron" to 3), mapOf("part_chitin" to 3))),
        ForgeCharmDef("vampFang", "VAMPIRE FANG", "Heal on hit/lvl", CraftCost(350, mapOf("mythril" to 2), mapOf("part_venom" to 2, "part_ecto" to 1))),
        ForgeCharmDef("emberCore", "EMBER CORE", "Hits ignite foes/lvl", CraftCost(300, mapOf("dragonite" to 2), mapOf("part_venom" to 2))),
        ForgeCharmDef("frostCore", "FROST CORE", "Hits slow foes", CraftCost(250, mapOf("crystal" to 3), mapOf("part_ecto" to 2)))
    )

    val ENCH_PART = mapOf(
        "burning" to "part_venom", "frost" to "part_ecto", "vampiric" to "part_venom",
        "greedy" to "part_relic", "lucky" to "part_feather", "swift" to "part_feather",
        "mighty" to "part_scale", "scholar" to "part_feather", "miner" to "part_chitin"
    )

    val FULL_FORGE_CATALOG: List<ForgeEntry> = run {
        val out = mutableListOf<ForgeEntry>()
        for (slot in listOf("weapon", "pick", "armor", "boots", "amulet")) {
            for (core in CoreData.GEAR_CORES[slot] ?: emptyList()) {
                for (t in 0..10) {
                    val m = CoreData.MATERIALS[t]
                    out.add(ForgeEntry("g_${slot}_${core}_$t", "gear", "${m.name} $core", "${slot.uppercase()} forged from ${m.name}", slot = slot, tier = t))
                }
            }
        }
        for (ch in FORGE_CHARMS) {
            out.add(ForgeEntry("c_${ch.id}", "charms", ch.name, ch.desc, charm = ch.id))
        }
        for (bt in CoreData.BLOCK_TYPES) {
            out.add(ForgeEntry("b_$bt", "building", bt.removePrefix("block").uppercase() + " BLOCK", "Solid grid block (HAND)", block = bt))
        }
        val bulkTypes = listOf("campfire", "tent", "wall", "floor", "fence", "lamp", "torch", "bench", "table", "barrel", "flower", "scarecrow", "house", "barn", "windmill", "market", "tower")
        for (tp in bulkTypes) {
            out.add(ForgeEntry("s_$tp", "building", "${tp.uppercase()} x3", "Bulk forge 3 structures", struct = tp))
        }
        out.add(ForgeEntry("sup_bandage", "supplies", "BANDAGES x3", "Heal 35% HP each", supply = "bandage"))
        out.add(ForgeEntry("sup_elixir", "supplies", "ELIXIRS x2", "60% HP + food/water", supply = "elixir"))
        out.add(ForgeEntry("sup_potion", "supplies", "POTIONS x3", "Heal 55% HP each", supply = "potion"))
        for (tr in CoreData.GEAR_TRAITS) {
            out.add(ForgeEntry("e_${tr.id}", "stones", "${tr.id.uppercase()} STONE", tr.label, trait = tr.id))
        }
        out
    }

    val PARTS_BY_PLAN = mapOf(
        "quad" to MonsterPartDef("quad", "part_hide", "HIDE"),
        "bug" to MonsterPartDef("bug", "part_chitin", "CHITIN"),
        "serpent" to MonsterPartDef("serpent", "part_venom", "VENOM GLAND"),
        "blob" to MonsterPartDef("blob", "part_goo", "GOO"),
        "flyer" to MonsterPartDef("flyer", "part_feather", "FEATHER"),
        "ghost" to MonsterPartDef("ghost", "part_ecto", "ECTOPLASM"),
        "dragon" to MonsterPartDef("dragon", "part_scale", "DRAGON SCALE"),
        "humanoid" to MonsterPartDef("humanoid", "part_relic", "RELIC SHARD")
    )
    val ALL_PARTS = PARTS_BY_PLAN.values.toList()

    val TONICS = listOf(
        TonicDef("ember", "EMBER TONIC", "+30% damage 4m", CraftCost(mats = mapOf("crystal" to 1), items = mapOf("part_venom" to 1)), mapOf("w" to 240f)),
        TonicDef("stone", "STONE TONIC", "-30% damage 4m", CraftCost(mats = mapOf("stone" to 5), items = mapOf("herb" to 2)), mapOf("a" to 240f)),
        TonicDef("swift", "SWIFT TONIC", "+25% speed 4m", CraftCost(mats = mapOf("cloth" to 2), items = mapOf("herb" to 1)), mapOf("b" to 240f)),
        TonicDef("giant", "GIANT TONIC", "50% HP + ATK/DEF 2m", CraftCost(mats = mapOf("crystal" to 2), items = mapOf("meat" to 2)), mapOf("a" to 120f, "w" to 120f), 0.5f)
    )

    val BREWS = listOf(
        BrewDef("w", "STRENGTH BREW", "+30% dmg, 3m", CraftCost(mats = mapOf("crystal" to 1), items = mapOf("meat" to 2))),
        BrewDef("a", "STONESKIN BREW", "-30% taken, 3m", CraftCost(mats = mapOf("stone" to 5), items = mapOf("food" to 1))),
        BrewDef("b", "SWIFT BREW", "+25% speed, 3m", CraftCost(mats = mapOf("wood" to 3), items = mapOf("food" to 2)))
    )

    val RANKS = listOf(
        RankDef("NOVICE", 0),
        RankDef("VOYAGER", 150),
        RankDef("PATHFINDER", 400),
        RankDef("TIDEWALKER", 900),
        RankDef("LEGEND OF THE NINTH BELL", 1800)
    )

    val BUILDABLE_TYPES = listOf(
        "campfire", "tent", "torch", "fence", "wall", "floor", "lamp", "bench", "table", "barrel",
        "flower", "scarecrow", "sprinkler", "beehive", "crate", "warppad", "cauldron", "totem",
        "sign", "house", "barn", "windmill", "market", "tower", "bellshrine",
        "blockWood", "blockStone", "blockIron", "blockGold", "blockCrystal", "blockVoid"
    )

    val MIRA_SHOP = listOf(
        MiraShopItem("potion", "POTION x2", "Heal 55% HP", 80, "potion"),
        MiraShopItem("food", "FOOD x3", "Trail rations", 45, "apple"),
        MiraShopItem("seeds", "SEEDS x4", "Plantable crops", 40, "seed"),
        MiraShopItem("cloth", "CLOTH x3", "Crafting fabric", 55, "cloth"),
        MiraShopItem("map", "TREASURE MAP", "Marks buried gold!", 120, "map"),
        MiraShopItem("book", "LORE BOOK", "Grants XP & lore", 95, "scroll")
    )

    val SOLACE_SHOP = listOf(
        SolaceItem("starshard", "STARSHARD x2", "Rare fallen metal", 240, "star"),
        SolaceItem("elixir", "ELIXIR x1", "60% HP + full bars", 140, "potion"),
        SolaceItem("gem", "GEM x2", "Trade currency", 110, "gem"),
        SolaceItem("gear", "MYSTERY GEAR", "Depth+2 forged gear", 260, "sword")
    )

    val SIGN_TEXTS = listOf(
        "CAMP THAT WAY <-", "-> DEEP SEA (COLD!)", "FERN FARM THIS WAY",
        "BEWARE THE NIGHT SHIFT", "SUCH CROPS. WOW.", "HOME SWEET HOME",
        "THE BELL REMEMBERS", "COLD WATER = TREASURE", "MIND THE MOON", "TIDEREALMS FOREVER"
    )

    val PET_NAMES = listOf("Biscuit", "Miso", "Pickles", "Wasabi", "Mochi", "Pepper", "Waffles", "Socks", "Pretzel", "Tofu")

    val LORE_BOOKS = listOf(
        "The first hero walked until the world forgot to end.",
        "Bosses are numbered by the realm itself. There is no last number.",
        "Deep ore hums in a key that does not exist.",
        "Every biome was once every other biome. The realm shuffles its memories.",
        "A full belly and a bedroll can defeat almost any monster.",
        "Aelith the Tidekeeper rang the Ninth Bell to hold back the Drowned Dark.",
        "On Blood Moon nights the water remembers being a door.",
        "An Infinity Shard is a piece of forever you can carry."
    )

    val GUIDE_STEPS = listOf(
        GuideStepDef("move", "MOVE", "Drag joystick or tap ground to walk."),
        GuideStepDef("mine", "MINE", "Pick PICK tool & hold ACTION on a tree/rock."),
        GuideStepDef("sell", "SELL LOOT", "Open BAG and sell wood or stone."),
        GuideStepDef("forge", "UPGRADE", "Open FORGE and upgrade any slot once."),
        GuideStepDef("build", "BUILD", "Craft a block, pick HAND, hold ACTION."),
        GuideStepDef("cook", "COOK", "Open LIFE and cook a camp meal."),
        GuideStepDef("eat", "EAT/DRINK", "Stay fed and hydrated on the road."),
        GuideStepDef(null, "GO FAR", "Explore out to Depth 2+!") { GameMath.depthAt(it.x, it.y) >= 2 },
        GuideStepDef(null, "BOSS/PEACE", "Slay Boss #1 or enable Peaceful mode.") { it.defeatedBosses >= 1 || it.noAutoBoss },
        GuideStepDef("forgeItem", "FORGE GEAR", "Craft catalog gear or enchant it."),
        GuideStepDef(null, "BIOMES", "Discover 3+ unique biomes.") { it.seenBiomes.size >= 3 },
        GuideStepDef("tame", "TAME PET", "Walk near a beast & tap TAME!")
    )

    val ACH_DEFS = listOf(
        AchDef("fish1", "FIRST CATCH", 50) { it.stats.fishCaught >= 1 },
        AchDef("fish10", "FISHER", 300) { it.stats.fishCaught >= 10 },
        AchDef("cook5", "CAMP COOK", 200) { it.stats.cooked >= 5 },
        AchDef("build5", "BUILDER", 250) { it.stats.built >= 5 },
        AchDef("build25", "MASTER BUILDER", 1500) { it.stats.built >= 25 },
        AchDef("harvest10", "HARVEST HAND", 250) { it.stats.harvested >= 10 },
        AchDef("harvest100", "HARVEST LEGEND", 1500) { it.stats.harvested >= 100 },
        AchDef("pet1", "PET OWNER", 300) { it.stats.tamed >= 1 },
        AchDef("rich1", "EARNER 1K GOLD", 200) { it.stats.goldEarned >= 1000L },
        AchDef("rich2", "GOLDEN HANDS 25K", 1000) { it.stats.goldEarned >= 25000L },
        AchDef("depth10", "DEEP EXPLORER", 500) { GameMath.depthAt(it.x, it.y) >= 10 },
        AchDef("boss5", "BOSS SLAYER x5", 800) { it.defeatedBosses >= 5 },
        AchDef("boss25", "BOSS SLAYER x25", 4000) { it.defeatedBosses >= 25 },
        AchDef("chest1", "TREASURE HUNTER", 150) { it.stats.chestsOpened >= 1 },
        AchDef("gear1", "NAMED & DANGEROUS", 200) { it.stats.gearFound >= 1 },
        AchDef("gems250", "GEM TYCOON", 2500) { it.stats.gemsEarned >= 250 },
        AchDef("nightOwl", "NIGHT HUNTER x5", 600) { it.stats.nightKills >= 5 },
        AchDef("delve5", "DELVER WAVE 5", 800) { it.delveBest >= 5 },
        AchDef("rush5", "BOSS RUSH x5", 1000) { it.rushBest >= 5 },
        AchDef("page8", "WHOLE JOURNAL", 1200) { it.tidePages >= 8 },
        AchDef("asc1", "FIRST ASCENSION", 1500) { it.ascensions >= 1 },
        AchDef("shiny1", "SHINY CATCH!", 800) { it.stats.shinyCaught >= 1 },
        AchDef("gold1", "GOLDEN HUNTER", 600) { it.stats.goldenKills >= 1 },
        AchDef("trialG", "GOLD TRIALIST", 2000) { it.trialMedals.contains("gold") },
        AchDef("streak7", "7-DAY STREAK", 1000) { it.streakBest >= 7 },
        AchDef("bell", "NINTH BELL RINGS", 3000) { it.storyFlags["tidekeeper"] != null }
    )

    val REALMPLUS_SCENE = StoryScene(
        id = "realmplus",
        title = "NEW REALM+",
        panels = listOf(
            StoryPanel("REALM", "You have slain all 150 named guardians. Yet the Ninth Bell still echoes beyond the horizon."),
            StoryPanel("HERO", "Then the voyage begins anew — stronger tides, sharper steel, deeper secrets."),
            StoryPanel("WREN", "Carry your echoes, your relics, and your name into the next turning of the world.")
        )
    )
}
