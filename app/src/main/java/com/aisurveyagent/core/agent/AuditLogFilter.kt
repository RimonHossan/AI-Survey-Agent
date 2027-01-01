package com.aisurveyagent.core.agent

import com.aisurveyagent.domain.model.AuditLogEntry

object AuditLogFilter {
    const val FILTER_ALL = "ALL"
    const val FILTER_APPROVED = "APPROVED"
    const val FILTER_REJECTED = "REJECTED"

    fun filter(
        entries: List<AuditLogEntry>,
        actionFilter: String = FILTER_ALL,
        query: String = ""
    ): List<AuditLogEntry> {
        val cleanedQuery = query.trim().lowercase()
        return entries.filter { entry ->
            val matchesAction = actionFilter == FILTER_ALL || entry.action.equals(actionFilter, ignoreCase = true)
            val matchesQuery = cleanedQuery.isBlank() ||
                entry.question.lowercase().contains(cleanedQuery) ||
                entry.proposedAnswer.lowercase().contains(cleanedQuery) ||
                entry.source.lowercase().contains(cleanedQuery)
            matchesAction && matchesQuery
        }
    }
}
