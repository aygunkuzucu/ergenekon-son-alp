package com.example.ergenekon

import com.example.ergenekon.audio.SoundPlayer

class RecordingSoundPlayer : SoundPlayer {
    override var isEnabled: Boolean = true
    override var isMusicEnabled: Boolean = true
    var slashes = 0
    var hits = 0
    var critHits = 0
    var kills = 0
    var xpPickups = 0
    var hurts = 0
    var levelUps = 0
    var buttons = 0
    var arrowLaunches = 0
    var arrowImpacts = 0
    var lightnings = 0
    var spectralChains = 0
    var axeImpacts = 0
    var chestOpens = 0
    var evolutions = 0
    var comboMilestones = 0
    var lastComboTier = 0
    var bossHorns = 0
    var bossChargeWarns = 0
    var bossChargeImpacts = 0
    var bossShockwaves = 0
    var bossPounces = 0
    var bossPhaseShifts = 0
    var bossDefeats = 0
    var stageClears = 0
    var inBattleMusic = false

    override fun playSlash() { slashes++ }
    override fun playHit() { hits++ }
    override fun playCritHit() { critHits++ }
    override fun playKill() { kills++ }
    override fun playXp() { xpPickups++ }
    override fun playHurt() { hurts++ }
    override fun playLevelUp() { levelUps++ }
    override fun playButton() { buttons++ }
    override fun playArrowLaunch() { arrowLaunches++ }
    override fun playArrowImpact() { arrowImpacts++ }
    override fun playLightning() { lightnings++ }
    override fun playSpectralChain() { spectralChains++ }
    override fun playAxeImpact() { axeImpacts++ }
    override fun playChestOpen() { chestOpens++ }
    override fun playEvolution() { evolutions++ }
    override fun playComboMilestone(tier: Int) {
        comboMilestones++
        lastComboTier = tier
    }
    override fun playBossHorn() { bossHorns++ }
    override fun playBossChargeWarn() { bossChargeWarns++ }
    override fun playBossChargeImpact() { bossChargeImpacts++ }
    override fun playBossShockwave() { bossShockwaves++ }
    override fun playBossPounce() { bossPounces++ }
    override fun playBossPhaseShift() { bossPhaseShifts++ }
    override fun playBossDefeat() { bossDefeats++ }
    override fun playStageClear() { stageClears++ }
    override fun setMusicContext(inBattle: Boolean) { inBattleMusic = inBattle }
    override fun pause() {}
    override fun resume() {}
    override fun release() {}
}
