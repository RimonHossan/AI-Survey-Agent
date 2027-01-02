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

    /**
     * Escapes every character that JSON strings cannot contain literally.
     * In particular, CR, tabs and the remaining U+0000..U+001F controls
     * must not be allowed to corrupt an exported audit record.
     */
    private fun escape(text: String): String = buildString(text.length) {
        text.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (char.code < 0x20) {
                        append("\\u")
                        append(char.code.toString(16).padStart(4, '0'))
                    } else {
                        append(char)
                    }
                }
            }
        }
    }
}
