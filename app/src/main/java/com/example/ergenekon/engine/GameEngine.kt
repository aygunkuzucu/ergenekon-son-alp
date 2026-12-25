package com.example.ergenekon.engine

import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.model.ArenaBrazier
import com.example.ergenekon.model.ArenaObelisk
import com.example.ergenekon.model.FloorRune
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.RunStatsSnapshot
import com.example.ergenekon.model.UpgradeOption
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Decoupled 2D game simulation engine for ERGENEKON – SON ALP.
 * Coordinates Player, EnemySystem, EnemySpawner, WeaponSystem, CombatSystem,
 * ExperienceSystem, Camera smoothing, Arena landmarks, and pooled visual effects.
 */
class GameEngine(
    private val soundEngine: SoundEngine,
) {
    val player = PlayerEntity()
    val enemySystem = EnemySystem()
    val enemySpawner = EnemySpawner()
    val weaponSystem = WeaponSystem()
    val combatSystem = CombatSystem()
    val experienceSystem = ExperienceSystem()

    val enemyPool = ObjectPool(GameConfig.MAX_ACTIVE_ENEMIES) { EnemyEntity() }
    val gemPool = ObjectPool(GameConfig.MAX_ACTIVE_GEMS) { XpGem() }
    val particlePool = ObjectPool(GameConfig.MAX_ACTIVE_PARTICLES) { Particle() }
    val damageTextPool = ObjectPool(GameConfig.MAX_ACTIVE_DAMAGE_TEXTS) { DamageText() }

    // Camera state smoothly tracks Alp with subtle screen shake
    var cameraX: Float = 0f
    var cameraY: Float = 0f
    var screenShake: Float = 0f
    var worldTime: Float = 0f

    // Run metrics
    var elapsedSeconds: Float = 0f
    var kills: Int = 0
    var phase: GamePhase = GamePhase.MAIN_MENU
    var pendingChoices: List<UpgradeOption> = emptyList()

    // Movement input vector (-1..1) fed by virtual joystick or hardware WASD/arrows
    var moveInputX: Float = 0f
    var moveInputY: Float = 0f

    // Deterministic ancient Turkic valley landmarks
    val braziers: List<ArenaBrazier> = buildBraziers()
    val obelisks: List<ArenaObelisk> = buildObelisks()
    val floorRunes: List<FloorRune> = buildFloorRunes()

    private var onGameOverCallback: ((timeSeconds: Int, kills: Int, level: Int) -> Unit)? = null
    private var onLevelUpCallback: ((choices: List<UpgradeOption>) -> Unit)? = null

    fun setCallbacks(
        onGameOver: (timeSeconds: Int, kills: Int, level: Int) -> Unit,
        onLevelUp: (choices: List<UpgradeOption>) -> Unit,
    ) {
        onGameOverCallback = onGameOver
        onLevelUpCallback = onLevelUp
    }

    fun startNewRun() {
        player.reset()
        enemySpawner.reset()
        weaponSystem.reset()
        experienceSystem.reset()
        enemyPool.releaseAll()
        gemPool.releaseAll()
        particlePool.releaseAll()
        damageTextPool.releaseAll()

        cameraX = 0f
        cameraY = 0f
        screenShake = 0f
        elapsedSeconds = 0f
        kills = 0
        moveInputX = 0f
        moveInputY = 0f
        pendingChoices = emptyList()
        phase = GamePhase.PLAYING
    }

    fun returnToMenu() {
        enemyPool.releaseAll()
        gemPool.releaseAll()
        particlePool.releaseAll()
        damageTextPool.releaseAll()
        pendingChoices = emptyList()
        moveInputX = 0f
        moveInputY = 0f
        phase = GamePhase.MAIN_MENU
    }

    fun pause() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun selectUpgrade(option: UpgradeOption) {
        if (phase != GamePhase.LEVEL_UP) return
        experienceSystem.applyUpgrade(option, player, weaponSystem)
        soundEngine.playButton()
        if (experienceSystem.pendingLevelUps > 0) {
            experienceSystem.pendingLevelUps--
            pendingChoices = experienceSystem.rollUpgradeChoices(player, weaponSystem)
            onLevelUpCallback?.invoke(pendingChoices)
        } else {
            pendingChoices = emptyList()
            phase = GamePhase.PLAYING
        }
    }

    /**
     * Advances the entire simulation by deltaTime (clamped to prevent huge tunneling jumps).
     */
    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, GameConfig.MAX_DELTA_SECONDS)
        worldTime += dt

        if (phase != GamePhase.PLAYING) {
            // Subtle idle camera drift on main menu
            if (phase == GamePhase.MAIN_MENU) {
                cameraX = sin(worldTime * 0.25f) * 32f
                cameraY = cos(worldTime * 0.2f) * 20f
            }
            return
        }

        elapsedSeconds += dt

        // 1. Update player movement & bounds
        player.update(dt, moveInputX, moveInputY)

        // 2. Spawn continuous waves around player (outside safe exclusion zone)
        enemySpawner.update(dt, elapsedSeconds, player.x, player.y, enemyPool)

        // 3. Update enemy chase AI
        enemySystem.update(dt, enemyPool.active, player.x, player.y)

        // 4. Update automatic sword slash weapon
        weaponSystem.update(dt, player, enemyPool.active) {
            soundEngine.playSlash()
        }

        // 5. Resolve combat hits, enemy deaths, XP drops, and contact damage
        val killsDelta = combatSystem.resolve(
            player = player,
            slashes = weaponSystem.activeSlashes,
            enemyPool = enemyPool,
            gemPool = gemPool,
            particlePool = particlePool,
            damageTextPool = damageTextPool,
            experienceSystem = experienceSystem,
            callbacks = CombatSystem.CombatCallbacks(
                onEnemyHit = { soundEngine.playHit() },
                onEnemyKilled = { soundEngine.playKill() },
                onPlayerHurt = { soundEngine.playHurt() },
                onScreenShake = { amount -> screenShake = maxOf(screenShake, amount) },
            ),
        )
        kills += killsDelta

        // 6. Update XP gems magnetic pull & collection
        experienceSystem.updateGems(dt, player, gemPool) {
            soundEngine.playXp()
        }

        // 7. Update pooled visual effects
        EffectsHelper.updateParticles(dt, particlePool)
        EffectsHelper.updateDamageTexts(dt, damageTextPool)

        // 8. Smoothly follow player with camera + decay shake
        val lerp = (1f - kotlin.math.exp(-GameConfig.CAMERA_LERP_SPEED * dt)).coerceIn(0f, 1f)
        cameraX += (player.x - cameraX) * lerp
        cameraY += (player.y - cameraY) * lerp
        if (screenShake > 0f) {
            screenShake = (screenShake - dt * 26f).coerceAtLeast(0f)
        }

        // 9. Check Game Over
        if (!player.isAlive()) {
            phase = GamePhase.GAME_OVER
            onGameOverCallback?.invoke(
                elapsedSeconds.toInt(),
                kills,
                experienceSystem.level,
            )
            return
        }

        // 10. Check Level Up (pause game and show 3 choices)
        if (experienceSystem.pendingLevelUps > 0) {
            experienceSystem.pendingLevelUps--
            pendingChoices = experienceSystem.rollUpgradeChoices(player, weaponSystem)
            phase = GamePhase.LEVEL_UP
            soundEngine.playLevelUp()
            onLevelUpCallback?.invoke(pendingChoices)
        }
    }

    fun buildRunStats(): RunStatsSnapshot = RunStatsSnapshot(
        damageLevel = player.damageRank,
        speedLevel = player.speedRank,
        attackSpeedLevel = player.attackSpeedRank,
        currentDamage = weaponSystem.baseDamage.toInt(),
        currentMoveSpeed = player.moveSpeed.toInt(),
        currentAttacksPerSec = if (weaponSystem.cooldown > 0f) 1f / weaponSystem.cooldown else 1f,
    )

    private fun buildBraziers(): List<ArenaBrazier> {
        val list = ArrayList<ArenaBrazier>()
        val ringR = 390f
        for (i in 0 until GameConfig.BRAZIER_RING_COUNT) {
            val angle = (i.toFloat() / GameConfig.BRAZIER_RING_COUNT) * (2f * PI.toFloat())
            list.add(
                ArenaBrazier(
                    x = cos(angle) * ringR,
                    y = sin(angle) * ringR,
                    flickerOffset = i * 1.17f,
                )
            )
        }
        // Outer sanctuary braziers
        val outerR = 840f
        for (i in 0 until 8) {
            val angle = (i.toFloat() / 8f) * (2f * PI.toFloat()) + 0.39f
            list.add(
                ArenaBrazier(
                    x = cos(angle) * outerR,
                    y = sin(angle) * outerR,
                    flickerOffset = i * 0.91f + 2f,
                )
            )
        }
        return list
    }

    private fun buildObelisks(): List<ArenaObelisk> {
        val list = ArrayList<ArenaObelisk>()
        val r = 640f
        for (i in 0 until GameConfig.OBELISK_COUNT) {
            val angle = (i.toFloat() / GameConfig.OBELISK_COUNT) * (2f * PI.toFloat()) + 0.2f
            list.add(
                ArenaObelisk(
                    x = cos(angle) * r,
                    y = sin(angle) * r,
                    variant = i % 3,
                )
            )
        }
        return list
    }

    private fun buildFloorRunes(): List<FloorRune> {
        val list = ArrayList<FloorRune>()
        var idx = 0
        for (gy in -3..3) {
            for (gx in -3..3) {
                if (gx == 0 && gy == 0) continue
                if ((gx + gy) % 2 != 0) continue
                list.add(
                    FloorRune(
                        x = gx * 320f,
                        y = gy * 320f,
                        symbolIndex = idx % 4,
                        scale = if (idx % 3 == 0) 1.2f else 0.9f,
                    )
                )
                idx++
            }
        }
        return list
    }
}
