package com.aisurveyagent.core.ai

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PiiRedactor @Inject constructor() {
    private val emailRegex = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
    private val govIdRegex = Regex(
        "(?i)\\b(?:nid|national\\s*id|passport|ssn|voter\\s*id)\\s*[:#-]?\\s*[A-Z0-9০-৯-]{6,20}\\b"
    )
    private val dobRegex = Regex(
        "(?i)(?:\\b(?:dob|date\\s*of\\s*birth|born)\\s*[:#-]?\\s*)?\\b(?:\\d{4}[-/]\\d{2}[-/]\\d{2}|\\d{2}[-/]\\d{2}[-/]\\d{4})\\b"
    )
    private val cardRegex = Regex("\\b(?:\\d[ -]*?){13,16}\\b")
    private val phoneRegex = Regex(
        "(\\+?[0-9০-৯]{1,3}[-.\\s]?)?(\\(?[0-9০-৯]{3,4}\\)?[-.\\s]?)?[0-9০-৯]{3,4}[-.\\s]?[0-9০-৯]{4}"
    )
    private val addressRegex = Regex(
        "(?i)\\b(?:house|road|street|st\\.?|ave\\.?|avenue|block|sector|flat|apt\\.?)\\s*[:#-]?\\s*[A-Za-z0-9০-৯/-]{1,15}(?:\\s*,\\s*[A-Za-z0-9০-৯\\s-]{2,30})?"
    )

    fun redact(input: String): String {
        var sanitized = emailRegex.replace(input, "[REDACTED_EMAIL]")
        sanitized = govIdRegex.replace(sanitized, "[REDACTED_GOV_ID]")
        sanitized = dobRegex.replace(sanitized, "[REDACTED_DOB]")
        sanitized = cardRegex.replace(sanitized, "[REDACTED_CARD]")
        sanitized = phoneRegex.replace(sanitized, "[REDACTED_PHONE]")
        sanitized = addressRegex.replace(sanitized, "[REDACTED_ADDRESS]")
        return sanitized
    }
}
