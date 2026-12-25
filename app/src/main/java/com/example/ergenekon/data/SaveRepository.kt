package com.example.ergenekon.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.ergenekon.model.AppLanguage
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
                putString(KEY_LANGUAGE, updated.language.code)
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

    fun setLanguage(language: AppLanguage) = synchronized(lock) {
        val prev = cachedRecord ?: readFromPrefsSafely()
        cachedRecord = prev.copy(language = language)
        runCatching {
            prefs.edit { putString(KEY_LANGUAGE, language.code) }
        }
    }

    private fun readFromPrefsSafely(): SaveRecord {
        val langRaw = runCatching { prefs.getString(KEY_LANGUAGE, null) }.getOrNull()
        return SaveRecord(
            bestTimeSeconds = readIntSafely(KEY_BEST_TIME, defaultValue = 0, minValue = 0),
            bestKills = readIntSafely(KEY_BEST_KILLS, defaultValue = 0, minValue = 0),
            highestLevel = readIntSafely(KEY_HIGHEST_LEVEL, defaultValue = 1, minValue = 1),
            totalRuns = readIntSafely(KEY_TOTAL_RUNS, defaultValue = 0, minValue = 0),
            soundEnabled = readBooleanSafely(KEY_SOUND_ENABLED, defaultValue = true),
            language = AppLanguage.fromCode(langRaw),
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

    companion object {
        internal const val PREFS_NAME = "ergenekon_son_alp_save"
        internal const val KEY_BEST_TIME = "best_time_seconds"
        internal const val KEY_BEST_KILLS = "best_kills"
        internal const val KEY_HIGHEST_LEVEL = "highest_level"
        internal const val KEY_TOTAL_RUNS = "total_runs"
        internal const val KEY_SOUND_ENABLED = "sound_enabled"
        internal const val KEY_LANGUAGE = "language_code"
    }
}
