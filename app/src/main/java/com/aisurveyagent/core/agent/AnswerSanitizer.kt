package com.aisurveyagent.core.agent

object AnswerSanitizer {

    private val boilerplatePrefixes = listOf(
        "here is the answer:",
        "here's the answer:",
        "here is a concise answer:",
        "sure, here is the answer:",
        "sure,",
        "answer:",
        "response:"
    )

    fun sanitize(rawAnswer: String): String {
        var cleaned = rawAnswer.trim()
        var changed = true
        while (changed) {
            changed = false
            val lower = cleaned.lowercase()
            for (prefix in boilerplatePrefixes) {
                if (lower.startsWith(prefix)) {
                    cleaned = cleaned.substring(prefix.length).trim()
                    changed = true
                    break
                }
            }
        }
        if (cleaned.length >= 2 &&
            ((cleaned.startsWith("\"") && cleaned.endsWith("\"")) ||
                (cleaned.startsWith("'") && cleaned.endsWith("'")))
        ) {
            cleaned = cleaned.substring(1, cleaned.length - 1).trim()
        }
        return cleaned.replace(Regex("\\s+"), " ")
    }

    fun evaluateQualityNote(answer: String, questionType: QuestionType): String {
        val len = answer.trim().length
        if (len == 0) return "⚠️ Empty answer"
        if (questionType == QuestionType.OPEN_ENDED && len < 15) {
            return "ℹ️ Short open-ended answer ($len chars)"
        }
        if (len > 300) {
            return "⚠️ Long answer ($len chars) — may exceed box limit"
        }
        return ""
    }
}
