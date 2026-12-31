package com.aisurveyagent.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.aisurveyagent.domain.model.UserProfile

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val fullName: String,
    val age: String,
    val occupation: String,
    val interests: String,
    val country: String
) {
    fun toDomain() = UserProfile(
        id = id,
        fullName = fullName,
        age = age,
        occupation = occupation,
        interests = interests,
        country = country
    )

    companion object {
        fun fromDomain(profile: UserProfile) = UserProfileEntity(
            id = profile.id,
            fullName = profile.fullName,
            age = profile.age,
            occupation = profile.occupation,
            interests = profile.interests,
            country = profile.country
        )
    }
}
