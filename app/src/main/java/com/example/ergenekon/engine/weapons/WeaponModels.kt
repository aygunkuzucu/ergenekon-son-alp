package com.example.ergenekon.engine.weapons

/**
 * Unique IDs for the five base legendary weapons inspired by ancient Turkic mythology.
 */
enum class WeaponId {
    GOK_KILICI,      // Orbiting sky blades (turquoise & gold)
    ATES_OKU,        // Auto-aimed fire arrows (orange & red)
    SIMSEK_MIZRAGI,  // Chaining sky lightning strikes (blue & white)
    RUH_ZINCIRI,     // Spectral underworld chains with slow (violet)
    DEMIR_BALTA,     // Heavy spinning mountain axe AoE (steel & gold-orange)
}

/**
 * Unique IDs for the five evolved legendary weapons.
 */
enum class EvolvedWeaponId {
    TENGRININ_GAZABI,
    BOZKURTUN_ALEVI,
    YILDIRIM_FIRTINASI,
    ERLIKIN_PRANGASI,
    DAG_PARCALAYAN,
}

/**
 * Unique IDs for the five passive items required for weapon evolutions.
 */
enum class PassiveItemId {
    GOK_TASI,       // Boosts Gök Kılıcı damage -> evolves to Tengri'nin Gazabı
    KARTAL_TUYU,    // Boosts projectile speed & attack frequency -> Bozkurt'un Alevi
    YILDIRIM_MUHRU, // Boosts lightning chain range & damage -> Yıldırım Fırtınası
    RUH_MUSKASI,    // Boosts spectral effects & duration -> Erlik'in Prangası
    DEMIR_BILEZIK,  // Boosts heavy weapon damage & area -> Dağ Parçalayan
}

/**
 * Exact stats for a single level of a weapon (levels 1..8, or evolved tier).
 */
data class WeaponLevelStats(
    val damage: Float,
    val cooldown: Float,
    val range: Float,
    val projectileSpeed: Float = 0f,
    val count: Int = 1,            // Orbit blades, arrows, chain targets, chains, or axes
    val areaRadius: Float = 0f,    // Splash / shockwave / chain aura radius
    val slowStrength: Float = 0f,  // 0..0.75 movement speed reduction
    val effectDuration: Float = 0f,// Slow or burn duration in seconds
    val upgradeNote: String = "",
)

data class EvolutionDefinition(
    val evolvedId: EvolvedWeaponId,
    val baseWeaponId: WeaponId,
    val requiredPassiveId: PassiveItemId,
    val displayName: String,
    val description: String,
    val evolvedStats: WeaponLevelStats,
    val accentHex: Long,
)

data class WeaponDefinition(
    val id: WeaponId,
    val displayName: String,
    val description: String,
    val maxLevel: Int = 8,
    val accentHex: Long,
    val progression: List<WeaponLevelStats>, // Exactly maxLevel (8) entries
    val evolution: EvolutionDefinition,
)

data class PassiveItemDefinition(
    val id: PassiveItemId,
    val displayName: String,
    val description: String,
    val maxLevel: Int = 5,
    val bonusLabelPerLevel: String,
    val pairedWeaponId: WeaponId,
    val accentHex: Long,
)

/**
 * Mutable runtime slot for a weapon owned by Alp.
 */
class WeaponSlot(
    val definition: WeaponDefinition,
    var level: Int = 1,
    var isEvolved: Boolean = false,
) {
    var cooldownTimer: Float = 0.35f
    var orbitAngle: Float = 0f
    var secondaryTimer: Float = 2.6f // Used for periodic evolved shockwave / soul-burn pulses
    var hitCounter: Int = 0
    val orbitHitCooldowns: HashMap<Int, Float> = HashMap(32)

    val maxLevel: Int get() = definition.maxLevel
    val canUpgrade: Boolean get() = !isEvolved && level < maxLevel
    val currentStats: WeaponLevelStats
        get() = if (isEvolved) {
            definition.evolution.evolvedStats
        } else {
            definition.progression[(level - 1).coerceIn(0, definition.progression.lastIndex)]
        }

    val displayName: String
        get() = if (isEvolved) definition.evolution.displayName else definition.displayName

    val description: String
        get() = if (isEvolved) definition.evolution.description else definition.description

    val accentHex: Long
        get() = if (isEvolved) definition.evolution.accentHex else definition.accentHex

    fun upgrade() {
        if (canUpgrade) {
            level++
        }
    }

    fun evolve() {
        level = maxLevel
        isEvolved = true
        cooldownTimer = 0.1f
        secondaryTimer = 1.4f
        orbitHitCooldowns.clear()
    }

    fun resetTimers() {
        cooldownTimer = 0.25f
        orbitAngle = 0f
        secondaryTimer = 2.6f
        hitCounter = 0
        orbitHitCooldowns.clear()
    }
}

/**
 * Data-driven catalog for all 5 base weapons, unique 8-level progressions,
 * 5 passive items (5 levels each), and 5 evolutions.
 */
object WeaponCatalog {

    val weapons: List<WeaponDefinition> = listOf(
        // 1. GÖK KILICI -> TENGRİ'NİN GAZABI
        WeaponDefinition(
            id = WeaponId.GOK_KILICI,
            displayName = "GÖK KILICI",
            description = "Orbiting turquoise sky blades slice every foe around Alp.",
            maxLevel = 8,
            accentHex = 0xFF22D3EE,
            progression = listOf(
                WeaponLevelStats(damage = 16f, cooldown = 0.45f, range = 92f, projectileSpeed = 2.4f, count = 2, upgradeNote = "2 orbiting blades"),
                WeaponLevelStats(damage = 22f, cooldown = 0.42f, range = 96f, projectileSpeed = 2.5f, count = 2, upgradeNote = "+6 DMG"),
                WeaponLevelStats(damage = 24f, cooldown = 0.36f, range = 100f, projectileSpeed = 2.95f, count = 2, upgradeNote = "Faster orbit"),
                WeaponLevelStats(damage = 26f, cooldown = 0.35f, range = 104f, projectileSpeed = 3.0f, count = 3, upgradeNote = "+1 sky blade"),
                WeaponLevelStats(damage = 30f, cooldown = 0.34f, range = 122f, projectileSpeed = 3.15f, count = 3, upgradeNote = "+18 orbit reach"),
                WeaponLevelStats(damage = 36f, cooldown = 0.31f, range = 126f, projectileSpeed = 3.35f, count = 4, upgradeNote = "+1 blade & trail"),
                WeaponLevelStats(damage = 44f, cooldown = 0.27f, range = 132f, projectileSpeed = 3.6f, count = 4, upgradeNote = "+8 DMG & speed"),
                WeaponLevelStats(damage = 54f, cooldown = 0.24f, range = 140f, projectileSpeed = 3.85f, count = 5, upgradeNote = "Max: 5 blades"),
            ),
            evolution = EvolutionDefinition(
                evolvedId = EvolvedWeaponId.TENGRININ_GAZABI,
                baseWeaponId = WeaponId.GOK_KILICI,
                requiredPassiveId = PassiveItemId.GOK_TASI,
                displayName = "TENGRİ'NİN GAZABI",
                description = "Six golden-turquoise sky blades unleash periodic energy shockwaves.",
                evolvedStats = WeaponLevelStats(
                    damage = 86f,
                    cooldown = 0.19f,
                    range = 168f,
                    projectileSpeed = 4.6f,
                    count = 6,
                    areaRadius = 215f,
                ),
                accentHex = 0xFFF2C94C,
            ),
        ),

        // 2. ATEŞ OKU -> BOZKURT'UN ALEVİ
        WeaponDefinition(
            id = WeaponId.ATES_OKU,
            displayName = "ATEŞ OKU",
            description = "Auto-targets the nearest foe with blazing steppe arrows.",
            maxLevel = 8,
            accentHex = 0xFFF97316,
            progression = listOf(
                WeaponLevelStats(damage = 22f, cooldown = 1.05f, range = 420f, projectileSpeed = 440f, count = 1, upgradeNote = "1 fire arrow"),
                WeaponLevelStats(damage = 30f, cooldown = 1.00f, range = 435f, projectileSpeed = 470f, count = 1, upgradeNote = "+8 DMG"),
                WeaponLevelStats(damage = 32f, cooldown = 0.84f, range = 450f, projectileSpeed = 520f, count = 1, upgradeNote = "Faster volley"),
                WeaponLevelStats(damage = 34f, cooldown = 0.82f, range = 465f, projectileSpeed = 540f, count = 2, upgradeNote = "+1 fire arrow"),
                WeaponLevelStats(damage = 38f, cooldown = 0.78f, range = 520f, projectileSpeed = 580f, count = 2, upgradeNote = "+55 arrow range"),
                WeaponLevelStats(damage = 44f, cooldown = 0.72f, range = 540f, projectileSpeed = 610f, count = 2, effectDuration = 1.4f, upgradeNote = "Scorching tip"),
                WeaponLevelStats(damage = 52f, cooldown = 0.62f, range = 560f, projectileSpeed = 640f, count = 3, effectDuration = 1.6f, upgradeNote = "3 arrows & haste"),
                WeaponLevelStats(damage = 64f, cooldown = 0.56f, range = 580f, projectileSpeed = 680f, count = 4, effectDuration = 1.8f, upgradeNote = "Max: 4 arrows"),
            ),
            evolution = EvolutionDefinition(
                evolvedId = EvolvedWeaponId.BOZKURTUN_ALEVI,
                baseWeaponId = WeaponId.ATES_OKU,
                requiredPassiveId = PassiveItemId.KARTAL_TUYU,
                displayName = "BOZKURT'UN ALEVİ",
                description = "Volley of piercing flame arrows that ignite hordes with wolf-fire.",
                evolvedStats = WeaponLevelStats(
                    damage = 96f,
                    cooldown = 0.44f,
                    range = 640f,
                    projectileSpeed = 760f,
                    count = 5,
                    effectDuration = 2.8f,
                ),
                accentHex = 0xFFEF4444,
            ),
        ),

        // 3. ŞİMŞEK MIZRAĞI -> YILDIRIM FIRTINASI
        WeaponDefinition(
            id = WeaponId.SIMSEK_MIZRAGI,
            displayName = "ŞİMŞEK MIZRAĞI",
            description = "Calls sky lightning that chains across nearby enemies once each.",
            maxLevel = 8,
            accentHex = 0xFF60A5FA,
            progression = listOf(
                WeaponLevelStats(damage = 28f, cooldown = 1.75f, range = 360f, count = 2, areaRadius = 125f, upgradeNote = "Chains to 2"),
                WeaponLevelStats(damage = 38f, cooldown = 1.70f, range = 370f, count = 2, areaRadius = 135f, upgradeNote = "+10 DMG"),
                WeaponLevelStats(damage = 42f, cooldown = 1.45f, range = 385f, count = 2, areaRadius = 145f, upgradeNote = "Shorter cooldown"),
                WeaponLevelStats(damage = 45f, cooldown = 1.40f, range = 400f, count = 3, areaRadius = 155f, upgradeNote = "+1 chain target"),
                WeaponLevelStats(damage = 50f, cooldown = 1.35f, range = 450f, count = 3, areaRadius = 180f, upgradeNote = "Wider arc leap"),
                WeaponLevelStats(damage = 58f, cooldown = 1.25f, range = 465f, count = 4, areaRadius = 190f, upgradeNote = "+1 chain & surge"),
                WeaponLevelStats(damage = 70f, cooldown = 1.08f, range = 480f, count = 4, areaRadius = 205f, upgradeNote = "+12 DMG & haste"),
                WeaponLevelStats(damage = 84f, cooldown = 0.96f, range = 500f, count = 5, areaRadius = 220f, upgradeNote = "Max: 5 chains"),
            ),
            evolution = EvolutionDefinition(
                evolvedId = EvolvedWeaponId.YILDIRIM_FIRTINASI,
                baseWeaponId = WeaponId.SIMSEK_MIZRAGI,
                requiredPassiveId = PassiveItemId.YILDIRIM_MUHRU,
                displayName = "YILDIRIM FIRTINASI",
                description = "Divine blue-white tempest chaining across entire enemy swarms.",
                evolvedStats = WeaponLevelStats(
                    damage = 128f,
                    cooldown = 0.72f,
                    range = 560f,
                    count = 9,
                    areaRadius = 265f,
                ),
                accentHex = 0xFFDBEAFE,
            ),
        ),

        // 4. RUH ZİNCİRİ -> ERLİK'İN PRANGASI
        WeaponDefinition(
            id = WeaponId.RUH_ZINCIRI,
            displayName = "RUH ZİNCİRİ",
            description = "Spectral underworld chains damage and slow nearby enemies.",
            maxLevel = 8,
            accentHex = 0xFFA855F7,
            progression = listOf(
                WeaponLevelStats(damage = 18f, cooldown = 1.55f, range = 148f, count = 2, slowStrength = 0.25f, effectDuration = 1.8f, upgradeNote = "25% slow (2)"),
                WeaponLevelStats(damage = 25f, cooldown = 1.50f, range = 156f, count = 2, slowStrength = 0.28f, effectDuration = 1.9f, upgradeNote = "+7 DMG"),
                WeaponLevelStats(damage = 28f, cooldown = 1.32f, range = 164f, count = 2, slowStrength = 0.32f, effectDuration = 2.1f, upgradeNote = "Stronger chill"),
                WeaponLevelStats(damage = 30f, cooldown = 1.28f, range = 172f, count = 3, slowStrength = 0.35f, effectDuration = 2.2f, upgradeNote = "+1 chain"),
                WeaponLevelStats(damage = 34f, cooldown = 1.24f, range = 205f, count = 3, slowStrength = 0.38f, effectDuration = 2.4f, upgradeNote = "+33 chain radius"),
                WeaponLevelStats(damage = 40f, cooldown = 1.15f, range = 216f, count = 4, slowStrength = 0.44f, effectDuration = 2.8f, upgradeNote = "44% soul snare"),
                WeaponLevelStats(damage = 48f, cooldown = 1.00f, range = 228f, count = 4, slowStrength = 0.48f, effectDuration = 3.0f, upgradeNote = "+8 DMG & haste"),
                WeaponLevelStats(damage = 58f, cooldown = 0.90f, range = 242f, count = 5, slowStrength = 0.54f, effectDuration = 3.3f, upgradeNote = "Max: 5 chains"),
            ),
            evolution = EvolutionDefinition(
                evolvedId = EvolvedWeaponId.ERLIKIN_PRANGASI,
                baseWeaponId = WeaponId.RUH_ZINCIRI,
                requiredPassiveId = PassiveItemId.RUH_MUSKASI,
                displayName = "ERLİK'İN PRANGASI",
                description = "Bind whole packs with violet rune shackles that slow and wither souls.",
                evolvedStats = WeaponLevelStats(
                    damage = 84f,
                    cooldown = 0.68f,
                    range = 285f,
                    count = 7,
                    slowStrength = 0.62f,
                    effectDuration = 3.8f,
                    areaRadius = 285f,
                ),
                accentHex = 0xFFC084FC,
            ),
        ),

        // 5. DEMİR BALTA -> DAĞ PARÇALAYAN
        WeaponDefinition(
            id = WeaponId.DEMIR_BALTA,
            displayName = "DEMİR BALTA",
            description = "Hurls heavy spinning iron axes that smash groups with AoE power.",
            maxLevel = 8,
            accentHex = 0xFFD97706,
            progression = listOf(
                WeaponLevelStats(damage = 46f, cooldown = 2.05f, range = 390f, projectileSpeed = 300f, count = 1, areaRadius = 78f, upgradeNote = "Heavy AoE axe"),
                WeaponLevelStats(damage = 62f, cooldown = 1.98f, range = 400f, projectileSpeed = 310f, count = 1, areaRadius = 82f, upgradeNote = "+16 DMG"),
                WeaponLevelStats(damage = 66f, cooldown = 1.72f, range = 415f, projectileSpeed = 330f, count = 1, areaRadius = 88f, upgradeNote = "Faster throw"),
                WeaponLevelStats(damage = 70f, cooldown = 1.68f, range = 425f, projectileSpeed = 340f, count = 2, areaRadius = 92f, upgradeNote = "+1 spinning axe"),
                WeaponLevelStats(damage = 78f, cooldown = 1.62f, range = 445f, projectileSpeed = 355f, count = 2, areaRadius = 114f, upgradeNote = "+22 smash radius"),
                WeaponLevelStats(damage = 90f, cooldown = 1.48f, range = 460f, projectileSpeed = 370f, count = 2, areaRadius = 122f, upgradeNote = "Shattering blow"),
                WeaponLevelStats(damage = 108f, cooldown = 1.28f, range = 475f, projectileSpeed = 385f, count = 2, areaRadius = 130f, upgradeNote = "+18 DMG & haste"),
                WeaponLevelStats(damage = 128f, cooldown = 1.15f, range = 490f, projectileSpeed = 400f, count = 3, areaRadius = 140f, upgradeNote = "Max: 3 axes"),
            ),
            evolution = EvolutionDefinition(
                evolvedId = EvolvedWeaponId.DAG_PARCALAYAN,
                baseWeaponId = WeaponId.DEMIR_BALTA,
                requiredPassiveId = PassiveItemId.DEMIR_BILEZIK,
                displayName = "DAĞ PARÇALAYAN",
                description = "Cataclysmic mountain-breaker slams trigger golden shockwaves & knockback.",
                evolvedStats = WeaponLevelStats(
                    damage = 185f,
                    cooldown = 0.96f,
                    range = 520f,
                    projectileSpeed = 420f,
                    count = 3,
                    areaRadius = 195f,
                ),
                accentHex = 0xFFF59E0B,
            ),
        ),
    )

    val passives: List<PassiveItemDefinition> = listOf(
        PassiveItemDefinition(
            id = PassiveItemId.GOK_TASI,
            displayName = "GÖK TAŞI",
            description = "Amplifies Gök Kılıcı sky blade damage.",
            maxLevel = 5,
            bonusLabelPerLevel = "+14% SKY DMG",
            pairedWeaponId = WeaponId.GOK_KILICI,
            accentHex = 0xFF22D3EE,
        ),
        PassiveItemDefinition(
            id = PassiveItemId.KARTAL_TUYU,
            displayName = "KARTAL TÜYÜ",
            description = "Boosts projectile speed and attack frequency.",
            maxLevel = 5,
            bonusLabelPerLevel = "+10% SPD/ASPD",
            pairedWeaponId = WeaponId.ATES_OKU,
            accentHex = 0xFFF97316,
        ),
        PassiveItemDefinition(
            id = PassiveItemId.YILDIRIM_MUHRU,
            displayName = "YILDIRIM MÜHRÜ",
            description = "Extends lightning chain range and damage.",
            maxLevel = 5,
            bonusLabelPerLevel = "+12% ARC DMG/RNG",
            pairedWeaponId = WeaponId.SIMSEK_MIZRAGI,
            accentHex = 0xFF60A5FA,
        ),
        PassiveItemDefinition(
            id = PassiveItemId.RUH_MUSKASI,
            displayName = "RUH MUSKASI",
            description = "Strengthens spectral chains and slow duration.",
            maxLevel = 5,
            bonusLabelPerLevel = "+16% SOUL EFF",
            pairedWeaponId = WeaponId.RUH_ZINCIRI,
            accentHex = 0xFFA855F7,
        ),
        PassiveItemDefinition(
            id = PassiveItemId.DEMIR_BILEZIK,
            displayName = "DEMİR BİLEZİK",
            description = "Increases heavy weapon damage and impact area.",
            maxLevel = 5,
            bonusLabelPerLevel = "+12% HEAVY/AREA",
            pairedWeaponId = WeaponId.DEMIR_BALTA,
            accentHex = 0xFFD97706,
        ),
    )

    private val weaponById = weapons.associateBy { it.id }
    private val passiveById = passives.associateBy { it.id }

    fun getWeapon(id: WeaponId): WeaponDefinition = weaponById.getValue(id)
    fun getPassive(id: PassiveItemId): PassiveItemDefinition = passiveById.getValue(id)
}
