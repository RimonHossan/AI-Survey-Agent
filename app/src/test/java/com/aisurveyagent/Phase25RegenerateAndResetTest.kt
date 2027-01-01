package com.aisurveyagent

import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class Phase25RegenerateAndResetTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun pacingGuardrail_resetSessionClearsCountAndTimer() {
        val guardrail = SurveyPacingGuardrail(FakeSecureStorage())
        guardrail.recordQuestionShown(nowMillis = 10_000L)
        guardrail.recordApproved()
        guardrail.recordApproved()
        assertEquals(2, guardrail.getSessionApprovedCount())

        guardrail.resetSession()
        assertEquals(0, guardrail.getSessionApprovedCount())
        assertFalse(guardrail.isSpeeding(nowMillis = 10_500L))
    }
}
