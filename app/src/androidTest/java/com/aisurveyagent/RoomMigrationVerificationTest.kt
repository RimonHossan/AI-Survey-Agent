package com.aisurveyagent

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.aisurveyagent.core.database.AppDatabase
import com.aisurveyagent.core.database.DatabaseMigrations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomMigrationVerificationTest {

    private val testDbName = "migration-verification-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate1To2_preservesUserProfileAndCreatesAuditLogs() {
        helper.createDatabase(testDbName, 1).apply {
            execSQL(
                "INSERT INTO user_profile (id, fullName, age, occupation, interests, country) " +
                    "VALUES (1, 'Alice', '30', 'Engineer', 'Tech', 'BD')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(testDbName, 2, true, DatabaseMigrations.MIGRATION_1_2)
        val cursor = db.query("SELECT fullName, occupation FROM user_profile WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals("Alice", cursor.getString(0))
        assertEquals("Engineer", cursor.getString(1))
        cursor.close()
        db.close()
    }

    @Test
    fun migrate2To3_preservesAuditLogsAndCreatesCachedAnswers() {
        helper.createDatabase(testDbName, 2).apply {
            execSQL(
                "INSERT INTO audit_logs (timestampMillis, question, proposedAnswer, action, source) " +
                    "VALUES (1700000000, 'What is your age?', '30', 'APPROVED', 'LOCAL')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(testDbName, 3, true, DatabaseMigrations.MIGRATION_2_3)
        val cursor = db.query("SELECT question, proposedAnswer FROM audit_logs")
        assertTrue(cursor.moveToFirst())
        assertEquals("What is your age?", cursor.getString(0))
        assertEquals("30", cursor.getString(1))
        cursor.close()
        db.close()
    }

    @Test
    fun migrate1To3_preservesExistingUserRecordAcrossAllMigrations() {
        helper.createDatabase(testDbName, 1).apply {
            execSQL(
                "INSERT INTO user_profile (id, fullName, age, occupation, interests, country) " +
                    "VALUES (1, 'Bob', '28', 'Manager', 'AI', 'US')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            testDbName,
            3,
            true,
            DatabaseMigrations.MIGRATION_1_2,
            DatabaseMigrations.MIGRATION_2_3
        )
        val cursor = db.query("SELECT fullName, country FROM user_profile WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals("Bob", cursor.getString(0))
        assertEquals("US", cursor.getString(1))
        cursor.close()
        db.close()
    }
}
