package com.example.ergenekon.engine.curses

import androidx.compose.runtime.Immutable
import com.example.ergenekon.engine.PlayerEntity
import com.example.ergenekon.engine.hazards.HazardSystem
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.HazardConfig
import com.example.ergenekon.model.HazardKind
import com.example.ergenekon.model.RegionId

enum class CurseId(
    val regionId: RegionId,
    val accentHex: Long,
) {
    CURSED_GROUND(RegionId.KARA_ORMAN, 0xFF10B981),
    FROZEN_BREATH(RegionId.BUZUL_YAYLASI, 0xFF7DD3FC),
    BLOOD_WIND(RegionId.KIZIL_BOZKIR, 0xFFEF4444),
    SHADOW_CORRUPTION(RegionId.ERLIKIN_GOLGESI, 0xFFA855F7),
    // Phase 9 regional curses
    ASHEN_HEAT(RegionId.KUL_DAGLARI, 0xFFF97316),
    TOXIC_MIASMA(RegionId.UNUTULMUS_BATAKLIK, 0xFF4ADE80),
    STORM_STATIC(RegionId.GOKLERIN_TAHTI, 0xFF38BDF8),
    ERLIK_DOMINION(RegionId.ERLIKIN_TAHTI, 0xFFE11D48),
}

enum class CursePhase {
    INACTIVE,
    WARNING,
    ACTIVE,
}

@Immutable
data class RegionCurseDef(
    val id: CurseId,
    val nameEn: String,
    val nameTr: String,
    val descEn: String,
    val descTr: String,
    val warningEn: String,
    val warningTr: String,
    val accentHex: Long,
    val regenMultiplier: Float = 1f,
    val playerSpeedMultiplier: Float = 1f,
    val enemySpeedMultiplier: Float = 1f,
    val enemyDamageMultiplier: Float = 1f,
    val spawnsShadowZones: Boolean = false,
) {
    fun displayName(language: AppLanguage): String = if (language == AppLanguage.TR) nameTr else nameEn
    fun displayDesc(language: AppLanguage): String = if (language == AppLanguage.TR) descTr else descEn
    fun displayWarning(language: AppLanguage): String = if (language == AppLanguage.TR) warningTr else warningEn
}

object RegionCurseCatalog {
    val curses: List<RegionCurseDef> = listOf(
        RegionCurseDef(
            id = CurseId.CURSED_GROUND,
            nameEn = "Cursed Ground",
            nameTr = "Lanetli Toprak",
            descEn = "-45% Health Regeneration",
            descTr = "-%45 Can Yenilenmesi",
            warningEn = "CURSED GROUND RISING",
            warningTr = "LANETLİ TOPRAK YÜKSELİYOR",
            accentHex = 0xFF10B981,
            regenMultiplier = 0.55f,
        ),
        RegionCurseDef(
            id = CurseId.FROZEN_BREATH,
            nameEn = "Frozen Breath",
            nameTr = "Donmuş Nefes",
            descEn = "-14% Movement Speed",
            descTr = "-%14 Hareket Hızı",
            warningEn = "FROZEN BREATH APPROACHING",
            warningTr = "DONMUŞ NEFES YAKLAŞIYOR",
            accentHex = 0xFF7DD3FC,
            playerSpeedMultiplier = 0.86f,
        ),
        RegionCurseDef(
            id = CurseId.BLOOD_WIND,
            nameEn = "Blood Wind",
            nameTr = "Kanlı Rüzgar",
            descEn = "+14% Enemy Speed & +12% Damage",
            descTr = "Düşman +%14 Hızlı ve +%12 Hasarlı",
            warningEn = "BLOOD WIND HOWLING",
            warningTr = "KANLI RÜZGAR ULUMADA",
            accentHex = 0xFFEF4444,
            enemySpeedMultiplier = 1.14f,
            enemyDamageMultiplier = 1.12f,
        ),
        RegionCurseDef(
            id = CurseId.SHADOW_CORRUPTION,
            nameEn = "Shadow Corruption",
            nameTr = "Gölge Yozlaşması",
            descEn = "Periodic Shadow Danger Zones",
            descTr = "Aralıklı Gölge Tehlike Alanları",
            warningEn = "SHADOW CORRUPTION SPREADING",
            warningTr = "GÖLGE YOZLAŞMASI YAYILIYOR",
            accentHex = 0xFFA855F7,
            spawnsShadowZones = true,
        ),
        RegionCurseDef(
            id = CurseId.ASHEN_HEAT,
            nameEn = "Ashen Heat",
            nameTr = "Kül Sıcağı",
            descEn = "-30% Health Regen & +8% Enemy Speed",
            descTr = "-%30 Can Yenilenmesi ve +%8 Düşman Hızı",
            warningEn = "ASHEN HEAT SURGING",
            warningTr = "KÜL SICAĞI YÜKSELİYOR",
            accentHex = 0xFFF97316,
            regenMultiplier = 0.70f,
            enemySpeedMultiplier = 1.08f,
        ),
        RegionCurseDef(
            id = CurseId.TOXIC_MIASMA,
            nameEn = "Toxic Miasma",
            nameTr = "Zehirli Sis",
            descEn = "-12% Move Speed & Periodic Poison Zones",
            descTr = "-%12 Hareket Hızı ve Zehirli Alanlar",
            warningEn = "TOXIC MIASMA DESCENDING",
            warningTr = "ZEHİRLİ SİS ÇÖKÜYOR",
            accentHex = 0xFF4ADE80,
            playerSpeedMultiplier = 0.88f,
            spawnsShadowZones = true,
        ),
        RegionCurseDef(
            id = CurseId.STORM_STATIC,
            nameEn = "Storm Static",
            nameTr = "Fırtına Yükü",
            descEn = "+12% Enemy Damage & Periodic Storm Zones",
            descTr = "+%12 Düşman Hasarı ve Fırtına Alanları",
            warningEn = "STORM STATIC BUILDING",
            warningTr = "FIRTINA YÜKÜ ARTIYOR",
            accentHex = 0xFF38BDF8,
            enemyDamageMultiplier = 1.12f,
            spawnsShadowZones = true,
        ),
        RegionCurseDef(
            id = CurseId.ERLIK_DOMINION,
            nameEn = "Erlik's Dominion",
            nameTr = "Erlik'in Hükmü",
            descEn = "+10% Speed, +10% DMG & Shadow Zones",
            descTr = "+%10 Hız, +%10 Hasar ve Gölge Alanları",
            warningEn = "ERLIK'S DOMINION AWAKENS",
            warningTr = "ERLİK'İN HÜKMÜ UYANIYOR",
            accentHex = 0xFFE11D48,
            enemySpeedMultiplier = 1.10f,
            enemyDamageMultiplier = 1.10f,
            spawnsShadowZones = true,
        ),
    )

    private val byRegion = curses.associateBy { it.id.regionId }
    private val byId = curses.associateBy { it.id }

    fun forRegion(regionId: RegionId): RegionCurseDef = byRegion.getValue(regionId)
    fun get(id: CurseId): RegionCurseDef = byId.getValue(id)
}

/**
 * Optional per-region curse modifier controller driven inside GameEngine.step().
 * Guarantees a fair warning window before activation, zero unavoidable damage,
 * zero permanent stat mutations, and clean reset on restart/death/menu/stage switch.
 */
class RegionCurseSystem {
    var enabled: Boolean = false
    var activeCurse: RegionCurseDef? = null
        private set
    var phase: CursePhase = CursePhase.INACTIVE
        private set
    var warningTimer: Float = 0f
        private set
    private var shadowZoneTimer: Float = SHADOW_ZONE_INTERVAL_SEC

    val regenMultiplier: Float
        get() = if (phase == CursePhase.ACTIVE) activeCurse?.regenMultiplier ?: 1f else 1f

    val enemySpeedMultiplier: Float
        get() = if (phase == CursePhase.ACTIVE) activeCurse?.enemySpeedMultiplier ?: 1f else 1f

    val enemyDamageMultiplier: Float
        get() = if (phase == CursePhase.ACTIVE) activeCurse?.enemyDamageMultiplier ?: 1f else 1f

    fun startForRegion(regionId: RegionId, cursesEnabled: Boolean, player: PlayerEntity) {
        enabled = cursesEnabled
        player.curseSpeedMultiplier = 1f
        shadowZoneTimer = SHADOW_ZONE_INTERVAL_SEC
        if (!cursesEnabled) {
            activeCurse = null
            phase = CursePhase.INACTIVE
            warningTimer = 0f
            return
        }
        activeCurse = RegionCurseCatalog.forRegion(regionId)
        phase = CursePhase.WARNING
        warningTimer = WARNING_DURATION_SEC
    }

    fun clear(player: PlayerEntity) {
        activeCurse = null
        phase = CursePhase.INACTIVE
        warningTimer = 0f
        shadowZoneTimer = SHADOW_ZONE_INTERVAL_SEC
        player.curseSpeedMultiplier = 1f
    }

    fun update(
        dt: Float,
        player: PlayerEntity,
        hazardSystem: HazardSystem,
        stageClearPending: Boolean,
    ) {
        if (!dt.isFinite() || dt <= 0f || stageClearPending || !player.isAlive()) {
            return
        }
        val curse = activeCurse ?: run {
            player.curseSpeedMultiplier = 1f
            phase = CursePhase.INACTIVE
            return
        }

        when (phase) {
            CursePhase.INACTIVE -> {
                player.curseSpeedMultiplier = 1f
            }
            CursePhase.WARNING -> {
                // Strictly ZERO curse penalty during warning countdown
                player.curseSpeedMultiplier = 1f
                warningTimer = (warningTimer - dt).coerceAtLeast(0f)
                if (warningTimer <= 0f) {
                    phase = CursePhase.ACTIVE
                    shadowZoneTimer = SHADOW_ZONE_FIRST_DELAY_SEC
                }
            }
            CursePhase.ACTIVE -> {
                player.curseSpeedMultiplier = curse.playerSpeedMultiplier
                if (curse.spawnsShadowZones) {
                    shadowZoneTimer -= dt
                    if (shadowZoneTimer <= 0f) {
                        shadowZoneTimer = SHADOW_ZONE_INTERVAL_SEC
                        // Spawn safely offset from player with long 1.45s telegraph so damage is always avoidable
                        val offsetX = if ((player.x >= 0f)) -130f else 130f
                        val offsetY = if ((player.y >= 0f)) -110f else 110f
                        hazardSystem.spawnDirect(
                            x = player.x + offsetX,
                            y = player.y + offsetY,
                            config = SHADOW_CORRUPTION_HAZARD,
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val WARNING_DURATION_SEC = 3.5f
        const val SHADOW_ZONE_FIRST_DELAY_SEC = 2.2f
        const val SHADOW_ZONE_INTERVAL_SEC = 6.5f

        val SHADOW_CORRUPTION_HAZARD = HazardConfig(
            kind = HazardKind.SHADOW_PULSE_ZONE,
            maxActive = 2,
            spawnIntervalSec = SHADOW_ZONE_INTERVAL_SEC,
            telegraphSec = 1.45f,
            activeSec = 1.35f,
            radius = 74f,
            damage = 14f,
            slowFactor = 0.14f,
            minPlayerDist = 110f,
            maxPlayerDist = 260f,
        )
    }
}
