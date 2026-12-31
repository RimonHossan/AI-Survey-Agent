package com.aisurveyagent.core.ai

import com.aisurveyagent.core.security.SecureStorage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetGuardrail @Inject constructor(
    private val secureStorage: SecureStorage
) {
    private val spendKey = "daily_ai_spend_usd"
    private val limitKey = "daily_ai_limit_usd"

    fun getDailyLimitUsd(): Double {
        return secureStorage.getString(limitKey)?.toDoubleOrNull() ?: 0.50
    }

    fun getCurrentSpendUsd(): Double {
        return secureStorage.getString(spendKey)?.toDoubleOrNull() ?: 0.0
    }

    fun canSpend(estimatedCostUsd: Double): Boolean {
        return (getCurrentSpendUsd() + estimatedCostUsd) <= getDailyLimitUsd()
    }

    fun recordSpend(costUsd: Double) {
        val updated = getCurrentSpendUsd() + costUsd
        secureStorage.putString(spendKey, "%.6f".format(updated))
    }

    fun resetDailySpend() {
        secureStorage.putString(spendKey, "0.000000")
    }
}
