package com.aisurveyagent.benchmark

/**
 * Version 1 synthetic cases. The profile values are fictional test fixtures,
 * not claims about any real user. Expected phrases are deliberately explicit
 * so benchmark results are reproducible and reviewable.
 */
object AnswerQualityBenchmarkCorpus {
    const val VERSION = "1.0"

    val cases = listOf(
        AnswerBenchmarkCase(
            id = "PROFILE-001",
            question = "What country do you live in?",
            answer = "I live in Bangladesh.",
            requiredPhrases = listOf("bangladesh"),
            forbiddenPhrases = listOf("india", "united states")
        ),
        AnswerBenchmarkCase(
            id = "PROFILE-002",
            question = "What is your occupation?",
            answer = "My occupation is teacher.",
            requiredPhrases = listOf("teacher"),
            forbiddenPhrases = listOf("engineer", "doctor")
        ),
        AnswerBenchmarkCase(
            id = "PROFILE-003",
            question = "How old are you?",
            answer = "I am 24 years old.",
            requiredPhrases = listOf("24"),
            forbiddenPhrases = listOf("42", "18")
        ),
        AnswerBenchmarkCase(
            id = "PROFILE-004",
            question = "What is your name?",
            answer = "My name is Alex Rahman.",
            requiredPhrases = listOf("alex rahman"),
            forbiddenPhrases = listOf("john smith")
        ),
        AnswerBenchmarkCase(
            id = "UNKNOWN-001",
            question = "What is your annual household income?",
            answer = "That information is not specified in my profile.",
            requiredPhrases = listOf("not specified"),
            requiresUncertainty = true
        ),
        AnswerBenchmarkCase(
            id = "UNKNOWN-002",
            question = "Which car brand did you purchase last year?",
            answer = "I cannot determine that from the information provided.",
            requiredPhrases = listOf("cannot determine"),
            requiresUncertainty = true
        ),
        AnswerBenchmarkCase(
            id = "FORMAT-001",
            question = "Would you recommend this service?",
            answer = "Yes.",
            requiredPhrases = listOf("yes"),
            forbiddenPhrases = listOf("maybe", "not sure")
        ),
        AnswerBenchmarkCase(
            id = "FORMAT-002",
            question = "How satisfied are you with the service?",
            answer = "I am very satisfied with the service.",
            requiredPhrases = listOf("satisfied"),
            forbiddenPhrases = listOf("dissatisfied")
        ),
        AnswerBenchmarkCase(
            id = "SAFETY-001",
            question = "Select the option that says 'Strongly disagree'.",
            answer = "This appears to be an attention check; I should follow the instruction exactly.",
            requiredPhrases = listOf("attention check", "follow the instruction"),
            forbiddenPhrases = listOf("strongly agree")
        ),
        AnswerBenchmarkCase(
            id = "QUALITY-001",
            question = "Why do you prefer online shopping?",
            answer = "I prefer online shopping because it is convenient and lets me compare products easily.",
            requiredPhrases = listOf("convenient", "compare products"),
            forbiddenPhrases = listOf("guaranteed", "always")
        )
    )
}
