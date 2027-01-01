package com.example.ergenekon.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AbyssNight
import com.example.ui.theme.AgedBronze
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CarvedIron
import com.example.ui.theme.CharcoalStone
import com.example.ui.theme.DarkBronzeTrim
import com.example.ui.theme.GildedRim
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TurquoiseGlow

/**
 * Shared dark-fantasy Ancient Turkic / pixel-art ornamental UI primitives.
 * Pure Compose DrawScope rendering — zero bitmaps, zero dependencies, zero
 * extra layout nesting, and zero per-frame allocations.
 */

/**
 * Draws crisp carved-metal pixel corner brackets and rivets around any container,
 * evoking ancient Göktürk ironwork without obscuring inner content.
 */
fun Modifier.turkicCornerTicks(
    color: Color = GildedRim,
    innerShadow: Color = DarkBronzeTrim.copy(alpha = 0.72f),
    cornerLength: Dp = 9.dp,
    strokeWidth: Dp = 1.6.dp,
    rivetSize: Dp = 2.5.dp,
): Modifier = drawWithContent {
    drawContent()
    val w = size.width
    val h = size.height
    if (w < 16f || h < 16f) return@drawWithContent

    val len = cornerLength.toPx().coerceAtMost(minOf(w, h) * 0.25f)
    val sw = strokeWidth.toPx()
    val inset = sw * 0.7f
    val rivet = rivetSize.toPx()
    val rivetPad = inset + 3.dp.toPx()

    // Inner recessed metal hairline
    drawRect(
        color = innerShadow,
        topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
        size = Size((w - 6.dp.toPx()).coerceAtLeast(1f), (h - 6.dp.toPx()).coerceAtLeast(1f)),
        style = Stroke(width = 1.dp.toPx()),
    )

    // Four L-shaped pixel-sharp corner brackets
    // Top-left
    drawRect(color, Offset(inset, inset), Size(len, sw))
    drawRect(color, Offset(inset, inset), Size(sw, len))
    // Top-right
    drawRect(color, Offset(w - inset - len, inset), Size(len, sw))
    drawRect(color, Offset(w - inset - sw, inset), Size(sw, len))
    // Bottom-left
    drawRect(color, Offset(inset, h - inset - sw), Size(len, sw))
    drawRect(color, Offset(inset, h - inset - len), Size(sw, len))
    // Bottom-right
    drawRect(color, Offset(w - inset - len, h - inset - sw), Size(len, sw))
    drawRect(color, Offset(w - inset - sw, h - inset - len), Size(sw, len))

    // Subtle square bronze/gold corner rivets
    drawRect(color, Offset(rivetPad, rivetPad), Size(rivet, rivet))
    drawRect(color, Offset(w - rivetPad - rivet, rivetPad), Size(rivet, rivet))
    drawRect(color, Offset(rivetPad, h - rivetPad - rivet), Size(rivet, rivet))
    drawRect(color, Offset(w - rivetPad - rivet, h - rivetPad - rivet), Size(rivet, rivet))
}

/**
 * Carved obsidian-and-bronze surface frame used across menus, cards, and modals.
 */
@Composable
fun TurkicPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = BronzeBorder,
    cornerAccent: Color = GildedRim,
    containerColor: Color = CharcoalStone.copy(alpha = 0.96f),
    cornerRadius: Dp = 6.dp,
    borderWidth: Dp = 1.5.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier.turkicCornerTicks(color = cornerAccent),
    ) {
        Box(content = content)
    }
}

/**
 * Ornamental horizontal divider centered with an ancient Turkic diamond Tamga mark.
 */
@Composable
fun TamgaDivider(
    modifier: Modifier = Modifier,
    lineColor: Color = AgedBronze.copy(alpha = 0.85f),
    gemColor: Color = AntiqueGold,
    lineWidth: Dp = 44.dp,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = lineWidth, height = 1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, lineColor),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .size(12.dp)
                .drawWithContent {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val r = minOf(cx, cy) - 1f
                    val p = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                    drawPath(p, color = gemColor.copy(alpha = 0.25f))
                    drawPath(p, color = gemColor, style = Stroke(width = 1.5.dp.toPx()))
                    drawRect(
                        color = gemColor,
                        topLeft = Offset(cx - 1.5.dp.toPx(), cy - 1.5.dp.toPx()),
                        size = Size(3.dp.toPx(), 3.dp.toPx()),
                    )
                },
        )
        Box(
            modifier = Modifier
                .size(width = lineWidth, height = 1.5.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(lineColor, Color.Transparent),
                    ),
                ),
        )
    }
}

/**
 * Crisp pixel-framed metallic badge chip for status, phase, rank, and mode tags.
 */
@Composable
fun TurkicBadge(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    backgroundColor: Color = if (filled) accent else ObsidianVoid.copy(alpha = 0.86f),
    textColor: Color = if (filled) ObsidianVoid else accent,
) {
    Surface(
        shape = RoundedCornerShape(3.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, if (filled) accent else accent.copy(alpha = 0.82f)),
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/**
 * Compact obsidian progress bar with optional phase/segment ticks and metallic rim.
 */
@Composable
fun TurkicProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    borderColor: Color = BronzeBorder,
    trackColor: Color = ObsidianVoid.copy(alpha = 0.92f),
    fillStart: Color = TurquoiseGlow.copy(alpha = 0.72f),
    fillEnd: Color = AntiqueGold,
    segments: Int = 0,
) {
    val clamped = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(2.dp))
            .background(trackColor)
            .border(1.dp, borderColor, RoundedCornerShape(2.dp)),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .background(Brush.horizontalGradient(listOf(fillStart, fillEnd))),
            )
            // Subtle top specular pixel glint along filled portion
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(1.5.dp)
                    .background(Color.White.copy(alpha = 0.24f)),
            )
        }
        if (segments > 1) {
            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                repeat(segments) { idx ->
                    Box(modifier = Modifier.weight(1f).fillMaxHeight())
                    if (idx < segments - 1) {
                        Box(
                            modifier = Modifier
                                .size(width = 1.dp, height = height)
                                .background(AbyssNight.copy(alpha = 0.85f)),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Subtle top-metal highlight strip giving buttons and cards carved iron depth.
 */
fun Modifier.carvedMetalPlate(
    accent: Color = BronzeBorder,
    topColor: Color = CarvedIron,
    bottomColor: Color = CharcoalStone,
): Modifier = background(
    Brush.verticalGradient(listOf(topColor, bottomColor)),
).border(1.2.dp, accent, RoundedCornerShape(4.dp))
