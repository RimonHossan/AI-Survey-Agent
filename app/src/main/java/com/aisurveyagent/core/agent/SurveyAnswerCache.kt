package com.aisurveyagent.core.agent

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SurveyAnswerCache @Inject constructor() {
    private val cache = ConcurrentHashMap<String, String>()

    fun normalize(question: String): String {
        return question.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), "")
            .replace(Regex("\\s+"), " ")
    }

    fun putApprovedAnswer(question: String, answer: String) {
        val key = normalize(question)
        if (key.isNotBlank() && answer.isNotBlank()) {
            cache[key] = answer.trim()
        }
    }

    fun getCachedAnswer(question: String): String? {
        val key = normalize(question)
        return if (key.isBlank()) null else cache[key]
    }

    fun size(): Int = cache.size

    fun clear() = cache.clear()
}
