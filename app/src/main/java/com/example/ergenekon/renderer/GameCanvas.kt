package com.example.ergenekon.renderer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.SlashEffect
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GemTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-performance Compose Canvas renderer for ERGENEKON – SON ALP.
 * Renders the ancient Turkic valley tiles, runic floor carvings, basalt boundary walls,
 * flickering bronze braziers, obelisks, crisp pixel-art sprites, glowing curved sabre arcs,
 * particles, and floating damage numbers.
 */
@Composable
fun GameCanvas(
    engine: GameEngine,
    frameTick: Long,
    modifier: Modifier = Modifier,
) {
    val atlas = remember { PixelSpriteAtlas() }
    val damagePaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = false
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.MONOSPACE
            isFakeBoldText = true
            setShadowLayer(3f, 2f, 2f, android.graphics.Color.BLACK)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameTick so Compose invalidates cleanly on every simulation frame
        val unusedTick = frameTick
        val w = size.width
        val h = size.height

        // Base deep night sky / abyss background
        drawRect(color = Color(0xFF040911), size = size)

        // Subtle camera shake offset
        val shakeX = if (engine.screenShake > 0.1f) {
            (Random.nextFloat() * 2f - 1f) * engine.screenShake
        } else 0f
        val shakeY = if (engine.screenShake > 0.1f) {
            (Random.nextFloat() * 2f - 1f) * engine.screenShake
        } else 0f

        val camX = engine.cameraX - shakeX
        val camY = engine.cameraY - shakeY
        val originX = w * 0.5f - camX
        val originY = h * 0.5f - camY

        withTransform({
            translate(left = originX, top = originY)
        }) {
            val viewLeft = camX - w * 0.55f
            val viewRight = camX + w * 0.55f
            val viewTop = camY - h * 0.55f
            val viewBottom = camY + h * 0.55f

            // 1. Tiled basalt valley floor
            drawArenaFloor(viewLeft, viewRight, viewTop, viewBottom)

            // 2. Central Ergenekon sanctuary medallion & Göktürk tamgas
            drawCenterMedallion(engine.worldTime)
            drawFloorRunes(engine, viewLeft, viewRight, viewTop, viewBottom)

            // 3. Outer basalt walls with bronze corner trims
            drawArenaWalls()

            // 4. Ground shadows & XP crystals
            drawXpGems(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)

            // 5. Ancient braziers & stone obelisks
            drawLandmarks(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)

            // 6. Enemies (sorted by simple active list, culled outside camera)
            drawEnemies(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)

            // 7. Player hero ALP
            drawPlayer(engine, atlas)

            // 8. Automatic curved sabre (Kilij) slash arcs
            drawSlashes(engine.weaponSystem.activeSlashes)

            // 9. Pooled pixel particles
            drawParticles(engine)

            // 10. Floating damage popups
            drawDamageTexts(engine, damagePaint)
        }

        // Subtle atmospheric radial vignette
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0xAA03070D)),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = maxOf(w, h) * 0.72f,
            ),
            size = size,
        )

        // Low-HP crimson pulse warning around screen edge
        val hpRatio = if (engine.player.maxHp > 0f) engine.player.hp / engine.player.maxHp else 1f
        if (hpRatio < 0.35f && engine.player.hp > 0f) {
            val pulse = (0.35f + 0.35f * sin(engine.worldTime * 7f)).coerceIn(0f, 0.7f)
            val intensity = ((0.35f - hpRatio) / 0.35f) * pulse
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xFFE11D48).copy(alpha = intensity * 0.6f)),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = maxOf(w, h) * 0.62f,
                ),
                size = size,
            )
        }

        // Keep compiler happy about frameTick read
        if (unusedTick < 0L) drawCircle(Color.Transparent, 1f)
    }
}

private fun DrawScope.drawArenaFloor(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
) {
    val tile = GameConfig.TILE_SIZE
    val minTx = floor((viewLeft.coerceAtLeast(-GameConfig.ARENA_HALF_WIDTH)) / tile).toInt()
    val maxTx = floor((viewRight.coerceAtMost(GameConfig.ARENA_HALF_WIDTH - 1f)) / tile).toInt()
    val minTy = floor((viewTop.coerceAtLeast(-GameConfig.ARENA_HALF_HEIGHT)) / tile).toInt()
    val maxTy = floor((viewBottom.coerceAtMost(GameConfig.ARENA_HALF_HEIGHT - 1f)) / tile).toInt()

    val darkTile = Color(0xFF0B1626)
    val altTile = Color(0xFF0E1C30)
    val accentTile = Color(0xFF102238)
    val groutColor = Color(0xFF07101C)

    for (ty in minTy..maxTy) {
        for (tx in minTx..maxTx) {
            val hash = ((tx * 73856093) xor (ty * 19349663)) and 0x7
            val baseColor = when {
                (tx + ty) % 2 == 0 && hash == 0 -> accentTile
                (tx + ty) % 2 == 0 -> altTile
                else -> darkTile
            }
            val px = tx * tile
            val py = ty * tile
            drawRect(
                color = baseColor,
                topLeft = Offset(px, py),
                size = Size(tile, tile),
            )
            // Subtle pixel stone seam lines
            drawRect(
                color = groutColor,
                topLeft = Offset(px, py),
                size = Size(tile, 2f),
            )
            drawRect(
                color = groutColor,
                topLeft = Offset(px, py),
                size = Size(2f, tile),
            )
            // Occasional weathered stone pixel crack
            if (hash == 3) {
                drawRect(
                    color = Color(0xFF152942),
                    topLeft = Offset(px + 12f, py + 18f),
                    size = Size(16f, 4f),
                )
            } else if (hash == 6) {
                drawRect(
                    color = Color(0xFF0A1422),
                    topLeft = Offset(px + 34f, py + 38f),
                    size = Size(12f, 4f),
                )
            }
        }
    }
}

private fun DrawScope.drawCenterMedallion(worldTime: Float) {
    val pulse = 0.22f + 0.08f * sin(worldTime * 1.9f)
    val gold = Color(0xFFB47B38).copy(alpha = 0.45f)
    val cyan = Color(0xFF22D3EE).copy(alpha = pulse)

    drawCircle(
        color = Color(0xFF10243C).copy(alpha = 0.6f),
        radius = 165f,
        center = Offset.Zero,
    )
    drawCircle(color = gold, radius = 165f, center = Offset.Zero, style = Stroke(width = 6f))
    drawCircle(color = cyan, radius = 132f, center = Offset.Zero, style = Stroke(width = 3f))
    drawCircle(color = gold, radius = 78f, center = Offset.Zero, style = Stroke(width = 4f))

    // Eight-pointed Seljuk/Turkic star geometry
    for (i in 0 until 8) {
        val a = (i / 8f) * (PI.toFloat() * 2f)
        val x1 = cos(a) * 78f
        val y1 = sin(a) * 78f
        val x2 = cos(a) * 132f
        val y2 = sin(a) * 132f
        drawLine(color = cyan, start = Offset(x1, y1), end = Offset(x2, y2), strokeWidth = 3f)
    }
    // Stylized center diamond tamga
    val diamond = Path().apply {
        moveTo(0f, -44f)
        lineTo(44f, 0f)
        lineTo(0f, 44f)
        lineTo(-44f, 0f)
        close()
    }
    drawPath(diamond, color = gold, style = Stroke(width = 4f))
    drawCircle(color = cyan, radius = 10f, center = Offset.Zero)
}

private fun DrawScope.drawFloorRunes(
    engine: GameEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
) {
    val glow = 0.16f + 0.05f * sin(engine.worldTime * 2.2f)
    val runeColor = Color(0xFF22D3EE).copy(alpha = glow)
    for (r in engine.floorRunes) {
        if (r.x < viewLeft - 60f || r.x > viewRight + 60f || r.y < viewTop - 60f || r.y > viewBottom + 60f) {
            continue
        }
        val s = 18f * r.scale
        when (r.symbolIndex) {
            0 -> {
                drawLine(runeColor, Offset(r.x, r.y - s), Offset(r.x, r.y + s), 3f)
                drawLine(runeColor, Offset(r.x - s * 0.7f, r.y - s * 0.3f), Offset(r.x, r.y - s), 3f)
                drawLine(runeColor, Offset(r.x + s * 0.7f, r.y - s * 0.3f), Offset(r.x, r.y - s), 3f)
            }
            1 -> {
                drawRect(runeColor, Offset(r.x - s * 0.6f, r.y - s * 0.6f), Size(s * 1.2f, s * 1.2f), style = Stroke(3f))
                drawLine(runeColor, Offset(r.x, r.y - s), Offset(r.x, r.y + s), 2.5f)
            }
            2 -> {
                drawCircle(runeColor, radius = s * 0.7f, center = Offset(r.x, r.y), style = Stroke(3f))
                drawLine(runeColor, Offset(r.x - s, r.y), Offset(r.x + s, r.y), 2.5f)
            }
            else -> {
                drawLine(runeColor, Offset(r.x - s * 0.6f, r.y + s * 0.6f), Offset(r.x, r.y - s), 3f)
                drawLine(runeColor, Offset(r.x + s * 0.6f, r.y + s * 0.6f), Offset(r.x, r.y - s), 3f)
                drawLine(runeColor, Offset(r.x - s * 0.4f, r.y + s * 0.1f), Offset(r.x + s * 0.4f, r.y + s * 0.1f), 3f)
            }
        }
    }
}

private fun DrawScope.drawArenaWalls() {
    val hw = GameConfig.ARENA_HALF_WIDTH
    val hh = GameConfig.ARENA_HALF_HEIGHT
    val t = GameConfig.ARENA_WALL_THICKNESS
    val wallColor = Color(0xFF132236)
    val wallTop = Color(0xFF1C324E)
    val bronzeTrim = Color(0xFFB47B38)

    // Top, Bottom, Left, Right basalt walls
    drawRect(wallColor, Offset(-hw, -hh), Size(hw * 2f, t))
    drawRect(wallColor, Offset(-hw, hh - t), Size(hw * 2f, t))
    drawRect(wallColor, Offset(-hw, -hh), Size(t, hh * 2f))
    drawRect(wallColor, Offset(hw - t, -hh), Size(t, hh * 2f))

    // Inner beveled ridge highlight
    drawRect(wallTop, Offset(-hw + t - 10f, -hh + t - 10f), Size((hw - t) * 2f + 20f, 10f))
    drawRect(wallTop, Offset(-hw + t - 10f, hh - t), Size((hw - t) * 2f + 20f, 10f))
    drawRect(wallTop, Offset(-hw + t - 10f, -hh + t - 10f), Size(10f, (hh - t) * 2f + 20f))
    drawRect(wallTop, Offset(hw - t, -hh + t - 10f), Size(10f, (hh - t) * 2f + 20f))

    // Glowing bronze boundary frame line
    drawRect(
        color = bronzeTrim,
        topLeft = Offset(-hw + t, -hh + t),
        size = Size((hw - t) * 2f, (hh - t) * 2f),
        style = Stroke(width = 4f),
    )
}

private fun DrawScope.drawLandmarks(
    engine: GameEngine,
    atlas: PixelSpriteAtlas,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
) {
    // Braziers with flickering golden-orange light pool
    for (b in engine.braziers) {
        if (b.x < viewLeft - 90f || b.x > viewRight + 90f || b.y < viewTop - 90f || b.y > viewBottom + 90f) {
            continue
        }
        val flicker = 0.85f + 0.15f * sin(engine.worldTime * 9f + b.flickerOffset)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x55F97316), Color.Transparent),
                center = Offset(b.x, b.y),
                radius = 96f * flicker,
            ),
            radius = 96f * flicker,
            center = Offset(b.x, b.y),
        )
        drawOval(
            color = Color(0x66000000),
            topLeft = Offset(b.x - 16f, b.y + 12f),
            size = Size(32f, 10f),
        )
        val sprite = if (((engine.worldTime * 6f + b.flickerOffset).toInt() % 2) == 0) {
            atlas.brazierA
        } else {
            atlas.brazierB
        }
        drawImage(
            image = sprite,
            dstOffset = IntOffset((b.x - 21f).roundToInt(), (b.y - 26f).roundToInt()),
            dstSize = IntSize(42, 42),
            filterQuality = FilterQuality.None,
        )
    }

    // Carved ancient stone obelisks
    for (o in engine.obelisks) {
        if (o.x < viewLeft - 90f || o.x > viewRight + 90f || o.y < viewTop - 90f || o.y > viewBottom + 90f) {
            continue
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2B22D3EE), Color.Transparent),
                center = Offset(o.x, o.y),
                radius = 78f,
            ),
            radius = 78f,
            center = Offset(o.x, o.y),
        )
        drawOval(
            color = Color(0x70000000),
            topLeft = Offset(o.x - 22f, o.y + 18f),
            size = Size(44f, 12f),
        )
        drawImage(
            image = atlas.obelisk,
            dstOffset = IntOffset((o.x - 24f).roundToInt(), (o.y - 38f).roundToInt()),
            dstSize = IntSize(48, 60),
            filterQuality = FilterQuality.None,
        )
    }
}

private fun DrawScope.drawXpGems(
    engine: GameEngine,
    atlas: PixelSpriteAtlas,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
) {
    val active = engine.gemPool.active
    for (i in active.indices) {
        val gem = active[i]
        if (gem.x < viewLeft - 24f || gem.x > viewRight + 24f || gem.y < viewTop - 24f || gem.y > viewBottom + 24f) {
            continue
        }
        val bob = sin(gem.bobPhase) * 3.2f
        val (img, drawSize, glowColor) = when (gem.tier) {
            GemTier.TURQUOISE -> Triple(atlas.gemTurquoise, 18, Color(0x4422D3EE))
            GemTier.GOLD -> Triple(atlas.gemGold, 22, Color(0x44F2C94C))
            GemTier.RADIANT -> Triple(atlas.gemRadiant, 28, Color(0x5522D3EE))
        }
        drawCircle(
            color = glowColor,
            radius = drawSize * 0.72f,
            center = Offset(gem.x, gem.y + bob),
        )
        drawImage(
            image = img,
            dstOffset = IntOffset(
                (gem.x - drawSize * 0.5f).roundToInt(),
                (gem.y + bob - drawSize * 0.5f).roundToInt(),
            ),
            dstSize = IntSize(drawSize, drawSize),
            filterQuality = FilterQuality.None,
        )
    }
}

private fun DrawScope.drawEnemies(
    engine: GameEngine,
    atlas: PixelSpriteAtlas,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
) {
    val active = engine.enemyPool.active
    for (i in active.indices) {
        val e: EnemyEntity = active[i]
        if (!e.active) continue
        if (e.x < viewLeft - 50f || e.x > viewRight + 50f || e.y < viewTop - 50f || e.y > viewBottom + 50f) {
            continue
        }
        val frameToggle = (e.animTime.toInt() % 2) == 0
        val (img, sizePx, shadowW) = when (e.type) {
            EnemyType.KARABURA -> Triple(
                if (frameToggle) atlas.karaburaA else atlas.karaburaB,
                40,
                28f,
            )
            EnemyType.ALKARISI -> Triple(
                if (frameToggle) atlas.alkarisiA else atlas.alkarisiB,
                44,
                24f,
            )
            EnemyType.GULYABANI -> Triple(
                if (frameToggle) atlas.gulyabaniA else atlas.gulyabaniB,
                58,
                40f,
            )
        }

        val floatOffset = if (e.type == EnemyType.ALKARISI) sin(e.animTime * 1.4f) * 4f else 0f

        drawOval(
            color = Color(0x66000000),
            topLeft = Offset(e.x - shadowW * 0.5f, e.y + e.radius * 0.55f),
            size = Size(shadowW, 9f),
        )

        withTransform({
            if (!e.facingRight) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(e.x, e.y))
            }
        }) {
            drawImage(
                image = img,
                dstOffset = IntOffset(
                    (e.x - sizePx * 0.5f).roundToInt(),
                    (e.y + floatOffset - sizePx * 0.5f).roundToInt(),
                ),
                dstSize = IntSize(sizePx, sizePx),
                filterQuality = FilterQuality.None,
                alpha = if (e.hitFlashTimer > 0f) 0.65f else 1f,
            )
        }

        if (e.hitFlashTimer > 0f) {
            drawCircle(
                color = Color(0x99FFFFFF),
                radius = e.radius * 0.8f,
                center = Offset(e.x, e.y + floatOffset),
            )
        }

        // Tiny diegetic HP bar shown only after enemy takes damage
        if (e.hp < e.maxHp) {
            val barW = sizePx * 0.7f
            val barH = 4f
            val bx = e.x - barW * 0.5f
            val by = e.y - sizePx * 0.52f - 5f + floatOffset
            val ratio = (e.hp / e.maxHp).coerceIn(0f, 1f)
            drawRect(Color(0xBB050C15), Offset(bx - 1f, by - 1f), Size(barW + 2f, barH + 2f))
            drawRect(Color(0xFFE11D48), Offset(bx, by), Size(barW * ratio, barH))
        }
    }
}

private fun DrawScope.drawPlayer(engine: GameEngine, atlas: PixelSpriteAtlas) {
    val p = engine.player

    // Subtle turquoise hero aura beneath Alp so he pops against dark basalt
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x4022D3EE), Color.Transparent),
            center = Offset(p.x, p.y + 4f),
            radius = 44f,
        ),
        radius = 44f,
        center = Offset(p.x, p.y + 4f),
    )

    // Shadow
    drawOval(
        color = Color(0x88000000),
        topLeft = Offset(p.x - 18f, p.y + 15f),
        size = Size(36f, 11f),
    )

    val sprite = when {
        p.hurtFlashTimer > 0.08f -> atlas.alpFlash
        !p.isMoving -> atlas.alpIdle
        (p.walkAnimTime.toInt() % 2) == 0 -> atlas.alpWalkA
        else -> atlas.alpWalkB
    }

    val blinkAlpha = if (p.invulnTimer > 0f && ((p.invulnTimer * 18f).toInt() % 2 == 0)) {
        0.48f
    } else 1f

    val drawW = 54
    val drawH = 54
    val bob = if (p.isMoving) -kotlin.math.abs(sin(p.walkAnimTime)) * 3.5f else sin(p.walkAnimTime) * 1.4f

    withTransform({
        if (!p.facingRight) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(p.x, p.y))
        }
    }) {
        drawImage(
            image = sprite,
            dstOffset = IntOffset(
                (p.x - drawW * 0.5f).roundToInt(),
                (p.y + bob - drawH * 0.55f).roundToInt(),
            ),
            dstSize = IntSize(drawW, drawH),
            filterQuality = FilterQuality.None,
            alpha = blinkAlpha,
        )
    }
}

private fun DrawScope.drawSlashes(slashes: List<SlashEffect>) {
    for (i in slashes.indices) {
        val slash = slashes[i]
        if (!slash.active) continue
        val t = slash.progress
        val fade = (1f - t * t).coerceIn(0f, 1f)
        val startDeg = Math.toDegrees((slash.angle - slash.arcWidth * 0.5f).toDouble()).toFloat()
        val sweepDeg = Math.toDegrees(slash.arcWidth.toDouble()).toFloat()

        val outerR = slash.range * (0.86f + 0.14f * t)
        val innerStroke = (22f * (1f - t * 0.55f)).coerceAtLeast(5f)

        // Outer turquoise mystical glow arc
        drawArc(
            color = Color(0xFF22D3EE).copy(alpha = fade * 0.45f),
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(slash.x - outerR, slash.y - outerR),
            size = Size(outerR * 2f, outerR * 2f),
            style = Stroke(width = innerStroke * 1.9f, cap = StrokeCap.Round),
        )

        // Core razor blade edge
        drawArc(
            color = Color(0xFFCFFAFE).copy(alpha = fade * 0.95f),
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(slash.x - outerR * 0.95f, slash.y - outerR * 0.95f),
            size = Size(outerR * 1.9f, outerR * 1.9f),
            style = Stroke(width = innerStroke * 0.55f, cap = StrokeCap.Round),
        )

        // Gold trailing glint along inner edge
        val goldR = outerR * 0.72f
        drawArc(
            color = Color(0xFFF2C94C).copy(alpha = fade * 0.72f),
            startAngle = startDeg + sweepDeg * 0.12f,
            sweepAngle = sweepDeg * 0.76f,
            useCenter = false,
            topLeft = Offset(slash.x - goldR, slash.y - goldR),
            size = Size(goldR * 2f, goldR * 2f),
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )

        // Moving tip spark following the blade swing
        val tipFraction = if (slash.swingDirection > 0) t else (1f - t)
        val tipAngle = slash.angle - slash.arcWidth * 0.5f + slash.arcWidth * tipFraction
        val tipX = slash.x + cos(tipAngle) * outerR
        val tipY = slash.y + sin(tipAngle) * outerR
        drawCircle(
            color = Color(0xFFFFFFFF).copy(alpha = fade),
            radius = 8f * (1f - t * 0.4f),
            center = Offset(tipX, tipY),
        )
    }
}

private fun DrawScope.drawParticles(engine: GameEngine) {
    val active = engine.particlePool.active
    for (i in active.indices) {
        val p = active[i]
        drawRect(
            color = p.color.copy(alpha = p.alpha),
            topLeft = Offset(p.x - p.size * 0.5f, p.y - p.size * 0.5f),
            size = Size(p.size, p.size),
        )
    }
}

private fun DrawScope.drawDamageTexts(
    engine: GameEngine,
    paint: android.graphics.Paint,
) {
    val active = engine.damageTextPool.active
    val native = drawContext.canvas.nativeCanvas
    for (i in active.indices) {
        val d = active[i]
        paint.textSize = if (d.isCritical) 22f else 17f
        val alphaInt = (d.alpha * 255).toInt().coerceIn(0, 255)
        paint.color = android.graphics.Color.argb(
            alphaInt,
            (d.color.red * 255).toInt(),
            (d.color.green * 255).toInt(),
            (d.color.blue * 255).toInt(),
        )
        native.drawText(d.text, d.x, d.y, paint)
    }
}
