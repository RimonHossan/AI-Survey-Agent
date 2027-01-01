package com.aisurveyagent.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `audit_logs` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `question` TEXT NOT NULL,
                    `proposedAnswer` TEXT NOT NULL,
                    `action` TEXT NOT NULL,
                    `source` TEXT NOT NULL,
                    `timestampMillis` INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `cached_answers` (
                    `normalizedQuestion` TEXT NOT NULL,
                    `answer` TEXT NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`normalizedQuestion`)
                )
                """.trimIndent()
            )
        }
    }
}
