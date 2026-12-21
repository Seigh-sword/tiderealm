package com.example.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-performance nearest-neighbor pixel-art Canvas renderer for Tiderealms.
 * Uses pre-allocated Paint/RectF objects to guarantee smooth 60fps & minimal GC pressure.
 */
class GameRenderer {
    private val spritePaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
        isDither = false
    }
    private val fillPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = false
    }
    private val strokePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        isAntiAlias = true
    }
    private val textPaint = Paint().apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
        isAntiAlias = true
    }
    private val dstRect = RectF()
    private val tileSize = 48f

    fun render(canvas: Canvas, engine: GameEngine, width: Float, height: Float) {
        val state = engine.state
        val settings = engine.settings
        val shakeX = if (engine.shake > 0.2f && !settings.reduceMotion) (Random.nextFloat() - 0.5f) * engine.shake * 2f else 0f
        val shakeY = if (engine.shake > 0.2f && !settings.reduceMotion) (Random.nextFloat() - 0.5f) * engine.shake * 2f else 0f
        val halfW = width * 0.5f
        val halfH = height * 0.5f
        val ox = engine.camX - halfW + shakeX
        val oy = engine.camY - halfH + shakeY

        drawGround(canvas, engine, ox, oy, width, height)

        // Draw camp hearth & cobble base when near origin
        if (ox < 180f && ox + width > -180f && oy < 180f && oy + height > -180f) {
            drawCampBase(canvas, ox, oy, engine.time)
        }

        // Depth-sort foreground drawables by Y for proper 2.5D overlap
        data class DrawItem(val y: Float, val draw: () -> Unit)
        val drawList = ArrayList<DrawItem>(96)

        // Resource nodes
        for (n in engine.visibleNodes) {
            if (engine.time < n.deadUntil) continue
            val sx = n.x - ox
            val sy = n.y - oy
            if (sx < -80f || sx > width + 80f || sy < -80f || sy > height + 80f) continue
            drawList.add(DrawItem(n.y) { drawNode(canvas, n, sx, sy, engine.time) })
        }

        // Crops
        for (c in state.crops) {
            if (c.dim != state.dim) continue
            val sx = c.x - ox
            val sy = c.y - oy
            if (sx < -60f || sx > width + 60f || sy < -60f || sy > height + 60f) continue
            drawList.add(DrawItem(c.y) { drawCrop(canvas, c, sx, sy, engine.time, settings.reduceMotion) })
        }

        // Structures
        for (st in state.structures) {
            if (st.dim != state.dim) continue
            val sx = st.x - ox
            val sy = st.y - oy
            if (sx < -90f || sx > width + 90f || sy < -90f || sy > height + 90f) continue
            drawList.add(DrawItem(st.y) { drawStructure(canvas, st, sx, sy, engine.time) })
        }

        // Camp NPCs (Wren, Mira, Tiller) in Overworld
        if (state.dim == "overworld") {
            for (npc in CoreData.NPCS) {
                val wx = npc.x + sin(engine.time * 0.4f + npc.seed) * 10f
                val wy = npc.y + cos(engine.time * 0.3f + npc.seed) * 6f
                val sx = wx - ox
                val sy = wy - oy
                if (sx < -70f || sx > width + 70f || sy < -70f || sy > height + 70f) continue
                drawList.add(DrawItem(wy) { drawNpc(canvas, npc, state.friendship[npc.id] ?: 0, sx, sy, engine.time) })
            }
        }

        // Passive animals
        for (p in engine.visiblePassives) {
            if (p.dead) continue
            val sx = p.x - ox
            val sy = p.y - oy
            if (sx < -60f || sx > width + 60f || sy < -60f || sy > height + 60f) continue
            drawList.add(DrawItem(p.y) { drawPassive(canvas, p, sx, sy) })
        }

        // Pets
        for (pet in state.pets) {
            val sx = pet.x - ox
            val sy = pet.y - oy
            if (sx < -60f || sx > width + 60f || sy < -60f || sy > height + 60f) continue
            drawList.add(DrawItem(pet.y) { drawPet(canvas, pet, sx, sy, engine.time) })
        }

        // Enemies
        for (e in engine.visibleEnemies) {
            if (e.dead) continue
            val sx = e.x - ox
            val sy = e.y - oy
            if (sx < -70f || sx > width + 70f || sy < -70f || sy > height + 70f) continue
            drawList.add(DrawItem(e.y) { drawEnemy(canvas, e, sx, sy) })
        }

        // Boss
        engine.boss?.let { b ->
            if (!b.dead) {
                val sx = b.x - ox
                val sy = b.y - oy
                drawList.add(DrawItem(b.y) { drawBoss(canvas, b, sx, sy, engine.time) })
            }
        }

        // Bluetooth co-op Peer avatar
        engine.peerAvatar?.let { peer ->
            if (peer.dim == state.dim && System.currentTimeMillis() - peer.lastSeenMs < 15_000L) {
                val sx = peer.x - ox
                val sy = peer.y - oy
                drawList.add(DrawItem(peer.y) { drawPeer(canvas, peer, sx, sy, engine.time, engine.pvpEnabled) })
            }
        }

        // Player
        drawList.add(DrawItem(state.y) {
            drawPlayer(canvas, engine, state.x - ox, state.y - oy)
        })

        drawList.sortBy { it.y }
        for (item in drawList) item.draw()

        // Projectiles
        for (p in engine.projectiles) {
            val sx = p.x - ox
            val sy = p.y - oy
            fillPaint.color = p.color
            canvas.drawCircle(sx, sy, p.r, fillPaint)
            fillPaint.color = Color.WHITE
            canvas.drawCircle(sx - p.r * 0.25f, sy - p.r * 0.25f, p.r * 0.35f, fillPaint)
        }

        // Particles
        for (p in engine.particles) {
            val sx = p.x - ox
            val sy = p.y - oy
            val alpha = ((1f - p.life / p.maxLife) * 255f).toInt().coerceIn(0, 255)
            fillPaint.color = Color.argb(alpha, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
            canvas.drawRect(sx - p.size * 0.5f, sy - p.size * 0.5f, sx + p.size * 0.5f, sy + p.size * 0.5f, fillPaint)
        }

        // Weather overlay
        if (state.weather == "rain" || state.weather == "storm") {
            drawRain(canvas, width, height, engine.time, state.weather == "storm")
        }

        // Day/night atmosphere, Blood Moon crimson tint & dimension tint
        val dayLight = WorldGen.dayLight(state.timeOfDay)
        if (dayLight < 0.85f) {
            val darkAlpha = ((0.85f - dayLight) * 145f).toInt().coerceIn(0, 130)
            if (engine.isBloodMoon()) {
                fillPaint.color = Color.argb(darkAlpha, 66, 10, 20)
            } else {
                fillPaint.color = Color.argb(darkAlpha, 8, 12, 34)
            }
            canvas.drawRect(0f, 0f, width, height, fillPaint)
        }
        val dimTint = DimensionId.fromId(state.dim).tint
        if (dimTint != 0) {
            fillPaint.color = dimTint
            canvas.drawRect(0f, 0f, width, height, fillPaint)
        }

        // Fishing cast line & bobber
        if (engine.fishingActive) {
            val px = state.x - ox
            val py = state.y - oy - 8f
            val bx = px + cos(state.face) * 58f
            val by = py + sin(state.face) * 44f + sin(engine.time * 6f) * 3f
            strokePaint.color = Color.argb(220, 235, 245, 255)
            strokePaint.strokeWidth = 2f
            canvas.drawLine(px, py, bx, by, strokePaint)
            fillPaint.color = Color.parseColor("#E83A3A")
            canvas.drawRect(bx - 4f, by - 4f, bx + 4f, by + 2f, fillPaint)
            fillPaint.color = Color.WHITE
            canvas.drawRect(bx - 4f, by + 2f, bx + 4f, by + 6f, fillPaint)
        }

        // Wandering Merchant Solace
        if (engine.merchant.active && state.dim == "overworld") {
            val mx = engine.merchant.x - ox
            val my = engine.merchant.y - oy
            if (mx in -60f..(width + 60f) && my in -60f..(height + 60f)) {
                drawShadow(canvas, mx, my + 12f, 16f)
                drawSprite(canvas, "merchant", mx, my - 8f + sin(engine.time * 2.5f) * 2f, 40f, 48f)
                drawLabel(canvas, "SOLACE", mx, my - 40f, Color.parseColor("#FFD94D"), 10f)
            }
        }

        // Active Bluetooth Ping Beacon
        val nowMs = System.currentTimeMillis()
        if (engine.btPingUntilMs > nowMs && engine.btPingDim == state.dim) {
            val bx = engine.btPingX - ox
            val by = engine.btPingY - oy
            val pulse = ((engine.time * 3f) % 1f)
            val pCol = if (engine.btPingMine) Color.parseColor("#67E8F9") else Color.parseColor("#FFD94D")
            strokePaint.color = Color.argb(((1f - pulse) * 230f).toInt(), Color.red(pCol), Color.green(pCol), Color.blue(pCol))
            strokePaint.strokeWidth = 4f
            canvas.drawCircle(bx, by, 14f + pulse * 44f, strokePaint)
            fillPaint.color = pCol
            canvas.drawRect(bx - 6f, by - 6f, bx + 6f, by + 6f, fillPaint)
            drawLabel(canvas, "PING: ${engine.btPingLabel}", bx, by - 22f, pCol, 10f)
        }

        // Edge direction arrows (Camp, Treasure X, Active Boss, Peer, Ping)
        drawEdgeArrows(canvas, engine, width, height)

        // Tap-to-move marker
        val tx = engine.tapTargetX
        val ty = engine.tapTargetY
        if (tx != null && ty != null && engine.tapTargetEnemy == null) {
            strokePaint.color = Color.argb(180, 103, 232, 249)
            strokePaint.strokeWidth = 3f
            canvas.drawCircle(tx - ox, ty - oy, 10f + sin(engine.time * 8f) * 3f, strokePaint)
        }

        // Hurt flash
        if (engine.hurtFlash > 0f) {
            val ha = (engine.hurtFlash * 220f).toInt().coerceIn(0, 110)
            fillPaint.color = Color.argb(ha, 235, 50, 65)
            canvas.drawRect(0f, 0f, width, height, fillPaint)
        }

        // Floating combat numbers
        for (f in engine.floaters) {
            val alpha = ((1f - f.life / f.maxLife) * 255f).toInt().coerceIn(0, 255)
            textPaint.textSize = f.size * 1.15f
            textPaint.color = Color.argb(alpha, 0, 0, 0)
            canvas.drawText(f.text, f.x - ox + 1.5f, f.y - oy + 1.5f, textPaint)
            textPaint.color = Color.argb(alpha, Color.red(f.color), Color.green(f.color), Color.blue(f.color))
            canvas.drawText(f.text, f.x - ox, f.y - oy, textPaint)
        }
    }

    private fun drawGround(canvas: Canvas, engine: GameEngine, ox: Float, oy: Float, width: Float, height: Float) {
        val seed = engine.state.seed
        val dim = engine.state.dim
        val startX = floor(ox / tileSize).toInt() - 1
        val startY = floor(oy / tileSize).toInt() - 1
        val cols = (width / tileSize).toInt() + 3
        val rows = (height / tileSize).toInt() + 3
        val waveTick = if (engine.settings.reduceMotion) 0 else (engine.time * 2.2f).toInt()

        for (ty in startY until startY + rows) {
            val wy = ty * tileSize
            val sy = wy - oy
            for (tx in startX until startX + cols) {
                val wx = tx * tileSize
                val sx = wx - ox
                val cx = wx + tileSize * 0.5f
                val cy = wy + tileSize * 0.5f
                val b = WorldGen.biomeAt(cx, cy, seed, dim)
                val h = GameMath.hash2(tx, ty, seed)
                var col = if (h > 0.52) b.ground else b.ground2

                if (b.water) {
                    val shimmer = ((tx + ty + waveTick) % 4 == 0)
                    val wi = WorldGen.waterInfoAt(cx, cy, seed, dim, engine.state.timeOfDay)
                    if (wi.isDeepCold) col = GameMath.blendColor(col, Color.parseColor("#0A2548"), 0.45f)
                    if (shimmer) col = GameMath.blendColor(col, Color.parseColor("#9FE8FF"), 0.22f)
                } else if (WorldGen.isBeachAt(cx, cy, seed, dim)) {
                    col = if (h > 0.5) Color.parseColor("#D8BC77") else Color.parseColor("#CBAE66")
                } else if (WorldGen.isFertileAt(cx, cy, seed, dim)) {
                    col = GameMath.blendColor(col, Color.parseColor("#1D3E21"), 0.35f)
                }

                fillPaint.color = col
                canvas.drawRect(sx, sy, sx + tileSize + 1f, sy + tileSize + 1f, fillPaint)

                // Subtle ground pixel specks for organic texture
                if (engine.settings.quality != QualityLevel.LOW && h > 0.80) {
                    fillPaint.color = if (b.water) Color.argb(120, 210, 245, 255) else Color.argb(45, 255, 255, 255)
                    canvas.drawRect(sx + 10f, sy + 14f, sx + 18f, sy + 18f, fillPaint)
                    canvas.drawRect(sx + 28f, sy + 32f, sx + 34f, sy + 36f, fillPaint)
                }
            }
        }
    }

    private fun drawCampBase(canvas: Canvas, ox: Float, oy: Float, time: Float) {
        val sx = -ox
        val sy = -oy
        // Cozy cobble plaza
        fillPaint.color = Color.argb(95, 198, 174, 134)
        canvas.drawCircle(sx, sy, 132f, fillPaint)
        strokePaint.color = Color.argb(90, 120, 96, 62)
        strokePaint.strokeWidth = 4f
        canvas.drawCircle(sx, sy, 132f, strokePaint)
        // Central campfire ring & flickering fire sprite
        fillPaint.color = Color.parseColor("#7D8A99")
        for (i in 0 until 6) {
            val a = i / 6f * Math.PI.toFloat() * 2f
            canvas.drawCircle(sx + cos(a) * 20f, sy + 8f + sin(a) * 8f, 6f, fillPaint)
        }
        val fireName = if ((time * 4f).toInt() % 2 == 0) "fire1" else "fire2"
        drawSprite(canvas, fireName, sx, sy - 6f, 36f, 38f)
        drawLabel(canvas, "HARBOR CAMP", sx, sy - 38f, Color.parseColor("#FFD94D"), 11f)
    }

    private fun drawNode(canvas: Canvas, n: ResourceNode, sx: Float, sy: Float, time: Float) {
        drawShadow(canvas, sx, sy + 12f, if (n.kind == "tree") 20f else 15f)
        val shake = if (n.hitShake > 0f) { n.hitShake -= 0.016f; sin(time * 55f) * 4f } else 0f
        when (n.kind) {
            "tree" -> drawSprite(canvas, n.treeSprite, sx + shake, sy - 16f, 54f, 64f, n.treePal)
            "rock" -> drawSprite(canvas, "rock", sx + shake, sy - 6f, 40f, 34f)
            "ore", "crystal" -> {
                drawSprite(canvas, "rock", sx + shake, sy - 6f, 42f, 34f)
                drawSprite(canvas, "gem", sx + shake, sy - 10f, 24f, 24f, CoreData.gemPalForTier(n.tier))
            }
            "berry" -> {
                drawSprite(canvas, "bush", sx + shake, sy - 4f, 38f, 28f)
                fillPaint.color = Color.parseColor("#E23B5A")
                canvas.drawRect(sx - 8f, sy - 8f, sx - 2f, sy - 2f, fillPaint)
                canvas.drawRect(sx + 5f, sy - 4f, sx + 11f, sy + 2f, fillPaint)
            }
            "pond" -> {
                fillPaint.color = Color.parseColor("#2B7FC4")
                canvas.drawOval(sx - 30f, sy - 14f, sx + 30f, sy + 14f, fillPaint)
                strokePaint.color = Color.parseColor("#9FE8FF")
                strokePaint.strokeWidth = 2f
                canvas.drawOval(sx - 20f, sy - 8f, sx + 20f, sy + 8f, strokePaint)
            }
            "dig" -> {
                fillPaint.color = Color.parseColor("#8A6844")
                canvas.drawOval(sx - 16f, sy - 6f, sx + 16f, sy + 6f, fillPaint)
                if ((time * 3f).toInt() % 2 == 0) {
                    fillPaint.color = Color.parseColor("#FFD94D")
                    canvas.drawRect(sx - 3f, sy - 10f, sx + 3f, sy - 4f, fillPaint)
                }
            }
            "chest" -> {
                fillPaint.color = Color.parseColor("#7A4A21")
                canvas.drawRect(sx - 16f, sy - 14f, sx + 16f, sy + 10f, fillPaint)
                fillPaint.color = Color.parseColor("#FFD94D")
                canvas.drawRect(sx - 16f, sy - 4f, sx + 16f, sy, fillPaint)
                canvas.drawRect(sx - 4f, sy - 6f, sx + 4f, sy + 4f, fillPaint)
            }
        }
    }

    private fun drawStructure(canvas: Canvas, st: StructureEntity, sx: Float, sy: Float, time: Float) {
        drawShadow(canvas, sx, sy + 12f, 22f)
        if (st.type.startsWith("block")) {
            val col = CoreData.BLOCK_COLORS[st.type] ?: Color.GRAY
            fillPaint.color = Color.parseColor("#0A0D18")
            canvas.drawRect(sx - 19f, sy - 22f, sx + 19f, sy + 12f, fillPaint)
            fillPaint.color = col
            canvas.drawRect(sx - 17f, sy - 20f, sx + 17f, sy + 10f, fillPaint)
            fillPaint.color = Color.argb(95, 255, 255, 255)
            canvas.drawRect(sx - 17f, sy - 20f, sx + 17f, sy - 13f, fillPaint)
            return
        }
        val (w, h, sprite) = when (st.type) {
            "campfire" -> Triple(34f, 36f, if ((time * 3f).toInt() % 2 == 0) "fire1" else "fire2")
            "tent" -> Triple(68f, 52f, "tent")
            "house" -> Triple(74f, 60f, "house")
            "barn" -> Triple(70f, 54f, "barn")
            "windmill" -> Triple(54f, 72f, "windmill")
            "market" -> Triple(68f, 52f, "market")
            "tower" -> Triple(52f, 82f, "tower")
            "bellshrine" -> Triple(58f, 62f, "bellshrine")
            "wall" -> Triple(54f, 38f, "wall")
            else -> Triple(38f, 36f, st.type)
        }
        drawSprite(canvas, sprite, sx, sy - h * 0.25f, w, h)
        if (st.type == "windmill") {
            // Spinning pixel windmill blades
            canvas.save()
            canvas.translate(sx, sy - 32f)
            canvas.rotate((time * 55f) % 360f)
            fillPaint.color = Color.parseColor("#F5E8C8")
            canvas.drawRect(-3f, -24f, 3f, 24f, fillPaint)
            canvas.drawRect(-24f, -3f, 24f, 3f, fillPaint)
            fillPaint.color = Color.parseColor("#5F3D20")
            canvas.drawRect(-4f, -4f, 4f, 4f, fillPaint)
            canvas.restore()
        }
        if (st.type == "beehive" && st.stored > 0) {
            drawLabel(canvas, "HONEY x${st.stored}", sx, sy - 38f, Color.parseColor("#FFD23E"), 9.5f)
        }
    }

    private fun drawCrop(canvas: Canvas, c: CropEntity, sx: Float, sy: Float, time: Float, reduceMotion: Boolean) {
        val g = (c.growth / 75f).coerceIn(0f, 1f)
        fillPaint.color = if (c.moisture > 60f) Color.parseColor("#4A2F18") else if (c.moisture > 30f) Color.parseColor("#5F3D20") else Color.parseColor("#8A6844")
        canvas.drawRect(sx - 13f, sy + 6f, sx + 13f, sy + 12f, fillPaint)
        val sway = if (reduceMotion) 0f else sin(time * 2f + c.x * 0.05f) * 2f * g
        val def = CoreData.CROP_BY_ID[c.kind]
        if (g < 0.35f) {
            fillPaint.color = Color.parseColor("#57A85E")
            canvas.drawRect(sx - 3f + sway, sy - 2f, sx + 3f + sway, sy + 7f, fillPaint)
        } else {
            drawSprite(canvas, "bush", sx + sway, sy - 4f, 24f + g * 20f, 18f + g * 14f)
            if (g >= 1f) {
                fillPaint.color = def?.color ?: Color.parseColor("#FFD94D")
                canvas.drawRect(sx - 6f + sway, sy - 10f, sx + sway, sy - 4f, fillPaint)
                canvas.drawRect(sx + 4f + sway, sy - 5f, sx + 10f + sway, sy + 1f, fillPaint)
            }
        }
    }

    private fun drawNpc(canvas: Canvas, npc: NpcDef, friendship: Int, sx: Float, sy: Float, time: Float) {
        drawShadow(canvas, sx, sy + 14f, 18f)
        val bob = sin(time * 3f + npc.seed) * 1.6f
        drawSprite(canvas, "humanoid", sx, sy - 8f + bob, 40f, 50f, npc.pal)
        drawLabel(canvas, npc.name, sx, sy - 42f, npc.color, 10f)
        val hearts = (friendship / 25).coerceIn(0, 4)
        for (i in 0 until hearts) {
            drawSprite(canvas, "heart", sx - 12f + i * 9f, sy - 54f, 9f, 8f)
        }
    }

    private fun drawPassive(canvas: Canvas, p: PassiveEntity, sx: Float, sy: Float) {
        drawShadow(canvas, sx, sy + 10f, 14f)
        val spec = CoreData.PASSIVE_SPRITES[p.kind] ?: ("quad" to emptyMap())
        val bob = sin(p.wob) * 2f
        drawSprite(canvas, spec.first, sx, sy - 4f + bob, 32f, 30f, spec.second)
    }

    private fun drawPet(canvas: Canvas, pet: PetEntity, sx: Float, sy: Float, time: Float) {
        drawShadow(canvas, sx, sy + 10f, 13f)
        val spec = CoreData.PASSIVE_SPRITES[pet.kind] ?: ("quad" to emptyMap())
        val bob = sin(time * 6f) * 2f
        drawSprite(canvas, spec.first, sx, sy - 5f + bob, 28f, 26f, spec.second)
        drawLabel(canvas, pet.name, sx, sy - 26f, Color.parseColor("#FF8FAB"), 9f)
    }

    private fun drawEnemy(canvas: Canvas, e: EnemyEntity, sx: Float, sy: Float) {
        val sz = (36f * e.def.scale * if (e.elite) 1.24f else 1f)
        drawShadow(canvas, sx, sy + 12f, sz * 0.4f)
        val bob = sin(e.wob) * 2.5f
        val pal = if (e.flash > 0f) {
            mapOf('B' to Color.WHITE, 'D' to Color.WHITE, 'L' to Color.WHITE)
        } else if (e.golden) {
            mapOf('B' to Color.parseColor("#FFD94D"), 'D' to Color.parseColor("#C28A15"), 'L' to Color.parseColor("#FFF3C4"))
        } else e.def.pal
        drawSprite(canvas, e.def.spritePlan, sx, sy - 6f + bob, sz, sz, pal)
        // Health bar when damaged or elite
        if (e.hp < e.maxHp || e.elite || e.golden) {
            val bw = 34f
            val frac = (e.hp / e.maxHp).coerceIn(0f, 1f)
            fillPaint.color = Color.argb(190, 0, 0, 0)
            canvas.drawRect(sx - bw * 0.5f, sy - sz * 0.65f - 6f, sx + bw * 0.5f, sy - sz * 0.65f, fillPaint)
            fillPaint.color = if (e.golden) Color.parseColor("#FFD94D") else if (e.elite) Color.parseColor("#C9A8FF") else Color.parseColor("#F87171")
            canvas.drawRect(sx - bw * 0.5f, sy - sz * 0.65f - 6f, sx - bw * 0.5f + bw * frac, sy - sz * 0.65f, fillPaint)
        }
    }

    private fun drawBoss(canvas: Canvas, b: BossEntity, sx: Float, sy: Float, time: Float) {
        drawShadow(canvas, sx, sy + 28f, 44f)
        // Aura ring
        strokePaint.color = if (b.hp < b.maxHp * 0.3f) Color.argb(180, 248, 113, 113) else Color.argb(140, 255, 217, 77)
        strokePaint.strokeWidth = 4f
        canvas.drawCircle(sx, sy + 12f, 42f + sin(time * 5f) * 5f, strokePaint)
        val plan = CoreData.BOSS_SPRITE_PLANS[b.sprIdx % CoreData.BOSS_SPRITE_PLANS.size]
        val pal = if (b.flash > 0f) mapOf('B' to Color.WHITE, 'D' to Color.WHITE, 'L' to Color.WHITE) else b.pal
        val bob = sin(b.wob) * 4f
        drawSprite(canvas, plan, sx, sy - 18f + bob, 96f, 96f, pal)
        drawLabel(canvas, "#${b.bossNum} ${b.name.split(" ").take(2).joinToString(" ")}", sx, sy - 76f, Color.parseColor("#FFD94D"), 11.5f)
    }

    private fun drawPeer(canvas: Canvas, peer: PeerAvatar, sx: Float, sy: Float, time: Float, isPvp: Boolean) {
        val nowMs = System.currentTimeMillis()
        val flash = nowMs < peer.hurtFlashUntilMs
        val tagColor = if (peer.downed) Color.parseColor("#FF6B6B") else if (isPvp) Color.parseColor("#FF5C72") else Color.parseColor("#67E8F9")

        if (peer.downed) {
            strokePaint.color = Color.argb((130 + sin(time * 8f) * 90).toInt().coerceIn(40, 230), 255, 80, 95)
            strokePaint.strokeWidth = 4f
            canvas.drawCircle(sx, sy + 6f, 26f + sin(time * 6f) * 4f, strokePaint)
        } else {
            drawShadow(canvas, sx, sy + 14f, 18f)
        }

        val ap = peer.customAppearance ?: Appearance(outfit = peer.outfit, skin = peer.skin, hat = peer.hat)
        val bob = if (peer.downed) 8f else sin(time * 5f) * 2f
        val flip = cos(peer.face) < 0f
        if (peer.downed) {
            canvas.save()
            canvas.rotate(80f, sx, sy + 4f)
            drawHeroVisual(canvas, ap, sx, sy - 6f + bob, 1.0f, time, flip, moving = false, hurtWhite = flash)
            canvas.restore()
        } else {
            drawHeroVisual(canvas, ap, sx, sy - 8f + bob, 1.0f, time, flip, moving = false, hurtWhite = flash)
        }

        // Animated peer weapon swing arc with glow
        if (peer.swinging && !peer.downed) {
            val glowCol = CoreData.WEAPON_GLOWS.getOrNull(ap.weaponGlow)?.second ?: 0
            strokePaint.color = when {
                glowCol != 0 -> Color.argb(235, Color.red(glowCol), Color.green(glowCol), Color.blue(glowCol))
                isPvp -> Color.argb(230, 255, 92, 114)
                else -> Color.argb(220, 103, 232, 249)
            }
            strokePaint.strokeWidth = 6f
            val deg = Math.toDegrees(peer.face.toDouble()).toFloat()
            val arcRect = android.graphics.RectF(sx - 44f, sy - 44f, sx + 44f, sy + 44f)
            canvas.drawArc(arcRect, deg - 55f, 110f, false, strokePaint)
        }

        // Peer HP bar
        val topOff = -46f * ap.heightScale.coerceIn(0.8f, 1.25f)
        val bw = 42f
        val bx = sx - bw * 0.5f
        val by = sy + topOff
        fillPaint.color = Color.argb(220, 5, 7, 15)
        canvas.drawRect(bx - 1f, by - 1f, bx + bw + 1f, by + 6f, fillPaint)
        fillPaint.color = tagColor
        canvas.drawRect(bx, by, bx + bw * peer.hpFrac.coerceIn(0f, 1f), by + 5f, fillPaint)

        // Name / PvP / Downed label
        val title = when {
            peer.downed -> "DOWNED! ${peer.name}"
            isPvp -> "⚔ ${peer.name} Lv${peer.level}"
            else -> "${peer.name} Lv${peer.level}"
        }
        drawLabel(canvas, title, sx, by - 8f, tagColor, 9.5f)
        if (ap.title.isNotBlank() && !peer.downed) {
            drawLabel(canvas, "<${ap.title}>", sx, by - 19f, Color.parseColor("#FFD94D"), 7.5f)
        }

        // Floating peer emote speech bubble
        if (peer.emoteText.isNotBlank() && nowMs < peer.emoteUntilMs) {
            val ew = (peer.emoteText.length * 6.5f + 16f).coerceAtLeast(46f)
            val ex = sx - ew * 0.5f
            val ey = by - 40f
            fillPaint.color = Color.argb(235, 13, 22, 41)
            canvas.drawRect(ex, ey, ex + ew, ey + 18f, fillPaint)
            strokePaint.color = tagColor
            strokePaint.strokeWidth = 2f
            canvas.drawRect(ex, ey, ex + ew, ey + 18f, strokePaint)
            drawLabel(canvas, peer.emoteText, sx, ey + 12f, Color.WHITE, 9f)
        }
    }

    private fun drawPlayer(canvas: Canvas, engine: GameEngine, sx: Float, sy: Float) {
        val state = engine.state
        val ap = state.appearance
        val moving = kotlin.math.hypot(engine.moveDx.toDouble(), engine.moveDy.toDouble()) > 0.1f
        val bob = if (moving && !engine.settings.reduceMotion) sin(engine.time * 14f) * 3f else 0f

        if (engine.swimming) {
            strokePaint.color = Color.argb(185, 190, 240, 255)
            strokePaint.strokeWidth = 3f
            canvas.drawOval(sx - 20f, sy + 4f, sx + 20f, sy + 16f, strokePaint)
        } else {
            drawShadow(canvas, sx, sy + 14f, 18f * ap.widthScale.coerceIn(0.8f, 1.25f))
        }

        val flip = cos(state.face) < -0.1f
        drawHeroVisual(canvas, ap, sx, sy - 8f + bob, 1.0f, engine.time, flip, moving = moving, hurtWhite = false)

        // Equipped tool swing arc with custom weapon glow
        if (engine.swingT > 0f) {
            val glowCol = CoreData.WEAPON_GLOWS.getOrNull(ap.weaponGlow)?.second ?: 0
            if (glowCol != 0) {
                strokePaint.color = Color.argb(215, Color.red(glowCol), Color.green(glowCol), Color.blue(glowCol))
                strokePaint.strokeWidth = 7f
                val deg = Math.toDegrees(state.face.toDouble()).toFloat()
                canvas.drawArc(android.graphics.RectF(sx - 38f, sy - 38f, sx + 38f, sy + 38f), deg - 55f, 110f, false, strokePaint)
            }
            val toolSprite = ToolMode.fromId(state.toolMode).sprite
            val ang = state.face + (engine.swingT - 0.12f) * 7f
            drawSprite(canvas, toolSprite, sx + cos(ang) * 28f, sy - 4f + sin(ang) * 24f, 26f, 26f, flip = flip)
        }

        // Custom hero nameplate / title
        val topY = sy - 48f * ap.heightScale.coerceIn(0.8f, 1.25f)
        if (ap.heroName.isNotBlank()) {
            drawLabel(canvas, ap.heroName, sx, topY, Color.parseColor("#E2F2FF"), 9.5f)
        }
        if (ap.title.isNotBlank()) {
            drawLabel(canvas, "<${ap.title}>", sx, topY - (if (ap.heroName.isNotBlank()) 10f else 0f), Color.parseColor("#FFD94D"), 7.5f)
        }

        // Emote bubble
        if (engine.emoteTimer > 0f && engine.emoteText.isNotEmpty()) {
            drawLabel(canvas, engine.emoteText, sx, topY - 22f, Color.parseColor("#FFE9A8"), 12f)
        }
    }

    /**
     * Shared full-control pixel hero renderer used by gameplay, Bluetooth peers, and Character Studio preview.
     */
    fun drawHeroVisual(
        canvas: Canvas,
        ap: Appearance,
        cx: Float,
        cy: Float,
        zoom: Float,
        time: Float,
        flip: Boolean,
        moving: Boolean = false,
        hurtWhite: Boolean = false
    ) {
        val wMul = ap.widthScale.coerceIn(0.8f, 1.25f)
        val hMul = ap.heightScale.coerceIn(0.8f, 1.25f)
        val s = zoom
        val spriteW = 42f * wMul * s
        val spriteH = 54f * hMul * s
        val dir = if (flip) -1f else 1f
        val sway = sin(time * (if (moving) 11f else 3.2f)) * (if (moving) 5f else 2f) * s

        // 1. Aura behind/around hero
        val auraIdx = ap.auraStyle.coerceIn(0, CoreData.AURA_STYLES.lastIndex)
        if (auraIdx > 0) {
            val auraCol = when (auraIdx) {
                1 -> Color.parseColor("#FF5722") // EMBER
                2 -> Color.parseColor("#67E8F9") // FROST
                3 -> Color.parseColor("#FFD94D") // GOLD
                4 -> Color.parseColor("#A855F7") // SHADOW
                5 -> Color.parseColor("#38BDF8") // SPARK
                else -> Color.parseColor("#4ADE80") // NATURE
            }
            val pulse = 0.5f + 0.5f * sin(time * 4.5f)
            strokePaint.color = Color.argb((80 + pulse * 95).toInt(), Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol))
            strokePaint.strokeWidth = 3f * s
            canvas.drawOval(
                cx - 24f * wMul * s - pulse * 4f * s,
                cy - 22f * hMul * s - pulse * 3f * s,
                cx + 24f * wMul * s + pulse * 4f * s,
                cy + 26f * hMul * s + pulse * 3f * s,
                strokePaint
            )
            fillPaint.color = Color.argb(190, Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol))
            for (i in 0 until 5) {
                val ang = time * (1.8f + i * 0.25f) + i * 1.25f
                val px = cx + cos(ang) * (20f + (i % 2) * 7f) * wMul * s
                val py = cy + sin(ang * 1.2f) * 20f * hMul * s - ((time * 18f + i * 11f) % 16f) * s * 0.4f
                canvas.drawRect(px - 2.2f * s, py - 2.2f * s, px + 2.2f * s, py + 2.2f * s, fillPaint)
            }
        }

        // 2. Cape / Wings / Scarf (behind hero)
        val capeCol = ap.effectiveCapeColor()
        val capeDark = GameMath.blendColor(capeCol, Color.BLACK, 0.34f)
        when (ap.capeStyle % CoreData.CAPE_STYLES.size) {
            1 -> { // SHORT
                fillPaint.color = capeCol
                canvas.drawRect(cx - dir * 18f * s + sway * 0.3f, cy - 4f * s, cx + dir * 2f * s, cy + 16f * hMul * s, fillPaint)
            }
            2 -> { // LONG
                fillPaint.color = capeDark
                canvas.drawRect(cx - dir * 21f * s + sway * 0.5f, cy - 6f * s, cx + dir * 4f * s, cy + 25f * hMul * s, fillPaint)
                fillPaint.color = capeCol
                canvas.drawRect(cx - dir * 18f * s + sway * 0.35f, cy - 6f * s, cx + dir * 4f * s, cy + 22f * hMul * s, fillPaint)
            }
            3 -> { // ROYAL (with gold trim)
                fillPaint.color = capeCol
                canvas.drawRect(cx - dir * 23f * s + sway * 0.45f, cy - 8f * s, cx + dir * 6f * s, cy + 26f * hMul * s, fillPaint)
                fillPaint.color = Color.parseColor("#FFD94D")
                canvas.drawRect(cx - dir * 23f * s + sway * 0.45f, cy + 22f * hMul * s, cx + dir * 6f * s, cy + 26f * hMul * s, fillPaint)
            }
            4 -> { // TATTERED
                fillPaint.color = capeDark
                canvas.drawRect(cx - dir * 19f * s + sway * 0.5f, cy - 4f * s, cx + dir * 2f * s, cy + 18f * hMul * s, fillPaint)
                canvas.drawRect(cx - dir * 22f * s + sway * 0.7f, cy + 16f * hMul * s, cx - dir * 14f * s + sway * 0.7f, cy + 25f * hMul * s, fillPaint)
                canvas.drawRect(cx - dir * 10f * s + sway * 0.7f, cy + 16f * hMul * s, cx - dir * 3f * s + sway * 0.7f, cy + 23f * hMul * s, fillPaint)
            }
            5 -> { // WINGS
                val flap = sin(time * 5.2f) * 4f * s
                fillPaint.color = capeCol
                canvas.drawRect(cx - 32f * wMul * s, cy - 16f * hMul * s - flap, cx - 10f * wMul * s, cy + 2f * s - flap * 0.4f, fillPaint)
                canvas.drawRect(cx - 26f * wMul * s, cy + 0f * s - flap * 0.3f, cx - 10f * wMul * s, cy + 11f * s, fillPaint)
                canvas.drawRect(cx + 10f * wMul * s, cy - 16f * hMul * s - flap, cx + 32f * wMul * s, cy + 2f * s - flap * 0.4f, fillPaint)
                canvas.drawRect(cx + 10f * wMul * s, cy + 0f * s - flap * 0.3f, cx + 26f * wMul * s, cy + 11f * s, fillPaint)
                fillPaint.color = capeDark
                canvas.drawRect(cx - 30f * wMul * s, cy - 16f * hMul * s - flap, cx - 26f * wMul * s, cy - 4f * s - flap, fillPaint)
                canvas.drawRect(cx + 26f * wMul * s, cy - 16f * hMul * s - flap, cx + 30f * wMul * s, cy - 4f * s - flap, fillPaint)
            }
            6 -> { // SCARF
                fillPaint.color = capeCol
                canvas.drawRect(cx - dir * 24f * s + sway * 0.6f, cy - 6f * s, cx + dir * 2f * s, cy + 1f * s, fillPaint)
                canvas.drawRect(cx - dir * 28f * s + sway * 0.9f, cy - 3f * s, cx - dir * 18f * s + sway * 0.6f, cy + 5f * s, fillPaint)
            }
        }

        // 3. Pixel-art Hero Sprite with all 12 custom channels
        val pal = if (hurtWhite) {
            mapOf('R' to Color.WHITE, 'H' to Color.WHITE, 'h' to Color.WHITE, 'S' to Color.WHITE, 'A' to Color.WHITE, 'a' to Color.parseColor("#FF99A5"), 'G' to Color.WHITE, 'D' to Color.WHITE)
        } else {
            ap.toSpritePalette()
        }
        drawSprite(canvas, "player", cx, cy, spriteW, spriteH, pal, flip)

        // 4. Hat / Headgear (10 crisp pixel-art styles)
        val hc = ap.effectiveHatColor()
        val hd = GameMath.blendColor(hc, Color.BLACK, 0.3f)
        val top = cy - spriteH * 0.48f
        when (ap.hat % CoreData.HAT_STYLES.size) {
            1 -> { // CAP
                fillPaint.color = hc
                canvas.drawRect(cx - 13f * wMul * s, top - 2f * s, cx + 13f * wMul * s, top + 6f * s, fillPaint)
                fillPaint.color = hd
                canvas.drawRect(cx + dir * 4f * s, top + 3f * s, cx + dir * 18f * s, top + 6f * s, fillPaint)
            }
            2 -> { // HOOD
                fillPaint.color = hd
                canvas.drawRect(cx - 15f * wMul * s, top - 4f * s, cx + 15f * wMul * s, top + 11f * s, fillPaint)
                fillPaint.color = hc
                canvas.drawRect(cx - 11f * wMul * s, top - 6f * s, cx + 11f * wMul * s, top + 4f * s, fillPaint)
            }
            3 -> { // CROWN
                fillPaint.color = hc
                canvas.drawRect(cx - 11f * wMul * s, top - 2f * s, cx + 11f * wMul * s, top + 5f * s, fillPaint)
                canvas.drawRect(cx - 11f * wMul * s, top - 8f * s, cx - 6f * wMul * s, top - 2f * s, fillPaint)
                canvas.drawRect(cx - 2.5f * s, top - 10f * s, cx + 2.5f * s, top - 2f * s, fillPaint)
                canvas.drawRect(cx + 6f * wMul * s, top - 8f * s, cx + 11f * wMul * s, top - 2f * s, fillPaint)
                fillPaint.color = Color.parseColor("#E23B3B")
                canvas.drawRect(cx - 2f * s, top + 0f * s, cx + 2f * s, top + 3f * s, fillPaint)
            }
            4 -> { // LEAF
                fillPaint.color = Color.parseColor("#57A85E")
                canvas.drawRect(cx - 4f * s, top - 8f * s, cx + 8f * s, top - 1f * s, fillPaint)
                fillPaint.color = Color.parseColor("#2F6E38")
                canvas.drawRect(cx - 1f * s, top - 2f * s, cx + 2f * s, top + 3f * s, fillPaint)
            }
            5 -> { // FLOWER
                fillPaint.color = hc
                canvas.drawRect(cx - 7f * s, top - 6f * s, cx + 7f * s, top + 4f * s, fillPaint)
                fillPaint.color = Color.parseColor("#FFD94D")
                canvas.drawRect(cx - 2.5f * s, top - 3f * s, cx + 2.5f * s, top + 1f * s, fillPaint)
            }
            6 -> { // WIZARD
                fillPaint.color = hd
                canvas.drawRect(cx - 18f * wMul * s, top + 2f * s, cx + 18f * wMul * s, top + 7f * s, fillPaint)
                fillPaint.color = hc
                canvas.drawRect(cx - 11f * wMul * s, top - 7f * s, cx + 11f * wMul * s, top + 3f * s, fillPaint)
                canvas.drawRect(cx - 7f * wMul * s, top - 15f * s, cx + 5f * wMul * s, top - 7f * s, fillPaint)
                canvas.drawRect(cx - 3f * s, top - 21f * s, cx + 3f * s, top - 15f * s, fillPaint)
                fillPaint.color = Color.parseColor("#FFD94D")
                canvas.drawRect(cx - 11f * wMul * s, top - 1f * s, cx + 11f * wMul * s, top + 2f * s, fillPaint)
            }
            7 -> { // HORNS
                fillPaint.color = hc
                canvas.drawRect(cx - 15f * wMul * s, top - 5f * s, cx - 8f * wMul * s, top + 6f * s, fillPaint)
                canvas.drawRect(cx - 19f * wMul * s, top - 12f * s, cx - 12f * wMul * s, top - 5f * s, fillPaint)
                canvas.drawRect(cx + 8f * wMul * s, top - 5f * s, cx + 15f * wMul * s, top + 6f * s, fillPaint)
                canvas.drawRect(cx + 12f * wMul * s, top - 12f * s, cx + 19f * wMul * s, top - 5f * s, fillPaint)
            }
            8 -> { // HALO
                val hover = sin(time * 4f) * 2f * s
                strokePaint.color = hc
                strokePaint.strokeWidth = 3f * s
                canvas.drawOval(cx - 14f * wMul * s, top - 14f * s + hover, cx + 14f * wMul * s, top - 5f * s + hover, strokePaint)
            }
            9 -> { // BANDANA
                fillPaint.color = hc
                canvas.drawRect(cx - 14f * wMul * s, top + 4f * s, cx + 14f * wMul * s, top + 10f * s, fillPaint)
                canvas.drawRect(cx - dir * 18f * s + sway * 0.5f, top + 6f * s, cx - dir * 12f * s, top + 14f * s, fillPaint)
            }
        }
    }

    private fun drawRain(canvas: Canvas, width: Float, height: Float, time: Float, storm: Boolean) {
        fillPaint.color = if (storm) Color.argb(115, 190, 230, 255) else Color.argb(80, 175, 220, 255)
        val count = if (storm) 58 else 32
        for (i in 0 until count) {
            val rx = ((i * 97f + time * 190f) % (width + 80f)) - 40f
            val ry = ((i * 151f + time * 520f) % (height + 80f)) - 40f
            canvas.drawRect(rx, ry, rx + 2f, ry + 16f, fillPaint)
        }
    }

    private fun drawShadow(canvas: Canvas, sx: Float, sy: Float, rx: Float) {
        fillPaint.color = Color.argb(72, 0, 0, 0)
        canvas.drawOval(sx - rx, sy - rx * 0.32f, sx + rx, sy + rx * 0.32f, fillPaint)
    }

    private fun drawSprite(
        canvas: Canvas,
        name: String,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        pal: Map<Char, Int>? = null,
        flip: Boolean = false
    ) {
        val bmp: Bitmap = SpritePack.getAndroidBitmap(name, pal) ?: return
        if (flip) {
            canvas.save()
            canvas.scale(-1f, 1f, cx, cy)
            dstRect.set(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)
            canvas.drawBitmap(bmp, null, dstRect, spritePaint)
            canvas.restore()
        } else {
            dstRect.set(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)
            canvas.drawBitmap(bmp, null, dstRect, spritePaint)
        }
    }

    private fun drawEdgeArrows(canvas: Canvas, engine: GameEngine, w: Float, h: Float) {
        val s = engine.state
        fun drawDir(tx: Float, ty: Float, col: Int, label: String) {
            val dx = tx - s.x
            val dy = ty - s.y
            val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (dist < 420f) return
            val ang = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat()
            val rx = (w * 0.5f - 64f).coerceAtLeast(80f)
            val ry = (h * 0.5f - 78f).coerceAtLeast(70f)
            val ex = w * 0.5f + cos(ang) * rx * 0.72f
            val ey = h * 0.5f + sin(ang) * ry * 0.72f
            fillPaint.color = Color.argb(210, 5, 7, 15)
            canvas.drawRect(ex - 26f, ey - 10f, ex + 26f, ey + 10f, fillPaint)
            fillPaint.color = col
            canvas.drawCircle(ex - 16f, ey, 4f, fillPaint)
            drawLabel(canvas, "$label ${(dist / GameMath.DIST_SCALE).toInt()}m", ex + 4f, ey + 3f, col, 8.5f)
        }
        if (s.dim == "overworld") drawDir(0f, 0f, Color.parseColor("#FFD94D"), "CAMP")
        if (s.hasTreasure) drawDir(s.treasureX, s.treasureY, Color.parseColor("#FF8A3D"), "X")
        engine.boss?.let { if (!it.dead) drawDir(it.x, it.y, Color.parseColor("#F87171"), "BOSS") }
        engine.peerAvatar?.let { peer ->
            if (peer.dim == s.dim && System.currentTimeMillis() - peer.lastSeenMs < 15_000L) {
                val pCol = if (peer.downed) Color.parseColor("#FF6B6B") else if (engine.pvpEnabled) Color.parseColor("#FF5C72") else Color.parseColor("#67E8F9")
                drawDir(peer.x, peer.y, pCol, if (peer.downed) "REV!" else if (engine.pvpEnabled) "FOE" else "ALLY")
            }
        }
        if (engine.btPingUntilMs > System.currentTimeMillis() && engine.btPingDim == s.dim) {
            drawDir(engine.btPingX, engine.btPingY, Color.parseColor("#FFD94D"), "PING")
        }
    }

    /** Pixel-art live minimap mirroring Tiderealms drawMinimap() */
    fun renderMinimap(canvas: Canvas, engine: GameEngine, w: Float, h: Float, range: Float) {
        renderMapRegion(canvas, engine, w, h, engine.state.x, engine.state.y, range, cellPx = 8f, isBig = false)
    }

    /** Full pannable/zoomable Big World Map renderer */
    fun renderBigMap(canvas: Canvas, engine: GameEngine, w: Float, h: Float, panX: Float, panY: Float, range: Float) {
        renderMapRegion(canvas, engine, w, h, panX, panY, range, cellPx = 10f, isBig = true)
    }

    private fun renderMapRegion(
        canvas: Canvas,
        engine: GameEngine,
        w: Float,
        h: Float,
        centerX: Float,
        centerY: Float,
        range: Float,
        cellPx: Float,
        isBig: Boolean
    ) {
        val s = engine.state
        val cx = w * 0.5f
        val cy = h * 0.5f
        val baseScale = minOf(w, h) / range
        var gy = 0f
        while (gy < h) {
            var gx = 0f
            while (gx < w) {
                val wx = centerX + (gx - cx) / baseScale
                val wy = centerY + (gy - cy) / baseScale
                val b = WorldGen.biomeAt(wx, wy, s.seed, s.dim)
                val chx = floor(wx / GameMath.CHUNK).toInt()
                val chy = floor(wy / GameMath.CHUNK).toInt()
                val seen = !isBig || s.seenChunks.contains("${s.dim}:$chx:$chy") || kotlin.math.hypot(wx.toDouble(), wy.toDouble()) < 520.0
                fillPaint.color = if (seen) b.ground else GameMath.blendColor(b.ground, Color.parseColor("#0A0F1D"), 0.55f)
                canvas.drawRect(gx, gy, gx + cellPx + 1f, gy + cellPx + 1f, fillPaint)
                gx += cellPx
            }
            gy += cellPx
        }
        fun toMap(wx: Float, wy: Float): Pair<Float, Float> =
            (cx + (wx - centerX) * baseScale) to (cy + (wy - centerY) * baseScale)

        // Camp icon
        val campPt = toMap(0f, 0f)
        if (campPt.first in -10f..(w + 10f) && campPt.second in -10f..(h + 10f)) {
            drawSprite(canvas, "tent", campPt.first, campPt.second, if (isBig) 22f else 15f, if (isBig) 18f else 12f)
        }
        // Structures & Warp Pads
        for (st in s.structures) {
            if (st.dim != s.dim) continue
            val pt = toMap(st.x, st.y)
            if (pt.first !in 0f..w || pt.second !in 0f..h) continue
            fillPaint.color = if (st.type == "warppad") Color.parseColor("#67E8F9") else Color.parseColor("#E8DCC3")
            val r = if (isBig) 4f else 2.5f
            canvas.drawRect(pt.first - r, pt.second - r, pt.first + r, pt.second + r, fillPaint)
        }
        // Buried Treasure X
        if (s.hasTreasure) {
            val tp = toMap(s.treasureX, s.treasureY)
            if (tp.first in 4f..(w - 4f) && tp.second in 4f..(h - 4f)) {
                drawLabel(canvas, "X", tp.first, tp.second + 4f, Color.parseColor("#FFD94D"), if (isBig) 16f else 11f)
            }
        }
        // Rare ore nodes on minimap
        for (n in engine.visibleNodes) {
            if (engine.time < n.deadUntil || (n.kind != "ore" && n.kind != "crystal")) continue
            val pt = toMap(n.x, n.y)
            if (pt.first !in 3f..(w - 3f) || pt.second !in 3f..(h - 3f)) continue
            fillPaint.color = CoreData.TIER_COLORS[n.tier.coerceIn(0, CoreData.TIER_COLORS.lastIndex)].first
            canvas.drawRect(pt.first - 2f, pt.second - 2f, pt.first + 2f, pt.second + 2f, fillPaint)
        }
        // Boss icon
        engine.boss?.let { b ->
            if (!b.dead) {
                val bp = toMap(b.x, b.y)
                val bx = bp.first.coerceIn(10f, w - 10f)
                val by = bp.second.coerceIn(10f, h - 10f)
                drawSprite(canvas, CoreData.BOSS_SPRITE_PLANS[b.sprIdx % 4], bx, by, if (isBig) 22f else 15f, if (isBig) 22f else 15f, b.pal)
            }
        }
        // Bluetooth peer icon
        engine.peerAvatar?.let { peer ->
            if (peer.dim == s.dim && System.currentTimeMillis() - peer.lastSeenMs < 15_000L) {
                val pp = toMap(peer.x, peer.y)
                fillPaint.color = if (peer.downed || engine.pvpEnabled) Color.parseColor("#FF5C72") else Color.parseColor("#67E8F9")
                canvas.drawRect(pp.first - 4.5f, pp.second - 4.5f, pp.first + 4.5f, pp.second + 4.5f, fillPaint)
            }
        }
        // Active Bluetooth ping marker on map
        if (engine.btPingUntilMs > System.currentTimeMillis() && engine.btPingDim == s.dim) {
            val pt = toMap(engine.btPingX, engine.btPingY)
            strokePaint.color = Color.parseColor("#FFD94D")
            strokePaint.strokeWidth = 2f
            canvas.drawCircle(pt.first, pt.second, 6f + sin(engine.time * 8f) * 2f, strokePaint)
        }
        // Player facing golden pixel arrow
        val me = toMap(s.x, s.y)
        canvas.save()
        canvas.translate(me.first, me.second)
        canvas.rotate((Math.toDegrees(s.face.toDouble()) + 90.0).toFloat())
        fillPaint.color = Color.parseColor("#FFD94D")
        canvas.drawRect(-2f, -7f, 2f, -2f, fillPaint)
        canvas.drawRect(-4f, -2f, 4f, 2f, fillPaint)
        canvas.drawRect(-6f, 2f, 6f, 5f, fillPaint)
        canvas.restore()
    }

    private fun drawLabel(canvas: Canvas, text: String, x: Float, y: Float, color: Int, size: Float) {
        textPaint.textSize = size
        textPaint.color = Color.argb(200, 0, 0, 0)
        canvas.drawText(text, x + 1f, y + 1f, textPaint)
        textPaint.color = color
        canvas.drawText(text, x, y, textPaint)
    }
}
