package com.aisurveyagent.core.ai

import com.aisurveyagent.core.security.SecureStorage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetGuardrail @Inject constructor(
    private val secureStorage: SecureStorage
) {
    private val spendKey = "daily_ai_spend_usd"
    private val limitKey = "daily_ai_limit_usd"
    private val dateKey = "daily_ai_spend_date"

    private fun todayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun ensureCurrentDay(currentDate: String = todayDateString()) {
        val savedDate = secureStorage.getString(dateKey)
        if (savedDate != currentDate) {
            secureStorage.putString(dateKey, currentDate)
            secureStorage.putString(spendKey, "0.000000")
        }
    }

    fun getDailyLimitUsd(): Double {
        return secureStorage.getString(limitKey)?.toDoubleOrNull() ?: 0.50
    }

    fun setDailyLimitUsd(limitUsd: Double) {
        if (limitUsd >= 0.0) {
            secureStorage.putString(limitKey, "%.2f".format(Locale.US, limitUsd))
        }
    }

    fun getCurrentSpendUsd(currentDate: String = todayDateString()): Double {
        ensureCurrentDay(currentDate)
        return secureStorage.getString(spendKey)?.toDoubleOrNull() ?: 0.0
    }

    fun canSpend(estimatedCostUsd: Double, currentDate: String = todayDateString()): Boolean {
        return (getCurrentSpendUsd(currentDate) + estimatedCostUsd) <= getDailyLimitUsd()
    }

    fun recordSpend(costUsd: Double, currentDate: String = todayDateString()) {
        val updated = getCurrentSpendUsd(currentDate) + costUsd
        secureStorage.putString(spendKey, "%.6f".format(Locale.US, updated))
    }

    fun resetDailySpend() {
        secureStorage.putString(dateKey, todayDateString())
        secureStorage.putString(spendKey, "0.000000")
    }
}
