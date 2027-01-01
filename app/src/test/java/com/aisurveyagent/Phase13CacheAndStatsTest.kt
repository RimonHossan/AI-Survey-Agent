package com.aisurveyagent

import com.aisurveyagent.core.agent.AuditStatsCalculator
import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.domain.model.AuditLogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Phase13CacheAndStatsTest {

    @Test
    fun answerCache_normalizesPunctuationAndCase() {
        val cache = SurveyAnswerCache()
        assertNull(cache.getCachedAnswer("What is your occupation?"))

        cache.putApprovedAnswer("What is your occupation?", "Senior Manager")
        assertEquals("Senior Manager", cache.getCachedAnswer("  what is your occupation  "))
    }

    @Test
    fun auditStatsCalculator_countsActionsAndCacheHits() {
        val logs = listOf(
            AuditLogEntry(question = "Q1", proposedAnswer = "A1", action = "APPROVED", source = "CACHE_HIT"),
            AuditLogEntry(question = "Q2", proposedAnswer = "A2", action = "APPROVED", source = "LOCAL_FALLBACK"),
            AuditLogEntry(question = "Q3", proposedAnswer = "A3", action = "REJECTED", source = "CLOUD_GEMINI-2.5-FLASH")
        )
        val stats = AuditStatsCalculator.calculate(logs)
        assertEquals(3, stats.total)
        assertEquals(2, stats.approved)
        assertEquals(1, stats.rejected)
        assertEquals(1, stats.cacheHits)
    }
}
