package com.aisurveyagent.core.agent

import com.aisurveyagent.core.database.CachedAnswerDao
import com.aisurveyagent.core.database.CachedAnswerEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SurveyAnswerCache private constructor(
    private val dao: CachedAnswerDao?
) {
    @Inject
    constructor(dao: CachedAnswerDao) : this(dao as CachedAnswerDao?)

    // Unit test helper constructor (in-memory only)
    constructor() : this(null)

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<String, String>()

    suspend fun warmUp() {
        val entries = dao?.getAll() ?: return
        entries.forEach { cache[it.normalizedQuestion] = it.answer }
    }

    fun normalize(question: String): String {
        return question.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), "")
            .replace(Regex("\\s+"), " ")
    }

    fun putApprovedAnswer(question: String, answer: String) {
        val key = normalize(question)
        val cleanedAnswer = answer.trim()
        if (key.isNotBlank() && cleanedAnswer.isNotBlank()) {
            cache[key] = cleanedAnswer
            dao?.let { safeDao ->
                ioScope.launch {
                    safeDao.upsert(CachedAnswerEntity(normalizedQuestion = key, answer = cleanedAnswer))
                }
            }
        }
    }

    fun getCachedAnswer(question: String): String? {
        val key = normalize(question)
        return if (key.isBlank()) null else cache[key]
    }

    fun size(): Int = cache.size

    fun clear() {
        cache.clear()
        dao?.let { safeDao ->
            ioScope.launch { safeDao.clearAll() }
        }
    }
}
