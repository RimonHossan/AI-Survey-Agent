package com.aisurveyagent.core.ai

object PiiRedactionAudit {
    private val redactedTagRegex = Regex("\\[REDACTED_[A-Z_]+]")

    fun countRedactedItems(redactedText: String): Int {
        return redactedTagRegex.findAll(redactedText).count()
    }

    fun formatPrivacyBadge(redactedText: String): String {
        val count = countRedactedItems(redactedText)
        return if (count > 0) "🔒 $count PII item(s) masked" else ""
    }
}
