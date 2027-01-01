package com.aisurveyagent.core.agent

import com.aisurveyagent.core.security.SecureStorage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SurveyPacingGuardrail @Inject constructor(
    private val secureStorage: SecureStorage
) {
    private val minSecondsKey = "pacing_min_seconds"
    private var lastQuestionShownAtMillis: Long = 0L
    private var sessionApprovedCount: Int = 0

    fun getMinSecondsPerQuestion(): Int {
        return secureStorage.getString(minSecondsKey)?.toIntOrNull()?.coerceIn(0, 60) ?: 3
    }

    fun setMinSecondsPerQuestion(seconds: Int) {
        secureStorage.putString(minSecondsKey, seconds.coerceIn(0, 60).toString())
    }

    fun recordQuestionShown(nowMillis: Long = System.currentTimeMillis()) {
        lastQuestionShownAtMillis = nowMillis
    }

    fun isSpeeding(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val minSec = getMinSecondsPerQuestion()
        if (minSec <= 0 || lastQuestionShownAtMillis <= 0L) return false
        val elapsedMillis = (nowMillis - lastQuestionShownAtMillis).coerceAtLeast(0L)
        return elapsedMillis < (minSec * 1000L)
    }

    fun remainingSafeSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val minMillis = getMinSecondsPerQuestion() * 1000L
        if (minMillis <= 0L || lastQuestionShownAtMillis <= 0L) return 0
        val elapsed = (nowMillis - lastQuestionShownAtMillis).coerceAtLeast(0L)
        val remaining = (minMillis - elapsed).coerceAtLeast(0L)
        return ((remaining + 999L) / 1000L).toInt()
    }

    fun recordApproved(): Int {
        sessionApprovedCount += 1
        return sessionApprovedCount
    }

    fun getSessionApprovedCount(): Int = sessionApprovedCount

    fun resetSession() {
        sessionApprovedCount = 0
        lastQuestionShownAtMillis = 0L
    }
}
