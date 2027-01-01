package com.aisurveyagent

import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.database.CachedAnswerDao
import com.aisurveyagent.core.database.CachedAnswerEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Phase14PersistentCacheTest {

    private class FakeCachedAnswerDao : CachedAnswerDao {
        val store = linkedMapOf<String, CachedAnswerEntity>()
        override suspend fun getAll(): List<CachedAnswerEntity> = store.values.toList()
        override suspend fun upsert(entry: CachedAnswerEntity) { store[entry.normalizedQuestion] = entry }
        override suspend fun clearAll() { store.clear() }
    }

    @Test
    fun persistentCache_warmsUpFromDatabase() = runBlocking {
        val fakeDao = FakeCachedAnswerDao()
        fakeDao.upsert(CachedAnswerEntity("what is your country", "Bangladesh"))

        val cache = SurveyAnswerCache(fakeDao)
        assertNull(cache.getCachedAnswer("What is your country?"))

        cache.warmUp()
        assertEquals("Bangladesh", cache.getCachedAnswer("What is your country?"))
        assertEquals(1, cache.size())
    }
}
