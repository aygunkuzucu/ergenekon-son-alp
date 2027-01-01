package com.example.ergenekon.renderer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.RegionId
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Reusable cached colors, brushes, strokes, sizes, and scratch buffers for
 * zero-allocation per-frame environment rendering across all 8 regions.
 */
internal class EnvironmentRenderCache {

    class RegionColors(cfg: RegionEnvironmentConfig) {
        val skyTop = Color(cfg.skyTopHex)
        val skyMid = Color(cfg.skyMidHex)
        val skyBottom = Color(cfg.skyBottomHex)
        val silFar = Color(cfg.silhouetteFarHex)
        val silMid = Color(cfg.silhouetteMidHex)
        val wallTrim = Color(cfg.wallTrimHex)
        val wallAccent = Color(cfg.wallAccentHex)
        val wallTop = Color(cfg.wallTopHex)
        val wallShadow = Color(cfg.wallShadowHex)
        val fog = Color(cfg.fogColorHex)
        val beam = Color(cfg.lightBeamHex)
        val particlePrimary = Color(cfg.particlePrimaryHex)
        val particleSecondary = Color(cfg.particleSecondaryHex)
        val ambientOverlay = Color(cfg.ambientOverlayHex)
        val glowOuter = Color(cfg.glowOuterHex)
        val glowInner = Color(cfg.glowInnerHex)
        val previewSkyStops = listOf(skyTop, skyMid, skyBottom)
        // True soft feathered radial glow (unit radius 1f, positioned/scaled via withTransform)
        val softPropGlowBrush: Brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to glowInner,
                0.42f to glowOuter,
                1.0f to Color.Transparent,
            ),
            center = Offset.Zero,
            radius = 1f,
        )
        // Soft vertical-gradient fog band (fades softly at top and bottom, no hard rectangle edge)
        val softFogBandBrush: Brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.35f to fog.copy(alpha = cfg.fogAlpha.coerceIn(0f, 0.085f)),
                0.65f to fog.copy(alpha = cfg.fogAlpha.coerceIn(0f, 0.085f) * 0.85f),
                1.0f to Color.Transparent,
            ),
            startY = 0f,
            endY = 1f,
        )
        // Feathered horizontal gradient for diagonal light shafts (unit width 0..1, zero hard edges)
        val softBeamBandBrush: Brush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.28f to beam.copy(alpha = 0.55f),
                0.50f to beam,
                0.72f to beam.copy(alpha = 0.55f),
                1.0f to Color.Transparent,
            ),
            startX = 0f,
            endX = 1f,
        )
        // Feathered vertical gradient for aurora/horizon atmospheric wash (unit height 0..1)
        val softTopWashBrush: Brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to beam,
                0.45f to beam.copy(alpha = 0.42f),
                1.0f to Color.Transparent,
            ),
            startY = 0f,
            endY = 1f,
        )
        // Subtle horizon crown rim highlights for clean far/mid atmospheric separation
        val rimFar = beam.copy(alpha = 0.13f)
        val rimMid = wallAccent.copy(alpha = 0.20f)
        // Layered aurora secondary shimmer ribbon brush
        val auroraSecondaryBrush: Brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.35f to particleSecondary.copy(alpha = 0.11f),
                0.65f to beam.copy(alpha = 0.14f),
                1.0f to Color.Transparent,
            ),
            startY = 0f,
            endY = 1f,
        )
    }

    private val colorsByRegion = Array(RegionId.entries.size) { idx ->
        RegionColors(RegionEnvironmentCatalog.forRegion(RegionId.entries[idx]))
    }

    private val cachedSkyBrushes = arrayOfNulls<Brush>(RegionId.entries.size)
    private var cachedSkyHeight = -1f
    private val cachedPreviewSkyBrushes = arrayOfNulls<Brush>(RegionId.entries.size)
    private var cachedPreviewSkyHeight = -1f

    // Shared warm orange firelight brush for intentional sanctuary/pathway torches (zero allocs)
    val warmTorchGlowBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0x46FDBA74),
            0.35f to Color(0x2AEA580C),
            0.70f to Color(0x109A3412),
            1.0f to Color.Transparent,
        ),
        center = Offset.Zero,
        radius = 1f,
    )
    // Shared subtle ground spill right beneath lit torch stone pedestals
    val warmGroundSpillBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0x24FB923C),
            0.55f to Color(0x0E9A3412),
            1.0f to Color.Transparent,
        ),
        center = Offset.Zero,
        radius = 1f,
    )
    // Very faint localized monument rune sheen (replaces giant hard cyan obelisk circles)
    val subtleRuneSheenBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0x2267E8F9),
            0.50f to Color(0x0C0E7490),
            1.0f to Color.Transparent,
        ),
        center = Offset.Zero,
        radius = 1f,
    )
    // Cached soft horizon glow brushes (unit radius 1f)
    val moonlightHaloBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0x24CCFBF1),
            0.38f to Color(0x0E5EEAD4),
            1.0f to Color.Transparent,
        ),
        center = Offset.Zero,
        radius = 1f,
    )
    val sunsetHaloBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0x36F59E0B),
            0.40f to Color(0x1EEA580C),
            1.0f to Color.Transparent,
        ),
        center = Offset.Zero,
        radius = 1f,
    )
    val eclipseHaloBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0x1CC084FC),
            0.55f to Color(0x0C7E22CE),
            1.0f to Color.Transparent,
        ),
        center = Offset.Zero,
        radius = 1f,
    )
    val volcanicHaloBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0x2AEA580C),
            0.50f to Color(0x149A3412),
            1.0f to Color.Transparent,
        ),
        center = Offset.Zero,
        radius = 1f,
    )
    val crimsonHaloBrush: Brush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color(0x26FB7185),
            0.50f to Color(0x129F1239),
            1.0f to Color.Transparent,
        ),
        center = Offset.Zero,
        radius = 1f,
    )

    val propScratch = ArrayList<EnvPropPlacement>(48)
    val shadowColor = Color(0x68000000)
    val deepShadowColor = Color(0x99000000)
    val innerRimShadow = Color(0x55000000)
    // Soft unit-scaled directional AO brushes for all 4 perimeter arena walls
    val wallAoTopBrush: Brush = Brush.verticalGradient(
        colorStops = arrayOf(0.0f to Color(0x6E000000), 1.0f to Color.Transparent),
        startY = 0f,
        endY = 1f,
    )
    val wallAoBottomBrush: Brush = Brush.verticalGradient(
        colorStops = arrayOf(0.0f to Color.Transparent, 1.0f to Color(0x6E000000)),
        startY = 0f,
        endY = 1f,
    )
    val wallAoLeftBrush: Brush = Brush.horizontalGradient(
        colorStops = arrayOf(0.0f to Color(0x68000000), 1.0f to Color.Transparent),
        startX = 0f,
        endX = 1f,
    )
    val wallAoRightBrush: Brush = Brush.horizontalGradient(
        colorStops = arrayOf(0.0f to Color.Transparent, 1.0f to Color(0x68000000)),
        startX = 0f,
        endX = 1f,
    )
    val stroke3 = Stroke(width = 3f)
    val stroke2 = Stroke(width = 2f)

    val tileSizeInt = IntSize(GameConfig.TILE_SIZE.toInt(), GameConfig.TILE_SIZE.toInt())
    val propSizeInt = IntSize(64, 64)
    val propSizeTallInt = IntSize(68, 72)
    val wallTileSizeInt = IntSize(64, 64)
    val previewTileSizeInt = IntSize(28, 28)
    val previewPropSizeInt = IntSize(36, 36)

    // Pre-allocated arena perimeter bastion geometry (zero per-frame allocations)
    val wallCornerSize = Size(GameConfig.ARENA_WALL_THICKNESS + 16f, GameConfig.ARENA_WALL_THICKNESS + 16f)
    val wallInnerCornerSize = Size(GameConfig.ARENA_WALL_THICKNESS - 8f, GameConfig.ARENA_WALL_THICKNESS - 8f)
    val wallAccentSize = Size(12f, 12f)
    val wallCornerOffsets = arrayOf(
        Offset(-GameConfig.ARENA_HALF_WIDTH, -GameConfig.ARENA_HALF_HEIGHT),
        Offset(GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 16f, -GameConfig.ARENA_HALF_HEIGHT),
        Offset(-GameConfig.ARENA_HALF_WIDTH, GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 16f),
        Offset(
            GameConfig.ARENA_HALF_WIDTH - GameConfig.ARENA_WALL_THICKNESS - 16f,
            GameConfig.ARENA_HALF_HEIGHT - GameConfig.ARENA_WALL_THICKNESS - 16f,
        ),
    )

    val previewPropXFractions = floatArrayOf(0.14f, 0.50f, 0.84f)
    val previewPropVariants = intArrayOf(0, 2, 1)

    fun colorsFor(regionId: RegionId): RegionColors = colorsByRegion[regionId.ordinal]

    fun skyBrush(regionId: RegionId, height: Float): Brush {
        val safeH = height.coerceAtLeast(1f)
        if (safeH != cachedSkyHeight) {
            cachedSkyHeight = safeH
            for (i in cachedSkyBrushes.indices) cachedSkyBrushes[i] = null
        }
        val idx = regionId.ordinal
        return cachedSkyBrushes[idx] ?: Brush.verticalGradient(
            colors = colorsByRegion[idx].previewSkyStops,
            startY = 0f,
            endY = safeH,
        ).also { cachedSkyBrushes[idx] = it }
    }

    fun previewSkyBrush(regionId: RegionId, groundY: Float): Brush {
        val safeH = groundY.coerceAtLeast(1f)
        if (safeH != cachedPreviewSkyHeight) {
            cachedPreviewSkyHeight = safeH
            for (i in cachedPreviewSkyBrushes.indices) cachedPreviewSkyBrushes[i] = null
        }
        val idx = regionId.ordinal
        return cachedPreviewSkyBrushes[idx] ?: Brush.verticalGradient(
            colors = colorsByRegion[idx].previewSkyStops,
            startY = 0f,
            endY = safeH,
        ).also { cachedPreviewSkyBrushes[idx] = it }
    }
}

/**
 * Layer 1 — Screen-space sky gradient, distant layered silhouettes (read-only
 * parallax derived from cameraX/cameraY), and signature sky landmarks.
 */
internal fun DrawScope.drawEnvironmentBackdrop(
    w: Float,
    h: Float,
    camX: Float,
    camY: Float,
    worldTime: Float,
    config: RegionEnvironmentConfig,
    cache: EnvironmentRenderCache,
) {
    val cols = cache.colorsFor(config.regionId)
    drawRect(brush = cache.skyBrush(config.regionId, h), size = size)

    val farShift = (-camX * 0.04f) % 240f
    val midShift = (-camX * 0.08f) % 180f
    val horizonY = h * 0.52f + (-camY * 0.025f).coerceIn(-24f, 24f)

    // Distant celestial/atmospheric light source behind silhouettes (soft radial gradients, no hard circles)
    when (config.horizonKind) {
        HorizonKind.ANCIENT_FOREST -> {
            val mx = w * 0.72f
            val my = horizonY - h * 0.22f
            val mr = h * 0.24f
            withTransform({ translate(mx, my); scale(mr, mr, pivot = Offset.Zero) }) {
                drawCircle(brush = cache.moonlightHaloBrush, radius = 1f, center = Offset.Zero)
            }
            drawCircle(
                color = Color(0x28CCFBF1),
                radius = h * 0.055f,
                center = Offset(mx, my),
            )
        }
        HorizonKind.ICE_CLIFFS_AURORA -> {
            // Layered soft-feathered aurora curtains shimmering gently across upper sky
            val wave = sin(worldTime * 0.55f) * 16f
            withTransform({
                translate(left = -w * 0.05f, top = h * 0.07f + wave * 0.6f)
                rotate(degrees = 4.5f, pivot = Offset(w * 0.5f, 0f))
                scale(scaleX = w * 1.1f, scaleY = (h * 0.14f).coerceAtLeast(36f), pivot = Offset.Zero)
            }) {
                drawRect(brush = cols.auroraSecondaryBrush, size = Size(1f, 1f))
            }
            withTransform({
                translate(left = -w * 0.05f, top = h * 0.15f - wave * 0.5f)
                rotate(degrees = -3.8f, pivot = Offset(w * 0.5f, 0f))
                scale(scaleX = w * 1.1f, scaleY = (h * 0.11f).coerceAtLeast(28f), pivot = Offset.Zero)
            }) {
                drawRect(brush = cols.auroraSecondaryBrush, size = Size(1f, 1f))
            }
            // Subtle vertical pixel-crisp shimmer ribs along upper aurora
            val ribCount = 7
            for (r in 0 until ribCount) {
                val frac = (r + 0.5f) / ribCount
                val rx = w * frac + sin(worldTime * 0.4f + r * 1.3f) * 14f
                val ry = h * 0.10f + cos(worldTime * 0.6f + r * 0.9f) * 8f
                val rAlpha = (0.045f + 0.03f * sin(worldTime * 1.1f + r * 1.7f)).coerceIn(0f, 0.08f)
                withTransform({
                    translate(left = rx, top = ry)
                    scale(scaleX = 28f, scaleY = (h * 0.18f).coerceAtLeast(40f), pivot = Offset.Zero)
                }) {
                    drawRect(brush = cols.softTopWashBrush, alpha = rAlpha, size = Size(1f, 1f))
                }
            }
        }
        HorizonKind.RED_STEPPE_SUNSET -> {
            val sx = w * 0.5f
            val sy = horizonY - 14f
            val sr = h * 0.34f
            withTransform({ translate(sx, sy); scale(sr, sr, pivot = Offset.Zero) }) {
                drawCircle(brush = cache.sunsetHaloBrush, radius = 1f, center = Offset.Zero)
            }
        }
        HorizonKind.SHADOW_RUINS -> {
            val ex = w * 0.5f
            val ey = horizonY - h * 0.16f
            val er = h * 0.20f
            withTransform({ translate(ex, ey); scale(er, er, pivot = Offset.Zero) }) {
                drawCircle(brush = cache.eclipseHaloBrush, radius = 1f, center = Offset.Zero)
            }
            drawCircle(
                color = cols.skyTop,
                radius = h * 0.085f,
                center = Offset(ex, ey),
            )
        }
        HorizonKind.VOLCANIC_CALDERAS -> {
            val pulse = 0.85f + 0.15f * sin(worldTime * 1.9f)
            val vr = h * 0.32f * pulse
            withTransform({ translate(w * 0.5f, horizonY + 14f); scale(vr, vr, pivot = Offset.Zero) }) {
                drawCircle(brush = cache.volcanicHaloBrush, radius = 1f, center = Offset.Zero)
            }
        }
        HorizonKind.CURSED_SWAMP -> {
            withTransform({ translate(0f, horizonY - 34f); scale(w, 78f, pivot = Offset.Zero) }) {
                drawRect(brush = cols.softFogBandBrush, size = Size(1f, 1f))
            }
        }
        HorizonKind.CELESTIAL_PALACE -> {
            // Periodic subtle distant sky lightning flash
            val cycle = (worldTime * 0.28f) % 1f
            val flash = if (cycle > 0.94f) ((cycle - 0.94f) / 0.06f) else 0f
            if (flash > 0.01f) {
                drawRect(color = Color(0xFFE0F2FE).copy(alpha = flash * 0.12f), size = size)
            }
            // Layered cloud horizon strip
            var cx = farShift - 160f
            while (cx < w + 180f) {
                drawRect(
                    color = cols.fog.copy(alpha = 0.12f),
                    topLeft = Offset(cx, horizonY - 22f),
                    size = Size(132f, 22f),
                )
                drawRect(
                    color = cols.fog.copy(alpha = 0.09f),
                    topLeft = Offset(cx + 22f, horizonY - 34f),
                    size = Size(78f, 14f),
                )
                cx += 180f
            }
        }
        HorizonKind.ERLIK_THRONE_CITADEL -> {
            val pulse = 0.82f + 0.18f * sin(worldTime * 1.6f)
            val cr = h * 0.30f * pulse
            withTransform({ translate(w * 0.5f, horizonY - h * 0.08f); scale(cr, cr, pivot = Offset.Zero) }) {
                drawCircle(brush = cache.crimsonHaloBrush, radius = 1f, center = Offset.Zero)
            }
        }
    }

    // Far & mid pixel-stepped silhouette bands (crisp rectangular pixel architecture + subtle rim light)
    drawHorizonSilhouetteBand(w, h, horizonY, farShift, 120f, cols.silFar, config.horizonKind, isMid = false, rimColor = cols.rimFar)
    drawHorizonSilhouetteBand(w, h, horizonY + 22f, midShift, 90f, cols.silMid, config.horizonKind, isMid = true, rimColor = cols.rimMid)
}

private fun DrawScope.drawHorizonSilhouetteBand(
    w: Float,
    h: Float,
    baseY: Float,
    shift: Float,
    stepW: Float,
    color: Color,
    kind: HorizonKind,
    isMid: Boolean,
    rimColor: Color = Color.Transparent,
) {
    drawRect(color = color, topLeft = Offset(0f, baseY), size = Size(w, (h - baseY).coerceAtLeast(0f)))
    val drawRim = rimColor.alpha > 0.005f
    val rimH = if (isMid) 2.5f else 2f
    var x = shift - stepW * 2f
    var idx = 0
    val scaleH = if (isMid) 0.72f else 1.0f
    while (x < w + stepW * 2f) {
        val hSeed = RegionEnvironmentCatalog.envTileHash(idx, if (isMid) 2 else 1, kind.ordinal + 3)
        val peakH = (48f + (hSeed and 0x3F).toFloat() * 1.4f) * scaleH
        when (kind) {
            HorizonKind.ANCIENT_FOREST -> {
                // Stepped pine/ancient tree canopy silhouette
                drawRect(color, Offset(x + stepW * 0.42f, baseY - peakH * 0.35f), Size(stepW * 0.16f, peakH * 0.35f))
                drawRect(color, Offset(x + stepW * 0.16f, baseY - peakH * 0.65f), Size(stepW * 0.68f, peakH * 0.34f))
                drawRect(color, Offset(x + stepW * 0.28f, baseY - peakH * 0.92f), Size(stepW * 0.44f, peakH * 0.30f))
                drawRect(color, Offset(x + stepW * 0.40f, baseY - peakH * 1.08f), Size(stepW * 0.20f, peakH * 0.18f))
                if (drawRim) {
                    drawRect(rimColor, Offset(x + stepW * 0.40f, baseY - peakH * 1.08f), Size(stepW * 0.20f, rimH))
                    drawRect(rimColor, Offset(x + stepW * 0.28f, baseY - peakH * 0.92f), Size(stepW * 0.12f, rimH))
                }
            }
            HorizonKind.ICE_CLIFFS_AURORA,
            HorizonKind.VOLCANIC_CALDERAS,
            -> {
                // Crisp jagged pixel-stepped mountain peaks
                drawRect(color, Offset(x, baseY - peakH * 0.42f), Size(stepW * 0.98f, peakH * 0.42f))
                drawRect(color, Offset(x + stepW * 0.15f, baseY - peakH * 0.76f), Size(stepW * 0.68f, peakH * 0.36f))
                drawRect(color, Offset(x + stepW * 0.32f, baseY - peakH), Size(stepW * 0.34f, peakH * 0.26f))
                if (drawRim) {
                    drawRect(rimColor, Offset(x + stepW * 0.32f, baseY - peakH), Size(stepW * 0.34f, rimH))
                    drawRect(rimColor, Offset(x + stepW * 0.15f, baseY - peakH * 0.76f), Size(stepW * 0.18f, rimH))
                }
            }
            HorizonKind.RED_STEPPE_SUNSET -> {
                // Flat-topped steppe mesas & distant crags
                drawRect(color, Offset(x, baseY - peakH * 0.55f), Size(stepW * 0.92f, peakH * 0.55f))
                if ((hSeed and 3) == 0) {
                    drawRect(color, Offset(x + stepW * 0.18f, baseY - peakH * 0.85f), Size(stepW * 0.52f, peakH * 0.32f))
                    if (drawRim) {
                        drawRect(rimColor, Offset(x + stepW * 0.18f, baseY - peakH * 0.85f), Size(stepW * 0.52f, rimH))
                    }
                } else if (drawRim) {
                    drawRect(rimColor, Offset(x, baseY - peakH * 0.55f), Size(stepW * 0.92f, rimH))
                }
            }
            HorizonKind.SHADOW_RUINS,
            HorizonKind.ERLIK_THRONE_CITADEL,
            -> {
                // Monumental dark spires & citadel battlements
                drawRect(color, Offset(x + stepW * 0.10f, baseY - peakH * 0.55f), Size(stepW * 0.80f, peakH * 0.55f))
                if ((idx and 1) == 0) {
                    drawRect(color, Offset(x + stepW * 0.32f, baseY - peakH * 1.15f), Size(stepW * 0.36f, peakH * 0.62f))
                    drawRect(color, Offset(x + stepW * 0.42f, baseY - peakH * 1.38f), Size(stepW * 0.16f, peakH * 0.25f))
                    if (drawRim) {
                        drawRect(rimColor, Offset(x + stepW * 0.42f, baseY - peakH * 1.38f), Size(stepW * 0.16f, rimH))
                    }
                } else if (drawRim) {
                    drawRect(rimColor, Offset(x + stepW * 0.10f, baseY - peakH * 0.55f), Size(stepW * 0.80f, rimH))
                }
            }
            HorizonKind.CELESTIAL_PALACE -> {
                // Floating citadel tower blocks
                drawRect(color, Offset(x + stepW * 0.14f, baseY - peakH * 0.60f), Size(stepW * 0.72f, peakH * 0.60f))
                drawRect(color, Offset(x + stepW * 0.28f, baseY - peakH * 0.96f), Size(stepW * 0.44f, peakH * 0.38f))
                drawRect(color, Offset(x + stepW * 0.40f, baseY - peakH * 1.18f), Size(stepW * 0.20f, peakH * 0.24f))
                if (drawRim) {
                    drawRect(rimColor, Offset(x + stepW * 0.40f, baseY - peakH * 1.18f), Size(stepW * 0.20f, rimH))
                    drawRect(rimColor, Offset(x + stepW * 0.28f, baseY - peakH * 0.96f), Size(stepW * 0.14f, rimH))
                }
            }
            HorizonKind.CURSED_SWAMP -> {
                // Low gnarled tree wall & crooked trunks
                drawRect(color, Offset(x, baseY - peakH * 0.30f), Size(stepW, peakH * 0.30f))
                drawRect(color, Offset(x + stepW * 0.26f, baseY - peakH * 0.78f), Size(stepW * 0.14f, peakH * 0.50f))
                drawRect(color, Offset(x + stepW * 0.12f, baseY - peakH * 0.68f), Size(stepW * 0.46f, peakH * 0.14f))
                if (drawRim) {
                    drawRect(rimColor, Offset(x + stepW * 0.12f, baseY - peakH * 0.68f), Size(stepW * 0.46f, rimH))
                }
            }
        }
        x += stepW
        idx++
    }
}

/**
 * Layer 2 — Crisp viewport-culled 64x64 pixel-art ground tiles (4 deterministic
 * variants per region, FilterQuality.None, zero per-frame allocations).
 */
internal fun DrawScope.drawEnvironmentFloorTiles(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    regionId: RegionId,
    envAtlas: EnvironmentAtlas,
    cache: EnvironmentRenderCache,
) {
    val tile = GameConfig.TILE_SIZE
    val minTx = floor(viewLeft.coerceAtLeast(-GameConfig.ARENA_HALF_WIDTH) / tile).toInt()
    val maxTx = floor(viewRight.coerceAtMost(GameConfig.ARENA_HALF_WIDTH - 1f) / tile).toInt()
    val minTy = floor(viewTop.coerceAtLeast(-GameConfig.ARENA_HALF_HEIGHT) / tile).toInt()
    val maxTy = floor(viewBottom.coerceAtMost(GameConfig.ARENA_HALF_HEIGHT - 1f) / tile).toInt()

    val tiles = envAtlas.forRegion(regionId).floorTiles
    val regionOrdinal = regionId.ordinal
    val dstSize = cache.tileSizeInt

    for (ty in minTy..maxTy) {
        val py = (ty * tile).toInt()
        for (tx in minTx..maxTx) {
            val variant = RegionEnvironmentCatalog.selectFloorTileVariant(tx, ty, regionOrdinal)
                .coerceIn(0, tiles.lastIndex)
            drawImage(
                image = tiles[variant],
                dstOffset = IntOffset((tx * tile).toInt(), py),
                dstSize = dstSize,
                filterQuality = FilterQuality.None,
            )
        }
    }
}

/**
 * Layer 3 & 4 — Deterministic, bounded pixel-art environmental props with
 * contact shadows and localized ambient glow pools.
 */
internal fun DrawScope.drawEnvironmentDecorations(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    worldTime: Float,
    config: RegionEnvironmentConfig,
    envAtlas: EnvironmentAtlas,
    cache: EnvironmentRenderCache,
) {
    val scratch = cache.propScratch
    val count = RegionEnvironmentCatalog.collectVisibleProps(
        config = config,
        viewLeft = viewLeft - 64f,
        viewRight = viewRight + 64f,
        viewTop = viewTop - 64f,
        viewBottom = viewBottom + 64f,
        out = scratch,
    )
    val sprites = envAtlas.forRegion(config.regionId).props
    val cols = cache.colorsFor(config.regionId)
    val dstSize = cache.propSizeInt

    for (i in 0 until count) {
        val p = scratch[i]
        val x = p.worldX
        val y = p.worldY
        val sc = p.scale

        // Grounded pixel contact shadow sized proportionally to prop scale & type
        val shadowW = (if (p.variant == 0 || p.variant == 1) 52f else 38f) * sc
        val shadowH = (if (p.variant == 0) 16f else 12f) * sc
        drawOval(
            color = cache.shadowColor,
            topLeft = Offset(x - shadowW * 0.5f, y + 10f * sc),
            size = Size(shadowW, shadowH),
        )

        // Selective soft feathered light spill ONLY for emissive sources (never trees/rocks!)
        if (p.hasGlow && p.glowRadius > 0f) {
            val pulse = 0.88f + 0.12f * sin(worldTime * 2.4f + p.phase)
            val r = p.glowRadius * pulse
            withTransform({
                translate(left = x, top = y + p.glowOffsetY)
                scale(scaleX = r, scaleY = r, pivot = Offset.Zero)
            }) {
                drawCircle(
                    brush = cols.softPropGlowBrush,
                    radius = 1f,
                    center = Offset.Zero,
                )
            }
        }

        val img = sprites[p.variant.coerceIn(0, sprites.lastIndex)]
        val ox = (x - 32f).roundToInt()
        val oy = (y - 42f).roundToInt()
        val sx = if (p.flipX) -sc else sc
        if (p.flipX || sc != 1f) {
            withTransform({
                scale(scaleX = sx, scaleY = sc, pivot = Offset(x, y + 16f))
            }) {
                drawImage(
                    image = img,
                    dstOffset = IntOffset(ox, oy),
                    dstSize = dstSize,
                    filterQuality = FilterQuality.None,
                )
            }
        } else {
            drawImage(
                image = img,
                dstOffset = IntOffset(ox, oy),
                dstSize = dstSize,
                filterQuality = FilterQuality.None,
            )
        }
    }
}

/**
 * Layer 4b — Repeating pixel-art perimeter walls with beveled rims, inner shadow
 * depth, and carved monument corner bastions themed per region.
 */
internal fun DrawScope.drawEnvironmentWalls(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    config: RegionEnvironmentConfig,
    envAtlas: EnvironmentAtlas,
    cache: EnvironmentRenderCache,
) {
    val hw = GameConfig.ARENA_HALF_WIDTH
    val hh = GameConfig.ARENA_HALF_HEIGHT
    val t = GameConfig.ARENA_WALL_THICKNESS
    val wallTile = envAtlas.forRegion(config.regionId).wallTile
    val cols = cache.colorsFor(config.regionId)
    val tileW = 64f
    val dstSize = cache.wallTileSizeInt

    val drawTop = viewTop <= -hh + t + 24f
    val drawBottom = viewBottom >= hh - t - 24f
    val drawLeft = viewLeft <= -hw + t + 24f
    val drawRight = viewRight >= hw - t - 24f

    // Early exit when camera is strictly inside open arena interior
    if (!drawTop && !drawBottom && !drawLeft && !drawRight) return

    val minX = (floor((viewLeft - tileW).coerceAtLeast(-hw) / tileW) * tileW).coerceAtLeast(-hw)
    val maxX = viewRight.coerceAtMost(hw - 1f)
    if (drawTop || drawBottom) {
        val topY = (-hh).roundToInt()
        val bottomY = (hh - t).roundToInt()
        var x = minX
        while (x <= maxX) {
            val xi = x.roundToInt()
            if (drawTop) {
                drawImage(wallTile, dstOffset = IntOffset(xi, topY), dstSize = dstSize, filterQuality = FilterQuality.None)
            }
            if (drawBottom) {
                drawImage(wallTile, dstOffset = IntOffset(xi, bottomY), dstSize = dstSize, filterQuality = FilterQuality.None)
            }
            x += tileW
        }
    }

    val minY = (floor((viewTop - tileW).coerceAtLeast(-hh + t) / tileW) * tileW).coerceAtLeast(-hh + t)
    val maxY = viewBottom.coerceAtMost(hh - t - 1f)
    if (drawLeft || drawRight) {
        val leftX = (-hw).roundToInt()
        val rightX = (hw - t).roundToInt()
        var y = minY
        while (y <= maxY) {
            val yi = y.roundToInt()
            if (drawLeft) {
                drawImage(wallTile, dstOffset = IntOffset(leftX, yi), dstSize = dstSize, filterQuality = FilterQuality.None)
            }
            if (drawRight) {
                drawImage(wallTile, dstOffset = IntOffset(rightX, yi), dstSize = dstSize, filterQuality = FilterQuality.None)
            }
            y += tileW
        }
    }

    // Soft inner ambient occlusion shadow cast by all 4 perimeter walls onto the arena edge
    val innerW = (hw - t) * 2f
    val innerH = (hh - t) * 2f
    if (drawTop) {
        withTransform({
            translate(left = -hw + t, top = -hh + t)
            scale(scaleX = innerW, scaleY = 28f, pivot = Offset.Zero)
        }) {
            drawRect(brush = cache.wallAoTopBrush, size = Size(1f, 1f))
        }
    }
    if (drawBottom) {
        withTransform({
            translate(left = -hw + t, top = hh - t - 28f)
            scale(scaleX = innerW, scaleY = 28f, pivot = Offset.Zero)
        }) {
            drawRect(brush = cache.wallAoBottomBrush, size = Size(1f, 1f))
        }
    }
    if (drawLeft) {
        withTransform({
            translate(left = -hw + t, top = -hh + t)
            scale(scaleX = 24f, scaleY = innerH, pivot = Offset.Zero)
        }) {
            drawRect(brush = cache.wallAoLeftBrush, size = Size(1f, 1f))
        }
    }
    if (drawRight) {
        withTransform({
            translate(left = hw - t - 24f, top = -hh + t)
            scale(scaleX = 24f, scaleY = innerH, pivot = Offset.Zero)
        }) {
            drawRect(brush = cache.wallAoRightBrush, size = Size(1f, 1f))
        }
    }

    // Crisp regional trim border
    drawRect(
        color = cols.wallTrim,
        topLeft = Offset(-hw + t, -hh + t),
        size = Size((hw - t) * 2f, (hh - t) * 2f),
        style = cache.stroke3,
    )

    // Carved 4-corner monument bastions with glowing rune studs (culled if off-screen)
    val cornerSize = cache.wallCornerSize
    val innerCorner = cache.wallInnerCornerSize
    val accentSize = cache.wallAccentSize
    val cOff = cache.wallCornerOffsets
    for (i in cOff.indices) {
        val pos = cOff[i]
        if (pos.x + cornerSize.width < viewLeft || pos.x > viewRight ||
            pos.y + cornerSize.height < viewTop || pos.y > viewBottom
        ) {
            continue
        }
        drawRect(cols.wallShadow, pos, cornerSize)
        drawRect(cols.wallTop, Offset(pos.x + 12f, pos.y + 12f), innerCorner)
        drawRect(cols.wallTrim, pos, cornerSize, style = cache.stroke3)
        drawRect(
            cols.wallAccent,
            Offset(pos.x + cornerSize.width * 0.5f - 6f, pos.y + cornerSize.height * 0.5f - 6f),
            accentSize,
        )
    }
}

/**
 * Layer 5 — Restrained world-space atmospheric mist, light rays, and pixel-crisp
 * ambient particles strictly driven by `worldTime` (freezes on pause/clear/over).
 */
internal fun DrawScope.drawEnvironmentAtmosphere(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    worldTime: Float,
    config: RegionEnvironmentConfig,
    cache: EnvironmentRenderCache,
) {
    val cols = cache.colorsFor(config.regionId)

    // 1. Subtle drifting feathered mist bands (soft vertical gradient — never hard rectangular boxes)
    val fogDrift = (worldTime * 18f) % 420f
    val viewW = (viewRight - viewLeft).coerceAtLeast(1f)
    val bandY1 = viewTop + (viewBottom - viewTop) * 0.24f
    val bandY2 = viewTop + (viewBottom - viewTop) * 0.68f
    withTransform({
        translate(left = viewLeft - 200f + fogDrift, top = bandY1)
        scale(scaleX = viewW * 0.72f, scaleY = 128f, pivot = Offset.Zero)
    }) {
        drawRect(brush = cols.softFogBandBrush, size = Size(1f, 1f))
    }
    withTransform({
        translate(left = viewRight - viewW * 0.62f - fogDrift * 0.55f, top = bandY2)
        scale(scaleX = viewW * 0.66f, scaleY = 140f, pivot = Offset.Zero)
    }) {
        drawRect(brush = cols.softFogBandBrush, size = Size(1f, 1f))
    }

    // 2. Bounded pixel-crisp ambient particles anchored in world space
    val cell = 240f
    val minCx = floor(viewLeft / cell).toInt()
    val maxCx = floor(viewRight / cell).toInt()
    val minCy = floor(viewTop / cell).toInt()
    val maxCy = floor(viewBottom / cell).toInt()
    var emitted = 0
    val maxParticles = config.maxAmbientParticlesPerViewport

    for (cy in minCy..maxCy) {
        if (emitted >= maxParticles) break
        for (cx in minCx..maxCx) {
            if (emitted >= maxParticles) break
            val sample = RegionEnvironmentCatalog.computeAmbientSample(cx, cy, worldTime, config)
            val color = if (sample.isSecondary) cols.particleSecondary else cols.particlePrimary
            if (sample.streakDx != 0f || sample.streakDy != 0f) {
                drawLine(
                    color = color.copy(alpha = sample.alpha),
                    start = Offset(sample.x, sample.y),
                    end = Offset(sample.x + sample.streakDx, sample.y + sample.streakDy),
                    strokeWidth = sample.sizePx,
                    cap = StrokeCap.Square,
                )
            } else {
                // Crisp pixel square matching 16-bit aesthetic
                drawRect(
                    color = color.copy(alpha = sample.alpha),
                    topLeft = Offset(sample.x, sample.y),
                    size = Size(sample.sizePx, sample.sizePx),
                )
            }
            emitted++
        }
    }

    // 3. Restrained regional ambient tint (capped <= 0.08f so hazards/bosses remain clear)
    val tintAlpha = config.ambientOverlayAlpha.coerceIn(0f, 0.08f)
    if (tintAlpha > 0.005f) {
        drawRect(
            color = cols.ambientOverlay.copy(alpha = tintAlpha),
            topLeft = Offset(viewLeft, viewTop),
            size = Size(viewRight - viewLeft, viewBottom - viewTop),
        )
    }
}

/**
 * Screen-space restrained diagonal light shafts (moonlight / aurora / sunset /
 * divine rays / crimson throne beams) drawn softly over the arena without obscuring actors.
 */
internal fun DrawScope.drawEnvironmentLightShafts(
    w: Float,
    h: Float,
    worldTime: Float,
    config: RegionEnvironmentConfig,
    cache: EnvironmentRenderCache,
) {
    if (w <= 0f || h <= 0f || !w.isFinite() || !h.isFinite()) return
    val cols = cache.colorsFor(config.regionId)
    val alpha = (config.lightBeamAlpha * (0.85f + 0.15f * sin(worldTime * 0.9f))).coerceIn(0f, 0.075f)
    if (alpha <= 0.005f) return

    when (config.atmosphereKind) {
        AtmosphereKind.MOONLIGHT_FOG_SPORES,
        AtmosphereKind.DIVINE_RAYS_STORM,
        AtmosphereKind.SUNSET_DUST_WIND,
        -> {
            // Soft feathered angled light shafts sweeping across upper viewport (no hard edges)
            withTransform({
                rotate(degrees = -18f, pivot = Offset(w * 0.5f, 0f))
            }) {
                withTransform({
                    translate(left = w * 0.10f, top = -h * 0.12f)
                    scale(scaleX = w * 0.18f, scaleY = h * 1.22f, pivot = Offset.Zero)
                }) {
                    drawRect(brush = cols.softBeamBandBrush, alpha = alpha, size = Size(1f, 1f))
                }
                withTransform({
                    translate(left = w * 0.54f, top = -h * 0.12f)
                    scale(scaleX = w * 0.24f, scaleY = h * 1.22f, pivot = Offset.Zero)
                }) {
                    drawRect(brush = cols.softBeamBandBrush, alpha = alpha * 0.90f, size = Size(1f, 1f))
                }
            }
        }
        AtmosphereKind.CRIMSON_FOG_EMBERS -> {
            withTransform({
                translate(left = w * 0.26f, top = 0f)
                scale(scaleX = w * 0.48f, scaleY = h * 0.62f, pivot = Offset.Zero)
            }) {
                drawRect(brush = cols.softBeamBandBrush, alpha = alpha, size = Size(1f, 1f))
            }
        }
        AtmosphereKind.AURORA_FROST_SNOW -> {
            withTransform({
                scale(scaleX = w, scaleY = h * 0.26f, pivot = Offset.Zero)
            }) {
                drawRect(brush = cols.softTopWashBrush, alpha = alpha, size = Size(1f, 1f))
            }
        }
        AtmosphereKind.SHADOW_FOG_WISPS,
        AtmosphereKind.ASH_EMBER_HEAT,
        AtmosphereKind.TOXIC_MIST_SPORES,
        -> {
            // Soft feathered horizon atmospheric wash fading cleanly into upper arena
            withTransform({
                scale(scaleX = w, scaleY = h * 0.22f, pivot = Offset.Zero)
            }) {
                drawRect(brush = cols.softTopWashBrush, alpha = alpha, size = Size(1f, 1f))
            }
        }
    }
}

/**
 * Compact pixel-art diorama preview used inside Region Select cards so each
 * region showcases its real sky gradient, silhouette, tiled floor, and props.
 */
internal fun DrawScope.drawRegionPreviewDiorama(
    config: RegionEnvironmentConfig,
    sprites: RegionEnvironmentSprites,
    cache: EnvironmentRenderCache? = null,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f || !w.isFinite() || !h.isFinite()) return
    val groundY = h * 0.56f
    val cols = cache?.colorsFor(config.regionId)

    // Sky gradient (reuses cached brush when shared cache is provided)
    val skyBrush = cache?.previewSkyBrush(config.regionId, groundY)
        ?: Brush.verticalGradient(
            colors = listOf(Color(config.skyTopHex), Color(config.skyMidHex), Color(config.skyBottomHex)),
            startY = 0f,
            endY = groundY,
        )
    drawRect(brush = skyBrush, size = Size(w, groundY))

    // Distant horizon silhouette band
    drawHorizonSilhouetteBand(
        w = w,
        h = groundY + 4f,
        baseY = groundY,
        shift = 12f,
        stepW = 46f,
        color = cols?.silFar ?: Color(config.silhouetteFarHex),
        kind = config.horizonKind,
        isMid = true,
        rimColor = cols?.rimMid ?: Color.Transparent,
    )

    // Crisp pixel-art ground tiles across bottom strip
    val tileW = 28
    val tileH = (h - groundY).roundToInt().coerceAtLeast(16)
    val tileSize = IntSize(tileW, tileH)
    var tx = 0
    var col = 0
    while (tx < w.toInt() + tileW) {
        val v = RegionEnvironmentCatalog.selectFloorTileVariant(col, 0, config.regionId.ordinal)
            .coerceIn(0, sprites.floorTiles.lastIndex)
        drawImage(
            image = sprites.floorTiles[v],
            dstOffset = IntOffset(tx, groundY.roundToInt()),
            dstSize = tileSize,
            filterQuality = FilterQuality.None,
        )
        tx += tileW
        col++
    }

    // 3 representative pixel-art regional props grounded along the diorama
    val propSize = cache?.previewPropSizeInt ?: IntSize(36, 36)
    val shadowCol = cache?.shadowColor ?: Color(0x66000000)
    val xFracs = cache?.previewPropXFractions ?: DEFAULT_PREVIEW_X_FRACS
    val variants = cache?.previewPropVariants ?: DEFAULT_PREVIEW_VARIANTS
    for (i in 0 until 3) {
        val px = w * xFracs[i]
        val py = groundY + 6f
        drawOval(shadowCol, Offset(px - 14f, py - 2f), Size(28f, 8f))
        if (i == 1 && cols != null) {
            withTransform({
                translate(left = px, top = py - 14f)
                scale(scaleX = 16f, scaleY = 16f, pivot = Offset.Zero)
            }) {
                drawCircle(brush = cols.softPropGlowBrush, radius = 1f, center = Offset.Zero)
            }
        }
        drawImage(
            image = sprites.props[variants[i].coerceIn(0, sprites.props.lastIndex)],
            dstOffset = IntOffset((px - 18f).roundToInt(), (py - 30f).roundToInt()),
            dstSize = propSize,
            filterQuality = FilterQuality.None,
        )
    }

    // Subtle atmospheric fog & bottom accent sheen strip
    drawRect(
        color = (cols?.fog ?: Color(config.fogColorHex)).copy(alpha = (config.fogAlpha * 1.4f).coerceAtMost(0.16f)),
        topLeft = Offset(0f, groundY - 8f),
        size = Size(w, 16f),
    )
    drawRect(
        color = (cols?.wallAccent ?: Color(config.wallAccentHex)).copy(alpha = 0.25f),
        topLeft = Offset(0f, h - 2f),
        size = Size(w, 2f),
    )
}

private val DEFAULT_PREVIEW_X_FRACS = floatArrayOf(0.14f, 0.50f, 0.84f)
private val DEFAULT_PREVIEW_VARIANTS = intArrayOf(0, 2, 1)
