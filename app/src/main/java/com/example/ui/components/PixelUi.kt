package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.SpritePack
import com.example.ui.theme.PixelFont

val PixelInk = Color(0xFF05070F)
val PixelHighlight = Color(0x38FFFFFF)
val PixelShade = Color(0x4D000000)

/**
 * Draws a chunky retro pixel-art panel frame:
 * thick solid dark border, hard offset drop shadow, crisp top/left highlight bevel,
 * and bottom/right shadow bevel.
 */
fun Modifier.pixelFrame(
    fill: Color,
    border: Color = PixelInk,
    bevelLight: Color = PixelHighlight,
    bevelDark: Color = PixelShade,
    borderWidth: Dp = 2.dp,
    shadowOffset: Dp = 3.dp,
    showShadow: Boolean = true
): Modifier = this.drawBehind {
    val bw = borderWidth.toPx()
    val so = shadowOffset.toPx()
    if (showShadow && so > 0f) {
        drawRect(
            color = Color(0xAA000000),
            topLeft = Offset(so, so),
            size = Size(size.width, size.height)
        )
    }
    // Outer ink frame
    drawRect(color = border, topLeft = Offset.Zero, size = size)
    // Inner body
    val ix = bw
    val iy = bw
    val iw = (size.width - bw * 2f).coerceAtLeast(0f)
    val ih = (size.height - bw * 2f).coerceAtLeast(0f)
    drawRect(color = fill, topLeft = Offset(ix, iy), size = Size(iw, ih))
    // Inner top & left bevel highlight
    val bv = (bw * 0.8f).coerceAtLeast(1.5f)
    drawRect(color = bevelLight, topLeft = Offset(ix, iy), size = Size(iw, bv))
    drawRect(color = bevelLight, topLeft = Offset(ix, iy), size = Size(bv, ih))
    // Inner bottom & right bevel shadow
    drawRect(color = bevelDark, topLeft = Offset(ix, iy + ih - bv), size = Size(iw, bv))
    drawRect(color = bevelDark, topLeft = Offset(ix + iw - bv, iy), size = Size(bv, ih))
}

@Composable
fun PixelPanel(
    modifier: Modifier = Modifier,
    fill: Color = Color(0xFF141E36),
    border: Color = PixelInk,
    borderWidth: Dp = 2.dp,
    shadowOffset: Dp = 3.dp,
    contentPadding: PaddingValues = PaddingValues(8.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .pixelFrame(fill = fill, border = border, borderWidth = borderWidth, shadowOffset = shadowOffset)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun PixelSpriteIcon(
    name: String,
    size: Dp = 20.dp,
    pal: Map<Char, Int>? = null,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val bmp = remember(name, pal) { SpritePack.getImageBitmap(name, pal) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size)
        )
    } else {
        Spacer(modifier = modifier.size(size))
    }
}

@Composable
fun PixelText(
    text: String,
    color: Color = Color(0xFFF0F5FF),
    size: TextUnit = 9.sp,
    maxLines: Int = 2,
    textAlign: TextAlign = TextAlign.Start,
    shadow: Boolean = true,
    modifier: Modifier = Modifier
) {
    val style = TextStyle(
        fontFamily = PixelFont,
        fontSize = size,
        lineHeight = size * 1.38f,
        color = color,
        textAlign = textAlign
    )
    if (shadow) {
        Box(modifier = modifier) {
            Text(
                text = text,
                style = style.copy(color = Color(0xBB05070F)),
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.offset(x = 1.dp, y = 1.dp)
            )
            Text(
                text = text,
                style = style,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        Text(
            text = text,
            style = style,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
    }
}

@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Color(0xFF2B416E),
    textColor: Color = Color(0xFFF5F8FF),
    border: Color = PixelInk,
    sprite: String? = null,
    spriteSize: Dp = 16.dp,
    spritePal: Map<Char, Int>? = null,
    fontSize: TextUnit = 8.5.sp,
    enabled: Boolean = true,
    minHeight: Dp = 48.dp,
    badge: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shift = if (pressed && enabled) 2.dp else 0.dp
    val effectiveFill = if (enabled) fill else fill.copy(alpha = 0.45f)
    val effectiveText = if (enabled) textColor else textColor.copy(alpha = 0.55f)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = minHeight)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(x = shift, y = shift)
                .pixelFrame(
                    fill = effectiveFill,
                    border = border,
                    borderWidth = 2.dp,
                    shadowOffset = if (pressed) 0.dp else 2.5.dp,
                    showShadow = !pressed && enabled
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .defaultMinSize(minHeight = (minHeight - 12.dp).coerceAtLeast(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (sprite != null) {
                    PixelSpriteIcon(name = sprite, size = spriteSize, pal = spritePal)
                    if (text.isNotEmpty()) Spacer(Modifier.width(5.dp))
                }
                if (text.isNotEmpty()) {
                    PixelText(
                        text = text,
                        color = effectiveText,
                        size = fontSize,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        shadow = textColor != PixelInk && textColor != Color(0xFF141824)
                    )
                }
            }
        }
        if (badge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(10.dp)
                    .background(Color(0xFFFF4D4D))
                    .drawBehind {
                        drawRect(color = PixelInk, topLeft = Offset.Zero, size = size, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                    }
            )
        }
    }
}

@Composable
fun PixelIconButton(
    sprite: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Color(0xCC121C33),
    border: Color = PixelInk,
    size: Dp = 48.dp,
    iconSize: Dp = 22.dp,
    badge: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shift = if (pressed) 1.5.dp else 0.dp
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(size - 4.dp)
                .align(Alignment.Center)
                .offset(x = shift, y = shift)
                .pixelFrame(fill = fill, border = border, borderWidth = 2.dp, shadowOffset = if (pressed) 0.dp else 2.dp, showShadow = !pressed),
            contentAlignment = Alignment.Center
        ) {
            PixelSpriteIcon(name = sprite, size = iconSize, contentDescription = contentDescription)
        }
        if (badge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(9.dp)
                    .background(Color(0xFFFF4D4D))
            )
        }
    }
}

@Composable
fun PixelBar(
    fraction: Float,
    fillColor: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = Color(0xFF0A0F1D),
    label: String? = null,
    height: Dp = 14.dp,
    labelSize: TextUnit = 7.sp
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .height(height)
            .pixelFrame(fill = trackColor, border = PixelInk, bevelLight = Color.Transparent, bevelDark = Color(0x55000000), borderWidth = 2.dp, shadowOffset = 0.dp, showShadow = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .fillMaxHeight()
                .padding(2.dp)
                .background(fillColor)
        ) {
            // Retro specular shine stripe on top third of bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.32f)
                    .background(Color(0x4DFFFFFF))
            )
        }
        if (label != null) {
            Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.Center) {
                PixelText(text = label, color = Color.White, size = labelSize, maxLines = 1)
            }
        }
    }
}

@Composable
fun PixelChip(
    text: String,
    color: Color = Color(0xFFF0F5FF),
    fill: Color = Color(0xCC0D1629),
    sprite: String? = null,
    spritePal: Map<Char, Int>? = null,
    fontSize: TextUnit = 7.5.sp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .pixelFrame(fill = fill, border = PixelInk, borderWidth = 1.5.dp, shadowOffset = 0.dp, showShadow = false)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (sprite != null) {
            PixelSpriteIcon(name = sprite, size = 12.dp, pal = spritePal)
        }
        PixelText(text = text, color = color, size = fontSize, maxLines = 1)
    }
}

@Composable
fun PixelDivider(color: Color = Color(0x559EB0D6), modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(2.dp)) {
        val dash = 6.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawRect(color = color, topLeft = Offset(x, 0f), size = Size((dash * 0.6f).coerceAtMost(size.width - x), size.height))
            x += dash
        }
    }
}
