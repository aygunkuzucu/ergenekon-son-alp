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
import com.example.ergenekon.engine.DamageTextStyle
import com.example.ergenekon.engine.EnemyEntity
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.engine.SlashEffect
import com.example.ergenekon.engine.boss.BossAttackState
import com.example.ergenekon.engine.boss.BossAttackType
import com.example.ergenekon.engine.boss.BossPhase
import com.example.ergenekon.engine.boss.BossProfile
import com.example.ergenekon.engine.boss.BossZoneKind
import com.example.ergenekon.engine.boss.DemirKurtConfig
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.hazards.HazardState
import com.example.ergenekon.engine.weapons.ProjectileKind
import com.example.ergenekon.engine.weapons.WeaponId
import com.example.ergenekon.model.DecorationTheme
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GemTier
import com.example.ergenekon.model.HazardKind
import com.example.ergenekon.model.RegionDefinition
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
            val region = engine.currentRegion

            // 1. Region-distinct floor surface driven by DecorationTheme
            drawArenaFloor(viewLeft, viewRight, viewTop, viewBottom, stage, region)

            // 1b. Deterministic environmental props & terrain landmarks (under actors & telegraphs)
            drawRegionalDecorations(viewLeft, viewRight, viewTop, viewBottom, engine.worldTime, region, renderCache)

            // 2. Central Ergenekon sanctuary medallion & Göktürk tamgas
            drawCenterMedallion(engine.worldTime, renderCache, stage)
            drawFloorRunes(engine, viewLeft, viewRight, viewTop, viewBottom, renderCache, stage)

            // 3. Outer basalt walls with bronze corner trims
            drawArenaWalls(renderCache, stage)

            // 4. XP crystals & interactable treasure chests
            drawXpGems(engine, atlas, viewLeft, viewRight, viewTop, viewBottom)
            drawTreasureChests(engine, atlas, viewLeft, viewRight, viewTop, viewBottom, renderCache)
            drawMapChests(engine, atlas, viewLeft, viewRight, viewTop, viewBottom, renderCache)

            // 5. Ancient braziers & stone obelisks (glow themed per region)
            drawLandmarks(engine, atlas, viewLeft, viewRight, viewTop, viewBottom, region)

            // 5b. Expanding shockwaves, spectral chains, regional hazards & Shaman Spirit Circle
            drawShockwaves(engine)
            drawSpectralChains(engine, renderCache)
            drawRegionalHazards(engine, renderCache)
            drawBossZones(engine, renderCache)
            drawSpiritCircle(engine)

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
            drawEagleShotArrow(engine)
            drawBossProjectiles(engine, renderCache)
            drawLightningBolts(engine)

            // 9. Pooled pixel particles & crisp impact rings/cross-flashes
            drawParticles(engine)
            drawImpactRings(engine)

            // 9b. Subtle non-obscuring regional ambient effects (spores / frost / wind dust / spectral wisps)
            drawRegionalAmbient(viewLeft, viewRight, viewTop, viewBottom, engine.worldTime, region)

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
private val SIZE_ASH_STALKER = IntSize(40, 40)
private val SIZE_MAGMA_BRUTE = IntSize(58, 58)
private val SIZE_EMBER_WRAITH = IntSize(44, 44)
private val SIZE_MIRE_LURKER = IntSize(40, 40)
private val SIZE_BOG_STALKER = IntSize(44, 44)
private val SIZE_PLAGUE_WRAITH = IntSize(44, 44)
private val SIZE_STORM_SENTINEL = IntSize(58, 58)
private val SIZE_SKY_RAIDER = IntSize(46, 46)
private val SIZE_THUNDER_SPIRIT = IntSize(46, 46)
private val SIZE_ABYSS_GUARD = IntSize(48, 48)
private val SIZE_SOUL_DEVOURER = IntSize(46, 46)
private val SIZE_ERLIKS_CHOSEN = IntSize(60, 60)
private val SIZE_KOR_EJDERHASI = IntSize(134, 96)
private val SIZE_BATAKLIK_ANA = IntSize(118, 100)
private val SIZE_YILDIRIM_HANI = IntSize(118, 100)
private val SIZE_ERLIK_HAN = IntSize(132, 112)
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

private val HEX_COS = FloatArray(6) { i -> cos((i / 6f) * TWO_PI) }
private val HEX_SIN = FloatArray(6) { i -> sin((i / 6f) * TWO_PI) }

private val COLOR_FOREST_MOSS = Color(0xFF1D4A3A)
private val COLOR_FOREST_MOSS_BRIGHT = Color(0xFF2F6E54)
private val COLOR_FOREST_BARK = Color(0xFF2D221B)
private val COLOR_FOREST_ROOT = Color(0xFF3E3024)
private val COLOR_FOREST_STONE = Color(0xFF3B4B44)
private val COLOR_FOREST_STONE_HI = Color(0xFF546B60)
private val COLOR_FOREST_SPORE = Color(0xFF6EE7B7)

private val COLOR_FROST_GLINT = Color(0xFF7DD3FC)
private val COLOR_FROST_SNOW = Color(0xFFDCEEFB)
private val COLOR_FROST_ICE = Color(0xFF38BDF8)
private val COLOR_FROST_ICE_DARK = Color(0xFF1E4E75)
private val COLOR_FROST_ROCK = Color(0xFF33475E)

private val COLOR_STEPPE_CRACK = Color(0xFF140907)
private val COLOR_STEPPE_DUST = Color(0xFFD97706)
private val COLOR_STEPPE_BANNER = Color(0xFF9F1239)
private val COLOR_STEPPE_BANNER_TRIM = Color(0xFFF59E0B)
private val COLOR_STEPPE_WOOD = Color(0xFF4A2E1E)
private val COLOR_STEPPE_IRON = Color(0xFF57534E)
private val COLOR_STEPPE_EARTH_HI = Color(0xFF4D281E)

private val COLOR_TEMPLE_STONE = Color(0xFF2B1C45)
private val COLOR_TEMPLE_STONE_HI = Color(0xFF47306E)
private val COLOR_TEMPLE_INSET = Color(0xFF120B1F)
private val COLOR_TEMPLE_RUNE = Color(0xFFC084FC)
private val COLOR_TEMPLE_FLAME = Color(0xFFA855F7)
private val COLOR_TEMPLE_FLAME_CORE = Color(0xFFE9D5FF)

private fun tileHash(tx: Int, ty: Int): Int {
    var h = (tx * 374761393) xor (ty * 668265263)
    h = (h xor (h ushr 13)) * 1274126177
    return h xor (h ushr 16)
}

private fun DrawScope.drawArenaFloor(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    stage: StageDef,
    region: RegionDefinition,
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

    when (region.decorationTheme) {
        DecorationTheme.DARK_FOREST -> {
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val h = tileHash(tx, ty)
                    val hMod = h and 0xF
                    val baseColor = when {
                        hMod <= 2 -> tileAccent
                        (tx + ty + (h and 1)) % 2 == 0 -> tileAlt
                        else -> tileDark
                    }
                    val px = tx * tile
                    val py = ty * tile
                    drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
                    // Subtle forest soil edges instead of rigid tile grid
                    drawRect(color = tileGrout.copy(alpha = 0.45f), topLeft = Offset(px, py), size = groutH)
                    // Moss tufts & damp turf patches
                    if (hMod in 3..6) {
                        val ox = 8f + ((h ushr 4) and 0x1F)
                        val oy = 8f + ((h ushr 9) and 0x1F)
                        drawOval(
                            color = COLOR_FOREST_MOSS.copy(alpha = 0.65f),
                            topLeft = Offset(px + ox, py + oy),
                            size = Size(22f, 12f),
                        )
                    } else if (hMod == 9 || hMod == 10) {
                        // Ancient buried root vein on forest floor
                        val sy = py + 14f + ((h ushr 5) and 0x1F)
                        drawLine(
                            color = COLOR_FOREST_ROOT.copy(alpha = 0.55f),
                            start = Offset(px + 4f, sy),
                            end = Offset(px + tile - 8f, sy + 10f),
                            strokeWidth = 3f,
                            cap = StrokeCap.Round,
                        )
                    } else if (hMod == 13) {
                        // Tiny forest pebbles
                        drawCircle(color = COLOR_FOREST_STONE.copy(alpha = 0.6f), radius = 4f, center = Offset(px + 18f, py + 24f))
                        drawCircle(color = COLOR_FOREST_STONE.copy(alpha = 0.5f), radius = 2.5f, center = Offset(px + 28f, py + 20f))
                    }
                }
            }
        }
        DecorationTheme.FROST_HIGHLANDS -> {
            val sheen = COLOR_FROST_GLINT.copy(alpha = 0.10f)
            val snowPatch = COLOR_FROST_SNOW.copy(alpha = 0.12f)
            val iceCrack = COLOR_FROST_ICE.copy(alpha = 0.24f)
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val h = tileHash(tx, ty)
                    val hMod = h and 0xF
                    val baseColor = when {
                        hMod <= 3 -> tileAccent
                        (tx xor ty) and 1 == 0 -> tileAlt
                        else -> tileDark
                    }
                    val px = tx * tile
                    val py = ty * tile
                    drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutH)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutV)
                    // Diagonal specular frozen sheet streaks
                    if (hMod == 1 || hMod == 4 || hMod == 11) {
                        drawLine(
                            color = sheen,
                            start = Offset(px + 8f, py + tile - 10f),
                            end = Offset(px + tile - 12f, py + 8f),
                            strokeWidth = 5f,
                        )
                    }
                    // Jagged ice hairline cracks
                    if (hMod == 6 || hMod == 14) {
                        val cx = px + 14f + ((h ushr 4) and 0x17)
                        val cy = py + 12f + ((h ushr 9) and 0x17)
                        drawLine(iceCrack, Offset(cx, cy), Offset(cx + 16f, cy + 9f), 1.8f)
                        drawLine(iceCrack, Offset(cx + 16f, cy + 9f), Offset(cx + 28f, cy + 2f), 1.4f)
                        drawLine(iceCrack, Offset(cx + 16f, cy + 9f), Offset(cx + 12f, cy + 22f), 1.3f)
                    } else if (hMod == 8 || hMod == 9) {
                        // Subtle windblown snowdrift
                        drawOval(
                            color = snowPatch,
                            topLeft = Offset(px + 6f, py + 16f),
                            size = Size(tile - 16f, 18f),
                        )
                    }
                }
            }
        }
        DecorationTheme.CRIMSON_STEPPE -> {
            val crackColor = COLOR_STEPPE_CRACK.copy(alpha = 0.72f)
            val earthHi = COLOR_STEPPE_EARTH_HI.copy(alpha = 0.42f)
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val h = tileHash(tx, ty)
                    val hMod = h and 0xF
                    val baseColor = when {
                        hMod <= 2 -> tileAccent
                        hMod in 3..7 -> tileAlt
                        else -> tileDark
                    }
                    val px = tx * tile
                    val py = ty * tile
                    drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
                    // Irregular cracked red earth seams
                    if (hMod % 2 == 0) {
                        val ox = 6f + ((h ushr 4) and 0x17)
                        val oy = 10f + ((h ushr 9) and 0x17)
                        drawLine(crackColor, Offset(px + ox, py + 2f), Offset(px + ox + 14f, py + oy + 8f), 2.2f)
                        drawLine(crackColor, Offset(px + ox + 14f, py + oy + 8f), Offset(px + ox + 6f, py + tile - 4f), 1.8f)
                        if (hMod <= 6) {
                            drawLine(crackColor, Offset(px + ox + 14f, py + oy + 8f), Offset(px + tile - 4f, py + oy + 18f), 1.6f)
                        }
                    } else if (hMod == 5 || hMod == 11) {
                        // Parched terracotta highlight flake
                        drawRect(color = earthHi, topLeft = Offset(px + 12f, py + 16f), size = Size(26f, 14f))
                    } else if (hMod == 13) {
                        // Scorched war-ash scuff
                        drawOval(color = COLOR_STEPPE_CRACK.copy(alpha = 0.35f), topLeft = Offset(px + 10f, py + 14f), size = Size(34f, 20f))
                    }
                }
            }
        }
        DecorationTheme.UNDERWORLD_TEMPLE -> {
            val insetStroke = COLOR_TEMPLE_STONE_HI.copy(alpha = 0.25f)
            val runeGlow = COLOR_TEMPLE_RUNE.copy(alpha = 0.14f)
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val h = tileHash(tx, ty)
                    val hMod = h and 0xF
                    val baseColor = when {
                        (tx + ty) % 2 == 0 && hMod < 4 -> tileAccent
                        (tx + ty) % 2 == 0 -> tileAlt
                        else -> tileDark
                    }
                    val px = tx * tile
                    val py = ty * tile
                    drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutH)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutV)
                    // Carved sunken obsidian temple flagstone bevel
                    if ((tx + ty) % 2 == 0) {
                        drawRect(
                            color = COLOR_TEMPLE_INSET.copy(alpha = 0.45f),
                            topLeft = Offset(px + 8f, py + 8f),
                            size = Size(tile - 16f, tile - 16f),
                        )
                        drawLine(insetStroke, Offset(px + 8f, py + 8f), Offset(px + tile - 8f, py + 8f), 1.5f)
                        drawLine(insetStroke, Offset(px + 8f, py + 8f), Offset(px + 8f, py + tile - 8f), 1.5f)
                    }
                    if (hMod == 2) {
                        // Hairline glowing violet temple seam
                        drawLine(runeGlow, Offset(px + 12f, py + tile * 0.5f), Offset(px + tile - 12f, py + tile * 0.5f), 2f)
                    } else if (hMod == 12) {
                        drawLine(COLOR_TEMPLE_INSET, Offset(px + 10f, py + 14f), Offset(px + 34f, py + 38f), 2.2f)
                    }
                }
            }
        }
        DecorationTheme.VOLCANIC_MOUNTAINS -> {
            val lavaSeam = Color(0x55F97316)
            val ashCrack = Color(0xFF1C0C08)
            val basaltHi = Color(0x2857362D)
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val h = tileHash(tx, ty)
                    val hMod = h and 0xF
                    val baseColor = when {
                        hMod < 3 -> tileAccent
                        (tx + ty) % 2 == 0 -> tileAlt
                        else -> tileDark
                    }
                    val px = tx * tile
                    val py = ty * tile
                    drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutH)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutV)
                    drawLine(basaltHi, Offset(px + 2f, py + 2f), Offset(px + tile - 4f, py + 2f), 1.5f)
                    if (hMod == 1 || hMod == 9) {
                        drawLine(lavaSeam, Offset(px + 8f, py + 14f), Offset(px + tile - 10f, py + tile - 12f), 2.4f)
                    } else if (hMod == 5 || hMod == 13) {
                        drawLine(ashCrack, Offset(px + 14f, py + 8f), Offset(px + 36f, py + tile - 12f), 2.0f)
                    }
                }
            }
        }
        DecorationTheme.FORGOTTEN_SWAMP -> {
            val mireTint = Color(0x264D7C0F)
            val reedShadow = Color(0xFF0E1D11)
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val h = tileHash(tx, ty)
                    val hMod = h and 0xF
                    val baseColor = when {
                        hMod < 4 -> tileAccent
                        (tx * 2 + ty) % 3 == 0 -> tileAlt
                        else -> tileDark
                    }
                    val px = tx * tile
                    val py = ty * tile
                    drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutH)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutV)
                    if (hMod == 2 || hMod == 7) {
                        drawOval(mireTint, Offset(px + 10f, py + 16f), Size(tile - 20f, tile - 28f))
                    } else if (hMod == 11) {
                        drawLine(reedShadow, Offset(px + 12f, py + 20f), Offset(px + tile - 12f, py + 38f), 2f)
                    }
                }
            }
        }
        DecorationTheme.SKY_TEMPLE -> {
            val marbleHi = Color(0x38E0F2FE)
            val goldInlay = Color(0x2CFACC15)
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val h = tileHash(tx, ty)
                    val hMod = h and 0xF
                    val baseColor = when {
                        (tx + ty) % 2 == 0 -> tileAlt
                        hMod < 3 -> tileAccent
                        else -> tileDark
                    }
                    val px = tx * tile
                    val py = ty * tile
                    drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutH)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutV)
                    drawLine(marbleHi, Offset(px + 6f, py + 6f), Offset(px + tile - 6f, py + 6f), 1.5f)
                    if ((tx + ty) % 2 == 0 && hMod == 4) {
                        drawRect(goldInlay, Offset(px + 12f, py + 12f), Size(tile - 24f, tile - 24f))
                    }
                }
            }
        }
        DecorationTheme.ERLIK_CITADEL -> {
            val bloodSeam = Color(0x38BE123C)
            val goldEdge = Color(0x28F2C94C)
            val inset = Color(0x550C0617)
            for (ty in minTy..maxTy) {
                for (tx in minTx..maxTx) {
                    val h = tileHash(tx, ty)
                    val hMod = h and 0xF
                    val baseColor = when {
                        (tx + ty) % 2 == 0 && hMod < 4 -> tileAccent
                        (tx + ty) % 2 == 0 -> tileAlt
                        else -> tileDark
                    }
                    val px = tx * tile
                    val py = ty * tile
                    drawRect(color = baseColor, topLeft = Offset(px, py), size = tileSize)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutH)
                    drawRect(color = tileGrout, topLeft = Offset(px, py), size = groutV)
                    if ((tx + ty) % 2 == 0) {
                        drawRect(inset, Offset(px + 7f, py + 7f), Size(tile - 14f, tile - 14f))
                        drawLine(goldEdge, Offset(px + 7f, py + 7f), Offset(px + tile - 7f, py + 7f), 1.5f)
                    }
                    if (hMod == 3 || hMod == 10) {
                        drawLine(bloodSeam, Offset(px + 10f, py + tile * 0.5f), Offset(px + tile - 10f, py + tile * 0.5f), 2.2f)
                    }
                }
            }
        }
    }
}

/**
 * Deterministic environmental props keyed off coarse world grid cells (220px).
 * Skips the center sanctuary medallion radius so boss/player combat stays uncluttered.
 * Strictly zero heap allocations inside DrawScope.
 */
private fun DrawScope.drawRegionalDecorations(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    worldTime: Float,
    region: RegionDefinition,
    cache: RenderCache,
) {
    val cell = 220f
    val wallPad = GameConfig.ARENA_WALL_THICKNESS + 52f
    val minCx = floor((viewLeft.coerceAtLeast(-GameConfig.ARENA_HALF_WIDTH + wallPad)) / cell).toInt()
    val maxCx = floor((viewRight.coerceAtMost(GameConfig.ARENA_HALF_WIDTH - wallPad)) / cell).toInt()
    val minCy = floor((viewTop.coerceAtLeast(-GameConfig.ARENA_HALF_HEIGHT + wallPad)) / cell).toInt()
    val maxCy = floor((viewBottom.coerceAtMost(GameConfig.ARENA_HALF_HEIGHT - wallPad)) / cell).toInt()

    for (cy in minCy..maxCy) {
        for (cx in minCx..maxCx) {
            val h = tileHash(cx * 17 + 3, cy * 31 + 7)
            val roll = h and 0x7
            if (roll > 4) continue // keep arena breathable and readable (~62% cell density)

            val ox = (((h ushr 4) and 0x7F) - 64).toFloat() * 0.85f
            val oy = (((h ushr 11) and 0x7F) - 64).toFloat() * 0.85f
            val px = cx * cell + cell * 0.5f + ox
            val py = cy * cell + cell * 0.5f + oy

            // Keep center sanctuary medallion clear
            if (px * px + py * py < 225f * 225f) continue

            when (region.decorationTheme) {
                DecorationTheme.DARK_FOREST -> {
                    when (roll) {
                        0, 1 -> {
                            // Dead gnarled tree stump & crooked branches
                            drawOval(COLOR_SHADOW.copy(alpha = 0.55f), Offset(px - 22f, py + 6f), Size(44f, 16f))
                            drawLine(COLOR_FOREST_ROOT, Offset(px, py + 10f), Offset(px - 18f, py + 18f), 5f, StrokeCap.Round)
                            drawLine(COLOR_FOREST_ROOT, Offset(px, py + 10f), Offset(px + 20f, py + 16f), 4.5f, StrokeCap.Round)
                            drawLine(COLOR_FOREST_BARK, Offset(px, py + 10f), Offset(px - 2f, py - 24f), 9f, StrokeCap.Round)
                            drawLine(COLOR_FOREST_BARK, Offset(px - 1f, py - 10f), Offset(px - 17f, py - 26f), 4.5f, StrokeCap.Round)
                            drawLine(COLOR_FOREST_BARK, Offset(px, py - 14f), Offset(px + 16f, py - 30f), 4f, StrokeCap.Round)
                            drawLine(COLOR_FOREST_MOSS_BRIGHT.copy(alpha = 0.7f), Offset(px - 6f, py + 2f), Offset(px + 5f, py + 4f), 3.5f, StrokeCap.Round)
                        }
                        2 -> {
                            // Moss-covered forest boulder
                            drawOval(COLOR_SHADOW.copy(alpha = 0.5f), Offset(px - 20f, py + 4f), Size(40f, 14f))
                            drawOval(COLOR_FOREST_STONE, Offset(px - 18f, py - 12f), Size(36f, 26f))
                            drawOval(COLOR_FOREST_STONE_HI.copy(alpha = 0.75f), Offset(px - 12f, py - 10f), Size(20f, 10f))
                            drawOval(COLOR_FOREST_MOSS_BRIGHT.copy(alpha = 0.85f), Offset(px - 15f, py - 13f), Size(24f, 11f))
                        }
                        else -> {
                            // Ancient twisted roots cluster emerging from damp ground
                            val flip = if ((h and 0x100) != 0) 1f else -1f
                            drawCircle(COLOR_FOREST_MOSS.copy(alpha = 0.45f), radius = 22f, center = Offset(px, py))
                            drawLine(COLOR_FOREST_ROOT, Offset(px - 24f * flip, py + 6f), Offset(px + 8f * flip, py - 8f), 6f, StrokeCap.Round)
                            drawLine(COLOR_FOREST_ROOT, Offset(px - 10f * flip, py - 14f), Offset(px + 22f * flip, py + 10f), 5f, StrokeCap.Round)
                            drawCircle(COLOR_FOREST_SPORE.copy(alpha = 0.55f), radius = 3f, center = Offset(px - 4f * flip, py - 4f))
                            drawCircle(COLOR_FOREST_SPORE.copy(alpha = 0.45f), radius = 2f, center = Offset(px + 10f * flip, py + 4f))
                        }
                    }
                }
                DecorationTheme.FROST_HIGHLANDS -> {
                    when (roll) {
                        0, 1 -> {
                            // Jagged translucent ice crystal spire cluster
                            drawOval(COLOR_SHADOW.copy(alpha = 0.45f), Offset(px - 20f, py + 6f), Size(40f, 14f))
                            drawLine(COLOR_FROST_ICE_DARK, Offset(px - 8f, py + 8f), Offset(px - 16f, py - 18f), 9f, StrokeCap.Butt)
                            drawLine(COLOR_FROST_ICE.copy(alpha = 0.72f), Offset(px + 10f, py + 8f), Offset(px + 18f, py - 14f), 8f, StrokeCap.Butt)
                            drawLine(COLOR_FROST_ICE.copy(alpha = 0.85f), Offset(px, py + 10f), Offset(px + 2f, py - 28f), 11f, StrokeCap.Butt)
                            drawLine(COLOR_FROST_SNOW.copy(alpha = 0.85f), Offset(px - 2f, py - 2f), Offset(px + 2f, py - 28f), 3.5f, StrokeCap.Round)
                            drawCircle(COLOR_FROST_GLINT.copy(alpha = 0.22f), radius = 24f, center = Offset(px, py - 6f))
                        }
                        2 -> {
                            // Snow-covered highland rock
                            drawOval(COLOR_SHADOW.copy(alpha = 0.48f), Offset(px - 22f, py + 5f), Size(44f, 14f))
                            drawOval(COLOR_FROST_ROCK, Offset(px - 20f, py - 10f), Size(40f, 24f))
                            drawOval(COLOR_FROST_SNOW.copy(alpha = 0.88f), Offset(px - 17f, py - 12f), Size(32f, 13f))
                            drawLine(COLOR_FROST_GLINT.copy(alpha = 0.55f), Offset(px - 12f, py - 9f), Offset(px + 8f, py - 9f), 2f)
                        }
                        else -> {
                            // Frozen ground star fracture
                            val r = 20f
                            drawCircle(COLOR_FROST_ICE.copy(alpha = 0.14f), radius = r, center = Offset(px, py))
                            drawLine(COLOR_FROST_GLINT.copy(alpha = 0.42f), Offset(px - r, py), Offset(px + r, py), 1.8f)
                            drawLine(COLOR_FROST_GLINT.copy(alpha = 0.38f), Offset(px, py - r * 0.7f), Offset(px, py + r * 0.7f), 1.8f)
                            drawLine(COLOR_FROST_SNOW.copy(alpha = 0.32f), Offset(px - r * 0.65f, py - r * 0.55f), Offset(px + r * 0.65f, py + r * 0.55f), 1.5f)
                        }
                    }
                }
                DecorationTheme.CRIMSON_STEPPE -> {
                    when (roll) {
                        0, 1 -> {
                            // Broken crimson war banner gently rippling in the steppe wind
                            val sway = sin(worldTime * 3.1f + (h and 0xF)) * 4.5f
                            drawOval(COLOR_SHADOW.copy(alpha = 0.52f), Offset(px - 14f, py + 8f), Size(32f, 10f))
                            drawLine(COLOR_STEPPE_WOOD, Offset(px, py + 12f), Offset(px + 6f, py - 32f), 4.5f, StrokeCap.Round)
                            drawCircle(COLOR_STEPPE_BANNER_TRIM, radius = 3.5f, center = Offset(px + 6f, py - 33f))
                            // Tattered double-ribbon banner cloth
                            drawLine(COLOR_STEPPE_BANNER, Offset(px + 5f, py - 24f), Offset(px + 26f + sway, py - 19f), 9f, StrokeCap.Butt)
                            drawLine(COLOR_STEPPE_BANNER.copy(alpha = 0.85f), Offset(px + 12f, py - 17f), Offset(px + 22f + sway * 1.15f, py - 13f), 5f, StrokeCap.Butt)
                            drawLine(COLOR_STEPPE_BANNER_TRIM.copy(alpha = 0.85f), Offset(px + 5f, py - 27f), Offset(px + 20f + sway * 0.7f, py - 24f), 2f)
                        }
                        2 -> {
                            // Fallen battle shield & broken lance debris
                            drawOval(COLOR_SHADOW.copy(alpha = 0.5f), Offset(px - 18f, py + 2f), Size(36f, 12f))
                            drawLine(COLOR_STEPPE_WOOD, Offset(px - 22f, py + 10f), Offset(px + 24f, py - 14f), 3.8f, StrokeCap.Round)
                            drawLine(COLOR_STEPPE_IRON, Offset(px + 22f, py - 13f), Offset(px + 28f, py - 17f), 5f, StrokeCap.Butt)
                            drawCircle(COLOR_STEPPE_IRON, radius = 11f, center = Offset(px - 4f, py + 1f))
                            drawCircle(COLOR_STEPPE_BANNER_TRIM.copy(alpha = 0.75f), radius = 4f, center = Offset(px - 4f, py + 1f))
                        }
                        else -> {
                            // Sun-baked cracked earth crater & ember stones
                            drawOval(COLOR_STEPPE_CRACK.copy(alpha = 0.42f), Offset(px - 18f, py - 8f), Size(36f, 18f))
                            drawLine(COLOR_STEPPE_CRACK.copy(alpha = 0.8f), Offset(px - 26f, py + 4f), Offset(px + 26f, py - 6f), 2.6f)
                            drawCircle(COLOR_STEPPE_EARTH_HI, radius = 6f, center = Offset(px + 14f, py + 8f))
                            drawCircle(COLOR_STEPPE_IRON.copy(alpha = 0.7f), radius = 4f, center = Offset(px - 16f, py - 6f))
                        }
                    }
                }
                DecorationTheme.UNDERWORLD_TEMPLE -> {
                    when (roll) {
                        0, 1 -> {
                            // Broken underground temple pillar base
                            drawOval(COLOR_SHADOW_STRONG.copy(alpha = 0.55f), Offset(px - 20f, py + 6f), Size(40f, 14f))
                            drawRect(COLOR_TEMPLE_STONE, Offset(px - 14f, py - 16f), Size(28f, 28f))
                            drawRect(COLOR_TEMPLE_INSET, Offset(px - 10f, py - 10f), Size(20f, 18f))
                            drawLine(COLOR_TEMPLE_STONE_HI, Offset(px - 15f, py - 16f), Offset(px + 15f, py - 16f), 3f)
                            drawLine(COLOR_TEMPLE_RUNE.copy(alpha = 0.65f), Offset(px, py - 8f), Offset(px, py + 6f), 2.5f)
                            drawCircle(COLOR_TEMPLE_RUNE.copy(alpha = 0.45f), radius = 3.5f, center = Offset(px, py - 1f))
                        }
                        2 -> {
                            // Small controlled violet spectral flame on carved floor altar
                            val pulse = 0.75f + 0.25f * sin(worldTime * 5.2f + (h and 0xF))
                            drawCircle(COLOR_TEMPLE_FLAME.copy(alpha = 0.14f * pulse), radius = 26f * pulse, center = Offset(px, py - 6f))
                            drawRect(COLOR_TEMPLE_STONE, Offset(px - 10f, py - 2f), Size(20f, 12f))
                            drawOval(COLOR_TEMPLE_FLAME.copy(alpha = 0.78f * pulse), Offset(px - 6f, py - 18f * pulse), Size(12f, 18f * pulse))
                            drawOval(COLOR_TEMPLE_FLAME_CORE.copy(alpha = 0.85f * pulse), Offset(px - 3f, py - 12f * pulse), Size(6f, 10f * pulse))
                        }
                        else -> {
                            // Ancient etched runic ring inlaid into obsidian floor
                            val glow = 0.24f + 0.08f * sin(worldTime * 2.5f + (h and 0xF))
                            drawCircle(COLOR_TEMPLE_RUNE.copy(alpha = glow), radius = 20f, center = Offset(px, py), style = cache.stroke2)
                            drawLine(COLOR_TEMPLE_RUNE.copy(alpha = glow), Offset(px - 10f, py - 10f), Offset(px + 10f, py + 10f), 2f)
                            drawLine(COLOR_TEMPLE_RUNE.copy(alpha = glow), Offset(px + 10f, py - 10f), Offset(px - 10f, py + 10f), 2f)
                        }
                    }
                }
                DecorationTheme.VOLCANIC_MOUNTAINS -> {
                    when (roll) {
                        0, 1 -> {
                            // Smoking magma vent fissure
                            val glow = 0.65f + 0.35f * sin(worldTime * 4.5f + (h and 0xF))
                            drawOval(Color(0xFF1A0A06), Offset(px - 22f, py - 10f), Size(44f, 22f))
                            drawOval(Color(0xFFEA580C).copy(alpha = 0.55f * glow), Offset(px - 14f, py - 6f), Size(28f, 14f))
                            drawOval(Color(0xFFFACC15).copy(alpha = 0.72f * glow), Offset(px - 6f, py - 3f), Size(12f, 6f))
                        }
                        2 -> {
                            // Jagged obsidian boulder with ember seam
                            drawOval(COLOR_SHADOW_STRONG.copy(alpha = 0.5f), Offset(px - 20f, py + 6f), Size(40f, 14f))
                            drawOval(Color(0xFF291A16), Offset(px - 18f, py - 14f), Size(36f, 28f))
                            drawLine(Color(0xFFF97316).copy(alpha = 0.6f), Offset(px - 8f, py - 8f), Offset(px + 10f, py + 6f), 2.2f)
                        }
                        else -> {
                            // Scorched ash crack cluster
                            drawLine(Color(0xFF1C0C08), Offset(px - 22f, py + 4f), Offset(px + 20f, py - 6f), 3f)
                            drawLine(Color(0x66EA580C), Offset(px - 16f, py + 2f), Offset(px + 14f, py - 4f), 1.4f)
                        }
                    }
                }
                DecorationTheme.FORGOTTEN_SWAMP -> {
                    when (roll) {
                        0, 1 -> {
                            // Murky sunken swamp pool with toxic bubbles
                            val bPulse = 0.55f + 0.45f * sin(worldTime * 3.2f + (h and 0xF))
                            drawOval(Color(0x88142E1B), Offset(px - 24f, py - 12f), Size(48f, 24f))
                            drawOval(Color(0x4484CC16), Offset(px - 16f, py - 7f), Size(32f, 14f))
                            drawCircle(Color(0xFFA3E635).copy(alpha = 0.5f * bPulse), radius = 3.5f, center = Offset(px - 6f, py - 2f))
                            drawCircle(Color(0xFFA3E635).copy(alpha = 0.4f * bPulse), radius = 2.4f, center = Offset(px + 8f, py + 3f))
                        }
                        2 -> {
                            // Gnarled swamp cypress stump & hanging moss
                            drawOval(COLOR_SHADOW.copy(alpha = 0.5f), Offset(px - 18f, py + 6f), Size(36f, 14f))
                            drawLine(Color(0xFF3E2E1D), Offset(px, py + 12f), Offset(px - 2f, py - 24f), 8f, StrokeCap.Round)
                            drawLine(Color(0xFF4D7C0F).copy(alpha = 0.8f), Offset(px - 14f, py - 14f), Offset(px + 14f, py - 12f), 5f, StrokeCap.Round)
                        }
                        else -> {
                            // Glowing bog spore cluster
                            drawCircle(Color(0xFF84CC16).copy(alpha = 0.25f), radius = 14f, center = Offset(px, py))
                            drawCircle(Color(0xFFBEF264).copy(alpha = 0.65f), radius = 3.2f, center = Offset(px - 5f, py - 3f))
                            drawCircle(Color(0xFF84CC16).copy(alpha = 0.6f), radius = 2.6f, center = Offset(px + 6f, py + 4f))
                        }
                    }
                }
                DecorationTheme.SKY_TEMPLE -> {
                    when (roll) {
                        0, 1 -> {
                            // Fallen marble temple column with gold band
                            drawOval(COLOR_SHADOW.copy(alpha = 0.35f), Offset(px - 20f, py + 6f), Size(40f, 12f))
                            drawRect(Color(0xFF64748B), Offset(px - 12f, py - 18f), Size(24f, 30f))
                            drawRect(Color(0xFFCBD5E1), Offset(px - 10f, py - 16f), Size(18f, 22f))
                            drawLine(Color(0xFFFACC15).copy(alpha = 0.8f), Offset(px - 12f, py - 8f), Offset(px + 12f, py - 8f), 2.5f)
                        }
                        2 -> {
                            // Etched storm conduit rune pad
                            val pulse = 0.45f + 0.35f * sin(worldTime * 4.8f + (h and 0xF))
                            drawCircle(Color(0xFF38BDF8).copy(alpha = 0.22f * pulse), radius = 20f, center = Offset(px, py))
                            drawCircle(Color(0xFFE0F2FE).copy(alpha = 0.55f * pulse), radius = 14f, center = Offset(px, py), style = cache.stroke2)
                            drawCircle(Color(0xFFFDE047).copy(alpha = 0.7f * pulse), radius = 4f, center = Offset(px, py))
                        }
                        else -> {
                            // Carved wind-swept marble medallion shard
                            drawLine(Color(0x55E0F2FE), Offset(px - 14f, py - 10f), Offset(px + 14f, py + 10f), 2f)
                            drawLine(Color(0x44FACC15), Offset(px + 12f, py - 10f), Offset(px - 12f, py + 10f), 1.8f)
                        }
                    }
                }
                DecorationTheme.ERLIK_CITADEL -> {
                    when (roll) {
                        0, 1 -> {
                            // Iron citadel monolith with crimson seal
                            val glow = 0.55f + 0.35f * sin(worldTime * 4.2f + (h and 0xF))
                            drawOval(COLOR_SHADOW_STRONG.copy(alpha = 0.6f), Offset(px - 18f, py + 6f), Size(36f, 14f))
                            drawRect(Color(0xFF1F122B), Offset(px - 12f, py - 22f), Size(24f, 34f))
                            drawLine(Color(0xFFF2C94C).copy(alpha = 0.75f), Offset(px - 12f, py - 22f), Offset(px + 12f, py - 22f), 2.5f)
                            drawLine(Color(0xFFBE123C).copy(alpha = 0.8f * glow), Offset(px, py - 14f), Offset(px, py + 6f), 2.5f)
                        }
                        2 -> {
                            // Soul brazier on obsidian plinth
                            val pulse = 0.75f + 0.25f * sin(worldTime * 6.0f + (h and 0xF))
                            drawCircle(Color(0xFFBE123C).copy(alpha = 0.16f * pulse), radius = 28f * pulse, center = Offset(px, py - 6f))
                            drawRect(Color(0xFF1E1330), Offset(px - 10f, py - 2f), Size(20f, 12f))
                            drawOval(Color(0xFFFB7185).copy(alpha = 0.82f * pulse), Offset(px - 6f, py - 18f * pulse), Size(12f, 18f * pulse))
                            drawOval(Color(0xFFFDE047).copy(alpha = 0.85f * pulse), Offset(px - 3f, py - 12f * pulse), Size(6f, 9f * pulse))
                        }
                        else -> {
                            // Golden-crimson imperial sigil etched into the floor
                            val glow = 0.26f + 0.1f * sin(worldTime * 2.8f + (h and 0xF))
                            drawCircle(Color(0xFFF2C94C).copy(alpha = glow), radius = 22f, center = Offset(px, py), style = cache.stroke2)
                            drawCircle(Color(0xFFBE123C).copy(alpha = glow), radius = 12f, center = Offset(px, py), style = cache.stroke2)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lightweight, non-obscuring deterministic ambient particles anchored in world space.
 * Zero allocations per frame.
 */
private fun DrawScope.drawRegionalAmbient(
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    worldTime: Float,
    region: RegionDefinition,
) {
    val cell = 260f
    val minCx = floor(viewLeft / cell).toInt()
    val maxCx = floor(viewRight / cell).toInt()
    val minCy = floor(viewTop / cell).toInt()
    val maxCy = floor(viewBottom / cell).toInt()

    for (cy in minCy..maxCy) {
        for (cx in minCx..maxCx) {
            val h = tileHash(cx * 53 + 11, cy * 29 + 19)
            val phase = (h and 0xFF) * 0.04f
            val baseX = cx * cell + ((h ushr 8) and 0xFF).toFloat()
            val baseY = cy * cell + ((h ushr 16) and 0xFF).toFloat()

            when (region.decorationTheme) {
                DecorationTheme.DARK_FOREST -> {
                    val driftX = sin(worldTime * 0.7f + phase) * 26f
                    val driftY = cos(worldTime * 0.55f + phase) * 18f
                    val alpha = (0.14f + 0.14f * sin(worldTime * 2.1f + phase)).coerceIn(0f, 0.28f)
                    drawCircle(COLOR_FOREST_SPORE.copy(alpha = alpha), radius = 2.8f, center = Offset(baseX + driftX, baseY + driftY))
                }
                DecorationTheme.FROST_HIGHLANDS -> {
                    val driftX = ((worldTime * 24f + phase * 60f) % cell) - cell * 0.5f
                    val driftY = ((worldTime * 36f + phase * 40f) % cell) - cell * 0.5f
                    val alpha = (0.16f + 0.14f * sin(worldTime * 3.0f + phase)).coerceIn(0f, 0.30f)
                    drawCircle(COLOR_FROST_SNOW.copy(alpha = alpha), radius = 2.4f, center = Offset(baseX + driftX, baseY + driftY))
                }
                DecorationTheme.CRIMSON_STEPPE -> {
                    val windX = ((worldTime * 115f + phase * 90f) % cell) - cell * 0.5f
                    val windY = sin(worldTime * 1.4f + phase) * 10f
                    val alpha = (0.09f + 0.08f * sin(worldTime * 2.4f + phase)).coerceIn(0f, 0.18f)
                    val sx = baseX + windX
                    val sy = baseY + windY
                    drawLine(
                        color = COLOR_STEPPE_DUST.copy(alpha = alpha),
                        start = Offset(sx, sy),
                        end = Offset(sx + 28f, sy + 4f),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round,
                    )
                }
                DecorationTheme.UNDERWORLD_TEMPLE -> {
                    val riseY = ((worldTime * 22f + phase * 50f) % 120f)
                    val swayX = sin(worldTime * 1.8f + phase) * 14f
                    val alpha = ((1f - riseY / 120f) * 0.25f).coerceIn(0f, 0.25f)
                    drawCircle(COLOR_TEMPLE_RUNE.copy(alpha = alpha), radius = 3f, center = Offset(baseX + swayX, baseY - riseY))
                }
                DecorationTheme.VOLCANIC_MOUNTAINS -> {
                    val riseY = ((worldTime * 42f + phase * 65f) % 140f)
                    val swayX = sin(worldTime * 2.6f + phase) * 18f
                    val alpha = ((1f - riseY / 140f) * 0.34f).coerceIn(0f, 0.34f)
                    drawCircle(Color(0xFFFB923C).copy(alpha = alpha), radius = 2.8f, center = Offset(baseX + swayX, baseY - riseY))
                }
                DecorationTheme.FORGOTTEN_SWAMP -> {
                    val driftX = sin(worldTime * 0.6f + phase) * 28f
                    val driftY = cos(worldTime * 0.45f + phase) * 16f
                    val alpha = (0.14f + 0.14f * sin(worldTime * 1.8f + phase)).coerceIn(0f, 0.28f)
                    drawCircle(Color(0xFFA3E635).copy(alpha = alpha), radius = 3.2f, center = Offset(baseX + driftX, baseY + driftY))
                }
                DecorationTheme.SKY_TEMPLE -> {
                    val driftX = ((worldTime * 72f + phase * 70f) % cell) - cell * 0.5f
                    val driftY = sin(worldTime * 4.5f + phase) * 14f
                    val alpha = (0.14f + 0.14f * sin(worldTime * 6.5f + phase)).coerceIn(0f, 0.28f)
                    drawCircle(Color(0xFF7DD3FC).copy(alpha = alpha), radius = 2.4f, center = Offset(baseX + driftX, baseY + driftY))
                }
                DecorationTheme.ERLIK_CITADEL -> {
                    val riseY = ((worldTime * 30f + phase * 55f) % 130f)
                    val swayX = sin(worldTime * 2.1f + phase) * 16f
                    val alpha = ((1f - riseY / 130f) * 0.30f).coerceIn(0f, 0.30f)
                    val col = if ((h and 1) == 0) Color(0xFFFB7185) else Color(0xFFF2C94C)
                    drawCircle(col.copy(alpha = alpha), radius = 2.8f, center = Offset(baseX + swayX, baseY - riseY))
                }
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
    region: RegionDefinition,
) {
    val brazierOuter = when (region.decorationTheme) {
        DecorationTheme.DARK_FOREST -> Color(0x2234D399)
        DecorationTheme.FROST_HIGHLANDS -> Color(0x2438BDF8)
        DecorationTheme.CRIMSON_STEPPE -> COLOR_GLOW_BRAZIER_OUTER
        DecorationTheme.UNDERWORLD_TEMPLE -> Color(0x24A855F7)
        DecorationTheme.VOLCANIC_MOUNTAINS -> Color(0x2AEF4444)
        DecorationTheme.FORGOTTEN_SWAMP -> Color(0x2484CC16)
        DecorationTheme.SKY_TEMPLE -> Color(0x2838BDF8)
        DecorationTheme.ERLIK_CITADEL -> Color(0x28BE123C)
    }
    val brazierInner = when (region.decorationTheme) {
        DecorationTheme.DARK_FOREST -> Color(0x3D10B981)
        DecorationTheme.FROST_HIGHLANDS -> Color(0x3D7DD3FC)
        DecorationTheme.CRIMSON_STEPPE -> COLOR_GLOW_BRAZIER_INNER
        DecorationTheme.UNDERWORLD_TEMPLE -> Color(0x40C084FC)
        DecorationTheme.VOLCANIC_MOUNTAINS -> Color(0x44FB923C)
        DecorationTheme.FORGOTTEN_SWAMP -> Color(0x3DA3E635)
        DecorationTheme.SKY_TEMPLE -> Color(0x44E0F2FE)
        DecorationTheme.ERLIK_CITADEL -> Color(0x44FB7185)
    }

    // Braziers with zero-allocation concentric flicker glow themed per region
    val braziers = engine.braziers
    for (i in braziers.indices) {
        val b = braziers[i]
        if (b.x < viewLeft - 90f || b.x > viewRight + 90f || b.y < viewTop - 90f || b.y > viewBottom + 90f) {
            continue
        }
        val flicker = 0.85f + 0.15f * sin(engine.worldTime * 9f + b.flickerOffset)
        drawCircle(color = brazierOuter, radius = 92f * flicker, center = Offset(b.x, b.y))
        drawCircle(color = brazierInner, radius = 52f * flicker, center = Offset(b.x, b.y))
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
            activeBossProfile == BossProfile.KOR_EJDERHASI -> {
                img = when {
                    e.hitFlashTimer > 0.08f -> atlas.bossWhiteFlash
                    frameToggle -> atlas.korEjderhasiA
                    else -> atlas.korEjderhasiB
                }
                dstSize = SIZE_KOR_EJDERHASI
                sizePxW = SIZE_KOR_EJDERHASI.width.toFloat()
                sizePxH = SIZE_KOR_EJDERHASI.height.toFloat()
                shadowW = 96f
            }
            activeBossProfile == BossProfile.BATAKLIK_ANA -> {
                img = when {
                    e.hitFlashTimer > 0.08f -> atlas.bossWhiteFlash
                    frameToggle -> atlas.bataklikAnaA
                    else -> atlas.bataklikAnaB
                }
                dstSize = SIZE_BATAKLIK_ANA
                sizePxW = SIZE_BATAKLIK_ANA.width.toFloat()
                sizePxH = SIZE_BATAKLIK_ANA.height.toFloat()
                shadowW = 86f
            }
            activeBossProfile == BossProfile.YILDIRIM_HANI -> {
                img = when {
                    e.hitFlashTimer > 0.08f -> atlas.bossWhiteFlash
                    frameToggle -> atlas.yildirimHaniA
                    else -> atlas.yildirimHaniB
                }
                dstSize = SIZE_YILDIRIM_HANI
                sizePxW = SIZE_YILDIRIM_HANI.width.toFloat()
                sizePxH = SIZE_YILDIRIM_HANI.height.toFloat()
                shadowW = 84f
            }
            activeBossProfile == BossProfile.ERLIK_HAN -> {
                img = when {
                    e.hitFlashTimer > 0.08f -> atlas.bossWhiteFlash
                    frameToggle -> atlas.erlikHanA
                    else -> atlas.erlikHanB
                }
                dstSize = SIZE_ERLIK_HAN
                sizePxW = SIZE_ERLIK_HAN.width.toFloat()
                sizePxH = SIZE_ERLIK_HAN.height.toFloat()
                shadowW = 98f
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
                    EnemyType.ASH_STALKER -> {
                        img = if (frameToggle) atlas.ashStalkerA else atlas.ashStalkerB
                        baseDstSize = SIZE_ASH_STALKER
                        baseSizePx = 40f
                        baseShadowW = 28f
                    }
                    EnemyType.MAGMA_BRUTE -> {
                        img = if (frameToggle) atlas.magmaBruteA else atlas.magmaBruteB
                        baseDstSize = SIZE_MAGMA_BRUTE
                        baseSizePx = 58f
                        baseShadowW = 40f
                    }
                    EnemyType.EMBER_WRAITH -> {
                        img = if (frameToggle) atlas.emberWraithA else atlas.emberWraithB
                        baseDstSize = SIZE_EMBER_WRAITH
                        baseSizePx = 44f
                        baseShadowW = 24f
                    }
                    EnemyType.MIRE_LURKER -> {
                        img = if (frameToggle) atlas.mireLurkerA else atlas.mireLurkerB
                        baseDstSize = SIZE_MIRE_LURKER
                        baseSizePx = 40f
                        baseShadowW = 28f
                    }
                    EnemyType.BOG_STALKER -> {
                        img = if (frameToggle) atlas.bogStalkerA else atlas.bogStalkerB
                        baseDstSize = SIZE_BOG_STALKER
                        baseSizePx = 44f
                        baseShadowW = 30f
                    }
                    EnemyType.PLAGUE_WRAITH -> {
                        img = if (frameToggle) atlas.plagueWraithA else atlas.plagueWraithB
                        baseDstSize = SIZE_PLAGUE_WRAITH
                        baseSizePx = 44f
                        baseShadowW = 24f
                    }
                    EnemyType.STORM_SENTINEL -> {
                        img = if (frameToggle) atlas.stormSentinelA else atlas.stormSentinelB
                        baseDstSize = SIZE_STORM_SENTINEL
                        baseSizePx = 58f
                        baseShadowW = 40f
                    }
                    EnemyType.SKY_RAIDER -> {
                        img = if (frameToggle) atlas.skyRaiderA else atlas.skyRaiderB
                        baseDstSize = SIZE_SKY_RAIDER
                        baseSizePx = 46f
                        baseShadowW = 30f
                    }
                    EnemyType.THUNDER_SPIRIT -> {
                        img = if (frameToggle) atlas.thunderSpiritA else atlas.thunderSpiritB
                        baseDstSize = SIZE_THUNDER_SPIRIT
                        baseSizePx = 46f
                        baseShadowW = 26f
                    }
                    EnemyType.ABYSS_GUARD -> {
                        img = if (frameToggle) atlas.abyssGuardA else atlas.abyssGuardB
                        baseDstSize = SIZE_ABYSS_GUARD
                        baseSizePx = 48f
                        baseShadowW = 32f
                    }
                    EnemyType.SOUL_DEVOURER -> {
                        img = if (frameToggle) atlas.soulDevourerA else atlas.soulDevourerB
                        baseDstSize = SIZE_SOUL_DEVOURER
                        baseSizePx = 46f
                        baseShadowW = 26f
                    }
                    EnemyType.ERLIKS_CHOSEN -> {
                        img = if (frameToggle) atlas.erliksChosenA else atlas.erliksChosenB
                        baseDstSize = SIZE_ERLIKS_CHOSEN
                        baseSizePx = 60f
                        baseShadowW = 42f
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
        val floatOffset = if (!isCustomBoss && (
                e.type == EnemyType.ALKARISI ||
                    e.type == EnemyType.SHADOW_WRAITH ||
                    e.type == EnemyType.EMBER_WRAITH ||
                    e.type == EnemyType.PLAGUE_WRAITH ||
                    e.type == EnemyType.THUNDER_SPIRIT ||
                    e.type == EnemyType.SOUL_DEVOURER
                )
        ) {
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
                BossProfile.KOR_EJDERHASI -> Color(0xFFF97316)
                BossProfile.BATAKLIK_ANA -> Color(0xFF84CC16)
                BossProfile.YILDIRIM_HANI -> Color(0xFF38BDF8)
                BossProfile.ERLIK_HAN -> Color(0xFFBE123C)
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
            // Shadow of Erlik & Erlik Han echo-linked invulnerable barrier
            if ((activeBossProfile == BossProfile.ERLIK_GOLGESI || activeBossProfile == BossProfile.ERLIK_HAN) && engine.bossController.isInvulnerable) {
                val iPulse = 0.86f + 0.14f * sin(engine.worldTime * 12f)
                val barrierFill = if (activeBossProfile == BossProfile.ERLIK_HAN) Color(0x33BE123C) else Color(0x33A855F7)
                val barrierEdge = if (activeBossProfile == BossProfile.ERLIK_HAN) Color(0xFFFDE047) else Color(0xFFE9D5FF)
                drawCircle(
                    color = barrierFill,
                    radius = e.radius * 1.85f * iPulse,
                    center = Offset(e.x, e.y + renderOffsetY),
                )
                drawCircle(
                    color = barrierEdge.copy(alpha = 0.90f),
                    radius = e.radius * 1.85f * iPulse,
                    center = Offset(e.x, e.y + renderOffsetY),
                    style = cache.stroke4,
                )
            }
        }
        // Spectral echo / shadow clone tether line back to real boss
        if (e.isBossEcho) {
            val echoPulse = 0.65f + 0.35f * sin(engine.worldTime * 9f + e.id)
            val isFinalClone = activeBossProfile == BossProfile.ERLIK_HAN
            val echoRingColor = if (isFinalClone) Color(0xFFFB7185) else Color(0xFFD8B4FE)
            val tetherColor = if (isFinalClone) Color(0x99E11D48) else Color(0x99C084FC)
            drawCircle(
                color = echoRingColor.copy(alpha = 0.74f * echoPulse),
                radius = e.radius * 1.4f,
                center = Offset(e.x, e.y + floatOffset),
                style = cache.stroke3,
            )
            val bossRef = engine.bossController.activeBoss
            if (bossRef != null && bossRef.active && bossRef.hp > 0f) {
                drawLine(
                    color = tetherColor,
                    start = Offset(e.x, e.y),
                    end = Offset(bossRef.x, bossRef.y),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }
        }

        val dstX = (e.x - sizePxW * 0.5f).roundToInt()
        val dstY = (e.y + renderOffsetY - sizePxH * 0.5f).roundToInt()
        val alpha = when {
            e.hitFlashTimer > 0f && !isDemirKurt -> 0.65f
            e.isBossEcho -> 0.72f
            else -> 1f
        }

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

        // Archer Focused Hunt / MARKED_PREY target reticle (zero allocations)
        if (engine.classAbilityController.focusedTargetId == e.id) {
            val isMarkedPrey = engine.activeLegendaryMod == LegendarySkillModId.MARKED_PREY
            val reticleR = e.radius * (if (isMarkedPrey) 1.48f else 1.32f)
            val pulse = 0.75f + 0.25f * sin(engine.worldTime * 10f)
            val rColor = (if (isMarkedPrey) COLOR_ELITE_GOLD else Color(0xFF34D399)).copy(alpha = 0.90f * pulse)
            val cy = e.y + renderOffsetY
            drawCircle(color = rColor, radius = reticleR, center = Offset(e.x, cy), style = cache.stroke2)
            val tick = 7f
            drawLine(rColor, Offset(e.x - reticleR - tick, cy), Offset(e.x - reticleR + 3f, cy), 2.8f, StrokeCap.Round)
            drawLine(rColor, Offset(e.x + reticleR - 3f, cy), Offset(e.x + reticleR + tick, cy), 2.8f, StrokeCap.Round)
            drawLine(rColor, Offset(e.x, cy - reticleR - tick), Offset(e.x, cy - reticleR + 3f), 2.8f, StrokeCap.Round)
            drawLine(rColor, Offset(e.x, cy + reticleR - 3f), Offset(e.x, cy + reticleR + tick), 2.8f, StrokeCap.Round)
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
                BossAttackType.FIRE_BREATH_CONE -> {
                    val startDeg = Math.toDegrees((atan2(atk.dirY, atk.dirX) - atk.arcHalfAngle).toDouble()).toFloat()
                    val sweepDeg = Math.toDegrees((atk.arcHalfAngle * 2f).toDouble()).toFloat()
                    drawArc(
                        color = Color(0xFFEA580C).copy(alpha = 0.22f + 0.30f * p),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = true,
                        topLeft = Offset(boss.x - atk.maxRadius, boss.y - atk.maxRadius),
                        size = Size(atk.maxRadius * 2f, atk.maxRadius * 2f),
                    )
                    drawArc(
                        color = Color(0xFFFDE047).copy(alpha = 0.92f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(boss.x - atk.maxRadius, boss.y - atk.maxRadius),
                        size = Size(atk.maxRadius * 2f, atk.maxRadius * 2f),
                        style = cache.stroke4,
                    )
                }
                BossAttackType.LAVA_ERUPTION -> {
                    val center = Offset(boss.x, boss.y)
                    drawCircle(color = Color(0xFFEA580C).copy(alpha = 0.16f + 0.2f * p), radius = atk.currentRadius, center = center)
                    drawCircle(color = Color(0xFFFACC15).copy(alpha = 0.85f), radius = atk.maxRadius, center = center, style = cache.stroke3)
                }
                BossAttackType.WING_SHOCKWAVE -> {
                    val center = Offset(boss.x, boss.y)
                    drawCircle(color = Color(0xFFDC2626).copy(alpha = 0.14f + 0.18f * p), radius = atk.maxRadius, center = center, style = cache.stroke3)
                    drawCircle(color = Color(0xFFFB923C).copy(alpha = 0.88f), radius = atk.currentRadius, center = center, style = cache.stroke4)
                }
                BossAttackType.POISON_SPREAD -> {
                    val angle = atan2(atk.dirY, atk.dirX)
                    for (k in -2..2) {
                        val a = angle + k * 0.22f
                        drawLine(
                            color = Color(0xFF84CC16).copy(alpha = 0.45f + 0.4f * p),
                            start = Offset(boss.x, boss.y),
                            end = Offset(boss.x + kotlin.math.cos(a) * 140f, boss.y + kotlin.math.sin(a) * 140f),
                            strokeWidth = 3f,
                        )
                    }
                }
                BossAttackType.ROOT_IMPRISONMENT, BossAttackType.SWAMP_SUMMON -> {
                    val target = Offset(atk.targetX, atk.targetY)
                    drawCircle(color = Color(0xFF4D7C0F).copy(alpha = 0.18f + 0.22f * p), radius = atk.currentRadius, center = target)
                    drawCircle(color = Color(0xFFBEF264).copy(alpha = 0.90f), radius = atk.maxRadius, center = target, style = cache.stroke4)
                }
                BossAttackType.LIGHTNING_STRIKE, BossAttackType.STORM_ULTIMATE -> {
                    val center = Offset(atk.targetX, atk.targetY)
                    drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.18f + 0.22f * p), radius = atk.currentRadius, center = center)
                    drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.92f), radius = atk.maxRadius, center = center, style = cache.stroke4)
                }
                BossAttackType.STORM_LANE -> {
                    val endX = atk.originX + atk.dirX * atk.maxRadius
                    val endY = atk.originY + atk.dirY * atk.maxRadius
                    drawLine(
                        color = Color(0xFF38BDF8).copy(alpha = 0.22f + 0.25f * p),
                        start = Offset(atk.originX, atk.originY),
                        end = Offset(endX, endY),
                        strokeWidth = atk.laneHalfWidth * 2f,
                        cap = StrokeCap.Butt,
                    )
                    drawLine(
                        color = Color(0xFFFDE047).copy(alpha = 0.9f),
                        start = Offset(atk.originX, atk.originY),
                        end = Offset(endX, endY),
                        strokeWidth = 3f,
                    )
                }
                BossAttackType.SHADOW_CLONES, BossAttackType.SPECTRAL_GUARD_SUMMON -> {
                    val center = Offset(boss.x, boss.y)
                    drawCircle(color = Color(0xFFBE123C).copy(alpha = 0.18f + 0.2f * p), radius = atk.currentRadius, center = center)
                    drawCircle(color = Color(0xFFF2C94C).copy(alpha = 0.9f), radius = atk.maxRadius, center = center, style = cache.stroke3)
                }
                BossAttackType.ARENA_JUDGMENT, BossAttackType.FINAL_CATACLYSM -> {
                    val center = Offset(boss.x, boss.y)
                    drawCircle(color = Color(0xFF9F1239).copy(alpha = 0.20f + 0.24f * p), radius = atk.currentRadius, center = center)
                    drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.92f), radius = atk.maxRadius, center = center, style = cache.stroke4)
                }
                BossAttackType.NONE -> Unit
            }
        }
        BossAttackState.ACTIVE -> {
            when (atk.type) {
                BossAttackType.SHOCKWAVE, BossAttackType.WING_SHOCKWAVE -> {
                    val isWing = atk.type == BossAttackType.WING_SHOCKWAVE
                    val fade = (1f - p * 0.75f).coerceIn(0f, 1f)
                    val center = Offset(atk.originX, atk.originY)
                    drawCircle(
                        color = (if (isWing) Color(0xFFEA580C) else Color(0xFFE11D48)).copy(alpha = 0.82f * fade),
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
                    val target = Offset(atk.targetX, atk.targetY)
                    drawCircle(color = Color(0xFFE11D48).copy(alpha = 0.34f), radius = atk.maxRadius, center = target)
                    drawCircle(color = COLOR_ELITE_GOLD, radius = atk.maxRadius, center = target, style = cache.stroke4)
                }
                BossAttackType.CHARGE -> {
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
                BossAttackType.FIRE_BREATH_CONE -> {
                    val startDeg = Math.toDegrees((atan2(atk.dirY, atk.dirX) - atk.arcHalfAngle).toDouble()).toFloat()
                    val sweepDeg = Math.toDegrees((atk.arcHalfAngle * 2f).toDouble()).toFloat()
                    val fade = (1f - p * 0.4f).coerceIn(0.4f, 1f)
                    drawArc(
                        color = Color(0xFFEA580C).copy(alpha = 0.62f * fade),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = true,
                        topLeft = Offset(boss.x - atk.maxRadius, boss.y - atk.maxRadius),
                        size = Size(atk.maxRadius * 2f, atk.maxRadius * 2f),
                    )
                    drawArc(
                        color = Color(0xFFFEF08A).copy(alpha = 0.90f * fade),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(boss.x - atk.maxRadius, boss.y - atk.maxRadius),
                        size = Size(atk.maxRadius * 2f, atk.maxRadius * 2f),
                        style = cache.stroke4,
                    )
                }
                BossAttackType.STORM_LANE -> {
                    val fade = (1f - p * 0.5f).coerceIn(0.35f, 1f)
                    val endX = atk.originX + atk.dirX * atk.maxRadius
                    val endY = atk.originY + atk.dirY * atk.maxRadius
                    drawLine(
                        color = Color(0xFF38BDF8).copy(alpha = 0.72f * fade),
                        start = Offset(atk.originX, atk.originY),
                        end = Offset(endX, endY),
                        strokeWidth = atk.laneHalfWidth * 2f,
                        cap = StrokeCap.Butt,
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.95f * fade),
                        start = Offset(atk.originX, atk.originY),
                        end = Offset(endX, endY),
                        strokeWidth = 6f,
                    )
                }
                BossAttackType.FINAL_CATACLYSM -> {
                    val fade = (1f - p * 0.6f).coerceIn(0.25f, 1f)
                    val center = Offset(atk.originX, atk.originY)
                    drawCircle(color = Color(0xFFBE123C).copy(alpha = 0.68f * fade), radius = atk.currentRadius, center = center, style = cache.stroke6)
                    drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.92f * fade), radius = atk.currentRadius, center = center, style = cache.stroke4)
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

        when (h.kind) {
            HazardKind.CURSED_ROOTS -> {
                val baseColor = Color(0xFF10B981)
                val edgeColor = Color(0xFF6EE7B7)
                when (h.state) {
                    HazardState.TELEGRAPH -> {
                        val pulse = 0.65f + 0.35f * sin(engine.worldTime * 15f + h.seed)
                        drawCircle(color = baseColor.copy(alpha = 0.12f + 0.14f * p), radius = h.radius, center = center)
                        drawCircle(color = edgeColor.copy(alpha = 0.78f * pulse), radius = h.radius, center = center, style = cache.stroke3)
                        // Root tendrils creeping inward during telegraph
                        for (k in 0 until 6) {
                            val c = HEX_COS[k]
                            val s = HEX_SIN[k]
                            val reach = h.radius * (0.28f + 0.72f * p)
                            drawLine(
                                color = COLOR_FOREST_ROOT.copy(alpha = 0.85f),
                                start = Offset(h.x + c * h.radius, h.y + s * h.radius),
                                end = Offset(h.x + c * (h.radius - reach), h.y + s * (h.radius - reach)),
                                strokeWidth = 4f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    HazardState.ACTIVE -> {
                        val fade = (1f - p * 0.35f).coerceIn(0.45f, 1f)
                        drawCircle(color = baseColor.copy(alpha = 0.28f * fade), radius = h.radius, center = center)
                        drawCircle(color = edgeColor.copy(alpha = 0.90f * fade), radius = h.radius, center = center, style = cache.stroke4)
                        // Erupted thorny root spikes inside the marked cluster
                        for (k in 0 until 6) {
                            val c = HEX_COS[k]
                            val s = HEX_SIN[k]
                            val inner = h.radius * 0.18f
                            val outer = h.radius * 0.94f
                            drawLine(
                                color = COLOR_FOREST_BARK.copy(alpha = 0.95f * fade),
                                start = Offset(h.x + c * inner, h.y + s * inner),
                                end = Offset(h.x + c * outer, h.y + s * outer),
                                strokeWidth = 6.5f,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = edgeColor.copy(alpha = 0.88f * fade),
                                start = Offset(h.x + c * inner, h.y + s * inner),
                                end = Offset(h.x + c * (outer * 0.8f), h.y + s * (outer * 0.8f)),
                                strokeWidth = 2.6f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                    else -> Unit
                }
            }

            HazardKind.FROZEN_PATCH_AND_ERUPTION -> {
                val iceBase = Color(0xFF38BDF8)
                val iceEdge = Color(0xFFE0F2FE)
                when (h.state) {
                    HazardState.TELEGRAPH -> {
                        val pulse = 0.65f + 0.35f * sin(engine.worldTime * 14f + h.seed)
                        drawCircle(color = iceBase.copy(alpha = 0.10f + 0.14f * p), radius = h.radius * p, center = center)
                        drawCircle(color = iceEdge.copy(alpha = 0.72f * pulse), radius = h.radius, center = center, style = cache.stroke2)
                        // Six-point frost crystal warning star
                        for (k in 0 until 3) {
                            val c = HEX_COS[k]
                            val s = HEX_SIN[k]
                            drawLine(iceEdge.copy(alpha = 0.55f * pulse), Offset(h.x - c * h.radius * 0.7f, h.y - s * h.radius * 0.7f), Offset(h.x + c * h.radius * 0.7f, h.y + s * h.radius * 0.7f), 2f)
                        }
                    }
                    HazardState.ACTIVE -> {
                        val fade = (1f - p * 0.30f).coerceIn(0.45f, 1f)
                        // Persistent slowing frozen patch (no continuous damage)
                        drawCircle(color = iceBase.copy(alpha = 0.24f * fade), radius = h.radius, center = center)
                        drawCircle(color = iceEdge.copy(alpha = 0.65f * fade), radius = h.radius, center = center, style = cache.stroke3)
                        drawLine(iceEdge.copy(alpha = 0.42f * fade), Offset(h.x - h.radius * 0.55f, h.y - h.radius * 0.25f), Offset(h.x + h.radius * 0.4f, h.y + h.radius * 0.35f), 2f)

                        // Separate inner ice eruption event (telegraph -> burst)
                        if (h.secondaryState == 1) {
                            val ep = h.secondaryProgress
                            val pulse = 0.7f + 0.3f * sin(engine.worldTime * 24f + h.seed)
                            drawCircle(color = Color(0xFF0EA5E9).copy(alpha = 0.18f + 0.22f * ep), radius = h.eruptionRadius * ep, center = center)
                            drawCircle(color = Color.White.copy(alpha = 0.92f * pulse), radius = h.eruptionRadius, center = center, style = cache.stroke4)
                        } else if (h.secondaryState == 2) {
                            val burstFade = (1f - h.secondaryProgress).coerceIn(0f, 1f)
                            drawCircle(color = Color(0xFF7DD3FC).copy(alpha = 0.58f * burstFade), radius = h.eruptionRadius, center = center)
                            drawCircle(color = Color.White.copy(alpha = 0.95f * burstFade), radius = h.eruptionRadius, center = center, style = cache.stroke6)
                            for (k in 0 until 6) {
                                val c = HEX_COS[k]
                                val s = HEX_SIN[k]
                                drawLine(
                                    color = Color.White.copy(alpha = 0.92f * burstFade),
                                    start = Offset(h.x + c * 8f, h.y + s * 8f),
                                    end = Offset(h.x + c * h.eruptionRadius * 1.08f, h.y + s * h.eruptionRadius * 1.08f),
                                    strokeWidth = 4.5f,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }

            HazardKind.DUST_FISSURE -> {
                val ember = Color(0xFFF97316)
                val gold = Color(0xFFFDE047)
                when (h.state) {
                    HazardState.TELEGRAPH -> {
                        val pulse = 0.65f + 0.35f * sin(engine.worldTime * 18f + h.seed)
                        drawCircle(color = ember.copy(alpha = 0.10f + 0.12f * p), radius = h.radius, center = center)
                        drawCircle(color = gold.copy(alpha = 0.70f * pulse), radius = h.radius, center = center, style = cache.stroke2)
                        // Glowing jagged crack seam warning
                        val cr = h.radius * (0.35f + 0.55f * p)
                        drawLine(gold.copy(alpha = 0.90f * pulse), Offset(h.x - cr, h.y - cr * 0.25f), Offset(h.x, h.y + cr * 0.18f), 3.5f, StrokeCap.Round)
                        drawLine(gold.copy(alpha = 0.90f * pulse), Offset(h.x, h.y + cr * 0.18f), Offset(h.x + cr, h.y - cr * 0.2f), 3.5f, StrokeCap.Round)
                    }
                    HazardState.ACTIVE -> {
                        val fade = (1f - p * 0.35f).coerceIn(0.45f, 1f)
                        val boundedDust = h.dustAlpha.coerceIn(0f, 0.28f)
                        // Low-alpha dust burst (never hides enemies or attack telegraphs)
                        drawCircle(color = COLOR_STEPPE_DUST.copy(alpha = boundedDust), radius = h.radius * 1.05f, center = center)
                        drawCircle(color = gold.copy(alpha = 0.85f * fade), radius = h.radius, center = center, style = cache.stroke3)
                        // Split ground trench
                        val cr = h.radius * 0.82f
                        drawLine(COLOR_STEPPE_CRACK.copy(alpha = 0.92f * fade), Offset(h.x - cr, h.y - cr * 0.24f), Offset(h.x, h.y + cr * 0.18f), 9f, StrokeCap.Round)
                        drawLine(COLOR_STEPPE_CRACK.copy(alpha = 0.92f * fade), Offset(h.x, h.y + cr * 0.18f), Offset(h.x + cr, h.y - cr * 0.18f), 9f, StrokeCap.Round)
                        drawLine(ember.copy(alpha = 0.88f * fade), Offset(h.x - cr * 0.85f, h.y - cr * 0.2f), Offset(h.x, h.y + cr * 0.16f), 3.5f, StrokeCap.Round)
                        drawLine(ember.copy(alpha = 0.88f * fade), Offset(h.x, h.y + cr * 0.16f), Offset(h.x + cr * 0.85f, h.y - cr * 0.15f), 3.5f, StrokeCap.Round)
                    }
                    else -> Unit
                }
            }

            HazardKind.SHADOW_PULSE_ZONE -> {
                val baseColor = Color(0xFFA855F7)
                val edgeColor = Color(0xFFE9D5FF)
                when (h.state) {
                    HazardState.TELEGRAPH -> {
                        val pulse = 0.65f + 0.35f * sin(engine.worldTime * 16f + h.seed)
                        drawCircle(color = baseColor.copy(alpha = 0.12f), radius = h.radius, center = center)
                        drawCircle(color = edgeColor.copy(alpha = 0.72f * pulse), radius = h.radius, center = center, style = cache.stroke2)
                        // Spectral energy gathering inward toward the center
                        val gatherR = (h.radius * (1f - p)).coerceAtLeast(8f)
                        drawCircle(color = edgeColor.copy(alpha = 0.80f), radius = gatherR, center = center, style = cache.stroke3)
                        for (k in 0 until 6) {
                            val c = HEX_COS[k]
                            val s = HEX_SIN[k]
                            drawCircle(
                                color = edgeColor.copy(alpha = 0.85f),
                                radius = 4f,
                                center = Offset(h.x + c * gatherR, h.y + s * gatherR),
                            )
                        }
                    }
                    HazardState.ACTIVE -> {
                        val fade = (1f - p * 0.3f).coerceIn(0.45f, 1f)
                        // Subtle escapable boundary outline
                        drawCircle(color = baseColor.copy(alpha = 0.12f * fade), radius = h.radius, center = center)
                        drawCircle(color = edgeColor.copy(alpha = 0.48f * fade), radius = h.radius, center = center, style = cache.stroke2)
                        // Outward-expanding pulse shock ring
                        val ringR = h.pulseRadius.coerceIn(12f, h.radius)
                        drawCircle(color = baseColor.copy(alpha = 0.42f * fade), radius = ringR, center = center, style = cache.stroke6)
                        drawCircle(color = edgeColor.copy(alpha = 0.95f * fade), radius = ringR, center = center, style = cache.stroke3)
                    }
                    else -> Unit
                }
            }

            HazardKind.LAVA_FISSURE -> {
                val dx = kotlin.math.cos(h.rotationAngle) * h.radius
                val dy = kotlin.math.sin(h.rotationAngle) * h.radius
                when (h.state) {
                    HazardState.TELEGRAPH -> {
                        val pulse = 0.65f + 0.35f * sin(engine.worldTime * 16f + h.seed)
                        drawCircle(color = Color(0xFFEA580C).copy(alpha = 0.14f + 0.14f * p), radius = h.radius, center = center)
                        drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.72f * pulse), radius = h.radius, center = center, style = cache.stroke2)
                        drawLine(Color(0xFFFACC15).copy(alpha = 0.85f * pulse), Offset(h.x - dx, h.y - dy), Offset(h.x + dx, h.y + dy), 4f, StrokeCap.Round)
                    }
                    HazardState.ACTIVE -> {
                        val fade = (1f - p * 0.3f).coerceIn(0.45f, 1f)
                        drawCircle(color = Color(0xFF9A3412).copy(alpha = 0.34f * fade), radius = h.radius, center = center)
                        drawCircle(color = Color(0xFFF97316).copy(alpha = 0.88f * fade), radius = h.radius, center = center, style = cache.stroke4)
                        drawLine(Color(0xFFEA580C).copy(alpha = 0.92f * fade), Offset(h.x - dx, h.y - dy), Offset(h.x + dx, h.y + dy), 10f, StrokeCap.Round)
                        drawLine(Color(0xFFFEF08A).copy(alpha = 0.95f * fade), Offset(h.x - dx * 0.85f, h.y - dy * 0.85f), Offset(h.x + dx * 0.85f, h.y + dy * 0.85f), 3.5f, StrokeCap.Round)
                    }
                    else -> Unit
                }
            }

            HazardKind.POISON_POOL_AND_ROOTS -> {
                val baseColor = Color(0xFF65A30D)
                val edgeColor = Color(0xFFBEF264)
                when (h.state) {
                    HazardState.TELEGRAPH -> {
                        val pulse = 0.6f + 0.4f * sin(engine.worldTime * 14f + h.seed)
                        drawCircle(color = baseColor.copy(alpha = 0.14f + 0.12f * p), radius = h.radius * p, center = center)
                        drawCircle(color = edgeColor.copy(alpha = 0.78f * pulse), radius = h.radius, center = center, style = cache.stroke2)
                    }
                    HazardState.ACTIVE -> {
                        val fade = (1f - p * 0.25f).coerceIn(0.45f, 1f)
                        drawCircle(color = baseColor.copy(alpha = 0.30f * fade), radius = h.radius, center = center)
                        drawCircle(color = edgeColor.copy(alpha = 0.82f * fade), radius = h.radius, center = center, style = cache.stroke3)
                        if (h.secondaryState == 1) {
                            val ep = h.secondaryProgress
                            drawCircle(color = Color(0xFFA3E635).copy(alpha = 0.18f + 0.2f * ep), radius = h.eruptionRadius * ep, center = center)
                            drawCircle(color = Color(0xFFECFCCB).copy(alpha = 0.9f), radius = h.eruptionRadius, center = center, style = cache.stroke3)
                        } else if (h.secondaryState == 2) {
                            val bFade = (1f - h.secondaryProgress).coerceIn(0f, 1f)
                            for (k in 0 until 6) {
                                val c = HEX_COS[k]
                                val s = HEX_SIN[k]
                                drawLine(Color(0xFF422F1B).copy(alpha = 0.9f * bFade), center, Offset(h.x + c * h.eruptionRadius, h.y + s * h.eruptionRadius), 5f, StrokeCap.Round)
                            }
                        }
                    }
                    else -> Unit
                }
            }

            HazardKind.LIGHTNING_STRIKE_ZONE -> {
                val skyBlue = Color(0xFF38BDF8)
                val boltYellow = Color(0xFFFDE047)
                when (h.state) {
                    HazardState.TELEGRAPH -> {
                        val pulse = 0.65f + 0.35f * sin(engine.worldTime * 22f + h.seed)
                        drawCircle(color = skyBlue.copy(alpha = 0.14f + 0.18f * p), radius = h.radius * p, center = center)
                        drawCircle(color = boltYellow.copy(alpha = 0.85f * pulse), radius = h.radius, center = center, style = cache.stroke3)
                    }
                    HazardState.ACTIVE -> {
                        val fade = (1f - p * 0.45f).coerceIn(0.3f, 1f)
                        drawCircle(color = skyBlue.copy(alpha = 0.50f * fade), radius = h.radius, center = center)
                        drawCircle(color = Color.White.copy(alpha = 0.95f * fade), radius = h.radius, center = center, style = cache.stroke6)
                        drawLine(boltYellow.copy(alpha = 0.95f * fade), Offset(h.x - 10f, h.y - h.radius * 1.4f), Offset(h.x + 6f, h.y - h.radius * 0.2f), 5f, StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = 0.95f * fade), Offset(h.x + 6f, h.y - h.radius * 0.2f), center, 4f, StrokeCap.Round)
                    }
                    else -> Unit
                }
            }

            HazardKind.SOUL_DRAIN_RING -> {
                val crimson = Color(0xFFBE123C)
                val gold = Color(0xFFF2C94C)
                when (h.state) {
                    HazardState.TELEGRAPH -> {
                        val pulse = 0.65f + 0.35f * sin(engine.worldTime * 15f + h.seed)
                        drawCircle(color = crimson.copy(alpha = 0.14f), radius = h.radius, center = center)
                        drawCircle(color = gold.copy(alpha = 0.78f * pulse), radius = h.radius, center = center, style = cache.stroke3)
                        val rIn = (h.radius * (1f - p)).coerceAtLeast(10f)
                        drawCircle(color = Color(0xFFFB7185).copy(alpha = 0.75f), radius = rIn, center = center, style = cache.stroke2)
                    }
                    HazardState.ACTIVE -> {
                        val fade = (1f - p * 0.3f).coerceIn(0.45f, 1f)
                        drawCircle(color = crimson.copy(alpha = 0.18f * fade), radius = h.radius, center = center)
                        drawCircle(color = gold.copy(alpha = 0.62f * fade), radius = h.radius, center = center, style = cache.stroke2)
                        val ringR = h.pulseRadius.coerceIn(12f, h.radius)
                        drawCircle(color = Color(0xFFFB7185).copy(alpha = 0.55f * fade), radius = ringR, center = center, style = cache.stroke6)
                        drawCircle(color = gold.copy(alpha = 0.92f * fade), radius = ringR, center = center, style = cache.stroke3)
                        val rx = kotlin.math.cos(h.rotationAngle) * h.radius
                        val ry = kotlin.math.sin(h.rotationAngle) * h.radius
                        drawCircle(gold.copy(alpha = 0.85f * fade), radius = 4f, center = Offset(h.x + rx, h.y + ry))
                        drawCircle(gold.copy(alpha = 0.85f * fade), radius = 4f, center = Offset(h.x - rx, h.y - ry))
                    }
                    else -> Unit
                }
            }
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
            BossZoneKind.LAVA_ERUPTION -> {
                if (z.isTelegraphing) {
                    drawCircle(color = Color(0xFFEA580C).copy(alpha = 0.18f + 0.25f * p), radius = z.radius * p, center = center)
                    drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.9f), radius = z.radius, center = center, style = cache.stroke3)
                } else {
                    val fade = (1f - p).coerceIn(0f, 1f)
                    drawCircle(color = Color(0xFFEA580C).copy(alpha = 0.62f * fade), radius = z.radius, center = center)
                    drawCircle(color = Color(0xFFFEF08A).copy(alpha = 0.95f * fade), radius = z.radius, center = center, style = cache.stroke4)
                }
            }
            BossZoneKind.POISON_POOL -> {
                val fade = (1f - p * 0.45f).coerceIn(0.35f, 1f)
                drawCircle(color = Color(0xFF65A30D).copy(alpha = 0.34f * fade), radius = z.radius, center = center)
                drawCircle(color = Color(0xFFBEF264).copy(alpha = 0.80f * fade), radius = z.radius, center = center, style = cache.stroke3)
            }
            BossZoneKind.ROOT_ZONE -> {
                if (z.isTelegraphing) {
                    drawCircle(color = Color(0xFF4D7C0F).copy(alpha = 0.2f + 0.22f * p), radius = z.radius * p, center = center)
                    drawCircle(color = Color(0xFFA3E635).copy(alpha = 0.9f), radius = z.radius, center = center, style = cache.stroke3)
                } else {
                    val fade = (1f - p * 0.5f).coerceIn(0.3f, 1f)
                    drawCircle(color = Color(0xFF3F6212).copy(alpha = 0.5f * fade), radius = z.radius, center = center)
                    drawCircle(color = Color(0xFFBEF264).copy(alpha = 0.88f * fade), radius = z.radius, center = center, style = cache.stroke4)
                }
            }
            BossZoneKind.LIGHTNING_MARKER -> {
                if (z.isTelegraphing) {
                    drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.16f + 0.26f * p), radius = z.radius * p, center = center)
                    drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.92f), radius = z.radius, center = center, style = cache.stroke3)
                } else {
                    val fade = (1f - p).coerceIn(0f, 1f)
                    drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.65f * fade), radius = z.radius, center = center)
                    drawCircle(color = Color.White.copy(alpha = 0.95f * fade), radius = z.radius, center = center, style = cache.stroke4)
                }
            }
            BossZoneKind.CITADEL_JUDGMENT -> {
                if (z.isTelegraphing) {
                    drawCircle(color = Color(0xFFBE123C).copy(alpha = 0.18f + 0.24f * p), radius = z.radius * p, center = center)
                    drawCircle(color = Color(0xFFF2C94C).copy(alpha = 0.94f), radius = z.radius, center = center, style = cache.stroke4)
                } else {
                    val fade = (1f - p).coerceIn(0f, 1f)
                    drawCircle(color = Color(0xFFBE123C).copy(alpha = 0.64f * fade), radius = z.radius, center = center)
                    drawCircle(color = Color(0xFFFDE047).copy(alpha = 0.95f * fade), radius = z.radius, center = center, style = cache.stroke4)
                }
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

    val ctrl = engine.classAbilityController

    // Berserker Blood Trail ground scorch marks (zero allocs)
    for (i in 0 until 4) {
        val life = ctrl.bloodTrailMarkLife[i]
        if (life > 0f) {
            val a = (life / 0.9f).coerceIn(0f, 1f)
            val mx = ctrl.bloodTrailMarkX[i]
            val my = ctrl.bloodTrailMarkY[i]
            drawCircle(color = Color(0xFF991B1B).copy(alpha = 0.28f * a), radius = 34f, center = Offset(mx, my))
            drawCircle(color = Color(0xFFFF4D6D).copy(alpha = 0.65f * a), radius = 34f * (0.75f + 0.25f * (1f - a)), center = Offset(mx, my), style = Stroke(width = 2.5f))
        }
    }

    // Berserker Blood Rush crimson dash aura & pre-allocated afterimages
    if (ctrl.bloodRushActive) {
        for (i in 0 until 4) {
            if (ctrl.bloodRushTrailActive[i]) {
                drawCircle(
                    color = Color(0xFFEF4444).copy(alpha = 0.20f),
                    radius = 22f,
                    center = Offset(ctrl.bloodRushTrailX[i], ctrl.bloodRushTrailY[i]),
                )
            }
        }
        drawCircle(
            color = Color(0xFFEF4444).copy(alpha = 0.34f),
            radius = 38f,
            center = Offset(p.x, p.y + 4f),
        )
        drawCircle(
            color = Color(0xFFFCA5A5).copy(alpha = 0.55f),
            radius = 28f,
            center = Offset(p.x, p.y + 4f),
            style = Stroke(width = 3f),
        )
    }

    // Berserker Raging Heart / Final Surge unmistakable low-HP fury ring
    if (ctrl.isRagingHeartActive || ctrl.finalSurgeActiveTimer > 0f) {
        val rPulse = 0.72f + 0.28f * sin(engine.worldTime * 16f)
        drawCircle(
            color = Color(0xFFE11D48).copy(alpha = 0.20f * rPulse),
            radius = 44f * rPulse,
            center = Offset(p.x, p.y + 2f),
        )
        drawCircle(
            color = (if (ctrl.finalSurgeActiveTimer > 0f) COLOR_GOLD else Color(0xFFFF4D6D)).copy(alpha = 0.85f * rPulse),
            radius = 39f,
            center = Offset(p.x, p.y + 2f),
            style = Stroke(width = 3.2f),
        )
    }

    // Warrior defensive guard / Ancestral Wall / counterattack window indicator
    if (p.warriorGuardWindowTimer > 0f || ctrl.ancestralWallTimer > 0f) {
        val gPulse = 0.78f + 0.22f * sin(engine.worldTime * 9f)
        val wallActive = ctrl.ancestralWallTimer > 0f
        drawCircle(
            color = Color(0xFFF59E0B).copy(alpha = 0.16f * gPulse),
            radius = if (wallActive) 44f else 38f,
            center = Offset(p.x, p.y + 2f),
        )
        drawCircle(
            color = (if (wallActive) COLOR_ELITE_GOLD else Color(0xFFFDE047)).copy(alpha = 0.82f * gPulse),
            radius = if (wallActive) 44f else 38f,
            center = Offset(p.x, p.y + 2f),
            style = Stroke(width = if (wallActive) 4f else 2.8f),
        )
    } else if (p.warriorCounterattackTimer > 0f) {
        val cPulse = 0.70f + 0.30f * sin(engine.worldTime * 14f)
        drawArc(
            color = COLOR_ELITE_GOLD.copy(alpha = 0.90f * cPulse),
            startAngle = engine.worldTime * 180f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(p.x - 36f, p.y - 34f),
            size = Size(72f, 72f),
            style = Stroke(width = 3f, cap = StrokeCap.Round),
        )
    }

    // Archer WIND_STEP readable movement streak arcs
    if (ctrl.windStepTimer > 0f) {
        val backX = -p.facingX
        val backY = -p.facingY
        val wAlpha = (ctrl.windStepTimer / 2.2f).coerceIn(0.35f, 0.95f)
        val perpX = -backY
        val perpY = backX
        drawLine(
            color = Color(0xFF6EE7B7).copy(alpha = wAlpha),
            start = Offset(p.x + backX * 12f + perpX * 12f, p.y + backY * 12f + perpY * 12f),
            end = Offset(p.x + backX * 42f + perpX * 16f, p.y + backY * 42f + perpY * 16f),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF34D399).copy(alpha = wAlpha * 0.85f),
            start = Offset(p.x + backX * 14f - perpX * 12f, p.y + backY * 14f - perpY * 12f),
            end = Offset(p.x + backX * 40f - perpX * 16f, p.y + backY * 40f - perpY * 16f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round,
        )
    }

    // Shaman Soul Barrier / Spirit Shield visual dome + activation/break flash
    if (p.spiritShieldHp > 0f && p.spiritShieldMaxHp > 0f) {
        val ratio = (p.spiritShieldHp / p.spiritShieldMaxHp).coerceIn(0.2f, 1f)
        val gainBoost = if (p.spiritShieldGainFlashTimer > 0f) 0.28f else 0f
        drawCircle(
            color = Color(0xFF22D3EE).copy(alpha = (0.14f + 0.14f * ratio + gainBoost).coerceAtMost(0.55f)),
            radius = 36f,
            center = Offset(p.x, p.y + 2f),
        )
        drawCircle(
            color = Color(0xFFA5F3FC).copy(alpha = (0.55f + 0.35f * ratio).coerceAtMost(0.95f)),
            radius = 36f,
            center = Offset(p.x, p.y + 2f),
            style = Stroke(width = 1.8f + 2.4f * ratio),
        )
    } else if (p.spiritShieldBrokenFlashTimer > 0f) {
        val bA = (p.spiritShieldBrokenFlashTimer / 0.45f).coerceIn(0f, 1f)
        drawCircle(
            color = Color(0xFF7DD3FC).copy(alpha = 0.85f * bA),
            radius = 38f + (1f - bA) * 20f,
            center = Offset(p.x, p.y + 2f),
            style = Stroke(width = 3.5f * bA),
        )
    }

    // Subtle per-class primary attack stance indicator (bow draw / spirit cast)
    if (p.attackAnimTimer > 0f && p.attackAnimDuration > 0f) {
        val ap = 1f - (p.attackAnimTimer / p.attackAnimDuration).coerceIn(0f, 1f)
        if (engine.activeHeroClassId == HeroClassId.ARCHER) {
            val ax = cos(p.attackAnimAngle)
            val ay = sin(p.attackAnimAngle)
            val fade = (1f - ap).coerceIn(0f, 1f)
            drawLine(
                color = Color(0xFFD1FAE5).copy(alpha = fade * 0.90f),
                start = Offset(p.x + ax * 14f, p.y + ay * 14f),
                end = Offset(p.x + ax * (44f + ap * 26f), p.y + ay * (44f + ap * 26f)),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
        } else if (engine.activeHeroClassId == HeroClassId.SHAMAN) {
            val fade = (1f - ap).coerceIn(0f, 1f)
            drawCircle(
                color = Color(0xFF67E8F9).copy(alpha = fade * 0.45f),
                radius = 22f + ap * 20f,
                center = Offset(p.x, p.y),
                style = Stroke(width = 2.5f),
            )
        }
    }

    drawOval(
        color = COLOR_SHADOW_STRONG,
        topLeft = Offset(p.x - 18f, p.y + 15f),
        size = Size(36f, 11f),
    )

    val heroSprites = atlas.heroSprites(engine.activeHeroClassId)
    val sprite = when {
        p.hurtFlashTimer > 0.08f -> heroSprites.flash
        !p.isMoving -> heroSprites.idle
        (p.walkAnimTime.toInt() and 1) == 0 -> heroSprites.walkA
        else -> heroSprites.walkB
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

private fun DrawScope.drawSpiritCircle(engine: GameEngine) {
    val ctrl = engine.classAbilityController
    if (!ctrl.spiritCircleActive) return
    val cx = ctrl.spiritCircleX
    val cy = ctrl.spiritCircleY
    val r = ctrl.spiritCircleRadius
    val lifeRatio = (ctrl.spiritCircleLife / ctrl.spiritCircleMaxLife.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
    val fade = lifeRatio.coerceAtLeast(0.22f)
    val pulse = 0.94f + 0.06f * sin(engine.worldTime * 5.2f)
    val isFlameMod = engine.activeLegendaryMod == LegendarySkillModId.ANCESTRAL_FLAME
    val ringColor = if (isFlameMod) Color(0xFFFB923C) else Color(0xFF22D3EE)
    val innerColor = if (isFlameMod) Color(0xFFEA580C) else Color(0xFF6366F1)

    drawCircle(
        color = innerColor.copy(alpha = 0.14f * fade),
        radius = r * pulse,
        center = Offset(cx, cy),
    )
    // Crisp boundary ring
    drawCircle(
        color = ringColor.copy(alpha = 0.32f * fade),
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = 2.5f),
    )
    // Shrinking active-duration progress arc around boundary
    drawArc(
        color = (if (isFlameMod) Color(0xFFFDE047) else Color(0xFFA5F3FC)).copy(alpha = 0.88f),
        startAngle = -90f,
        sweepAngle = 360f * lifeRatio,
        useCenter = false,
        topLeft = Offset(cx - r, cy - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 4.2f, cap = StrokeCap.Round),
    )
    drawCircle(
        color = Color(0xFFA5F3FC).copy(alpha = 0.35f * fade),
        radius = r * 0.72f * pulse,
        center = Offset(cx, cy),
        style = Stroke(width = 1.8f),
    )
    // Secondary SPIRIT_ECHO reproducing pulse wave
    if (ctrl.spiritEchoPending || ctrl.spiritEchoFlashTimer > 0f) {
        val eAlpha = if (ctrl.spiritEchoFlashTimer > 0f) (ctrl.spiritEchoFlashTimer / 0.32f).coerceIn(0f, 1f) else 0.45f
        drawCircle(
            color = Color(0xFFA5F3FC).copy(alpha = 0.65f * eAlpha),
            radius = ctrl.spiritEchoRadius * (if (ctrl.spiritEchoFlashTimer > 0f) 1.0f else 0.84f),
            center = Offset(ctrl.spiritEchoX, ctrl.spiritEchoY),
            style = Stroke(width = 3.5f),
        )
    }
    // Rotating 4-point steppe spirit rune cross
    val rot = engine.worldTime * 1.1f
    for (i in 0 until 4) {
        val a = rot + i * (kotlin.math.PI.toFloat() * 0.5f)
        val x1 = cx + kotlin.math.cos(a) * (r * 0.72f)
        val y1 = cy + kotlin.math.sin(a) * (r * 0.72f)
        val x2 = cx + kotlin.math.cos(a) * r
        val y2 = cy + kotlin.math.sin(a) * r
        drawLine(
            color = ringColor.copy(alpha = 0.55f * fade),
            start = Offset(x1, y1),
            end = Offset(x2, y2),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round,
        )
        if (isFlameMod) {
            drawCircle(
                color = Color(0xFFFDE047).copy(alpha = 0.75f * fade),
                radius = 5f,
                center = Offset(x2, y2),
            )
        }
    }
}

private fun DrawScope.drawEagleShotArrow(engine: GameEngine) {
    val ctrl = engine.classAbilityController
    val isThree = engine.activeLegendaryMod == LegendarySkillModId.THREE_EAGLES
    if (ctrl.eagleArrowActive) {
        drawSingleEagleArrow(ctrl.eagleArrowX, ctrl.eagleArrowY, ctrl.eagleArrowAngle, if (isThree) 1.12f else 1f, isThree)
    }
    for (i in 0 until 2) {
        if (ctrl.flankArrowActive[i]) {
            drawSingleEagleArrow(ctrl.flankArrowX[i], ctrl.flankArrowY[i], ctrl.flankArrowAngle[i], 0.86f, true)
        }
    }
}

private fun DrawScope.drawSingleEagleArrow(ax: Float, ay: Float, angle: Float, scale: Float, goldenTip: Boolean = false) {
    val cosA = kotlin.math.cos(angle)
    val sinA = kotlin.math.sin(angle)

    val tailX = ax - cosA * (52f * scale)
    val tailY = ay - sinA * (52f * scale)
    val tipX = ax + cosA * (24f * scale)
    val tipY = ay + sinA * (24f * scale)

    // Glowing emerald-jade spirit piercing trail
    drawLine(
        color = Color(0xFF10B981).copy(alpha = 0.42f),
        start = Offset(tailX, tailY),
        end = Offset(tipX, tipY),
        strokeWidth = 16f * scale,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = (if (goldenTip) Color(0xFFFDE047) else Color(0xFF6EE7B7)).copy(alpha = 0.94f),
        start = Offset(tailX + cosA * (12f * scale), tailY + sinA * (12f * scale)),
        end = Offset(tipX, tipY),
        strokeWidth = 5.5f * scale,
        cap = StrokeCap.Round,
    )
    drawCircle(
        color = if (goldenTip) COLOR_ELITE_GOLD else Color(0xFFD1FAE5),
        radius = 6.5f * scale,
        center = Offset(tipX, tipY),
    )
}

private fun DrawScope.drawSlashes(slashes: List<SlashEffect>) {
    for (i in slashes.indices) {
        val slash = slashes[i]
        if (!slash.active) continue
        val t = slash.progress
        val fade = (1f - t * t).coerceIn(0f, 1f)
        val startDeg = Math.toDegrees((slash.angle - slash.arcWidth * 0.5f).toDouble()).toFloat()
        val sweepDeg = Math.toDegrees(slash.arcWidth.toDouble()).toFloat()

        val outerR = slash.range * (0.84f + 0.16f * t)
        val outerColor = when (slash.attackStyle) {
            HeroClassId.WARRIOR -> Color(0xFFF59E0B)
            HeroClassId.ARCHER -> Color(0xFF10B981)
            HeroClassId.SHAMAN -> Color(0xFF06B6D4)
            HeroClassId.BERSERKER -> Color(0xFFE11D48)
        }
        val coreColor = when (slash.attackStyle) {
            HeroClassId.WARRIOR -> Color(0xFFFEF3C7)
            HeroClassId.ARCHER -> Color(0xFFD1FAE5)
            HeroClassId.SHAMAN -> Color(0xFFCFFAFE)
            HeroClassId.BERSERKER -> Color(0xFFFFE4E6)
        }
        val accentColor = when (slash.attackStyle) {
            HeroClassId.WARRIOR -> COLOR_ELITE_GOLD
            HeroClassId.ARCHER -> Color(0xFF34D399)
            HeroClassId.SHAMAN -> Color(0xFF67E8F9)
            HeroClassId.BERSERKER -> Color(0xFFFF4D6D)
        }
        val widthMult = when (slash.attackStyle) {
            HeroClassId.WARRIOR -> 1.32f
            HeroClassId.ARCHER -> 0.72f
            HeroClassId.SHAMAN -> 1.05f
            HeroClassId.BERSERKER -> 1.12f
        }
        val innerStroke = (22f * widthMult * (1f - t * 0.52f)).coerceAtLeast(4.5f)

        drawArc(
            color = outerColor.copy(alpha = fade * 0.48f),
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(slash.x - outerR, slash.y - outerR),
            size = Size(outerR * 2f, outerR * 2f),
            style = Stroke(width = innerStroke * 1.9f, cap = StrokeCap.Round),
        )

        drawArc(
            color = coreColor.copy(alpha = fade * 0.96f),
            startAngle = startDeg,
            sweepAngle = sweepDeg,
            useCenter = false,
            topLeft = Offset(slash.x - outerR * 0.95f, slash.y - outerR * 0.95f),
            size = Size(outerR * 1.9f, outerR * 1.9f),
            style = Stroke(width = innerStroke * 0.58f, cap = StrokeCap.Round),
        )

        val innerR = outerR * 0.72f
        drawArc(
            color = accentColor.copy(alpha = fade * 0.78f),
            startAngle = startDeg + sweepDeg * 0.10f,
            sweepAngle = sweepDeg * 0.80f,
            useCenter = false,
            topLeft = Offset(slash.x - innerR, slash.y - innerR),
            size = Size(innerR * 2f, innerR * 2f),
            style = Stroke(width = if (slash.isHeavyCleave) 5.5f else 3.8f, cap = StrokeCap.Round),
        )

        // Warrior heavy ground-shock arc ripple
        if (slash.isHeavyCleave) {
            val shockR = outerR * (0.94f + 0.16f * t)
            drawArc(
                color = COLOR_ELITE_GOLD.copy(alpha = fade * 0.42f),
                startAngle = startDeg - 4f,
                sweepAngle = sweepDeg + 8f,
                useCenter = false,
                topLeft = Offset(slash.x - shockR, slash.y - shockR),
                size = Size(shockR * 2f, shockR * 2f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round),
            )
        }

        // Berserker aggressive double-edge rend streak
        if (slash.attackStyle == HeroClassId.BERSERKER) {
            val rendR = outerR * 0.86f
            drawArc(
                color = Color(0xFFFFE4E6).copy(alpha = fade * 0.82f),
                startAngle = startDeg + sweepDeg * 0.08f,
                sweepAngle = sweepDeg * 0.84f,
                useCenter = false,
                topLeft = Offset(slash.x - rendR, slash.y - rendR),
                size = Size(rendR * 2f, rendR * 2f),
                style = Stroke(width = 2.8f, cap = StrokeCap.Round),
            )
        }

        val tipFraction = if (slash.swingDirection > 0) t else (1f - t)
        val tipAngle = slash.angle - slash.arcWidth * 0.5f + slash.arcWidth * tipFraction
        drawCircle(
            color = Color.White.copy(alpha = fade),
            radius = (if (slash.isHeavyCleave) 10f else 7.5f) * (1f - t * 0.4f),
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
        paint.textSize = when (d.style) {
            DamageTextStyle.CRIT -> 24f
            DamageTextStyle.STATUS -> 21f
            DamageTextStyle.BLOCKED, DamageTextStyle.IMMUNE -> 16f
            DamageTextStyle.HEAL -> 19f
            DamageTextStyle.OVERHEAL -> 16f
            DamageTextStyle.NORMAL -> if (d.isCritical) 22f else 17f
        }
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
        val tangentDeg = Math.toDegrees(angle + (PI * 0.5)).toFloat()

        // Motion arc trail behind each blade
        val startDeg = Math.toDegrees(angle.toDouble() - 0.52).toFloat()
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
