package com.example.ergenekon.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.ergenekon.audio.SoundEngine
import com.example.ergenekon.config.GameConfig
import com.example.ergenekon.data.SaveRepository
import com.example.ergenekon.engine.GameEngine
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.ChestRewardSnapshot
import com.example.ergenekon.model.GamePhase
import com.example.ergenekon.model.GameUiState
import com.example.ergenekon.model.UpgradeOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Coordinates the decoupled GameEngine, SaveRepository (localStorage equivalent),
 * reusable SoundEngine, and publishes lightweight immutable HUD snapshots to Jetpack Compose.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val saveRepository = SaveRepository(application.applicationContext)
    private val initialRecord = saveRepository.loadRecord()
    private val soundEngine = SoundEngine(initialRecord.soundEnabled)

    val engine: GameEngine = GameEngine(soundEngine)

    private val _uiState = MutableStateFlow(
        GameUiState(
            phase = GamePhase.MAIN_MENU,
            saveRecord = initialRecord,
            soundEnabled = initialRecord.soundEnabled,
            language = initialRecord.language,
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var hudSyncAccumulator = 0f

    init {
        engine.setCallbacks(
            onGameOver = { timeSec, kills, level ->
                val outcome = saveRepository.saveRunResult(timeSec, kills, level)
                _uiState.update { state ->
                    state.copy(
                        phase = GamePhase.GAME_OVER,
                        saveRecord = outcome.record,
                        isNewBestTime = outcome.isNewBestTime,
                        isNewBestKills = outcome.isNewBestKills,
                        hp = 0f,
                        elapsedSeconds = timeSec.toFloat(),
                        kills = kills,
                        level = level,
                        runStats = engine.buildRunStats(),
                    )
                }
            },
            onLevelUp = { choices ->
                hudSyncAccumulator = 0f
                syncHudNow(overrideChoices = choices)
            },
            onChestReward = { reward ->
                hudSyncAccumulator = 0f
                syncHudNow(overrideChestReward = reward)
            },
        )
    }

    fun startGame() {
        soundEngine.playButton()
        hudSyncAccumulator = 0f
        engine.startNewRun()
        _uiState.update {
            it.copy(
                phase = GamePhase.PLAYING,
                isNewBestTime = false,
                isNewBestKills = false,
                upgradeChoices = emptyList(),
                chestReward = null,
            )
        }
        syncHudNow()
    }

    fun pauseGame() {
        if (engine.phase == GamePhase.PLAYING) {
            soundEngine.playButton()
            hudSyncAccumulator = 0f
            engine.pause()
            syncHudNow()
        }
    }

    fun resumeGame() {
        if (engine.phase == GamePhase.PAUSED) {
            soundEngine.playButton()
            hudSyncAccumulator = 0f
            engine.resume()
            syncHudNow()
        }
    }

    fun returnToMenu() {
        soundEngine.playButton()
        hudSyncAccumulator = 0f
        engine.returnToMenu()
        syncHudNow()
    }

    fun selectUpgrade(option: UpgradeOption) {
        hudSyncAccumulator = 0f
        engine.selectUpgrade(option)
        syncHudNow()
    }

    fun dismissChestReward() {
        hudSyncAccumulator = 0f
        engine.dismissChestReward()
        syncHudNow()
    }

    fun toggleSound() {
        val next = !soundEngine.isEnabled
        soundEngine.isEnabled = next
        saveRepository.setSoundEnabled(next)
        if (next) soundEngine.playButton()
        _uiState.update {
            it.copy(
                soundEnabled = next,
                saveRecord = it.saveRecord.copy(soundEnabled = next),
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        if (_uiState.value.language == language) return
        soundEngine.playButton()
        saveRepository.setLanguage(language)
        _uiState.update {
            it.copy(
                language = language,
                saveRecord = it.saveRecord.copy(language = language),
            )
        }
    }

    fun onHostPause() {
        soundEngine.pause()
        if (engine.phase == GamePhase.PLAYING) {
            hudSyncAccumulator = 0f
            engine.pause()
            syncHudNow()
        }
    }

    fun onHostResume() {
        soundEngine.resume()
        hudSyncAccumulator = 0f
    }

    fun setMovementInput(x: Float, y: Float) {
        engine.moveInputX = if (x.isFinite()) x else 0f
        engine.moveInputY = if (y.isFinite()) y else 0f
    }

    /**
     * Advances the simulation frame with clamped delta time and throttles Compose HUD
     * state updates to ~15 Hz for smooth 60 fps rendering without unnecessary recompositions.
     */
    fun onFrame(rawDt: Float) {
        if (!rawDt.isFinite() || rawDt <= 0f) return
        val dt = rawDt.coerceAtMost(GameConfig.MAX_DELTA_SECONDS)
        engine.step(dt)
        if (engine.phase == GamePhase.PLAYING) {
            hudSyncAccumulator += dt
            if (hudSyncAccumulator >= HUD_SYNC_INTERVAL_SEC) {
                hudSyncAccumulator = 0f
                syncHudNow()
            }
        }
    }

    fun syncHudNow(
        overrideChoices: List<UpgradeOption>? = null,
        overrideChestReward: ChestRewardSnapshot? = null,
    ) {
        _uiState.update { state ->
            state.copy(
                phase = engine.phase,
                hp = engine.player.hp,
                maxHp = engine.player.maxHp,
                xp = engine.experienceSystem.currentXp,
                xpToNextLevel = engine.experienceSystem.xpToNextLevel,
                level = engine.experienceSystem.level,
                elapsedSeconds = engine.elapsedSeconds,
                kills = engine.kills,
                wave = engine.enemySpawner.currentWave(engine.elapsedSeconds),
                activeEnemies = engine.enemyPool.activeCount,
                upgradeChoices = overrideChoices ?: engine.pendingChoices,
                weapons = engine.weaponManager.buildWeaponBadges(),
                passives = engine.weaponManager.passives.buildBadges(),
                chestReward = overrideChestReward ?: engine.pendingChestReward,
                runStats = engine.buildRunStats(),
            )
        }
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }

    companion object {
        private const val HUD_SYNC_INTERVAL_SEC = 0.066f
    }
}
