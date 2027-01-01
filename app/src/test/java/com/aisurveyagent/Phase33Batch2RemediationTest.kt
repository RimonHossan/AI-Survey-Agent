package com.aisurveyagent

import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.ai.AiErrorCategory
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.database.DatabaseKeyRecoveryException
import com.aisurveyagent.core.database.DatabaseMigrations
import com.aisurveyagent.core.database.DbPassphraseProvider
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class Phase33Batch2RemediationTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun aud001_cache_isolatesAnswersByProfileId() {
        val cache = SurveyAnswerCache()
        cache.putApprovedAnswer("What is your occupation?", "Senior Manager", profileId = "profile_a")
        cache.putApprovedAnswer("What is your occupation?", "Student", profileId = "profile_b")

        assertEquals("Senior Manager", cache.getCachedAnswer("What is your occupation?", profileId = "profile_a"))
        assertEquals("Student", cache.getCachedAnswer("What is your occupation?", profileId = "profile_b"))
        assertNull(cache.getCachedAnswer("What is your occupation?", profileId = "profile_c"))
    }

    @Test
    fun aud007_piiRedactor_masksGovIdDobAddressAndBengaliPhone() {
        val redactor = PiiRedactor()
        val input = "NID: 1990123456789, DOB: 1990-05-15, House 12, Road 5, Phone ০১৭১১১২৩৪৫৬"
        val redacted = redactor.redact(input)

        assertTrue(redacted.contains("[REDACTED_GOV_ID]"))
        assertTrue(redacted.contains("[REDACTED_DOB]"))
        assertTrue(redacted.contains("[REDACTED_ADDRESS]"))
        assertTrue(redacted.contains("[REDACTED_PHONE]"))
    }

    @Test
    fun aud009_explicitMigrations_existFor1To2And2To3() {
        assertEquals(1, DatabaseMigrations.MIGRATION_1_2.startVersion)
        assertEquals(2, DatabaseMigrations.MIGRATION_1_2.endVersion)
        assertEquals(2, DatabaseMigrations.MIGRATION_2_3.startVersion)
        assertEquals(3, DatabaseMigrations.MIGRATION_2_3.endVersion)
    }

    @Test
    fun aud010_passphraseProvider_refusesNewKeyIfExistingDbLostKey() {
        val storage = FakeSecureStorage()
        val provider = DbPassphraseProvider(storage)

        // First-time creation succeeds
        val created = provider.getPassphraseBytes(databaseExists = false)
        assertNotNull(created)
        assertTrue(created.isNotEmpty())

        // Simulate Keystore invalidation / missing key while DB file exists
        storage.remove("sqlcipher_db_passphrase")
        try {
            provider.getPassphraseBytes(databaseExists = true)
            fail("Expected DatabaseKeyRecoveryException when existing DB loses passphrase")
        } catch (expected: DatabaseKeyRecoveryException) {
            assertTrue(expected.message!!.contains("missing or invalidated"))
        }
    }

    @Test
    fun aud012_geminiResponseParsing_handlesMalformedJsonGracefully() {
        val storage = FakeSecureStorage()
        val router = HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage)
        val outcome = router.parseGeminiResponse("{invalid_json")
        assertNull(outcome.text)
        assertEquals(AiErrorCategory.INVALID_RESPONSE, outcome.errorCategory)
    }
}
