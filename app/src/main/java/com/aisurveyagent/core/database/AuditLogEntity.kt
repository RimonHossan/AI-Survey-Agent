package com.aisurveyagent.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.aisurveyagent.domain.model.AuditLogEntry

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val question: String,
    val proposedAnswer: String,
    val action: String,
    val source: String
) {
    fun toDomain() = AuditLogEntry(
        id = id,
        timestampMillis = timestampMillis,
        question = question,
        proposedAnswer = proposedAnswer,
        action = action,
        source = source
    )

    companion object {
        fun fromDomain(entry: AuditLogEntry) = AuditLogEntity(
            id = entry.id,
            timestampMillis = entry.timestampMillis,
            question = entry.question,
            proposedAnswer = entry.proposedAnswer,
            action = entry.action,
            source = entry.source
        )
    }
}
