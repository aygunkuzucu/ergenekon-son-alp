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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * Pre-caches static Path geometry, Paint, Brushes, Stroke instances, and IntSizes
 * to eliminate per-frame heap allocations during intense waves.
 */
@Composable
fun GameCanvas(
    engine: GameEngine,
    frameTick: Long,
    modifier: Modifier = Modifier,
) {
    val atlas = remember { PixelSpriteAtlas() }
    val renderCache = remember { RenderCache() }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameTick so Compose invalidates cleanly on every simulation frame
        if (frameTick < 0L) return@Canvas
        val w = size.width
        val h = size.height

        // Base deep night sky / abyss background
        drawRect(color = COLOR_ABYSS_BG, size = size)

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
            drawCenterMedallion(engine.worldTime, renderCache)
            drawFloorRunes(engine, viewLeft, viewRight, viewTop, viewBottom, renderCache)

            // 3. Outer basalt walls with bronze corner trims
            drawArenaWalls(renderCache)

            // 4. XP crystals
            drawXpGems(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)

            // 5. Ancient braziers & stone obelisks
            drawLandmarks(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)

            // 6. Enemies (culled outside camera)
            drawEnemies(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)

            // 7. Player hero ALP
            drawPlayer(engine, atlas)

            // 8. Automatic curved sabre (Kilij) slash arcs
            drawSlashes(engine.weaponSystem.activeSlashes)

            // 9. Pooled pixel particles
            drawParticles(engine)

            // 10. Floating damage popups
            drawDamageTexts(engine, renderCache.damagePaint)
        }

        // Cached atmospheric radial vignette (rebuilt only if viewport dimensions change)
        drawRect(
            brush = renderCache.vignetteBrush(w, h),
            size = size,
        )

        // Low-HP crimson pulse warning around screen edge
        val hpRatio = if (engine.player.maxHp > 0f) engine.player.hp / engine.player.maxHp else 1f
        if (hpRatio < 0.35f && engine.player.hp > 0f) {
            val pulse = (0.35f + 0.35f * sin(engine.worldTime * 7f)).coerceIn(0f, 0.7f)
            val intensity = ((0.35f - hpRatio) / 0.35f) * pulse
            drawRect(
                brush = renderCache.lowHpBrush(w, h),
                alpha = intensity * 0.75f,
                size = size,
            )
        }
    }
}

private class RenderCache {
    val damagePaint = android.graphics.Paint().apply {
        isAntiAlias = false
        textAlign = android.graphics.Paint.Align.CENTER
        typeface = android.graphics.Typeface.MONOSPACE
        isFakeBoldText = true
        setShadowLayer(3f, 2f, 2f, android.graphics.Color.BLACK)
    }

    val centerDiamondPath = Path().apply {
        moveTo(0f, -44f)
        lineTo(44f, 0f)
        lineTo(0f, 44f)
        lineTo(-44f, 0f)
        close()
    }

    val stroke6 = Stroke(width = 6f)
    val stroke4 = Stroke(width = 4f)
    val stroke3 = Stroke(width = 3f)

    private var cachedW = -1f
    private var cachedH = -1f
    private var cachedVignette: Brush? = null
    private var cachedLowHp: Brush? = null

    fun vignetteBrush(w: Float, h: Float): Brush {
        if (w != cachedW || h != cachedH || cachedVignette == null) {
            rebuildViewportBrushes(w, h)
        }
        return cachedVignette!!
    }

    fun lowHpBrush(w: Float, h: Float): Brush {
        if (w != cachedW || h != cachedH || cachedLowHp == null) {
            rebuildViewportBrushes(w, h)
        }
        return cachedLowHp!!
    }

    private fun rebuildViewportBrushes(w: Float, h: Float) {
        cachedW = w
        cachedH = h
        val center = Offset(w * 0.5f, h * 0.5f)
        val maxDim = maxOf(w, h).coerceAtLeast(1f)
        cachedVignette = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0xAA03070D)),
            center = center,
            radius = maxDim * 0.72f,
        )
        cachedLowHp = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color(0xFFE11D48)),
            center = center,
            radius = maxDim * 0.62f,
        )
    }
}

private val COLOR_ABYSS_BG = Color(0xFF040911)
private val COLOR_TILE_DARK = Color(0xFF0B1626)
private val COLOR_TILE_ALT = Color(0xFF0E1C30)
private val COLOR_TILE_ACCENT = Color(0xFF102238)
private val COLOR_TILE_GROUT = Color(0xFF07101C)
private val COLOR_TILE_CRACK_LIGHT = Color(0xFF152942)
private val COLOR_TILE_CRACK_DARK = Color(0xFF0A1422)
private val COLOR_WALL = Color(0xFF132236)
private val COLOR_WALL_TOP = Color(0xFF1C324E)
private val COLOR_BRONZE = Color(0xFFB47B38)
private val COLOR_TURQUOISE = Color(0xFF22D3EE)
private val COLOR_GOLD = Color(0xFFF2C94C)
private val COLOR_BLADE_CORE = Color(0xFFCFFAFE)
private val COLOR_SHADOW = Color(0x66000000)
private val COLOR_SHADOW_STRONG = Color(0x88000000)
private val COLOR_HP_BG = Color(0xBB050C15)
private val COLOR_HP_FILL = Color(0xFFE11D48)

private val COLOR_GLOW_BRAZIER_OUTER = Color(0x22F97316)
private val COLOR_GLOW_BRAZIER_INNER = Color(0x40F97316)
private val COLOR_GLOW_OBELISK_OUTER = Color(0x1822D3EE)
private val COLOR_GLOW_OBELISK_INNER = Color(0x2E22D3EE)
private val COLOR_GLOW_PLAYER_OUTER = Color(0x2222D3EE)
private val COLOR_GLOW_PLAYER_INNER = Color(0x3D22D3EE)

private val COLOR_GEM_GLOW_TURQUOISE = Color(0x4422D3EE)
private val COLOR_GEM_GLOW_GOLD = Color(0x44F2C94C)
private val COLOR_GEM_GLOW_RADIANT = Color(0x5522D3EE)

private val SIZE_BRAZIER = IntSize(42, 42)
private val SIZE_OBELISK = IntSize(48, 60)
private val SIZE_GEM_SMALL = IntSize(18, 18)
private val SIZE_GEM_MED = IntSize(22, 22)
private val SIZE_GEM_LARGE = IntSize(28, 28)
private val SIZE_KARABURA = IntSize(40, 40)
private val SIZE_ALKARISI = IntSize(44, 44)
private val SIZE_GULYABANI = IntSize(58, 58)
private val SIZE_PLAYER = IntSize(54, 54)

private val STAR_COS = FloatArray(8) { i -> cos((i / 8f) * (PI.toFloat() * 2f)) }
private val STAR_SIN = FloatArray(8) { i -> sin((i / 8f) * (PI.toFloat() * 2f)) }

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

    val tileSize = Size(tile, tile)
    val groutH = Size(tile, 2f)
    val groutV = Size(2f, tile)
    val crackLight = Size(16f, 4f)
    val crackDark = Size(12f, 4f)

    for (ty in minTy..maxTy) {
        for (tx in minTx..maxTx) {
            val hash = ((tx * 73856093) xor (ty * 19349663)) and 0x7
            val baseColor = when {
                (tx + ty) % 2 == 0 && hash == 0 -> COLOR_TILE_ACCENT
                (tx + ty) % 2 == 0 -> COLOR_TILE_ALT
                else -> COLOR_TILE_DARK
            }
            val px = tx * tile
            val py = ty * tile
            drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
            drawRect(color = COLOR_TILE_GROUT, topLeft = Offset(px, py), size = groutH)
            drawRect(color = COLOR_TILE_GROUT, topLeft = Offset(px, py), size = groutV)
            if (hash == 3) {
                drawRect(color = COLOR_TILE_CRACK_LIGHT, topLeft = Offset(px + 12f, py + 18f), size = crackLight)
            } else if (hash == 6) {
                drawRect(color = COLOR_TILE_CRACK_DARK, topLeft = Offset(px + 34f, py + 38f), size = crackDark)
            }
        }
    }
}

private fun DrawScope.drawCenterMedallion(worldTime: Float, cache: RenderCache) {
    val pulse = 0.22f + 0.08f * sin(worldTime * 1.9f)
    val gold = COLOR_BRONZE.copy(alpha = 0.45f)
    val cyan = COLOR_TURQUOISE.copy(alpha = pulse)

    drawCircle(color = COLOR_TILE_ACCENT.copy(alpha = 0.6f), radius = 165f, center = Offset.Zero)
    drawCircle(color = gold, radius = 165f, center = Offset.Zero, style = cache.stroke6)
    drawCircle(color = cyan, radius = 132f, center = Offset.Zero, style = cache.stroke3)
    drawCircle(color = gold, radius = 78f, center = Offset.Zero, style = cache.stroke4)

    for (i in 0 until 8) {
        val c = STAR_COS[i]
        val s = STAR_SIN[i]
        drawLine(
            color = cyan,
            start = Offset(c * 78f, s * 78f),
            end = Offset(c * 132f, s * 132f),
            strokeWidth = 3f,
        )
    }
    drawPath(cache.centerDiamondPath, color = gold, style = cache.stroke4)
    drawCircle(color = cyan, radius = 10f, center = Offset.Zero)
}

private fun DrawScope.drawFloorRunes(
    engine: GameEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    cache: RenderCache,
) {
    val glow = 0.16f + 0.05f * sin(engine.worldTime * 2.2f)
    val runeColor = COLOR_TURQUOISE.copy(alpha = glow)
    val runes = engine.floorRunes
    for (i in runes.indices) {
        val r = runes[i]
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
                drawRect(
                    runeColor,
                    Offset(r.x - s * 0.6f, r.y - s * 0.6f),
                    Size(s * 1.2f, s * 1.2f),
                    style = cache.stroke3,
                )
                drawLine(runeColor, Offset(r.x, r.y - s), Offset(r.x, r.y + s), 2.5f)
            }
            2 -> {
                drawCircle(runeColor, radius = s * 0.7f, center = Offset(r.x, r.y), style = cache.stroke3)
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

private fun DrawScope.drawArenaWalls(cache: RenderCache) {
    val hw = GameConfig.ARENA_HALF_WIDTH
    val hh = GameConfig.ARENA_HALF_HEIGHT
    val t = GameConfig.ARENA_WALL_THICKNESS

    drawRect(COLOR_WALL, Offset(-hw, -hh), Size(hw * 2f, t))
    drawRect(COLOR_WALL, Offset(-hw, hh - t), Size(hw * 2f, t))
    drawRect(COLOR_WALL, Offset(-hw, -hh), Size(t, hh * 2f))
    drawRect(COLOR_WALL, Offset(hw - t, -hh), Size(t, hh * 2f))

    drawRect(COLOR_WALL_TOP, Offset(-hw + t - 10f, -hh + t - 10f), Size((hw - t) * 2f + 20f, 10f))
    drawRect(COLOR_WALL_TOP, Offset(-hw + t - 10f, hh - t), Size((hw - t) * 2f + 20f, 10f))
    drawRect(COLOR_WALL_TOP, Offset(-hw + t - 10f, -hh + t - 10f), Size(10f, (hh - t) * 2f + 20f))
    drawRect(COLOR_WALL_TOP, Offset(hw - t, -hh + t - 10f), Size(10f, (hh - t) * 2f + 20f))

    drawRect(
        color = COLOR_BRONZE,
        topLeft = Offset(-hw + t, -hh + t),
        size = Size((hw - t) * 2f, (hh - t) * 2f),
        style = cache.stroke4,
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
    // Braziers with zero-allocation concentric flicker glow
    val braziers = engine.braziers
    for (i in braziers.indices) {
        val b = braziers[i]
        if (b.x < viewLeft - 90f || b.x > viewRight + 90f || b.y < viewTop - 90f || b.y > viewBottom + 90f) {
            continue
        }
        val flicker = 0.85f + 0.15f * sin(engine.worldTime * 9f + b.flickerOffset)
        drawCircle(color = COLOR_GLOW_BRAZIER_OUTER, radius = 92f * flicker, center = Offset(b.x, b.y))
        drawCircle(color = COLOR_GLOW_BRAZIER_INNER, radius = 52f * flicker, center = Offset(b.x, b.y))
        drawOval(color = COLOR_SHADOW, topLeft = Offset(b.x - 16f, b.y + 12f), size = Size(32f, 10f))
        val sprite = if (((engine.worldTime * 6f + b.flickerOffset).toInt() and 1) == 0) {
            atlas.brazierA
        } else {
            atlas.brazierB
        }
        drawImage(
            image = sprite,
            dstOffset = IntOffset((b.x - 21f).roundToInt(), (b.y - 26f).roundToInt()),
            dstSize = SIZE_BRAZIER,
            filterQuality = FilterQuality.None,
        )
    }

    // Carved ancient stone obelisks
    val obelisks = engine.obelisks
    for (i in obelisks.indices) {
        val o = obelisks[i]
        if (o.x < viewLeft - 90f || o.x > viewRight + 90f || o.y < viewTop - 90f || o.y > viewBottom + 90f) {
            continue
        }
        drawCircle(color = COLOR_GLOW_OBELISK_OUTER, radius = 78f, center = Offset(o.x, o.y))
        drawCircle(color = COLOR_GLOW_OBELISK_INNER, radius = 44f, center = Offset(o.x, o.y))
        drawOval(color = Color(0x70000000), topLeft = Offset(o.x - 22f, o.y + 18f), size = Size(44f, 12f))
        drawImage(
            image = atlas.obelisk,
            dstOffset = IntOffset((o.x - 24f).roundToInt(), (o.y - 38f).roundToInt()),
            dstSize = SIZE_OBELISK,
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
        val img: ImageBitmap
        val dstSize: IntSize
        val halfSize: Float
        val glowColor: Color
        when (gem.tier) {
            GemTier.TURQUOISE -> {
                img = atlas.gemTurquoise
                dstSize = SIZE_GEM_SMALL
                halfSize = 9f
                glowColor = COLOR_GEM_GLOW_TURQUOISE
            }
            GemTier.GOLD -> {
                img = atlas.gemGold
                dstSize = SIZE_GEM_MED
                halfSize = 11f
                glowColor = COLOR_GEM_GLOW_GOLD
            }
            GemTier.RADIANT -> {
                img = atlas.gemRadiant
                dstSize = SIZE_GEM_LARGE
                halfSize = 14f
                glowColor = COLOR_GEM_GLOW_RADIANT
            }
        }
        drawCircle(
            color = glowColor,
            radius = halfSize * 1.44f,
            center = Offset(gem.x, gem.y + bob),
        )
        drawImage(
            image = img,
            dstOffset = IntOffset(
                (gem.x - halfSize).roundToInt(),
                (gem.y + bob - halfSize).roundToInt(),
            ),
            dstSize = dstSize,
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
        if (!e.active || e.hp <= 0f) continue
        if (e.x < viewLeft - 50f || e.x > viewRight + 50f || e.y < viewTop - 50f || e.y > viewBottom + 50f) {
            continue
        }
        val frameToggle = (e.animTime.toInt() and 1) == 0
        val img: ImageBitmap
        val dstSize: IntSize
        val sizePx: Float
        val shadowW: Float
        when (e.type) {
            EnemyType.KARABURA -> {
                img = if (frameToggle) atlas.karaburaA else atlas.karaburaB
                dstSize = SIZE_KARABURA
                sizePx = 40f
                shadowW = 28f
            }
            EnemyType.ALKARISI -> {
                img = if (frameToggle) atlas.alkarisiA else atlas.alkarisiB
                dstSize = SIZE_ALKARISI
                sizePx = 44f
                shadowW = 24f
            }
            EnemyType.GULYABANI -> {
                img = if (frameToggle) atlas.gulyabaniA else atlas.gulyabaniB
                dstSize = SIZE_GULYABANI
                sizePx = 58f
                shadowW = 40f
            }
        }

        val floatOffset = if (e.type == EnemyType.ALKARISI) sin(e.animTime * 1.4f) * 4f else 0f

        drawOval(
            color = COLOR_SHADOW,
            topLeft = Offset(e.x - shadowW * 0.5f, e.y + e.radius * 0.55f),
            size = Size(shadowW, 9f),
        )

        val dstX = (e.x - sizePx * 0.5f).roundToInt()
        val dstY = (e.y + floatOffset - sizePx * 0.5f).roundToInt()
        val alpha = if (e.hitFlashTimer > 0f) 0.65f else 1f

        if (e.facingRight) {
            drawImage(
                image = img,
                dstOffset = IntOffset(dstX, dstY),
                dstSize = dstSize,
                filterQuality = FilterQuality.None,
                alpha = alpha,
            )
        } else {
            withTransform({
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(e.x, e.y))
            }) {
                drawImage(
                    image = img,
                    dstOffset = IntOffset(dstX, dstY),
                    dstSize = dstSize,
                    filterQuality = FilterQuality.None,
                    alpha = alpha,
                )
            }
        }

        if (e.hitFlashTimer > 0f) {
            drawCircle(
                color = Color(0x99FFFFFF),
                radius = e.radius * 0.8f,
                center = Offset(e.x, e.y + floatOffset),
            )
        }

        if (e.hp < e.maxHp && e.maxHp > 0f) {
            val barW = sizePx * 0.7f
            val bx = e.x - barW * 0.5f
            val by = e.y - sizePx * 0.52f - 5f + floatOffset
            val ratio = (e.hp / e.maxHp).coerceIn(0f, 1f)
            drawRect(COLOR_HP_BG, Offset(bx - 1f, by - 1f), Size(barW + 2f, 6f))
            drawRect(COLOR_HP_FILL, Offset(bx, by), Size(barW * ratio, 4f))
        }
    }
}

private fun DrawScope.drawPlayer(engine: GameEngine, atlas: PixelSpriteAtlas) {
    val p = engine.player

    drawCircle(color = COLOR_GLOW_PLAYER_OUTER, radius = 44f, center = Offset(p.x, p.y + 4f))
    drawCircle(color = COLOR_GLOW_PLAYER_INNER, radius = 24f, center = Offset(p.x, p.y + 4f))

    drawOval(
        color = COLOR_SHADOW_STRONG,
        topLeft = Offset(p.x - 18f, p.y + 15f),
        size = Size(36f, 11f),
    )

    val sprite = when {
        p.hurtFlashTimer > 0.08f -> atlas.alpFlash
        !p.isMoving -> atlas.alpIdle
        (p.walkAnimTime.toInt() and 1) == 0 -> atlas.alpWalkA
        else -> atlas.alpWalkB
    }

    val blinkAlpha = if (p.invulnTimer > 0f && ((p.invulnTimer * 18f).toInt() and 1) == 0) {
        0.48f
    } else 1f

    val bob = if (p.isMoving) -kotlin.math.abs(sin(p.walkAnimTime)) * 3.5f else sin(p.walkAnimTime) * 1.4f
    val dstX = (p.x - 27f).roundToInt()
    val dstY = (p.y + bob - 29.7f).roundToInt()

    if (p.facingRight) {
        drawImage(
            image = sprite,
            dstOffset = IntOffset(dstX, dstY),
            dstSize = SIZE_PLAYER,
            filterQuality = FilterQuality.None,
            alpha = blinkAlpha,
        )
    } else {
        withTransform({
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(p.x, p.y))
        }) {
            drawImage(
                image = sprite,
                dstOffset = IntOffset(dstX, dstY),
                dstSize = SIZE_PLAYER,
                filterQuality = FilterQuality.None,
                alpha = blinkAlpha,
            )
        }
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

        drawArc(
            color = COLOR_TURQUOISE.copy(alpha = fade * 0.45f),
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(slash.x - outerR, slash.y - outerR),
            size = Size(outerR * 2f, outerR * 2f),
            style = Stroke(width = innerStroke * 1.9f, cap = StrokeCap.Round),
        )

        drawArc(
            color = COLOR_BLADE_CORE.copy(alpha = fade * 0.95f),
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(slash.x - outerR * 0.95f, slash.y - outerR * 0.95f),
            size = Size(outerR * 1.9f, outerR * 1.9f),
            style = Stroke(width = innerStroke * 0.55f, cap = StrokeCap.Round),
        )

        val goldR = outerR * 0.72f
        drawArc(
            color = COLOR_GOLD.copy(alpha = fade * 0.72f),
            startAngle = startDeg + sweepDeg * 0.12f,
            sweepAngle = sweepDeg * 0.76f,
            useCenter = false,
            topLeft = Offset(slash.x - goldR, slash.y - goldR),
            size = Size(goldR * 2f, goldR * 2f),
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )

        val tipFraction = if (slash.swingDirection > 0) t else (1f - t)
        val tipAngle = slash.angle - slash.arcWidth * 0.5f + slash.arcWidth * tipFraction
        drawCircle(
            color = Color.White.copy(alpha = fade),
            radius = 8f * (1f - t * 0.4f),
            center = Offset(slash.x + cos(tipAngle) * outerR, slash.y + sin(tipAngle) * outerR),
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
