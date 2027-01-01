package com.aisurveyagent.core.database

import com.aisurveyagent.domain.model.AuditLogEntry
import com.aisurveyagent.domain.repository.AuditLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuditLogRepositoryImpl @Inject constructor(
    private val dao: AuditLogDao
) : AuditLogRepository {
    override fun observeLogs(): Flow<List<AuditLogEntry>> =
        dao.observeRecentLogs().map { list -> list.map { it.toDomain() } }

    override suspend fun recordLog(entry: AuditLogEntry) {
        dao.insertLog(AuditLogEntity.fromDomain(entry))
    }

    override suspend fun clearLogs() {
        dao.clearAll()
    }
}
