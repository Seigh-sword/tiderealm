package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.AppThemeId
import com.example.game.DayLength
import com.example.game.FpsMode
import com.example.game.QualityLevel
import com.example.game.SettingsState
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelDivider
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelText
import com.example.ui.theme.LocalTiderPalette

@Composable
fun SettingsScreen(
    settings: SettingsState,
    ttsReady: Boolean,
    ttsStatus: String,
    onUpdate: ((SettingsState) -> SettingsState) -> Unit,
    onTestVoice: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val p = LocalTiderPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .safeDrawingPadding()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PixelButton(text = "< BACK", onClick = onBack, fill = Color(0xFF1F2F52), fontSize = 8.sp, minHeight = 48.dp, modifier = Modifier.width(104.dp))
            PixelText("SETTINGS & ACCESSIBILITY", color = p.gold, size = 12.sp)
            PixelChip("100% OFFLINE", color = p.good, sprite = "check", fontSize = 6.5.sp)
        }

        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Left Column: Theme, Performance/Battery, Audio
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelText("THEME PALETTE", color = p.primary, size = 8.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            AppThemeId.entries.take(2).forEach { id ->
                                val sel = settings.theme == id
                                PixelButton(
                                    text = id.label.uppercase(),
                                    fill = if (sel) p.gold else p.card,
                                    textColor = if (sel) PixelInk else p.text,
                                    fontSize = 6.5.sp,
                                    minHeight = 44.dp,
                                    onClick = { onUpdate { it.copy(theme = id) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            AppThemeId.entries.drop(2).forEach { id ->
                                val sel = settings.theme == id
                                PixelButton(
                                    text = id.label.uppercase(),
                                    fill = if (sel) p.gold else p.card,
                                    textColor = if (sel) PixelInk else p.text,
                                    fontSize = 6.5.sp,
                                    minHeight = 44.dp,
                                    onClick = { onUpdate { it.copy(theme = id) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelText("FPS & BATTERY MODE", color = p.primary, size = 8.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            FpsMode.entries.forEach { m ->
                                val sel = settings.fpsMode == m
                                PixelButton(
                                    text = m.label.uppercase(),
                                    fill = if (sel) p.good else p.card,
                                    textColor = if (sel) PixelInk else p.text,
                                    fontSize = 6.5.sp,
                                    minHeight = 44.dp,
                                    onClick = { onUpdate { it.copy(fpsMode = m) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            QualityLevel.entries.forEach { q ->
                                val sel = settings.quality == q
                                PixelButton(
                                    text = "GFX:${q.label.uppercase()}",
                                    fill = if (sel) p.secondary else p.card,
                                    textColor = if (sel) PixelInk else p.text,
                                    fontSize = 6.sp,
                                    minHeight = 42.dp,
                                    onClick = { onUpdate { it.copy(quality = q, particles = q) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ToggleChip("SHOW FPS", settings.showFps, Modifier.weight(1f)) { onUpdate { it.copy(showFps = !it.showFps) } }
                            ToggleChip("SHOW TEMP", settings.showTemp, Modifier.weight(1f)) { onUpdate { it.copy(showTemp = !it.showTemp) } }
                        }
                    }
                }

                PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelText("AUDIO", color = p.primary, size = 8.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ToggleChip("SFX", settings.sound, Modifier.weight(1f)) { onUpdate { it.copy(sound = !it.sound) } }
                            ToggleChip("MUSIC", settings.music, Modifier.weight(1f)) { onUpdate { it.copy(music = !it.music) } }
                        }
                        PixelText("SFX VOL ${(settings.sfxVolume * 100).toInt()}%", color = p.textMuted, size = 6.5.sp)
                        Slider(
                            value = settings.sfxVolume,
                            onValueChange = { v -> onUpdate { it.copy(sfxVolume = v) } },
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.primary)
                        )
                        PixelText("MUSIC VOL ${(settings.musicVolume * 100).toInt()}%", color = p.textMuted, size = 6.5.sp)
                        Slider(
                            value = settings.musicVolume,
                            onValueChange = { v -> onUpdate { it.copy(musicVolume = v) } },
                            colors = SliderDefaults.colors(thumbColor = p.gold, activeTrackColor = p.secondary)
                        )
                    }
                }
            }

            // Right Column: Offline NPC Voice (TTS OFF BY DEFAULT), Gameplay, Accessibility
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PixelPanel(fill = p.surface, border = if (settings.ttsEnabled) p.good else PixelInk, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            PixelText("OFFLINE NPC VOICE", color = p.gold, size = 8.5.sp)
                            PixelChip(if (settings.ttsEnabled) "ON" else "OFF", color = if (settings.ttsEnabled) p.good else p.textMuted, fontSize = 6.5.sp)
                        }
                        PixelText("Disabled by default at launch. Uses local on-device speech synthesis with character voices.", color = p.textMuted, size = 6.5.sp, maxLines = 3)
                        ToggleChip(
                            label = if (settings.ttsEnabled) "NPC TTS: ENABLED" else "NPC TTS: DISABLED",
                            checked = settings.ttsEnabled,
                            modifier = Modifier.fillMaxWidth().testTag("tts_toggle")
                        ) { onUpdate { it.copy(ttsEnabled = !it.ttsEnabled) } }
                        PixelText("STATUS: ${if (ttsReady) "READY" else ttsStatus.uppercase()}", color = p.textMuted, size = 6.sp)
                        if (settings.ttsEnabled) {
                            PixelDivider()
                            PixelText("SPEED ${(settings.ttsRate * 100).toInt()}%", color = p.textMuted, size = 6.5.sp)
                            Slider(
                                value = settings.ttsRate,
                                valueRange = 0.7f..1.4f,
                                onValueChange = { v -> onUpdate { it.copy(ttsRate = v) } },
                                colors = SliderDefaults.colors(thumbColor = p.good, activeTrackColor = p.good)
                            )
                            PixelText("TEST NPC VOICES:", color = p.primary, size = 6.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                                PixelButton("MIRA", onClick = { onTestVoice("MIRA", "Fine wares and bright bells, traveler!") }, fill = Color(0xFF4A3573), fontSize = 6.5.sp, minHeight = 42.dp, modifier = Modifier.weight(1f))
                                PixelButton("TILLER", onClick = { onTestVoice("TILLER", "Dark soil grows the finest crops.") }, fill = Color(0xFF2E5933), fontSize = 6.5.sp, minHeight = 42.dp, modifier = Modifier.weight(1f))
                                PixelButton("WREN", onClick = { onTestVoice("WREN", "Listen closely. The ninth bell hums.") }, fill = Color(0xFF1F5D6B), fontSize = 6.5.sp, minHeight = 42.dp, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelText("GAMEPLAY & AUTO", color = p.primary, size = 8.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            DayLength.entries.forEach { d ->
                                val sel = settings.dayLength == d
                                PixelButton(
                                    text = "DAY:${d.label.uppercase()}",
                                    fill = if (sel) p.gold else p.card,
                                    textColor = if (sel) PixelInk else p.text,
                                    fontSize = 6.sp,
                                    minHeight = 42.dp,
                                    onClick = { onUpdate { it.copy(dayLength = d) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ToggleChip("AUTO FIGHT", settings.autoFight, Modifier.weight(1f)) { onUpdate { it.copy(autoFight = !it.autoFight) } }
                            ToggleChip("AUTO MINE", settings.autoMine, Modifier.weight(1f)) { onUpdate { it.copy(autoMine = !it.autoMine) } }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ToggleChip("AUTO EAT", settings.autoEat, Modifier.weight(1f)) { onUpdate { it.copy(autoEat = !it.autoEat) } }
                            ToggleChip("AUTO DRINK", settings.autoDrink, Modifier.weight(1f)) { onUpdate { it.copy(autoDrink = !it.autoDrink) } }
                        }
                    }
                }

                PixelPanel(fill = p.surface, contentPadding = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelText("ACCESSIBILITY & FX", color = p.primary, size = 8.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ToggleChip("SHAKE", settings.shake, Modifier.weight(1f)) { onUpdate { it.copy(shake = !it.shake) } }
                            ToggleChip("REDUCE FX", settings.reduceMotion, Modifier.weight(1f)) { onUpdate { it.copy(reduceMotion = !it.reduceMotion) } }
                        }
                        ToggleChip("HURT FLASH", settings.hurtFlash, Modifier.fillMaxWidth()) { onUpdate { it.copy(hurtFlash = !it.hurtFlash) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleChip(label: String, checked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalTiderPalette.current
    PixelButton(
        text = label,
        sprite = if (checked) "check" else null,
        fill = if (checked) Color(0xFF1F6E4A) else Color(0xFF202B45),
        textColor = if (checked) Color(0xFFE6FFEF) else p.textMuted,
        fontSize = 6.5.sp,
        minHeight = 46.dp,
        onClick = onClick,
        modifier = modifier
    )
}
