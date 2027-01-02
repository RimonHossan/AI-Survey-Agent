package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.ai.buildGeminiRequestBodyJson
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
    fun rm10_buildGeminiRequestBodyJsonSafelyEscapesControlCharactersAndQuotes() {
        val trickyPrompt = "Line1\n\"Quoted\"\t\\Backslash\u0008\u000C\u0000End"
        val jsonStr = buildGeminiRequestBodyJson(trickyPrompt)

        val expected = """{"contents":[{"parts":[{"text":"Line1\n\"Quoted\"\t\\Backslash\b\f\u0000End"}]}]}"""
        assertEquals(expected, jsonStr)
    }
}
