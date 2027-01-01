package com.aisurveyagent.core.agent

import com.aisurveyagent.domain.model.AuditLogEntry
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuditLogExporter @Inject constructor() {
    fun toJson(entries: List<AuditLogEntry>): String {
        val items = entries.joinToString(",\n") { entry ->
            """  {
    "timestampMillis": ${entry.timestampMillis},
    "action": "${escape(entry.action)}",
    "source": "${escape(entry.source)}",
    "question": "${escape(entry.question)}",
    "proposedAnswer": "${escape(entry.proposedAnswer)}"
  }"""
        }
        return "[\n$items\n]"
    }

    private fun escape(text: String): String =
        text.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
}
