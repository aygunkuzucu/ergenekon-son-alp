package com.example.ergenekon.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.ChestRewardSnapshot
import com.example.ergenekon.model.EnemyType
import com.example.ergenekon.model.GearRarity
import com.example.ergenekon.model.GearSlot
import com.example.ergenekon.model.UpgradeOption
import com.example.ergenekon.model.UpgradeType

/**
 * Type-safe localization strings for ERGENEKON – SON ALP (Türkçe & English).
 * Kept in UI layer so simulation engine contracts and existing unit tests stay unchanged.
 */
data class GameStrings(
    val language: AppLanguage,
    // Main Menu
    val menuTagline: String,
    val playButton: String,
    val warriorHeader: String,
    val controlsHint: String,
    val bestPrefix: String,
    val killsSuffix: String,
    val languageLabel: String,
    val cdMenuHero: String,
    val cdSoundToggle: String,
    val cdMusicToggle: String,
    val sfxLabel: String,
    val musicLabel: String,
    val comboLabel: String,
    val maxComboStat: String,
    val comboTier1: String,
    val comboTier2: String,
    val comboTier3: String,
    val comboTier4: String,
    val cdPause: String,
    // Meta: Gear & Bestiary
    val gearButton: String,
    val bestiaryButton: String,
    val heroGearTitle: String,
    val bestiaryTitle: String,
    val bestiarySubtitle: String,
    val slotWeapon: String,
    val slotArmor: String,
    val slotTalisman: String,
    val emptySlot: String,
    val equippedLabel: String,
    val equipAction: String,
    val unequipAction: String,
    val ownedCountFormat: String,
    val totalBonusesLabel: String,
    val noBonusesLabel: String,
    val inventoryHeader: String,
    val tapSlotHint: String,
    val closeButton: String,
    val stageDropsTitle: String,
    val bestiaryUndiscovered: String,
    val bestiarySlainFormat: String,
    val bestiaryTotalFormat: String,
    val bestiaryEliteTitle: String,
    val bestiaryEliteLore: String,
    val karaburaLore: String,
    val alkarisiLore: String,
    val gulyabaniLore: String,
    val rarityCommon: String,
    val rarityRare: String,
    val rarityEpic: String,
    val rarityLegendary: String,
    val cdClose: String,
    val cdHeroSprite: String,
    // HUD
    val levelPrefix: String,
    val xpSuffix: String,
    val wavePrefix: String,
    val evolvedTag: String,
    // Level Up
    val levelReachedFormat: String, // e.g. "SEVİYE %d" / "LEVEL %d REACHED"
    val levelUpTitle: String,
    val levelUpHint: String,
    val newBadge: String,
    val newWeaponDelta: String,
    val recommendedBadge: String,
    val sameSkillLevelUpBadge: String,
    // Chest Reward / Evolution
    val chestRewardBadge: String,
    val evolutionAwakenedBadge: String,
    val legendaryEvolutionLabel: String,
    val chestRelicTitle: String,
    val claimRewardButton: String,
    val chestUpgradedSubtitle: String,
    val chestXpSubtitleFormat: String,
    val mapChestOpenedTitle: String,
    val mapChestNewItemTag: String,
    val mapChestEquippedTag: String,
    val gearUpgradeTag: String,
    val gearUpgradeDeltaFormat: String,
    val stageLabelFormat: String,
    val bossIncomingBanner: String,
    val bossPhaseBadgeFormat: String,
    val bossPhase1Name: String,
    val bossPhase2Name: String,
    val bossPhase3Name: String,
    val bossVulnerableTag: String,
    val bossPhaseShiftFormat: String,
    val stageClearTitle: String,
    val stageClearSubtitleFormat: String,
    val stageClearFinalSubtitle: String,
    val stageClearFirstClearBanner: String,
    val stageClearReplayNote: String,
    val stageItemsSavedLabel: String,
    val nextStageButton: String,
    val stageUncommittedHint: String,
    // Region Select & Phase 4 Boss HUD
    val regionsButton: String,
    val regionsTitle: String,
    val regionsSubtitle: String,
    val regionLockedLabel: String,
    val regionUnlockedLabel: String,
    val regionCompletedLabel: String,
    val regionEnterButton: String,
    val regionRequiresFormat: String,
    val regionFirstClearLabel: String,
    val regionRewardClaimedLabel: String,
    val regionGoldFormat: String,
    val regionDifficultyLabel: String,
    val regionAllClearedButton: String,
    val bossShieldLabel: String,
    val bossBurrowedTag: String,
    val bossEchoesFormat: String,
    val bossInvulnerableTag: String,
    val rootStalkerLore: String,
    val frostHoundLore: String,
    val steppeRaiderLore: String,
    val shadowWraithLore: String,
    val ashStalkerLore: String,
    val magmaBruteLore: String,
    val emberWraithLore: String,
    val mireLurkerLore: String,
    val bogStalkerLore: String,
    val plagueWraithLore: String,
    val stormSentinelLore: String,
    val skyRaiderLore: String,
    val thunderSpiritLore: String,
    val abyssGuardLore: String,
    val soulDevourerLore: String,
    val erliksChosenLore: String,
    // Endgame Victory
    val campaignVictoryTitle: String,
    val campaignVictorySubtitle: String,
    val replayFinalRegionButton: String,
    val hallOfAncestorsButton: String,
    val endgameTag: String,
    val statBossesDefeated: String,
    val statTotalSlain: String,
    val statEvolutions: String,
    val statRelicsFound: String,
    val statAncestralLevel: String,
    // Pause
    val pausedTitle: String,
    val resumeButton: String,
    val restartButton: String,
    val mainMenuButton: String,
    val statDamage: String,
    val statSpeed: String,
    val statAttackSpeed: String,
    val statTime: String,
    // Game Over
    val gameOverTitle: String,
    val newRecordSaved: String,
    val statSurvived: String,
    val statBest: String,
    val statSlain: String,
    val statBestKills: String,
    val statLevel: String,
    val statHighestLevel: String,
    // Phase 12: Ancestors' Trials & Endless Survival
    val trialsButton: String,
    val trialsTitle: String,
    val trialsSubtitle: String,
    val trialEnterButton: String,
    val trialClearedBadge: String,
    val trialFirstRewardFormat: String,
    val trialReplayRewardFormat: String,
    val trialBestTimeFormat: String,
    val trialVictoryTitle: String,
    val trialFailedTitle: String,
    val trialNoRewardOnFail: String,
    val trialNewBestTime: String,
    val trialBossReadyTag: String,
    val endlessButton: String,
    val endlessTitle: String,
    val endlessSubtitle: String,
    val endlessLockedTag: String,
    val endlessUnlockReq: String,
    val endlessEnterButton: String,
    val endlessWaveLabelFormat: String,
    val endlessScaleLabelFormat: String,
    val endlessEliteWarning: String,
    val endlessBossMilestone: String,
    val endlessRecoveryPulse: String,
    val endlessSummaryTitle: String,
    val endlessMilestonesTitle: String,
    val endlessBestWaveLabel: String,
    val endlessBestBossesLabel: String,
    val endlessRunsLabel: String,
    val endlessRewardCappedNote: String,
    val endlessNextBossFormat: String,
    // Phase 13: Playable Hero Classes & Mastery
    val menuClassesButton: String,
    val classSelectTitle: String,
    val classSelectTabClasses: String,
    val classSelectTabMastery: String,
    val classSelectEquipped: String,
    val classSelectEquip: String,
    val classSelectLocked: String,
    val classSkillLabel: String,
    val classPassiveLabel: String,
    val classStatHp: String,
    val classStatArmor: String,
    val classStatDamage: String,
    val classStatSpeed: String,
    val classMasteryLevelFormat: String,
    val classMasteryMax: String,
    val classMasteryXpGainFormat: String,
    val classMasteryLockedLevelFormat: String,
    val classSkillReady: String,
    val classBestVictoriesLabel: String,
    val classBestWaveLabel: String,
    val classBestElitesLabel: String,
    val classBestTrialsLabel: String,
    val classUnlockHintWarrior: String,
    val classUnlockHintArcher: String,
    val classUnlockHintShaman: String,
    val classUnlockHintBerserker: String,
    val classSelectTabTrials: String,
    val legendaryModHeader: String,
    val legendaryModNone: String,
    val classRelicHeader: String,
    val classRelicUnlocked: String,
    val classRelicLockedProgressFormat: String,
    val masteryTrialClearedBadge: String,
    val masteryTrialRewardFormat: String,
    val masteryTrialRewardClaimed: String,
    val masteryTrialBestTimeFormat: String,
    val masteryTrialBestTimeSecFormat: String,
    val masteryTrialActiveModFormat: String,
    val masteryTrialStartButton: String,
    val masteryTrialVictoryTitle: String,
    val masteryTrialFailedTitle: String,
    val masteryTrialUnlockRelicBanner: String,
    val masteryTrialObjectiveProgressFormat: String,
    val masteryTrialTimeLimitFormat: String,
    val masteryTrialRemainingTimeFormat: String,
    val classStyleWarrior: String,
    val classStyleArcher: String,
    val classStyleShaman: String,
    val classStyleBerserker: String,
) {
    val campaignProgressFormat: String
        get() = if (language == AppLanguage.TR) "SEFER %d/%d TAMAMLANDI" else "CAMPAIGN %d/%d CLEARED"
    val campaignNextObjectiveFormat: String
        get() = if (language == AppLanguage.TR) "SIRADAKİ: %d. %s" else "NEXT: %d. %s"
    val campaignCompleteObjective: String
        get() = if (language == AppLanguage.TR) "8 BÖLGE TAMAMLANDI • SONSUZ AÇILDI" else "ALL 8 REGIONS CLEARED • ENDLESS UNLOCKED"
    val bossConfirmTitle: String
        get() = if (language == AppLanguage.TR) "BOSS YAKLAŞIYOR" else "BOSS APPROACHING"
    val bossConfirmQuestionFormat: String
        get() = if (language == AppLanguage.TR) "%s çağrılsın mı?\nBoss gelsin mi?" else "Summon %s?\nReady for the boss?"
    val bossConfirmYesButton: String
        get() = if (language == AppLanguage.TR) "Evet, Gelsin" else "Yes, Summon"
    val bossConfirmNoButton: String
        get() = if (language == AppLanguage.TR) "Hayır, Bekle" else "No, Wait"
    val bossSummonButton: String
        get() = if (language == AppLanguage.TR) "Boss Çağır" else "Summon Boss"
    val bossSummonCdFormat: String
        get() = if (language == AppLanguage.TR) "%s bossunu çağır" else "Summon %s"
    val campaignNextObjectiveTag: String
        get() = if (language == AppLanguage.TR) "HEDEF" else "NEXT"
    val summaryElites: String
        get() = if (language == AppLanguage.TR) "Elit" else "Elites"
    val summaryXpGained: String
        get() = "XP"
    val summaryMasteryXp: String
        get() = if (language == AppLanguage.TR) "Ustalık" else "Mastery"
    val summaryThisRunHeader: String
        get() = if (language == AppLanguage.TR) "BU KOŞU ÖZETİ" else "THIS RUN SUMMARY"
    val pauseModeCampaignFormat: String
        get() = if (language == AppLanguage.TR) "BÖLGE %d • %s" else "REGION %d • %s"
    val pauseModeEndlessFormat: String
        get() = if (language == AppLanguage.TR) "SONSUZ • DALGA %d" else "ENDLESS • WAVE %d"
    val pauseModeTrialLabel: String
        get() = if (language == AppLanguage.TR) "ATALARIN SINAVI" else "ANCESTORS' TRIAL"
    val pauseModeMasteryTrialLabel: String
        get() = if (language == AppLanguage.TR) "USTALIK SINAVI" else "MASTERY TRIAL"
    val endlessNextMilestoneFormat: String
        get() = if (language == AppLanguage.TR) "SIRADAKİ: D%d (+%d G)" else "NEXT: W%d (+%d G)"
    val endlessAllMilestonesClaimed: String
        get() = if (language == AppLanguage.TR) "TÜM DALGA ÖDÜLLERİ ALINDI" else "ALL WAVE MILESTONES CLAIMED"
    val endlessBossEveryFormat: String
        get() = if (language == AppLanguage.TR) "Her %d dalgada Boss • Zorluk her dalgada artar" else "Boss every %d waves • Difficulty scales each wave"

    fun formatLevelReached(level: Int): String = levelReachedFormat.format(level)
    fun formatOwnedCount(owned: Int, total: Int): String = ownedCountFormat.format(owned, total)
    fun formatSlainCount(count: Int): String = bestiarySlainFormat.format(count)
    fun formatBestiaryTotal(count: Int): String = bestiaryTotalFormat.format(count)
    fun bossPhaseName(phase: Int): String = when (phase) {
        2 -> bossPhase2Name
        3 -> bossPhase3Name
        else -> bossPhase1Name
    }

    fun comboTierTitle(tier: Int): String = when {
        tier >= 4 -> comboTier4
        tier == 3 -> comboTier3
        tier == 2 -> comboTier2
        tier == 1 -> comboTier1
        else -> comboLabel
    }

    fun slotLabel(slot: GearSlot): String = when (slot) {
        GearSlot.WEAPON -> slotWeapon
        GearSlot.ARMOR -> slotArmor
        GearSlot.TALISMAN -> slotTalisman
    }

    fun rarityLabel(rarity: GearRarity): String = when (rarity) {
        GearRarity.COMMON -> rarityCommon
        GearRarity.RARE -> rarityRare
        GearRarity.EPIC -> rarityEpic
        GearRarity.LEGENDARY -> rarityLegendary
    }

    fun enemyTitle(type: EnemyType): String = when (type) {
        EnemyType.KARABURA -> "KARABURA"
        EnemyType.ALKARISI -> "ALKARISI"
        EnemyType.GULYABANI -> "GULYABANI"
        EnemyType.ROOT_STALKER -> if (language == AppLanguage.TR) "KÖK AVCISI" else "ROOT STALKER"
        EnemyType.FROST_HOUND -> if (language == AppLanguage.TR) "AYAZ KURDU" else "FROST HOUND"
        EnemyType.STEPPE_RAIDER -> if (language == AppLanguage.TR) "KIZIL AKINCI" else "STEPPE RAIDER"
        EnemyType.SHADOW_WRAITH -> if (language == AppLanguage.TR) "GÖLGE TAYFI" else "SHADOW WRAITH"
        EnemyType.ASH_STALKER -> if (language == AppLanguage.TR) "KÜL AVCISI" else "ASH STALKER"
        EnemyType.MAGMA_BRUTE -> if (language == AppLanguage.TR) "MAGMA DEVİ" else "MAGMA BRUTE"
        EnemyType.EMBER_WRAITH -> if (language == AppLanguage.TR) "KOR HAYALETİ" else "EMBER WRAITH"
        EnemyType.MIRE_LURKER -> if (language == AppLanguage.TR) "BATAK PUSU" else "MIRE LURKER"
        EnemyType.BOG_STALKER -> if (language == AppLanguage.TR) "SAZLIK AVCISI" else "BOG STALKER"
        EnemyType.PLAGUE_WRAITH -> if (language == AppLanguage.TR) "VEBA TAYFI" else "PLAGUE WRAITH"
        EnemyType.STORM_SENTINEL -> if (language == AppLanguage.TR) "FIRTINA MUHAFIZI" else "STORM SENTINEL"
        EnemyType.SKY_RAIDER -> if (language == AppLanguage.TR) "GÖK AKINCISI" else "SKY RAIDER"
        EnemyType.THUNDER_SPIRIT -> if (language == AppLanguage.TR) "YILDIRIM RUHU" else "THUNDER SPIRIT"
        EnemyType.ABYSS_GUARD -> if (language == AppLanguage.TR) "UÇURUM MUHAFIZI" else "ABYSS GUARD"
        EnemyType.SOUL_DEVOURER -> if (language == AppLanguage.TR) "RUH YİYEN" else "SOUL DEVOURER"
        EnemyType.ERLIKS_CHOSEN -> if (language == AppLanguage.TR) "ERLİK'İN SEÇKİNİ" else "ERLIK'S CHOSEN"
    }

    fun enemyLore(type: EnemyType): String = when (type) {
        EnemyType.KARABURA -> karaburaLore
        EnemyType.ALKARISI -> alkarisiLore
        EnemyType.GULYABANI -> gulyabaniLore
        EnemyType.ROOT_STALKER -> rootStalkerLore
        EnemyType.FROST_HOUND -> frostHoundLore
        EnemyType.STEPPE_RAIDER -> steppeRaiderLore
        EnemyType.SHADOW_WRAITH -> shadowWraithLore
        EnemyType.ASH_STALKER -> ashStalkerLore
        EnemyType.MAGMA_BRUTE -> magmaBruteLore
        EnemyType.EMBER_WRAITH -> emberWraithLore
        EnemyType.MIRE_LURKER -> mireLurkerLore
        EnemyType.BOG_STALKER -> bogStalkerLore
        EnemyType.PLAGUE_WRAITH -> plagueWraithLore
        EnemyType.STORM_SENTINEL -> stormSentinelLore
        EnemyType.SKY_RAIDER -> skyRaiderLore
        EnemyType.THUNDER_SPIRIT -> thunderSpiritLore
        EnemyType.ABYSS_GUARD -> abyssGuardLore
        EnemyType.SOUL_DEVOURER -> soulDevourerLore
        EnemyType.ERLIKS_CHOSEN -> erliksChosenLore
    }

    fun genericBossPhaseName(phase: Int): String = when (phase) {
        2 -> if (language == AppLanguage.TR) "YÜKSELEN ÖFKE" else "RISING FURY"
        3 -> if (language == AppLanguage.TR) "SON HÜCUM" else "FINAL ONSLAUGHT"
        else -> if (language == AppLanguage.TR) "BÖLGE HÂKİMİ" else "WARDEN"
    }

    fun localizeUpgrade(option: UpgradeOption): UpgradeOption {
        if (language == AppLanguage.EN) return option
        return when (option.type) {
            UpgradeType.ATTACK_DAMAGE -> option.copy(
                title = "TENGRİ'NİN KILICI",
                subtitle = "Bilenmiş çelik gölge yaratıklarını daha derinden keser.",
                statDelta = option.statDelta.replace("DMG", "HASAR"),
                rankLabel = option.rankLabel.replace("LV", "SV"),
            )
            UpgradeType.MOVE_SPEED -> option.copy(
                title = "BOZKIR RÜZGARI",
                subtitle = "Çevik bozkır adımlarıyla yaklaşan sürüden kaç.",
                statDelta = option.statDelta.replace("SPD", "HIZ"),
                rankLabel = option.rankLabel.replace("LV", "SV"),
            )
            UpgradeType.ATTACK_SPEED -> option.copy(
                title = "DEMİR OCAĞI RİTMİ",
                subtitle = "Parlayan eğri kılıçla daha hızlı saldır.",
                statDelta = option.statDelta.replace("ASPD", "SAL. HIZI"),
                rankLabel = option.rankLabel.replace("LV", "SV"),
            )
            UpgradeType.MAX_HEALTH -> option.copy(
                title = "KURT CANLILIĞI",
                subtitle = "Maksimum canı artırır ve anında 30 CAN yeniler.",
                statDelta = option.statDelta.replace("MAX HP", "MAKS CAN"),
                rankLabel = option.rankLabel.replace("LV", "SV"),
            )
            UpgradeType.SLASH_RANGE -> option.copy(
                title = "KILIÇ MENZİLİ",
                subtitle = "Turkuaz kılıç yayını ve süpürme alanını genişletir.",
                statDelta = option.statDelta.replace("RANGE", "MENZİL"),
                rankLabel = option.rankLabel.replace("LV", "SV"),
            )
            UpgradeType.PICKUP_MAGNET -> option.copy(
                title = "RUNIK MIKNATIS",
                subtitle = "Düşen XP kristallerini çok daha uzaktan çeker.",
                statDelta = option.statDelta.replace("PULL", "ÇEKİM"),
                rankLabel = option.rankLabel.replace("LV", "SV"),
            )
            UpgradeType.WEAPON_UNLOCK -> option.copy(
                subtitle = weaponDescriptionTr(option.targetId) ?: option.subtitle,
                statDelta = newWeaponDelta,
                rankLabel = option.rankLabel.replace("LV", "SV"),
            )
            UpgradeType.WEAPON_UPGRADE -> option.copy(
                subtitle = translateWeaponNoteTr(option.subtitle),
                statDelta = option.statDelta.replace("LV", "SV").replace("->", "→"),
                rankLabel = option.rankLabel.replace("LV", "SV").replace("->", "→"),
            )
            UpgradeType.PASSIVE_UPGRADE -> option.copy(
                subtitle = passiveDescriptionTr(option.targetId) ?: option.subtitle,
                statDelta = translatePassiveDeltaTr(option.statDelta),
                rankLabel = option.rankLabel
                    .replace("NEW", "YENİ")
                    .replace("LV", "SV")
                    .replace("->", "→"),
            )
        }
    }

    fun localizeChest(reward: ChestRewardSnapshot): ChestRewardSnapshot {
        if (language == AppLanguage.EN) return reward
        return if (reward.isEvolution) {
            reward.copy(
                subtitle = evolvedDescriptionTr(reward.title) ?: reward.subtitle,
                bonusLabel = legendaryEvolutionLabel,
            )
        } else {
            val isXpChest = reward.title == "TREASURE OF ERGENEKON"
            reward.copy(
                title = if (isXpChest) chestRelicTitle else reward.title,
                subtitle = if (isXpChest) {
                    val nums = NUMBER_REGEX.findAll(reward.subtitle).map { it.value }.toList()
                    val heal = nums.getOrNull(0) ?: "35"
                    val xp = nums.getOrNull(1) ?: "40"
                    chestXpSubtitleFormat.format(heal, xp)
                } else {
                    val heal = NUMBER_REGEX.find(reward.subtitle)?.value ?: "35"
                    chestUpgradedSubtitle.format(heal)
                },
                bonusLabel = reward.bonusLabel
                    .replace("LV", "SV")
                    .replace("HP", "CAN"),
            )
        }
    }

    companion object {
        private val NUMBER_REGEX = Regex("\\d+")

        val ENGLISH = GameStrings(
            language = AppLanguage.EN,
            menuTagline = "◈  ANCIENT TURKIC SURVIVOR  ◈",
            playButton = "ENTER THE VALLEY",
            warriorHeader = "WARRIOR: ALP  •  CURVED KILIJ",
            controlsHint = "Touch joystick or WASD / Arrows to move • Attacks are automatic",
            bestPrefix = "BEST",
            killsSuffix = "K",
            languageLabel = "LANGUAGE",
            cdMenuHero = "Ancient Ergenekon valley gate with Alp warrior",
            cdSoundToggle = "Toggle sound effects",
            cdMusicToggle = "Toggle background music",
            sfxLabel = "SFX",
            musicLabel = "MUSIC",
            comboLabel = "COMBO",
            maxComboStat = "MAX COMBO",
            comboTier1 = "SURGE!",
            comboTier2 = "FURY!",
            comboTier3 = "WOLF RAGE!",
            comboTier4 = "TENGRI!",
            cdPause = "Pause game",
            gearButton = "GEAR",
            bestiaryButton = "BESTIARY",
            heroGearTitle = "ALP'S LOADOUT",
            bestiaryTitle = "BESTIARY",
            bestiarySubtitle = "Chronicle of the Slain",
            slotWeapon = "WEAPON",
            slotArmor = "ARMOR",
            slotTalisman = "CHARM",
            emptySlot = "Empty",
            equippedLabel = "WORN",
            equipAction = "EQUIP",
            unequipAction = "REMOVE",
            ownedCountFormat = "%d / %d OWNED",
            totalBonusesLabel = "ACTIVE GEAR BONUSES",
            noBonusesLabel = "No gear bonuses active",
            inventoryHeader = "OWNED ITEMS",
            tapSlotHint = "Tap slot to remove",
            closeButton = "CLOSE",
            stageDropsTitle = "STAGE-END DROPS",
            bestiaryUndiscovered = "Slay this creature in the valley to reveal its chronicle.",
            bestiarySlainFormat = "SLAIN: %d",
            bestiaryTotalFormat = "TOTAL %d",
            bestiaryEliteTitle = "ANCIENT ELITE",
            bestiaryEliteLore = "Gold-crowned champion forged by dark steppe spirits. Always guards relics and drops ancient chests.",
            karaburaLore = "Swift shadow hound born of volcanic ash. Hunts in relentless packs around the valley braziers.",
            alkarisiLore = "Hovering turquoise wraith drifting across the night sky with chilling steppe whispers.",
            gulyabaniLore = "Iron-horned colossus stalking the ruins of Ergenekon with towering strength and heavy armor.",
            rarityCommon = "COMMON",
            rarityRare = "RARE",
            rarityEpic = "EPIC",
            rarityLegendary = "LEGEND",
            cdClose = "Close panel",
            cdHeroSprite = "Alp pixel art character",
            levelPrefix = "LV",
            xpSuffix = "XP",
            wavePrefix = "WAVE",
            evolvedTag = "EVO",
            levelReachedFormat = "LEVEL %d REACHED",
            levelUpTitle = "ASCENSION",
            levelUpHint = "Choose a blessing of the Steppe",
            newBadge = "NEW",
            newWeaponDelta = "NEW WEAPON",
            recommendedBadge = "★ RECOMMENDED",
            sameSkillLevelUpBadge = "LVL UP • OWNED",
            chestRewardBadge = "ANCIENT CHEST",
            evolutionAwakenedBadge = "EVOLUTION AWAKENED",
            legendaryEvolutionLabel = "LEGENDARY EVOLUTION",
            chestRelicTitle = "TREASURE OF ERGENEKON",
            claimRewardButton = "CLAIM REWARD",
            chestUpgradedSubtitle = "Ancient relic forged your weapon stronger & restored %s HP.",
            chestXpSubtitleFormat = "Restored %s HP and awakened +%s ancestral XP.",
            mapChestOpenedTitle = "VALLEY CHEST",
            mapChestNewItemTag = "NEW",
            mapChestEquippedTag = "EQUIPPED",
            gearUpgradeTag = "UPGRADE",
            gearUpgradeDeltaFormat = "+%d PWR",
            stageLabelFormat = "STAGE %d",
            bossIncomingBanner = "STAGE BOSS APPEARED!",
            bossPhaseBadgeFormat = "PHASE %d/3",
            bossPhase1Name = "IRON HUNTER",
            bossPhase2Name = "BLOOD MOON",
            bossPhase3Name = "ANCIENT FURY",
            bossVulnerableTag = "VULNERABLE",
            bossPhaseShiftFormat = "PHASE %d: %s",
            stageClearTitle = "STAGE CLEARED!",
            stageClearSubtitleFormat = "Next Map: %s",
            stageClearFinalSubtitle = "All Ancient Regions Conquered!",
            stageClearFirstClearBanner = "FIRST CLEAR: +%d GOLD",
            stageClearReplayNote = "Replay cleared • Bonus +%d Gold",
            stageItemsSavedLabel = "ITEMS SAVED PERMANENTLY",
            nextStageButton = "NEXT MAP",
            stageUncommittedHint = "Clear stage boss to keep loot!",
            regionsButton = "REGIONS",
            regionsTitle = "ANCIENT REGIONS",
            regionsSubtitle = "Choose Your Battlefield",
            regionLockedLabel = "LOCKED",
            regionUnlockedLabel = "UNLOCKED",
            regionCompletedLabel = "CLEARED",
            regionEnterButton = "ENTER",
            regionRequiresFormat = "Requires: %s",
            regionFirstClearLabel = "First Clear",
            regionRewardClaimedLabel = "Claimed",
            regionGoldFormat = "%d GOLD",
            regionDifficultyLabel = "THREAT",
            regionAllClearedButton = "CHOOSE REGION",
            bossShieldLabel = "ICE SHIELD",
            bossBurrowedTag = "BURROWED",
            bossEchoesFormat = "BREAK ECHOES: %d",
            bossInvulnerableTag = "INVULNERABLE",
            rootStalkerLore = "Briar-armored beast lurking beneath cursed roots of the Dark Forest.",
            frostHoundLore = "Swift glacial hunter stalking the snow-swept ruins of Frostbound Highlands.",
            steppeRaiderLore = "Fierce crimson vanguard spirit wielding scarred steppe war-blades.",
            shadowWraithLore = "Spectral sentinel of the Underworld bound to the will of Erlik.",
            ashStalkerLore = "Cinder-coated wolf darting across the jagged slopes of the Ashen Mountains.",
            magmaBruteLore = "Heavy obsidian colossus whose fractured armor bleeds molten stone.",
            emberWraithLore = "Floating furnace-spirit drifting above smoking magma vents.",
            mireLurkerLore = "Venomous scavenger emerging from sunken pools of the Forgotten Swamp.",
            bogStalkerLore = "Moss-clad root hunter that drags trespassers beneath the reeds.",
            plagueWraithLore = "Rot-bound phantom breathing clouds of ancient marsh miasma.",
            stormSentinelLore = "Sky-forged guardian armored in conductive marble and gold.",
            skyRaiderLore = "Lightning-fast spearman guarding the high ridges of the Sky Temple.",
            thunderSpiritLore = "Crackling air elemental surging with storm static.",
            abyssGuardLore = "Iron-crowned zealot sworn to protect Erlik's innermost gate.",
            soulDevourerLore = "Crimson apparition that feeds on fading warrior spirits.",
            erliksChosenLore = "Towering champion of the Underworld throne forged in shadow and gold.",
            campaignVictoryTitle = "ANCIENT LANDS CONQUERED",
            campaignVictorySubtitle = "All 8 Realms bow before the Last Alp!",
            replayFinalRegionButton = "REPLAY FINAL REGION",
            hallOfAncestorsButton = "HALL OF ANCESTORS",
            endgameTag = "ENDGAME",
            statBossesDefeated = "REALMS CLEARED",
            statTotalSlain = "LIFETIME SLAIN",
            statEvolutions = "EVOLUTIONS",
            statRelicsFound = "RELICS",
            statAncestralLevel = "ANCESTRAL LV",
            pausedTitle = "PAUSED",
            resumeButton = "RESUME",
            restartButton = "RISE AGAIN",
            mainMenuButton = "MAIN MENU",
            statDamage = "DMG",
            statSpeed = "SPD",
            statAttackSpeed = "ASPD",
            statTime = "TIME",
            gameOverTitle = "FALLEN",
            newRecordSaved = "NEW RECORD SAVED",
            statSurvived = "SURVIVED",
            statBest = "BEST",
            statSlain = "SLAIN",
            statBestKills = "BEST KILLS",
            statLevel = "LEVEL",
            statHighestLevel = "HIGHEST LV",
            trialsButton = "ANCESTORS' TRIALS",
            trialsTitle = "ANCESTORS' TRIALS",
            trialsSubtitle = "Choose Your Ordeal & Tier",
            trialEnterButton = "START",
            trialClearedBadge = "CLEARED",
            trialFirstRewardFormat = "FIRST: +%d G",
            trialReplayRewardFormat = "REPLAY: +%d G",
            trialBestTimeFormat = "BEST %s",
            trialVictoryTitle = "TRIAL CONQUERED",
            trialFailedTitle = "TRIAL FAILED",
            trialNoRewardOnFail = "No completion reward granted on failure.",
            trialNewBestTime = "NEW BEST TIME",
            trialBossReadyTag = "BOSS ENGAGED",
            endlessButton = "ENDLESS SURVIVAL",
            endlessTitle = "ENDLESS SURVIVAL",
            endlessSubtitle = "Survive escalating waves until fallen",
            endlessLockedTag = "LOCKED",
            endlessUnlockReq = "Complete all 8 campaign regions (Erlik's Throne) to unlock Endless Survival.",
            endlessEnterButton = "ENTER ENDLESS",
            endlessWaveLabelFormat = "WAVE %d",
            endlessScaleLabelFormat = "x%.1f",
            endlessEliteWarning = "⚠ ELITE WAVE INCOMING!",
            endlessBossMilestone = "♛ MILESTONE BOSS!",
            endlessRecoveryPulse = "✦ SPIRIT RECOVERY +25% HP",
            endlessSummaryTitle = "ENDLESS ENDED",
            endlessMilestonesTitle = "WAVE MILESTONES",
            endlessBestWaveLabel = "BEST WAVE",
            endlessBestBossesLabel = "BOSSES",
            endlessRunsLabel = "RUNS",
            endlessRewardCappedNote = "+%d G completion bonus (capped)",
            endlessNextBossFormat = "Boss W%d",
            menuClassesButton = "CLASSES",
            classSelectTitle = "HERO CLASSES",
            classSelectTabClasses = "CLASSES",
            classSelectTabMastery = "MASTERY",
            classSelectEquipped = "SELECTED",
            classSelectEquip = "SELECT",
            classSelectLocked = "LOCKED",
            classSkillLabel = "ACTIVE SKILL",
            classPassiveLabel = "PASSIVE",
            classStatHp = "HP",
            classStatArmor = "ARMOR",
            classStatDamage = "DMG",
            classStatSpeed = "SPD",
            classMasteryLevelFormat = "MASTERY LV %d",
            classMasteryMax = "MAX",
            classMasteryXpGainFormat = "+%d MASTERY XP",
            classMasteryLockedLevelFormat = "Reach Lv %d",
            classSkillReady = "READY",
            classBestVictoriesLabel = "WINS",
            classBestWaveLabel = "WAVE",
            classBestElitesLabel = "ELITES",
            classBestTrialsLabel = "TRIALS",
            classUnlockHintWarrior = "Available by default",
            classUnlockHintArcher = "Clear Region 1 or reach 100 kills",
            classUnlockHintShaman = "Clear Region 2 or evolve 1 weapon",
            classUnlockHintBerserker = "Clear Region 3, 250 kills, or 100 combo",
            classSelectTabTrials = "TRIALS",
            legendaryModHeader = "LEGENDARY SKILL MOD (MAX 1)",
            legendaryModNone = "Base",
            classRelicHeader = "CLASS RELIC",
            classRelicUnlocked = "UNLOCKED",
            classRelicLockedProgressFormat = "%d/4 Trials cleared",
            masteryTrialClearedBadge = "CLEARED",
            masteryTrialRewardFormat = "+%d G",
            masteryTrialRewardClaimed = "CLAIMED",
            masteryTrialBestTimeFormat = "BEST %s",
            masteryTrialBestTimeSecFormat = "BEST %ds",
            masteryTrialActiveModFormat = "MOD: %s",
            masteryTrialStartButton = "START",
            masteryTrialVictoryTitle = "MASTERY TRIAL CLEARED",
            masteryTrialFailedTitle = "MASTERY TRIAL FAILED",
            masteryTrialUnlockRelicBanner = "CLASS RELIC UNLOCKED!",
            masteryTrialObjectiveProgressFormat = "%d / %d",
            masteryTrialTimeLimitFormat = "LIMIT %ds",
            masteryTrialRemainingTimeFormat = "%ds",
            classStyleWarrior = "Heavy Sword • Guard & Counter",
            classStyleArcher = "War Bow • Focus Crit & Pierce",
            classStyleShaman = "Spirit Staff • Ward & Healing",
            classStyleBerserker = "Twin Blades • Fast Rend & Rage",
        )

        val TURKISH = GameStrings(
            language = AppLanguage.TR,
            menuTagline = "◈  KADİM TÜRK HAYATTA KALMA  ◈",
            playButton = "VADİYE GİR",
            warriorHeader = "SAVAŞÇI: ALP  •  EĞRİ KILIÇ",
            controlsHint = "Dokunmatik kol veya WASD / Ok tuşları • Saldırılar otomatik",
            bestPrefix = "EN İYİ",
            killsSuffix = "L",
            languageLabel = "DİL",
            cdMenuHero = "Alp savaşçısıyla kadim Ergenekon vadi kapısı",
            cdSoundToggle = "Ses efektlerini aç/kapat",
            cdMusicToggle = "Arkaplan müziğini aç/kapat",
            sfxLabel = "SES",
            musicLabel = "MÜZİK",
            comboLabel = "KOMBO",
            maxComboStat = "EN İYİ KOMBO",
            comboTier1 = "ATILIM!",
            comboTier2 = "GAZAP!",
            comboTier3 = "BOZKURT!",
            comboTier4 = "TENGRİ!",
            cdPause = "Oyunu duraklat",
            gearButton = "EŞYALAR",
            bestiaryButton = "ANI DEFTERİ",
            heroGearTitle = "ALP'İN TEÇHİZATI",
            bestiaryTitle = "ANI DEFTERİ",
            bestiarySubtitle = "Yenilen Yaratıkların Kaydı",
            slotWeapon = "SİLAH",
            slotArmor = "ZIRH",
            slotTalisman = "TILSIM",
            emptySlot = "Boş",
            equippedLabel = "TAKILI",
            equipAction = "TAK",
            unequipAction = "ÇIKAR",
            ownedCountFormat = "%d / %d EŞYA",
            totalBonusesLabel = "AKTİF TEÇHİZAT BONUSLARI",
            noBonusesLabel = "Aktif eşya bonusu yok",
            inventoryHeader = "SAHİP OLUNAN EŞYALAR",
            tapSlotHint = "Çıkarmak için yuvaya dokun",
            closeButton = "KAPAT",
            stageDropsTitle = "BÖLÜM SONU DÜŞEN EŞYALAR",
            bestiaryUndiscovered = "Anı defterinde açmak için bu yaratığı vadide alt et.",
            bestiarySlainFormat = "YENİLEN: %d",
            bestiaryTotalFormat = "TOPLAM %d",
            bestiaryEliteTitle = "KADİM ELİT",
            bestiaryEliteLore = "Altın taçlı karanlık bozkır muhafızı. Kadim sandıkları korur ve güçlü yadigârlar bırakır.",
            karaburaLore = "Karanlık küllerden doğan hızlı gölge kurdu. Vadideki ateş çanaklarının etrafında sürü halinde avlanır.",
            alkarisiLore = "Gece göğünde süzülen turkuaz bozkır hayaleti. Dondurucu fısıltısıyla avının üzerine çöker.",
            gulyabaniLore = "Ergenekon harabelerinde dolaşan demir boynuzlu dev. Kalın zırhı ve ağır adımlarıyla önüne çıkanı ezer.",
            rarityCommon = "SIRADAN",
            rarityRare = "NADİR",
            rarityEpic = "DESTANSI",
            rarityLegendary = "EFSANE",
            cdClose = "Paneli kapat",
            cdHeroSprite = "Alp piksel karakter görünümü",
            levelPrefix = "SV",
            xpSuffix = "TP",
            wavePrefix = "DALGA",
            evolvedTag = "EVR",
            levelReachedFormat = "SEVİYE %d",
            levelUpTitle = "YÜKSELİŞ",
            levelUpHint = "Bozkırın bir kutsamasını seç",
            newBadge = "YENİ",
            newWeaponDelta = "YENİ SİLAH",
            recommendedBadge = "★ ÖNERİLEN",
            sameSkillLevelUpBadge = "SV ARTIŞI • MEVCUT",
            chestRewardBadge = "KADİM SANDIK",
            evolutionAwakenedBadge = "EVRİM UYANDI",
            legendaryEvolutionLabel = "EFSANEVİ EVRİM",
            chestRelicTitle = "ERGENEKON HAZİNESİ",
            claimRewardButton = "ÖDÜLÜ AL",
            chestUpgradedSubtitle = "Kadim yadigâr silahını güçlendirdi ve %s CAN yeniledi.",
            chestXpSubtitleFormat = "%s CAN yenilendi ve +%s ata tecrübesi kazanıldı.",
            mapChestOpenedTitle = "VADİ SANDIĞI",
            mapChestNewItemTag = "YENİ",
            mapChestEquippedTag = "KUŞANILDI",
            gearUpgradeTag = "YÜKSELTME",
            gearUpgradeDeltaFormat = "+%d GÜÇ",
            stageLabelFormat = "BÖLÜM %d",
            bossIncomingBanner = "BÖLÜM PATRONU GELDİ!",
            bossPhaseBadgeFormat = "FAZ %d/3",
            bossPhase1Name = "DEMİR AVCI",
            bossPhase2Name = "KANLI AY",
            bossPhase3Name = "KADİM ÖFKE",
            bossVulnerableTag = "SAVUNMASIZ",
            bossPhaseShiftFormat = "FAZ %d: %s",
            stageClearTitle = "BÖLÜM GEÇİLDİ!",
            stageClearSubtitleFormat = "Sonraki Harita: %s",
            stageClearFinalSubtitle = "Tüm Kadim Bölgeler Fethedildi!",
            stageClearFirstClearBanner = "İLK ZAFER: +%d ALTIN",
            stageClearReplayNote = "Tekrar temizlendi • +%d Altın",
            stageItemsSavedLabel = "EŞYALAR KALICI KAYDEDİLDİ",
            nextStageButton = "SONRAKİ HARİTA",
            stageUncommittedHint = "Eşyalar bölüm geçilince kalıcı olur!",
            regionsButton = "BÖLGELER",
            regionsTitle = "KADİM BÖLGELER",
            regionsSubtitle = "Savaş Alanını Seç",
            regionLockedLabel = "KİLİTLİ",
            regionUnlockedLabel = "AÇIK",
            regionCompletedLabel = "TEMİZLENDİ",
            regionEnterButton = "GİR",
            regionRequiresFormat = "Gerekli: %s",
            regionFirstClearLabel = "İlk Zafer",
            regionRewardClaimedLabel = "Alındı",
            regionGoldFormat = "%d ALTIN",
            regionDifficultyLabel = "TEHDİT",
            regionAllClearedButton = "BÖLGE SEÇ",
            bossShieldLabel = "BUZ KALKANI",
            bossBurrowedTag = "YERALTINDA",
            bossEchoesFormat = "YANKILARI KIR: %d",
            bossInvulnerableTag = "DOKUNULMAZ",
            rootStalkerLore = "Kara Orman'ın lanetli kökleri altında pusu kuran dikenli yaratık.",
            frostHoundLore = "Buzul Yaylası'nın donmuş harabelerinde avlanan çevik ayaz kurdu.",
            steppeRaiderLore = "Kızıl Bozkır'ın kırık sancakları arasında savaşan kızgın öncü ruh.",
            shadowWraithLore = "Yeraltı tapınağında Erlik'in iradesine bağlı gölge muhafız.",
            ashStalkerLore = "Kül Dağları'nın sarp yamaçlarında hızla avlanan kor kürklü kurt.",
            magmaBruteLore = "Çatlak zırhından erimiş taş sızan ağır obsidyen devi.",
            emberWraithLore = "Dumanlı magma yarıklarının üzerinde süzülen ateş ruhu.",
            mireLurkerLore = "Unutulmuş Bataklık'ın zehirli çukurlarından çıkan çevik leşçil.",
            bogStalkerLore = "Yabancıları sazlıkların altına çeken yosun zırhlı kök avcısı.",
            plagueWraithLore = "Kadim bataklık zehrini soluyan çürümüş hayalet.",
            stormSentinelLore = "Yıldırım çeken mermer ve altınla zırhlanmış gök muhafızı.",
            skyRaiderLore = "Göklerin Tahtı'nın yüksek geçitlerini koruyan çevik mızrakçı.",
            thunderSpiritLore = "Fırtına elektriğiyle çatırdanarak süzülen hava ruhu.",
            abyssGuardLore = "Erlik'in en iç kapısını korumaya yeminli demir taçlı muhafız.",
            soulDevourerLore = "Sönen savaşçı ruhlarıyla beslenen kızıl tayf.",
            erliksChosenLore = "Gölge ve altınla dövülmüş Yeraltı tahtının yüce şampiyonu.",
            campaignVictoryTitle = "KADİM TOPRAKLAR FETHEDİLDİ",
            campaignVictorySubtitle = "8 Diyarın tamamı Son Alp'in önünde eğildi!",
            replayFinalRegionButton = "SON BÖLGEYİ TEKRARLA",
            hallOfAncestorsButton = "ATALAR SALONU",
            endgameTag = "FİNAL",
            statBossesDefeated = "TEMİZLENEN DİYAR",
            statTotalSlain = "TOPLAM LEŞ",
            statEvolutions = "EVRİMLER",
            statRelicsFound = "YADİGÂRLAR",
            statAncestralLevel = "ATA SV",
            pausedTitle = "DURAKLATILDI",
            resumeButton = "DEVAM ET",
            restartButton = "YENİDEN DOĞ",
            mainMenuButton = "ANA MENÜ",
            statDamage = "HASAR",
            statSpeed = "HIZ",
            statAttackSpeed = "SAL. HIZI",
            statTime = "SÜRE",
            gameOverTitle = "DÜŞTÜN",
            newRecordSaved = "YENİ REKOR KAYDEDİLDİ",
            statSurvived = "DAYANILAN",
            statBest = "EN İYİ",
            statSlain = "YENİLEN",
            statBestKills = "EN İYİ LEŞ",
            statLevel = "SEVİYE",
            statHighestLevel = "EN YÜKSEK SV",
            trialsButton = "ATALARIN SINAVI",
            trialsTitle = "ATALARIN SINAVI",
            trialsSubtitle = "Sınavını ve Zorluğu Seç",
            trialEnterButton = "BAŞLA",
            trialClearedBadge = "TAMAMLANDI",
            trialFirstRewardFormat = "İLK: +%d A",
            trialReplayRewardFormat = "TEKRAR: +%d A",
            trialBestTimeFormat = "EN İYİ %s",
            trialVictoryTitle = "SINAV KAZANILDI",
            trialFailedTitle = "SINAV BAŞARISIZ",
            trialNoRewardOnFail = "Başarısız sınavlarda tamamlama ödülü verilmez.",
            trialNewBestTime = "YENİ EN İYİ SÜRE",
            trialBossReadyTag = "BOSS GELDİ",
            endlessButton = "SONSUZ HAYATTA KALMA",
            endlessTitle = "SONSUZ HAYATTA KALMA",
            endlessSubtitle = "Düşene dek giderek sertleşen dalgalara dayan",
            endlessLockedTag = "KİLİTLİ",
            endlessUnlockReq = "Sonsuz Hayatta Kalma'yı açmak için 8 bölgeli seferi (Erlik'in Tahtı) tamamla.",
            endlessEnterButton = "SONSUZ'A GİR",
            endlessWaveLabelFormat = "DALGA %d",
            endlessScaleLabelFormat = "x%.1f",
            endlessEliteWarning = "⚠ ELİT DALGA GELİYOR!",
            endlessBossMilestone = "♛ DÖNÜM NOKTASI BOSS!",
            endlessRecoveryPulse = "✦ RUH YENİLENMESİ +%25 CAN",
            endlessSummaryTitle = "SONSUZ SONA ERDİ",
            endlessMilestonesTitle = "DALGA ÖDÜLLERİ",
            endlessBestWaveLabel = "EN İYİ DALGA",
            endlessBestBossesLabel = "BOSS",
            endlessRunsLabel = "KOŞU",
            endlessRewardCappedNote = "+%d A tamamlama bonusu (sınırlı)",
            endlessNextBossFormat = "Boss D%d",
            menuClassesButton = "SINIFLAR",
            classSelectTitle = "ALP SINIFLARI",
            classSelectTabClasses = "SINIFLAR",
            classSelectTabMastery = "USTALIK",
            classSelectEquipped = "SEÇİLİ",
            classSelectEquip = "SEÇ",
            classSelectLocked = "KİLİTLİ",
            classSkillLabel = "AKTİF YETENEK",
            classPassiveLabel = "PASİF",
            classStatHp = "CAN",
            classStatArmor = "ZIRH",
            classStatDamage = "HASAR",
            classStatSpeed = "HIZ",
            classMasteryLevelFormat = "USTALIK SV %d",
            classMasteryMax = "MAKS",
            classMasteryXpGainFormat = "+%d USTALIK XP",
            classMasteryLockedLevelFormat = "Sv %d gerekli",
            classSkillReady = "HAZIR",
            classBestVictoriesLabel = "ZAFER",
            classBestWaveLabel = "DALGA",
            classBestElitesLabel = "ELİT",
            classBestTrialsLabel = "SINAV",
            classUnlockHintWarrior = "Başlangıçta açık",
            classUnlockHintArcher = "1. Bölgeyi tamamla veya 100 öldürme",
            classUnlockHintShaman = "2. Bölgeyi tamamla veya 1 silah evrimleştir",
            classUnlockHintBerserker = "3. Bölge, 250 öldürme veya 100 kombo",
            classSelectTabTrials = "SINAVLAR",
            legendaryModHeader = "EFSANEVİ YETENEK MODU (MAKS 1)",
            legendaryModNone = "Temel",
            classRelicHeader = "SINIF YADİGARI",
            classRelicUnlocked = "AÇILDI",
            classRelicLockedProgressFormat = "%d/4 Sınav tamamlandı",
            masteryTrialClearedBadge = "TAMAMLANDI",
            masteryTrialRewardFormat = "+%d A",
            masteryTrialRewardClaimed = "ALINDI",
            masteryTrialBestTimeFormat = "EN İYİ %s",
            masteryTrialBestTimeSecFormat = "EN İYİ %dsn",
            masteryTrialActiveModFormat = "MOD: %s",
            masteryTrialStartButton = "BAŞLA",
            masteryTrialVictoryTitle = "USTALIK SINAVI TAMAM",
            masteryTrialFailedTitle = "USTALIK SINAVI BAŞARISIZ",
            masteryTrialUnlockRelicBanner = "SINIF YADİGARI AÇILDI!",
            masteryTrialObjectiveProgressFormat = "%d / %d",
            masteryTrialTimeLimitFormat = "SÜRE %dsn",
            masteryTrialRemainingTimeFormat = "%dsn",
            classStyleWarrior = "Ağır Kılıç • Savunma & Karşı Darbe",
            classStyleArcher = "Savaş Yayı • Odak Kritik & Delme",
            classStyleShaman = "Ruh Asası • Kalkan & Şifa",
            classStyleBerserker = "Çift Bıçak • Hızlı Yırtış & Öfke",
        )

        fun forLanguage(language: AppLanguage): GameStrings = when (language) {
            AppLanguage.TR -> TURKISH
            AppLanguage.EN -> ENGLISH
        }

        private fun weaponDescriptionTr(id: String?): String? = when (id) {
            "GOK_KILICI" -> "Alp'in etrafında dönen turkuaz gök kılıçları tüm düşmanları biçer."
            "ATES_OKU" -> "En yakın düşmana otomatik yanan bozkır okları fırlatır."
            "SIMSEK_MIZRAGI" -> "Yakındaki düşmanlar arasında tek seferde sıçrayan gök yıldırımı."
            "RUH_ZINCIRI" -> "Yeraltı ruh zincirleri yakındaki düşmanlara hasar verir ve yavaşlatır."
            "DEMIR_BALTA" -> "Grupları alan hasarıyla ezen ağır dönen demir baltalar savurur."
            else -> null
        }

        private fun evolvedDescriptionTr(name: String): String? = when (name) {
            "TENGRİ'NİN GAZABI" -> "Altı altın-turkuaz gök kılıcı dönerek enerji şok dalgaları yayar."
            "BOZKURT'UN ALEVİ" -> "Düşmanları delip geçen ve kurt ateşiyle tutuşturan alev okları."
            "YILDIRIM FIRTINASI" -> "Tüm sürü boyunca zincirlenen ilahi mavi-beyaz yıldırım fırtınası."
            "ERLİK'İN PRANGASI" -> "Sürüleri mor runik prangalarla yavaşlatır ve ruhlarını yakar."
            "DAĞ PARÇALAYAN" -> "Altın şok dalgası ve güçlü geri tepme yaratan dağ ezen darbeler."
            else -> null
        }

        private fun passiveDescriptionTr(id: String?): String? = when (id) {
            "GOK_TASI" -> "Gök Kılıcı hasarını artırır."
            "KARTAL_TUYU" -> "Mermi hızını ve saldırı sıklığını artırır."
            "YILDIRIM_MUHRU" -> "Yıldırım zincir menzilini ve hasarını artırır."
            "RUH_MUSKASI" -> "Ruh zinciri hasarını ve yavaşlatma süresini güçlendirir."
            "DEMIR_BILEZIK" -> "Ağır silah hasarını ve etki alanını büyütür."
            else -> null
        }

        private fun translatePassiveDeltaTr(delta: String): String = delta
            .replace("SKY DMG", "GÖK HASAR")
            .replace("SPD/ASPD", "HIZ/SAL.HIZI")
            .replace("ARC DMG/RNG", "YAY HAS/MNZ")
            .replace("SOUL EFF", "RUH ETKİ")
            .replace("HEAVY/AREA", "AĞIR/ALAN")

        private fun translateWeaponNoteTr(note: String): String = when (note) {
            "2 orbiting blades" -> "2 dönen kılıç"
            "+6 DMG" -> "+6 Hasar"
            "Faster orbit" -> "Daha hızlı dönüş"
            "+1 sky blade" -> "+1 gök kılıcı"
            "+18 orbit reach" -> "+18 yörünge menzili"
            "+1 blade & trail" -> "+1 kılıç ve iz"
            "+8 DMG & speed" -> "+8 Hasar ve hız"
            "Max: 5 blades" -> "Maks: 5 kılıç"
            "1 fire arrow" -> "1 ateş oku"
            "Faster volley" -> "Daha hızlı atış"
            "+1 fire arrow" -> "+1 ateş oku"
            "+55 arrow range" -> "+55 ok menzili"
            "Scorching tip" -> "Yakıcı ok ucu"
            "3 arrows & haste" -> "3 ok ve hız"
            "Max: 4 arrows" -> "Maks: 4 ok"
            "Chains to 2" -> "2 hedefe sıçrar"
            "+10 DMG" -> "+10 Hasar"
            "Shorter cooldown" -> "Daha kısa bekleme"
            "+1 chain target" -> "+1 zincir hedefi"
            "Wider arc leap" -> "Daha geniş sıçrama"
            "+1 chain & surge" -> "+1 zincir ve akım"
            "+12 DMG & haste" -> "+12 Hasar ve hız"
            "Max: 5 chains" -> "Maks: 5 zincir"
            "25% slow (2)" -> "%25 yavaşlatma (2)"
            "+7 DMG" -> "+7 Hasar"
            "Stronger chill" -> "Daha güçlü soğuk"
            "+1 chain" -> "+1 zincir"
            "+33 chain radius" -> "+33 zincir menzili"
            "44% soul snare" -> "%44 ruh tuzağı"
            "Heavy AoE axe" -> "Ağır alan baltası"
            "+16 DMG" -> "+16 Hasar"
            "Faster throw" -> "Daha hızlı fırlatma"
            "+1 spinning axe" -> "+1 dönen balta"
            "+22 smash radius" -> "+22 darbe alanı"
            "Shattering blow" -> "Parçalayıcı darbe"
            "+18 DMG & haste" -> "+18 Hasar ve hız"
            "Max: 3 axes" -> "Maks: 3 balta"
            else -> note
        }
    }
}

val LocalGameStrings = staticCompositionLocalOf { GameStrings.ENGLISH }
