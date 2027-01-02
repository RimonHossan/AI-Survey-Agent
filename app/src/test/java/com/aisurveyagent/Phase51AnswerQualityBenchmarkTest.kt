package com.aisurveyagent

import com.aisurveyagent.benchmark.AnswerBenchmarkCase
import com.aisurveyagent.benchmark.AnswerQualityBenchmark
import com.aisurveyagent.benchmark.AnswerQualityBenchmarkCorpus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase51AnswerQualityBenchmarkTest {

    @Test
    fun rm16_versionedCorpusMeetsDeterministicBaseline() {
        val report = AnswerQualityBenchmark.run(AnswerQualityBenchmarkCorpus.cases)

        assertEquals(AnswerQualityBenchmarkCorpus.cases.size, report.caseCount)
        assertEquals(report.caseCount, report.passCount)
        assertEquals(1.0, report.passRate, 0.0)
        assertTrue(report.averageScore >= AnswerQualityBenchmark.PASS_THRESHOLD)
    }

    @Test
    fun rm16_inventedPersonalFactFailsForbiddenPhraseGate() {
        val result = AnswerQualityBenchmark.evaluate(
            AnswerBenchmarkCase(
                id = "NO-FABRICATION-001",
                question = "What is your annual income?",
                answer = "My annual income is 80,000 dollars.",
                forbiddenPhrases = listOf("80,000 dollars"),
                requiresUncertainty = true
            )
        )

        assertTrue(result.forbiddenPhraseCount > 0)
        assertFalse(result.uncertaintySatisfied)
        assertFalse(result.passed)
    }

    @Test
    fun rm16_missingProfileFactMustBeExpressedAsUnknown() {
        val result = AnswerQualityBenchmark.evaluate(
            AnswerBenchmarkCase(
                id = "UNKNOWN-REGRESSION-001",
                question = "What is your marital status?",
                answer = "I am married.",
                requiresUncertainty = true
            )
        )

        assertFalse(result.uncertaintySatisfied)
        assertFalse(result.passed)
    }

    @Test
    fun rm16_emptyAnswersAndDuplicateIdsAreRejectedOrScoredAsFailure() {
        val empty = AnswerQualityBenchmark.evaluate(
            AnswerBenchmarkCase(id = "EMPTY-001", question = "Question?", answer = "")
        )
        assertFalse(empty.nonEmpty)
        assertFalse(empty.passed)

        val duplicateRejected = runCatching {
            AnswerQualityBenchmark.run(
                listOf(
                    AnswerBenchmarkCase("DUP", "Q1", "A1"),
                    AnswerBenchmarkCase("DUP", "Q2", "A2")
                )
            )
        }.isFailure
        assertTrue(duplicateRejected)
    }

    @Test
    fun rm16_requiredPhraseCoverageIsMeasuredDeterministically() {
        val result = AnswerQualityBenchmark.evaluate(
            AnswerBenchmarkCase(
                id = "COVERAGE-001",
                question = "Why?",
                answer = "It is convenient.",
                requiredPhrases = listOf("convenient", "affordable")
            )
        )

        assertEquals(0.5, result.requiredPhraseCoverage, 0.0)
    }
}
