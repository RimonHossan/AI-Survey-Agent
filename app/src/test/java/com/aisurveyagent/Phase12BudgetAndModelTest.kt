package com.aisurveyagent

import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase12BudgetAndModelTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun budgetGuardrail_autoResetsWhenDateChangesAndSupportsCustomLimit() {
        val guardrail = BudgetGuardrail(FakeSecureStorage())
        guardrail.setDailyLimitUsd(1.25)
        assertEquals(1.25, guardrail.getDailyLimitUsd(), 0.001)

        guardrail.recordSpend(0.40, currentDate = "2027-01-01")
        assertEquals(0.40, guardrail.getCurrentSpendUsd("2027-01-01"), 0.001)

        // Next day should auto-reset spend to 0.0
        assertEquals(0.0, guardrail.getCurrentSpendUsd("2027-01-02"), 0.001)
        assertTrue(guardrail.canSpend(1.00, currentDate = "2027-01-02"))
    }

    @Test
    fun hybridAiRouter_persistsSelectedModel() {
        val storage = FakeSecureStorage()
        val router = HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage)
        assertEquals(HybridAiRouter.MODEL_FLASH, router.getSelectedModel())

        router.setSelectedModel(HybridAiRouter.MODEL_PRO)
        assertEquals(HybridAiRouter.MODEL_PRO, router.getSelectedModel())
    }
}
