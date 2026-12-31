package com.aisurveyagent

import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.security.SecureStorage
import com.aisurveyagent.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase04AiGuardrailTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun piiRedactor_masksEmailAndPhone() {
        val redactor = PiiRedactor()
        val input = "Email rimon@example.com or call 01712345678"
        val result = redactor.redact(input)
        assertTrue(result.contains("[REDACTED_EMAIL]"))
        assertTrue(result.contains("[REDACTED_PHONE]"))
        assertFalse(result.contains("rimon@example.com"))
    }

    @Test
    fun budgetGuardrail_blocksWhenLimitExceeded() {
        val storage = FakeSecureStorage()
        val guardrail = BudgetGuardrail(storage)
        assertTrue(guardrail.canSpend(0.10))
        guardrail.recordSpend(0.49)
        assertFalse(guardrail.canSpend(0.05))
    }

    @Test
    fun hybridAiRouter_localFallbackUsesProfile() {
        val storage = FakeSecureStorage()
        val router = HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage)
        val profile = UserProfile(occupation = "Senior Manager (Software Developer)")
        val answer = router.generateLocalFallback("What is your occupation?", profile)
        assertEquals("Senior Manager (Software Developer)", answer)
    }
}
