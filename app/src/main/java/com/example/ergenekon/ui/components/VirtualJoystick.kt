package com.example.ergenekon.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * Responsive touch virtual joystick styled with hammered bronze bezel and glowing turquoise knob.
 */
@Composable
fun VirtualJoystick(
    onDirectionChanged: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(136.dp)
            .testTag("virtual_joystick")
            .semantics { contentDescription = "Movement joystick" }
            .pointerInput(Unit) {
                val maxRadius = size.width * 0.34f
                detectDragGestures(
                    onDragStart = { startOffset ->
                        isDragging = true
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val delta = startOffset - center
                        val dist = hypot(delta.x, delta.y).coerceAtLeast(0.001f)
                        val clamped = if (dist > maxRadius) delta * (maxRadius / dist) else delta
                        knobOffset = clamped
                        onDirectionChanged(clamped.x / maxRadius, clamped.y / maxRadius)
                    },
                    onDragEnd = {
                        isDragging = false
                        knobOffset = Offset.Zero
                        onDirectionChanged(0f, 0f)
                    },
                    onDragCancel = {
                        isDragging = false
                        knobOffset = Offset.Zero
                        onDirectionChanged(0f, 0f)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val delta = change.position - center
                        val dist = hypot(delta.x, delta.y).coerceAtLeast(0.001f)
                        val clamped = if (dist > maxRadius) delta * (maxRadius / dist) else delta
                        knobOffset = clamped
                        onDirectionChanged(clamped.x / maxRadius, clamped.y / maxRadius)
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val outerR = size.width * 0.44f
            val baseAlpha = if (isDragging) 0.52f else 0.30f

            // Outer translucent obsidian ring
            drawCircle(
                color = Color(0xFF07111E).copy(alpha = baseAlpha),
                radius = outerR,
                center = center,
            )
            // Hammered bronze rim
            drawCircle(
                color = Color(0xFFB47B38).copy(alpha = if (isDragging) 0.9f else 0.55f),
                radius = outerR,
                center = center,
                style = Stroke(width = 3.dp.toPx()),
            )
            // Subtle compass ticks
            val tickLen = 7.dp.toPx()
            val innerTick = outerR - tickLen - 4.dp.toPx()
            val tickColor = Color(0xFF22D3EE).copy(alpha = if (isDragging) 0.7f else 0.35f)
            drawLine(tickColor, Offset(center.x, center.y - outerR + 4.dp.toPx()), Offset(center.x, center.y - innerTick), 2.dp.toPx())
            drawLine(tickColor, Offset(center.x, center.y + outerR - 4.dp.toPx()), Offset(center.x, center.y + innerTick), 2.dp.toPx())
            drawLine(tickColor, Offset(center.x - outerR + 4.dp.toPx(), center.y), Offset(center.x - innerTick, center.y), 2.dp.toPx())
            drawLine(tickColor, Offset(center.x + outerR - 4.dp.toPx(), center.y), Offset(center.x + innerTick, center.y), 2.dp.toPx())

            // Inner glowing thumb knob
            val knobPos = center + knobOffset
            val knobR = size.width * 0.17f
            drawCircle(
                color = Color(0xFF0E293C).copy(alpha = if (isDragging) 0.95f else 0.78f),
                radius = knobR,
                center = knobPos,
            )
            drawCircle(
                color = Color(0xFF22D3EE).copy(alpha = if (isDragging) 1f else 0.7f),
                radius = knobR,
                center = knobPos,
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = Color(0xFFF2C94C).copy(alpha = if (isDragging) 0.95f else 0.55f),
                radius = knobR * 0.36f,
                center = knobPos,
            )
        }
    }
}
