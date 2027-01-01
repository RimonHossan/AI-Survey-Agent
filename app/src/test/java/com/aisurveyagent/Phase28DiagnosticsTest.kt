package com.aisurveyagent

import com.aisurveyagent.core.agent.DiagnosticsSnapshot
import com.aisurveyagent.core.agent.SystemDiagnosticsGenerator
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase28DiagnosticsTest {

    @Test
    fun diagnosticsGenerator_formatsAllCoreFieldsCleanly() {
        val report = SystemDiagnosticsGenerator.generate(
            DiagnosticsSnapshot(
                appVersion = "3.0.0",
                apiKeyConfigured = true,
                selectedModel = "gemini-2.5-flash",
                answerTone = "CONCISE",
                answerLanguage = "AUTO",
                dailySpendUsd = 0.0025,
                dailyLimitUsd = 1.00,
                minPacingSeconds = 3,
                todayApproved = 12,
                dailyGoal = 20,
                cacheSize = 8,
                quickRulesCount = 2,
                customAllowlistCount = 5,
                overlayOpacityPercent = 85
            )
        )
        assertTrue(report.contains("App Version      : 3.0.0"))
        assertTrue(report.contains("API Key Saved    : Yes"))
        assertTrue(report.contains("Daily Goal       : 12 / 20"))
        assertTrue(report.contains("Overlay Opacity  : 85%"))
    }
}
