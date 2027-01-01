package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AuditLogExporter
import com.aisurveyagent.domain.model.AuditLogEntry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase11SettingsAndExportTest {

    @Test
    fun allowlist_loadsAndExportsCustomCsv() {
        val allowlist = SurveyAppAllowlist()
        allowlist.loadCustomPackagesFromCsv("com.attapoll.app, com.swagbucks.answers")
        assertTrue(allowlist.isAllowed("com.attapoll.app"))
        assertTrue(allowlist.exportCustomPackagesCsv().contains("com.swagbucks.answers"))

        allowlist.removeCustomPackage("com.attapoll.app")
        assertFalse(allowlist.isAllowed("com.attapoll.app"))
    }

    @Test
    fun auditLogExporter_formatsValidJsonSnippet() {
        val exporter = AuditLogExporter()
        val json = exporter.toJson(
            listOf(
                AuditLogEntry(
                    timestampMillis = 1000L,
                    question = "Your \"job\"?",
                    proposedAnswer = "Senior Manager",
                    action = "APPROVED",
                    source = "LOCAL_FALLBACK"
                )
            )
        )
        assertTrue(json.contains("\"action\": \"APPROVED\""))
        assertTrue(json.contains("Your \\\"job\\\"?"))
    }
}
