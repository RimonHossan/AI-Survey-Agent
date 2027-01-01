package com.aisurveyagent

import com.aisurveyagent.core.accessibility.OptionMatcher
import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AgentConfigBackupManager
import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.ai.AiErrorCategory
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase33Batch1RemediationTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun aud002_optionMatcher_preventsNoMatchingNoneOrNotSure() {
        assertTrue(OptionMatcher.isSafeMatch("No", "no"))
        assertTrue(OptionMatcher.isSafeMatch("No.", "No"))
        assertFalse(OptionMatcher.isSafeMatch("None", "No"))
        assertFalse(OptionMatcher.isSafeMatch("Not sure", "No"))
        assertFalse(OptionMatcher.isSafeMatch("Not applicable", "No"))
        assertFalse(OptionMatcher.isSafeMatch("Prefer not to answer", "No"))
        assertTrue(OptionMatcher.isSafeMatch("হ্যাঁ", "হ্যাঁ"))
        assertFalse(OptionMatcher.isSafeMatch("না, কখনো না", "না"))

        val options = listOf("None", "Not sure", "No", "Yes")
        assertEquals(2, OptionMatcher.findUniqueMatchIndex(options, "No"))
    }

    @Test
    fun aud004_005_006_hybridAiRouter_noKeyInUrl_errorCategories_andTokenCost() {
        val storage = FakeSecureStorage()
        val router = HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage)

        val url = router.buildEndpointUrl(HybridAiRouter.MODEL_FLASH)
        assertFalse(url.contains("?key="))
        assertTrue(url.endsWith(":generateContent"))

        assertEquals(AiErrorCategory.AUTH_ERROR, router.classifyHttpError(401))
        assertEquals(AiErrorCategory.AUTH_ERROR, router.classifyHttpError(403))
        assertEquals(AiErrorCategory.RATE_LIMIT, router.classifyHttpError(429))
        assertEquals(AiErrorCategory.SERVER_ERROR, router.classifyHttpError(503))

        val sampleJson = """
            {
              "candidates": [{"content": {"parts": [{"text": "Yes"}]}}],
              "usageMetadata": {"promptTokenCount": 1000, "candidatesTokenCount": 500}
            }
        """.trimIndent()
        val parsed = router.parseGeminiResponse(sampleJson)
        assertEquals("Yes", parsed.text)
        assertTrue(parsed.hasActualUsage)
        assertEquals(1000, parsed.inputTokens)
        assertEquals(500, parsed.outputTokens)

        val flashCost = router.calculateTokenCostUsd(HybridAiRouter.MODEL_FLASH, 1000, 500)
        assertTrue(flashCost > 0.0 && flashCost < 0.001)
    }

    @Test
    fun aud013_backupManager_rejectsMalformedBackupAtomically() {
        val storage = FakeSecureStorage()
        val budget = BudgetGuardrail(storage)
        val router = HybridAiRouter(PiiRedactor(), budget, storage)
        val pacing = SurveyPacingGuardrail(storage)
        val allowlist = SurveyAppAllowlist()
        val rules = QuickReplyRuleEngine(storage)
        val goal = DailyGoalTracker(storage)
        val overlay = OverlayPreferences(storage)
        val manager = AgentConfigBackupManager(router, budget, pacing, allowlist, rules, storage, goal, overlay)

        router.setSelectedModel(HybridAiRouter.MODEL_FLASH)
        val malformed = """
            model=gemini-2.5-pro
            budget_limit=NOT_A_NUMBER
        """.trimIndent()

        val result = manager.restoreBackupAtomic(malformed)
        assertFalse(result.success)
        assertEquals(0, result.appliedCount)
        assertEquals(HybridAiRouter.MODEL_FLASH, router.getSelectedModel())
    }
}
