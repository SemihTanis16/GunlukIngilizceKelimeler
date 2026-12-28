package com.oxford3000.daily.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object ProgressLogic {

    fun todayKey(): String = LocalDate.now().toString()

    fun daysBetween(dateA: String?, dateB: String?): Long {
        if (dateA.isNullOrBlank() || dateB.isNullOrBlank()) return 0L
        return try {
            ChronoUnit.DAYS.between(LocalDate.parse(dateA), LocalDate.parse(dateB))
        } catch (_: Exception) {
            0L
        }
    }

    fun initialState(todayKey: String = todayKey()): AppProgressState =
        AppProgressState(
            startDate = todayKey,
            lastVisitDate = todayKey,
            currentDay = 1,
            unlockedDay = 1
        )

    fun syncDailyProgress(
        state: AppProgressState,
        todayKey: String,
        totalDays: Int
    ): AppProgressState {
        val safeStart = state.startDate.ifBlank { todayKey }
        val elapsed = daysBetween(safeStart, todayKey).coerceAtLeast(0L).toInt()
        val calendarDay = (elapsed + 1).coerceIn(1, totalDays)

        var streak = state.streak
        var unlockedDay = state.unlockedDay
        var currentDay = state.currentDay

        if (state.lastVisitDate != todayKey) {
            if (state.lastCompletedDate != null && daysBetween(state.lastCompletedDate, todayKey) > 1L) {
                streak = 0
            }
            if (calendarDay > unlockedDay) {
                unlockedDay = calendarDay
                currentDay = calendarDay
            }
        }

        currentDay = currentDay.coerceIn(1, totalDays)
        unlockedDay = unlockedDay.coerceIn(currentDay, totalDays)

        return state.copy(
            startDate = safeStart,
            lastVisitDate = todayKey,
            currentDay = currentDay,
            unlockedDay = unlockedDay,
            streak = streak
        )
    }

    fun toggleLearnedWord(
        state: AppProgressState,
        wordId: Int,
        words: List<WordEntry>,
        todayKey: String
    ): AppProgressState {
        val updatedLearned = state.learnedIds.toMutableSet()
        if (!updatedLearned.add(wordId)) {
            updatedLearned.remove(wordId)
        }

        var completedDays = state.completedDays
        var streak = state.streak
        var lastCompletedDate = state.lastCompletedDate

        val dayWords = OxfordRepository.getDayWords(words, state.currentDay)
        val allDone = dayWords.isNotEmpty() && dayWords.all { it.id in updatedLearned }
        if (allDone) {
            completedDays = completedDays + state.currentDay
            if (lastCompletedDate != todayKey) {
                val gap = if (lastCompletedDate != null) daysBetween(lastCompletedDate, todayKey) else null
                streak = if (gap == 1L) streak + 1 else 1
                lastCompletedDate = todayKey
            }
        }

        return state.copy(
            learnedIds = updatedLearned,
            completedDays = completedDays,
            streak = streak,
            lastCompletedDate = lastCompletedDate
        )
    }

    fun toggleFavoriteWord(state: AppProgressState, wordId: Int): AppProgressState {
        val updated = state.favoriteIds.toMutableSet()
        if (!updated.add(wordId)) {
            updated.remove(wordId)
        }
        return state.copy(favoriteIds = updated)
    }
}

class ProgressStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(totalDays: Int, todayKey: String = ProgressLogic.todayKey()): AppProgressState {
        if (!prefs.contains(KEY_START_DATE)) {
            val fresh = ProgressLogic.initialState(todayKey)
            save(fresh)
            return fresh
        }

        val loaded = AppProgressState(
            startDate = prefs.getString(KEY_START_DATE, todayKey) ?: todayKey,
            lastVisitDate = prefs.getString(KEY_LAST_VISIT, todayKey) ?: todayKey,
            currentDay = prefs.getInt(KEY_CURRENT_DAY, 1),
            unlockedDay = prefs.getInt(KEY_UNLOCKED_DAY, 1),
            learnedIds = decodeIntSet(prefs.getString(KEY_LEARNED, "")),
            favoriteIds = decodeIntSet(prefs.getString(KEY_FAVORITES, "")),
            streak = prefs.getInt(KEY_STREAK, 0),
            lastCompletedDate = prefs.getString(KEY_LAST_COMPLETED, null),
            completedDays = decodeIntSet(prefs.getString(KEY_COMPLETED_DAYS, "")),
            hideMeanings = prefs.getBoolean(KEY_HIDE_MEANINGS, false),
            slowSpeech = prefs.getBoolean(KEY_SLOW_SPEECH, false),
            viewMode = runCatching {
                StudyViewMode.valueOf(prefs.getString(KEY_VIEW_MODE, StudyViewMode.SWIPE.name)!!)
            }.getOrDefault(StudyViewMode.SWIPE),
            reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 20),
            reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0),
            updateUrl = prefs.getString(KEY_UPDATE_URL, "") ?: ""
        )
        val synced = ProgressLogic.syncDailyProgress(loaded, todayKey, totalDays)
        save(synced)
        return synced
    }

    fun save(state: AppProgressState) {
        prefs.edit()
            .putString(KEY_START_DATE, state.startDate)
            .putString(KEY_LAST_VISIT, state.lastVisitDate)
            .putInt(KEY_CURRENT_DAY, state.currentDay)
            .putInt(KEY_UNLOCKED_DAY, state.unlockedDay)
            .putString(KEY_LEARNED, encodeIntSet(state.learnedIds))
            .putString(KEY_FAVORITES, encodeIntSet(state.favoriteIds))
            .putInt(KEY_STREAK, state.streak)
            .putString(KEY_LAST_COMPLETED, state.lastCompletedDate)
            .putString(KEY_COMPLETED_DAYS, encodeIntSet(state.completedDays))
            .putBoolean(KEY_HIDE_MEANINGS, state.hideMeanings)
            .putBoolean(KEY_SLOW_SPEECH, state.slowSpeech)
            .putString(KEY_VIEW_MODE, state.viewMode.name)
            .putBoolean(KEY_REMINDER_ENABLED, state.reminderEnabled)
            .putInt(KEY_REMINDER_HOUR, state.reminderHour)
            .putInt(KEY_REMINDER_MINUTE, state.reminderMinute)
            .putString(KEY_UPDATE_URL, state.updateUrl)
            .apply()
    }

    private fun encodeIntSet(set: Set<Int>): String = set.joinToString(",")

    private fun decodeIntSet(raw: String?): Set<Int> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    }

    companion object {
        private const val PREFS_NAME = "oxford3000_progress_prefs"
        private const val KEY_START_DATE = "start_date"
        private const val KEY_LAST_VISIT = "last_visit"
        private const val KEY_CURRENT_DAY = "current_day"
        private const val KEY_UNLOCKED_DAY = "unlocked_day"
        private const val KEY_LEARNED = "learned_ids"
        private const val KEY_FAVORITES = "favorite_ids"
        private const val KEY_STREAK = "streak"
        private const val KEY_LAST_COMPLETED = "last_completed"
        private const val KEY_COMPLETED_DAYS = "completed_days"
        private const val KEY_HIDE_MEANINGS = "hide_meanings"
        private const val KEY_SLOW_SPEECH = "slow_speech"
        private const val KEY_VIEW_MODE = "view_mode"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_UPDATE_URL = "update_url"
    }
}
