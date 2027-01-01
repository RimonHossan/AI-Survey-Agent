package com.aisurveyagent.domain.model

data class AuditLogEntry(
    val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val question: String,
    val proposedAnswer: String,
    val action: String,
    val source: String
) {
    fun summaryLine(): String = "[$action | $source] Q: $question -> A: $proposedAnswer"
}
