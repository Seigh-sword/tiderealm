package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.HudSnapshot
import com.example.TiderViewModel
import com.example.game.CoreData
import com.example.game.GameMath
import com.example.game.GameRenderer
import com.example.game.SettingsState
import com.example.game.ToolMode
import com.example.ui.components.PixelBar
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelIconButton
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelSpriteIcon
import com.example.ui.components.PixelText
import com.example.ui.components.pixelFrame
import com.example.ui.theme.LocalTiderPalette
import kotlinx.coroutines.delay
import kotlin.math.hypot

@Composable
fun GameScreen(
    vm: TiderViewModel,
    hud: HudSnapshot,
    settings: SettingsState,
    toast: Pair<String, Boolean>?,
    panelOpen: Boolean,
    panelTab: Int,
    uiVersion: Int,
    onMenu: () -> Unit,
    onSettings: () -> Unit,
    onMultiplayer: () -> Unit,
    onStudio: () -> Unit
) {
    val mapOpen by vm.mapOpen.collectAsState()
    BackHandler {
        when {
            hud.photoMode -> vm.togglePhoto()
            mapOpen -> vm.closeBigMap()
            panelOpen -> vm.closePanel()
            else -> onMenu()
        }
    }

    val p = LocalTiderPalette.current
    val renderer = remember { GameRenderer() }
    var frameTick by remember { mutableLongStateOf(0L) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var joyX by remember { mutableFloatStateOf(0f) }
    var joyY by remember { mutableFloatStateOf(0f) }
    var coopMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(settings.fpsMode, panelOpen, mapOpen, hud.paused) {
        var lastNs = 0L
        var accumNs = 0L
        var fpsFrames = 0
        var fpsClockNs = 0L
        var hudTimer = 0f
        while (true) {
            withFrameNanos { now ->
                if (lastNs == 0L) {
                    lastNs = now; fpsClockNs = now; return@withFrameNanos
                }
                val dtNs = now - lastNs
                lastNs = now
                accumNs += dtNs
                val minFrameNs = 1_000_000_000L / settings.fpsMode.targetFps
                if (accumNs < minFrameNs) return@withFrameNanos

                val dt = (accumNs / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                accumNs = 0L

                if (!panelOpen && !mapOpen && !hud.paused && vm.activeDialog.value == null) {
                    vm.engine.step(dt)
                    hudTimer += dt
                    if (hudTimer >= 0.14f) {
                        hudTimer = 0f
                        vm.onFrameAdvanced()
                    }
                }
                fpsFrames++
                if (now - fpsClockNs >= 1_000_000_000L) {
                    vm.engine.fps = fpsFrames
                    fpsFrames = 0
                    fpsClockNs = now
                }
                frameTick = now
            }
        }
    }

    LaunchedEffect(toast) {
        if (toast != null) { delay(2400L); vm.clearToast() }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Real-time Pixel-Art World Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(hud.photoMode) {
                    detectTapGestures { pos ->
                        if (hud.photoMode) { vm.togglePhoto(); return@detectTapGestures }
                        val wx = vm.engine.camX - canvasSize.width * 0.5f + pos.x
                        val wy = vm.engine.camY - canvasSize.height * 0.5f + pos.y
                        vm.engine.setTapWorldPoint(wx, wy)
                    }
                }
        ) {
            val _t = frameTick
            renderer.render(drawContext.canvas.nativeCanvas, vm.engine, size.width, size.height)
        }

        // Photo mode hides all HUD chrome
        if (!hud.photoMode) {
            // === TOP HUD ROW (Landscape) ===
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Top-left compact pixel status panel
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    PixelPanel(
                        fill = Color(0xD90D1629),
                        border = if (hud.bloodMoon) Color(0xFFE83A4A) else PixelInk,
                        borderWidth = 2.dp,
                        shadowOffset = 2.dp,
                        contentPadding = PaddingValues(6.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                PixelText("LV ${hud.level}", color = p.gold, size = 8.sp)
                                PixelSpriteIcon("coin", size = 12.dp)
                                PixelText(GameMath.fmt(hud.gold), color = Color(0xFFFFE9A8), size = 7.5.sp)
                                PixelSpriteIcon("gem", size = 12.dp)
                                PixelText("${hud.gems}", color = p.secondary, size = 7.5.sp)
                                if (settings.showFps) PixelText("${hud.fps}F", color = p.good, size = 6.5.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                PixelBar(
                                    fraction = hud.hp / hud.maxHp.coerceAtLeast(1f),
                                    fillColor = Color(0xFFE23B4A),
                                    label = "${hud.hp.toInt()}/${hud.maxHp.toInt()}",
                                    height = 12.dp,
                                    labelSize = 6.sp,
                                    modifier = Modifier.width(108.dp)
                                )
                                PixelBar(
                                    fraction = hud.xp.toFloat() / hud.xpNext.coerceAtLeast(1L).toFloat(),
                                    fillColor = Color(0xFF3FD2E6),
                                    label = "XP",
                                    height = 12.dp,
                                    labelSize = 5.5.sp,
                                    modifier = Modifier.width(56.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                PixelBar(hud.hunger / 100f, Color(0xFF57A85E), label = "F", height = 10.dp, labelSize = 5.5.sp, modifier = Modifier.width(52.dp))
                                PixelBar(hud.thirst / 100f, Color(0xFF3B93D9), label = "W", height = 10.dp, labelSize = 5.5.sp, modifier = Modifier.width(52.dp))
                                if (settings.showTemp) {
                                    PixelText("${hud.tempC.toInt()}C", color = if (hud.waterCold) Color(0xFF67E8F9) else p.text, size = 6.sp)
                                }
                                if (hud.points > 0) {
                                    PixelChip("+${hud.points}PT", color = p.gold, fontSize = 5.5.sp, modifier = Modifier.clickable { vm.openPanel(0) })
                                }
                            }
                            PixelText(
                                "${hud.biomeName.take(15).uppercase()} · D${hud.depth} ${hud.meters}m · ${hud.season.take(3)} D${hud.dayCount}${if (hud.bloodMoon) " · BLOOD!" else ""}",
                                color = if (hud.bloodMoon) Color(0xFFFF8A9A) else p.textMuted,
                                size = 5.5.sp,
                                maxLines = 1
                            )
                        }
                    }

                    // Clickable Golden Guide / Quest Tracker Chip
                    if (hud.guideLabel.isNotEmpty()) {
                        PixelChip(
                            text = hud.guideLabel,
                            color = p.gold,
                            fill = Color(0xD91A180D),
                            sprite = "scroll",
                            fontSize = 6.sp,
                            modifier = Modifier.clickable { vm.openPanel(2) }
                        )
                    }
                    if (hud.festival != null) {
                        PixelChip(hud.festival, color = Color(0xFFFFA8E2), fill = Color(0xCC29122A), sprite = "star", fontSize = 6.sp)
                    }
                    // Live Bluetooth Multiplayer HUD Pill (tap for Quick Co-op Actions!)
                    if (hud.btConnected) {
                        val allyCol = when {
                            hud.btPeerDowned -> Color(0xFFFF6B6B)
                            hud.btPvp -> Color(0xFFFF5C72)
                            else -> Color(0xFF67E8F9)
                        }
                        PixelPanel(
                            fill = Color(0xDD10182E),
                            border = allyCol,
                            borderWidth = 2.dp,
                            shadowOffset = 2.dp,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.clickable { coopMenuOpen = !coopMenuOpen }.testTag("bt_hud_pill")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PixelSpriteIcon(if (hud.btPvp) "sword" else "crown", size = 12.dp)
                                    PixelText(
                                        "${hud.btPeerName.take(8).uppercase()} ${hud.btPeerDist}m",
                                        color = allyCol,
                                        size = 5.5.sp
                                    )
                                    if (hud.btRttMs >= 0) PixelText("${hud.btRttMs}ms", color = p.good, size = 5.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PixelBar(
                                        fraction = if (hud.btPeerDowned) 0f else hud.btPeerHpFrac,
                                        fillColor = allyCol,
                                        label = if (hud.btPeerDowned) "DOWN!" else hud.btModeLabel,
                                        height = 9.dp,
                                        labelSize = 4.8.sp,
                                        modifier = Modifier.width(82.dp)
                                    )
                                    if (hud.btPvp) PixelText("PVP", color = Color(0xFFFF5C72), size = 5.sp)
                                    if (hud.btFf) PixelText("FF", color = Color(0xFFFFB86B), size = 5.sp)
                                    if (hud.btScoreText.isNotEmpty()) PixelText(hud.btScoreText, color = p.gold, size = 5.5.sp)
                                }
                            }
                        }
                    }
                }

                // Top-Center: Active Boss HP Bar / Arena Mode Banner / Toast
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                ) {
                    if (hud.bossName != null) {
                        PixelPanel(
                            fill = Color(0xEE220810),
                            border = Color(0xFFE83A4A),
                            borderWidth = 2.dp,
                            contentPadding = PaddingValues(6.dp),
                            modifier = Modifier.fillMaxWidth(0.85f)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                PixelText("#${hud.bossNum} ${hud.bossName.split(" ").take(2).joinToString(" ")}", color = p.gold, size = 7.sp, maxLines = 1)
                                PixelBar(
                                    fraction = hud.bossHp / hud.bossMaxHp.coerceAtLeast(1f),
                                    fillColor = Color(0xFFE83A4A),
                                    label = "${hud.bossHp.toInt()}/${hud.bossMaxHp.toInt()}",
                                    height = 12.dp,
                                    labelSize = 6.sp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else if (hud.arenaLabel != null) {
                        PixelChip(
                            text = "${hud.arenaLabel}  [EXIT]",
                            color = p.primary,
                            fill = Color(0xDD101C36),
                            sprite = "sword",
                            fontSize = 7.sp,
                            modifier = Modifier.clickable { vm.stopArena() }
                        )
                    }

                    if (toast != null) {
                        PixelPanel(
                            fill = if (toast.second) Color(0xEE0F291A) else Color(0xEE2E1019),
                            border = if (toast.second) p.good else p.danger,
                            borderWidth = 2.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            PixelText(toast.first, color = Color.White, size = 6.5.sp, maxLines = 2)
                        }
                    }
                }

                // Top-right: Icon Bar + Clickable Live Pixel Minimap
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Top) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PixelIconButton(
                                sprite = if (hud.paused) "play" else "pause",
                                contentDescription = "Pause",
                                onClick = { vm.togglePause() },
                                size = 48.dp,
                                iconSize = 18.dp
                            )
                            PixelIconButton(
                                sprite = if (settings.sound) "speaker" else "speakerOff",
                                contentDescription = "Sound",
                                onClick = { vm.toggleSoundQuick() },
                                size = 48.dp,
                                iconSize = 18.dp
                            )
                            PixelIconButton(
                                sprite = "map",
                                contentDescription = "World map",
                                onClick = { vm.openBigMap() },
                                size = 48.dp,
                                iconSize = 18.dp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PixelIconButton(
                                sprite = "crown",
                                contentDescription = "Co-op",
                                onClick = onMultiplayer,
                                fill = Color(0xCC291B45),
                                size = 48.dp,
                                iconSize = 18.dp
                            )
                            PixelIconButton(
                                sprite = "hammer",
                                contentDescription = "Settings",
                                onClick = onSettings,
                                size = 48.dp,
                                iconSize = 18.dp
                            )
                            PixelIconButton(
                                sprite = "house",
                                contentDescription = "Main menu",
                                onClick = onMenu,
                                size = 48.dp,
                                iconSize = 18.dp
                            )
                        }
                    }

                    // Live clickable pixel Minimap
                    Box(
                        modifier = Modifier
                            .size(98.dp)
                            .pixelFrame(fill = Color(0xFF0A0F1D), border = p.gold, borderWidth = 2.dp, shadowOffset = 2.dp)
                            .padding(2.dp)
                            .clickable { vm.cycleMinimap() }
                            .testTag("minimap")
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val _t = frameTick
                            renderer.renderMinimap(drawContext.canvas.nativeCanvas, vm.engine, size.width, size.height, hud.mmRange)
                        }
                        PixelText("${hud.mmRange.toInt()}m", color = p.gold, size = 5.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp))
                    }
                }
            }

            // === BOTTOM CONTROLS ROW (Landscape Ergonomic Layout) ===
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Bottom-left: Retro Square-Beveled Pixel Joystick
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .pixelFrame(fill = Color(0x770D1629), border = Color(0xAA67E8F9), borderWidth = 2.dp, shadowOffset = 0.dp, showShadow = false)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { joyX = 0f; joyY = 0f; vm.engine.moveDx = 0f; vm.engine.moveDy = 0f },
                                onDragCancel = { joyX = 0f; joyY = 0f; vm.engine.moveDx = 0f; vm.engine.moveDy = 0f },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val maxR = 38f
                                    val nx = joyX + dragAmount.x * 0.45f
                                    val ny = joyY + dragAmount.y * 0.45f
                                    val d = hypot(nx.toDouble(), ny.toDouble()).toFloat()
                                    if (d > maxR) { joyX = nx / d * maxR; joyY = ny / d * maxR } else { joyX = nx; joyY = ny }
                                    vm.engine.moveDx = joyX / maxR
                                    vm.engine.moveDy = joyY / maxR
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width * 0.5f + joyX * 1.3f
                        val cy = size.height * 0.5f + joyY * 1.3f
                        val knob = 28.dp.toPx()
                        drawRect(Color(0xFF05070F), topLeft = Offset(cx - knob * 0.5f - 2f, cy - knob * 0.5f - 2f), size = Size(knob + 4f, knob + 4f))
                        drawRect(Color(0xCC67E8F9), topLeft = Offset(cx - knob * 0.5f, cy - knob * 0.5f), size = Size(knob, knob))
                        drawRect(Color(0x66FFFFFF), topLeft = Offset(cx - knob * 0.5f, cy - knob * 0.5f), size = Size(knob, 6f))
                    }
                }

                // Bottom-center: Compact 2-row Tool Strip + 5 Direct Tabs
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    // Row 1: Tool Switcher with REAL SPRITE ICONS + AUTO + Block Chip
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        ToolMode.entries.forEach { mode ->
                            val sel = hud.toolMode == mode
                            PixelButton(
                                text = "",
                                sprite = mode.sprite,
                                spriteSize = 20.dp,
                                fill = if (sel) p.gold else Color(0xCC121C33),
                                border = if (sel) Color.White else PixelInk,
                                minHeight = 48.dp,
                                onClick = { vm.setTool(mode) },
                                modifier = Modifier.width(50.dp)
                            )
                        }
                        PixelButton(
                            text = if (hud.auto) "AUTO*" else "AUTO",
                            fill = if (hud.auto) Color(0xFF1F6E4A) else Color(0xCC121C33),
                            fontSize = 6.sp,
                            minHeight = 48.dp,
                            onClick = { vm.toggleAuto() },
                            modifier = Modifier.width(66.dp).testTag("auto_button")
                        )
                        val blkColor = Color(CoreData.BLOCK_COLORS[hud.selBlock] ?: android.graphics.Color.GRAY)
                        PixelButton(
                            text = "${hud.selBlock.removePrefix("block").take(3).uppercase()}:${hud.blockCount}",
                            fill = blkColor.copy(alpha = 0.72f),
                            fontSize = 5.5.sp,
                            minHeight = 48.dp,
                            onClick = { vm.cycleBlock() },
                            modifier = Modifier.width(72.dp)
                        )
                    }
                    // Row 2: 5 Direct Pixel Tab Buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PixelButton("BAG", sprite = "bag", spriteSize = 13.dp, fill = Color(0xDD1A2847), fontSize = 6.sp, minHeight = 44.dp, badge = hud.badgeBag, onClick = { vm.openPanel(0) }, modifier = Modifier.width(66.dp).testTag("tab_bag"))
                        PixelButton("FORGE", sprite = "hammer", spriteSize = 13.dp, fill = Color(0xDD3A2520), fontSize = 6.sp, minHeight = 44.dp, badge = hud.badgeForge, onClick = { vm.openPanel(1) }, modifier = Modifier.width(72.dp).testTag("tab_forge"))
                        PixelButton("QUEST", sprite = "scroll", spriteSize = 13.dp, fill = Color(0xDD213040), fontSize = 6.sp, minHeight = 44.dp, badge = hud.badgeQuest, onClick = { vm.openPanel(2) }, modifier = Modifier.width(72.dp).testTag("tab_quest"))
                        PixelButton("BOSS", sprite = "skull", spriteSize = 13.dp, fill = Color(0xDD3D1B2A), fontSize = 6.sp, minHeight = 44.dp, badge = hud.badgeBoss, onClick = { vm.openPanel(3) }, modifier = Modifier.width(68.dp).testTag("tab_boss"))
                        PixelButton("LIFE", sprite = "heart", spriteSize = 13.dp, fill = Color(0xDD1D382B), fontSize = 6.sp, minHeight = 44.dp, onClick = { vm.openPanel(4) }, modifier = Modifier.width(66.dp).testTag("tab_life"))
                    }
                }

                // Bottom-right: TAME, DASH, POTION & Big Golden Hold ACTION Button
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (hud.tamableNear) {
                            PixelButton(
                                text = "TAME",
                                sprite = "heart",
                                spriteSize = 13.dp,
                                fill = Color(0xFFD63E6C),
                                fontSize = 6.5.sp,
                                minHeight = 48.dp,
                                onClick = { vm.tameNearest() },
                                modifier = Modifier.width(78.dp)
                            )
                        }
                        PixelButton(
                            text = "DASH",
                            sprite = "arrows",
                            spriteSize = 14.dp,
                            fill = if (hud.dashReady) Color(0xDD164E63) else Color(0xAA1F2937),
                            fontSize = 6.sp,
                            minHeight = 48.dp,
                            onClick = { vm.triggerDash() },
                            modifier = Modifier.width(74.dp).testTag("dash_button")
                        )
                        PixelButton(
                            text = "${hud.potions}",
                            sprite = "potion",
                            spriteSize = 16.dp,
                            fill = if (hud.potions > 0) Color(0xDD5A1A28) else Color(0xAA262028),
                            fontSize = 7.sp,
                            minHeight = 48.dp,
                            onClick = { vm.usePotion() },
                            modifier = Modifier.width(66.dp)
                        )
                    }

                    // Chunky Hold Action Pixel Pad
                    Box(
                        modifier = Modifier
                            .size(width = 138.dp, height = 58.dp)
                            .pixelFrame(fill = p.gold, border = PixelInk, borderWidth = 3.dp, shadowOffset = 3.dp)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        vm.engine.actionHeld = true
                                        vm.engine.triggerActionOnce()
                                        tryAwaitRelease()
                                        vm.engine.actionHeld = false
                                    }
                                )
                            }
                            .testTag("action_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelSpriteIcon(hud.toolMode.sprite, size = 24.dp)
                            PixelText(
                                text = when (hud.toolMode) {
                                    ToolMode.SWORD -> "FIGHT"
                                    ToolMode.PICK -> "MINE"
                                    ToolMode.HAND -> "BUILD"
                                    ToolMode.HOE -> "HOE"
                                },
                                color = PixelInk,
                                size = 9.5.sp,
                                shadow = false
                            )
                        }
                    }
                }
            }
        }

        // In-Game Quick Bluetooth Actions Popover
        if (coopMenuOpen && hud.btConnected && !panelOpen && !mapOpen) {
            PixelPanel(
                fill = Color(0xEE10192E),
                border = if (hud.btPvp) Color(0xFFFF5C72) else p.primary,
                borderWidth = 2.5.dp,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(340.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        PixelText("CO-OP · ${hud.btPeerName.take(10).uppercase()}", color = p.gold, size = 8.sp)
                        PixelButton("X", fill = Color(0xFF4A202D), fontSize = 6.5.sp, minHeight = 48.dp, onClick = { coopMenuOpen = false }, modifier = Modifier.width(48.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        PixelButton(if (hud.btPeerDowned) "REVIVE!" else "HEAL", sprite = "heart", fill = Color(0xFF1F6E4A), fontSize = 6.sp, minHeight = 48.dp, onClick = { vm.sendBtHealPulse(); coopMenuOpen = false }, modifier = Modifier.weight(1f))
                        PixelButton("PING", sprite = "star", fill = Color(0xFF3E4D75), fontSize = 6.sp, minHeight = 48.dp, onClick = { vm.sendBtPingHere(); coopMenuOpen = false }, modifier = Modifier.weight(1f))
                        PixelButton("WARP", sprite = "warppad", fill = Color(0xFF1E5D7A), fontSize = 6.sp, minHeight = 48.dp, onClick = { vm.warpToBtPeer(); coopMenuOpen = false }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        PixelButton(if (hud.btPvp) "PVP:ON" else "PVP:OFF", sprite = "sword", fill = if (hud.btPvp) Color(0xFFB4233C) else Color(0xFF213050), fontSize = 6.sp, minHeight = 48.dp, onClick = { vm.updateBtRules { it.copy(pvpEnabled = !it.pvpEnabled) } }, modifier = Modifier.weight(1f))
                        PixelButton(if (hud.btFf) "FF:ON" else "FF:OFF", sprite = "fire1", fill = if (hud.btFf) Color(0xFFD97706) else Color(0xFF213050), fontSize = 6.sp, minHeight = 48.dp, onClick = { vm.updateBtRules { it.copy(friendlyFire = !it.friendlyFire) } }, modifier = Modifier.weight(1f))
                        PixelButton("50G", sprite = "coin", fill = Color(0xFF5C471B), fontSize = 6.sp, minHeight = 48.dp, onClick = { vm.sendBtGift("gold", "gold", 50); coopMenuOpen = false }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("GG!", "HELP!", "BOSS!").forEach { em ->
                            PixelButton(em, fill = Color(0xFF2B3F6B), fontSize = 6.sp, minHeight = 48.dp, onClick = { vm.sendBtEmote(em); coopMenuOpen = false }, modifier = Modifier.weight(1f))
                        }
                        PixelButton("LOBBY", fill = Color(0xFF3E2961), fontSize = 5.5.sp, minHeight = 48.dp, onClick = { coopMenuOpen = false; onMultiplayer() }, modifier = Modifier.weight(1.1f))
                    }
                }
            }
        }

        // Local Player Downed (Waiting for Ally Revive)
        if (hud.localDowned && !panelOpen && !mapOpen) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0x88320A12)),
                contentAlignment = Alignment.Center
            ) {
                PixelPanel(fill = Color(0xEE220810), border = Color(0xFFFF5C72), borderWidth = 3.dp, contentPadding = PaddingValues(16.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelText("DOWNED! ${hud.localDownedSec}s", color = Color(0xFFFF6B6B), size = 14.sp)
                        PixelText("Waiting for ${hud.btPeerName.ifBlank { "ally" }} to revive you...", color = p.text, size = 7.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelButton("PING HELP", sprite = "star", fill = p.gold, textColor = PixelInk, fontSize = 7.sp, minHeight = 48.dp, onClick = { vm.sendBtPingHere("REVIVE!") }, modifier = Modifier.width(128.dp))
                            PixelButton("CAMP", sprite = "tent", fill = Color(0xFF4A202D), fontSize = 7.sp, minHeight = 48.dp, onClick = { vm.respawnFromDowned() }, modifier = Modifier.width(104.dp))
                        }
                    }
                }
            }
        }

        // Pause Banner Overlay
        if (hud.paused && !panelOpen && !mapOpen) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0x9905070F)).clickable { vm.togglePause() },
                contentAlignment = Alignment.Center
            ) {
                PixelPanel(fill = p.surface, border = p.gold, borderWidth = 3.dp, contentPadding = PaddingValues(18.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PixelText("PAUSED", color = p.gold, size = 16.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PixelButton("RESUME", sprite = "play", fill = p.good, textColor = PixelInk, onClick = { vm.togglePause() }, modifier = Modifier.width(114.dp))
                            PixelButton("HERO", sprite = "player", fill = p.primary, textColor = PixelInk, onClick = onStudio, modifier = Modifier.width(100.dp))
                            PixelButton("PHOTO", sprite = "star", fill = Color(0xFF3E2961), onClick = { vm.togglePause(); vm.togglePhoto() }, modifier = Modifier.width(104.dp))
                            PixelButton("MENU", sprite = "house", fill = Color(0xFF21365F), onClick = onMenu, modifier = Modifier.width(96.dp))
                        }
                    }
                }
            }
        }

        if (mapOpen) {
            BigMapOverlay(engine = vm.engine, renderer = renderer, onClose = { vm.closeBigMap() })
        }

        if (panelOpen) {
            GamePanelOverlay(
                vm = vm,
                selectedTab = panelTab,
                uiVersion = uiVersion,
                onSelectTab = { vm.openPanel(it) },
                onClose = { vm.closePanel() }
            )
        }
    }
}
