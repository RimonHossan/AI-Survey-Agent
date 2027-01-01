package com.aisurveyagent.core.agent

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SurveyBreakReminder @Inject constructor() {
    private var continuousApprovedCount: Int = 0

    fun recordApprovalAndCheck(interval: Int = 15): String {
        val safeInterval = interval.coerceAtLeast(1)
        continuousApprovedCount += 1
        return if (continuousApprovedCount % safeInterval == 0) {
            "☕ Break Reminder: $continuousApprovedCount answers in a row — take a quick pause!"
        } else {
            ""
        }
    }

    fun getStreakCount(): Int = continuousApprovedCount

    fun reset() {
        continuousApprovedCount = 0
    }
}
