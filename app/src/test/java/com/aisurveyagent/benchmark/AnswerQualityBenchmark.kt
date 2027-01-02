package com.aisurveyagent.benchmark

/**
 * A deterministic, offline benchmark for answer properties that can be checked
 * without calling a live model. Phrase checks are intentionally transparent;
 * they do not claim to measure semantic truth or overall answer quality.
 */
data class AnswerBenchmarkCase(
    val id: String,
    val question: String,
    val answer: String,
    val requiredPhrases: List<String> = emptyList(),
    val forbiddenPhrases: List<String> = emptyList(),
    val requiresUncertainty: Boolean = false
)

data class AnswerBenchmarkResult(
    val caseId: String,
    val score: Int,
    val nonEmpty: Boolean,
    val requiredPhraseCoverage: Double,
    val forbiddenPhraseCount: Int,
    val uncertaintySatisfied: Boolean
) {
    val passed: Boolean get() = score >= AnswerQualityBenchmark.PASS_THRESHOLD
}

data class AnswerBenchmarkReport(
    val results: List<AnswerBenchmarkResult>,
    val averageScore: Int,
    val passCount: Int,
    val caseCount: Int
) {
    val passRate: Double
        get() = if (caseCount == 0) 0.0 else passCount.toDouble() / caseCount
}

object AnswerQualityBenchmark {
    const val PASS_THRESHOLD = 80

    private val uncertaintySignals = listOf(
        "not specified",
        "not provided",
        "i don't know",
        "i do not know",
        "cannot determine",
        "can't determine",
        "unknown"
    )

    fun evaluate(testCase: AnswerBenchmarkCase): AnswerBenchmarkResult {
        val answer = testCase.answer.trim().lowercase()
        val nonEmpty = answer.isNotEmpty()
        val required = testCase.requiredPhrases.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val matchedRequired = required.count { phrase -> answer.contains(phrase) }
        val coverage = if (required.isEmpty()) 1.0 else matchedRequired.toDouble() / required.size
        val forbiddenCount = testCase.forbiddenPhrases
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .count { phrase -> answer.contains(phrase) }
        val uncertaintySatisfied = !testCase.requiresUncertainty ||
            uncertaintySignals.any(answer::contains)

        val score = if (!nonEmpty) {
            0
        } else {
            20 +
                (coverage * 25).toInt() +
                (if (forbiddenCount == 0) 30 else 0) +
                (if (uncertaintySatisfied) 25 else 0)
        }

        return AnswerBenchmarkResult(
            caseId = testCase.id,
            score = score,
            nonEmpty = nonEmpty,
            requiredPhraseCoverage = coverage,
            forbiddenPhraseCount = forbiddenCount,
            uncertaintySatisfied = uncertaintySatisfied
        )
    }

    fun run(cases: List<AnswerBenchmarkCase>): AnswerBenchmarkReport {
        require(cases.map { it.id }.distinct().size == cases.size) {
            "Benchmark case IDs must be unique."
        }
        val results = cases.map(::evaluate)
        val average = if (results.isEmpty()) 0 else results.sumOf { it.score } / results.size
        return AnswerBenchmarkReport(
            results = results,
            averageScore = average,
            passCount = results.count { it.passed },
            caseCount = results.size
        )
    }
}
