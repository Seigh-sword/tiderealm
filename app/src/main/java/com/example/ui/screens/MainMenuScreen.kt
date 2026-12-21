package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.HudSnapshot
import com.example.R
import com.example.game.Appearance
import com.example.game.CoreData
import com.example.game.GameMath
import com.example.game.GameRenderer
import com.example.game.WorldMeta
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelSpriteIcon
import com.example.ui.components.PixelText
import com.example.ui.components.pixelFrame
import com.example.ui.theme.LocalTiderPalette
import com.example.ui.theme.PixelFont

@Composable
fun MainMenuScreen(
    hud: HudSnapshot,
    appearance: Appearance,
    onContinue: () -> Unit,
    onWorlds: () -> Unit,
    onMultiplayer: () -> Unit,
    onSettings: () -> Unit,
    onStudio: () -> Unit,
    onLauncher: () -> Unit = {},
    onAppearanceChange: (outfit: Int, skin: Int, hat: Int) -> Unit
) {
    BackHandler(onBack = onLauncher)
    val p = LocalTiderPalette.current
    val renderer = remember { GameRenderer() }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF070C18))) {
        Image(
            painter = painterResource(R.drawable.img_keyart),
            contentDescription = "Tiderealms harbor artwork",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            alpha = 0.72f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xDD070C18), Color(0x88070C18), Color(0xCC070C18))
                    )
                )
        )

        // Landscape 2-column layout
        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Title + Hero preview + World info + Appearance customizer
            Column(
                modifier = Modifier.weight(1.1f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PixelText("TIDEREALMS", color = p.gold, size = 22.sp)
                    PixelChip(
                        text = "OFFLINE PIXEL RPG · 123 BIOMES · 150 BOSSES",
                        color = p.primary,
                        fill = Color(0xDD0B1325),
                        fontSize = 6.5.sp
                    )
                }

                // Hero preview card
                PixelPanel(
                    fill = Color(0xDD111B30),
                    border = p.gold,
                    borderWidth = 3.dp,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .pixelFrame(fill = Color(0xFF0A1120), border = PixelInk, shadowOffset = 0.dp, showShadow = false)
                                .clickable { onStudio() },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                renderer.drawHeroVisual(
                                    drawContext.canvas.nativeCanvas,
                                    appearance,
                                    size.width * 0.5f,
                                    size.height * 0.58f,
                                    zoom = 1.15f,
                                    time = 0f,
                                    flip = false
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                            PixelText(
                                appearance.heroName.ifBlank { hud.worldName }.uppercase(),
                                color = p.gold,
                                size = 10.sp,
                                maxLines = 1
                            )
                            PixelText("LV ${hud.level} · DEPTH ${hud.depth}", color = p.text, size = 8.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PixelChip("${GameMath.fmt(hud.gold)}g", color = p.gold, sprite = "coin", fontSize = 6.5.sp)
                                PixelChip("${hud.defeatedBosses}/150", color = Color(0xFFF87171), sprite = "crown", fontSize = 6.5.sp)
                            }
                            PixelText("DAY ${hud.dayCount} · ${hud.season}", color = p.textMuted, size = 6.5.sp)
                        }
                    }
                }

                // Quick customize bar + open full Character Studio
                PixelPanel(
                    fill = Color(0xCC0D1629),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CoreData.OUTFIT_COLORS.take(5).forEachIndexed { idx, (_, colorInt) ->
                            val sel = idx == appearance.outfit && appearance.outfitColor == 0
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .pixelFrame(
                                        fill = Color(colorInt),
                                        border = if (sel) p.gold else PixelInk,
                                        borderWidth = if (sel) 2.5.dp else 1.5.dp,
                                        shadowOffset = 0.dp,
                                        showShadow = false
                                    )
                                    .clickable { onAppearanceChange(idx, appearance.skin, appearance.hat) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        PixelButton(
                            text = "FULL STUDIO >",
                            sprite = "star",
                            onClick = onStudio,
                            fill = p.primary,
                            textColor = PixelInk,
                            fontSize = 6.8.sp,
                            minHeight = 48.dp,
                            modifier = Modifier.width(154.dp).testTag("hero_studio_button")
                        )
                    }
                }
            }

            // Right: Chunky Retro Menu Buttons
            PixelPanel(
                fill = Color(0xCC0E182D),
                border = PixelInk,
                borderWidth = 3.dp,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.weight(0.9f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelButton(
                        text = "CONTINUE VOYAGE",
                        sprite = "play",
                        fill = p.gold,
                        textColor = PixelInk,
                        fontSize = 10.sp,
                        minHeight = 56.dp,
                        onClick = onContinue,
                        modifier = Modifier.fillMaxWidth().testTag("continue_button")
                    )
                    PixelButton(
                        text = "WORLDS & SAVES",
                        sprite = "map",
                        fill = Color(0xFF21365F),
                        fontSize = 8.5.sp,
                        minHeight = 48.dp,
                        onClick = onWorlds,
                        modifier = Modifier.fillMaxWidth().testTag("worlds_button")
                    )
                    PixelButton(
                        text = "BT CO-OP LOBBY",
                        sprite = "crown",
                        fill = Color(0xFF3E2961),
                        fontSize = 8.5.sp,
                        minHeight = 48.dp,
                        onClick = onMultiplayer,
                        modifier = Modifier.fillMaxWidth().testTag("multiplayer_button")
                    )
                    PixelButton(
                        text = "CONFIG",
                        sprite = "hammer",
                        fill = Color(0xFF1D3348),
                        fontSize = 8.5.sp,
                        minHeight = 48.dp,
                        onClick = onSettings,
                        modifier = Modifier.fillMaxWidth().testTag("settings_button")
                    )
                    PixelButton(
                        text = "BACK TO LAUNCHER",
                        sprite = "star",
                        fill = Color(0xFF173D4A),
                        fontSize = 8.sp,
                        minHeight = 48.dp,
                        onClick = onLauncher,
                        modifier = Modifier.fillMaxWidth().testTag("open_launcher_button")
                    )
                }
            }
        }
    }
}

@Composable
fun WorldsScreen(
    worlds: List<WorldMeta>,
    currentWorldId: String,
    onSelect: (String) -> Unit,
    onCreate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val p = LocalTiderPalette.current
    var newName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .safeDrawingPadding()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PixelButton(text = "< BACK", onClick = onBack, fill = Color(0xFF1E2D4D), fontSize = 8.sp, minHeight = 48.dp, modifier = Modifier.width(106.dp))
            PixelText("SAVED REALMS", color = p.gold, size = 14.sp)
            PixelChip("${worlds.size} SAVES", color = p.primary, sprite = "map")
        }

        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Left: Create new realm panel
            PixelPanel(
                fill = p.surface,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.weight(0.75f).fillMaxHeight()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PixelText("FORGE NEW REALM", color = p.primary, size = 10.sp)
                    PixelText("Each realm generates its own deterministic 123-biome seed.", color = p.textMuted, size = 7.sp, maxLines = 3)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pixelFrame(fill = Color(0xFF0A1120), border = p.border, shadowOffset = 0.dp, showShadow = false)
                            .padding(12.dp)
                    ) {
                        if (newName.isEmpty()) {
                            Text("Realm name...", style = TextStyle(fontFamily = PixelFont, fontSize = 8.sp, color = Color(0xFF6B7FA6)))
                        }
                        BasicTextField(
                            value = newName,
                            onValueChange = { if (it.length <= 22) newName = it },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = PixelFont, fontSize = 8.5.sp, color = Color.White),
                            cursorBrush = SolidColor(p.gold),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    PixelButton(
                        text = "CREATE & PLAY",
                        sprite = "star",
                        fill = p.gold,
                        textColor = PixelInk,
                        fontSize = 9.sp,
                        onClick = { onCreate(newName.trim()); newName = "" },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Right: List of worlds
            LazyColumn(
                modifier = Modifier.weight(1.25f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(worlds, key = { it.id }) { w ->
                    val active = w.id == currentWorldId
                    PixelPanel(
                        fill = if (active) Color(0xFF1F335C) else p.card,
                        border = if (active) p.gold else PixelInk,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelSpriteIcon("tent", size = 30.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                PixelText(w.name.uppercase(), color = if (active) p.gold else p.text, size = 9.sp, maxLines = 1)
                                PixelText("LV ${w.level} · D${w.depth} · ${GameMath.fmt(w.gold)}g · ${w.bosses} BOSS", color = p.textMuted, size = 6.5.sp)
                            }
                            PixelButton(
                                text = "PLAY",
                                fill = p.good,
                                textColor = PixelInk,
                                fontSize = 7.5.sp,
                                minHeight = 48.dp,
                                onClick = { onSelect(w.id) },
                                modifier = Modifier.width(80.dp)
                            )
                            PixelButton(
                                text = "DEL",
                                fill = Color(0xFF6B1E2A),
                                fontSize = 7.sp,
                                minHeight = 48.dp,
                                onClick = { onDelete(w.id) },
                                modifier = Modifier.width(64.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
