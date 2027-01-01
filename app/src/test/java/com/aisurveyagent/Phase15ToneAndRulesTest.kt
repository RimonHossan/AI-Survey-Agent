package com.aisurveyagent

import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase15ToneAndRulesTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun quickReplyRuleEngine_matchesKeywordAndRemovesRule() {
        val engine = QuickReplyRuleEngine(FakeSecureStorage())
        engine.addRule("salary", "Prefer not to say")

        assertEquals("Prefer not to say", engine.match("What is your annual salary?"))
        assertNull(engine.match("What is your favorite color?"))

        engine.removeRule("salary")
        assertNull(engine.match("What is your annual salary?"))
    }

    @Test
    fun hybridAiRouter_persistsAnswerTone() {
        val storage = FakeSecureStorage()
        val router = HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage)
        assertEquals(HybridAiRouter.TONE_CONCISE, router.getAnswerTone())

        router.setAnswerTone(HybridAiRouter.TONE_PROFESSIONAL)
        assertEquals(HybridAiRouter.TONE_PROFESSIONAL, router.getAnswerTone())
        assertTrue(router.buildToneInstruction(HybridAiRouter.TONE_PROFESSIONAL).contains("formal"))
    }
}
