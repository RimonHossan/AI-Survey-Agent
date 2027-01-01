package com.aisurveyagent.core.agent

import com.aisurveyagent.core.security.SecureStorage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DailyGoalTracker @Inject constructor(
    private val secureStorage: SecureStorage
) {
    private val countKey = "daily_approved_count"
    private val goalKey = "daily_approved_goal"
    private val dateKey = "daily_approved_date"

    private fun todayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun ensureCurrentDay(currentDate: String) {
        if (secureStorage.getString(dateKey) != currentDate) {
            secureStorage.putString(dateKey, currentDate)
            secureStorage.putString(countKey, "0")
        }
    }

    fun getDailyGoal(): Int {
        return secureStorage.getString(goalKey)?.toIntOrNull()?.coerceIn(1, 500) ?: 20
    }

    fun setDailyGoal(goal: Int) {
        secureStorage.putString(goalKey, goal.coerceIn(1, 500).toString())
    }

    fun getTodayCount(currentDate: String = todayDateString()): Int {
        ensureCurrentDay(currentDate)
        return secureStorage.getString(countKey)?.toIntOrNull() ?: 0
    }

    fun recordApproval(currentDate: String = todayDateString()): Int {
        val updated = getTodayCount(currentDate) + 1
        secureStorage.putString(countKey, updated.toString())
        return updated
    }

    fun isGoalReached(currentDate: String = todayDateString()): Boolean {
        return getTodayCount(currentDate) >= getDailyGoal()
    }
}
