package com.example.ergenekon.renderer

import androidx.compose.runtime.Immutable
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.DecorationTheme
import com.example.ergenekon.model.RegionId
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Distant silhouette horizon style rendered outside arena walls and in
 * Region Select mini-dioramas.
 */
enum class HorizonKind {
    ANCIENT_FOREST,
    ICE_CLIFFS_AURORA,
    RED_STEPPE_SUNSET,
    SHADOW_RUINS,
    VOLCANIC_CALDERAS,
    CURSED_SWAMP,
    CELESTIAL_PALACE,
    ERLIK_THRONE_CITADEL,
}

/**
 * Subtle non-obscuring atmospheric overlay & particle style per region.
 */
enum class AtmosphereKind {
    MOONLIGHT_FOG_SPORES,
    AURORA_FROST_SNOW,
    SUNSET_DUST_WIND,
    SHADOW_FOG_WISPS,
    ASH_EMBER_HEAT,
    TOXIC_MIST_SPORES,
    DIVINE_RAYS_STORM,
    CRIMSON_FOG_EMBERS,
}

/**
 * Pure Kotlin (JVM-testable, zero Android dependencies) visual environment
 * definition for a playable region.
 */
@Immutable
data class RegionEnvironmentConfig(
    val regionId: RegionId,
    val theme: DecorationTheme,
    val horizonKind: HorizonKind,
    val atmosphereKind: AtmosphereKind,
    // Sky / backdrop & distant silhouette layers
    val skyTopHex: Long,
    val skyMidHex: Long,
    val skyBottomHex: Long,
    val silhouetteFarHex: Long,
    val silhouetteMidHex: Long,
    // Multi-tone pixel-art floor tile palette (4x 32x32 tiles baked from these tones)
    val floorDeepHex: Long,
    val floorBaseHex: Long,
    val floorMidHex: Long,
    val floorLightHex: Long,
    val floorDetailHex: Long,
    val floorAccentHex: Long,
    // Themed arena perimeter wall & monument palette
    val wallBodyHex: Long,
    val wallShadowHex: Long,
    val wallTopHex: Long,
    val wallTrimHex: Long,
    val wallAccentHex: Long,
    // Atmospheric fog, lighting shafts & particles (alphas restrained for combat clarity)
    val fogColorHex: Long,
    val fogAlpha: Float,
    val lightBeamHex: Long,
    val lightBeamAlpha: Float,
    val particlePrimaryHex: Long,
    val particleSecondaryHex: Long,
    val ambientOverlayHex: Long,
    val ambientOverlayAlpha: Float,
    // Localized prop/landmark glow colors
    val glowOuterHex: Long,
    val glowInnerHex: Long,
    // Deterministic placement bounds
    val propCellSize: Float = 216f,
    val propRollThreshold: Int = 4, // active when (hash and 7) <= threshold
    val maxPropsPerViewport: Int = 42,
    val maxAmbientParticlesPerViewport: Int = 36,
)

/**
 * Spatial composition zone inside the arena driving prop density, scale,
 * and strict central readability.
 */
enum class EnvZone {
    CENTER_CLEAR,
    MIDGROUND,
    PERIMETER,
}

/**
 * Deterministic environmental prop placement within a coarse world cell.
 */
data class EnvPropPlacement(
    val worldX: Float,
    val worldY: Float,
    val variant: Int, // 0..3 matching EnvironmentAtlas prop slots
    val flipX: Boolean,
    val hasGlow: Boolean,
    val phase: Float,
    val scale: Float = 1f,
    val zone: EnvZone = EnvZone.MIDGROUND,
    val glowOffsetY: Float = -10f,
    val glowRadius: Float = 26f,
) {
    /** Actual rendered half-width in world pixels for the 64x64 scaled prop sprite. */
    val spriteHalfWidth: Float get() = 32f * scale
    /** Actual rendered top extent above worldY in world pixels. */
    val spriteTopExtent: Float get() = 42f * scale
    /** Actual rendered bottom extent below worldY in world pixels. */
    val spriteBottomExtent: Float get() = 22f * scale

    /**
     * Checks the closest point of the actual scaled sprite rectangle against the
     * central sanctuary medallion & combat circle of [clearanceRadius].
     */
    fun isSpriteBoundsClearOfCenter(clearanceRadius: Float): Boolean {
        val left = worldX - spriteHalfWidth
        val right = worldX + spriteHalfWidth
        val top = worldY - spriteTopExtent
        val bottom = worldY + spriteBottomExtent
        val closestX = 0f.coerceIn(left, right)
        val closestY = 0f.coerceIn(top, bottom)
        return closestX * closestX + closestY * closestY >= clearanceRadius * clearanceRadius
    }
}

/**
 * Deterministic world-space ambient particle state computed purely from worldTime.
 */
data class EnvAmbientSample(
    val x: Float,
    val y: Float,
    val sizePx: Float,
    val alpha: Float,
    val isSecondary: Boolean,
    val streakDx: Float,
    val streakDy: Float,
)

/**
 * Single source of truth for all 8 regions' premium dark-fantasy pixel-art
 * environments, palettes, lighting, and deterministic placement rules.
 */
object RegionEnvironmentCatalog {

    val configs: List<RegionEnvironmentConfig> = listOf(
        // REGION 1 — KARA ORMAN (Ancient cursed Turkish forest)
        RegionEnvironmentConfig(
            regionId = RegionId.KARA_ORMAN,
            theme = DecorationTheme.DARK_FOREST,
            horizonKind = HorizonKind.ANCIENT_FOREST,
            atmosphereKind = AtmosphereKind.MOONLIGHT_FOG_SPORES,
            skyTopHex = 0xFF040C0B,
            skyMidHex = 0xFF091A18,
            skyBottomHex = 0xFF102A23,
            silhouetteFarHex = 0xFF081713,
            silhouetteMidHex = 0xFF040E0B,
            floorDeepHex = 0xFF081310,
            floorBaseHex = 0xFF0D1E19,
            floorMidHex = 0xFF142A22,
            floorLightHex = 0xFF1D392C,
            floorDetailHex = 0xFF33261C, // rich damp earth & gnarled bark roots
            floorAccentHex = 0xFF289C95, // restrained deep cyan forest lichen
            wallBodyHex = 0xFF13221C,
            wallShadowHex = 0xFF08110E,
            wallTopHex = 0xFF1F382C,
            wallTrimHex = 0xFF473525,
            wallAccentHex = 0xFF2A9D8F,
            fogColorHex = 0xFF1B4338,
            fogAlpha = 0.068f,
            lightBeamHex = 0xFF99F6E4,
            lightBeamAlpha = 0.038f,
            particlePrimaryHex = 0xFF5EEAD4,
            particleSecondaryHex = 0xFF64748B,
            ambientOverlayHex = 0xFF052E24,
            ambientOverlayAlpha = 0.045f,
            glowOuterHex = 0x16289C95,
            glowInnerHex = 0x265EEAD4,
            propCellSize = 200f,
            propRollThreshold = 5,
            maxPropsPerViewport = 44,
            maxAmbientParticlesPerViewport = 26,
        ),
        // REGION 2 — BUZUL YAYLASI (Frozen high-altitude mountain wilderness)
        RegionEnvironmentConfig(
            regionId = RegionId.BUZUL_YAYLASI,
            theme = DecorationTheme.FROST_HIGHLANDS,
            horizonKind = HorizonKind.ICE_CLIFFS_AURORA,
            atmosphereKind = AtmosphereKind.AURORA_FROST_SNOW,
            skyTopHex = 0xFF071124,
            skyMidHex = 0xFF112645,
            skyBottomHex = 0xFF1E3E66,
            silhouetteFarHex = 0xFF153052,
            silhouetteMidHex = 0xFF0E213A,
            floorDeepHex = 0xFF0F1D30,
            floorBaseHex = 0xFF172B45,
            floorMidHex = 0xFF203A5C,
            floorLightHex = 0xFF2D4F78,
            floorDetailHex = 0xFF7DD3FC, // ice cracks/sheen
            floorAccentHex = 0xFFA78BFA, // restrained violet frost glint
            wallBodyHex = 0xFF203857,
            wallShadowHex = 0xFF101F33,
            wallTopHex = 0xFF476C94,
            wallTrimHex = 0xFFBAE6FD,
            wallAccentHex = 0xFF7DD3FC,
            fogColorHex = 0xFF93C5FD,
            fogAlpha = 0.075f,
            lightBeamHex = 0xFF67E8F9,
            lightBeamAlpha = 0.06f,
            particlePrimaryHex = 0xFFF0F9FF,
            particleSecondaryHex = 0xFFA78BFA,
            ambientOverlayHex = 0xFF38BDF8,
            ambientOverlayAlpha = 0.05f,
            glowOuterHex = 0x1438BDF8,
            glowInnerHex = 0x247DD3FC,
            propCellSize = 216f,
            propRollThreshold = 4,
            maxPropsPerViewport = 38,
            maxAmbientParticlesPerViewport = 30,
        ),
        // REGION 3 — KIZIL BOZKIR (Ancient red steppe battlefield)
        RegionEnvironmentConfig(
            regionId = RegionId.KIZIL_BOZKIR,
            theme = DecorationTheme.CRIMSON_STEPPE,
            horizonKind = HorizonKind.RED_STEPPE_SUNSET,
            atmosphereKind = AtmosphereKind.SUNSET_DUST_WIND,
            skyTopHex = 0xFF1C0A0C,
            skyMidHex = 0xFF4B1A16,
            skyBottomHex = 0xFF8C351B,
            silhouetteFarHex = 0xFF361412,
            silhouetteMidHex = 0xFF210C0B,
            floorDeepHex = 0xFF190C0A,
            floorBaseHex = 0xFF291410,
            floorMidHex = 0xFF3A1D16,
            floorLightHex = 0xFF522A1E,
            floorDetailHex = 0xFF140807, // deep parched earth cracks
            floorAccentHex = 0xFFD97706, // burnt orange / muted gold grit
            wallBodyHex = 0xFF3B1B16,
            wallShadowHex = 0xFF1C0C0A,
            wallTopHex = 0xFF6E3524,
            wallTrimHex = 0xFFC28E36,
            wallAccentHex = 0xFFF59E0B,
            fogColorHex = 0xFFB45309,
            fogAlpha = 0.07f,
            lightBeamHex = 0xFFFB923C,
            lightBeamAlpha = 0.06f,
            particlePrimaryHex = 0xFFFBBF24,
            particleSecondaryHex = 0xFFEA580C,
            ambientOverlayHex = 0xFF7C2D12,
            ambientOverlayAlpha = 0.06f,
            glowOuterHex = 0x14D97706,
            glowInnerHex = 0x24FB923C,
            propCellSize = 216f,
            propRollThreshold = 4,
            maxPropsPerViewport = 36,
            maxAmbientParticlesPerViewport = 28,
        ),
        // REGION 4 — ERLİK'İN GÖLGESİ (Supernatural shadow realm)
        RegionEnvironmentConfig(
            regionId = RegionId.ERLIKIN_GOLGESI,
            theme = DecorationTheme.UNDERWORLD_TEMPLE,
            horizonKind = HorizonKind.SHADOW_RUINS,
            atmosphereKind = AtmosphereKind.SHADOW_FOG_WISPS,
            skyTopHex = 0xFF07040F,
            skyMidHex = 0xFF170B2B,
            skyBottomHex = 0xFF2B144A,
            silhouetteFarHex = 0xFF180C2D,
            silhouetteMidHex = 0xFF0D061A,
            floorDeepHex = 0xFF0B0714,
            floorBaseHex = 0xFF140E24,
            floorMidHex = 0xFF1E1535,
            floorLightHex = 0xFF2B1E4C,
            floorDetailHex = 0xFF38BDF8, // spectral cyan hairline crack
            floorAccentHex = 0xFFC084FC, // muted purple / restrained magenta rune
            wallBodyHex = 0xFF1E1336,
            wallShadowHex = 0xFF0C0718,
            wallTopHex = 0xFF3C2666,
            wallTrimHex = 0xFF7E22CE,
            wallAccentHex = 0xFFC084FC,
            fogColorHex = 0xFF581C87,
            fogAlpha = 0.075f,
            lightBeamHex = 0xFFD8B4FE,
            lightBeamAlpha = 0.048f,
            particlePrimaryHex = 0xFF38BDF8,
            particleSecondaryHex = 0xFFE879F9,
            ambientOverlayHex = 0xFF3B0764,
            ambientOverlayAlpha = 0.055f,
            glowOuterHex = 0x159333EA,
            glowInnerHex = 0x2638BDF8,
            propCellSize = 208f,
            propRollThreshold = 4,
            maxPropsPerViewport = 38,
            maxAmbientParticlesPerViewport = 26,
        ),
        // REGION 5 — KÜL DAĞLARI (Volcanic ash mountains)
        RegionEnvironmentConfig(
            regionId = RegionId.KUL_DAGLARI,
            theme = DecorationTheme.VOLCANIC_MOUNTAINS,
            horizonKind = HorizonKind.VOLCANIC_CALDERAS,
            atmosphereKind = AtmosphereKind.ASH_EMBER_HEAT,
            skyTopHex = 0xFF0D0707,
            skyMidHex = 0xFF2A100C,
            skyBottomHex = 0xFF5C1E10,
            silhouetteFarHex = 0xFF240F0B,
            silhouetteMidHex = 0xFF130806,
            floorDeepHex = 0xFF120A09,
            floorBaseHex = 0xFF1E1210,
            floorMidHex = 0xFF2B1915,
            floorLightHex = 0xFF3D251E,
            floorDetailHex = 0xFFEA580C, // ember orange lava crack
            floorAccentHex = 0xFFFACC15, // muted gold molten core
            wallBodyHex = 0xFF2A1814,
            wallShadowHex = 0xFF120907,
            wallTopHex = 0xFF572C1E,
            wallTrimHex = 0xFF9A3412,
            wallAccentHex = 0xFFF97316,
            fogColorHex = 0xFF431407,
            fogAlpha = 0.08f,
            lightBeamHex = 0xFFFB923C,
            lightBeamAlpha = 0.05f,
            particlePrimaryHex = 0xFFFB923C,
            particleSecondaryHex = 0xFF9CA3AF, // floating ash
            ambientOverlayHex = 0xFF9A3412,
            ambientOverlayAlpha = 0.06f,
            glowOuterHex = 0x16B91C1C,
            glowInnerHex = 0x28FB923C,
            propCellSize = 208f,
            propRollThreshold = 4,
            maxPropsPerViewport = 38,
            maxAmbientParticlesPerViewport = 30,
        ),
        // REGION 6 — UNUTULMUŞ BATAKLIK (Ancient cursed swamp)
        RegionEnvironmentConfig(
            regionId = RegionId.UNUTULMUS_BATAKLIK,
            theme = DecorationTheme.FORGOTTEN_SWAMP,
            horizonKind = HorizonKind.CURSED_SWAMP,
            atmosphereKind = AtmosphereKind.TOXIC_MIST_SPORES,
            skyTopHex = 0xFF060E0A,
            skyMidHex = 0xFF11261B,
            skyBottomHex = 0xFF1E3E2A,
            silhouetteFarHex = 0xFF112418,
            silhouetteMidHex = 0xFF08130C,
            floorDeepHex = 0xFF091410,
            floorBaseHex = 0xFF112119,
            floorMidHex = 0xFF192F22,
            floorLightHex = 0xFF26402B,
            floorDetailHex = 0xFF1E5C54, // shallow poisoned turquoise water
            floorAccentHex = 0xFFA3E635, // restrained yellow-green spore glow
            wallBodyHex = 0xFF16261E,
            wallShadowHex = 0xFF0A140F,
            wallTopHex = 0xFF2B4733,
            wallTrimHex = 0xFF4B3D24, // wet mossy wood
            wallAccentHex = 0xFF84CC16,
            fogColorHex = 0xFF3F6212,
            fogAlpha = 0.075f,
            lightBeamHex = 0xFFA3E635,
            lightBeamAlpha = 0.045f,
            particlePrimaryHex = 0xFFBEF264,
            particleSecondaryHex = 0xFF2DD4BF,
            ambientOverlayHex = 0xFF14532D,
            ambientOverlayAlpha = 0.055f,
            glowOuterHex = 0x144D7C0F,
            glowInnerHex = 0x242DD4BF,
            propCellSize = 204f,
            propRollThreshold = 5,
            maxPropsPerViewport = 40,
            maxAmbientParticlesPerViewport = 26,
        ),
        // REGION 7 — GÖKLERİN TAHTI (Ancient celestial fortress above the clouds)
        RegionEnvironmentConfig(
            regionId = RegionId.GOKLERIN_TAHTI,
            theme = DecorationTheme.SKY_TEMPLE,
            horizonKind = HorizonKind.CELESTIAL_PALACE,
            atmosphereKind = AtmosphereKind.DIVINE_RAYS_STORM,
            skyTopHex = 0xFF071329,
            skyMidHex = 0xFF112A52,
            skyBottomHex = 0xFF28558A,
            silhouetteFarHex = 0xFF1E406B,
            silhouetteMidHex = 0xFF122845,
            floorDeepHex = 0xFF0F2038,
            floorBaseHex = 0xFF172E50,
            floorMidHex = 0xFF213F6B,
            floorLightHex = 0xFF30558A,
            floorDetailHex = 0xFFF2C94C, // golden architectural inlays
            floorAccentHex = 0xFFE0F2FE, // bright storm-white highlights
            wallBodyHex = 0xFF203A61,
            wallShadowHex = 0xFF0E1D33,
            wallTopHex = 0xFF4870A6,
            wallTrimHex = 0xFFEAB308,
            wallAccentHex = 0xFF38BDF8,
            fogColorHex = 0xFFBAE6FD,
            fogAlpha = 0.075f,
            lightBeamHex = 0xFFFEF08A,
            lightBeamAlpha = 0.065f,
            particlePrimaryHex = 0xFFE0F2FE,
            particleSecondaryHex = 0xFFFACC15,
            ambientOverlayHex = 0xFF0284C7,
            ambientOverlayAlpha = 0.045f,
            glowOuterHex = 0x1638BDF8,
            glowInnerHex = 0x28FEF08A,
            propCellSize = 216f,
            propRollThreshold = 4,
            maxPropsPerViewport = 36,
            maxAmbientParticlesPerViewport = 24,
        ),
        // REGION 8 — ERLİK'İN TAHTI (Ultimate obsidian & crimson throne realm)
        RegionEnvironmentConfig(
            regionId = RegionId.ERLIKIN_TAHTI,
            theme = DecorationTheme.ERLIK_CITADEL,
            horizonKind = HorizonKind.ERLIK_THRONE_CITADEL,
            atmosphereKind = AtmosphereKind.CRIMSON_FOG_EMBERS,
            skyTopHex = 0xFF07030A,
            skyMidHex = 0xFF1F0714,
            skyBottomHex = 0xFF4A0D1B,
            silhouetteFarHex = 0xFF260916,
            silhouetteMidHex = 0xFF13040B,
            floorDeepHex = 0xFF0C050C,
            floorBaseHex = 0xFF150A14,
            floorMidHex = 0xFF210E1E,
            floorLightHex = 0xFF321428,
            floorDetailHex = 0xFFBE123C, // glowing blood-red energy crack
            floorAccentHex = 0xFFA855F7, // dark purple royal trim
            wallBodyHex = 0xFF200E1B,
            wallShadowHex = 0xFF0B040A,
            wallTopHex = 0xFF4A1B2E,
            wallTrimHex = 0xFF881337,
            wallAccentHex = 0xFFE11D48,
            fogColorHex = 0xFF7F1D1D,
            fogAlpha = 0.085f,
            lightBeamHex = 0xFFFB7185,
            lightBeamAlpha = 0.055f,
            particlePrimaryHex = 0xFFFB7185,
            particleSecondaryHex = 0xFFC084FC,
            ambientOverlayHex = 0xFF7F1D1D,
            ambientOverlayAlpha = 0.065f,
            glowOuterHex = 0x16881337,
            glowInnerHex = 0x28FB7185,
            propCellSize = 208f,
            propRollThreshold = 4,
            maxPropsPerViewport = 38,
            maxAmbientParticlesPerViewport = 26,
        ),
    )

    private val byRegionId = configs.associateBy { it.regionId }

    fun forRegion(id: RegionId): RegionEnvironmentConfig = byRegionId.getValue(id)

    fun envTileHash(tx: Int, ty: Int, seed: Int = 0): Int {
        var h = (tx * 374761393) xor (ty * 668265263) xor (seed * 2147483647)
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    /**
     * Deterministically selects one of 4 floor tile variants (0..3) using coherent
     * macro-patch noise (4x4 tile regions) blended with subtle per-tile breakup so
     * moss clearings, soil, snowdrifts, and stone slabs flow naturally instead of
     * forming a repetitive checkerboard.
     */
    fun selectFloorTileVariant(tx: Int, ty: Int, regionOrdinal: Int): Int {
        val patchHash = envTileHash(tx shr 2, ty shr 2, regionOrdinal * 31 + 101)
        val localHash = envTileHash(tx, ty, regionOrdinal + 17)
        val patchMode = patchHash and 0x7
        val localRoll = localHash and 0xF
        return when {
            // Keep rare detail/accent tiles (variant 3) genuinely sparse & clustered
            patchMode == 0 && localRoll <= 3 -> 3
            patchMode in 1..2 && localRoll <= 6 -> 2
            patchMode in 3..4 && localRoll <= 10 -> 1
            localRoll <= 6 -> 0
            localRoll <= 12 -> 1
            localRoll <= 14 -> 2
            else -> 0
        }
    }

    /** Central arena radius strictly kept clear of props and environmental lights. */
    const val CENTER_CLEAR_RADIUS = 320f

    /** Midground radius transitioning from clustered field props to dense perimeter. */
    const val PERIMETER_START_RADIUS = 760f

    /** Maximum number of actively lit sanctuary/pathway torches rendered in any region. */
    const val MAX_LIT_TORCHES = 8

    /**
     * Classifies a world-space point into the arena's three art-direction zones.
     */
    fun classifyZone(worldX: Float, worldY: Float): EnvZone {
        val r2 = worldX * worldX + worldY * worldY
        val wallDistX = GameConfig.ARENA_HALF_WIDTH - kotlin.math.abs(worldX)
        val wallDistY = GameConfig.ARENA_HALF_HEIGHT - kotlin.math.abs(worldY)
        return when {
            r2 < CENTER_CLEAR_RADIUS * CENTER_CLEAR_RADIUS -> EnvZone.CENTER_CLEAR
            r2 >= PERIMETER_START_RADIUS * PERIMETER_START_RADIUS ||
                wallDistX < 280f || wallDistY < 280f -> EnvZone.PERIMETER
            else -> EnvZone.MIDGROUND
        }
    }

    /**
     * Determines whether the brazier at [index] (out of [totalCount] ring/outer braziers)
     * should burn as an intentional pathway/sanctuary torch rather than spamming glows
     * around the entire arena.
     */
    fun isIntentionalLitTorch(index: Int, worldX: Float, worldY: Float): Boolean {
        if (index < 0) return false
        val r2 = worldX * worldX + worldY * worldY
        // Inner sanctuary ring (12 placed at r ~ 390): light only the 4 cardinal entrance torches
        if (r2 < 520f * 520f) {
            return index < GameConfig.BRAZIER_RING_COUNT && (index % 3) == 0
        }
        // Outer perimeter ring (8 placed at r ~ 840): light only 4 balanced perimeter torches
        val outerIdx = index - GameConfig.BRAZIER_RING_COUNT
        return outerIdx >= 0 && outerIdx < 8 && (outerIdx % 2) == 0
    }

    /**
     * Deterministically resolves an environmental prop inside coarse cell `(cx, cy)`
     * using three-zone composition:
     * - Center: completely open for hero/enemy/telegraph readability.
     * - Midground: sparse organic clusters of rocks, trunks, roots, and rare ruins.
     * - Perimeter: dense twisted trees, boulders, monuments, and broken architecture.
     *
     * Glow is strictly selective: trees and rocks NEVER glow; monuments rarely emit
     * faint local light; only bioluminescent/emissive props (variant 3) carry a
     * restrained source-anchored emission.
     */
    fun resolveCellProp(cx: Int, cy: Int, config: RegionEnvironmentConfig): EnvPropPlacement? {
        val seed = config.regionId.ordinal * 97 + 13
        val h = envTileHash(cx * 17 + 3, cy * 31 + 7, seed)
        val cell = config.propCellSize

        // Strong organic jitter so props never line up on a visible grid
        val ox = (((h ushr 4) and 0xFF) - 128).toFloat() * 0.62f
        val oy = (((h ushr 12) and 0xFF) - 128).toFloat() * 0.62f
        val px = cx * cell + cell * 0.5f + ox
        val py = cy * cell + cell * 0.5f + oy

        val wallPad = GameConfig.ARENA_WALL_THICKNESS + 56f
        if (px < -GameConfig.ARENA_HALF_WIDTH + wallPad ||
            px > GameConfig.ARENA_HALF_WIDTH - wallPad ||
            py < -GameConfig.ARENA_HALF_HEIGHT + wallPad ||
            py > GameConfig.ARENA_HALF_HEIGHT - wallPad
        ) {
            return null
        }

        // Preserve central sanctuary clearing & combat readability
        val zone = classifyZone(px, py)
        if (zone == EnvZone.CENTER_CLEAR) return null

        // Low-frequency cluster noise creates natural groves/outcrops separated by clearings
        val clusterHash = envTileHash(cx shr 1, cy shr 1, seed + 59)
        val inCluster = (clusterHash and 0x3) <= 2
        val roll = h and 0x7

        val spawnAllowed = when (zone) {
            EnvZone.CENTER_CLEAR -> false
            EnvZone.MIDGROUND -> if (inCluster) roll <= 3 else roll == 0
            EnvZone.PERIMETER -> roll <= config.propRollThreshold
        }
        if (!spawnAllowed) return null

        val variantRoll = (h ushr 19) and 0xF
        val variant = when (zone) {
            EnvZone.PERIMETER -> when {
                variantRoll <= 6 -> 0 // dominant perimeter silhouettes (trees / spires / columns)
                variantRoll <= 11 -> 1 // secondary boulders / trunks / rocks
                variantRoll <= 13 -> 2 // ancient Göktürk monuments / ruins
                else -> 3 // rare bioluminescent / emissive accent
            }
            EnvZone.MIDGROUND -> when {
                variantRoll <= 5 -> 1 // grounded rocks / broken trunks / tufts
                variantRoll <= 8 -> 2 // occasional ancient runestones / ruins
                variantRoll <= 10 -> 3 // rare localized emissive cluster
                else -> 0 // occasional isolated old tree
            }
            EnvZone.CENTER_CLEAR -> return null
        }

        val flipX = ((h ushr 23) and 1) == 1
        // Selective lighting: trees (0) & rocks/trunks (1) NEVER glow!
        // Monuments (2) emit faint local reflection rarely (~25%).
        // Bioluminescent/emissive props (3) emit restrained source-centered light.
        val hasGlow = when (variant) {
            0, 1 -> false
            2 -> config.regionId != RegionId.KIZIL_BOZKIR &&
                config.regionId != RegionId.KUL_DAGLARI &&
                ((h ushr 25) and 0x3) == 0 && zone == EnvZone.PERIMETER
            else -> when (config.regionId) {
                RegionId.KIZIL_BOZKIR -> false // fallen shield & dry grass never glow
                RegionId.KUL_DAGLARI -> true   // localized molten magma vent seam
                RegionId.UNUTULMUS_BATAKLIK -> ((h ushr 24) and 0x3) == 0
                else -> ((h ushr 24) and 0x1) == 0
            }
        }
        val baseScale = when (zone) {
            EnvZone.PERIMETER -> 1.06f + ((h ushr 26) and 0x7) * 0.04f
            EnvZone.MIDGROUND -> 0.86f + ((h ushr 26) and 0x7) * 0.03f
            EnvZone.CENTER_CLEAR -> 1f
        }
        val scale = if (variant == 3) baseScale * 0.90f else baseScale
        val glowOffsetY = when (variant) {
            2 -> -18f * scale
            3 -> -6f * scale
            else -> -8f * scale
        }
        val glowRadius = when (variant) {
            2 -> 24f * scale
            3 -> 26f * scale
            else -> 0f
        }
        val phase = ((h ushr 22) and 0xFF) * 0.04f

        return EnvPropPlacement(
            worldX = px,
            worldY = py,
            variant = variant,
            flipX = flipX,
            hasGlow = hasGlow,
            phase = phase,
            scale = scale,
            zone = zone,
            glowOffsetY = glowOffsetY,
            glowRadius = glowRadius,
        )
    }

    /**
     * Pure helper returning bounded prop count visible in `[left, right] x [top, bottom]`.
     */
    fun collectVisibleProps(
        config: RegionEnvironmentConfig,
        viewLeft: Float,
        viewRight: Float,
        viewTop: Float,
        viewBottom: Float,
        out: MutableList<EnvPropPlacement>,
    ): Int {
        out.clear()
        val cell = config.propCellSize
        val minCx = floor(viewLeft / cell).toInt()
        val maxCx = floor(viewRight / cell).toInt()
        val minCy = floor(viewTop / cell).toInt()
        val maxCy = floor(viewBottom / cell).toInt()
        val limit = config.maxPropsPerViewport
        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                if (out.size >= limit) return out.size
                val prop = resolveCellProp(cx, cy, config) ?: continue
                out.add(prop)
            }
        }
        return out.size
    }

    /**
     * Computes a deterministic ambient particle sample in cell `(cx, cy)` driven
     * solely by `worldTime` (automatically freezes on Pause/GameOver/StageClear).
     */
    fun computeAmbientSample(
        cx: Int,
        cy: Int,
        worldTime: Float,
        config: RegionEnvironmentConfig,
    ): EnvAmbientSample {
        val cell = 240f
        val h = envTileHash(cx * 53 + 11, cy * 29 + 19, config.regionId.ordinal * 41 + 5)
        val phase = (h and 0xFF) * 0.04f
        val baseX = cx * cell + ((h ushr 8) and 0xFF).toFloat()
        val baseY = cy * cell + ((h ushr 16) and 0xFF).toFloat()
        val isSec = (h and 1) == 1

        return when (config.atmosphereKind) {
            AtmosphereKind.MOONLIGHT_FOG_SPORES -> {
                val dx = sin(worldTime * 0.65f + phase) * 26f
                val dy = cos(worldTime * 0.50f + phase) * 18f
                val a = (0.14f + 0.14f * sin(worldTime * 2.0f + phase)).coerceIn(0f, 0.28f)
                EnvAmbientSample(baseX + dx, baseY + dy, if (isSec) 4f else 3f, a, isSec, 0f, 0f)
            }
            AtmosphereKind.AURORA_FROST_SNOW -> {
                val dx = ((worldTime * 26f + phase * 62f) % cell) - cell * 0.5f
                val dy = ((worldTime * 38f + phase * 44f) % cell) - cell * 0.5f
                val a = (0.18f + 0.14f * sin(worldTime * 2.8f + phase)).coerceIn(0f, 0.34f)
                EnvAmbientSample(baseX + dx, baseY + dy, if (isSec) 3f else 4f, a, isSec, 2f, 3f)
            }
            AtmosphereKind.SUNSET_DUST_WIND -> {
                val dx = ((worldTime * 124f + phase * 90f) % cell) - cell * 0.5f
                val dy = sin(worldTime * 1.5f + phase) * 12f
                val a = (0.10f + 0.09f * sin(worldTime * 2.3f + phase)).coerceIn(0f, 0.20f)
                EnvAmbientSample(baseX + dx, baseY + dy, 2f, a, isSec, 26f, 4f)
            }
            AtmosphereKind.SHADOW_FOG_WISPS -> {
                val rise = (worldTime * 24f + phase * 52f) % 128f
                val sway = sin(worldTime * 1.7f + phase) * 16f
                val a = ((1f - rise / 128f) * 0.26f).coerceIn(0f, 0.26f)
                EnvAmbientSample(baseX + sway, baseY - rise, if (isSec) 4f else 3f, a, isSec, 0f, 0f)
            }
            AtmosphereKind.ASH_EMBER_HEAT -> {
                val rise = (worldTime * 46f + phase * 68f) % 150f
                val sway = sin(worldTime * 2.7f + phase) * 20f
                val a = ((1f - rise / 150f) * (if (isSec) 0.20f else 0.36f)).coerceIn(0f, 0.36f)
                EnvAmbientSample(baseX + sway, baseY - rise, if (isSec) 3f else 4f, a, isSec, -2f, -4f)
            }
            AtmosphereKind.TOXIC_MIST_SPORES -> {
                val dx = sin(worldTime * 0.55f + phase) * 30f
                val dy = cos(worldTime * 0.42f + phase) * 18f
                val a = (0.14f + 0.14f * sin(worldTime * 1.9f + phase)).coerceIn(0f, 0.30f)
                EnvAmbientSample(baseX + dx, baseY + dy, if (isSec) 3f else 4f, a, isSec, 0f, 0f)
            }
            AtmosphereKind.DIVINE_RAYS_STORM -> {
                val dx = ((worldTime * 80f + phase * 72f) % cell) - cell * 0.5f
                val dy = sin(worldTime * 3.8f + phase) * 14f
                val a = (0.14f + 0.14f * sin(worldTime * 5.2f + phase)).coerceIn(0f, 0.28f)
                EnvAmbientSample(baseX + dx, baseY + dy, 3f, a, isSec, 10f, 2f)
            }
            AtmosphereKind.CRIMSON_FOG_EMBERS -> {
                val rise = (worldTime * 34f + phase * 58f) % 136f
                val sway = sin(worldTime * 2.2f + phase) * 18f
                val a = ((1f - rise / 136f) * 0.32f).coerceIn(0f, 0.32f)
                EnvAmbientSample(baseX + sway, baseY - rise, if (isSec) 3f else 4f, a, isSec, 0f, -3f)
            }
        }
    }
}
