package com.example.ergenekon.data

import android.content.Context
import androidx.core.content.edit
import com.example.ergenekon.model.SaveRecord

/**
 * Local save system backed by SharedPreferences (Android equivalent of LocalStorage).
 * Stores personal best survival time, kills, highest level, total runs, and audio preference.
 */
class SaveRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadRecord(): SaveRecord {
        return SaveRecord(
            bestTimeSeconds = prefs.getInt(KEY_BEST_TIME, 0),
            bestKills = prefs.getInt(KEY_BEST_KILLS, 0),
            highestLevel = prefs.getInt(KEY_HIGHEST_LEVEL, 1),
            totalRuns = prefs.getInt(KEY_TOTAL_RUNS, 0),
            soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true),
        )
    }

    fun saveRunResult(
        timeSeconds: Int,
        kills: Int,
        level: Int,
    ): SaveOutcome {
        val prev = loadRecord()
        val newBestTime = timeSeconds > prev.bestTimeSeconds
        val newBestKills = kills > prev.bestKills
        val updated = prev.copy(
            bestTimeSeconds = maxOf(prev.bestTimeSeconds, timeSeconds),
            bestKills = maxOf(prev.bestKills, kills),
            highestLevel = maxOf(prev.highestLevel, level),
            totalRuns = prev.totalRuns + 1,
        )
        prefs.edit {
            putInt(KEY_BEST_TIME, updated.bestTimeSeconds)
            putInt(KEY_BEST_KILLS, updated.bestKills)
            putInt(KEY_HIGHEST_LEVEL, updated.highestLevel)
            putInt(KEY_TOTAL_RUNS, updated.totalRuns)
        }
        return SaveOutcome(
            record = updated,
            isNewBestTime = newBestTime,
            isNewBestKills = newBestKills,
        )
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SOUND_ENABLED, enabled) }
    }

    data class SaveOutcome(
        val record: SaveRecord,
        val isNewBestTime: Boolean,
        val isNewBestKills: Boolean,
    )

    companion object {
        private const val PREFS_NAME = "ergenekon_son_alp_save"
        private const val KEY_BEST_TIME = "best_time_seconds"
        private const val KEY_BEST_KILLS = "best_kills"
        private const val KEY_HIGHEST_LEVEL = "highest_level"
        private const val KEY_TOTAL_RUNS = "total_runs"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
    }
}
