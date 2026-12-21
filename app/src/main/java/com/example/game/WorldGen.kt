package com.example.game

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min

data class WaterInfo(val distToShore: Float, val tempC: Float, val isDeepCold: Boolean)

/**
 * Deterministic endless chunk world generator faithfully ported from Tiderealms worldgen.js.
 * Preserves warped biome borders, blue-water seas/lakes with cold centers, beaches, and fertile soil.
 */
object WorldGen {
    private val PASSIVE_POOL = listOf("sheep", "cow", "chicken", "horse", "camel", "pig", "rabbit", "duck", "goat", "deer", "llama", "donkey")
    private var nextEntityId = 100

    private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

    fun valueNoise(x: Float, y: Float, seed: Int): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = smooth(x - ix)
        val fy = smooth(y - iy)
        val v00 = GameMath.hash2(ix, iy, seed).toFloat()
        val v10 = GameMath.hash2(ix + 1, iy, seed).toFloat()
        val v01 = GameMath.hash2(ix, iy + 1, seed).toFloat()
        val v11 = GameMath.hash2(ix + 1, iy + 1, seed).toFloat()
        val a = v00 + (v10 - v00) * fx
        val b = v01 + (v11 - v01) * fx
        return a + (b - a) * fy
    }

    fun warpXY(x: Float, y: Float, seed: Int): Pair<Float, Float> {
        val s1 = seed + 31337
        val s2 = seed + 71331
        val dx = (valueNoise(x * 0.0014f, y * 0.0014f, s1) - 0.5f) * 420f +
            (valueNoise(x * 0.0042f, y * 0.0042f, s2) - 0.5f) * 140f
        val dy = (valueNoise(x * 0.0014f + 19f, y * 0.0014f + 43f, s2) - 0.5f) * 420f +
            (valueNoise(x * 0.0042f + 7f, y * 0.0042f + 29f, s1) - 0.5f) * 140f
        return (x + dx) to (y + dy)
    }

    fun biomeAt(x: Float, y: Float, seed: Int, dimId: String = "overworld"): BiomeDef {
        // Keep a warm safe harbor camp around origin
        if (hypot(x.toDouble(), y.toDouble()) < 440.0) {
            return when (dimId) {
                "deep" -> CoreData.BIOMES[8] // crystal caverns
                "umbral" -> CoreData.BIOMES[9] // umbral voidlands
                else -> CoreData.BIOMES[0] // Emerald Plains
            }
        }
        val (wx, wy) = warpXY(x, y, seed)
        val rx = floor(wx / GameMath.REGION).toInt()
        val ry = floor(wy / GameMath.REGION).toInt()
        val dimShift = when (dimId) {
            "deep" -> 29
            "skyward" -> 61
            "umbral" -> 97
            else -> 0
        }
        val h = GameMath.hash2(rx, ry, seed + 17 + dimShift)
        val depth = GameMath.depthAt(x, y)
        // Reserve ~16% of outer regions as real swimmable blue water seas/lakes
        if (h < 0.10) return CoreData.BIOMES[11] // Azure Ocean
        if (h < 0.145) return CoreData.BIOMES[12] // Mirror Lake
        if (h < 0.165) return CoreData.BIOMES[10] // Skywater Shallows

        if (depth <= 1) {
            val baseIdx = (h * 9.0).toInt().coerceIn(0, 8)
            return CoreData.BIOMES[baseIdx]
        }
        val idx = ((h * CoreData.BIOMES.size).toInt() + dimShift) % CoreData.BIOMES.size
        return CoreData.BIOMES[idx]
    }

    fun isWaterAt(x: Float, y: Float, seed: Int, dimId: String): Boolean {
        if (hypot(x.toDouble(), y.toDouble()) < 390.0) return false
        return biomeAt(x, y, seed, dimId).water
    }

    fun isBeachAt(x: Float, y: Float, seed: Int, dimId: String): Boolean {
        if (isWaterAt(x, y, seed, dimId)) return false
        val step = 64f
        return isWaterAt(x + step, y, seed, dimId) ||
            isWaterAt(x - step, y, seed, dimId) ||
            isWaterAt(x, y + step, seed, dimId) ||
            isWaterAt(x, y - step, seed, dimId)
    }

    fun isFertileAt(x: Float, y: Float, seed: Int, dimId: String): Boolean {
        val b = biomeAt(x, y, seed, dimId)
        if (b.id == "fertile") return true
        if (b.water || b.decor == "lava" || b.decor == "snow" || b.decor == "sand") return false
        return valueNoise(x * 0.0055f, y * 0.0055f, seed + 5511) > 0.72f
    }

    fun waterInfoAt(x: Float, y: Float, seed: Int, dimId: String, timeOfDay: Float): WaterInfo {
        if (!isWaterAt(x, y, seed, dimId)) return WaterInfo(0f, ambientTempAt(x, y, seed, dimId, timeOfDay), false)
        var shoreDist = 520f
        val dirs = arrayOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f, 0.7f to 0.7f, -0.7f to 0.7f, 0.7f to -0.7f, -0.7f to -0.7f)
        for ((dx, dy) in dirs) {
            var d = 60f
            while (d <= 480f) {
                if (!isWaterAt(x + dx * d, y + dy * d, seed, dimId)) {
                    shoreDist = min(shoreDist, d)
                    break
                }
                d += 60f
            }
        }
        val coldFactor = ((shoreDist - 120f) / 340f).coerceIn(0f, 1f)
        val temp = 16f - coldFactor * 20f
        return WaterInfo(shoreDist, temp, shoreDist >= 260f)
    }

    fun ambientTempAt(x: Float, y: Float, seed: Int, dimId: String, timeOfDay: Float): Float {
        val b = biomeAt(x, y, seed, dimId)
        val base = when (b.decor) {
            "lava", "ash" -> 36f
            "sand" -> 30f
            "snow", "ice" -> -4f
            "void", "shadow" -> 6f
            else -> 19f
        }
        val dayCurve = kotlin.math.sin((timeOfDay - 0.15f) * Math.PI * 2.0).toFloat() * 5f
        return base + dayCurve
    }

    fun dayLight(timeOfDay: Float): Float {
        // Brightest around 0.45, darkest around 0.95
        val s = kotlin.math.sin(timeOfDay * Math.PI * 2.0).toFloat()
        return ((s * 0.5f + 0.5f) * 0.85f + 0.15f).coerceIn(0.15f, 1f)
    }

    fun seasonName(dayCount: Int): String = when (((dayCount - 1) / 4) % 4) {
        0 -> "SPRING"
        1 -> "SUMMER"
        2 -> "AUTUMN"
        else -> "WINTER"
    }

    fun chunkKey(cx: Int, cy: Int): Long = (cx.toLong() shl 32) xor (cy.toLong() and 0xFFFFFFFFL)

    fun genChunk(cx: Int, cy: Int, seed: Int, dimId: String, timeNow: Float): WorldChunk {
        val chunk = WorldChunk(cx, cy, lastUsed = timeNow)
        val rngSeed = (cx * 73856093) xor (cy * 19349663) xor seed xor dimId.hashCode()
        val rng = GameMath.mulberry32(rngSeed)
        val baseX = cx * GameMath.CHUNK
        val baseY = cy * GameMath.CHUNK
        val centerBiome = biomeAt(baseX + GameMath.CHUNK * 0.5f, baseY + GameMath.CHUNK * 0.5f, seed, dimId)
        val depth = GameMath.depthAt(baseX + GameMath.CHUNK * 0.5f, baseY + GameMath.CHUNK * 0.5f)

        val isOriginChunk = abs(cx) <= 1 && abs(cy) <= 1
        val w = centerBiome.weights
        val totalW = w.tree + w.rock + w.ore + w.crystal + w.berry + w.pond + w.dig

        if (!centerBiome.water && totalW > 0f) {
            val nodeCount = if (isOriginChunk) 4 else (5 + (rng() * 5).toInt())
            for (i in 0 until nodeCount) {
                val nx = baseX + 26f + (rng() * (GameMath.CHUNK - 52f)).toFloat()
                val ny = baseY + 26f + (rng() * (GameMath.CHUNK - 52f)).toFloat()
                if (hypot(nx.toDouble(), ny.toDouble()) < 165.0) continue // keep camp clear
                if (isWaterAt(nx, ny, seed, dimId)) continue
                var roll = (rng() * totalW).toFloat()
                val kind = when {
                    roll < w.tree -> "tree"
                    run { roll -= w.tree; roll < w.rock } -> "rock"
                    run { roll -= w.rock; roll < w.ore } -> "ore"
                    run { roll -= w.ore; roll < w.crystal } -> "crystal"
                    run { roll -= w.crystal; roll < w.berry } -> "berry"
                    run { roll -= w.berry; roll < w.pond } -> "pond"
                    else -> "dig"
                }
                val tier = when (kind) {
                    "ore" -> (1 + (rng() * GameMath.oreCapTier(depth)).toInt()).coerceIn(1, 10)
                    "crystal" -> (4 + depth / 3 + (rng() * 3).toInt()).coerceIn(4, 10)
                    else -> 0
                }
                val maxHp = when (kind) {
                    "tree" -> 28f
                    "rock" -> 36f
                    "ore" -> 42f + tier * 10f
                    "crystal" -> 50f + tier * 12f
                    "berry", "dig" -> 18f
                    else -> 999f
                }
                chunk.nodes.add(
                    ResourceNode(
                        id = nextEntityId++,
                        kind = kind,
                        x = nx,
                        y = ny,
                        tier = tier,
                        hp = maxHp,
                        maxHp = maxHp,
                        treeSprite = centerBiome.treeSprite,
                        treePal = centerBiome.treePal
                    )
                )
            }
            // Rare treasure chest
            if (!isOriginChunk && rng() < 0.14) {
                val tx = baseX + 50f + (rng() * (GameMath.CHUNK - 100f)).toFloat()
                val ty = baseY + 50f + (rng() * (GameMath.CHUNK - 100f)).toFloat()
                if (!isWaterAt(tx, ty, seed, dimId)) {
                    chunk.nodes.add(ResourceNode(nextEntityId++, "chest", tx, ty, tier = depth.coerceIn(1, 10), hp = 20f, maxHp = 20f))
                }
            }
        }

        // Enemies (keep camp very calm)
        val eCount = when {
            hypot((baseX + 180f).toDouble(), (baseY + 180f).toDouble()) < 290.0 -> 0
            centerBiome.water -> if (rng() < 0.35) 1 else 0
            else -> 1 + (rng() * 2.4).toInt()
        }
        val pool = centerBiome.enemies
        for (i in 0 until eCount) {
            val ex = baseX + 35f + (rng() * (GameMath.CHUNK - 70f)).toFloat()
            val ey = baseY + 35f + (rng() * (GameMath.CHUNK - 70f)).toFloat()
            val def = pool[(rng() * pool.size).toInt().coerceIn(0, pool.lastIndex)]
            val lvl = (depth + (rng() * 2.5).toInt() + if (dimId == "umbral") 4 else if (dimId == "skyward") 2 else if (dimId == "deep") 1 else 0).coerceAtLeast(1)
            val elite = rng() < 0.12
            val golden = !elite && rng() < 0.035
            val sc = GameMath.levelScale(lvl).toFloat() * if (elite) 1.8f else if (golden) 1.4f else 1f
            val hp = (def.hp * sc).coerceAtLeast(16f)
            chunk.enemies.add(
                EnemyEntity(
                    id = nextEntityId++,
                    def = def,
                    x = ex,
                    y = ey,
                    lvl = lvl,
                    elite = elite,
                    golden = golden,
                    hp = hp,
                    maxHp = hp,
                    dmg = def.dmg * (1f + (lvl - 1) * 0.2f) * if (elite) 1.3f else 1f,
                    spd = def.spd * if (elite) 1.1f else 1f,
                    wob = (rng() * 6.0).toFloat()
                )
            )
        }

        // Passive tamable animals on land
        if (!centerBiome.water && rng() < 0.55) {
            val count = 1 + if (rng() < 0.4) 1 else 0
            for (i in 0 until count) {
                val px = baseX + 40f + (rng() * (GameMath.CHUNK - 80f)).toFloat()
                val py = baseY + 40f + (rng() * (GameMath.CHUNK - 80f)).toFloat()
                if (!isWaterAt(px, py, seed, dimId)) {
                    val kind = if (centerBiome.decor == "snow") "penguin" else if (centerBiome.decor == "sand") "camel" else PASSIVE_POOL[(rng() * PASSIVE_POOL.size).toInt().coerceIn(0, PASSIVE_POOL.lastIndex)]
                    chunk.passives.add(PassiveEntity(nextEntityId++, kind, px, py, wob = (rng() * 6.0).toFloat()))
                }
            }
        }
        return chunk
    }
}
