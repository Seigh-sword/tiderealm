package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.ActiveDialog
import com.example.game.CoreData
import com.example.game.StoryChoice
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelSpriteIcon
import com.example.ui.components.PixelText
import com.example.ui.components.pixelFrame
import com.example.ui.theme.LocalTiderPalette

@Composable
fun CutsceneOverlay(
    dialog: ActiveDialog,
    ttsEnabled: Boolean,
    onToggleTts: () -> Unit,
    onReplayVoice: () -> Unit,
    onAdvance: () -> Unit,
    onChoice: (StoryChoice) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val p = LocalTiderPalette.current
    val panel = dialog.panels.getOrNull(dialog.idx) ?: return
    val hasChoices = !panel.choices.isNullOrEmpty()

    val npcPal = CoreData.NPCS.firstOrNull {
        it.id == panel.who || it.name.equals(panel.sp, ignoreCase = true)
    }?.pal
    val sprName = when {
        panel.spr != null -> panel.spr
        panel.sp.equals("HERO", true) -> "player"
        panel.sp.equals("SOLACE", true) -> "merchant"
        panel.who != null || npcPal != null -> "humanoid"
        panel.boss > 0 -> CoreData.BOSS_SPRITE_PLANS[(panel.boss - 1).coerceAtLeast(0) % 4]
        else -> "scroll"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x8805070F))
            .clickable(enabled = !hasChoices, onClick = onAdvance)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        PixelPanel(
            fill = Color(0xF5111A2E),
            border = p.gold,
            borderWidth = 3.dp,
            shadowOffset = 4.dp,
            contentPadding = PaddingValues(12.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PixelChip(panel.sp.uppercase(), color = p.gold, fill = Color(0xFF1F2D4F), fontSize = 8.sp)
                        PixelText(dialog.title.uppercase(), color = p.textMuted, size = 6.5.sp, maxLines = 1)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelButton(
                            text = if (ttsEnabled) "TTS ON" else "TTS OFF",
                            sprite = if (ttsEnabled) "speaker" else "speakerOff",
                            fill = if (ttsEnabled) Color(0xFF1D6B4B) else Color(0xFF28324A),
                            fontSize = 6.5.sp,
                            minHeight = 40.dp,
                            onClick = onToggleTts,
                            modifier = Modifier.width(104.dp)
                        )
                        if (ttsEnabled) {
                            PixelButton(
                                text = "SAY",
                                sprite = "play",
                                fill = Color(0xFF2A416E),
                                fontSize = 6.5.sp,
                                minHeight = 40.dp,
                                onClick = onReplayVoice,
                                modifier = Modifier.width(74.dp)
                            )
                        }
                        PixelButton(
                            text = "SKIP",
                            fill = Color(0xFF4A202D),
                            fontSize = 6.5.sp,
                            minHeight = 40.dp,
                            onClick = onClose,
                            modifier = Modifier.width(70.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .pixelFrame(fill = Color(0xFF0A101E), border = PixelInk, shadowOffset = 0.dp, showShadow = false),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelSpriteIcon(name = sprName, pal = npcPal, size = 50.dp, contentDescription = panel.sp)
                    }
                    PixelText(panel.text, color = p.text, size = 8.5.sp, maxLines = 5, modifier = Modifier.weight(1f))
                }

                if (hasChoices) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        panel.choices.forEach { ch ->
                            PixelButton(
                                text = ch.label.uppercase(),
                                fill = Color(0xFF2B416E),
                                border = p.primary,
                                fontSize = 7.5.sp,
                                minHeight = 48.dp,
                                onClick = { onChoice(ch) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Spacer(Modifier.weight(1f))
                        PixelButton(
                            text = if (dialog.idx >= dialog.panels.lastIndex) "CLOSE" else "NEXT >",
                            fill = p.gold,
                            textColor = PixelInk,
                            fontSize = 8.sp,
                            minHeight = 44.dp,
                            onClick = onAdvance,
                            modifier = Modifier.width(120.dp)
                        )
                    }
                }
            }
        }
    }
}
