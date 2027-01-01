package com.aisurveyagent.domain.repository

import com.aisurveyagent.domain.model.AuditLogEntry
import kotlinx.coroutines.flow.Flow

interface AuditLogRepository {
    fun observeLogs(): Flow<List<AuditLogEntry>>
    suspend fun recordLog(entry: AuditLogEntry)
    suspend fun clearLogs()
}
