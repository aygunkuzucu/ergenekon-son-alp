package com.example.ergenekon.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ergenekon.i18n.LocalGameStrings
import com.example.ergenekon.model.AppLanguage
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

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
    joystickSize: Dp = 198.dp,
    opacity: Float = 1f,
    highlighted: Boolean = false,
    enabled: Boolean = true,
) {
    val strings = LocalGameStrings.current
    val latestCallback by rememberUpdatedState(onDirectionChanged)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    val directionPath = remember { Path() }
    val drawCache = remember { JoystickDrawCache() }

    LaunchedEffect(enabled) {
        if (!enabled) {
            isDragging = false
            knobOffset = Offset.Zero
            latestCallback(0f, 0f)
        }
    }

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
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val activePointerId = down.id
                    val maxRadius = (size.width * 0.35f).coerceAtLeast(1f)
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
            drawCache.ensureDensity(density)
            val userAlpha = if (opacity.isFinite()) opacity.coerceIn(0.35f, 1f) else 1f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val outerR = size.width * 0.45f
            val baseAlpha = (if (isDragging) 0.60f else 0.34f) * userAlpha

            // Subtle contextual tutorial highlight ring
            if (highlighted) {
                drawCircle(
                    color = Color(0xFFD9AE5F).copy(alpha = 0.85f),
                    radius = size.width * 0.49f,
                    center = center,
                    style = drawCache.highlightStroke,
                )
            }

            // Outer translucent obsidian pad with soft active touch glow
            drawCircle(
                color = Color(0xFF04070B).copy(alpha = baseAlpha),
                radius = outerR,
                center = center,
            )
            if (isDragging) {
                drawCircle(
                    brush = drawCache.activeGlowBrush(center, outerR),
                    radius = outerR,
                    center = center,
                )
            }
            // Subtle inner dead-zone guide ring for clear neutral feedback
            drawCircle(
                color = Color(0xFF94A3B8).copy(alpha = (if (isDragging) 0.30f else 0.16f) * userAlpha),
                radius = size.width * 0.35f * JOYSTICK_DEAD_ZONE + 6.dp.toPx(),
                center = center,
                style = drawCache.deadZoneStroke,
            )
            // Hammered bronze rim
            drawCircle(
                color = Color(0xFFB47B38).copy(alpha = (if (isDragging) 0.95f else 0.68f) * userAlpha),
                radius = outerR,
                center = center,
                style = drawCache.outerRimStroke,
            )
            // Subtle compass ticks
            val tickLen = 9.dp.toPx()
            val innerTick = outerR - tickLen - 4.dp.toPx()
            val tickStroke = 2.4.dp.toPx()
            val tickColor = Color(0xFF22D3EE).copy(alpha = (if (isDragging) 0.84f else 0.44f) * userAlpha)
            drawLine(tickColor, Offset(center.x, center.y - outerR + 4.dp.toPx()), Offset(center.x, center.y - innerTick), tickStroke, StrokeCap.Round)
            drawLine(tickColor, Offset(center.x, center.y + outerR - 4.dp.toPx()), Offset(center.x, center.y + innerTick), tickStroke, StrokeCap.Round)
            drawLine(tickColor, Offset(center.x - outerR + 4.dp.toPx(), center.y), Offset(center.x - innerTick, center.y), tickStroke, StrokeCap.Round)
            drawLine(tickColor, Offset(center.x + outerR - 4.dp.toPx(), center.y), Offset(center.x + innerTick, center.y), tickStroke, StrokeCap.Round)

            // Inner glowing thumb knob + directional tether & outer rim arrow chevron while dragging
            val knobPos = center + knobOffset
            val dragDist = hypot(knobOffset.x, knobOffset.y)
            val deadZonePx = size.width * 0.35f * JOYSTICK_DEAD_ZONE
            if (isDragging && dragDist > deadZonePx) {
                drawLine(
                    color = Color(0xFF22D3EE).copy(alpha = 0.54f * userAlpha),
                    start = center,
                    end = knobPos,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                val angle = atan2(knobOffset.y, knobOffset.x)
                val tipR = outerR - 2.dp.toPx()
                val baseR = outerR - 12.dp.toPx()
                val spread = 0.16f
                directionPath.reset()
                directionPath.moveTo(center.x + cos(angle) * tipR, center.y + sin(angle) * tipR)
                directionPath.lineTo(center.x + cos(angle - spread) * baseR, center.y + sin(angle - spread) * baseR)
                directionPath.lineTo(center.x + cos(angle + spread) * baseR, center.y + sin(angle + spread) * baseR)
                directionPath.close()
                drawPath(
                    path = directionPath,
                    color = Color(0xFFF2C94C).copy(alpha = 0.94f * userAlpha),
                )
            }
            // Proportionally enlarged thumb knob for comfortable control on all hand sizes
            val knobR = size.width * 0.21f
            drawCircle(
                color = Color(0xFF0E293C).copy(alpha = (if (isDragging) 0.96f else 0.86f) * userAlpha),
                radius = knobR,
                center = knobPos,
            )
            drawCircle(
                color = Color(0xFF22D3EE).copy(alpha = (if (isDragging) 1f else 0.82f) * userAlpha),
                radius = knobR,
                center = knobPos,
                style = drawCache.knobRimStroke,
            )
            drawCircle(
                color = Color(0xFFD9AE5F).copy(alpha = (if (isDragging) 0.42f else 0.22f) * userAlpha),
                radius = knobR * 0.72f,
                center = knobPos,
                style = drawCache.knobInnerStroke,
            )
            drawCircle(
                color = Color(0xFFF2C94C).copy(alpha = (if (isDragging) 0.98f else 0.68f) * userAlpha),
                radius = knobR * 0.36f,
                center = knobPos,
            )
        }
    }
}

private class JoystickDrawCache {
    private var lastDensity = -1f
    private var lastCenter = Offset.Unspecified
    private var lastRadius = -1f
    private var cachedGlow: Brush? = null

    var highlightStroke: Stroke = Stroke(width = 2.5f)
        private set
    var deadZoneStroke: Stroke = Stroke(width = 1f)
        private set
    var outerRimStroke: Stroke = Stroke(width = 3.4f)
        private set
    var knobRimStroke: Stroke = Stroke(width = 3.2f)
        private set
    var knobInnerStroke: Stroke = Stroke(width = 1.2f)
        private set

    fun ensureDensity(density: Float) {
        if (density == lastDensity) return
        lastDensity = density
        highlightStroke = Stroke(width = 2.5f * density)
        deadZoneStroke = Stroke(width = 1.0f * density)
        outerRimStroke = Stroke(width = 3.4f * density)
        knobRimStroke = Stroke(width = 3.2f * density)
        knobInnerStroke = Stroke(width = 1.2f * density)
    }

    fun activeGlowBrush(center: Offset, radius: Float): Brush {
        val current = cachedGlow
        if (current != null && center == lastCenter && radius == lastRadius) return current
        lastCenter = center
        lastRadius = radius
        return Brush.radialGradient(
            0f to Color(0x3622D3EE),
            0.72f to Color(0x1222D3EE),
            1f to Color.Transparent,
            center = center,
            radius = radius.coerceAtLeast(1f),
        ).also { cachedGlow = it }
    }
}
