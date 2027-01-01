package com.aisurveyagent

import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.database.UserProfileDao
import com.aisurveyagent.core.database.UserProfileEntity
import com.aisurveyagent.core.database.UserProfileRepositoryImpl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase35_1GapClosureTest {

    private class FakeUserProfileDao(
        initial: UserProfileEntity?,
        private val failOnClear: Boolean = false
    ) : UserProfileDao {
        private val flow = MutableStateFlow(initial)
        override fun observeProfile(): Flow<UserProfileEntity?> = flow
        override suspend fun upsertProfile(profile: UserProfileEntity) { flow.value = profile }
        override suspend fun clearAll() {
            if (failOnClear) throw IllegalStateException("Simulated DB clear failure")
            flow.value = null
        }
    }

    @Test
    fun aud001_repositoryClearProfile_clearsOnlyDeletedProfileCacheAndPreservesOthers() = runTest {
        val profileA = UserProfileEntity(1, "Alice", "30", "Engineer", "Tech", "BD")
        val dao = FakeUserProfileDao(profileA)
        val cache = SurveyAnswerCache()
        cache.putApprovedAnswer("What is your occupation?", "Engineer", "profile_1")
        cache.putApprovedAnswer("What is your occupation?", "Designer", "profile_2")

        val repo = UserProfileRepositoryImpl(dao, cache)
        repo.clearProfile()

        assertNull(cache.getCachedAnswer("What is your occupation?", "profile_1"))
        assertEquals("Designer", cache.getCachedAnswer("What is your occupation?", "profile_2"))
    }

    @Test
    fun aud001_repositoryClearProfileFailure_doesNotDeleteAnyCacheEntries() = runTest {
        val profileA = UserProfileEntity(1, "Alice", "30", "Engineer", "Tech", "BD")
        val dao = FakeUserProfileDao(profileA, failOnClear = true)
        val cache = SurveyAnswerCache()
        cache.putApprovedAnswer("What is your occupation?", "Engineer", "profile_1")
        cache.putApprovedAnswer("What is your occupation?", "Designer", "profile_2")

        val repo = UserProfileRepositoryImpl(dao, cache)
        val result = runCatching { repo.clearProfile() }

        assertTrue(result.isFailure)
        assertEquals("Engineer", cache.getCachedAnswer("What is your occupation?", "profile_1"))
        assertEquals("Designer", cache.getCachedAnswer("What is your occupation?", "profile_2"))
    }
}
