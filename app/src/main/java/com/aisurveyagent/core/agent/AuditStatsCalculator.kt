package com.aisurveyagent.core.agent

import com.aisurveyagent.domain.model.AuditLogEntry

data class AuditStats(
    val total: Int,
    val approved: Int,
    val rejected: Int,
    val cacheHits: Int
)

object AuditStatsCalculator {
    fun calculate(entries: List<AuditLogEntry>): AuditStats {
        return AuditStats(
            total = entries.size,
            approved = entries.count { it.action == "APPROVED" },
            rejected = entries.count { it.action == "REJECTED" },
            cacheHits = entries.count { it.source == "CACHE_HIT" }
        )
    }
}
