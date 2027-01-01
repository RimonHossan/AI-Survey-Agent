package com.aisurveyagent

import com.aisurveyagent.domain.model.AuditLogEntry
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase07AuditLogTest {
    @Test
    fun auditLogEntry_formatsSummaryCorrectly() {
        val entry = AuditLogEntry(
            question = "What is your occupation?",
            proposedAnswer = "Senior Manager (Software Developer)",
            action = "APPROVED",
            source = "LOCAL_FALLBACK"
        )
        val summary = entry.summaryLine()
        assertTrue(summary.contains("APPROVED"))
        assertTrue(summary.contains("LOCAL_FALLBACK"))
        assertTrue(summary.contains("Senior Manager"))
    }
}
