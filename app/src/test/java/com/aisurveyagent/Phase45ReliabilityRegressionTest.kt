package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.security.SecureStorage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class Phase45ReliabilityRegressionTest {

    @Test
    fun rm10_surveyAppAllowlistHandlesConcurrentReadsAndWritesSafely() {
        val allowlist = SurveyAppAllowlist()
        val executor = Executors.newFixedThreadPool(4)
        try {
            val tasks = (1..4).map { worker ->
                Callable {
                    for (i in 0 until 100) {
                        val pkg = "com.survey.worker$worker.app$i"
                        allowlist.addAllowedPackage(pkg)
                        allowlist.isAllowed(pkg)
                        allowlist.exportCustomPackagesCsv()
                        allowlist.getCustomPackages()
                        if (i % 3 == 0) {
                            allowlist.removeCustomPackage(pkg)
                        }
                    }
                    true
                }
            }
            val results = executor.invokeAll(tasks).map { it.get() }
            assertTrue(results.all { it })
            assertTrue(allowlist.getCustomPackages().isNotEmpty())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun rm10_buildRequestBodyJsonSafelyEscapesControlCharactersAndQuotes() {
        val router = HybridAiRouter(
            secureStorage = InMemorySecureStorage(),
            budgetGuardrail = BudgetGuardrail(InMemorySecureStorage())
        )
        val trickyPrompt = "Line1\n\"Quoted\"\t\\Backslash\u0008\u000C\u0000End"
        val jsonStr = router.buildRequestBodyJson(trickyPrompt)

        val parsed = JSONObject(jsonStr)
        val extracted = parsed
            .getJSONArray("contents")
            .getJSONObject(0)
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")

        assertEquals(trickyPrompt, extracted)
    }

    private class InMemorySecureStorage : SecureStorage(null) {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }
}
