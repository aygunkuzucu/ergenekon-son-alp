package com.example.ergenekon.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import kotlin.math.hypot

const val JOYSTICK_DEAD_ZONE = 0.08f

/**
 * Pure helper mapping screen-space pointer delta to dead-zoned, clamped joystick vector.
 */
fun computeJoystickVector(deltaX: Float, deltaY: Float, maxRadius: Float): Pair<Float, Float> {
    val safeRadius = maxRadius.coerceAtLeast(1f)
    val dist = hypot(deltaX, deltaY)
    val clampedX: Float
    val clampedY: Float
    if (dist > safeRadius && dist > 0.001f) {
        val ratio = safeRadius / dist
        clampedX = deltaX * ratio
        clampedY = deltaY * ratio
    } else {
        clampedX = deltaX
        clampedY = deltaY
    }
    val normX = (clampedX / safeRadius).coerceIn(-1f, 1f)
    val normY = (clampedY / safeRadius).coerceIn(-1f, 1f)
    return if (hypot(normX, normY) < JOYSTICK_DEAD_ZONE) 0f to 0f else normX to normY
}

/**
 * Responsive touch virtual joystick styled with hammered bronze bezel and glowing turquoise knob.
 * Locks onto the first active pointer for reliable multi-touch play, responds immediately on
 * press (zero touchSlop delay), applies a small dead zone, and resets cleanly on release/dispose.
 */
@Composable
fun VirtualJoystick(
    onDirectionChanged: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier,
    joystickSize: Dp = 136.dp,
    opacity: Float = 1f,
    highlighted: Boolean = false,
) {
    val strings = LocalGameStrings.current
    val latestCallback by rememberUpdatedState(onDirectionChanged)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            latestCallback(0f, 0f)
        }
    }

    val cdLabel = if (strings.language == AppLanguage.TR) "Hareket kolu" else "Movement joystick"

    Box(
        modifier = modifier
            .size(joystickSize)
            .testTag("virtual_joystick")
            .semantics { contentDescription = cdLabel }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val activePointerId = down.id
                    val maxRadius = (size.width * 0.34f).coerceAtLeast(1f)
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)

                    fun emitPosition(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius && dist > 0.001f) {
                            delta * (maxRadius / dist)
                        } else {
                            delta
                        }
                        knobOffset = clamped
                        val (nx, ny) = computeJoystickVector(delta.x, delta.y, maxRadius)
                        latestCallback(nx, ny)
                    }

                    isDragging = true
                    emitPosition(down.position)

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == activePointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            emitPosition(change.position)
                        }
                    } finally {
                        isDragging = false
                        knobOffset = Offset.Zero
                        latestCallback(0f, 0f)
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val userAlpha = if (opacity.isFinite()) opacity.coerceIn(0.35f, 1f) else 1f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val outerR = size.width * 0.44f
            val baseAlpha = (if (isDragging) 0.56f else 0.32f) * userAlpha

            // Subtle contextual tutorial highlight ring
            if (highlighted) {
                drawCircle(
                    color = Color(0xFFD9AE5F).copy(alpha = 0.85f),
                    radius = size.width * 0.49f,
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }

            // Outer translucent obsidian ring
            drawCircle(
                color = Color(0xFF04070B).copy(alpha = baseAlpha),
                radius = outerR,
                center = center,
            )
            // Subtle inner dead-zone guide ring for clear neutral feedback
            drawCircle(
                color = Color(0xFF94A3B8).copy(alpha = (if (isDragging) 0.28f else 0.14f) * userAlpha),
                radius = size.width * 0.34f * JOYSTICK_DEAD_ZONE + 6.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            // Hammered bronze rim
            drawCircle(
                color = Color(0xFFB47B38).copy(alpha = (if (isDragging) 0.92f else 0.58f) * userAlpha),
                radius = outerR,
                center = center,
                style = Stroke(width = 3.dp.toPx()),
            )
            // Subtle compass ticks
            val tickLen = 7.dp.toPx()
            val innerTick = outerR - tickLen - 4.dp.toPx()
            val tickColor = Color(0xFF22D3EE).copy(alpha = (if (isDragging) 0.78f else 0.36f) * userAlpha)
            drawLine(tickColor, Offset(center.x, center.y - outerR + 4.dp.toPx()), Offset(center.x, center.y - innerTick), 2.dp.toPx())
            drawLine(tickColor, Offset(center.x, center.y + outerR - 4.dp.toPx()), Offset(center.x, center.y + innerTick), 2.dp.toPx())
            drawLine(tickColor, Offset(center.x - outerR + 4.dp.toPx(), center.y), Offset(center.x - innerTick, center.y), 2.dp.toPx())
            drawLine(tickColor, Offset(center.x + outerR - 4.dp.toPx(), center.y), Offset(center.x + innerTick, center.y), 2.dp.toPx())

            // Inner glowing thumb knob + directional tether line while dragging
            val knobPos = center + knobOffset
            if (isDragging && (knobOffset.x != 0f || knobOffset.y != 0f)) {
                drawLine(
                    color = Color(0xFF22D3EE).copy(alpha = 0.45f * userAlpha),
                    start = center,
                    end = knobPos,
                    strokeWidth = 2.5.dp.toPx(),
                )
            }
            val knobR = size.width * 0.17f
            drawCircle(
                color = Color(0xFF0E293C).copy(alpha = (if (isDragging) 0.96f else 0.80f) * userAlpha),
                radius = knobR,
                center = knobPos,
            )
            drawCircle(
                color = Color(0xFF22D3EE).copy(alpha = (if (isDragging) 1f else 0.72f) * userAlpha),
                radius = knobR,
                center = knobPos,
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = Color(0xFFF2C94C).copy(alpha = (if (isDragging) 0.96f else 0.58f) * userAlpha),
                radius = knobR * 0.36f,
                center = knobPos,
            )
        }
    }
}
