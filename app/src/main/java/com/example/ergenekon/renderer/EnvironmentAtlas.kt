package com.example.ergenekon.renderer

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.ergenekon.model.RegionId
import kotlin.math.abs

/**
 * Baked pixel-art environment asset bundle for a single region.
 * All bitmaps use native 32x32 pixel-art resolution drawn with
 * FilterQuality.None at 2x scale to match player, enemy, and boss texel density.
 */
data class RegionEnvironmentSprites(
    val floorTiles: Array<ImageBitmap>, // 4 distinct 32x32 ground tile variants
    val props: Array<ImageBitmap>,      // 4 distinct 32x32 environmental prop sprites
    val wallTile: ImageBitmap,          // 32x32 repeating perimeter wall tile
)

/**
 * Procedural 16-bit pixel-art environment atlas compiled once and cached.
 * Total memory footprint across all 8 regions is ~288 KB.
 */
class EnvironmentAtlas {

    private val bundles: Array<RegionEnvironmentSprites> = Array(RegionId.entries.size) { idx ->
        val config = RegionEnvironmentCatalog.forRegion(RegionId.entries[idx])
        bakeRegion(config)
    }

    fun forRegion(regionId: RegionId): RegionEnvironmentSprites = bundles[regionId.ordinal]

    private fun bakeRegion(cfg: RegionEnvironmentConfig): RegionEnvironmentSprites {
        val tiles = Array(4) { variant -> bakeFloorTile(cfg, variant) }
        val props = Array(4) { variant -> bakeProp(cfg, variant) }
        val wall = bakeWallTile(cfg)
        return RegionEnvironmentSprites(floorTiles = tiles, props = props, wallTile = wall)
    }

    // -------------------------------------------------------------------------
    // FLOOR TILES (32x32 native texels -> 64x64 world px @ 2x)
    // -------------------------------------------------------------------------
    private fun bakeFloorTile(cfg: RegionEnvironmentConfig, variant: Int): ImageBitmap {
        val buf = PixelBuffer(32, 32)
        val deep = cfg.floorDeepHex.toInt()
        val base = cfg.floorBaseHex.toInt()
        val mid = cfg.floorMidHex.toInt()
        val light = cfg.floorLightHex.toInt()
        val detail = cfg.floorDetailHex.toInt()
        val accent = cfg.floorAccentHex.toInt()
        val seed = cfg.regionId.ordinal * 131 + variant * 37 + 7

        // 1. Subtle multi-tone dithered base so no tile ever looks flat
        for (y in 0 until 32) {
            for (x in 0 until 32) {
                val n = pixelNoise(x, y, seed)
                val bayer = ((x and 1) shl 1) xor (y and 1)
                val tone = when {
                    n < 28 -> deep
                    n < 118 -> base
                    n < 210 -> if (bayer == 0) mid else base
                    else -> if (bayer == 1) light else mid
                }
                buf.set(x, y, tone)
            }
        }

        // 2. Biome-specific pixel surface patterns & micro-detail
        when (cfg.regionId) {
            RegionId.KARA_ORMAN -> {
                // Coherent ancient forest loam: moss drifts, damp soil, leaf litter & buried roots (no grid seams!)
                if (variant == 0) {
                    buf.fillMossPatch(8, 10, 8, 5, mid, light, seed)
                    buf.fillMossPatch(22, 22, 7, 4, deep, mid, seed + 5)
                    buf.drawPixelPebble(14, 15, detail, mid)
                    buf.set(5, 22, detail); buf.set(25, 8, detail)
                    buf.set(17, 25, light); buf.set(11, 7, deep)
                } else if (variant == 1) {
                    // Damp dark soil with scattered bark needles & muted moss patches
                    buf.fillMossPatch(19, 13, 8, 5, mid, light, seed + 2)
                    buf.fillEllipse(8, 22, 6, 4, deep)
                    buf.drawPixelPebble(9, 21, detail, mid)
                    buf.drawPixelLine(22, 25, 26, 23, detail, 1) // fallen twig
                    buf.drawPixelLine(4, 9, 8, 10, detail, 1)
                } else if (variant == 2) {
                    // Gnarled buried tree root curving naturally across dark forest earth
                    buf.drawPixelLine(1, 10, 11, 15, deep, 3)
                    buf.drawPixelLine(11, 15, 23, 13, deep, 3)
                    buf.drawPixelLine(23, 13, 30, 18, deep, 2)
                    buf.drawPixelLine(1, 10, 11, 15, detail, 2)
                    buf.drawPixelLine(11, 15, 23, 13, detail, 2)
                    buf.drawPixelLine(23, 13, 30, 18, detail, 1)
                    buf.drawPixelLine(12, 16, 17, 26, detail, 1)
                    buf.drawPixelLine(2, 9, 11, 14, blend(detail, light, 0.35f), 1)
                    buf.fillMossPatch(22, 23, 6, 3, mid, light, seed + 9)
                } else {
                    // Rare sheltered moss clearing with tiny subdued cyan lichen flecks
                    buf.fillMossPatch(10, 13, 9, 6, mid, light, seed + 3)
                    buf.fillMossPatch(22, 21, 6, 4, mid, light, seed + 7)
                    buf.set(11, 14, blend(accent, mid, 0.30f))
                    buf.set(12, 13, accent)
                    buf.set(22, 22, blend(accent, mid, 0.40f))
                    buf.drawPixelPebble(6, 24, detail, mid)
                }
            }

            RegionId.BUZUL_YAYLASI -> {
                // Packed snowdrifts, glacial slate facets, cracked ice & subtle violet frost glint
                if (variant == 0 || variant == 1) {
                    // Windblown snow drift band with crisp pixel highlight
                    buf.fillEllipse(if (variant == 0) 11 else 20, if (variant == 0) 13 else 20, 9, 5, light)
                    buf.drawPixelLine(4, 24, 22, 10, blend(detail, light, 0.25f), 1)
                    buf.drawPixelPebble(24, 23, deep, light)
                } else if (variant == 2) {
                    // Frozen hairline ice fracture over deep navy water
                    buf.fillEllipse(16, 16, 11, 8, deep)
                    buf.fillEllipse(16, 16, 9, 6, base)
                    buf.drawPixelLine(6, 14, 15, 17, detail, 1)
                    buf.drawPixelLine(15, 17, 25, 11, detail, 1)
                    buf.drawPixelLine(15, 17, 19, 25, blend(detail, base, 0.55f), 1)
                    buf.set(16, 16, 0xFFE0F2FE.toInt())
                } else {
                    // Crystalline frost shards with restrained violet glint
                    buf.drawPixelLine(8, 22, 18, 8, detail, 1)
                    buf.drawPixelLine(12, 24, 24, 14, blend(accent, light, 0.45f), 1)
                    buf.set(18, 8, 0xFFF0F9FF.toInt())
                    buf.set(24, 14, accent)
                    buf.fillEllipse(8, 9, 5, 3, light)
                }
            }

            RegionId.KIZIL_BOZKIR -> {
                // Sun-baked cracked red clay steppe, sparse dry tufts & scorched war scuffs
                val crack = detail
                if (variant == 0 || variant == 1) {
                    buf.drawPixelLine(2, 6, 14, 14, crack, 1)
                    buf.drawPixelLine(14, 14, 28, 9, crack, 1)
                    buf.drawPixelLine(14, 14, 11, 29, crack, 1)
                    // Raised terracotta rim along crack
                    buf.drawPixelLine(3, 5, 14, 13, light, 1)
                    buf.drawPixelPebble(22, 22, light, accent)
                } else if (variant == 2) {
                    // Scorched battlefield ash smudge + weathered stone chips
                    buf.fillEllipse(15, 17, 9, 6, deep)
                    buf.fillEllipse(14, 16, 6, 4, blend(deep, base, 0.45f))
                    buf.drawPixelLine(6, 8, 20, 4, crack, 1)
                    buf.drawPixelPebble(9, 25, light, base)
                    buf.drawPixelPebble(25, 11, light, accent)
                } else {
                    // Sparse dry steppe grass blades & wind ripples
                    buf.drawPixelLine(3, 20, 28, 18, light, 1)
                    buf.drawPixelLine(7, 9, 23, 7, blend(light, base, 0.5f), 1)
                    buf.drawPixelLine(12, 22, 10, 17, accent, 1)
                    buf.drawPixelLine(12, 22, 14, 16, accent, 1)
                    buf.drawPixelLine(22, 13, 21, 9, blend(accent, light, 0.5f), 1)
                }
            }

            RegionId.ERLIKIN_GOLGESI -> {
                // Carved obsidian shadow-temple flagstones with violet/cyan hairline seams
                buf.drawCarvedSlab(deep, mid, light, inset = 2)
                buf.drawPixelLine(16, 0, 16, 31, deep, 1)
                if (variant == 0 || variant == 1) {
                    // Subtle beveled masonry joints
                    buf.drawPixelLine(0, 16, 31, 16, deep, 1)
                    buf.drawPixelLine(1, 17, 14, 17, mid, 1)
                    buf.drawPixelLine(17, 1, 30, 1, light, 1)
                    buf.drawPixelPebble(8, 24, light, deep)
                } else if (variant == 2) {
                    // Glowing cyan energy fissure cutting across carved slab
                    buf.drawPixelLine(4, 26, 13, 18, detail, 1)
                    buf.drawPixelLine(13, 18, 20, 15, blend(detail, accent, 0.5f), 1)
                    buf.drawPixelLine(20, 15, 28, 6, accent, 1)
                    buf.set(13, 18, 0xFFE0F2FE.toInt())
                    buf.set(20, 15, accent)
                } else {
                    // Ancient etched diamond Tamga rune inlay
                    buf.drawPixelLine(16, 8, 24, 16, blend(accent, mid, 0.5f), 1)
                    buf.drawPixelLine(24, 16, 16, 24, blend(accent, mid, 0.5f), 1)
                    buf.drawPixelLine(16, 24, 8, 16, blend(accent, mid, 0.5f), 1)
                    buf.drawPixelLine(8, 16, 16, 8, blend(accent, light, 0.6f), 1)
                    buf.set(16, 16, accent)
                }
            }

            RegionId.KUL_DAGLARI -> {
                // Volcanic basalt crust, ash drifts & glowing molten lava fissures
                if (variant == 0 || variant == 1) {
                    buf.drawPixelLine(0, 13, 12, 16, deep, 2)
                    buf.drawPixelLine(12, 16, 27, 8, deep, 1)
                    buf.drawPixelLine(12, 16, 22, 28, deep, 1)
                    buf.fillEllipse(8, 24, 6, 4, light) // ash deposit
                    buf.drawPixelPebble(23, 17, light, mid)
                } else if (variant == 2) {
                    // Glowing orange-gold magma crack across charred stone
                    buf.drawPixelLine(2, 22, 11, 17, deep, 3)
                    buf.drawPixelLine(11, 17, 21, 19, deep, 3)
                    buf.drawPixelLine(21, 19, 30, 10, deep, 2)
                    buf.drawPixelLine(2, 22, 11, 17, detail, 1)
                    buf.drawPixelLine(11, 17, 21, 19, blend(detail, accent, 0.55f), 1)
                    buf.drawPixelLine(21, 19, 30, 10, detail, 1)
                    buf.set(12, 17, accent)
                    buf.set(18, 18, accent)
                } else {
                    // Basalt plate with hot ember vein & ash rim
                    buf.drawCarvedSlab(deep, mid, light, inset = 1)
                    buf.drawPixelLine(7, 6, 19, 21, deep, 2)
                    buf.drawPixelLine(8, 7, 18, 20, detail, 1)
                    buf.set(14, 15, accent)
                    buf.fillEllipse(24, 8, 4, 3, 0xFF4B4543.toInt())
                }
            }

            RegionId.UNUTULMUS_BATAKLIK -> {
                // Soggy olive bog turf, shallow poisoned turquoise puddles & moss-covered stones
                if (variant == 0 || variant == 1) {
                    buf.fillMossPatch(8, 10, 7, 5, mid, light, seed)
                    buf.fillMossPatch(22, 21, 6, 4, deep, mid, seed + 6)
                    buf.drawPixelLine(4, 24, 12, 20, light, 1)
                    buf.drawPixelPebble(16, 14, 0xFF3E4D3E.toInt(), light)
                } else if (variant == 2) {
                    // Shallow poisoned turquoise water puddle with ripple glint
                    buf.fillEllipse(16, 17, 11, 8, deep)
                    buf.fillEllipse(16, 17, 9, 6, detail)
                    buf.fillEllipse(15, 16, 6, 4, blend(detail, accent, 0.25f))
                    buf.drawPixelLine(11, 14, 17, 14, 0xFF5EEAD4.toInt(), 1)
                    buf.set(20, 19, accent)
                } else {
                    // Mossy sunken flagstone & glowing swamp spores
                    buf.fillRect(9, 10, 14, 12, mid)
                    buf.fillRect(10, 11, 12, 10, light)
                    buf.fillMossPatch(12, 10, 5, 3, 0xFF3F6212.toInt(), accent, seed + 8)
                    buf.set(6, 22, accent)
                    buf.set(25, 9, detail)
                }
            }

            RegionId.GOKLERIN_TAHTI -> {
                // Celestial storm-blue marble slabs with crisp gold inlays & white bevels
                buf.drawCarvedSlab(deep, mid, light, inset = 2)
                buf.drawPixelLine(1, 1, 30, 1, blend(light, accent, 0.35f), 1)
                buf.drawPixelLine(1, 1, 1, 30, blend(light, accent, 0.22f), 1)
                if (variant == 0 || variant == 1) {
                    // Subtle golden corner filigree dots
                    buf.set(4, 4, detail)
                    buf.set(27, 4, detail)
                    buf.set(4, 27, detail)
                    buf.set(27, 27, detail)
                    buf.drawPixelLine(6, 16, 25, 16, blend(mid, light, 0.4f), 1)
                } else if (variant == 2) {
                    // Framed gold sky-palace tile inlay
                    buf.drawRectOutline(6, 6, 20, 20, blend(detail, mid, 0.5f))
                    buf.drawRectOutline(11, 11, 10, 10, blend(accent, mid, 0.4f))
                    buf.set(16, 16, detail)
                } else {
                    // Crackling storm conduit vein crossing marble
                    buf.drawPixelLine(3, 18, 12, 14, 0xFF38BDF8.toInt(), 1)
                    buf.drawPixelLine(12, 14, 20, 19, accent, 1)
                    buf.drawPixelLine(20, 19, 29, 12, 0xFF38BDF8.toInt(), 1)
                    buf.set(16, 16, 0xFFFFFFFF.toInt())
                }
            }

            RegionId.ERLIKIN_TAHTI -> {
                // Monumental obsidian citadel slabs with crimson energy seams & purple trim
                buf.drawCarvedSlab(deep, mid, light, inset = 2)
                if (variant == 0 || variant == 1) {
                    buf.drawPixelLine(1, 1, 30, 1, light, 1)
                    buf.drawPixelLine(0, 16, 31, 16, deep, 1)
                    buf.drawPixelLine(16, 0, 16, 31, deep, 1)
                    buf.set(8, 8, blend(accent, mid, 0.55f))
                    buf.set(24, 24, blend(detail, mid, 0.45f))
                } else if (variant == 2) {
                    // Glowing blood-red energy crack across dark obsidian
                    buf.drawPixelLine(3, 25, 13, 18, deep, 3)
                    buf.drawPixelLine(13, 18, 22, 14, deep, 3)
                    buf.drawPixelLine(22, 14, 29, 6, deep, 2)
                    buf.drawPixelLine(3, 25, 13, 18, detail, 1)
                    buf.drawPixelLine(13, 18, 22, 14, 0xFFFB7185.toInt(), 1)
                    buf.drawPixelLine(22, 14, 29, 6, detail, 1)
                    buf.set(16, 16, 0xFFFECDD3.toInt())
                } else {
                    // Engraved royal obsidian geometric crest
                    buf.drawRectOutline(7, 7, 18, 18, blend(accent, deep, 0.4f))
                    buf.drawPixelLine(16, 5, 27, 16, blend(detail, mid, 0.55f), 1)
                    buf.drawPixelLine(27, 16, 16, 27, blend(detail, mid, 0.55f), 1)
                    buf.drawPixelLine(16, 27, 5, 16, blend(detail, mid, 0.55f), 1)
                    buf.drawPixelLine(5, 16, 16, 5, blend(detail, mid, 0.55f), 1)
                    buf.set(16, 16, detail)
                }
            }
        }

        return buf.toImageBitmap()
    }

    // -------------------------------------------------------------------------
    // ENVIRONMENTAL PROPS (4 distinct 32x32 pixel-art sprites per region = 32)
    // -------------------------------------------------------------------------
    private fun bakeProp(cfg: RegionEnvironmentConfig, variant: Int): ImageBitmap {
        val buf = PixelBuffer(32, 32)
        val outDark = 0xFF06080D.toInt()
        when (cfg.regionId) {
            RegionId.KARA_ORMAN -> bakeForestProp(buf, variant, outDark)
            RegionId.BUZUL_YAYLASI -> bakeFrostProp(buf, variant, outDark)
            RegionId.KIZIL_BOZKIR -> bakeSteppeProp(buf, variant, outDark)
            RegionId.ERLIKIN_GOLGESI -> bakeShadowProp(buf, variant, outDark)
            RegionId.KUL_DAGLARI -> bakeVolcanicProp(buf, variant, outDark)
            RegionId.UNUTULMUS_BATAKLIK -> bakeSwampProp(buf, variant, outDark)
            RegionId.GOKLERIN_TAHTI -> bakeSkyProp(buf, variant, outDark)
            RegionId.ERLIKIN_TAHTI -> bakeCitadelProp(buf, variant, outDark)
        }
        return buf.toImageBitmap()
    }

    private fun bakeForestProp(b: PixelBuffer, v: Int, k: Int) {
        val barkDark = 0xFF231811.toInt()
        val bark = 0xFF38271B.toInt()
        val barkHi = 0xFF563E2C.toInt()
        val canopyDeep = 0xFF0E291F.toInt()
        val moss = 0xFF1A4333.toInt()
        val mossHi = 0xFF2D654A.toInt()
        val rockDark = 0xFF26302B.toInt()
        val stone = 0xFF425049.toInt()
        val stoneHi = 0xFF63766C.toInt()
        val cyan = 0xFF289C95.toInt()
        val cyanHi = 0xFF67E8F9.toInt()
        when (v) {
            0 -> { // Large twisted ancient forest tree — NO glowing pixels, rich gnarled roots
                // Heavy spreading roots gripping the forest floor
                b.drawPixelLine(14, 27, 4, 30, barkDark, 3)
                b.drawPixelLine(14, 26, 5, 29, bark, 2)
                b.drawPixelLine(18, 27, 27, 30, barkDark, 3)
                b.drawPixelLine(18, 26, 26, 29, bark, 2)
                b.drawPixelLine(16, 28, 12, 30, bark, 2)
                b.drawPixelLine(16, 28, 20, 30, bark, 2)
                // Twisted furrowed trunk
                b.drawPixelLine(16, 29, 14, 15, barkDark, 5)
                b.drawPixelLine(16, 28, 15, 14, bark, 4)
                b.drawPixelLine(14, 27, 14, 15, barkHi, 1)
                // Gnarled limbs supporting layered dark canopy
                b.drawPixelLine(14, 17, 7, 11, bark, 2)
                b.drawPixelLine(16, 16, 24, 10, bark, 2)
                b.fillEllipse(16, 11, 12, 7, canopyDeep)
                b.fillEllipse(9, 12, 7, 5, canopyDeep)
                b.fillEllipse(23, 12, 7, 5, canopyDeep)
                b.fillEllipse(15, 9, 9, 5, moss)
                b.fillEllipse(10, 10, 5, 4, moss)
                b.fillEllipse(21, 11, 5, 3, moss)
                b.fillEllipse(14, 7, 6, 3, mossHi)
                // Moss clinging to trunk base
                b.fillMossPatch(13, 26, 3, 2, moss, mossHi, 5)
                b.outline(k)
            }
            1 -> { // Moss-covered boulder & fallen broken trunk cluster (natural grouping)
                // Weathered mossy forest boulder
                b.fillEllipse(20, 23, 8, 6, rockDark)
                b.fillEllipse(19, 21, 7, 5, stone)
                b.fillEllipse(18, 19, 5, 3, stoneHi)
                b.fillMossPatch(19, 18, 6, 2, moss, mossHi, 14)
                // Fallen hollow trunk resting beside the stone with gripping root
                b.drawPixelLine(5, 27, 15, 22, barkDark, 5)
                b.drawPixelLine(5, 26, 15, 21, bark, 4)
                b.drawPixelLine(6, 25, 14, 21, barkHi, 1)
                b.fillEllipse(5, 26, 2, 3, 0xFF140C08.toInt()) // hollow end
                b.drawPixelLine(12, 26, 18, 28, barkDark, 2)
                b.fillMossPatch(10, 22, 4, 2, moss, mossHi, 11)
                b.outline(k)
            }
            2 -> { // Ancient Göktürk carved stone monument (runestone) with subtle weathered Tamga
                // Stone base plinth anchored in moss
                b.fillRect(8, 26, 16, 4, rockDark)
                b.fillRect(10, 10, 12, 17, stone)
                b.fillRect(12, 7, 8, 4, stone)
                b.fillRect(11, 11, 3, 15, stoneHi)
                b.fillRect(18, 11, 3, 15, rockDark)
                // Delicate carved Tamga symbol (restrained turquoise inlay)
                b.drawPixelLine(16, 12, 16, 22, cyan, 1)
                b.drawPixelLine(13, 15, 19, 15, cyan, 1)
                b.set(14, 13, cyan); b.set(18, 13, cyan)
                b.set(16, 12, blend(cyan, cyanHi, 0.5f))
                b.fillMossPatch(11, 27, 6, 2, moss, mossHi, 21)
                b.fillMossPatch(19, 27, 4, 2, moss, mossHi, 25)
                b.outline(k)
            }
            else -> { // Sheltered fern & dark moss mound with small restrained bioluminescent mushrooms
                b.fillEllipse(16, 25, 10, 4, canopyDeep)
                b.fillEllipse(16, 24, 9, 3, moss)
                // Organic fern fronds framing the mound
                b.drawPixelLine(10, 23, 6, 17, mossHi, 1)
                b.drawPixelLine(13, 23, 10, 15, mossHi, 1)
                b.drawPixelLine(22, 23, 26, 18, mossHi, 1)
                b.drawPixelLine(19, 23, 22, 16, mossHi, 1)
                // 3 tiny muted cyan forest caps nestled in moss (not blocky neon squares)
                b.drawPixelLine(12, 23, 12, 19, barkHi, 1)
                b.fillRect(11, 18, 3, 2, cyan); b.set(12, 18, cyanHi)
                b.drawPixelLine(16, 23, 16, 16, barkHi, 1)
                b.fillRect(14, 15, 4, 2, cyan); b.set(16, 15, cyanHi)
                b.drawPixelLine(20, 23, 20, 20, barkHi, 1)
                b.fillRect(19, 19, 3, 1, cyan); b.set(20, 19, cyanHi)
                b.outline(k)
            }
        }
    }

    private fun bakeFrostProp(b: PixelBuffer, v: Int, k: Int) {
        val rock = 0xFF33475E.toInt()
        val rockHi = 0xFF536F8E.toInt()
        val snow = 0xFFE2F1FC.toInt()
        val ice = 0xFF38BDF8.toInt()
        val iceDark = 0xFF1D4E7A.toInt()
        val violet = 0xFFA78BFA.toInt()
        when (v) {
            0 -> { // Jagged ice spire cluster
                b.drawPixelLine(15, 29, 16, 5, ice, 4)
                b.drawPixelLine(14, 29, 15, 6, snow, 1)
                b.drawPixelLine(10, 29, 7, 13, iceDark, 3)
                b.drawPixelLine(9, 28, 7, 14, ice, 1)
                b.drawPixelLine(22, 29, 25, 15, ice, 3)
                b.drawPixelLine(21, 28, 25, 15, snow, 1)
                b.set(16, 5, 0xFFFFFFFF.toInt())
                b.outline(k)
            }
            1 -> { // Snow-covered alpine rock formation
                b.fillEllipse(16, 22, 12, 8, rock)
                b.fillEllipse(14, 20, 9, 6, rockHi)
                b.fillEllipse(15, 16, 10, 5, snow)
                b.fillEllipse(11, 19, 4, 2, snow)
                b.outline(k)
            }
            2 -> { // Cracked glowing glacial crystal shard
                b.fillEllipse(16, 25, 9, 4, iceDark)
                b.drawPixelLine(16, 25, 16, 9, ice, 4)
                b.drawPixelLine(13, 18, 16, 10, snow, 1)
                b.drawPixelLine(19, 21, 16, 14, violet, 1)
                b.set(16, 9, 0xFFFFFFFF.toInt())
                b.set(11, 24, ice)
                b.set(22, 25, violet)
                b.outline(k)
            }
            else -> { // Frost-crusted dead pine / windblown cairn
                b.fillRect(14, 15, 4, 15, 0xFF283749.toInt())
                b.drawPixelLine(16, 8, 8, 18, rock, 2)
                b.drawPixelLine(16, 8, 24, 18, rock, 2)
                b.drawPixelLine(16, 14, 7, 23, snow, 2)
                b.drawPixelLine(16, 14, 25, 23, snow, 2)
                b.fillEllipse(16, 8, 4, 3, snow)
                b.outline(k)
            }
        }
    }

    private fun bakeSteppeProp(b: PixelBuffer, v: Int, k: Int) {
        val rock = 0xFF5C2B22.toInt()
        val rockHi = 0xFF8C4630.toInt()
        val stone = 0xFF6B5347.toInt()
        val stoneHi = 0xFF9C7A65.toInt()
        val banner = 0xFFB91C1C.toInt()
        val gold = 0xFFF59E0B.toInt()
        val wood = 0xFF4A2E1E.toInt()
        val dry = 0xFFA16207.toInt()
        when (v) {
            0 -> { // Tall crimson weathered rock pinnacle
                b.drawPixelLine(10, 29, 14, 8, rock, 4)
                b.drawPixelLine(17, 29, 19, 12, rock, 4)
                b.drawPixelLine(13, 28, 15, 8, rockHi, 2)
                b.drawPixelLine(22, 29, 24, 20, rockHi, 2)
                b.outline(k)
            }
            1 -> { // Ancient Turkic balbal / carved stone monument
                b.fillRect(12, 11, 8, 19, stone)
                b.fillRect(13, 7, 6, 5, stone)
                b.fillRect(13, 12, 2, 17, stoneHi)
                b.set(14, 9, k); b.set(17, 9, k)
                b.drawPixelLine(15, 16, 17, 16, gold, 1)
                b.drawPixelLine(16, 14, 16, 23, gold, 1)
                b.outline(k)
            }
            2 -> { // Tattered crimson war banner on wooden lance
                b.drawPixelLine(10, 29, 12, 5, wood, 2)
                b.fillRect(11, 4, 3, 3, gold)
                b.fillRect(13, 7, 12, 8, banner)
                b.fillRect(13, 15, 8, 4, banner)
                b.drawPixelLine(13, 7, 24, 7, gold, 1)
                b.drawPixelLine(13, 11, 21, 11, 0xFF7F1D1D.toInt(), 1)
                b.set(25, 9, 0)
                b.outline(k)
            }
            else -> { // Ruined stone slab, dry grass & fallen shield
                b.fillRect(8, 18, 10, 11, stone)
                b.fillRect(9, 19, 3, 9, stoneHi)
                b.fillEllipse(21, 25, 5, 4, 0xFF57534E.toInt())
                b.fillEllipse(21, 25, 2, 2, gold)
                b.drawPixelLine(6, 28, 5, 21, dry, 1)
                b.drawPixelLine(14, 28, 16, 22, dry, 1)
                b.outline(k)
            }
        }
    }

    private fun bakeShadowProp(b: PixelBuffer, v: Int, k: Int) {
        val obs = 0xFF23153A.toInt()
        val obsHi = 0xFF472C70.toInt()
        val purple = 0xFFC084FC.toInt()
        val cyan = 0xFF38BDF8.toInt()
        val mag = 0xFFE879F9.toInt()
        when (v) {
            0 -> { // Broken black obsidian temple pillar
                b.fillRect(10, 12, 12, 18, obs)
                b.fillRect(9, 26, 14, 4, obsHi)
                b.fillRect(11, 13, 3, 13, obsHi)
                b.drawPixelLine(10, 12, 16, 9, obsHi, 1)
                b.drawPixelLine(16, 9, 21, 13, obs, 1)
                b.drawPixelLine(16, 15, 16, 23, purple, 1)
                b.outline(k)
            }
            1 -> { // Ancient rune monolith with cyan/purple glow
                b.fillRect(11, 8, 10, 22, obs)
                b.fillRect(12, 9, 2, 20, obsHi)
                b.drawPixelLine(16, 11, 16, 24, cyan, 1)
                b.drawPixelLine(13, 14, 19, 14, purple, 1)
                b.drawPixelLine(13, 20, 19, 20, purple, 1)
                b.set(16, 14, 0xFFE0F2FE.toInt())
                b.outline(k)
            }
            2 -> { // Ruined shadow archway fragment
                b.fillRect(6, 12, 5, 18, obs)
                b.fillRect(21, 14, 5, 16, obs)
                b.fillRect(6, 9, 20, 4, obsHi)
                b.fillRect(13, 14, 6, 4, 0)
                b.set(8, 18, mag); b.set(23, 19, cyan)
                b.outline(k)
            }
            else -> { // Cursed dark altar with floating spectral flame
                b.fillRect(9, 22, 14, 8, obs)
                b.fillRect(10, 22, 12, 2, obsHi)
                b.fillEllipse(16, 15, 4, 6, purple)
                b.fillEllipse(16, 16, 2, 4, cyan)
                b.set(16, 13, 0xFFFFFFFF.toInt())
                b.outline(k)
            }
        }
    }

    private fun bakeVolcanicProp(b: PixelBuffer, v: Int, k: Int) {
        val basalt = 0xFF2B1A16.toInt()
        val basaltHi = 0xFF523228.toInt()
        val lava = 0xFFEA580C.toInt()
        val gold = 0xFFFACC15.toInt()
        val ash = 0xFF6B625D.toInt()
        when (v) {
            0 -> { // Jagged volcanic basalt spire
                b.drawPixelLine(16, 29, 16, 6, basalt, 4)
                b.drawPixelLine(15, 29, 15, 7, basaltHi, 2)
                b.drawPixelLine(10, 29, 9, 16, basalt, 3)
                b.drawPixelLine(22, 29, 24, 18, basalt, 3)
                b.drawPixelLine(16, 20, 18, 13, lava, 1)
                b.outline(k)
            }
            1 -> { // Glowing magma fissure vent crater
                b.fillEllipse(16, 22, 12, 6, basalt)
                b.fillEllipse(16, 21, 9, 4, 0xFF9A3412.toInt())
                b.fillEllipse(16, 21, 6, 3, lava)
                b.fillEllipse(16, 21, 3, 2, gold)
                b.set(13, 15, lava); b.set(19, 12, gold)
                b.outline(k)
            }
            2 -> { // Ash-draped obsidian cairn with ember cracks
                b.fillEllipse(16, 23, 10, 7, basalt)
                b.fillEllipse(16, 17, 6, 5, basaltHi)
                b.fillEllipse(16, 15, 5, 2, ash)
                b.drawPixelLine(12, 23, 20, 19, lava, 1)
                b.set(16, 21, gold)
                b.outline(k)
            }
            else -> { // Charred ruined pillar with smoldering seam
                b.fillRect(11, 13, 10, 17, basalt)
                b.fillRect(12, 14, 2, 15, basaltHi)
                b.drawPixelLine(12, 19, 20, 23, lava, 1)
                b.set(16, 21, gold)
                b.fillRect(11, 12, 7, 2, ash)
                b.outline(k)
            }
        }
    }

    private fun bakeSwampProp(b: PixelBuffer, v: Int, k: Int) {
        val wood = 0xFF3E2D1E.toInt()
        val woodHi = 0xFF5C442E.toInt()
        val moss = 0xFF3F6212.toInt()
        val slime = 0xFFA3E635.toInt()
        val pool = 0xFF1E5C54.toInt()
        val stone = 0xFF3B4D42.toInt()
        when (v) {
            0 -> { // Twisted dead weeping swamp tree with hanging moss
                b.drawPixelLine(15, 29, 14, 10, wood, 3)
                b.drawPixelLine(14, 14, 7, 9, wood, 2)
                b.drawPixelLine(15, 13, 24, 10, wood, 2)
                b.drawPixelLine(8, 10, 8, 22, moss, 1)
                b.drawPixelLine(11, 12, 11, 20, moss, 1)
                b.drawPixelLine(22, 11, 22, 22, moss, 1)
                b.drawPixelLine(24, 12, 24, 19, slime, 1)
                b.outline(k)
            }
            1 -> { // Moss-covered ancient sunken stone
                b.fillEllipse(16, 23, 11, 6, stone)
                b.fillEllipse(15, 20, 9, 5, 0xFF556B5E.toInt())
                b.fillMossPatch(14, 18, 7, 3, moss, slime, 15)
                b.outline(k)
            }
            2 -> { // Small glowing poisoned swamp pool
                b.fillEllipse(16, 22, 12, 6, 0xFF0E261E.toInt())
                b.fillEllipse(16, 22, 9, 4, pool)
                b.fillEllipse(16, 22, 5, 2, slime)
                b.set(12, 21, 0xFF5EEAD4.toInt())
                b.set(19, 16, slime)
                b.set(13, 14, 0xFF5EEAD4.toInt())
                b.outline(k)
            }
            else -> { // Broken rotting wooden pier posts
                b.fillRect(8, 16, 4, 14, wood)
                b.fillRect(20, 18, 4, 12, wood)
                b.fillRect(7, 21, 18, 3, woodHi)
                b.drawPixelLine(9, 16, 9, 25, moss, 1)
                b.set(21, 19, slime)
                b.outline(k)
            }
        }
    }

    private fun bakeSkyProp(b: PixelBuffer, v: Int, k: Int) {
        val marble = 0xFF94A3B8.toInt()
        val marbleHi = 0xFFE2E8F0.toInt()
        val gold = 0xFFF2C94C.toInt()
        val cyan = 0xFF38BDF8.toInt()
        val white = 0xFFFFFFFF.toInt()
        when (v) {
            0 -> { // Fluted celestial marble column with gold capital
                b.fillRect(11, 10, 10, 20, marble)
                b.fillRect(12, 10, 3, 20, marbleHi)
                b.fillRect(9, 8, 14, 3, gold)
                b.fillRect(9, 27, 14, 3, gold)
                b.drawPixelLine(16, 11, 16, 26, 0xFF475569.toInt(), 1)
                b.outline(k)
            }
            1 -> { // Golden storm conduit pillar
                b.fillRect(13, 15, 6, 15, marble)
                b.fillRect(11, 27, 10, 3, gold)
                b.fillRect(11, 14, 10, 2, gold)
                b.fillEllipse(16, 10, 4, 4, cyan)
                b.set(16, 10, white)
                b.outline(k)
            }
            2 -> { // Floating rock shard with golden rim & cyan rune
                b.fillEllipse(16, 18, 9, 6, marble)
                b.fillEllipse(16, 16, 8, 3, marbleHi)
                b.drawPixelLine(11, 21, 16, 27, 0xFF475569.toInt(), 2)
                b.drawPixelLine(21, 21, 16, 27, 0xFF334155.toInt(), 2)
                b.set(16, 18, cyan)
                b.drawPixelLine(10, 16, 22, 16, gold, 1)
                b.outline(k)
            }
            else -> { // Celestial golden-trimmed archway pedestal
                b.fillRect(7, 13, 4, 17, marble)
                b.fillRect(21, 13, 4, 17, marble)
                b.fillRect(8, 14, 1, 15, marbleHi)
                b.fillRect(22, 14, 1, 15, marbleHi)
                b.fillRect(6, 10, 20, 4, gold)
                b.fillRect(12, 14, 8, 2, cyan)
                b.outline(k)
            }
        }
    }

    private fun bakeCitadelProp(b: PixelBuffer, v: Int, k: Int) {
        val obs = 0xFF1F1021.toInt()
        val obsHi = 0xFF471F3A.toInt()
        val crimson = 0xFFE11D48.toInt()
        val rose = 0xFFFB7185.toInt()
        val gold = 0xFFF2C94C.toInt()
        val purple = 0xFFA855F7.toInt()
        when (v) {
            0 -> { // Monumental obsidian pillar with crimson seal
                b.fillRect(10, 7, 12, 23, obs)
                b.fillRect(11, 8, 2, 21, obsHi)
                b.fillRect(9, 6, 14, 2, gold)
                b.drawPixelLine(16, 11, 16, 24, crimson, 2)
                b.set(16, 13, rose)
                b.outline(k)
            }
            1 -> { // Engraved throne-wall monolith
                b.fillRect(9, 10, 14, 20, obs)
                b.drawRectOutline(11, 12, 10, 15, purple)
                b.drawPixelLine(16, 14, 16, 24, crimson, 1)
                b.drawPixelLine(13, 18, 19, 18, gold, 1)
                b.outline(k)
            }
            2 -> { // Glowing blood-red energy crack fissure
                b.fillEllipse(16, 23, 11, 5, obs)
                b.drawPixelLine(7, 23, 16, 21, crimson, 2)
                b.drawPixelLine(16, 21, 25, 24, crimson, 2)
                b.drawPixelLine(12, 22, 20, 22, rose, 1)
                b.set(16, 21, 0xFFFECDD3.toInt())
                b.outline(k)
            }
            else -> { // Erlik obsidian soul brazier plinth
                b.fillRect(10, 21, 12, 9, obs)
                b.fillRect(9, 20, 14, 2, gold)
                b.fillEllipse(16, 14, 4, 6, crimson)
                b.fillEllipse(16, 15, 2, 4, rose)
                b.set(16, 13, gold)
                b.outline(k)
            }
        }
    }

    // -------------------------------------------------------------------------
    // WALL TILES (32x32 repeating pixel-art perimeter stone / battlement tile)
    // -------------------------------------------------------------------------
    private fun bakeWallTile(cfg: RegionEnvironmentConfig): ImageBitmap {
        val buf = PixelBuffer(32, 32)
        val body = cfg.wallBodyHex.toInt()
        val shadow = cfg.wallShadowHex.toInt()
        val top = cfg.wallTopHex.toInt()
        val trim = cfg.wallTrimHex.toInt()
        val accent = cfg.wallAccentHex.toInt()

        buf.fillRect(0, 0, 32, 32, body)
        // Dressed masonry courses with alternating joints
        for (y in 0 until 32) {
            for (x in 0 until 32) {
                val n = pixelNoise(x, y, cfg.regionId.ordinal * 29 + 3)
                if (n < 55) buf.set(x, y, shadow)
                else if (n > 215) buf.set(x, y, top)
            }
        }
        buf.fillRect(0, 0, 32, 5, top)
        buf.fillRect(0, 5, 32, 2, trim)
        buf.fillRect(0, 15, 32, 2, shadow)
        buf.fillRect(15, 7, 2, 9, shadow)
        buf.fillRect(7, 17, 2, 15, shadow)
        buf.fillRect(23, 17, 2, 15, shadow)
        buf.fillRect(0, 29, 32, 3, shadow)

        // Subtle regional glowing rune/sigil stud on alternating wall blocks
        buf.fillRect(14, 21, 4, 4, shadow)
        buf.fillRect(15, 22, 2, 2, accent)
        return buf.toImageBitmap()
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------
    private fun pixelNoise(x: Int, y: Int, seed: Int): Int {
        var h = (x * 374761393) xor (y * 668265263) xor (seed * 1442695041)
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFF)
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        val inv = 1f - t
        val r = (((a ushr 16) and 0xFF) * inv + ((b ushr 16) and 0xFF) * t).toInt().coerceIn(0, 255)
        val g = (((a ushr 8) and 0xFF) * inv + ((b ushr 8) and 0xFF) * t).toInt().coerceIn(0, 255)
        val bl = ((a and 0xFF) * inv + (b and 0xFF) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }

    private class PixelBuffer(val w: Int, val h: Int) {
        private val pixels = IntArray(w * h)

        fun set(x: Int, y: Int, color: Int) {
            if (x in 0 until w && y in 0 until h) {
                pixels[y * w + x] = color
            }
        }

        fun get(x: Int, y: Int): Int =
            if (x in 0 until w && y in 0 until h) pixels[y * w + x] else 0

        fun fillRect(x0: Int, y0: Int, rw: Int, rh: Int, color: Int) {
            for (y in y0 until y0 + rh) {
                for (x in x0 until x0 + rw) {
                    set(x, y, color)
                }
            }
        }

        fun drawRectOutline(x0: Int, y0: Int, rw: Int, rh: Int, color: Int) {
            for (x in x0 until x0 + rw) {
                set(x, y0, color)
                set(x, y0 + rh - 1, color)
            }
            for (y in y0 until y0 + rh) {
                set(x0, y, color)
                set(x0 + rw - 1, y, color)
            }
        }

        fun fillEllipse(cx: Int, cy: Int, rx: Int, ry: Int, color: Int) {
            val rx2 = (rx * rx).coerceAtLeast(1)
            val ry2 = (ry * ry).coerceAtLeast(1)
            for (y in cy - ry..cy + ry) {
                for (x in cx - rx..cx + rx) {
                    val dx = x - cx
                    val dy = y - cy
                    if (dx * dx * ry2 + dy * dy * rx2 <= rx2 * ry2) {
                        set(x, y, color)
                    }
                }
            }
        }

        fun fillMossPatch(cx: Int, cy: Int, rx: Int, ry: Int, dark: Int, light: Int, seed: Int) {
            fillEllipse(cx, cy, rx, ry, dark)
            for (y in cy - ry..cy) {
                for (x in cx - rx..cx + rx) {
                    if (get(x, y) == dark && ((x * 13 + y * 29 + seed) and 3) == 0) {
                        set(x, y, light)
                    }
                }
            }
        }

        fun drawPixelPebble(cx: Int, cy: Int, body: Int, hi: Int) {
            fillRect(cx - 1, cy, 3, 2, body)
            set(cx, cy, hi)
        }

        fun drawCarvedSlab(deep: Int, mid: Int, hi: Int, inset: Int) {
            for (i in 0 until w) {
                set(i, 0, deep); set(0, i, deep)
                set(i, h - 1, deep); set(w - 1, i, deep)
            }
            for (i in inset until w - inset) {
                set(i, inset, hi)
                set(i, h - 1 - inset, deep)
            }
            for (i in inset until h - inset) {
                set(inset, i, mid)
                set(w - 1 - inset, i, deep)
            }
        }

        fun drawPixelLine(x0: Int, y0: Int, x1: Int, y1: Int, color: Int, thickness: Int = 1) {
            var cx = x0
            var cy = y0
            val dx = abs(x1 - x0)
            val dy = abs(y1 - y0)
            val sx = if (x0 < x1) 1 else -1
            val sy = if (y0 < y1) 1 else -1
            var err = dx - dy
            val half = thickness / 2
            while (true) {
                if (thickness <= 1) {
                    set(cx, cy, color)
                } else {
                    fillRect(cx - half, cy - half, thickness, thickness, color)
                }
                if (cx == x1 && cy == y1) break
                val e2 = err * 2
                if (e2 > -dy) { err -= dy; cx += sx }
                if (e2 < dx) { err += dx; cy += sy }
            }
        }

        /** Adds a crisp 1px dark outline around non-transparent sprite pixels. */
        fun outline(outlineColor: Int) {
            val copy = pixels.copyOf()
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if ((copy[y * w + x] ushr 24) != 0) continue
                    val hit = (x > 0 && (copy[y * w + x - 1] ushr 24) != 0) ||
                        (x < w - 1 && (copy[y * w + x + 1] ushr 24) != 0) ||
                        (y > 0 && (copy[(y - 1) * w + x] ushr 24) != 0) ||
                        (y < h - 1 && (copy[(y + 1) * w + x] ushr 24) != 0)
                    if (hit) pixels[y * w + x] = outlineColor
                }
            }
        }

        fun toImageBitmap(): ImageBitmap =
            Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}
