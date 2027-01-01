package com.aisurveyagent.core.agent

import com.aisurveyagent.core.security.SecureStorage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuickReplyRuleEngine @Inject constructor(
    private val secureStorage: SecureStorage
) {
    private val rulesKey = "quick_reply_rules_v1"

    fun getRules(): Map<String, String> {
        val raw = secureStorage.getString(rulesKey) ?: return emptyMap()
        val result = linkedMapOf<String, String>()
        raw.lines().forEach { line ->
            val idx = line.indexOf("=>")
            if (idx > 0) {
                val keyword = line.substring(0, idx).trim().lowercase()
                val answer = line.substring(idx + 2).trim()
                if (keyword.isNotBlank() && answer.isNotBlank()) {
                    result[keyword] = answer
                }
            }
        }
        return result
    }

    fun addRule(keyword: String, answer: String) {
        val k = keyword.trim().lowercase()
        val a = answer.trim()
        if (k.isBlank() || a.isBlank()) return
        val updated = getRules().toMutableMap()
        updated[k] = a
        persist(updated)
    }

    fun removeRule(keyword: String) {
        val updated = getRules().toMutableMap()
        updated.remove(keyword.trim().lowercase())
        persist(updated)
    }

    fun match(question: String): String? {
        val q = question.lowercase()
        return getRules().entries.firstOrNull { (keyword, _) -> q.contains(keyword) }?.value
    }

    private fun persist(map: Map<String, String>) {
        val serialized = map.entries.joinToString("\n") { "${it.key}=>${it.value}" }
        secureStorage.putString(rulesKey, serialized)
    }
}
