package com.aisurveyagent

import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase26LanguageAndGoalTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun dailyGoalTracker_tracksProgressAndAutoResetsNextDay() {
        val tracker = DailyGoalTracker(FakeSecureStorage())
        tracker.setDailyGoal(2)
        assertEquals(2, tracker.getDailyGoal())

        assertEquals(1, tracker.recordApproval(currentDate = "2027-01-01"))
        assertFalse(tracker.isGoalReached(currentDate = "2027-01-01"))

        assertEquals(2, tracker.recordApproval(currentDate = "2027-01-01"))
        assertTrue(tracker.isGoalReached(currentDate = "2027-01-01"))

        // Next day resets count to 0
        assertEquals(0, tracker.getTodayCount(currentDate = "2027-01-02"))
        assertFalse(tracker.isGoalReached(currentDate = "2027-01-02"))
    }

    @Test
    fun hybridAiRouter_persistsLanguagePreference() {
        val storage = FakeSecureStorage()
        val router = HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage)
        assertEquals(HybridAiRouter.LANG_AUTO, router.getAnswerLanguage())

        router.setAnswerLanguage(HybridAiRouter.LANG_BENGALI)
        assertEquals(HybridAiRouter.LANG_BENGALI, router.getAnswerLanguage())
        assertTrue(router.buildLanguageInstruction(HybridAiRouter.LANG_BENGALI).contains("Bengali"))
    }
}
