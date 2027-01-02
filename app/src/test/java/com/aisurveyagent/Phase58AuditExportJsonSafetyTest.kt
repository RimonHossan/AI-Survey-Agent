package com.aisurveyagent

import com.aisurveyagent.core.agent.AuditLogExporter
import com.aisurveyagent.domain.model.AuditLogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase58AuditExportJsonSafetyTest {

    @Test
    fun exporterEscapesQuotesBackslashesAndEveryJsonControlCharacter() {
        val exporter = AuditLogExporter()
        val input = "quote=\" slash=\\ backspace=\b formfeed=\u000C newline=\n return=\r tab=\t nul=\u0000 unit=\u0001"
        val json = exporter.toJson(
            listOf(
                AuditLogEntry(
                    timestampMillis = 42L,
                    question = input,
                    proposedAnswer = input,
                    action = input,
                    source = input
                )
            )
        )

        assertTrue(json.contains("quote=\\\""))
        assertTrue(json.contains("slash=\\\\"))
        assertTrue(json.contains("backspace=\\b"))
        assertTrue(json.contains("formfeed=\\f"))
        assertTrue(json.contains("newline=\\n"))
        assertTrue(json.contains("return=\\r"))
        assertTrue(json.contains("tab=\\t"))
        assertTrue(json.contains("nul=\\u0000"))
        assertTrue(json.contains("unit=\\u0001"))
        assertTrue(json.contains("\"timestampMillis\": 42"))
    }

    @Test
    fun exporterPreservesUnicodeAndProducesEmptyArrayForNoEntries() {
        val exporter = AuditLogExporter()
        assertEquals("[\n\n]", exporter.toJson(emptyList()))

        val json = exporter.toJson(
            listOf(
                AuditLogEntry(
                    timestampMillis = 7L,
                    question = "বাংলা প্রশ্ন 🌍",
                    proposedAnswer = "উত্তর",
                    action = "APPROVED",
                    source = "LOCAL"
                )
            )
        )
        assertTrue(json.contains("বাংলা প্রশ্ন 🌍"))
        assertTrue(json.contains("উত্তর"))
    }
}
