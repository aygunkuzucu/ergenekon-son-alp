package com.example.ergenekon.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.ergenekon.engine.modes.EndlessBestRecord
import com.example.ergenekon.engine.modes.EndlessMilestones
import com.example.ergenekon.engine.modes.TrialCatalog
import com.example.ergenekon.engine.modes.TrialDifficulty
import com.example.ergenekon.engine.modes.TrialId
import com.example.ergenekon.engine.classes.ClassBestRecord
import com.example.ergenekon.engine.classes.ClassMasteryProgress
import com.example.ergenekon.engine.classes.ClassMasterySystem
import com.example.ergenekon.engine.classes.HeroClassCatalog
import com.example.ergenekon.engine.classes.HeroClassId
import com.example.ergenekon.engine.classes.LegendarySkillModId
import com.example.ergenekon.engine.classes.MasteryTrialCatalog
import com.example.ergenekon.engine.classes.MasteryTrialId
import com.example.ergenekon.meta.AchievementId
import com.example.ergenekon.meta.MetaProgressionEngine
import com.example.ergenekon.meta.MetaProgressionState
import com.example.ergenekon.meta.PermanentCaps
import com.example.ergenekon.meta.RelicId
import com.example.ergenekon.meta.TalentId
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.ControlPreferences
import com.example.ergenekon.model.ControlSide
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GearCatalog
import com.example.ergenekon.model.JoystickSizePreset
import com.example.ergenekon.model.RegionCatalog
import com.example.ergenekon.model.RegionId
import com.example.ergenekon.model.SaveRecord

/**
 * Local save system backed by SharedPreferences (Android equivalent of LocalStorage).
 *
 * Hardened against missing/corrupted values (ClassCastException, negative/invalid ints),
 * preserves existing records against lower overwrites, caches in memory, and writes
 * asynchronously via apply() so gameplay never blocks on disk I/O.
 */
class SaveRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val lock = Any()

    @Volatile
    private var cachedRecord: SaveRecord? = null

    fun loadRecord(): SaveRecord = synchronized(lock) {
        cachedRecord?.let { return it }
        val loaded = readFromPrefsSafely()
        cachedRecord = loaded
        return loaded
    }

    fun saveRunResult(
        timeSeconds: Int,
        kills: Int,
        level: Int,
    ): SaveOutcome = synchronized(lock) {
        val safeTime = timeSeconds.coerceAtLeast(0)
        val safeKills = kills.coerceAtLeast(0)
        val safeLevel = level.coerceAtLeast(1)

        val prev = cachedRecord ?: readFromPrefsSafely()
        val newBestTime = safeTime > prev.bestTimeSeconds
        val newBestKills = safeKills > prev.bestKills
        val updated = prev.copy(
            bestTimeSeconds = maxOf(prev.bestTimeSeconds, safeTime),
            bestKills = maxOf(prev.bestKills, safeKills),
            highestLevel = maxOf(prev.highestLevel, safeLevel),
            totalRuns = (prev.totalRuns + 1).coerceAtLeast(1),
        )
        cachedRecord = updated

        runCatching {
            prefs.edit {
                putInt(KEY_BEST_TIME, updated.bestTimeSeconds)
                putInt(KEY_BEST_KILLS, updated.bestKills)
                putInt(KEY_HIGHEST_LEVEL, updated.highestLevel)
                putInt(KEY_TOTAL_RUNS, updated.totalRuns)
                putBoolean(KEY_SOUND_ENABLED, updated.soundEnabled)
                putBoolean(KEY_MUSIC_ENABLED, updated.musicEnabled)
                putString(KEY_LANGUAGE, updated.language.code)
                putString(KEY_OWNED_ITEMS, updated.ownedItemIds.joinToString(","))
                putString(KEY_EQUIP_WEAPON, updated.equippedGear.weaponId.orEmpty())
                putString(KEY_EQUIP_ARMOR, updated.equippedGear.armorId.orEmpty())
                putString(KEY_EQUIP_TALISMAN, updated.equippedGear.talismanId.orEmpty())
                putInt(KEY_BESTIARY_KARABURA, updated.bestiaryStats.karaburaKills)
                putInt(KEY_BESTIARY_ALKARISI, updated.bestiaryStats.alkarisiKills)
                putInt(KEY_BESTIARY_GULYABANI, updated.bestiaryStats.gulyabaniKills)
                putInt(KEY_BESTIARY_ELITE, updated.bestiaryStats.eliteKills)
                putBoolean(KEY_TUTORIAL_COMPLETED, updated.tutorialCompleted)
            }
        }

        return SaveOutcome(
            record = updated,
            isNewBestTime = newBestTime,
            isNewBestKills = newBestKills,
        )
    }

    /**
     * Updates best time/kills/level records without incrementing totalRuns (used on stage clear / victory).
     */
    fun saveBestRecordsOnly(
        timeSeconds: Int,
        kills: Int,
        level: Int,
    ): SaveRecord = synchronized(lock) {
        val safeTime = timeSeconds.coerceAtLeast(0)
        val safeKills = kills.coerceAtLeast(0)
        val safeLevel = level.coerceAtLeast(1)

        val prev = cachedRecord ?: readFromPrefsSafely()
        val updated = prev.copy(
            bestTimeSeconds = maxOf(prev.bestTimeSeconds, safeTime),
            bestKills = maxOf(prev.bestKills, safeKills),
            highestLevel = maxOf(prev.highestLevel, safeLevel),
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putInt(KEY_BEST_TIME, updated.bestTimeSeconds)
                putInt(KEY_BEST_KILLS, updated.bestKills)
                putInt(KEY_HIGHEST_LEVEL, updated.highestLevel)
            }
        }
        return updated
    }

    fun setSoundEnabled(enabled: Boolean) = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        cachedRecord = prev.copy(soundEnabled = enabled)
        runCatching {
            prefs.edit { putBoolean(KEY_SOUND_ENABLED, enabled) }
        }
    }

    fun setMusicEnabled(enabled: Boolean) = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        cachedRecord = prev.copy(musicEnabled = enabled)
        runCatching {
            prefs.edit { putBoolean(KEY_MUSIC_ENABLED, enabled) }
        }
    }

    fun setLanguage(language: AppLanguage) = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        cachedRecord = prev.copy(language = language)
        runCatching {
            prefs.edit { putString(KEY_LANGUAGE, language.code) }
        }
    }

    /**
     * Exact-once tutorial completion persistence. Returns true only on the first completion write.
     */
    fun markTutorialCompleted(): Boolean = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        if (prev.tutorialCompleted) return false
        cachedRecord = prev.copy(tutorialCompleted = true)
        runCatching {
            prefs.edit { putBoolean(KEY_TUTORIAL_COMPLETED, true) }
        }
        return true
    }

    /**
     * Saves sanitized touch control preferences without modifying any campaign, gold,
     * mastery, achievement, or inventory keys.
     */
    fun setControlPreferences(preferences: ControlPreferences): ControlPreferences = synchronized(lock) {
        val safe = preferences.sanitized()
        val prev = cachedRecord ?: readFromPrefsSafely()
        cachedRecord = prev.copy(controlPreferences = safe)
        runCatching {
            prefs.edit {
                putString(KEY_CONTROL_JOYSTICK_SIZE, safe.joystickSize.code)
                putFloat(KEY_CONTROL_JOYSTICK_OPACITY, safe.joystickOpacity)
                putString(KEY_CONTROL_JOYSTICK_SIDE, safe.joystickSide.code)
                putString(KEY_CONTROL_SKILL_SIDE, safe.skillButtonSide.code)
            }
        }
        return safe
    }

    /**
     * Restores default touch control layout without touching any progression or tutorial data.
     */
    fun resetControlPreferences(): ControlPreferences = setControlPreferences(ControlPreferences.DEFAULT)

    fun setEquippedGear(equipped: EquippedGear) = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        cachedRecord = prev.copy(equippedGear = equipped)
        runCatching {
            prefs.edit {
                putString(KEY_EQUIP_WEAPON, equipped.weaponId.orEmpty())
                putString(KEY_EQUIP_ARMOR, equipped.armorId.orEmpty())
                putString(KEY_EQUIP_TALISMAN, equipped.talismanId.orEmpty())
            }
        }
    }

    fun grantItemsAndBestiary(
        newItemIds: Collection<String>,
        bestiaryDelta: BestiaryStats,
    ): SaveRecord = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val validNew = newItemIds.filter { GearCatalog.findById(it) != null }
        val updatedOwned = LinkedHashSet<String>(prev.ownedItemIds).apply { addAll(validNew) }
        val updatedBestiary = prev.bestiaryStats + bestiaryDelta
        val updated = prev.copy(
            ownedItemIds = updatedOwned,
            bestiaryStats = updatedBestiary,
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putString(KEY_OWNED_ITEMS, updated.ownedItemIds.joinToString(","))
                putInt(KEY_BESTIARY_KARABURA, updated.bestiaryStats.karaburaKills)
                putInt(KEY_BESTIARY_ALKARISI, updated.bestiaryStats.alkarisiKills)
                putInt(KEY_BESTIARY_GULYABANI, updated.bestiaryStats.gulyabaniKills)
                putInt(KEY_BESTIARY_ELITE, updated.bestiaryStats.eliteKills)
                putInt(KEY_BESTIARY_ROOT_STALKER, updated.bestiaryStats.rootStalkerKills)
                putInt(KEY_BESTIARY_FROST_HOUND, updated.bestiaryStats.frostHoundKills)
                putInt(KEY_BESTIARY_STEPPE_RAIDER, updated.bestiaryStats.steppeRaiderKills)
                putInt(KEY_BESTIARY_SHADOW_WRAITH, updated.bestiaryStats.shadowWraithKills)
                putInt(KEY_BESTIARY_ASH_STALKER, updated.bestiaryStats.ashStalkerKills)
                putInt(KEY_BESTIARY_MAGMA_BRUTE, updated.bestiaryStats.magmaBruteKills)
                putInt(KEY_BESTIARY_EMBER_WRAITH, updated.bestiaryStats.emberWraithKills)
                putInt(KEY_BESTIARY_MIRE_LURKER, updated.bestiaryStats.mireLurkerKills)
                putInt(KEY_BESTIARY_BOG_STALKER, updated.bestiaryStats.bogStalkerKills)
                putInt(KEY_BESTIARY_PLAGUE_WRAITH, updated.bestiaryStats.plagueWraithKills)
                putInt(KEY_BESTIARY_STORM_SENTINEL, updated.bestiaryStats.stormSentinelKills)
                putInt(KEY_BESTIARY_SKY_RAIDER, updated.bestiaryStats.skyRaiderKills)
                putInt(KEY_BESTIARY_THUNDER_SPIRIT, updated.bestiaryStats.thunderSpiritKills)
                putInt(KEY_BESTIARY_ABYSS_GUARD, updated.bestiaryStats.abyssGuardKills)
                putInt(KEY_BESTIARY_SOUL_DEVOURER, updated.bestiaryStats.soulDevourerKills)
                putInt(KEY_BESTIARY_ERLIKS_CHOSEN, updated.bestiaryStats.erliksChosenKills)
            }
        }
        return updated
    }

    /**
     * Marks a region completed, unlocks the next region in sequence, and grants
     * the first-clear reward (item + gold) strictly ONCE per region.
     */
    fun recordRegionCleared(
        regionId: RegionId,
        bonusGold: Int = 0,
    ): RegionClearOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val regionDef = RegionCatalog.get(regionId)
        val isFirstClear = !prev.claimedFirstClearIds.contains(regionId.code)

        val updatedUnlocked = LinkedHashSet<String>(prev.unlockedRegionIds).apply {
            add(RegionId.KARA_ORMAN.code)
            add(regionId.code)
            regionId.next?.let { add(it.code) }
        }
        val updatedCompleted = LinkedHashSet<String>(prev.completedRegionIds).apply {
            add(regionId.code)
        }
        val updatedClaimed = LinkedHashSet<String>(prev.claimedFirstClearIds)
        val updatedOwned = LinkedHashSet<String>(prev.ownedItemIds)
        var grantedGold = bonusGold.coerceAtLeast(0)
        var firstClearItemId: String? = null

        if (isFirstClear) {
            updatedClaimed.add(regionId.code)
            val reward = regionDef.firstClearReward
            grantedGold += reward.goldAmount
            if (GearCatalog.findById(reward.itemId) != null && !updatedOwned.contains(reward.itemId)) {
                updatedOwned.add(reward.itemId)
                firstClearItemId = reward.itemId
            }
        }

        val achievedCampaignVictory = prev.meta.campaignVictoryAchieved || regionId == RegionId.ERLIKIN_TAHTI
        val updatedMeta = prev.meta.copy(
            totalGoldEarned = safeAddNonNegative(prev.meta.totalGoldEarned, grantedGold),
            campaignVictoryAchieved = achievedCampaignVictory,
        )
        val reconciledRelics = MetaProgressionEngine.computeUnlockedRelics(updatedMeta, updatedCompleted)
        val finalMeta = updatedMeta.copy(unlockedRelicIds = reconciledRelics)
        val updated = prev.copy(
            ownedItemIds = updatedOwned,
            unlockedRegionIds = updatedUnlocked,
            completedRegionIds = updatedCompleted,
            claimedFirstClearIds = updatedClaimed,
            gold = safeAddNonNegative(prev.gold, grantedGold),
            meta = finalMeta,
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putString(KEY_OWNED_ITEMS, updated.ownedItemIds.joinToString(","))
                putString(KEY_UNLOCKED_REGIONS, updated.unlockedRegionIds.joinToString(","))
                putString(KEY_COMPLETED_REGIONS, updated.completedRegionIds.joinToString(","))
                putString(KEY_CLAIMED_FIRST_CLEARS, updated.claimedFirstClearIds.joinToString(","))
                putInt(KEY_GOLD, updated.gold)
                putInt(KEY_META_GOLD_EARNED, updated.meta.totalGoldEarned)
                putBoolean(KEY_META_CAMPAIGN_VICTORY, updated.meta.campaignVictoryAchieved)
                putString(KEY_META_UNLOCKED_RELICS, updated.meta.unlockedRelicIds.joinToString(",") { it.name })
            }
        }
        return RegionClearOutcome(
            record = updated,
            isFirstClear = isFirstClear,
            grantedGold = grantedGold,
            firstClearItemId = firstClearItemId,
            unlockedNextRegion = regionId.next,
        )
    }

    /**
     * Atomically purchases the next rank of a permanent Ancestral Talent if Gold is
     * sufficient and the talent is below max rank. Never allows negative Gold or over-max ranks.
     */
    fun purchaseTalent(id: TalentId): TalentPurchaseOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val currentRank = prev.meta.rankOf(id)
        val cost = id.costForNextRank(currentRank)
            ?: return TalentPurchaseOutcome(prev, purchased = false, reason = TalentPurchaseError.MAX_RANK)
        if (prev.gold < cost) {
            return TalentPurchaseOutcome(prev, purchased = false, reason = TalentPurchaseError.INSUFFICIENT_GOLD)
        }
        val nextRanks = LinkedHashMap<TalentId, Int>(prev.meta.talentRanks).apply {
            put(id, (currentRank + 1).coerceAtMost(id.maxRank))
        }
        val nextGold = (prev.gold - cost).coerceAtLeast(0)
        val nextMeta = prev.meta.copy(
            talentRanks = nextRanks,
            totalGoldSpent = safeAddNonNegative(prev.meta.totalGoldSpent, cost),
        )
        val updated = prev.copy(gold = nextGold, meta = nextMeta)
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putInt(KEY_GOLD, updated.gold)
                putString(KEY_META_TALENT_RANKS, encodeTalentRanks(updated.meta.talentRanks))
                putInt(KEY_META_GOLD_SPENT, updated.meta.totalGoldSpent)
            }
        }
        return TalentPurchaseOutcome(updated, purchased = true, spentGold = cost)
    }

    /**
     * Equips or unequips an unlocked Ancient Relic respecting the current max slot limit.
     */
    fun toggleRelicEquip(id: RelicId): RelicEquipOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        if (!prev.meta.unlockedRelicIds.contains(id)) {
            return RelicEquipOutcome(prev, changed = false, isEquipped = false, slotsFull = false)
        }
        val currentEquipped = prev.meta.equippedRelicIds
        val nextEquipped: List<RelicId>
        val nowEquipped: Boolean
        if (currentEquipped.contains(id)) {
            nextEquipped = currentEquipped.filterNot { it == id }
            nowEquipped = false
        } else {
            if (currentEquipped.size >= prev.meta.maxRelicSlots) {
                return RelicEquipOutcome(prev, changed = false, isEquipped = false, slotsFull = true)
            }
            nextEquipped = ArrayList<RelicId>(currentEquipped.size + 1).apply {
                addAll(currentEquipped)
                add(id)
            }
            nowEquipped = true
        }
        val sanitized = MetaProgressionEngine.sanitizeEquippedRelics(
            rawEquipped = nextEquipped,
            unlocked = prev.meta.unlockedRelicIds,
            maxSlots = prev.meta.maxRelicSlots,
        )
        val updated = prev.copy(meta = prev.meta.copy(equippedRelicIds = sanitized))
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putString(KEY_META_EQUIPPED_RELICS, sanitized.joinToString(",") { it.name })
            }
        }
        return RelicEquipOutcome(updated, changed = true, isEquipped = nowEquipped, slotsFull = false)
    }

    /**
     * Records permanent run statistics (kills, combo, bosses, evolved weapons, victories)
     * and unlocks any newly qualified Ancient Relics atomically with no duplicates.
     */
    fun recordRunMetaProgress(
        killsDelta: Int,
        maxCombo: Int,
        bossesDefeatedDelta: Int,
        evolvedWeaponIds: Collection<String>,
        isRegionVictory: Boolean = false,
        wasCursedVictory: Boolean = false,
        goldEarnedDelta: Int = 0,
    ): MetaRunUpdateOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val prevMeta = prev.meta
        val safeKillsDelta = killsDelta.coerceAtLeast(0)
        val safeBossDelta = bossesDefeatedDelta.coerceAtLeast(0)
        val safeGoldDelta = goldEarnedDelta.coerceAtLeast(0)
        val mergedEvolved = LinkedHashSet<String>(prevMeta.evolvedWeaponIds).apply {
            evolvedWeaponIds.forEach { if (it.isNotBlank()) add(it) }
        }
        val intermediate = prevMeta.copy(
            totalVictories = safeAddNonNegative(prevMeta.totalVictories, if (isRegionVictory) 1 else 0),
            bossVictories = safeAddNonNegative(prevMeta.bossVictories, safeBossDelta),
            cursedVictories = safeAddNonNegative(prevMeta.cursedVictories, if (isRegionVictory && wasCursedVictory) 1 else 0),
            lifetimeKills = safeAddNonNegative(prevMeta.lifetimeKills, safeKillsDelta),
            highestCombo = maxOf(prevMeta.highestCombo, maxCombo.coerceAtLeast(0)),
            evolvedWeaponIds = mergedEvolved,
            totalGoldEarned = safeAddNonNegative(prevMeta.totalGoldEarned, safeGoldDelta),
        )
        val allUnlocked = MetaProgressionEngine.computeUnlockedRelics(intermediate, prev.completedRegionIds)
        val newlyUnlocked = allUnlocked.filter { !prevMeta.unlockedRelicIds.contains(it) }
        val finalMeta = intermediate.copy(unlockedRelicIds = allUnlocked)
        val updated = prev.copy(meta = finalMeta)
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putInt(KEY_META_TOTAL_VICTORIES, finalMeta.totalVictories)
                putInt(KEY_META_BOSS_VICTORIES, finalMeta.bossVictories)
                putInt(KEY_META_CURSED_VICTORIES, finalMeta.cursedVictories)
                putInt(KEY_META_LIFETIME_KILLS, finalMeta.lifetimeKills)
                putInt(KEY_META_HIGHEST_COMBO, finalMeta.highestCombo)
                putString(KEY_META_EVOLVED_WEAPONS, finalMeta.evolvedWeaponIds.joinToString(","))
                putString(KEY_META_UNLOCKED_RELICS, finalMeta.unlockedRelicIds.joinToString(",") { it.name })
                putInt(KEY_META_GOLD_EARNED, finalMeta.totalGoldEarned)
            }
        }
        return MetaRunUpdateOutcome(record = updated, newlyUnlockedRelicIds = newlyUnlocked)
    }

    /**
     * Claims a completed achievement's Gold reward strictly ONCE.
     */
    fun claimAchievementReward(id: AchievementId): AchievementClaimOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        if (prev.meta.claimedAchievementIds.contains(id)) {
            return AchievementClaimOutcome(prev, claimed = false, grantedGold = 0)
        }
        val snapshots = MetaProgressionEngine.evaluateAchievements(prev.meta, prev.completedRegionIds)
        val target = snapshots.firstOrNull { it.definition.id == id }
        if (target == null || target.current < target.target) {
            return AchievementClaimOutcome(prev, claimed = false, grantedGold = 0)
        }
        val reward = id.goldReward.coerceAtLeast(0)
        val nextClaimed = LinkedHashSet<AchievementId>(prev.meta.claimedAchievementIds).apply { add(id) }
        val nextMeta = prev.meta.copy(
            claimedAchievementIds = nextClaimed,
            achievementGoldClaimed = safeAddNonNegative(prev.meta.achievementGoldClaimed, reward),
            totalGoldEarned = safeAddNonNegative(prev.meta.totalGoldEarned, reward),
        )
        val updated = prev.copy(
            gold = safeAddNonNegative(prev.gold, reward),
            meta = nextMeta,
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putInt(KEY_GOLD, updated.gold)
                putString(KEY_META_CLAIMED_ACHIEVEMENTS, nextClaimed.joinToString(",") { it.name })
                putInt(KEY_META_ACHIEVEMENT_GOLD_CLAIMED, nextMeta.achievementGoldClaimed)
                putInt(KEY_META_GOLD_EARNED, nextMeta.totalGoldEarned)
            }
        }
        return AchievementClaimOutcome(updated, claimed = true, grantedGold = reward)
    }

    /**
     * Checks strictly whether Endless Survival is unlocked (requires Region 8 / campaign victory).
     */
    fun isEndlessUnlocked(record: SaveRecord = loadRecord()): Boolean =
        record.meta.campaignVictoryAchieved ||
            record.completedRegionIds.contains(RegionId.ERLIKIN_TAHTI.code)

    /**
     * Records a completed Ancestors' Trial strictly once for first-clear reward per trial+difficulty.
     * Failed trials MUST NOT call this method — they award zero completion reward.
     */
    fun recordTrialCompleted(
        trialId: TrialId,
        difficulty: TrialDifficulty,
        timeSeconds: Int,
        kills: Int,
    ): TrialCompletionOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val safeTime = timeSeconds.coerceAtLeast(0)
        val safeKills = kills.coerceAtLeast(0)
        val def = TrialCatalog.get(trialId)
        val rewardKey = TrialCatalog.rewardKey(trialId, difficulty)

        val isFirstClearForTier = !prev.claimedTrialRewardIds.contains(rewardKey)
        val grantedGold = if (isFirstClearForTier) {
            def.firstClearGoldFor(difficulty)
        } else {
            def.replayGoldFor(difficulty)
        }

        val updatedCompletedTrials = LinkedHashSet<String>(prev.completedTrialIds).apply {
            add(trialId.name)
        }
        val updatedClaimedRewards = LinkedHashSet<String>(prev.claimedTrialRewardIds).apply {
            if (isFirstClearForTier) add(rewardKey)
        }

        val updatedBestTimes = LinkedHashMap<String, Int>(prev.trialBestTimes)
        val prevBestTime = updatedBestTimes[rewardKey]
        val isNewBestTime = safeTime > 0 && (prevBestTime == null || safeTime < prevBestTime)
        if (isNewBestTime) {
            updatedBestTimes[rewardKey] = safeTime
        }

        val updatedBestKills = LinkedHashMap<String, Int>(prev.trialBestKills)
        val prevBestKill = updatedBestKills[rewardKey] ?: 0
        if (safeKills > prevBestKill) {
            updatedBestKills[rewardKey] = safeKills
        }

        val updatedMeta = prev.meta.copy(
            totalGoldEarned = safeAddNonNegative(prev.meta.totalGoldEarned, grantedGold),
            completedTrialCount = updatedCompletedTrials.size,
        )
        val updated = prev.copy(
            gold = safeAddNonNegative(prev.gold, grantedGold),
            meta = updatedMeta,
            completedTrialIds = updatedCompletedTrials,
            claimedTrialRewardIds = updatedClaimedRewards,
            trialBestTimes = updatedBestTimes,
            trialBestKills = updatedBestKills,
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putInt(KEY_GOLD, updated.gold)
                putInt(KEY_META_GOLD_EARNED, updated.meta.totalGoldEarned)
                putString(KEY_COMPLETED_TRIAL_IDS, updatedCompletedTrials.joinToString(","))
                putString(KEY_CLAIMED_TRIAL_REWARDS, updatedClaimedRewards.joinToString(","))
                putString(KEY_TRIAL_BEST_TIMES, encodeStringIntMap(updatedBestTimes))
                putString(KEY_TRIAL_BEST_KILLS, encodeStringIntMap(updatedBestKills))
            }
        }
        return TrialCompletionOutcome(
            record = updated,
            wasFirstClear = isFirstClearForTier,
            grantedGold = grantedGold,
            isNewBestTime = isNewBestTime,
        )
    }

    /**
     * Persists Endless Survival personal bests and grants exact-once wave milestones
     * plus a strictly capped completion bonus (prevents unlimited gold farming).
     * Never inflates campaign totalRuns.
     */
    fun recordEndlessResult(
        timeSeconds: Int,
        waveReached: Int,
        kills: Int,
        eliteKills: Int,
        bossesDefeated: Int,
        level: Int,
        weaponsEvolved: Int,
    ): EndlessSaveOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val prevEnd = prev.endlessBestRecord
        val safeTime = timeSeconds.coerceAtLeast(0)
        val safeWave = waveReached.coerceAtLeast(1)
        val safeKills = kills.coerceAtLeast(0)
        val safeElites = eliteKills.coerceAtLeast(0)
        val safeBosses = bossesDefeated.coerceAtLeast(0)
        val safeLevel = level.coerceAtLeast(1)
        val safeEvolved = weaponsEvolved.coerceAtLeast(0)

        val isNewBestTime = safeTime > prevEnd.bestTimeSeconds
        val isNewBestWave = safeWave > prevEnd.bestWave
        val isNewBestKills = safeKills > prevEnd.bestKills
        val isNewBestBosses = safeBosses > prevEnd.bestBossesDefeated

        val updatedMilestones = LinkedHashSet<Int>(prevEnd.claimedMilestones)
        val newlyClaimed = ArrayList<Int>()
        var milestoneGold = 0
        for ((milestoneWave, reward) in EndlessMilestones.waveRewards) {
            if (safeWave >= milestoneWave && updatedMilestones.add(milestoneWave)) {
                newlyClaimed.add(milestoneWave)
                milestoneGold = safeAddNonNegative(milestoneGold, reward)
            }
        }
        val runCompletionGold = EndlessMilestones.completionGoldForWave(safeWave)
        val totalGrantedGold = safeAddNonNegative(milestoneGold, runCompletionGold)

        val updatedEnd = EndlessBestRecord(
            bestTimeSeconds = maxOf(prevEnd.bestTimeSeconds, safeTime),
            bestWave = maxOf(prevEnd.bestWave, safeWave),
            bestKills = maxOf(prevEnd.bestKills, safeKills),
            bestEliteKills = maxOf(prevEnd.bestEliteKills, safeElites),
            bestBossesDefeated = maxOf(prevEnd.bestBossesDefeated, safeBosses),
            highestLevel = maxOf(prevEnd.highestLevel, safeLevel),
            bestWeaponsEvolved = maxOf(prevEnd.bestWeaponsEvolved, safeEvolved),
            runsCount = safeAddNonNegative(prevEnd.runsCount, 1),
            claimedMilestones = updatedMilestones,
        )

        val updatedMeta = prev.meta.copy(
            totalGoldEarned = safeAddNonNegative(prev.meta.totalGoldEarned, totalGrantedGold),
            endlessBestWave = updatedEnd.bestWave,
            endlessBestBosses = updatedEnd.bestBossesDefeated,
            endlessBestTimeSeconds = updatedEnd.bestTimeSeconds,
        )
        val updated = prev.copy(
            gold = safeAddNonNegative(prev.gold, totalGrantedGold),
            meta = updatedMeta,
            endlessBestRecord = updatedEnd,
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putInt(KEY_GOLD, updated.gold)
                putInt(KEY_META_GOLD_EARNED, updated.meta.totalGoldEarned)
                putInt(KEY_ENDLESS_BEST_TIME, updatedEnd.bestTimeSeconds)
                putInt(KEY_ENDLESS_BEST_WAVE, updatedEnd.bestWave)
                putInt(KEY_ENDLESS_BEST_KILLS, updatedEnd.bestKills)
                putInt(KEY_ENDLESS_BEST_ELITES, updatedEnd.bestEliteKills)
                putInt(KEY_ENDLESS_BEST_BOSSES, updatedEnd.bestBossesDefeated)
                putInt(KEY_ENDLESS_HIGHEST_LEVEL, updatedEnd.highestLevel)
                putInt(KEY_ENDLESS_BEST_EVOLVED, updatedEnd.bestWeaponsEvolved)
                putInt(KEY_ENDLESS_RUNS_COUNT, updatedEnd.runsCount)
                putString(KEY_ENDLESS_CLAIMED_MILESTONES, updatedMilestones.sorted().joinToString(","))
            }
        }
        return EndlessSaveOutcome(
            record = updated,
            milestoneGoldGranted = milestoneGold,
            runCompletionGoldGranted = runCompletionGold,
            newMilestonesClaimed = newlyClaimed,
            isNewBestTime = isNewBestTime,
            isNewBestWave = isNewBestWave,
            isNewBestKills = isNewBestKills,
            isNewBestBosses = isNewBestBosses,
        )
    }

    // =========================================================================
    // Phase 13: Playable Hero Classes, Mastery & Best Records Persistence
    // =========================================================================

    fun selectHeroClass(classId: HeroClassId): SaveRecord = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val reconciledUnlocks = ClassMasterySystem.computeUnlockedClasses(
            existingUnlocked = prev.unlockedClassIds,
            meta = prev.meta,
            completedRegionCodes = prev.completedRegionIds,
        )
        if (!reconciledUnlocks.contains(classId)) return prev
        val updatedMeta = prev.meta.copy(unlockedClassCount = reconciledUnlocks.size)
        val updated = prev.copy(
            selectedClassId = classId,
            unlockedClassIds = reconciledUnlocks,
            meta = updatedMeta,
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putString(KEY_SELECTED_CLASS_ID, classId.name)
                putString(KEY_UNLOCKED_CLASS_IDS, reconciledUnlocks.joinToString(",") { it.name })
            }
        }
        return updated
    }

    fun selectMasteryUpgrade(classId: HeroClassId, level: Int, upgradeId: String): SaveRecord = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val cur = prev.classMasteryMap[classId] ?: ClassMasteryProgress()
        if (level !in 1..cur.level) return prev
        val opt = HeroClassCatalog.findUpgrade(classId, upgradeId) ?: return prev
        if (opt.level != level) return prev

        val updatedChoices = LinkedHashMap<Int, String>(cur.selectedUpgrades)
        updatedChoices[level] = opt.id
        val updatedMap = LinkedHashMap<HeroClassId, ClassMasteryProgress>(prev.classMasteryMap)
        updatedMap[classId] = cur.copy(selectedUpgrades = updatedChoices)

        val updated = prev.copy(classMasteryMap = updatedMap)
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putString(KEY_CLASS_MASTERY_UPGRADES, encodeMasteryUpgrades(updatedMap))
            }
        }
        return updated
    }

    /**
     * Strictly idempotent mastery XP grant and per-class record update.
     * Uses a persistent bounded ledger of the most recent [MAX_PROCESSED_CLASS_TOKENS] unique event tokens.
     * A duplicate non-blank [runToken] returns the exact existing record with ZERO mutations.
     *
     * [kills] is the incremental kill delta used strictly for Mastery XP calculation.
     * [totalRunKills] is the cumulative run kill count stored in [ClassBestRecord.bestKills].
     */
    fun recordClassRunProgress(
        classId: HeroClassId,
        runToken: String,
        timeSeconds: Int,
        kills: Int,
        wave: Int,
        stageCleared: Int,
        elitesKilled: Int,
        bossesDefeated: Int,
        regionsCleared: Int,
        isVictory: Boolean,
        trialCleared: Boolean,
        endlessWaveReached: Int,
        totalRunKills: Int = kills,
    ): ClassRunOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val prevMastery = prev.classMasteryMap[classId] ?: ClassMasteryProgress()
        val cleanToken = runToken.trim()

        // Strictly idempotent: duplicate event token has ZERO effect on ANY state.
        if (cleanToken.isNotEmpty() && prev.processedClassTokens.contains(cleanToken)) {
            return ClassRunOutcome(
                record = prev,
                masteryXpGranted = 0,
                newLevel = prevMastery.level,
                leveledUp = false,
                duplicatePrevented = true,
            )
        }

        val masteryXpGranted = ClassMasterySystem.calculateRunMasteryXp(
            kills = kills,
            elitesKilled = elitesKilled,
            bossesDefeated = bossesDefeated,
            regionsCleared = regionsCleared,
            trialCleared = trialCleared,
            endlessWaveReached = endlessWaveReached,
        )

        val nextXp = safeAddNonNegative(prevMastery.xp, masteryXpGranted)
            .coerceAtMost(ClassMasterySystem.MAX_TOTAL_MASTERY_XP)
        val nextLevel = ClassMasterySystem.levelForXp(nextXp)
        val updatedMasteryMap = LinkedHashMap<HeroClassId, ClassMasteryProgress>(prev.classMasteryMap)
        updatedMasteryMap[classId] = prevMastery.copy(xp = nextXp, level = nextLevel)

        val safeCumulativeKills = maxOf(kills.coerceAtLeast(0), totalRunKills.coerceAtLeast(0))
        val prevRec = prev.classBestRecords[classId] ?: ClassBestRecord()
        val updatedRec = ClassBestRecord(
            bestTimeSeconds = maxOf(prevRec.bestTimeSeconds, timeSeconds.coerceAtLeast(0)),
            bestKills = maxOf(prevRec.bestKills, safeCumulativeKills),
            bestWave = maxOf(prevRec.bestWave, wave.coerceAtLeast(0)),
            bestStageCleared = maxOf(prevRec.bestStageCleared, stageCleared.coerceAtLeast(0)),
            victories = safeAddNonNegative(prevRec.victories, if (isVictory) 1 else 0),
            elitesKilled = safeAddNonNegative(prevRec.elitesKilled, elitesKilled.coerceAtLeast(0)),
            trialsCompleted = safeAddNonNegative(prevRec.trialsCompleted, if (trialCleared) 1 else 0),
        )
        val updatedRecords = LinkedHashMap<HeroClassId, ClassBestRecord>(prev.classBestRecords)
        updatedRecords[classId] = updatedRec

        val nextLedger = if (cleanToken.isNotEmpty()) {
            appendBoundedToken(prev.processedClassTokens, cleanToken)
        } else {
            prev.processedClassTokens
        }

        val reconciledUnlocks = ClassMasterySystem.computeUnlockedClasses(
            existingUnlocked = prev.unlockedClassIds,
            meta = prev.meta,
            completedRegionCodes = prev.completedRegionIds,
        )
        val masteredCount = HeroClassId.entries.count { (updatedMasteryMap[it]?.level ?: 0) >= 5 }
        val victoryIds = updatedRecords.filter { it.value.victories > 0 }.keys.map { it.name }.toSet()
        val eliteIds = updatedRecords.filter { it.value.elitesKilled > 0 }.keys.map { it.name }.toSet()
        val trialIds = updatedRecords.filter { it.value.trialsCompleted > 0 }.keys.map { it.name }.toSet()

        val updatedMeta = prev.meta.copy(
            unlockedClassCount = reconciledUnlocks.size,
            masteredClassCount = masteredCount,
            classVictoryIds = victoryIds,
            classEliteIds = eliteIds,
            classTrialIds = trialIds,
        )
        val updated = prev.copy(
            unlockedClassIds = reconciledUnlocks,
            classMasteryMap = updatedMasteryMap,
            classBestRecords = updatedRecords,
            meta = updatedMeta,
            processedClassTokens = nextLedger,
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putString(KEY_UNLOCKED_CLASS_IDS, reconciledUnlocks.joinToString(",") { it.name })
                putString(KEY_CLASS_MASTERY_XP, encodeMasteryXp(updatedMasteryMap))
                putString(KEY_CLASS_BEST_RECORDS, encodeClassBestRecords(updatedRecords))
                putString(KEY_PROCESSED_CLASS_TOKENS, nextLedger.joinToString(TOKEN_SEPARATOR))
                if (cleanToken.isNotEmpty()) {
                    putString(KEY_LAST_MASTERY_RUN_TOKEN, cleanToken)
                }
            }
        }
        return ClassRunOutcome(
            record = updated,
            masteryXpGranted = masteryXpGranted,
            newLevel = nextLevel,
            leveledUp = nextLevel > prevMastery.level,
            duplicatePrevented = false,
        )
    }

    // =========================================================================
    // Phase 14: Class Mastery Trials, Legendary Skill Mods & Class Relics
    // =========================================================================

    fun selectLegendarySkillMod(classId: HeroClassId, modId: LegendarySkillModId?): SaveRecord = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        if (modId != null && modId.classId != classId) return prev
        val nextMods = LinkedHashMap<HeroClassId, LegendarySkillModId>(prev.selectedLegendaryMods)
        if (modId == null) {
            nextMods.remove(classId)
        } else {
            nextMods[classId] = modId
        }
        val updated = prev.copy(selectedLegendaryMods = nextMods)
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putString(KEY_SELECTED_LEGENDARY_MODS, encodeLegendaryMods(nextMods))
            }
        }
        return updated
    }

    /**
     * Records completion of a Class Mastery Trial with exact-once reward gold per (trialId, difficulty)
     * and unlocks the class's unique Relic strictly once when all 4 trials for that class are cleared.
     */
    fun recordMasteryTrialCompleted(
        trialId: MasteryTrialId,
        difficulty: TrialDifficulty,
        timeSeconds: Int,
        runToken: String = "",
    ): MasteryTrialSaveOutcome = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        val cleanToken = runToken.trim()
        if (cleanToken.isNotEmpty() && prev.processedClassTokens.contains(cleanToken)) {
            return MasteryTrialSaveOutcome(
                record = prev,
                wasFirstClear = false,
                grantedGold = 0,
                unlockedClassRelicId = null,
                duplicatePrevented = true,
            )
        }

        val def = MasteryTrialCatalog.get(trialId)
        val tierKey = trialId.rewardKey(difficulty)
        val baseKey = trialId.name
        val alreadyClaimed = prev.claimedMasteryRewardIds.contains(tierKey)
        val grantedGold = if (alreadyClaimed) 0 else def.goldRewardFor(difficulty)

        val nextCompleted = LinkedHashSet<String>(prev.completedMasteryTrialIds).apply {
            add(baseKey)
            add(tierKey)
        }
        val nextClaimed = LinkedHashSet<String>(prev.claimedMasteryRewardIds).apply {
            add(tierKey)
        }
        val safeTime = timeSeconds.coerceAtLeast(0)
        val nextBestTimes = LinkedHashMap<String, Int>(prev.masteryTrialBestTimes)
        val prevBest = nextBestTimes[tierKey]
        if (prevBest == null || (safeTime > 0 && (prevBest == 0 || safeTime < prevBest))) {
            nextBestTimes[tierKey] = safeTime
        }

        val nextGold = safeAddNonNegative(prev.gold, grantedGold)
        val nextEarned = safeAddNonNegative(prev.meta.totalGoldEarned, grantedGold)

        // Unlock unique class relic strictly once when all 4 mastery trials of that class are cleared
        val classTrials = MasteryTrialId.forClass(trialId.classId)
        val allFourCleared = classTrials.all { nextCompleted.contains(it.name) }
        val classRelic = MasteryTrialId.relicForClass(trialId.classId)
        var newlyUnlockedRelic: RelicId? = null
        val nextUnlockedRelics = LinkedHashSet<RelicId>(prev.meta.unlockedRelicIds)
        if (allFourCleared && nextUnlockedRelics.add(classRelic)) {
            newlyUnlockedRelic = classRelic
        }

        val nextLedger = if (cleanToken.isNotEmpty()) {
            appendBoundedToken(prev.processedClassTokens, cleanToken)
        } else {
            prev.processedClassTokens
        }

        val updatedMeta = prev.meta.copy(
            totalGoldEarned = nextEarned,
            unlockedRelicIds = nextUnlockedRelics,
        )
        val updated = prev.copy(
            gold = nextGold,
            meta = updatedMeta,
            completedMasteryTrialIds = nextCompleted,
            claimedMasteryRewardIds = nextClaimed,
            masteryTrialBestTimes = nextBestTimes,
            processedClassTokens = nextLedger,
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putInt(KEY_GOLD, updated.gold)
                putInt(KEY_META_GOLD_EARNED, updatedMeta.totalGoldEarned)
                putString(KEY_META_UNLOCKED_RELICS, nextUnlockedRelics.joinToString(",") { it.name })
                putString(KEY_COMPLETED_MASTERY_TRIALS, nextCompleted.joinToString(","))
                putString(KEY_CLAIMED_MASTERY_REWARDS, nextClaimed.joinToString(","))
                putString(KEY_MASTERY_TRIAL_BEST_TIMES, encodeStringIntMap(nextBestTimes))
                putString(KEY_PROCESSED_CLASS_TOKENS, nextLedger.joinToString(TOKEN_SEPARATOR))
            }
        }
        return MasteryTrialSaveOutcome(
            record = updated,
            wasFirstClear = !alreadyClaimed,
            grantedGold = grantedGold,
            unlockedClassRelicId = newlyUnlockedRelic,
            duplicatePrevented = false,
        )
    }

    private fun readFromPrefsSafely(): SaveRecord {
        val langRaw = runCatching { prefs.getString(KEY_LANGUAGE, null) }.getOrNull()
        val ownedRaw = runCatching { prefs.getString(KEY_OWNED_ITEMS, null) }.getOrNull()
        val ownedSet = if (ownedRaw.isNullOrBlank()) {
            GearCatalog.defaultOwnedIds
        } else {
            val parsed = ownedRaw.split(",")
                .map { it.trim() }
                .filter { GearCatalog.findById(it) != null }
                .toMutableSet()
            parsed.addAll(GearCatalog.defaultOwnedIds)
            parsed
        }

        val wId = runCatching { prefs.getString(KEY_EQUIP_WEAPON, null) }.getOrNull()
            ?.takeIf { it.isNotBlank() && ownedSet.contains(it) }
        val aId = runCatching { prefs.getString(KEY_EQUIP_ARMOR, null) }.getOrNull()
            ?.takeIf { it.isNotBlank() && ownedSet.contains(it) }
        val tId = runCatching { prefs.getString(KEY_EQUIP_TALISMAN, null) }.getOrNull()
            ?.takeIf { it.isNotBlank() && ownedSet.contains(it) }

        val equipped = if (!prefs.contains(KEY_EQUIP_WEAPON) && !prefs.contains(KEY_EQUIP_ARMOR) && !prefs.contains(KEY_EQUIP_TALISMAN)) {
            EquippedGear(weaponId = GearCatalog.STARTER_WEAPON_ID, armorId = GearCatalog.STARTER_ARMOR_ID, talismanId = null)
        } else {
            EquippedGear(weaponId = wId, armorId = aId, talismanId = tId)
        }

        val unlockedRaw = runCatching { prefs.getString(KEY_UNLOCKED_REGIONS, null) }.getOrNull()
        val unlockedSet = if (unlockedRaw.isNullOrBlank()) {
            RegionCatalog.defaultUnlockedIds().toMutableSet()
        } else {
            val parsed = unlockedRaw.split(",")
                .mapNotNull { RegionId.fromCode(it)?.code }
                .toMutableSet()
            parsed.add(RegionId.KARA_ORMAN.code)
            parsed
        }

        val completedRaw = runCatching { prefs.getString(KEY_COMPLETED_REGIONS, null) }.getOrNull()
        val completedSet = if (completedRaw.isNullOrBlank()) {
            emptySet()
        } else {
            completedRaw.split(",")
                .mapNotNull { RegionId.fromCode(it)?.code }
                .toSet()
        }
        // Reconcile migrated/partial saves so every completed region & its successor are unlocked
        completedSet.forEach { code ->
            unlockedSet.add(code)
            RegionId.fromCode(code)?.next?.let { unlockedSet.add(it.code) }
        }

        val claimedRaw = runCatching { prefs.getString(KEY_CLAIMED_FIRST_CLEARS, null) }.getOrNull()
        val claimedSet = if (claimedRaw.isNullOrBlank()) {
            emptySet()
        } else {
            claimedRaw.split(",")
                .mapNotNull { RegionId.fromCode(it)?.code }
                .toSet()
        }

        val talentRanksRaw = runCatching { prefs.getString(KEY_META_TALENT_RANKS, null) }.getOrNull()
        val talentRanks = decodeTalentRanks(talentRanksRaw)

        val unlockedRelicsRaw = runCatching { prefs.getString(KEY_META_UNLOCKED_RELICS, null) }.getOrNull()
        val unlockedRelics = if (unlockedRelicsRaw.isNullOrBlank()) {
            emptySet()
        } else {
            unlockedRelicsRaw.split(",").mapNotNull { RelicId.fromName(it) }.toCollection(LinkedHashSet())
        }

        val evolvedRaw = runCatching { prefs.getString(KEY_META_EVOLVED_WEAPONS, null) }.getOrNull()
        val evolvedSet = if (evolvedRaw.isNullOrBlank()) {
            emptySet()
        } else {
            evolvedRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toCollection(LinkedHashSet())
        }

        val claimedAchRaw = runCatching { prefs.getString(KEY_META_CLAIMED_ACHIEVEMENTS, null) }.getOrNull()
        val claimedAchSet = if (claimedAchRaw.isNullOrBlank()) {
            emptySet()
        } else {
            claimedAchRaw.split(",").mapNotNull { AchievementId.fromName(it) }.toCollection(LinkedHashSet())
        }

        val bestiaryStats = BestiaryStats(
            karaburaKills = readIntSafely(KEY_BESTIARY_KARABURA, defaultValue = 0, minValue = 0),
            alkarisiKills = readIntSafely(KEY_BESTIARY_ALKARISI, defaultValue = 0, minValue = 0),
            gulyabaniKills = readIntSafely(KEY_BESTIARY_GULYABANI, defaultValue = 0, minValue = 0),
            eliteKills = readIntSafely(KEY_BESTIARY_ELITE, defaultValue = 0, minValue = 0),
            rootStalkerKills = readIntSafely(KEY_BESTIARY_ROOT_STALKER, defaultValue = 0, minValue = 0),
            frostHoundKills = readIntSafely(KEY_BESTIARY_FROST_HOUND, defaultValue = 0, minValue = 0),
            steppeRaiderKills = readIntSafely(KEY_BESTIARY_STEPPE_RAIDER, defaultValue = 0, minValue = 0),
            shadowWraithKills = readIntSafely(KEY_BESTIARY_SHADOW_WRAITH, defaultValue = 0, minValue = 0),
            ashStalkerKills = readIntSafely(KEY_BESTIARY_ASH_STALKER, defaultValue = 0, minValue = 0),
            magmaBruteKills = readIntSafely(KEY_BESTIARY_MAGMA_BRUTE, defaultValue = 0, minValue = 0),
            emberWraithKills = readIntSafely(KEY_BESTIARY_EMBER_WRAITH, defaultValue = 0, minValue = 0),
            mireLurkerKills = readIntSafely(KEY_BESTIARY_MIRE_LURKER, defaultValue = 0, minValue = 0),
            bogStalkerKills = readIntSafely(KEY_BESTIARY_BOG_STALKER, defaultValue = 0, minValue = 0),
            plagueWraithKills = readIntSafely(KEY_BESTIARY_PLAGUE_WRAITH, defaultValue = 0, minValue = 0),
            stormSentinelKills = readIntSafely(KEY_BESTIARY_STORM_SENTINEL, defaultValue = 0, minValue = 0),
            skyRaiderKills = readIntSafely(KEY_BESTIARY_SKY_RAIDER, defaultValue = 0, minValue = 0),
            thunderSpiritKills = readIntSafely(KEY_BESTIARY_THUNDER_SPIRIT, defaultValue = 0, minValue = 0),
            abyssGuardKills = readIntSafely(KEY_BESTIARY_ABYSS_GUARD, defaultValue = 0, minValue = 0),
            soulDevourerKills = readIntSafely(KEY_BESTIARY_SOUL_DEVOURER, defaultValue = 0, minValue = 0),
            erliksChosenKills = readIntSafely(KEY_BESTIARY_ERLIKS_CHOSEN, defaultValue = 0, minValue = 0),
        )

        val migratedCampaignVictory = readBooleanSafely(KEY_META_CAMPAIGN_VICTORY, defaultValue = false) ||
            completedSet.contains(RegionId.ERLIKIN_TAHTI.code)

        val baseMeta = MetaProgressionState(
            talentRanks = talentRanks,
            unlockedRelicIds = unlockedRelics,
            equippedRelicIds = emptyList(),
            claimedAchievementIds = claimedAchSet,
            totalVictories = readIntSafely(KEY_META_TOTAL_VICTORIES, defaultValue = 0, minValue = 0),
            bossVictories = readIntSafely(KEY_META_BOSS_VICTORIES, defaultValue = 0, minValue = 0),
            cursedVictories = readIntSafely(KEY_META_CURSED_VICTORIES, defaultValue = 0, minValue = 0),
            lifetimeKills = maxOf(
                readIntSafely(KEY_META_LIFETIME_KILLS, defaultValue = 0, minValue = 0),
                bestiaryStats.totalKills,
            ),
            highestCombo = readIntSafely(KEY_META_HIGHEST_COMBO, defaultValue = 0, minValue = 0),
            evolvedWeaponIds = evolvedSet,
            totalGoldEarned = readIntSafely(KEY_META_GOLD_EARNED, defaultValue = 0, minValue = 0),
            totalGoldSpent = readIntSafely(KEY_META_GOLD_SPENT, defaultValue = 0, minValue = 0),
            achievementGoldClaimed = readIntSafely(KEY_META_ACHIEVEMENT_GOLD_CLAIMED, defaultValue = 0, minValue = 0),
            campaignVictoryAchieved = migratedCampaignVictory,
        )
        // Reconcile relic unlocks for migrated older saves (e.g., already cleared regions)
        val reconciledRelics = MetaProgressionEngine.computeUnlockedRelics(baseMeta, completedSet)
        val equippedRelicsRaw = runCatching { prefs.getString(KEY_META_EQUIPPED_RELICS, null) }.getOrNull()
        val parsedEquippedRelics = if (equippedRelicsRaw.isNullOrBlank()) {
            emptyList()
        } else {
            equippedRelicsRaw.split(",").mapNotNull { RelicId.fromName(it) }
        }
        val maxSlots = (PermanentCaps.BASE_RELIC_SLOTS + (talentRanks[TalentId.RELIC_SLOTS] ?: 0))
            .coerceIn(PermanentCaps.BASE_RELIC_SLOTS, PermanentCaps.MAX_RELIC_SLOTS)
        val sanitizedEquippedRelics = MetaProgressionEngine.sanitizeEquippedRelics(
            rawEquipped = parsedEquippedRelics,
            unlocked = reconciledRelics,
            maxSlots = maxSlots,
        )
        val finalMeta = baseMeta.copy(
            unlockedRelicIds = reconciledRelics,
            equippedRelicIds = sanitizedEquippedRelics,
        )

        // Phase 12: Safely read & validate Trials and Endless persistence
        val completedTrialsRaw = runCatching { prefs.getString(KEY_COMPLETED_TRIAL_IDS, null) }.getOrNull()
        val completedTrialsSet = if (completedTrialsRaw.isNullOrBlank()) {
            emptySet()
        } else {
            completedTrialsRaw.split(",")
                .mapNotNull { TrialId.fromName(it)?.name }
                .toCollection(LinkedHashSet())
        }

        val claimedTrialRewardsRaw = runCatching { prefs.getString(KEY_CLAIMED_TRIAL_REWARDS, null) }.getOrNull()
        val claimedTrialRewardsSet = if (claimedTrialRewardsRaw.isNullOrBlank()) {
            emptySet()
        } else {
            claimedTrialRewardsRaw.split(",")
                .map { it.trim() }
                .filter { isValidLegacyTrialRewardKey(it) }
                .toCollection(LinkedHashSet())
        }

        val trialBestTimesMap = decodeLegacyTrialBestTimes(
            runCatching { prefs.getString(KEY_TRIAL_BEST_TIMES, null) }.getOrNull(),
        )
        val trialBestKillsMap = decodeLegacyTrialBestTimes(
            runCatching { prefs.getString(KEY_TRIAL_BEST_KILLS, null) }.getOrNull(),
        )

        val endlessMilestonesRaw = runCatching { prefs.getString(KEY_ENDLESS_CLAIMED_MILESTONES, null) }.getOrNull()
        val endlessMilestonesSet = if (endlessMilestonesRaw.isNullOrBlank()) {
            emptySet()
        } else {
            endlessMilestonesRaw.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .filter { EndlessMilestones.waveRewards.containsKey(it) }
                .toCollection(LinkedHashSet())
        }
        val endlessRecord = EndlessBestRecord(
            bestTimeSeconds = readIntSafely(KEY_ENDLESS_BEST_TIME, defaultValue = 0, minValue = 0),
            bestWave = readIntSafely(KEY_ENDLESS_BEST_WAVE, defaultValue = 0, minValue = 0),
            bestKills = readIntSafely(KEY_ENDLESS_BEST_KILLS, defaultValue = 0, minValue = 0),
            bestEliteKills = readIntSafely(KEY_ENDLESS_BEST_ELITES, defaultValue = 0, minValue = 0),
            bestBossesDefeated = readIntSafely(KEY_ENDLESS_BEST_BOSSES, defaultValue = 0, minValue = 0),
            highestLevel = readIntSafely(KEY_ENDLESS_HIGHEST_LEVEL, defaultValue = 1, minValue = 1),
            bestWeaponsEvolved = readIntSafely(KEY_ENDLESS_BEST_EVOLVED, defaultValue = 0, minValue = 0),
            runsCount = readIntSafely(KEY_ENDLESS_RUNS_COUNT, defaultValue = 0, minValue = 0),
            claimedMilestones = endlessMilestonesSet,
        )

        val finalMetaWithModes = finalMeta.copy(
            completedTrialCount = completedTrialsSet.size,
            endlessBestWave = endlessRecord.bestWave,
            endlessBestBosses = endlessRecord.bestBossesDefeated,
            endlessBestTimeSeconds = endlessRecord.bestTimeSeconds,
        )

        // Phase 13: Safely read & validate Hero Classes, Mastery, and Class Best Records
        val unlockedClassesRaw = runCatching { prefs.getString(KEY_UNLOCKED_CLASS_IDS, null) }.getOrNull()
        val parsedUnlockedClasses = if (unlockedClassesRaw.isNullOrBlank()) {
            setOf(HeroClassId.WARRIOR)
        } else {
            unlockedClassesRaw.split(",")
                .mapNotNull { HeroClassId.fromName(it) }
                .toCollection(LinkedHashSet())
                .apply { add(HeroClassId.WARRIOR) }
        }
        val reconciledUnlockedClasses = ClassMasterySystem.computeUnlockedClasses(
            existingUnlocked = parsedUnlockedClasses,
            meta = finalMetaWithModes,
            completedRegionCodes = completedSet,
        )
        val selectedClassRaw = runCatching { prefs.getString(KEY_SELECTED_CLASS_ID, null) }.getOrNull()
        val selectedClass = HeroClassId.fromName(selectedClassRaw)
            ?.takeIf { reconciledUnlockedClasses.contains(it) }
            ?: HeroClassId.WARRIOR

        val masteryXpMap = decodeMasteryXp(runCatching { prefs.getString(KEY_CLASS_MASTERY_XP, null) }.getOrNull())
        val masteryUpgradesMap = decodeMasteryUpgrades(runCatching { prefs.getString(KEY_CLASS_MASTERY_UPGRADES, null) }.getOrNull())
        val rawMasteryMap = LinkedHashMap<HeroClassId, ClassMasteryProgress>()
        for (cid in HeroClassId.entries) {
            val xp = masteryXpMap[cid] ?: 0
            val lvl = ClassMasterySystem.levelForXp(xp)
            rawMasteryMap[cid] = ClassMasteryProgress(
                xp = xp,
                level = lvl,
                selectedUpgrades = masteryUpgradesMap[cid] ?: emptyMap(),
            )
        }
        val sanitizedMasteryMap = ClassMasterySystem.sanitizeMasteryMap(rawMasteryMap)
        val classBestRecords = decodeClassBestRecords(runCatching { prefs.getString(KEY_CLASS_BEST_RECORDS, null) }.getOrNull())

        val masteredCount = HeroClassId.entries.count { (sanitizedMasteryMap[it]?.level ?: 0) >= 5 }
        val finalMetaWithClasses = finalMetaWithModes.copy(
            unlockedClassCount = reconciledUnlockedClasses.size,
            masteredClassCount = masteredCount,
            classVictoryIds = classBestRecords.filter { it.value.victories > 0 }.keys.map { it.name }.toSet(),
            classEliteIds = classBestRecords.filter { it.value.elitesKilled > 0 }.keys.map { it.name }.toSet(),
            classTrialIds = classBestRecords.filter { it.value.trialsCompleted > 0 }.keys.map { it.name }.toSet(),
        )

        // Phase 14: Mastery Trials, Legendary Skill Mods & Bounded Event-Token Ledger (migrates Phase 13 last token)
        val completedMasteryTrials = decodeCompletedMasteryTrials(runCatching { prefs.getString(KEY_COMPLETED_MASTERY_TRIALS, null) }.getOrNull())
        val claimedMasteryRewards = decodeClaimedMasteryRewards(runCatching { prefs.getString(KEY_CLAIMED_MASTERY_REWARDS, null) }.getOrNull())
        val masteryTrialBestTimes = decodeMasteryTrialBestTimes(runCatching { prefs.getString(KEY_MASTERY_TRIAL_BEST_TIMES, null) }.getOrNull())
        val selectedLegendaryMods = decodeLegendaryMods(runCatching { prefs.getString(KEY_SELECTED_LEGENDARY_MODS, null) }.getOrNull())
        val processedTokensRaw = runCatching { prefs.getString(KEY_PROCESSED_CLASS_TOKENS, null) }.getOrNull()
        val parsedTokens = if (!processedTokensRaw.isNullOrBlank()) {
            processedTokensRaw.split(TOKEN_SEPARATOR)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .takeLast(MAX_PROCESSED_CLASS_TOKENS)
        } else {
            val legacy = runCatching { prefs.getString(KEY_LAST_MASTERY_RUN_TOKEN, null) }.getOrNull()?.trim().orEmpty()
            if (legacy.isNotEmpty()) listOf(legacy) else emptyList()
        }

        // Reconcile class relics if all 4 trials for a class are already cleared
        val reconciledPhase14Relics = LinkedHashSet<RelicId>(finalMetaWithClasses.unlockedRelicIds)
        for (cid in HeroClassId.entries) {
            if (MasteryTrialId.forClass(cid).all { completedMasteryTrials.contains(it.name) }) {
                reconciledPhase14Relics.add(MasteryTrialId.relicForClass(cid))
            }
        }
        val finalMetaWithPhase14 = finalMetaWithClasses.copy(unlockedRelicIds = reconciledPhase14Relics)

        val totalRunsVal = readIntSafely(KEY_TOTAL_RUNS, defaultValue = 0, minValue = 0)
        // Phase 25 migration: existing players (totalRuns > 0) without the explicit key
        // default to tutorialCompleted = true so they are not interrupted by first-run onboarding.
        val tutorialCompleted = if (prefs.contains(KEY_TUTORIAL_COMPLETED)) {
            readBooleanSafely(KEY_TUTORIAL_COMPLETED, defaultValue = totalRunsVal > 0)
        } else {
            totalRunsVal > 0
        }
        val joySizeRaw = runCatching { prefs.getString(KEY_CONTROL_JOYSTICK_SIZE, null) }.getOrNull()
        val joySideRaw = runCatching { prefs.getString(KEY_CONTROL_JOYSTICK_SIDE, null) }.getOrNull()
        val skillSideRaw = runCatching { prefs.getString(KEY_CONTROL_SKILL_SIDE, null) }.getOrNull()
        val joyOpacity = readFloatSafely(
            KEY_CONTROL_JOYSTICK_OPACITY,
            defaultValue = ControlPreferences.DEFAULT_JOYSTICK_OPACITY,
            minValue = ControlPreferences.MIN_JOYSTICK_OPACITY,
            maxValue = ControlPreferences.MAX_JOYSTICK_OPACITY,
        )
        val controlPrefs = ControlPreferences(
            joystickSize = JoystickSizePreset.fromCode(joySizeRaw),
            joystickOpacity = joyOpacity,
            joystickSide = ControlSide.fromCode(joySideRaw),
            skillButtonSide = if (skillSideRaw.isNullOrBlank()) {
                ControlSide.RIGHT
            } else {
                when (skillSideRaw.trim().lowercase()) {
                    ControlSide.LEFT.code -> ControlSide.LEFT
                    ControlSide.RIGHT.code -> ControlSide.RIGHT
                    else -> ControlSide.RIGHT
                }
            },
        ).sanitized()

        return SaveRecord(
            bestTimeSeconds = readIntSafely(KEY_BEST_TIME, defaultValue = 0, minValue = 0),
            bestKills = readIntSafely(KEY_BEST_KILLS, defaultValue = 0, minValue = 0),
            highestLevel = readIntSafely(KEY_HIGHEST_LEVEL, defaultValue = 1, minValue = 1),
            totalRuns = totalRunsVal,
            soundEnabled = readBooleanSafely(KEY_SOUND_ENABLED, defaultValue = true),
            musicEnabled = readBooleanSafely(KEY_MUSIC_ENABLED, defaultValue = true),
            language = AppLanguage.fromCode(langRaw),
            ownedItemIds = ownedSet,
            equippedGear = equipped,
            bestiaryStats = bestiaryStats,
            unlockedRegionIds = unlockedSet,
            completedRegionIds = completedSet,
            claimedFirstClearIds = claimedSet,
            gold = readIntSafely(KEY_GOLD, defaultValue = 0, minValue = 0),
            meta = finalMetaWithPhase14,
            completedTrialIds = completedTrialsSet,
            claimedTrialRewardIds = claimedTrialRewardsSet,
            trialBestTimes = trialBestTimesMap,
            trialBestKills = trialBestKillsMap,
            endlessBestRecord = endlessRecord,
            selectedClassId = selectedClass,
            unlockedClassIds = reconciledUnlockedClasses,
            classMasteryMap = sanitizedMasteryMap,
            classBestRecords = classBestRecords,
            completedMasteryTrialIds = completedMasteryTrials,
            claimedMasteryRewardIds = claimedMasteryRewards,
            masteryTrialBestTimes = masteryTrialBestTimes,
            selectedLegendaryMods = selectedLegendaryMods,
            processedClassTokens = parsedTokens,
            tutorialCompleted = tutorialCompleted,
            controlPreferences = controlPrefs,
        )
    }

    private fun appendBoundedToken(existing: List<String>, token: String): List<String> {
        val next = ArrayList<String>(minOf(existing.size + 1, MAX_PROCESSED_CLASS_TOKENS + 1))
        for (item in existing) {
            if (item != token) next.add(item)
        }
        next.add(token)
        return if (next.size > MAX_PROCESSED_CLASS_TOKENS) {
            next.subList(next.size - MAX_PROCESSED_CLASS_TOKENS, next.size).toList()
        } else {
            next
        }
    }

    private fun encodeLegendaryMods(map: Map<HeroClassId, LegendarySkillModId>): String =
        map.entries.filter { it.value.classId == it.key }.joinToString(",") { "${it.key.name}=${it.value.name}" }

    private fun decodeLegendaryMods(raw: String?): Map<HeroClassId, LegendarySkillModId> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<HeroClassId, LegendarySkillModId>()
        for (entry in raw.split(",")) {
            val parts = entry.split("=")
            if (parts.size != 2) continue
            val cid = HeroClassId.fromName(parts[0]) ?: continue
            val mod = LegendarySkillModId.fromName(parts[1]) ?: continue
            if (mod.classId == cid) {
                out[cid] = mod
            }
        }
        return out
    }

    private fun decodeCompletedMasteryTrials(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        val out = LinkedHashSet<String>()
        for (entry in raw.split(",")) {
            val token = entry.trim()
            if (token.isEmpty()) continue
            val isExactBaseId = MasteryTrialId.entries.any { it.name == token }
            if (isExactBaseId || isValidMasteryTrialRewardKey(token)) {
                out.add(token)
            }
        }
        return out
    }

    private fun decodeClaimedMasteryRewards(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        val out = LinkedHashSet<String>()
        for (entry in raw.split(",")) {
            val token = entry.trim()
            if (isValidMasteryTrialRewardKey(token)) {
                out.add(token)
            }
        }
        return out
    }

    private fun encodeTalentRanks(ranks: Map<TalentId, Int>): String =
        ranks.entries.filter { it.value > 0 }.joinToString(",") { "${it.key.name}:${it.value.coerceIn(0, it.key.maxRank)}" }

    private fun decodeTalentRanks(raw: String?): Map<TalentId, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val parsed = LinkedHashMap<TalentId, Int>()
        for (entry in raw.split(",")) {
            val parts = entry.split(":")
            if (parts.size != 2) continue
            val id = TalentId.entries.firstOrNull { it.name.equals(parts[0].trim(), ignoreCase = true) } ?: continue
            val rank = parts[1].trim().toIntOrNull() ?: continue
            val clamped = rank.coerceIn(0, id.maxRank)
            if (clamped > 0) parsed[id] = clamped
        }
        return MetaProgressionEngine.sanitizeTalentRanks(parsed)
    }

    private fun isValidLegacyTrialRewardKey(raw: String): Boolean {
        val parts = raw.split(":")
        if (parts.size != 2) return false
        val trialPart = parts[0]
        val diffPart = parts[1]
        if (trialPart.isEmpty() || diffPart.isEmpty()) return false
        val hasTrial = TrialId.entries.any { it.name == trialPart }
        val hasDiff = TrialDifficulty.entries.any { it.name == diffPart }
        return hasTrial && hasDiff
    }

    private fun isValidMasteryTrialRewardKey(raw: String): Boolean {
        val sep = raw.lastIndexOf('_')
        if (sep <= 0 || sep >= raw.lastIndex) return false
        val trialPart = raw.substring(0, sep)
        val diffPart = raw.substring(sep + 1)
        val hasTrial = MasteryTrialId.entries.any { it.name == trialPart }
        val hasDiff = TrialDifficulty.entries.any { it.name == diffPart }
        return hasTrial && hasDiff
    }

    private fun encodeStringIntMap(map: Map<String, Int>): String =
        map.entries.filter { it.value >= 0 }.joinToString(",") { "${it.key}=${it.value.coerceAtLeast(0)}" }

    private fun decodeLegacyTrialBestTimes(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val parsed = LinkedHashMap<String, Int>()
        for (entry in raw.split(",")) {
            val parts = entry.split("=")
            if (parts.size != 2) continue
            val key = parts[0].trim()
            if (!isValidLegacyTrialRewardKey(key)) continue
            val value = parts[1].trim().toIntOrNull() ?: continue
            if (value < 0) continue
            parsed[key] = value
        }
        return parsed
    }

    private fun decodeMasteryTrialBestTimes(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val parsed = LinkedHashMap<String, Int>()
        for (entry in raw.split(",")) {
            val parts = entry.split("=")
            if (parts.size != 2) continue
            val key = parts[0].trim()
            if (!isValidMasteryTrialRewardKey(key)) continue
            val value = parts[1].trim().toIntOrNull() ?: continue
            if (value < 0) continue
            parsed[key] = value
        }
        return parsed
    }

    private fun encodeMasteryXp(map: Map<HeroClassId, ClassMasteryProgress>): String =
        HeroClassId.entries.joinToString(",") { cid ->
            "${cid.name}=${(map[cid]?.xp ?: 0).coerceIn(0, ClassMasterySystem.MAX_TOTAL_MASTERY_XP)}"
        }

    private fun decodeMasteryXp(raw: String?): Map<HeroClassId, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<HeroClassId, Int>()
        for (entry in raw.split(",")) {
            val parts = entry.split("=")
            if (parts.size != 2) continue
            val cid = HeroClassId.fromName(parts[0]) ?: continue
            val xp = parts[1].trim().toIntOrNull() ?: continue
            if (xp < 0) continue
            out[cid] = xp.coerceAtMost(ClassMasterySystem.MAX_TOTAL_MASTERY_XP)
        }
        return out
    }

    private fun encodeMasteryUpgrades(map: Map<HeroClassId, ClassMasteryProgress>): String {
        val parts = ArrayList<String>()
        for ((cid, prog) in map) {
            for ((lvl, optId) in prog.selectedUpgrades) {
                parts.add("${cid.name}:$lvl=$optId")
            }
        }
        return parts.joinToString(",")
    }

    private fun decodeMasteryUpgrades(raw: String?): Map<HeroClassId, Map<Int, String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<HeroClassId, LinkedHashMap<Int, String>>()
        for (entry in raw.split(",")) {
            val eq = entry.split("=")
            if (eq.size != 2) continue
            val lhs = eq[0].split(":")
            if (lhs.size != 2) continue
            val cid = HeroClassId.fromName(lhs[0]) ?: continue
            val lvl = lhs[1].trim().toIntOrNull() ?: continue
            if (lvl !in 1..5) continue
            val optId = eq[1].trim()
            val opt = HeroClassCatalog.findUpgrade(cid, optId) ?: continue
            if (opt.level != lvl) continue
            out.getOrPut(cid) { LinkedHashMap() }[lvl] = opt.id
        }
        return out
    }

    private fun encodeClassBestRecords(map: Map<HeroClassId, ClassBestRecord>): String =
        map.entries.joinToString(";") { (cid, r) ->
            "${cid.name}:${r.bestTimeSeconds}:${r.bestKills}:${r.bestWave}:${r.bestStageCleared}:${r.victories}:${r.elitesKilled}:${r.trialsCompleted}"
        }

    private fun decodeClassBestRecords(raw: String?): Map<HeroClassId, ClassBestRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<HeroClassId, ClassBestRecord>()
        for (chunk in raw.split(";")) {
            val p = chunk.split(":")
            if (p.size != 8) continue
            val cid = HeroClassId.fromName(p[0]) ?: continue
            val vals = (1..7).map { idx -> p[idx].trim().toIntOrNull()?.takeIf { it >= 0 } ?: 0 }
            out[cid] = ClassBestRecord(
                bestTimeSeconds = vals[0],
                bestKills = vals[1],
                bestWave = vals[2],
                bestStageCleared = vals[3],
                victories = vals[4],
                elitesKilled = vals[5],
                trialsCompleted = vals[6],
            )
        }
        return out
    }

    private fun readIntSafely(key: String, defaultValue: Int, minValue: Int): Int {
        return runCatching {
            if (!prefs.contains(key)) return defaultValue
            prefs.getInt(key, defaultValue).coerceAtLeast(minValue)
        }.getOrElse {
            // Attempt string recovery if a corrupted preference was stored as text, otherwise default
            val recovered = runCatching {
                prefs.getString(key, null)?.toIntOrNull()
            }.getOrNull()
            val safe = (recovered ?: defaultValue).coerceAtLeast(minValue)
            // Heal the corrupted entry asynchronously
            runCatching { prefs.edit { putInt(key, safe) } }
            safe
        }
    }

    private fun readBooleanSafely(key: String, defaultValue: Boolean): Boolean {
        return runCatching {
            if (!prefs.contains(key)) return defaultValue
            prefs.getBoolean(key, defaultValue)
        }.getOrElse {
            val safe = runCatching {
                when (prefs.getString(key, null)?.lowercase()) {
                    "true" -> true
                    "false" -> false
                    else -> defaultValue
                }
            }.getOrDefault(defaultValue)
            runCatching { prefs.edit { putBoolean(key, safe) } }
            safe
        }
    }

    private fun readFloatSafely(
        key: String,
        defaultValue: Float,
        minValue: Float,
        maxValue: Float,
    ): Float {
        return runCatching {
            if (!prefs.contains(key)) return defaultValue
            val raw = prefs.getFloat(key, defaultValue)
            if (!raw.isFinite()) defaultValue else raw.coerceIn(minValue, maxValue)
        }.getOrElse {
            val recovered = runCatching {
                prefs.getString(key, null)?.toFloatOrNull()
            }.getOrNull()
            val safe = if (recovered != null && recovered.isFinite()) {
                recovered.coerceIn(minValue, maxValue)
            } else {
                defaultValue
            }
            runCatching { prefs.edit { putFloat(key, safe) } }
            safe
        }
    }

    private fun safeAddNonNegative(a: Int, b: Int): Int {
        val sum = a.toLong().coerceAtLeast(0L) + b.toLong().coerceAtLeast(0L)
        return sum.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    }

    data class SaveOutcome(
        val record: SaveRecord,
        val isNewBestTime: Boolean,
        val isNewBestKills: Boolean,
    )

    data class RegionClearOutcome(
        val record: SaveRecord,
        val isFirstClear: Boolean,
        val grantedGold: Int,
        val firstClearItemId: String?,
        val unlockedNextRegion: RegionId?,
    )

    enum class TalentPurchaseError {
        NONE,
        INSUFFICIENT_GOLD,
        MAX_RANK,
    }

    data class TalentPurchaseOutcome(
        val record: SaveRecord,
        val purchased: Boolean,
        val spentGold: Int = 0,
        val reason: TalentPurchaseError = TalentPurchaseError.NONE,
    )

    data class RelicEquipOutcome(
        val record: SaveRecord,
        val changed: Boolean,
        val isEquipped: Boolean,
        val slotsFull: Boolean,
    )

    data class MetaRunUpdateOutcome(
        val record: SaveRecord,
        val newlyUnlockedRelicIds: List<RelicId>,
    )

    data class AchievementClaimOutcome(
        val record: SaveRecord,
        val claimed: Boolean,
        val grantedGold: Int,
    )

    data class TrialCompletionOutcome(
        val record: SaveRecord,
        val wasFirstClear: Boolean,
        val grantedGold: Int,
        val isNewBestTime: Boolean,
    )

    data class EndlessSaveOutcome(
        val record: SaveRecord,
        val milestoneGoldGranted: Int,
        val runCompletionGoldGranted: Int,
        val newMilestonesClaimed: List<Int>,
        val isNewBestTime: Boolean,
        val isNewBestWave: Boolean,
        val isNewBestKills: Boolean,
        val isNewBestBosses: Boolean,
    )

    data class ClassRunOutcome(
        val record: SaveRecord,
        val masteryXpGranted: Int,
        val newLevel: Int,
        val leveledUp: Boolean,
        val duplicatePrevented: Boolean,
    )

    data class MasteryTrialSaveOutcome(
        val record: SaveRecord,
        val wasFirstClear: Boolean,
        val grantedGold: Int,
        val unlockedClassRelicId: RelicId?,
        val duplicatePrevented: Boolean,
    )

    companion object {
        internal const val PREFS_NAME = "ergenekon_son_alp_save"
        internal const val KEY_BEST_TIME = "best_time_seconds"
        internal const val KEY_BEST_KILLS = "best_kills"
        internal const val KEY_HIGHEST_LEVEL = "highest_level"
        internal const val KEY_TOTAL_RUNS = "total_runs"
        internal const val KEY_SOUND_ENABLED = "sound_enabled"
        internal const val KEY_MUSIC_ENABLED = "music_enabled"
        internal const val KEY_LANGUAGE = "language_code"
        internal const val KEY_OWNED_ITEMS = "owned_item_ids"
        internal const val KEY_EQUIP_WEAPON = "equip_weapon_id"
        internal const val KEY_EQUIP_ARMOR = "equip_armor_id"
        internal const val KEY_EQUIP_TALISMAN = "equip_talisman_id"
        internal const val KEY_BESTIARY_KARABURA = "bestiary_karabura"
        internal const val KEY_BESTIARY_ALKARISI = "bestiary_alkarisi"
        internal const val KEY_BESTIARY_GULYABANI = "bestiary_gulyabani"
        internal const val KEY_BESTIARY_ELITE = "bestiary_elite"
        internal const val KEY_BESTIARY_ROOT_STALKER = "bestiary_root_stalker"
        internal const val KEY_BESTIARY_FROST_HOUND = "bestiary_frost_hound"
        internal const val KEY_BESTIARY_STEPPE_RAIDER = "bestiary_steppe_raider"
        internal const val KEY_BESTIARY_SHADOW_WRAITH = "bestiary_shadow_wraith"
        internal const val KEY_BESTIARY_ASH_STALKER = "bestiary_ash_stalker"
        internal const val KEY_BESTIARY_MAGMA_BRUTE = "bestiary_magma_brute"
        internal const val KEY_BESTIARY_EMBER_WRAITH = "bestiary_ember_wraith"
        internal const val KEY_BESTIARY_MIRE_LURKER = "bestiary_mire_lurker"
        internal const val KEY_BESTIARY_BOG_STALKER = "bestiary_bog_stalker"
        internal const val KEY_BESTIARY_PLAGUE_WRAITH = "bestiary_plague_wraith"
        internal const val KEY_BESTIARY_STORM_SENTINEL = "bestiary_storm_sentinel"
        internal const val KEY_BESTIARY_SKY_RAIDER = "bestiary_sky_raider"
        internal const val KEY_BESTIARY_THUNDER_SPIRIT = "bestiary_thunder_spirit"
        internal const val KEY_BESTIARY_ABYSS_GUARD = "bestiary_abyss_guard"
        internal const val KEY_BESTIARY_SOUL_DEVOURER = "bestiary_soul_devourer"
        internal const val KEY_BESTIARY_ERLIKS_CHOSEN = "bestiary_erliks_chosen"
        internal const val KEY_UNLOCKED_REGIONS = "unlocked_region_ids"
        internal const val KEY_COMPLETED_REGIONS = "completed_region_ids"
        internal const val KEY_CLAIMED_FIRST_CLEARS = "claimed_first_clear_ids"
        internal const val KEY_GOLD = "player_gold"
        // Phase 8 permanent meta-progression keys
        internal const val KEY_META_TALENT_RANKS = "meta_talent_ranks"
        internal const val KEY_META_UNLOCKED_RELICS = "meta_unlocked_relics"
        internal const val KEY_META_EQUIPPED_RELICS = "meta_equipped_relics"
        internal const val KEY_META_CLAIMED_ACHIEVEMENTS = "meta_claimed_achievements"
        internal const val KEY_META_TOTAL_VICTORIES = "meta_total_victories"
        internal const val KEY_META_BOSS_VICTORIES = "meta_boss_victories"
        internal const val KEY_META_CURSED_VICTORIES = "meta_cursed_victories"
        internal const val KEY_META_LIFETIME_KILLS = "meta_lifetime_kills"
        internal const val KEY_META_HIGHEST_COMBO = "meta_highest_combo"
        internal const val KEY_META_EVOLVED_WEAPONS = "meta_evolved_weapons"
        internal const val KEY_META_GOLD_EARNED = "meta_total_gold_earned"
        internal const val KEY_META_GOLD_SPENT = "meta_total_gold_spent"
        internal const val KEY_META_ACHIEVEMENT_GOLD_CLAIMED = "meta_achievement_gold_claimed"
        // Phase 9 endgame campaign flag
        internal const val KEY_META_CAMPAIGN_VICTORY = "meta_campaign_victory"
        // Phase 12: Ancestors' Trials & Endless Survival keys
        internal const val KEY_COMPLETED_TRIAL_IDS = "phase12_completed_trial_ids"
        internal const val KEY_CLAIMED_TRIAL_REWARDS = "phase12_claimed_trial_rewards"
        internal const val KEY_TRIAL_BEST_TIMES = "phase12_trial_best_times"
        internal const val KEY_TRIAL_BEST_KILLS = "phase12_trial_best_kills"
        internal const val KEY_ENDLESS_BEST_TIME = "phase12_endless_best_time"
        internal const val KEY_ENDLESS_BEST_WAVE = "phase12_endless_best_wave"
        internal const val KEY_ENDLESS_BEST_KILLS = "phase12_endless_best_kills"
        internal const val KEY_ENDLESS_BEST_ELITES = "phase12_endless_best_elites"
        internal const val KEY_ENDLESS_BEST_BOSSES = "phase12_endless_best_bosses"
        internal const val KEY_ENDLESS_HIGHEST_LEVEL = "phase12_endless_highest_level"
        internal const val KEY_ENDLESS_BEST_EVOLVED = "phase12_endless_best_evolved"
        internal const val KEY_ENDLESS_RUNS_COUNT = "phase12_endless_runs_count"
        internal const val KEY_ENDLESS_CLAIMED_MILESTONES = "phase12_endless_claimed_milestones"
        // Phase 13: Playable Hero Classes & Mastery keys
        internal const val KEY_SELECTED_CLASS_ID = "phase13_selected_class_id"
        internal const val KEY_UNLOCKED_CLASS_IDS = "phase13_unlocked_class_ids"
        internal const val KEY_CLASS_MASTERY_XP = "phase13_class_mastery_xp"
        internal const val KEY_CLASS_MASTERY_UPGRADES = "phase13_class_mastery_upgrades"
        internal const val KEY_CLASS_BEST_RECORDS = "phase13_class_best_records"
        internal const val KEY_LAST_MASTERY_RUN_TOKEN = "phase13_last_mastery_run_token"
        // Phase 14: Mastery Trials, Legendary Skill Mods & Bounded Event-Token Ledger
        internal const val KEY_COMPLETED_MASTERY_TRIALS = "phase14_completed_mastery_trials"
        internal const val KEY_CLAIMED_MASTERY_REWARDS = "phase14_claimed_mastery_rewards"
        internal const val KEY_MASTERY_TRIAL_BEST_TIMES = "phase14_mastery_trial_best_times"
        internal const val KEY_SELECTED_LEGENDARY_MODS = "phase14_selected_legendary_mods"
        internal const val KEY_PROCESSED_CLASS_TOKENS = "phase14_processed_class_tokens"
        internal const val MAX_PROCESSED_CLASS_TOKENS = 256
        private const val TOKEN_SEPARATOR = "|"
        // Phase 25: First-run tutorial & control customization keys
        internal const val KEY_TUTORIAL_COMPLETED = "phase25_tutorial_completed"
        internal const val KEY_CONTROL_JOYSTICK_SIZE = "phase25_ctrl_joystick_size"
        internal const val KEY_CONTROL_JOYSTICK_OPACITY = "phase25_ctrl_joystick_opacity"
        internal const val KEY_CONTROL_JOYSTICK_SIDE = "phase25_ctrl_joystick_side"
        internal const val KEY_CONTROL_SKILL_SIDE = "phase25_ctrl_skill_side"
    }
}
