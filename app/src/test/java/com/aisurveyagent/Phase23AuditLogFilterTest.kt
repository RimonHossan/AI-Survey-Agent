package com.aisurveyagent

import com.aisurveyagent.core.agent.AuditLogFilter
import com.aisurveyagent.domain.model.AuditLogEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase23AuditLogFilterTest {

    private val sampleLogs = listOf(
        AuditLogEntry(question = "What is your occupation?", proposedAnswer = "Senior Manager", action = "APPROVED", source = "CACHE_HIT"),
        AuditLogEntry(question = "What is your age?", proposedAnswer = "35", action = "REJECTED", source = "LOCAL_FALLBACK"),
        AuditLogEntry(question = "Do you shop online?", proposedAnswer = "Yes", action = "APPROVED", source = "CLOUD_GEMINI-2.5-FLASH")
    )

    @Test
    fun filter_filtersByActionAndKeywordCaseInsensitively() {
        assertEquals(3, AuditLogFilter.filter(sampleLogs).size)
        assertEquals(2, AuditLogFilter.filter(sampleLogs, actionFilter = AuditLogFilter.FILTER_APPROVED).size)
        assertEquals(1, AuditLogFilter.filter(sampleLogs, actionFilter = AuditLogFilter.FILTER_REJECTED).size)

        val searchResult = AuditLogFilter.filter(
            entries = sampleLogs,
            actionFilter = AuditLogFilter.FILTER_APPROVED,
            query = "manager"
        )
        assertEquals(1, searchResult.size)
        assertEquals("What is your occupation?", searchResult.first().question)
    }
}
