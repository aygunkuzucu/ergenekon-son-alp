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
import com.example.ergenekon.engine.boss.BossAttackState
import com.example.ergenekon.engine.boss.BossAttackType
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.boss.BossZoneKind
import com.example.ergenekon.engine.boss.DemirKurtConfig
import com.example.ergenekon.engine.hazards.HazardState
import com.example.ergenekon.engine.weapons.ProjectileKind
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GemTier
import com.example.ergenekon.model.HazardKind
import com.example.ergenekon.model.StageDef
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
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
    atlas: PixelSpriteAtlas = remember { PixelSpriteAtlas() },
) {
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

            val stage = engine.currentStageDef

            // 1. Tiled basalt valley floor (themed per stage map)
            drawArenaFloor(viewLeft, viewRight, viewTop, viewBottom, stage)

            // 2. Central Ergenekon sanctuary medallion & Göktürk tamgas
            drawCenterMedallion(engine.worldTime, renderCache, stage)
            drawFloorRunes(engine, viewLeft, viewRight, viewTop, viewBottom, renderCache, stage)

            // 3. Outer basalt walls with bronze corner trims
            drawArenaWalls(renderCache, stage)

            // 4. XP crystals & interactable treasure chests
            drawXpGems(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)
            drawTreasureChests(engine, atlas, viewLeft, viewRight, viewTop, viewBottom, renderCache)
            drawMapChests(engine, atlas, viewLeft, viewRight, viewTop, viewBottom, renderCache)

            // 5. Ancient braziers & stone obelisks
            drawLandmarks(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)

            // 5b. Expanding shockwaves, spectral chains & regional environmental hazards
            drawShockwaves(engine)
            drawSpectralChains(engine, renderCache)
            drawRegionalHazards(engine, renderCache)
            drawBossZones(engine, renderCache)

            // 5c. Boss attack telegraphs & recovery vulnerability indicator (under actors for crisp readability)
            drawBossTelegraphs(engine, renderCache)

            // 6. Enemies (culled outside camera) with elite/slow/burn indicators
            drawEnemies(engine, atlas, viewLeft, viewRight, viewTop, viewBottom, renderCache)

            // 7. Player hero ALP
            drawPlayer(engine, atlas)

            // 8. Automatic curved sabre (Kilij) slash arcs
            drawSlashes(engine.weaponSystem.activeSlashes)

            // 8b. Phase 2 legendary weapons: orbiting blades, projectiles, and chaining lightning
            drawOrbitingBlades(engine, atlas)
            drawProjectiles(engine, atlas)
            drawBossProjectiles(engine, renderCache)
            drawLightningBolts(engine)

            // 9. Pooled pixel particles & crisp impact rings/cross-flashes
            drawParticles(engine)
            drawImpactRings(engine)

            // 10. Floating damage popups
            drawDamageTexts(engine, renderCache.damagePaint)
        }

        // Screen-space directional beacon arrow for off-screen treasure chests
        drawOffscreenChestIndicator(engine, camX, camY, w, h, renderCache)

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

        // Crisp action impact / crit / combo-milestone edge flash
        if (engine.impactFlashAlpha > 0.01f) {
            drawRect(
                color = engine.impactFlashColor,
                alpha = engine.impactFlashAlpha * 0.32f,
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

    val beaconArrowPath = Path().apply {
        moveTo(14f, 0f)
        lineTo(-10f, -9f)
        lineTo(-5f, 0f)
        lineTo(-10f, 9f)
        close()
    }

    val stroke6 = Stroke(width = 6f)
    val stroke4 = Stroke(width = 4f)
    val stroke3 = Stroke(width = 3f)
    val stroke2 = Stroke(width = 2f)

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
private val SIZE_ROOT_STALKER = IntSize(42, 42)
private val SIZE_FROST_HOUND = IntSize(42, 42)
private val SIZE_STEPPE_RAIDER = IntSize(46, 46)
private val SIZE_SHADOW_WRAITH = IntSize(46, 46)
private val SIZE_DEMIR_KURT = IntSize(112, 94)
private val SIZE_BUZUL_CADISI = IntSize(102, 102)
private val SIZE_KIZIL_GULYABANI = IntSize(116, 100)
private val SIZE_ERLIK_GOLGESI = IntSize(118, 108)
private val SIZE_PLAYER = IntSize(54, 54)
private val SIZE_CHEST = IntSize(42, 32)
private val SIZE_GOK_BLADE = IntSize(42, 22)
private val SIZE_TENGRI_BLADE = IntSize(54, 30)
private val SIZE_ARROW = IntSize(30, 12)
private val SIZE_FLAME_ARROW = IntSize(38, 14)
private val SIZE_AXE = IntSize(34, 34)
private val SIZE_MOUNTAIN_AXE = IntSize(46, 46)

private val COLOR_SLOW_AURA = Color(0x55A855F7)
private val COLOR_BURN_EMBER = Color(0xFFF97316)
private val COLOR_BURN_CORE = Color(0xFFFDE047)
private val COLOR_ELITE_GOLD = Color(0xFFF2C94C)
private val COLOR_CHEST_GLOW = Color(0x44F2C94C)
private val COLOR_CHEST_GLOW_INNER = Color(0x77FDE047)
private val COLOR_MAP_CHEST_RING = Color(0xFF34D399)
private val COLOR_MAP_CHEST_GLOW = Color(0x3D34D399)
private val COLOR_MAP_CHEST_GLOW_INNER = Color(0x6622D3EE)
private val COLOR_LIGHTNING_OUTER = Color(0xFF3B82F6)
private val COLOR_LIGHTNING_MID = Color(0xFF93C5FD)
private val COLOR_LIGHTNING_CORE = Color(0xFFFFFFFF)
private val COLOR_SPECTRAL_BASE = Color(0xFFA855F7)
private val COLOR_SPECTRAL_BRIGHT = Color(0xFFD8B4FE)
private val COLOR_FIRE_TRAIL = Color(0x88F97316)
private val COLOR_FLAME_TRAIL = Color(0xAAEF4444)

private const val TWO_PI = (PI * 2.0).toFloat()
private val STAR_COS = FloatArray(8) { i -> cos((i / 8f) * TWO_PI) }
private val STAR_SIN = FloatArray(8) { i -> sin((i / 8f) * TWO_PI) }

private fun DrawScope.drawArenaFloor(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    stage: StageDef,
) {
    val tile = GameConfig.TILE_SIZE
    val minTx = floor((viewLeft.coerceAtLeast(-GameConfig.ARENA_HALF_WIDTH)) / tile).toInt()
    val maxTx = floor((viewRight.coerceAtMost(GameConfig.ARENA_HALF_WIDTH - 1f)) / tile).toInt()
    val minTy = floor((viewTop.coerceAtLeast(-GameConfig.ARENA_HALF_HEIGHT)) / tile).toInt()
    val maxTy = floor((viewBottom.coerceAtMost(GameConfig.ARENA_HALF_HEIGHT - 1f)) / tile).toInt()

    val tileDark = Color(stage.tileDarkHex)
    val tileAlt = Color(stage.tileAltHex)
    val tileAccent = Color(stage.tileAccentHex)
    val tileGrout = Color(stage.tileGroutHex)

    val tileSize = Size(tile, tile)
    val groutH = Size(tile, 2f)
    val groutV = Size(2f, tile)
    val crackLight = Size(16f, 4f)
    val crackDark = Size(12f, 4f)

    for (ty in minTy..maxTy) {
        for (tx in minTx..maxTx) {
            val hash = ((tx * 73856093) xor (ty * 19349663)) and 0x7
            val baseColor = when {
                (tx + ty) % 2 == 0 && hash == 0 -> tileAccent
                (tx + ty) % 2 == 0 -> tileAlt
                else -> tileDark
            }
            val px = tx * tile
            val py = ty * tile
            drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
            drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutH)
            drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutV)
            if (hash == 3) {
                drawRect(color = COLOR_TILE_CRACK_LIGHT, topLeft = Offset(px + 12f, py + 18f), size = crackLight)
            } else if (hash == 6) {
                drawRect(color = COLOR_TILE_CRACK_DARK, topLeft = Offset(px + 34f, py + 38f), size = crackDark)
            }
        }
    }
}

private fun DrawScope.drawCenterMedallion(worldTime: Float, cache: RenderCache, stage: StageDef) {
    val pulse = 0.22f + 0.08f * sin(worldTime * 1.9f)
    val gold = COLOR_BRONZE.copy(alpha = 0.45f)
    val accent = Color(stage.runeAccentHex).copy(alpha = pulse)

    drawCircle(color = Color(stage.tileAccentHex).copy(alpha = 0.65f), radius = 165f, center = Offset.Zero)
    drawCircle(color = gold, radius = 165f, center = Offset.Zero, style = cache.stroke6)
    drawCircle(color = accent, radius = 132f, center = Offset.Zero, style = cache.stroke3)
    drawCircle(color = gold, radius = 78f, center = Offset.Zero, style = cache.stroke4)

    for (i in 0 until 8) {
        val c = STAR_COS[i]
        val s = STAR_SIN[i]
        drawLine(
            color = accent,
            start = Offset(c * 78f, s * 78f),
            end = Offset(c * 132f, s * 132f),
            strokeWidth = 3f,
        )
    }
    drawPath(cache.centerDiamondPath, color = gold, style = cache.stroke4)
    drawCircle(color = accent, radius = 10f, center = Offset.Zero)
}

private fun DrawScope.drawFloorRunes(
    engine: GameEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    cache: RenderCache,
    stage: StageDef,
) {
    val glow = 0.16f + 0.05f * sin(engine.worldTime * 2.2f)
    val runeColor = Color(stage.runeAccentHex).copy(alpha = glow)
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

private fun DrawScope.drawArenaWalls(cache: RenderCache, stage: StageDef) {
    val hw = GameConfig.ARENA_HALF_WIDTH
    val hh = GameConfig.ARENA_HALF_HEIGHT
    val t = GameConfig.ARENA_WALL_THICKNESS
    val wallColor = Color(stage.wallHex)
    val wallTop = Color(stage.wallTopHex)

    drawRect(wallColor, Offset(-hw, -hh), Size(hw * 2f, t))
    drawRect(wallColor, Offset(-hw, hh - t), Size(hw * 2f, t))
    drawRect(wallColor, Offset(-hw, -hh), Size(t, hh * 2f))
    drawRect(wallColor, Offset(hw - t, -hh), Size(t, hh * 2f))

    drawRect(wallTop, Offset(-hw + t - 10f, -hh + t - 10f), Size((hw - t) * 2f + 20f, 10f))
    drawRect(wallTop, Offset(-hw + t - 10f, hh - t), Size((hw - t) * 2f + 20f, 10f))
    drawRect(wallTop, Offset(-hw + t - 10f, -hh + t - 10f), Size(10f, (hh - t) * 2f + 20f))
    drawRect(wallTop, Offset(hw - t, -hh + t - 10f), Size(10f, (hh - t) * 2f + 20f))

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
    cache: RenderCache,
) {
    val active = engine.enemyPool.active
    for (i in active.indices) {
        val e: EnemyEntity = active[i]
        if (!e.active || e.hp <= 0f) continue
        if (e.x < viewLeft - 50f || e.x > viewRight + 50f || e.y < viewTop - 50f || e.y > viewBottom + 50f) {
            continue
        }
        val activeBossProfile = if (e.isBoss && engine.bossController.activeBossId == e.id) {
            engine.bossController.profile
        } else null
        val isDemirKurt = activeBossProfile == BossProfile.DEMIR_KURT
        val isCustomBoss = activeBossProfile != null && activeBossProfile != BossProfile.STANDARD_STAGE_BOSS
        val isBurrowedBoss = activeBossProfile == BossProfile.KIZIL_GULYABANI && engine.bossController.isBurrowed
        val frameToggle = (e.animTime.toInt() and 1) == 0

        if (isBurrowedBoss) {
            // Render underground rumble mound instead of standing boss body
            val pulse = 0.72f + 0.28f * sin(engine.worldTime * 22f)
            drawCircle(color = Color(0x55991B1B), radius = 38f * pulse, center = Offset(e.x, e.y))
            drawCircle(
                color = Color(0xFFDC2626).copy(alpha = 0.85f * pulse),
                radius = 28f * pulse,
                center = Offset(e.x, e.y),
                style = cache.stroke4,
            )
            continue
        }

        val img: ImageBitmap
        val dstSize: IntSize
        val sizePxW: Float
        val sizePxH: Float
        val shadowW: Float
        when {
            activeBossProfile == BossProfile.DEMIR_KURT -> {
                img = when {
                    e.hitFlashTimer > 0.08f -> atlas.demirKurtFlash
                    frameToggle -> atlas.demirKurtA
                    else -> atlas.demirKurtB
                }
                dstSize = SIZE_DEMIR_KURT
                sizePxW = SIZE_DEMIR_KURT.width.toFloat()
                sizePxH = SIZE_DEMIR_KURT.height.toFloat()
                shadowW = 86f
            }
            activeBossProfile == BossProfile.BUZUL_CADISI -> {
                img = when {
                    e.hitFlashTimer > 0.08f -> atlas.bossWhiteFlash
                    frameToggle -> atlas.buzulCadisiA
                    else -> atlas.buzulCadisiB
                }
                dstSize = SIZE_BUZUL_CADISI
                sizePxW = SIZE_BUZUL_CADISI.width.toFloat()
                sizePxH = SIZE_BUZUL_CADISI.height.toFloat()
                shadowW = 72f
            }
            activeBossProfile == BossProfile.KIZIL_GULYABANI -> {
                img = when {
                    e.hitFlashTimer > 0.08f -> atlas.bossWhiteFlash
                    frameToggle -> atlas.kizilGulyabaniA
                    else -> atlas.kizilGulyabaniB
                }
                dstSize = SIZE_KIZIL_GULYABANI
                sizePxW = SIZE_KIZIL_GULYABANI.width.toFloat()
                sizePxH = SIZE_KIZIL_GULYABANI.height.toFloat()
                shadowW = 90f
            }
            activeBossProfile == BossProfile.ERLIK_GOLGESI -> {
                img = when {
                    e.hitFlashTimer > 0.08f -> atlas.bossWhiteFlash
                    frameToggle -> atlas.erlikGolgesiA
                    else -> atlas.erlikGolgesiB
                }
                dstSize = SIZE_ERLIK_GOLGESI
                sizePxW = SIZE_ERLIK_GOLGESI.width.toFloat()
                sizePxH = SIZE_ERLIK_GOLGESI.height.toFloat()
                shadowW = 84f
            }
            else -> {
                val baseDstSize: IntSize
                val baseSizePx: Float
                val baseShadowW: Float
                when (e.type) {
                    EnemyType.KARABURA -> {
                        img = if (frameToggle) atlas.karaburaA else atlas.karaburaB
                        baseDstSize = SIZE_KARABURA
                        baseSizePx = 40f
                        baseShadowW = 28f
                    }
                    EnemyType.ALKARISI -> {
                        img = if (frameToggle) atlas.alkarisiA else atlas.alkarisiB
                        baseDstSize = SIZE_ALKARISI
                        baseSizePx = 44f
                        baseShadowW = 24f
                    }
                    EnemyType.GULYABANI -> {
                        img = if (frameToggle) atlas.gulyabaniA else atlas.gulyabaniB
                        baseDstSize = SIZE_GULYABANI
                        baseSizePx = 58f
                        baseShadowW = 40f
                    }
                    EnemyType.ROOT_STALKER -> {
                        img = if (frameToggle) atlas.rootStalkerA else atlas.rootStalkerB
                        baseDstSize = SIZE_ROOT_STALKER
                        baseSizePx = 42f
                        baseShadowW = 30f
                    }
                    EnemyType.FROST_HOUND -> {
                        img = if (frameToggle) atlas.frostHoundA else atlas.frostHoundB
                        baseDstSize = SIZE_FROST_HOUND
                        baseSizePx = 42f
                        baseShadowW = 28f
                    }
                    EnemyType.STEPPE_RAIDER -> {
                        img = if (frameToggle) atlas.steppeRaiderA else atlas.steppeRaiderB
                        baseDstSize = SIZE_STEPPE_RAIDER
                        baseSizePx = 46f
                        baseShadowW = 30f
                    }
                    EnemyType.SHADOW_WRAITH -> {
                        img = if (frameToggle) atlas.shadowWraithA else atlas.shadowWraithB
                        baseDstSize = SIZE_SHADOW_WRAITH
                        baseSizePx = 46f
                        baseShadowW = 26f
                    }
                }
                val bossScale = if (e.isBoss) 1.85f else 1f
                dstSize = if (e.isBoss) {
                    IntSize((baseDstSize.width * bossScale).roundToInt(), (baseDstSize.height * bossScale).roundToInt())
                } else baseDstSize
                sizePxW = baseSizePx * bossScale
                sizePxH = baseSizePx * bossScale
                shadowW = baseShadowW * bossScale
            }
        }
        val sizePx = sizePxH

        val bossJumpHeight = if (e.isBoss && engine.bossController.activeBossId == e.id) {
            engine.bossController.attack.jumpHeight
        } else 0f
        val floatOffset = if (!isCustomBoss && (e.type == EnemyType.ALKARISI || e.type == EnemyType.SHADOW_WRAITH)) {
            sin(e.animTime * 1.4f) * 4f
        } else 0f
        val renderOffsetY = floatOffset - bossJumpHeight
        val shadowScale = (1f - (bossJumpHeight / 210f)).coerceIn(0.45f, 1f)

        drawOval(
            color = COLOR_SHADOW,
            topLeft = Offset(e.x - shadowW * 0.5f * shadowScale, e.y + e.radius * 0.52f),
            size = Size(shadowW * shadowScale, (if (e.isBoss) 17f else 9f) * shadowScale),
        )

        if (e.isBoss) {
            val bPulse = 0.78f + 0.22f * sin(engine.worldTime * 4.5f)
            val phaseAura = when (activeBossProfile) {
                BossProfile.DEMIR_KURT -> when (engine.bossController.phase) {
                    BossPhase.PHASE_1_IRON_HUNTER -> COLOR_TURQUOISE
                    BossPhase.PHASE_2_BLOOD_MOON -> Color(0xFFE11D48)
                    BossPhase.PHASE_3_ANCIENT_FURY -> COLOR_ELITE_GOLD
                }
                BossProfile.BUZUL_CADISI -> Color(0xFF38BDF8)
                BossProfile.KIZIL_GULYABANI -> Color(0xFFDC2626)
                BossProfile.ERLIK_GOLGESI -> Color(0xFFA855F7)
                else -> Color(0xFFE11D48)
            }
            drawCircle(
                color = phaseAura.copy(alpha = 0.18f * bPulse),
                radius = e.radius * 1.60f * bPulse,
                center = Offset(e.x, e.y + renderOffsetY),
            )
            drawCircle(
                color = (if (isCustomBoss) phaseAura else COLOR_ELITE_GOLD).copy(alpha = 0.76f * bPulse),
                radius = e.radius * 1.28f * bPulse,
                center = Offset(e.x, e.y + renderOffsetY),
                style = cache.stroke4,
            )
            // Frost Witch active ice shield dome
            if (activeBossProfile == BossProfile.BUZUL_CADISI && engine.bossController.isShieldActive) {
                val sPulse = 0.88f + 0.12f * sin(engine.worldTime * 10f)
                drawCircle(
                    color = Color(0x337DD3FC),
                    radius = e.radius * 1.72f * sPulse,
                    center = Offset(e.x, e.y + renderOffsetY),
                )
                drawCircle(
                    color = Color(0xFFE0F2FE).copy(alpha = 0.88f),
                    radius = e.radius * 1.72f * sPulse,
                    center = Offset(e.x, e.y + renderOffsetY),
                    style = cache.stroke4,
                )
            }
            // Shadow of Erlik echo-linked invulnerable barrier
            if (activeBossProfile == BossProfile.ERLIK_GOLGESI && engine.bossController.isInvulnerable) {
                val iPulse = 0.86f + 0.14f * sin(engine.worldTime * 12f)
                drawCircle(
                    color = Color(0x33A855F7),
                    radius = e.radius * 1.85f * iPulse,
                    center = Offset(e.x, e.y + renderOffsetY),
                )
                drawCircle(
                    color = Color(0xFFE9D5FF).copy(alpha = 0.90f),
                    radius = e.radius * 1.85f * iPulse,
                    center = Offset(e.x, e.y + renderOffsetY),
                    style = cache.stroke4,
                )
            }
        }
        // Spectral echo tether line back to Erlik Gölgesi
        if (e.isBossEcho) {
            val echoPulse = 0.65f + 0.35f * sin(engine.worldTime * 9f + e.id)
            drawCircle(
                color = Color(0xFFD8B4FE).copy(alpha = 0.72f * echoPulse),
                radius = e.radius * 1.4f,
                center = Offset(e.x, e.y + floatOffset),
                style = cache.stroke3,
            )
            val bossRef = engine.bossController.activeBoss
            if (bossRef != null && bossRef.active && bossRef.hp > 0f) {
                drawLine(
                    color = Color(0x99C084FC),
                    start = Offset(e.x, e.y),
                    end = Offset(bossRef.x, bossRef.y),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }
        }

        val dstX = (e.x - sizePxW * 0.5f).roundToInt()
        val dstY = (e.y + renderOffsetY - sizePxH * 0.5f).roundToInt()
        val alpha = if (e.hitFlashTimer > 0f && !isDemirKurt) 0.65f else 1f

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

        if (e.isBoss && !isCustomBoss) {
            // Monumental horned golden crown above generic fallback bosses
            val cy = e.y - sizePx * 0.52f - 16f + renderOffsetY
            drawRect(COLOR_ELITE_GOLD, Offset(e.x - 16f, cy + 4f), Size(32f, 8f))
            drawRect(COLOR_ELITE_GOLD, Offset(e.x - 16f, cy - 5f), Size(6f, 10f))
            drawRect(COLOR_ELITE_GOLD, Offset(e.x - 3f, cy - 8f), Size(6f, 13f))
            drawRect(COLOR_ELITE_GOLD, Offset(e.x + 10f, cy - 5f), Size(6f, 10f))
            drawRect(Color(0xFFE11D48), Offset(e.x - 3f, cy + 5f), Size(6f, 5f))
        } else if (e.isElite) {
            val haloPulse = 0.72f + 0.28f * sin(engine.worldTime * 5f + e.id)
            drawCircle(
                color = COLOR_ELITE_GOLD.copy(alpha = 0.55f * haloPulse),
                radius = e.radius * 1.35f,
                center = Offset(e.x, e.y + floatOffset),
                style = cache.stroke3,
            )
            // Small golden crown pip above elite enemy
            drawRect(
                color = COLOR_ELITE_GOLD,
                topLeft = Offset(e.x - 5f, e.y - sizePx * 0.52f - 13f + floatOffset),
                size = Size(10f, 5f),
            )
        }

        if (e.slowTimer > 0f) {
            drawCircle(
                color = COLOR_SLOW_AURA,
                radius = e.radius * 1.12f,
                center = Offset(e.x, e.y + floatOffset),
            )
        }

        if (e.hitFlashTimer > 0f) {
            val flashAlpha = (e.hitFlashTimer / 0.16f).coerceIn(0f, 1f)
            drawCircle(
                color = Color.White.copy(alpha = 0.65f * flashAlpha),
                radius = e.radius * 0.92f,
                center = Offset(e.x, e.y + floatOffset),
            )
            // Crisp diagonal X hit-slash flash on struck enemies
            val span = e.radius * 1.15f
            drawLine(
                color = COLOR_GOLD.copy(alpha = 0.9f * flashAlpha),
                start = Offset(e.x - span, e.y + floatOffset - span),
                end = Offset(e.x + span, e.y + floatOffset + span),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = COLOR_BLADE_CORE.copy(alpha = 0.9f * flashAlpha),
                start = Offset(e.x + span, e.y + floatOffset - span),
                end = Offset(e.x - span, e.y + floatOffset + span),
                strokeWidth = 2.5f,
                cap = StrokeCap.Round,
            )
        }

        if (e.burnTimer > 0f) {
            val flicker = sin(engine.worldTime * 18f + e.id) * 4f
            drawRect(
                color = COLOR_BURN_EMBER,
                topLeft = Offset(e.x - 10f + flicker * 0.6f, e.y - e.radius * 0.6f + floatOffset),
                size = Size(7f, 7f),
            )
            drawRect(
                color = COLOR_BURN_CORE,
                topLeft = Offset(e.x + 4f - flicker * 0.5f, e.y - e.radius * 0.2f + floatOffset),
                size = Size(5f, 5f),
            )
        }

        if (e.hp < e.maxHp && e.maxHp > 0f && !e.isBoss) {
            val barW = sizePx * 0.7f
            val bx = e.x - barW * 0.5f
            val by = e.y - sizePx * 0.52f - 5f + renderOffsetY
            val ratio = (e.hp / e.maxHp).coerceIn(0f, 1f)
            drawRect(COLOR_HP_BG, Offset(bx - 1f, by - 1f), Size(barW + 2f, 6f))
            drawRect(COLOR_HP_FILL, Offset(bx, by), Size(barW * ratio, 4f))
        }
    }
}

private fun DrawScope.drawBossTelegraphs(engine: GameEngine, cache: RenderCache) {
    val controller = engine.bossController
    val boss = controller.activeBoss ?: return
    if (!boss.active || boss.hp <= 0f) return
    val atk = controller.attack
    if (atk.state == BossAttackState.IDLE) return

    val p = atk.progress
    when (atk.state) {
        BossAttackState.TELEGRAPH -> {
            when (atk.type) {
                BossAttackType.CHARGE -> {
                    val deg = Math.toDegrees(atan2(atk.dirY.toDouble(), atk.dirX.toDouble())).toFloat()
                    val halfW = atk.laneHalfWidth
                    val len = atk.laneLength
                    val tint = if (atk.directionLocked) Color(0xFFFF4D6D) else Color(0xFFE11D48)
                    val pulse = 0.72f + 0.28f * sin(engine.worldTime * 20f)
                    withTransform({
                        translate(atk.originX, atk.originY)
                        rotate(deg, pivot = Offset.Zero)
                    }) {
                        // Outer corridor warning band
                        drawRect(
                            color = tint.copy(alpha = 0.16f + 0.14f * p),
                            topLeft = Offset(0f, -halfW),
                            size = Size(len, halfW * 2f),
                        )
                        // Filling telegraph progress bar inside corridor
                        drawRect(
                            color = tint.copy(alpha = 0.26f * pulse),
                            topLeft = Offset(0f, -halfW),
                            size = Size(len * p, halfW * 2f),
                        )
                        // Crisp outer border
                        drawRect(
                            color = (if (atk.directionLocked) COLOR_ELITE_GOLD else tint).copy(alpha = 0.85f * pulse),
                            topLeft = Offset(0f, -halfW),
                            size = Size(len, halfW * 2f),
                            style = cache.stroke3,
                        )
                        // Directional chevrons showing locked charge vector
                        val chevColor = COLOR_ELITE_GOLD.copy(alpha = 0.85f)
                        for (c in 1..4) {
                            val cx = len * (c / 5f)
                            drawLine(chevColor, Offset(cx - 12f, -14f), Offset(cx + 8f, 0f), 3.5f, StrokeCap.Round)
                            drawLine(chevColor, Offset(cx - 12f, 14f), Offset(cx + 8f, 0f), 3.5f, StrokeCap.Round)
                        }
                    }
                }
                BossAttackType.SHOCKWAVE -> {
                    val pulse = 0.75f + 0.25f * sin(engine.worldTime * 18f)
                    val center = Offset(atk.originX, atk.originY)
                    // Outer exact-radius boundary ring
                    drawCircle(
                        color = Color(0xFFE11D48).copy(alpha = 0.85f * pulse),
                        radius = atk.maxRadius,
                        center = center,
                        style = cache.stroke4,
                    )
                    // Filling danger zone showing detonation timing
                    drawCircle(
                        color = Color(0xFFE11D48).copy(alpha = 0.14f + 0.20f * p),
                        radius = atk.currentRadius,
                        center = center,
                    )
                    drawCircle(
                        color = COLOR_ELITE_GOLD.copy(alpha = 0.82f),
                        radius = atk.currentRadius,
                        center = center,
                        style = cache.stroke2,
                    )
                }
                BossAttackType.POUNCE -> {
                    val pulse = 0.72f + 0.28f * sin(engine.worldTime * 22f)
                    val target = Offset(atk.targetX, atk.targetY)
                    // Exact landing AoE reticle matching BossController impact radius
                    drawCircle(
                        color = Color(0xFFE11D48).copy(alpha = 0.16f + 0.18f * p),
                        radius = atk.maxRadius,
                        center = target,
                    )
                    drawCircle(
                        color = COLOR_ELITE_GOLD.copy(alpha = 0.90f * pulse),
                        radius = atk.maxRadius,
                        center = target,
                        style = cache.stroke4,
                    )
                    // Expanding inner timing circle
                    drawCircle(
                        color = Color(0xFFFF4D6D).copy(alpha = 0.32f),
                        radius = atk.currentRadius,
                        center = target,
                    )
                    // Crosshair ticks
                    val cr = atk.maxRadius * 0.35f
                    val crossColor = COLOR_ELITE_GOLD.copy(alpha = 0.88f)
                    drawLine(crossColor, Offset(target.x - cr, target.y), Offset(target.x + cr, target.y), 3f, StrokeCap.Round)
                    drawLine(crossColor, Offset(target.x, target.y - cr), Offset(target.x, target.y + cr), 3f, StrokeCap.Round)
                }
                BossAttackType.ICE_VOLLEY -> {
                    val deg = Math.toDegrees(atan2(atk.dirY.toDouble(), atk.dirX.toDouble())).toFloat()
                    withTransform({
                        translate(boss.x, boss.y)
                        rotate(deg, pivot = Offset.Zero)
                    }) {
                        drawLine(
                            color = Color(0xFF7DD3FC).copy(alpha = 0.65f + 0.35f * p),
                            start = Offset(18f, 0f),
                            end = Offset(160f * p + 40f, 0f),
                            strokeWidth = 5f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                BossAttackType.FROST_BURST -> {
                    val target = Offset(atk.targetX, atk.targetY)
                    drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.16f + 0.22f * p), radius = atk.currentRadius, center = target)
                    drawCircle(color = Color(0xFFE0F2FE).copy(alpha = 0.90f), radius = atk.maxRadius, center = target, style = cache.stroke4)
                }
                BossAttackType.ICE_SHIELD -> {
                    drawCircle(color = Color(0xFF7DD3FC).copy(alpha = 0.25f + 0.2f * p), radius = atk.currentRadius, center = Offset(boss.x, boss.y))
                    drawCircle(color = Color(0xFFE0F2FE), radius = atk.maxRadius, center = Offset(boss.x, boss.y), style = cache.stroke3)
                }
                BossAttackType.HEAVY_CLEAVE -> {
                    val startDeg = Math.toDegrees((atan2(atk.dirY, atk.dirX) - atk.arcHalfAngle).toDouble()).toFloat()
                    val sweepDeg = Math.toDegrees((atk.arcHalfAngle * 2f).toDouble()).toFloat()
                    drawArc(
                        color = Color(0xFFDC2626).copy(alpha = 0.24f + 0.30f * p),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = true,
                        topLeft = Offset(boss.x - atk.maxRadius, boss.y - atk.maxRadius),
                        size = Size(atk.maxRadius * 2f, atk.maxRadius * 2f),
                    )
                    drawArc(
                        color = COLOR_ELITE_GOLD.copy(alpha = 0.90f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(boss.x - atk.maxRadius, boss.y - atk.maxRadius),
                        size = Size(atk.maxRadius * 2f, atk.maxRadius * 2f),
                        style = cache.stroke4,
                    )
                }
                BossAttackType.BURROW_SLAM, BossAttackType.SUMMON_MINIONS -> {
                    val center = Offset(boss.x, boss.y)
                    drawCircle(color = Color(0xFFDC2626).copy(alpha = 0.18f + 0.20f * p), radius = atk.maxRadius * 0.65f, center = center)
                    drawCircle(color = Color(0xFFFB923C).copy(alpha = 0.88f), radius = atk.currentRadius, center = center, style = cache.stroke4)
                }
                BossAttackType.SHADOW_JUDGMENT -> {
                    val target = Offset(atk.targetX, atk.targetY)
                    drawCircle(color = Color(0xFFA855F7).copy(alpha = 0.18f + 0.24f * p), radius = atk.currentRadius, center = target)
                    drawCircle(color = Color(0xFFE9D5FF).copy(alpha = 0.92f), radius = atk.maxRadius, center = target, style = cache.stroke4)
                }
                BossAttackType.SUMMON_ECHOES, BossAttackType.ECHO_SHIELD -> {
                    val center = Offset(boss.x, boss.y)
                    drawCircle(color = Color(0xFFA855F7).copy(alpha = 0.18f + 0.18f * p), radius = atk.currentRadius, center = center)
                    drawCircle(color = COLOR_ELITE_GOLD.copy(alpha = 0.88f), radius = atk.maxRadius, center = center, style = cache.stroke3)
                }
                BossAttackType.NONE -> Unit
            }
        }
        BossAttackState.ACTIVE -> {
            when (atk.type) {
                BossAttackType.SHOCKWAVE -> {
                    val fade = (1f - p * 0.75f).coerceIn(0f, 1f)
                    val center = Offset(atk.originX, atk.originY)
                    drawCircle(
                        color = Color(0xFFE11D48).copy(alpha = 0.82f * fade),
                        radius = atk.currentRadius,
                        center = center,
                        style = Stroke(width = DemirKurtConfig.SHOCKWAVE_RING_THICKNESS * (0.7f + 0.3f * fade)),
                    )
                    drawCircle(
                        color = COLOR_ELITE_GOLD.copy(alpha = 0.90f * fade),
                        radius = atk.currentRadius,
                        center = center,
                        style = cache.stroke4,
                    )
                }
                BossAttackType.POUNCE -> {
                    // Keep exact landing marker bright while Demir Kurt is airborne
                    val target = Offset(atk.targetX, atk.targetY)
                    drawCircle(
                        color = Color(0xFFE11D48).copy(alpha = 0.34f),
                        radius = atk.maxRadius,
                        center = target,
                    )
                    drawCircle(
                        color = COLOR_ELITE_GOLD,
                        radius = atk.maxRadius,
                        center = target,
                        style = cache.stroke4,
                    )
                }
                BossAttackType.CHARGE -> {
                    // Motion streak along locked lunge vector
                    drawLine(
                        color = Color(0x66FF4D6D),
                        start = Offset(atk.originX, atk.originY),
                        end = Offset(boss.x, boss.y),
                        strokeWidth = atk.laneHalfWidth * 1.15f,
                        cap = StrokeCap.Round,
                    )
                }
                BossAttackType.BURROW_SLAM -> {
                    val target = Offset(atk.targetX, atk.targetY)
                    drawCircle(color = Color(0xFFDC2626).copy(alpha = 0.22f + 0.22f * p), radius = atk.maxRadius, center = target)
                    drawCircle(color = COLOR_ELITE_GOLD, radius = atk.maxRadius, center = target, style = cache.stroke4)
                    drawCircle(color = Color(0xFFFB923C).copy(alpha = 0.45f), radius = atk.currentRadius, center = target)
                }
                else -> Unit
            }
        }
        BossAttackState.RECOVERY -> {
            // Readable golden vulnerability ring indicating free punish window
            val pulse = 0.65f + 0.35f * sin(engine.worldTime * 11f)
            val center = Offset(boss.x, boss.y)
            val rotDeg = engine.worldTime * 140f
            drawCircle(
                color = COLOR_ELITE_GOLD.copy(alpha = 0.24f * pulse),
                radius = boss.radius * 1.48f,
                center = center,
            )
            drawArc(
                color = COLOR_ELITE_GOLD.copy(alpha = 0.92f * pulse),
                startAngle = rotDeg,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(boss.x - boss.radius * 1.52f, boss.y - boss.radius * 1.52f),
                size = Size(boss.radius * 3.04f, boss.radius * 3.04f),
                style = cache.stroke4,
            )
            drawArc(
                color = COLOR_TURQUOISE.copy(alpha = 0.85f * pulse),
                startAngle = rotDeg + 180f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(boss.x - boss.radius * 1.52f, boss.y - boss.radius * 1.52f),
                size = Size(boss.radius * 3.04f, boss.radius * 3.04f),
                style = cache.stroke4,
            )
        }
        BossAttackState.IDLE -> Unit
    }
}

private fun DrawScope.drawRegionalHazards(engine: GameEngine, cache: RenderCache) {
    val slots = engine.hazardSystem.slots
    for (i in slots.indices) {
        val h = slots[i]
        if (h.state == HazardState.INACTIVE || h.state == HazardState.COOLDOWN) continue
        val center = Offset(h.x, h.y)
        val p = h.progress
        val baseColor = when (h.kind) {
            HazardKind.CURSED_ROOTS -> Color(0xFF10B981)
            HazardKind.FROZEN_PATCH_AND_ERUPTION -> Color(0xFF38BDF8)
            HazardKind.DUST_FISSURE -> Color(0xFFF97316)
            HazardKind.SHADOW_PULSE_ZONE -> Color(0xFFA855F7)
        }
        val edgeColor = when (h.kind) {
            HazardKind.CURSED_ROOTS -> Color(0xFF6EE7B7)
            HazardKind.FROZEN_PATCH_AND_ERUPTION -> Color(0xFFE0F2FE)
            HazardKind.DUST_FISSURE -> Color(0xFFFDE047)
            HazardKind.SHADOW_PULSE_ZONE -> Color(0xFFE9D5FF)
        }
        when (h.state) {
            HazardState.TELEGRAPH -> {
                val pulse = 0.65f + 0.35f * sin(engine.worldTime * 16f + h.seed)
                drawCircle(color = baseColor.copy(alpha = 0.14f + 0.16f * p), radius = h.radius * p, center = center)
                drawCircle(color = edgeColor.copy(alpha = 0.78f * pulse), radius = h.radius, center = center, style = cache.stroke3)
            }
            HazardState.ACTIVE -> {
                val fade = (1f - p * 0.35f).coerceIn(0.45f, 1f)
                drawCircle(color = baseColor.copy(alpha = 0.34f * fade), radius = h.radius, center = center)
                drawCircle(color = edgeColor.copy(alpha = 0.88f * fade), radius = h.radius, center = center, style = cache.stroke4)
                // Inner pattern marker for instant readability
                if (h.kind == HazardKind.DUST_FISSURE) {
                    val cr = h.radius * 0.65f
                    drawLine(edgeColor.copy(alpha = 0.8f), Offset(h.x - cr, h.y - cr * 0.4f), Offset(h.x + cr, h.y + cr * 0.4f), 4f, StrokeCap.Round)
                } else if (h.kind == HazardKind.CURSED_ROOTS) {
                    val cr = h.radius * 0.58f
                    drawLine(edgeColor.copy(alpha = 0.75f), Offset(h.x - cr, h.y), Offset(h.x + cr, h.y), 3.5f, StrokeCap.Round)
                    drawLine(edgeColor.copy(alpha = 0.75f), Offset(h.x, h.y - cr), Offset(h.x, h.y + cr), 3.5f, StrokeCap.Round)
                }
            }
            else -> Unit
        }
    }
}

private fun DrawScope.drawBossZones(engine: GameEngine, cache: RenderCache) {
    val zones = engine.bossController.zones
    for (i in zones.indices) {
        val z = zones[i]
        if (!z.active) continue
        val center = Offset(z.x, z.y)
        val p = z.progress
        when (z.kind) {
            BossZoneKind.FROZEN_PATCH -> {
                val fade = (1f - p * 0.55f).coerceIn(0.3f, 1f)
                drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.28f * fade), radius = z.radius, center = center)
                drawCircle(color = Color(0xFFE0F2FE).copy(alpha = 0.78f * fade), radius = z.radius, center = center, style = cache.stroke3)
            }
            BossZoneKind.SHADOW_JUDGMENT -> {
                if (z.isTelegraphing) {
                    drawCircle(color = Color(0xFFA855F7).copy(alpha = 0.16f + 0.24f * p), radius = z.radius * p, center = center)
                    drawCircle(color = Color(0xFFE9D5FF).copy(alpha = 0.90f), radius = z.radius, center = center, style = cache.stroke4)
                } else {
                    val fade = (1f - p).coerceIn(0f, 1f)
                    drawCircle(color = Color(0xFFA855F7).copy(alpha = 0.55f * fade), radius = z.radius, center = center)
                    drawCircle(color = COLOR_ELITE_GOLD.copy(alpha = 0.90f * fade), radius = z.radius, center = center, style = cache.stroke4)
                }
            }
            BossZoneKind.BURROW_RUMBLE -> {
                drawCircle(color = Color(0xFFDC2626).copy(alpha = 0.30f), radius = z.radius, center = center, style = cache.stroke3)
            }
        }
    }
}

private fun DrawScope.drawBossProjectiles(engine: GameEngine, cache: RenderCache) {
    val projectiles = engine.bossController.projectiles
    for (i in projectiles.indices) {
        val proj = projectiles[i]
        if (!proj.active) continue
        val center = Offset(proj.x, proj.y)
        val tint = Color(proj.tintHex)
        drawCircle(color = tint.copy(alpha = 0.32f), radius = proj.radius * 1.75f, center = center)
        drawCircle(color = tint, radius = proj.radius, center = center)
        drawCircle(color = Color.White, radius = proj.radius * 0.45f, center = center)
        drawCircle(color = Color(0xFF0C4A6E), radius = proj.radius, center = center, style = cache.stroke2)
    }
}

private fun DrawScope.drawPlayer(engine: GameEngine, atlas: PixelSpriteAtlas) {
    val p = engine.player

    drawCircle(color = COLOR_GLOW_PLAYER_OUTER, radius = 44f, center = Offset(p.x, p.y + 4f))
    drawCircle(color = COLOR_GLOW_PLAYER_INNER, radius = 24f, center = Offset(p.x, p.y + 4f))

    // Glowing combat combo aura around Alp when combo tier is active
    val comboTier = engine.comboTier
    if (comboTier >= 1) {
        val auraColor = when (comboTier) {
            1 -> COLOR_TURQUOISE
            2 -> Color(0xFFF59E0B)
            3 -> COLOR_GOLD
            else -> Color(0xFFFF4D6D)
        }
        val auraPulse = 0.85f + 0.15f * sin(engine.worldTime * (6f + comboTier * 2f))
        drawCircle(
            color = auraColor.copy(alpha = (0.28f + comboTier * 0.08f) * auraPulse),
            radius = (34f + comboTier * 6f) * auraPulse,
            center = Offset(p.x, p.y + 4f),
            style = Stroke(width = 2.5f + comboTier * 0.7f),
        )
    }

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

private fun DrawScope.drawImpactRings(engine: GameEngine) {
    val active = engine.impactRingPool.active
    for (i in active.indices) {
        val ring = active[i]
        if (!ring.active) continue
        val a = ring.alpha
        val r = ring.currentRadius
        val w = (ring.strokeWidth * (1f - ring.progress * 0.55f)).coerceAtLeast(1.5f)
        drawCircle(
            color = ring.color.copy(alpha = a * 0.85f),
            radius = r,
            center = Offset(ring.x, ring.y),
            style = Stroke(width = w),
        )
        if (ring.drawCrossFlash) {
            val ray = r * 1.18f
            val inner = r * 0.35f
            val rayColor = Color.White.copy(alpha = a * 0.92f)
            val rw = (w * 0.65f).coerceAtLeast(1.8f)
            drawLine(rayColor, Offset(ring.x - ray, ring.y), Offset(ring.x - inner, ring.y), rw, StrokeCap.Round)
            drawLine(rayColor, Offset(ring.x + inner, ring.y), Offset(ring.x + ray, ring.y), rw, StrokeCap.Round)
            drawLine(rayColor, Offset(ring.x, ring.y - ray), Offset(ring.x, ring.y - inner), rw, StrokeCap.Round)
            drawLine(rayColor, Offset(ring.x, ring.y + inner), Offset(ring.x, ring.y + ray), rw, StrokeCap.Round)
        }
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

private fun DrawScope.drawTreasureChests(
    engine: GameEngine,
    atlas: PixelSpriteAtlas,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    cache: RenderCache,
) {
    val chests = engine.weaponManager.chestPool.active
    for (i in chests.indices) {
        val chest = chests[i]
        if (!chest.active || chest.granted) continue
        if (chest.x < viewLeft - 48f || chest.x > viewRight + 48f || chest.y < viewTop - 48f || chest.y > viewBottom + 48f) {
            continue
        }
        val bob = sin(chest.bobPhase) * 3.5f
        val pulse = 0.82f + 0.18f * sin(engine.worldTime * 6f + chest.id)
        drawCircle(color = COLOR_CHEST_GLOW, radius = 44f * pulse, center = Offset(chest.x, chest.y + bob))
        drawCircle(
            color = COLOR_ELITE_GOLD.copy(alpha = 0.72f * pulse),
            radius = 32f * pulse,
            center = Offset(chest.x, chest.y + bob),
            style = cache.stroke2,
        )
        drawCircle(color = COLOR_CHEST_GLOW_INNER, radius = 18f * pulse, center = Offset(chest.x, chest.y + bob))
        drawOval(color = COLOR_SHADOW_STRONG, topLeft = Offset(chest.x - 19f, chest.y + 13f), size = Size(38f, 10f))
        drawImage(
            image = atlas.treasureChest,
            dstOffset = IntOffset((chest.x - 21f).roundToInt(), (chest.y + bob - 16f).roundToInt()),
            dstSize = SIZE_CHEST,
            filterQuality = FilterQuality.None,
        )
    }
}

private fun DrawScope.drawMapChests(
    engine: GameEngine,
    atlas: PixelSpriteAtlas,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    cache: RenderCache,
) {
    val chests = engine.mapChestSystem.pool.active
    for (i in chests.indices) {
        val chest = chests[i]
        if (!chest.active || chest.granted) continue
        if (chest.x < viewLeft - 48f || chest.x > viewRight + 48f || chest.y < viewTop - 48f || chest.y > viewBottom + 48f) {
            continue
        }
        val bob = sin(chest.bobPhase) * 3f
        val pulse = 0.84f + 0.16f * sin(engine.worldTime * 5.2f + chest.id * 1.3f)
        drawCircle(color = COLOR_MAP_CHEST_GLOW, radius = 40f * pulse, center = Offset(chest.x, chest.y + bob))
        drawCircle(
            color = COLOR_MAP_CHEST_RING.copy(alpha = 0.78f * pulse),
            radius = 29f * pulse,
            center = Offset(chest.x, chest.y + bob),
            style = cache.stroke2,
        )
        drawCircle(color = COLOR_MAP_CHEST_GLOW_INNER, radius = 16f * pulse, center = Offset(chest.x, chest.y + bob))
        drawOval(color = COLOR_SHADOW_STRONG, topLeft = Offset(chest.x - 19f, chest.y + 13f), size = Size(38f, 10f))
        drawImage(
            image = atlas.treasureChest,
            dstOffset = IntOffset((chest.x - 21f).roundToInt(), (chest.y + bob - 16f).roundToInt()),
            dstSize = SIZE_CHEST,
            filterQuality = FilterQuality.None,
        )
    }
}

private fun DrawScope.drawOffscreenChestIndicator(
    engine: GameEngine,
    camX: Float,
    camY: Float,
    viewW: Float,
    viewH: Float,
    cache: RenderCache,
) {
    val eliteChests = engine.weaponManager.chestPool.active
    val mapChests = engine.mapChestSystem.pool.active
    if (eliteChests.isEmpty() && mapChests.isEmpty()) return

    val halfW = viewW * 0.5f
    val halfH = viewH * 0.5f
    var bestChestX = 0f
    var bestChestY = 0f
    var bestDistSq = Float.MAX_VALUE
    var bestIsElite = false
    var found = false

    for (i in eliteChests.indices) {
        val c = eliteChests[i]
        if (!c.active || c.granted) continue
        val dx = c.x - camX
        val dy = c.y - camY
        if (kotlin.math.abs(dx) < halfW - 36f && kotlin.math.abs(dy) < halfH - 36f) continue
        val dSq = dx * dx + dy * dy
        if (dSq < bestDistSq) {
            bestDistSq = dSq
            bestChestX = dx
            bestChestY = dy
            bestIsElite = true
            found = true
        }
    }

    for (i in mapChests.indices) {
        val c = mapChests[i]
        if (!c.active || c.granted) continue
        val dx = c.x - camX
        val dy = c.y - camY
        if (kotlin.math.abs(dx) < halfW - 36f && kotlin.math.abs(dy) < halfH - 36f) continue
        val dSq = dx * dx + dy * dy
        if (dSq < bestDistSq) {
            bestDistSq = dSq
            bestChestX = dx
            bestChestY = dy
            bestIsElite = false
            found = true
        }
    }

    if (!found) return
    val angle = atan2(bestChestY, bestChestX)
    val margin = 52f
    val maxRx = (halfW - margin).coerceAtLeast(24f)
    val maxRy = (halfH - margin - 40f).coerceAtLeast(24f)
    val c = cos(angle)
    val s = sin(angle)
    val scale = minOf(
        if (kotlin.math.abs(c) > 0.001f) maxRx / kotlin.math.abs(c) else Float.MAX_VALUE,
        if (kotlin.math.abs(s) > 0.001f) maxRy / kotlin.math.abs(s) else Float.MAX_VALUE,
    )
    val px = halfW + c * scale
    val py = halfH + s * scale
    val deg = Math.toDegrees(angle.toDouble()).toFloat()
    val pulse = 0.72f + 0.28f * sin(engine.worldTime * 7f)
    val glowColor = if (bestIsElite) COLOR_CHEST_GLOW else COLOR_MAP_CHEST_GLOW
    val arrowColor = if (bestIsElite) COLOR_ELITE_GOLD else COLOR_MAP_CHEST_RING

    withTransform({
        translate(px, py)
        rotate(deg, pivot = Offset.Zero)
    }) {
        drawCircle(color = glowColor, radius = 18f * pulse, center = Offset.Zero)
        drawPath(cache.beaconArrowPath, color = arrowColor.copy(alpha = pulse))
    }
}

private fun DrawScope.drawOrbitingBlades(engine: GameEngine, atlas: PixelSpriteAtlas) {
    val slot = engine.weaponManager.getWeaponSlot(WeaponId.GOK_KILICI) ?: return
    val stats = slot.currentStats
    val bladeCount = stats.count
    val orbitR = stats.range
    val p = engine.player
    val isEvolved = slot.isEvolved

    // Soft turquoise/gold orbit ring guide
    drawCircle(
        color = if (isEvolved) COLOR_ELITE_GOLD.copy(alpha = 0.22f) else COLOR_TURQUOISE.copy(alpha = 0.14f),
        radius = orbitR,
        center = Offset(p.x, p.y),
        style = Stroke(width = if (isEvolved) 3f else 2f),
    )

    val img = if (isEvolved) atlas.tengriBlade else atlas.gokBlade
    val dstSize = if (isEvolved) SIZE_TENGRI_BLADE else SIZE_GOK_BLADE
    val halfW = dstSize.width * 0.5f
    val halfH = dstSize.height * 0.5f
    val trailColor = if (isEvolved) COLOR_ELITE_GOLD.copy(alpha = 0.52f) else COLOR_TURQUOISE.copy(alpha = 0.45f)

    for (b in 0 until bladeCount) {
        val angle = slot.orbitAngle + (TWO_PI * b / bladeCount)
        val bx = p.x + cos(angle) * orbitR
        val by = p.y + sin(angle) * orbitR
        val tangentDeg = Math.toDegrees((angle + (PI * 0.5)).toDouble()).toFloat()

        // Motion arc trail behind each blade
        val startDeg = Math.toDegrees((angle - 0.52f).toDouble()).toFloat()
        drawArc(
            color = trailColor,
            startAngle = startDeg,
            sweepAngle = 30f,
            useCenter = false,
            topLeft = Offset(p.x - orbitR, p.y - orbitR),
            size = Size(orbitR * 2f, orbitR * 2f),
            style = Stroke(width = if (isEvolved) 12f else 8f, cap = StrokeCap.Round),
        )

        withTransform({
            translate(bx, by)
            rotate(tangentDeg, pivot = Offset.Zero)
        }) {
            drawImage(
                image = img,
                dstOffset = IntOffset((-halfW).roundToInt(), (-halfH).roundToInt()),
                dstSize = dstSize,
                filterQuality = FilterQuality.None,
            )
        }
    }
}

private fun DrawScope.drawProjectiles(engine: GameEngine, atlas: PixelSpriteAtlas) {
    val active = engine.weaponManager.projectilePool.active
    for (i in active.indices) {
        val proj = active[i]
        if (!proj.active) continue

        when (proj.kind) {
            ProjectileKind.ARROW, ProjectileKind.FLAME_ARROW -> {
                val isFlame = proj.kind == ProjectileKind.FLAME_ARROW
                val deg = Math.toDegrees(proj.angle.toDouble()).toFloat()
                val img = if (isFlame) atlas.flameArrow else atlas.fireArrow
                val size = if (isFlame) SIZE_FLAME_ARROW else SIZE_ARROW
                val trailLen = if (isFlame) 30f else 20f
                val tx = proj.x - cos(proj.angle) * trailLen
                val ty = proj.y - sin(proj.angle) * trailLen
                drawLine(
                    color = if (isFlame) COLOR_FLAME_TRAIL else COLOR_FIRE_TRAIL,
                    start = Offset(tx, ty),
                    end = Offset(proj.x, proj.y),
                    strokeWidth = if (isFlame) 8f else 5f,
                    cap = StrokeCap.Round,
                )
                withTransform({
                    translate(proj.x, proj.y)
                    rotate(deg, pivot = Offset.Zero)
                }) {
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(-(size.width / 2), -(size.height / 2)),
                        dstSize = size,
                        filterQuality = FilterQuality.None,
                    )
                }
            }

            ProjectileKind.AXE, ProjectileKind.MOUNTAIN_AXE -> {
                val isEvolved = proj.kind == ProjectileKind.MOUNTAIN_AXE
                val img = if (isEvolved) atlas.mountainAxe else atlas.ironAxe
                val size = if (isEvolved) SIZE_MOUNTAIN_AXE else SIZE_AXE
                val spinDeg = Math.toDegrees(proj.spin.toDouble()).toFloat()
                drawOval(
                    color = COLOR_SHADOW,
                    topLeft = Offset(proj.x - 14f, proj.y + 12f),
                    size = Size(28f, 9f),
                )
                if (isEvolved) {
                    drawCircle(
                        color = Color(0x44F59E0B),
                        radius = 28f,
                        center = Offset(proj.x, proj.y),
                    )
                }
                withTransform({
                    translate(proj.x, proj.y)
                    rotate(spinDeg, pivot = Offset.Zero)
                }) {
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(-(size.width / 2), -(size.height / 2)),
                        dstSize = size,
                        filterQuality = FilterQuality.None,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawLightningBolts(engine: GameEngine) {
    val active = engine.weaponManager.lightningPool.active
    for (i in active.indices) {
        val bolt = active[i]
        if (!bolt.active || bolt.vertexCount < 2) continue
        val a = bolt.alpha
        val outerW = if (bolt.isEvolved) 16f else 10f
        val midW = if (bolt.isEvolved) 9f else 5.5f
        val coreW = if (bolt.isEvolved) 4f else 2.5f

        for (v in 0 until bolt.vertexCount - 1) {
            val sx = bolt.xs[v]
            val sy = bolt.ys[v]
            val ex = bolt.xs[v + 1]
            val ey = bolt.ys[v + 1]
            val dx = ex - sx
            val dy = ey - sy
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val nx = -dy / len
            val ny = dx / len
            val jitter = sin(engine.worldTime * 48f + v * 3.1f) * if (bolt.isEvolved) 18f else 12f

            val mx1 = sx + dx * 0.33f + nx * jitter
            val my1 = sy + dy * 0.33f + ny * jitter
            val mx2 = sx + dx * 0.66f - nx * jitter * 0.85f
            val my2 = sy + dy * 0.66f - ny * jitter * 0.85f

            val p0 = Offset(sx, sy)
            val p1 = Offset(mx1, my1)
            val p2 = Offset(mx2, my2)
            val p3 = Offset(ex, ey)

            val outer = COLOR_LIGHTNING_OUTER.copy(alpha = a * 0.55f)
            val mid = COLOR_LIGHTNING_MID.copy(alpha = a * 0.85f)
            val core = COLOR_LIGHTNING_CORE.copy(alpha = a)

            drawLine(outer, p0, p1, outerW, StrokeCap.Round)
            drawLine(outer, p1, p2, outerW, StrokeCap.Round)
            drawLine(outer, p2, p3, outerW, StrokeCap.Round)

            drawLine(mid, p0, p1, midW, StrokeCap.Round)
            drawLine(mid, p1, p2, midW, StrokeCap.Round)
            drawLine(mid, p2, p3, midW, StrokeCap.Round)

            drawLine(core, p0, p1, coreW, StrokeCap.Round)
            drawLine(core, p1, p2, coreW, StrokeCap.Round)
            drawLine(core, p2, p3, coreW, StrokeCap.Round)

            drawCircle(color = mid, radius = if (bolt.isEvolved) 11f else 7f, center = p3)
        }
    }
}

private fun DrawScope.drawShockwaves(engine: GameEngine) {
    val active = engine.weaponManager.shockwavePool.active
    for (i in active.indices) {
        val wave = active[i]
        if (!wave.active) continue
        val r = wave.currentRadius
        val a = wave.alpha
        val primary = Color(wave.colorHex).copy(alpha = a * 0.72f)
        val secondary = Color(wave.secondaryHex).copy(alpha = a * 0.9f)
        val w = (wave.strokeWidth * (1f - wave.progress * 0.55f)).coerceAtLeast(2f)

        drawCircle(
            color = primary.copy(alpha = a * 0.14f),
            radius = r,
            center = Offset(wave.x, wave.y),
        )
        drawCircle(
            color = primary,
            radius = r,
            center = Offset(wave.x, wave.y),
            style = Stroke(width = w),
        )
        drawCircle(
            color = secondary,
            radius = r * 0.86f,
            center = Offset(wave.x, wave.y),
            style = Stroke(width = (w * 0.45f).coerceAtLeast(1.5f)),
        )
    }
}

private fun DrawScope.drawSpectralChains(engine: GameEngine, cache: RenderCache) {
    val active = engine.weaponManager.spectralChainPool.active
    for (i in active.indices) {
        val chain = active[i]
        if (!chain.active) continue
        val a = chain.alpha
        val main = if (chain.isEvolved) COLOR_SPECTRAL_BRIGHT else COLOR_SPECTRAL_BASE

        // Subtle aura ring on the first frame segment
        drawCircle(
            color = main.copy(alpha = a * 0.18f),
            radius = chain.auraRadius,
            center = Offset(chain.startX, chain.startY),
            style = cache.stroke2,
        )

        val dx = chain.endX - chain.startX
        val dy = chain.endY - chain.startY
        val links = if (chain.isEvolved) 7 else 5
        drawLine(
            color = main.copy(alpha = a * 0.65f),
            start = Offset(chain.startX, chain.startY),
            end = Offset(chain.endX, chain.endY),
            strokeWidth = if (chain.isEvolved) 5f else 3.5f,
            cap = StrokeCap.Round,
        )
        for (l in 1 until links) {
            val f = l.toFloat() / links
            val lx = chain.startX + dx * f
            val ly = chain.startY + dy * f
            drawCircle(
                color = main.copy(alpha = a * 0.92f),
                radius = if (chain.isEvolved) 6f else 4.5f,
                center = Offset(lx, ly),
                style = cache.stroke2,
            )
        }
        drawCircle(
            color = main.copy(alpha = a * 0.55f),
            radius = if (chain.isEvolved) 22f else 15f,
            center = Offset(chain.endX, chain.endY),
            style = cache.stroke2,
        )
    }
}
