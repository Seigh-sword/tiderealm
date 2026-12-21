package com.example.game

import android.graphics.Color
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin game simulation engine ported faithfully from Tiderealms systems.js & state.js.
 * Runs at 60fps/adaptive/30fps with zero Android View/Compose allocations per frame inside hot loops.
 */
class GameEngine(
    var state: GameState,
    var settings: SettingsState,
    internal val onSfx: (String) -> Unit,
    internal val onToast: (String, Boolean) -> Unit,
    private val onOpenDialog: (ActiveDialog) -> Unit,
    internal val onSaveRequest: () -> Unit
) {
    val chunks = HashMap<Long, WorldChunk>()
    val visibleNodes = ArrayList<ResourceNode>(64)
    val visibleEnemies = ArrayList<EnemyEntity>(48)
    val visiblePassives = ArrayList<PassiveEntity>(32)
    val projectiles = ArrayList<Projectile>(48)
    val particles = ArrayList<Particle>(120)
    val floaters = ArrayList<Floater>(36)

    var boss: BossEntity? = null
    var merchant = WanderingMerchant()
    var playerStats = PlayerStats()
    var peerAvatar: PeerAvatar? = null

    // Offline Bluetooth multiplayer state & callbacks
    var pvpEnabled = false
    var friendlyFire = false
    var ffScale = 0.5f
    var reviveEnabled = true
    var downed = false
    var downedTimer = 0f
    var kbVx = 0f
    var kbVy = 0f
    var btPingX = 0f
    var btPingY = 0f
    var btPingDim = ""
    var btPingLabel = ""
    var btPingUntilMs = 0L
    var btPingMine = false

    var onPeerHit: ((dmg: Float, crit: Boolean, burn: Boolean, kbX: Float, kbY: Float, isFriendlyFire: Boolean) -> Unit)? = null
    var onLocalDeathByPeer: (() -> Unit)? = null
    var onBossKilledShared: ((bossNum: Int, bossName: String, goldBonus: Long, xpBonus: Long) -> Unit)? = null
    var onBossSummonedShared: ((bossNum: Int, bossName: String, x: Float, y: Float, dim: String) -> Unit)? = null

    var camX = state.x
    var camY = state.y
    var time = 0f
    var moveDx = 0f
    var moveDy = 0f
    var actionHeld = false
    var swimming = false
    var waterCold = false
    var ambientTemp = 19f
    var shake = 0f
    var hurtFlash = 0f
    var swingT = 0f
    var atkCd = 0f
    var dashT = 0f
    var dashCd = 0f
    var dashDx = 0f
    var dashDy = 0f
    var fishingT = 0f
    var fishingActive = false
    var deadT = 0f

    var tapTargetX: Float? = null
    var tapTargetY: Float? = null
    var tapTargetEnemy: EnemyEntity? = null
    var tapTargetNode: ResourceNode? = null

    var fps = 60
    var paused = false
    var photoMode = false
    var mmRange = 2600f
    var enchSlot = "weapon"
    var mountedKind: String? = null
    var arenaMode: String? = null // null, "delve", "rush", "trial"
    var arenaWave = 0
    var arenaTimer = 0f
    var arenaKills = 0
    var emoteTimer = 0f
    var emoteText = ""
    private var saveTimer = 0f
    private var pruneTimer = 0f
    private var slowTickTimer = 0f
    private var coldDamageTimer = 0f
    private var currentMood = "day"

    var onMoodChange: ((String) -> Unit)? = null

    init {
        ensureQuests()
        ensureJobs()
        if (state.hunt == null) genHunt()
        calcPlayer()
        state.hp = state.hp.coerceIn(1f, playerStats.maxHp)
        camX = state.x
        camY = state.y
        refreshVisibleChunks()
    }

    fun loadNewState(newState: GameState) {
        state = newState
        chunks.clear()
        projectiles.clear()
        particles.clear()
        floaters.clear()
        boss = null
        clearTapTarget()
        ensureQuests()
        ensureJobs()
        if (state.hunt == null) genHunt()
        calcPlayer()
        state.hp = state.hp.coerceIn(1f, playerStats.maxHp)
        camX = state.x
        camY = state.y
        refreshVisibleChunks()
    }

    fun clearTapTarget() {
        tapTargetX = null
        tapTargetY = null
        tapTargetEnemy = null
        tapTargetNode = null
    }

    fun currentBiome(): BiomeDef = WorldGen.biomeAt(state.x, state.y, state.seed, state.dim)

    fun isNight(): Boolean = WorldGen.dayLight(state.timeOfDay) < 0.42f

    fun kingdomScore(): Int {
        var score = 0
        for (st in state.structures) {
            score += when (st.type) {
                "house", "windmill" -> 3
                "barn" -> 2
                "market" -> 4
                "tower" -> 5
                "wall", "fence", "campfire", "tent" -> 1
                else -> 0
            }
        }
        return score
    }

    fun kingdomLevelName(): String {
        val sc = kingdomScore()
        return CoreData.KINGDOM_LEVELS.lastOrNull { sc >= it.first }?.second ?: "CAMP"
    }

    fun equipCost(slot: String): Long {
        val lv = state.equip[slot] ?: 1
        return Math.round(28.0 * 1.52.pow((lv - 1).toDouble()))
    }

    fun bossSummonCost(): Pair<Long, Pair<String, Int>> {
        val n = state.bossNum
        val gold = Math.round(110.0 * 1.48.pow((n - 1).coerceAtMost(24).toDouble()))
        val tier = (1 + (n - 1) / 3).coerceIn(1, 10)
        val matId = CoreData.MATERIALS[tier].id
        val matAmt = (3 + n / 2).coerceAtMost(30)
        return gold to (matId to matAmt)
    }

    fun calcPlayer() {
        val wLv = state.equip["weapon"] ?: 1
        val pLv = state.equip["pick"] ?: 1
        val aLv = state.equip["armor"] ?: 1
        val bLv = state.equip["boots"] ?: 1
        val mLv = state.equip["amulet"] ?: 1

        var maxHp = 100f + state.level * 14f + state.vit * 10f + (aLv - 1) * 18f + (mLv - 1) * 10f
        if (state.owned["backpack"] == true) maxHp += 25f
        maxHp += (state.skills["bulwark"] ?: 0) * 12f
        maxHp += (state.relics["vitality"] ?: 0) * 10f
        if (state.owned["bellRelic"] == true) maxHp += 15f

        var dmg = 11f + state.level * 2.4f + state.str * 3f + (wLv - 1) * 5.2f
        dmg *= 1f + (mLv - 1) * 0.08f
        dmg *= 1f + (state.skills["might"] ?: 0) * 0.06f
        dmg *= 1f + (state.relics["might"] ?: 0) * 0.05f
        if (state.owned["bellRelic"] == true) dmg *= 1.08f

        var pick = 10f + (pLv - 1) * 5.5f + state.level * 1.3f
        pick *= 1f + (state.skills["prospector"] ?: 0) * 0.10f

        var def = 1.5f + (aLv - 1) * 1.2f + (state.skills["bulwark"] ?: 0) * 1.5f
        var spd = 195f + (bLv - 1) * 7f + state.agi * 3f + (state.skills["swiftness"] ?: 0) * 10f + (state.relics["swift"] ?: 0) * 4f
        if (state.owned["backpack"] == true) spd += 10f

        var crit = 0.06f + (mLv - 1) * 0.015f + (state.skills["fury"] ?: 0) * 0.03f
        var goldMul = 1f + (state.skills["greed"] ?: 0) * 0.08f + (state.relics["greed"] ?: 0) * 0.06f
        var xpMul = 1f + (state.relics["scholar"] ?: 0) * 0.06f
        var lifesteal = (state.relics["lifesteal"] ?: 0) * 0.01f
        var burnFrac = 0f
        var frost = false

        // Equipped named gear
        val setCounts = HashMap<String, Int>()
        for (slot in listOf("weapon", "pick", "armor", "boots", "amulet")) {
            val idx = state.gearEq[slot] ?: -1
            val item = state.gear.getOrNull(idx) ?: continue
            if (item.dmgMul > 0f) dmg *= item.dmgMul
            if (item.pickMul > 0f) pick *= item.pickMul
            maxHp += item.hpBonus
            def += item.defBonus
            spd += item.spdBonus
            crit += item.critBonus
            if (item.setId.isNotEmpty()) setCounts[item.setId] = (setCounts[item.setId] ?: 0) + 1
            listOf(item.trait, item.ench).forEach { tr ->
                when (tr) {
                    "burning" -> burnFrac += 0.10f
                    "frost" -> frost = true
                    "vampiric" -> lifesteal += 0.04f
                    "greedy" -> goldMul *= 1.25f
                    "lucky" -> crit += 0.08f
                    "swift" -> spd += 18f
                    "mighty" -> dmg *= 1.15f
                    "scholar" -> xpMul *= 1.20f
                    "miner" -> pick *= 1.15f
                }
            }
        }
        setCounts.forEach { (sid, n) ->
            if (n >= 2) {
                val m = if (n >= 4) 2f else 1f
                when (sid) {
                    "tide" -> { dmg *= 1f + 0.12f * m; goldMul *= 1f + 0.15f * m }
                    "ember" -> burnFrac += 0.06f * m
                    "bloom" -> maxHp += 30f * m
                    "storm" -> crit += 0.06f * m
                    "void" -> lifesteal += 0.03f * m
                }
            }
        }
        if ((state.buffs["w"] ?: 0f) > 0f) dmg *= 1.30f
        if ((state.buffs["a"] ?: 0f) > 0f) def += 8f
        if ((state.buffs["b"] ?: 0f) > 0f) spd *= 1.25f
        if (isNight() && state.toolMode == "sword") {
            dmg *= 1f + (state.skills["nightwalker"] ?: 0) * 0.09f
        }

        playerStats = PlayerStats(
            maxHp = maxHp.coerceAtLeast(80f),
            dmg = dmg.coerceAtLeast(8f),
            pickPower = pick.coerceAtLeast(8f),
            def = def,
            speed = spd.coerceIn(145f, 360f),
            crit = crit.coerceIn(0.05f, 0.70f),
            goldMul = goldMul,
            xpMul = xpMul,
            lifesteal = lifesteal,
            burnFrac = burnFrac,
            frostSlow = frost
        )
        state.hp = state.hp.coerceAtMost(playerStats.maxHp)
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        time += dt
        state.stats.playTime += dt.toDouble()

        if (deadT > 0f) {
            deadT -= dt
            if (deadT <= 0f) respawnAtCamp()
            return
        }
        if (downed) {
            downedTimer -= dt
            updateParticles(dt)
            if (downedTimer <= 0f) {
                downed = false
                respawnAtCamp()
                onToast("Bled out! Returning to Camp...", false)
            }
            return
        }

        // Day/night & weather progression
        val dayDur = settings.dayLength.seconds
        val prevTod = state.timeOfDay
        state.timeOfDay = (state.timeOfDay + dt / dayDur) % 1f
        if (state.timeOfDay < prevTod) {
            state.dayCount++
            rollWeather()
            ensureJobs()
            onToast("Day ${state.dayCount} · ${WorldGen.seasonName(state.dayCount)} · ${state.weather.uppercase()}", false)
        }

        // Buff & charm countdowns
        state.buffs.keys.toList().forEach { k ->
            val v = (state.buffs[k] ?: 0f) - dt
            state.buffs[k] = if (v > 0f) v else 0f
        }
        if (state.homeCharmCd > 0f) state.homeCharmCd = (state.homeCharmCd - dt).coerceAtLeast(0f)
        if (emoteTimer > 0f) emoteTimer = (emoteTimer - dt).coerceAtLeast(0f)
        // Mark explored minimap chunk
        val cx = floor(state.x / GameMath.CHUNK).toInt()
        val cy = floor(state.y / GameMath.CHUNK).toInt()
        state.seenChunks.add("${state.dim}:$cx:$cy")
        // Arena countdown (Bell Trial / Delve)
        stepArena(dt)

        // Survival decay
        state.hunger = (state.hunger - dt * 0.14f).coerceAtLeast(0f)
        state.thirst = (state.thirst - dt * 0.18f).coerceAtLeast(0f)
        if (settings.autoEat && state.hunger < 30f && state.food > 0) useFood()
        if (settings.autoEat && state.hp < playerStats.maxHp * 0.35f && state.potions > 0) usePotion()
        if (settings.autoDrink && state.thirst < 30f && state.waterskinCharges > 0) drinkWaterskin()

        // Gentle camp warmth heal
        if (hypot(state.x.toDouble(), state.y.toDouble()) < 140.0 && state.hp < playerStats.maxHp) {
            state.hp = (state.hp + dt * 6f).coerceAtMost(playerStats.maxHp)
        }

        refreshVisibleChunks()

        // Movement: manual joystick overrides tap-target / autoSeek
        var dx = moveDx
        var dy = moveDy
        val manualMoving = hypot(dx.toDouble(), dy.toDouble()) > 0.12
        if (manualMoving) {
            clearTapTarget()
        } else {
            val tapGoal = resolveTapTarget()
            if (tapGoal != null) {
                val tx = tapGoal.first - state.x
                val ty = tapGoal.second - state.y
                val d = hypot(tx.toDouble(), ty.toDouble()).toFloat()
                if (d > tapGoal.third) {
                    dx = tx / d
                    dy = ty / d
                } else {
                    if (tapTargetEnemy == null && tapTargetNode == null) clearTapTarget()
                }
            } else if (state.auto) {
                val autoGoal = resolveAutoSeek()
                if (autoGoal != null) {
                    val tx = autoGoal.first - state.x
                    val ty = autoGoal.second - state.y
                    val d = hypot(tx.toDouble(), ty.toDouble()).toFloat()
                    if (d > autoGoal.third) {
                        dx = tx / d
                        dy = ty / d
                    }
                }
            }
        }

        // Dash & walk velocity
        if (dashCd > 0f) dashCd = (dashCd - dt).coerceAtLeast(0f)
        val speedMul = if (swimming) 0.72f else if (dashT > 0f) 2.7f else 1f
        val vx: Float
        val vy: Float
        if (dashT > 0f) {
            dashT -= dt
            vx = dashDx * playerStats.speed * speedMul
            vy = dashDy * playerStats.speed * speedMul
        } else {
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (len > 0.05f) {
                val nx = dx / len.coerceAtLeast(1f)
                val ny = dy / len.coerceAtLeast(1f)
                state.face = atan2(ny, nx)
                vx = nx * playerStats.speed * speedMul
                vy = ny * playerStats.speed * speedMul
            } else {
                vx = 0f; vy = 0f
            }
        }
        if (hypot(kbVx.toDouble(), kbVy.toDouble()) > 6f) {
            kbVx *= (1f - dt * 8f).coerceAtLeast(0f)
            kbVy *= (1f - dt * 8f).coerceAtLeast(0f)
        } else {
            kbVx = 0f; kbVy = 0f
        }
        moveWithCollision((vx + kbVx) * dt, (vy + kbVy) * dt)

        // Water & cold middle mechanics
        val wasSwimming = swimming
        swimming = WorldGen.isWaterAt(state.x, state.y, state.seed, state.dim)
        if (swimming && !wasSwimming) {
            onSfx("splash")
            burst(state.x, state.y + 8f, Color.parseColor("#9FE8FF"), 8, 90f, 3f, 0.45f)
        }
        val wi = WorldGen.waterInfoAt(state.x, state.y, state.seed, state.dim, state.timeOfDay)
        ambientTemp = wi.tempC
        waterCold = swimming && wi.isDeepCold
        if (waterCold) {
            state.stats.coldSwims += dt
            state.storyFlags["deepSea"] = "true"
            coldDamageTimer += dt
            if (coldDamageTimer >= 1.2f) {
                coldDamageTimer = 0f
                val mit = (1f - (state.skills["deepdiver"] ?: 0) * 0.25f).coerceAtLeast(0.25f)
                hurtPlayer(6f * mit, true)
                floater(state.x, state.y - 36f, "FREEZING!", Color.parseColor("#8AD7E8"), 12f)
            }
        } else {
            coldDamageTimer = 0f
        }

        // Action / Combat / Mining / Fishing
        swingT = (swingT - dt).coerceAtLeast(0f)
        atkCd = (atkCd - dt).coerceAtLeast(0f)
        hurtFlash = (hurtFlash - dt).coerceAtLeast(0f)
        shake = (shake - dt * 22f).coerceAtLeast(0f)

        val autoAttackReady = state.auto && (state.toolMode == "sword" || state.toolMode == "pick") && hasAutoTargetInRange()
        val tapAttackReady = (tapTargetEnemy != null && distTo(tapTargetEnemy!!.x, tapTargetEnemy!!.y) < 92f) ||
            (tapTargetNode != null && distTo(tapTargetNode!!.x, tapTargetNode!!.y) < 92f)
        if (actionHeld || autoAttackReady || tapAttackReady) {
            performAction()
        }

        if (fishingActive) {
            fishingT -= dt
            if (fishingT <= 0f) {
                fishingActive = false
                completeCatch()
            }
        }

        // Update enemies, boss, passives, pets, crops, projectiles, particles
        updateEnemies(dt)
        updateBoss(dt)
        updatePassives(dt)
        updatePets(dt)
        updateCrops(dt)
        updateProjectiles(dt)
        updateParticles(dt)
        updateFloaters(dt)

        // Smooth camera follow
        val camFactor = 1f - 0.0015f.pow(dt)
        camX = GameMath.lerp(camX, state.x, camFactor)
        camY = GameMath.lerp(camY, state.y, camFactor)

        // Milestone boss spawn (unless peaceful)
        val distU = hypot(state.x.toDouble(), state.y.toDouble()).toFloat()
        if (boss == null && !state.noAutoBoss && distU >= state.nextBossAt && state.stats.playTime > 8.0) {
            spawnBoss(true)
        }

        // Mood music updates
        val wantMood = when {
            boss != null -> "boss"
            swimming -> "sea"
            isNight() -> "night"
            state.dim == "skyward" -> "funk"
            else -> "day"
        }
        if (wantMood != currentMood) {
            currentMood = wantMood
            onMoodChange?.invoke(wantMood)
        }

        // Periodic timers
        slowTickTimer += dt
        if (slowTickTimer >= 1f) {
            slowTickTimer = 0f
            val b = currentBiome()
            if (state.seenBiomes.add(b.id)) {
                floater(state.x, state.y - 44f, b.name.uppercase(), Color.parseColor("#FFD94D"), 13f)
            }
            checkQuestline()
            checkStoryTriggers()
            if (isNight() && boss == null && visibleEnemies.count { !it.dead } < 7 && Random.nextFloat() < 0.35f) {
                spawnNightCreature()
            }
            if (state.weather == "rain" || state.weather == "storm") {
                if (state.owned["waterskin"] == true) state.waterskinCharges = 5
                if (state.owned["wateringCan"] == true) state.canCharges = 6
            }
            // Beehive honey trickle
            state.structures.forEach { st ->
                if (st.type == "beehive" && st.stored < 3 && Random.nextFloat() < 0.08f) st.stored++
            }
        }
        pruneTimer += dt
        if (pruneTimer >= 4f) {
            pruneTimer = 0f
            pruneChunks()
        }
        saveTimer += dt
        if (saveTimer >= 8f) {
            saveTimer = 0f
            onSaveRequest()
        }
    }

    private fun moveWithCollision(dx: Float, dy: Float) {
        val nx = state.x + dx
        val ny = state.y + dy
        if (!collidesSolid(nx, state.y)) state.x = nx
        if (!collidesSolid(state.x, ny)) state.y = ny
    }

    private fun collidesSolid(px: Float, py: Float): Boolean {
        for (st in state.structures) {
            if (st.dim != state.dim) continue
            val isSolid = st.type.startsWith("block") || st.type == "wall" || st.type == "house" || st.type == "tower"
            if (!isSolid) continue
            val r = if (st.type == "house" || st.type == "tower") 30f else 20f
            if (GameMath.dist2(px, py, st.x, st.y) < r * r) return true
        }
        return false
    }

    private fun refreshVisibleChunks() {
        val pcx = floor(state.x / GameMath.CHUNK).toInt()
        val pcy = floor(state.y / GameMath.CHUNK).toInt()
        visibleNodes.clear()
        visibleEnemies.clear()
        visiblePassives.clear()
        val radius = if (settings.quality == QualityLevel.LOW) 1 else 2
        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                val key = WorldGen.chunkKey(pcx + dx, pcy + dy)
                val chunk = chunks.getOrPut(key) {
                    WorldGen.genChunk(pcx + dx, pcy + dy, state.seed, state.dim, time)
                }
                chunk.lastUsed = time
                visibleNodes.addAll(chunk.nodes)
                visibleEnemies.addAll(chunk.enemies)
                visiblePassives.addAll(chunk.passives)
            }
        }
    }

    private fun pruneChunks() {
        val it = chunks.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (time - e.value.lastUsed > 18f) it.remove()
        }
    }

    fun setTapWorldPoint(wx: Float, wy: Float) {
        // Check enemy tap
        var bestE: EnemyEntity? = null
        var bestED = 68f
        for (e in visibleEnemies) {
            if (e.dead) continue
            val d = hypot((e.x - wx).toDouble(), (e.y - wy).toDouble()).toFloat()
            if (d < bestED) { bestED = d; bestE = e }
        }
        if (bestE != null) {
            clearTapTarget()
            tapTargetEnemy = bestE
            state.toolMode = "sword"
            onSfx("click")
            return
        }
        // Check boss tap
        boss?.let { b ->
            if (!b.dead && hypot((b.x - wx).toDouble(), (b.y - wy).toDouble()) < 84f) {
                clearTapTarget()
                tapTargetX = b.x; tapTargetY = b.y
                state.toolMode = "sword"
                onSfx("click")
                return
            }
        }
        // Check NPC tap
        for (npc in CoreData.NPCS) {
            if (hypot((npc.x - wx).toDouble(), (npc.y - wy).toDouble()) < 54f) {
                talkNpc(npc.id)
                return
            }
        }
        // Check resource node tap
        var bestN: ResourceNode? = null
        var bestND = 64f
        for (n in visibleNodes) {
            if (time < n.deadUntil || n.kind == "pond") continue
            val d = hypot((n.x - wx).toDouble(), (n.y - wy).toDouble()).toFloat()
            if (d < bestND) { bestND = d; bestN = n }
        }
        if (bestN != null) {
            clearTapTarget()
            tapTargetNode = bestN
            state.toolMode = "pick"
            onSfx("click")
            return
        }
        clearTapTarget()
        tapTargetX = wx
        tapTargetY = wy
    }

    private fun resolveTapTarget(): Triple<Float, Float, Float>? {
        tapTargetEnemy?.let { e ->
            if (e.dead) { tapTargetEnemy = null; return null }
            return Triple(e.x, e.y, 70f)
        }
        tapTargetNode?.let { n ->
            if (time < n.deadUntil) { tapTargetNode = null; return null }
            return Triple(n.x, n.y, 68f)
        }
        val tx = tapTargetX
        val ty = tapTargetY
        if (tx != null && ty != null) {
            if (distTo(tx, ty) < 12f) { tapTargetX = null; tapTargetY = null; return null }
            return Triple(tx, ty, 10f)
        }
        return null
    }

    private fun resolveAutoSeek(): Triple<Float, Float, Float>? {
        if (state.toolMode != "sword" && state.toolMode != "pick") return null
        if (settings.autoFight) {
            boss?.let { b ->
                if (!b.dead && distTo(b.x, b.y) < 360f) {
                    state.toolMode = "sword"
                    return Triple(b.x, b.y, 82f)
                }
            }
            var bestE: EnemyEntity? = null
            var bd = 300f * 300f
            for (e in visibleEnemies) {
                if (e.dead) continue
                val d = GameMath.dist2(state.x, state.y, e.x, e.y)
                if (d < bd) { bd = d; bestE = e }
            }
            if (bestE != null) {
                state.toolMode = "sword"
                return Triple(bestE.x, bestE.y, 72f)
            }
        }
        if (settings.autoMine) {
            var bestN: ResourceNode? = null
            var bd = 280f * 280f
            for (n in visibleNodes) {
                if (time < n.deadUntil || n.kind == "pond") continue
                val d = GameMath.dist2(state.x, state.y, n.x, n.y)
                if (d < bd) { bd = d; bestN = n }
            }
            if (bestN != null) {
                state.toolMode = "pick"
                return Triple(bestN.x, bestN.y, 68f)
            }
        }
        return null
    }

    private fun hasAutoTargetInRange(): Boolean {
        if (boss != null && !boss!!.dead && distTo(boss!!.x, boss!!.y) < 118f) return true
        if (visibleEnemies.any { !it.dead && distTo(it.x, it.y) < 92f }) return true
        if (settings.autoMine && visibleNodes.any { time >= it.deadUntil && it.kind != "pond" && distTo(it.x, it.y) < 88f }) return true
        return false
    }

    fun triggerActionOnce() {
        performAction()
    }

    private fun performAction() {
        if (atkCd > 0f) return
        swingT = 0.24f
        atkCd = 0.34f
        when (state.toolMode) {
            "sword" -> performSword()
            "pick" -> performPick()
            "hoe" -> performHoe()
            else -> performHand()
        }
    }

    private fun performSword() {
        // PvP direct sword strike (or Friendly Fire splash check)
        val canHitPeer = (pvpEnabled || friendlyFire) && peerAvatar != null &&
            peerAvatar!!.dim == state.dim &&
            !peerAvatar!!.downed &&
            System.currentTimeMillis() - peerAvatar!!.lastSeenMs < 15_000L

        // Boss priority
        boss?.let { b ->
            if (!b.dead && distTo(b.x, b.y) < 130f) {
                val crit = Random.nextFloat() < playerStats.crit
                val dmg = playerStats.dmg * if (crit) 1.75f else 1f
                b.hp -= dmg
                b.flash = 0.14f
                if (playerStats.burnFrac > 0f) { b.burnT = 4f; b.burnDps = playerStats.dmg * playerStats.burnFrac }
                if (playerStats.lifesteal > 0f) state.hp = (state.hp + dmg * playerStats.lifesteal).coerceAtMost(playerStats.maxHp)
                floater(b.x, b.y - 46f, (if (crit) "CRIT " else "") + dmg.roundToInt(), if (crit) Color.parseColor("#FFD94D") else Color.WHITE, if (crit) 16f else 13f)
                burst(b.x, b.y - 12f, if (crit) Color.parseColor("#FFD94D") else Color.parseColor("#FF7878"), 8, 130f, 3.5f, 0.35f)
                if (settings.shake) shake = (shake + 4f * settings.shakeAmount).coerceAtMost(12f)
                onSfx("hit")
                if (canHitPeer && friendlyFire && !pvpEnabled) tryStrikePeer(splash = true)
                if (b.hp <= 0f) killBoss(b)
                return
            }
        }
        // PvP prioritizes peer over regular mobs when close in front
        if (canHitPeer && pvpEnabled && tryStrikePeer(splash = false)) return

        // Nearest enemy
        val target = visibleEnemies.filter { !it.dead && distTo(it.x, it.y) < 105f }
            .minByOrNull { GameMath.dist2(state.x, state.y, it.x, it.y) }
        if (target != null) {
            val crit = Random.nextFloat() < playerStats.crit
            val dmg = playerStats.dmg * if (crit) 1.75f else 1f
            target.hp -= dmg
            target.flash = 0.14f
            if (playerStats.burnFrac > 0f) { target.burnT = 3.5f; target.burnDps = playerStats.dmg * playerStats.burnFrac }
            if (playerStats.frostSlow) target.slowT = 2.5f
            if (playerStats.lifesteal > 0f) state.hp = (state.hp + dmg * playerStats.lifesteal).coerceAtMost(playerStats.maxHp)
            floater(target.x, target.y - 26f, (if (crit) "CRIT " else "") + dmg.roundToInt(), if (crit) Color.parseColor("#FFD94D") else Color.WHITE, if (crit) 15f else 12f)
            burst(target.x, target.y - 6f, if (crit) Color.parseColor("#FFD94D") else Color.WHITE, 6, 110f, 3f, 0.32f)
            onSfx("hit")
            if (canHitPeer && friendlyFire) tryStrikePeer(splash = true)
            if (target.hp <= 0f) killEnemy(target)
            return
        }
        // Direct Friendly Fire hit even with no enemy nearby
        if (canHitPeer && tryStrikePeer(splash = false)) return

        // Fallback gentle interact
        if (tryInteractNearby()) return
    }

    private fun tryStrikePeer(splash: Boolean): Boolean {
        val peer = peerAvatar ?: return false
        if (peer.dim != state.dim || peer.downed) return false
        val dx = peer.x - state.x
        val dy = peer.y - state.y
        val d = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val maxRange = if (splash) 128f else 112f
        if (d > maxRange) return false
        val isFf = !pvpEnabled && friendlyFire
        val crit = !isFf && Random.nextFloat() < playerStats.crit
        val scale = if (isFf) (0.38f * ffScale) else 0.55f
        val dmg = (playerStats.dmg * scale * if (crit) 1.65f else 1f).coerceAtLeast(3f)
        val nx = if (d > 1f) dx / d else cos(state.face)
        val ny = if (d > 1f) dy / d else sin(state.face)
        val kb = if (isFf) 160f else 290f
        if (playerStats.lifesteal > 0f && !isFf) {
            state.hp = (state.hp + dmg * playerStats.lifesteal * 0.5f).coerceAtMost(playerStats.maxHp)
        }
        val tag = if (isFf) "FF -${dmg.roundToInt()}" else if (crit) "PVP CRIT ${dmg.roundToInt()}" else "PVP -${dmg.roundToInt()}"
        val col = if (isFf) Color.parseColor("#FFB86B") else if (crit) Color.parseColor("#FFD94D") else Color.parseColor("#FF5C72")
        floater(peer.x, peer.y - 42f, tag, col, if (crit) 15f else 12.5f)
        burst(peer.x, peer.y - 8f, col, if (crit) 12 else 7, 145f, 3.5f, 0.35f)
        if (settings.shake) shake = (shake + 3.5f * settings.shakeAmount).coerceAtMost(10f)
        onSfx("hit")
        onPeerHit?.invoke(dmg, crit, playerStats.burnFrac > 0f && !isFf, nx * kb, ny * kb, isFf)
        return true
    }

    fun receivePeerHit(dmg: Float, crit: Boolean, burn: Boolean, kbX: Float, kbY: Float, isFf: Boolean, attacker: String) {
        if (deadT > 0f || downed) return
        val mitigated = (dmg - playerStats.def * 0.35f).coerceAtLeast(2f)
        state.hp = (state.hp - mitigated).coerceAtLeast(0f)
        kbVx = kbX
        kbVy = kbY
        if (settings.hurtFlash && !settings.reduceFlash) hurtFlash = 0.28f
        if (settings.shake) shake = (shake + 5f * settings.shakeAmount).coerceAtMost(13f)
        onSfx("hurt")
        val label = if (isFf) "FF -${mitigated.roundToInt()}" else if (crit) "CRIT -${mitigated.roundToInt()}" else "-${mitigated.roundToInt()}"
        val col = if (isFf) Color.parseColor("#FFB86B") else Color.parseColor("#FF4A60")
        floater(state.x, state.y - 36f, label, col, if (crit) 16f else 13f)
        burst(state.x, state.y - 8f, col, 8, 125f, 3f, 0.35f)
        if (burn && !isFf) state.buffs["burn"] = 2.5f
        if (state.hp <= 0f) {
            state.hp = 0f
            state.stats.deaths++
            if (pvpEnabled) {
                onLocalDeathByPeer?.invoke()
                deadT = 1.6f
                onToast("$attacker knocked you out!", false)
            } else if (reviveEnabled && peerAvatar != null) {
                downed = true
                downedTimer = 22f
                onToast("DOWNED! $attacker can REVIVE you!", false)
            } else {
                deadT = 1.6f
                onToast("Defeated! Returning to Camp...", false)
            }
        }
    }

    fun receivePeerHeal(amount: Float, fromName: String) {
        if (downed) {
            receivePeerRevive(fromName)
            return
        }
        state.hp = (state.hp + amount).coerceAtMost(playerStats.maxHp)
        floater(state.x, state.y - 36f, "+${amount.roundToInt()} HP", Color.parseColor("#6EE7B7"), 14f)
        burst(state.x, state.y - 8f, Color.parseColor("#6EE7B7"), 12, 110f, 3f, 0.45f)
        onSfx("level")
        onToast("$fromName healed you +${amount.roundToInt()} HP!", true)
    }

    fun receivePeerRevive(fromName: String) {
        downed = false
        downedTimer = 0f
        deadT = 0f
        state.hp = (playerStats.maxHp * 0.55f).coerceAtLeast(30f)
        floater(state.x, state.y - 42f, "REVIVED!", Color.parseColor("#67E8F9"), 16f)
        burst(state.x, state.y - 8f, Color.parseColor("#67E8F9"), 18, 160f, 4f, 0.6f)
        onSfx("level")
        onToast("$fromName revived you!", true)
    }

    fun receivePeerGift(kind: String, itemId: String, qty: Int, fromName: String) {
        when (kind) {
            "gold" -> { state.gold += qty; state.stats.goldEarned += qty }
            "gems" -> { state.gems += qty; state.stats.gemsEarned += qty }
            "potion" -> state.potions += qty
            "food" -> state.food += qty
            "mat" -> addMat(itemId, qty)
        }
        floater(state.x, state.y - 40f, "+$qty ${itemId.uppercase()}", Color.parseColor("#FFD94D"), 13f)
        onSfx("coin")
        onToast("Gift from $fromName: +$qty ${itemId.uppercase()}!", true)
        onSaveRequest()
    }

    fun receiveBossKillShare(bossNum: Int, bossName: String, goldBonus: Long, xpBonus: Long, fromName: String) {
        state.gold += goldBonus
        state.stats.goldEarned += goldBonus
        state.gems += 1
        gainXp(xpBonus)
        floater(state.x, state.y - 44f, "CO-OP +${goldBonus}g!", Color.parseColor("#FFD94D"), 15f)
        onSfx("level")
        onToast("$fromName slew $bossName! Shared: +${goldBonus}g, +1 gem, +${xpBonus} XP!", true)
        onSaveRequest()
    }

    fun consumeGift(kind: String, itemId: String, qty: Int): Boolean {
        return when (kind) {
            "gold" -> if (state.gold >= qty) { state.gold -= qty; true } else { onToast("Need ${qty}g", false); false }
            "gems" -> if (state.gems >= qty) { state.gems -= qty; true } else { onToast("Need $qty gem(s)", false); false }
            "potion" -> if (state.potions >= qty) { state.potions -= qty; true } else { onToast("Need $qty potion(s)", false); false }
            "food" -> if (state.food >= qty) { state.food -= qty; true } else { onToast("Need $qty food", false); false }
            "mat" -> if ((state.inv[itemId] ?: 0) >= qty) { state.inv[itemId] = (state.inv[itemId] ?: 0) - qty; true } else { onToast("Need $qty ${itemId.uppercase()}", false); false }
            else -> false
        }
    }

    fun warpToPeer(): Boolean {
        val peer = peerAvatar ?: run { onToast("No ally connected!", false); return false }
        state.dim = peer.dim
        state.x = peer.x + 48f
        state.y = peer.y + 12f
        camX = state.x
        camY = state.y
        refreshVisibleChunks()
        burst(state.x, state.y, Color.parseColor("#67E8F9"), 16, 150f, 3.5f, 0.5f)
        onSfx("dash")
        onToast("Warped to ${peer.name}!", true)
        return true
    }

    fun forceRespawnFromDowned() {
        if (!downed) return
        downed = false
        downedTimer = 0f
        respawnAtCamp()
    }

    private fun performPick() {
        val node = visibleNodes.filter { time >= it.deadUntil && it.kind != "pond" && distTo(it.x, it.y) < 105f }
            .minByOrNull { GameMath.dist2(state.x, state.y, it.x, it.y) }
        if (node != null) {
            val dmg = playerStats.pickPower
            node.hp -= dmg
            node.hitShake = 0.18f
            burst(node.x, node.y - 8f, Color.parseColor("#FFD94D"), 6, 95f, 3f, 0.35f)
            onSfx("mine")
            if (node.hp <= 0f) harvestNode(node)
            return
        }
        // Fishing at water or pond
        if (state.rodGrade >= 0 && (swimming || isNearWaterOrPond())) {
            if (!fishingActive) {
                val rod = CoreData.RODS.getOrNull(state.rodGrade) ?: CoreData.RODS.first()
                fishingActive = true
                fishingT = (1.6f * rod.bite).coerceAtLeast(0.45f)
                floater(state.x, state.y - 38f, "CASTING...", Color.parseColor("#7AD7E8"), 12f)
                onSfx("splash")
            }
            return
        }
        tryInteractNearby()
    }

    private fun performHoe() {
        val crop = state.crops.firstOrNull { it.dim == state.dim && !it.hoed && distTo(it.x, it.y) < 92f }
        if (crop != null) {
            crop.hoed = true
            floater(crop.x, crop.y - 26f, "TILLED +30%", Color.parseColor("#9FE8AE"), 12f)
            onSfx("mine")
            onSaveRequest()
            return
        }
        tryInteractNearby()
    }

    private fun performHand() {
        if (tryInteractNearby()) return
        // Place selected block snapped to 36px grid
        val bt = state.selBlock
        val stock = state.stock[bt] ?: 0
        if (stock > 0) {
            val px = ((state.x + cos(state.face) * 44f) / 36f).roundToInt() * 36f
            val py = ((state.y + sin(state.face) * 44f) / 36f).roundToInt() * 36f
            if (state.structures.none { it.dim == state.dim && GameMath.dist2(px, py, it.x, it.y) < 24f * 24f }) {
                state.stock[bt] = stock - 1
                state.structures.add(StructureEntity(type = bt, x = px, y = py, dim = state.dim))
                state.stats.built++
                onSfx("mine")
                burst(px, py, Color.parseColor("#FFE9A8"), 8, 90f, 3f, 0.35f)
                floater(px, py - 24f, "PLACED!", Color.parseColor("#FFE9A8"), 11f)
                questEvent("build", 1)
                onSaveRequest()
            }
        } else {
            floater(state.x, state.y - 38f, "NO BLOCKS · CRAFT IN LIFE", Color.parseColor("#FFD94D"), 10f)
        }
    }

    private fun tryInteractNearby(): Boolean {
        // 1. Nearby NPC -> branching dialogue
        val npc = CoreData.NPCS.firstOrNull { distTo(it.x, it.y) < 78f }
        if (npc != null) {
            talkNpc(npc.id)
            return true
        }
        // 2. Ripe crop -> harvest
        val ripe = state.crops.firstOrNull { it.dim == state.dim && it.growth >= 75f && distTo(it.x, it.y) < 88f }
        if (ripe != null) {
            harvestCrop(ripe)
            return true
        }
        // 3. Dry crop + watering can
        if (state.owned["wateringCan"] == true && state.canCharges > 0) {
            val dry = state.crops.firstOrNull { it.dim == state.dim && it.growth < 75f && it.moisture < 85f && distTo(it.x, it.y) < 92f }
            if (dry != null) {
                dry.moisture = 100f
                state.canCharges--
                floater(dry.x, dry.y - 26f, "WATERED!", Color.parseColor("#7AD7E8"), 12f)
                onSfx("splash")
                return true
            }
        }
        // 4. Beehive honey
        val hive = state.structures.firstOrNull { it.dim == state.dim && it.type == "beehive" && it.stored > 0 && distTo(it.x, it.y) < 84f }
        if (hive != null) {
            val amt = hive.stored
            hive.stored = 0
            state.pantry["honey"] = (state.pantry["honey"] ?: 0) + amt
            floater(hive.x, hive.y - 28f, "+$amt HONEY", Color.parseColor("#FFD23E"), 12f)
            onSfx("pickup")
            return true
        }
        // 5. Passive animal -> tame pet or gather produce
        val passive = visiblePassives.firstOrNull { !it.dead && distTo(it.x, it.y) < 78f }
        if (passive != null) {
            if (state.pets.size < 6 && state.meat > 0) {
                state.meat--
                passive.dead = true
                val pet = PetEntity(kind = passive.kind, name = passive.kind.replaceFirstChar { it.uppercase() }, x = passive.x, y = passive.y)
                state.pets.add(pet)
                state.stats.tamed++
                floater(pet.x, pet.y - 30f, "TAMED!", Color.parseColor("#FF8FAB"), 13f)
                onToast("${pet.name} joined you as a loyal pet!", true)
                onSfx("quest")
                if (!state.storySeen.contains("tame")) playStory("tame")
                return true
            } else if (passive.prodReady) {
                passive.prodReady = false
                state.food++
                floater(passive.x, passive.y - 26f, "+1 FOOD", Color.parseColor("#9FE8AE"), 12f)
                onSfx("pickup")
                return true
            }
        }
        return false
    }

    private fun isNearWaterOrPond(): Boolean {
        if (WorldGen.isWaterAt(state.x + 48f, state.y, state.seed, state.dim) ||
            WorldGen.isWaterAt(state.x - 48f, state.y, state.seed, state.dim) ||
            WorldGen.isWaterAt(state.x, state.y + 48f, state.seed, state.dim) ||
            WorldGen.isWaterAt(state.x, state.y - 48f, state.seed, state.dim)
        ) return true
        return visibleNodes.any { it.kind == "pond" && distTo(it.x, it.y) < 100f }
    }

    private fun completeCatch() {
        val rod = CoreData.RODS.getOrNull(state.rodGrade) ?: CoreData.RODS.first()
        val rare = Random.nextFloat() < rod.rare
        val pool = CoreData.FISH.filter { it.rare == rare }
        val caught = pool.random()
        state.fish++
        state.stats.fishCaught++
        state.dexFish.add(caught.id)
        val deepMult = if (waterCold) {
            state.stats.deepFish++
            3
        } else 1
        val gv = (caught.valGold * deepMult * playerStats.goldMul).roundToInt()
        state.gold += gv
        state.stats.goldEarned += gv
        gainXp((16 * deepMult).toLong())
        val label = (if (waterCold) "DEEP " else "") + caught.name + " +$gv g"
        floater(state.x, state.y - 42f, label, if (rare || waterCold) Color.parseColor("#FFD94D") else Color.parseColor("#7AD7E8"), 13f)
        onSfx("pickup")
        questEvent("fish", 1)
    }

    private fun harvestNode(n: ResourceNode) {
        n.deadUntil = time + 26f
        n.hp = n.maxHp
        state.stats.mined++
        val bonus = if (Random.nextFloat() < (state.skills["prospector"] ?: 0) * 0.14f) 1 else 0
        when (n.kind) {
            "tree" -> {
                val amt = 2 + bonus
                addMat("wood", amt)
                floater(n.x, n.y - 26f, "+$amt WOOD", Color.parseColor("#B7E8B0"), 12f)
                gainXp(8)
            }
            "rock" -> {
                val amt = 2 + bonus
                addMat("stone", amt)
                floater(n.x, n.y - 26f, "+$amt STONE", Color.parseColor("#CFD6DD"), 12f)
                gainXp(10)
            }
            "ore", "crystal" -> {
                val m = CoreData.MATERIALS[n.tier.coerceIn(1, 10)]
                val amt = 2 + bonus
                addMat(m.id, amt)
                floater(n.x, n.y - 26f, "+$amt ${m.name.uppercase()}", Color.parseColor("#67E8F9"), 12f)
                gainXp(14L + n.tier * 4L)
                questEvent("gather", amt)
            }
            "berry" -> {
                state.food += 2
                state.seeds += 1
                floater(n.x, n.y - 26f, "+2 FOOD +1 SEED", Color.parseColor("#FF8FAB"), 12f)
                gainXp(6)
            }
            "dig", "chest" -> {
                val goldAmt = ((60 + GameMath.depthAt(n.x, n.y) * 35) * playerStats.goldMul).roundToInt()
                state.gold += goldAmt
                state.stats.goldEarned += goldAmt
                if (Random.nextFloat() < 0.45f) state.gems++
                if (Random.nextFloat() < 0.35f) maybeDropTidePage(n.x, n.y)
                val g = genGear(GameMath.depthAt(n.x, n.y), n.kind == "chest" && Random.nextFloat() < 0.25f)
                addGear(g)
                floater(n.x, n.y - 30f, "TREASURE +$goldAmt g", Color.parseColor("#FFD94D"), 13f)
                onSfx("quest")
            }
        }
        onSfx("pickup")
        questEvent("mine", 1)
    }

    private fun killEnemy(e: EnemyEntity) {
        e.dead = true
        state.stats.kills++
        if (e.nightSpawn) state.stats.nightKills++
        state.seenMobs.add(e.def.name)
        val goldBase = (10 + e.lvl * 7) * if (e.golden) 4 else if (e.elite) 2 else 1
        val gv = (goldBase * playerStats.goldMul).roundToInt()
        state.gold += gv
        state.stats.goldEarned += gv
        gainXp(((14 + e.lvl * 6) * if (e.elite) 2 else 1).toLong())
        if (Random.nextFloat() < 0.26f) state.meat++
        if (Random.nextFloat() < 0.14f) addMat("cloth", 1)
        if (Random.nextFloat() < 0.08f + (state.skills["lucky"] ?: 0) * 0.03f) state.gems++
        if (e.elite || Random.nextFloat() < 0.09f) addGear(genGear(e.lvl, false))
        if (e.elite) maybeDropTidePage(e.x, e.y)
        burst(e.x, e.y - 8f, if (e.golden) Color.parseColor("#FFD94D") else Color.parseColor("#FF8FAB"), 14, 160f, 3.8f, 0.5f)
        floater(e.x, e.y - 30f, "+$gv g", Color.parseColor("#FFD94D"), 12f)
        onSfx("coin")
        questEvent("kill", 1)
    }

    private fun killBoss(b: BossEntity) {
        b.dead = true
        boss = null
        state.defeatedBosses++
        state.bossNum++
        state.nextBossAt += 1550f
        state.bossLog.add(0, BossLogEntry(b.bossNum, b.name, b.sprIdx))
        val gv = ((180 + b.bossNum * 120) * playerStats.goldMul).roundToInt()
        state.gold += gv
        state.stats.goldEarned += gv
        state.gems += 2
        state.potions += 2
        gainXp((140 + b.bossNum * 65).toLong())
        // Rare mats & Bell Fragment
        val matTier = (2 + b.bossNum / 2).coerceIn(2, 10)
        addMat(CoreData.MATERIALS[matTier].id, 4)
        if (state.stats.bellFragments < 2) {
            state.stats.bellFragments++
            onToast("A BELL FRAGMENT resonates loose! (${state.stats.bellFragments}/2)", true)
        }
        maybeDropTidePage(b.x, b.y)
        addGear(genGear(b.lvl, true))
        burst(b.x, b.y - 16f, Color.parseColor("#FFD94D"), 32, 220f, 5f, 0.85f)
        floater(b.x, b.y - 46f, "BOSS #${b.bossNum} SLAIN!", Color.parseColor("#FFD94D"), 16f)
        onToast("Defeated ${b.name}! +$gv gold, +2 gems, Legendary gear!", true)
        onSfx("level")
        when (b.bossNum) {
            1 -> playStory("boss1")
            10 -> playStory("boss10")
            25 -> playStory("boss25")
            50 -> playStory("boss50go")
            75 -> playStory("boss75")
            150 -> playStory("finale")
        }
        onSaveRequest()
        onBossKilledShared?.invoke(b.bossNum, b.name, (gv * 0.65f).toLong().coerceAtLeast(50L), ((140 + b.bossNum * 65) * 0.6f).toLong())
    }

    private fun maybeDropTidePage(x: Float, y: Float) {
        if (state.tidePages >= 8) return
        if (Random.nextFloat() < 0.35f) {
            state.tidePages++
            state.stats.pagesFound++
            floater(x, y - 38f, "TIDE PAGE ${state.tidePages}/8", Color.parseColor("#7AD7E8"), 13f)
            onToast("Found Tidekeeper Page ${state.tidePages}/8! Read it in QUEST tab.", true)
        }
    }

    fun spawnBoss(autoAmbush: Boolean = false): Boolean {
        if (boss != null) return false
        val n = state.bossNum
        if (!autoAmbush) {
            val (goldCost, matPair) = bossSummonCost()
            if (state.gold < goldCost || (state.inv[matPair.first] ?: 0) < matPair.second) {
                onToast("Need $goldCost g + ${matPair.second} ${matPair.first.uppercase()}", false)
                return false
            }
            state.gold -= goldCost
            state.inv[matPair.first] = (state.inv[matPair.first] ?: 0) - matPair.second
        }
        val (r, cycle) = CoreData.bossRosterFor(n)
        val depth = GameMath.depthAt(state.x, state.y)
        val lvl = (depth + n + cycle * 15).coerceAtLeast(2)
        val scale = GameMath.levelScale(lvl, state.ngPlus).toFloat() * (1f + state.ascensions * 0.35f)
        val hp = (210f * scale * r.hpMul * if (n % 10 == 0) 1.45f else 1f)
        val angle = state.face
        boss = BossEntity(
            bossNum = n,
            name = CoreData.bossNameFor(n),
            sprIdx = r.sprIdx,
            pal = r.pal,
            lvl = lvl,
            x = state.x + cos(angle) * 230f,
            y = state.y + sin(angle) * 230f,
            hp = hp,
            maxHp = hp,
            dmg = (12f + lvl * 2.5f) * r.dmgMul,
            spd = 86f * r.spdMul
        )
        onToast("BOSS #$n: ${CoreData.bossNameFor(n)} arrives!", true)
        onSfx("boss")
        boss?.let { onBossSummonedShared?.invoke(it.bossNum, it.name, it.x, it.y, state.dim) }
        return true
    }

    private fun spawnNightCreature() {
        val def = if (Random.nextBoolean()) CoreData.ZOMBIE_DEF else CoreData.SKELETON_DEF
        val ang = Random.nextFloat() * (Math.PI * 2).toFloat()
        val ex = state.x + cos(ang) * 290f
        val ey = state.y + sin(ang) * 290f
        if (WorldGen.isWaterAt(ex, ey, state.seed, state.dim)) return
        val lvl = GameMath.depthAt(ex, ey)
        val sc = GameMath.levelScale(lvl, state.ngPlus).toFloat()
        val hp = def.hp * sc
        val key = WorldGen.chunkKey(floor(ex / GameMath.CHUNK).toInt(), floor(ey / GameMath.CHUNK).toInt())
        chunks[key]?.enemies?.add(
            EnemyEntity(Random.nextInt(100000, 999999), def, ex, ey, lvl, nightSpawn = true, hp = hp, maxHp = hp, dmg = def.dmg * (1f + (lvl - 1) * 0.2f), spd = def.spd)
        )
    }

    private fun updateEnemies(dt: Float) {
        for (e in visibleEnemies) {
            if (e.dead) continue
            e.flash = (e.flash - dt).coerceAtLeast(0f)
            e.wob += dt * 6f
            e.atkCd = (e.atkCd - dt).coerceAtLeast(0f)
            if (e.burnT > 0f) {
                e.burnT -= dt
                e.hp -= e.burnDps * dt
                if (e.hp <= 0f) { killEnemy(e); continue }
            }
            if (e.slowT > 0f) e.slowT -= dt
            val spdMul = if (e.slowT > 0f) 0.55f else 1f
            val d = distTo(e.x, e.y)
            val aggro = if (e.elite) 290f else 220f
            if (d < aggro && d > 1f) {
                val dx = (state.x - e.x) / d
                val dy = (state.y - e.y) / d
                if (d > 46f) {
                    val nx = e.x + dx * e.spd * spdMul * dt
                    val ny = e.y + dy * e.spd * spdMul * dt
                    if (!WorldGen.isWaterAt(nx, ny, state.seed, state.dim) || e.def.spritePlan == "flyer") {
                        e.x = nx; e.y = ny
                    }
                } else if (e.atkCd <= 0f) {
                    e.atkCd = 1.05f
                    hurtPlayer(e.dmg, false)
                }
                if (e.def.ranged) {
                    e.shootCd -= dt
                    if (e.shootCd <= 0f && d > 85f && d < 320f) {
                        e.shootCd = 2.6f
                        projectiles.add(Projectile(e.x, e.y - 6f, dx * 200f, dy * 200f, 1.5f, e.dmg * 0.7f, 6f, Color.parseColor("#A3E635")))
                    }
                }
            } else {
                e.wanderT -= dt
                if (e.wanderT <= 0f) {
                    e.wanderT = 2f + Random.nextFloat() * 3f
                    e.wx = e.x + (Random.nextFloat() - 0.5f) * 140f
                    e.wy = e.y + (Random.nextFloat() - 0.5f) * 140f
                }
                val wd = hypot((e.wx - e.x).toDouble(), (e.wy - e.y).toDouble()).toFloat()
                if (wd > 18f) {
                    e.x += (e.wx - e.x) / wd * e.spd * 0.35f * dt
                    e.y += (e.wy - e.y) / wd * e.spd * 0.35f * dt
                }
            }
        }
    }

    private fun updateBoss(dt: Float) {
        val b = boss ?: return
        if (b.dead) { boss = null; return }
        b.flash = (b.flash - dt).coerceAtLeast(0f)
        b.wob += dt * 5f
        b.atkCd = (b.atkCd - dt).coerceAtLeast(0f)
        if (b.burnT > 0f) {
            b.burnT -= dt
            b.hp -= b.burnDps * dt
            if (b.hp <= 0f) { killBoss(b); return }
        }
        val d = distTo(b.x, b.y).coerceAtLeast(1f)
        val dx = (state.x - b.x) / d
        val dy = (state.y - b.y) / d
        val enraged = b.hp < b.maxHp * 0.3f
        val spd = b.spd * if (enraged) 1.4f else 1f
        if (d > 85f) {
            b.x += dx * spd * dt
            b.y += dy * spd * dt
        } else if (b.atkCd <= 0f) {
            b.atkCd = 1.15f
            hurtPlayer(b.dmg, false)
        }
        b.shootT -= dt
        if (b.shootT <= 0f && d < 520f) {
            b.shootT = if (enraged) 3.0f else 4.6f
            val n = (8 + b.bossNum.coerceAtMost(10))
            val base = atan2(dy, dx)
            for (i in 0 until n) {
                val a = base + (i.toFloat() / n) * (Math.PI * 2).toFloat()
                projectiles.add(Projectile(b.x, b.y - 10f, cos(a) * 165f, sin(a) * 165f, 2.3f, b.dmg * 0.55f, 7f, Color.parseColor("#F87171")))
            }
            onSfx("hit")
        }
    }

    private fun updatePassives(dt: Float) {
        for (p in visiblePassives) {
            if (p.dead) continue
            p.wob += dt * 5f
            p.wanderT -= dt
            if (p.wanderT <= 0f) {
                p.wanderT = 2.5f + Random.nextFloat() * 3f
                p.wx = p.x + (Random.nextFloat() - 0.5f) * 120f
                p.wy = p.y + (Random.nextFloat() - 0.5f) * 120f
            }
            val wd = hypot((p.wx - p.x).toDouble(), (p.wy - p.y).toDouble()).toFloat()
            if (wd > 16f) {
                val nx = p.x + (p.wx - p.x) / wd * 38f * dt
                val ny = p.y + (p.wy - p.y) / wd * 38f * dt
                if (!WorldGen.isWaterAt(nx, ny, state.seed, state.dim)) {
                    p.x = nx; p.y = ny
                }
            }
        }
    }

    private fun updatePets(dt: Float) {
        state.pets.forEachIndexed { idx, pet ->
            val targetX = state.x + cos(state.face + Math.PI.toFloat() + idx * 0.7f) * 52f
            val targetY = state.y + sin(state.face + Math.PI.toFloat() + idx * 0.7f) * 52f
            val d = hypot((targetX - pet.x).toDouble(), (targetY - pet.y).toDouble()).toFloat()
            if (d > 14f) {
                pet.x += (targetX - pet.x) / d * (playerStats.speed * 0.9f) * dt
                pet.y += (targetY - pet.y) / d * (playerStats.speed * 0.9f) * dt
            }
        }
    }

    private fun updateCrops(dt: Float) {
        val seasonBonus = when (((state.dayCount - 1) / 4) % 4) {
            0 -> 1.3f; 3 -> 0.6f; else -> 1f
        }
        val scare = if (state.structures.any { it.dim == state.dim && it.type == "scarecrow" }) 1.35f else 1f
        val wind = if (state.structures.any { it.dim == state.dim && it.type == "windmill" }) 1.30f else 1f
        val green = 1f + (state.skills["greenthumb"] ?: 0) * 0.08f
        val hasSprinkler = state.structures.any { it.dim == state.dim && it.type == "sprinkler" }
        for (c in state.crops) {
            if (c.dim != state.dim) continue
            if (hasSprinkler || state.weather == "rain" || state.weather == "storm") {
                c.moisture = (c.moisture + dt * 12f).coerceAtMost(100f)
            } else {
                c.moisture = (c.moisture - dt * 0.3f).coerceAtLeast(0f)
            }
            if (c.growth < 75f) {
                val def = CoreData.CROP_BY_ID[c.kind]
                val mMul = if (c.moisture < 25f) 0.35f else if (c.moisture < 60f) 0.78f else 1.2f
                val fert = if (WorldGen.isFertileAt(c.x, c.y, state.seed, state.dim)) 1.25f else 1f
                val hoed = if (c.hoed) 1.3f else 1f
                c.growth = (c.growth + dt * (def?.speed ?: 1f) * seasonBonus * scare * wind * green * mMul * fert * hoed).coerceAtMost(75f)
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        for (i in projectiles.lastIndex downTo 0) {
            val p = projectiles[i]
            p.x += p.vx * dt; p.y += p.vy * dt; p.life -= dt
            if (p.life <= 0f) { projectiles.removeAt(i); continue }
            if (p.hostile && distTo(p.x, p.y) < p.r + 18f) {
                hurtPlayer(p.dmg, false)
                burst(p.x, p.y, p.color, 6, 110f, 3f, 0.35f)
                projectiles.removeAt(i)
            }
        }
    }

    private fun updateParticles(dt: Float) {
        for (i in particles.lastIndex downTo 0) {
            val p = particles[i]
            p.life += dt
            p.x += p.vx * dt; p.y += p.vy * dt
            p.vy += 120f * dt
            if (p.life >= p.maxLife) particles.removeAt(i)
        }
    }

    private fun updateFloaters(dt: Float) {
        for (i in floaters.lastIndex downTo 0) {
            val f = floaters[i]
            f.life += dt
            f.y -= 36f * dt
            if (f.life >= f.maxLife) floaters.removeAt(i)
        }
    }

    fun hurtPlayer(rawDmg: Float, bypassDef: Boolean) {
        val dmg = if (bypassDef) rawDmg else (rawDmg - playerStats.def * 0.45f).coerceAtLeast(1.5f)
        state.hp -= dmg
        if (settings.hurtFlash && !settings.reduceFlash) hurtFlash = 0.25f
        if (settings.shake) shake = (shake + 4.5f * settings.shakeAmount).coerceAtMost(12f)
        onSfx("hurt")
        if (state.hp <= 0f) {
            state.hp = 0f
            state.stats.deaths++
            if (reviveEnabled && peerAvatar != null && System.currentTimeMillis() - peerAvatar!!.lastSeenMs < 15_000L && !pvpEnabled) {
                downed = true
                downedTimer = 22f
                onToast("DOWNED! Wait for ${peerAvatar!!.name} to revive!", false)
            } else {
                deadT = 1.6f
                boss = null
                onToast("Defeated! Returning to Camp...", true)
            }
        }
    }

    private fun respawnAtCamp() {
        state.x = 0f; state.y = 72f; state.dim = "overworld"
        camX = 0f; camY = 72f
        state.hp = playerStats.maxHp
        state.hunger = state.hunger.coerceAtLeast(65f)
        state.thirst = state.thirst.coerceAtLeast(65f)
        projectiles.clear()
        refreshVisibleChunks()
    }

    fun tryDash() {
        if (dashCd > 0f || swimming) return
        val len = hypot(moveDx.toDouble(), moveDy.toDouble()).toFloat()
        if (len > 0.1f) {
            dashDx = moveDx / len; dashDy = moveDy / len
        } else {
            dashDx = cos(state.face); dashDy = sin(state.face)
        }
        dashT = 0.2f
        dashCd = (2.2f - (state.equip["boots"] ?: 1) * 0.06f).coerceIn(1.0f, 2.2f)
        onSfx("dash")
        burst(state.x, state.y + 6f, Color.parseColor("#67E8F9"), 10, 110f, 3.5f, 0.38f)
    }

    fun usePotion(): Boolean {
        if (state.potions <= 0) { onToast("No potions left! Buy or forge one.", false); return false }
        state.potions--
        val heal = playerStats.maxHp * 0.55f
        state.hp = (state.hp + heal).coerceAtMost(playerStats.maxHp)
        floater(state.x, state.y - 34f, "+${heal.roundToInt()} HP", Color.parseColor("#7DFF9A"), 13f)
        onSfx("heal")
        return true
    }

    fun useFood(): Boolean {
        if (state.food <= 0) { onToast("No food! Gather berries or farm crops.", false); return false }
        state.food--
        state.hunger = (state.hunger + 38f).coerceAtMost(100f)
        state.hp = (state.hp + playerStats.maxHp * 0.25f).coerceAtMost(playerStats.maxHp)
        floater(state.x, state.y - 34f, "+FOOD", Color.parseColor("#9FE8AE"), 12f)
        onSfx("heal")
        return true
    }

    fun drinkWaterskin(): Boolean {
        if (state.waterskinCharges <= 0) return false
        state.waterskinCharges--
        state.thirst = (state.thirst + 42f).coerceAtMost(100f)
        onSfx("splash")
        return true
    }

    fun eatMeal(): Boolean {
        if (state.meals <= 0) return false
        state.meals--
        state.hunger = (state.hunger + 75f).coerceAtMost(100f)
        state.hp = (state.hp + playerStats.maxHp * 0.45f).coerceAtMost(playerStats.maxHp)
        onSfx("heal")
        return true
    }

    fun gainXp(raw: Long) {
        val amt = (raw * playerStats.xpMul).toLong().coerceAtLeast(1L)
        state.xp += amt
        while (state.xp >= GameMath.xpNextFor(state.level)) {
            state.xp -= GameMath.xpNextFor(state.level)
            state.level++
            state.points++
            calcPlayer()
            state.hp = playerStats.maxHp
            floater(state.x, state.y - 52f, "LEVEL ${state.level}!", Color.parseColor("#FFD94D"), 16f)
            burst(state.x, state.y - 10f, Color.parseColor("#FFD94D"), 22, 180f, 4f, 0.7f)
            onSfx("level")
        }
    }

    fun addMat(id: String, amt: Int) {
        state.inv[id] = (state.inv[id] ?: 0) + amt
    }

    fun sellAllMats() {
        var total = 0L
        CoreData.MATERIALS.forEach { m ->
            val cnt = state.inv[m.id] ?: 0
            if (cnt > 0 && m.id != "wood" && m.id != "stone") {
                total += cnt * m.value * 4L
                state.inv[m.id] = 0
            }
        }
        if (total > 0L) {
            state.gold += total
            state.stats.goldEarned += total
            onToast("Sold ores & gems for +$total gold!", true)
            onSfx("coin")
            onSaveRequest()
        } else {
            onToast("Nothing spare to sell (wood & stone kept for building).", false)
        }
    }

    fun buyPotion() {
        if (state.gold >= 50) {
            state.gold -= 50; state.potions++
            onSfx("buy"); onToast("Bought +1 Potion", true); onSaveRequest()
        } else onToast("Need 50 gold for a Potion", false)
    }

    fun upgradeEquip(slot: String) {
        val cost = equipCost(slot)
        if (state.gold < cost) { onToast("Need $cost gold to upgrade $slot", false); return }
        state.gold -= cost
        state.equip[slot] = (state.equip[slot] ?: 1) + 1
        calcPlayer()
        onSfx("buy")
        onToast("Upgraded ${slot.uppercase()} to Lv${state.equip[slot]}!", true)
        onSaveRequest()
    }

    fun canPayCost(cost: CraftCost): Boolean {
        if (state.gold < cost.gold) return false
        cost.mats.forEach { (k, v) -> if ((state.inv[k] ?: 0) < v) return false }
        cost.items.forEach { (k, v) -> if ((state.items[k] ?: 0) < v) return false }
        return true
    }

    fun craftItem(def: CraftDef) {
        if (def.unique && state.owned[def.id] == true) { onToast("Already owned!", false); return }
        if (!canPayCost(def.cost)) { onToast("Not enough materials for ${def.name}", false); return }
        state.gold -= def.cost.gold
        def.cost.mats.forEach { (k, v) -> state.inv[k] = (state.inv[k] ?: 0) - v }
        def.cost.items.forEach { (k, v) -> state.items[k] = (state.items[k] ?: 0) - v }
        if (def.rodGrade >= 0) {
            state.rodGrade = maxOf(state.rodGrade, def.rodGrade)
            state.owned["rod"] = true
        } else if (def.unique) {
            state.owned[def.id] = true
            if (def.id == "waterskin") state.waterskinCharges = 5
            if (def.id == "wateringCan") state.canCharges = 6
        } else {
            // Placeable structure / block
            state.stock[def.id] = (state.stock[def.id] ?: 0) + 1
            if (def.id.startsWith("block")) {
                state.selBlock = def.id
            } else {
                // Conveniently place near player right away
                val px = state.x + cos(state.face) * 58f
                val py = state.y + sin(state.face) * 58f
                state.structures.add(StructureEntity(type = def.id, x = px, y = py, dim = state.dim))
                state.stats.built++
                if (kingdomScore() >= 3 && !state.storySeen.contains("kingdom")) playStory("kingdom")
            }
        }
        calcPlayer()
        onSfx("buy")
        onToast("Crafted ${def.name}!", true)
        onSaveRequest()
    }

    fun forgeCatalogItem(entry: ForgeEntry) {
        when (entry.cat) {
            "gear" -> {
                val m = CoreData.MATERIALS[entry.tier]
                val cost = 60L + entry.tier * 90L
                if (state.gold < cost || (state.inv[m.id] ?: 0) < 3) {
                    onToast("Need $cost g + 3 ${m.name}", false); return
                }
                state.gold -= cost
                state.inv[m.id] = (state.inv[m.id] ?: 0) - 3
                val g = genGear((entry.tier + 2).coerceAtLeast(1), false)
                addGear(g)
                state.stats.forged++
            }
            "building" -> {
                val cost = 40L
                if (state.gold < cost) { onToast("Need 40 g", false); return }
                state.gold -= cost
                state.stock[entry.block] = (state.stock[entry.block] ?: 0) + 3
                state.selBlock = entry.block
                onToast("Forged ${entry.name} x3!", true)
            }
            "supplies" -> {
                if (state.gold < 40L) { onToast("Need 40 g", false); return }
                state.gold -= 40L
                if (entry.supply == "potion") state.potions += 3 else state.food += 4
                onToast("Forged ${entry.name}!", true)
            }
            "stones" -> {
                if (state.gold < 140L) { onToast("Need 140 g", false); return }
                state.gold -= 140L
                state.enchStones[entry.trait] = (state.enchStones[entry.trait] ?: 0) + 1
                onToast("Forged ${entry.name}!", true)
            }
        }
        onSfx("buy")
        onSaveRequest()
    }

    fun cookDish(cook: CookDef) {
        cook.need.forEach { (k, v) ->
            val have = when (k) {
                "meat" -> state.meat
                "fish" -> state.fish
                "food" -> state.food
                else -> state.pantry[k] ?: 0
            }
            if (have < v) { onToast("Need $v ${k.uppercase()} to cook ${cook.name}", false); return }
        }
        cook.need.forEach { (k, v) ->
            when (k) {
                "meat" -> state.meat -= v
                "fish" -> state.fish -= v
                "food" -> state.food -= v
                else -> state.pantry[k] = (state.pantry[k] ?: 0) - v
            }
        }
        if (cook.dishId != null) {
            state.pantry[cook.dishId] = (state.pantry[cook.dishId] ?: 0) + cook.yieldAmt
        } else {
            state.meals += cook.yieldAmt
        }
        state.stats.cooked++
        onToast("Cooked ${cook.name}!", true)
        onSfx("buy")
        onSaveRequest()
    }

    fun plantCrop(cropId: String) {
        if (state.seeds <= 0) { onToast("No seeds! Gather berries or harvest crops.", false); return }
        if (swimming) { onToast("Cannot plant in water!", false); return }
        state.seeds--
        val px = state.x + cos(state.face) * 42f
        val py = state.y + sin(state.face) * 42f
        state.crops.add(CropEntity(kind = cropId, x = px, y = py, dim = state.dim))
        state.dexCrops.add(cropId)
        onToast("Planted ${CoreData.CROP_BY_ID[cropId]?.name ?: cropId}!", true)
        onSfx("pickup")
        onSaveRequest()
    }

    private fun harvestCrop(c: CropEntity) {
        state.crops.remove(c)
        state.stats.harvested++
        if (WorldGen.isFertileAt(c.x, c.y, state.seed, state.dim)) state.stats.darkHarvests++
        val def = ExtendedData.FULL_CROP_BY_ID[c.kind] ?: CoreData.CROP_BY_ID[c.kind]
        val bonus = if (c.hoed) 1 else 0
        state.food += 2 + bonus
        state.seeds += 1
        if (def?.ing != null) {
            state.pantry[def.ing] = (state.pantry[def.ing] ?: 0) + def.amt + bonus
        }
        gainXp((def?.xp ?: 6).toLong())
        floater(c.x, c.y - 28f, "HARVESTED!", Color.parseColor("#9FE8AE"), 12f)
        onSfx("pickup")
        questEvent("harvest", 1)
        checkDexMilestones()
        checkAchievements()
        onSaveRequest()
    }

    fun spendSkill(id: String) {
        val def = ExtendedData.FULL_SKILLS.firstOrNull { it.id == id } ?: return
        val rank = state.skills[id] ?: 0
        if (rank >= def.max) return
        if (state.points <= 0) { onToast("Level up to earn skill points!", false); return }
        state.points--
        state.skills[id] = rank + 1
        calcPlayer()
        onSfx("level")
        onToast("${def.name} Rank ${rank + 1} learned!", true)
        onSaveRequest()
    }

    fun warpHome() {
        state.x = 0f; state.y = 72f; camX = 0f; camY = 72f
        onToast("Returned to Camp!", true)
        onSfx("heal")
    }

    fun travelDimension(dimId: DimensionId) {
        if (state.defeatedBosses < dimId.unlockBosses) {
            onToast("Defeat ${dimId.unlockBosses} boss(es) to enter ${dimId.label}.", false)
            return
        }
        state.dim = dimId.id
        state.dimsVisited.add(dimId.id)
        state.x = 0f; state.y = 72f; camX = 0f; camY = 72f
        boss = null
        chunks.clear()
        refreshVisibleChunks()
        onToast("Entered ${dimId.label}!", true)
        onSfx("level")
        if (state.dimsVisited.size > 1 && !state.storySeen.contains("dimensions")) playStory("dimensions")
        onSaveRequest()
    }

    fun ascendNow() {
        if (state.level < 12) { onToast("Reach Level 12 to Ascend at the Bell Shrine!", false); return }
        val gain = (state.level - 8).coerceAtLeast(3) + state.defeatedBosses / 2
        state.echoes += gain
        state.ascensions++
        state.level = 1; state.xp = 0; state.points = 0; state.skills.clear()
        state.gold = 40; state.gear.clear()
        state.gearEq.keys.forEach { state.gearEq[it] = -1 }
        state.equip.keys.forEach { state.equip[it] = 1 }
        state.x = 0f; state.y = 72f; camX = 0f; camY = 72f
        calcPlayer(); state.hp = playerStats.maxHp
        onToast("ASCENSION #${state.ascensions}! +$gain Echoes earned!", true)
        onSfx("level")
        onSaveRequest()
    }

    fun buyRelic(id: String) {
        val def = ExtendedData.FULL_ECHO_RELICS.firstOrNull { it.id == id } ?: return
        val lvl = state.relics[id] ?: 0
        if (lvl >= def.max) return
        val cost = def.cost * (lvl + 1)
        if (state.echoes < cost) { onToast("Need $cost Echoes", false); return }
        state.echoes -= cost
        state.relics[id] = lvl + 1
        calcPlayer()
        onSfx("level")
        onToast("${def.name} Lv${lvl + 1} attuned!", true)
        onSaveRequest()
    }

    fun claimDailyGift() {
        if (state.dailyGiftDay == state.dayCount) { onToast("Today's camp gift is already claimed!", false); return }
        state.dailyGiftDay = state.dayCount
        val g = 75L + state.level * 18L
        state.gold += g; state.potions += 1; state.food += 2
        onToast("Camp gift: +$g gold, +1 Potion, +2 Food!", true)
        onSfx("quest"); onSaveRequest()
    }

    fun readTidePage() {
        if (state.tidePages <= 0) { onToast("Defeat elites & bosses to find Tide Pages.", false); return }
        val next = (0 until state.tidePages.coerceAtMost(8)).firstOrNull { it !in state.pagesRead } ?: 0
        state.pagesRead.add(next)
        gainXp(25)
        onToast(CoreData.PAGE_TEXTS[next], true)
    }

    fun togglePeaceful() {
        state.noAutoBoss = !state.noAutoBoss
        onToast(if (state.noAutoBoss) "Peaceful summons ON (no boss ambushes)" else "Boss ambushes ON", false)
        onSaveRequest()
    }

    fun toggleAuto() {
        state.auto = !state.auto
        onToast(if (state.auto) "AUTO mode ON" else "AUTO mode OFF", false)
    }

    fun genGear(depthBias: Int, forceLegend: Boolean): GearItem {
        val slot = listOf("weapon", "pick", "armor", "boots", "amulet").random()
        val core = CoreData.GEAR_CORES[slot]!!.random()
        val pre = CoreData.GEAR_PRE.random()
        val r = Random.nextFloat()
        val rarity = if (forceLegend) 3 else if (r < 0.52f) 0 else if (r < 0.80f) 1 else if (r < 0.95f) 2 else 3
        val tier = (1 + depthBias / 2 + Random.nextInt(3) + rarity).coerceIn(1, 20)
        val name = if (rarity == 3) "$pre $core ${CoreData.GEAR_SUFFIX.random()}" else "$pre $core"
        val trait = if (rarity > 0 || Random.nextFloat() < 0.3f) CoreData.GEAR_TRAITS.random().id else "none"
        val setId = if (Random.nextFloat() < 0.42f) CoreData.GEAR_SETS.random().id else ""
        return GearItem(
            slot = slot, name = name, tier = tier, rarity = rarity, trait = trait, setId = setId,
            pow = tier * 10 + rarity * 7 + Random.nextInt(5),
            dmgMul = if (slot == "weapon") 1f + tier * 0.05f + rarity * 0.04f else 0f,
            pickMul = if (slot == "pick") 1f + tier * 0.05f + rarity * 0.04f else 0f,
            hpBonus = if (slot == "armor") tier * 9 else if (slot == "amulet") tier * 4 else 0,
            defBonus = if (slot == "armor") tier * 0.8f else 0f,
            spdBonus = if (slot == "boots") (tier * 2.2f).roundToInt() else 0,
            critBonus = if (slot == "amulet") 0.02f + tier * 0.004f + rarity * 0.01f else 0f
        )
    }

    private fun addGear(item: GearItem) {
        if (state.gear.size >= 40) {
            state.gold += item.tier * 30L
            return
        }
        val idx = state.gear.size
        state.gear.add(item)
        val cur = state.gear.getOrNull(state.gearEq[item.slot] ?: -1)
        if (cur == null || item.pow > cur.pow) {
            state.gearEq[item.slot] = idx
        }
        calcPlayer()
    }

    fun equipGear(index: Int) {
        val item = state.gear.getOrNull(index) ?: return
        state.gearEq[item.slot] = index
        calcPlayer()
        onSfx("buy")
        onToast("Equipped ${item.name}", true)
        onSaveRequest()
    }

    fun salvageGear(index: Int) {
        val item = state.gear.getOrNull(index) ?: return
        val valGold = item.tier * 30L + item.rarity * 50L
        state.gear.removeAt(index)
        state.gearEq.keys.toList().forEach { slot ->
            val cur = state.gearEq[slot] ?: -1
            if (cur == index) state.gearEq[slot] = -1
            else if (cur > index) state.gearEq[slot] = cur - 1
        }
        state.gold += valGold
        calcPlayer()
        onSfx("coin")
        onToast("Salvaged ${item.name} for +$valGold g", true)
        onSaveRequest()
    }

    fun ensureQuests() {
        while (state.quests.size < 3) {
            val kind = listOf("kill", "mine", "gather", "fish", "harvest").random()
            val target = when (kind) {
                "kill" -> 5 + state.level
                "mine" -> 6 + state.level / 2
                "gather" -> 5
                "fish" -> 3
                else -> 3
            }
            val label = when (kind) {
                "kill" -> "Defeat $target monsters"
                "mine" -> "Mine $target rocks or trees"
                "gather" -> "Gather $target ore veins"
                "fish" -> "Catch $target fish"
                else -> "Harvest $target crops"
            }
            state.quests.add(Quest(kind, label, target, rewardGold = 90 + state.level * 40, rewardPotions = 1))
        }
    }

    fun questEvent(kind: String, amt: Int) {
        for (i in state.quests.indices) {
            val q = state.quests[i]
            if (!q.done && q.kind == kind) {
                val np = (q.progress + amt).coerceAtMost(q.target)
                state.quests[i] = q.copy(progress = np, done = np >= q.target)
            }
        }
    }

    fun claimQuest(index: Int) {
        val q = state.quests.getOrNull(index) ?: return
        if (!q.done) return
        state.gold += q.rewardGold
        state.potions += q.rewardPotions
        state.stats.questsDone++
        gainXp(35)
        state.quests.removeAt(index)
        ensureQuests()
        onSfx("quest")
        onToast("Bounty claimed! +${q.rewardGold} gold", true)
        onSaveRequest()
    }

    fun ensureJobs() {
        if (state.jobsDay == state.dayCount && state.jobs.isNotEmpty()) return
        state.jobsDay = state.dayCount
        state.jobs.clear()
        state.jobs.add(DailyJob("kill", "Slay 6 monsters", 6, base = state.stats.kills, gold = 160))
        state.jobs.add(DailyJob("mine", "Mine 6 nodes", 6, base = state.stats.mined, gold = 140))
        state.jobs.add(DailyJob("fish", "Catch 3 fish", 3, base = state.stats.fishCaught, gold = 180))
    }

    private fun genHunt() {
        val sp = CoreData.GENERATED_MOBS.random().name
        state.hunt = HuntState(sp, 0, 8)
    }

    private fun checkQuestline() {
        if (state.questlineDone) return
        val st = CoreData.QUESTLINE_STAGES.getOrNull(state.questlineStage) ?: return
        if (!st.check(state)) return
        val reward = 150L + state.questlineStage * 120L
        state.gold += reward
        gainXp(50L + state.questlineStage * 25L)
        onToast("TIDEKEEPER: ${st.title} complete! +$reward g", true)
        onSfx("quest")
        state.questlineStage++
        if (state.questlineStage >= CoreData.QUESTLINE_STAGES.size) {
            state.questlineDone = true
            state.owned["bellRelic"] = true
            state.gems += 10
            calcPlayer()
            onToast("THE NINTH BELL RINGS AGAIN! Bellcrown Relic acquired forever!", true)
        }
    }

    private fun checkStoryTriggers() {
        val depth = GameMath.depthAt(state.x, state.y)
        if (state.storyFlags["deepSea"] == "true" && !state.storySeen.contains("deepsea")) {
            playStory("deepsea"); return
        }
        if (depth >= 2 && !state.storySeen.contains("depth2")) {
            playStory("depth2"); return
        }
        if (depth >= 5 && !state.storySeen.contains("depth5")) {
            playStory("depth5")
        }
    }

    fun playStory(id: String, replay: Boolean = false) {
        val sc = CoreData.STORY_BY_ID[id] ?: return
        if (!replay && state.storySeen.contains(id)) return
        val panels = sc.panels.filter { it.cond == null || it.cond.invoke(state.storyFlags) }.toMutableList()
        if (panels.isEmpty()) return
        onOpenDialog(ActiveDialog(id, sc.title, panels, 0, replay))
    }

    fun talkNpc(npcId: String) {
        val sc = CoreData.buildNpcDialogue(npcId, state)
        state.friendship[npcId] = ((state.friendship[npcId] ?: 0) + 2).coerceAtMost(100)
        onOpenDialog(ActiveDialog(sc.id, sc.title, sc.panels.toMutableList(), 0, true, npcId))
    }

    fun applyChoiceEffects(choice: StoryChoice) {
        choice.setFlags.forEach { (k, v) -> state.storyFlags[k] = v }
        choice.log?.let { if (!state.storyLog.contains(it)) state.storyLog.add(it) }
        if (choice.gold > 0) {
            state.gold += choice.gold
            floater(state.x, state.y - 36f, "+${choice.gold} GOLD", Color.parseColor("#FFD94D"), 13f)
        }
        if (choice.gems > 0) {
            state.gems += choice.gems
            floater(state.x, state.y - 48f, "+${choice.gems} GEMS", Color.parseColor("#67E8F9"), 13f)
        }
        onSfx("quest")
        onSaveRequest()
    }

    fun markStoryComplete(sceneId: String) {
        if (!sceneId.startsWith("npc_")) {
            state.storySeen.add(sceneId)
            CoreData.STORY_BY_ID[sceneId]?.title?.let {
                if (!state.storyLog.contains(it)) state.storyLog.add(it)
            }
            onSaveRequest()
        }
    }

    private fun rollWeather() {
        val r = Random.nextFloat()
        state.weather = when {
            r < 0.55f -> "clear"
            r < 0.78f -> "rain"
            r < 0.88f -> "storm"
            else -> "heatwave"
        }
    }

    private fun distTo(tx: Float, ty: Float): Float = hypot((tx - state.x).toDouble(), (ty - state.y).toDouble()).toFloat()

    fun burst(x: Float, y: Float, color: Int, count: Int, speed: Float, size: Float, life: Float) {
        val cap = when (settings.particles) {
            QualityLevel.LOW -> return
            QualityLevel.MEDIUM -> (count / 2).coerceAtLeast(2)
            QualityLevel.HIGH -> count
        }
        if (particles.size > 110) return
        repeat(cap) {
            val a = Random.nextFloat() * (Math.PI * 2).toFloat()
            val v = (0.35f + Random.nextFloat() * 0.65f) * speed
            particles.add(Particle(x, y, cos(a) * v, sin(a) * v - 45f, 0f, life, size, color))
        }
    }

    fun floater(x: Float, y: Float, text: String, color: Int, size: Float) {
        if (floaters.size > 28) floaters.removeAt(0)
        floaters.add(Floater(x, y, text, color, size))
    }
}
