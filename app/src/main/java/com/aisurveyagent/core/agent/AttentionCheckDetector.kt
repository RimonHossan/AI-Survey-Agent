package com.aisurveyagent.core.agent

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttentionCheckDetector @Inject constructor() {

    private val trapPhrases = listOf(
        "paying attention",
        "reading carefully",
        "attention check",
        "ignore this question",
        "ignore the question",
        "select the option",
        "type the word",
        "to verify you are human",
        "prove you are not a bot",
        "leave this blank",
        "do not answer"
    )

    fun isAttentionCheck(question: String): Boolean {
        val lower = question.lowercase()
        return trapPhrases.any { lower.contains(it) }
    }

    fun confidenceFor(source: String, isTrap: Boolean): String {
        if (isTrap) return "TRAP_WARNING"
        return when {
            source == "CACHE_HIT" || source == "QUICK_RULE" -> "HIGH"
            source.startsWith("CLOUD_") -> "MEDIUM"
            else -> "LOW"
        }
    }
}
