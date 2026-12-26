package com.example.ergenekon.config

/**
 * Central configuration for ERGENEKON – SON ALP.
 * All world coordinates are measured in virtual game pixels (px).
 */
object GameConfig {
    // Arena dimensions (large top-down valley surrounded by basalt walls)
    const val ARENA_HALF_WIDTH = 1280f
    const val ARENA_HALF_HEIGHT = 1280f
    const val ARENA_WALL_THICKNESS = 72f
    const val TILE_SIZE = 64f

    // Player (ALP) base stats
    const val PLAYER_RADIUS = 18f
    const val PLAYER_BASE_SPEED = 205f
    const val PLAYER_BASE_MAX_HP = 100f
    const val PLAYER_INVULN_DURATION = 0.65f
    const val PLAYER_PICKUP_RADIUS = 92f

    // Automatic Curved Sabre (Kilij) defaults
    const val WEAPON_BASE_DAMAGE = 26f
    const val WEAPON_BASE_COOLDOWN = 0.78f
    const val WEAPON_MIN_COOLDOWN = 0.22f
    const val WEAPON_BASE_RANGE = 112f
    const val WEAPON_ARC_RADIANS = 1.85f // ~106 degree sweeping arc
    const val WEAPON_SLASH_DURATION = 0.22f
    const val WEAPON_KNOCKBACK = 210f

    // Spawning & performance caps
    const val MAX_ACTIVE_ENEMIES = 120
    const val MAX_ACTIVE_GEMS = 160
    const val MAX_ACTIVE_PARTICLES = 180
    const val MAX_ACTIVE_DAMAGE_TEXTS = 40

    const val SPAWN_BASE_INTERVAL = 1.25f
    const val SPAWN_MIN_INTERVAL = 0.26f
    const val SPAWN_SAFE_RADIUS = 310f
    const val SPAWN_MAX_RADIUS = 520f

    // Camera smoothing
    const val CAMERA_LERP_SPEED = 8.5f
    const val CAMERA_VIRTUAL_ZOOM = 1.0f

    // Simulation safety
    const val MAX_DELTA_SECONDS = 0.05f

    // Enemy base stats
    const val KARABURA_HP = 30f
    const val KARABURA_SPEED = 118f
    const val KARABURA_DAMAGE = 9f
    const val KARABURA_RADIUS = 15f
    const val KARABURA_XP = 14

    const val ALKARISI_HP = 56f
    const val ALKARISI_SPEED = 88f
    const val ALKARISI_DAMAGE = 14f
    const val ALKARISI_RADIUS = 17f
    const val ALKARISI_XP = 24

    const val GULYABANI_HP = 150f
    const val GULYABANI_SPEED = 64f
    const val GULYABANI_DAMAGE = 22f
    const val GULYABANI_RADIUS = 24f
    const val GULYABANI_XP = 55

    // Phase 4: Region-specific enemies
    const val ROOT_STALKER_HP = 48f
    const val ROOT_STALKER_SPEED = 96f
    const val ROOT_STALKER_DAMAGE = 12f
    const val ROOT_STALKER_RADIUS = 16f
    const val ROOT_STALKER_XP = 20

    const val FROST_HOUND_HP = 62f
    const val FROST_HOUND_SPEED = 132f
    const val FROST_HOUND_DAMAGE = 15f
    const val FROST_HOUND_RADIUS = 16f
    const val FROST_HOUND_XP = 28

    const val STEPPE_RAIDER_HP = 88f
    const val STEPPE_RAIDER_SPEED = 114f
    const val STEPPE_RAIDER_DAMAGE = 18f
    const val STEPPE_RAIDER_RADIUS = 18f
    const val STEPPE_RAIDER_XP = 36

    const val SHADOW_WRAITH_HP = 108f
    const val SHADOW_WRAITH_SPEED = 120f
    const val SHADOW_WRAITH_DAMAGE = 21f
    const val SHADOW_WRAITH_RADIUS = 18f
    const val SHADOW_WRAITH_XP = 46

    // Experience progression curve
    const val XP_BASE_TO_LEVEL = 45
    const val XP_LEVEL_STEP = 28
    const val XP_LEVEL_CURVE = 1.16f

    // Landmarks generated deterministically inside the valley
    const val BRAZIER_RING_COUNT = 12
    const val OBELISK_COUNT = 8

    // Phase 2: Legendary Weapons, Elites & Treasure Chests
    const val MAX_ACTIVE_PROJECTILES = 64
    const val MAX_ACTIVE_LIGHTNING_BOLTS = 16
    const val MAX_ACTIVE_SHOCKWAVES = 16
    const val MAX_ACTIVE_SPECTRAL_CHAINS = 28
    const val MAX_ACTIVE_CHESTS = 3
    const val CHEST_INTERACT_RADIUS = 38f
    const val CHEST_DROP_CHANCE_ELITE = 0.65f
    const val CHEST_MIN_SPAWN_INTERVAL_SEC = 28f
    const val ELITE_SPAWN_INTERVAL_SEC = 34f
    const val ELITE_HP_MULTIPLIER = 3.2f
    const val ELITE_XP_MULTIPLIER = 3

    // Random map supply chests (distinct from elite evolution chests)
    const val MAX_ACTIVE_MAP_CHESTS = 5
    const val MAP_CHEST_INITIAL_COUNT = 4
    const val MAP_CHEST_SPAWN_INTERVAL_SEC = 18f
    const val MAP_CHEST_MIN_PLAYER_DIST = 180f
    const val MAP_CHEST_WALL_MARGIN = 110f

    // Multi-stage progression & Boss fight tuning
    const val BOSS_BANNER_DURATION_SEC = 2.6f
    const val BOSS_RADIUS_MULTIPLIER = 1.65f
    const val BOSS_DAMAGE_MULTIPLIER = 1.65f
    const val BOSS_XP_MULTIPLIER = 12
    const val BOSS_MAX_ESCORT_ENEMIES = 32
    const val STAGE_CLEAR_HEAL_RATIO = 0.45f
}
