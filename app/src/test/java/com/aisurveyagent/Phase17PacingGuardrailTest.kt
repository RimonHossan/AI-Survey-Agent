package com.aisurveyagent

import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase17PacingGuardrailTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun pacingGuardrail_detectsSpeedingAndCountsSessionApprovals() {
        val guardrail = SurveyPacingGuardrail(FakeSecureStorage())
        guardrail.setMinSecondsPerQuestion(4)
        assertEquals(4, guardrail.getMinSecondsPerQuestion())

        guardrail.recordQuestionShown(nowMillis = 10_000L)
        assertTrue(guardrail.isSpeeding(nowMillis = 11_500L))
        assertEquals(3, guardrail.remainingSafeSeconds(nowMillis = 11_500L))

        assertFalse(guardrail.isSpeeding(nowMillis = 14_500L))
        assertEquals(0, guardrail.remainingSafeSeconds(nowMillis = 14_500L))

        assertEquals(1, guardrail.recordApproved())
        assertEquals(2, guardrail.recordApproved())
    }
}
