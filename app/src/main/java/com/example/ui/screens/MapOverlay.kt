package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameEngine
import com.example.game.GameMath
import com.example.game.GameRenderer
import com.example.game.WorldGen
import com.example.ui.components.PixelButton
import com.example.ui.components.PixelChip
import com.example.ui.components.PixelInk
import com.example.ui.components.PixelPanel
import com.example.ui.components.PixelText
import com.example.ui.components.pixelFrame
import com.example.ui.theme.LocalTiderPalette

@Composable
fun BigMapOverlay(
    engine: GameEngine,
    renderer: GameRenderer,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val p = LocalTiderPalette.current
    var panX by remember { mutableFloatStateOf(engine.state.x) }
    var panY by remember { mutableFloatStateOf(engine.state.y) }
    var range by remember { mutableFloatStateOf(3600f) }
    val biome = WorldGen.biomeAt(panX, panY, engine.state.seed, engine.state.dim)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC04060E))
            .safeDrawingPadding()
            .padding(14.dp)
    ) {
        PixelPanel(
            fill = p.surface,
            border = p.gold,
            borderWidth = 3.dp,
            contentPadding = PaddingValues(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PixelText("WORLD MAP · ${engine.state.dim.uppercase()}", color = p.gold, size = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        PixelChip("${biome.name.uppercase()} · D${GameMath.depthAt(panX, panY)}", color = p.primary, fontSize = 6.5.sp)
                        PixelChip("EXPLORED ${engine.state.seenChunks.size}", color = p.good, fontSize = 6.5.sp)
                        PixelButton("CLOSE", onClick = onClose, fill = Color(0xFF6B1E2A), fontSize = 7.5.sp, minHeight = 40.dp, modifier = Modifier.width(86.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pixelFrame(fill = Color(0xFF0A0F1D), border = PixelInk, shadowOffset = 0.dp, showShadow = false)
                        .padding(3.dp)
                        .pointerInput(range) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val scale = range / minOf(size.width, size.height).coerceAtLeast(1)
                                panX -= drag.x * scale
                                panY -= drag.y * scale
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        renderer.renderBigMap(drawContext.canvas.nativeCanvas, engine, size.width, size.height, panX, panY, range)
                    }
                    PixelChip("N ▲", color = p.gold, fontSize = 7.sp, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelButton("ZOOM +", onClick = { range = (range * 0.65f).coerceAtLeast(1200f) }, fill = Color(0xFF21365F), fontSize = 7.sp, minHeight = 42.dp, modifier = Modifier.width(92.dp))
                    PixelButton("ZOOM -", onClick = { range = (range * 1.45f).coerceAtMost(9000f) }, fill = Color(0xFF21365F), fontSize = 7.sp, minHeight = 42.dp, modifier = Modifier.width(92.dp))
                    PixelButton("ME", sprite = "player", onClick = { panX = engine.state.x; panY = engine.state.y }, fill = Color(0xFF1F6E4A), fontSize = 7.sp, minHeight = 42.dp, modifier = Modifier.width(82.dp))
                    PixelButton("CAMP", sprite = "tent", onClick = { panX = 0f; panY = 0f }, fill = Color(0xFF6B5220), fontSize = 7.sp, minHeight = 42.dp, modifier = Modifier.width(96.dp))
                    PixelText("DRAG TO PAN · X = TREASURE · BLUE = WARP PAD", color = p.textMuted, size = 6.sp, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}
