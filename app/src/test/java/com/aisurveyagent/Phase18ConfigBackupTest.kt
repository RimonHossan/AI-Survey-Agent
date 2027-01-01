package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AgentConfigBackupManager
import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase18ConfigBackupTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun configBackupManager_roundTripsSettingsWithoutExposingApiKey() {
        val storage1 = FakeSecureStorage()
        val budget1 = BudgetGuardrail(storage1)
        val router1 = HybridAiRouter(PiiRedactor(), budget1, storage1)
        val pacing1 = SurveyPacingGuardrail(storage1)
        val allowlist1 = SurveyAppAllowlist()
        val rules1 = QuickReplyRuleEngine(storage1)
        val goal1 = DailyGoalTracker(storage1)
        val overlay1 = OverlayPreferences(storage1)

        router1.saveApiKey("SUPER_SECRET_KEY_123")
        router1.setSelectedModel(HybridAiRouter.MODEL_PRO)
        router1.setAnswerTone(HybridAiRouter.TONE_PROFESSIONAL)
        router1.setAnswerLanguage(HybridAiRouter.LANG_BENGALI)
        budget1.setDailyLimitUsd(1.75)
        pacing1.setMinSecondsPerQuestion(5)
        goal1.setDailyGoal(35)
        overlay1.setOpacityPercent(65)
        allowlist1.addAllowedPackage("com.attapoll.app")
        rules1.addRule("salary", "Prefer not to say")

        val manager1 = AgentConfigBackupManager(router1, budget1, pacing1, allowlist1, rules1, storage1, goal1, overlay1)
        val backupText = manager1.exportBackup()

        assertFalse(backupText.contains("SUPER_SECRET_KEY_123"))

        val storage2 = FakeSecureStorage()
        val budget2 = BudgetGuardrail(storage2)
        val router2 = HybridAiRouter(PiiRedactor(), budget2, storage2)
        val pacing2 = SurveyPacingGuardrail(storage2)
        val allowlist2 = SurveyAppAllowlist()
        val rules2 = QuickReplyRuleEngine(storage2)
        val goal2 = DailyGoalTracker(storage2)
        val overlay2 = OverlayPreferences(storage2)
        val manager2 = AgentConfigBackupManager(router2, budget2, pacing2, allowlist2, rules2, storage2, goal2, overlay2)

        val restored = manager2.restoreBackup(backupText)
        assertTrue(restored >= 9)
        assertEquals(HybridAiRouter.MODEL_PRO, router2.getSelectedModel())
        assertEquals(HybridAiRouter.TONE_PROFESSIONAL, router2.getAnswerTone())
        assertEquals(HybridAiRouter.LANG_BENGALI, router2.getAnswerLanguage())
        assertEquals(1.75, budget2.getDailyLimitUsd(), 0.001)
        assertEquals(5, pacing2.getMinSecondsPerQuestion())
        assertEquals(35, goal2.getDailyGoal())
        assertEquals(65, overlay2.getOpacityPercent())
        assertTrue(allowlist2.isAllowed("com.attapoll.app"))
        assertEquals("Prefer not to say", rules2.match("What is your salary?"))
    }
}
