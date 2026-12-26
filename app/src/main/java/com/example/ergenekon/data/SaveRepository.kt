package com.example.ergenekon.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.ergenekon.model.AppLanguage
import com.example.ergenekon.model.BestiaryStats
import com.example.ergenekon.model.EquippedGear
import com.example.ergenekon.model.GearCatalog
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
            }
        }

        return SaveOutcome(
            record = updated,
            isNewBestTime = newBestTime,
            isNewBestKills = newBestKills,
        )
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

        val updated = prev.copy(
            ownedItemIds = updatedOwned,
            unlockedRegionIds = updatedUnlocked,
            completedRegionIds = updatedCompleted,
            claimedFirstClearIds = updatedClaimed,
            gold = (prev.gold + grantedGold).coerceAtLeast(0),
        )
        cachedRecord = updated
        runCatching {
            prefs.edit {
                putString(KEY_OWNED_ITEMS, updated.ownedItemIds.joinToString(","))
                putString(KEY_UNLOCKED_REGIONS, updated.unlockedRegionIds.joinToString(","))
                putString(KEY_COMPLETED_REGIONS, updated.completedRegionIds.joinToString(","))
                putString(KEY_CLAIMED_FIRST_CLEARS, updated.claimedFirstClearIds.joinToString(","))
                putInt(KEY_GOLD, updated.gold)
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
            RegionCatalog.defaultUnlockedIds()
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

        val claimedRaw = runCatching { prefs.getString(KEY_CLAIMED_FIRST_CLEARS, null) }.getOrNull()
        val claimedSet = if (claimedRaw.isNullOrBlank()) {
            emptySet()
        } else {
            claimedRaw.split(",")
                .mapNotNull { RegionId.fromCode(it)?.code }
                .toSet()
        }

        return SaveRecord(
            bestTimeSeconds = readIntSafely(KEY_BEST_TIME, defaultValue = 0, minValue = 0),
            bestKills = readIntSafely(KEY_BEST_KILLS, defaultValue = 0, minValue = 0),
            highestLevel = readIntSafely(KEY_HIGHEST_LEVEL, defaultValue = 1, minValue = 1),
            totalRuns = readIntSafely(KEY_TOTAL_RUNS, defaultValue = 0, minValue = 0),
            soundEnabled = readBooleanSafely(KEY_SOUND_ENABLED, defaultValue = true),
            musicEnabled = readBooleanSafely(KEY_MUSIC_ENABLED, defaultValue = true),
            language = AppLanguage.fromCode(langRaw),
            ownedItemIds = ownedSet,
            equippedGear = equipped,
            bestiaryStats = BestiaryStats(
                karaburaKills = readIntSafely(KEY_BESTIARY_KARABURA, defaultValue = 0, minValue = 0),
                alkarisiKills = readIntSafely(KEY_BESTIARY_ALKARISI, defaultValue = 0, minValue = 0),
                gulyabaniKills = readIntSafely(KEY_BESTIARY_GULYABANI, defaultValue = 0, minValue = 0),
                eliteKills = readIntSafely(KEY_BESTIARY_ELITE, defaultValue = 0, minValue = 0),
                rootStalkerKills = readIntSafely(KEY_BESTIARY_ROOT_STALKER, defaultValue = 0, minValue = 0),
                frostHoundKills = readIntSafely(KEY_BESTIARY_FROST_HOUND, defaultValue = 0, minValue = 0),
                steppeRaiderKills = readIntSafely(KEY_BESTIARY_STEPPE_RAIDER, defaultValue = 0, minValue = 0),
                shadowWraithKills = readIntSafely(KEY_BESTIARY_SHADOW_WRAITH, defaultValue = 0, minValue = 0),
            ),
            unlockedRegionIds = unlockedSet,
            completedRegionIds = completedSet,
            claimedFirstClearIds = claimedSet,
            gold = readIntSafely(KEY_GOLD, defaultValue = 0, minValue = 0),
        )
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
        internal const val KEY_UNLOCKED_REGIONS = "unlocked_region_ids"
        internal const val KEY_COMPLETED_REGIONS = "completed_region_ids"
        internal const val KEY_CLAIMED_FIRST_CLEARS = "claimed_first_clear_ids"
        internal const val KEY_GOLD = "player_gold"
    }
}
