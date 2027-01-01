package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SensitiveAppShield
import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AuditStats
import com.aisurveyagent.core.agent.SessionSummaryFormatter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase22SensitiveShieldAndSummaryTest {

    @Test
    fun sensitiveAppShield_hardBlocksBankingAndPasswordAppsEvenIfAdded() {
        assertTrue(SensitiveAppShield.isSensitivePackage("com.bkash.customerapp"))
        assertTrue(SensitiveAppShield.isSensitivePackage("com.x8bit.bitwarden"))
        assertFalse(SensitiveAppShield.isSensitivePackage("com.attapoll.app"))

        val allowlist = SurveyAppAllowlist()
        assertFalse(allowlist.addAllowedPackage("com.bkash.customerapp"))
        assertFalse(allowlist.isAllowed("com.bkash.customerapp"))
        assertTrue(allowlist.addAllowedPackage("com.attapoll.app"))
        assertTrue(allowlist.isAllowed("com.attapoll.app"))
    }

    @Test
    fun sessionSummaryFormatter_includesStatsAndEstimatedSavings() {
        val summary = SessionSummaryFormatter.format(
            AuditStats(total = 12, approved = 10, rejected = 2, cacheHits = 4),
            estimatedCostPerCallUsd = 0.0005
        )
        assertTrue(summary.contains("Approved Answers     : 10"))
        assertTrue(summary.contains("Cache Hits (0 Cost)  : 4"))
        assertTrue(summary.contains("$0.0020"))
    }
}
