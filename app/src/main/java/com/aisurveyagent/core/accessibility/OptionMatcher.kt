package com.aisurveyagent.core.accessibility

object OptionMatcher {

    fun normalize(text: String): String {
        return text.trim()
            .lowercase()
            .replace(Regex("[.,!?;:\"'()\\[\\]]"), "")
            .replace(Regex("\\s+"), " ")
    }

    fun isSafeMatch(candidateOption: String, targetAnswer: String): Boolean {
        val normCandidate = normalize(candidateOption)
        val normTarget = normalize(targetAnswer)
        if (normCandidate.isBlank() || normTarget.isBlank()) return false
        return normCandidate == normTarget
    }

    fun findUniqueMatchIndex(options: List<String>, targetAnswer: String): Int {
        val matches = options.indices.filter { idx -> isSafeMatch(options[idx], targetAnswer) }
        return if (matches.size == 1) matches.first() else -1
    }
}
