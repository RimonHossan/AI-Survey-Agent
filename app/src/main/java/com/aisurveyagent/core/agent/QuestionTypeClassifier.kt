package com.aisurveyagent.core.agent

import javax.inject.Inject
import javax.inject.Singleton

enum class QuestionType {
    ATTENTION_CHECK,
    DEMOGRAPHIC,
    YES_NO,
    RATING_SCALE,
    OPEN_ENDED
}

@Singleton
class QuestionTypeClassifier @Inject constructor(
    private val attentionCheckDetector: AttentionCheckDetector
) {
    private val demographicKeywords = listOf(
        "age", "how old", "occupation", "job", "country", "gender", "income", "education", "married"
    )
    private val ratingKeywords = listOf(
        "how satisfied", "rate your", "scale of", "likely are you", "strongly agree", "1 to 5", "1 to 10"
    )
    private val yesNoPrefixes = listOf(
        "do you", "have you", "are you", "did you", "would you", "is this", "can you"
    )

    fun classify(question: String): QuestionType {
        if (attentionCheckDetector.isAttentionCheck(question)) {
            return QuestionType.ATTENTION_CHECK
        }
        val lower = question.trim().lowercase()
        return when {
            demographicKeywords.any { lower.contains(it) } -> QuestionType.DEMOGRAPHIC
            ratingKeywords.any { lower.contains(it) } -> QuestionType.RATING_SCALE
            yesNoPrefixes.any { lower.startsWith(it) || lower.contains(" $it ") } -> QuestionType.YES_NO
            else -> QuestionType.OPEN_ENDED
        }
    }
}
