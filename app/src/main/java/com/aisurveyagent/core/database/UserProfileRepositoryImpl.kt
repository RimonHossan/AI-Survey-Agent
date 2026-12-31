package com.aisurveyagent.core.database

import com.aisurveyagent.domain.model.UserProfile
import com.aisurveyagent.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserProfileRepositoryImpl @Inject constructor(
    private val dao: UserProfileDao
) : UserProfileRepository {
    override fun observeProfile(): Flow<UserProfile?> =
        dao.observeProfile().map { it?.toDomain() }

    override suspend fun saveProfile(profile: UserProfile) {
        dao.upsertProfile(UserProfileEntity.fromDomain(profile))
    }

    override suspend fun clearProfile() {
        dao.clearAll()
    }
}
