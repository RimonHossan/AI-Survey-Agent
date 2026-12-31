package com.aisurveyagent.core.ai

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PiiRedactor @Inject constructor() {
    private val emailRegex = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
    private val phoneRegex = Regex("(\\+?\\d{1,3}[-.\\s]?)?(\\(?\\d{3,4}\\)?[-.\\s]?)?\\d{3,4}[-.\\s]?\\d{4}")
    private val cardRegex = Regex("\\b(?:\\d[ -]*?){13,16}\\b")

    fun redact(input: String): String {
        var sanitized = emailRegex.replace(input, "[REDACTED_EMAIL]")
        sanitized = cardRegex.replace(sanitized, "[REDACTED_CARD]")
        sanitized = phoneRegex.replace(sanitized, "[REDACTED_PHONE]")
        return sanitized
    }
}
