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
class SurveyAnswerCache {
    private val dao: CachedAnswerDao?

    @Inject
    constructor(dao: CachedAnswerDao) {
        this.dao = dao
    }

    constructor() {
        this.dao = null
    }

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<String, String>()

    suspend fun warmUp() {
        val entries = dao?.getAll() ?: return
        entries.forEach { entry ->
            val key = if (entry.normalizedQuestion.contains("::")) {
                entry.normalizedQuestion
            } else {
                "default::${entry.normalizedQuestion}"
            }
            cache[key] = entry.answer
        }
    }

    fun normalize(question: String): String {
        return question.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), "")
            .replace(Regex("\\s+"), " ")
    }

    fun buildScopedKey(question: String, profileId: String = "default"): String {
        val normQ = normalize(question)
        if (normQ.isBlank()) return ""
        val safeProfile = profileId.trim().lowercase().ifBlank { "default" }
        return "$safeProfile::$normQ"
    }

    fun putApprovedAnswer(question: String, answer: String, profileId: String = "default") {
        val key = buildScopedKey(question, profileId)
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

    fun getCachedAnswer(question: String, profileId: String = "default"): String? {
        val key = buildScopedKey(question, profileId)
        return if (key.isBlank()) null else cache[key]
    }

    fun clearProfileCache(profileId: String) {
        val prefix = "${profileId.trim().lowercase().ifBlank { "default" }}::"
        cache.keys.removeIf { it.startsWith(prefix) }
    }

    fun size(): Int = cache.size

    fun clear() {
        cache.clear()
        dao?.let { safeDao ->
            ioScope.launch { safeDao.clearAll() }
        }
    }
}
