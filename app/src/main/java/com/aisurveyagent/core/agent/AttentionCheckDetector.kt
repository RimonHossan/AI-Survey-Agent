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
        "do not answer",
        "for quality control",
        "quality check",
        "option indicated in this instruction"
    )

    private val explicitSelectionTrapRegex = Regex(
        """\b(?:please\s+)?(?:select|choose|pick)\s+(?:option\s+\d+|strongly\s+agree|strongly\s+disagree|neither\s+agree\s+nor\s+disagree)\b"""
    )

    fun normalize(text: String): String {
        return text
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .replace('\u201C', '"')
            .replace('\u201D', '"')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun isAttentionCheck(question: String): Boolean {
        val normalized = normalize(question).lowercase()
        if (normalized.isEmpty()) return false
        return trapPhrases.any { normalized.contains(it) } ||
            explicitSelectionTrapRegex.containsMatchIn(normalized)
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
