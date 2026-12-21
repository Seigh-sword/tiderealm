package com.example.game

import android.graphics.Color
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Restored Tiderealms gameplay systems (shops, alchemy, enchanting, crate storage,
 * pets/taming, mounts, arenas, ranks, bounties, achievements, guide, treasure maps,
 * pantry/cooking, STR/VIT/AGI allocation, block cycling, and camp interactions).
 */
fun GameEngine.isBloodMoon(): Boolean = isNight() && (state.dayCount % 5 == 0)

fun GameEngine.festivalName(): String? {
    if (state.dayCount % 5 != 1) return null
    return when (((state.dayCount - 1) / 5) % 4) {
        0 -> "BLOSSOM FEST"
        1 -> "SUNFAIR"
        2 -> "HARVEST FEST"
        else -> "FROST EVE"
    }
}

fun GameEngine.cycleMinimapRange() {
    mmRange = when {
        mmRange < 1800f -> 2600f
        mmRange < 3500f -> 4500f
        else -> 1200f
    }
    onToast("Map zoom: ${mmRange.toInt()}m", true)
    onSfx("click")
}

fun GameEngine.cycleBlock() {
    val idx = CoreData.BLOCK_TYPES.indexOf(state.selBlock)
    state.selBlock = CoreData.BLOCK_TYPES[(idx + 1) % CoreData.BLOCK_TYPES.size]
    val label = state.selBlock.removePrefix("block").uppercase()
    onToast("Block: $label (x${state.stock[state.selBlock] ?: 0})", true)
    onSfx("click")
}

fun GameEngine.guideEvent(evt: String) {
    if (state.guideDone) return
    val step = ExtendedData.GUIDE_STEPS.getOrNull(state.guideStep) ?: return
    if (step.evt == evt) advanceGuide()
}

fun GameEngine.advanceGuide() {
    state.guideStep++
    val nxt = ExtendedData.GUIDE_STEPS.getOrNull(state.guideStep)
    if (nxt == null) {
        state.guideDone = true
        onToast("GUIDE COMPLETE! The endless realm is yours.", true)
    } else {
        onToast("GUIDE ${state.guideStep + 1}/${ExtendedData.GUIDE_STEPS.size}: ${nxt.title}", true)
    }
    onSfx("quest")
    onSaveRequest()
}

fun GameEngine.rankScore(): Int {
    val s = state
    return (GameMath.depthAt(s.x, s.y) * 8 +
        s.defeatedBosses * 6 +
        (s.stats.kills * 0.05).toInt() +
        (s.dexFish.size + s.dexCrops.size + s.seenBiomes.size + s.seenMobs.size) * 2 +
        s.tidePages * 20 +
        s.stats.jobsDone * 3 +
        s.delveBest * 4 +
        s.rushBest * 6 +
        s.ascensions * 400 +
        s.stats.huntsDone * 10)
}

fun GameEngine.rankTitle(): String {
    val sc = rankScore()
    var t = ExtendedData.RANKS.first().title
    for (r in ExtendedData.RANKS) if (sc >= r.minScore) t = r.title
    return t
}

fun GameEngine.nearCamp(r: Float = 260f): Boolean =
    state.dim == "overworld" && hypot(state.x.toDouble(), state.y.toDouble()) <= r

fun GameEngine.nearStructure(type: String, r: Float = 180f): StructureEntity? =
    state.structures.firstOrNull {
        it.type == type && it.dim == state.dim && GameMath.dist2(state.x, state.y, it.x, it.y) <= r * r
    }

fun GameEngine.allocStat(stat: String) {
    if (state.points <= 0) { onToast("No skill points! Level up or work out at camp.", false); return }
    state.points--
    when (stat) {
        "str" -> state.str++
        "vit" -> state.vit++
        "agi" -> state.agi++
    }
    calcPlayer()
    if (stat == "vit") state.hp = (state.hp + 10f).coerceAtMost(playerStats.maxHp)
    onSfx("level")
    onToast("${stat.uppercase()} +1!", true)
    onSaveRequest()
}

fun GameEngine.sellMaterial(id: String, qty: Int) {
    val have = state.inv[id] ?: 0
    if (have <= 0) return
    val m = CoreData.MAT_BY_ID[id] ?: return
    val sell = if (qty <= 0) have else qty.coerceAtMost(have)
    val earn = sell.toLong() * m.value * (1 + state.townRep / 100)
    state.inv[id] = have - sell
    state.gold += earn
    state.stats.goldEarned += earn
    floater(state.x, state.y - 26f, "+${GameMath.fmt(earn)}g", Color.parseColor("#FFD94D"), 13f)
    onSfx("coin")
    onToast("Sold $sell ${m.name} for ${GameMath.fmt(earn)}g", true)
    guideEvent("sell")
    checkAchievements()
    onSaveRequest()
}

fun GameEngine.brewPotion() {
    if (state.food < 3 || state.gold < 10) { onToast("Need 3 Food + 10g to brew a Potion.", false); return }
    state.food -= 3; state.gold -= 10; state.potions++
    onSfx("heal")
    onToast("Brewed +1 Potion!", true)
    onSaveRequest()
}

fun GameEngine.useBandage() {
    val have = state.stock["bandage"] ?: 0
    if (have <= 0) { onToast("No Bandages! Craft or forge one.", false); return }
    state.stock["bandage"] = have - 1
    state.hp = (state.hp + playerStats.maxHp * 0.35f).coerceAtMost(playerStats.maxHp)
    onSfx("heal")
    onToast("Bandage healed 35% HP!", true)
    onSaveRequest()
}

fun GameEngine.useElixir() {
    val have = state.stock["elixir"] ?: 0
    if (have <= 0) { onToast("No Elixirs! Forge one.", false); return }
    state.stock["elixir"] = have - 1
    state.hp = (state.hp + playerStats.maxHp * 0.60f).coerceAtMost(playerStats.maxHp)
    state.hunger = 100f; state.thirst = 100f
    onSfx("level")
    onToast("Elixir restored 60% HP + full bars!", true)
    onSaveRequest()
}

fun GameEngine.useHomeCharm() {
    if (state.owned["homeCharm"] != true) { onToast("Craft the Homeward Charm first!", false); return }
    if (state.homeCharmCd > 0f) { onToast("Charm cooling: ${state.homeCharmCd.toInt()}s", false); return }
    state.homeCharmCd = 45f
    warpHome()
}

fun GameEngine.refillWaterskin() {
    state.waterskinCharges = 5
    onSfx("pickup")
    onToast("Waterskin refilled (5/5)!", true)
}

fun GameEngine.refillWateringCan() {
    state.canCharges = 6
    onSfx("pickup")
    onToast("Watering Can refilled (6/6)!", true)
}

fun GameEngine.readBook() {
    if (state.books <= 0) { onToast("Find Books in chests or buy from Mira!", false); return }
    state.books--
    gainXp(45)
    val line = ExtendedData.LORE_BOOKS.random()
    onToast(line, true)
    onSfx("quest")
    onSaveRequest()
}

fun GameEngine.useTreasureMap() {
    if (state.maps <= 0) { onToast("Buy a Treasure Map from Mira!", false); return }
    state.maps--
    val ang = Random.nextFloat() * Math.PI.toFloat() * 2f
    val dist = 620f + Random.nextFloat() * 1400f
    state.hasTreasure = true
    state.treasureX = state.x + cos(ang) * dist
    state.treasureY = state.y + sin(ang) * dist
    onToast("Buried treasure X marked on your map!", true)
    onSfx("quest")
    onSaveRequest()
}

fun GameEngine.eatDish(dishId: String) {
    val have = state.pantry[dishId] ?: 0
    if (have <= 0) return
    val def = ExtendedData.DISH_BY_ID[dishId] ?: return
    state.pantry[dishId] = have - 1
    state.hunger = (state.hunger + def.hunger).coerceAtMost(100f)
    state.thirst = (state.thirst + def.thirst).coerceAtMost(100f)
    state.hp = (state.hp + playerStats.maxHp * def.heal).coerceAtMost(playerStats.maxHp)
    state.buffs[def.buff] = maxOf(state.buffs[def.buff] ?: 0f, def.secs)
    calcPlayer()
    onSfx("heal")
    onToast("Ate ${def.name}! Buff active.", true)
    guideEvent("eat")
    onSaveRequest()
}

fun GameEngine.sellAllPantry() {
    var total = 0L
    state.pantry.keys.toList().forEach { k ->
        val amt = state.pantry[k] ?: 0
        if (amt > 0) {
            val valEach = ExtendedData.PANTRY_VALUES[k]?.second
                ?: ExtendedData.DISH_BY_ID[k]?.value ?: 8
            total += amt.toLong() * valEach
            state.pantry[k] = 0
        }
    }
    if (total <= 0L) { onToast("Pantry is empty.", false); return }
    state.gold += total
    state.stats.goldEarned += total
    onSfx("coin")
    onToast("Sold pantry goods for ${GameMath.fmt(total)}g!", true)
    onSaveRequest()
}

fun GameEngine.millSugar() {
    val cane = state.pantry["sugarcane"] ?: 0
    if (cane < 2) { onToast("Need 2 Sugarcane to mill Sugar.", false); return }
    state.pantry["sugarcane"] = cane - 2
    state.pantry["sugar"] = (state.pantry["sugar"] ?: 0) + 1
    state.stats.milled++
    onSfx("pickup")
    onToast("Milled 1 Sugar!", true)
    onSaveRequest()
}

fun GameEngine.restAtCamp() {
    if (state.gold < 30) { onToast("Need 30g to rest at camp.", false); return }
    state.gold -= 30
    state.hp = playerStats.maxHp
    state.hunger = 100f
    state.thirst = 100f
    onSfx("heal")
    onToast("Rested at camp — full HP, food & water!", true)
    onSaveRequest()
}

fun GameEngine.sleepAction() {
    val canSleep = nearCamp(220f) || state.owned["bedroll"] == true || nearStructure("tent", 160f) != null
    if (!canSleep) { onToast("Craft a Bedroll or walk to camp to sleep!", false); return }
    state.timeOfDay = 0.25f
    state.dayCount++
    val bonus = (state.skills["homebody"] ?: 0) * 0.1f
    state.hp = (state.hp + playerStats.maxHp * (0.6f + bonus)).coerceAtMost(playerStats.maxHp)
    state.stats.slept++
    ensureJobs()
    onSfx("heal")
    onToast("Slept till Day ${state.dayCount}! Refreshed.", true)
    onSaveRequest()
}

fun GameEngine.dailyWorkout() {
    if (state.lastWorkoutDay == state.dayCount) { onToast("Already trained today! Come back tomorrow.", false); return }
    state.lastWorkoutDay = state.dayCount
    state.points++
    gainXp(25)
    onSfx("level")
    onToast("Camp workout done! +1 Skill Point!", true)
    onSaveRequest()
}

fun GameEngine.nearestTamable(): EnemyEntity? =
    visibleEnemies.firstOrNull { !it.dead && GameMath.dist2(state.x, state.y, it.x, it.y) < 110f * 110f && (it.def.spritePlan == "quad" || it.def.spritePlan == "blob") }

fun GameEngine.tameNearestAnimal() {
    val target = nearestTamable()
    if (target == null) { onToast("Walk close to a wild beast to tame it!", false); return }
    if (state.meat <= 0) { onToast("Need 1 Meat to tame a pet!", false); return }
    state.meat--
    target.dead = true
    val kind = listOf("sheep", "cow", "rabbit", "deer", "goat").random()
    val name = ExtendedData.PET_NAMES.random()
    state.pets.add(PetEntity(kind = kind, name = name, x = target.x, y = target.y))
    state.stats.tamed++
    burst(target.x, target.y, Color.parseColor("#FF8FAB"), 18, 120f, 4f, 0.7f)
    onSfx("quest")
    onToast("Tamed $name the ${target.def.name}!", true)
    guideEvent("tame")
    checkAchievements()
    onSaveRequest()
}

fun GameEngine.setPetMode(id: String, mode: String) {
    state.pets.firstOrNull { it.id == id }?.mode = mode
    onToast("Pet mode: ${mode.uppercase()}", true)
    onSaveRequest()
}

fun GameEngine.renamePet(id: String, newName: String) {
    state.pets.firstOrNull { it.id == id }?.name = newName.ifBlank { "Buddy" }.take(14)
    onSaveRequest()
}

fun GameEngine.playFlute() {
    if (state.owned["flute"] != true) { onToast("Craft the Flute first (LIFE tab)!", false); return }
    state.stats.musicPlayed++
    emoteText = "♪ ♫"
    emoteTimer = 2.4f
    burst(state.x, state.y - 16f, Color.parseColor("#7AD7E8"), 12, 70f, 3f, 0.8f)
    onSfx("quest")
    onToast("A gentle tune calms nearby beasts.", true)
    onSaveRequest()
}

fun GameEngine.doEmote() {
    val lines = listOf("★!", "CHEERS!", "VICTORY!", "HELLO!", "DANCE!")
    emoteText = lines.random()
    emoteTimer = 2.0f
    state.stats.danced++
    burst(state.x, state.y - 12f, Color.parseColor("#FFD94D"), 14, 100f, 3f, 0.6f)
    onSfx("click")
}

fun GameEngine.placeStructure(type: String) {
    val have = state.stock[type] ?: 0
    if (have <= 0) { onToast("Craft $type first!", false); return }
    state.stock[type] = have - 1
    val px = state.x + cos(state.face) * 52f
    val py = state.y + sin(state.face) * 52f
    state.structures.add(StructureEntity(type = type, x = px, y = py, dim = state.dim))
    state.stats.built++
    onSfx("pickup")
    onToast("Placed ${type.uppercase()}!", true)
    guideEvent("build")
    checkAchievements()
    onSaveRequest()
}

fun GameEngine.demolishNearest() {
    val st = state.structures.firstOrNull {
        it.dim == state.dim && GameMath.dist2(state.x, state.y, it.x, it.y) <= 95f * 95f
    }
    if (st == null) { onToast("Stand near a structure to pick it up.", false); return }
    state.structures.remove(st)
    state.stock[st.type] = (state.stock[st.type] ?: 0) + 1
    onSfx("hit")
    onToast("Picked up ${st.type.uppercase()}.", true)
    onSaveRequest()
}

fun GameEngine.brewTonic(id: String) {
    if (nearStructure("cauldron", 200f) == null) { onToast("Place an Alchemy Cauldron nearby!", false); return }
    val t = ExtendedData.TONICS.firstOrNull { it.id == id } ?: return
    if (!canPayExtended(t.cost)) { onToast("Missing ingredients for ${t.name}", false); return }
    payExtended(t.cost)
    t.buffs.forEach { (k, v) -> state.buffs[k] = maxOf(state.buffs[k] ?: 0f, v) }
    if (t.healFrac > 0f) state.hp = (state.hp + playerStats.maxHp * t.healFrac).coerceAtMost(playerStats.maxHp)
    state.stats.tonicsBrewed++
    calcPlayer()
    onSfx("heal")
    onToast("${t.name} active!", true)
    onSaveRequest()
}

fun GameEngine.brewSimple(kind: String) {
    val b = ExtendedData.BREWS.firstOrNull { it.kind == kind } ?: return
    if (!canPayExtended(b.cost)) { onToast("Missing ingredients for ${b.name}", false); return }
    payExtended(b.cost)
    state.buffs[b.kind] = maxOf(state.buffs[b.kind] ?: 0f, 180f)
    calcPlayer()
    onSfx("heal")
    onToast("${b.name} active for 3m!", true)
    onSaveRequest()
}

fun GameEngine.depositCrateMats() {
    var moved = 0
    state.inv.keys.toList().forEach { k ->
        val n = state.inv[k] ?: 0
        if (n > 0) { state.storageMats[k] = (state.storageMats[k] ?: 0) + n; state.inv[k] = 0; moved += n }
    }
    onToast(if (moved > 0) "Deposited $moved materials into Crate!" else "No materials to deposit.", moved > 0)
    onSaveRequest()
}

fun GameEngine.depositCratePantry() {
    var moved = 0
    state.pantry.keys.toList().forEach { k ->
        val n = state.pantry[k] ?: 0
        if (n > 0) { state.storagePantry[k] = (state.storagePantry[k] ?: 0) + n; state.pantry[k] = 0; moved += n }
    }
    onToast(if (moved > 0) "Deposited $moved pantry items into Crate!" else "No pantry items to deposit.", moved > 0)
    onSaveRequest()
}

fun GameEngine.withdrawCrateAll() {
    state.storageMats.keys.toList().forEach { k ->
        val n = state.storageMats[k] ?: 0
        if (n > 0) { state.inv[k] = (state.inv[k] ?: 0) + n; state.storageMats[k] = 0 }
    }
    state.storagePantry.keys.toList().forEach { k ->
        val n = state.storagePantry[k] ?: 0
        if (n > 0) { state.pantry[k] = (state.pantry[k] ?: 0) + n; state.storagePantry[k] = 0 }
    }
    onToast("Withdrew everything from Storage Crate!", true)
    onSaveRequest()
}

fun GameEngine.buyMiraItem(id: String) {
    val item = ExtendedData.MIRA_SHOP.firstOrNull { it.id == id } ?: return
    val price = (item.price * (1f - (kingdomScore() / 100f).coerceAtMost(0.25f))).toLong()
    if (state.gold < price) { onToast("Need ${price}g", false); return }
    state.gold -= price
    when (id) {
        "potion" -> state.potions += 2
        "food" -> state.food += 3
        "seeds" -> state.seeds += 4
        "cloth" -> state.inv["cloth"] = (state.inv["cloth"] ?: 0) + 3
        "map" -> state.maps++
        "book" -> state.books++
    }
    onSfx("buy")
    onToast("Bought ${item.name}!", true)
    onSaveRequest()
}

fun GameEngine.buySolaceItem(id: String) {
    val item = ExtendedData.SOLACE_SHOP.firstOrNull { it.id == id } ?: return
    if (state.gold < item.price) { onToast("Need ${item.price}g", false); return }
    state.gold -= item.price
    when (id) {
        "starshard" -> state.inv["starshard"] = (state.inv["starshard"] ?: 0) + 2
        "elixir" -> state.stock["elixir"] = (state.stock["elixir"] ?: 0) + 1
        "gem" -> { state.gems += 2; state.stats.gemsEarned += 2 }
        "gear" -> {
            state.gear.add(genGear(GameMath.depthAt(state.x, state.y) + 2, false))
            state.stats.gearFound++
        }
    }
    onSfx("buy")
    onToast("Solace traded ${item.name}!", true)
    onSaveRequest()
}

fun GameEngine.buyWithGems(id: String) {
    if (id == "sell") {
        if (state.gems < 1) { onToast("No gems to sell.", false); return }
        state.gems--; state.gold += 40; state.stats.goldEarned += 40
        onSfx("coin"); onToast("Sold 1 Gem for 40g!", true); onSaveRequest(); return
    }
    val price = when (id) { "key" -> 3; "potions" -> 5; "enchant" -> 8; "gear" -> 10; else -> return }
    if (state.gems < price) { onToast("Need $price Gems!", false); return }
    state.gems -= price
    when (id) {
        "key" -> { state.keys++; onToast("Bought Gold Key!", true) }
        "potions" -> { state.potions += 3; onToast("Bought 3 Potions!", true) }
        "enchant" -> { state.buffs["w"] = 180f; state.buffs["a"] = 180f; state.buffs["b"] = 180f; calcPlayer(); onToast("All buffs active 3m!", true) }
        "gear" -> {
            state.gear.add(genGear(GameMath.depthAt(state.x, state.y) + 2, true))
            state.stats.gearFound++
            onToast("Legendary Gear forged!", true)
        }
    }
    onSfx("buy"); onSaveRequest()
}

fun GameEngine.giftNpc(npcId: String) {
    if (state.food <= 0) { onToast("Need 1 Food to gift.", false); return }
    state.food--
    val cur = (state.friendship[npcId] ?: 0) + 12
    state.friendship[npcId] = cur.coerceAtMost(100)
    state.townRep += 2
    onSfx("quest")
    onToast("Gifted ${npcId.uppercase()}! Friendship: ${state.friendship[npcId]}/100", true)
    onSaveRequest()
}

fun GameEngine.enchantEquipped(slot: String, trait: String) {
    val idx = state.gearEq[slot] ?: -1
    val item = state.gear.getOrNull(idx)
    if (item == null) { onToast("Equip a $slot gear item first!", false); return }
    val curLvl = if (item.ench == trait) item.enchLvl else 0
    if (curLvl >= 4) { onToast("Already MASTERWORK Lv4!", false); return }
    val costGold = 150L * (1 + curLvl)
    val partId = ExtendedData.ENCH_PART[trait] ?: "part_scale"
    if (state.gold < costGold || (state.parts[partId] ?: 0) < 1) {
        onToast("Need ${costGold}g + 1 $partId", false); return
    }
    state.gold -= costGold
    state.parts[partId] = (state.parts[partId] ?: 0) - 1
    state.gear[idx] = item.copy(ench = trait, enchLvl = curLvl + 1)
    state.stats.enchanted++
    calcPlayer()
    onSfx("level")
    onToast("Enchanted ${item.name}: ${trait.uppercase()} Lv${curLvl + 1}!", true)
    guideEvent("forgeItem")
    onSaveRequest()
}

fun GameEngine.applyEnchantStone(gearIdx: Int, trait: String) {
    val item = state.gear.getOrNull(gearIdx) ?: return
    val have = state.enchStones[trait] ?: 0
    if (have <= 0) { onToast("No $trait stone! Forge one in FORGE.", false); return }
    val curLvl = if (item.ench == trait) item.enchLvl else 0
    if (curLvl >= 4) { onToast("Already Masterwork Lv4!", false); return }
    state.enchStones[trait] = have - 1
    state.gear[gearIdx] = item.copy(ench = trait, enchLvl = curLvl + 1)
    state.stats.enchanted++
    calcPlayer()
    onSfx("level")
    onToast("Applied ${trait.uppercase()} Lv${curLvl + 1} to ${item.name}!", true)
    onSaveRequest()
}

fun GameEngine.claimJob(index: Int) {
    val j = state.jobs.getOrNull(index) ?: return
    if (j.claimed) return
    val ready = when (j.kind) {
        "slay" -> (state.stats.kills - j.base) >= j.amt
        "build" -> (state.stats.built - j.base) >= j.amt
        "fish" -> (state.stats.fishCaught - j.base) >= j.amt
        "harvest" -> (state.stats.harvested - j.base) >= j.amt
        "deliver" -> state.food >= j.amt
        else -> (state.inv[CoreData.MATERIALS.getOrNull(j.tier)?.id ?: "wood"] ?: 0) >= j.amt
    }
    if (!ready) { onToast("Job not complete yet!", false); return }
    if (j.kind == "deliver") state.food -= j.amt
    state.jobs[index] = j.copy(claimed = true)
    val earn = (j.gold * (1 + state.townRep / 50)).toLong()
    state.gold += earn
    state.stats.goldEarned += earn
    state.townRep += 5
    state.stats.jobsDone++
    onSfx("quest")
    onToast("Job done! +${earn}g, +5 Town Rep!", true)
    onSaveRequest()
}

fun GameEngine.claimBounty() {
    if (state.bountyDay != state.dayCount) {
        state.bountyDay = state.dayCount
        state.bountyBase = state.stats.kills
        state.bountyTarget = 8 + (state.dayCount % 8)
        state.bountyClaimed = false
    }
    val done = (state.stats.kills - state.bountyBase)
    if (state.bountyClaimed) { onToast("Today's bounty already claimed!", false); return }
    if (done < state.bountyTarget) { onToast("Slay ${state.bountyTarget - done} more foes!", false); return }
    state.bountyClaimed = true
    val g = 180L + state.level * 25L
    state.gold += g; state.gems += 2; state.stats.goldEarned += g; state.stats.gemsEarned += 2
    onSfx("quest"); onToast("Bounty claimed! +${g}g, +2 Gems!", true); onSaveRequest()
}

fun GameEngine.startRiftDelve() {
    arenaMode = "delve"; arenaWave = 1; arenaKills = 0; arenaTimer = 0f
    onToast("RIFT DELVE STARTED — Wave 1!", true)
    onSfx("level")
}

fun GameEngine.startBossRush() {
    arenaMode = "rush"; arenaWave = 1; arenaTimer = 0f
    spawnBoss(false)
    onToast("BOSS RUSH #1 — Good luck!", true)
}

fun GameEngine.startBellTrial() {
    arenaMode = "trial"; arenaWave = 1; arenaTimer = 180f; arenaKills = 0
    onToast("BELL TRIAL — 5 waves in 3:00!", true)
    onSfx("level")
}

fun GameEngine.stopArenaMode() {
    arenaMode = null; arenaWave = 0; arenaTimer = 0f
    onToast("Exited Arena Mode.", false)
}

fun GameEngine.stepArena(dt: Float) {
    val mode = arenaMode ?: return
    if (mode == "trial") {
        arenaTimer -= dt
        if (arenaTimer <= 0f) {
            arenaMode = null
            onToast("Bell Trial time expired!", false)
            return
        }
    }
    if (mode == "rush" && boss == null) {
        if (arenaWave > state.rushBest) state.rushBest = arenaWave
        state.hp = (state.hp + playerStats.maxHp * 0.25f).coerceAtMost(playerStats.maxHp)
        arenaWave++
        if (arenaWave % 5 == 0) { state.gems += 3; state.stats.gemsEarned += 3 }
        spawnBoss(false)
        onToast("BOSS RUSH Wave $arenaWave!", true)
    } else if ((mode == "delve" || mode == "trial") && visibleEnemies.count { !it.dead } < 2) {
        val nextDef = CoreData.GENERATED_MOBS.random()
        val sc = GameMath.levelScale(state.level + arenaWave, state.ngPlus).toFloat()
        for (i in 0 until (2 + arenaWave.coerceAtMost(4))) {
            val ang = Random.nextFloat() * 6.28f
            val ex = state.x + cos(ang) * 260f
            val ey = state.y + sin(ang) * 260f
            visibleEnemies.add(
                EnemyEntity(
                    id = Random.nextInt(), def = nextDef, x = ex, y = ey, lvl = state.level + arenaWave,
                    elite = arenaWave % 5 == 0 && i == 0,
                    hp = nextDef.hp * sc, maxHp = nextDef.hp * sc, dmg = nextDef.dmg * sc * 0.55f, spd = nextDef.spd
                )
            )
        }
        if (arenaWave > state.delveBest && mode == "delve") state.delveBest = arenaWave
        if (mode == "trial" && arenaWave >= 5) {
            val medal = if (arenaTimer > 90f) "gold" else if (arenaTimer > 45f) "silver" else "bronze"
            state.trialMedals.add(medal)
            arenaMode = null
            onToast("BELL TRIAL COMPLETE! Medal: ${medal.uppercase()}!", true)
            onSfx("level")
            checkAchievements()
            return
        }
        arenaWave++
    }
}

fun GameEngine.newRealmPlus() {
    state.ngPlus++
    state.bossNum = 1
    state.x = 0f; state.y = 72f; camX = 0f; camY = 72f
    state.gems += 10; state.stats.gemsEarned += 10
    onToast("NEW REALM+${state.ngPlus}! +10 Gems!", true)
    onSfx("level")
    onSaveRequest()
}

fun GameEngine.checkDexMilestones() {
    val entries = listOf(
        "mobs" to (state.seenMobs.size.toFloat() / 204f),
        "fish" to (state.dexFish.size.toFloat() / CoreData.FISH.size),
        "crops" to (state.dexCrops.size.toFloat() / ExtendedData.FULL_CROPS.size),
        "biomes" to (state.seenBiomes.size.toFloat() / CoreData.BIOMES.size)
    )
    for ((k, pct) in entries) {
        for (mark in listOf(25, 50, 75, 100)) {
            val key = "${k}_$mark"
            if (pct * 100f >= mark && state.dexMile.add(key)) {
                val g = mark * 15L
                state.gold += g; state.gems += 1
                onToast("DEX ${k.uppercase()} $mark%! +${g}g +1 Gem!", true)
                onSfx("quest")
            }
        }
    }
}

fun GameEngine.checkAchievements() {
    for (a in ExtendedData.ACH_DEFS) {
        if (!state.achievements.contains(a.id) && a.check(state)) {
            state.achievements.add(a.id)
            state.gold += a.reward
            state.stats.goldEarned += a.reward
            onToast("TROPHY: ${a.label} (+${a.reward}g)!", true)
            onSfx("quest")
        }
    }
}

private fun GameEngine.canPayExtended(cost: CraftCost): Boolean {
    if (state.gold < cost.gold) return false
    cost.mats.forEach { (k, v) -> if ((state.inv[k] ?: 0) < v) return false }
    cost.items.forEach { (k, v) ->
        val have = when (k) {
            "food" -> state.food
            "meat" -> state.meat
            "fish" -> state.fish
            "seeds" -> state.seeds
            else -> (state.parts[k] ?: 0) + (state.items[k] ?: 0) + (state.pantry[k] ?: 0)
        }
        if (have < v) return false
    }
    return true
}

private fun GameEngine.payExtended(cost: CraftCost) {
    state.gold -= cost.gold
    cost.mats.forEach { (k, v) -> state.inv[k] = ((state.inv[k] ?: 0) - v).coerceAtLeast(0) }
    cost.items.forEach { (k, v) ->
        when (k) {
            "food" -> state.food -= v
            "meat" -> state.meat -= v
            "fish" -> state.fish -= v
            "seeds" -> state.seeds -= v
            else -> {
                if (state.parts.containsKey(k)) state.parts[k] = ((state.parts[k] ?: 0) - v).coerceAtLeast(0)
                else if (state.items.containsKey(k)) state.items[k] = ((state.items[k] ?: 0) - v).coerceAtLeast(0)
                else if (state.pantry.containsKey(k)) state.pantry[k] = ((state.pantry[k] ?: 0) - v).coerceAtLeast(0)
            }
        }
    }
}
