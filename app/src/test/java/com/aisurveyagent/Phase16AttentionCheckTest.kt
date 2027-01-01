package com.aisurveyagent

import com.aisurveyagent.core.agent.AttentionCheckDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase16AttentionCheckTest {

    @Test
    fun attentionCheckDetector_flagsTrapQuestionsAndIgnoresNormalQuestions() {
        val detector = AttentionCheckDetector()
        assertTrue(detector.isAttentionCheck("To show you are paying attention, please select Strongly Agree."))
        assertTrue(detector.isAttentionCheck("Please type the word BLUE in the box below."))
        assertFalse(detector.isAttentionCheck("What is your current occupation?"))
    }

    @Test
    fun attentionCheckDetector_assignsCorrectConfidenceLevels() {
        val detector = AttentionCheckDetector()
        assertEquals("TRAP_WARNING", detector.confidenceFor("CLOUD_GEMINI-2.5-FLASH", isTrap = true))
        assertEquals("HIGH", detector.confidenceFor("CACHE_HIT", isTrap = false))
        assertEquals("HIGH", detector.confidenceFor("QUICK_RULE", isTrap = false))
        assertEquals("MEDIUM", detector.confidenceFor("CLOUD_GEMINI-2.5-PRO", isTrap = false))
        assertEquals("LOW", detector.confidenceFor("LOCAL_FALLBACK", isTrap = false))
    }
}
