package com.aisurveyagent.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [UserProfileEntity::class, AuditLogEntity::class, CachedAnswerEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun cachedAnswerDao(): CachedAnswerDao
}
