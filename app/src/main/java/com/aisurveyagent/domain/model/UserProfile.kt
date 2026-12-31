package com.aisurveyagent.domain.model

data class UserProfile(
    val id: Int = 1,
    val fullName: String = "",
    val age: String = "",
    val occupation: String = "",
    val interests: String = "",
    val country: String = ""
) {
    fun isComplete(): Boolean {
        return fullName.isNotBlank() && age.isNotBlank() && occupation.isNotBlank()
    }
}
