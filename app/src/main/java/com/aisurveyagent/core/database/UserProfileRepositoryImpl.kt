package com.aisurveyagent.core.database

import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.domain.model.UserProfile
import com.aisurveyagent.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserProfileRepositoryImpl @Inject constructor(
    private val dao: UserProfileDao,
    private val answerCache: SurveyAnswerCache
) : UserProfileRepository {

    constructor(dao: UserProfileDao) : this(dao, SurveyAnswerCache())

    override fun observeProfile(): Flow<UserProfile?> =
        dao.observeProfile().map { it?.toDomain() }

    override suspend fun saveProfile(profile: UserProfile) {
        dao.upsertProfile(UserProfileEntity.fromDomain(profile))
    }

    override suspend fun clearProfile() {
        val currentProfile = dao.observeProfile().firstOrNull()
        dao.clearAll()
        val deletedProfileId = currentProfile?.let { "profile_${it.id}" } ?: "default"
        answerCache.clearProfileCache(deletedProfileId)
    }
}
