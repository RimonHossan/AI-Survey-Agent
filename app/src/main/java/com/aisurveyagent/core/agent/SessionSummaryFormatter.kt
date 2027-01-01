package com.aisurveyagent.core.agent

import java.util.Locale

object SessionSummaryFormatter {
    fun format(stats: AuditStats, estimatedCostPerCallUsd: Double = 0.0005): String {
        val savedUsd = stats.cacheHits * estimatedCostPerCallUsd
        return buildString {
            appendLine("=== AI Survey Agent Session Summary ===")
            appendLine("Total Logged Actions : ${stats.total}")
            appendLine("Approved Answers     : ${stats.approved}")
            appendLine("Rejected Answers     : ${stats.rejected}")
            appendLine("Cache Hits (0 Cost)  : ${stats.cacheHits}")
            append("Estimated API Saved  : $${"%.4f".format(Locale.US, savedUsd)}")
        }
    }
}
