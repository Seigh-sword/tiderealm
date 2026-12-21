package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.Appearance
import com.example.game.CoreData
import com.example.game.GameRenderer
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelDivider
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelText
import com.example.ui.components.pixelFrame
import com.example.ui.theme.LocalTiderPalette
import com.example.ui.theme.PixelFont
import kotlin.random.Random

private enum class ColorLayer(val label: String) {
    OUTFIT("OUTFIT"),
    SKIN("SKIN"),
    HAIR("HAIR"),
    ACCENT("CREST"),
    TRIM("TRIM"),
    BOOTS("BOOTS"),
    EYES("EYES"),
    HAT("HAT"),
    CAPE("CAPE")
}

private fun getLayerColor(ap: Appearance, layer: ColorLayer): Int = when (layer) {
    ColorLayer.OUTFIT -> ap.effectiveOutfitColor()
    ColorLayer.SKIN -> ap.effectiveSkinColor()
    ColorLayer.HAIR -> ap.effectiveHairColor()
    ColorLayer.ACCENT -> ap.effectiveAccentColor()
    ColorLayer.TRIM -> ap.effectiveTrimColor()
    ColorLayer.BOOTS -> ap.effectiveBootColor()
    ColorLayer.EYES -> ap.effectiveEyeColor()
    ColorLayer.HAT -> ap.effectiveHatColor()
    ColorLayer.CAPE -> ap.effectiveCapeColor()
}

private fun setLayerColor(ap: Appearance, layer: ColorLayer, col: Int): Appearance = when (layer) {
    ColorLayer.OUTFIT -> ap.copy(outfitColor = col)
    ColorLayer.SKIN -> ap.copy(skinColor = col)
    ColorLayer.HAIR -> ap.copy(hairColor = col)
    ColorLayer.ACCENT -> ap.copy(accentColor = col)
    ColorLayer.TRIM -> ap.copy(trimColor = col)
    ColorLayer.BOOTS -> ap.copy(bootColor = col)
    ColorLayer.EYES -> ap.copy(eyeColor = col)
    ColorLayer.HAT -> ap.copy(hatColor = col)
    ColorLayer.CAPE -> ap.copy(capeColor = col)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterStudioScreen(
    initial: Appearance,
    onSave: (Appearance) -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        onSave(initial)
        onBack()
    }
    val p = LocalTiderPalette.current
    val renderer = remember { GameRenderer() }
    var draft by remember(initial) { mutableStateOf(initial) }
    var tab by remember { mutableIntStateOf(0) }
    var colorLayer by remember { mutableStateOf(ColorLayer.OUTFIT) }
    var flip by remember { mutableStateOf(false) }
    var walking by remember { mutableStateOf(true) }
    var animTime by remember { mutableFloatStateOf(0f) }
    var swingTimer by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNs == 0L) { lastNs = now; return@withFrameNanos }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = now
                animTime += dt
                if (swingTimer > 0f) swingTimer = (swingTimer - dt).coerceAtLeast(0f)
            }
        }
    }

    fun applyChange(next: Appearance) {
        draft = next
        onSave(next)
    }

    fun randomize() {
        val sw = CoreData.CUSTOM_SWATCHES
        val skins = CoreData.SKIN_TONES.map { it.second }
        applyChange(
            draft.copy(
                outfitColor = sw.random(),
                skinColor = skins.random(),
                hairColor = sw.random(),
                accentColor = sw.random(),
                trimColor = sw.random(),
                bootColor = sw.random(),
                eyeColor = sw.random(),
                hat = Random.nextInt(CoreData.HAT_STYLES.size),
                hatColor = sw.random(),
                capeStyle = Random.nextInt(CoreData.CAPE_STYLES.size),
                capeColor = sw.random(),
                auraStyle = Random.nextInt(CoreData.AURA_STYLES.size),
                weaponGlow = Random.nextInt(CoreData.WEAPON_GLOWS.size),
                heightScale = (0.88f + Random.nextFloat() * 0.28f),
                widthScale = (0.88f + Random.nextFloat() * 0.28f)
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .safeDrawingPadding()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Header + Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PixelButton(
                "< DONE",
                onClick = { onSave(draft); onBack() },
                fill = p.good,
                textColor = PixelInk,
                fontSize = 7.5.sp,
                minHeight = 48.dp,
                modifier = Modifier.width(100.dp).testTag("studio_done_btn")
            )
            listOf("COLORS", "HEAD", "BACK", "FX", "BODY").forEachIndexed { idx, lbl ->
                PixelButton(
                    lbl,
                    fill = if (tab == idx) p.gold else p.card,
                    textColor = if (tab == idx) PixelInk else p.text,
                    fontSize = 6.5.sp,
                    minHeight = 48.dp,
                    onClick = { tab = idx },
                    modifier = Modifier.weight(1f).testTag("studio_tab_$idx")
                )
            }
            PixelButton(
                "RAND",
                sprite = "star",
                fill = Color(0xFF4A2E7A),
                fontSize = 6.5.sp,
                minHeight = 48.dp,
                onClick = { randomize() },
                modifier = Modifier.width(84.dp).testTag("studio_rand_btn")
            )
            PixelButton(
                "RESET",
                fill = Color(0xFF5A2030),
                fontSize = 6.5.sp,
                minHeight = 48.dp,
                onClick = { applyChange(Appearance(heroName = draft.heroName)) },
                modifier = Modifier.width(78.dp).testTag("studio_reset_btn")
            )
        }

        // Main Split Landscape Content
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Left: Live Zoomed Hero Stage + Name + Presets
            PixelPanel(
                fill = p.surface,
                border = p.gold,
                borderWidth = 2.5.dp,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.weight(0.88f).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Editable Name Input
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pixelFrame(fill = Color(0xFF0A101E), border = p.border, shadowOffset = 0.dp, showShadow = false)
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        if (draft.heroName.isEmpty()) {
                            Text("Hero name...", style = TextStyle(fontFamily = PixelFont, fontSize = 7.sp, color = Color(0xFF64748B)))
                        }
                        BasicTextField(
                            value = draft.heroName,
                            onValueChange = { if (it.length <= 16) applyChange(draft.copy(heroName = it)) },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = PixelFont, fontSize = 8.sp, color = p.gold),
                            cursorBrush = SolidColor(p.gold),
                            modifier = Modifier.fillMaxWidth().testTag("studio_name_input")
                        )
                    }

                    // Live Animated Zoomed Preview Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .pixelFrame(fill = Color(0xFF0A1224), border = PixelInk, shadowOffset = 0.dp, showShadow = false),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.56f
                            // Subtle pixel ground pad
                            drawOval(
                                color = Color(0xFF1A2948),
                                topLeft = Offset(cx - 58.dp.toPx(), cy + 38.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(116.dp.toPx(), 24.dp.toPx())
                            )
                            val bob = if (walking) kotlin.math.sin(animTime * 11f).toFloat() * 5f else 0f
                            renderer.drawHeroVisual(
                                canvas = drawContext.canvas.nativeCanvas,
                                ap = draft,
                                cx = cx,
                                cy = cy + bob,
                                zoom = 2.05f,
                                time = animTime,
                                flip = flip,
                                moving = walking
                            )
                            // Weapon glow swing arc preview
                            if (swingTimer > 0f) {
                                val gc = CoreData.WEAPON_GLOWS.getOrNull(draft.weaponGlow)?.second ?: 0
                                val col = if (gc != 0) Color(gc) else Color(0xFF67E8F9)
                                drawArc(
                                    color = col.copy(alpha = (swingTimer * 2.5f).coerceIn(0f, 1f)),
                                    startAngle = if (flip) 125f else -55f,
                                    sweepAngle = 110f,
                                    useCenter = false,
                                    topLeft = Offset(cx - 64.dp.toPx(), cy - 52.dp.toPx()),
                                    size = androidx.compose.ui.geometry.Size(128.dp.toPx(), 108.dp.toPx()),
                                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Square)
                                )
                            }
                        }
                        if (draft.title.isNotBlank()) {
                            PixelChip(
                                "<${draft.title}>",
                                color = p.gold,
                                fill = Color(0xCC0D1629),
                                fontSize = 5.5.sp,
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp)
                            )
                        }
                    }

                    // Preview Controls
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        PixelButton("FLIP", fill = Color(0xFF21365F), fontSize = 6.sp, minHeight = 48.dp, onClick = { flip = !flip }, modifier = Modifier.weight(1f))
                        PixelButton(if (walking) "WALK*" else "IDLE", fill = if (walking) Color(0xFF1F6E4A) else Color(0xFF21365F), fontSize = 6.sp, minHeight = 48.dp, onClick = { walking = !walking }, modifier = Modifier.weight(1f))
                        PixelButton("SWING", sprite = "sword", fill = Color(0xFF6B283A), fontSize = 6.sp, minHeight = 48.dp, onClick = { swingTimer = 0.45f }, modifier = Modifier.weight(1f))
                    }

                    // Quick Archetype Presets
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        CoreData.HERO_PRESETS.take(3).forEach { (nm, preset) ->
                            PixelButton(nm, fill = Color(0xFF23365A), fontSize = 5.sp, minHeight = 48.dp, onClick = { applyChange(preset.copy(heroName = draft.heroName)) }, modifier = Modifier.weight(1f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        CoreData.HERO_PRESETS.drop(3).forEach { (nm, preset) ->
                            PixelButton(nm, fill = Color(0xFF2C2552), fontSize = 5.sp, minHeight = 48.dp, onClick = { applyChange(preset.copy(heroName = draft.heroName)) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Right: Full-Control Customization Tabs
            PixelPanel(
                fill = p.surface,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.weight(1.12f).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (tab) {
                        0 -> {
                            val currentCol = getLayerColor(draft, colorLayer)
                            val r = android.graphics.Color.red(currentCol)
                            val g = android.graphics.Color.green(currentCol)
                            val b = android.graphics.Color.blue(currentCol)
                            val hex = String.format("#%02X%02X%02X", r, g, b)

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                PixelText("LAYER: ${colorLayer.label}", color = p.gold, size = 8.sp)
                                PixelChip(hex, color = Color(currentCol), fontSize = 6.5.sp)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                ColorLayer.entries.forEach { layer ->
                                    val sel = layer == colorLayer
                                    PixelButton(
                                        layer.label,
                                        fill = if (sel) p.primary else p.card,
                                        textColor = if (sel) PixelInk else p.text,
                                        fontSize = 5.8.sp,
                                        minHeight = 48.dp,
                                        onClick = { colorLayer = layer },
                                        modifier = Modifier.width(78.dp)
                                    )
                                }
                            }
                            PixelDivider()
                            PixelText("QUICK SWATCHES", color = p.textMuted, size = 6.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoreData.CUSTOM_SWATCHES.forEach { swCol ->
                                    val sel = swCol == currentCol
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .pixelFrame(
                                                fill = Color(swCol),
                                                border = if (sel) Color.White else PixelInk,
                                                borderWidth = if (sel) 2.5.dp else 1.5.dp,
                                                shadowOffset = 0.dp,
                                                showShadow = false
                                            )
                                            .clickable { applyChange(setLayerColor(draft, colorLayer, swCol)) }
                                    )
                                }
                            }
                            PixelDivider()
                            PixelText("CUSTOM RGB MIXER", color = p.primary, size = 7.sp)
                            RgbSlider("R", r, Color(0xFFEF4444)) { nr ->
                                applyChange(setLayerColor(draft, colorLayer, Color(nr, g, b).toArgb()))
                            }
                            RgbSlider("G", g, Color(0xFF22C55E)) { ng ->
                                applyChange(setLayerColor(draft, colorLayer, Color(r, ng, b).toArgb()))
                            }
                            RgbSlider("B", b, Color(0xFF3B82F6)) { nb ->
                                applyChange(setLayerColor(draft, colorLayer, Color(r, g, nb).toArgb()))
                            }
                        }

                        1 -> {
                            PixelText("HEADGEAR & HATS (10 STYLES)", color = p.gold, size = 8.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoreData.HAT_STYLES.forEachIndexed { idx, nm ->
                                    val sel = draft.hat == idx
                                    PixelButton(
                                        nm,
                                        fill = if (sel) p.gold else p.card,
                                        textColor = if (sel) PixelInk else p.text,
                                        fontSize = 6.5.sp,
                                        minHeight = 48.dp,
                                        onClick = { applyChange(draft.copy(hat = idx)) },
                                        modifier = Modifier.width(106.dp).testTag("studio_hat_$idx")
                                    )
                                }
                            }
                            PixelDivider()
                            PixelText("HAT TINT", color = p.textMuted, size = 6.5.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoreData.CUSTOM_SWATCHES.take(12).forEach { sw ->
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .pixelFrame(fill = Color(sw), border = if (sw == draft.effectiveHatColor()) Color.White else PixelInk, shadowOffset = 0.dp, showShadow = false)
                                            .clickable { applyChange(draft.copy(hatColor = sw)) }
                                    )
                                }
                            }
                            PixelButton("FINE-TUNE HAT RGB", fill = Color(0xFF21365F), fontSize = 6.5.sp, minHeight = 48.dp, onClick = { colorLayer = ColorLayer.HAT; tab = 0 }, modifier = Modifier.fillMaxWidth())
                        }

                        2 -> {
                            PixelText("CAPES, WINGS & SCARVES", color = p.gold, size = 8.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoreData.CAPE_STYLES.forEachIndexed { idx, nm ->
                                    val sel = draft.capeStyle == idx
                                    PixelButton(
                                        nm,
                                        fill = if (sel) p.gold else p.card,
                                        textColor = if (sel) PixelInk else p.text,
                                        fontSize = 6.5.sp,
                                        minHeight = 48.dp,
                                        onClick = { applyChange(draft.copy(capeStyle = idx)) },
                                        modifier = Modifier.width(108.dp).testTag("studio_cape_$idx")
                                    )
                                }
                            }
                            PixelDivider()
                            PixelText("CAPE / WING COLOR", color = p.textMuted, size = 6.5.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoreData.CUSTOM_SWATCHES.take(12).forEach { sw ->
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .pixelFrame(fill = Color(sw), border = if (sw == draft.effectiveCapeColor()) Color.White else PixelInk, shadowOffset = 0.dp, showShadow = false)
                                            .clickable { applyChange(draft.copy(capeColor = sw)) }
                                    )
                                }
                            }
                            PixelButton("FINE-TUNE CAPE RGB", fill = Color(0xFF21365F), fontSize = 6.5.sp, minHeight = 48.dp, onClick = { colorLayer = ColorLayer.CAPE; tab = 0 }, modifier = Modifier.fillMaxWidth())
                        }

                        3 -> {
                            PixelText("ANIMATED AURA", color = p.gold, size = 8.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoreData.AURA_STYLES.forEachIndexed { idx, nm ->
                                    val sel = draft.auraStyle == idx
                                    PixelButton(
                                        nm,
                                        fill = if (sel) p.primary else p.card,
                                        textColor = if (sel) PixelInk else p.text,
                                        fontSize = 6.5.sp,
                                        minHeight = 48.dp,
                                        onClick = { applyChange(draft.copy(auraStyle = idx)) },
                                        modifier = Modifier.width(104.dp).testTag("studio_aura_$idx")
                                    )
                                }
                            }
                            PixelDivider()
                            PixelText("WEAPON SWING GLOW", color = p.primary, size = 8.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoreData.WEAPON_GLOWS.forEachIndexed { idx, (nm, col) ->
                                    val sel = draft.weaponGlow == idx
                                    PixelButton(
                                        nm,
                                        fill = if (sel && col != 0) Color(col) else if (sel) p.gold else p.card,
                                        textColor = if (sel) PixelInk else p.text,
                                        fontSize = 6.5.sp,
                                        minHeight = 48.dp,
                                        onClick = {
                                            applyChange(draft.copy(weaponGlow = idx))
                                            swingTimer = 0.45f
                                        },
                                        modifier = Modifier.width(96.dp).testTag("studio_glow_$idx")
                                    )
                                }
                            }
                        }

                        else -> {
                            PixelText("BODY PROPORTIONS", color = p.gold, size = 8.sp)
                            PixelText("HEIGHT: ${(draft.heightScale * 100).toInt()}%", color = p.text, size = 7.sp)
                            Slider(
                                value = draft.heightScale,
                                valueRange = 0.82f..1.22f,
                                onValueChange = { applyChange(draft.copy(heightScale = it)) },
                                colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.primary)
                            )
                            PixelText("WIDTH / BUILD: ${(draft.widthScale * 100).toInt()}%", color = p.text, size = 7.sp)
                            Slider(
                                value = draft.widthScale,
                                valueRange = 0.82f..1.22f,
                                onValueChange = { applyChange(draft.copy(widthScale = it)) },
                                colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.secondary)
                            )
                            PixelDivider()
                            PixelText("HERO TITLE BADGE", color = p.primary, size = 8.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoreData.HERO_TITLES.forEach { t ->
                                    val sel = draft.title == t
                                    PixelButton(
                                        t.ifBlank { "NONE" },
                                        fill = if (sel) p.gold else p.card,
                                        textColor = if (sel) PixelInk else p.text,
                                        fontSize = 6.sp,
                                        minHeight = 48.dp,
                                        onClick = { applyChange(draft.copy(title = t)) },
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            PixelText("Your exact custom look saves to your realm and syncs live to Bluetooth multiplayer friends!", color = p.textMuted, size = 6.sp, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RgbSlider(label: String, value: Int, color: Color, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        PixelText(label, color = color, size = 8.sp, modifier = Modifier.width(18.dp))
        Slider(
            value = value.toFloat(),
            valueRange = 0f..255f,
            onValueChange = { onChange(it.toInt().coerceIn(0, 255)) },
            colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color),
            modifier = Modifier.weight(1f)
        )
        PixelText("$value", color = Color.White, size = 7.sp, modifier = Modifier.width(34.dp))
    }
}
